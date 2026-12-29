package org.gastronomica.research;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.DefaultTableModel;
import org.gastronomica.research.Hob.*;
import org.gastronomica.research.Hob.Record;
import org.gastronomica.research.HobView.Camera;
import org.gastronomica.research.HobView.Look;
import org.gastronomica.research.HobView.Environment;
import org.gastronomica.research.HobView.Field;

import static java.lang.Math.*;

/** Concurrent replay and calculation. Only an accepted history replaces the current observation. */
@SuppressWarnings("serial")
public final class HobLab extends JPanel {
    static final Color INK=new Color(0x101518), PANEL=new Color(0x192024), WELL=new Color(0x0c1113),
        LINE=new Color(0x242e33), MINT=new Color(0x82d5c0), IVORY=new Color(0xf5f0e5),
        MUTED=new Color(0xaebcbb), GOLD=new Color(0xffb269), ERROR=new Color(0xff9681);
    static final Font TEXT=new Font(Font.SANS_SERIF,Font.PLAIN,13), BOLD=TEXT.deriveFont(Font.BOLD),
        MONO=new Font(Font.MONOSPACED,Font.PLAIN,13);
    public static Runnable earlier;
    public static Consumer<Component> browse;
    public static void verify(Path path)throws IOException{
        var r=Record.open(path);
        System.out.println(java.util.HexFormat.of().formatHex(r.digest())+"   "+(r.last()+1)+" verified observations");
        System.out.println(HobView.report(r.frame(r.last()),Look.ORIGINAL));
    }
    private static JFrame window;
    private static HobLab live;

