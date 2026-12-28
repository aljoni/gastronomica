package org.gastronomica.studio;

import java.awt.*;
import javax.swing.*;
import org.gastronomica.Observation;
import org.gastronomica.CellularSlab;
import static org.gastronomica.studio.Look.*;

/** One shared workspace and the same action panels used by the detailed views. */
final class Workspace {
    final Studio host;
    final Lens lens;
    final JPanel bench=panel(new BorderLayout(12,0),BG,0,0);
    final JPanel drawer=panel(new BorderLayout(0,6),BG,0,0);
    final JPanel context=panel(new CardLayout(),BG,0,0);
    final JPanel scene=panel(new BorderLayout(0,0),PANEL,0,0);
    final JLabel focus=label("",16,INK,true);
    final JLabel cue=label("",12,SUB,false);
    final JComboBox<String> graphics=choice(NativeView.READY?java.util.List.of("Software","Metal · Light","Metal · Standard","Metal · Fine"):java.util.List.of("Software"));
    final JLabel timing=tag("");
    final Btn approach,markers,home,prepare,inspect,detail,top,reset,stir;
    final Btn spread,spatula,mesh,layer;
    final Room room;
    boolean probing,tin;
    private int oldMode=-1;

    Workspace(Studio app,Lens lens){
        host=app;this.lens=lens;
        home=app.btn("Kitchen","Select a station in the shared workspace",()->lens.switchTo(3));
        room=new Room(i->app.tryAction(()->pick(i)));
        room.direct=new DirectPan(this);
        room.setInspect(i->app.tryAction(()->{pick(i);detail();}));
        detail=app.btn("Inspect","Open the selected station in detail",this::detail);
        prepare=app.btn("Prepare","Add material and control heat",()->drawer(false));
        inspect=app.btn("Move & inspect","Inspect, stir or transfer the selected material",()->drawer(true));
        top=app.btn("Top","Look down on the kitchen",room::overhead);
        reset=app.btn("Reset","Centre the kitchen",room::resetCamera);
        var bar=panel(new BorderLayout(6,0),PANEL,6,11);
        var buttons=panel(new FlowLayout(FlowLayout.RIGHT,6,0),PANEL,0,0);
        stir=app.btn("Stir","Start or stop mixing this batch at the selected station",app::mix);
        approach=app.btn("Approach","Toggle a perspective close-up of the selected vessel",room::approach);
        markers=app.btn("Labels","Show or hide the six live readings",()->toggleLabels());
        spread=app.btn("Spread","Switch to 37 × 4 cells without leaving the kitchen. Save first to keep the bulk experiment.",()->{
            app.pause();
            app.change(app.session::projectPan,"Spatial grid recorded. Use Spatula in Kitchen, or Inspect for precise strokes and probes.");
            room.framePan();
        });
        spatula=app.btn("Spatula","Pause and drag on the pan floor. One straight stroke advances all stations 1 s.",room.direct::toggle);
        mesh=app.btn("Mesh","Toggle numerical parcels and the illustrative surface. Display only.",()->{
            room.parcels(!room.parcels());tools();
            app.status(room.parcels()?"Showing individual numerical elements.":"Illustrative surface reconstructed from the spatial readings.",false);
        });
        layer=app.btn("Layer bowl","Project wet Bowl over 5–25 g pure liquid oil. Remove exports both.",()->{
            app.pause();
            app.change(app.session::layer,"Matrix and film exchange heat only. Details lists both. Remove exports both.");
            room.framePan();
        });
        buttons.add(layer);buttons.add(spread);buttons.add(spatula);buttons.add(mesh);
        buttons.add(stir);buttons.add(approach);buttons.add(markers);buttons.add(top);buttons.add(reset);buttons.add(detail);
        bar.add(focus);bar.add(buttons,BorderLayout.EAST);
        scene.add(bar,BorderLayout.NORTH);scene.add(room);
        var foot=panel(new BorderLayout(5,0),PANEL,5,10);
        graphics.setSelectedIndex(room.quality());graphics.setPreferredSize(new Dimension(166,29));
        graphics.setToolTipText("Display only. Software uses the earlier room. Metal presets control pixels, mesh, light, texture and reflection cost.");
        graphics.addActionListener(e->app.tryAction(()->{
            if(graphics.getSelectedIndex()!=room.quality()){
                boolean active=room.direct.active;
                room.quality(graphics.getSelectedIndex());
                if(active)host.status("Spatula put down for the view change. Choose Spatula to resume.",false);
            }
            tools();
        }));
        var quality=panel(new FlowLayout(FlowLayout.LEFT,5,0),PANEL,0,0);
        quality.add(tag("GRAPHICS"));quality.add(graphics);quality.add(timing);
        foot.add(quality,BorderLayout.WEST);foot.add(cue);
        scene.add(foot,BorderLayout.SOUTH);
        var tabs=panel(new GridLayout(1,2,4,0),BG,0,0);tabs.add(prepare);tabs.add(inspect);
        drawer.add(tabs,BorderLayout.NORTH);drawer.add(context);
        drawer.setPreferredSize(new Dimension(294,600));
    }
    void metrics(){
        if(lens.mode!=3)return;
        if(!room.warning().isEmpty()){
            if(graphics.getSelectedIndex()!=room.quality())graphics.setSelectedIndex(room.quality());
            approach.setVisible(false);timing.setText("Software fallback");timing.setToolTipText(room.warning());
        }else{
            String info=room.cost()>0?fmt("%.1f ms draw",room.cost()):"";
            if(!timing.getText().equals(info))timing.setText(info);
            timing.setToolTipText("Last scene render, excluding simulation and desktop compositing. "+NativeView.DEVICE);
        }
    }
    void tools(){
        boolean armed=room.direct.active;
        approach.setVisible(!armed&&room.quality()>0);
        markers.setVisible(!armed);top.setVisible(!armed);
        lens.mark(spatula,armed);lens.mark(mesh,room.parcels());
        if(mesh.isVisible())focus.setToolTipText(focus.getText()+"   /   "+(room.parcels()?(host.session.flowing()?"Finite-volume cells":"Numerical parcels"):"Illustrative reconstruction"));
        cue.setText(armed?"Drag inside ring   ·   +1 s   ·   Esc to exit":"Drag to orbit   ·   Shift-drag to pan   ·   Scroll to zoom");
    }
    void toggleLabels(){room.markers(!room.markers());lens.mark(markers,room.markers());}
    void detail(){lens.switchTo(tin?2:1);}
    void pick(int i){
        if(i<0||i>5||lens.mode!=3)return;
        boolean keep=probing&&(tin?i==5:host.selected==i);
        tin=i==5;
        if(!tin)host.select(i);
        lens.switchTo(3);
        drawer(keep);
        if(host.replaying()){host.status("Inspect the recorded state or select an event to pause before it.",false);return;}
        if(host.alert.getForeground().equals(Look.WARN))return;
        host.status(tin?"Fill the tin once. Use Probe to read the layers or Inspect to see a section.":
            host.session.panStation()==i?"Inspect opens probes. In Pan use Spatula for direct sweeps.":
            host.stations[i].obs==null?"Choose a material, set its mass and click Add.": "Use Move & inspect for transfer or division. The latest selection leaves the clock unchanged.",false);
    }
    void drawer(boolean showTools){
        probing=showTools;
        ((CardLayout)context.getLayout()).show(context,showTools?"read":"prepare");
        lens.mark(prepare,!showTools);lens.mark(inspect,showTools);
    }
    void enter(int mode){
        room.direct.leave();
        if(mode==2)tin=true;
        else if(mode!=3)tin=false;
        if(mode!=oldMode){
            if(mode==3){
                context.add(lens.left,"prepare");context.add(lens.right,"read");
                bench.add(drawer,BorderLayout.EAST);
            }else{
                bench.remove(drawer);
                bench.add(lens.left,BorderLayout.WEST);bench.add(lens.right,BorderLayout.EAST);
                // Removing a selected card can hide it. Restore visibility after both moves.
                lens.left.setVisible(true);lens.right.setVisible(true);
            }
            oldMode=mode;
        }
        if(mode==3){
            prepare.setText(tin?"Fill & heat":"Prepare");
            inspect.setText(tin?"Probe":"Move & inspect");
            inspect.setToolTipText(tin?"Read individual depth cells":"Inspect, stir, divide and move");
            if(host.replaying()){
                prepare.setText("Events");inspect.setText(tin?"Probe":"Readings");
                prepare.setToolTipText("Inspect recorded actions in order");
                inspect.setToolTipText("Current state of the selected station");
            }
            drawer(false);
        }
        lens.mark(home,mode==3);
        bench.revalidate();bench.validate();bench.repaint();
    }
    void snapshot(int selected,CellularSlab.Reading slab){
        var samples=new Observation[5];var targets=new int[6];var stirring=new boolean[5];
        for(int i=0;i<5;i++){
            samples[i]=host.stations[i].obs;
            targets[i]=i<3?20:host.session.target(i);
            stirring[i]=host.session.stirring(i);
        }
        targets[5]=host.session.tinTarget();
        room.film(host.session.film());
        room.sheet(host.session.panStation(),host.session.bed());
        room.flow(host.session.flow());
        room.update(samples,slab,tin?5:selected,targets,stirring);
        stir.setVisible(!tin&&host.session.panStation()!=selected);
        stir.setEnabled(!tin&&host.stir.isEnabled());
        stir.setText(host.stir.getText());
        var o=samples[selected];
        String where=tin?"Tin":Session.SLOTS.get(selected);
        String what=tin?(slab==null?"Empty":fmt("%.2f mm depth   ·   %.1f °C metal",slab.layers().getLast().highM()*1e3,slab.tinC())):
            o==null?"Empty":host.stations[selected].item+"   ·   "+grams(o.massKg())+"   ·   "+deg(o.temperatureC());
        boolean sheet=!tin&&host.session.panStation()==selected;
        mesh.setVisible(sheet);
        spatula.setVisible(sheet&&selected==3);
        spread.setVisible(!tin&&selected==3&&host.session.panStation()<0&&o!=null);
        layer.setVisible(spread.isVisible()&&o.kg(org.gastronomica.Component.FAT)==o.massKg()&&o.massKg()>0);
        if(layer.isVisible())spread.setVisible(false);
        layer.setEnabled(true);
        layer.setToolTipText("Project 40–150 g of wet Bowl over 5–25 g of liquid oil. Remove exports both.");
        spread.setEnabled(host.spread.isEnabled());
        if(host.replaying()){
            for(var button:new Btn[]{stir,spatula,spread,layer})button.setVisible(false);
            if(!tin && host.session.stirring(selected))what+="   ·   Stirring";
        }
        if(host.running||!spatula.isVisible())room.direct.leave();
        if(o!=null&&!tin&&o.massKg()==0)what="Depleted batch";
        focus.setText(where+"    /    "+what);focus.setToolTipText(focus.getText());tools();
        var flow=host.session.flow();
        lens.summary.setText(slab!=null&&slab.layers().getLast().highM()*1000>Session.TIN_RIM_MM?
            "COLUMN ABOVE RIM     /     No spill model. Calculated depth is shown without clipping.":
            flow!=null?fmt("Flow   /   %d × %d   ·   %.2f g emulsion   ·   Matrix set %.1f%%   ·   Depth average. No resolved curds.",flow.n(),flow.n(),flow.emulsionKg()*1000,100*flow.setting()):
            host.session.film()!=null?fmt("Separate film   /   %.2f g   ·   %.1f °C   ·   %+.1f J to matrix   /   Heat exchange only. Remove exports both.",host.session.film().massKg()*1000,host.session.film().temperatureC(),host.session.film().toFoodJ()):
            host.session.panStation()>=0 ? (Continuum.support(host.session.bed())!=null?
                "Equal-area envelope   /   Intact close packing. Mesh shows the 37 × 4 numerical cells.":
                "Local reconstruction   /   Rounded edges may follow the mesh. No resolved curds."):
            IngredientSurface.note(selected,tin?null:o));
        lens.summary.setForeground(SUB);
    }
}
