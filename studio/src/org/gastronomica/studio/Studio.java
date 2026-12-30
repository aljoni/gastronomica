package org.gastronomica.studio;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.*;

import java.util.stream.*;

import static org.gastronomica.studio.Look.*;
import static org.gastronomica.Component.*;

/** Desktop client for the Core kitchen. Confinement: all UI actions use the EDT.
 * A single scheduled writer holds gate for one fixed Core interval at a time. */
public final class Studio {
    final JFrame frame=new JFrame();
    final Object gate=new Object();
    Session session=new Session();
    // An editor is parked, never overwritten, while its read-only viewer is open.
    private static final java.util.Set<Studio> editors=new java.util.LinkedHashSet<>();
    ReplayPlayer viewer;
    Studio watching;
    boolean replaying(){return viewer!=null;}
    ReplayBlade.Stroke replayStroke(){return viewer==null?null:viewer.blade();}
    // Kitchen and Replay bind Meta directly. Only Arrangement maps Meta to Ctrl.
    static String macHint(String key){
        return System.getProperty("os.name").startsWith("Mac")?" · ⌘"+key:"";
    }
    final Btn arrange=btn("Arrangement","Compose this Full recording on a timeline"+macHint("J"),()->Arrangement.fromKitchen(this));
    final Btn replay=btn("Replay","Watch the Full journal from the beginning"+macHint("R"),this::watch);
    void watch(){
        if(replaying()||watching!=null)return;
        pause();
        if(session.extended())throw new IllegalStateException("Extended keeps only a current checkpoint.");
        if(session.log().isEmpty())throw new IllegalStateException("Record a kitchen action first.");
        lens.house.room.direct.leave();lens.skillet.leave();
        var film=new ReplayTimeline(session);
        var child=new Studio();
        child.viewer=new ReplayPlayer(this,child,film);
        try{
            child.show();
            child.frame.setBounds(frame.getBounds());
            child.lens.house.graphics.setSelectedIndex(lens.house.graphics.getSelectedIndex());
            child.lens.house.room.parcels(lens.house.room.parcels());
            watching=child;redraw.stop();frame.setVisible(false);
            child.viewer.begin();
        }catch(RuntimeException ex){
            child.shutdown();throw ex;
        }
    }
    // Research navigation never replaces the user's kitchen or its parked replay editor.
    static void returnToKitchen(){
        for(var editor:editors)if(editor.isKitchenVisible()){
            editor.frame.setExtendedState(editor.frame.getExtendedState() & ~Frame.ICONIFIED);
            editor.frame.toFront();return;
        }
        new Studio().show();
    }
    private boolean isKitchenVisible(){return !replaying()&&frame.isVisible();}

