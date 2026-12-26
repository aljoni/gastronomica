import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.*;
import java.util.ArrayList;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** A single scrollable inspector. Only the numeric bindings change on ordinary ticks. */
final class Sidebar extends LabWidget {
    private final Studio m;
    private final View view;
    private final JPanel list=panel(null);
    private final JScrollPane scroll;
    private final ArrayList<Runnable> updates=new ArrayList<>();
    private LabReading.Setup setup;
    private boolean environment, editing, portionOptions;
    private double portion=15,fridge=4;

    Sidebar(Studio model) {
        m=model;view=m.view;
        setLayout(new BorderLayout());
        setBackground(INK);
        setPreferredSize(new Dimension(348,0));
        list.setLayout(new BoxLayout(list,BoxLayout.Y_AXIS));
        list.setBorder(new EmptyBorder(20,19,12,16));
        JPanel holder=panel(new BorderLayout());
        holder.add(list,BorderLayout.NORTH);
        scroll=new JScrollPane(holder,JScrollPane.VERTICAL_SCROLLBAR_ALWAYS,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(INK);
        JScrollBar bar=scroll.getVerticalScrollBar();
        bar.setPreferredSize(new Dimension(9,20));
        bar.setUnitIncrement(16);
        bar.setUI(new BasicScrollBarUI(){
            protected JButton createDecreaseButton(int direction){return new Button("",()->{}).size(0,0);}
            protected JButton createIncreaseButton(int direction){return createDecreaseButton(direction);}
            protected void paintTrack(Graphics g,JComponent c,Rectangle r) {
                g.setColor(INK);g.fillRect(r.x,r.y,r.width,r.height);
            }
            protected void paintThumb(Graphics g,JComponent c,Rectangle r){
                g.setColor(isDragging?ASH:ACTIVE);g.fillRoundRect(r.x,r.y,r.width-3,r.height,6,6);
            }
        });
        add(scroll);
        JLabel disclaimer=label("Experimental model  ·  No food safety assessment",ASH,11,false);
        disclaimer.setHorizontalAlignment(SwingConstants.CENTER);
        disclaimer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1,0,0,0,LINE),new EmptyBorder(11,2,11,2)));
        add(disclaimer,BorderLayout.SOUTH);
    }
    private double get(JsonObject o,String key) {return LabReading.n(o,key);}
    private JsonObject region() {return m.s.region(view);}
    private JsonArray cells() {return region().getAsJsonArray("cells");}
    private JsonObject cell() {return LabReading.at(cells(),view.cell);}
    private double local(String key){return get(cell(),key);}
    private int stationIndex(){return view.station<0?m.s.strip.getAsJsonArray("stations").size()/2:view.station;}
    private JsonObject station(){return LabReading.at(m.s.strip.getAsJsonArray("stations"),stationIndex());}
    private double strip(String key){return get(m.s.strip,key);}
    private double pool(String key){return get(m.s.pool,key);}
    private double medium(String key){return get(m.s.medium,key);}
    private double whole(String key){return get(m.s.data,key);}
    private String pct(double x){return fmt("%.1f%%",100*x);}

    void rebuild(boolean top) {
        if(setup!=m.setup){editing=false;setup=m.setup;}
        Point pos=scroll.getViewport().getViewPosition();
        updates.clear();list.removeAll();
        if(m.inspecting)inspector();else controls();
        refresh();
        if(m.busy)lock(true);
        list.revalidate();
        list.repaint();
        scroll.getViewport().setViewPosition(top?new Point():pos);
    }
    void refresh() {for(Runnable update:updates)update.run();}

    // Avoid displaying values that have never been sent while a file job owns the session.
    void lock(boolean locked) { lock(list,locked); }
    private static void lock(Container parent, boolean locked) {
        for(Component c:parent.getComponents()) {
            if(c instanceof AbstractButton || c instanceof JSlider || c instanceof JTextField)
                c.setEnabled(!locked);
            else if(c instanceof Container nested)lock(nested,locked);
        }
    }

    private void block(JComponent widget,int height,int below) {
        widget.setAlignmentX(Component.LEFT_ALIGNMENT);
        widget.setPreferredSize(new Dimension(300,height));
        widget.setMinimumSize(new Dimension(120,height));
        widget.setMaximumSize(new Dimension(Integer.MAX_VALUE,height));
        list.add(widget);
        if(below>0)gap(below);
    }
    private void gap(int h){list.add(Box.createVerticalStrut(h));}
    private void divider(){
        gap(7);
        JPanel p=new JPanel();p.setBackground(LINE);block(p,1,14);
    }
    private void heading(String text){block(title(text),17,8);}
    private void hint(String text){
        // Hints are static strings. A text component's caret can scroll a new inspector to its last hint.
        JLabel a=label("<html><div style='width:218pt'>"+text+"</div></html>",ASH,12,false);
        block(a,a.getPreferredSize().height+3,8);
    }
    private JLabel live(Supplier<String> value,Color color,int size) {
        JLabel label=label("",color,size,false);
        updates.add(()->label.setText(value.get()));
        return label;
    }
    private void detail(Supplier<String> a,Supplier<String> b){
        block(split(live(a,ASH,11),live(b,ASH,11)),15,6);
    }
    private void reading(String label,Supplier<String> text) {
        JLabel value=live(text,PAPER,12);
        value.setName(label);
        block(split(label(label,ASH,12,false),value),17,6);
    }
    private void chart(LabChart.Mode mode){
        LabChart chart=new LabChart(m,mode);
        block(chart,94,6);
        updates.add(chart::repaint);
    }
    private void sliderRow(String title,double min,double max,double step,double initial,String unit,boolean live,DoubleConsumer onChange) {
        String pattern=(step<1?"%.1f":"%.0f")+unit.replace("%","%%");
        JLabel value=label(fmt(pattern,initial),EMBER,12,true);
        block(split(label(title,PAPER,12,false),value),18,1);
        JSlider s=slider(title,min,max,step,initial,v->{
            value.setText(fmt(pattern,v));
            onChange.accept(v);
            if(live)m.requestHeat();
        });
        block(s,22,9);
    }
    private void toggleRow(String name,java.util.function.BooleanSupplier current,Runnable command) {
        Button b=new Button(name,command).flat();
        updates.add(()->{
            b.setSelected(current.getAsBoolean());
            b.setText((b.isSelected()?"✓   ":"")+name);
        });
        block(b,28,8);
    }
    private boolean disclosure(String name,boolean current,Runnable toggle) {
        Button b=new Button((current?"−   ":"+   ")+name,()->{toggle.run();rebuild(false);}).flat();
        b.setName(name);b.getAccessibleContext().setAccessibleName(name);
        b.setSelected(current);
        block(b,29,10);
        return current;
    }

    private void controls() {
        boolean oven=m.s.oven!=null;
        String kind=oven?"Oven temperature":m.s.vessel!=null||setup.mechanics.equals("finite")?"Plate target":"Pan temperature";
        JLabel degrees=live(()->fmt("%.0f°C",setup.pan),EMBER,26);
        degrees.setFont(font(26,true));
        block(split(title(kind),degrees),32,6);
        JSlider dial=slider(kind,5,260,1,setup.pan,v->{setup.pan=v; m.requestHeat();refresh();});
        block(dial,22,4);
        int[] values={60,120,180,220,260};
        Button[] steps=new Button[values.length];
        for(int i=0;i<values.length;i++) {
            int t=values[i];
            Button b=new Button(t+"°",()->dial.setValue(t-5));
            updates.add(()->b.setSelected(t==setup.pan));
            steps[i]=b;
        }
        block(row(5,steps),28,18);
        if(oven)ovenControls();else panControls();
        divider();
        if(disclosure(oven?"Oven and cooling":"Environment",environment,()->environment=!environment)){
            sliderRow(oven?"Room":"Ambient",5,50,1,setup.air," °C",true,x->setup.air=x);
            if(oven)sliderRow("Air convection",0,60,1,setup.convection," W/m²K",true,x->setup.convection=x);
            sliderRow(oven?"Tray contact":"Contact coefficient",0,oven?500:1200,oven?5:10,setup.h," W/m²K",true,x->setup.h=x);
            if(oven)sliderRow("Water vapour",0,20000,100,setup.vapour," Pa",true,x->setup.vapour=x);
            hint(oven?"Cooling exposes both faces to room air. The oven keeps running independently.":
                "The contact coefficient controls heat transfer at the pan interface. On the board both faces exchange heat with air.");
        }
        if(!oven&&m.s.vessel==null)sampleOptions();
    }

    private void panControls(){
        if(m.s.vessel!=null)detail(()->fmt("Finite plate  %.1f °C",get(m.s.vessel,"panC")),
            ()->fmt("%.0f W max",get(m.s.vessel,"powerW")));
        if(m.s.empty){
            butter();
            divider();
            heading("Introduce a specimen");
            Button[] choices=new Button[3];
            int i=0;
            for(String food:new String[]{"egg","bacon","steak"}){
                Button b=new Button(Character.toUpperCase(food.charAt(0))+food.substring(1),
                    ()->m.send(new LabReading.Setup(food).insert())).mark(food);
                b.setName("Insert "+food);b.getAccessibleContext().setAccessibleName("Insert "+food);
                choices[i++]=b;
            }
            block(row(5,choices),36,11);
            hint("Insert with preset dimensions. The plate and any butter retain their current state.");
            return;
        }
        Button action=m.s.sample.equals("egg")?new Button("Top view",()->m.camera("overhead")).mark("home"):
            new Button("Turn",m::turn).mark("turn").tip("Turn meat   T");
        Button move=new Button("Move to board",m::move).tip("Move between heat and rest   R");
        updates.add(()->move.setText(m.s.onPan?"Move to board":"Return to pan"));
        block(row(8,action,move),38,14);
        if(m.s.vessel!=null||m.s.sample.equals("steak")&&(m.s.strip==null||m.s.pool!=null))butter();
        if(m.s.strip!=null)stripControls();
        divider();temperatures();
    }

    private void butter(){
        if(m.s.medium!=null){
            block(split(label("Butter in pan",EMBER,13,true),live(()->fmt("%.1f °C",medium("temperatureC")),PAPER,13)),19,7);
            detail(()->fmt("%.2f g in pan",1000*medium("massKg")),()->fmt("%.2f mL spread",1e6*medium("filmVolumeM3")));
            detail(()->fmt("Solid fat  %.2f g",1000*medium("solidFatKg")),()->fmt("Vapour  %.3f g/s",1000*medium("vaporKgPerS")));
        }else{
            Button add=new Button("Add butter",()->m.send("butter "+portion+" "+fridge));
            Button options=new Button("Butter options",()->{portionOptions=!portionOptions;rebuild(false);}).tip("Adjust portion and temperature");
            updates.add(()->options.setText(fmt("%.0f g  ·  %.0f °C   %s",portion,fridge,portionOptions?"−":"+")));
            options.setSelected(portionOptions);
            block(row(6,add,options),32,11);
            if(portionOptions){
                sliderRow("Portion",2,40,1,portion," g",false,x->{portion=x;refresh();});
                sliderRow("Butter temperature",1,25,1,fridge," °C",false,x->{fridge=x;refresh();});
                hint("One portion per run. Only a finite plate responds to heat drawn by the butter.");
            }
        }
    }

    private void stripControls(){
        Button low=new Button("Low angle",()->{
            view.wide=false;view.set(-.05,.42,239,0,4);m.controls.redraw();
        }).size(82,27);
        Button tip=new Button("Tip",()->m.camera("stripTip")).size(48,27);
        JPanel buttons=panel(new FlowLayout(FlowLayout.RIGHT,4,0));
        if(m.s.sample.equals("bacon"))buttons.add(tip);
        buttons.add(low);
        block(split(label(m.s.stationMode(),EMBER,13,true),buttons),29,6);
        detail(()->fmt("Lift  %.2f mm",strip("maxLiftMm")),()->"Support  "+pct(strip("contact")));
        if(m.s.pool!=null){
            if(pool("capacityJPerK")>0&&m.s.vessel==null)reading("Actual plate · "+fmt("%.0f W max",pool("powerW")),()->fmt("%.2f °C",pool("panC")));
            detail(()->fmt("Fat  %.3f g",pool("lipidG")),()->fmt("Water  %.3f g",pool("waterG")));
        }
        toggleRow("Support map",()->view.contactMap,()->{
            view.contactMap=!view.contactMap;m.mode();m.controls.redraw();refresh();
        });
        if(setup.mechanics.equals("oneway"))hint("Full thermal contact imposed. Lift is diagnostic.");
        JLabel limit=label("Rotation limit active",EMBER,11,false);
        limit.setHorizontalAlignment(SwingConstants.CENTER);
        block(limit,15,0);
        updates.add(()->limit.setVisible(m.s.strip.get("limited").getAsBoolean()));
    }

    private void ovenControls(){
        if(m.s.empty){
            hint("Prescribed air, walls and tray. Setpoints apply immediately. Play advances the empty oven clock.");
            divider();heading("Proofed wheat dough");
            sliderRow("Batch",50,1500,10,setup.grams," g",false,x->setup.grams=x);
            sliderRow("Water / flour",45,95,1,setup.hydration,"%",false,x->setup.hydration=x);
            sliderRow("Proof",0,240,5,setup.proof," min",false,x->setup.proof=x);
            sliderRow("Initial height",10,120,1,setup.depth," mm",false,x->setup.depth=x);
            block(new Button("Insert dough",m::insert).accent(),37,10);
            if(disclosure("Preparation",editing,()->editing=!editing)){
                sliderRow("Preparation temperature",5,35,1,setup.initial," °C",false,x->setup.initial=x);
                meshAndSeed();
                hint("Salt 2% and dry yeast 1% of flour mass. Kneaded 8 minutes before proof.");
            }
        }else{
            Button move=new Button("Remove to cool",m::move).tip("Transfer specimen   R");
            updates.add(()->move.setText(m.s.onPan?"Remove to cool":"Return to oven"));
            block(move,38,12);
            temperatures();
            gap(10);
            reading("Volume",()->fmt("%.0f mL  ·  %.2f×",m.s.ml,m.s.ml/m.s.initialMl));
            reading("Core / top water",()->coreTop("moisture"));
            reading("Set · core / top",()->coreTop("setFraction"));
            reading("Top crust index",()->fmt("%.2f",get(LabReading.at(cells(),cells().size()-1),"crust")));
        }
    }
    private String coreTop(String key){
        JsonArray cells=cells();
        double middle=get(region(),"depthMm")/2;
        int closest=0;
        for(int i=1;i<cells.size();i++)if(Math.abs(get(LabReading.at(cells,i),"centerMm")-middle)<
            Math.abs(get(LabReading.at(cells,closest),"centerMm")-middle))closest=i;
        return pct(get(LabReading.at(cells,closest),key))+" / "+pct(get(LabReading.at(cells,cells.size()-1),key));
    }

    private void sampleOptions(){
        divider();
        if(disclosure("New sample",editing,()->editing=!editing)){
            heading("Geometry and thermal contact");
            String[] keys={"fixed","moving","oneway","dry","coupled","finite","rim"};
            String[] descriptions={"Fixed geometry","Moving · shrinkage only","Bend · no feedback",
                "Bend · dry gaps","Coupled · pool","Coupled · finite pan","Moving · two-zone edge heat trial"};
            int n=setup.food.equals("egg")?2:setup.food.equals("bacon")?6:7;
            String[] choices=java.util.Arrays.copyOf(descriptions,n);
            block(picker("Contact model",choices,java.util.Arrays.asList(keys).indexOf(setup.mechanics),i->{
                setup.mechanics=keys[i];rebuild(false);
            }),31,10);
            if(java.util.Set.of("oneway","dry","coupled","finite").contains(setup.mechanics))
                hint("11 stations with through-depth cells per lane. Dry modes export drip. Pool modes collect released liquids.");
            switch(setup.food){
                case "egg" -> sliderRow("Dome height",9,21,.5,setup.depth," mm",false,x->setup.depth=x);
                case "steak" -> sliderRow("Thickness",12,50,.5,setup.depth," mm",false,x->setup.depth=x);
                case "bacon" -> sliderRow("Thickness",2,7,.5,setup.depth," mm",false,x->setup.depth=x);
            }
            sliderRow("Initial temperature",1,60,1,setup.initial," °C",false,x->setup.initial=x);
            meshAndSeed();
            block(new Button("Start fresh sample",m::startSample).accent(),37,9);
        }
        detail(()->cells().size()+" cells / column",()->"Seed "+m.s.data.get("seed").getAsString());
    }

    private void meshAndSeed(){
        sliderRow("Cells per column",8,96,1,setup.cells,"",false,x->setup.cells=(int)x);
        JTextField seed=new JTextField(setup.seed,11);
        seed.setName("Seed");seed.getAccessibleContext().setAccessibleName("Seed");
        seed.setBackground(SOFT);seed.setForeground(PAPER);seed.setCaretColor(EMBER);
        seed.setBorder(new EmptyBorder(6,8,6,8));seed.setHorizontalAlignment(SwingConstants.RIGHT);
        seed.setFont(new Font(Font.MONOSPACED,Font.PLAIN,13));
        seed.getDocument().addDocumentListener(new DocumentListener(){
            public void insertUpdate(DocumentEvent e){changedUpdate(e);}
            public void removeUpdate(DocumentEvent e){changedUpdate(e);}
            public void changedUpdate(DocumentEvent e){
                setup.seed=seed.getText().trim();
                try {Integer.parseUnsignedInt(setup.seed);seed.setForeground(PAPER);}
                catch(NumberFormatException invalid){seed.setForeground(RED);}
            }
        });
        Button shuffle=new Button("Shuffle",()->seed.setText(Integer.toUnsignedString(ThreadLocalRandom.current().nextInt())));
        block(split(label("Seed",PAPER,12,false),split(seed,shuffle)),29,9);
    }
    private Button picker(String name,String[] labels,int selected,java.util.function.IntConsumer action){
        Button b=new Button(name,()->{});
        b.setText(labels[selected]+"   ▾");
        b.addActionListener(e->{
            JPopupMenu menu=new JPopupMenu();
            for(int i=0;i<labels.length;i++){
                int j=i;
                JRadioButtonMenuItem item=new JRadioButtonMenuItem(labels[i],i==selected);
                item.setUI(new javax.swing.plaf.basic.BasicRadioButtonMenuItemUI());
                item.addActionListener(a->action.accept(j));menu.add(item);
            }
            menu.show(b,0,b.getHeight());
        });
        return b;
    }
    private void regions(){
        String title=m.inspecting?"Probe region":"Temperature";
        if(m.s.regions.size()==1)block(split(title(title),label(region().get("name").getAsString(),ASH,12,false)),24,9);
        else{
            String[] labels=new String[m.s.regions.size()];
            for(int i=0;i<labels.length;i++)labels[i]=LabReading.at(m.s.regions,i).get("name").getAsString();
            Button selector=picker("Region",labels,view.region,i->{view.region=i;rebuild(false);m.controls.redraw();});
            block(split(title(title),selector.size(136,26)),26,12);
        }
    }
    private void temperatures(){
        regions();
        if(m.s.strip!=null)detail(()->"Middle station",()->"Physical depth probe");
        String[] labels={"Bottom","Centre","Top"};
        JPanel[] readout=new JPanel[3];
        for(int i=0;i<3;i++){
            int slot=i;
            JPanel part=panel(new BorderLayout());
            part.add(label("●  "+labels[i],PLOT[i],12,false),BorderLayout.NORTH);
            part.add(live(()->fmt("%.1f°",m.s.point.faces()[view.region][slot]),PAPER,21));
            readout[i]=part;
        }
        block(row(6,readout),51,5);
        chart(LabChart.Mode.HISTORY);
        JLabel from=live(()->clock(m.history.getFirst().time()),ASH,11);
        JLabel to=live(()->clock(m.history.getLast().time()),ASH,11);
        JLabel simulated=label("Time",ASH,11,false);
        simulated.setHorizontalAlignment(SwingConstants.CENTER);
        to.setHorizontalAlignment(SwingConstants.RIGHT);
        JPanel axis = row(3,from,simulated,to);
        axis.setBorder(new EmptyBorder(0,40,0,3));
        block(axis,17,8);
    }


    private void inspector(){
        if(m.s.strip!=null){mechanics();divider();}
        if(m.s.medium!=null){bath();divider();}
        if(m.s.empty)return;
        regions();
        Button t=new Button("Temperature",()->{m.water=false;rebuild(false);});
        Button w=new Button("Moisture",()->{m.water=true;rebuild(false);});
        t.setSelected(!m.water);w.setSelected(m.water);
        block(row(3,t,w),27,8);
        chart(LabChart.Mode.DEPTH);
        detail(()->"A · 0 mm",()->fmt("B · %.1f mm",get(region(),"depthMm")));
        int count=cells().size();
        block(slider("Cell",0,count-1,1,view.cell,x->{
            view.cell=(int)x;refresh();m.controls.redraw();
        }),21,3);
        detail(()->"Cell "+(view.cell+1)+" / "+count,()->fmt("%.2f mm from A",local("centerMm")));
        toggleRow("Highlight cell on field maps",()->view.highlight,()->{
            view.highlight=!view.highlight;refresh();m.controls.redraw();
        });
        reading("Face A / B · film estimate",()->fmt("%.1f / %.1f °C",get(region(),"surfaceAC"),get(region(),"surfaceBC")));
        if(m.s.oven!=null){
            reading("Starch gelatinised",()->pct(local("gelatinised")));
            reading("Local set fraction",()->pct(local("setFraction")));
            reading("Cell bubble CO₂",()->fmt("%.3f mg",local("bubbleG")*1000));
            reading("CO₂ vented since loading",()->fmt("%.2f mg",get(m.s.oven,"ventedG")*1000));
            reading("Initial batch / hydration",()->fmt("%.0f g · %s",get(m.s.oven,"grams"),pct(get(m.s.oven,"hydration"))));
            reading("Prior proof",()->fmt("%.1f min",get(m.s.oven,"proofSeconds")/60));
        }
        reading("Midplane",()->fmt("%.1f °C",get(region(),"midC")));
        reading("Cell average",()->fmt("%.1f °C",local("temperatureC")));
        reading("Peak",()->fmt("%.1f °C",local("peakC")));
        reading("Water · wet basis",()->pct(local("moisture")));
        reading("Matrix associated",()->fmt("%.4f g",local("associatedG")));
        reading("Mobile liquid",()->fmt("%.4f g",local("mobileG")));
        reading("Releasable subset",()->fmt("%.4f g",local("excessG")));
        reading("Activity estimate",()->fmt("%.4f",local("activity")));
        reading("Vapour partial pressure",()->fmt("%.2f kPa",local("pressurePa")/1000));
        reading("Vapour mass",()->"Unavailable");
        divider();
        heading("Local transformations");
        reading("Denatured protein",()->pct(local("denatured")));
        reading("Coagulated protein",()->pct(local("coagulated")));
        reading("Gel network · proxy",()->pct(local("gel")));
        reading("Mobility · proxy",()->pct(local("mobility")));
        reading("Stiffness · proxy",()->pct(local("stiffness")));
        reading("Dry matrix · proxy",()->pct(local("crust")));
        reading("Maillard / caramel",()->fmt("%.3f / %.3f mg",local("maillardG")*1000,local("caramelG")*1000));
        reading("Dry protein dose",()->region().get("completeDose").getAsBoolean()?fmt("%.3g",local("decomposition")):"Partial history");
        reading("Browning index",()->fmt("%.4f",local("browning")));
        reading("Degradation index",()->fmt("%.4f",local("degradation")));
        reading("Fat · solid estimate",()->fmt("%.4f g",local("fatG")-local("liquidFatG")));
        reading("Fat · total",()->fmt("%.4f g",local("fatG")));
        reading("Fat · molten estimate",()->fmt("%.4f g",local("liquidFatG")));
        reading("Lipid out · this cell",()->"Unavailable");
        divider();
        heading("Structure and composition");
        reading("Cell mass",()->fmt("%.4f g",local("massG")));
        reading("Protein",()->fmt("%.4f g",local("proteinG")));
        reading("Water",()->fmt("%.4f g",local("waterG")));
        reading("Cell depth",()->fmt("%.3f mm",local("volumeMm3")/get(region(),"faceMm2")));
        reading("Density",()->fmt("%.0f kg/m³",local("densityKgM3")));
        reading("Conductivity",()->fmt("%.3f W/mK",local("conductivityWPerMK")));
        reading("Column · start → now",()->fmt("%.2f → %.2f mm",get(region(),"initialDepthMm"),get(region(),"depthMm")));
        reading("Column vapour out",()->fmt("%.3f mg/s",get(region(),"localVaporGPS")*1000));
        reading("Column drip out",()->fmt("%.3f mg/s",get(region(),"localDripGPS")*1000));
        if(m.s.data.get("rim").getAsBoolean())reading("Interzone heat",()->fmt("%.2f J",get(region(),"linkJ")));
        reading("Column area",()->fmt("%.0f mm²",get(region(),"faceMm2")));
        reading("Transport volume",()->fmt("%.1f mm³",local("volumeMm3")));
        reading("Bulk estimate",()->fmt("%.1f mm³",local("bulkVolumeMm3")));
        reading("Porosity estimate",()->pct(local("porosity")));
        reading("Aeration estimate",()->pct(local("aeration")));
        divider();
        heading("Whole sample");
        reading("Volume · start → now",()->fmt("%.2f → %.2f mL",m.s.initialMl,m.s.ml));
        if(m.s.data.get("rim").getAsBoolean())reading("Edge heat",()->fmt("%.2f J",whole("edgeJ")));
        reading("Initial mass",()->fmt("%.2f g",whole("initialG")));
        reading("Current mass",()->fmt("%.2f g",whole("massG")));
        reading("Evaporation",()->fmt("%.4f g/s",whole("evaporationGPS")));
        reading("Evaporated",()->fmt("%.3f g",whole("evaporatedG")));
        reading("Condensed",()->fmt("%.3f g",whole("condensedG")));
        if(m.s.strip!=null){
            reading("Lipid out",()->fmt("%.3f g",strip("lipidG")));
            reading("Lipid enthalpy out",()->fmt("%.2f J",strip("lipidJ")));
        }
        reading("Water dripped",()->fmt("%.3f g",whole("dripG")));
        reading("Boundary heat",()->fmt("%.3f kJ",whole("heatJ")/1000));
        reading("Vapour enthalpy out",()->fmt("%.3f kJ",whole("vaporJ")/1000));
        reading("Drip enthalpy out",()->fmt("%.2f J",whole("dripJ")));
        reading("Stored sensible",()->fmt("%.3f kJ",whole("storedJ")/1000));
        reading("Energy residual",()->fmt("%.2g J",whole("residualJ")));
        reading("Mass residual",()->fmt("%.2g g",whole("residualG")));
        hint(m.s.oven!=null?
            "A is the tray side, B the crown. Both cool in air after removal. Setting limits gas and water driven depth changes. All fields come from one vertical column.":
            "A and B follow material faces. Film temperatures are reconstructed. Moving geometry assumes partial collapse. Structure and dry protein exposure are dimensionless estimates. Only the two-zone trial includes lateral heat.");
    }

    private void mechanics(){
        stripControls();
        gap(6);
        int count=m.s.strip.getAsJsonArray("stations").size();
        JLabel station=title("");
        updates.add(()->station.setText("MATERIAL STATION  "+(stationIndex()+1)+" / "+count));
        block(station,17,6);
        block(slider("Material station",0,count-1,1,stationIndex(),x->{
            view.station=(int)x;
            refresh();m.controls.redraw();
        }),21,4);
        chart(LabChart.Mode.SUPPORT);
        detail(()->"Support along strip",()->"Averaged per station");
        reading("Arc / span",()->fmt("%.1f / %.1f mm",strip("lengthMm"),strip("spanMm")));
        reading("Mean gap",()->fmt("%.3f mm",get(station(),"gapMm")));
        reading("Axial strain",()->pct(get(station(),"strain")));
        reading("Curvature",()->fmt("%.2f m⁻¹",get(station(),"curvaturePerM")));
        reading("Free curvature",()->fmt("%.2f m⁻¹",get(station(),"naturalPerM")));
        reading("Reaction",()->fmt("%.2f mN",get(station(),"reactionN")*1000));
        reading("Support",()->pct(get(station(),"contact")));
        reading("Film share · last step",()->pct(get(station(),"wet")));
        reading("Dry h · last step",()->fmt("%.1f W/m²K",get(station(),"conductance")));
        reading("Heat in · last step",()->fmt("%.2f kW/m²",get(station(),"fluxWm2")/1000));
        hint("Support is a proximity estimate. Inverting changes equilibrium immediately. Flux records the last advanced interval.");
        if(m.s.pool==null)return;
        divider();heading("Released liquid · separate pool");
        reading("Pool temperature",()->pool("waterG")+pool("lipidG")>0?fmt("%.1f °C",pool("temperatureC")):"Empty");
        reading("Film area",()->fmt("%.2f cm²",pool("areaMm2")/100));
        reading("Water received",()->fmt("%.3f g",pool("dripG")));
        reading("Water evaporated",()->fmt("%.3f g",pool("evaporatedG")));
        reading("Pan → pool",()->fmt("%.1f J",pool("panJ")));
        reading("Pool → food",()->fmt("%.1f J",pool("toFoodJ")));
        reading("Pool residual",()->fmt("%.2g J",pool("residualJ")));
        if(pool("capacityJPerK")>0){
            reading("Heater input",()->fmt("%.2f kJ",pool("suppliedJ")/1000));
            reading("Plate residual",()->fmt("%.2g J",pool("plateResidualJ")));
        }
    }

    private void bath(){
        heading("Pan medium · separate balance");
        reading("Temperature",()->fmt("%.1f °C",medium("temperatureC")));
        reading("Initial portion",()->fmt("%.1f g · %.1f °C",1000*medium("initialKg"),medium("initialTemperatureC")));
        reading("Current mass",()->fmt("%.3f g",1000*medium("massKg")));
        reading("Block / pool",()->fmt("%.2f / %.2f mL",1e6*medium("blockVolumeM3"),1e6*medium("filmVolumeM3")));
        reading("Solid fat",()->fmt("%.3f g",1000*medium("solidFatKg")));
        reading("Molten fat",()->fmt("%.3f g",1000*medium("liquidFatKg")));
        reading("Molten film fat",()->fmt("%.3f g",1000*medium("filmLiquidFatKg")));
        reading("Nonfat milk solids",()->fmt("%.3f g",1000*medium("solidsKg")));
        reading("Protein / lactose",()->fmt("%.4f / %.4f g",1000*medium("proteinKg"),1000*medium("lactoseKg")));
        reading("Maillard equivalent",()->fmt("%.4f mg",1e6*medium("maillardKg")));
        reading("Water remaining",()->fmt("%.3f g",1000*medium("waterKg")));
        reading("Evaporated",()->fmt("%.3f g",1000*medium("evaporatedKg")));
        reading("Drip received",()->fmt("%.3f g",1000*medium("dripKg")));
        reading("Film area",()->fmt("%.2f cm²",1e4*medium("filmAreaM2")));
        reading("Nominal butter coverage",()->pct(medium("coverage")));
        reading("Boiling / flash",()->fmt("%.4f g/s",1000*medium("boilingKgPerS")));
        reading("Foam · proxy",()->pct(medium("foam")));
        reading("Browning / damage",()->fmt("%.3f / %.3f",medium("browning"),medium("degradation")));
        reading("Pan / air heat",()->fmt("%.1f / %.1f J",medium("panJ"),medium("airJ")));
        reading("To specimen · signed",()->fmt("%.2f J",medium("toFoodJ")));
        reading("Water in / vapour out",()->fmt("%.1f / %.1f J",medium("dripJ"),medium("vaporJ")));
        reading("Stored enthalpy",()->fmt("%.1f J",medium("enthalpyJ")));
        reading("Energy residual",()->fmt("%.2g J",medium("residualJ")));
        reading("Mass residual",()->fmt("%.2g g",1000*medium("residualKg")));
    }
}