    public static void main(String[] args){SwingUtilities.invokeLater(HobLab::open);}
    public static void open(){open(null);}
    public static void open(Runnable back){openTrial(back,null);}
    public static void openTrial(Runnable back,String name){
        if(window==null || !window.isDisplayable()){
            window=new JFrame("Gastronomica    /    Frying pan    •    0.3.0 Alpha");
            live=new HobLab(back,name);
            window.setContentPane(live);
            window.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
            window.addWindowListener(new WindowAdapter(){
                @Override public void windowClosing(WindowEvent e){if(mayClose())e.getWindow().dispose();}
                @Override public void windowClosed(WindowEvent e){
                    if(e.getWindow()==window){live.shutdown();window=null;live=null;}
                }
            });
            Rectangle r=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            window.setMinimumSize(new Dimension(min(r.width,1050),min(r.height,660)));
            window.setSize(min(r.width,1440),min(r.height-8,900));window.setLocationRelativeTo(null);
        }else if(name!=null){
            live.attempt(()->{live.trial.setSelectedItem(name);live.preset();});
        }
        window.setVisible(true);window.toFront();
    }
    public static boolean mayClose(){
        if(live!=null && live.task!=null && !live.canStop){
            window.toFront();live.tell("A file is being written. Close again after it has finished.",GOLD);return false;
        }
        if(PanDirector.busy()){
            JOptionPane.showMessageDialog(window,"Wait for Director to finish or cancel the operation first.");return false;
        }
        return PanDirector.canClose();
    }
    public static void close(){if(window!=null)window.dispose();}
    static String fmt(String text,Object... args){return String.format(Locale.ROOT,text,args);}
    static JPanel block(Color c,LayoutManager layout){
        JPanel panel=new JPanel(layout);panel.setBackground(c);return panel;
    }
    static JPanel row(Color c,Component... children){
        JPanel panel=block(c,new FlowLayout(FlowLayout.LEADING,5,4));
        for(Component child:children)panel.add(child);
        return panel;
    }
    static JLabel label(String text,Font f,Color c){
        JLabel l=new JLabel(text);l.setFont(f);l.setForeground(c);return l;
    }
    static JLabel tag(String title){return label(title,BOLD.deriveFont(11f),MINT);}
    static JTextArea note(int rows){
        JTextArea text=new JTextArea(rows,18);text.setLineWrap(true);text.setWrapStyleWord(true);
        text.setOpaque(false);text.setEditable(false);text.setFont(TEXT);text.setForeground(MUTED);
        return text;
    }
    static JComboBox<String> combo(String title,String... options){
        JComboBox<String> box=new JComboBox<>(options);box.setFont(TEXT);
        box.setMaximumRowCount(16);box.setBackground(LINE);box.setForeground(IVORY);
        box.setUI(new javax.swing.plaf.basic.BasicComboBoxUI(){
            @Override public void paintCurrentValueBackground(Graphics g,Rectangle r,boolean focus){
                g.setColor(focus?MINT:LINE);g.fillRect(r.x,r.y,r.width,r.height);
            }
            @Override public void paintCurrentValue(Graphics g,Rectangle r,boolean focus){
                Color bg=focus?MINT:LINE,fg=focus?INK:IVORY;
                g.setColor(bg);g.fillRect(r.x,r.y,r.width,r.height);
                g.setFont(TEXT);g.setColor(fg);
                FontMetrics m=g.getFontMetrics();g.drawString(String.valueOf(comboBox.getSelectedItem()),r.x+5,r.y+(r.height+m.getAscent()-m.getDescent())/2);
            }
            @Override protected JButton createArrowButton(){
                JButton v=new JButton("▾");v.setFocusable(false);v.setBackground(LINE);
                v.setForeground(GOLD);v.setBorder(new EmptyBorder(0,3,0,3));v.setContentAreaFilled(false);return v;
            }
        });
        box.setRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> list,Object item,int index,boolean focus,boolean cell){
                Component c=super.getListCellRendererComponent(list,item,index,focus,cell);
                setBorder(new EmptyBorder(5,7,5,5));
                c.setForeground(focus?INK:IVORY);c.setBackground(focus?MINT:LINE);return c;
            }
        });
        box.getAccessibleContext().setAccessibleName(title);return box;
    }
    static void action(JComponent c,String stroke,Runnable run){
        c.getInputMap().put(KeyStroke.getKeyStroke(stroke),stroke);
        c.getActionMap().put(stroke,new AbstractAction(){
            @Override public void actionPerformed(ActionEvent e){run.run();}
        });
    }
    void attempt(Runnable run){
        try{run.run();}catch(RuntimeException ex){error(ex);}
    }
    JButton button(String text,String tip,Runnable run){
        JButton b=new JButton(text){
            @Override protected void paintComponent(Graphics graphics){
                Graphics2D g=(Graphics2D)graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill=getBackground();
                if(getModel().isRollover())fill=fill.brighter();
                if(getModel().isPressed())fill=fill.darker();
                g.setColor(isEnabled()?fill:INK);
                g.fillRoundRect(0,0,getWidth(),getHeight(),10,10);
                if(hasFocus()){
                    g.setColor(getForeground());g.setStroke(new BasicStroke(2));
                    g.drawRoundRect(2,2,getWidth()-5,getHeight()-5,9,9);
                }
                FontMetrics m=g.getFontMetrics();
                g.setColor(isEnabled()?getForeground():new Color(0x899596));
                g.drawString(getText(),(getWidth()-m.stringWidth(getText()))/2,(getHeight()+m.getAscent()-m.getDescent())/2);
                g.dispose();
            }
        };
        b.setToolTipText(tip);b.setUI(new BasicButtonUI());
        b.setRolloverEnabled(true);b.setOpaque(false);b.setFont(BOLD);b.setBackground(LINE);b.setForeground(IVORY);
        b.setBorder(new EmptyBorder(6,9,6,9));
        b.addActionListener(e->attempt(run));return b;
    }
    JButton primary(String title,String tip,Runnable run){
        JButton b=button(title,tip,run);b.setBackground(GOLD);b.setForeground(INK);return b;
    }
    Record current,previous;
    String title="", oldTitle="";
    final JLabel status=label("Preparing the first experiment",TEXT,MUTED);
    final JLabel cursor=label("0 / 0 s",MONO,IVORY);
    final JTextArea detail=note(3), caution=note(4);
    final JProgressBar progress=new JProgressBar();
    final JSlider time=new JSlider(0,0,0);
    final JComboBox<String> trial=combo("Trial to calculate",Hob.TRIALS);
    final JComboBox<String> speed=combo("Playback speed","1×","4×","12×","30×","60×");
    final JCheckBox compare=new JCheckBox("Pair");
    final JButton play=primary("Play","Play or pause completed seconds",this::toggle);
    final JButton branch=button("Branch","Replace future heating and tilt from this second",this::branch);
    final JButton run=primary("Run","Run selected preset from the beginning",this::preset);
    final JLabel[] readouts=new JLabel[6];
    final JLabel[] descriptions=new JLabel[6];
    final JLabel heading=label("Preparing…",BOLD,IVORY);
    final JLabel key=label("",TEXT,MUTED);
    final JLabel guidance=label("",TEXT,GOLD);
    final JLabel elapsed=label("",MONO,MINT);
    final JButton[] fields=new JButton[Field.values().length];
    final Plot plot=new Plot();
    final Viewport view=new Viewport();
    final Timer clock=new Timer(40,e->next());
    private long epoch;
    private int start, selected=1;
    Camera camera=HobView.HOME;
    Field field=Field.Culinary;
    private String shot;
    private int endFrame;
    private boolean preview, closed, installing, canStop;
    volatile SwingWorker<?,?> task;
    public static File initialFolder;
    File directory=initialFolder;

    final JComboBox<String> room=combo("Camera environment","Automatic","Kitchen","Detail");
    final JComboBox<String> shape=combo("Geometry","Native","Reconstructed");
    final JCheckBox mesh=new JCheckBox("Mesh"), neutral=new JCheckBox("Neutral");
    final JComboBox<String> floor=combo("Film display threshold in micrometres","0","1","5","10","25","50","100","250","500");
    final CameraPolicy.Orbit policy=new CameraPolicy.Orbit();
    final JLabel balance=label("",MONO.deriveFont(12f),MINT);
    Environment mode=Environment.Automatic;
    Look look(){
        return new Look(shape.getSelectedIndex()==1,mesh.isSelected(),neutral.isSelected(),
            Double.parseDouble((String)floor.getSelectedItem()));
    }
    void changeRoom(){
        Environment next=Environment.valueOf((String)room.getSelectedItem());
        if(next==mode)return;
        stop();
        if(next==Environment.Kitchen&&HobView.factory==null){
            room.setSelectedItem(mode.name());tell("Kitchen requires the Studio room renderer.",GOLD);return;
        }
        if(next==Environment.Kitchen&&!HobView.warning(camera).isEmpty()){
            room.setSelectedItem(mode.name());tell("Kitchen unavailable here. "+HobView.warning(camera),GOLD);return;
        }
        mode=next;refresh();
    }
    void lockCheck(Camera c){
        if(mode==Environment.Kitchen)Hob.need(HobView.warning(c).isEmpty(),"Kitchen locked. "+HobView.warning(c));
    }
    void seek(){
        require();stop();
        String response=JOptionPane.showInputDialog(this,"Recorded second (0 to "+current.last()+")",time.getValue());
        if(response==null)return;
        int t=Integer.parseInt(response.strip());Hob.need(t>=0&&t<=current.last(),"Outside this recording.");
        time.setValue(t);
    }
    void inspectInventory(){
        require();stop();
        var a=view.left;var b=view.right;
        Hob.need(a!=null&&a.s().p==current.p,"Wait for the first image.");
        String report=ledger(a)+(b==null?"":"\n\n"+ledger(b));
        var area=new JTextArea(report,Math.min(30,report.lines().toList().size()+1),80);
        area.setFont(MONO);area.setEditable(false);area.setCaretPosition(0);
        area.getAccessibleContext().setAccessibleName("Inventory of the displayed observation");
        JOptionPane.showMessageDialog(this,new JScrollPane(area),"Material inventory    /    displayed observation",JOptionPane.PLAIN_MESSAGE);
    }
    String ledger(Scene v){
        return v.title()+"    /    "+v.model().reconstruction()+"\n"+HobView.report(v.s(),v.model().look());
    }
    void direct(){
        require();stop();
        var scene=view.left;
        Hob.need(!view.unavailable&&scene!=null&&scene.s().p==current.p&&scene.s().tick==time.getValue()&&scene.model().look().equals(look())&&
            scene.field()==field&&scene.pose().equals(camera)&&scene.requested()==mode,"Wait for the selected view to finish drawing.");
        PanDirector.open(this,current,previous,time.getValue(),camera,field,look(),
            scene.model().inRoom()?Environment.Kitchen:Environment.Detail,1.0);
    }
    void error(Throwable ex){
        if(ex instanceof FileAlreadyExistsException){tell("This file already exists. Save under a new name to preserve the original.",ERROR);return;}
        if(ex instanceof EOFException||ex instanceof UTFDataFormatException){tell("The file is incomplete or is not a pan recording. Try a .pan or .hob file.",ERROR);return;}
        String s=ex.getMessage();
        tell("Stopped   /   "+(s==null||s.isBlank()?ex.getClass().getSimpleName():s),ERROR);
    }
    void tell(String message,Color colour){
        status.setText(message);status.setToolTipText("  "+message);status.setForeground(colour);
    }
    void cancel(){
        stop();
        if(task==null)return;
        if(!canStop){tell("Finishing file output. Wait for the write to complete.",GOLD);return;}
        var w=task;task=null;w.cancel(true);progress.setValue(0);
        tell("Cancelled. Both completed histories retained.",GOLD);
    }
    void shutdown(){closed=true;cancel();view.stopRender();}
    interface Job<T> {T run(java.util.function.IntConsumer update)throws Exception;}
    <T> void submit(String name,boolean cancellable,Job<T> job,Consumer<T> accept){
        Hob.need(task==null,"Busy. Cancel the calculation or wait for it to finish.");
        stop();canStop=cancellable;progress.setValue(0);tell(name+"…   Previous records retained",MUTED);
        SwingWorker<T,Void> w=new SwingWorker<>(){
            @Override protected T doInBackground()throws Exception{
                return job.run(x->{if(isCancelled())throw new CancellationException();setProgress(x);});
            }
            @Override protected void done(){
                if(this!=task)return;
                task=null;
                try{var answer=get();progress.setValue(100);accept.accept(answer);}
                catch(Exception ex){progress.setValue(0);error(ex.getCause()==null?ex:ex.getCause());}
            }
        };
        w.addPropertyChangeListener(e->{
            if(task==w&&"progress".equals(e.getPropertyName()))progress.setValue(w.getProgress());
        });
        task=w;w.execute();
    }

    boolean paired(){return previous!=null && compare.isSelected() && !preview;}
    void install(Record r,int at,String label,boolean branching){
        installing=true;stop();
        previous=current;oldTitle=title;current=r;title=label;
        if(!branching)selected=1;
        if(camera.section()&&!sections(r.p))camera=HobView.HOME;
        shot=null;
        compare.setEnabled(previous!=null);compare.setSelected(branching&&previous!=null);
        time.setMaximum(current.last());time.setValue(at);installing=false;
        tell(fmt("Ready   /   %s   •   %d observations   •   one per second",label,r.last()+1),MINT);
        updateFields();refresh();
    }
    void calculate(Plan p,int at,boolean branching,String label){
        Record base=branching?current:null;
        submit("Calculating "+label,true,u->Record.run(p,base,at,p.end(),k->
            u.accept((int)(100L*(k-at)/max(1,p.end()-at)))),r->install(r,at,label,branching));
    }
    void preset(){
        String name=(String)trial.getSelectedItem();
        calculate(Hob.example(name),0,false,name);
    }
    void require(){Hob.need(current!=null,"Run or open an experiment first.");}
    void updateFields(){
        if(paired()&&camera.section()&&!sections(previous.p)){
            camera=HobView.HOME;
            tell("A paired section requires two section-compatible grids. Camera reset.",GOLD);
        }
        var s=current.frame(time.getValue());
        var p=paired()?previous.frame(min(previous.last(),time.getValue())):null;
        for(Field f:Field.values()){
            var button=fields[f.ordinal()];
            button.setEnabled(HobView.supports(s,f)&&(p==null||(HobView.supports(p,f)&&HobView.key(f,s).equals(HobView.key(f,p)))));
        }
        if(!fields[field.ordinal()].isEnabled())field=Field.Culinary;
        for(Field f:Field.values()){
            var b=fields[f.ordinal()];
            b.setBackground(f==field?MINT:LINE);b.setForeground(f==field?INK:IVORY);
        }
    }
    void select(Field f){stop();field=f;updateFields();refresh();}
    void refresh(){
        if(current==null||installing||closed)return;
        int t=time.getValue();
        cursor.setText(t+" / "+current.last()+" s");
        branch.setEnabled(t<current.p.end());
        view.request();
    }
    void stop(){
        boolean restore=preview;
        clock.stop();play.setText("Play");preview=false;
        if(restore&&!installing){
            updateFields();refresh();tell("Camera preview stopped. Use Camera to revise the shot or Save shot to export.",MUTED);
        }
    }
    void toggle(){
        if(clock.isRunning()){stop();return;}
        require();
        if(time.getValue()==current.last())time.setValue(0);
        start=time.getValue();epoch=System.nanoTime();play.setText("Pause");clock.start();
    }
    void next(){
        if(!clock.isRunning())return;
        try{
            double seconds=(System.nanoTime()-epoch)*1e-9;
            if(preview){
                int frame=(int)(seconds*60);
                if(frame>=endFrame){stop();return;}
                pose(frame);return;
            }
            int value=(int)min(current.last(),start+floor(seconds*new int[]{1,4,12,30,60}[speed.getSelectedIndex()]));
            time.setValue(value);if(value==current.last())stop();
        }catch(RuntimeException ex){stop();error(ex);}
    }
    void pose(int i){
        var p=HobFilm.pose(shot,i,current.last());
        lockCheck(p.camera());camera=p.camera();field=p.field();
        int t=(int)floor(p.tick());
        time.setValue(t);
        tell(p.caption(),IVORY);refresh();
    }
    void preview(String text){
        require();stop();
        Hob.need(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<65536,"Camera plan too large");
        var keys=HobFilm.keys(text,current.last());
        int end=keys.getLast().frame();
        State s=current.frame(0);
        for(var k:keys){
            Hob.need(HobView.supports(s,k.pose().field()),"Field does not apply to this record.");
            Hob.need(!k.pose().camera().section()||sections(current.p),"Use an even element count for sections.");
        }
        lockCheck(keys.getFirst().pose().camera());
        shot=text;endFrame=end;preview=true;
        epoch=System.nanoTime();pose(0);play.setText("Pause");clock.start();
    }
    void readout(int i,String name,String value){
        descriptions[i].setText(name);readouts[i].setText(value);
    }
    void inspect(State s,State b,Field map,int id){
        var d=s.p.at(s.tick);var p=s.pan;
        heading.setText(title+"    /    "+s.p.kind());
        elapsed.setText(fmt("%d s  %d rings  Δt≤%.3g s",s.tick,s.p.rings(),1./s.p.steps()));
        elapsed.setToolTipText(fmt("%d seconds, %d rings, time step at most 1/%d second",s.tick,s.p.rings(),s.p.steps()));
        elapsed.getAccessibleContext().setAccessibleName(elapsed.getToolTipText());
        readout(0,"Base centre",fmt("%.2f °C",p.at(0)));
        readout(1,"Wall mean",fmt("%.2f °C",p.wall()));
        if(s.oil!=null)readout(2,"Oil centre x",fmt("%+.2f mm",s.x()));
        else if(s.column!=null)readout(2,"Mean progress",fmt("%.1f %%",s.index()*100));
        else if(s.rig!=null)readout(2,"Height",fmt("%.2f mm",s.height()*1000));
        else readout(2,"Outer floor",fmt("%.2f °C",p.at(.1)));
        if(s.oil!=null||s.rig!=null)readout(3,"Film volume",fmt("%.4f mL",s.filmMl()));
        else if(s.column!=null)readout(3,"Sample mean",fmt("%.2f °C",s.mean()));
        else readout(3,"Air loss",fmt("%.1f J",p.lossJ()));
        readout(4,"Source energy",fmt("%.1f J",p.inputJ()));
        readout(5,"Heat residual",fmt("%.1e J",s.residual()));
        detail.setText(HobView.probe(s,id,map));
        var model=view.left.model();
        String actual=model.inRoom()?"Kitchen · "+model.device():"Detail";
        String reason=model.notice();
        if(!model.inRoom()&&view.left.requested()==Environment.Automatic&&reason.isEmpty()){
            reason=HobView.warning(view.left.pose());
            if(reason.isEmpty())reason="Waiting for 12 mm of room clearance.";
        }
        key.setText(actual+"    /    "+model.reconstruction()+"    /    "+HobView.key(map,s));
        key.setToolTipText(reason.isEmpty()?key.getText():reason);
        if(!reason.isEmpty())key.setText(actual+"    /    "+reason);
        room.setToolTipText(reason.isEmpty()?"Automatic follows room clearance. Kitchen holds at boundaries. Detail isolates the pan.":reason);
        balance.setText(HobView.inventory(s,model.look()));balance.setToolTipText(balance.getText());
        String desc=s.tick==s.p.end()?"End of schedule":fmt("%s  ·  %.1f W",d.ring()?"Annulus":"Centre",d.watts())+
            (s.oil!=null?fmt("  ·  %+.2f°",d.tilt()):"");
        if(b!=null)desc+="     |     Previous "+b.tick+" s    "+fmt("%.2f °C centre",b.pan.at(0));
        guidance.setText(desc);
        caution.setText(scope(s.p.kind()));
    }
    static String scope(Kind kind){
        return switch(kind){
            case EMPTY -> "Illustrative surfaces. Radial floor, one wall temperature. Constant coefficients and prescribed absorbed power.";
            case TILE -> "Synthetic body at 15 °C on a 60 mm insert. Four release edges, modelled thermal contact. No wetting law or lift.";
            case FLOOR -> "Synthetic body at 15 °C. Level metal, ring-based heat exchange. Film limited to a 60 mm square. No flow beneath the body or wetting law.";
            case COLUMN -> "Fixed slab. Trial transition energy index, not liquid mass. Heating only. No flow or structural change.";
            case OIL -> "Gravity film. Prescribed local viscosity from pan temperature. No wetting law or heat feedback from the oil.";
        };
    }

    static double bounded(double x,double limit){return max(-limit,min(limit,x));}
    static boolean sections(Plan p){return p.n()%2==0 || (p.kind()!=Kind.FLOOR&&p.kind()!=Kind.TILE);}
    void navigate(Camera to){
        if(to.section()&&current!=null&&(!sections(current.p)||paired()&&!sections(previous.p))){
            tell("Sections of this body require an even number of elements per edge.",GOLD);return;
        }
        if(preview)stop();
        if(mode==Environment.Kitchen&&!HobView.warning(to).isEmpty()){
            tell("Kitchen locked. "+HobView.warning(to)+" Use Detail to continue.",GOLD);return;
        }
        camera=to;refresh();view.requestFocusInWindow();
    }
    void orbit(double dx,double dy,double zoom){
        Camera c=camera;
        navigate(new Camera((c.yaw()+dx)%360,bounded(c.pitch()+dy,90),max(45,min(2000,c.distance()*zoom)),
            c.cx(),c.cy(),c.cz(),c.section()));
    }
    void pan(double dx,double dy){
        Camera c=camera;
        double a=toRadians(c.yaw()),scale=c.distance()/max(1,view.getHeight()*1.68);
        navigate(new Camera(c.yaw(),c.pitch(),c.distance(),bounded(c.cx()+scale*(-dx*cos(a)-dy*sin(a)),500),
            bounded(c.cy()+scale*(-dx*sin(a)+dy*cos(a)),500),c.cz(),c.section()));
    }
    record Scene(HobView model,BufferedImage image,State s,String title,Field field,Camera pose,Environment requested){}
    final class Viewport extends JPanel {
        Scene left,right,spareA,spareB;
        SwingWorker<Scene[],Void> painter;
        boolean dirty,unavailable;
        Viewport(){
            setBackground(WELL);setFocusable(true);
            getAccessibleContext().setAccessibleName("Pan viewport. Arrows orbit. Plus and minus zoom. Home resets. Drag with Shift to pan.");
            addComponentListener(new ComponentAdapter(){
                @Override public void componentResized(ComponentEvent e){request();}
            });
            MouseAdapter mouse=new MouseAdapter(){
                Point at;
                @Override public void mousePressed(MouseEvent e){requestFocusInWindow();at=e.getPoint();}
                @Override public void mouseDragged(MouseEvent e){
                    int dx=e.getX()-at.x,dy=e.getY()-at.y;at=e.getPoint();
                    if(e.isShiftDown())pan(dx,dy);else orbit(-.36*dx,.36*dy,1);
                }
                @Override public void mouseClicked(MouseEvent e){
                    if(left==null || current==null || left.s().p!=current.p)return;
                    if(right!=null && e.getX()>=getWidth()/2){
                        tell("Choose a location in the current view on the left.",GOLD);return;
                    }
                    int id=left.model().pick(e.getX(),e.getY());
                    if(id!=0){selected=id;detail.setText(HobView.probe(left.s(),id,left.field()));}
                    else tell("Choose a point on the floor, wall or material.",MUTED);
                }
                @Override public void mouseWheelMoved(MouseWheelEvent e){orbit(0,0,pow(1.10,e.getPreciseWheelRotation()));}
            };
            addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
            HobLab.action(this,"LEFT",()->orbit(-6,0,1));HobLab.action(this,"RIGHT",()->orbit(6,0,1));
            HobLab.action(this,"UP",()->orbit(0,6,1));HobLab.action(this,"DOWN",()->orbit(0,-6,1));
            HobLab.action(this,"HOME",()->navigate(HobView.HOME));
            HobLab.action(this,"EQUALS",()->orbit(0,0,.9));HobLab.action(this,"shift EQUALS",()->orbit(0,0,.9));
            HobLab.action(this,"MINUS",()->orbit(0,0,1.1));HobLab.action(this,"SPACE",()->attempt(HobLab.this::toggle));
        }
        void stopRender(){dirty=false;if(painter!=null){painter.cancel(true);painter=null;}}
        Scene draw(Scene previousScene,Record r,int t,int w,int h,String caption,Camera c,Field f,Look l,Environment choice,Environment target){
            State s=r.frame(min(r.last(),t));
            HobView m=previousScene!=null&&previousScene.image().getWidth()==w&&previousScene.image().getHeight()==h
                ?previousScene.model():new HobView(w,h);
            m.look(l);m.environment(target);
            return new Scene(m,m.render(s,c,f),s,caption,f,c,choice);
        }
        void request(){
            if(closed || current==null || getWidth()<80 || getHeight()<60)return;
            if(painter!=null){dirty=true;return;}
            Record a=current,b=paired()?previous:null;
            int t=time.getValue(),w=b==null?getWidth():(getWidth()-2)/2,h=getHeight();
            Camera c=camera;Field f=field;Look style=look();Environment choice=mode,target=policy.next(choice,c);
            String x=title,y=oldTitle;
            Scene backA=spareA,backB=spareB;spareA=null;spareB=null;
            dirty=false;
            painter=new SwingWorker<>(){
                @Override protected Scene[] doInBackground(){
                    return new Scene[]{draw(backA,a,t,w,h,x,c,f,style,choice,target),b==null?null:draw(backB,b,t,w,h,y,c,f,style,choice,target)};
                }
                @Override protected void done(){
                    if(this!=painter)return;
                    painter=null;
                    try{
                        var pair=get();
                        if(a==current&&b==(paired()?previous:null)&&choice==mode&&style.equals(look())&&f==field){
                            unavailable=false;spareA=left;spareB=right;left=pair[0];right=pair[1];
                            inspect(left.s(),right==null?null:right.s(),f,selected);
                            repaint();plot.repaint();
                        }
                    }catch(Exception ex){
                        unavailable=true;repaint();
                        error(ex.getCause()==null?ex:ex.getCause());
                    }
                    if(dirty)request();
                }
            };
            painter.execute();
        }
        void display(Graphics2D g,Scene scene,int x,boolean first){
            if(scene==null)return;
            g.drawImage(scene.image(),x,0,null);
            g.setColor(first?MINT:GOLD);g.setFont(BOLD);
            String flag=right==null?"":(first?"Current    /    ":"Previous    /    ");
            g.drawString(flag+scene.title()+"     "+scene.s().tick+" s",x+18,28);
        }
        @Override protected void paintComponent(Graphics graphics){
            super.paintComponent(graphics);
            Graphics2D g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            display(g,left,0,true);display(g,right,(getWidth()+2)/2,false);
            if(left==null){g.setColor(MUTED);g.drawString("Waiting for observations…",24,34);}
            if(left!=null && left.field()!=Field.Culinary){
                int[] palette=left.field()==Field.Temperature?HobView.HEAT:HobView.PHASE;
                g.setFont(BOLD);g.setColor(IVORY);g.drawString(HobView.key(left.field(),left.s()),18,getHeight()-30);
                for(int i=0;i<180;i++){
                    g.setColor(new Color(HobView.ramp(i/179.,palette)));
                    g.drawLine(18+i,getHeight()-22,18+i,getHeight()-17);
                }
            }
            if(unavailable){
                g.setColor(INK);g.fillRect(0,0,getWidth(),40);g.setColor(HobLab.ERROR);
                g.drawString("View unavailable    /    last image held. Change camera or environment.",18,25);
            }
            if(hasFocus()){g.setColor(GOLD);g.drawRect(0,0,getWidth()-1,getHeight()-1);}
            g.dispose();
        }
    }

    final class Plot extends JPanel {
        Plot(){
            setBackground(WELL);setPreferredSize(new Dimension(230,82));
            getAccessibleContext().setAccessibleName("Centre temperature history in degrees Celsius. Jade current, gold previous.");
            setToolTipText("Base centre in °C. Click to seek. Jade current, gold previous.");
            addMouseListener(new MouseAdapter(){
                @Override public void mousePressed(MouseEvent e){
                    if(current==null)return;
                    stop();time.setValue((int)round(span()*(e.getX()-5.)/max(1,getWidth()-58)));
                }
            });
        }
        int span(){return paired()?max(previous.last(),current.last()):current.last();}
        double axis(Record r,int i){return java.nio.ByteBuffer.wrap(r.states.get(i)).getDouble(Integer.BYTES);}
        @Override protected void paintComponent(Graphics graphics){
            super.paintComponent(graphics);if(current==null)return;
            Graphics2D g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            double low=Double.MAX_VALUE,high=-Double.MAX_VALUE;
            List<Record> lines=paired()?List.of(previous,current):List.of(current);
            for(Record r:lines)for(int i=0;i<=r.last();i++){
                double value=axis(r,i);low=min(low,value);high=max(high,value);
            }
            low=floor(low);high=max(ceil(high),low+1);
            double dx=(getWidth()-58.)/max(1,span()),dy=(getHeight()-20.)/(high-low);
            g.setFont(MONO.deriveFont(11f));g.setColor(MUTED);
            g.drawString(fmt("%.0f°",high),getWidth()-41,15);g.drawString(fmt("%.0f°",low),getWidth()-41,getHeight()-8);
            for(Record r:lines){
                g.setColor(r==current?MINT:GOLD);
                g.setStroke(new BasicStroke(r==current?1.8f:3f));
                var path=new java.awt.geom.Path2D.Double();
                for(int i=0;i<=r.last();i++){
                    double y=10+(high-axis(r,i))*dy;if(i==0)path.moveTo(5,y);else path.lineTo(5+i*dx,y);
                }
                g.draw(path);
            }
            int x=(int)round(5+dx*(view.left==null?time.getValue():view.left.s().tick));
            g.setStroke(new BasicStroke(1));g.setColor(IVORY);g.drawLine(x,5,x,getHeight()-5);g.dispose();
        }
    }
    void history(){
        require();
        Record r=current;int id=selected;Field map=field;
        submit("Reading location",true,u->{
            StringBuilder out=new StringBuilder();
            for(int t=0;t<=r.last();t++){
                out.append(t).append(" s     ").append(HobView.probe(r.frame(t),id,map)).append("\n");
                if(t%10==0)u.accept(t*100/max(1,r.last()));
            }
            return out.toString();
        },text->{
            tell("Local history   /   one observation per second",MINT);
            JTextArea area=source(text);area.setEditable(false);
            area.getAccessibleContext().setAccessibleName("Selected location history in seconds");
            JOptionPane.showMessageDialog(this,new JScrollPane(area),"Observed location",JOptionPane.PLAIN_MESSAGE);
        });
    }

    static final class Editor extends JPanel {
        final Plan original;
        final JTextField[] parameters=new JTextField[14];
        final DefaultTableModel drives;
        final JTable table;
        final JComboBox<String> oil=combo("Oil viscosity measurements","Custom","Olive","Canola","Safflower");
        final JPanel grid=new JPanel(new GridLayout(0,2,16,5));
        void value(int i,String text){
            JTextField f=parameters[i];JLabel l=new JLabel(text);l.setLabelFor(f);grid.add(l);grid.add(f);
        }
        Editor(Plan p){
            super(new BorderLayout(0,10));original=p;
            String[] words=p.head().split("\\s+");
            for(int i=2;i<words.length;i++)parameters[i]=new JTextField(words[i],12);
            value(5,"Initial pan (°C)   "+switch(p.kind()){
                case EMPTY -> "10–100";case OIL -> "35–65";case TILE,FLOOR -> "10–55";case COLUMN -> "10–45";
            });
            if(p.kind()==Kind.TILE||p.kind()==Kind.FLOOR)value(13,"Release rate factor   0–4");
            if(p.kind()==Kind.COLUMN){
                value(6,"Sample (°C)   0 to pan temperature");
                value(11,"Contact (W/m² K)   0–1000");value(12,"Latent heat (kJ/kg)   0–200");
            }
            boolean liquid=p.kind()==Kind.OIL;
            if(liquid){
                value(7,"Seed volume (mL)   > 0 to 4");
                grid.add(new JLabel("Load viscosity (mPa·s)   5–300"));grid.add(oil);
                oil.addActionListener(e->{
                    if(oil.getSelectedIndex()==0)return;
                    String[] values=Hob.example((String)oil.getSelectedItem()).head().split("\\s+");
                    for(int j=8;j<=10;j++)parameters[j].setText(values[j]);
                    oil.setSelectedIndex(0);
                });
                value(8,"Viscosity at 35 °C");value(9,"Viscosity at 50 °C");value(10,"Viscosity at 65 °C");
            }
            value(2,"Radial rings   ≥ 2");
            if(p.kind()!=Kind.EMPTY)value(3,switch(p.kind()){
                case TILE,FLOOR -> "Elements per edge   ≥ 2";case COLUMN -> "Layers   ≥ 2";default -> "Film cells per edge   ≥ 8";
            });
            value(4,"Coupling steps per second   ≥ "+(p.kind()==Kind.FLOOR?4:1));
            JPanel top=new JPanel(new BorderLayout(0,8));
            JTextArea advice=new JTextArea(scope(p.kind()),2,40);advice.setFont(TEXT);advice.setOpaque(false);
            advice.setLineWrap(true);advice.setWrapStyleWord(true);advice.setEditable(false);
            top.add(advice,BorderLayout.NORTH);top.add(grid);add(top,BorderLayout.NORTH);
            String[] names={"End (s) ↑","Absorbed W (0–400)","Zone","Tilt (°) ±5"};
            drives=new DefaultTableModel(java.util.Arrays.copyOf(names,liquid?4:3),0);
            for(Drive d:p.stages())drives.addRow(new Object[]{d.end(),d.watts(),d.ring()?"Ring":"Centre",d.tilt()});
            table=new JTable(drives);table.setRowHeight(24);table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.setPreferredScrollableViewportSize(new Dimension(560,108));
            table.getColumnModel().getColumn(2).setCellEditor(new DefaultCellEditor(combo("Heat zone","Centre","Ring")));
            table.putClientProperty("terminateEditOnFocusLost",Boolean.TRUE);
            table.getAccessibleContext().setAccessibleName("Heating stages in order");
            add(new JScrollPane(table));
            JPanel bottom=new JPanel(new FlowLayout(FlowLayout.LEADING));
            JButton more=new JButton("Add stage"),less=new JButton("Remove");
            more.addActionListener(e->{
                commit();
                int end=0;
                if(drives.getRowCount()>0)try{end=Integer.parseInt(cell(drives.getRowCount()-1,0));}
                catch(NumberFormatException ignored){/* Validation on submission */ }
                drives.addRow(new Object[]{end+30L,0,"Centre",0});
                table.scrollRectToVisible(table.getCellRect(drives.getRowCount()-1,0,true));
            });
            less.addActionListener(e->{commit();int j=table.getSelectedRow();if(j>=0)drives.removeRow(j);});
            bottom.add(more);bottom.add(less);bottom.add(new JLabel("Double-click cells to edit. End times are cumulative."));
            add(bottom,BorderLayout.SOUTH);
        }
        String cell(int i,int j){return String.valueOf(drives.getValueAt(i,j)).trim();}
        void commit(){if(table.isEditing())table.getCellEditor().stopCellEditing();}
        Plan plan(){
            commit();
            StringBuilder s=new StringBuilder("HOB1 "+original.kind());
            for(int i=2;i<parameters.length;i++)s.append(' ').append(token(parameters[i].getText().trim()));
            for(int i=0;i<drives.getRowCount();i++){
                s.append('\n').append(token(cell(i,0))).append(' ').append(token(cell(i,1)))
                    .append(' ').append(token(cell(i,2))).append(' ').append(drives.getColumnCount()==4?token(cell(i,3)):"0");
            }
            return Hob.parse(s.toString());
        }
        static String token(String text){
            Hob.need(!text.isBlank()&&!text.matches("(?s).*\\s.*"),"Use one value per box, with decimal points.");
            return text;
        }
    }
    static JTextArea source(String value){
        JTextArea a=new JTextArea(value,15,68);a.setFont(MONO);a.setCaretPosition(0);return a;
    }
    void prompt(String title,Component contents,Runnable apply){
        stop();Hob.need(task==null,"Wait until processing finishes.");
        while(JOptionPane.showConfirmDialog(this,contents,title,JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
            try{apply.run();return;}catch(IllegalArgumentException ex){
                JOptionPane.showMessageDialog(this,ex.getMessage(),"Check these settings",JOptionPane.WARNING_MESSAGE);
            }
        }
    }
    void edit(){
        require();Editor e=new Editor(current.p);
        prompt("Edit current trial    /    "+current.p.kind()+"    /    OK to calculate",e,()->calculate(e.plan(),0,false,"Edited"));
    }
    void advanced(){
        require();JTextArea a=source(current.p.text());
        a.getAccessibleContext().setAccessibleName("Advanced HOB1 experiment plan");
        prompt("Advanced    /    HOB1    /    OK to calculate",new JScrollPane(a),
            ()->calculate(Hob.parse(a.getText()),0,false,"Custom"));
    }
    void branch(){
        require();int t=time.getValue();Plan plan=current.p;
        Drive d=plan.at(t);
        JPanel form=new JPanel(new GridLayout(0,2,14,6));
        var watts=new JTextField(Double.toString(d.watts()));
        var ring=combo("Heating zone","Centre","Ring");ring.setSelectedIndex(d.ring()?1:0);
        var tilt=new JTextField(Double.toString(d.tilt()));
        var power=new JLabel("Absorbed power (W)   0–400");power.setLabelFor(watts);
        var zone=new JLabel("Heating zone");zone.setLabelFor(ring);
        form.add(power);form.add(watts);
        form.add(zone);form.add(ring);
        JButton off=new JButton("Power off"),resume=new JButton("Restore "+d.watts()+" W");
        off.addActionListener(e->watts.setText("0"));
        resume.addActionListener(e->watts.setText(Double.toString(d.watts())));
        form.add(off);form.add(resume);
        if(plan.kind()==Kind.OIL){
            var angle=new JLabel("Inclination (°)   ±5");angle.setLabelFor(tilt);
            form.add(angle);form.add(tilt);
        }
        prompt(fmt("Replace schedule from %d to %d s    /    keep parent",t,plan.end()),form,()->{
            Plan p=plan.fork(t,Double.parseDouble(watts.getText()),ring.getSelectedIndex()==1,Double.parseDouble(tilt.getText()));
            calculate(p,t,true,"Branch "+t+" s");
        });
    }
    String cameraLine(){
        Camera c=camera;
        return time.getValue()+" "+c.yaw()+" "+c.pitch()+" "+c.distance()+" "+c.cx()+" "+c.cy()+" "+c.cz()+
            (c.section()?" 1 ":" 0 ")+field+" "+title;
    }
    void editShot(){
        require();stop();
        String first="0 "+cameraLine()+"\n";
        var area=source(shot==null?first+"300 "+current.last()+" -15 34 110 0 0 8 0 "+field+" Close\n":shot);
        area.getAccessibleContext().setAccessibleName("Legacy camera keyframes at 60 frames per second");
        var panel=new JPanel(new BorderLayout(0,6));panel.add(new JScrollPane(area));
        var add=new JButton("Insert current view");
        add.addActionListener(e->area.replaceSelection(cameraLine()));
        var header=new JPanel(new BorderLayout());header.add(new JLabel("Frame (60 fps)   second   yaw°   pitch°   range mm   aim xyz mm   section 0/1   field   caption"));
        header.add(add,BorderLayout.EAST);panel.add(header,BorderLayout.NORTH);
        panel.add(new JLabel("First frame 0. Use increasing frame numbers. Section changes cut. Playback may skip frames."),BorderLayout.SOUTH);
        prompt("Camera project    /    OK to apply and preview",panel,()->preview(area.getText()));
    }
    void choose(String op){
        stop();if(!op.equals("Open"))require();
        if(System.getProperty("os.name","").startsWith("Mac")){
            boolean read=op.equals("Open");
            var dialog=new FileDialog((Frame)SwingUtilities.getWindowAncestor(this),read?"Open a pan history, inputs, film or camera":op+" to a new file",read?FileDialog.LOAD:FileDialog.SAVE);
            try{
                if(directory!=null)dialog.setDirectory(directory.getAbsolutePath());
                if(!read)dialog.setFile(switch(op){
                    case "Save" -> "history.pan";case "Inputs" -> "setup.hob";case "CSV" -> "summary.csv";default -> "camera.mshot";
                });
                dialog.setVisible(true);
                if(dialog.getFile()==null)return;
                directory=new File(dialog.getDirectory());
                dispatch(op,directory.toPath().resolve(dialog.getFile()));return;
            }finally{dialog.dispose();}
        }
        JFileChooser chooser=new JFileChooser(directory);chooser.setDialogTitle(op);
        boolean open=op.equals("Open");
        if(!open)chooser.setSelectedFile(new File(chooser.getCurrentDirectory(),switch(op){
            case "Save" -> "history.pan";case "Inputs" -> "setup.hob";case "CSV" -> "summary.csv";default -> "camera.mshot";
        }));
        else chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
            "Histories, inputs and camera projects (.pan, .hob, .mshot, .film)","pan","hob","mshot","film"));
        int result=open?chooser.showOpenDialog(this):chooser.showSaveDialog(this);
        if(result!=JFileChooser.APPROVE_OPTION)return;
        directory=chooser.getCurrentDirectory();dispatch(op,chooser.getSelectedFile().toPath());
    }
    void dispatch(String op,Path path){
        if(op.equals("Open")){
            String name=path.getFileName().toString().toLowerCase(Locale.ROOT);
            if(name.endsWith(".mshot")){
                require();submit("Reading camera",true,u->{
                    Hob.need(Files.size(path)<65536,"Camera project too large");return Files.readString(path);
                },this::preview);
            }else if(name.endsWith(".hob")){
                submit("Reading plan",true,u->Hob.read(path),p->calculate(p,0,false,"Opened"));
            }else if(name.endsWith(".film"))PanDirector.openFile(this,path);
            else submit("Verifying history",true,u->Record.open(path),r->install(r,0,"Verified",false));
        }else{
            require();Record r=current;String keys=shot;
            Hob.need(!op.equals("Save shot")||keys!=null,"Apply a camera project first.");
            submit("Writing "+op,false,u->{
                switch(op){
                    case "CSV" -> r.csv(path);
                    case "Save" -> r.save(path);
                    case "Inputs" -> Files.writeString(path,r.p.text(),StandardOpenOption.CREATE_NEW);
                    case "Save shot" -> Files.writeString(path,keys,StandardOpenOption.CREATE_NEW);
                    default -> throw new IllegalArgumentException("Unknown export");
                }
                return path;
            },file->tell("Written   /   "+file.getFileName(),MINT));
        }
    }

    static JPanel padded(JPanel panel,int y,int x){panel.setBorder(new EmptyBorder(y,x,y,x));return panel;}
    static void stack(JPanel stack,Component item,int height){
        item.setMaximumSize(new Dimension(1000,height));item.setPreferredSize(new Dimension(238,height));
        if(item instanceof JComponent c)c.setAlignmentX(LEFT_ALIGNMENT);
        stack.add(item);
    }
    JComponent sidebar(){
        JPanel box=block(PANEL,null);box.setLayout(new BoxLayout(box,BoxLayout.Y_AXIS));padded(box,10,14);
        stack(box,tag("01     /     OBSERVATION"),20);
        stack(box,heading,22);stack(box,elapsed,20);
        box.add(Box.createVerticalStrut(8));
        for(int i=0;i<6;i++){
            JPanel line=block(PANEL,new BorderLayout());
            line.add(descriptions[i]=label("",TEXT,MUTED));
            line.add(readouts[i]=label("",MONO,IVORY),BorderLayout.EAST);
            stack(box,line,22);
        }
        box.add(Box.createVerticalStrut(7));
        stack(box,tag("BASE CENTRE    /    °C  ×  S"),20);
        stack(box,plot,76);
        box.add(Box.createVerticalStrut(9));
        stack(box,tag("02     /     SELECTED LOCATION"),20);
        detail.getAccessibleContext().setAccessibleName("Selected location and reading");
        caution.getAccessibleContext().setAccessibleName("Experiment scope and limitations");
        detail.setForeground(IVORY);stack(box,detail,50);
        JPanel links=block(PANEL,new GridLayout(1,2,5,0));
        links.add(button("History","Read the selected location at each recorded second",this::history));
        links.add(button("Centre","Inspect the first radial cell",()->{selected=1;refresh();}));
        stack(box,links,29);
        box.add(Box.createVerticalStrut(8));
        stack(box,label("03     /     SCOPE",BOLD.deriveFont(11f),GOLD),21);stack(box,caution,92);
        stack(box,tag("04     /     LEGACY CAMERA   ·   .mshot"),22);
        JPanel cameraTools=block(PANEL,new GridLayout(1,2,5,0));
        cameraTools.add(button("Camera","Edit the single-shot camera and preview at 60 fps",this::editShot));
        cameraTools.add(button("Save shot","Save legacy keyframes to a new file",()->choose("Save shot")));
        stack(box,cameraTools,29);
        box.add(Box.createVerticalGlue());
        JScrollPane scroll=new JScrollPane(box,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);scroll.setBorder(null);
        scroll.setPreferredSize(new Dimension(286,530));return scroll;
    }
    JComponent header(Runnable back){
        var name=block(INK,new BorderLayout(12,0));
        var controls=row(INK);
        if(browse!=null)controls.add(button("Explore","Select instruments, materials and experiments",()->{stop();browse.accept(this);}));
        if(back!=null)controls.add(button("Studio","Return to Kitchen",()->{stop();back.run();}));
        controls.add(label(" Frying pan  ",new Font(Font.SERIF,Font.PLAIN,23),IVORY));
        controls.add(trial);controls.add(run);
        controls.add(button("Edit","Edit current inputs, units and heating stages",this::edit));
        controls.add(button("Advanced","Inspect or edit the current HOB1 input file",this::advanced));
        trial.setToolTipText("Select a preset, then Run. Edit changes the current calculation.");
        name.add(controls);
        var files=row(INK,button("Open","Open inputs (.hob), a history (.pan), camera (.mshot) or film (.film)",()->choose("Open")),
            button("Save","Write a full .pan checkpoint journal to a new file",()->choose("Save")),
            button("Inputs","Save editable conditions and stages",()->choose("Inputs")),
            button("CSV","Export numerical observations",()->choose("CSV")),
            primary("Director","Frame shots and direct a film with recorded observations",this::direct));
        name.add(files,BorderLayout.EAST);
        JPanel bar=block(INK,new BorderLayout());
        bar.add(padded(name,3,8),BorderLayout.NORTH);
        var modes=row(PANEL);
        for(Field f:Field.values()){
            JButton b=button(f.toString(),"Inspect "+f+" on the current record",()->select(f));
            fields[f.ordinal()]=b;b.setEnabled(false);modes.add(b);
        }
        modes.add(button("Inventory","Inspect mass, volume, footprint and visualisation limits",this::inspectInventory));
        if(earlier!=null&&browse==null)modes.add(button("Earlier","Open earlier experiments",()->{stop();earlier.run();}));
        var navigation=row(PANEL,
            button("Home","Show entire pan",()->navigate(HobView.HOME)),
            button("Close","Look at the sample",()->navigate(new Camera(-15,34,110,0,0,8,false))),
            button("Above","View from overhead",()->navigate(new Camera(0,90,444,0,0,0,false))),
            button("Low","Look along the cooking surface",()->navigate(new Camera(-20,13,190,0,0,10,false))),
            button("Below","Look up at the base",()->navigate(new Camera(23,-51,480,0,0,0,false))),
            button("Section","Inspect the central plane",()->navigate(new Camera(0,10,110,0,0,8,true))));
        for(var toggle:new JCheckBox[]{mesh,neutral}){
            toggle.setForeground(IVORY);toggle.setOpaque(false);toggle.setFont(BOLD);
            toggle.addActionListener(e->refresh());
        }
        mesh.setToolTipText("Overlay the edges of calculated elements.");
        neutral.setToolTipText("Use a plain presentation material. Diagnostic fields keep their colours.");
        shape.setToolTipText("Reconstruct the body's upper face and eligible film cells. See Inventory for limits.");
        floor.setSelectedItem("10");floor.setToolTipText("Minimum depth of visible film. Zero includes all wet cells. No magnification.");
        floor.addActionListener(e->refresh());shape.addActionListener(e->refresh());
        room.addActionListener(e->changeRoom());
        var style=row(PANEL,tag("SURFACE"),shape,mesh,neutral,tag("FILM ≥ µm"),floor);
        var tools=block(PANEL,new BorderLayout());tools.add(style);tools.add(navigation,BorderLayout.EAST);
        var diagnostics=block(PANEL,new BorderLayout());
        diagnostics.add(modes);diagnostics.add(row(PANEL,tag("ROOM"),room),BorderLayout.EAST);
        bar.add(padded(diagnostics,0,5));bar.add(padded(tools,1,5),BorderLayout.SOUTH);
        return bar;
    }
    JComponent footer(){
        time.setOpaque(false);time.getAccessibleContext().setAccessibleName("Recorded time in seconds");
        time.addChangeListener(e->refresh());
        time.addMouseListener(new MouseAdapter(){@Override public void mousePressed(MouseEvent e){stop();}});
        time.addKeyListener(new KeyAdapter(){@Override public void keyPressed(KeyEvent e){stop();}});
        compare.setForeground(IVORY);compare.setOpaque(false);compare.setEnabled(false);compare.setFont(BOLD);
        compare.setToolTipText("Show the preceding run at the same second. Shorter records hold at their last second.");
        compare.addActionListener(e->{stop();if(current!=null){updateFields();refresh();}});
        speed.setSelectedIndex(2);speed.addActionListener(e->stop());branch.setEnabled(false);
        var strip=block(INK,new BorderLayout(8,0));
        strip.add(row(INK,play,button("Rewind","Go to the start",()->{stop();time.setValue(0);}),speed,cursor,button("Go to","Seek to an exact observation",this::seek)),BorderLayout.WEST);
        strip.add(time);
        strip.add(row(INK,compare,branch),BorderLayout.EAST);
        var footer=block(INK,new BorderLayout());footer.add(strip,BorderLayout.NORTH);
        var activity=block(INK,new BorderLayout(10,0));
        progress.setBackground(LINE);progress.setForeground(MINT);progress.setPreferredSize(new Dimension(115,18));progress.getAccessibleContext().setAccessibleName("Calculation progress");
        activity.add(status);
        activity.add(row(INK,progress,button("Cancel","Stop processing without replacing completed histories",this::cancel)),BorderLayout.EAST);
        footer.add(activity);
        return padded(footer,4,10);
    }
    public HobLab(Runnable back){this(back,null);}
    HobLab(Runnable back,String presetName){
        super(new BorderLayout(0,3));setBackground(INK);
        status.putClientProperty("html.disable",Boolean.TRUE); // Camera captions are plain text.
        add(header(back),BorderLayout.NORTH);add(sidebar(),BorderLayout.EAST);
        var stage=block(WELL,new BorderLayout());stage.add(view);
        var hint=block(WELL,new BorderLayout(8,0));hint.add(key);hint.add(guidance,BorderLayout.EAST);
        hint.add(balance,BorderLayout.NORTH);
        hint.add(label("Drag to orbit     /     Shift-drag to pan     /     Scroll to zoom     /     Click to inspect     /     Space to play",TEXT,MUTED),BorderLayout.SOUTH);
        stage.add(padded(hint,7,12),BorderLayout.SOUTH);add(stage);
        add(footer(),BorderLayout.SOUTH);
        int keymask=GraphicsEnvironment.isHeadless()?InputEvent.CTRL_DOWN_MASK:Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        for(int k:new int[]{KeyEvent.VK_S,KeyEvent.VK_O,KeyEvent.VK_G}){
            registerKeyboardAction(e->attempt(()->{
                if(k==KeyEvent.VK_G)seek();else choose(k==KeyEvent.VK_S?"Save":"Open");
            }),KeyStroke.getKeyStroke(k,keymask),WHEN_IN_FOCUSED_WINDOW);
        }
        trial.setSelectedItem(presetName==null?"Direct":presetName);preset();
    }
}
