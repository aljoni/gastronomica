package org.gastronomica;

import java.awt.*;
import java.awt.event.*;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import org.gastronomica.WokRun.*;
import org.gastronomica.WokRun.Event;
import org.gastronomica.WokChart.Field;
import static org.gastronomica.WokRun.Command.*;

/**
 * Optional live research window. Only the experiment executor touches a running solver.
 * The event thread receives detached frames and owns all visual history.
 */
public final class WokLab extends JPanel {
    static final Color INK=new Color(0x17181a), CHROME=new Color(0x202124),
        ASH=new Color(0xadb0b5), PAPER=new Color(0xf5f2ed), LINE=new Color(0x353639),
        EMBER=new Color(0xff994d), MINT=new Color(0x71d6c2), SKY=new Color(0x86bafb),
        ACTIVE=new Color(0x414246), SOFT=new Color(0x292a2d), RED=new Color(0xff9789);
    static final String TITLE="Gastronomica Lab — Breath of the Wok · Research";
    static Font font(int size,boolean bold){return new Font(Font.SANS_SERIF,bold?Font.BOLD:Font.PLAIN,size);}
    static String fmt(String pattern,Object... values){return String.format(Locale.ROOT,pattern,values);}
    static void right(Graphics2D g,String text,int edge,int y){
        g.drawString(text,edge-g.getFontMetrics().stringWidth(text),y);
    }
    static Graphics2D draw(Graphics graphics){
        Graphics2D g=(Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }
    static final class Button extends JButton {
        private final boolean accent;
        Button(String title,boolean accent,Runnable command) {
            super(title);
            this.accent=accent;
            setName(title);
            setFont(font(12,true));
            setFocusable(true);
            setBorder(new EmptyBorder(8,11,8,11));
            setContentAreaFilled(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addActionListener(e->command.run());
            getInputMap().put(KeyStroke.getKeyStroke("SPACE"),"none");
            getInputMap().put(KeyStroke.getKeyStroke("released SPACE"),"none");
            getInputMap().put(KeyStroke.getKeyStroke("ENTER"),"press");
            getInputMap().put(KeyStroke.getKeyStroke("released ENTER"),"release");
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=draw(graphics);
            int w=getWidth(),h=getHeight();
            boolean active=accent&&isEnabled();
            g.setColor(!isEnabled()?CHROME:active?EMBER:getModel().isRollover()||isSelected()?ACTIVE:SOFT);
            g.fillRoundRect(0,0,w,h,11,11);
            if(isFocusOwner()||isSelected()){
                g.setColor(isFocusOwner()?SKY:EMBER);
                g.drawRoundRect(1,1,w-3,h-3,10,10);
            }
            g.setFont(getFont());g.setColor(!isEnabled()?ASH:active?INK:PAPER);
            FontMetrics metrics=g.getFontMetrics();
            g.drawString(getText(),(w-metrics.stringWidth(getText()))/2,(h-metrics.getHeight())/2+metrics.getAscent());
            g.dispose();
        }
    }
    private static JLabel label(String text,Color c,int size,boolean bold){
        JLabel l=new JLabel(text);l.setForeground(c);l.setFont(font(size,bold));return l;
    }
    private static JPanel pane(LayoutManager layout,Color background) {
        JPanel p=new JPanel(layout);p.setBackground(background);p.setOpaque(background!=null);return p;
    }
    private static JPanel row(java.awt.Component... children) {
        JPanel p=pane(new GridLayout(1,children.length,5,0),null);
        for(var c:children) p.add(c);
        return p;
    }
    private static JPanel split(java.awt.Component left,java.awt.Component right) {
        JPanel p=pane(new BorderLayout(8,0),null);
        p.add(left,BorderLayout.WEST);p.add(right,BorderLayout.EAST);
        return p;
    }
    private static JPanel padded(JPanel p,int vertical,int horizontal) {
        p.setBorder(new EmptyBorder(vertical,horizontal,vertical,horizontal));return p;
    }

    private final ExecutorService lane=Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"Wok experiment");t.setDaemon(true);return t;
    });
    private WokRun run; // simulation lane only
    private Setup setup;
    final WokChart map=new WokChart(this::select);
    private final WokProbe probe=new WokProbe(map);
    private final JLabel power=label("",EMBER,18,true), heat=label("",PAPER,12,false),
            status=label("",MINT,12,true), description=label("",ASH,12,false),
            time=label("0.00 s",PAPER,21,true);
    final JSlider watts=new JSlider(0,2400,1200);
    private final double[] rates={.25,1,4,12};
    private final int[] portions={4,8,12,16};
    private final Button[] fields=new Button[Field.values().length], speeds=new Button[rates.length],
            doses=new Button[portions.length];
    private int dose=12;
    private double rate=1,debt;
    private boolean playing, failed, stopped, verifying, ticking;
    private long last;
    private int pending;
    private final Timer timer=new Timer(16,e->poll());
    private final Button play=new Button("Play",true,this::toggle);
    private final Button step=new Button("+1 frame",false,()->step(1));
    private final Button second=new Button("+1 s",false,()->step(WokRun.HZ));
    private final Button oil=new Button("Add oil",false,()->act(OIL,dose));
    private final Button insert=new Button("Insert sample",true,()->act(LOAD,0));
    private final Button stir=new Button("Stir · 3 s",false,()->act(STIR,0));
    private final Button toss=new Button("Toss · 3 s",false,()->act(TOSS,0));
    private final Button verify=new Button("Verify replay",false,this::verify);
    private final Button fresh=new Button("New session…",false,this::configure);
    private final Button reset=new Button("Reset",false,()->reset(setup));

    WokLab() {
        super(new BorderLayout(1,1));
        setBackground(LINE);
        JPanel title=pane(new FlowLayout(FlowLayout.LEFT,10,2),null);
        title.add(label("Gastronomica",PAPER,19,true));
        title.add(label("LAB   /   RESEARCH",EMBER,11,true));
        title.add(label("    Breath of the Wok",PAPER,18,false));
        JPanel top=split(title,row(verify,fresh));
        top.setOpaque(true);top.setBackground(CHROME);
        add(padded(top,12,15),BorderLayout.NORTH);
        JPanel left=pane(new BorderLayout(),INK);
        for(Field mode:Field.values()) {
            fields[mode.ordinal()]=new Button(mode.label,false,()->setField(mode));
        }
        JPanel head=pane(new BorderLayout(0,12),INK);
        head.add(split(status,description),BorderLayout.NORTH);
        head.add(row(fields));
        left.add(padded(head,14,15),BorderLayout.NORTH);
        left.add(map);
        JPanel toolbar=pane(new BorderLayout(15,0),CHROME);
        JPanel tick=pane(new FlowLayout(FlowLayout.LEFT,6,0),null);
        tick.add(play);tick.add(step);tick.add(second);tick.add(time);
        for(int i=0;i<rates.length;i++) {
            double speed=rates[i];
            speeds[i]=new Button(speed<1?"¼×":fmt("%.0f×",speed),false,()->{
                rate=speed;
                refresh();
            });
        }
        toolbar.add(tick,BorderLayout.WEST);
        toolbar.add(row(speeds));
        toolbar.add(reset,BorderLayout.EAST);
        left.add(padded(toolbar,14,12),BorderLayout.SOUTH);
        add(left);
        add(sidebar(),BorderLayout.EAST);
        bind("SPACE",play);bind("PERIOD",step);bind("S",stir);bind("T",toss);
        bind("LEFT",()->select(map.id-1));bind("RIGHT",()->select(map.id+1));
        setField(Field.STEEL);
        reset(new Setup(true,true,180));
    }
    private JPanel sidebar(){
        JPanel shell=pane(new BorderLayout(),INK);
        shell.setPreferredSize(new Dimension(340,640));
        JPanel controls=pane(new GridLayout(0,1,0,7),null);
        controls.add(split(label("ABSORBED POWER",ASH,11,true),power));
        watts.setName("Absorbed power");
        watts.setOpaque(false);
        watts.setMajorTickSpacing(600);
        watts.setMinorTickSpacing(100);
        watts.setSnapToTicks(true);
        watts.addChangeListener(e->power.setText(watts.getValue()+" W"));
        power.setText(watts.getValue()+" W");
        controls.add(watts);
        JPanel levels=pane(new GridLayout(1,5,5,0),null);
        for(int w:new int[]{0,600,1200,1800,2400}) levels.add(new Button(w==0?"Off":""+w,false,()->watts.setValue(w)));
        controls.add(levels);
        controls.add(heat);
        controls.add(split(label("OIL DOSE",ASH,11,true),oil));
        for(int i=0;i<doses.length;i++) {
            int grams=portions[i];
            doses[i]=new Button(grams+" g",false,()->{dose=grams;refresh();});
        }
        controls.add(row(doses));
        controls.add(insert);
        controls.add(row(stir,toss));
        controls.setPreferredSize(new Dimension(290,287));
        JPanel stack=pane(new BorderLayout(0,14),INK);
        stack.add(controls,BorderLayout.NORTH);stack.add(probe);
        JScrollPane scroll=new JScrollPane(padded(stack,13,18),JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(25);
        shell.add(scroll);
        JLabel footer=label("Experimental model   ·   No food safety assessment",ASH,11,false);
        footer.setHorizontalAlignment(SwingConstants.CENTER);
        footer.setBorder(new EmptyBorder(8,0,12,0));
        shell.add(footer,BorderLayout.SOUTH);
        return shell;
    }
    private void bind(String key,Button button){bind(key,()->button.doClick(0));}
    private void bind(String key,Runnable action){
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),key);
        getActionMap().put(key,new AbstractAction(){
            public void actionPerformed(ActionEvent e){action.run();}
        });
    }
    private void select(int id) {
        if(map.count()>0)map.id=Math.floorMod(id,map.count());
        map.repaint();probe.repaint();
    }
    private void setField(Field f){
        map.field=f;
        for(int i=0;i<fields.length;i++)fields[i].setSelected(f.ordinal()==i);
        map.repaint();
    }
    private void configure(){
        pause();
        var vessel=new JComboBox<>(new String[]{"Carbon steel wok","Flat steel control"});
        var source=new JComboBox<>(new String[]{"Ring","Centre"});
        vessel.setSelectedIndex(setup.curved()?0:1);
        source.setSelectedIndex(setup.ring()?0:1);
        var temperature=new JSpinner(new SpinnerNumberModel(setup.initialC(),20,250,1));
        Object[] form={"Replace the current wok session?","Vessel",vessel,"Burner",source,
                "Initial steel temperature (°C)",temperature};
        if(JOptionPane.showConfirmDialog(this,form,"New research session",
                JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION) {
            try { temperature.commitEdit(); }
            catch(java.text.ParseException ex){
                JOptionPane.showMessageDialog(this,"Enter a temperature between 20 and 250 °C.");
                return;
            }
            reset(new Setup(vessel.getSelectedIndex()==0,source.getSelectedIndex()==0,(int)temperature.getValue()));
        }
    }

    void reset(Setup next) {
        pause();failed=false;verifying=false;
        setup=next;
        rate=1;
        watts.setValue(1200);dose=12;
        description.setText(fmt("%s    /    %s    /    %d °C start",
                setup.curved()?"Wok":"Flat",setup.ring()?"Ring":"Centre",setup.initialC()));
        status.setToolTipText(null);
        submit(()->{run=new WokRun(next);return run.display();},true);
    }
    private void submit(Supplier<Display> job, boolean reset) {
        pending++;
        refresh();
        lane.execute(()->{
            try {
                Display d=job.get();
                SwingUtilities.invokeLater(()->finish(d,reset,null));
            } catch(RuntimeException ex) {
                SwingUtilities.invokeLater(()->finish(null,false,ex));
            }
        });
    }
    private void finish(Display d,boolean reset,RuntimeException ex){
        if(stopped)return;
        pending--;
        ticking=false;
        if(ex!=null) {
            failed=true;pause();verifying=false;
            status.setText("Stopped   /   Reset to continue");
            refresh();
            status.setForeground(RED);
            status.setToolTipText(ex.getMessage());
            return;
        }
        if(reset) failed=false;
        if(failed) {refresh();return;}
        boolean passed=verifying;
        verifying=false;
        map.accept(d,reset);
        probe.repaint();
        refresh();
        if(passed)status.setText("Replay matched    /    Paused");
    }
    private void act(Command kind,int value) {
        submit(()->run.apply(new Event(kind,value)),false);
        if(kind==LOAD)setField(Field.MATERIAL);
        if(kind==OIL)setField(Field.OIL);
    }
    private void step(int ticks) {
        int w=watts.getValue();
        submit(()->run.apply(new Event(STEP,w,ticks)),false);
    }
    private void verify(){
        verifying=true;
        submit(()->{run.verify();return run.display();},false);
    }
    private void pause(){playing=false;timer.stop();refresh();}
    private void toggle(){
        if(playing){pause();return;}
        playing=true;debt=0;last=System.nanoTime();
        timer.start();refresh();
    }
    private void poll() {
        long now=System.nanoTime();
        debt=minDebt(debt+(now-last)*1e-9*WokRun.HZ*rate);
        last=now;
        if(playing && pending==0 && debt>=1) {
            int n=(int)debt;debt-=n;ticking=true;step(n);
        }
    }
    // Limit one request to a quarter simulated second if the host falls behind.
    private static double minDebt(double ticks){return Math.min(15,ticks);}
    private void refresh(){
        var d=map.s;
        // One control command can queue immediately after a clock pulse.
        boolean ready=(pending==0 || (ticking && pending==1)) && !failed && d!=null;
        boolean idle=ready&&!playing&&pending==0;
        boolean canAct=ready&&d.loaded()&&d.remaining()==0;
        verify.setEnabled(idle);fresh.setEnabled(ready||pending==0);reset.setEnabled(ready||pending==0);
        play.setText(playing?"Pause":"Play");play.setEnabled(playing||ready);
        step.setEnabled(idle);second.setEnabled(idle);
        oil.setEnabled(ready&&!d.oilAdded()&&!d.loaded());
        insert.setEnabled(ready&&!d.loaded());
        stir.setEnabled(canAct);toss.setEnabled(canAct);
        for(int i=0;i<speeds.length;i++)speeds[i].setSelected(rate==rates[i]);
        for(int i=0;i<doses.length;i++){
            doses[i].setSelected(dose==portions[i]);
            doses[i].setEnabled(oil.isEnabled());
        }
        if(d==null||failed)return;
        insert.setText(d.loaded()?fmt("%d parcels   ·   %.1f g oil",map.count(),d.stat("oilG")):"Insert sample");
        oil.setText(d.oilAdded()?fmt("%.1f g in vessel",d.stat("oilG")):"Add oil");
        heat.setText(fmt("Steel   %.1f °C mean     ·     %.1f °C peak",d.stat("steelC"),d.stat("peakC")));
        time.setText(fmt("%.2f s",d.stat("t")));
        status.setForeground(MINT);
        status.setText(verifying?"Verifying replay…":(playing?"Running":"Paused")+"    /    "+
                (d.remaining()>0?fmt("%s   %.2f s",d.motion(),d.remaining()/60.):"Rest"));
    }
    boolean settled(){return pending==0;}
    String statusText(){return status.getText();}
    void stop(){stopped=true;timer.stop();lane.shutdownNow();}
    /** Window ownership closes the research session together with desktop Lab. */
    public static Window open(Window owner){
        JDialog window=new JDialog(owner,TITLE,Dialog.ModalityType.MODELESS);
        WokLab lab=new WokLab();
        window.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        window.setContentPane(lab);
        Rectangle bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        window.setMinimumSize(new Dimension(Math.min(bounds.width,1020),Math.min(bounds.height,625)));
        window.setSize(Math.min(bounds.width,1260),Math.min(bounds.height,825));
        window.addWindowListener(new WindowAdapter(){
            @Override public void windowClosed(WindowEvent e){lab.stop();}
        });
        window.setLocationRelativeTo(owner);
        window.setVisible(true);
        return window;
    }
    public static void main(String[] args){
        SwingUtilities.invokeLater(()->{
            JDialog window=(JDialog)open(null);
            if(args.length==1 && "--window-check".equals(args[0])){
                // Used only by the packaged Mac smoke test. No desktop capture or synthetic events.
                WokLab lab=(WokLab)window.getContentPane();
                var check=new Timer(1200,event->{
                    if(!window.isShowing() || !lab.settled() || lab.failed || lab.map.s==null ||
                            lab.map.s.tick()!=0 || lab.map.getWidth()<=0) System.exit(1);
                    System.out.println("Live research window ready with a detached initial observation.");
                    window.dispose();
                });
                check.setRepeats(false);
                check.start();
            }
        });
    }
}
