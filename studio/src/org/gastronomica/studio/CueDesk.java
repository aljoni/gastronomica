package org.gastronomica.studio;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import org.gastronomica.studio.Score.Cue;
import org.gastronomica.studio.DcwFile.Project;
import static org.gastronomica.studio.Look.*;

/** The inspector edits a draft. Only an explicit Apply, Add or timeline gesture changes the score. */
final class CueDesk extends JPanel {
    private static final List<String> OPS=List.of("add","pour","heat","oven","tinHeat","flow","stroke","stir","move","split","remove","tin","spread","layer","sheetMove","sheetExport","probe","camera","time","view","mark");
    private static final List<String> NAMES=List.of("Ingredient","Double cream","Pan temperature","Oven temperature","Tin exposure","Flow pan","Spatula sweep","Stirring","Bulk transfer","Divide","Remove bulk","Fill tin","Spread sheet","Layer on oil","Move sheet","Remove spatial","Instrument","Camera pose","Show speed / hold","Scientific view","Marker");
    private final Arrangement host;
    final JComboBox<String> type=choice(NAMES);
    final JPanel cards=panel(new CardLayout(),PANEL,0,0),edit=panel(new BorderLayout(0,6),PANEL,0,0);
    final JPanel form=panel(new GridBagLayout(),PANEL,0,0);
    final JScrollPane scroll=new JScrollPane(form);
    final Btn update,properties,numbers,compare,remove,dupe,toggle;
    final JTextArea report=new JTextArea();
    final JLabel heading=label("",12,WARM,true);
    final ArrayList<JComponent> inputs=new ArrayList<>();
    JTextField when;
    JComboBox<String> curve;
    Cue key;
    boolean fresh;
    int line;
    CueDesk(Arrangement h){
        super(new BorderLayout(0,8));host=h;setBackground(PANEL);setBorder(BorderFactory.createEmptyBorder(9,10,8,10));
        var head=panel(new GridLayout(1,2,6,0),PANEL,0,0);
        properties=h.button("Event","Edit selected event",()->tab(false));
        numbers=h.button("Measurements","Calculated values and A minus B",()->tab(true));
        head.add(properties);head.add(numbers);add(head,BorderLayout.NORTH);
        var ehead=panel(new BorderLayout(4,5),PANEL,0,0);
        var choose=panel(new BorderLayout(4,0),PANEL,0,0);
        choose.add(type);choose.add(h.button("+ New","Prepare an event at the playhead",()->create(OPS.get(type.getSelectedIndex()),(int)h.t)),BorderLayout.EAST);
        ehead.add(choose);ehead.add(heading,BorderLayout.SOUTH);
        edit.add(ehead,BorderLayout.NORTH);
        scroll.setBorder(null);scroll.getViewport().setBackground(PANEL);scroll.getVerticalScrollBar().setUnitIncrement(20);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        edit.add(scroll);
        var bottom=panel(new BorderLayout(4,4),PANEL,0,0);
        update=h.button("Apply","Commit edited values and recalculate",this::apply).primary();
        dupe=h.button("Copy","Duplicate at the next free second",()->h.action("Duplicate",h.selected,(int)h.t));
        toggle=h.button("Disable","Keep the key but exclude it from the run",()->h.action("Toggle",h.selected,(int)h.t));
        remove=h.button("Delete","Remove the selected event",()->h.action("Delete",h.selected,(int)h.t));
        var buttons=panel(new GridLayout(1,4,4,0),PANEL,0,0);
        for(var b:List.of(update,dupe,toggle,remove)){b.setBorder(BorderFactory.createEmptyBorder(6,3,6,3));buttons.add(b);}
        bottom.add(buttons);edit.add(bottom,BorderLayout.SOUTH);
        cards.add(edit,"edit");report.setEditable(false);report.setBackground(PANEL);report.setForeground(INK);
        report.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));report.setBorder(BorderFactory.createEmptyBorder(5,2,5,2));
        var data=new JScrollPane(report);data.setBorder(null);cards.add(data,"data");add(cards);
        var compareBar=panel(new GridLayout(1,3,4,0),PANEL,0,0);
        compare=h.button("Pin A as B","Keep this experiment as the comparison",()->h.commit(new Project(h.project.a(),h.project.a()),h.selected,h.t));
        compareBar.add(compare);
        compareBar.add(h.button("Swap","Exchange the editable and pinned arrangements",()->{
            if(h.project.b()==null)throw new IllegalStateException("Pin A first.");
            h.commit(new Project(h.project.b(),h.project.a()),h.selected,h.t);
        }));
        compareBar.add(h.button("Changes","Inspect changed physical inputs",()->{h.pause();h.note("Physical differences   /   A and B",h.project.differences());}));
        add(compareBar,BorderLayout.SOUTH);
        tab(false);
    }
    void tab(boolean measurements){
        ((CardLayout)cards.getLayout()).show(cards,measurements?"data":"edit");
        for(var b:List.of(properties,numbers)){boolean active=(b==numbers)==measurements;b.fill=active?COOL:LIFT;b.setForeground(active?BG:INK);b.repaint();}
        if(measurements)read();
    }
    private String num(double n){return !Double.isFinite(n)?"—":Math.abs(n)<.001&&n!=0?fmt("%.1e",n):fmt("%.3f",n);}
    void read(){
        if(!report.isShowing())return;
        if(host.a==null){report.setText(host.conflict?"No valid calculation.":"Computing…");return;}
        int sec=(int)host.t;
        var p=host.a.probe();
        int n=host.a.traces().size();
        var buf=new StringBuilder(fmt("MODEL    /    %s   ·   %d s%n",(n>9?"Tin + ":"")+Session.SLOTS.get(p.station()),sec));
        buf.append(fmt("Probe (%.1f, %.1f) mm   /   Δt %d s%n",p.x(),p.z(),p.interval()));
        boolean both=host.b!=null;
        if(both)buf.append("A current     B pinned     Δ = A − B\n");
        for(int k=0;k<n;k++){
            int i=(k+9)%n; // Show the optional tin measurements above empty station channels.
            var q=host.a.traces().get(i);double a=q.at(sec);
            buf.append("\n").append(q.name()).append("  /  ").append(q.unit()).append("\n");
            buf.append("A ").append(num(a));
            if(both){double b=i<host.b.traces().size()?host.b.traces().get(i).at(sec):Double.NaN;buf.append("   B ").append(num(b)).append("   Δ ").append(num(a-b));}
            buf.append("\n");
        }
        buf.append("\n— Unavailable or unsampled\nEnergy and residuals span the kitchen.\nThe local probe reads a Flow cell.");
        String text=buf.toString();if(!text.equals(report.getText())){int pos=report.getCaretPosition();report.setText(text);report.setCaretPosition(Math.min(text.length(),pos));}
    }
    void reset(){
        compare.setText(host.project.b()==null?"Pin A as B":"Replace B");compare.setEnabled(!host.restoring);
        Cue c=host.project.a().get(host.selected);form(c,false);
        if(c==null)tab(!host.project.a().cues().isEmpty());
    }
    void create(String op,int t){
        host.pause();
        var s=host.project.a();var p=s.probe();
        if(op.equals("probe")&&!s.lane("probe").isEmpty()){host.select(s.lane("probe").getFirst().id());return;}
        List<String> defaults=switch(op){
            case "add"->List.of("Pan","egg","100","20");case "pour"->List.of("20","6","-28","0");
            case "heat","oven"->List.of(op.equals("oven")?"Oven":"Pan","145");
            case "tinHeat"->List.of("180");case "tin"->List.of("10","15","15","20");
            case "flow"->List.of("33");case "layer","spread","remove","sheetExport"->List.of("Pan");
            case "stroke"->List.of("-78","6","78","-6");case "stir"->List.of("Bowl","true");
            case "move"->List.of("Bowl","Pan");case "sheetMove"->List.of("Pan","Board");case "split"->List.of("Bowl","Pan","0.5");
            case "probe"->List.of("Pan","-28","0","1");case "time"->List.of("1","2");
            case "camera"->ShowClock.args(host.monitor.pose(),"View "+t,"Smooth");
            case "view"->List.of("Temperature",""+Math.max(0,host.show-host.clock.show(t)),"0.3","0","1","2","Flow","-",""+p.x(),""+p.z(),"true");
            case "mark"->List.of("Observation");
            default->throw new IllegalArgumentException("Unknown event "+op);
        };
        form(new Cue(s.nextId(),op.equals("probe")?0:t,op.equals("oven")?"heat":op,defaults,true,false),true);
    }
    private static String[] fields(String op){
        return switch(op){
            case "add"->new String[]{"Destination","Material","Mass · g","Initial · °C"};
            case "heat"->new String[]{"Boundary","Set point · °C"};
            case "tinHeat"->new String[]{"Exposure · °C"};
            case "tin"->new String[]{"Flour · g","Water · g","Egg · g","Initial · °C"};
            case "move","sheetMove"->new String[]{"Source","Destination"};
            case "split"->new String[]{"Source","Destination","Fraction · 0–1"};
            case "stir"->new String[]{"Station","Stir active"};
            case "pour"->new String[]{"Cream · g","Initial · °C","Centre x · mm","Centre z · mm"};
            case "stroke"->new String[]{"Start x · mm","Start z · mm","End x · mm","End z · mm"};
            case "probe"->new String[]{"Station","Probe x · mm","Probe z · mm","Sample every · s"};
            case "mark"->new String[]{"Annotation"};
            case "time"->new String[]{"Following rate ×","Hold first · s"};
            case "camera"->new String[]{"Shot name","To next pose","Look at x · mm","Look at y · mm","Look at z · mm","Yaw · °","Pitch · °","Distance · mm","Vertical FOV · °","Labels","Flow probe","Blade path"};
            case "view"->new String[]{"Field","Show offset · s","Fade in · s","Slice from · 0–1","Slice to · 0–1","Travel · s","Geometry","Annotation","Probe x · mm","Probe z · mm","Show probe"};
            case "flow"->new String[]{"Cells per side"};
            default->new String[]{"Station"};
        };
    }
    private JComponent control(String name,String value){
        List<String> options=switch(name){
            case "Source","Destination","Station"->Session.SLOTS;
            case "Boundary"->List.of("Pan","Oven");
            case "Material"->Session.INGREDIENTS;
            case "Cells per side"->List.of("21","33","49");
            case "Labels","Blade path","Flow probe","Stir active","Show probe"->List.of("true","false");
            case "To next pose"->List.of("Cut","Linear","Smooth","Dolly");
            case "Field"->ShowClock.MODES;
            case "Geometry"->ShowClock.SOURCES;
            default->null;
        };
        JComponent component;
        if(options==null)component=input(value,name);
        else {var c=choice(options);c.setSelectedItem(value);component=c;}
        component.getAccessibleContext().setAccessibleName(name);component.setToolTipText(name+"   ·   "+value);
        component.setPreferredSize(new Dimension(120,27));component.setMinimumSize(new Dimension(80,27));
        return component;
    }
    private void row(String name,JComponent field){
        var c=new GridBagConstraints();c.gridy=line++;c.gridx=0;c.fill=GridBagConstraints.HORIZONTAL;c.anchor=GridBagConstraints.NORTHWEST;
        c.insets=new Insets(2,1,2,4);form.add(label(name,12,SUB,true),c);c.gridx=1;c.weightx=1;form.add(field,c);
    }
    private void wide(JComponent f){
        var c=new GridBagConstraints();c.gridy=line++;c.gridx=0;c.gridwidth=2;c.weightx=1;c.fill=GridBagConstraints.HORIZONTAL;c.insets=new Insets(3,1,2,1);form.add(f,c);
    }
    void form(Cue c,boolean fresh){
        this.fresh=fresh;key=c;line=0;form.removeAll();inputs.clear();curve=null;
        boolean editing=c!=null&&!fresh;
        toggle.setEnabled(editing);dupe.setEnabled(editing&&!c.op().equals("probe"));remove.setEnabled(editing);
        toggle.setText(c!=null&&!c.enabled()?"Enable":"Disable");
        update.setText(fresh?"Add":"Apply");update.setEnabled(c!=null);
        if(c==null){heading.setText("Choose + New or select a key");form.revalidate();form.repaint();return;}
        String op=c.op();var args=c.args();type.setSelectedIndex(OPS.indexOf(op.equals("heat")&&args.getFirst().equals("Oven")?"oven":op));
        heading.setText((fresh?"NEW   /   ":"#"+c.id()+"   /   ")+type.getSelectedItem()+(c.enabled()?"":"   ·   off"));
        when=input(""+c.second(),"Simulated second");when.setEnabled(!op.equals("probe"));row("Simulated second",when);
        var names=fields(op);
        for(int i=0;i<names.length;i++){
            var widget=control(names[i],args.get(i));inputs.add(widget);
            if(op.equals("spread")||op.equals("layer"))widget.setEnabled(false);
            row(names[i],widget);
        }
        if(op.equals("heat")||op.equals("tinHeat")){
            curve=choice(List.of("Hold","Linear"));curve.setSelectedIndex(c.linear()?1:0);row("To next key",curve);
        }
        if(op.equals("camera")){
            wide(pair(host.button("Preview pose","Preview draft values",()->host.monitor.set(ShowClock.shot(draft()))),
                host.button("Dolly pair…","Create a matched dolly zoom to a new key",this::dolly)));
        }
        if(op.equals("view"))wide(label("Offset, fade and travel use presentation seconds.",11,COOL,false));
        if(op.equals("stroke"))wide(label("0.9 s sweep   ·   0.1 s clear   ·   pan plane",11,COOL,false));
        if(editing&&c.physical()){
            var peers=host.project.a().cues().stream().filter(q->q.physical()&&q.second()==c.second()).toList();
            int index=peers.indexOf(c);
            if(peers.size()>1){
                var up=host.button("Order earlier","Exchange same-time order",()->exchange(peers.get(index-1)));
                var down=host.button("Order later","Exchange same-time order",()->exchange(peers.get(index+1)));
                up.setEnabled(index>0);down.setEnabled(index<peers.size()-1);wide(pair(up,down));
            }
        }
        var tail=new GridBagConstraints();tail.gridy=line;tail.weighty=1;form.add(Box.createVerticalGlue(),tail);
        form.revalidate();form.repaint();tab(false);
        SwingUtilities.invokeLater(()->scroll.getVerticalScrollBar().setValue(0));
    }
    private void exchange(Cue other){
        host.edit(host.project.a().put(key.withId(other.id())).put(other.withId(key.id())),other.id(),other.second());
    }
    private void dolly(){
        var c=draft();var start=ShowClock.shot(c);
        var end=input(""+(c.second()+5),"End second");var distance=input(""+Math.round(start.distance()*1.45),"Distance");
        if(JOptionPane.showConfirmDialog(host.frame,new Object[]{"End second",end,"End distance in mm",distance,"The lens will preserve magnification at the target."},
                "Create a dolly zoom",JOptionPane.OK_CANCEL_OPTION)==0)host.dolly(c,Integer.parseInt(end.getText().trim()),Double.parseDouble(distance.getText().trim()));
    }
    Cue draft(){
        List<String> values=inputs.stream().map(f->f instanceof JTextField v?v.getText().trim():((JComboBox<?>)f).getSelectedItem().toString()).toList();
        return new Cue(key.id(),Integer.parseInt(when.getText().trim()),key.op(),values,key.enabled(),curve!=null&&curve.getSelectedIndex()==1);
    }
    void apply(){
        var c=draft();host.edit(host.project.a().put(c),c.id(),c.second());
    }
}
