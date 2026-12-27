import com.google.gson.JsonObject;
import com.jogamp.opengl.*;
import com.jogamp.opengl.awt.GLCanvas;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

/** The simulation lane owns Session. AWT owns View and the presentation clock.
 * Nothing advances simulation time during a paint, orbit, capture or file dialog. */
public final class Lab implements Controls {
    static final Path HOME=Path.of(System.getProperty("lab.home",".")).toAbsolutePath().normalize();
    static final Path EXAMPLES=HOME.resolve("examples");
    static final Path STUDIES=Path.of(System.getProperty("lab.studies", HOME.resolve("studies").toString()));
    static final String TITLE="Gastronomica Lab 0.8.0";
    final JFrame frame=new JFrame(TITLE);
    final Scene scene=new Scene();
    final GLCanvas canvas;
    final Studio studio;
    private final ScheduledExecutorService lane=Executors.newSingleThreadScheduledExecutor(r->{
        Thread t=new Thread(r,"Lab experiment");
        t.setDaemon(true);
        return t;
    });
    private final TickClock clock=new TickClock();
    private final KitchenAudio audio;
    private final Timer frames;
    private final AtomicBoolean awaitingPaint=new AtomicBoolean();
    private Session session;
    private boolean playing,busy,closed,dirty=true;
    private volatile boolean running;
    private volatile double speed=4;
    private double volume=.48;
    private long previous=System.nanoTime();
    private boolean recover;

    static GLProfile profile() {
        boolean es=Boolean.getBoolean("lab.gles");
        if (!es && GLProfile.isAvailable(GLProfile.GL3)) return GLProfile.get(GLProfile.GL3);
        if (GLProfile.isAvailable(GLProfile.GLES3)) return GLProfile.get(GLProfile.GLES3);
        throw new GLException("OpenGL 3.3 or OpenGL ES 3 is required. Check the active display and graphics driver.");
    }

    static GLCapabilities capabilities() {
        GLCapabilities caps=new GLCapabilities(profile());
        caps.setSampleBuffers(false);
        caps.setDepthBits(24);
        return caps;
    }

