package org.gastronomica.lab.layers;

import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicSliderUI;

import static org.gastronomica.lab.layers.Fields.*;
import static org.gastronomica.lab.layers.Inspector.*;

/** Desktop research panel. Simulation and verification belong to the CLI, independent of this recording viewer. */
@SuppressWarnings("serial")
public final class LasagneLab extends JPanel {
    private final Solver solver;
    final Inspector inspector=new Inspector(this::seek);
    final JSlider timeline=new JSlider(0,1,0);
    private final JLabel message=label("",ASH,12,false);
    private final JLabel time=label("",PAPER,15,true);
    private final JLabel stage=label("",TEAL,12,true);
    final Button play=new Button("Play",true,this::play);
    final Button next=new Button("+",false,()->seek(inspector.frame+1));
    final Button previous=new Button("−",false,()->seek(inspector.frame-1));
    final Button field=new Button("Temperature",false,this::fields);
    final Button primary=new Button("Oven",false,()->alternate(false));
    final Button reference=new Button("160 °C",false,()->alternate(true));
    final Button transfer=new Button("Transfer",false,this::transfer);
    final Button configure=new Button("New run…",false,this::configure);
    final Button replay=new Button("Verify replay…",false,()->simulate(null));
    final Button open=new Button("Open…",false,this::choose);
    final Button speed=new Button("60×",false,this::faster);
    final Button jump=new Button("Stage…",false,this::events);
    final Button[] tabs=new Button[View.values().length];
    private final Timer clock=new Timer(33,e->advance(System.nanoTime()));
    private final int[] rates={1,12,60,240};
    private int rate=2;
    private boolean busy,updating;
    private long lastTick;
    private double elapsed;

