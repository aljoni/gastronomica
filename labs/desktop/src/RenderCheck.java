import com.jogamp.opengl.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Matches the clock, framing and worker commands of macos/Tests/RenderTests.swift.
 * Off-screen frame tests and a real desktop window test are deliberately separate. */
final class RenderCheck {
    private final Session session=new Session();
    private final Scene scene=new Scene();
    private final View v=scene.view;
    private final GLOffscreenAutoDrawable surface;
    private final Path out;
    private final Set<Integer> fingerprints=new HashSet<>();

    private RenderCheck(Path out,boolean quick) {
        this.out=out;
        GLCapabilities caps=Lab.capabilities();
        caps.setOnscreen(false);
        caps.setDoubleBuffered(false);
        caps.setFBO(true);
        surface=GLDrawableFactory.getFactory(caps.getGLProfile()).createOffscreenAutoDrawable(
                null,caps,null,quick?360:1050,quick?270:787);
        surface.setAutoSwapBufferMode(false);
        surface.addGLEventListener(scene);
        if(quick)v.quality=0;
    }
    private void action(String cmd){scene.snapshot=session.send(cmd);}
    private void step(int n){for(;n>0;n-=60)action("step "+Math.min(n,60));}

    static BufferedImage pixels(GLAutoDrawable d) {
        int w=d.getSurfaceWidth(), h=d.getSurfaceHeight();
        GL gl=d.getGL();
        ByteBuffer bytes=ByteBuffer.allocateDirect(w*h*4);
        gl.glReadPixels(0,0,w,h,GL.GL_RGBA,GL.GL_UNSIGNED_BYTE,bytes);
        int error=gl.glGetError();
        Checks.check(error==GL.GL_NO_ERROR,"GL readback or render error 0x"+Integer.toHexString(error));
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=h-1;y>=0;y--)
            for(int x=0;x<w;x++)image.setRGB(x,y,bytes.getInt()>>>8);
        return image;
    }

    private void shot(String name) throws Exception {
        var ref=new AtomicReference<BufferedImage>();
        GLEventListener readback=new GLEventListener() {
            public void init(GLAutoDrawable d) {}
            public void dispose(GLAutoDrawable d) {}
            public void reshape(GLAutoDrawable d,int x,int y,int w,int h) {}
            public void display(GLAutoDrawable d) {ref.set(pixels(d));}
        };
        surface.addGLEventListener(readback);
        try {surface.display();} finally {surface.removeGLEventListener(readback);}
        var image=ref.get();
        int[] rgb=image.getRGB(0,0,image.getWidth(),image.getHeight(),null,0,image.getWidth());
        int hash=Arrays.hashCode(rgb);
        Checks.check(Arrays.stream(rgb).distinct().limit(200).count()==200,name+" is almost blank");
        Checks.check(fingerprints.add(hash),name+" duplicates another view");
        ImageIO.write(image,"png",out.resolve(name+".png").toFile());
        System.out.printf(Locale.ROOT,"%s %d s %.6f g %dx%d %dx%n",name,Session.tick(scene.snapshot),
                scene.snapshot.get("massG").getAsDouble(),scene.width,scene.height,scene.samples);
    }

    private void bench(){
        for(int quality=0;quality<=2;quality++){
            v.quality=quality;
            surface.display();
            surface.invoke(true,d->{d.getGL().glFinish();return true;});
            long begin=System.nanoTime(), n=scene.frames;
            for(int i=0;i<10;i++) {
                v.yaw+=.004f;
                surface.display();
            }
            surface.invoke(true,d->{d.getGL().glFinish();return true;});
            System.out.printf(Locale.ROOT,"Completed orbit %dx%d %dx MSAA, %d frames %.2f fps%n",
                    scene.width,scene.height,scene.samples,scene.frames-n,(scene.frames-n)*1e9/(System.nanoTime()-begin));
        }
    }
    private void render(boolean probe) throws Exception {
        action("new egg 1845 15 12 40 184 22 250");
        shot("raw");
        System.out.println(scene.driver);
        if(probe)return;
        v.camera("wide");shot("station");v.camera("default");
        step(63);shot("egg");step(87);shot("fried");
        action("new bacon 19383 4 8 40 204 22 310");shot("strips");
        step(160);action("turn");step(18);shot("bacon");
        action("new steak 38452 28 8 40 232 22 410");shot("beef");
        step(260);action("turn");step(54);shot("sear");
        v.cut=true;v.camera("section");shot("section");v.field=1;shot("heat");
        action("rest");v.cut=false;v.field=0;v.camera("default");v.pitch=.57f;shot("rest");
        action("new bacon 19383 4 8 40 170 22 310 coupled");
        step(120);v.camera("stripTip");shot("strip-tip-before");action("turn");shot("strip-tip-after");
        v.set(-.07,.425,258,0,4);shot("strip-sweep");v.contactMap=true;shot("strip-contact");
        v.contactMap=false;v.cut=true;
        String before=session.archive();
        for(int i=1;i<=3;i++){v.field=i;shot(new String[]{"","strip-section","strip-moisture","strip-material"}[i]);}
        Checks.check(before.equals(session.archive()),"View changed mechanical state");
        v.camera("default");v.cut=false;v.field=0;
        action("new steak 38452 28 8 24 232 22 410 coupled");step(10);action("butter 15 4");step(40);
        shot("strip-steak-film");
        action("empty steak 38452 28 8 40 232 22 410");step(160);shot("empty");
        action("butter 15 4");shot("butter");step(30);shot("film");
        action("insert steak 38452 28 8 40");shot("insert");
        action("oven 210 22 35 1200 12");step(60);v.camera("oven");shot("oven");
        action("bake 2743 45 26 40 300 0.65 3600");v.camera("loaf");shot("dough");
        step(2100);shot("baked");
        before=session.archive();
        v.camera("crumb");v.cut=true;shot("crumb");
        for(int i=1;i<=3;i++){v.field=i;shot("crumb-"+i);}
        Checks.check(before.equals(session.archive()),"View changed loaf state.");
        v.field=0;v.cut=false;v.camera("loaf");action("rest");shot("cooling");
        action("pan");bench();
        System.out.println("PASS "+fingerprints.size()+" live, distinct OpenGL views");
    }
    static void run(Path out,boolean probe) throws Exception {
        Files.createDirectories(out);
        RenderCheck r=new RenderCheck(out,probe);
        try {r.render(probe);} finally {r.surface.destroy();}
    }

    static void waitFor(BooleanSupplier ok) throws Exception {
        long until=System.nanoTime()+60_000_000_000L;
        while(System.nanoTime()<until) {
            boolean[] done={false};
            EventQueue.invokeAndWait(()->done[0]=ok.getAsBoolean());
            if(done[0])return;
            Thread.sleep(45);
        }
        throw new IllegalStateException("Window action timed out.");
    }

    // Capture only this application. Do not read other windows or the desktop.
    private static void windowShot(Lab app,Path path)throws Exception {
        AtomicReference<BufferedImage> result=new AtomicReference<>();
        EventQueue.invokeAndWait(()->{
            var root=app.frame.getRootPane();
            var shot=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_RGB);
            Graphics2D g=shot.createGraphics();
            try {
                root.printAll(g);
                Point p=SwingUtilities.convertPoint(app.canvas,0,0,root);
                app.canvas.invoke(true,d->{
                    g.drawImage(pixels(d),p.x,p.y,app.canvas.getWidth(),app.canvas.getHeight(),null);
                    return true;
                });
            } finally {g.dispose();}
            result.set(shot);
        });
        ImageIO.write(result.get(),"png",path.toFile());
    }
    static void window(Lab app,Path dest)throws Exception {
        Files.createDirectories(dest);
        try {
            waitFor(()->app.scene.frames>0);
            System.out.println("Window "+app.scene.driver);
            windowShot(app,dest.resolve("workbench.png"));
            EventQueue.invokeAndWait(app::step);
            waitFor(()->Session.tick(app.scene.snapshot)==1);
            EventQueue.invokeAndWait(()->{app.speed(12);app.toggle();});
            waitFor(()->Session.tick(app.scene.snapshot)>=4);
            EventQueue.invokeAndWait(app::pause);
            long stopped=app.settledTick();
            Thread.sleep(400);
            Checks.check(app.settledTick()==stopped,"Simulation advanced while paused");
            System.out.println("Paused and settled at tick "+stopped);
            EventQueue.invokeAndWait(()->app.document("example:bake-cool.json"));
            waitFor(()->Session.tick(app.scene.snapshot)==2460 && !app.studio.busy);
            EventQueue.invokeAndWait(()->{
                app.studio.inspect();
                app.studio.section();
                app.studio.field(1);
            });
            windowShot(app,dest.resolve("inspection.png"));
            Checks.check(app.settledTick()==2460,"Inspection changed the clock");
            Checks.check(app.scene.view.cut && app.scene.view.field==1 && app.studio.inspecting,
                         "Inspector did not show a temperature section");
            EventQueue.invokeAndWait(()->{
                Window wok=app.studio.openWok();
                Checks.check(wok.isShowing() && wok.getOwner()==app.frame,"Missing live wok dialog");
                Checks.check(app.studio.openWok()==wok,"Duplicate research session");
                wok.dispose();
                Window layers=app.studio.openLayers();
                Checks.check(layers.isShowing() && layers.getOwner()==app.frame,"Missing layered study dialog");
                Checks.check(app.studio.openLayers()==layers,"Duplicate layered study");
                Checks.check(app.studio.closeLayers() && !layers.isDisplayable(),"Layered study failed to close");
            });
            Checks.check(app.settledTick()==2460,"Opening the research session changed the oven clock");
            System.out.println("PASS live window, advance, pause, replay, camera, inspection, live wok and Lasagne launch");
        } finally {EventQueue.invokeAndWait(app::close);}
    }
}
