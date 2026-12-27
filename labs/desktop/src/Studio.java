import com.google.gson.JsonObject;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Locale;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/**
 * The event thread owns every widget and View mutation. Commands are strings in the
 * existing LabEngine protocol. Painting a chart, switching a field or moving the
 * camera never sends a command. Only acknowledged observations enter the graph.
 */
final class Studio extends LabWidget {
    final Controls controls;
    final View view;
    final ArrayList<LabReading.Point> history=new ArrayList<>();
    LabReading s;
    LabReading.Setup setup;
    boolean inspecting, water, busy;
    private boolean playing;
    private double volume=.48;
    private final JMenuBar header=new JMenuBar(){
        @Override protected void paintComponent(Graphics g) {
            g.setColor(CHROME);g.fillRect(0,0,getWidth(),getHeight());
        }
    };
    private final JLabel state=title("Paused"), sample=label("",PAPER,24,true),
        facts=label("",ASH,12,false), elapsed=label("",PAPER,21,true), notice=label("",ASH,12,true);
    private final JPanel overlays=panel(new BorderLayout());
    private final JComponent legend=new Legend();
    private final Button[] presets=new Button[5],speeds=new Button[4],fields=new Button[4];
    private final Button play,step,inspect,volumeButton,cut,underside;
    private final Sidebar side;
    private final Timer dismiss=new Timer(4800,e->clearStatus());
    private final Timer heat=new Timer(75,e->applyHeat());
    private final String[] names={"empty","oven","egg","bacon","steak"};
    private final int[] rates={1,4,12,32};

    Studio(Controls controls, Component viewport, View view, JsonObject initial) {
        super();
        this.controls=controls; this.view=view;
        dismiss.setRepeats(false);heat.setRepeats(false);
        // Keep transient UI above the heavyweight OpenGL canvas.
        JPopupMenu.setDefaultLightWeightPopupEnabled(false);
        ToolTipManager.sharedInstance().setLightWeightPopupEnabled(false);
        setLayout(new BorderLayout());
        setBackground(LINE);
        play=new Button("Play or pause",this::toggle).symbol("play").accent().size(42,42).tip("Play / pause   Space");
        step=new Button("Step one second",this::single).symbol("step").flat().size(32,36).tip("Step one second   .");
        inspect=new Button("Inspect",this::inspect).mark("inspect").size(104,34).tip("Toggle inspection   I");
        volumeButton=new Button("Sound level",this::sound).symbol("speaker").flat().size(29,31);
        cut=new Button("Section",this::section).mark("section").size(94,32).tip("Cross-section   C");
        underside=new Button("Underside",this::underside).size(86,32).tip("Egg contact face");
        styleMenu();
        JPanel stage=panel(new BorderLayout());
        stage.setOpaque(true);stage.setBackground(INK);
        stage.add(description(),BorderLayout.NORTH);
        stage.add(viewport,BorderLayout.CENTER);
        stage.add(transport(),BorderLayout.SOUTH);
        mouse(viewport);
        side=new Sidebar(this);
        JPanel body=panel(new BorderLayout(1,0));
        body.add(stage,BorderLayout.CENTER);body.add(side,BorderLayout.EAST);
        add(body,BorderLayout.CENTER);
        notice.setOpaque(true);notice.setBackground(SOFT);
        notice.setBorder(new EmptyBorder(7,17,7,17));
        notice.setVisible(false);
        add(notice,BorderLayout.SOUTH);
        keys();
        accept(initial,true);
        playback(false,4,.48,false);
    }

    JMenuBar menu(){return header;}

    void status(String text, boolean error) {
        dismiss.stop();
        if(text==null||text.isBlank()){clearStatus();return;}
        notice.setText((error?"Check settings   /   ":"")+text.replace('\n',' '));
        notice.setToolTipText(text);
        notice.setForeground(error?RED:MINT);
        notice.setVisible(true);
        revalidate();
        dismiss.setInitialDelay(error?12000:4800);
        dismiss.start();
    }
    private void clearStatus(){notice.setVisible(false);revalidate();}

