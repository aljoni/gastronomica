package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.concurrent.Future;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicSliderUI;
import static org.gastronomica.studio.Look.*;

/** One read-only viewer. All controls and published snapshots live on the EDT.
 * The worker exclusively owns timeline reconstruction, never the editor.
 */
final class ReplayPlayer {
    private final Studio original, view;
    final ReplayTimeline film;
    final Btn play, restart, branch, back, previous, next, before, after;
    final JComboBox<String> rates=choice(List.of("0.25×","0.5×","1×","2×","4×","8×"));
    private final double[] speeds={.25,.5,1,2,4,8};
    final JSlider slider;
    final JList<ReplayTimeline.Event> actions;
    private final JLabel time=label("",16,INK,true), status=label("",12,COOL,true);
    private final JLabel station=label("",13,INK,true),info=label("",12,SUB,false);
    private final Timer pulse=new Timer(16,e->animate());
    private Future<?> work;
    private long generation, last;
    private double cursor;
    private boolean adjusting, closed, initial=true, failed, positioning;
    boolean pending, playing;
    private ReplayTimeline.Event stop;
    private boolean ahead;
    private int active=-1;
    private int second(){return (int)view.session.seconds();}

    ReplayPlayer(Studio original,Studio view,ReplayTimeline film){
        this.original=original;this.view=view;this.film=film;
        play=view.btn("Pause","Play or pause"+Studio.macHint("Return"),this::toggle).primary();
        restart=view.btn("Restart","Play again from the start"+Studio.macHint("R"),this::restart);
        back=view.btn("Return to original","Close the viewer and restore your paused editor",view::close);
        branch=view.btn("Branch here","Open an independent editable kitchen at the displayed whole second",this::branch);
        previous=view.btn("−1 s","Go back one simulated second",()->seek(second()-1));
        next=view.btn("+1 s","Go forward one simulated second",()->seek(second()+1));
        rates.setPreferredSize(new Dimension(91,31));rates.setSelectedIndex(2);
        rates.setToolTipText("Target simulated seconds per second. Numerical settings are unchanged.");
        rates.addActionListener(e->last=System.nanoTime());
        slider=new JSlider(0,film.duration(),0);
        slider.setEnabled(film.duration()>0);slider.setBackground(PANEL);slider.setForeground(WARM);
        slider.getAccessibleContext().setAccessibleName("Simulated second");
        slider.setToolTipText("Drag or click to pause at a whole second, including all actions at that time.");
        slider.setUI(new BasicSliderUI(slider){
            @Override protected TrackListener createTrackListener(JSlider s){
                return new TrackListener(){
                    @Override public void mousePressed(MouseEvent e){
                        if(s.isEnabled()&&SwingUtilities.isLeftMouseButton(e)){
                            s.requestFocusInWindow();s.setValueIsAdjusting(true);s.setValue(valueForXPosition(e.getX()));
                        }
                    }
                    @Override public void mouseDragged(MouseEvent e){
                        if(s.getValueIsAdjusting())s.setValue(valueForXPosition(e.getX()));
                    }
                    @Override public void mouseReleased(MouseEvent e){s.setValueIsAdjusting(false);}
                };
            }
            @Override public void paintTrack(Graphics pen){
                Graphics2D g=quality(pen);
                int y=trackRect.y+trackRect.height/2;
                g.setColor(GRID);g.fillRoundRect(trackRect.x,y-2,trackRect.width,5,5,5);
                g.setColor(COOL);g.fillRoundRect(trackRect.x,y-2,xPositionForValue(slider.getValue())-trackRect.x,5,5,5);
                g.setColor(WARM);
                for(var event:film.events())g.fillRoundRect(xPositionForValue(event.second())-1,y-7,3,15,2,2);
                g.dispose();
            }
            @Override public void paintThumb(Graphics pen){
                Graphics2D g=quality(pen);g.setColor(INK);
                g.fillOval(thumbRect.x+thumbRect.width/2-7,trackRect.y+trackRect.height/2-7,14,14);g.dispose();
            }
        });
        slider.addChangeListener(e->{
            if(adjusting||closed)return;
            if(slider.getValueIsAdjusting()){
                pause();time.setText(range(slider.getValue()));status.setText("SEEK");
                branch.setEnabled(false);
            }else seek(slider.getValue());
        });
        actions=new JList<>(film.events().toArray(ReplayTimeline.Event[]::new));
        actions.setBackground(PANEL);actions.setFixedCellHeight(62);actions.setFixedCellWidth(192);
        actions.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        actions.getAccessibleContext().setAccessibleName("Recorded interventions. Select to stop just before the action.");
        actions.setCellRenderer(new Row());
        ToolTipManager.sharedInstance().registerComponent(actions);
        actions.addListSelectionListener(e->{
            if(!e.getValueIsAdjusting()&&!adjusting&&actions.getSelectedIndex()>=0)jump(true);
        });
        // Selecting the already highlighted intervention is also a request.
        actions.addMouseListener(new MouseAdapter(){
            public void mouseClicked(MouseEvent e){
                if(SwingUtilities.isLeftMouseButton(e)&&!pending&&actions.getSelectedIndex()>=0&&
                        actions.locationToIndex(e.getPoint())==actions.getSelectedIndex()&&
                        actions.getCellBounds(actions.getSelectedIndex(),actions.getSelectedIndex()).contains(e.getPoint())&&
                        (stop!=actions.getSelectedValue()||!ahead))jump(true);
            }
        });
        before=view.btn("Before","Stop immediately before this action",()->jump(true));
        after=view.btn("After","Include this action, but not later actions at the same second",()->jump(false));
        pulse.setCoalesce(true);
    }

