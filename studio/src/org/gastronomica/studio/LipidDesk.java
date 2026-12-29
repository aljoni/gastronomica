package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;
import javax.swing.*;
import static org.gastronomica.studio.Look.*;
import static org.gastronomica.studio.LipidProject.*;
import static org.gastronomica.studio.LipidView.*;

/** One isolated research window. Playback only reads immutable Core snapshots. */
final class LipidDesk implements Inspector {
    private static LipidDesk active;
    private static final String TITLE="Gastronomica Studio   /   Lipids     ·     Studio 0.3.0 Alpha";
    private static final int[] SPEEDS={1,6,12,30,60};
    private static final String INTRO="""
            Compare two small samples of anhydrous milk fat. A bath heats
            the base. Each cell exchanges heat with its neighbours, but
            liquid only leaves when you choose to withdraw it.

            Cooling here does not turn liquid back into solid. Reheating
            melts more only above each cell’s previous peak temperature.
            This is an assumption. It excludes whole butter and spreading.
            No independent physical validation.
            """;
    private static final String GUIDE="""
            Explore two histories
              Press Play to revisit the calculation, or click the time ruler. The clock
              shows simulated time. The maps hold the last recorded 10 s state.
              A and B share an apparatus. In B, change a bath or draw, then Calculate.
              The last common record is reused. The original A stays intact
              for edits to B. Fixture edits restart both. Save B before replacing it.
              First bath ends at 240 s. Final bath starts at 360 s. A draw is taken
              after the heat step at the marked time, before the next bath step.
              An edited plan is a draft. Charts always show the labelled calculated pair.

              Use Draw here on any recorded point from 130–290 s to move B’s
              withdrawal. Use a non-zero percentage to activate it. Draft B shows
              the planned bath and draw separately. The trace is always calculated.
              Undo / Redo recall inputs only. Recalculate after a change.

            Read a section
              Select a cell on either map. Both probes follow it. At the default
              angle X grows right, Y towards the back and Z up from the bath.
              Rotate then drag the block to orbit. Double-click while rotating
              to reset. Choose Probe to resume cell picking. Indices start at 1.
              Cut block hides layers above Z. Dashes mark the full fixture.
              Pick on the exposed upper face. All colours use nearest cells.
              Colours use the fixed key. The white box identifies the probe.
              Traces join 10 s records to guide the eye and break at a draw.
              Each mass bar shows solid, liquid, then the withdrawn share in grey.
              Peak − now is a local temperature difference in kelvin. It is not
              a cooling rate. pp means percentage points. Means are by cell.

            Keyboard
              Map arrows move along material axes. Page Up / Down changes layer.
              Shift + arrows rotates the block. Shift + Home resets its angle.
              Timeline arrows step, Up / Down jump to the previous / next event,
              Home or End seeks. D stages a draw here. Space plays or pauses outside
              other controls. Command or Control + Enter calculates a draft.
              Command or Control + Z undoes. Add Shift to redo.
              Use a fresh filename on a local disk with hard links (e.g. APFS).
              Save a new .lipid file before switching histories. Open reconstructs
              both runs and checks all recorded results against stored digests.
            """;
    static void open(Path path){open(path,null);}
    static void open(Path path,GraphicsConfiguration screen) {
        if(active!=null){active.frame.setState(Frame.NORMAL);active.frame.toFront();return;}
        var desk=new LipidDesk(path);
        var w=new JFrame(TITLE,screen);
        desk.frame=w;
        w.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        w.addWindowListener(new WindowAdapter(){
            @Override public void windowClosing(WindowEvent e){if(mayClose())shutdown();}
        });
        var display=w.getGraphicsConfiguration();
        var area=new Rectangle(display.getBounds());
        var inset=Toolkit.getDefaultToolkit().getScreenInsets(display);
        area.setBounds(area.x+inset.left,area.y+inset.top,area.width-inset.left-inset.right,area.height-inset.top-inset.bottom);
        int width=Math.min(1400,area.width-14),height=Math.min(920,area.height-22);
        w.setContentPane(desk.viewport());
        w.setSize(width,height);w.setLocation(area.x+(area.width-width)/2,area.y+(area.height-height)/2);
        if(Desktop.isDesktopSupported()&&Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_HANDLER))
            Desktop.getDesktop().setQuitHandler((e,reply)->{if(Studio.quitAll())reply.performQuit();else reply.cancelQuit();});
        active=desk;
        w.setVisible(true);desk.agree.requestFocusInWindow();
    }
    JScrollPane viewport(){
        root.setPreferredSize(new Dimension(1130,750));
        var scroll=new JScrollPane(root);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getHorizontalScrollBar().setUnitIncrement(32);
        scroll.getVerticalScrollBar().setUnitIncrement(32);
        revealFocus(root);
        return scroll;
    }
    private void revealFocus(Container parent){
        for(var c:parent.getComponents()){
            if(c instanceof JComponent target && target.isFocusable())
                target.addFocusListener(new FocusAdapter(){
                    @Override public void focusGained(FocusEvent event){
                        if(target.isShowing())
                            target.scrollRectToVisible(new Rectangle(0,0,target.getWidth(),target.getHeight()));
                    }
                });
            if(c instanceof Container child)revealFocus(child);
        }
    }
    static boolean mayClose(){return active==null || active.mayReplace();}
    static void shutdown(){if(active!=null){active.dispose();active.frame.dispose();active=null;}}
    void dispose(){stop();if(job!=null)job.cancel(true);generation++;worker.shutdownNow();}

    final JPanel root=panel(new BorderLayout(12,10),BG,14,17);
    private JFrame frame;
    private final CardLayout cards=new CardLayout();
    private final JPanel body=panel(cards,BG,0,0);
    private final JLabel status=label("",12,SUB,false), time=label("",14,INK,true),
            recordLabel=label("",12,SUB,false), difference=label("",13,INK,true),
            size=label("",13,INK,true), steps=label("",12,SUB,false), layerName=tag("Z 01 / 08"),
            state=label("",12,COOL,true);
    final JComboBox<String> speed=list("Playback speed",84,List.of("1×","6×","12×","30×","60×")),
            slice=list("Section",132,Arrays.stream(Plane.values()).map(p->p.name).toList()),
            field=list("Scientific field",182,Arrays.stream(Field.values()).map(f->f.name).toList()),
            first=number("B bath at zero, °C",10,35,1), middle=number("B bath from 240 s, °C",10,35,1),
            last=number("B bath from 360 s, °C",10,35,1), at=number("B withdrawal time in seconds",130,290,10),
            percent=number("B liquid withdrawal, percent",0,60,1);
    final JComboBox<String> study=choice(Arrays.stream(LipidStudies.values()).map(Object::toString).toList());
    private final LipidDelta deltaSummary=new LipidDelta();
    private final LipidEdits edits=new LipidEdits();
    final Btn agree=button("Accept cooling assumption  ·  Explore","Open the experiment using fixed inventories during cooling",this::start).primary(),
            rotate=button("Rotate","Turn both blocks by dragging. Double-click resets the angle.",this::toggleRotate),
            flow=button("Flow lab","Open a separate pre-wetted strip experiment. No transfer from these cells.",()->{stop();FlowDesk.open();}),
            undo=button("Undo","Recall previous inputs · Command or Control + Z",()->recall(false)),
            redo=button("Redo","Recall next inputs · Command or Control + Shift + Z",()->recall(true)),
            drawHere=button("Draw here","Move B’s draw to this record (130–290 s, positive percentage)",this::drawAtCursor),
            next=button("Next","Seek the next calculated draw, bath change or end",()->jump(true)),
            play=button("Play","Watch recorded states · Space",this::toggle).primary(),
            cancel=button("Cancel","Stop calculation and retain the previous pair",this::cancel),
            calculate=button("Calculate B","Apply draft, keeping A intact",this::calculate).primary(),
            discard=button("Revert","Restore the calculated settings",this::revert),
            match=button("Match A","Stage a no-change control",()->{if(data()!=null){setPlan(data().input().a());draft();}}),
            setup=button("Fixture…","Change starting conditions for both arms",this::fixtureDialog),
            save=button("Save as…","Write a separate .lipid project",this::saveAs),
            load=button("Open…","Reconstruct and verify a .lipid project",this::openFile),
            example=button("Examples","Choose a guided comparison",this::examples),
            csv=button("CSV…","Export original binary64 readings as decimal values",this::export),
            balance=button("Inspect…","Energy and component balances",this::inspect);
    final JSlider depth=new JSlider(1,8,1);
    final Slice left=new Slice(this,false),right=new Slice(this,true);
    final Timeline timeline=new Timeline(this);
    private final Timer timer=new Timer(33,e->tick());
    private final JLabel[][] table=new JLabel[8][2];
    private final Path requested;
    private LipidOrbit view=LipidOrbit.HOME;
    private boolean turn;
    public LipidOrbit orbit(){return view;}
    public void orbit(LipidOrbit next){
        view=next;left.repaint();right.repaint();
        String pose="Orbit "+next.azimuth()+" degrees, elevation "+next.elevation()+" degrees";
        rotate.getAccessibleContext().setAccessibleDescription(pose);
    }
    public boolean rotating(){return turn&&plane()==Plane.BLOCK;}
    private void toggleRotate(){turn=!turn;rotationControls();}
    private void rotationControls(){
        rotate.setEnabled(data!=null&&plane()==Plane.BLOCK);
        rotate.setText(rotating()?"Probe":"Rotate");
        rotate.fill=rotating()?COOL:LIFT;rotate.setForeground(rotating()?BG:INK);
        rotate.setToolTipText(rotating()?"Return to selecting cells. Double-click the block first to reset the angle.":"Turn both cut blocks with a drag. Shift-drag also works.");
        for(var target:List.of(left,right))target.setCursor(Cursor.getPredefinedCursor(rotating()?Cursor.MOVE_CURSOR:Cursor.CROSSHAIR_CURSOR));
        root.repaint();
    }
    private Fixture fixture;
    private Pair data;
    private ShowClock clock;
    private int record,cell;
    private double presentation;
    private long started;
    private boolean adjusting,dirty,entered;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{
        var t=new Thread(r,"Lipid thermal array");t.setDaemon(true);return t;});
    private Future<?> job;
    private long generation;
    private boolean canCancel;
    public Pair data(){return data;}
    public int cell(){return cell;}
    public int record(){return record;}
    public Plane plane(){return Plane.values()[slice.getSelectedIndex()];}
    public Field field(){return Field.values()[field.getSelectedIndex()];}
    boolean busy(){return job!=null;}
    boolean playing(){return timer.isRunning();}
    String notice(){return status.getText();}
    private static Btn button(String name,String help,Runnable command) {
        var b=new Btn(name,help);b.getAccessibleContext().setAccessibleDescription(help);b.addActionListener(e->command.run());return b;
    }
    private static JComboBox<String> list(String label,int w,List<String> choices) {
        var box=choice(choices);
        box.setToolTipText(label);box.getAccessibleContext().setAccessibleName(label);
        box.setPreferredSize(new Dimension(w,30));return box;
    }
    private static JComboBox<String> number(String label,int lo,int hi,int step) {
        return list(label,84,IntStream.rangeClosed(0,(hi-lo)/step).mapToObj(i->""+(lo+i*step)).toList());
    }
    private static int value(JComboBox<String> c){return Integer.parseInt((String)c.getSelectedItem());}
    private static JPanel row(Color bg,JComponent... items) {
        var p=panel(new FlowLayout(FlowLayout.LEFT,7,0),bg,0,0);
        for(var c:items)p.add(c);return p;
    }
    private static void text(Component owner,String title,String content) {
        var area=new JTextArea(content,Math.min(22,content.lines().toArray().length+1),76);
        area.setFont(new Font(Font.MONOSPACED,Font.PLAIN,13));area.setBackground(PANEL);area.setForeground(INK);
        area.setEditable(false);area.setCaretPosition(0);area.setMargin(new Insets(12,16,12,16));
        area.getAccessibleContext().setAccessibleName(title);
        JOptionPane.showMessageDialog(owner,new JScrollPane(area),title,JOptionPane.PLAIN_MESSAGE);
    }
    private void shortcut(String key,Runnable action){
        root.registerKeyboardAction(e->{if(entered)action.run();},KeyStroke.getKeyStroke(key),JComponent.WHEN_IN_FOCUSED_WINDOW);
    }
    LipidDesk(Path requested) {
        this.requested=requested;
        var head=panel(new BorderLayout(),BG,0,0);
        var brand=label("Gastronomica",26,INK,false);brand.setFont(display(27));
        head.add(row(BG,brand,label("  LIPIDS XII",12,WARM,true)));
        head.add(row(BG,example,load,save,csv,button("Guide","Controls and scientific assumptions",()->{stop();text(root,"Lipids guide",GUIDE+"\n"+INTRO);}),
                flow,button("Material Lab","Heat, release and compare synthetic volumes",()->{stop();org.gastronomica.research.MaterialLab.open();}),button("Volume Lab","Tilt and heat a vented porous cube · research only",()->{stop();org.gastronomica.research.VolumeLab.open();}),button("Compare fats","Native 3D laboratory · two separate fixed arrays",()->{stop();org.gastronomica.research.FatLab.open();}),button("Kitchen","Switch to a Kitchen window, or open a separate empty one",()->{stop();Studio.returnToKitchen();})),BorderLayout.EAST);
        root.add(head,BorderLayout.NORTH);
        var main=panel(new BorderLayout(12,0),BG,0,0);
        main.add(instrument());main.add(inputs(),BorderLayout.EAST);
        body.add(welcome(),"welcome");body.add(main,"workspace");root.add(body);
        var foot=panel(new BorderLayout(12,0),BG,0,0);
        status.setPreferredSize(new Dimension(10,28));foot.add(status);
        foot.add(row(BG,cancel,label("Model   /   No recrystallisation   /   No physical validation",11,SUB,true)),BorderLayout.EAST);
        root.add(foot,BorderLayout.SOUTH);
        field.setSelectedIndex(1);speed.setSelectedIndex(2);speed.addActionListener(e->{if(playing())started=System.nanoTime();});
        depth.setFocusable(true);depth.setBackground(BG);depth.setPreferredSize(new Dimension(116,26));
        depth.getAccessibleContext().setAccessibleName("Section layer");
        depth.addChangeListener(e->{if(!adjusting&&data!=null)select(set(grid(),cell,plane().n,depth.getValue()-1));});
        slice.addActionListener(e->{turn=false;rotationControls();refresh();});field.addActionListener(e->refresh());
        for(var c:List.of(first,middle,last,at,percent))c.addActionListener(e->{if(!adjusting)draft();});
        for(String mod:List.of("meta ","ctrl ")) {
            shortcut(mod+"Z",()->undo.doClick(0));
            shortcut(mod+"shift Z",()->redo.doClick(0));
            shortcut(mod+"ENTER",()->calculate.doClick(0));
            shortcut(mod+"S",()->save.doClick(0));
            shortcut(mod+"O",()->load.doClick(0));
        }
        shortcut("ctrl Y",()->redo.doClick(0));
        shortcut("meta W",()->{if(active==this&&mayClose())shutdown();});
        shortcut("SPACE",this::toggle);shortcut("ESCAPE",()->{if(canCancel)cancel();else stop();});
        rotationControls();updateButtons();say("Experimental    /    Lipids X    ·    Thermal study uses the Lipids VIII model",SUB);
    }
    private JPanel welcome() {
        var p=panel(new GridBagLayout(),BG,0,0);
        var row=panel(new FlowLayout(FlowLayout.LEFT,16,0),BG,0,0);
        var box=new Column();box.setPreferredSize(new Dimension(635,520));
        box.setBorder(BorderFactory.createEmptyBorder(18,28,18,28));
        var title=label("What changes as fat melts?",36,INK,false);title.setFont(display(39));
        box.put(label("THERMAL STUDIES     /     ANHYDROUS MILK FAT     ·     10–35 °C",12,WARM,true),21,10);
        box.put(title,49,14);
        var intro=new JTextArea(INTRO);intro.setEditable(false);intro.setBackground(PANEL);intro.setForeground(INK);intro.setFont(font(15,false));
        intro.getAccessibleContext().setAccessibleName("Model assumptions");
        box.put(intro,165,2);
        if(requested==null) {
            box.put(tag("CHOOSE A COMPARISON"),18,6);
            var detail=label("",14,INK,true);var task=label("",13,COOL,false);
            study.getAccessibleContext().setAccessibleName("Example experiment");
            study.setFont(font(15,true));study.setBackground(LIFT);study.setForeground(INK);
            Runnable explain=()->{var d=selected();detail.setText(d.intervention);task.setText(d.question);};
            study.addActionListener(e->explain.run());explain.run();
            box.put(study,35,12);box.put(detail,21,3);box.put(task,20,21);
        }else{
            box.put(label("Open your saved project",17,COOL,true),35,4);
            box.put(label("Both histories are recalculated and verified before display.",14,INK,false),26,56);
        }
        if(requested==null){
            var openExisting=button("Accept + open .lipid…","Accept the cooling assumption and verify an existing project",()->{
                Path file=choose("Verify .lipid project",null);
                if(file!=null){entered=true;this.cards.show(body,"workspace");restore(file);}
            });
            box.put(line(agree,openExisting),43,10);
        }else box.put(agree,43,10);
        box.put(label("Compare fats opens the 3D lab. Flow lab studies a separate liquid strip.",12,SUB,false),21,0);
        row.add(box);row.add(LipidStudies.reference());p.add(row);return p;
    }
    private LipidStudies selected(){return LipidStudies.values()[study.getSelectedIndex()];}
    private JPanel instrument() {
        var p=panel(new BorderLayout(0,9),BG,0,0);
        var top=panel(new BorderLayout(),BG,0,0);
        rotate.setPreferredSize(new Dimension(78,30));
        top.add(row(BG,field,new Legend(this),rotate));top.add(row(BG,slice,layerName,depth),BorderLayout.EAST);
        p.add(top,BorderLayout.NORTH);
        var maps=panel(new GridLayout(1,2,10,0),BG,0,0);maps.add(left);maps.add(right);p.add(maps);
        var lower=panel(new BorderLayout(0,7),BG,0,0);
        var bar=panel(new BorderLayout(10,0),BG,0,0);
        play.setPreferredSize(new Dimension(75,30));
        bar.add(row(BG,button("Start","Return to 0 s",()->seek(0)),play,speed,next,time,recordLabel,drawHere));
        bar.add(difference,BorderLayout.EAST);
        lower.add(bar,BorderLayout.NORTH);lower.add(timeline);
        p.add(lower,BorderLayout.SOUTH);return p;
    }
    private JPanel inputs() {
        var col=new Column();col.setPreferredSize(new Dimension(304,630));
        col.setBorder(BorderFactory.createEmptyBorder(11,16,8,16));
        col.put(line(tag("ANHYDROUS MILK FAT"),setup),30,8);
        col.put(size,20,3);col.put(steps,18,12);col.rule();
        var history=panel(new GridLayout(1,3,4,0),PANEL,0,0);
        history.setPreferredSize(new Dimension(177,28));
        for(var button:List.of(undo,redo,discard))history.add(button);
        col.put(line(state,history),28,9);
        col.put(tag("BATH   °C      /      B"),16,4);
        var hold=panel(new GridLayout(1,3,6,0),PANEL,0,0);
        for(String s:List.of("0 s","240 s","360 s"))hold.add(label(s,12,SUB,false));
        col.put(hold,18,3);
        var keys=panel(new GridLayout(1,3,6,0),PANEL,0,0);
        for(var b:List.of(first,middle,last))keys.add(b);
        col.put(keys,32,12);
        col.put(pair(tag("DRAW AT   s"),tag("OF LIQUID   %")),18,4);
        col.put(pair(at,percent),32,8);
        col.put(label("One draw across all cells. No flow.",12,SUB,false),18,9);
        col.put(pair(match,calculate),34,15);col.rule();
        col.put(line(tag("CALCULATED   /   A + B"),balance),28,6);
        var legends=panel(new GridLayout(1,3,3,0),PANEL,0,0);
        legends.add(tag("READING"));
        for(int j=0;j<2;j++) {
            var key=label(j==0?"A  ●":"B  ■",12,j==0?COOL:WARM,true);
            key.setHorizontalAlignment(SwingConstants.RIGHT);legends.add(key);
        }
        col.put(legends,18,1);
        String[] rows={"Probe °C","Peak °C","Solid %¹","Liquid %¹","Bath in J","Bath out J","Bath net J","Drawn J"};
        for(int i=0;i<rows.length;i++) {
            table[i][0]=label("",13,COOL,true);table[i][1]=label("",13,WARM,true);
            var entries=panel(new GridLayout(1,3,3,0),PANEL,0,0);
            entries.add(label(rows[i],12,SUB,false));
            for(var label:table[i]){label.setHorizontalAlignment(SwingConstants.RIGHT);entries.add(label);}
            col.put(entries,19,0);
        }
        col.put(label("¹ Probe share of remaining mass.",11,SUB,false),17,1);
        col.put(label("J totals cover the full specimen.",11,SUB,false),17,0);
        col.add(deltaSummary);
        return col;
    }
    private void start() {
        if(entered)return;
        entered=true;this.cards.show(body,"workspace");
        if(requested!=null)restore(requested);else loadStudy(selected());
    }
    private void say(String message,Color colour){
        status.putClientProperty("html.disable",Boolean.TRUE);
        status.setForeground(colour);status.setText(message);status.setToolTipText(message);
    }
    private void updateButtons() {
        boolean idle=entered&&!busy(), ready=idle&&data!=null;
        boolean staged=data!=null&&staged();
        for(var button:List.of(example,load))button.setEnabled(idle);
        for(var button:List.of(save,csv))button.setEnabled(ready&&!staged);
        for(var b:List.of(setup,match,first,middle,last,at,percent))b.setEnabled(ready);
        undo.setEnabled(ready&&edits.undoable());redo.setEnabled(ready&&edits.redoable());
        updateTransport();
        calculate.setEnabled(ready&&staged);discard.setEnabled(ready&&staged);
        cancel.setVisible(busy()&&canCancel);balance.setEnabled(data!=null);play.setEnabled(data!=null);
        if(data!=null){
            calculate.setText(fixture.equals(data.input().fixture())?"Calculate B":"Run both");
            state.setText(!fixture.equals(data.input().fixture())?"DRAFT A + B":staged?"DRAFT B":"BRANCH B");
            state.setForeground(staged?WARN:WARM);
            var s=fixture.setup();
            size.setForeground(fixture.equals(data.input().fixture())?INK:WARN);
            size.setText(fmt("48 × 32 × %d mm   ·   %.3f g",fixture.mm(),s.cells()*s.chargePerCellKg()*1000));
            steps.setText(fmt("%d °C start   ·   %,d cells   ·   %.2f s",fixture.initial(),s.cells(),s.stepS()));
        }
        timeline.repaint();
    }
    private void updateTransport(){
        boolean current=data!=null && !busy();
        int second=record*SAMPLE;
        next.setEnabled(data!=null&&record<LAST);
        drawHere.setEnabled(current&&second>=130&&second<=290&&value(percent)>0&&second!=value(at));
    }
    public void jump(boolean forward){
        if(data==null)return;
        var a=data.input().a();var b=data.input().b();
        int target=forward?END:0,now=record*SAMPLE;
        for(int candidate:new int[]{240,360,a.percent()>0?a.at():0,b.percent()>0?b.at():0}){
            if(forward && candidate>now)target=Math.min(target,candidate);
            if(!forward && candidate<now)target=Math.max(target,candidate);
        }
        seek(target/SAMPLE);
    }
    public void drawAtCursor(){
        if(drawHere.isEnabled())move(record*SAMPLE);
        else if(data!=null&&!busy())say("To move the draw, select 130–290 s, a non-zero amount and a different time.",SUB);
    }
    public Programme draftB(){return staged()?plan():null;}
    private Programme plan(){return new Programme(value(first),value(middle),value(last),value(at),value(percent));}
    private void setPlan(Programme p) {
        adjusting=true;
        first.setSelectedItem(""+p.first());middle.setSelectedItem(""+p.middle());last.setSelectedItem(""+p.last());
        at.setSelectedItem(""+p.at());percent.setSelectedItem(""+p.percent());
        adjusting=false;
    }
    private boolean staged(){return data!=null&&(!data.input().fixture().equals(fixture)||!plan().equals(data.input().b()));}
    private void revert(){fixture=data.input().fixture();setPlan(data.input().b());draft();}
    private void recall(boolean forward) {
        if(data==null||busy())return;
        var prior=edits.step(forward);
        fixture=prior.fixture();setPlan(prior.b());draft();
    }
    private void draft(){
        if(data==null || busy())return;
        edits.record(new LipidProject(fixture,data.input().a(),plan()));
        stop();updateButtons();
        if(!fixture.equals(data.input().fixture()))say("New fixture staged. Both maps still use the last fixture until Run both.",WARN);
        else if(staged())say("Draft only. Probe and maps show the last calculation until you run it.",WARN);
        else say("Inputs match the displayed histories.",SUB);
    }
    public void move(int second) {
        if(data!=null&&!busy())at.setSelectedItem(""+second);
    }
    private void calculate() {
        if(data==null||busy()||!staged())return;
        var prior=data;
        var input=new LipidProject(fixture,prior.input().a(),plan());
        int previous=record,probe=fixture.scale()==prior.input().fixture().scale()&&fixture.mm()==prior.input().fixture().mm()?cell:-1;
        compute("Calculating",p->new LipidFile.Opened(input.calculate(prior,p),previous,probe),true);
    }
    private boolean mayReplace() {
        stop();
        if (busy()) {say("Wait for the current operation or cancel the calculation first.",WARN);return false;}
        return (!dirty&&!staged()) || JOptionPane.showConfirmDialog(root,
                "Discard this unsaved branch or draft? Saved projects stay unchanged.","Unsaved experiment",
                JOptionPane.OK_CANCEL_OPTION,JOptionPane.WARNING_MESSAGE)==JOptionPane.OK_OPTION;
    }
    private void examples() {
        stop();
        if(data==null){loadStudy(selected());return;}
        var menu=new JPopupMenu();
        for(var option:LipidStudies.values()){
            var item=new JMenuItem(option.name);
            item.addActionListener(e->{if(mayReplace())loadStudy(option);});
            menu.add(item);
        }
        menu.show(example,0,example.getHeight());
    }
    private void loadStudy(LipidStudies study) {
        field.setSelectedIndex(study.field.ordinal());slice.setSelectedIndex(0);
        compute("Calculating example",p->new LipidFile.Opened(study.project.calculate(null,p),study.record,-1),false);
    }

    @FunctionalInterface interface Operation {LipidFile.Opened run(IntConsumer progress)throws Exception;}
    private void compute(String name,Operation task,boolean edited){startTask(name,task,true,edited);}
    private void startTask(String name,Operation task,boolean cancellable,boolean edited) {
        if(busy())return;
        stop();long id=++generation;
        canCancel=cancellable;say(name+"…",COOL);
        job=worker.submit(()->{
            try{
                var result=task.run(t->SwingUtilities.invokeLater(()->{
                    if(id==generation&&busy())say(name+"   ·   "+t*100/(2*END)+"%   ·   "+(data==null?"preparing records":"showing previous calculation"),COOL);
                }));
                SwingUtilities.invokeLater(()->{
                    if(id!=generation)return;
                    job=null;canCancel=false;
                    if(result!=null)install(result,edited);else{if(!edited)dirty=false;say(name+" complete.",COOL);}
                    updateButtons();
                });
            }catch(Exception failure){
                SwingUtilities.invokeLater(()->{
                    if(id!=generation)return;
                    job=null;canCancel=false;updateButtons();
                    say("Stopped. "+(failure instanceof CancellationException?"Cancelled.":String.valueOf(failure.getMessage())),WARN);
                });
            }
        });
        updateButtons();
    }
    void install(LipidFile.Opened opened,boolean edited) {
        stop();entered=true;this.cards.show(body,"workspace");
        data=opened.data();dirty=edited;
        if(!edited)edits.reset(data.input());
        clock=new ShowClock(data.input().a().score());
        fixture=data.input().fixture();setPlan(data.input().b());var s=grid();
        cell=opened.cell()<0?s.nx()/3+s.nx()*(s.ny()/2):opened.cell();
        seek(opened.record());rotationControls();updateButtons();
        say(edited?"B used records through "+data.b().resumedAt()+" s. Save as a separate project.":
                (data.input().b().percent()>0?"Pick a cell. Drag B’s diamond to change withdrawal time, then calculate.":
                "Pick a cell. Try changing B’s bath at 240 s, then calculate."),COOL);
    }
    private void cancel() {
        if(!busy()||!canCancel)return;
        generation++;job.cancel(true);job=null;canCancel=false;updateButtons();
        say(data==null?"Cancelled. Choose Examples or Open to retry.":"Cancelled. Previous calculation retained.",WARN);
    }
    private Path choose(String title,String suggestion){
        stop();
        var dialog=new FileDialog(frame,title,suggestion==null?FileDialog.LOAD:FileDialog.SAVE);
        if(suggestion!=null)dialog.setFile(suggestion);
        try{
            dialog.setVisible(true);
            File[] files=dialog.getFiles();return files.length==0?null:files[0].toPath();
        } finally {dialog.dispose();}
    }
    private void openFile(){if(mayReplace()){Path p=choose("Verify .lipid project",null);if(p!=null)restore(p);}}
    void restore(Path p){compute("Verifying project",report->LipidFile.read(p,report),false);}
    private void saveAs(){
        Path file=choose("Save to a new .lipid file","Milk-fat.lipid");
        if(file!=null)saveTo(file);
    }
    void saveTo(Path path) {
        int r=record,i=cell;Pair snapshot=data;
        startTask("Save",report->{LipidFile.save(path,snapshot,r,i);return null;},false,false);
    }
    private void export(){
        stop();
        int choice=JOptionPane.showOptionDialog(root,"Indices start at zero. Cell rows repeat totals. Comparison shows B − A.",
                "Export A and B",JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,
                new Object[]{"Probe history","All cells at "+record*SAMPLE+" s","Comparison","Cancel"},"Probe history");
        if(choice<0 || choice>=3)return;
        Path file=choose("Export to a new CSV",List.of("Probe.csv","Cells.csv","Comparison.csv").get(choice));
        int r=record,i=cell;Pair snapshot=data;
        if(file!=null)startTask("Export",report->{
            if(choice==2)LipidFile.compare(file,snapshot,i);
            else LipidFile.export(file,snapshot,r,i,choice==1);
            return null;
        },false,true);
    }

    private void toggle() {
        if(data==null)return;
        if(playing()){stop();return;}
        if(presentation>=clock.length)seek(0);
        started=System.nanoTime();play.setText("Pause");timer.start();
    }
    private void stop(){timer.stop();play.setText("Play");}
    private void tick() {
        if(!playing())return;
        long now=System.nanoTime();
        advance((now-started)*1e-9*SPEEDS[speed.getSelectedIndex()]);
        started=now;
        if(presentation>=clock.length)stop();
    }
    void advance(double seconds) {
        presentation=Math.min(clock.length,presentation+seconds);
        int next=(int)Math.floor(clock.physical(presentation)/SAMPLE);
        if(next!=record){record=next;refresh();}else updateTime();
    }
    private void updateTime(){
        time.setText(fmt("%05.1f s",Math.floor(clock.physical(presentation)*10)/10));
        recordLabel.setText(fmt("Record  %03d s",record*SAMPLE));
        updateTransport();
    }
    public void seek(int index){
        if(data==null)return;
        stop();record=Math.clamp(index,0,LAST);presentation=clock.show(record*SAMPLE);refresh();
    }
    public void select(int i){if(data!=null&&i>=0&&i<grid().cells()){cell=i;refresh();}}
    private void refresh(){
        if(data==null)return;
        updateTime();adjusting=true;
        int n=plane().n,count=count(grid(),n),current=coord(grid(),cell,n)+1;
        depth.setMaximum(count);depth.setValue(current);adjusting=false;
        layerName.setText(fmt("%c %02d / %02d","XYZ".charAt(n),current,count));
        var f=field();double delta=f.read(state(data.b()))-f.read(state(data.a()));
        deltaSummary.update(data,record);
        difference.setText(fmt("Probe  B − A    %+.3f %s",delta,f.unit.equals("%")?"pp":f.unit));
        for(int j=0;j<2;j++) {
            var r=j==0?data.a():data.b();var s=state(r);var l=r.frame(record).ledger();
            var section=j==0?left:right;
            section.getAccessibleContext().setAccessibleDescription(fmt("%s at %d s. %s %.6f %s. %.6f g remaining and %.6f g drawn.",
                    xyz(grid(),cell),record*SAMPLE,f.name,f.read(s),f.unit,l.remainingKg()*1000,l.removedKg()*1000));
            double[] items={s.temperatureC(),s.peakC(),Field.SOLID.read(s),Field.LIQUID.read(s),l.bathInJ(),l.bathOutJ(),l.bathJ(),l.removedJ()};
            for(int i=0;i<items.length;i++) {
                var label=table[i][j];
                label.setText(fmt("%.3f",items[i]));label.setToolTipText(""+items[i]);
                label.getAccessibleContext().setAccessibleName((j==0?"A ":"B ")+List.of("Temperature °C","Peak °C",
                        "Solid %","Liquid %","Bath in J","Bath out J","Net bath J","Removed J").get(i)+" "+items[i]);
            }
        }
        root.repaint();
    }
    private void fixtureDialog() {
        stop();
        var initial=number("Initial temperature °C",10,35,1);initial.setSelectedItem(""+fixture.initial());
        var height=number("Thickness mm",8,24,4);height.setSelectedItem(""+fixture.mm());
        var contact=number("Contact W per square metre K",70,140,70);contact.setSelectedItem(""+fixture.contact());
        var grid=list("Grid scale",162,List.of("4 mm","2 mm","1.333… mm"));grid.setSelectedIndex(fixture.scale()-1);
        var rate=number("Steps per second",2,4,2);rate.setSelectedItem(""+fixture.rate());
        var form=new Column();form.setPreferredSize(new Dimension(420,315));
        form.put(label("Shared by A and B   ·   both histories restart",14,INK,true),24,14);
        form.put(line(tag("INITIAL   °C"),initial),30,6);
        form.put(line(tag("THICKNESS   mm"),height),30,6);
        form.put(line(tag("BASE PATCH   W/(m² K)"),contact),30,6);
        form.put(line(tag("CELL EDGE"),grid),30,6);
        form.put(line(tag("STEPS / s"),rate),30,9);
        var estimate=label("",12,COOL,true);form.put(estimate,24,0);
        java.util.function.Supplier<Fixture> draft=()->new Fixture(value(initial),value(height),value(contact),grid.getSelectedIndex()+1,value(rate));
        Runnable costs=()->{var f=draft.get();estimate.setText(fmt("%,d cells   ·   %.3f g   ·   ~%d MiB for new pair",f.cells(),
                f.cells()*f.setup().chargePerCellKg()*1000,1+(f.workingBytes()>>20)));};
        costs.run();for(var b:List.of(height,grid))b.addActionListener(e->costs.run());
        if(JOptionPane.showConfirmDialog(root,form,"Stage a fixture change",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)
                ==JOptionPane.OK_OPTION){fixture=draft.get();draft();}
    }
    String report() {
        var s=grid();
        var text=new StringBuilder("CALCULATED PAIR   /   ").append(record*SAMPLE).append(" s    ").append(xyz(s,cell)).append("\n");
        text.append(fmt("Probe centre in mm   X %.4f  Y %.4f  Z %.4f\n",
                (coord(s,cell,0)+.5)*s.pitchM()*1000,(coord(s,cell,1)+.5)*s.pitchM()*1000,(coord(s,cell,2)+.5)*s.pitchM()*1000));
        text.append(fmt("%d × %d × %d cells  ·  %.4f mm  ·  dt %.2f s  ·  sampled every 10 s\n",s.nx(),s.ny(),s.nz(),s.pitchM()*1000,s.stepS()));
        text.append(fmt("Initial %.1f °C  ·  base patch %d W/(m² K)\n",s.initialC(),data.input().fixture().contact()));
        for(var r:List.of(data.a(),data.b())) {
            var p=r.programme();var frame=r.frame(record);var l=frame.ledger();var state=frame.state(cell);
            text.append(fmt("\n%s   /   Bath %d → %d → %d °C     %d%% liquid draw at %d s\n",r==data.a()?"A":"B",p.first(),p.middle(),p.last(),p.percent(),p.at()));
            text.append(fmt("Probe    %.6f °C    peak %.6f °C    stored %.7g J\n",state.temperatureC(),state.peakC(),state.enthalpyJ()));
            text.append(fmt("Array    %.6f–%.6f °C    cell mean %.6f °C\n",l.minC(),l.maxC(),l.meanC()));
            text.append(fmt("Solid %.7f g    liquid %.7f g    withdrawn %.7f g\n",l.solidKg()*1000,l.liquidKg()*1000,l.removedKg()*1000));
            text.append(fmt("Draw channels in g   %.7f    %.7f    %.7f    %.7f\n",frame.removedKg(0)*1000,frame.removedKg(1)*1000,frame.removedKg(2)*1000,frame.removedKg(3)*1000));
            text.append(fmt("Initial %.6f J    net bath %+.6f J    drawn %.6f J\n",r.frame(0).ledger().sensibleJ()+r.frame(0).ledger().excessJ(),l.bathJ(),l.removedJ()));
            text.append(fmt("Bath in %.6f J    bath out %.6f J\n",l.bathInJ(),l.bathOutJ()));
            text.append(fmt("Sensible %.6f J    transition %.6f J    peak CFL %.6f\n",l.sensibleJ(),l.excessJ(),l.maxCfl()));
            text.append(fmt("Residuals    %+.4g kg    %+.4g J    channel %.4g kg\n",l.massErrorKg(),l.heatErrorJ(),l.worstChannelErrorKg()));
        }
        text.append("\n").append(deltaSummary.report()).append("\n");
        return text+"""

                Draw channels cover liquid at 10 °C, then 10–20, 20–30 and 30–35 °C.
                Bath in and out sum individual exchanges before netting.
                The separate receiver retains its mass and energy without exchange.
                The patch and thermal properties are assumed. Mean is by cell.
                Source spreads below are reported observations. No propagated
                uncertainty or independent validation. Residuals test accounting.

                """+MODEL;
    }
    private void inspect(){stop();text(root,"Selected cell, balances and assumptions",report());}
}
