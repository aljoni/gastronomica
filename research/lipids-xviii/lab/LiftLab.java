package org.gastronomica.research;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.swing.*;
import static org.gastronomica.research.LiftRun.*;
import static org.gastronomica.research.LiftView.*;
import static java.lang.Math.*;

@SuppressWarnings("serial")
public final class LiftLab extends JPanel {
    private static JFrame window;
    private static LiftLab live;
    public static void main(String[] args){SwingUtilities.invokeLater(LiftLab::open);}
    public static void open(){open(null);}
    public static void open(Runnable back){
        if(window==null){
            window=new JFrame("Gastronomica    /    Breaking Contact    •    XVIII");
            live=new LiftLab(back);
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
        Primed 10 mm radius. No capillary force or gas. Use Apparatus for guided edits.
        LIFT1  label   layers   rings   stop m   gap m   start °C   pressure Pa   storage m³/Pa
        wall m/(Pa s)   ALL/CORE/RIM   spring N/m   lid J/K    latent J   base m² K/W
        stop W/K   viscosity Pa s at 35/50/65 °C   substeps per 50 ms
        Rows   end tick (20/s)   load N   counter N   bath °C   OPEN/CLOSED/THERMAL
        FREE/STAGE   driven opening m/s (0 when FREE). Only edit future stages on a fork.
        Fasina & Colley Table 1 viscosity only. See Guide for uncertainty and synthetic assumptions.
        """;
    Journal current,parent;
    final JSlider time=new JSlider(0,0),cell=new JSlider(0,63,20);
    final JComboBox<Mode> mode=new JComboBox<>(Mode.values());
    final JComboBox<Map> field=new JComboBox<>(Map.values());
    final JComboBox<String> speed=new JComboBox<>(new String[]{"¼×","1×","4×","12×"});
    final JLabel status=new JLabel("Preparing the finite charge…"),probe=new JLabel(" ");
    final JCheckBox compare=new JCheckBox("Previous");
    final JButton play=new JButton("Play");
    final Timer clock=new Timer(50,e->next());
    final Screen screen=new Screen();
    final JProgressBar progress=new JProgressBar();
    volatile SwingWorker<?,?> task;
    double yaw=-28,pitch=28,zoom=1,phase;
    String shot;
    List<LiftPlate.Key> shotKeys;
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
            String note=tag+"     /     tick "+t+"     •     Pressure and depth means are separate fields. Colour saturates at legend limits.";
            Camera camera=new Camera((Mode)mode.getSelectedItem(),(Map)field.getSelectedItem(),yaw,pitch,zoom,cell.getValue());
            if(directing){
                var key=LiftPlate.at(shotKeys,shotFrame);
                note=key.caption();camera=key.camera();t=key.tick();
            }
            LiftView.paint(a,w,getHeight(),j,t,camera,note);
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
    boolean compatible(){return parent!=null && current!=null && parent.plan().rig().n()==current.plan().rig().n()&&parent.plan().rig().rings()==current.plan().rig().rings()&&parent.end()==current.end();}
    void refresh(){
        if(current==null)return;
        int t=time.getValue(),i=cell.getValue();
        var s=current.s(t);
        var a=current.field(t);var r=current.plan().rig();
        int high=(field.getSelectedItem()==Map.PRESSURE?r.rings():r.n())-1;
        if(cell.getMaximum()!=high){cell.setMaximum(high);return;}
        probe.setText(fmt("Tick %d   •   %.3f mN stage   •   %.3g µL/s net feed   •   %.2g J residual   •   %.2g /s max shear   •   %.3f J heat",
            t,a.actuator()*1000,a.flow()*1e9,s.residual(r),a.peakShear(),s.heatJ()));
        if(a.peakShear()>100)probe.setText("Shear beyond 100 /s study. "+probe.getText());
        screen.repaint();
    }
    void stop(){clock.stop();play.setText("Play");directing=false;screen.repaint();}
    void next(){
        if(directing){
            shotFrame+=3;
            if(shotFrame>=shotKeys.getLast().frame()){stop();return;}
            var key=LiftPlate.at(shotKeys,shotFrame);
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
        status.setText("Verified  •  "+j.end()+" ticks   /   ideal geometry, primed, synthetic");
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
        submit(()->LiftRun.run(p,base,fork,p.last(),k->{
            if(k%max(1,p.last()/100)==0)SwingUtilities.invokeLater(()->{if(task!=null)progress.setValue((int)(100L*k/p.last()));});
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
        JFileChooser c=new JFileChooser(directory);boolean read=op.equals("Open");
        c.setDialogTitle(read?"Choose .lift, .rig or .mshot":"Create new "+op);
        if(!read)c.setSelectedFile(new File("Measurement"+op));
        if((read?c.showOpenDialog(this):c.showSaveDialog(this))!=JFileChooser.APPROVE_OPTION)return;
        Path p=c.getSelectedFile().toPath();
        directory=c.getCurrentDirectory();
        if(!read&&!p.toString().endsWith(op))p=p.resolveSibling(p.getFileName()+op);
        dispatch(op,p);
    }
    File directory;
    void dispatch(String op,Path p){
        boolean read=op.equals("Open");
        Journal j=current;
        String text=shot;
        if(read){
            if(p.toString().endsWith(".lift"))submit(()->LiftRun.open(p),a->showJournal(a,0));
            else submit(()->{if(Files.size(p)>65535)throw new IOException("Text exceeds 65535 bytes");return Files.readString(p);},
                s->{if(p.toString().endsWith(".mshot")){if(j==null)throw new IllegalArgumentException("Open a record first");shotKeys=LiftPlate.keys(s,j);shot=s;preview();}else calculate(s,false);});
        }else submit(()->{
            switch(op){
                case ".lift"->LiftRun.save(p,j);
                case ".rig"->Files.writeString(p,j.plan().text(),StandardOpenOption.CREATE_NEW);
                case ".mshot"->Files.writeString(p,text,StandardOpenOption.CREATE_NEW);
                default->export(p,j,op.equals(".slices.csv"));
            }
            return p;
        },a->status.setText("Wrote "+a.getFileName()));
    }
    void preview(){
        stop();directing=true;shotFrame=0;play.setText("End shot");
        var key=LiftPlate.at(shotKeys,0);time.setValue(key.tick());cell.setValue(key.camera().cell());clock.start();screen.repaint();
    }
    void camera(){
        if(current==null)return;
        String k=" "+mode.getSelectedItem()+" "+field.getSelectedItem()+" "+yaw+" "+pitch+" "+zoom+" "+cell.getValue()+" ";
        String text=edit("Shot editor","Frame (60 fps), tick (20 Hz), view, field, yaw, pitch, zoom, cell, caption.\nPreview every third frame. Save the shot and matching experiment separately.",
            shot==null?"0 0"+k+"Finite charge\n420 "+current.end()+k+"End\n":shot);
        if(text!=null){shotKeys=LiftPlate.keys(text,current);shot=text;preview();}
    }
    JTextField control(JPanel pane,String title,String value){
        JTextField box=new JTextField(value,11);
        box.getAccessibleContext().setAccessibleName(title);
        JLabel label=new JLabel(title);label.setLabelFor(box);
        pane.add(label);pane.add(box);
        return box;
    }
    // All controls round-trip through the same parser as text experiments.
    void apparatus(){
        stop();Plan base=current==null?parse(PULSE):current.plan();
        String[] lines=base.text().split("\\n"),h=lines[0].split(" ");
        String[] keys={"","Study ID","Depth layers","Rings (even)","Stop (m)","Start gap (m)","Start (°C)","Chamber (Pa)",
            "Storage (m³/Pa)","Wall (m/Pa/s)","Ports","Spring (N/m)","Lid (J/K)","Latent (J)","Base (m² K/W)","Stop (W/K)",
            "μ 35 °C (Pa s)","μ 50 °C (Pa s)","μ 65 °C (Pa s)","Steps / tick"};
        JPanel body=new JPanel(new GridLayout(0,4,8,2));
        JTextField[] edits=new JTextField[20];
        for(int k=1;k<20;k++)edits[k]=control(body,keys[k],h[k]);
        JComboBox<String> oils=new JComboBox<>(new String[]{"Custom","Olive","Safflower","Canola","Fixed 30"});
        String[] values={"","0.04629 0.02718 0.01807","0.03527 0.02232 0.01487","0.04249 0.02579 0.01721","0.03 0.03 0.03"};
        oils.addActionListener(e->{int index=oils.getSelectedIndex();if(index>0){
            for(int k=0;k<3;k++)edits[k+16].setText(values[index].split(" ")[k]);
            edits[1].setText(new String[]{"","Olive","Safflower","Canola","Constant"}[index]);
        }});
        JTable table=new JTable(lines.length-1,7);
        String[] header={"End tick","Load N","Counter N","Bath °C","Gate","Motion","Speed m/s"};
        for(int i=0;i<7;i++)table.getColumnModel().getColumn(i).setHeaderValue(header[i]);
        table.getColumnModel().getColumn(4).setCellEditor(new DefaultCellEditor(new JComboBox<>(new String[]{"THERMAL","OPEN","CLOSED"})));
        table.getColumnModel().getColumn(5).setCellEditor(new DefaultCellEditor(new JComboBox<>(new String[]{"FREE","STAGE"})));
        for(int i=1;i<lines.length;i++){
            String[] row=lines[i].split(" ");
            for(int k=0;k<7;k++)table.setValueAt(row[k],i-1,k);
        }
        table.setPreferredScrollableViewportSize(new Dimension(700,74));
        table.setRowHeight(23);
        JLabel error=new JLabel("Charge = pressure × storage. The 80 µm default starts with another 25.13 µL in the gap.");
        Object[] form={row(new JLabel("Viscosity only   /   Fasina & Colley, Table 1"),oils),
            "Other parameters are synthetic. Viscosity varies only within 35–65 °C for the three oil profiles.",body,
            "ALL, CORE or RIM ports. Each row ends at the stated tick (20/s). Use Raw to add stages.",
            new JScrollPane(table),error};
        while(JOptionPane.showConfirmDialog(this,form,"Apparatus   /   New run",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==0){
            if(table.isEditing())table.getCellEditor().stopCellEditing();
            for(int k=1;k<20;k++)h[k]=edits[k].getText().strip();
            StringBuilder text=new StringBuilder(String.join(" ",h));
            for(int i=0;i<table.getRowCount();i++){
                text.append('\n');
                for(int k=0;k<7;k++)text.append(table.getValueAt(i,k)).append(' ');
            }
            try{calculate(text.toString(),false);return;}
            catch(IllegalArgumentException e){error.setForeground(new Color(0xbf3535));error.setText(e.getMessage());}
        }
    }
    public LiftLab(Runnable back){
        super(new BorderLayout());
        JPanel top=new JPanel(new GridLayout(0,1));
        JPanel a=row(button("Open",()->file("Open")),button("Apparatus",this::apparatus),button("Raw",()->experiment(false)),button("Branch",()->experiment(true)),
            button("Cool at 3 s",()->{
                if(current==null||!current.plan().equals(parse(PULSE))||current.end()<60){
                    status.setText("Quick fork requires Through at 3 s. Use Reset run first.");return;
                }
                time.setValue(60);calculate(PULSE.replace("480 0.1 0.095 60","480 0.1 0.095 36"),true);
            }),button("Reset run",()->calculate(PULSE,false)),button("Cancel",this::cancel),button("Save",()->file(".lift")),button("Inputs",()->file(".rig")),button("Balance",()->file(".balance.csv")),button("Slices",()->file(".slices.csv")));
        if(back!=null)a.add(button("Studio",back));
        top.add(a);
        cell.setPreferredSize(new Dimension(155,26));cell.getAccessibleContext().setAccessibleName("Ring or depth layer");
        time.getAccessibleContext().setAccessibleName("Observation tick");
        speed.setSelectedIndex(1);
        top.add(row(mode,field,new JLabel("Index"),cell,compare,button("Shot",this::camera),button("Save shot",()->{if(shot!=null)file(".mshot");else status.setText("Create a shot first");}),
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