    void playback(boolean running,double speed,double level,boolean locked) {
        if(busy!=locked)side.lock(locked);
        playing=running;busy=locked;volume=level;
        play.mark(playing?"pause":"play");play.setEnabled(!busy);play.repaint();
        step.setEnabled(!busy&&!playing);
        volumeButton.mark(volume==0?"mute":"speaker");volumeButton.repaint();
        for(int i=0;i<rates.length;i++)speeds[i].setSelected(rates[i]==speed);
        for(Button b:presets)b.setEnabled(!busy);
        describe();
    }

    void accept(JsonObject snapshot, boolean reset) {
        LabReading before=s;
        s=new LabReading(snapshot);
        boolean fresh=before==null||reset||!before.sample.equals(s.sample);
        boolean shape=fresh || (s.medium!=null)!=(before.medium!=null);
        if(fresh) {
            heat.stop();
            setup=new LabReading.Setup(s);
            inspecting=false;
            history.clear();
            view.highlight=view.contact=view.contactMap=view.cut=false;
            view.station=-1;view.field=0;view.phase=0;
            view.region=s.sample.equals("egg")?1:0;
            view.cell=s.empty?0:(s.region(view).getAsJsonArray("cells").size()-1)/2;
            view.camera(home());
            clearStatus();
        } else if(view.wide&&before.onPan!=s.onPan) {
            view.offsetX=s.onPan?118:-233;
        }
        if(!history.isEmpty() && s.point.time()==history.getLast().time() &&
            s.turned==history.getLast().turned())history.removeLast();
        history.add(s.point);
        if(history.size()>600)history.removeFirst();
        elapsed.setText(clock(s.point.time()));
        if(shape)side.rebuild(fresh);else side.refresh();
        describe();
        mode();
    }

    void restoreHistory(java.util.Collection<LabReading.Point> trace) {
        history.clear();
        history.addAll(trace);
        if(history.isEmpty())history.add(s.point);
        side.refresh();
    }
    private void describe() {
        state.setText((playing?"RUNNING":"PAUSED")+"   /   "+(s.empty?s.medium!=null?"BUTTER":"EMPTY":
            s.oven!=null?s.onPan?"BAKING":"COOLING":s.onPan?"ON PAN":"RESTING"));
        state.setForeground(playing?MINT:EMBER);
        sample.setText(switch(s.sample){
            case "egg" -> "Fried egg"; case "bacon" -> "Streaky bacon";
            case "steak" -> "Beef steak"; case "dough" -> "Wheat dough";
            case "oven" -> "Oven"; default -> "Pan";
        });
        if(s.empty)facts.setText(s.oven!=null?fmt("Prescribed air, walls and tray  ·  %.0f °C",n("panC")):
            fmt("Finite plate  ·  %.1f °C",LabReading.n(s.vessel,"panC")));
        else facts.setText(fmt("%.1f g  ·  %.1f mm  ·  ",n("massG"),s.depth)+(s.oven!=null?
            "Specimen "+clock(n("foodSeconds")):"Face "+(s.turned?"B":"A")+" down  ·  "+s.stationMode()));
        inspect.setEnabled(!busy&&(!s.empty||s.medium!=null));
        inspect.setText(inspecting?"Controls":"Inspect");
        inspect.accent=inspecting;
        inspect.setSelected(true);
        inspect.repaint();
        for(int i=0;i<presets.length;i++)presets[i].setSelected(i==0?s.vessel!=null:i==1?s.oven!=null:
            s.vessel==null&&s.sample.equals(names[i]));
    }

    private double n(String key) {return LabReading.n(s.data,key);}
    private String home() {
        return s.oven==null?"default":s.empty?"oven":view.cut?"crumb":"loaf";
    }
    void camera(String key) {
        view.camera(key);
        if(view.wide&&!s.onPan)view.offsetX=-233;
        controls.redraw();
    }

    void mode() {
        cut.accent=view.cut;cut.setSelected(view.cut);cut.repaint();
        underside.accent=view.contact;underside.setSelected(view.contact);underside.repaint();
        underside.setVisible(s.sample.equals("egg"));
        for(int i=0;i<fields.length;i++)fields[i].setSelected(!view.contactMap&&view.field==i);
        overlays.setVisible(!s.empty);
        legend.setVisible(view.contactMap||view.field!=0);
        legend.repaint();
    }