    static boolean quitAll(){
        if(RenderDialog.busy()||!LipidDesk.mayClose()||!org.gastronomica.research.HobLab.mayClose())return false;
        var arrangements=List.copyOf(Arrangement.windows);
        for(var v:arrangements)if(!v.mayClose())return false;
        var all=List.copyOf(editors);
        for(var editor:all)if(editor.watching!=null)editor.watching.shutdown();
        for(var editor:all)if(!editor.allowReplace())return false;
        org.gastronomica.research.FatLab.close();
        org.gastronomica.research.VolumeLab.close();
        org.gastronomica.research.MaterialLab.close();
        org.gastronomica.research.HobLab.close();
        org.gastronomica.research.LiftLab.close();
        org.gastronomica.research.DoseLab.close();
        org.gastronomica.research.GapLab.close();
        org.gastronomica.research.IslandLab.close();
        org.gastronomica.research.PanLab.close();
        org.gastronomica.research.MemoryLab.close();
        if(FlowDesk.window!=null)FlowDesk.window.dispose();
        LipidDesk.shutdown();
        for(var v:arrangements)v.shutdown();
        for(var editor:all)editor.shutdown();
        return true;
    }
    final ScheduledExecutorService scheduler=Executors.newSingleThreadScheduledExecutor(r->{
        var t=new Thread(r,"Gastronomica kitchen clock");t.setDaemon(true);return t;});
    boolean running,dirty;
    int speed=1;
    long last;
    double accrued;
    long revision,shown=-1;
    Path saved,protectedPath;
    Path sourcePath(){return saved!=null?saved:protectedPath;}
    private void guardDestination(Path file)throws IOException{
        if(protectedPath!=null&&(file.toAbsolutePath().normalize().equals(protectedPath.toAbsolutePath().normalize())
                ||(Files.exists(file)&&Files.exists(protectedPath)&&Files.isSameFile(file,protectedPath))))
            throw new IOException("This is the original kitchen. Save the branch under a different name.");
    }
    int selected=0;
    final Station[] stations=IntStream.range(0,5).mapToObj(Station::new).toArray(Station[]::new);
    final JLabel clockFace=label("00:00:00",24,INK,true),state=label("PAUSED",11,WARM,true),
        to=tag(""),who=label("",18,INK,true),sub=label("",12,SUB,false),alert=label("",13,COOL,false),
        amount=label("",15,INK,true),temp=label("",15,INK,true),heatInfo=tag(""),targetInfo=tag(""),
        massBook=label("",11,SUB,false),energyBook=label("",11,SUB,false),
        ingredientNote=label("",12,SUB,false),recipe=label("",12,SUB,false);
    final Gauge water=new Gauge("Water by mass",COOL),protein=new Gauge("Protein by mass",c(0xf5bc74)),
        fat=new Gauge("Fat by mass",c(0xedd590)),starch=new Gauge("Starch by mass",c(0xa6b4ec)),
        setting=new Gauge("Protein coagulation",WARM),gel=new Gauge("Starch gelatinisation",WARM),
        mixed=new Gauge("Uniformity index",WARM);
    final JTextField grams=input("100","Mass in grams"),start=input("20","Ingredient temperature in degrees Celsius"),
        pan=input("20","Pan boundary °C"),oven=input("20","Oven boundary °C"),percent=input("50","Percentage to divide");
    final JComboBox<String> ingredients=choice(Session.INGREDIENTS.stream().map(Studio::title).toList()),
        destination=choice(Session.SLOTS),speedPicker=choice(List.of("1×","4×","12×","32×"));
    final JComboBox<String> grid=choice(List.of("21 × 21","33 × 33","49 × 49")),
        position=choice(List.of("Double cream   ·   left","Double cream   ·   centre","Double cream   ·   right"));
    final JTextField dose=input("20","Cream mass in grams"),chill=input("6","Cream temperature in degrees Celsius");
    final JLabel emulsionNote=label("",12,SUB,false);
    final JPanel catalogue=panel(new CardLayout(),PANEL,0,0), massInputs=panel(new CardLayout(),PANEL,0,0),
        description=panel(new CardLayout(),PANEL,0,0), panChoices=panel(new CardLayout(),PANEL,0,0);
    final Btn fluid=btn("Flow pan","Project as a mobile layer with optional emulsion. The chosen grid is recorded.",this::mobile).primary();
    final JTextArea history=new JTextArea(3,20);
    final Btn spread=btn("Spread into 37 × 4 cells","Replace pan batch with spatial columns. Save first for a bulk control.",this::spatial),
        play=btn("Run","Start or pause the shared clock",this::toggle).primary(),
        step=btn("+1 s","Advance all stations by one second",()->step(1)),
        step10=btn("+10 s","Advance all stations by ten seconds",()->step(10)),
        add=btn("Add to worktop","Weigh material into the selected station",this::add).primary(),
        panApply=btn("Apply","Set the prescribed pan boundary",()->heat(3)),
        ovenApply=btn("Apply","Set the prescribed oven boundary",()->heat(4)),
        move=btn("Move","Transfer all material, combining if occupied",()->transfer(false)),
        split=btn("Divide","Send this percentage to an empty station",()->transfer(true)),
        stir=btn("Stir","Toggle continuous STIR at this station",this::mix),
        remove=btn("Remove","Export the selected batch from the physical system",this::discard),
        inspect=btn("Details","Read composition, history and balance",this::details);
    long startNanos;
    double startSeconds;
    final Timer redraw=new Timer(120,e->{refresh();this.lens.house.metrics();});
    private static String title(String id){return Character.toUpperCase(id.charAt(0))+id.substring(1).replace('_',' ');}
    final Lens lens=new Lens(this);
    Btn btn(String name,String tip,Runnable fn){
        Btn b=new Btn(name,tip);b.addActionListener(e->tryAction(fn));return b;
    }
    void tryAction(Runnable fn){
        try{fn.run();}catch(RuntimeException ex){failed(ex);}
    }
    private void failed(Throwable ex){
        pause();
        var msg=ex.getMessage();
        if(msg==null || msg.isBlank())msg=ex.getClass().getSimpleName();
        if(msg.contains("lipid"))msg+=". Use a compatible batch or avoid crossing the fat melting range.";
        status(msg,true);
    }
    void status(String msg,boolean error){
        alert.setFont(font(error?12:13,false));alert.setForeground(error?WARN:COOL);alert.setText((error?"Paused  ·  ":"")+msg);alert.setToolTipText(alert.getText());
    }
    void show(){
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){close();}});
        var root=panel(new BorderLayout(14,12),BG,14,17);
        root.add(replaying()?viewer.header():header(),BorderLayout.NORTH);
        var body=lens.house.bench;
        var supply=lens.left;
        if(replaying())supply.add(viewer.sidebar(),"main");
        else {supply.add(supplies(),"main");supply.add(lens.controls(),"detail");}
        supply.setPreferredSize(new Dimension(244,600));body.add(supply,BorderLayout.WEST);
        body.add(bench());var analysis=lens.right;
        analysis.add(readings(),"main");analysis.add(lens.readings(),"detail");
        analysis.setPreferredSize(new Dimension(272,600));body.add(analysis,BorderLayout.EAST);
        root.add(body);
        var footer=panel(new BorderLayout(12,0),BG,0,0);alert.setPreferredSize(new Dimension(10,20));footer.add(alert);
        footer.add(label("Experimental model   /   No food safety assessment",11,SUB,false),BorderLayout.EAST);
        root.add(footer,BorderLayout.SOUTH);frame.setContentPane(root);
        var screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width=Math.min(1390,screen.width-12),height=Math.min(880,screen.height-20);
        if(height<780 || width<1100){
            root.setPreferredSize(new Dimension(Math.max(1100,width-22),Math.max(753,height-42)));
            frame.setContentPane(new JScrollPane(root));
        } else frame.setMinimumSize(new Dimension(1100,780));
        frame.setSize(width,height);frame.setLocationRelativeTo(null);
        if(!replaying()){
            bind("meta S",()->saveDialog(false));bind("meta shift S",()->saveDialog(true));bind("meta O",this::openDialog);
            bind("meta E",()->{pause();WorkspaceIndex.show(frame);});bind("meta P",()->{pause();PanStudio.open(Studio::returnToKitchen);});
            bind("meta L",()->LipidDesk.open(null,frame.getGraphicsConfiguration()));bind("meta J",()->Arrangement.fromKitchen(this));bind("meta N",this::newSession);bind("meta R",this::watch);
        }else{
            bind("SPACE",viewer::toggle);bind("meta R",viewer::restart);
            bind("meta W",this::close);
        }
        bind("meta ENTER",this::toggle);
        bind("ESCAPE",()->{if(lens.house.room.direct.active)lens.house.room.direct.toggle();else lens.switchTo(3);});
        for(int i=0;i<6;i++){
            int slot=i;
            bind("alt "+(i+1),()->{lens.switchTo(3);lens.house.pick(slot);});
        }
        ingredients.setSelectedIndex(Session.INGREDIENTS.indexOf("egg"));describe();
        lens.switchTo(3);select(0);status("Pick a station, weigh an ingredient and choose Add. Use Move & inspect to transfer or stir.",false);
        frame.setVisible(true);redraw.start();
        if(replaying())return;
        editors.add(this);
        scheduler.scheduleWithFixedDelay(this::tick,20,20,TimeUnit.MILLISECONDS);
        if(Desktop.isDesktopSupported()&&Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_HANDLER))
            Desktop.getDesktop().setQuitHandler((e,reply)->{
                if(quitAll())reply.performQuit();else reply.cancelQuit();
            });
    }
    private void bind(String key,Runnable fn){
        frame.getRootPane().registerKeyboardAction(e->tryAction(fn),KeyStroke.getKeyStroke(key),
            JComponent.WHEN_IN_FOCUSED_WINDOW);
    }
    final Btn extendBtn=btn("Extend…","Branch to current-state recording for longer pan experiments",this::extendedBranch);
    final Btn exportBtn=btn("Export","Write a reproducible action record in Full mode",this::exportDialog);
    void extendedBranch(){
        if(replaying())return;
        pause();
        if(session.extended())return;
        if(JOptionPane.showConfirmDialog(frame,"Start an extended branch from this state?\n\n"+
            "Save a Full copy first if you need replay. The branch keeps the current\n"+
            "physical state and action journal without full replay or TSV export.\n"+
            "The 24 h clock, 512 controls and 900 s tin limit still apply.\n"+
            "Your previous file stays separate.","Extended recording",JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.QUESTION_MESSAGE)!=JOptionPane.OK_OPTION)return;
        change(()->{session.extend();protectedPath=sourcePath();saved=null;},"Extended branch. Save to a separate file. Verify checks the current state only.");
    }
    JPanel header(){
        var p=panel(new BorderLayout(10,0),BG,0,0);
        var title=panel(new FlowLayout(FlowLayout.LEFT,8,0),BG,0,0);
        var brand=label("Gastronomica",23,INK,true);brand.setFont(display(27));title.add(brand);
        title.add(btn("Frying pan","Inspect a finite pan and compare heating histories"+macHint("P"),()->{pause();PanStudio.open(Studio::returnToKitchen);}).primary());
        title.add(btn("Explore","Open the experiment collection"+macHint("E"),()->{pause();WorkspaceIndex.show(frame);}));
        p.add(title,BorderLayout.WEST);
        var tools=panel(new FlowLayout(FlowLayout.RIGHT,6,0),BG,0,0);
        for(var a:List.of(btn("New","New empty kitchen",this::newSession),btn("Open","Restore a kitchen or replay a TSV",this::openDialog),
          btn("Save","Save the complete experiment",()->saveDialog(false)),btn("Save As…","Save an independent branch",()->saveDialog(true)),
          extendBtn,exportBtn,arrange,replay,btn("Verify","Full replay or Extended checkpoint round-trip",this::verify),
          btn("Guide","Operations, limits and keyboard controls",this::guide)))tools.add(a);
        p.add(tools,BorderLayout.EAST);return p;
    }
    Column supplies(){
        var col=new Column();
        col.put(tag("01     /     INGREDIENTS"),16,14);
        catalogue.add(ingredients,"bulk");catalogue.add(position,"dose");
        position.setToolTipText("Emulsion centre in pan coordinates at −28, 0 or +28 mm across the pan, z = 0.");
        col.put(catalogue,36,6);ingredients.addActionListener(e->describe());
        description.add(ingredientNote,"bulk");description.add(emulsionNote,"dose");
        col.put(description,39,9);
        col.put(pair(tag("MASS   g"),tag("START   °C")),16,5);
        massInputs.add(pair(grams,start),"bulk");massInputs.add(pair(dose,chill),"dose");
        col.put(massInputs,34,12);col.put(add,38,16);col.rule();
        col.put(tag("02     /     HEAT SOURCES"),16,7);
        col.put(label("Prescribed boundaries",12,SUB,false),17,10);
        col.put(heatInfo,18,5);col.put(line(pan,panApply),34,10);
        col.put(targetInfo,18,5);col.put(line(oven,ovenApply),34,12);
        pan.addActionListener(e->panApply.doClick());oven.addActionListener(e->ovenApply.doClick());
        col.put(label("20 °C room. No vessel warm-up.",12,SUB,false),23,7);
        col.put(spread,34,6);
        grid.setSelectedIndex(1);
        grid.setToolTipText("Numerical resolution for Flow pan. Fixed after projection. Higher resolution costs more and may change the result.");
        panChoices.add(pair(grid,fluid),"choose");
        panChoices.add(label("<html>For cream, start with a liquid protein<br>batch in Pan and choose Flow pan.</html>",12,SUB,false),"guide");
        panChoices.add(label("<html>Depth average · 25 Hz heat<br>Choose Inspect for local fields.</html>",12,SUB,false),"active");
        col.put(panChoices,39,5);
        col.add(Box.createVerticalGlue());col.rule();col.put(tag("KITCHEN BALANCE"),16,5);
        col.put(massBook,17,2);col.put(energyBook,17,0);return col;
    }
    JPanel bench(){
        var p=panel(new BorderLayout(0,10),BG,0,0);
        var strip=panel(new BorderLayout(5,0),PANEL,10,10);
        var read=panel(new FlowLayout(FlowLayout.LEFT,8,3),PANEL,0,0);clockFace.setFont(new Font(Font.MONOSPACED,Font.BOLD,22));
        read.add(clockFace);read.add(state);strip.add(read,BorderLayout.WEST);
        var controls=panel(new FlowLayout(FlowLayout.RIGHT,5,0),PANEL,0,0);
        play.setPreferredSize(new Dimension(74,32));speedPicker.setPreferredSize(new Dimension(77,32));
        speedPicker.addActionListener(e->{synchronized(gate){speed=new int[]{1,4,12,32}[speedPicker.getSelectedIndex()];}});
        controls.add(play);controls.add(step);controls.add(step10);controls.add(speedPicker);
        strip.add(controls);p.add(replaying()?viewer.transport():strip,BorderLayout.NORTH);
        var mid=panel(new GridLayout(2,1,0,9),BG,0,0);
        for(int row=0;row<2;row++){
            var q=panel(new GridLayout(1,row==0?3:2,8,0),BG,0,0);
            for(int i=row==0?0:3;i<(row==0?3:5);i++){
                var a=stations[i];a.addActionListener(e->select(a.index));q.add(a);
            }mid.add(q);
        }
        var overview=panel(new BorderLayout(0,8),BG,0,0);
        overview.add(mid);
        var base=panel(new BorderLayout(0,7),PANEL,11,13);
        var l=panel(new BorderLayout(),PANEL,0,0);
        l.add(tag("EVENTS   /   SIMULATED TIME"));l.add(label("Mint arc = water fraction",11,COOL,false),BorderLayout.EAST);base.add(l,BorderLayout.NORTH);
        history.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));history.setEditable(false);history.setBackground(PANEL);
        history.setForeground(SUB);history.setCaretColor(INK);history.setLineWrap(true);history.setWrapStyleWord(true);
        var sc=new JScrollPane(history);sc.setBorder(null);sc.setPreferredSize(new Dimension(50,77));base.add(sc);
        base.add(label("Station symbols are illustrative. Each batch uses one bulk state.",11,SUB,false),BorderLayout.SOUTH);
        overview.add(base,BorderLayout.SOUTH);
        p.add(lens.center(overview));return p;
    }
    Column readings(){
        var col=new Column();col.put(to,16,4);col.put(who,25,2);col.put(sub,18,5);
        col.put(pair(amount,temp),24,8);col.rule();
        for(var g:List.of(water,protein,fat,starch,setting,gel,mixed))col.put(g,25,3);
        col.put(recipe,19,4);
        if(replaying()){
            col.put(inspect,32,12);col.add(Box.createVerticalGlue());col.rule();
            col.put(tag("KITCHEN BALANCE"),16,5);col.put(massBook,17,2);col.put(energyBook,17,0);
            return col;
        }
        col.put(pair(stir,inspect),32,6);col.rule();
        col.put(tag("TRANSFER TO"),16,6);col.put(destination,34,7);col.put(move,33,7);
        col.put(pair(line(percent,tag("%")),split),33,6);
        col.add(Box.createVerticalGlue());col.put(remove,29,0);
        destination.addActionListener(e->transferLabels());return col;
    }
    void describe(){
        int i=ingredients.getSelectedIndex();if(i<0)return;
        String msg=switch(Session.INGREDIENTS.get(i)){
            case "milk","butter" -> "Try 40 °C in a hot pan. Fat phase changes stop the clock.";
            case "chicken" -> "Try 35 °C in a hot pan. Fat phase changes stop the clock.";
            case "beef" -> "Try 50 °C in a hot pan. Fat phase changes stop the clock.";
            case "oil" -> "Pan + Bowl. Layer 5–25 g. No oil dispersion.";
            case "egg","yolk" -> "Use Flow pan for adding cream. Start at 20 °C or warmer.";
            default -> "Bulk material. Mass and initial temperature are editable.";
        }; ingredientNote.setText("<html>"+msg+"</html>");
    }
    void select(int i){
        selected=i;
        int j=i==3||i==4?0:3;
        for(int k=0;k<5;k++){int x=(j+k)%5;if(x!=i&&stations[x].obs==null){j=x;break;}}
        destination.setSelectedIndex(j);
        synchronized(gate){shown=-1;}refresh();
    }
    void transferLabels(){
        int j=destination.getSelectedIndex();if(j<0)return;
        boolean occupied=stations[j].obs!=null;
        int spatial=session.panStation();
        boolean bed=spatial==selected;
        boolean ready=stations[selected].obs!=null && selected!=j&&spatial!=j
            &&(!bed||(!session.flowing()&&session.film()==null&&(j==1||j==3)&&!occupied&&!session.stirring(j)));
        move.setText(occupied&&selected!=j?"Move and combine":"Move entire batch");
        move.setEnabled(ready);split.setEnabled(ready&&!occupied&&!bed);percent.setEnabled(ready&&!occupied&&!bed);
        split.setToolTipText("Divide a homogeneous portion into an empty station");
    }
    void refresh(){
        synchronized(gate){
            if(shown==revision)return;shown=revision;
            arrange.setEnabled(!session.extended());
            replay.setEnabled(!session.extended()&&!session.log().isEmpty());
            replay.setToolTipText(session.extended()?"Extended stores the current state only. Full recording is required for playback.":
                replay.isEnabled()?"Watch this experiment in simulated time"+macHint("R"):"Record an action to enable replay.");
            extendBtn.setEnabled(session.allowsExtended());
            extendBtn.setText(session.extended()?"Extended":"Extend…");
            exportBtn.setEnabled(!session.extended());
            frame.setTitle((replaying()?viewer.title():(session.extended()?"Extended · ":"Full · ")+(dirty?"• ":"")+
                (saved==null?"Untitled kitchen":saved.getFileName().toString()))+" — Gastronomica Studio 0.3.0 Alpha");
            for(int i=0;i<5;i++)stations[i].update(session.at(i),session.at(i)==null?"":session.name(i),
                session.stirring(i),i==selected,i>=3?session.target(i):20);
            String slot=Session.SLOTS.get(selected);
            clockFace.setText(clock(session.seconds()));double span=(System.nanoTime()-startNanos)*1e-9;
            state.setText(!running?"PAUSED":span<1?"LIVE":fmt("LIVE  %.1f×",(session.seconds()-startSeconds)/span));
            state.setToolTipText("Measured average simulation speed since Run. The speed picker sets a target.");state.setForeground(running?COOL:WARM);
            play.setText(running?"Pause":"Run");step.setEnabled(!running);step10.setEnabled(!running);
            heatInfo.setText("Pan   /   "+session.target(3)+" °C");targetInfo.setText("Oven   /   "+session.target(4)+" °C");
            to.setText("INSPECT    /    "+slot.toUpperCase(java.util.Locale.ROOT));
            var o=stations[selected].obs;boolean has=o!=null;
            who.setText(has?(o.massKg()==0?"Depleted batch":stations[selected].item):"Empty station");who.setToolTipText(who.getText());
            sub.setText(has?fmt("%.1f mL   ·   %.2f g evaporated",o.volumeM3()*1e6,o.ledger().evaporatedKg()*1000):"Weigh an ingredient to begin");
            amount.setText(has?grams(o.massKg()):"— g");temp.setText(has&&o.massKg()>0?deg(o.temperatureC()):"— °C");
            add.setText((has?"Combine in ":"Add to ")+slot.toLowerCase(java.util.Locale.ROOT));stir.setEnabled(has||session.stirring(selected));
            stir.setText(session.stirring(selected)?"Stop stir":"Stir");inspect.setEnabled(has);remove.setText(session.film()!=null&&selected==3?"Remove both":"Remove");remove.setEnabled(has);transferLabels();
            boolean bed=session.panStation()==selected;
            spread.setText(bed?(selected==3?"Plan & probe":"Inspect sheet"):"Spread & inspect 37 × 4");
            spread.setToolTipText(bed?"Open precise controls and depth probes":"Switch to 37 × 4 cells and open the plan. Save first to keep the bulk experiment.");
            spread.setVisible(bed||selected==3);
            spread.setEnabled(bed||(has&&session.panStation()<0&&selected==3&&!session.stirring(3)&&o.kg(FAT)!=o.massKg()));
            if(!bed&&selected==3&&has&&o.kg(FAT)==o.massKg()){
                spread.setText("Use Layer bowl in Kitchen");
                spread.setToolTipText("5–25 g liquid film. Use the Pan toolbar.");
            }
            add.setEnabled(!bed);
            if(bed){stir.setEnabled(false);stir.setText("Spatial");add.setText("Sheet occupied");}
            boolean mobile=bed&&session.flowing();
            for(var panel:List.of(catalogue,description,massInputs))
                ((CardLayout)panel.getLayout()).show(panel,mobile?"dose":"bulk");
            boolean choose=selected==3&&has&&session.panStation()<0&&o.kg(FAT)<o.massKg();
            ((CardLayout)panChoices.getLayout()).show(panChoices,mobile?"active":choose?"choose":"guide");
            fluid.setEnabled(choose&&!session.stirring(3));
            if(mobile){
                boolean admitted=session.hasPour();
                emulsionNote.setText(admitted?"<html>Separate emulsion inventory.<br>One admission per layer.</html>":"<html>2–40 g at 2–60 °C. One local pour.<br>Spatula moves both materials.</html>");
                add.setEnabled(!admitted);
                add.setText(admitted?"Cream admitted":"Pour cream into pan");
                spread.setText("Inspect flow field");
                spread.setToolTipText("View local inventories and temperatures");
            }
            for(var ctl:List.of(position,dose,chill))ctl.setEnabled(!mobile||!session.hasPour());
            boolean ok=has&&o.massKg()>0;
            for(int i=0;i<4;i++){
                var comp=List.of(WATER,PROTEIN,FAT,STARCH).get(i);
                List.of(water,protein,fat,starch).get(i).change(ok?o.kg(comp)/o.massKg():0,ok);
            }
            setting.change(ok?o.texture().coagulated():0,ok&&o.traits().coagulableKg()>0);
            gel.change(ok?o.texture().gelatinized():0,ok&&o.kg(STARCH)>0);
            mixed.title="Hydration index";mixed.change(ok?o.texture().hydration():0,ok&&o.kg(STARCH)>0);
            recipe.setText(mobile?"Flow pan · local inventory under Inspect":bed?(session.film()!=null?"Matrix only · see Details for film":"37 parcels · 4 cells each"):ok?"Structure values are model indices.":"No spatial field in bulk mode.");
            var a=session.account();massBook.setText(fmt("Mass residual      %+.2e kg",a.massErrorKg()));
            energyBook.setText(fmt("Energy residual   %+.2e J",a.energyErrorJ()));
            lens.update(selected,o,session.slab());if(replaying())viewer.selection();
            List<String> events=session.log();
            String log=events.isEmpty()?"No actions yet. Start at any station.":String.join("\n",events.subList(Math.max(0,events.size()-200),events.size()));
            if(!log.equals(history.getText())){
                history.setText(log);history.setCaretPosition(log.length());
                SwingUtilities.invokeLater(()->history.scrollRectToVisible(new Rectangle(0,Math.max(0,history.getHeight()-2),1,1)));
            }
        }
    }
    static double number(JTextField field,double lo,double hi){
        String name=field.getAccessibleContext().getAccessibleName();
        try{double x=Double.parseDouble(field.getText().trim());if(x>=lo&&x<=hi)return x;}catch(NumberFormatException ignore){}
        throw new IllegalArgumentException(name+" must be between "+lo+" and "+hi);
    }
    void change(Runnable op,String msg){
        if(replaying()||watching!=null)throw new IllegalStateException("Playback is read-only. Branch to edit.");
        synchronized(gate){op.run();dirty=true;revision++;}refresh();status(msg,false);
    }
    void mobile(){
        pause();
        int n=new int[]{21,33,49}[grid.getSelectedIndex()];
        change(()->session.projectFlow(n),"Flow pan recorded. Choose a pour position and mass or use Spatula.");
        lens.switchTo(3);lens.house.room.framePan();lens.house.drawer(false);
    }
    void add(){
        if(selected==3&&session.flowing()){
            pause();
            double g=number(dose,2,40),t=number(chill,2,60),x=28*(position.getSelectedIndex()-1);
            change(()->session.pour(g,t,x,0),fmt("Added %.2f g double cream at %.1f °C. Inspect the emulsion field or sweep through it.",g,t));
            return;
        }
        var key=Session.INGREDIENTS.get(ingredients.getSelectedIndex());double mass=number(grams,1,5000),c=number(start,0,100);
        change(()->session.add(selected,key,mass,c),"Added "+title(key)+" to "+Session.SLOTS.get(selected)+".");
    }
    void heat(int i){
        var f=i==3?pan:oven;double val=number(f,0,350);
        if(val!=Math.rint(val))throw new IllegalArgumentException("Use a whole degree for the boundary.");
        change(()->session.heat(i,(int)val),Session.SLOTS.get(i)+" boundary set to "+(int)val+" °C.");
    }
    void mix(){change(()->session.stir(selected,!session.stirring(selected)),"Mechanical treatment updated at this station.");}
    void transfer(boolean part){
        int from=selected,to=destination.getSelectedIndex();double amount=part?number(percent,1,99)/100:1;
        change(()->{if(part)session.split(from,to,amount);else session.move(from,to);},
            part?"Portion divided by mass. No cut surfaces are modelled.":"Transfer recorded. The selected station now holds the batch.");
        select(to);
        if(lens.mode==3)lens.house.drawer(false);
    }
    void spatial(){
        pause();
        if(session.panStation()!=selected)
            change(session::projectPan,"Spatial grid recorded. Apply pan heat, step or run. Use Spatula for one-second strokes.");
        lens.switchTo(1);
    }
    void discard(){
        pause();if(JOptionPane.showConfirmDialog(frame,session.film()!=null&&selected==3?"Remove the matrix and all of the separate oil film? Both enter the export ledger.":"Remove this material from the kitchen? Its exported mass and energy stay in the ledger.",
                "Remove batch",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION)
            change(()->session.remove(selected),"Material removed and recorded.");
    }
    void step(int n){pause();change(()->session.advance(n),"Advanced every occupied station by "+n+" s.");}
    void toggle(){
        if(replaying()){viewer.toggle();return;}
        if(watching!=null)return;
        synchronized(gate){running=!running;startNanos=last=System.nanoTime();startSeconds=session.seconds();accrued=0;revision++;}
        refresh();status(running?"All occupied stations are advancing.":"Paused at a complete kitchen tick.",false);
    }
    void pause(){if(replaying())viewer.pause();synchronized(gate){running=false;revision++;}refresh();}
    void tick(){
        synchronized(gate){
            if(!running)return;
            long now=System.nanoTime();double elapsed=(now-last)*1e-9;last=now;
            if(elapsed>3){running=false;revision++;SwingUtilities.invokeLater(()->status("Clock paused after a long system delay.",true));return;}
            // Bound wall-time backlog. No physical tick is discarded or stretched.
            accrued=Math.min(2,accrued+elapsed*speed);
            if(accrued>=1){
                try{session.advance(1);accrued-=1;dirty=true;revision++;}
                catch(RuntimeException ex){running=false;revision++;SwingUtilities.invokeLater(()->failed(ex));}
            }
        }
    }

    void shutdown(){
        if(watching!=null)watching.shutdown();
        redraw.stop();synchronized(gate){running=false;}scheduler.shutdownNow();frame.dispose();
        editors.remove(this);
        if(replaying())viewer.restore();
    }
    void close(){if(replaying()||allowReplace())shutdown();}
    boolean allowReplace(){
        if(replaying()||watching!=null)return false;
        pause();
        if(!dirty)return true;
        int answer=JOptionPane.showOptionDialog(frame,"Save your changes to this kitchen first?",
            "Unsaved experiment",JOptionPane.YES_NO_CANCEL_OPTION,JOptionPane.WARNING_MESSAGE,null,
            new Object[]{"Save","Discard changes","Cancel"},"Save");
        return answer==1||(answer==0&&saveDialog(false));
    }
    void setSession(Session s,Path file){
        synchronized(gate){
            running=false;session=s;saved=file;protectedPath=null;revision++;dirty=file==null&&!s.log().isEmpty();
            pan.setText(""+s.target(3));oven.setText(""+s.target(4));
        }
        lens.skillet.leave();int first=0;for(int i=0;i<5;i++)if(s.at(i)!=null){first=i;break;}
        var last=s.lastAdmission();
        dose.setText(Double.toString(last[0]));chill.setText(Double.toString(last[1]));
        boolean preset=(last[2]==-28||last[2]==0||last[2]==28)&&last[3]==0;
        position.setSelectedIndex(preset?(int)(1+last[2]/28):-1);
        position.setToolTipText(s.hasPour()?fmt("Recorded centre (%.2f, %.2f) mm",last[2],last[3]):"Left, centre or right at −28, 0 or +28 mm.");
        var args=s.initialTin();
        lens.flour.setText(args[1]);lens.water.setText(args[2]);lens.egg.setText(args[3]);lens.initial.setText(args[4]);
        lens.heat.setText(s.slab()==null?"180":""+s.tinTarget());
        lens.fidelity.setSelectedIndex(s.tinLayers()==24?1:0);lens.house.tin=s.slab()!=null&&s.panStation()<0;lens.switchTo(3);select(s.panStation()>=0?s.panStation():first);speedPicker.setSelectedIndex(0);
        lens.house.room.resetCamera();
    }
    void newSession(){if(allowReplace()){setSession(new Session(),null);status("New empty kitchen.",false);}}
    Path choose(String title,String ext){
        var dialog=new FileDialog(frame,title,ext==null?FileDialog.LOAD:FileDialog.SAVE);
        if(saved!=null)dialog.setDirectory(saved.toAbsolutePath().getParent().toString());
        if(ext!=null)dialog.setFile("Kitchen-"+(long)session.seconds()+"s"+ext);
        dialog.setVisible(true);String name=dialog.getFile();String dir=dialog.getDirectory();dialog.dispose();
        if(name==null)return null;
        if(ext!=null&&!name.toLowerCase(java.util.Locale.ROOT).endsWith(ext))name+=ext;
        var file=Path.of(dir,name);
        if(ext!=null && Files.exists(file) && JOptionPane.showConfirmDialog(frame,"Replace "+file.getFileName()+"?",
                title,JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return null;
        return file;
    }
    boolean saveDialog(boolean as){
        if(replaying()||watching!=null)return false;
        pause();Path file=saved==null||as?choose("Save complete kitchen",".gstudio"):saved;
        if(file==null)return false;
        try{save(file);return true;}catch(IOException|RuntimeException e){failed(e);return false;}
    }
    void save(Path file)throws IOException{
        if(replaying()||watching!=null)throw new IOException("Use Branch here to save an editable copy.");
        guardDestination(file);pause();session.save(file);saved=file;dirty=false;revision++;refresh();
        status("Saved "+file.getFileName()+". Use Save As to preserve this point before branching.",false);
    }
    void exportDialog(){
        pause();Path f=choose("Export reproducible record",".tsv");
        if(f!=null)try{guardDestination(f);session.export(f);status("Exported "+f.getFileName()+". Use Open to replay.",false);}
        catch(IOException e){failed(e);}
    }
    void openDialog(){
        if(!allowReplace())return;
        Path file=choose("Open a trusted .gstudio kitchen or .tsv record",null);
        if(file!=null)try{open(file);}catch(IOException e){failed(e);}
    }
    void open(Path file)throws IOException{
        if(replaying()||watching!=null)throw new IOException("Return to the editor before opening another kitchen.");
        pause();boolean record=file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".tsv");
        var restored=record?Session.replay(file):Session.load(file);
        setSession(restored,record||restored.importedEarlier()?null:file);
        if(saved==null)protectedPath=file;
        status((record?"Replayed ":"Verified and restored ")+file.getFileName()+". Paused.",false);
    }
    void verify(){pause();session.verify();status(session.extended()?"Current checkpoint round-trip passed. No full replay.":"Replay matched the kitchen checkpoint byte for byte.",false);}
    void card(String title,String text){
        var area=new JTextArea(text,Math.min(text.lines().toList().size()+2,26),53);
        area.setBackground(PANEL);area.setForeground(INK);area.setFont(font(14,false));area.setLineWrap(true);area.setWrapStyleWord(true);
        area.setEditable(false);area.setBorder(new EmptyBorder(14,16,14,16));area.setCaretPosition(0);
        JOptionPane.showMessageDialog(frame,new JScrollPane(area),title,JOptionPane.PLAIN_MESSAGE);
    }
    void details(){
        pause();var a=session.at(selected);if(a==null)return;
        var s=new StringBuilder().append(session.name(selected)).append("    /    ").append(clock(session.seconds())).append("\n\n");
        boolean mobile=session.flowing()&&selected==3;
        if(mobile)s.append(fmt("Capacity-weighted mean %.3f °C%n",a.temperatureC()));
        else if(a.massKg()==0)s.append("Depleted. Temperature unavailable.\n");else s.append(fmt("Bulk %.3f °C     Surface estimate %.3f °C\n",a.temperatureC(),a.surfaceC()));
        s.append(fmt("Mass %.5f g     Estimated volume %.2f mL\n",a.massKg()*1000,a.volumeM3()*1e6));
        for(var e:a.compositionKg().entrySet())if(e.getValue()>0)s.append(fmt("%s   %.5f g\n",e.getKey(),e.getValue()*1000));
        if(!mobile)s.append(fmt("\nLiquid fat subset %.4f g   ·   Ice subset %.4f g\n",a.liquidFatKg()*1000,a.iceKg()*1000));
        s.append(fmt("Net batch heat %.3f J    Evaporated %.4f g\n",a.ledger().heatJ(),a.ledger().evaporatedKg()*1000));
        if(!mobile)s.append(fmt("Coagulated %.4f   ·   Denatured %.4f\nHydration %.4f   ·   Uniformity %.4f\n",a.texture().coagulated(),a.texture().denatured(),a.texture().hydration(),a.texture().uniformity()));
        if(mobile){
            var flow=session.flow();var audit=session.flowBudget();
            s.append(fmt("Flow    %d × %d   ·   %.2f mm   ·   %d s%nMatrix setting %.4f   ·   %.3f g emulsion left%n",flow.n(),flow.n(),1000*flow.dx(),flow.seconds(),flow.setting(),flow.emulsionKg()*1000));
            s.append(fmt("Water lost   %.4f g matrix  ·  %.4f g emulsion%nNet from emulsion to matrix %+.3f J%nContact proxy %.2f cm²   ·   %d cells swept%n",1000*audit.matrixWaterLossKg(),1000*audit.dispersedWaterLossKg(),audit.toMatrixJ(),flow.contactM2()*10000,flow.touched()));
            s.append("No resolved droplet separation, fat phase transition, curds or through-depth profile.\n\n");
        }else if(session.panStation()==selected){
            var r=session.bed();
            var f=session.film();
            if(f!=null)s.append(fmt("Separate film   /   %.4f g   %.3f °C    %.3f J%nHeat to matrix %.3f J   ·   plate to film %.3f J%nMatrix readings exclude film. No fat transfer or dispersion.%n",1000*f.massKg(),f.temperatureC(),f.enthalpyJ(),f.toFoodJ(),f.panJ()));
            s.append(fmt("Spatial aggregate · %.2f cm² last contact, %d groups, %d broken, %.2f mm mean path%n%n",r.contactM2()*1e4,r.groups(),r.broken(),r.travelM()*1000));
        }else s.append("Structural indices depend on composition. This bulk model has no resolved cells, layers or contact patches.\n\n");
        var b=session.account();
        s.append(fmt("Whole kitchen   /   %.3f g present, %.3f g exported\nBoundary %.4f J    Conversion %.4f J\n\n",b.storedKg()*1000,b.exportedKg()*1000,b.boundaryJ(),b.conversionJ()));
        s.append(String.join("\n",session.log()));card("Inspection  /  "+Session.SLOTS.get(selected),s.toString());
    }
    void guide(){
        pause();card("Studio 0.3.0 Alpha   /   Experimental kitchen","""
            Frying pan opens a separate finite-metal experiment. Let Direct finish, then press Play. Try Section and Temperature. Use Inventory for hidden liquid, Branch for alternative heating, and Director to arrange shots. The specimen is synthetic. Explore groups earlier studies. Neither changes the current Kitchen.

            Arrangement opens a separate editable timeline of this Full kitchen. Choose Demo for a camera and timing comparison. In Arrangement, Kitchen opens an independent editable state at the playhead.

            Replay a Full experiment
            Replay opens a separate viewer from the beginning. Time advances in simulated seconds. Use Play, Pause, Restart or the timeline. Click an event to pause immediately before it. After shows the result of just that event. Branch here creates a separate unsaved editor. Return restores the original, paused, including unsaved edits. The original stays available when you branch.

            The blade follows the recorded straight path over 0.9 s, then clears for 0.1 s. Only its position is animated. The food and measurements update at whole seconds. Stir is a recorded bulk treatment with no tool path. Camera motion, deliberation and pointer previews were never recorded. Full files retain the 0.1.7 numerical format.

            Recording policy
            Full supports verified replay and TSV export, with 900 s total spatial pan time. Save first. Extend creates a separate current-state branch with the same solver. No full replay or TSV. Verify checks checkpoint reconstruction. Both modes keep the kitchen and tin limits. Save As for a branch. Extended retains the oil film or the flow field.

            Layer over oil
            Add 5–25 g liquid oil at 0–100 °C to Pan. Prepare 40–150 g wet matrix in Bowl and stop stirring both. Select Pan and choose Layer bowl. Heat passes between distinct inventories. Details lists film and matrix separately. The footprint is illustrative. No absorption, displacement or emulsification. Cool in place. Remove exports both.

            Bulk pools assume complete floor wetting. Tissue marbling, caps, colour and shine are illustrative. Whole egg is one mixed bulk phase. No separate yolk mechanics.

            Flow pan and cream
            Select Pan. Add 100 g of egg at 20 °C. Select the grid and Flow pan in Prepare. Set the pan to 145 °C. Try +10 s five times, select Spatula and drag across the pan. Pour 20 g cream at 6 °C near the left edge or choose the centre. Drag the blade centre to sweep again. Inspect shows the local fields. The pour deposits a prescribed footprint in one operation. Both materials move together, with separate temperatures. No folding or physical curds are resolved. Use 1–180 °C. Cool in place or remove all.

            Spatial pan
            Mix a wet batch in Bowl with Stir and advance time. Move 40–150 g to Pan. Save before using Spread in Kitchen for a bulk comparison. Apply a pan temperature up to 220 °C. Run, then click Spatula to pause and frame the pan. Drag at least 5 mm inside the ring. Release advances all stations by one second. The cursor shows the blade footprint on the pan floor. Esc puts the spatula down. Mesh shows the numerical parcels instead of the illustrative surface. Inspect opens plan strokes, probes and To board. The grid stays fixed.

            Start anywhere
            Select an object or label in Kitchen. Drag to orbit and scroll to zoom. Prepare adds ingredients or changes heat. Move & inspect gives transfer, stir and division. Inspect opens the scientific view. Esc returns to the room. Option (Mac) or Alt with 1 to 6 selects worktop, board, bowl, pan, oven or tin.

            Choose a material, grams and °C, then Add. The pan and oven each have a separate Apply button. Both begin at room temperature. Try 100 g of egg on the worktop, move to Pan, apply 160 °C and run. Pause to inspect. Move to Bowl to cool.

            Choose Stations for a dashboard with shared history. Select 3D for a bulk view of the current station. Its outline is illustrative. Switch back to Stations to select another batch. Drag, scroll and double-click to rotate, zoom and recentre.

            Graphics controls only the room. Approach frames the selected vessel. Reset restores the camera. Labels overlays all readings. Draw time excludes the solver and display compositor. LIVE shows achieved simulation speed. A busy machine may advance more slowly than requested.

            Choose a tin grid before filling it. The standard 12 cells at 4 Hz and finer 24 at 8 Hz are distinct reproducible experiments. Differences can be large. Neither is physically validated. Admission fixes the grid. Branch from a save before filling to compare.

            3D Tin admits a separate fresh mixture. Fill once, then Apply a thermal exposure and step or run. Choose Whole or Section and drag the cell probe. Only depth varies. The tin cannot exchange batches. Its 900 s limit stops the entire clock. Save before admission to branch. Opening an earlier file requires a new save.

            Every second advances all stations. The speed changes wall time only. The clock pauses for files, the Details dialog and errors. Use the selection cards while running to keep following the other batches.

            Move to an occupied destination to combine compatible material. Divide transfers a mass fraction into an empty station. Stir applies to the station until stopped. The board is a resting location. Blade input is kinematic on a spatial pan. No shell, whisk aeration or free flow.

            The bulk solver excludes fat melting. Oil and butter cannot be blended here. Milk, meat and butter may stop the clock when crossing a phase change. Try egg white or a flour and water blend. If a step fails, change the boundary, move the batch or remove it. Removal records an export.

            Save As creates a branch. Open restores and verifies a trusted kitchen or replays an exported TSV. In Full, Verify compares the current checkpoint to action replay. Only complete simulated seconds are recorded. Each kitchen supports 24 simulated hours and 512 operations excluding clock advances.

            Mac shortcuts for Kitchen
            ⌘N new    ⌘O open    ⌘S save    ⇧⌘S branch    ⌘Return run or pause
            ⌘P frying pan    ⌘E explore    ⌘L milk fat    ⌘J arrangement    ⌘R replay
            On Windows and Linux, use the labelled Kitchen and Replay controls.

            Modelled indices and temperatures cannot establish food safety or suitability for consumption.
            """);
    }
    public static void main(String[] args)throws Exception{
        if(args.length>1&&args[0].equals("--film")){
            PanStudio.render(java.util.Arrays.copyOfRange(args,1,args.length));return;
        }
        if(args.length==2&&args[0].equals("--verify-pan")){
            org.gastronomica.research.HobLab.verify(Path.of(args[1]));return;
        }
        if(args.length>=3&&args[0].equals("--calculate-pan")){
            org.gastronomica.research.Hob.main(java.util.Arrays.copyOfRange(args,1,args.length));return;
        }
        if(args.length==2&&args[0].equals("--verify-lipid")){
            var opened=LipidFile.read(Path.of(args[1]),n->{});
            System.out.println("Verified 61 frozen-phase records per arm. A "+LipidFile.digest(opened.data().a()));
            System.out.println("B "+LipidFile.digest(opened.data().b()));
            return;
        }
        if(args.length==1&&args[0].equals("--check-metal")){
            if(!NativeView.READY)throw new IllegalStateException(NativeView.DEVICE);
            SwingUtilities.invokeAndWait(()->{
                var r=new Room(i->{});r.setSize(960,540);
                var dst=new java.awt.image.BufferedImage(960,540,java.awt.image.BufferedImage.TYPE_INT_RGB);
                var g=dst.createGraphics();r.paint(g);g.dispose();
                if(r.quality()!=2)throw new IllegalStateException(r.warning());
                int mask=0;
                for(int y=0;y<540;y++)for(int x=0;x<960;x++){
                    int i=r.pixelOwner(x,y);if(i>=0)mask|=1<<i;
                }
                if(mask!=63)throw new IllegalStateException("Station mask "+mask);
                System.out.println(NativeView.DEVICE+" · six Metal picks in the packaged kitchen");
            });
            return;
        }
        if(args.length==2&&args[0].equals("--verify-dcw")){
            var file=DcwFile.open(Path.of(args[1]));
            var a=ScoreRun.compute(file.project().a(),null);
            if(!a.digest().equals(file.digestA()))throw new IOException("A result mismatch");
            System.out.println("Verified A · "+a.duration()+" s · "+a.digest());
            if(file.project().b()!=null){
                var b=ScoreRun.compute(file.project().comparison(),null);
                if(!b.digest().equals(file.digestB()))throw new IOException("B result mismatch");
                System.out.println("Verified B · "+b.duration()+" s · "+b.digest());
            }
            return;
        }
        if(args.length>0&&args[0].equals("--verify")){
            Path f=Path.of(args[1]);var x=f.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".tsv")?Session.replay(f):Session.load(f);
            x.verify();System.out.println("Verified "+x.seconds()+" s "+x.account());return;
        }
        System.setProperty("apple.awt.application.name","Gastronomica Studio 0.3.0 Alpha");
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        UIManager.put("ToolTip.background",LIFT);UIManager.put("ToolTip.foreground",INK);
        SwingUtilities.invokeLater(()->{
            try{
                if(args.length>=1&&args.length<=2&&args[0].equals("--lipids"))LipidDesk.open(args.length==2?Path.of(args[1]):null);
                else if(args.length==1&&args[0].equals("--volume"))org.gastronomica.research.VolumeLab.open();
                else if(args.length==1&&args[0].equals("--hob"))PanStudio.open(Studio::returnToKitchen);
                else if(args.length==1&&args[0].equals("--lift"))org.gastronomica.research.LiftLab.open(()->LipidDesk.open(null));
                else if(args.length==1&&args[0].equals("--dose"))org.gastronomica.research.DoseLab.open(()->LipidDesk.open(null));
                else if(args.length==1&&args[0].equals("--gap"))org.gastronomica.research.GapLab.open(()->LipidDesk.open(null));
                else if(args.length==1&&args[0].equals("--island"))org.gastronomica.research.IslandLab.open(()->LipidDesk.open(null));
                else if(args.length==1&&args[0].equals("--pan"))org.gastronomica.research.PanLab.open(()->LipidDesk.open(null));
                else if(args.length==1&&args[0].equals("--memory"))org.gastronomica.research.MemoryLab.open(()->LipidDesk.open(null));
                else if(args.length==1&&args[0].equals("--material"))org.gastronomica.research.MaterialLab.open();
                else if(args.length==1&&args[0].equals("--demo"))Arrangement.demo();
                else if(args.length==2&&args[0].equals("--arrange"))Arrangement.open(Path.of(args[1]));
                else new Studio().show();
            }catch(Exception ex){JOptionPane.showMessageDialog(null,ex.getMessage(),"Unable to open arrangement",JOptionPane.ERROR_MESSAGE);new Studio().show();}
        });
    }
}