    static final class Button extends JButton {
        private final boolean accent;
        Button(String name,boolean accent,Runnable work) {
            super(name);
            this.accent=accent;
            setFont(font(12,true));setBorder(new EmptyBorder(8,14,8,14));
            setOpaque(false);setContentAreaFilled(false);setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addActionListener(e->work.run());
            getInputMap().put(KeyStroke.getKeyStroke("SPACE"),"none");
            getInputMap().put(KeyStroke.getKeyStroke("released SPACE"),"none");
            getInputMap().put(KeyStroke.getKeyStroke("ENTER"),"press");
            getInputMap().put(KeyStroke.getKeyStroke("released ENTER"),"release");
        }
        @Override protected void paintComponent(Graphics original) {
            var g=graphics(original);
            int w=getWidth(),h=getHeight();
            boolean lit=accent&&isEnabled();
            g.setColor(lit?EMBER:isSelected()?new Color(0x53382a):
                getModel().isRollover()?LINE:PLUM);
            g.fillRoundRect(0,0,w,h,10,10);
            if (isFocusOwner() || isSelected()) {
                g.setColor(isFocusOwner()?SKY:EMBER);g.drawRoundRect(1,1,w-3,h-3,9,9);
            }
            g.setFont(getFont());g.setColor(!isEnabled()?ASH:lit?BASE:isSelected()?EMBER:PAPER);
            var fm=g.getFontMetrics();
            g.drawString(getText(),(w-fm.stringWidth(getText()))/2,(h-fm.getHeight())/2+fm.getAscent());
            g.dispose();
        }
    }
    private static JLabel label(String text,Color color,int size,boolean bold) {
        var l=new JLabel(text);l.setForeground(color);l.setFont(font(size,bold));return l;
    }
    private static JPanel row(Component... children) {
        var panel=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));panel.setOpaque(false);
        for (var c:children) panel.add(c);
        return panel;
    }
    private static JPanel bar(Component left,Component center,Component right,int h) {
        var p=new JPanel(new BorderLayout(10,0));p.setBorder(new EmptyBorder(h,14,h,14));p.setBackground(BAR);
        p.add(left,BorderLayout.WEST);
        if (center!=null) p.add(center,BorderLayout.CENTER);
        p.add(right,BorderLayout.EAST);
        return p;
    }
    private static void width(JComponent component,int n) {
        component.setPreferredSize(new Dimension(n,32));
    }

    LasagneLab(Solver cli) {
        super(new BorderLayout(0,1));
        solver=cli;
        setBackground(LINE);
        var brand=row(label("Gastronomica",PAPER,20,true),label(" LAB   /   RESEARCH",EMBER,11,true),
            label("     The Art of Lasagne",PAPER,17,false));
        var header=new JPanel(new BorderLayout(0,1));header.setBackground(LINE);
        header.add(bar(brand,null,row(open,configure,replay),13),BorderLayout.NORTH);
        for (var v:View.values()) tabs[v.ordinal()]=new Button(v.title,false,()->select(v));
        width(field,188);
        header.add(bar(row(tabs),stage,row(transfer,primary,reference,field),9),BorderLayout.SOUTH);
        add(header,BorderLayout.NORTH);
        add(inspector,BorderLayout.CENTER);
        var footer=new JPanel(new BorderLayout(0,1));footer.setBackground(LINE);
        width(play,72);width(speed,65);width(time,155);
        timeline.setOpaque(false);
        timeline.setUI(new BasicSliderUI(timeline) {
            @Override public void paintTrack(Graphics original) {
                var g=graphics(original);int y=trackRect.y+trackRect.height/2;
                g.setColor(LINE);g.fillRoundRect(trackRect.x,y-2,trackRect.width,4,4,4);
                g.setColor(EMBER);
                g.fillRoundRect(trackRect.x,y-2,xPositionForValue(timeline.getValue())-trackRect.x,4,4,4);
                g.dispose();
            }
            @Override public void paintThumb(Graphics original) {
                var g=graphics(original);
                g.setColor(timeline.isFocusOwner()?SKY:PAPER);
                g.fillOval(thumbRect.x+thumbRect.width/2-6,thumbRect.y+thumbRect.height/2-6,12,12);
                g.dispose();
            }
            @Override protected TrackListener createTrackListener(JSlider slider) {
                return new TrackListener() {
                    @Override public void mousePressed(MouseEvent e) {set(e);}
                    @Override public void mouseDragged(MouseEvent e) {set(e);}
                    private void set(MouseEvent e) {
                        if (slider.isEnabled()) {
                            slider.requestFocusInWindow();pause();seek(valueForXPosition(e.getX()));
                        }
                    }
                };
            }
        });
        timeline.addChangeListener(e->{if (!updating) {pause();seek(timeline.getValue());}});
        footer.add(bar(row(play,previous,next,time),timeline,row(label("min:s ",ASH,11,true),speed,jump),11),BorderLayout.NORTH);
        footer.add(bar(row(message),null,row(label("Experimental model   ·   No food safety assessment",ASH,12,false)),8),
            BorderLayout.SOUTH);
        add(footer,BorderLayout.SOUTH);
        key("SPACE",this::play);key("LEFT",()->seek(inspector.frame-1));key("RIGHT",()->seek(inspector.frame+1));
        key("UP",()->stepCell(1));key("DOWN",()->stepCell(-1));key("HOME",()->seek(0));key("END",()->seek(inspector.last()));
        for (String arrow:new String[]{"UP","DOWN","LEFT","RIGHT","HOME","END"}) {
            timeline.getInputMap().put(KeyStroke.getKeyStroke(arrow),"none");
        }
        message.setText(cli.ready()?"New run… for CLI defaults   ·   Open… for a study folder":"Viewer ready   ·   Build the CLI to run experiments");
        updateButtons();
    }
    private void key(String key,Runnable fn) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),key);
        getActionMap().put(key,new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {if (inspector.study!=null) fn.run();}
        });
    }
    void bind(Study study,String result) {
        pause();
        inspector.bind(study);
        String source=study.directory().getFileName().toString();
        if (source.length()>34) source=source.substring(0,31)+"…";
        message.setText(result+"   /   "+source+"   /   "+(study.checked()?"SHA-256 matched":"Unverified · no manifest"));
        message.setToolTipText(study.directory().toString());
        primary.setText(f("%.1f °C",study.config().get("oven")));
        refresh();
    }
    private void updateButtons() {
        boolean loaded=inspector.study!=null;
        boolean layers=loaded && inspector.page==View.LAYERS;
        for (var c:new JComponent[]{play,previous,next,timeline,field,jump,speed}) c.setEnabled(loaded);
        for (var b:tabs) b.setEnabled(loaded);
        primary.setVisible(layers);reference.setVisible(layers);
        transfer.setVisible(layers);transfer.setSelected(inspector.assembly);
        transfer.setToolTipText("Show this layer's origin, load and net water change");
        open.setEnabled(!busy);
        replay.setEnabled(!busy && solver.ready() && loaded && inspector.study.checked());
        configure.setEnabled(!busy && solver.ready());
        configure.setToolTipText(solver.ready()?"Choose inputs and run the CLI":"Build the CLI first");
        replay.setToolTipText("Requires the CLI and a complete recording with SHA256SUMS");
        reference.setToolTipText("Fixed 160 °C comparison");
    }
    void select(View v) {
        pause();inspector.showView(v);refresh();
    }
    private void refresh() {
        for (var v:View.values()) tabs[v.ordinal()].setSelected(inspector.page==v);
        primary.setSelected(!inspector.reference);reference.setSelected(inspector.reference);
        updateButtons();
        field.setText(inspector.field.name+"   ▾");
        seek(inspector.frame);
    }
    private void alternate(boolean value) {
        inspector.reference=value;inspector.setField(inspector.field);refresh();
    }
    private void transfer() {
        inspector.assembly=!inspector.assembly;
        transfer.setSelected(inspector.assembly);
        inspector.repaint();
    }
    private void fields() {
        var menu=new JPopupMenu();
        for (var v:inspector.page.fields) {
            var item=new JMenuItem(v.label());menu.add(item);
            item.addActionListener(e->metric(v));
        }
        menu.show(field,0,field.getHeight());
    }
    void metric(Field choice) {inspector.setField(choice);refresh();}
    private void events() {
        var menu=new JPopupMenu();
        String past="";
        for (int i=0;i<=inspector.last();i++) {
            String current=inspector.action(i);
            if (!current.equals(past)) {
                int target=i;
                var item=new JMenuItem(clock(inspector.seconds(i))+"    "+current);menu.add(item);
                item.addActionListener(e->{pause();seek(target);});
                past=current;
            }
        }
        menu.show(jump,jump.getWidth()-menu.getPreferredSize().width,-menu.getPreferredSize().height);
    }
    void seek(int i) {
        if (inspector.study==null) return;
        int end=inspector.last();
        inspector.frame=Math.max(0,Math.min(end,i));
        updating=true;
        timeline.setMaximum(end);timeline.setValue(inspector.frame);
        updating=false;
        time.setText(clock(inspector.seconds(inspector.frame))+"  /  "+clock(inspector.seconds(end)));
        stage.setText(inspector.action(inspector.frame).toUpperCase(java.util.Locale.ROOT));
        previous.setEnabled(inspector.frame>0);next.setEnabled(inspector.frame<end);
        if (inspector.frame==end) pause();
        inspector.repaint();
    }
    void stepCell(int change) {
        if (inspector.page!=View.LAYERS) return;
        inspector.cell=Math.max(0,Math.min(inspector.batch().size()-1,inspector.cell+change));
        inspector.repaint();
    }
    private void faster() {
        rate=(rate+1)%rates.length;
        speed.setText(rates[rate]+"×");
    }
    void pause() {clock.stop();play.setText("Play");}
    void play() {
        if (clock.isRunning()) {pause();return;}
        if (inspector.frame==inspector.last()) seek(0);
        lastTick=System.nanoTime();elapsed=0;clock.start();play.setText("Pause");
    }
    void advance(long now) {
        if (!clock.isRunning()) return;
        elapsed+=Math.max(0,(now-lastTick)*1e-9)*rates[rate]/inspector.seconds(1);
        lastTick=now;
        int count=(int)elapsed;elapsed-=count;
        if (count>0) seek(inspector.frame+count);
    }
    static Path recordings() {
        Path home=Path.of(System.getProperty("user.home"));
        if (System.getProperty("os.name").startsWith("Mac"))
            return home.resolve("Library/Application Support/Gastronomica/Lasagne");
        String base=System.getenv(Solver.windows()?"LOCALAPPDATA":"XDG_DATA_HOME");
        Path root=base!=null && !base.isBlank() && Path.of(base).isAbsolute()
            ? Path.of(base) : home.resolve(Solver.windows()?"AppData/Local":".local/share");
        return root.resolve("gastronomica-lab/experiments/lasagne");
    }
    private Path folder(String caption,boolean writing) {
        var chooser=new JFileChooser();
        Path start=recordings();
        if (!writing && inspector.study!=null) start=inspector.study.directory().getParent();
        // A recording can live on read-only media. Choose a writable parent separately.
        if (writing) {
            try {java.nio.file.Files.createDirectories(start);}
            catch (java.io.IOException ignored) { /* Allow any other parent via the chooser. */ }
        }
        if (start!=null && java.nio.file.Files.isDirectory(start)) chooser.setCurrentDirectory(start.toFile());
        chooser.setDialogTitle(caption);chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION) return null;
        return chooser.getSelectedFile().toPath();
    }
    private void choose() {
        pause();
        var path=folder("Open a completed study folder",false);
        if (path!=null) background("Reading recording…",()->Study.read(path),v->bind(v,"Recording"));
    }
    private void configure() {
        pause();
        background("Reading CLI settings…",solver::defaults,defaults->{
            Map<String,Double> start=inspector.study==null?defaults:inspector.study.config();
            var controls=new JPanel(new GridLayout(0,4,10,7));
            var edits=new LinkedHashMap<String,JTextField>();
            Solver.LABELS.forEach((k,title)->{
                var input=new JTextField(start.getOrDefault(k,defaults.get(k)).toString(),9);
                edits.put(k,input);
                controls.add(new JLabel(title));controls.add(input);
            });
            var hint=new JLabel((inspector.study==null?"CLI defaults.":"Inputs start from this recording.")+
                " Baking and rest use 10 s increments.");
            var reset=new JButton("Use CLI defaults");
            reset.addActionListener(e->edits.forEach((k,t)->t.setText(defaults.get(k).toString())));
            while (JOptionPane.showConfirmDialog(this,new Object[]{hint,controls,reset},
                "New recording",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION) {
                try {
                    var values=new LinkedHashMap<String,Double>();
                    for (var item:edits.entrySet()) {
                        double n=Double.parseDouble(item.getValue().getText());
                        if (!Double.isFinite(n)) throw new NumberFormatException();
                        values.put(item.getKey(),n);
                    }
                    simulate(values);break;
                } catch (NumberFormatException e) {
                    hint.setText("Use finite numbers and a decimal point in all fields.");
                }
            }
        });
    }
    private void simulate(Map<String,Double> settings) {
        pause();
        boolean verifying=settings==null;
        Path input=verifying?inspector.study.directory():null;
        String name=(verifying?"replay-":"study-")+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path parent=folder("Choose parent for new folder "+name,true);
        if (parent==null) return;
        Path out=parent.resolve(name);
        background(verifying?"Reproducing and comparing every study file…":"Running preparation and both oven conditions…",
            ()->solver.simulate(out,settings,input),v->bind(v,verifying?"Replay matched":"New run"));
    }
    private <T> void background(String status,Callable<T> action,Consumer<T> success) {
        busy=true;updateButtons();
        String original=message.getText();message.setText(status);
        new SwingWorker<T,Void>() {
            @Override protected T doInBackground() throws Exception {return action.call();}
            @Override protected void done() {
                busy=false;updateButtons();message.setText(original);
                try {success.accept(get());}
                catch (Exception e) {
                    Throwable cause=e.getCause()==null?e:e.getCause();
                    JTextArea error=new JTextArea(cause.toString(),7,50);
                    error.setEditable(false);error.setLineWrap(true);error.setWrapStyleWord(true);
                    JOptionPane.showMessageDialog(LasagneLab.this,new JScrollPane(error),
                        "Operation unsuccessful",JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }
    /** Open an independent study without replacing the host's current experiment. */
    public static Window open(Window owner) {
        return new LasagneLab(Solver.from("--bundled")).window(owner);
    }
    JFrame window() {return (JFrame)window(null);}
    private Window window(Window owner) {
        String title="Gastronomica Lab   ·   The Art of Lasagne   ·   Research";
        Window frame;
        if (owner==null) {
            var f=new JFrame(title);
            f.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            frame=f;
        } else {
            var dialog=new JDialog(owner,title,Dialog.ModalityType.MODELESS);
            dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            frame=dialog;
        }
        var screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        boolean small=screen.width<1080 || screen.height<710;
        if (small) setPreferredSize(new Dimension(1080,710));
        ((RootPaneContainer)frame).setContentPane(small?new JScrollPane(this):this);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                if (busy) {
                    JOptionPane.showMessageDialog(frame,"Wait for the active operation to finish before closing.");
                    return;
                }
                pause();frame.dispose();
            }
        });
        frame.setMinimumSize(new Dimension(Math.min(screen.width,1080),Math.min(screen.height,710)));
        frame.setSize(Math.min(screen.width,1320),Math.min(screen.height,856));
        frame.setLocationRelativeTo(owner);frame.setVisible(true);
        return frame;
    }
    public static void main(String[] args) throws Exception {
        if (args.length<1 || args.length>2) throw new IllegalArgumentException("Use --bundled [RECORDING]");
        Solver cli=Solver.from(args[0]);
        boolean check=args.length==2 && "--window-check".equals(args[1]);
        if (check) cli.defaults();
        Study data=!check && args.length==2?Study.read(Path.of(args[1])):null;
        SwingUtilities.invokeAndWait(()->{
            var lab=new LasagneLab(cli);
            if (data!=null) lab.bind(data,"Recording");
            var frame=lab.window();
            if (check) {
                Timer timer=new Timer(1200,event->{
                    boolean visible=frame.isShowing() && lab.inspector.isShowing() && lab.inspector.getWidth()>0;
                    boolean ready=lab.configure.isEnabled() && lab.open.isEnabled() && !lab.replay.isEnabled();
                    frame.dispatchEvent(new WindowEvent(frame,WindowEvent.WINDOW_CLOSING));
                    if (!visible || !ready || frame.isDisplayable()) {
                        System.err.println("Lasagne window check failed.");
                        System.exit(1);
                    }
                    System.out.println("PASS Lasagne window, CLI inputs, Open, New run and shutdown");
                });
                timer.setRepeats(false);
                timer.start();
            }
        });
    }
}
