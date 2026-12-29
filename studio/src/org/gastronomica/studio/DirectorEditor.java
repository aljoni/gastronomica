package org.gastronomica.research;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.function.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import static java.lang.Math.*;
import static org.gastronomica.research.Hob.need;
import static org.gastronomica.research.HobView.*;
import static org.gastronomica.research.FilmProject.*;
import static org.gastronomica.research.HobLab.*;
import static org.gastronomica.research.HobLab.fmt;

/** Pan film document. Camera edits commit to a separate project, never to Hob.Record. */
@SuppressWarnings("serial")
final class DirectorEditor extends JPanel {
    final JDialog dialog;
    FilmProject project;
    final Preview preview=new Preview();
    final DirectorFrame engine=new DirectorFrame(800);
    final JTextField title=new JTextField(14),caption=new JTextField(14),threshold=new JTextField(4);
    final JComboBox<String> select=combo("Shot"),source=combo("Source journal"),other=combo("Right hand comparison"),
        room=combo("Environment lock","Kitchen","Detail"),field=combo("Display field"),
        overlay=combo("Overlays","Full","Title","Clean"),ease=combo("Camera interpolation","Ease","Linear"),
        width=combo("Export pixel width","1920","3840","1280","960");
    final JCheckBox mesh=new JCheckBox("Mesh"),surface=new JCheckBox("Surface"),
        section=new JCheckBox("Section"),neutral=new JCheckBox("Neutral");
    final JLabel time=label("",MONO,IVORY),status=label("",TEXT,MUTED),geometry=label("",TEXT,MUTED),
        scope=label("",TEXT,IVORY),heading=label("",BOLD,MINT);
    final JSlider ruler=new JSlider();
    final DefaultTableModel rows=new DefaultTableModel(new Object[]{
        "Frame","Obs s","Yaw °","Pitch °","mm","X","Y","Z","Lens"},0);
    final JTable keys=new JTable(rows);
    final JButton play=button("Play","Space in preview",this::toggle),cancel=button("Cancel","Stop current operation",this::cancel);
    final javax.swing.Timer clock=new javax.swing.Timer(25,e->advance());
    FilmProject saved;
    int chosen,frame,from;
    long start,changes;
    boolean loading,dirty,closed;
    File folder=HobLab.initialFolder;
    PanDirector.Operation<?> task;
    DirectorEditor(JDialog owner,FilmProject initial,Path path){
        super(new BorderLayout(0,5));
        dialog=owner;project=initial;saved=initial;
        if(path!=null)folder=path.toAbsolutePath().getParent().toFile();
        setBackground(INK);setBorder(new EmptyBorder(10,12,10,12));
        for(Field f:Field.values())field.addItem(f.name());
        var top=block(INK,new BorderLayout());
        top.add(row(INK,tag("D I R E C T O R"),button("Open film","Open a .film with its verified sources",this::openFilm),
            button("Add .pan","Verify another completed experiment",this::addTake),
            button("Save as","New .film and referenced .pan files",this::save),
            button("Help","Camera controls and export",this::help)),BorderLayout.WEST);
        top.add(row(INK,tag("16 : 9"),width,button("Still","Save this frame as a lossless PNG",()->export(false)),
            button("Frames","Render a silent 60 fps PNG sequence",()->export(true)),cancel),BorderLayout.EAST);
        cancel.setEnabled(false);add(top,BorderLayout.NORTH);
        var left=block(WELL,new BorderLayout());
        left.add(preview,BorderLayout.CENTER);
        left.add(row(WELL,geometry),BorderLayout.SOUTH);
        var split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,left,panel());
        split.setContinuousLayout(true);split.setResizeWeight(1);split.setDividerSize(5);
        split.setBorder(null);split.setBackground(INK);
        add(split,BorderLayout.CENTER);
        var bottom=block(INK,new BorderLayout());
        ruler.getAccessibleContext().setAccessibleName("Global presentation frame");
        ruler.setBackground(INK);
        ruler.addChangeListener(e->{
            if(loading)return;
            int value=ruler.getValue();
            attempt(()->{stop();apply();seek(min(value,project.frames()-1));});
        });
        bottom.add(new Strip(),BorderLayout.NORTH);
        bottom.add(ruler,BorderLayout.CENTER);
        var band=block(INK,new BorderLayout());
        band.add(row(INK,button("Start","First frame",()->moveTo(0)),play,button("−1","Previous frame",()->moveTo(frame-1)),
            button("+1","Next frame",()->moveTo(frame+1)),time),BorderLayout.WEST);
        band.add(status,BorderLayout.CENTER);bottom.add(band,BorderLayout.SOUTH);add(bottom,BorderLayout.SOUTH);
        watch();
        if(dialog!=null){
            dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
            dialog.addWindowListener(new WindowAdapter(){
                @Override public void windowClosing(WindowEvent e){attempt(()->{if(discard())dialog.dispose();});}
                @Override public void windowClosed(WindowEvent e){closed=true;stop();cancel();preview.end();}
            });
        }
        install(project,0);
        tell(path!=null?"Sources and hashes verified.":project.sources.size()>1?
            "A is current. B is previous. Set a key, then Apply.":"A is current. Set a key, then Apply.",MINT);
    }

    private JComponent panel(){
        var p=block(PANEL,null);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(6,8,6,8));
        for(var t:List.of(title,caption,threshold)){
            t.setUI(new javax.swing.plaf.basic.BasicTextFieldUI());
            t.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),new EmptyBorder(3,5,3,5)));
            t.setFont(TEXT);t.setForeground(IVORY);t.setBackground(WELL);t.setCaretColor(MINT);
            t.setSelectedTextColor(INK);t.setSelectionColor(MINT);
        }
        for(var c:List.of(mesh,section,surface,neutral)){
            c.setFont(TEXT);c.setForeground(IVORY);c.setOpaque(false);
        }
        select.setPreferredSize(new Dimension(180,29));
        source.setPreferredSize(new Dimension(95,27));other.setPreferredSize(new Dimension(95,27));
        p.add(row(PANEL,select,button("Copy","Duplicate shot after selection",this::duplicate),
            button("↑","Move shot earlier",()->reorder(-1)),button("↓","Move shot later",()->reorder(1)),
            button("Delete","Remove the current shot",this::removeShot)));
        p.add(row(PANEL,tag("RECORD"),source,tag("PAIR"),other,room));
        p.add(row(PANEL,scope));
        p.add(row(PANEL,field,section,neutral,mesh,surface));
        p.add(row(PANEL,tag("CUTOFF µm"),threshold,tag("TITLES"),overlay,tag("PATH"),ease));
        p.add(line("Title",title));p.add(line("Caption",caption));
        p.add(row(PANEL,heading));
        keys.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        keys.getTableHeader().setReorderingAllowed(false);
        keys.setRowHeight(26);keys.setFont(MONO.deriveFont(12f));keys.setForeground(IVORY);
        keys.setBackground(WELL);keys.setSelectionBackground(MINT);keys.setSelectionForeground(INK);
        keys.setGridColor(LINE);keys.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        keys.setDefaultRenderer(Object.class,new javax.swing.table.DefaultTableCellRenderer(){
            @Override public Component getTableCellRendererComponent(JTable t,Object v,boolean sel,boolean focus,int row,int col){
                super.getTableCellRendererComponent(t,v,sel,focus,row,col);
                setToolTipText(t.getColumnName(col)+"   "+v);
                return this;
            }
        });
        keys.getTableHeader().setDefaultRenderer(new javax.swing.table.DefaultTableCellRenderer(){
            @Override public Component getTableCellRendererComponent(JTable t,Object v,boolean sel,boolean focus,int row,int col){
                super.getTableCellRendererComponent(t,v,sel,focus,row,col);
                setFont(BOLD.deriveFont(11f));setForeground(MINT);setBackground(LINE);
                setBorder(new EmptyBorder(5,2,5,2));return this;
            }
        });
        keys.putClientProperty("terminateEditOnFocusLost",true);
        keys.getAccessibleContext().setAccessibleName("Selected shot keys in frames. Observation seconds. Yaw and pitch in degrees. Camera range and target X Y Z in millimetres. Lens magnification.");
        int[] w={52,48,48,53,51,43,43,43,49};
        for(int i=0;i<w.length;i++)keys.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        var scroll=new JScrollPane(keys);scroll.setColumnHeaderView(keys.getTableHeader());
        scroll.setBorder(BorderFactory.createLineBorder(LINE));
        scroll.setPreferredSize(new Dimension(448,145));scroll.setMinimumSize(new Dimension(385,96));
        scroll.getViewport().setBackground(WELL);
        p.add(scroll);
        p.add(row(PANEL,button("To key","Seek the selected key",this::toKey),
            button("+ Here","Insert a key at the current screen frame",this::insertKey),
            button("− Key","Remove selected interior key",this::removeKey),
            button("Duration","Retime this shot in frames",this::duration),
            button("Apply","Check keys and preview the current frame",()->{stop();apply();seek(frame);})));
        p.add(row(PANEL,button("Check path","Inspect every Kitchen camera position before export",this::checkPath),
            label("Drag to orbit a key. Shift to pan. Scroll to dolly.",TEXT,MUTED)));
        var all=new JScrollPane(p);
        all.setBorder(null);
        all.setPreferredSize(new Dimension(485,550));all.setMinimumSize(new Dimension(400,288));
        all.getVerticalScrollBar().setUnitIncrement(18);all.getViewport().setBackground(PANEL);
        return all;
    }
    private JPanel line(String name,JTextField value){
        JLabel l=label(name,TEXT,MUTED);
        l.setLabelFor(value);l.setPreferredSize(new Dimension(65,26));
        value.setFont(TEXT);value.setPreferredSize(new Dimension(330,26));value.setColumns(0);
        return row(PANEL,l,value);
    }
    private JButton button(String text,String tip,Runnable run){
        JButton b=new JButton(text);
        b.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        b.setBorder(new EmptyBorder(6,8,6,8));
        b.setRolloverEnabled(true);b.setOpaque(true);
        b.setToolTipText(tip);b.setFont(BOLD);
        b.getAccessibleContext().setAccessibleName(tip);
        Runnable style=()->{
            boolean hot=b.isEnabled()&&(b.isFocusOwner()||b.getModel().isRollover());
            b.setBackground(!b.isEnabled()?INK:hot?MINT:LINE);
            b.setForeground(!b.isEnabled()?MUTED:hot?INK:IVORY);
        };
        b.getModel().addChangeListener(e->style.run());
        b.addFocusListener(new FocusAdapter(){
            @Override public void focusGained(FocusEvent e){style.run();}
            @Override public void focusLost(FocusEvent e){style.run();}
        });
        style.run();
        b.addActionListener(e->attempt(run));
        return b;
    }
    private void tell(String msg,Color colour){status.setText(msg);status.setForeground(colour);status.setToolTipText(msg);}
    private void error(Throwable t){
        stop();
        if(t instanceof java.util.concurrent.ExecutionException && t.getCause()!=null)t=t.getCause();
        String msg=t.getMessage();
        if(msg==null||msg.isBlank())msg=t.getClass().getSimpleName();
        tell(msg,HobLab.ERROR);
    }
    private void attempt(Runnable run){
        try{run.run();}
        catch(RuntimeException e){error(e);}
    }
    private void watch(){
        threshold.getAccessibleContext().setAccessibleName("Display cutoff in micrometres");
        threshold.setToolTipText("From 0 to 1000 µm. This never alters the journal.");
        rows.addTableModelListener(e->edit());
        for(var t:List.of(title,caption,threshold))t.getDocument().addDocumentListener(new DocumentListener(){
            public void insertUpdate(DocumentEvent e){edit();}
            public void removeUpdate(DocumentEvent e){edit();}
            public void changedUpdate(DocumentEvent e){edit();}
        });
        for(var c:List.of(overlay,field,room,source,other,ease))c.addActionListener(e->edit());
        for(var c:List.of(section,mesh,neutral,surface))c.addActionListener(e->edit());
        select.addActionListener(e->{
            if(loading)return;
            int next=select.getSelectedIndex();
            try{stop();apply();seek(project.first(next));}
            catch(RuntimeException ex){loading=true;select.setSelectedIndex(chosen);loading=false;error(ex);}
        });
    }
    private void edit(){
        if(loading)return;
        stop();dirty=true;changes++;tell("Edited. Apply to preview. Save as to keep the project.",GOLD);
    }
    boolean discard(){
        if(task!=null){tell("Finish the operation or choose Cancel before closing.",GOLD);return false;}
        commit();
        return (!dirty && saved==project) || JOptionPane.showConfirmDialog(dialog,
            "Discard unsaved film changes? Recorded experiments stay unchanged.","Director",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION;
    }
    private String shotLabel(int i){
        Shot s=project.shots.get(i);
        return fmt("%02d  /  %s  ·  %.2f s",i+1,s.source(),s.length()/60.);
    }
    private void install(FilmProject film,int at){
        project=film;dirty=false;loading=true;
        select.removeAllItems();source.removeAllItems();other.removeAllItems();
        other.addItem("Off");
        for(var k:film.sources.keySet()){source.addItem(k);other.addItem(k);}
        for(int i=0;i<film.shots.size();i++)select.addItem(shotLabel(i));
        ruler.setMinimum(0);ruler.setMaximum(film.frames()-1);
        loading=false;chosen=-1;seek(min(at,film.frames()-1));
    }
    private void setShot(int i){
        loading=true;
        try{
            chosen=i;select.setSelectedIndex(i);
            var s=project.shots.get(i);
            var ids=s.ids();source.setSelectedItem(ids[0]);other.setSelectedItem(ids.length==1?"Off":ids[1]);
            field.setSelectedItem(s.field().name());room.setSelectedItem(s.room().name());
            overlay.setSelectedItem(s.overlay().name());ease.setSelectedItem(s.motion().name());
            threshold.setText(""+s.look().cutoffUm());
            section.setSelected(s.section());mesh.setSelected(s.look().mesh());neutral.setSelected(s.look().neutral());
            surface.setSelected(s.look().reconstruct());title.setText(s.title());caption.setText(s.caption());
            rows.setRowCount(0);for(var k:s.keys())rows.addRow(k.fields());
            keys.setRowSelectionInterval(0,0);
            StringJoiner summary=new StringJoiner("     /     ");
            for(String id:ids){
                var r=project.sources.get(id);summary.add(id+"  "+r.p.kind()+"   0–"+r.last()+" s");
            }
            scope.setText(summary.toString());scope.setToolTipText(scope.getText());
            heading.setText("CAMERA KEYS   /   "+s.length()+" frames   •   Target X Y Z in mm");
            dirty=false;
        }finally{loading=false;}
    }
    private int selected(){int n=keys.getSelectedRow();need(n>=0,"Choose a camera key.");return n;}
    private void commit(){
        if(keys.isEditing())need(keys.getCellEditor().stopCellEditing(),"Finish editing the current key.");
    }
    void apply(){
        commit();
        if(!dirty)return;
        var points=new ArrayList<Key>();
        for(int i=0;i<rows.getRowCount();i++){
            var v=new String[9];for(int j=0;j<9;j++)v[j]=String.valueOf(rows.getValueAt(i,j)).strip();
            points.add(Key.read(v,0));
        }
        int remember=keys.getSelectedRow();
        double cutoff;
        try{cutoff=Double.parseDouble(threshold.getText().strip());}
        catch(NumberFormatException ex){throw new IllegalArgumentException("Enter the cutoff in µm, for example 10.");}
        var s=new Shot(source.getSelectedItem()+(other.getSelectedIndex()==0?"":"+"+other.getSelectedItem()),
            Environment.valueOf(""+room.getSelectedItem()),Field.valueOf(""+field.getSelectedItem()),
            new Look(surface.isSelected(),mesh.isSelected(),neutral.isSelected(),cutoff),
            Overlay.valueOf(""+overlay.getSelectedItem()),Motion.valueOf(""+ease.getSelectedItem()),
            section.isSelected(),title.getText(),caption.getText(),points);
        var seq=new ArrayList<>(project.shots);
        seq.set(chosen,s);
        var film=new FilmProject(project.sources,seq);
        install(film,min(frame,film.first(chosen+1)-1));
        if(remember>=0)keys.setRowSelectionInterval(remember,remember);
        tell("Applied to this edit. Save as to preserve the project.",MINT);
    }
    private void moveTo(int t){stop();apply();seek(max(0,min(t,project.frames()-1)));}
    private void seek(int index){
        frame=index;
        if(chosen!=project.shotAt(frame)){
            setShot(project.shotAt(frame));preview.image=null;geometry.setText("Rendering preview…");
        }
        int local=frame-project.first(chosen);
        var shot=project.shots.get(chosen);
        var p=shot.at(local);
        time.setText(fmt("%d / %d   •   %.2f s edit   •   %d s observed",frame,project.frames()-1,frame/60.,p.second()));
        loading=true;ruler.setValue(frame);loading=false;
        preview.request();repaint();
    }
    private void stop(){clock.stop();play.setText("Play");}
    private void toggle(){
        if(clock.isRunning()){stop();return;}
        apply();
        if(frame==project.frames()-1)seek(0);
        from=frame;start=System.nanoTime();play.setText("Pause");clock.start();
    }
    private void advance(){
        int t=(int)min(project.frames()-1,from+floor((System.nanoTime()-start)*60e-9));
        if(t!=frame)seek(t);
        if(t==project.frames()-1)stop();
    }
    void duplicate(){
        stop();apply();
        var list=new ArrayList<>(project.shots);
        list.add(chosen+1,list.get(chosen));
        install(new FilmProject(project.sources,list),project.first(chosen+1));
    }
    void removeShot(){
        stop();apply();
        var list=new ArrayList<>(project.shots);
        need(list.size()>1,"Keep one shot in the project.");
        list.remove(chosen);
        var film=new FilmProject(project.sources,list);
        install(film,film.first(min(chosen,list.size()-1)));
    }
    private void reorder(int by){
        stop();apply();int at=chosen+by;
        var list=new ArrayList<>(project.shots);
        if(at<0||at>=list.size())return;
        Collections.swap(list,chosen,at);
        var film=new FilmProject(project.sources,list);install(film,film.first(at));
    }
    private void toKey(){
        stop();int i=selected();apply();
        seek(project.first(chosen)+project.shots.get(chosen).keys().get(i).frame());
    }
    void insertKey(){
        stop();apply();
        var s=project.shots.get(chosen);
        int t=frame-project.first(chosen),i=0;
        while(s.keys().get(i).frame()<t)i++;
        need(s.keys().get(i).frame()!=t,"A key is already present. Seek between two keys.");
        var p=s.at(t);
        rows.insertRow(i,Key.at(t,p.second(),p.camera(),p.lens()).fields());
        keys.setRowSelectionInterval(i,i);apply();
    }
    private void removeKey(){
        stop();commit();int i=selected();
        need(i>0&&i<rows.getRowCount()-1,"Edit the end keys or remove an interior key.");
        rows.removeRow(i);keys.setRowSelectionInterval(i-1,i-1);
    }
    private void duration(){
        stop();apply();
        int n=project.shots.get(chosen).length();
        String answer=JOptionPane.showInputDialog(dialog,"Total frames in this shot (60 frames = 1 s)",n);
        if(answer==null)return;
        int count=Integer.parseInt(answer.strip());need(count>=rows.getRowCount(),"Allow at least one frame per key.");
        int[] target=new int[rows.getRowCount()];
        for(int i=0;i<target.length;i++){
            target[i]=(int)round(project.shots.get(chosen).keys().get(i).frame()*(count-1.)/(n-1));
            need(i==0||target[i]>target[i-1],"Shortening would merge camera keys. Choose a longer duration.");
        }
        for(int i=0;i<target.length;i++)rows.setValueAt(""+target[i],i,0);
        apply();
    }
    private void adjust(double dx,double dy,double factor,boolean pan){
        stop();int i=selected();apply();
        var k=project.shots.get(chosen).keys().get(i);
        if(pan){
            double angle=toRadians(k.yaw()),unit=k.distance()/max(1,preview.getHeight()*1.68*k.lens());
            rows.setValueAt(fmt("%.3f",bounded(k.x()+unit*(-dx*cos(angle)-dy*sin(angle)),500)),i,5);
            rows.setValueAt(fmt("%.3f",bounded(k.y()+unit*(-dx*sin(angle)+dy*cos(angle)),500)),i,6);
        }else{
            rows.setValueAt(fmt("%.2f",bounded(k.yaw()-.36*dx,3600)),i,2);
            rows.setValueAt(fmt("%.2f",bounded(k.pitch()+.36*dy,90)),i,3);
            rows.setValueAt(fmt("%.2f",min(2000,max(45,k.distance()*factor))),i,4);
        }
        apply();toKey();
    }
    final class Strip extends JComponent {
        Strip(){setPreferredSize(new Dimension(100,21));setToolTipText("Cut positions and camera keys on the export timeline.");}
        @Override protected void paintComponent(Graphics g){
            double scale=(getWidth()-2.)/project.frames();
            for(int i=0;i<project.shots.size();i++){
                int x=(int)(project.first(i)*scale);
                g.setColor(i==chosen?MINT:LINE);
                g.fillRect(x,1,max(1,(int)(project.first(i+1)*scale)-x-2),18);
                g.setColor(i==chosen?INK:IVORY);
                for(var k:project.shots.get(i).keys()){
                    int t=(int)((project.first(i)+k.frame())*scale);
                    g.fillRect(t,5,2,10);
                }
            }
            g.setColor(GOLD);g.fillRect((int)(scale*frame),0,3,20);
        }
    }
    final class Preview extends JPanel {
        BufferedImage image;
        boolean pending;
        SwingWorker<BufferedImage,Void> worker;
        Preview(){
            super(new BorderLayout());setBackground(WELL);setFocusable(true);
            setMinimumSize(new Dimension(205,164));
            getAccessibleContext().setAccessibleName("Director preview. Space plays. Use left and right to step frames.");
            var idle=BorderFactory.createEmptyBorder(2,2,2,2);
            var focused=BorderFactory.createLineBorder(GOLD,2);
            setBorder(idle);
            addFocusListener(new FocusAdapter(){
                @Override public void focusGained(FocusEvent e){setBorder(focused);}
                @Override public void focusLost(FocusEvent e){setBorder(idle);}
            });
            var mouse=new MouseAdapter(){
                Point prev;
                @Override public void mousePressed(MouseEvent e){requestFocusInWindow();prev=e.getPoint();}
                @Override public void mouseDragged(MouseEvent e){
                    int dx=e.getX()-prev.x,dy=e.getY()-prev.y;prev=e.getPoint();
                    attempt(()->adjust(dx,dy,1,e.isShiftDown()));
                }
                @Override public void mouseWheelMoved(MouseWheelEvent e){
                    attempt(()->adjust(0,0,pow(1.1,e.getPreciseWheelRotation()),false));
                }
            };
            addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
            HobLab.action(this,"SPACE",()->attempt(DirectorEditor.this::toggle));
            HobLab.action(this,"LEFT",()->attempt(()->moveTo(frame-1)));HobLab.action(this,"RIGHT",()->attempt(()->moveTo(frame+1)));
        }
        void end(){if(worker!=null)worker.cancel(true);pending=false;}
        void request(){
            if(closed)return;
            if(worker!=null){pending=true;return;}
            var plan=project;int at=frame;pending=false;
            worker=new SwingWorker<>(){
                @Override protected BufferedImage doInBackground(){return engine.render(plan,at);}
                @Override protected void done(){
                    worker=null;if(closed)return;
                    try{
                        var im=get();
                        if(plan==project && (frame==at || (clock.isRunning() && project.shotAt(at)==chosen))){
                            image=im;geometry.setText("Frame "+at+"    /    "+engine.presentation);
                            geometry.setToolTipText(geometry.getText());repaint();
                        }
                    }catch(Exception ex){
                        if(plan==project && (frame==at || (clock.isRunning() && project.shotAt(at)==chosen))){
                            image=null;geometry.setText("Check camera, field and environment lock.");error(ex);repaint();
                        }
                    }
                    if(pending)request();
                }
            };
            worker.execute();
        }
        @Override protected void paintComponent(Graphics graphics){
            super.paintComponent(graphics);
            if(image==null)return;
            Graphics2D g=(Graphics2D)graphics.create();
            double m=min(getWidth()/800.,getHeight()/450.);
            int w=(int)(800*m),h=(int)(450*m);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image,(getWidth()-w)/2,(getHeight()-h)/2,w,h,null);
            g.dispose();
        }
    }

    private Path choose(boolean open,String prompt,String name){
        stop();
        need(task==null,"Finish or cancel the current operation first.");
        var chooser=new FileDialog(dialog,prompt,open?FileDialog.LOAD:FileDialog.SAVE);
        if(folder!=null)chooser.setDirectory(folder.getAbsolutePath());
        if(!open)chooser.setFile(name);
        try{
            chooser.setVisible(true);
            if(chooser.getFile()==null||chooser.getDirectory()==null)return null;
            folder=new File(chooser.getDirectory());
            return new File(folder,chooser.getFile()).toPath();
        }finally{chooser.dispose();}
    }
    interface Work<T>{T run(Consumer<String> say)throws IOException;}
    private <T> void work(String title,Work<T> action,Consumer<T> done){
        need(task==null,"Finish or cancel the current operation first.");
        var operation=new PanDirector.Operation<T>(){
            @Override T calculate()throws IOException{return action.run(msg->publish(msg));}
            @Override protected void process(List<String> messages){if(!closed&&task==this)tell(messages.getLast(),MUTED);}
            @Override void finished(boolean stopped){
                if(closed||task!=this)return;
                task=null;cancel.setEnabled(false);
                if(stopped){tell("Stopped. Check the destination for completed files. Unsaved edits remain.",GOLD);return;}
                try{done.accept(get());}
                catch(CancellationException e){tell("Cancelled. Completed frames and earlier edits remain available.",GOLD);}
                catch(Exception ex){error(ex);}
            }
        };
        operation.start();task=operation;cancel.setEnabled(true);tell(title,MINT);
    }
    private void cancel(){
        if(task!=null){task.stopWork();cancel.setEnabled(false);tell("Stopping the current operation…",GOLD);}
    }
    void openFilm(){
        if(!discard())return;
        Path file=choose(true,"Open a trusted .film and its companion takes","");
        if(file==null)return;
        var before=project;long revision=changes;
        work("Opening film…",say->FilmProject.open(file,say),film->{
            commit();
            if(project!=before||changes!=revision){tell("Editor changed during verification. Open again.",GOLD);return;}
            stop();install(film,0);saved=film;tell("Sources and hashes verified.",MINT);
        });
    }
    void addTake(){
        apply();Path file=choose(true,"Add a verified .pan","");
        if(file==null)return;
        var previous=project;
        work("Verifying take…",say->{
            budget(Math.addExact(previous.sourceBytes(),Files.size(file)));
            return FilmProject.readJournal(file);
        },r->{
            commit();
            if(dirty||previous!=project){tell("Editor changed. Apply first and add again.",GOLD);return;}
            var input=new LinkedHashMap<>(project.sources);
            int i=1;while(input.containsKey("Take"+i))i++;
            String name="Take"+i;input.put(name,r);
            stop();install(new FilmProject(input,project.shots),frame);
            tell("Use "+name+" as a source or comparison. "+r.p.kind()+"    /    0–"+r.last()+" s",MINT);
        });
    }
    void save(){
        stop();apply();var plan=project;
        Path file=choose(false,"Save a new .film beside its scientific sources","Pan.film");
        if(file==null)return;
        need(file.toString().endsWith(".film"),"Choose a new .film filename.");
        work("Saving takes…",say->{plan.save(file);return plan;},film->{saved=film;tell("Saved "+file.getFileName()+" with its selected sources.",MINT);});
    }
    void checkPath(){
        stop();apply();var film=project;
        work("Inspecting camera clearance…",say->film.obstruction(),warning->{
            if(project!=film||dirty){tell("The path changed. Check again.",GOLD);return;}
            if(warning.isBlank())tell("No known camera collisions. Check the framing in preview.",MINT);
            else tell(warning,HobLab.ERROR);
        });
    }
    void export(boolean sequence){
        stop();apply();var plan=project;int at=frame,w=Integer.parseInt(""+width.getSelectedItem());
        Path file=choose(false,sequence?"New sequence folder":"New PNG still",sequence?"Pan frames":"Frame-"+at+".png");
        if(file==null)return;
        need(sequence||file.toString().toLowerCase(Locale.ROOT).endsWith(".png"),"Choose a new .png name.");
        work("Rendering "+w+" px…",say->{
            DirectorFrame render=new DirectorFrame(w);
            if(sequence)render.sequence(plan,file,i->say.accept("Rendering "+i+" / "+plan.frames()));
            else DirectorFrame.still(render.render(plan,at),file);
            return file;
        },result->tell("Saved "+result.getFileName(),MINT));
    }
    void help(){
        stop();
        JOptionPane.showMessageDialog(dialog,"""
            Each shot locks Kitchen or Detail. Sections use Detail. Check the entire path before export.
            A and B start as the current and previous recordings. Add .pan verifies another experiment.
            Copy a shot, choose a source and edit the key table. Apply commits to this edit.
            Frame counts start at zero. The final key is included. 239 means 240 frames or four seconds.
            Obs s selects a recorded second. Keep it constant to hold, or decrease it to rewind.
            Between keys, the camera moves and the observation rounds down to the recorded second.
            Drag the preview for orbit, Shift-drag to retarget, scroll for distance. Select a key first.
            Lens multiplies focal length (0.5–2). Ease slows each end. Cuts are explicit shot changes.
            Surface requests bounded reconstruction. Colour and cutoff affect display alone.
            Full carries measurements. Title carries your words. Clean omits all overlays.
            Playback can skip frames. Still and Frames render at the selected output resolution.
            Choose a new folder for Frames. Import frame-0000000.png as a 60 fps sequence.
            An uninterrupted export includes frames.csv and Complete.txt. Keep partial sequences separate.
            Keep each .film with its Take-….pan companions. Save as a fresh project after changes.
            Edits are limited to one hour per document. Split longer productions at a cut.
            ""","Director    /    Edit the presentation",JOptionPane.INFORMATION_MESSAGE);
    }
}