    void field(int i) {
        view.field=i;view.contactMap=false;
        mode(); side.refresh(); controls.redraw();
    }
    void section() {
        if(s.empty||busy)return;
        view.contact=false;view.cut=!view.cut;
        mode();camera(view.cut&&s.oven==null?"section":home());
    }
    void underside() {
        if(!s.sample.equals("egg")||busy)return;
        view.cut=false;view.contact=!view.contact;
        mode();camera(view.contact?"overhead":home());
    }
    void inspect() {
        if(busy||s.empty&&s.medium==null)return;
        inspecting=!inspecting;side.rebuild(true);describe();
    }
    private void fresh(LabReading.Setup next) {
        if(busy)return;
        heat.stop();
        try {
            String command=next.create();
            controls.pause();
            controls.send(command);
        } catch(NumberFormatException ex) { badSeed(); }
    }
    void startSample() { fresh(setup); }
    void insert() {
        try {send(setup.insert());} catch(NumberFormatException ex){badSeed();}
    }
    private void badSeed(){status("Use a whole seed between 0 and 4294967295.",true);}
    void requestHeat(){if(!busy)heat.restart();}
    private void applyHeat(){
        heat.stop();
        if(!busy)controls.send(setup.boundary());
    }
    private void flush(){if(heat.isRunning())applyHeat();}
    void send(String command){if(!busy){flush();controls.send(command);}}
    void move(){if(!s.empty)send(s.onPan?"rest":"pan");}
    void turn(){if(s.sample.equals("steak")||s.sample.equals("bacon"))send("turn");}
    private void single(){if(!busy&&!playing){flush();controls.step();}}
    private void toggle(){if(!busy){flush();controls.toggle();}}
    private void document(String job){if(!busy){flush();controls.document(job);}}