    String title(){
        return "Replay   /   "+(original.saved==null?"Untitled kitchen":original.saved.getFileName())+
                (original.dirty?"  ·  unsaved original":"");
    }
    JPanel header(){
        var p=panel(new BorderLayout(10,0),BG,0,0);
        var name=panel(new FlowLayout(FlowLayout.LEFT,9,0),BG,0,0);
        var brand=label("Gastronomica",23,INK,true);brand.setFont(display(27));
        name.add(brand);name.add(label("STUDIO    /    REPLAY",12,WARM,true));
        p.add(name,BorderLayout.WEST);
        var buttons=panel(new FlowLayout(FlowLayout.RIGHT,7,0),BG,0,0);
        play.setPreferredSize(new Dimension(82,31));
        for(var widget:List.of(restart,play,rates,branch,back))buttons.add(widget);
        p.add(buttons,BorderLayout.EAST);
        return p;
    }
    JPanel transport(){
        var p=panel(new BorderLayout(8,0),PANEL,8,10);
        var read=panel(new FlowLayout(FlowLayout.LEFT,6,5),PANEL,0,0);
        time.setFont(new Font(Font.MONOSPACED,Font.BOLD,15));
        status.setPreferredSize(new Dimension(76,20));
        read.add(status);read.add(time);p.add(read,BorderLayout.WEST);
        p.add(slider);
        var buttons=panel(new GridLayout(1,2,5,0),PANEL,0,0);buttons.add(previous);buttons.add(next);
        p.add(buttons,BorderLayout.EAST);
        return p;
    }
    JPanel sidebar(){
        var p=panel(new BorderLayout(0,9),PANEL,13,12);
        var h=new Column();
        h.put(tag("FULL    /    SIMULATED TIME"),18,9);
        h.put(label("Select to pause before an action.",12,SUB,false),18,0);
        p.add(h,BorderLayout.NORTH);
        var sc=new JScrollPane(actions,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sc.getVerticalScrollBar().setPreferredSize(new Dimension(9,1));
        sc.getVerticalScrollBar().setUI(new javax.swing.plaf.basic.BasicScrollBarUI(){
            protected void configureScrollBarColors(){thumbColor=GRID;trackColor=PANEL;}
            private JButton none(){var b=new JButton();b.setPreferredSize(new Dimension());return b;}
            protected JButton createIncreaseButton(int orientation){return none();}
            protected JButton createDecreaseButton(int orientation){return none();}
        });
        sc.setBorder(null);sc.getViewport().setBackground(PANEL);p.add(sc);
        var f=new Column();f.put(pair(before,after),32,12);f.rule();
        f.put(station,18,4);f.put(info,20,10);
        f.put(label("<html>Blade follows the recorded path.<br>Food updates each simulated second.</html>",12,SUB,false),39,0);
        p.add(f,BorderLayout.SOUTH);
        return p;
    }
    private static String fitText(FontMetrics fm,String text,int width){
        if(fm.stringWidth(text)<=width)return text;
        while(!text.isEmpty()&&fm.stringWidth(text+"…")>width)text=text.substring(0,text.length()-1);
        return text+"…";
    }
    private final class Row extends JPanel implements ListCellRenderer<ReplayTimeline.Event>{
        final JLabel tick=label("",11,SUB,true),action=label("",12,INK,false);
        Row(){super(new BorderLayout());setBorder(new EmptyBorder(4,8,4,8));add(tick,BorderLayout.NORTH);add(action);}
        public Component getListCellRendererComponent(JList<? extends ReplayTimeline.Event> list,ReplayTimeline.Event e,
                                                       int i,boolean selected,boolean focus){
            setBackground(selected?LIFT:PANEL);
            tick.setText(clock(e.second())+(i==active?"    •    "+(stop==e&&ahead?"BEFORE":e.stroke()&&e.second()==second()?"STROKE":"APPLIED"):""));
            tick.setForeground(selected?WARM:SUB);
            String text=e.description();
            if(e.stroke()){
                var s=film.stroke(e.second(),0);
                text=fmt("Spatula  ·  %.1f mm<br>(%.0f, %.0f) → (%.0f, %.0f)",
                        Math.hypot(s.x1()-s.x0(),s.z1()-s.z0()),s.x0(),s.z0(),s.x1(),s.z1());
            }else{
                var fm=action.getFontMetrics(action.getFont());
                int width=Math.max(168,list.getWidth()-22);
                if(fm.stringWidth(text)>width){
                    int cut=text.lastIndexOf(' ');
                    while(cut>0&&fm.stringWidth(text.substring(0,cut))>width)cut=text.lastIndexOf(' ',cut-1);
                    if(cut>0)text=text.substring(0,cut)+"<br>"+fitText(fm,text.substring(cut+1),width);
                    else text=fitText(fm,text,width);
                }
            }
            action.setText("<html>"+text+"</html>");
            setToolTipText(e.description());
            return this;
        }
    }

    void begin(){pulse.start();restart();}
    void restart(){playing=true;request(0,null,false,true);}
    void pause(){
        playing=false;
        if(pending&&!positioning){
            generation++;work.cancel(true);pending=false;
        }
        if(!pending)cursor=Math.min(cursor,second()+.999999);
        controls();
    }
    void toggle(){
        if(playing){pause();return;}
        if(pending||failed)return;
        if(stop!=null){playing=true;request(second(),null,false,true);}
        else if(second()==film.duration())restart();
        else {last=System.nanoTime();playing=true;controls();}
    }
    void seek(int t){
        playing=false;
        request(Math.clamp(t,0,film.duration()),null,false,true);
    }
    private void jump(boolean beforeEvent){
        var event=actions.getSelectedValue();
        if(event==null)return;
        playing=false;
        request(event.second()+(event.stroke()&&!beforeEvent?1:0),event,beforeEvent,true);
    }
    private String range(int t){return clock(t)+" / "+clock(film.duration());}
    private void controls(){
        boolean end=second()==film.duration()&&stop==null;
        status.setText(failed?"ERROR":pending&&!playing?"SEEKING":playing?"PLAYING":end?"VERIFIED":"PAUSED");
        status.setForeground(failed?WARN:playing||end?COOL:WARM);
        play.setText(playing?"Pause":end?"Replay":"Play");
        play.setEnabled(!failed&&(!pending||playing));
        branch.setEnabled(!failed&&!pending&&!slider.getValueIsAdjusting());
        previous.setEnabled(second()>0);
        next.setEnabled(second()<film.duration());
        before.setEnabled(actions.getSelectedIndex()>=0);
        after.setEnabled(actions.getSelectedIndex()>=0);
        if(!slider.getValueIsAdjusting())time.setText(range(second()));
    }
    private void request(int tick,ReplayTimeline.Event event,boolean pre,boolean reset){
        long id=++generation;
        if(work!=null&&!work.isDone())work.cancel(true);
        pending=true;failed=false;positioning=reset;
        if(reset){cursor=tick;last=System.nanoTime();}
        controls();
        if(reset)view.status("Reconstructing "+clock(tick)+" from recorded inputs…",false);
        work=view.scheduler.submit(()->{
            try{
                Session result=event==null ? film.at(tick) : pre?film.before(event):film.after(event);
                SwingUtilities.invokeLater(()->{
                    if(closed||generation!=id)return;
                    pending=false;
                    try{publish(result,event,pre,reset);}
                    catch(RuntimeException ex){error(ex);}
                });
            }catch(RuntimeException failure){
                SwingUtilities.invokeLater(()->{if(!closed&&generation==id)error(failure);});
            }
        });
    }
    private void error(RuntimeException ex){
        failed=true;pending=false;playing=false;controls();
        view.status("Replay stopped. "+ex.getMessage()+" · Original untouched.",true);
    }

    private void publish(Session result,ReplayTimeline.Event event,boolean pre,boolean reset){
        stop=event;ahead=pre;
        view.session=result;
        int t=second();
        if(t==film.duration()&&stop==null)playing=false;
        if(reset){last=System.nanoTime();cursor=t;}
        if(initial){
            initial=false;
            int slot=result.panStation();
            if(slot<0)for(int i=0;i<5;i++)if(result.at(i)!=null){slot=i;break;}
            view.selected=slot<0?original.selected:slot;
            view.lens.house.tin=slot<0&&result.slab()!=null;
            if(view.lens.house.tin)view.lens.switchTo(3);
        }
        view.revision++;view.refresh();
        if(reset&&t==0&&view.session.panStation()==3&&view.selected==3&&view.lens.mode==3)
            view.lens.house.room.framePan();
        adjusting=true;
        try{
            if(!slider.getValueIsAdjusting())slider.setValue(t);
            int index=-1;
            for(var e:film.events()){
                if(e.second()>t)break;
                index++;
                if(e==event)break;
            }
            if(index!=active||reset){
                active=index;
                if(index<0)actions.clearSelection();else actions.setSelectedIndex(index);
                if(index>=0)actions.ensureIndexIsVisible(index);
            }
        }finally{adjusting=false;}
        actions.repaint();
        controls();
        if(event!=null)view.status((pre?"Before":"After")+"   ·   "+event.description()+"   ·   Branch here to edit.",false);
        else if(t==film.duration())view.status("Complete   ·   Kitchen, material and action record match the original byte for byte.",false);
        else if(reset)view.status("Full recording   ·   Camera and probes stay live. The original is paused.",false);
        refreshBlade();
    }
    void selection(){
        int slot=view.selected;
        station.setText(fmt("Pan %d °C   ·   Oven %d °C",view.session.target(3),view.session.target(4)));
        String text=Session.SLOTS.get(slot)+(view.session.stirring(slot)?"   ·   Stirring":"");
        var obs=view.stations[slot].obs;
        if(view.lens.house.tin)text="Tin   ·   "+view.session.tinTarget()+" °C exposure";
        else if(obs!=null)text+="   ·   "+grams(obs.massKg())+"   ·   "+deg(obs.temperatureC());
        info.setText(text);info.setToolTipText(text);
    }
    private void animate(){
        if(!playing||closed||failed||(pending&&positioning)||slider.getValueIsAdjusting())return;
        long now=System.nanoTime();
        double elapsed=(now-last)*1e-9;last=now;
        if(elapsed>3){pause();view.status("Playback paused after a long system delay.",false);return;}
        // Process at most one recorded second per publication. Under load the
        // display falls behind instead of skipping actions or changing the solver.
        cursor=Math.min(second()+1.15,cursor+elapsed*speeds[rates.getSelectedIndex()]);
        if(pending)return;
        if(cursor>=second()+1)request(second()+1,null,false,false);
        else if(blade()!=null)refreshBlade();
    }
    ReplayBlade.Stroke blade(){
        if(failed||closed||stop!=null||initial||pending&&positioning)return null;
        return film.stroke(second(),Math.clamp(cursor-second(),0.,.999999));
    }
    private void refreshBlade(){
        view.lens.house.room.repaint();view.lens.flow.repaint();view.lens.skillet.repaint();
    }
    Studio branched;
    private void branch(){
        if(pending||failed||closed)return;
        pause();
        var copy=view.session.replayCopy();
        var editor=new Studio();
        editor.show();editor.setSession(copy,null);
        editor.protectedPath=original.sourcePath();
        editor.lens.house.graphics.setSelectedIndex(view.lens.house.graphics.getSelectedIndex());
        if(copy.panStation()==3)editor.lens.house.room.framePan();
        editor.status("New branch at "+clock(copy.seconds())+" · Save to a new file. The original is in its own window.",false);
        branched=editor;
        view.shutdown();
        var desktop=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        editor.frame.setLocation(Math.min(original.frame.getX()+22,desktop.x+desktop.width-editor.frame.getWidth()),
                Math.min(original.frame.getY()+22,desktop.y+desktop.height-editor.frame.getHeight()));
        editor.frame.toFront();
    }
    void restore(){
        if(closed)return;
        closed=true;playing=false;generation++;pulse.stop();
        ToolTipManager.sharedInstance().unregisterComponent(actions);
        original.watching=null;original.frame.setVisible(true);original.redraw.start();
        original.status("Original experiment   ·   Paused at "+clock(original.session.seconds())+".",false);
        original.frame.toFront();
    }
}
