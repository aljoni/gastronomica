package org.gastronomica.research;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.swing.*;
import static org.gastronomica.research.GapRun.*;
import static org.gastronomica.research.GapView.*;
import static java.lang.Math.*;

@SuppressWarnings("serial")
public final class GapLab extends JPanel {
    private static JFrame window;
    private static GapLab live;
    public static void main(String[] args){SwingUtilities.invokeLater(GapLab::open);}
    public static void open(){open(null);}
    public static void open(Runnable back){
        if(window==null){
            window=new JFrame("Gastronomica    /    Beneath the Surface    •    XVI");
            live=new GapLab(back);
            window.setContentPane(live);window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            window.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){
                if(e.getWindow()==window){live.cancel();live=null;window=null;}
            }});
            Rectangle b=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            window.setSize(min(b.width,1400),min(b.height,895));
            window.setLocationRelativeTo(null);
        }
        window.setVisible(true);window.toFront();
    }
    public static void close(){if(window!=null)window.dispose();}

    static final String HELP="""
        Full channel from the start. Inspect a 20 mm strip through a clear diagnostic base.
        The two rails can support the load while the centre remains flooded.
        A pressure cut leaves wet ports. No spontaneous entry, freezing or butter prediction.

        Header    SLIT1   cells   stop gap (m)   taper rise (m)   viscosity (Pa s)
                       thermal slope (1/K)   initial lift (m)   substeps per tick
        Each row ends at the given tick. 20 ticks = 1 second.
        end tick    left Pa    right Pa    angle °    belt m/s    extra N    base °C    FREE or normal m/s

        New run starts at zero. Branch keeps everything before the cursor unchanged.
        At tick 240 change the last left pressure from 0 to 600. Compare at 18 seconds.
        Save the original journal before closing. New files only. Open verifies full replay.
        Drag to rotate, scroll to zoom. The white line selects one axial slice.
        """;
    Journal current,parent;
    final JSlider time=new JSlider(0,0),cell=new JSlider(0,63,20);
    final JComboBox<Mode> mode=new JComboBox<>(Mode.values());
    final JComboBox<Map> field=new JComboBox<>(Map.values());
    final JComboBox<String> speed=new JComboBox<>(new String[]{"¼×","1×","4×","12×"});
    final JLabel status=new JLabel("Preparing the pressure pulse…"),probe=new JLabel(" ");
    final JCheckBox compare=new JCheckBox("Previous");
    final JButton play=new JButton("Play");
    final Timer clock=new Timer(50,e->next());
    final Screen screen=new Screen();
    final JProgressBar progress=new JProgressBar();
    volatile SwingWorker<?,?> task;
    double yaw=-28,pitch=28,zoom=1,phase;
    String shot;
    List<GapPlate.Key> shotKeys;
    int shotFrame;
    boolean directing;

    class Screen extends JPanel {
        int x,y;
        Screen(){
            MouseAdapter a=new MouseAdapter(){
                public void mousePressed(MouseEvent e){x=e.getX();y=e.getY();}
                public void mouseDragged(MouseEvent e){
                    yaw=max(-55,min(55,yaw+(e.getX()-x)*.25));pitch=max(8,min(78,pitch+(y-e.getY())*.25));
                    x=e.getX();y=e.getY();repaint();
                }
                public void mouseWheelMoved(MouseWheelEvent e){zoom=max(.5,min(1.8,zoom-.05*e.getPreciseWheelRotation()));repaint();}
            };
            addMouseListener(a);addMouseMotionListener(a);addMouseWheelListener(a);
            setBackground(new Color(0x071122));
            getAccessibleContext().setAccessibleName("Diagnostic section and pressure profile. Full slice data available in Export.");
        }
        void panel(Graphics g,Journal j,int w,int x,String tag){
            int t=min(time.getValue(),j.end());
            Graphics2D a=(Graphics2D)g.create(x,0,w,getHeight());
            String note=tag+"     /     tick "+t+"     •     Select a slice below or export all observations.";
            Camera camera=new Camera((Mode)mode.getSelectedItem(),(Map)field.getSelectedItem(),yaw,pitch,zoom,cell.getValue());
            if(directing){
                var key=GapPlate.at(shotKeys,shotFrame);
                note=key.caption();camera=key.camera();t=key.tick();
            }
            GapView.paint(a,w,getHeight(),j,t,camera,note);
            a.dispose();
        }
        protected void paintComponent(Graphics g){
            super.paintComponent(g);
            if(current==null)return;
            boolean both=!directing&&compare.isSelected()&&compatible();
            int w=both?getWidth()/2:getWidth();
            panel(g,current,w,0,"Current");
            if(both)panel(g,parent,w,w,"Previous");
        }
    }
    boolean compatible(){return parent!=null && current!=null && parent.plan().rig().equals(current.plan().rig())&&parent.end()==current.end();}
    void refresh(){
        if(current==null)return;
        int t=time.getValue(),i=cell.getValue();
        var s=current.s(t);
        var a=sample(current,t)[i];
        probe.setText(fmt("Tick %d    •    slice %d    •    %.1f µm    •    %.2f °C    •    %.1f Pa    •    %.3f µL/s    •    %.2f%% left    •    %.4f J from base",t,i,a.gap(),a.temp(),a.p(),a.flow(),a.fraction(),s.sums().heating()));
        screen.repaint();
    }
    void stop(){clock.stop();play.setText("Play");directing=false;screen.repaint();}
    void next(){
        if(directing){
            shotFrame+=3;
            if(shotFrame>=shotKeys.getLast().frame()){stop();return;}
            var key=GapPlate.at(shotKeys,shotFrame);
            cell.setValue(key.camera().cell());time.setValue(key.tick());screen.repaint();return;
        }
        phase+=new double[]{.25,1,4,12}[speed.getSelectedIndex()];
        int t=min(time.getMaximum(),time.getValue()+(int)phase);phase-=(int)phase;
        time.setValue(t);if(t==time.getMaximum())stop();
    }
    void toggle(){
        if(current==null)return;
        if(clock.isRunning()){stop();return;}
        if(time.getValue()==time.getMaximum())time.setValue(0);
        phase=0;play.setText("Pause");clock.start();
    }
    void cancel(){
        stop();
        SwingWorker<?,?> active=task;
        if(active==null)return;
        task=null;
        active.cancel(true);
        progress.setValue(0);
        status.setText("Cancelled. Completed records retained.");
    }
    void showJournal(Journal j,int fork){
        stop();parent=current;current=null;
        time.setMaximum(j.end());time.setValue(fork);
        cell.setMaximum(j.plan().rig().n()-1);if(fork==0)cell.setValue(j.plan().rig().n()/3);
        current=j;shot=null;compare.setEnabled(compatible());compare.setSelected(fork>0&&compatible());
        status.setText("Verified  •  "+j.end()+" ticks   /   local origins subject to grid mixing");
        refresh();
    }
    <T> void submit(Callable<T> work,Consumer<T> done){
        if(task!=null){status.setText("Busy. Cancel or wait.");return;}
        stop();progress.setValue(0);status.setText("Working…   Existing record retained");
        SwingWorker<T,Void> w=new SwingWorker<>(){
            protected T doInBackground()throws Exception{return work.call();}
            protected void done(){
                if(task!=this)return;
                task=null;
                try{T result=get();status.setText("Completed");progress.setValue(100);done.accept(result);}
                catch(CancellationException e){status.setText("Cancelled. Last completed history retained.");}
                catch(Exception e){error(e.getCause()==null?e:e.getCause());}
            }
        };
        task=w;w.execute();
    }
    void error(Throwable e){status.setText("Stopped    /    "+e.getMessage());}
    void calculate(String text,boolean branch){
        var p=parse(text);int fork=branch?time.getValue():0;
        Journal base=branch?current:null;
        submit(()->GapRun.run(p,base,fork,p.last(),k->{
            if(k%max(1,p.last()/100)==0)SwingUtilities.invokeLater(()->progress.setValue((int)(100L*k/p.last())));
        }),j->showJournal(j,fork));
    }
    static JPanel row(Component... children){
        JPanel r=new JPanel(new FlowLayout(FlowLayout.LEFT,4,2));
        for(Component c:children)r.add(c);return r;
    }
    JButton button(String name,Runnable run){
        JButton b=new JButton(name);b.addActionListener(e->{try{run.run();}catch(Exception ex){error(ex);}});
        return b;
    }
    String edit(String title,String details,String text){
        stop();
        JTextArea area=new JTextArea(text,9,68);area.setFont(new Font(Font.MONOSPACED,Font.PLAIN,14));
        JTextArea hints=new JTextArea(details);hints.setEditable(false);hints.setOpaque(false);
        return JOptionPane.showConfirmDialog(this,new Object[]{hints,new JScrollPane(area)},title,JOptionPane.OK_CANCEL_OPTION)==0?area.getText():null;
    }
    void experiment(boolean branch){
        if(current==null&&branch)return;
        String text=edit(branch?"Branch at tick "+time.getValue():"New experiment",HELP,current==null?PULSE:current.plan().text());
        if(text!=null)calculate(text,branch);
    }
    void file(String op){
        if(task!=null||(current==null&&!op.equals("Open")))return;
        stop();
        JFileChooser c=new JFileChooser();boolean read=op.equals("Open");
        c.setDialogTitle(read?"Choose .gap, .slit or .mshot":"Create new "+op);
        if(!read)c.setSelectedFile(new File("Measurement"+op));
        if((read?c.showOpenDialog(this):c.showSaveDialog(this))!=JFileChooser.APPROVE_OPTION)return;
        Path p=c.getSelectedFile().toPath();
        Journal j=current;
        String text=shot;
        if(read){
            if(p.toString().endsWith(".gap"))submit(()->GapRun.open(p),a->showJournal(a,0));
            else submit(()->{if(Files.size(p)>65535)throw new IOException("Text exceeds 65535 bytes");return Files.readString(p);},
                s->{if(p.toString().endsWith(".mshot")){if(j==null)throw new IllegalArgumentException("Open a record first");shotKeys=GapPlate.keys(s,j);shot=s;preview();}else calculate(s,false);});
        }else submit(()->{
            switch(op){
                case ".gap"->GapRun.save(p,j);
                case ".slit"->Files.writeString(p,j.plan().text(),StandardOpenOption.CREATE_NEW);
                case ".mshot"->Files.writeString(p,text,StandardOpenOption.CREATE_NEW);
                default->export(p,j,op.equals(".slices.csv"));
            }
            return p;
        },a->status.setText("Wrote "+a.getFileName()));
    }
    void preview(){
        stop();directing=true;shotFrame=0;play.setText("End shot");
        var key=GapPlate.at(shotKeys,0);time.setValue(key.tick());cell.setValue(key.camera().cell());clock.start();screen.repaint();
    }
    void camera(){
        if(current==null)return;
        String k=" "+mode.getSelectedItem()+" "+field.getSelectedItem()+" "+yaw+" "+pitch+" "+zoom+" "+cell.getValue()+" ";
        String text=edit("Shot editor","Frame (60 fps), tick (20 Hz), view, field, yaw, pitch, zoom, cell, caption.\nPreview every third frame. Save the shot and matching experiment separately.",
            shot==null?"0 0"+k+"Primed strip\n420 "+current.end()+k+"End\n":shot);
        if(text!=null){shotKeys=GapPlate.keys(text,current);shot=text;preview();}
    }
    public GapLab(Runnable back){
        super(new BorderLayout());
        JPanel top=new JPanel(new GridLayout(0,1));
        JPanel a=row(button("Open",()->file("Open")),button("Experiment",()->experiment(false)),button("Branch",()->experiment(true)),
            button("Keep feed",()->{
                if(current==null||!current.plan().equals(parse(PULSE))||current.end()<240){
                    status.setText("Quick fork requires Pulse through 12 s. Open Pulse.slit or edit a branch.");
                    return;
                }
                time.setValue(240);calculate(PULSE.replace("480 0 0","480 600 0"),true);
            }),button("Cancel",this::cancel),button("Save",()->file(".gap")),button("Inputs",()->file(".slit")),button("Balance",()->file(".balance.csv")),button("Slices",()->file(".slices.csv")));
        if(back!=null)a.add(button("Studio",back));
        top.add(a);
        cell.setPreferredSize(new Dimension(155,26));cell.getAccessibleContext().setAccessibleName("Axial slice");
        time.getAccessibleContext().setAccessibleName("Observation tick");
        speed.setSelectedIndex(1);
        top.add(row(mode,field,new JLabel("Slice"),cell,compare,button("Shot",this::camera),button("Save shot",()->{if(shot!=null)file(".mshot");else status.setText("Create a shot first");}),
            button("Reset view",()->{yaw=-28;pitch=28;zoom=1;screen.repaint();})));
        add(top,BorderLayout.NORTH);add(screen,BorderLayout.CENTER);
        JPanel footer=new JPanel(new GridLayout(0,1));footer.add(probe);footer.add(time);
        footer.add(row(button("Rewind",()->{stop();time.setValue(0);}),play,speed,progress,status));add(footer,BorderLayout.SOUTH);
        time.addChangeListener(e->refresh());cell.addChangeListener(e->refresh());
        mode.addActionListener(e->refresh());field.addActionListener(e->refresh());compare.addActionListener(e->refresh());
        play.addActionListener(e->toggle());compare.setEnabled(false);
        calculate(PULSE,false);
    }
}
