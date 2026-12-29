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
import static org.gastronomica.research.PanRun.*;
import static org.gastronomica.research.PanView.*;
import static org.gastronomica.research.PanPlate.*;

/** Private Studio and standalone JDK instrument share the same controls, replay and rasterizer. */
@SuppressWarnings("serial")
public final class PanLab {
    static PanLab live;
    public static void open(Runnable host){
        if(live==null)live=new PanLab(host);
        live.frame.toFront();
    }
    public static void open(){
        open(null);
    }
    public static void close(){if(live!=null)live.frame.dispose();}
    public static void main(String[] args){SwingUtilities.invokeLater(PanLab::open);}
    final JFrame frame=new JFrame("Gastronomica     /     Material Lab    /    Into the pan    ·    XIV");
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
        b.addActionListener(e->r.run());b.setFocusable(true);return b;
    }
    static JTextField input(String s,int width){
        var b=new JTextField(width);b.getAccessibleContext().setAccessibleName(s);return b;
    }
    final JComboBox<String> trial=new JComboBox<>(new String[]{"Open outlet","Tilt","Reverse tilt","Cool","Reheat","Film freeze","Contact","Ports","Obstacle","Cold"});
    final JTextField grid=input("Body grid per axis",3),film=input("Film grid per axis",3),
            a=input("Starting bath temperature Celsius",4),b=input("Intervention",4),
            fork=input("Decision record",4),duration=input("Seconds",5),count=input("Intervals",4);
    final JLabel switchType=text("",MINT,14),status=text(" ",MINT,13),clock=text(" ",TEXT,16),legend=text(" ",DIM,13),
            info=text(" ",DIM,13),lbl=text(" ",TEXT,16);
    final JButton start=button("Calculate pair",()->run(false)),split=button("Branch B here",()->run(true)),
            cancel=button("Cancel",this::cancel),play=button("Play",this::play),
            restore=button("Parent",this::restoreParent);
    final JComboBox<String> field=new JComboBox<>(),axis=new JComboBox<>(new String[]{"X","Y","Z"}),
            speed=new JComboBox<>(new String[]{"0.02×","0.1×","1×","4×","12×","24×"});
    final JSlider seek=new JSlider(),cut=new JSlider(1,100,100);
    final CanvasView[] views={new CanvasView(0),new CanvasView(1)};
    final JPanel cards=panel(new CardLayout(),BG);
    final JLabel movie=new JLabel("",SwingConstants.CENTER);
    final Timer timer=new Timer(32,e->tick());
    SwingWorker<PanRun,Void> job;
    PanRun data,parent;
    PanPlate shot;
    double yaw=24,elev=31,zoom=1,panX,panY,screen;
    long lastTick;
    int selected=-1;
    boolean quiet;
    int record(){return seek.getValue();}
    void post(String s){status.setText(s);status.setToolTipText(s);}
    final JPanel optics=panel(new FlowLayout(),BG);
    void inspecting(boolean yes){
        speed.setEnabled(yes);
        for(Component c:optics.getComponents())c.setEnabled(yes);
        if(!yes)optics.repaint();
    }
    void draft(Plan p){
        boolean incline=p.trial()==Trial.TURN||p.trial()==Trial.REVERSE;
        split.setEnabled(job==null&&shot==null&&data!=null&&data.p.trial()==p.trial()&&p.branchable());
        switchType.setToolTipText(incline?"Bath held. Enter the new B tilt in degrees. Positive is downhill to the right at reset.":"Next bath temperature after this record");
        grid.setToolTipText("Body elements per axis, at least 2");
        film.setToolTipText("Film columns per axis, multiples of 4 from 8");
        fork.setToolTipText("Records count from zero. The intervention follows this record.");
        grid.setText(""+p.n());film.setText(""+p.m());a.setText(""+p.a());b.setText(""+p.b());fork.setText(""+p.fork());
        count.setText(""+p.steps());duration.setText(""+p.seconds());switchType.setText(incline?"Tilt °":"Then °C");
    }
    Plan plan(boolean branch){
        if(branch){
            var p=data.p;
            return new Plan(p.trial(),p.n(),p.steps(),p.seconds(),record(),p.a(),Double.parseDouble(b.getText()),p.m());
        }
        return new Plan(Trial.values()[trial.getSelectedIndex()],Integer.parseInt(grid.getText()),
                Integer.parseInt(count.getText()),Double.parseDouble(duration.getText()),
                Integer.parseInt(fork.getText()),Double.parseDouble(a.getText()),Double.parseDouble(b.getText()),Integer.parseInt(film.getText()));
    }
    void run(boolean branch){
        try{
            if(job!=null)return;
            if(branch && (data==null||record()>=data.last()||shot!=null||trial.getSelectedIndex()!=data.p.trial().ordinal()))
                throw new IllegalArgumentException("Choose the displayed experiment, seek before the end and set B");
            Plan q=plan(branch);PanRun old=data;
            begin(i->{var r=branch?PanRun.branch(old,q):new PanRun(q);r.calculate(q.steps(),i,null);return r;},q);
        }catch(Exception e){failure(e);}
    }
    interface Operation{PanRun go(IntConsumer tick)throws Exception;}
    void begin(Operation action,Plan spec){
        if(job!=null){post("Calculation in progress");return;}
        if(spec!=null)spec.guiBudget();
        pause();post("Working off screen. The previous recording stays available.");
        cancel.setEnabled(spec!=null);start.setEnabled(false);split.setEnabled(false);restore.setEnabled(false);
        job=new SwingWorker<>(){
            protected PanRun doInBackground()throws Exception{
                long begin=System.nanoTime();
                return action.go(i->{
                    if(isCancelled())throw new CancellationException();
                    if(spec!=null && i>0 && i%max(1,spec.steps()/80)==0){
                        double remaining=(System.nanoTime()-begin)*1e-9*(spec.steps()-i)/i;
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
    void display(PanRun r){
        pause();quiet=true;
        data=r;split.setEnabled(r.p.branchable());shot=null;selected=-1;screen=0;
        ((CardLayout)cards.getLayout()).show(cards,"pair");
        trial.setSelectedIndex(r.p.trial().ordinal());draft(r.p);inspecting(true);
        field.setModel(new DefaultComboBoxModel<>(fields(true)));
        speed.setSelectedIndex(4);
        seek.setMinimum(0);seek.setMaximum(r.last());seek.setValue(r.last());
        axis.setSelectedIndex(1);cut.setValue(100);
        for(CanvasView v:views)v.index=-1;
        quiet=false;reset();
        post("Full checkpoints   ·   "+hex(r.proof()).substring(0,16)+"   ·   save before replacing a pair. Parent swaps the last two pairs.");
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
    void reset(){yaw=24;elev=31;zoom=1;panX=panY=0;refresh();}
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
        legend.setText(colored?fmt("  %.0f to %.0f  ·  capped   ",m.lo,m.hi):field.getSelectedIndex()==0?"   Illustrative colour":"   Raw cells");
        info.setText("Synthetic   /   guided edge   /   ≥ 1 µm shown   /   "+(field.getSelectedIndex()==11?"lower half at start":"no wetting law"));
    }
    String trialLabel(Plan p){
        return trial.getItemAt(p.trial().ordinal())+"     ·     "+p.n()+"³ elements"+"   +   "+p.m()+"² film"+"     ·     recorded history";
    }
    class CanvasView extends JPanel {
        final int side;
        int index=-1,picked=-1,x,y;
        boolean dragged;
        PanView m;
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
            canvas.addMouseListener(controls);canvas.addMouseMotionListener(controls);canvas.addMouseWheelListener(controls);
        }
        void updateView(){
            if(index!=record()){index=record();m=new PanView(data.state(index,side));}
            var pose=new Pose(yaw,elev,zoom,panX,panY,field.getSelectedIndex(),axis.getSelectedIndex(),cut.getValue());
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
            var r=m.data.rig;
            audit.setText(fmt("Net heat %+.2f J    ·    film liquid %.2f mg    ·    %d / %d shown    ·    balance %.1g J",r.heat(),m.data.f.liquidMass()*1e6,m.shown,m.count,r.residual()));
            audit.setToolTipText(fmt("Body height %.3f mm     •     basal footprint %.2f mm²     •     tilt work %+.4g J     •     link loss %.4g J",
                    m.data.s.height()*1000,m.data.s.contact()*1e6,r.tiltWork(),r.linkLoss()));
        }
    }
    void files(String kind){
        if(job!=null||(!kind.equals("Open")&&data==null))return;
        pause();
        var fc=new JFileChooser();boolean opening=kind.equals("Open")||kind.equals("Camera");
        fc.setDialogTitle(opening?kind.equals("Camera")?"Open PAN-SHOT-1 camera":"Open .gpan to calculate or .gplate to inspect":"Choose a new file");
        if(!opening)fc.setSelectedFile(new File("Experiment."+kind));
        if((opening?fc.showOpenDialog(frame):fc.showSaveDialog(frame))!=JFileChooser.APPROVE_OPTION)return;
        Path p=fc.getSelectedFile().toPath();handle(kind,p);
    }
    void handle(String kind,Path file){
        try{
            if(kind.equals("Camera")){
                var c=new PanPlate(data,file);pause();split.setEnabled(false);inspecting(false);shot=c;screen=0;
                ((CardLayout)cards.getLayout()).show(cards,"movie");
                quiet=true;seek.setMaximum(1000);quiet=false;
                lbl.setText("Camera preview");legend.setText("Film clock");info.setText("Camera preview    /    Inspect to return to the records");showFrame();return;
            }
            if(kind.equals("Open")&&!file.toString().endsWith(".gplate")){
                Plan p=read(file);begin(i->{var r=new PanRun(p);r.calculate(p.steps(),i,null);return r;},p);return;
            }
            var r=data;int cellRecord=record();
            if(kind.equals("cells.csv")&&shot!=null)throw new IOException("Return to Inspect first");
            begin(i->{
                switch(kind){
                    case "Open"->{return load(file,true);}
                    case "gplate"->r.save(file);
                    case "gpan"->Files.writeString(file,r.p.text()+"\n",StandardOpenOption.CREATE_NEW);
                    case "csv"->table(r,file);
                    case "cells.csv"->cells(r,cellRecord,file);
                    default->throw new IllegalArgumentException("Format");
                }
                return null;
            },null);
        }catch(Exception e){failure(e);}
    }
    static void cells(PanRun r,int k,Path path)throws IOException{
        try(var w=Files.newBufferedWriter(path,StandardOpenOption.CREATE_NEW)){
            w.write("arm,record,region,id,x_m,y_m,z_m,T_C,compression_Pa,p,stiffness_Pa,mass_kg,liquid_kg,withdrawn_kg,volume_m3,film_depth_m,lower_label_kg,upper_label_kg,blocked,solid_depth_m,lower_frozen_kg,upper_frozen_kg\n");
            for(int side=0;side<2;side++){
                var m=new PanView(r.state(k,side));
                var s=m.data.s;var f=m.data.f;
                var volume=s.volume();
                String a=(side==0?"A":"B")+","+k+",";
                for(int i=0;i<m.count;i++){
                    V v=m.centre(i);
                    w.write(a+"body,"+i+","+v.x()+","+v.y()+","+v.z()+","+m.temp[i]+","+m.pressure[i]+","+m.plastic[i]+","+
                        s.stiffness(i)+","+s.cellMass(i)+","+s.mobileKg(i)+","+m.taken[i]*s.activeKg()+","+volume[i]+",,,,,,,\n");
                }
                for(int i=0;i<m.m*m.m;i++){
                    w.write(a+"film,"+i+","+f.x(i)+","+f.y(i)+","+f.height(i)*.5+","+
                        (f.mass(i)>0?Double.toString(f.temperature(i)):"")+",,,,"+f.mass(i)+","+f.liquidMass(i)+",,"+
                        f.height(i)*f.dx()*f.dx()+","+f.height(i)+","+f.origin0(i)+","+f.origin1(i)+","+f.blocked(i)+","+
                        f.thicknessSolid(i)+","+f.frozenOrigin0(i)+","+f.frozenOrigin1(i)+"\n");
                }
            }
        }
    }
    void key(String stroke,Runnable task){
        var root=frame.getRootPane();root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(stroke),stroke);
        root.getActionMap().put(stroke,new AbstractAction(){public void actionPerformed(ActionEvent e){task.run();}});
    }
    PanLab(Runnable host){
        var root=panel(new BorderLayout(0,5),BG);root.setBorder(new EmptyBorder(12,16,10,16));
        var name=text("Into the pan   ",TEXT,24);name.setFont(new Font("Serif",Font.PLAIN,26));
        var menu=row(name,button("Open",()->files("Open")),button("Save record",()->files("gplate")),
                button("Inputs",()->files("gpan")),button("CSV",()->files("csv")),button("Cells",()->files("cells.csv")),button("Camera",()->files("Camera")),
                button("Inspect",()->{if(shot!=null)display(data);}),button("Guide",this::guide));
        if(host!=null)menu.add(button("Studio",()->{pause();host.run();}));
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
        optics.setLayout(new FlowLayout(FlowLayout.LEFT,5,2));
        for(Component c:row(field,swatch,legend,text("Section",TEXT,13),axis,cut,button("All",()->cut.setValue(100)),
                button("Reset view",this::reset),text("Drag · Shift drag · Scroll",DIM,12)).getComponents())optics.add(c);
        stack.add(optics);
        stack.add(row(text("Pair",MINT,13),trial,text("Body",DIM,13),grid,text("Film",DIM,13),film,text("s",DIM,13),duration,
                text("Steps",DIM,13),count,text("Bath °C",TEXT,13),a,switchType,b,text("at step",DIM,13),fork,start));
        var foot=panel(new BorderLayout(8,0),BG);foot.add(row(split,restore,cancel),BorderLayout.WEST);foot.add(status);stack.add(foot);
        root.add(stack,BorderLayout.SOUTH);frame.setContentPane(root);
        seek.addChangeListener(e->{if(!quiet&&data!=null){pause();if(shot!=null)screen=shot.duration()*record()/1000;refresh();}});
        field.addActionListener(e->{refresh();swatch.repaint();});
        axis.addActionListener(e->refresh());cut.addChangeListener(e->refresh());
        trial.addActionListener(e->{if(!quiet)draft(example(Trial.values()[trial.getSelectedIndex()]));});
        cards.addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){refresh();}});
        frame.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){cancel();pause();if(live==PanLab.this)live=null;}});
        split.setToolTipText("Tilt, Reverse and Cool only. Resume A at the playhead. Only the new tilt or bath applies to B.");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        key("SPACE",this::play);key("alt LEFT",()->seek.setValue(record()-1));key("alt RIGHT",()->seek.setValue(record()+1));
        key("alt UP",()->{if(data!=null&&shot==null){selected=min(views[0].m.count-1+(data.p.m()*data.p.m()),selected+1);refresh();}});
        key("alt DOWN",()->{selected=max(-1,selected-1);refresh();});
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
            Open outlet compares sealed A and draining B. Press Play to rewind.
            The bath heats a finite plate. Its temperature follows the calculation.
            These are synthetic materials with guided geometry and no wetting law.
            The film touches a guided vertical face. Masked cells are hatched.

            Choose a pair and Calculate. Body sets elements per axis (≥ 2).
            Film sets columns per axis (multiples of 4 from 8). Use 10–55 °C.
            Tilt and Reverse keep the bath constant. Set the B slope (−5° to +5°).
            Positive tilt slopes down along +x, rightward in the reset view.
            Cool, Tilt and Reverse support Branch B here. Pause before the end,
            edit the second input, then branch. Other draft edits are ignored.
            Parent swaps the last two pairs. Save any work you wish to keep.

            Drag to orbit, Shift-drag to pan, scroll to zoom. Cut by reference layer.
            Click a cell for a linked probe. Space plays. Alt + arrows step time or ID.
            p measures axial log set. Positive p shortens the unloaded vertical axis.
            Melt and withdrawn refer to initial active mass. Contact is a basal ratio.
            Lower origin tracks mass initially below 10 mm. Film solid is a bulk share.
            Colour endpoints saturate. Cells exports all data, even below 1 µm.
            Hover over the energy row for height, footprint and mechanical exchanges.

            Inputs writes .gpan for recalculation. Save record writes .gplate restarts.
            Camera previews the matching .mshot on held states. Inspect returns.
            ""","Into the pan",JOptionPane.INFORMATION_MESSAGE);
    }
}
