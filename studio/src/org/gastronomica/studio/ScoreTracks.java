package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;

import org.gastronomica.studio.Score.Cue;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;

/**
 * Arrangement editor surface. Everything here is a view of immutable cues and
 * read-only samples. Dragging previews the destination. Only release sends a
 * command to the editor. The horizontal coordinate is always physical time.
 */
final class ScoreTracks extends JPanel {
    interface Listener {
        void seek(double second);
        void select(int id);
        void move(int id,int second);
        void range(int start,int end,boolean looping);
        void action(String name,int id,int second);
    }
    private static final Color LILAC=c(0xc6b3ff), BLUE=c(0x88caff), GOLD=c(0xeaca81), ROSE=c(0xf0a397);
    private static final Color HEAD=c(0x161d20), ODD=c(0x141b1e), RULE=c(0x283338), CURSOR=c(0xffe5b3);
    private static final int RULER=30, ROW=31, GRAPH=55, MARGIN=16;
    private static final int[] STEPS={1,2,5,10,15,30,60,120,300,600,900,1800,3600,7200,14400,21600,43200,86400};
    private static final String[] FILTERS={"Overview","Inputs","Shots & notes","Predictions","All tracks"};
    private static final int[] SNAPS={1,2,5,10,15,30,60};
    private static final Font SMALL=font(11,false), TEXT=font(12,false), HEAVY=font(12,true), CAP=font(11,true);
    private static final int NO_ID=-1;
    private static String describe(Cue k){
        return k.op().equals("view")? k.label()+" show time" : k.label();
    }

    private enum Lane {
        FOOD("Ingredients","add",GOLD), PAN("Pan  ·  °C","heat",WARM),
        OVEN("Oven  ·  °C","oven",WARM), TIN("Tin  ·  °C","tinHeat",WARM),
        SPATULA("Spatula","stroke",BLUE), STIR("Stirring","stir",BLUE),
        TRANSFER("Transfers","move",GOLD), MODEL("Preparation",null,GOLD),
        CAMERA("Camera","camera",LILAC), VIEW("Scientific view","view",c(0xb7d68c)), TIME("Time map","time",LILAC),
        MARK("Markers","mark",ROSE), PROBE("Probe","probe",COOL);
        final String title,command;
        final Color color;
        Lane(String title,String command,Color color){this.title=title;this.command=command;this.color=color;}
        boolean heat(){return this==PAN || this==OVEN || this==TIN;}
        static Lane of(Cue c) {
            return switch(c.op()) {
                case "heat" -> c.args().getFirst().equals("Oven") ? OVEN:PAN;
                case "tinHeat" -> TIN;
                case "add","pour","tin" -> FOOD;
                case "move","sheetMove","split","sheetExport","remove" -> TRANSFER;
                case "stroke" -> SPATULA;
                case "stir" -> STIR;
                case "camera" -> CAMERA;
                case "time" -> TIME;
                case "view" -> VIEW;
                case "probe" -> PROBE;
                case "mark" -> MARK;
                default -> MODEL;
            };
        }
    }
    private record Line(int top,Lane lane,List<Cue> keys,Plot plot) {
        int height(){return plot==null?ROW:GRAPH;}
        int bottom(){return top+height();}
    }
    private record Span(double lo,double hi) {
        double y(double v){return 1-(v-lo)/(hi-lo);}
    }

    // A and B share one ordinate even when a run is shorter than the project.
    // Missing values are breaks. A graph never connects across a missing tick.
    private static final class Plot {
        final String name,unit;
        final double[] a,b;
        final Span span;
        Plot(ScoreRun.Trace current,ScoreRun.Trace other,int duration) {
            name=current.name();unit=current.unit();
            a=current.values(); b=other==null?new double[0]:other.values();
            double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;
            for(var data:new double[][]{a,b})for(int i=0;i<data.length&&i<=duration;i++){
                if(Double.isFinite(data[i])){lo=min(lo,data[i]);hi=max(hi,data[i]);}
            }
            if(lo==hi){double r=max(1e-15,abs(hi)*.02);if(hi==0)r=1;hi+=r;lo-=r;}
            span=lo<=hi?new Span(lo,hi):null;
        }
        static double at(double[] data,int tick){return tick>=0&&tick<data.length?data[tick]:Double.NaN;}
        String report(int tick){
            double v=at(a,tick),u=at(b,tick);
            return name+"   "+(b.length==0?number(v):"A "+number(v)+"   B "+number(u)+"   Δ "+number(v-u))+" "+unit;
        }
    }
    private static String number(double v) {
        if(!Double.isFinite(v))return "—";
        if(v==0)return "0";
        if(abs(v)<.001||abs(v)>=1e6)return fmt("%.3e",v);
        return fmt("%.4f",v).replaceFirst("\\.?0+$","");
    }
    private static String gauge(double v) {
        if(v==0)return "0";
        return abs(v)<.01||abs(v)>=1e4?fmt("%.1e",v):fmt("%.2f",v).replaceFirst("\\.?0+$","");
    }

