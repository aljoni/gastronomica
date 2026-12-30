package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import javax.swing.*;
import javax.swing.Timer;
import org.gastronomica.studio.Score.Cue;
import org.gastronomica.studio.DcwFile.Project;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;

/** A working copy, never a live reference to a kitchen editor. All commits land on the EDT. */
final class Arrangement implements ScoreTracks.Listener {
    static final Set<Arrangement> windows=new LinkedHashSet<>();
    static final String NAME="Gastronomica Studio DCW Alpha";
    final JFrame frame=new JFrame();
    Project project,saved;
    Path path,origin;
    int selected=-1,from,to;
    boolean looping,playing,closed,conflict,waiting,restoring;
    double t,show;
    ShowClock clock;
    ScoreRun a,b,priorA,priorB;
    Session stateA,stateB;
    private long version,request,last;
    private Future<?> work,scrub;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{var thread=new Thread(r,"DCW calculation");thread.setDaemon(true);return thread;});
    private final Deque<Project> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    final JLabel status=label("",12,COOL,false),time=label("",13,INK,true);
    final Director monitor=new Director(this);
    final ScoreTracks tracks=new ScoreTracks(this);
    final CueDesk desk;
    final JSlider strip=new ShowStrip(this);
    private boolean changing;
    final Timer pulse=new Timer(24,e->advance());
    final JComboBox<String> speed=choice(List.of("0.25×","0.5×","1×","2×","4×","8×"));
    final double[] rates={.25,.5,1,2,4,8};
    final Btn play=button("Play","Play or pause · Space or ⌘Return",this::play).primary(),
        follow=button("Track","Follow camera keys again",()->monitor.set(null)),
        solo=button("A / B","Compare synchronized views",this::split),
        clean=button("Clean","Hide all scientific graphics and blade for preview",()->{monitor.clean=!monitor.clean;cameraState();monitor.repaint();}),
        domain=button("Show","Toggle presentation time and real simulated time",this::timeMode),
        backward=button("Undo","Undo edit · ⌘Z",()->history(true)),
        forward=button("Redo","Redo edit · ⇧⌘Z",()->history(false)),
        branch=button("Kitchen ↗","Open an editable copy at the displayed whole second",this::branch),
        save=button("Save","Save .dcw · ⌘S",()->save(false)),
        export=button("Render…","Offline export of A with its programmed camera",this::render);
    final JPanel stage=panel(new BorderLayout(0,5),BG,0,0);
    final JSplitPane horizontal,vertical;
    boolean showMode=true,full;
    private int oldX,oldY;
    private final JComboBox<String> preset=choice(List.of("Viewpoint…","Kitchen","Worktop","Board","Bowl","Pan","Oven","Tin"));
    static void fromKitchen(Studio kitchen){
        kitchen.pause();
        if(kitchen.session.extended())throw new IllegalStateException("Extended contains only a current state. Open a Full recording to arrange.");
        boolean empty=kitchen.session.recording().isEmpty();
        Score s=empty?new Score(120,false,List.of()):Score.imported(kitchen.session);
        var window=new Arrangement(new Project(s,null),null,null,empty?null:kitchen.session.reference());
        window.origin=kitchen.sourcePath();
    }
    static void open(Path f)throws IOException{
        String name=f.getFileName().toString().toLowerCase(Locale.ROOT);
        if(name.endsWith(".dcw")){
            var p=DcwFile.open(f);new Arrangement(p.project(),f,p,null);
        }else{
            if(!name.endsWith(".tsv")&&!name.endsWith(".gstudio"))throw new IOException("Open a .dcw, .tsv or Full .gstudio file.");
            var s=name.endsWith(".tsv")?Session.replay(f):Session.load(f);
            var window=new Arrangement(new Project(Score.imported(s),null),null,null,s.reference());window.origin=f;
        }
    }
    static void demo(){
        try(var data=Arrangement.class.getResourceAsStream("/Cream-timing.dcw")){
            if(data==null)throw new IllegalStateException("Open Cream-timing.dcw in Examples.");
            var p=DcwFile.read(data);
            new Arrangement(p.project(),null,p,null);
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    Arrangement(Project p,Path file,DcwFile.Opened opened,Session.Reference original){
        project=saved=p;path=file;clock=new ShowClock(p.a());to=p.a().duration();
        if(!p.a().lane("pour").isEmpty())selected=p.a().lane("pour").getFirst().id();
        desk=new CueDesk(this);
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){if(mayClose())shutdown();}});
        var root=panel(new BorderLayout(6,6),BG,9,12);
        root.add(header(),BorderLayout.NORTH);
        stage.add(cameraBar(),BorderLayout.NORTH);stage.add(monitor);stage.add(transport(),BorderLayout.SOUTH);
        horizontal=divider(JSplitPane.HORIZONTAL_SPLIT,stage,desk,1.);
        vertical=divider(JSplitPane.VERTICAL_SPLIT,horizontal,tracks,.58);
        root.add(vertical);
        var footer=panel(new BorderLayout(),BG,0,0);
        status.setPreferredSize(new Dimension(10,19));footer.add(status);
        footer.add(label("Model predictions   /   Experimental alpha",11,SUB,false),BorderLayout.EAST);
        root.add(footer,BorderLayout.SOUTH);
        var max=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int w=min(1570,max.width-16),h=min(1020,max.height-16);
        if(w<1120||h<720){root.setPreferredSize(new Dimension(1120,740));frame.setContentPane(new JScrollPane(root));}
        else {frame.setMinimumSize(new Dimension(1120,720));frame.setContentPane(root);}
        frame.setSize(w,h);frame.setLocationRelativeTo(null);
        horizontal.setDividerLocation(max(1120,w)-383);
        vertical.setDividerLocation(max(332,(int)((max(720,h)-112)*.563)));
        key("meta S",()->save(false));key("meta shift S",()->save(true));key("meta O",this::choose);
        key("meta W",()->{if(mayClose())shutdown();});key("meta Z",()->history(true));key("meta shift Z",()->history(false));
        key("meta ENTER",this::play);key("SPACE",this::play);key("ESCAPE",()->{if(full)expand();else pause();});
        key("meta LEFT",()->seek(0));key("meta RIGHT",()->seek(clock.duration));
        key("alt LEFT",()->navigate(-1));key("alt RIGHT",()->navigate(1));
        key("meta K",this::capture);key("meta D",()->action("Duplicate",selected,(int)t));
        key("meta E",this::render);
        windows.add(this);
        if(Desktop.isDesktopSupported()&&Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_HANDLER))
            Desktop.getDesktop().setQuitHandler((e,reply)->{if(Studio.quitAll())reply.performQuit();else reply.cancelQuit();});
        tracks.update(project.a(),null,null,selected);tracks.range(0,to,false);
        frame.setVisible(true);pulse.start();
        calculate(opened,original);
    }
    private JSplitPane divider(int mode,JComponent top,JComponent bottom,double weight){
        var p=new JSplitPane(mode,true,top,bottom);p.setBorder(null);p.setBackground(GRID);p.setDividerSize(6);p.setResizeWeight(weight);
        p.setUI(new javax.swing.plaf.basic.BasicSplitPaneUI(){
            public javax.swing.plaf.basic.BasicSplitPaneDivider createDefaultDivider(){
                var d=new javax.swing.plaf.basic.BasicSplitPaneDivider(this){
                    public void paint(Graphics g){g.setColor(GRID);g.fillRect(0,0,getWidth(),getHeight());g.setColor(SUB);
                        if(getHeight()>getWidth())g.drawLine(3,getHeight()/2-14,3,getHeight()/2+14);
                        else g.drawLine(getWidth()/2-14,3,getWidth()/2+14,3);}
                };d.setBorder(null);return d;
            }
        });
        top.setMinimumSize(new Dimension(360,195));bottom.setMinimumSize(new Dimension(305,145));return p;
    }
    static String keyNames(String text){
        if(System.getProperty("os.name").startsWith("Mac"))return text;
        return text.replace("⇧⌘","Ctrl+Shift+").replace("⌘Return","Ctrl+Enter")
                   .replace("⌘","Ctrl+").replace("⌥","Alt+").replace("Option-scroll","Alt-scroll");
    }
    Btn button(String text,String tip,Runnable fn){
        var b=new Btn(text,keyNames(tip));b.setBorder(BorderFactory.createEmptyBorder(6,9,6,9));
        b.addActionListener(e->attempt(fn));return b;
    }
    void attempt(Runnable r){try{r.run();}catch(RuntimeException e){message(e.getMessage(),true);}}
    void key(String key,Runnable fn){
        if(key.startsWith("meta ")&&!System.getProperty("os.name").startsWith("Mac"))key="ctrl "+key.substring(5);
        var pane=frame.getRootPane();pane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),key);
        pane.getActionMap().put(key,new AbstractAction(){public void actionPerformed(ActionEvent e){attempt(fn);}});
    }
    static JPanel bar(){return panel(new FlowLayout(FlowLayout.LEFT,5,0),BG,0,0);}
    private JPanel header(){
        var p=panel(new BorderLayout(),BG,0,0);
        var logo=bar();var brand=label("Gastronomica",23,INK,true);brand.setFont(Look.display(26));logo.add(brand);logo.add(label("DCW    /    ARRANGEMENT",11,WARM,true));p.add(logo,BorderLayout.WEST);
        var r=bar();
        for(var v:List.of(branch,button("Open…","Open another project or recording",this::choose),save,button("Save As…","Save an independent copy",()->save(true)),
            backward,forward,button("Length…","Duration and tin resolution",this::length),button("Demo","Open the cream comparison separately",Arrangement::demo),
            export,button("Guide","Controls and limitations",this::guide)))r.add(v);
        p.add(r,BorderLayout.EAST);return p;
    }
    private JPanel cameraBar(){
        var p=bar();preset.setPreferredSize(new Dimension(139,29));
        preset.addActionListener(e->{int v=preset.getSelectedIndex();if(v>0){monitor.set(Shot.preset(v-2));preset.setSelectedIndex(0);}});
        var quality=choice(NativeView.READY?List.of("Light","Standard","Fine","Software"):List.of("Software"));
        quality.setSelectedIndex(NativeView.READY?1:0);quality.setPreferredSize(new Dimension(129,29));
        monitor.tier=CineView.tier(quality.getSelectedIndex());
        quality.setToolTipText("Monitor only · Software uses the CPU with simpler shading");
        quality.addActionListener(e->{monitor.tier=CineView.tier(quality.getSelectedIndex());monitor.repaint();});
        for(var v:List.of(preset,follow,button("Key pose","Capture pose at current tick · ⌘K",this::capture),clean,solo,quality,
                button("Expand","Expand monitor or restore layout · Esc",this::expand)))p.add(v);
        return p;
    }
    private JPanel transport(){
        var p=panel(new BorderLayout(2,3),BG,0,0);
        strip.addChangeListener(e->{if(!changing){pause();present(strip.getValue()*clock.length/100000.);}});
        p.add(strip,BorderLayout.NORTH);
        var bar=bar();play.setPreferredSize(new Dimension(68,29));speed.setPreferredSize(new Dimension(82,29));speed.setSelectedIndex(2);
        speed.addActionListener(e->last=System.nanoTime());
        for(var v:List.of(button("↤","Go to start",()->seek(0)),button("‹","Previous event",()->navigate(-1)),
             play,button("Stop","Stop and rewind to loop or start",()->seek(looping?from:0)),button("›","Next event",()->navigate(1)),
             button("−1","One simulated second back",()->seek(floor(t)-1)),button("+1","One simulated second ahead",()->seek(floor(t)+1)),speed,domain))bar.add(v);
        p.add(bar,BorderLayout.WEST);time.setToolTipText("Physical tick   /   presentation seconds");p.add(time);return p;
    }
    void expand(){
        full=!full;
        if(full){oldX=horizontal.getDividerLocation();oldY=vertical.getDividerLocation();}
        desk.setVisible(!full);tracks.setVisible(!full);
        horizontal.setDividerSize(full?0:6);vertical.setDividerSize(full?0:6);
        horizontal.setDividerLocation(full?horizontal.getWidth():oldX);vertical.setDividerLocation(full?vertical.getHeight():oldY);
        frame.validate();desk.read();monitor.repaint();
    }
    void message(String msg,boolean warning){
        if(msg==null)msg="Invalid input.";
        status.setForeground(warning?WARN:COOL);status.setText(msg);status.setToolTipText(msg);
    }
    private void mark(Btn btn,boolean on){btn.fill=on?COOL:LIFT;btn.setForeground(on?BG:INK);btn.repaint();}
    void cameraState(){mark(clean,monitor.clean);mark(solo,monitor.paired());mark(follow,monitor.manual==null);follow.setText(monitor.manual==null?"Track":"Free");}
    private void sync(){
        boolean usable=a!=null&&!waiting;
        play.setText(playing?"Pause":"Play");play.setEnabled(a!=null&&clock.length>0);
        branch.setEnabled(usable&&stateA!=null);save.setEnabled(a!=null&&!restoring);export.setEnabled(a!=null&&clock.length>0);
        backward.setEnabled(!undo.isEmpty());forward.setEnabled(!redo.isEmpty());solo.setEnabled(b!=null);
        strip.setEnabled(a!=null&&clock.length>0);
        domain.setText(showMode?"Show":"Sim");mark(domain,showMode);cameraState();
        frame.setTitle((project.equals(saved)?"":"• ")+(path==null?"Untitled arrangement":path.getFileName())+" — "+NAME);
    }
    void pause(){
        if(playing&&waiting&&stateA!=null){
            request++;scrub.cancel(true);waiting=false;branch.setEnabled(a!=null);
        }
        playing=false;play.setText("Play");
    }
    void play(){
        if(a==null)return;if(playing){pause();return;}
        if(looping&&(t<from||t>=to)||!looping&&(showMode?show>=clock.length:t>=clock.duration))seek(looping?from:0);
        last=System.nanoTime();playing=true;sync();
    }
    private void timeMode(){pause();showMode=!showMode;sync();message(showMode?"Show follows the presentation speed and holds.":"Sim advances physical seconds, skipping presentation holds.",false);}
    private void navigate(int direction){
        if(direction==1){for(var e:project.a().cues())if(e.second()>t){select(e.id());return;}seek(clock.duration);}
        else {for(var e:project.a().cues().reversed())if(e.second()<t){select(e.id());return;}seek(0);}
    }
    private void advance(){
        if(!playing||closed||a==null)return;
        long now=System.nanoTime();double delta=(now-last)*1e-9;
        if(delta>3){pause();return;}
        if(waiting)return;
        last=now;delta=min(.15,delta);
        double left=looping?from:0,right=looping?to:clock.duration;
        double start=showMode?clock.show(left):left,end=showMode?(looping?clock.show(right):clock.length):right;
        double next=(showMode?show:t)+delta*rates[speed.getSelectedIndex()];
        if(next>=end){
            if(looping&&end>start)next=start+((next-start)%(end-start));else{next=end;pause();}
        }
        present(showMode?next:clock.show(next));
    }
    public void range(int low,int high,boolean on){
        from=clamp(low,0,clock.duration);to=clamp(high,from,clock.duration);looping=on&&to>from;
        tracks.range(from,to,looping);
        if(looping&&(t<from||t>=to))seek(from);
        message("Selection   ·   "+from+"–"+to+" s"+(looping?"   /   Loop on":""),false);
    }
    public void seek(double pos){pause();present(clock.show(clamp(pos,0.,clock.duration)));}
    private void display(){
        strip.repaint();changing=true;strip.setValue(clock.length==0?0:(int)round(show*100000/clock.length));changing=false;
        time.setText(fmt("Sim %s    /    Show %.2f s",clock(t),show));
        tracks.position(t);desk.read();monitor.repaint();
    }
    void present(double p){
        double newShow=clamp(p,0.,clock.length),newTick=clock.physical(newShow);
        if(a==null){t=newTick;show=newShow;display();return;}
        int tick=(int)newTick;
        boolean paired=monitor.paired()&&b!=null&&tick<=b.duration();
        long id=++request;
        if(scrub!=null&&!scrub.isDone())scrub.cancel(true);
        if(stateA!=null&&stateA.seconds()==tick&&(!paired||stateB!=null&&stateB.seconds()==tick)){
            waiting=false;branch.setEnabled(true);t=newTick;show=newShow;display();return;
        }
        var first=a;var second=b;
        waiting=true;branch.setEnabled(false);
        // Playback presents complete frames atomically. Explicit seeks instead
        // clear the previous prediction while the requested position resolves.
        if(!playing){stateA=stateB=null;t=newTick;show=newShow;display();}
        scrub=worker.submit(()->{
            try{
                var one=first.at(tick);var two=paired?second.at(tick):null;
                SwingUtilities.invokeLater(()->{
                    if(closed||request!=id)return;
                    t=newTick;show=newShow;stateA=one;stateB=two;waiting=false;branch.setEnabled(true);display();
                });
            }catch(RuntimeException ex){SwingUtilities.invokeLater(()->{if(request==id&&!closed){waiting=false;pause();message("Seek stopped · "+ex.getMessage(),true);}});}
        });
    }
    void split(){monitor.split=!monitor.split;cameraState();present(show);}
    private void calculate(DcwFile.Opened file,Session.Reference original){
        pause();long id=++version;request++;waiting=false;
        if(work!=null&&!work.isDone())work.cancel(true);if(scrub!=null)scrub.cancel(true);
        conflict=false;restoring=file!=null||original!=null;
        var p=project;var oldA=priorA;var oldB=priorB;
        a=b=null;stateA=stateB=null;
        message(restoring?"Verifying the imported recording…":"Recomputing affected history…",false);
        tracks.update(p.a(),a,b,selected);desk.reset();sync();
        show=clock.show(t);display();
        work=worker.submit(()->{
            try{
                var comp=p.comparison();
                ScoreRun one=ScoreRun.compute(p.a(),oldA!=null?oldA:oldB);
                ScoreRun two=comp==null?null:ScoreRun.compute(comp,oldB==null?one:oldB);
                if(original!=null)original.check(one.at(one.duration()));
                if(file!=null&&(!one.digest().equals(file.digestA())||!Objects.equals(two==null?null:two.digest(),file.digestB())))
                    throw new IllegalStateException("Reproduction failed · recorded and calculated terminal checksums differ.");
                SwingUtilities.invokeLater(()->{
                    if(closed||version!=id)return;
                    restoring=false;priorA=a=one;priorB=b=two;desk.compare.setEnabled(true);
                    tracks.update(p.a(),a,b,selected);
                    var prefix=one.reusedThrough();
                    String note=file!=null||original!=null?"Exact reconstruction verified":one==oldA?"Unchanged physical record":prefix<0?"Recomputed from start":"Reused through "+prefix+" s";
                    message(note+"   ·   A "+one.digest().substring(0,10)+(b==null?"":"    B "+b.digest().substring(0,10))+"   /   "+fmt("%.2f s show",clock.length),false);
                    sync();present(show);
                });
            }catch(RuntimeException ex){SwingUtilities.invokeLater(()->{
                if(closed||version!=id)return;
                a=b=null;conflict=true;stateA=stateB=null;pause();sync();tracks.update(p.a(),null,null,selected);display();
                message((restoring?"Import blocked   ·   ":"Conflict   ·   ")+ex.getMessage(),true);
            });}
        });
    }
    private void history(boolean back){
        if(restoring)return;
        var take=back?undo:redo;var other=back?redo:undo;
        if(take.isEmpty())return;
        other.push(project);replace(take.pop(),selected,t);
    }
    void commit(Project p,int id,double at){
        if(restoring)throw new IllegalStateException("Import must verify first.");
        if(project.equals(p)){select(id);return;}
        undo.push(project);if(undo.size()>80)undo.removeLast();redo.clear();
        replace(p,id,at);
    }
    void edit(Score score,int id,double at){commit(project.edit(score),id,at);}
    private void replace(Project p,int id,double at){
        boolean end=to==clock.duration;
        project=p;selected=p.a().get(id)==null?-1:id;
        clock=new ShowClock(p.a());t=clamp(at,0.,clock.duration);
        if(p.a().get(selected)!=null&&p.a().get(selected).op().equals("camera"))monitor.manual=null;
        to=end?clock.duration:min(to,clock.duration);if(from>=to){from=0;to=clock.duration;looping=false;}
        calculate(null,null);
        tracks.range(from,to,looping);
        var event=p.a().get(selected);
        if(event!=null&&event.op().equals("view")&&event.enabled()&&at==event.second())show=clock.show(t)+Double.parseDouble(event.args().get(1));
    }
    public void select(int id){
        pause();
        var c=project.a().get(id);
        selected=c==null?-1:id;
        tracks.update(project.a(),a,b,selected);desk.reset();
        if(c==null)return;
        if(c.op().equals("camera"))monitor.set(null);
        if(c.op().equals("view")&&c.enabled())present(clock.show(c.second())+Double.parseDouble(c.args().get(1)));
        else seek(c.second());
    }
    public void move(int id,int tick){
        attempt(()->{
            var c=project.a().get(id);if(c!=null)edit(project.a().put(c.at(tick)),id,tick);
        });
    }
    public void action(String name,int id,int tick){
        pause();attempt(()->{
            var s=project.a();Cue c=s.get(id);
            switch(name){
                case "Delete" -> {if(c!=null)edit(s.remove(id),-1,t);}
                case "Toggle" -> {if(c!=null)edit(s.put(c.toggle()),id,c.second());}
                case "Duplicate" -> {
                    if(c==null)return;
                    if(c.op().equals("probe"))throw new IllegalStateException("Edit the existing probe.");
                    int dest=c.second()+1;
                    while(dest<=s.duration()&&occupied(s,c,dest))dest++;
                    var next=c.withId(s.nextId()).at(dest);
                    if(dest+(c.op().equals("stroke")?1:0)>s.duration())throw new IllegalArgumentException("Extend the length before duplicating.");
                    edit(s.put(next),next.id(),dest);
                }
                default -> desk.create(name,tick);
            }
        });
    }
    private boolean occupied(Score s,Cue c,int t){
        return s.cues().stream().anyMatch(k->k.second()==t&&k.enabled()&&(k.op().equals(c.op())||c.physical()&&k.op().equals("stroke")));
    }
    void capture(){
        pause();var s=project.a();int at=(int)t,id=s.nextId();String name="View "+at,mode="Smooth";
        for(var k:s.lane("camera"))if(k.second()==at){id=k.id();name=k.args().getFirst();mode=k.args().get(1);}
        var c=new Cue(id,at,"camera",ShowClock.args(monitor.pose(),name,mode),true,false);
        monitor.set(null);edit(s.put(c),id,at);
    }
    void dolly(Cue c,int end,double distance){
        var s=project.a();
        if(end<=c.second()||s.lane("camera").stream().anyMatch(k->k.second()>c.second()&&k.second()<=end))
            throw new IllegalArgumentException("Choose a later tick before the next camera key.");
        var start=ShowClock.shot(c);
        var a=new Cue(c.id(),c.second(),"camera",ShowClock.args(start,c.args().getFirst(),"Dolly"),true,false);
        var withStart=s.put(a);
        var b=new Cue(withStart.nextId(),end,"camera",ShowClock.args(start.dolly(distance),"Dolly end","Smooth"),true,false);
        edit(withStart.put(b),b.id(),end);
    }
    private void length(){
        pause();var size=input(""+clock.duration,"Duration in whole simulated seconds");
        var grid=choice(List.of("12 layers · 4 Hz","24 layers · 8 Hz"));grid.setSelectedIndex(project.a().fine()?1:0);
        var content=new Object[]{"Whole simulated seconds",size,"Tin numerical configuration",grid,"The grid affects predictions. A finer grid need not be more accurate."};
        if(JOptionPane.showConfirmDialog(frame,content,"Length and tin solver",JOptionPane.OK_CANCEL_OPTION)==0)
            edit(new Score(Integer.parseInt(size.getText().trim()),grid.getSelectedIndex()==1,project.a().cues()),selected,t);
    }
    void branch(){
        pause();if(a==null||waiting||stateA==null||stateA.seconds()!=(int)t)throw new IllegalStateException("Wait for a verified tick.");
        var studio=new Studio();studio.show();studio.setSession(stateA.replayCopy(),null);studio.protectedPath=origin;
        studio.status("Independent branch   ·   Perform more actions, then choose Arrangement for a new recording.",false);
        if(studio.session.panStation()==3)studio.lens.house.room.framePan();
        studio.frame.toFront();
    }
    private void render(){
        pause();if(a==null)return;
        RenderDialog.show(frame,clock,a,from,to,monitor.clean);
    }
    private void choose(){
        pause();var dialog=new FileDialog(frame,"Open a project or a trusted Full recording in a separate window",FileDialog.LOAD);
        if(path!=null)dialog.setDirectory(path.toAbsolutePath().getParent().toString());
        dialog.setVisible(true);String f=dialog.getFile();String dir=dialog.getDirectory();dialog.dispose();
        if(f==null)return;
        var source=Path.of(dir,f);
        // Load and verify a Full file on its own worker before publishing a new window.
        new SwingWorker<Object,Void>(){
            protected Object doInBackground()throws Exception{
                String name=f.toLowerCase(Locale.ROOT);
                if(name.endsWith(".dcw"))return DcwFile.open(source);
                if(name.endsWith(".gstudio"))return Session.load(source);
                if(name.endsWith(".tsv"))return Session.replay(source);
                throw new IOException("Choose .dcw, Full .gstudio or .tsv");
            }
            protected void done(){
                if(closed)return;
                try{
                    var result=get();
                    if(result instanceof DcwFile.Opened o)new Arrangement(o.project(),source,o,null);
                    else {var s=(Session)result;var v=new Arrangement(new Project(Score.imported(s),null),null,null,s.reference());v.origin=source;}
                }catch(Exception ex){message((ex.getCause()==null?ex:ex.getCause()).getMessage(),true);}
            }
        }.execute();
    }
    boolean save(boolean as){
        pause();if(a==null||restoring){message("Resolve the calculation before saving.",true);return false;}
        Path dest=path;
        if(as||dest==null){
            var picker=new FileDialog(frame,"Save an independent DCW project",FileDialog.SAVE);
            picker.setFile("Experiment.dcw");
            picker.setVisible(true);String f=picker.getFile(),dir=picker.getDirectory();picker.dispose();
            if(f==null)return false;
            dest=Path.of(dir,f.toLowerCase(Locale.ROOT).endsWith(".dcw")?f:f+".dcw");
            if(Files.exists(dest)&&JOptionPane.showConfirmDialog(frame,"Replace "+dest.getFileName()+"?","Existing arrangement",JOptionPane.OK_CANCEL_OPTION)!=0)return false;
        }
        try{saveTo(dest);return true;}catch(IOException ex){message(ex.getMessage(),true);return false;}
    }
    void saveTo(Path file)throws IOException{
        if(origin!=null&&(file.toAbsolutePath().normalize().equals(origin.toAbsolutePath().normalize())||
                (Files.exists(file)&&Files.exists(origin)&&Files.isSameFile(file,origin))))
            throw new IOException("Choose a new .dcw name to preserve your original kitchen.");
        if(path!=null&&file.toAbsolutePath().normalize().equals(path.toAbsolutePath().normalize())
                &&(!Files.isRegularFile(path)||!DcwFile.open(file).project().equals(saved)))
            throw new IOException("This file changed elsewhere. Choose Save As to keep both versions.");
        DcwFile.save(file,project,a,b);path=file;saved=project;sync();message("Saved and read back   ·   "+file.getFileName(),false);
    }
    boolean mayClose(){
        if(RenderDialog.busy()){message("Finish or cancel the render before closing.",true);return false;}
        pause();if(saved.equals(project))return true;
        int result=JOptionPane.showOptionDialog(frame,"Save changes to this arrangement?","Unsaved arrangement",JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE,null,new Object[]{"Save","Discard","Cancel"},"Save");
        return result==1||result==0&&save(false);
    }
    void shutdown(){
        closed=true;pulse.stop();version++;request++;worker.shutdownNow();windows.remove(this);frame.dispose();
    }
    void note(String title,String body){
        var area=new JTextArea(body,18,55);area.setEditable(false);area.setLineWrap(true);area.setWrapStyleWord(true);
        area.setFont(font(14,false));area.setForeground(INK);area.setBackground(PANEL);area.setMargin(new Insets(12,14,12,14));
        area.setCaretPosition(0);JOptionPane.showMessageDialog(frame,new JScrollPane(area),title,JOptionPane.PLAIN_MESSAGE);
    }
    void guide(){
        pause();note("Arrangement   /   experimental alpha",keyNames("""
                Choose Demo for a shared experiment with two cream timings. Select a key, change its fields and press Apply. Unapplied text is a draft. Drag keys in whole seconds or choose a new operation with +. Undo with ⌘Z. Pin A as B to preserve a reference before editing A.

                The tracks show simulation seconds. Drag the Show ruler for presentation time, including the violet holds. Drag green keys to retime a field. Double-click the Views rail to add one. Select Show to toggle Sim playback. Shift-drag a ruler region to loop. Space or ⌘Return plays. Stop rewinds. ⌥← and ⌥→ step between intervention times.

                Drag the monitor to orbit. Shift-drag tracks the target. Scroll to dolly. Option-scroll changes the lens. Key pose saves the current pose. Click Free to resume programmed shots. Dolly pair makes a matched move. Clean hides all overlays. Render exports A from its programmed camera, independent of monitor speed.

                Add a View key with a show offset to reveal calculated model fields during a hold. A Flow map is depth-averaged. A tin represents a vertical column. The side panel can show sampled values and A minus B. Blank readings indicate unsupported or unsampled data.

                Kitchen ↗ creates a new editor at a completed tick. Perform additional actions, then choose Arrangement again. The original stays intact. Extended saves have no complete timeline.

                Only applied instructions are stored. Resolve red conflicts before saving. This is a computational experiment, with no independent physical validation or food safety assessment.
                """));
    }
}
