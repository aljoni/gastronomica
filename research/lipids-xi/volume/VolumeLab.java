package org.gastronomica.research;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.io.*;
import java.util.concurrent.CancellationException;

import static org.gastronomica.research.VolumeRun.*;
import static org.gastronomica.research.VolumePlate.*;
import static org.gastronomica.research.VolumeView.*;
import static java.lang.Math.*;

/** Standalone research instrument, also embeddable without a graphics engine dependency. */
@SuppressWarnings("serial")
public final class VolumeLab {
    static final Color PANEL=new Color(0x101f31),WELL=new Color(0x21354a);
    static VolumeLab live;
    public static void open(){
        if(live==null)live=new VolumeLab();
        live.frame.toFront();
    }
    public static void close(){if(live!=null)live.frame.dispose();}
    public static void main(String[] args){SwingUtilities.invokeLater(VolumeLab::open);}
    final JFrame frame=new JFrame("Gastronomica    /    Volume Lab     ·     Lipids XI");
    final JSlider time=bar("Recorded second",0,32,0),depth=bar("Layer",1,16,8),zoom=bar("Zoom",50,210,114);
    final JComboBox<String> field=list("Field",FIELDS),mode=list("View",MODES),
        axis=list("Axis","X","Y","Z"),speed=list("Speed","½×","1×","2×","4×","8×","12×"),
        setup=list("Experiment","Tilt & reverse","Heat & release");
    final JSpinner mesh=num(16,8,null,8),pitch=num(32,0,80,1),heading=num(32,0,359,1),
        turn=num(16,1,32,1),plate=num(48,32,48,1),start=num(32,31,44,1),pressure=num(90,0,120,5);
    final JLabel status=label(" ",13,ICE),stamp=label("00 s",16,GOLD),slice=label(" ",13,MUTED),cost=label(" ",13,ICE);
    final JTextArea note=copy(""),probe=copy("");
    final JCheckBox grid=new JCheckBox("Cells");
    final JButton play=button("Play",this::toggle),run=button("Calculate pair",this::calculate),cancel=button("Cancel",this::cancel);
    final JProgressBar progress=new JProgressBar(0,66);
    final JPanel operations=row();
    final CardLayout cards=new CardLayout();
    final JPanel card=panel(cards);
    final Canvas canvas=new Canvas();
    final Timer timer=new Timer(40,e->advance());
    VolumeRun data;
    SwingWorker<?,?> job;
    long clock;
    double cursor,yaw=-24,tilt=23;
    int cell=-1;
    VolumePlate shot;
    boolean screening;
    static JLabel label(String s,int size,Color color){
        var l=new JLabel(s);l.setForeground(color);l.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,size));return l;
    }
    static JPanel panel(LayoutManager layout){
        var p=new JPanel(layout);p.setOpaque(false);return p;
    }
    static JPanel row(Component... items){
        JPanel p=panel(new FlowLayout(FlowLayout.LEFT,7,3));
        for(Component c:items)p.add(c);
        return p;
    }
    static JButton button(String s,Runnable r){
        var b=new JButton(s);b.addActionListener(e->r.run());
        b.setForeground(WHITE);b.setBackground(WELL);
        b.setOpaque(true);b.setContentAreaFilled(false);
        b.setBorder(new EmptyBorder(7,10,7,10));
        b.addFocusListener(new FocusAdapter(){
            public void focusGained(FocusEvent e){b.setBackground(new Color(0x27625e));}
            public void focusLost(FocusEvent e){b.setBackground(WELL);}
        });
        return b;
    }
    static JTextArea copy(String s){
        var a=new JTextArea(s,1,18);a.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,13));
        a.setOpaque(false);a.setForeground(MUTED);a.setEditable(false);a.setLineWrap(true);a.setWrapStyleWord(true);
        return a;
    }
    static JComboBox<String> list(String name,String... options){
        var c=new JComboBox<>(options);c.getAccessibleContext().setAccessibleName(name);return c;
    }
    static JSlider bar(String s,int lo,int hi,int now){
        var t=new JSlider(lo,hi,now);t.setOpaque(false);t.getAccessibleContext().setAccessibleName(s);return t;
    }
    static JSpinner num(int val,int lo,Integer hi,int step){
        return new JSpinner(new SpinnerNumberModel(Integer.valueOf(val),Integer.valueOf(lo),hi,Integer.valueOf(step)));
    }
    static JPanel group(Object... pairs){
        var p=panel(new GridLayout(0,2,3,5));
        for(int i=0;i<pairs.length;i+=2){
            String s=(String)pairs[i];var f=(JComponent)pairs[i+1];
            f.getAccessibleContext().setAccessibleName(s);
            var t=label(s,13,WHITE);t.setLabelFor(f);p.add(t);p.add(f);
        }
        return p;
    }
    void keybind(String key,Runnable action){
        var p=frame.getRootPane();p.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),key);
        p.getActionMap().put(key,new AbstractAction(){public void actionPerformed(ActionEvent e){action.run();}});
    }
    VolumeLab(){
        var main=new JPanel(new BorderLayout(8,6));main.setBackground(INK);
        main.setBorder(new EmptyBorder(10,12,10,12));
        frame.setContentPane(main);
        var header=panel(new BorderLayout());
        header.add(row(label("Gastronomica",24,WHITE),label("  VOLUME LAB    /    XI",14,GOLD)),BorderLayout.WEST);
        header.add(row(button("Open",()->file(0)),button("Save as",()->file(1)),button("Totals",()->file(2)),
            button("Cells CSV",()->file(3)),button("Shot",()->file(4)),button("4K",()->file(5)),button("Guide",this::help)),BorderLayout.EAST);
        main.add(header,BorderLayout.NORTH);
        var centre=panel(new BorderLayout());
        axis.setSelectedIndex(2);speed.setSelectedIndex(3);grid.setOpaque(false);grid.setForeground(MUTED);
        zoom.setPreferredSize(new Dimension(92,24));depth.setPreferredSize(new Dimension(136,24));
        var nav=panel(new GridLayout(0,1));
        nav.add(row(mode,field,grid,label("Zoom",12,MUTED),zoom,button("Home",()->{yaw=-24;tilt=23;zoom.setValue(114);cell=-1;refresh();})));
        nav.add(row(label("Section",13,MUTED),axis,depth,slice,button("−",()->depth.setValue(depth.getValue()-1)),
            button("+",()->depth.setValue(depth.getValue()+1)),button("Clear probe",()->{cell=-1;refresh();})));
        centre.add(nav,BorderLayout.NORTH);centre.add(canvas);
        var floor=panel(new BorderLayout());floor.add(time);
        var cmd=row(button("Rewind",()->seek(0)),button("−1 s",()->seek(time.getValue()-1)),play,button("+1 s",()->seek(time.getValue()+1)),
            speed,stamp,button("Inspect",()->{stop();screening=false;refresh();}),button("Preview",this::preview));
        floor.add(cmd,BorderLayout.SOUTH);centre.add(floor,BorderLayout.SOUTH);
        main.add(centre);
        card.add(group("Incline  °",pitch,"Heading  °",heading,"Reverse  s",turn,"Base  °C",plate,"Start  °C",start),"tilt");
        var sourcePanel=panel(new BorderLayout(0,10));
        sourcePanel.add(group("Supply  Pa",pressure),BorderLayout.NORTH);
        var fixed=copy("Source 30 °C, bath 42 °C\nReceiver    32 °C initially\nBase    48 °C    /    Level\nValve access    0.22 per second\nFlow needs a pressure drop.");
        fixed.setRows(5);sourcePanel.add(fixed);
        card.add(sourcePanel,"source");
        var side=new JPanel(new GridBagLayout()){
            @Override public Dimension getPreferredSize(){var z=super.getPreferredSize();z.width=262;return z;}
        };side.setOpaque(false);side.setBorder(new EmptyBorder(8,12,8,10));
        var gc=new GridBagConstraints();gc.weightx=1;gc.fill=GridBagConstraints.HORIZONTAL;gc.gridx=0;
        gc.insets=new Insets(0,0,9,0);
        operations.add(run);operations.add(cancel);cancel.setEnabled(false);
        probe.setRows(7);probe.setForeground(WHITE);note.setRows(5);
        for(Component c:new Component[]{label("01    /    NEW CALCULATION",13,GOLD),setup,group("Cells / edge",mesh),
            card,cost,operations,progress,note,label("02    /    CELL INSPECTOR",13,GOLD),probe})side.add(c,gc);
        gc.weighty=1;side.add(Box.createGlue(),gc);
        var scroll=new JScrollPane(side,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);scroll.setBorder(null);scroll.getViewport().setBackground(PANEL);
        scroll.getVerticalScrollBar().setUnitIncrement(12);scroll.setPreferredSize(new Dimension(311,450));main.add(scroll,BorderLayout.EAST);
        status.setPreferredSize(new Dimension(1,24));main.add(status,BorderLayout.SOUTH);
        setup.addActionListener(e->setupChanged());mesh.addChangeListener(e->estimate());
        time.addChangeListener(e->{if(!fromClock){stop();screening=false;}refresh();});
        depth.addChangeListener(e->{cell=-1;refresh();});zoom.addChangeListener(e->refresh());
        for(var box:new JComboBox<?>[]{mode,field,axis})box.addActionListener(e->{screening=false;cell=-1;refresh();});
        grid.addActionListener(e->refresh());
        keybind("SPACE",this::toggle);keybind("alt LEFT",()->seek(time.getValue()-1));keybind("alt RIGHT",()->seek(time.getValue()+1));
        keybind("alt UP",()->depth.setValue(depth.getValue()+1));keybind("alt DOWN",()->depth.setValue(depth.getValue()-1));
        keybind("alt R",this::calculate);keybind("ESCAPE",this::cancel);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){stop();cancel();if(live==VolumeLab.this)live=null;}});
        var screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setMinimumSize(new Dimension(min(1030,screen.width),min(620,screen.height)));
        frame.setSize(min(1370,screen.width),min(850,screen.height));frame.setLocationRelativeTo(null);
        setupChanged();frame.setVisible(true);begin(new Input(VolumeRun.tilt(16),""));
    }
    void setupChanged(){
        boolean feed=setup.getSelectedIndex()==1;
        cards.show(card,feed?"source":"tilt");
        note.setText(feed?"Heat a synthetic 260 mg source. Compare a closed supply with a pressure valve. Top ports admit liquid into a 32 mm porous cube. No refreezing.":
            "Tilt a 32 mm porous cube containing two deposits of the same oil. Reverse B and hold A. Both exchange heat at the base. No bare pan or free surface.");
        estimate();
    }
    void estimate(){
        try{cost.setText(fmt("Pair budget   ≈ %d MiB",VolumeRun.tilt((int)mesh.getValue()).bytes()>>20));}
        catch(RuntimeException x){cost.setText("Choose a multiple of eight");}
    }
    void help(){
        stop();
        JOptionPane.showMessageDialog(frame,"""
             1    Choose Tilt & reverse or Heat & release. Calculate pair applies new settings.
                   The previous result remains until a new calculation succeeds. Save it before switching.
             2    Drag to orbit. Use the wheel to zoom. Click to probe. Arrow keys on the view
                   orbit it. In Slice, use the arrows to select cells and Option/Alt + up or down
                   to step through layers. Space toggles playback. Option/Alt + left or right seeks.
             3    Compare the same one-second records. A held and B reversed are simultaneous.
                   The source experiment instead compares closed and open pressure settings.
                   Inspect leaves shot playback. Load a GCAM file using Shot, then Preview.
                   4K saves the current shot frame, or a comparison with the inspection camera.
             4    Save as writes the calculated protocol with a verification digest. Open reruns it.
                   Totals exports both histories. Cells CSV exports both grids at the selected second.

             A and B in the field menu refer to oil origins, independent of the comparison panes.
             Flux is instantaneous through the upper cell face. Contact is a basal occupation proxy.
             Trace and detail scales saturate at their printed limits. Read exact values with a probe.
             Colours mix along viewing rays. Choose Slice for quantitative colours. Amber is illustrative.
             No measured uncertainty or physical validation. Permeability and release are hypotheses.
             ""","Volume Lab     /     Reading the evidence",JOptionPane.PLAIN_MESSAGE);
    }
    boolean fromClock;
    void seek(int s){stop();screening=false;time.setValue(s);refresh();}
    void stop(){timer.stop();play.setText("Play");}
    void toggle(){
        if(timer.isRunning()){stop();return;}
        if(data==null)return;
        if(screening){if(cursor>=shot.length())cursor=0;}
        else cursor=time.getValue()==32?0:time.getValue();
        clock=System.nanoTime();timer.start();play.setText("Pause");advance();
    }
    void preview(){
        if(shot==null){file(4);return;}
        if(data==null)return;
        stop();screening=true;cursor=0;toggle();
    }
    void advance(){
        if(!timer.isRunning())return;
        long now=System.nanoTime();
        double rate=screening?1:new double[]{.5,1,2,4,8,12}[speed.getSelectedIndex()];
        double end=screening?shot.length():32;
        cursor=min(end,cursor+rate*(now-clock)*1.e-9);clock=now;
        fromClock=true;
        try{time.setValue(screening?shot.at(cursor).second():(int)cursor);}finally{fromClock=false;}
        if(cursor>=end)stop();
        refresh();
    }
    int value(JSpinner input)throws java.text.ParseException{
        input.commitEdit();return (int)input.getValue();
    }
    void calculate(){
        if(job!=null)return;
        try{
            int n=value(mesh);
            var p=setup.getSelectedIndex()==1?source(n,value(pressure)):
                new Project(n,value(pitch),value(heading),value(turn),value(plate),value(start),-1);
            begin(new Input(p,""));
        }catch(Exception x){issue(x);}
    }
    void issue(Throwable t){
        status.setText("Stopped    /    "+t.getMessage());
        JOptionPane.showMessageDialog(frame,t.getMessage(),"Could not finish",JOptionPane.WARNING_MESSAGE);
    }
    void cancel(){if(job!=null)job.cancel(true);}
    void busy(boolean running){
        run.setEnabled(!running);cancel.setEnabled(running);
        if(!running)job=null;
    }
    void begin(Input input){
        if(job!=null)return;
        long want=input.spec().bytes();
        if(data!=null)want=Math.addExact(want,data.project.bytes()-(64L<<20));
        if(want>Runtime.getRuntime().maxMemory()){
            issue(new IOException("Both histories need about "+(want>>20)+" MiB. Save, reduce the mesh or run Column headlessly."));return;
        }
        stop();status.setText("Calculating new pair    /    Any visible records belong to the previous run");
        busy(true);progress.setValue(0);
        job=new SwingWorker<VolumeRun,Integer>(){
            protected VolumeRun doInBackground()throws Exception{return new VolumeRun(input,i->publish(i));}
            protected void process(java.util.List<Integer> l){if(job==this)progress.setValue(l.getLast());}
            protected void done(){
                if(job!=this)return;
                busy(false);
                try{
                    var pair=get();stop();screening=false;shot=null;
                    Project p=pair.project;
                    data=pair;
                    mesh.setValue(p.n());setup.setSelectedIndex(p.feed()?1:0);
                    if(p.feed())pressure.setValue(p.pressure());
                    else {pitch.setValue(p.tilt());heading.setValue(p.heading());turn.setValue(p.turn());
                          plate.setValue(p.bath());start.setValue(p.start());}
                    progress.setValue(66);cell=-1;
                    if(p.feed()){yaw=-15;tilt=18;zoom.setValue(118);}
                    mode.setSelectedIndex(p.feed()?1:0);axis.setSelectedIndex(p.feed()?1:2);field.setSelectedIndex(p.feed()?6:0);
                    depth.setMaximum(p.n());depth.setValue(p.n()/2);seek(p.feed()?32:0);
                    status.setText((input.proof().isEmpty()?"Computed":"Verified replay")+"    ·    "+pair.proof.substring(0,14)+
                        "    /    Drag to orbit    ·    Wheel to zoom    ·    Click to probe    ·    1 s records");
                }catch(CancellationException x){status.setText("Cancelled    /    Previous records retained");}
                catch(Exception x){issue(x.getCause()==null?x:x.getCause());}
            }
        };
        job.execute();
    }
    void file(int action){
        if(job!=null||data==null&&action!=0)return;
        stop();
        var fc=new JFileChooser();boolean read=action==0||action==4;
        if(!read)fc.setSelectedFile(new File(new String[]{"","Pair.gvol","Histories.csv","Cells.csv","","Section.png"}[action]));
        if((read?fc.showOpenDialog(frame):fc.showSaveDialog(frame))!=JFileChooser.APPROVE_OPTION)return;
        Path path=fc.getSelectedFile().toPath();
        try{
            if(action==0){begin(load(path));return;}
            if(action==4){shot=new VolumePlate(path);preview();status.setText("Shot preview    /    Presentation seconds at 1×    ·    Inspect to leave");return;}
            if(Files.exists(path))throw new IOException("Choose a new file. Existing records are protected.");
            int sec=time.getValue();Shot pose=screening?shot.at(cursor):new Shot(0,sec,yaw,tilt,zoom.getValue()*.01,
                mode.getSelectedIndex(),field.getSelectedIndex(),axis.getSelectedIndex(),(depth.getValue()-1.)/(data.project.n()-1),2,
                data.project.feed()?"Heating and release":"Two histories of the same oil");
            busy(true);status.setText("Writing    /    "+path.getFileName());
            final VolumeRun record=data;
            job=new SwingWorker<Void,Void>(){
                protected Void doInBackground()throws Exception{
                    Path folder=Files.createTempDirectory(path.toAbsolutePath().getParent(),".volume-");
                    Path staged=folder.resolve("export");
                    try{
                        if(action==1)record.save(staged);
                        if(action==2)record.export(staged);
                        if(action==3)record.cells(staged,sec);
                        if(action==5&&!ImageIO.write(still(record,pose,2),"png",staged.toFile()))throw new IOException("PNG encoder");
                        if(!isCancelled())Files.move(staged,path);
                    }finally{Files.deleteIfExists(staged);Files.deleteIfExists(folder);}
                    return null;
                }
                protected void done(){
                    busy(false);
                    try{get();status.setText("Saved    /    "+path);}
                    catch(CancellationException x){status.setText("Export interrupted    /    Check destination");}
                    catch(Exception x){issue(x.getCause()==null?x:x.getCause());}
                }
            };
            job.execute();
        }catch(Exception x){issue(x);}
    }
    Camera pose(){
        return new Camera(yaw,tilt,zoom.getValue()*.01,axis.getSelectedIndex(),depth.getValue()-1,
            mode.getSelectedIndex(),grid.isSelected(),cell);
    }
    void refresh(){
        int sec=time.getValue();stamp.setText(fmt("%02d s",sec));slice.setText(depth.getValue()+" / "+depth.getMaximum());
        if(data==null)return;
        StringBuilder b=new StringBuilder();
        if(screening)b.append(fmt("Shot    %.2f s\nRecorded    %d s\nInspect exits preview",cursor,sec));
        else if(cell<0)b.append("Select the volume to sample the strongest ray contributor. Select Slice to read any cell.\n\nModel quantities only. No physical validation.");
        else{
            int n=data.project.n();
            b.append(fmt("X %d    Y %d    Z %d   /   %d³\n",1+cell%n,1+cell/n%n,1+cell/n/n,n));
            for(int k=0;k<2;k++){
                var f=data.frames[k][sec];
                b.append(fmt("%s    %.3f °C     %.3f Pa\n%.4f mg    %.3f%% full\n",k==0?"A":"B",f.t()[cell],120*f.s(cell),f.amountMg(cell),100*f.s(cell)));
                var v=canvas.values(f,k);
                b.append(Double.isFinite(v.values()[cell])?fmt("%s   %.4g\n",FIELDS[field.getSelectedIndex()],v.values()[cell]):"Field unavailable here\n");
            }
        }
        probe.setText(b.toString().strip());canvas.repaint();
    }
    final class Canvas extends JPanel {
        Point drag;boolean moved;
        final VolumeRun.Frame[] prior=new VolumeRun.Frame[2];
        final int[] which={-1,-1};
        final Grid[] cached=new Grid[2];
        Grid values(VolumeRun.Frame f,int k){
            int j=field.getSelectedIndex();
            if(f!=prior[k]||j!=which[k]){cached[k]=f.grid(j);prior[k]=f;which[k]=j;}
            return cached[k];
        }
        int vw(){return getWidth()/2-9;}
        int vh(){return max(1,getHeight()-146);}
        Canvas(){
            setOpaque(false);setFocusable(true);
            getAccessibleContext().setAccessibleName("Paired volume. Drag or arrows to orbit. Use Slice and arrows for cells.");
            var mouse=new MouseAdapter(){
                public void mousePressed(MouseEvent e){requestFocusInWindow();drag=e.getPoint();moved=false;}
                public void mouseDragged(MouseEvent e){
                    if(screening||drag==null||mode.getSelectedIndex()==SLICE)return;
                    yaw+=(e.getX()-drag.x)*.5;tilt=clamp(tilt+(e.getY()-drag.y)*.4,-89,89);
                    moved=true;drag=e.getPoint();repaint();
                }
                public void mouseWheelMoved(MouseWheelEvent e){if(!screening)zoom.setValue(zoom.getValue()-4*e.getWheelRotation());}
                public void mouseReleased(MouseEvent e){
                    if(moved||data==null||screening)return;
                    int k=e.getX()<getWidth()/2?0:1;
                    cell=pick(vw(),vh(),values(data.frames[k][time.getValue()],k),pose(),e.getX()-k*(vw()+16),e.getY()-42);
                    refresh();
                }
            };
            addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
            addKeyListener(new KeyAdapter(){public void keyPressed(KeyEvent e){
                if(data==null||screening||e.isAltDown())return;
                int u=(e.getKeyCode()==39?1:0)-(e.getKeyCode()==37?1:0),v=(e.getKeyCode()==38?1:0)-(e.getKeyCode()==40?1:0);
                if(u==0&&v==0)return;
                if(mode.getSelectedIndex()!=SLICE){yaw+=u*5;tilt=clamp(tilt+v*5,-89,89);}
                else{
                    int n=data.project.n(),j=axis.getSelectedIndex(),d=depth.getValue()-1;
                    int p=j==0?n:1,q=j==2?n:n*n,r=j==0?1:j==1?n:n*n;
                    cell=r*d+p*clamp((cell<0?n/2:cell/p%n)+u,0,n-1)+q*clamp((cell<0?n/2:cell/q%n)+v,0,n-1);
                }
                refresh();
            }});
        }
        protected void paintComponent(Graphics source){
            super.paintComponent(source);var g=(Graphics2D)source.create();
            try{
                hints(g);
                if(data==null){display(g,job==null?"Calculate a pair":"Preparing both histories…",30,140,34,550);return;}
                if(screening){
                    double s=min(getWidth()/1920.,getHeight()/1080.);
                    g.translate((getWidth()-1920*s)/2,(getHeight()-1080*s)/2);g.scale(s,s);draw(g,data,shot.at(cursor));return;
                }
                int w=vw(),h=vh(),sec=time.getValue();var p=data.project;
                for(int k=0;k<2;k++){
                    var f=data.frames[k][sec];int x=k*(w+16);
                    text(g,(k==0?"A     ":"B     ")+p.label(k),x+7,26,18,k==0?ICE:GOLD);
                    text(g,p.n()+"³",x+w-50,26,15,MUTED);
                    VolumeView.paint(g,x,42,w,h,values(f,k),pose());
                    float size=min(15f,w/25f);
                    if(!p.feed()){
                        text(g,fmt("Centre   %.2f, %.2f, %.2f mm",f.book().xM()*1e3,f.book().yM()*1e3,f.book().zM()*1e3),x+8,h+67,(int)size,WHITE);
                        text(g,fmt("%.1f mm² proxy    ·    %+.3f J base heat",f.book().contactM2()*1e6,f.book().bathJ()),x+8,h+90,(int)size,MUTED);
                    }else{
                        var d=f.donor();
                        text(g,fmt("Held   %.1f solid  +  %.1f liquid mg",d.donorSolid()*1e6,d.donorLiquid()*1e6),x+8,h+67,(int)size,WHITE);
                        text(g,fmt("%.1f mg out    ·    %.1f mg below centre",d.released()*1e6,d.underHalf()*1e6),x+8,h+90,(int)size,MUTED);
                    }
                }
                var k=(Graphics2D)g.create();
                k.translate(4,h+129);k.scale(.57,.57);VolumePlate.key(k,0,0,field.getSelectedIndex(),mode.getSelectedIndex(),292);k.dispose();
                text(g,screening?"": "Porous model   /   unvalidated",getWidth()-211,h+128,13,GOLD);
                if(hasFocus()){g.setColor(ICE);g.drawRect(0,0,getWidth()-1,getHeight()-1);}
            }finally{g.dispose();}
        }
    }
}