    private final Listener listener;
    private final ArrayList<Line> rows=new ArrayList<>();
    private final ArrayList<Plot> plots=new ArrayList<>();
    private final Set<String> hidden=new HashSet<>();
    private final Surface canvas=new Surface();
    private final JScrollBar horizontal=scroller(JScrollBar.HORIZONTAL),vertical=scroller(JScrollBar.VERTICAL);
    private final Btn filter,charts,step,loop,fitButton;
    private final JLabel status=label("",12,SUB,false);
    private int duration,selected=NO_ID,category,snap=1,total,from,until;
    private boolean looping,adjusting;
    private Score score;
    private ScoreRun current,reference;
    private double at,scale=1;
    private int hoverX=-1,hoverY=-1,hoverId=NO_ID;
    private int pressX,dest=-1,anchor=-1,handleAt=-1;
    private boolean dragging,scrubbing;
    private Cue held;
    private final static String HELP="Drag an event to move  ·  Shift-drag to loop  ·  ⌥ scroll to zoom";

    ScoreTracks(Listener listener){
        super(new BorderLayout(0,0));
        this.listener=listener;
        setBackground(PANEL);
        setMinimumSize(new Dimension(530,162));
        setPreferredSize(new Dimension(1050,357));
        var controls=panel(new BorderLayout(8,0),PANEL,3,6);
        var left=panel(new FlowLayout(FlowLayout.LEFT,4,0),PANEL,0,0);
        filter=button(FILTERS[0]+"  ▾","Choose visible tracks",126,this::filters);
        charts=button("Plots  ▾","Choose read-only predictions",76,this::choosePlots);
        step=button("Snap 1 s  ▾","Time grid for moving events and defining loop boundaries",101,this::snaps);
        loop=button("Loop","Toggle loop. Shift-drag across the ruler or a lane to set its limits.",65,this::toggleLoop);
        for(var b:List.of(filter,charts,step,loop))left.add(b);
        controls.add(left,BorderLayout.WEST);
        var right=panel(new FlowLayout(FlowLayout.RIGHT,3,0),PANEL,0,0);
        fitButton=button("Fit","Fit experiment to width  ·  0",49,()->zoom(1,canvas.x(at)));
        right.add(button("−","Zoom out around playhead",31,()->zoom(scale/1.6,canvas.x(at))));
        right.add(fitButton);
        right.add(button("+","Zoom in around playhead",31,()->zoom(scale*1.6,canvas.x(at))));
        controls.add(right,BorderLayout.EAST);
        status.setMinimumSize(new Dimension(0,24));controls.add(status);
        add(controls,BorderLayout.NORTH);
        var viewport=panel(new BorderLayout(),BG,0,0);
        viewport.add(canvas);viewport.add(horizontal,BorderLayout.SOUTH);viewport.add(vertical,BorderLayout.EAST);
        add(viewport);
        horizontal.addAdjustmentListener(e->{if(!adjusting)canvas.repaint();});
        vertical.addAdjustmentListener(e->{if(!adjusting)canvas.repaint();});
        canvas.addComponentListener(new ComponentAdapter(){
            public void componentResized(ComponentEvent e){layoutBars();}
        });
        range(0,0,false);
        charts.setEnabled(false);
        status.setText(HELP);
    }

    private static JScrollBar scroller(int orientation) {
        var bar=new JScrollBar(orientation);
        bar.setUI(new BasicScrollBarUI(){
            protected void configureScrollBarColors(){trackColor=BG;thumbColor=GRID;}
            private JButton none(){var b=new JButton();b.setPreferredSize(new Dimension());return b;}
            protected JButton createDecreaseButton(int i){return none();}
            protected JButton createIncreaseButton(int i){return none();}
        });
        bar.setPreferredSize(new Dimension(11,11));
        return bar;
    }
    private static Btn button(String caption,String help,int width,Runnable command) {
        Btn b=new Btn(caption,help);
        b.setPreferredSize(new Dimension(width,27));
        b.addActionListener(e->command.run());return b;
    }
    private static JPopupMenu popup(){
        var p=new JPopupMenu();p.setBackground(PANEL);
        p.setBorder(BorderFactory.createLineBorder(GRID));return p;
    }
    private static JMenuItem option(JPopupMenu p,String label,Runnable fn){
        var m=new JMenuItem(label);
        m.setBackground(PANEL);m.setForeground(INK);m.setFont(font(13,false));
        m.setBorder(BorderFactory.createEmptyBorder(5,10,5,15));
        m.addActionListener(e->fn.run());p.add(m);return m;
    }
    private void filters(){
        var menu=popup();
        for(int i=0;i<FILTERS.length;i++){
            int index=i;
            option(menu,(category==i?"✓  ":"    ")+FILTERS[i],()->{
                category=index;filter.setText(FILTERS[index]+"  ▾");vertical.setValue(0);rebuild();
            });
        }
        menu.show(filter,0,filter.getHeight());
    }
    private void choosePlots(){
        var p=popup();
        for(var plot:plots)option(p,(hidden.contains(plot.name)?"    ":"✓  ")+plot.name+"   ·   "+plot.unit,()->{
            if(!hidden.remove(plot.name))hidden.add(plot.name);
            if(category==1||category==2){category=3;filter.setText(FILTERS[3]+"  ▾");}
            rebuild();
        });
        p.addSeparator();option(p,"Show every prediction",()->{
            hidden.clear();category=3;filter.setText(FILTERS[3]+"  ▾");vertical.setValue(0);rebuild();
        });
        p.show(charts,0,charts.getHeight());
    }
    private void snaps(){
        var p=popup();
        for(int n:SNAPS)option(p,(snap==n?"✓  ":"    ")+n+" s",()->{
            snap=n;step.setText("Snap "+n+" s  ▾");canvas.repaint();
        });
        p.show(step,0,step.getHeight());
    }
    private void toggleLoop(){
        if(duration>0)listener.range(from,until>from?until:duration,!looping);
    }
    void range(int start,int end,boolean enabled){
        from=clamp(start,0,max(0,duration-1));until=clamp(end,from,duration);
        if(until==from){from=0;until=duration;}
        looping=enabled&&until>from;loop.setEnabled(duration>0);
        loop.fill=looping?WARM:LIFT;loop.setForeground(looping?BG:INK);
        loop.setToolTipText("Loop "+from+"–"+until+" s (end excluded). Shift-drag to change the range.");
        loop.repaint();canvas.repaint();
    }