    Lab(Session initial) {
        session=initial;
        canvas=new GLCanvas(capabilities());
        canvas.setMinimumSize(new Dimension(240,195));
        canvas.setPreferredSize(new Dimension(990,670));
        canvas.setBackground(new Color(21,21,22));
        scene.snapshot=initial.current;
        canvas.addGLEventListener(scene);
        studio=new Studio(this,canvas,scene.view,scene.snapshot);
        audio=new KitchenAudio(message->EventQueue.invokeLater(()->studio.status(message,true)));
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter(){
            @Override public void windowClosing(WindowEvent e){ close(); }
        });
        var icon=Lab.class.getResource("/icon.png");
        if (icon!=null) frame.setIconImage(new ImageIcon(icon).getImage());
        frame.setJMenuBar(studio.menu());
        frame.setContentPane(studio);
        Rectangle bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setMinimumSize(new Dimension(Math.min(990,bounds.width),Math.min(660,bounds.height)));
        frame.setSize(Math.min(1392,bounds.width),Math.min(880,bounds.height));
        frame.setLocationRelativeTo(null);
        frames=new Timer(16,e->render());
        frames.setCoalesce(true);
        playback();
    }

    void show() {
        frame.setVisible(true);
        frames.start();
        lane.scheduleWithFixedDelay(this::advance,0,12,TimeUnit.MILLISECONDS);
    }
    void close() {
        if(closed || !studio.closeLayers())return;
        closed=true;
        running=false;
        frames.stop();
        lane.shutdownNow();
        audio.close();
        frame.dispose();
    }
    private void advance() {
        if(!running) return;
        int ticks=clock.poll(System.nanoTime(),speed);
        if(ticks>0) runCommand("step "+ticks,false,true);
    }
    private void render() {
        long now=System.nanoTime();
        if(playing)scene.view.phase+=Math.min(.1,(now-previous)*1e-9)*Math.pow(speed,.19);
        previous=now;
        if((dirty||playing) && canvas.isShowing()) {
            dirty=false;
            canvas.display();
        }
    }
    public void redraw(){dirty=true;}
    private void sound(){audio.update(scene.snapshot,playing,speed,volume);}
    private void playback(){studio.playback(playing,speed,volume,busy);sound();}
    public void toggle(){
        if(busy)return;
        if(playing) pause();
        else {
            playing=true;
            long now=System.nanoTime();
            lane.execute(()->{clock.reset(now); running=true;});
            playback();
        }
    }
    public void pause(){
        playing=false;
        running=false;
        lane.execute(()->{
            running=false;
            JsonObject settled=session.current;
            EventQueue.invokeLater(()->{
                if(!closed && scene.snapshot!=settled)display(settled,false);
            });
        });
        playback();
    }
    /** Barrier for automation. A paused clock may still have an accepted reading en route to Swing. */
    long settledTick() throws Exception {
        if(EventQueue.isDispatchThread())throw new IllegalStateException("Would block AWT");
        long expected=lane.submit(()->Session.tick(session.current)).get(30,TimeUnit.SECONDS);
        EventQueue.invokeAndWait(()->Checks.check(expected==Session.tick(scene.snapshot),"Stale UI after pause"));
        return expected;
    }
    public void step(){if(!playing)send("step 1");}
    public void speed(double n){speed=n;playback();}
    public void volume(double n){volume=n;playback();}

    private void display(JsonObject next,boolean reset) {
        scene.snapshot=next;
        studio.accept(next,reset);
        sound();
        redraw();
    }
    private void failure(Exception ex,boolean locked){
        running=false;
        EventQueue.invokeLater(()->{
            if(closed)return;
            if(locked)busy=false;
            pause();
            studio.status(ex.getMessage()==null?ex.toString():ex.getMessage(),true);
        });
    }
    private void runCommand(String cmd,boolean reset,boolean periodic) {
        try {
            if(recover && !reset){session.recover(); recover=false;}
            JsonObject next=session.send(cmd);
            recover=false;
            // At most one periodic update waits behind slow graphics. Explicit actions
            // always get their own acknowledgement, including the pause barrier.
            if(periodic && !awaitingPaint.compareAndSet(false,true))return;
            EventQueue.invokeLater(()->{
                if(periodic)awaitingPaint.set(false);
                if(closed)return;
                if(reset){busy=false;playback();}
                display(next,reset);
            });
        } catch(IllegalArgumentException e) {failure(e,reset);}
        catch(RuntimeException e){recover=true;failure(e,reset);}
    }
    public void send(String cmd){
        if(busy||closed)return;
        boolean reset=cmd.startsWith("new ")||cmd.startsWith("oven ")||cmd.startsWith("empty ");
        if(reset){busy=true;pause();}
        lane.execute(()->runCommand(cmd,reset,false));
    }

    static Path dataDirectory(){
        String base=System.getenv(System.getProperty("os.name").startsWith("Windows")?"LOCALAPPDATA":"XDG_DATA_HOME");
        Path root=base==null||base.isBlank()?Path.of(System.getProperty("user.home"),".local","share"):Path.of(base);
        return root.resolve("gastronomica-lab").resolve("experiments");
    }
    public void document(String job) {
        if(busy)return;
        pause();
        boolean example=job.startsWith("example:");
        boolean read=example || job.equals("verify") || job.equals("resume");
        Path path;
        if(example) {
            path=EXAMPLES.resolve(job.substring(8)).normalize();
            if(!path.getParent().equals(EXAMPLES))return;
        } else {
            Path dir=dataDirectory();
            try {Files.createDirectories(dir);}
            catch(IOException ex){studio.status("Cannot open experiment folder: "+ex.getMessage(),true);return;}
            JFileChooser choose=new JFileChooser(dir.toFile());
            String ext=(job.equals("profile")||job.equals("trace"))?"csv":"json";
            choose.setFileFilter(new FileNameExtensionFilter("Lab "+ext.toUpperCase(Locale.ROOT),ext));
            if(!read)choose.setSelectedFile(dir.resolve(scene.snapshot.get("sample").getAsString()+"-"+
                    Session.tick(scene.snapshot)+"s-"+job+"."+ext).toFile());
            int picked=read ? choose.showOpenDialog(frame):choose.showSaveDialog(frame);
            if(picked!=JFileChooser.APPROVE_OPTION)return;
            path=choose.getSelectedFile().toPath();
            if(!read){
                if(!path.toString().toLowerCase(Locale.ROOT).endsWith("."+ext))path=Path.of(path+"."+ext);
                if(Files.exists(path)&&JOptionPane.showConfirmDialog(frame,"Replace "+path.getFileName()+"?",
                        TITLE,JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
            }
        }
        Path target=path;
        busy=true;
        playback();
        studio.status(read?"Reading experiment…":"Writing…",false);
        lane.execute(()->{
            try {
                Session candidate=null;
                if(read) {
                    candidate=Session.open(Session.read(target),!job.equals("resume"));
                    session=candidate;
                    recover=false;
                } else write(target,session.export(job));
                var result=candidate==null?null:candidate.current;
                var points=candidate==null?null:java.util.List.copyOf(candidate.points);
                EventQueue.invokeLater(()->{
                    if(closed)return;
                    if(result!=null) {
                        display(result,true);
                        studio.restoreHistory(points);
                    }
                    busy=false;
                    playback();
                    studio.status(example||job.equals("verify")?"Replay verified · checkpoints match":target.getFileName().toString(),false);
                });
            } catch(Exception ex){failure(ex,true);}
        });
    }
    static void write(Path target,String text) throws IOException {
        Path stage=Files.createTempFile(target.toAbsolutePath().getParent(),".gastronomica-",".part");
        try {
            Files.writeString(stage,text);
            try {Files.move(stage,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){ Files.move(stage,target,StandardCopyOption.REPLACE_EXISTING); }
        } finally {Files.deleteIfExists(stage);}
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.Category.FORMAT,Locale.ROOT);
        String mode=args.length==0?"":args[0];
        boolean quick=mode.equals("--smoke");
        if(mode.equals("--layers-check")){
            if(args.length>2) throw new IllegalArgumentException("Use --layers-check [RECORDING]");
            System.setProperty("java.awt.headless","true");
            org.gastronomica.lab.layers.LasagneLabTest.main(args.length==2
                ? new String[]{"--bundled","--smoke",args[1]} : new String[]{"--bundled","--smoke"});
            return;
        }
        if(mode.equals("--layers")){
            var command=args.clone();
            command[0]="--bundled";
            org.gastronomica.lab.layers.LasagneLab.main(command);
            return;
        }
        if(mode.equals("--wok-test")){
            if(args.length!=2) throw new IllegalArgumentException("Use --wok-test DIRECTORY");
            System.out.println("Wok diagnostic, headless="+GraphicsEnvironment.isHeadless());
            org.gastronomica.WokLabTest.main(new String[]{args[1]});
            return;
        }
        if(quick||mode.equals("--test")){
            System.setProperty("java.awt.headless","true");
            Checks.sessions(EXAMPLES,quick);
            if(!quick){
                Checks.speed();
                KitchenAudio.selfTest();
                org.gastronomica.WokLabTest.main(new String[0]);
                org.gastronomica.lab.layers.LasagneLabTest.main(new String[]{"--bundled","--smoke"});
            }
            return;
        }
        boolean testing=mode.equals("--gallery")||mode.equals("--window-test")||mode.equals("--probe");
        Thread.setDefaultUncaughtExceptionHandler((t,e)->{
            e.printStackTrace();
            if(!testing&&!GraphicsEnvironment.isHeadless()) {
                String message="Unable to run the laboratory. Check your graphics drivers and desktop session.\n"+e;
                Runnable alert=()->JOptionPane.showMessageDialog(null,message,TITLE,JOptionPane.ERROR_MESSAGE);
                try{if(EventQueue.isDispatchThread())alert.run();else EventQueue.invokeAndWait(alert);}
                catch(Exception ignored){/* original stack trace remains on stderr */}
            }
            System.exit(1);
        });
        GLProfile.initSingleton();
        if(mode.equals("--gallery")||mode.equals("--probe")){
            RenderCheck.run(Path.of(args[1]),mode.equals("--probe"));
            return;
        }
        var s=new Session();
        s.send(Session.INITIAL);
        if(testing) System.setProperty("lab.silent","true");
        Lab[] lab=new Lab[1];
        EventQueue.invokeAndWait(()->{
            lab[0]=new Lab(s);
            lab[0].show();
        });
        if(testing) RenderCheck.window(lab[0],Path.of(args[1]));
    }
}
