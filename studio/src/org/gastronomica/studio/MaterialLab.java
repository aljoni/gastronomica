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
import static org.gastronomica.research.MaterialRun.*;
import static org.gastronomica.research.MaterialView.*;
import static org.gastronomica.research.MaterialPlate.*;

/** Private Studio and standalone JDK instrument share the same controls, replay and rasterizer. */
@SuppressWarnings("serial")
public final class MaterialLab {
    static MaterialLab live;
    public static void open(){
        if(live==null)live=new MaterialLab();
        live.frame.toFront();
    }
    public static void close(){if(live!=null)live.frame.dispose();}
    public static void main(String[] args){SwingUtilities.invokeLater(MaterialLab::open);}
    final JFrame frame=new JFrame("Gastronomica     /     Material Lab     ·     Lipids XII");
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
    final JComboBox<String> trial=new JComboBox<>(new String[]{"Heat a block","Press and release","Reverse a tilt","Release a column"});
    final JTextField grid=input("Resolution",3),a=input("Held input",4),b=input("Changed input",4),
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
    SwingWorker<MaterialRun,Void> job;
    MaterialRun data,parent;
    MaterialPlate shot;
    double yaw=32,elev=24,zoom=1,panX,panY,screen;
    long lastTick;
    int selected=-1;
    boolean quiet;
    int record(){return seek.getValue();}
    void post(String s){status.setText(s);status.setToolTipText(s);}
    void draft(Plan p){
        grid.setText(""+p.n());a.setText(""+p.a());b.setText(""+p.b());fork.setText(""+p.fork());
        count.setText(""+p.steps());duration.setText(""+p.seconds());switchType.setText(p.input()+"  "+p.units());
    }
    Plan plan(boolean branch){
        if(branch){
            var p=data.p;
            return new Plan(p.trial(),p.n(),p.steps(),p.seconds(),record(),p.a(),Double.parseDouble(b.getText()));
        }
        return new Plan(Trial.values()[trial.getSelectedIndex()],Integer.parseInt(grid.getText()),
                Integer.parseInt(count.getText()),Double.parseDouble(duration.getText()),
                Integer.parseInt(fork.getText()),Double.parseDouble(a.getText()),Double.parseDouble(b.getText()));
    }
    void run(boolean branch){
        try{
            if(job!=null)return;
            if(branch && (data==null||record()>=data.last()||shot!=null||trial.getSelectedIndex()!=data.p.trial().ordinal()))
                throw new IllegalArgumentException("Choose the displayed experiment, seek before the end and set B");
            Plan q=plan(branch);MaterialRun old=data;
            begin(i->{var r=branch?MaterialRun.branch(old,q):new MaterialRun(q);r.calculate(q.steps(),i,null);return r;},q);
        }catch(Exception e){failure(e);}
    }
    interface Operation{MaterialRun go(IntConsumer tick)throws Exception;}
    void begin(Operation action,Plan spec){
        if(job!=null){post("Calculation in progress");return;}
        if(spec!=null)spec.guiBudget();
        pause();post("Working off screen. The previous recording stays available.");
        cancel.setEnabled(spec!=null);start.setEnabled(false);split.setEnabled(false);restore.setEnabled(false);
        job=new SwingWorker<>(){
            protected MaterialRun doInBackground()throws Exception{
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
                finally{job=null;cancel.setEnabled(false);start.setEnabled(true);split.setEnabled(data!=null);restore.setEnabled(parent!=null);}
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
    void display(MaterialRun r){
        pause();quiet=true;
        data=r;shot=null;selected=-1;screen=0;
        ((CardLayout)cards.getLayout()).show(cards,"pair");
        trial.setSelectedIndex(r.p.trial().ordinal());draft(r.p);
        field.setModel(new DefaultComboBoxModel<>(fields(r.p.body())));
        speed.setSelectedIndex(r.p.body()?4:0);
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
    void reset(){yaw=32;elev=24;zoom=1;panX=panY=0;refresh();}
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
        boolean colored=field.getSelectedIndex()>0&&field.getSelectedIndex()<5;
        legend.setText(colored?fmt("  %.0f to %.0f  ·  capped   ",m.lo,m.hi):p.body()?"   5 mm grid":"   10 mm grid");
        info.setText(p.body()?"Synthetic   /   sliding base guide   /   trapped melt   /   no rupture":"Synthetic   /   no wetting   /   overlapping markers   /   impact uncertain");
    }
    String trialLabel(Plan p){
        return trial.getItemAt(p.trial().ordinal())+"    ·    "+(p.body()?p.n()+"³ elements":4*p.n()+" × "+2*p.n()+" × "+3*p.n()+" grid");
    }
    class CanvasView extends JPanel {
        final int side;
        int index=-1,x,y;
        boolean dragged;
        MaterialView m;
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
                    else {yaw+=dx*.44;elev=max(-90,min(90,elev+dy*.44));}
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
            if(index!=record()){index=record();m=new MaterialView(data.state(index,side));}
            var pose=new Pose(yaw,elev,zoom,panX,panY,field.getSelectedIndex(),axis.getSelectedIndex(),cut.getValue());
            int w=max(1,canvas.getWidth()),h=max(1,canvas.getHeight());
            if(!pose.equals(m.pose)||w!=m.w||h!=m.h)
                canvas.setIcon(new ImageIcon(m.render(w,h,pose)));
            desc.setText(caption(data.p,side));
            summary.setText(readout(m));summary.setToolTipText(summary.getText());
            detail.setText(m.details(selected));detail.setToolTipText(detail.getText());
            double kg=m.solid?m.data.s.mass():m.data.f.mass(),res=m.solid?m.data.s.residual():m.data.f.residual();
            audit.setText(fmt("%.3f g    ·    %d / %d shown    ·    %s Δ %.2g J",1000*kg,m.shown,m.count,m.solid?"energy":"thermal",res));
        }
    }
    void files(String kind){
        if(job!=null||(!kind.equals("Open")&&data==null))return;
        pause();
        var fc=new JFileChooser();boolean opening=kind.equals("Open")||kind.equals("Camera");
        fc.setDialogTitle(opening?kind.equals("Camera")?"Open MCAM-1 camera":"Open .gmat to calculate or .gtape to inspect":"Choose a new file");
        if(!opening)fc.setSelectedFile(new File("Experiment."+kind));
        if((opening?fc.showOpenDialog(frame):fc.showSaveDialog(frame))!=JFileChooser.APPROVE_OPTION)return;
        Path p=fc.getSelectedFile().toPath();handle(kind,p);
    }
    void handle(String kind,Path file){
        try{
            if(kind.equals("Camera")){
                var c=new MaterialPlate(data,file);pause();shot=c;screen=0;
                ((CardLayout)cards.getLayout()).show(cards,"movie");
                quiet=true;seek.setMaximum(1000);quiet=false;
                lbl.setText("Camera preview");legend.setText("Film clock");info.setText("Camera preview    /    Inspect to return to the records");showFrame();return;
            }
            if(kind.equals("Open")&&!file.toString().endsWith(".gtape")){
                Plan p=read(file);begin(i->{var r=new MaterialRun(p);r.calculate(p.steps(),i,null);return r;},p);return;
            }
            var r=data;int cellRecord=record();
            if(kind.equals("cells.csv")&&shot!=null)throw new IOException("Return to Inspect first");
            begin(i->{
                switch(kind){
                    case "Open"->{return load(file,true);}
                    case "gtape"->r.save(file);
                    case "gmat"->Files.writeString(file,r.p.text()+"\n",StandardOpenOption.CREATE_NEW);
                    case "csv"->table(r,file);
                    case "cells.csv"->cells(r,cellRecord,file);
                    default->throw new IllegalArgumentException("Format");
                }
                return null;
            },null);
        }catch(Exception e){failure(e);}
    }
    static void cells(MaterialRun r,int k,Path path)throws IOException{
        try(var w=Files.newBufferedWriter(path,StandardOpenOption.CREATE_NEW)){
            boolean solid=r.p.body();
            w.write("arm,record,index,x_m,y_m,z_m,T_C,"+(solid?"compression_Pa,liquid_fraction,volume_pct_reference":"incoming_gauge_Pa,origin,speed_m_s")+
                "\n");
            for(int side=0;side<2;side++){
                var m=new MaterialView(r.state(k,side));
                for(int i=0;i<m.count;i++){
                    V v=solid?m.centre(i):V.of(m.xyz,i);
                    w.write((side==0?"A":"B")+","+k+","+i+","+v.x()+","+v.y()+","+v.z()+","+m.temp[i]+","+m.pressure[i]+","+m.phase[i]+","+m.aux[i]+"\n");
                }
            }
        }
    }
    void key(String stroke,Runnable task){
        var root=frame.getRootPane();root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(stroke),stroke);
        root.getActionMap().put(stroke,new AbstractAction(){public void actionPerformed(ActionEvent e){task.run();}});
    }
    MaterialLab(){
        var root=panel(new BorderLayout(0,5),BG);root.setBorder(new EmptyBorder(12,16,10,16));
        var name=text("Material Lab   ",TEXT,24);name.setFont(new Font("Serif",Font.PLAIN,26));
        var menu=row(name,button("Lift XVIII",()->{pause();LiftLab.open();}),button("Bridge XVII",()->{pause();DoseLab.open();}),button("Slit XVI",()->{pause();GapLab.open();}),button("Island XV",()->{pause();IslandLab.open();}),button("Pan XIV",()->{pause();PanLab.open();}),button("Matter remembers",()->{pause();MemoryLab.open();}),button("Open",()->files("Open")),button("Save record",()->files("gtape")),
                button("Inputs",()->files("gmat")),button("CSV",()->files("csv")),button("Cells",()->files("cells.csv")),button("Camera",()->files("Camera")),
                button("Inspect",()->{if(shot!=null)display(data);}),button("Guide",this::guide));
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
                if(field.getSelectedIndex()>0&&field.getSelectedIndex()<5)
                    for(int x=0;x<getWidth();x++){g.setColor(new Color(scale(x/(getWidth()-1.))));g.drawLine(x,0,x,getHeight());}
            }
        };
        swatch.setPreferredSize(new Dimension(86,12));swatch.setBackground(BG);
        cut.setPreferredSize(new Dimension(124,28));cut.getAccessibleContext().setAccessibleName("Section retained percent");
        stack.add(row(field,swatch,legend,text("Section",TEXT,13),axis,cut,button("All",()->cut.setValue(100)),
                button("Reset view",this::reset),text("Drag · Shift drag · Scroll",DIM,12)));
        stack.add(row(text("New pair",MINT,13),trial,text("n",DIM,13),grid,text("Seconds",DIM,13),duration,
                text("Intervals",DIM,13),count,switchType,text("A",TEXT,14),a,text("B",MINT,14),b,text("at record",DIM,13),fork,start));
        var foot=panel(new BorderLayout(8,0),BG);foot.add(row(split,restore,cancel),BorderLayout.WEST);foot.add(status);stack.add(foot);
        root.add(stack,BorderLayout.SOUTH);frame.setContentPane(root);
        seek.addChangeListener(e->{if(!quiet&&data!=null){pause();if(shot!=null)screen=shot.duration()*record()/1000;refresh();}});
        field.addActionListener(e->{refresh();swatch.repaint();});
        axis.addActionListener(e->refresh());cut.addChangeListener(e->refresh());
        trial.addActionListener(e->{if(!quiet)draft(example(Trial.values()[trial.getSelectedIndex()]));});
        cards.addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){refresh();}});
        frame.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){cancel();pause();if(live==MaterialLab.this)live=null;}});
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        key("SPACE",this::play);key("alt LEFT",()->seek.setValue(record()-1));key("alt RIGHT",()->seek.setValue(record()+1));
        key("alt UP",()->{if(data!=null&&shot==null){selected=min(views[0].m.count-1,selected+1);refresh();}});
        key("alt DOWN",()->{selected=max(-1,selected-1);refresh();});
        for(var obj:new JComponent[]{field,trial,speed,axis})obj.setFocusable(true);
        trial.getAccessibleContext().setAccessibleName("New experiment");field.getAccessibleContext().setAccessibleName("Display quantity");
        speed.getAccessibleContext().setAccessibleName("Recorded speed");axis.getAccessibleContext().setAccessibleName("Cut axis");
        axis.setSelectedIndex(1);split.setEnabled(false);restore.setEnabled(false);
        frame.setMinimumSize(new Dimension(1120,610));
        var bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setSize(min(bounds.width,1360),min(bounds.height,820));frame.setLocationRelativeTo(null);
        draft(example(Trial.HEAT));frame.setVisible(true);run(false);
    }
    void guide(){
        pause();
        JOptionPane.showMessageDialog(frame,"""
            Pressure for liquid markers is the incoming grid sample. Impact is unresolved.
            The pair opens at the final record. Rewind and play both recordings.
            Drag to orbit. Shift-drag to pan. Scroll to zoom. Select a field, axis and section.
            Click an element or marker to read its ID on both sides. Option + up/down changes ID.
            Space plays or pauses. Option + left/right steps through records.

            Calculate pair uses the lower draft. A holds its input. B changes after the decision record.
            Heat varies base temperature. Press varies nominal top load at 15 °C.
            Tilt and column vary gravity angle, positive toward +x. Use even n ≥ 4 for liquids.
            To branch, seek before the end and edit B. Branch B here uses the loaded A prefix.
            Parent swaps the last two results. Save first to retain older studies.

            Save record writes full .gtape checkpoints. Inputs writes .gmat for recalculation.
            Open accepts both. Use new filenames. Camera opens a matching .mcam at film speed.
            Inspect returns to the scientific view. Surface colours are illustrative.
            These are synthetic calculations without independent physical validation.
            Melt stays inside the guided block. Liquid runs are separate. Heat, pressure and
            motion in them are approximate. Symbols are equal-volume markers, never droplets.
            ""","Material Lab    /    Getting started",JOptionPane.PLAIN_MESSAGE);
    }
}