    void update(Score project,ScoreRun a,ScoreRun b,int selection){
        boolean content=project!=score||a!=current||b!=reference;
        boolean changed=selection!=selected;
        selected=selection;
        if(content){
            int oldDuration=duration;
            score=project;current=a;reference=b;duration=score.duration();
            if(duration!=oldDuration)range(from,until==oldDuration?duration:until,looping);
            at=min(duration,at);
            plots.clear();
            if(a!=null) for(var data:a.traces()){
                var copy=b==null?null:b.traces().stream().filter(x->x.name().equals(data.name())&&x.unit().equals(data.unit())).findFirst().orElse(null);
                plots.add(new Plot(data,copy,duration));
            }
            // Tin signals are appended in the solver to preserve common channel indices.
            // Promote them in the overview so tin projects show the two layer temperatures.
            plots.sort(java.util.Comparator.comparingInt(p->p.name.startsWith("Tin ")?0:1));
            charts.setEnabled(!plots.isEmpty());rebuild();
        }
        if(changed&&selected!=NO_ID&&held==null){
            var k=score.get(selected);
            if(k!=null){
                for(var row:rows)if(row.keys.contains(k)){
                    int y=vertical.getValue(),height=canvas.getHeight()-RULER;
                    if(height>0&&row.top<y)vertical.setValue(row.top);
                    else if(height>0&&row.bottom()>y+height)vertical.setValue(row.bottom()-height);
                    break;
                }
                reveal(k.second());
            }
        }
        message();canvas.repaint();
    }
    private void plotRows(int start,int count){
        for(int i=start;i<min(count,plots.size());i++){
            var plot=plots.get(i);
            if(!hidden.contains(plot.name)){rows.add(new Line(total,null,List.of(),plot));total+=GRAPH;}
        }
    }
    private void rebuild(){
        if(score==null)return;
        rows.clear();total=0;
        // The overview puts the first two calculated lanes next to the
        // frequently edited tracks, so a laptop can show both at once.
        var order=category==0?List.of(Lane.FOOD,Lane.PAN,Lane.OVEN,Lane.TIN,Lane.SPATULA,
                Lane.STIR,Lane.TRANSFER,Lane.CAMERA,Lane.VIEW,Lane.TIME,Lane.MARK,Lane.MODEL,Lane.PROBE):List.of(Lane.values());
        for(Lane lane:order){
            if(category==0&&lane==Lane.TIME)plotRows(0,2);
            var keys=score.cues().stream().filter(c->Lane.of(c)==lane).toList();
            boolean show=switch(category){
                case 0 -> !keys.isEmpty() || lane==Lane.FOOD || lane==Lane.PAN || lane==Lane.CAMERA;
                case 1 -> lane.ordinal()<Lane.CAMERA.ordinal();
                case 2 -> lane==Lane.CAMERA||lane==Lane.TIME||lane==Lane.MARK||lane==Lane.VIEW;
                case 3 -> lane==Lane.PROBE;
                default -> true;
            };
            if(!show)continue;
            rows.add(new Line(total,lane,keys,null));total+=ROW;
        }
        if(category!=1&&category!=2)plotRows(category==0?2:0,plots.size());
        layoutBars();message();canvas.repaint();
    }
    void position(double second){
        at=clamp(second,0.,(double)duration);
        if(!scrubbing&&held==null&&anchor<0&&!horizontal.getValueIsAdjusting())reveal(at);
        canvas.repaint();
    }
    private void reveal(double second) {
        if(canvas.getWidth()<100)return;
        int x=canvas.x(second);
        if(x<canvas.head()||x>canvas.getWidth()-5)
            horizontal.setValue((int)round(second*canvas.ppu()-canvas.extent()*.2));
    }
    private void layoutBars(){
        adjusting=true;
        try{
            int width=canvas.extent(),height=max(1,canvas.getHeight()-RULER);
            int length=max(width,(int)round(duration*canvas.ppu()));
            horizontal.setValues(horizontal.getValue(),width,0,length);
            horizontal.setUnitIncrement(20);horizontal.setBlockIncrement(max(1,width*4/5));
            vertical.setValues(vertical.getValue(),height,0,max(height,total));
            vertical.setUnitIncrement(ROW);vertical.setBlockIncrement(max(1,height-ROW));
            fitButton.fill=scale==1?GRID:LIFT;fitButton.repaint();
        }finally{adjusting=false;}
    }
    private void zoom(double requested,int centre){
        int pivot=clamp(centre,canvas.head()+MARGIN,canvas.head()+MARGIN+canvas.extent());
        double second=canvas.second(pivot);
        scale=clamp(requested,1.,max(1.,duration*160./canvas.extent()));
        layoutBars();
        horizontal.setValue((int)round(second*canvas.ppu()+canvas.head()+MARGIN-pivot));
        canvas.repaint();
    }
    private void message(){
        String msg=HELP;
        var r=canvas.line(hoverY);
        if(anchor>=0)msg=fmt("Loop  %d–%d s   ·   %d s",min(anchor,handleAt),max(anchor,handleAt),abs(anchor-handleAt));
        else if(dragging&&held!=null)msg=fmt("%s    %d → %d s",held.label(),held.second(),dest);
        else if(r!=null&&hoverX>=canvas.head()){
            int t=canvas.tick(hoverX);
            var c=score==null?null:score.get(hoverId);
            if(r.plot!=null)msg=t+" s     "+r.plot.report(t);
            else if(c!=null)msg=c.second()+" s    "+describe(c)+(c.op().equals("probe")?"    ·    Fixed":"    ·    Drag to move");
            else msg=t+" s     Shift-drag to loop    ·    Right-click for actions";
        }
        status.setText(msg);status.setToolTipText(msg);
    }

