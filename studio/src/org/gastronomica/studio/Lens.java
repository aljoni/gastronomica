package org.gastronomica.studio;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import org.gastronomica.CellularSlab;
import org.gastronomica.Observation;
import static org.gastronomica.studio.Look.*;

/** A read-only projection of exactly one kitchen revision. No render clock. */
final class Lens {
    final Studio host;
    final Workspace house;
    final Skillet skillet;
    final FlowView flow;
    final JPanel left=deck(),right=deck(),middle=deck();
    final Viewport mesh=new Viewport();
    final Btn grid,local,tin,cut,admit,apply,room;
    final JComboBox<String> bulkFields=choice(List.of("Appearance","Temperature","Moisture","Fat fraction")),
        fields=choice(List.of("Appearance","Temperature","Moisture","Solid support"));
    final JTextField flour=input("10","Flour g"),water=input("15","Water g"),egg=input("15","Egg g"),
        initial=input("20","Start °C"),heat=input("180","Exposure °C");
    final JComboBox<String> fidelity=choice(List.of("12 cells   /   4 Hz","24 cells   /   8 Hz"));
    final JSlider probe=new JSlider(1,SpatialTin.LAYERS,1);
    final JLabel hint=label("",12,SUB,false);
    final JLabel summary=tag(""),wall=label("",15,INK,true),depth=label("",17,INK,true),
        mass=label("",14,SUB,false),elapsed=tag(""),index=label("",17,COOL,true),height=label("",13,SUB,false),
        temp=label("",21,INK,true),pressure=label("",13,INK,false),exposure=tag(""),massErr=tag(""),energyErr=tag("");
    final Gauge moisture=new Gauge("Liquid water",COOL),set=new Gauge("Solid support",WARM),
        starch=new Gauge("Gelatinisation",WARM),protein=new Gauge("Coagulation",WARM);
    int mode;
    boolean section=true;
    private static JPanel deck(){return panel(new CardLayout(),BG,0,0);}
    private static void face(JPanel d,boolean alt){((CardLayout)d.getLayout()).show(d,alt?"detail":"main");}
    Lens(Studio app){
        host=app;flow=new FlowView(app);house=new Workspace(app,this);skillet=new Skillet(app);
        grid=app.btn("Stations","Manage five bulk stations and see all events",()->switchTo(0));
        local=app.btn("3D","View the selected bulk station",()->switchTo(1));
        tin=app.btn("3D   /   Tin","Inspect the depth-resolved station",()->switchTo(2));
        cut=app.btn("Whole","Toggle axial cross-section",()->{section=!section;refresh();});
        admit=app.btn("Fill tin","Create one independent, homogeneous mixture",this::fill).primary();
        apply=app.btn("Apply","Set the air and external forcing",this::expose);
        room=app.btn("Cool at 20 °C","Keep the tin in the kitchen with room exposure",()->{heat.setText("20");expose();});
        probe.setBackground(PANEL);probe.setForeground(COOL);probe.setPaintTicks(true);probe.setMinorTickSpacing(1);
        probe.getAccessibleContext().setAccessibleName("Depth cell counting from base");
        probe.addChangeListener(e->refresh());
        fields.setSelectedIndex(1);
        for(var f:List.of(fields,bulkFields)) f.addActionListener(e->refresh());
        heat.addActionListener(e->apply.doClick());
    }
    private void fill(){
        double f=Studio.number(flour,0,60),w=Studio.number(water,0,60),e=Studio.number(egg,0,60),c=Studio.number(initial,10,30);
        boolean fine=fidelity.getSelectedIndex()==1;
        host.change(()->host.session.addTin(f,w,e,c,fine?24:12,fine?8:4),"Grid recorded. Finer cells can differ substantially. Set an exposure and choose Apply.");
    }
    private void expose(){
        double t=Studio.number(heat,20,200);
        if(t!=Math.rint(t))throw new IllegalArgumentException("Enter a whole number of degrees.");
        host.change(()->host.session.tinHeat((int)t),"Tin exposure set to "+(int)t+" °C. The metal has finite heat capacity.");
    }
    private void refresh(){synchronized(host.gate){host.shown=-1;}host.refresh();}
    void mark(Btn b,boolean chosen){
        b.fill=chosen?WARM:LIFT;b.setForeground(chosen?BG:INK);b.repaint();
    }
    void switchTo(int value){
        skillet.leave();mode=value;
        house.enter(value);
        face(left,house.tin&&!host.replaying());face(right,house.tin);
        ((CardLayout)middle.getLayout()).show(middle,value==3?"room":value==0?"main":"detail");
        mark(grid,value==0);mark(local,value==1);mark(tin,value==2);
        cut.setVisible(value==2);fields.setVisible(value==2);bulkFields.setVisible(value==1);
        refresh();
    }
    JPanel center(JPanel overview){
        var main=panel(new BorderLayout(0,8),BG,0,0);
        var nav=panel(new GridLayout(1,4,6,0),BG,0,0);
        nav.add(house.home);nav.add(grid);nav.add(local);nav.add(tin);main.add(nav,BorderLayout.NORTH);
        middle.add(flow.stage,"flow");
        middle.add(skillet.stage,"pan");middle.add(house.scene,"room");middle.add(overview,"main");var stage=panel(new BorderLayout(0,4),PANEL,8,9);
        var bar=panel(new BorderLayout(4,0),PANEL,0,0);
        var pick=panel(new FlowLayout(FlowLayout.LEFT,3,0),PANEL,0,0);
        for(var f:List.of(fields,bulkFields)){f.setPreferredSize(new Dimension(153,30));pick.add(f);}
        bar.add(pick,BorderLayout.WEST);
        var actions=panel(new FlowLayout(FlowLayout.RIGHT,4,0),PANEL,0,0);
        actions.add(cut);actions.add(host.btn("Top","View along the depth axis",mesh::overhead));
        actions.add(host.btn("Reset","Reset view",mesh::resetCamera));bar.add(actions,BorderLayout.EAST);
        stage.add(bar,BorderLayout.NORTH);stage.add(mesh);
        stage.add(hint,BorderLayout.SOUTH);
        middle.add(stage,"detail");main.add(middle);
        main.add(summary,BorderLayout.SOUTH);
        return main;
    }
    private JTextArea note(String message){
        var area=new JTextArea(message);
        area.setLineWrap(true);area.setWrapStyleWord(true);area.setEditable(false);area.setFocusable(false);
        area.setBackground(PANEL);area.setForeground(SUB);area.setFont(font(12,false));
        return area;
    }
    Column controls(){
        var col=new Column();
        col.put(tag("TIN    /    INPUTS"),16,6);

        col.put(note("30–60 g total. Flour + egg ≥ 10 g. Each input 0 or ≥ 1 g. Grid choice can change results."),57,12);
        col.put(pair(tag("FLOUR   g"),tag("WATER   g")),16,5);col.put(pair(flour,water),33,12);
        col.put(pair(tag("EGG   g"),tag("START   °C")),16,5);col.put(pair(egg,initial),33,12);col.put(tag("TIN GRID    /    EXPERIMENTAL"),15,4);
        fidelity.setToolTipText("Grid sensitivity study only. Finer cells have no established accuracy advantage. Choice is saved on admission.");
        col.put(fidelity,30,5);col.put(admit,32,8);col.rule();
        col.put(exposure,17,7);col.put(line(heat,apply),33,6);col.put(room,32,10);
        col.put(note("Air and surroundings 20–200 °C. The shared clock stops at 900 s of tin time. One fill per kitchen."),55,7);
        col.add(Box.createVerticalGlue());col.rule();
        col.put(tag("KITCHEN BALANCE"),17,4);col.put(massErr,16,2);col.put(energyErr,16,0);
        return col;
    }
    final JTextArea limits=note("");
    Column readings(){
        var col=new Column();
        col.put(tag("TIN    /    64 mm DIAMETER"),16,9);
        col.put(depth,23,4);col.put(mass,20,4);col.put(wall,22,6);col.put(elapsed,16,14);col.rule();
        col.put(index,24,2);col.put(probe,35,2);col.put(height,19,8);
        col.put(temp,28,4);col.put(pressure,20,12);
        for(var g:List.of(moisture,set,starch,protein))col.put(g,28,5);
        col.add(Box.createVerticalGlue());col.rule();
        col.put(tag("MODEL LIMITS"),15,3);
        col.put(limits,68,0);
        return col;
    }
    void update(int slot,Observation o,CellularSlab.Reading r){
        boolean spatial=house.tin,full=r!=null;
        boolean sheet=host.session.panStation()==slot;
        local.setText((sheet?"Tools   /   ":"3D   /   ")+Session.SLOTS.get(slot));
        summary.setText(full?fmt("TIN    /    %d s    ·    %.1f °C metal    ·    %d °C exposure    ·    %.2f mm deep",
            host.session.tinElapsedSeconds(),r.tinC(),host.session.tinTarget(),r.layers().getLast().highM()*1000):
            "TIN    /    Empty    ·    Open 3D Tin to create a separate preparation.");
        summary.setForeground(full?COOL:SUB);
        if(mode==0)return;
        if(mode==1){
            if(sheet&&host.session.flowing()){
                var state=host.session.flow();
                ((CardLayout)middle.getLayout()).show(middle,"flow");
                flow.update(state);
                summary.setText(fmt("%.3f g retained emulsion   ·   %.1f cm² effective contact   /   One horizontal grid. No depth profile.",
                    state.emulsionKg()*1000,state.contactM2()*10000));
                return;
            }
            ((CardLayout)middle.getLayout()).show(middle,sheet?"pan":"detail");
            if(sheet){
                var s=host.session.bed();
                skillet.update(s,slot==3);
                summary.setText(fmt("Sheet   /   %d s    ·    %.1f mm mean travel    ·    %d s spatial budget left",s.seconds(),1000*s.travelM(),host.session.spatialSecondsLeft()));
                return;
            }
        }
        if(mode==3)house.snapshot(slot,r);
        if(mode==2&&full&&r.layers().getLast().highM()*1000>Session.TIN_RIM_MM)
            summary.setText("COLUMN ABOVE RIM    /    No spill model. The column continues above the rim.");
        hint.setText(spatial?"Drag to orbit   /   Scroll to zoom     ·     Depth cells revolved around the axis":
            "Drag to orbit   /   Scroll to zoom     ·     Illustrative shape, uniform bulk state");
        if(mode!=3)mesh.update(spatial?5:slot,o,r,(spatial?fields:bulkFields).getSelectedIndex(),section,probe.getValue()-1);
        if(!spatial)return;
        int count=host.session.tinLayers();
        fidelity.setEnabled(!full);
        if(full&&fidelity.getSelectedIndex()!=(count==24?1:0))fidelity.setSelectedIndex(count==24?1:0);
        if(probe.getMaximum()!=count)probe.setMaximum(count);
        String note=full?count+" cells at "+host.session.tinHz()+" Hz. Uniform across each disc. No lateral flow or fracture. Support is a model index. Pressure is absolute.":"Choose the tin solver before filling. Locked on admission for replay.";
        if(!note.equals(limits.getText()))limits.setText(note);
        cut.setText(section?"Whole":"Section");
        for(var f:List.of(egg,flour,water,initial,admit))f.setEnabled(!full);
        for(var f:List.of(apply,heat,room,probe))f.setEnabled(full);
        exposure.setText("EXPOSURE   /   "+host.session.tinTarget()+" °C");
        massErr.setText(host.massBook.getText());energyErr.setText(host.energyBook.getText());
        boolean above=full&&r.layers().getLast().highM()*1000>Session.TIN_RIM_MM;
        depth.setForeground(above?WARN:INK);
        depth.setText(full?fmt(above?"%.2f mm · above rim":"%.3f mm depth",r.layers().getLast().highM()*1000):"Empty tin");
        if(above)limits.setText("Above rim. No spill or radial flow model. Pressure is absolute. Support is a model index.");
        mass.setText(full?grams(r.balance().storedKg())+"   ·   with pore gas":"Fill to start probing");
        wall.setText(full?"Tin   "+deg(r.tinC()):"—");
        elapsed.setText("TIN AGE   /   "+host.session.tinElapsedSeconds()+" of 900 s");
        int i=probe.getValue();var l=full?r.layers().get(i-1):null;
        index.setText("Cell  "+i+" / "+count+(i==1?"    ·    Base":i==count?"    ·    Top":""));
        height.setText(full?fmt("%.3f – %.3f mm above base",l.lowM()*1000,l.highM()*1000):"—");
        temp.setText(full?deg(l.c()):"— °C");
        pressure.setText(full?fmt("%.2f kPa   ·   pore gas",l.pressurePa()*.001):"— kPa");
        moisture.change(full?l.waterKg()/(l.waterKg()+l.dryKg()):0,full);
        set.change(full?l.support():0,full);starch.change(full?l.gelatinized():0,full&&l.starchKg()>0);
        protein.change(full?l.coagulated():0,full&&l.proteinKg()>0);
    }
}