    private void styleMenu() {
        for(String k:new String[]{"Menu","MenuItem","RadioButtonMenuItem","PopupMenu"}) {
            UIManager.put(k+".background",CHROME);
            UIManager.put(k+".foreground",PAPER);
            UIManager.put(k+".selectionBackground",ACTIVE);
            UIManager.put(k+".selectionForeground",PAPER);
            UIManager.put(k+".font",font(13,false));
            UIManager.put(k+".acceleratorForeground",ASH);
        }
        header.setUI(new javax.swing.plaf.basic.BasicMenuBarUI());
        header.setLayout(new BorderLayout());
        header.setOpaque(true);
        header.setBackground(CHROME);
        header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,0,1,0,LINE),
            new EmptyBorder(9,16,9,15)));
        JPanel brand=new JPanel(new FlowLayout(FlowLayout.LEFT,6,7)) {
            protected void paintComponent(Graphics graphics) {
                icon((Graphics2D)graphics,"flame",0,10,EMBER);
            }
        };
        brand.setOpaque(false);brand.setBorder(new EmptyBorder(0,17,0,0));
        brand.add(label("Gastronomica",PAPER,18,true));
        JLabel lab=title("Lab");lab.setForeground(EMBER);lab.setBorder(new EmptyBorder(4,7,4,7));
        lab.setOpaque(true);lab.setBackground(new Color(0x392e26));brand.add(lab);
        header.add(brand,BorderLayout.WEST);
        String[] text={"Pan","Oven","Egg","Bacon","Steak"};
        for(int i=0;i<names.length;i++){
            String key=names[i];
            presets[i]=new Button(text[i],()->fresh(new LabReading.Setup(key))).flat().size(78,32)
                .mark(i==0?"pan":key).tip("Start a fresh "+(i<2?"empty ":"")+text[i].toLowerCase(Locale.ROOT)+" experiment");
        }
        JPanel center=panel(new FlowLayout(FlowLayout.CENTER,0,0));
        center.add(pill(INK,3,presets));header.add(center,BorderLayout.CENTER);
        JPanel right=panel(new FlowLayout(FlowLayout.RIGHT,6,2));
        right.add(volumeButton);
        JButton file=new Button("Experiment",()->{}).size(98,34).flat().tip("Replays, exports and quality");
        file.addActionListener(e->experiment(file));right.add(file);right.add(inspect);
        header.add(right,BorderLayout.EAST);
    }

    private void sound(){
        JPopupMenu menu=new JPopupMenu();
        menu.setBorder(new EmptyBorder(11,14,11,14));
        JPanel options=panel(new BorderLayout(10,0));
        JLabel v=label("",EMBER,12,true);
        v.setPreferredSize(new Dimension(46,22));
        v.setText(fmt("%.0f%%",100*volume));
        options.add(v,BorderLayout.WEST);
        options.add(slider("Volume",0,100,1,100*volume,x->{v.setText(fmt("%.0f%%",x));controls.volume(x/100);}));
        menu.add(options);
        menu.show(volumeButton,-100,34);
    }
    private JMenuItem item(String text,Runnable action){
        JMenuItem i=new JMenuItem(text);i.setName(text);
        i.setUI(new javax.swing.plaf.basic.BasicMenuItemUI());
        i.addActionListener(e->action.run());i.setBorder(new EmptyBorder(6,12,6,12));
        return i;
    }
    private void openStudy(String key) {
        var file=Lab.STUDIES.resolve(key+".html").toFile();
        try {
            Desktop desktop=Desktop.getDesktop();
            if(desktop.isSupported(Desktop.Action.BROWSE)) desktop.browse(file.toURI());
            else desktop.open(file);
        } catch(java.io.IOException|UnsupportedOperationException|SecurityException|IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this,"Open this file in a web browser:\n"+file,
                    "Offline film study",JOptionPane.INFORMATION_MESSAGE);
        }
    }
    private Window layers;
    Window openLayers() {
        if (layers==null || !layers.isDisplayable())
            layers=org.gastronomica.lab.layers.LasagneLab.open(SwingUtilities.getWindowAncestor(this));
        else {
            layers.toFront();
            layers.requestFocus();
        }
        return layers;
    }
    boolean closeLayers() {
        if (layers==null || !layers.isDisplayable()) return true;
        layers.dispatchEvent(new WindowEvent(layers,WindowEvent.WINDOW_CLOSING));
        return !layers.isDisplayable();
    }
    private Window wok;
    Window openWok() {
        if (wok == null || !wok.isDisplayable()) {
            wok = org.gastronomica.WokLab.open(SwingUtilities.getWindowAncestor(this));
        } else {
            wok.toFront();
            wok.requestFocus();
        }
        return wok;
    }
    private void experiment(Component invoker) {
        JPopupMenu menu=new JPopupMenu();
        menu.add(item("Save experiment…",()->document("save")));
        menu.add(item("Open checkpoint…",()->document("resume")));
        menu.add(item("Replay and verify…",()->document("verify")));
        JMenu examples=new JMenu("Replay example");
        examples.setUI(new javax.swing.plaf.basic.BasicMenuUI());
        for(String example:new String[]{"egg-fixed","egg-moving","bacon-fixed","bacon-moving","bacon-oneway",
            "bacon-dry","bacon-coupled","bacon-finite","bacon-legacy","steak-cold","steak-rim","steak-dry",
            "steak-butter","steak-plate","turn-rest","preheated-pan","bake-cool"}){
            String human=Character.toUpperCase(example.charAt(0))+example.substring(1).replace('-',' ');
            examples.add(item(human,()->document("example:"+example+".json")));
        }
        menu.add(examples);
        menu.add(item("Live wok (research)…",this::openWok));
        menu.add(item("The Art of Lasagne (research)…",this::openLayers));
        JMenu studies=new JMenu("Film studies (offline)");
        studies.setUI(new javax.swing.plaf.basic.BasicMenuUI());
        studies.add(item("The Science of Cooking",()->openStudy("Cooking")));
        studies.add(item("Fire and Ice",()->openStudy("Fire")));
        studies.add(item("Breaking Apart",()->openStudy("Mince")));
        studies.add(item("The Art of Scrambling",()->openStudy("Egg")));
        menu.add(studies);
        menu.addSeparator();
        menu.add(item("Export snapshot JSON…",()->document("json")));
        menu.add(item("Export cell profiles CSV…",()->document("profile")));
        menu.add(item("Export history CSV…",()->document("trace")));
        menu.addSeparator();
        JMenu quality=new JMenu("Rendering quality");
        quality.setUI(new javax.swing.plaf.basic.BasicMenuUI());
        String[] levels={"Eco · 1×","Balanced · 2× MSAA","Fine · 4× MSAA"};
        for(int i=0;i<3;i++){
            int level=i;
            JRadioButtonMenuItem option=new JRadioButtonMenuItem(levels[i],view.quality==i);
            option.setUI(new javax.swing.plaf.basic.BasicRadioButtonMenuItemUI());
            option.addActionListener(e->{view.quality=level;controls.redraw();});
            quality.add(option);
        }
        menu.add(quality);
        menu.add(item("About this experiment",()->JOptionPane.showMessageDialog(this,
            "Drag to orbit, scroll to zoom, double-click to reset the camera.\n"+
            "Pan and Oven start empty. Insert a specimen from the right panel\n"+
            "to retain the environment. Header buttons start a fresh experiment.\n"+
            "Save first to keep the current run.\n\n"+
            "Space    Play / pause           .    Advance one second\n"+
            "T            Turn meat               R    Move between heat and rest\n"+
            "I             Inspect                    C    Cross-section\n\n"+
            "Core 0.10.0 uses through-depth columns and provisional mechanics.\n"+
            "Colour, steam and sound are illustrative. The experimental model\n"+
            "cannot establish food safety.", Lab.TITLE,JOptionPane.PLAIN_MESSAGE)));
        menu.show(invoker,-80,invoker.getHeight());
    }


    private JPanel description() {
        JPanel bar=panel(new BorderLayout(12,0));
        bar.setBorder(new EmptyBorder(7,18,7,16));
        sample.setFont(new Font(Font.SERIF,Font.BOLD,23));
        JPanel factsPanel=panel(new BorderLayout(15,3));
        JPanel details=panel(new FlowLayout(FlowLayout.LEFT,0,2));
        state.setBorder(new EmptyBorder(0,0,0,15));
        details.add(state);details.add(facts);
        factsPanel.add(sample,BorderLayout.NORTH);factsPanel.add(details);
        bar.add(factsPanel);
        JPanel camera=panel(new FlowLayout(FlowLayout.RIGHT,0,7));
        camera.add(pill(CHROME,2,
            new Button("Station",()->camera(s.oven!=null&&s.onPan?"oven":"wide")).symbol("station").flat().size(34,30),
            new Button("Overhead",()->camera("overhead")).symbol("overhead").flat().size(34,30),
            new Button("Reset camera",()->camera(home())).symbol("home").flat().size(34,30)));
        bar.add(camera,BorderLayout.EAST);
        return bar;
    }

    private JPanel transport() {
        JPanel transport=panel(new BorderLayout());
        String[] names={"Natural","Temperature","Moisture","Material"};
        int[] widths={84,118,94,90};
        for(int i=0;i<4;i++){
            int f=i;
            fields[i]=new Button(names[i],()->field(f)).flat().size(widths[i],32).mark(names[i].toLowerCase(Locale.ROOT));
        }
        JPanel modes=panel(new FlowLayout(FlowLayout.LEFT,2,0));
        for(Button b:fields)modes.add(b);
        overlays.setBorder(new EmptyBorder(5,9,5,10));
        legend.setPreferredSize(new Dimension(260,24));
        overlays.add(legend,BorderLayout.NORTH);
        overlays.add(modes,BorderLayout.WEST);
        JPanel sections=panel(new FlowLayout(FlowLayout.RIGHT,5,0));
        sections.add(underside);sections.add(cut);
        overlays.add(sections,BorderLayout.EAST);
        transport.add(overlays,BorderLayout.NORTH);
        JPanel bar=panel(new BorderLayout(10,0));
        bar.setOpaque(true);bar.setBackground(CHROME);
        bar.setBorder(new EmptyBorder(10,10,10,17));
        JPanel left=panel(new FlowLayout(FlowLayout.LEFT,9,0));
        left.add(play);left.add(step);left.add(elapsed);
        bar.add(left,BorderLayout.WEST);
        for(int i=0;i<rates.length;i++){
            int speed=rates[i];
            speeds[i]=new Button(speed+"×",()->controls.speed(speed)).flat().size(44,29);
        }
        JPanel middle=panel(new FlowLayout(FlowLayout.CENTER,0,4));middle.add(pill(INK,2,speeds));
        bar.add(middle);
        bar.add(new Button("Reset",()->{
            LabReading.Setup reset=new LabReading.Setup(s);
            reset.pan=setup.pan;reset.air=setup.air;reset.h=setup.h;
            reset.vapour=setup.vapour;reset.convection=setup.convection;
            fresh(reset);
        }).mark("reset").flat().size(86,35).tip("Restart with current settings"),BorderLayout.EAST);
        transport.add(bar);
        return transport;
    }

    private void keys() {
        bind("SPACE",this::toggle);bind("PERIOD",this::single);
        bind("T",this::turn);bind("R",this::move);
        bind("I",this::inspect);bind("C",this::section);
        bind("control S",()->document("save"));bind("control O",()->document("resume"));
    }
    private void bind(String stroke,Runnable command){
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(stroke),stroke);
        getActionMap().put(stroke,new AbstractAction(){
            public void actionPerformed(ActionEvent e) {
                if(!busy)command.run();
            }
        });
    }
    private void mouse(Component viewport) {
        MouseAdapter listener=new MouseAdapter(){
            private Point last;
            public void mousePressed(MouseEvent e) {
                Studio.this.requestFocusInWindow();
                last=e.getPoint();
                if(e.getClickCount()==2)camera(home());
            }
            public void mouseDragged(MouseEvent e){
                if(last!=null){
                    view.drag(e.getX()-last.x,e.getY()-last.y);controls.redraw();
                    last=e.getPoint();
                }
            }
            public void mouseReleased(MouseEvent e){last=null;}
            public void mouseWheelMoved(MouseWheelEvent e){
                view.zoom(-e.getPreciseWheelRotation()*.08);
                controls.redraw();
            }
        };
        // A heavyweight GLCanvas can own input focus outside Swing's key dispatch.
        // Keep the shortcuts on Studio even after orbiting or zooming.
        setFocusable(true);
        viewport.setFocusable(false);
        viewport.addMouseListener(listener);viewport.addMouseMotionListener(listener);viewport.addMouseWheelListener(listener);
    }

    private final class Legend extends JComponent {
        protected void paintComponent(Graphics gg) {
            if(s==null||s.empty||(!view.contactMap&&view.field==0))return;
            Graphics2D g=(Graphics2D)gg.create();aa(g);g.setFont(font(12,false));g.setColor(PAPER);
            FontMetrics fm=g.getFontMetrics();
            boolean heat=view.field==1;
            if(view.field==3&&!view.contactMap){
                String[] names=s.oven!=null?new String[]{"Unset","Set","Dry crust"}:new String[s.regions.size()];
                if(s.oven==null)for(int i=0;i<names.length;i++)names[i]=LabReading.at(s.regions,i).get("name").getAsString();
                Color[] keys=s.oven!=null?new Color[]{SKY,new Color(0xffeabf),EMBER}:
                    new Color[]{new Color(0x26bdb0),new Color(0xfaa12e),new Color(0xcf475c)};
                int x=getWidth()/2;
                for(String name:names)x-=(fm.stringWidth(name)+31)/2;
                for(int i=0;i<names.length;i++){
                    g.setColor(keys[i]);g.fillOval(x,7,9,9);
                    g.setColor(PAPER);g.drawString(names[i],x+15,16);
                    x+=fm.stringWidth(names[i])+31;
                }
            }else{
                String a=view.contactMap?"Gap  0%":"0",b=view.contactMap?"100% support":heat?"220 °C":"100% water";
                int x=(getWidth()-178+fm.stringWidth(a)-fm.stringWidth(b))/2;
                g.drawString(a,x-fm.stringWidth(a)-9,16);
                g.drawString(b,x+187,16);
                int[] keys=view.contactMap?new int[]{0x0c617e,0xff8731}:heat?new int[]{0x192b73,0x08bfbd,0xfcca33,0xc91714}:
                    new int[]{0x30150c,0xf2c275,0x1cb3c9,0x05307d};
                Color[] colors=new Color[keys.length];float[] stops=new float[keys.length];
                for(int i=0;i<keys.length;i++){colors[i]=new Color(keys[i]);stops[i]=i/(float)(keys.length-1);}
                g.setPaint(new LinearGradientPaint(x,0,x+178,0,stops,colors));g.fillRoundRect(x,8,178,7,7,7);
            }
            g.dispose();
        }
    }
}