    private final class Surface extends JPanel {
        Surface(){
            setOpaque(true);setFocusable(true);
            getAccessibleContext().setAccessibleName("Arrangement tracks in simulated seconds");
            setToolTipText(HELP);
            var mouse=new MouseAdapter(){
                public void mousePressed(MouseEvent e){press(e);}
                public void mouseDragged(MouseEvent e){drag(e);}
                public void mouseReleased(MouseEvent e){release(e);}
                public void mouseMoved(MouseEvent e){hover(e);}
                public void mouseExited(MouseEvent e){if(held==null&&anchor<0)clearHover();}
                public void mouseWheelMoved(MouseWheelEvent e){
                    if(e.isAltDown()||e.isMetaDown()||e.isControlDown())
                        zoom(scale*pow(1.21,-e.getPreciseWheelRotation()),e.getX());
                    else{
                        var bar=e.isShiftDown()?horizontal:vertical;
                        bar.setValue(bar.getValue()+(int)round(25*e.getPreciseWheelRotation()));
                    }
                    hover(e);
                }
            };
            addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
            key("ESCAPE",this::cancel);
            key("MINUS",()->zoom(scale/1.6,x(at)));key("EQUALS",()->zoom(scale*1.6,x(at)));
            key("shift EQUALS",()->zoom(scale*1.6,x(at)));key("0",()->zoom(1,x(at)));
            key("shift LEFT",()->nudge(-snap));key("shift RIGHT",()->nudge(snap));
        }
        private void key(String key,Runnable action){
            getInputMap().put(KeyStroke.getKeyStroke(key),key);
            getActionMap().put(key,new AbstractAction(){public void actionPerformed(ActionEvent e){action.run();}});
        }
        private void nudge(int delta){
            if(score==null)return;
            Cue k=score.get(selected);
            if(k!=null&&!k.op().equals("probe"))listener.move(k.id(),clamp(k.second()+delta,0,duration));
        }
        int head(){return getWidth()<800?166:199;}
        int extent(){return max(1,getWidth()-head()-2*MARGIN);}
        double ppu(){return extent()*scale/max(1,duration);}
        int x(double second){return head()+MARGIN+(int)round(second*ppu())-horizontal.getValue();}
        double second(int x){return clamp((x-x(0))/ppu(),0.,(double)duration);}
        int tick(int x){return (int)round(second(x));}
        int snapped(double t){return clamp((int)round(t/snap)*snap,0,duration);}
        private Line line(int y){
            if(y<RULER)return null;
            int pos=y-RULER+vertical.getValue();
            for(var r:rows)if(pos>=r.top&&pos<r.bottom())return r;
            return null;
        }
        private int y(Line r){return RULER+r.top-vertical.getValue();}
        private int degree(Cue c){
            try{return clamp(Integer.parseInt(c.args().getLast()),0,350);}
            catch(NumberFormatException e){return 0;}
        }
        private int heatY(Line r,int temp){return y(r)+ROW-6-(int)round(temp*(ROW-12.)/350.);}
        private int pinY(Line r,Cue c){return r.lane.heat()?heatY(r,degree(c)):y(r)+ROW/2;}
        private List<Cue> near(Line r,int px){
            if(r==null||r.plot!=null||px<head())return List.of();
            int best=Integer.MAX_VALUE,when=-1;
            for(var k:r.keys){
                int delta=abs(px-x(k.second()));
                if(delta<best){best=delta;when=k.second();}
            }
            if(best>7){
                when=-1;
                for(int i=0;i<r.keys.size();i++){
                    Cue k=r.keys.get(i);
                    int left=x(k.second());
                    if(px>=left&&px<left+labelRoom(r,i)+8)when=k.second();
                }
            }
            if(when<0)return List.of();
            var found=new ArrayList<Cue>();
            for(var k:r.keys)if(k.second()==when)found.add(k);
            return found;
        }
        private Cue pick(List<Cue> ks,boolean cycle){
            if(ks.isEmpty())return null;
            for(int i=0;i<ks.size();i++)if(ks.get(i).id()==selected)
                return ks.get((cycle?i+1:i)%ks.size());
            return ks.getFirst();
        }
        private void hover(MouseEvent e){
            hoverX=e.getX();hoverY=e.getY();
            var r=line(hoverY);
            var k=pick(near(r,hoverX),false);hoverId=k==null?NO_ID:k.id();
            setCursor(Cursor.getPredefinedCursor(hoverX<head()?
                    r!=null&&r.plot==null&&(!r.keys.isEmpty()||hoverX>head()-33&&r.lane.command!=null)?Cursor.HAND_CURSOR:Cursor.DEFAULT_CURSOR
                    :k!=null?Cursor.HAND_CURSOR:Cursor.CROSSHAIR_CURSOR));
            message();repaint();
        }
        private void clearHover(){hoverId=NO_ID;hoverX=hoverY=-1;message();repaint();}
        @Override public String getToolTipText(MouseEvent e){
            var r=line(e.getY());
            if(r==null)return "Click or drag to seek. Shift-drag sets a loop. Option-scroll (Mac) or Alt-scroll zooms. Shift-scroll moves horizontally.";
            int tick=tick(e.getX());
            if(r.plot!=null){
                if(e.getX()<head())tick=(int)at;
                return tick+" s   ·   "+r.plot.report(tick)+"    /    Computed samples. A is current. B is pinned. Δ = A − B.";
            }
            if(e.getX()<head())return e.getX()>head()-33&&r.lane.command!=null?
                    (r.lane==Lane.PROBE?"Configure probe":"Add "+r.lane.title+" at the playhead"):
                    r.keys.isEmpty()?"No event in this lane":"Select the nearest event in this lane";
            var keys=near(r,e.getX());
            if(keys.isEmpty())return HELP;
            var c=pick(keys,false);
            return fmt("%d s    #%d    %s%s%s",c.second(),c.id(),describe(c),c.enabled()?"":"    (disabled)",
                    keys.size()<2?"":"    ·    "+keys.size()+" coincident events. Click to cycle, right-click to choose.");
        }
        private void addHere(Lane lane,int tick){
            if(lane==Lane.PROBE){
                var p=score.cues().stream().filter(c->c.op().equals("probe")).findFirst();
                if(p.isPresent()){listener.select(p.get().id());return;}
                tick=0;
            }
            if(lane.command!=null)listener.action(lane.command,NO_ID,tick);
        }
        private void contextual(MouseEvent e,Line row){
            int t=e.getX()<head()?(int)at:snapped(second(e.getX()));
            var keys=near(row,e.getX());
            var menu=popup();
            if(!keys.isEmpty()){
                var k=pick(keys,false);
                for(var key:keys)option(menu,"Select  #"+key.id()+"    "+describe(key),()->listener.select(key.id()));
                menu.addSeparator();
                if(!k.op().equals("probe"))
                    option(menu,"Duplicate  #"+k.id(),()->listener.action("Duplicate",k.id(),k.second()));
                option(menu,(k.enabled()?"Disable":"Enable")+"  #"+k.id(),()->listener.action("Toggle",k.id(),k.second()));
                option(menu,"Delete  #"+k.id(),()->listener.action("Delete",k.id(),k.second()));
                menu.addSeparator();
            }
            option(menu,"Go to "+t+" s",()->listener.seek(t));
            if(row!=null&&row.plot==null&&row.lane.command!=null&&row.lane!=Lane.MARK)
                option(menu,row.lane==Lane.PROBE?"Configure probe":"Add "+row.lane.title+" at "+t+" s",()->addHere(row.lane,t));
            if(row!=null&&row.lane==Lane.FOOD)option(menu,"Add cream at "+t+" s",()->listener.action("pour",NO_ID,t));
            option(menu,"Add marker at "+t+" s",()->listener.action("mark",NO_ID,t));
            if(t<duration)option(menu,"Loop from "+t+" s",()->listener.range(t,until>t?until:duration,true));
            if(t>0)option(menu,"Loop to "+t+" s",()->listener.range(from<t?from:0,t,true));
            menu.show(this,e.getX(),e.getY());
        }
        private void press(MouseEvent e){
            if(score==null)return;
            requestFocusInWindow();
            var row=line(e.getY());
            if(e.isPopupTrigger()||SwingUtilities.isRightMouseButton(e)||e.isControlDown()){
                contextual(e,row);return;
            }
            if(!SwingUtilities.isLeftMouseButton(e))return;
            pressX=e.getX();
            if(pressX<head()){
                if(row!=null&&row.plot==null){
                    if(pressX>head()-33&&row.lane.command!=null)addHere(row.lane,(int)at);
                    else row.keys.stream().min(java.util.Comparator.comparingDouble(c->abs(c.second()-at)))
                            .ifPresent(c->listener.select(c.id()));
                }
                return;
            }
            if(e.isShiftDown()&&duration>0){
                anchor=handleAt=snapped(second(pressX));repaint();return;
            }
            var keys=near(row,pressX);
            if(!keys.isEmpty()){
                held=pick(keys,false);dest=held.second();return;
            }
            if(e.getClickCount()==2&&row!=null&&row.plot==null&&row.lane.command!=null){
                addHere(row.lane,snapped(second(pressX)));return;
            }
            scrubbing=true;dest=tick(pressX);listener.seek(dest);
        }
        private void drag(MouseEvent e){
            int px=e.getX();
            if(held!=null&&!held.op().equals("probe")&&abs(px-pressX)>=3)dragging=true;
            if(dragging||anchor>=0||scrubbing){
                hoverX=px;hoverY=e.getY();
                if(anchor>=0)handleAt=snapped(second(px));
                else if(dragging)dest=snapped(held.second()+(px-pressX)/ppu());
                else if(scrubbing&&dest!=tick(px)){dest=tick(px);listener.seek(dest);}
                message();repaint();
            }
        }
        private void cancel(){
            dragging=scrubbing=false;held=null;anchor=handleAt=dest=-1;
            clearHover();
        }
        private void release(MouseEvent e){
            // A desktop may coalesce the last drag events. Commit the actual
            // release coordinate, even if no intermediate motion arrived.
            if(held!=null||anchor>=0)drag(e);
            if(held!=null){
                Cue k=held;int end=dest;boolean moved=dragging;
                if(!moved){
                    var list=near(line(e.getY()),pressX);
                    if(list.contains(k))k=pick(list,true);
                }
                cancel();
                if(moved&&k.second()!=end)listener.move(k.id(),end);
                else listener.select(k.id());
            }else if(anchor>=0){
                int a=min(anchor,handleAt),b=max(anchor,handleAt);
                cancel();
                if(a<b)listener.range(a,b,true);
            }else if(scrubbing){
                int end=tick(e.getX()),last=dest;cancel();
                if(end!=last)listener.seek(end);
            }
        }

