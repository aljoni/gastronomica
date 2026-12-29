package org.gastronomica.research;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.nio.file.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.function.IntConsumer;
import static java.lang.Math.*;
import static org.gastronomica.research.IslandRun.*;
import static org.gastronomica.research.IslandView.*;
import static org.gastronomica.research.IslandPlate.*;

/** Private Studio and standalone JDK instrument share the same controls, replay and rasterizer. */
@SuppressWarnings("serial")
public final class IslandLab {
    static IslandLab live;
    public static void open(Runnable host){
        if(live==null)live=new IslandLab(host);
        live.frame.toFront();
    }
    public static void open(){
        open(null);
    }
    public static void close(){if(live!=null)live.frame.dispose();}
    public static void main(String[] args){SwingUtilities.invokeLater(IslandLab::open);}
    final JFrame frame=new JFrame("Gastronomica     /     Material Lab    /    Breaking Free    ·    XV");
    static final Color BG=new Color(0x08121b),PANEL=new Color(0x142534);
    static JLabel text(String s,Color c,int size){
        var l=new JLabel(s);l.setFont(new Font("SansSerif",Font.PLAIN,size));l.setForeground(c);return l;
    }
    static JPanel panel(LayoutManager m,Color bg){
        var x=new JPanel(m);x.setBackground(bg);return x;
    }
    static JPanel row(Component... items){
        var p=panel(new FlowLayout(FlowLayout.LEFT,5,2),BG);
        for(Component item:items)p.add(item);
        return p;
    }
    static JButton button(String title,Runnable r){
        var b=new JButton(title);
        b.addActionListener(e->r.run());b.setFocusable(true);b.setMargin(new Insets(3,9,3,9));return b;
    }
    static JTextField input(String s,int width){
        var b=new JTextField(width);b.getAccessibleContext().setAccessibleName(s);return b;
    }
    final JComboBox<String> trial=new JComboBox<>(new String[]{"Four sides","Tilt","Reverse tilt","Cool","Reheat","Film freeze","Contact","East only","Obstacle","Cold","Heater","Top load"});
    final JTextField rate=input("Release multiplier",3),viscosity=input("Viscosity multiplier",3),
            grid=input("Body grid per axis",3),film=input("Film grid per axis",3),
            a=input("Starting bath temperature Celsius",4),b=input("Intervention",4),
            fork=input("Decision record",4),duration=input("Seconds",5),count=input("Intervals",4);
    final JLabel switchType=text("",MINT,14),status=text(" ",MINT,13),clock=text(" ",TEXT,16),legend=text(" ",DIM,13),
            info=text(" ",DIM,13),lbl=text(" ",TEXT,16);
    final JButton start=button("Calculate pair",()->run(false)),split=button("Branch B here",()->run(true)),
            cancel=button("Cancel",this::cancel),play=button("Play",this::play),
            restore=button("Parent",this::restoreParent);
    final JComboBox<String> field=new JComboBox<>(),axis=new JComboBox<>(new String[]{"X","Y","Z"}),
            speed=new JComboBox<>(new String[]{"0.02×","0.1×","1×","4×","12×","24×"});
    final JSlider seek=new JSlider(),cut=new JSlider(1,100,100),light=new JSlider(-180,180,0);
    final CanvasView[] views={new CanvasView(0),new CanvasView(1)};
    final JPanel cards=panel(new CardLayout(),BG);
    final JLabel movie=new JLabel("",SwingConstants.CENTER);
    final Timer timer=new Timer(32,e->tick());
    SwingWorker<IslandRun,Void> job;
    IslandRun data,parent;
    IslandPlate shot;
    String savedShot;
    double yaw=24,elev=31,zoom=1,panX,panY,screen;
    long lastTick;
    int selected=-1;
    boolean quiet;
    int record(){return seek.getValue();}
    void post(String s){status.setText(s);status.setToolTipText(s);}
    final JPanel optics=panel(new FlowLayout(),BG);
    void inspecting(boolean yes){
        speed.setEnabled(yes);if(yes)seek.getAccessibleContext().setAccessibleName("Recording index");
        for(Component c:optics.getComponents())c.setEnabled(yes);
        if(!yes)optics.repaint();
    }
    void draft(Plan p){
        boolean incline=p.trial()==Trial.TURN||p.trial()==Trial.REVERSE;
        split.setEnabled(job==null&&shot==null&&data!=null&&data.p.trial()==p.trial()&&p.branchable());
        switchType.setToolTipText(incline?"Bath held. Enter the new B tilt in degrees. Positive is downhill to the right at reset.":"Next bath temperature after this record");
        grid.setToolTipText("Body elements per axis, at least 2");
        film.setToolTipText("Film columns per axis, multiples of 6 from 12");
        fork.setToolTipText("Records count from zero. The intervention follows this record.");
        rate.setText(""+p.rate());viscosity.setText(""+p.viscosity());
        rate.setToolTipText("Multiply release coefficient by 0 to 4");
        viscosity.setToolTipText("Multiply film viscosity by 0.5 to 2");
        grid.setText(""+p.n());film.setText(""+p.m());a.setText(""+p.a());b.setText(""+p.b());fork.setText(""+p.fork());
        count.setText(""+p.steps());duration.setText(""+p.seconds());switchType.setText(incline?"Tilt °":"Then °C");
    }
    Plan plan(boolean branch){
        if(branch){
            var p=data.p;
            return new Plan(p.trial(),p.n(),p.steps(),p.seconds(),record(),p.a(),Double.parseDouble(b.getText()),p.m(),p.rate(),p.viscosity());
        }
        return new Plan(Trial.values()[trial.getSelectedIndex()],Integer.parseInt(grid.getText()),
                Integer.parseInt(count.getText()),Double.parseDouble(duration.getText()),
                Integer.parseInt(fork.getText()),Double.parseDouble(a.getText()),Double.parseDouble(b.getText()),Integer.parseInt(film.getText()),
                Double.parseDouble(rate.getText()),Double.parseDouble(viscosity.getText()));
    }
    void run(boolean branch){
        try{
            if(job!=null)return;
            if(branch && (data==null||record()>=data.last()||shot!=null||trial.getSelectedIndex()!=data.p.trial().ordinal()))
                throw new IllegalArgumentException("Choose the displayed experiment, seek before the end and set B");
            Plan q=plan(branch);IslandRun old=data;
            begin(i->{var r=branch?IslandRun.branch(old,q):new IslandRun(q);r.calculate(q.steps(),i,null);return r;},q);
        }catch(Exception e){failure(e);}
    }
    interface Operation{IslandRun go(IntConsumer tick)throws Exception;}
    void begin(Operation action,Plan spec){
        if(job!=null){post("Calculation in progress");return;}
        if(spec!=null)spec.guiBudget();
        pause();post("Working off screen. The previous recording stays available.");
        cancel.setEnabled(spec!=null);start.setEnabled(false);split.setEnabled(false);restore.setEnabled(false);
        job=new SwingWorker<>(){
            private int first=-1;
            protected IslandRun doInBackground()throws Exception{
                long begin=System.nanoTime();
                return action.go(i->{
                    if(isCancelled())throw new CancellationException();
                    if(first<0)first=max(0,i-1);
                    if(spec!=null && i>first && i%max(1,spec.steps()/80)==0){
                        double remaining=(System.nanoTime()-begin)*1e-9*(spec.steps()-i)/(i-first);
                        SwingUtilities.invokeLater(()->{if(job==this)post(fmt("Calculating   %d / %d    ·    about %.0f s remaining",i,spec.steps(),remaining));});
                    }
                });
            }
            protected void done(){
                if(job!=this)return;
                try{
                    if(isCancelled())post("Cancelled. The previous experiment is unchanged.");
                    else {
                        var result=get();
                        if(result!=null){parent=data;display(result);}
                        else post("Saved a new file");
                    }
                }catch(Exception e){failure(e.getCause()==null?e:e.getCause());}
                finally{job=null;cancel.setEnabled(false);start.setEnabled(true);split.setEnabled(shot==null&&data!=null&&trial.getSelectedIndex()==data.p.trial().ordinal()&&data.p.branchable());restore.setEnabled(parent!=null);}
            }
        };
        job.execute();
    }
    void cancel(){if(job!=null && cancel.isEnabled())job.cancel(true);}
    void failure(Throwable e){post("Stopped   ·   "+e.getMessage());}
    void restoreParent(){
        if(parent==null||job!=null)return;
        var tmp=data;display(parent);parent=tmp;
    }
    void display(IslandRun r){
        pause();quiet=true;
        data=r;split.setEnabled(r.p.branchable());shot=null;savedShot=null;selected=-1;screen=0;
        ((CardLayout)cards.getLayout()).show(cards,"pair");
        trial.setSelectedIndex(r.p.trial().ordinal());draft(r.p);inspecting(true);
        field.setModel(new DefaultComboBoxModel<>(fields()));
        speed.setSelectedIndex(4);
        seek.setMinimum(0);seek.setMaximum(r.last());seek.setValue(r.last());
        axis.setSelectedIndex(1);cut.setValue(100);
        for(CanvasView v:views)v.index=-1;
        quiet=false;reset();
        post("Full checkpoints   ·   "+hex(r.proof()).substring(0,16)+"   ·   Save before replacing this pair.");
    }
    void pause(){timer.stop();play.setText("Play");}
    void play(){
        if(data==null)return;
        if(timer.isRunning()){pause();return;}
        if(shot==null)screen=record()==data.last()?0:data.p.when(record());
        else if(screen>=shot.duration())screen=0;
        lastTick=System.nanoTime();play.setText("Pause");timer.start();showFrame();
    }
    void tick(){
        long now=System.nanoTime();
        screen+=(now-lastTick)*1e-9*(shot==null?new double[]{.02,.1,1,4,12,24}[speed.getSelectedIndex()]:1);
        lastTick=now;
        double length=shot==null?data.p.seconds():shot.duration();
        if(screen>=length){screen=length;pause();}
        showFrame();
    }
    void showFrame(){
        quiet=true;
        seek.setValue(shot==null?(int)floor(data.last()*screen/data.p.seconds()+1e-10):(int)round(1000*screen/shot.duration()));
        quiet=false;refresh();
    }
    void reset(){yaw=24;elev=31;zoom=1.2;panX=panY=0;light.setValue(0);refresh();}
    void refresh(){
        if(quiet||data==null)return;
        if(shot!=null){
            int w=max(320,min(cards.getWidth(),cards.getHeight()*16/9));
            movie.setIcon(new ImageIcon(shot.frame(screen,w)));
            clock.setText(fmt("Film   %.2f s",screen));return;
        }
        var p=data.p;
        clock.setText(fmt("%.3f s    ·    %d / %d",p.when(record()),record(),data.last()));
        lbl.setText(trialLabel(p));
        for(var v:views)v.updateView();
        var m=views[0].m;
        boolean colored=field.getSelectedIndex()>0&&field.getSelectedIndex()!=5;
        legend.setText(colored?fmt("  %.0f to %.0f  ·  capped   ",m.lo,m.hi):field.getSelectedIndex()==0?fmt("  Illustrative   %d°   ",light.getValue()):"   Raw cells");
        int id=field.getSelectedIndex();
        axis.setEnabled(id<13);cut.setEnabled(id<13);light.setEnabled(id==0);
        light.setToolTipText("Illustrative light rotation   "+light.getValue()+"°");
        info.setText(id==11?"Synthetic  /  Numerical mixing can blur origins":
            "Synthetic   /   square body   /   "+(id>=13?"plate only   /   body outlined":"film ≥ 1 µm   /   no wetting law"));
        info.setToolTipText(id==11?"Mass share from below 10 mm at the start. Grid-sensitive estimate. A cell cannot identify a precise path.":null);
    }
    String trialLabel(Plan p){
        lbl.setToolTipText(fmt("Body pitch %.4g mm   •   plate pitch %.4g mm   •   observation interval %.4g s",20./p.n(),60./p.m(),p.seconds()/p.steps()));
        return trial.getItemAt(p.trial().ordinal())+"   ·   "+p.n()+"³ body  +  "+p.m()+"² plate"+
            fmt("   ·   rate ×%.3g   viscosity ×%.3g",p.rate(),p.viscosity());
    }
    class CanvasView extends JPanel {
        final int side;
        int index=-1,picked=-1,x,y;
        boolean dragged;
        IslandView m;
        final JLabel desc=text(" ",TEXT,16),summary=text(" ",TEXT,14),detail=text(" ",DIM,12),audit=text(" ",MINT,12);
        final JLabel canvas=new JLabel("",SwingConstants.CENTER);
        CanvasView(int side){
            super(new BorderLayout(0,6));this.side=side;setBackground(PANEL);
            setBorder(new EmptyBorder(12,12,12,12));
            desc.setForeground(side==1?MINT:TEXT);
            add(desc,BorderLayout.NORTH);add(canvas);
            canvas.setPreferredSize(new Dimension(340,260));canvas.setMinimumSize(new Dimension(1,1));
            var base=panel(new GridLayout(3,1,0,4),PANEL);
            base.add(summary);base.add(audit);base.add(detail);add(base,BorderLayout.SOUTH);
            var controls=new MouseAdapter(){
                public void mousePressed(MouseEvent e){x=e.getX();y=e.getY();dragged=false;}
                public void mouseDragged(MouseEvent e){
                    dragged=true;int dx=e.getX()-x,dy=e.getY()-y;
                    if(e.isShiftDown()){panX+=dx/(double)canvas.getWidth();panY+=dy/(double)canvas.getHeight();}
                    else {yaw+=dx*.44;elev=max(8,min(90,elev+dy*.44));}
                    x=e.getX();y=e.getY();refresh();
                }
                public void mouseClicked(MouseEvent e){
                    if(m==null||dragged)return;
                    int px=e.getX(),py=e.getY();
                    if(px<m.w&&py<m.h&&px>=0&&py>=0){selected=m.id[px+py*m.w];refresh();}
                }
                public void mouseWheelMoved(MouseWheelEvent e){
                    zoom=max(.25,min(4,zoom*exp(-.1*e.getPreciseWheelRotation())));refresh();
                }
            };
            canvas.setToolTipText("Select a cell • Drag to orbit • Shift-drag to pan • Scroll to zoom");
            canvas.addMouseListener(controls);canvas.addMouseMotionListener(controls);canvas.addMouseWheelListener(controls);
        }
        void updateView(){
            if(index!=record()){index=record();m=new IslandView(IslandSurface.sample(data.state(index,side)));}
            var pose=new Pose(yaw,elev,zoom,panX,panY,field.getSelectedIndex(),axis.getSelectedIndex(),cut.getValue(),light.getValue());
            int w=max(1,canvas.getWidth()),h=max(1,canvas.getHeight());
            if(!pose.equals(m.pose)||w!=m.w||h!=m.h||picked!=selected){
                var img=m.render(w,h,pose);
                picked=selected;
                if(selected>=0){
                    // Outline exactly the visible fragments of the selected element.
                    for(int q=0;q<m.id.length;q++){
                        if(m.id[q]!=selected)continue;
                        if(q<w||q>=m.id.length-w||q%w==0||q%w==w-1||m.id[q-1]!=selected||
                           m.id[q+1]!=selected||m.id[q-w]!=selected||m.id[q+w]!=selected)
                            img.setRGB(q%w,q/w,0xfffaff);
                    }
                }
                canvas.setIcon(new ImageIcon(img));
            }
            desc.setText(caption(data.p,side));
            summary.setText(readout(m));summary.setToolTipText(summary.getText());
            detail.setText(m.details(selected));detail.setToolTipText(detail.getText());
            var r=m.data.totals();
            audit.setText(fmt("Net heat %+.2f J   ·   film liquid %.2f mg   ·   %d / %d shown   ·   balance %.1g J",r.heat(),r.filmLiquid()*1e6,m.shown,m.count,r.residual()));
            audit.setToolTipText(fmt("Body height %.3f mm     •     basal footprint %.2f mm²     •     tilt work %+.4g J     •     link loss %.4g J",
                    r.height()*1000,r.baseArea()*1e6,r.tiltWork(),r.linkLoss()));
            canvas.getAccessibleContext().setAccessibleName(desc.getText()+"   "+detail.getText());
        }
    }
    void files(String kind){
        if(job!=null||(!kind.equals("Open")&&data==null))return;
        pause();
        var fc=new JFileChooser();boolean opening=kind.equals("Open")||kind.equals("Camera");
        fc.setDialogTitle(opening?kind.equals("Camera")?"Open ISLAND-SHOT-1 camera":"Open .gisle to calculate or .gisland to inspect":"Choose a new file");
        if(!opening)fc.setSelectedFile(new File("Experiment."+kind));
        if((opening?fc.showOpenDialog(frame):fc.showSaveDialog(frame))!=JFileChooser.APPROVE_OPTION)return;
        Path p=fc.getSelectedFile().toPath();handle(kind,p);
    }
    void handle(String kind,Path file){
        try{
            if(kind.equals("Camera")){
                preview(new IslandPlate(data,file));return;
            }
            if(kind.equals("Open")&&!file.toString().endsWith(".gisland")){
                Plan p=read(file);begin(i->{var r=new IslandRun(p);r.calculate(p.steps(),i,null);return r;},p);return;
            }
            var r=data;int cellRecord=record();
            if(kind.equals("cells.csv")&&shot!=null)throw new IOException("Return to Inspect first");
            begin(i->{
                switch(kind){
                    case "Open"->{return load(file,true);}
                    case "gisland"->r.save(file);
                    case "gisle"->Files.writeString(file,r.p.text()+"\n",StandardOpenOption.CREATE_NEW);
                    case "csv"->table(r,file);
                    case "cells.csv"->IslandSurface.cells(r,cellRecord,file);
                    default->throw new IllegalArgumentException("Format");
                }
                return null;
            },null);
        }catch(Exception e){failure(e);}
    }
    void preview(IslandPlate next){
        pause();seek.getAccessibleContext().setAccessibleName("Film progress out of one thousand");split.setEnabled(false);inspecting(false);shot=next;savedShot=next.source;screen=0;
        ((CardLayout)cards.getLayout()).show(cards,"movie");
        quiet=true;seek.setMaximum(1000);quiet=false;
        lbl.setText("Camera preview");legend.setText("Film clock");
        info.setText("Held scientific observations    /    Inspect to return at this record");
        post("Edit shot to change camera keys. Save edits before opening another experiment.");
        showFrame();
    }
    void inspect(){
        if(shot==null)return;
        pause();quiet=true;int index=shot.previous;
        var p=shot.sample(screen).pose();shot=null;
        ((CardLayout)cards.getLayout()).show(cards,"pair");
        inspecting(true);
        yaw=p.yaw();elev=p.elev();zoom=p.zoom();panX=p.dx();panY=p.dy();
        light.setValue((int)round(p.light()));axis.setSelectedIndex(p.axis());cut.setValue(p.keep());field.setSelectedIndex(p.field());
        seek.setMaximum(data.last());seek.setValue(index);quiet=false;
        split.setEnabled(job==null&&trial.getSelectedIndex()==data.p.trial().ordinal()&&data.p.branchable());
        post("Inspecting the held record. Edit shot to return to the camera.");refresh();
    }
    String script(){
        if(savedShot!=null)return savedShot;
        String pose=fmt(" %.8g %.8g %.8g %.8g %.8g %d %d %d 2 %d ",yaw%360,elev,zoom,
            max(-1.5,min(1.5,panX)),max(-1.5,min(1.5,panY)),field.getSelectedIndex(),axis.getSelectedIndex(),cut.getValue(),light.getValue());
        return "ISLAND-SHOT-1 "+data.p.text()+"\n"+
            "# screen_s physical_s yaw elev zoom shiftX shiftY field axis keep side light caption\n"+
            "0 0"+pose+"Compare both histories\n8 "+data.p.seconds()+pose+"Compare both histories\n";
    }
    void editShot(){
        if(job!=null||data==null)return;
        pause();
        var area=new JTextArea(script(),14,84);
        area.setFont(new Font("Monospaced",Font.PLAIN,13));area.setCaretPosition(0);
        area.getAccessibleContext().setAccessibleName("Scientific camera source");
        Object[] prompt={"Time in seconds, camera and light in degrees. Arm 0 is A, 1 is B, 2 is both.",
            "Use field 0 for material, 1 for temperature, 10 for depth or 15 for release. See BreakingFree.md for all fields.",
            new JScrollPane(area)};
        while(true){
            int choice=JOptionPane.showOptionDialog(frame,prompt,"Edit shot",JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE,null,new String[]{"Preview","Save as…","Cancel"},"Preview");
            if(choice<0||choice>1)return;
            try{
                var next=new IslandPlate(data,area.getText());
                if(choice==1){
                    var fc=new JFileChooser();fc.setSelectedFile(new File("Camera.mshot"));
                    if(fc.showSaveDialog(frame)!=JFileChooser.APPROVE_OPTION)continue;
                    Files.writeString(fc.getSelectedFile().toPath(),next.source,StandardOpenOption.CREATE_NEW);
                }
                preview(next);return;
            }catch(IOException|IllegalArgumentException e){
                JOptionPane.showMessageDialog(frame,e.getMessage(),"Check camera or file",JOptionPane.WARNING_MESSAGE);
            }
        }
    }
    void key(String stroke,Runnable task){
        var root=frame.getRootPane();root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(stroke),stroke);
        root.getActionMap().put(stroke,new AbstractAction(){public void actionPerformed(ActionEvent e){task.run();}});
    }
    IslandLab(Runnable host){
        var root=panel(new BorderLayout(0,5),BG);root.setBorder(new EmptyBorder(12,16,10,16));
        var name=text("Breaking Free ",TEXT,24);name.setFont(new Font("Serif",Font.PLAIN,26));
        var menu=row(name,button("Open",()->files("Open")),button("Save record",()->files("gisland")),
                button("Inputs",()->files("gisle")),button("CSV",()->files("csv")),button("Cells",()->files("cells.csv")),button("Camera",()->files("Camera")),
                button("Edit shot",this::editShot),button("Inspect",this::inspect),button("Guide",this::guide));
        menu.setLayout(new FlowLayout(FlowLayout.LEFT,1,2));
        var title=panel(new BorderLayout(),BG);title.add(lbl);title.add(info,BorderLayout.EAST);
        var north=panel(new BorderLayout(0,10),BG);north.add(menu);north.add(title,BorderLayout.SOUTH);root.add(north,BorderLayout.NORTH);
        var body=panel(new GridLayout(1,2,10,0),BG);body.add(views[0]);body.add(views[1]);cards.add(body,"pair");cards.add(movie,"movie");root.add(cards);
        var stack=panel(new GridLayout(0,1,0,2),BG);
        var transport=panel(new BorderLayout(10,0),BG);
        transport.add(row(button("|◀",()->{pause();seek.setValue(0);}),play,speed),BorderLayout.WEST);
        seek.getAccessibleContext().setAccessibleName("Recording index");seek.setOpaque(true);seek.setBackground(PANEL);cut.setOpaque(true);cut.setBackground(PANEL);
        clock.setPreferredSize(new Dimension(218,22));transport.add(seek);transport.add(clock,BorderLayout.EAST);
        stack.add(transport);
        var swatch=new JPanel(){
            public void paintComponent(Graphics g){
                super.paintComponent(g);
                if(shot==null&&field.getSelectedIndex()>0&&field.getSelectedIndex()!=5)
                    for(int x=0;x<getWidth();x++){g.setColor(new Color(scale(x/(getWidth()-1.))));g.drawLine(x,0,x,getHeight());}
            }
        };
        swatch.setPreferredSize(new Dimension(86,12));swatch.setBackground(BG);
        cut.setPreferredSize(new Dimension(124,28));cut.getAccessibleContext().setAccessibleName("Section retained percent");
        light.setPreferredSize(new Dimension(104,28));light.setOpaque(true);light.setBackground(PANEL);
        light.getAccessibleContext().setAccessibleName("Illustrative light rotation in degrees");
        optics.setLayout(new FlowLayout(FlowLayout.LEFT,5,2));
        for(Component c:row(field,swatch,legend,text("Section",TEXT,13),axis,cut,button("All",()->cut.setValue(100)),
                text("Light °",TEXT,13),light,button("Reset view",this::reset)).getComponents())optics.add(c);
        stack.add(optics);
        stack.add(row(text("Pair",MINT,13),trial,text("Body",DIM,13),grid,text("Film",DIM,13),film,text("s",DIM,13),duration,
                text("Steps",DIM,13),count,text("Bath °C",TEXT,13),a,switchType,b,text("at step",DIM,13),fork,text("Rate ×",DIM,13),rate,text("Visc. ×",DIM,13),viscosity));
        var foot=panel(new BorderLayout(8,0),BG);foot.add(row(start,split,restore,cancel),BorderLayout.WEST);
        if(host!=null)foot.add(button("Studio",()->{pause();host.run();}),BorderLayout.EAST);
        foot.add(status);stack.add(foot);
        root.add(stack,BorderLayout.SOUTH);frame.setContentPane(root);
        seek.addChangeListener(e->{if(!quiet&&data!=null){pause();if(shot!=null)screen=shot.duration()*record()/1000;refresh();}});
        field.addActionListener(e->{refresh();swatch.repaint();});
        axis.addActionListener(e->refresh());cut.addChangeListener(e->refresh());light.addChangeListener(e->refresh());
        trial.addActionListener(e->{if(!quiet)draft(example(Trial.values()[trial.getSelectedIndex()]));});
        cards.addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){refresh();}});
        frame.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){cancel();pause();if(live==IslandLab.this)live=null;}});
        split.setToolTipText("Tilt, Reverse and Cool only. Resume A at the playhead. Only the new tilt or bath applies to B.");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        key("SPACE",this::play);key("alt SPACE",this::play);key("alt LEFT",()->seek.setValue(record()-1));key("alt RIGHT",()->seek.setValue(record()+1));
        key("alt UP",()->{if(data!=null&&shot==null){selected=min(views[0].m.count-1+(data.p.m()*data.p.m()),selected+1);refresh();}});
        key("alt DOWN",()->{if(shot==null){selected=max(-1,selected-1);refresh();}});
        for(var obj:new JComponent[]{field,trial,speed,axis})obj.setFocusable(true);
        trial.getAccessibleContext().setAccessibleName("New experiment");field.getAccessibleContext().setAccessibleName("Display quantity");
        speed.getAccessibleContext().setAccessibleName("Recorded speed");axis.getAccessibleContext().setAccessibleName("Cut axis");
        axis.setSelectedIndex(1);split.setEnabled(false);restore.setEnabled(false);
        frame.setMinimumSize(new Dimension(1140,650));
        var bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setSize(min(bounds.width,1360),min(bounds.height,820));frame.setLocationRelativeTo(null);
        cancel.setEnabled(false);draft(example(Trial.FIRST));frame.setVisible(true);run(false);
    }
    void guide(){
        pause();
        JOptionPane.showMessageDialog(frame,"""
            Four sides compares sealed A and accessible B. Press Play to rewind.
            The bath heats a plate with its own temperature field. The synthetic
            body can widen as a square. Film occupies the open area alongside.
            There is no wetting law. Material colours and lighting are illustrative.

            Choose a pair and Calculate. Body sets elements per axis (≥ 2).
            Film sets columns per axis (multiples of 6 from 12). Use 10–55 °C.
            Rate × scales release (0–4). Visc. × scales viscosity (0.5–2).
            Tilt and Reverse keep the bath constant. Set the B slope (−5° to +5°).
            Positive tilt slopes down along +x, rightward in the reset view.
            Cool, Tilt and Reverse support Branch B here. Pause before the end,
            edit the second input, then branch. Other draft edits are ignored.
            Parent swaps the last two pairs. Save any work you wish to keep.

            Drag to orbit, Shift-drag to pan, scroll to zoom. Cut by reference layer.
            Click a cell for a linked probe. Alt + Space plays. Alt + arrows step time or ID.
            p measures axial log set. Positive p shortens the unloaded vertical axis.
            Melt and withdrawn refer to initial active mass. Contact is a basal ratio.
            Lower origin tracks mass initially below 10 mm. Film solid is a bulk share.
            Numerical mixing can blur local origins even when totals agree.
            Plate, Open area and Release show columns with the footprint outlined.
            Release is the last coupling step average. Open area excludes obstacles.
            Colour endpoints saturate. Cells exports values even below 1 µm.
            Hover over the energy row for height, footprint and mechanical exchanges.

            Inputs writes .gisle for recalculation. Save record writes .gisland restarts.
            Camera previews a matching .mshot. Edit shot changes the camera text.
            Inspect returns at the held record. Reset view recentres and relights.
            ""","Breaking Free",JOptionPane.INFORMATION_MESSAGE);
    }
}