        private void text(Graphics2D g,String msg,int left,int top,int width,Color color,Font face){
            if(width<10)return;
            g.setFont(face);g.setColor(color);g.drawString(fit(g,msg,width),left,top);
        }
        private void guide(Graphics2D g,int px,int top,int end,Color color){
            g.setColor(color);g.drawLine(px,top,px,end);
        }
        private String rulerTime(int t){
            return duration<120?t+"s":duration>=3600?clock(t):clock(t).substring(3);
        }
        private void base(Graphics2D g){
            int h=getHeight(),w=getWidth();
            g.setColor(BG);g.fillRect(0,0,w,h);
            g.setColor(PANEL);g.fillRect(0,0,head(),h);
            var under=(Graphics2D)g.create();under.clipRect(0,RULER,w,h-RULER);
            int i=0;
            for(var r:rows){
                int y=y(r);i++;
                if(y+r.height()<=RULER||y>=h)continue;
                boolean focus=r.keys.stream().anyMatch(k->k.id()==selected);
                under.setColor(focus?LIFT:(i&1)==1?HEAD:PANEL);
                under.fillRect(0,y,head(),r.height());
                under.setColor(focus?c(0x222927):(i&1)==1?ODD:BG);
                under.fillRect(head(),y,w,r.height());
                under.setColor(RULE);under.drawLine(0,y+r.height()-1,w,y+r.height()-1);
                if(r.plot==null){
                    Color accent=r.lane.color;
                    under.setColor(accent);under.fillRoundRect(7,y+6,3,ROW-12,3,3);
                    text(under,r.lane.title,18,y+20,head()-57,focus?WARM:INK,HEAVY);
                    if(r.lane.command!=null){
                        int cx=head()-18,cy=y+15;
                        under.setColor(line(hoverY)==r&&hoverX>head()-33&&hoverX<head()?accent:GRID);
                        under.fillRoundRect(cx-9,cy-9,18,18,6,6);
                        under.setColor(line(hoverY)==r&&hoverX>head()-33&&hoverX<head()?BG:INK);
                        under.drawLine(cx-4,cy,cx+4,cy);under.drawLine(cx,cy-4,cx,cy+4);
                    }
                }else{
                    Plot p=r.plot;
                    text(under,p.name,10,y+18,head()-63,INK,HEAVY);
                    int t=hoverX>=head()&&line(hoverY)==r?tick(hoverX):(int)at;
                    text(under,number(Plot.at(p.a,t))+" "+p.unit,10,y+39,head()-65,COOL,TEXT);
                    if(p.span!=null){
                        for(int edge=0;edge<2;edge++){
                            String n=gauge(edge==0?p.span.hi:p.span.lo);
                            under.setFont(SMALL);under.setColor(SUB);
                            under.drawString(n,head()-7-under.getFontMetrics().stringWidth(n),y+(edge==0?14:r.height()-7));
                        }
                    }
                }
            }
            under.dispose();
            g.setColor(HEAD);g.fillRect(0,0,w,RULER);
            if(reference!=null&&current!=null){
                g.setColor(COOL);g.fillRect(10,9,15,2);
                text(g,"A edit",31,14,48,COOL,CAP);
                g.setColor(LILAC);g.fillRect(80,9,6,2);g.fillRect(89,9,6,2);
                text(g,"B pinned",101,14,64,LILAC,CAP);
                text(g,"SIMULATED TIME",10,27,head()-20,SUB,SMALL);
            }else text(g,"SIMULATED TIME",11,20,head()-20,SUB,CAP);
            g.setColor(GRID);g.drawLine(0,RULER-1,w,RULER-1);g.drawLine(head()-1,0,head()-1,h);
        }
        private void grid(Graphics2D g){
            int step=1;
            for(int s:STEPS){step=s;if(s*ppu()>= (duration>=3600?76:52))break;}
            int minor=step%5==0?step/5:step%3==0?step/3:step%2==0?step/2:step;
            int start=max(0,(int)second(head())/step*step),end=min(duration,(int)ceil(second(getWidth())));
            g.setFont(SMALL);
            for(int i=start;i<=end;i+=minor){
                int left=x(i);boolean major=i%step==0;
                guide(g,left,RULER-(major?9:5),RULER-1,major?SUB:GRID);
                if(major){
                    guide(g,left,RULER,getHeight(),RULE);
                    String label=rulerTime(i);
                    int len=g.getFontMetrics().stringWidth(label);
                    g.setColor(SUB);g.drawString(label,clamp(left-len/2,head()+2,max(head()+2,getWidth()-len-2)),16);
                }
            }
            if(anchor>=0||looping){
                int a=x(anchor>=0?min(anchor,handleAt):from),b=x(anchor>=0?max(anchor,handleAt):until);
                g.setColor(new Color(255,178,105,15));g.fillRect(a,0,max(1,b-a),getHeight());
                g.setColor(WARM);g.fillRect(a,RULER-4,max(1,b-a),3);
                g.fillRect(a,RULER-9,3,8);g.fillRect(b-2,RULER-9,3,8);
            }
        }
        private int labelRoom(Line r,int i){
            Cue c=r.keys.get(i);
            int right=i+1==r.keys.size()?getWidth():x(r.keys.get(i+1).second());
            int limit=r.lane==Lane.CAMERA||r.lane==Lane.MARK?207:169;
            return min(limit,right-x(c.second())-17);
        }
        private void heat(Graphics2D g,Line r){
            Cue last=null;
            g.setStroke(new BasicStroke(1.45f));g.setColor(c(0x996949));
            for(var k:r.keys)if(k.enabled()){
                int y=pinY(r,k),x=x(k.second());
                if(last!=null){
                    int y0=pinY(r,last);
                    int n=k.second()-last.second();
                    if(last.linear()&&n>0){
                        int left=x(last.second()),lo=degree(last),hi=degree(k);
                        // Match half-up integer degrees on the kitchen clock.
                        // One step per threshold crossing, at most 350.
                        for(int step=1;step<=abs(hi-lo);step++){
                            long numer=(2L*step-1)*n;
                            int span=2*abs(hi-lo);
                            int offset=(int)(hi>lo?(numer+span-1)/span:numer/span+1);
                            int px=x(last.second()+offset),ny=heatY(r,lo+Integer.signum(hi-lo)*step);
                            g.drawLine(left,y0,px,y0);g.drawLine(px,y0,px,ny);
                            left=px;y0=ny;
                        }
                        g.drawLine(left,y0,x,y);
                    }else{
                        g.drawLine(x(last.second()),y0,x,y0);g.drawLine(x,y0,x,y);
                    }
                }
                last=k;
            }
            if(last!=null)g.drawLine(x(last.second()),pinY(r,last),x(duration),pinY(r,last));
        }
        private void cue(Graphics2D g,Line r,int i,int count,int last){
            var k=r.keys.get(i);int x=x(k.second()),y=pinY(r,k);
            boolean focus=selected==k.id(),hover=k.id()==hoverId;
            Color ink=k.enabled()?r.lane.color:SUB;
            int radius=focus?6:4;
            if(focus||hover){
                g.setColor(focus?INK:SUB);g.drawOval(x-radius-3,y-radius-3,radius*2+6,radius*2+6);
            }
            g.setColor(ink);
            if(r.lane.heat()||r.lane==Lane.CAMERA||r.lane==Lane.VIEW){
                int[] xs={x-radius-1,x,x+radius+1,x},ys={y,y-radius-1,y,y+radius+1};
                if(k.enabled())g.fillPolygon(xs,ys,4);else g.drawPolygon(xs,ys,4);
            }else{
                if(k.enabled())g.fillOval(x-radius,y-radius,radius*2,radius*2);
                else g.drawOval(x-radius,y-radius,radius*2,radius*2);
            }
            int space=labelRoom(r,last);
            if(space<29)return;
            String caption=switch(r.lane){
                case PAN,OVEN,TIN -> k.args().getLast()+" °C"+(k.linear()?"  ↗":"");
                case CAMERA -> k.label()+"  ·  "+k.args().get(1);
                case VIEW -> k.label();
                case TIME -> k.args().getFirst()+"×"+(k.args().get(1).matches("0(\\.0+)?")?"":"   ·   "+k.args().get(1)+" s hold");
                default -> k.label();
            };
            if(!k.enabled())caption="Off  ·  "+caption;
            if(count>1)caption=count+" keys   ·   "+caption;
            int top=y(r)+5,tx=x+9;
            g.setFont(CAP);
            if(g.getFontMetrics().stringWidth(caption)+14>space&&count==1&&k.enabled()){
                if(r.lane==Lane.CAMERA||r.lane==Lane.VIEW)caption=k.label();
                if(r.lane==Lane.TIME)caption=k.args().getFirst()+"×";
            }
            int width=min(space,g.getFontMetrics().stringWidth(caption)+14);
            g.setColor(focus?ink:BG);g.fillRoundRect(tx,top,width,ROW-10,8,8);
            if(!focus){
                g.setColor(new Color(ink.getRed(),ink.getGreen(),ink.getBlue(),hover?65:31));
                g.fillRoundRect(tx,top,width,ROW-10,8,8);
            }
            text(g,caption,tx+6,top+14,width-10,focus?BG:ink,CAP);
        }
        private void track(Graphics2D g,Line r){
            if(r.lane.heat())heat(g,r);
            if(r.lane==Lane.SPATULA){
                g.setColor(c(0x548cb1));
                for(var key:r.keys)if(key.enabled())g.fillRect(x(key.second()),y(r)+ROW-4,max(1,x(key.second()+1)-x(key.second())),2);
            }
            if(r.lane==Lane.CAMERA||r.lane==Lane.VIEW||r.lane==Lane.TIME){
                Cue last=null;
                for(var k:r.keys)if(k.enabled()){
                    if(last!=null){
                        int m=y(r)+ROW/2;
                        g.setColor(c(0x82759a));g.drawLine(x(last.second()),m,x(k.second()),m);
                    }
                    last=k;
                }
            }
            if(r.keys.isEmpty()){
                text(g,r.lane.command==null?"No projections recorded":"Double-click to add",head()+17,y(r)+20,260,c(0x839292),SMALL);
            }
            for(int i=0;i<r.keys.size();){
                int j=i;Cue key=r.keys.get(i);int shown=i;
                while(j<r.keys.size()&&r.keys.get(j).second()==key.second()){
                    if(r.keys.get(j).id()==selected)shown=j;
                    j++;
                }
                // Group coincident events without changing their time or order.
                int left=x(key.second());
                if(left>head()-214&&left<getWidth()+8)cue(g,r,shown,j-i,j-1);
                i=j;
            }
        }
        private void samples(Graphics2D g,Line r,double[] values,boolean other){
            var p=r.plot;
            int start=max(0,(int)floor(second(head()))-1);
            int end=min(values.length-1,min(duration,(int)ceil(second(getWidth()))+1));
            int top=y(r)+7,height=r.height()-15;
            g.setColor(other?LILAC:COOL);
            g.setStroke(other?new BasicStroke(1.8f,0,0,10,new float[]{4,3},0):new BasicStroke(1.6f));
            // Keep peaks visible when many consecutive samples share a pixel.
            var path=new Path2D.Double();
            int prev=-2,py=0;
            for(int i=start;i<=end;){
                if(!Double.isFinite(values[i])){i++;continue;}
                int px=x(i),yy=top+(int)round(height*p.span.y(values[i]));
                if(prev==i-1){
                    path.lineTo(px,py);path.lineTo(px,yy);
                }else{
                    path.moveTo(px,yy);
                    g.fillRect(px-1,yy-1,3,3);
                }
                int lo=yy,hi=yy;py=yy;
                while(i<end&&x(i+1)==px&&Double.isFinite(values[i+1])){
                    py=top+(int)round(height*p.span.y(values[++i]));
                    lo=min(lo,py);hi=max(hi,py);
                }
                if(hi>lo){path.lineTo(px,lo);path.lineTo(px,hi);path.lineTo(px,py);}
                prev=i++;
            }
            g.draw(path);
        }
        private void plot(Graphics2D g,Line r){
            var p=r.plot;
            if(p.span==null){text(g,"No samples for this station or model",head()+18,y(r)+30,300,SUB,TEXT);return;}
            if(p.span.lo<0&&p.span.hi>0){
                int baseline=y(r)+7+(int)round((GRAPH-15)*p.span.y(0));
                g.setColor(GRID);g.drawLine(head(),baseline,getWidth(),baseline);
            }
            samples(g,r,p.a,false);
            if(p.b.length>0)samples(g,r,p.b,true);
        }
        private void cursor(Graphics2D g){
            int px=x(at);g.setStroke(new BasicStroke(1.45f));
            guide(g,px,21,getHeight(),CURSOR);g.fillPolygon(new int[]{px-5,px+5,px},new int[]{19,19,26},3);
            if(hoverX>=head()&&hoverX<=getWidth()){
                boolean editable=dragging&&held!=null;
                int t=editable?dest:tick(hoverX),left=x(t);
                guide(g,left,RULER,getHeight(),editable?WARM:new Color(164,183,188,100));
                if(editable){
                    var msg=" "+held.label()+"   ·   "+t+" s ";
                    g.setFont(HEAVY);
                    int len=min(getWidth()-head(),g.getFontMetrics().stringWidth(msg)+10);
                    int sx=clamp(left+10,head(),max(head(),getWidth()-len)),sy=clamp(hoverY-26,1,max(1,getHeight()-22));
                    g.setColor(WARM);g.fillRoundRect(sx,sy,len,22,8,8);
                    text(g,msg,sx+4,sy+15,len-8,BG,HEAVY);
                }
            }
        }
        @Override protected void paintComponent(Graphics gr){
            var g=quality(gr);base(g);
            if(score!=null){
                g.clipRect(head(),0,max(0,getWidth()-head()),getHeight());
                grid(g);
                for(var r:rows){
                    int y=y(r);
                    if(y>=getHeight()||y+r.height()<=RULER)continue;
                    var lane=(Graphics2D)g.create();
                    lane.clipRect(head(),max(y,RULER),getWidth(),y+r.height()-max(y,RULER));
                    if(r.plot==null)track(lane,r);else plot(lane,r);lane.dispose();
                }
                if(category==3&&plots.isEmpty())
                    text(g,"Waiting for a valid calculation",head()+15,RULER+ROW+25,330,SUB,TEXT);
                cursor(g);
            }
            g.dispose();
        }
    }
}
