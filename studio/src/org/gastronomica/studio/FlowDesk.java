package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.HexFormat;
import java.security.MessageDigest;
import org.gastronomica.research.Strip;
import org.gastronomica.research.Strip.Plan;
import org.gastronomica.research.Strip.Frame;
import static org.gastronomica.studio.Look.*;

/** Private experiment client. Never changes a Kitchen session or milk-fat project. */
final class FlowDesk extends JPanel {
    static JFrame window;
    static void open(){
        if(window!=null){window.setVisible(true);window.toFront();return;}
        var desk=new FlowDesk();
        window=new JFrame("Gastronomica   /   Flow lab");
        window.setContentPane(desk);
        window.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        window.addWindowListener(new WindowAdapter(){
            public void windowClosed(WindowEvent e){desk.shutdown(); window=null;}
        });
        window.setMinimumSize(new Dimension(900,630));
        window.setSize(1120,740);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }
    record Input(int grid,int tilt,int turn,int warmth) {
        Input {
            if(!List.of(24,48,96,192).contains(grid)||tilt<0||tilt>6||turn<1||turn>119||warmth<31||warmth>49)
                throw new IllegalArgumentException("Unsupported study settings");
        }
        Plan plan(boolean branch){return new Plan(grid,tilt/10.0,branch?turn:121,32,warmth,25,.8,"primary");}
        String recipe(){return String.join(" ",Strip.ID,"primary",grid+"",tilt+"",turn+"",warmth+"");}
    }
    record Result(Input p,List<Frame> a,List<Frame> b) {}
    static Result solve(Input p){return new Result(p,Strip.record(p.plan(false)),Strip.record(p.plan(true)));}
    static String digest(String text){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}
        catch(Exception ex){throw new IllegalStateException(ex);}
    }
    static String encode(Input p){return p.recipe()+"\n"+digest(p.recipe())+"\n";}
    static Input read(Path file)throws IOException{
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>256)throw new IOException("Select a small regular recipe file");
        byte[] data;
        try(var in=Files.newInputStream(file)){data=in.readNBytes(257);}
        String text=new String(data,StandardCharsets.UTF_8);
        var x=text.split("\n",2)[0].split(" ");
        if(x.length!=6)throw new IOException("Malformed recipe");
        var p=new Input(Integer.parseInt(x[2]),Integer.parseInt(x[3]),Integer.parseInt(x[4]),Integer.parseInt(x[5]));
        if(!text.equals(encode(p)))throw new IOException("Version or checksum mismatch");
        return p;
    }
    final JSlider cursor=slider(0,120,66,"Playback seconds"),cell=slider(1,48,24,"Cell, numbered from left"),
        turn=slider(1,119,45,"Reverse B at second"),tilt=slider(0,6,4,"Initial tilt in tenths of a degree"),
        plate=slider(31,49,48,"Initial support, Celsius");
    final JComboBox<String> grid=choice(List.of("24 cells","48 cells","96 cells","192 cells")),
        speed=choice(List.of("1×","3×","6×","12×","24×")),
        field=choice(List.of("Temperature","Left origin","Depth only"));
    final Btn here=action("Turn B here","Set reversal at 1–119 seconds",()->turn.setValue(cursor.getValue()));
    final Btn play=new Btn("Play","Recorded playback"),run=new Btn("Calculate","Compute two histories").primary(),
        save=new Btn("Save","Save the calculated protocol"),csv=new Btn("CSV","Export the complete B field");
    final JLabel time=tag(""),status=tag(""),caption=tag(""),parts=tag(""),legend=tag("");
    final Plot view=new Plot();
    final Timer timer=new Timer(100,e->tick());
    Result data;
    SwingWorker<Result,Void> task;
    long since;
    double seconds;
    boolean updating;
    static JSlider slider(int a,int b,int c,String title){
        var s=new JSlider(a,b,c);s.getAccessibleContext().setAccessibleName(title);
        s.setToolTipText(title);s.setOpaque(false);return s;
    }
    static Btn action(String name,String tip,Runnable event){
        var b=new Btn(name,tip);b.addActionListener(e->event.run());return b;
    }
    FlowDesk(){
        setLayout(new BorderLayout(10,10));setBackground(BG);
        setBorder(BorderFactory.createEmptyBorder(14,18,14,18));
        var head=panel(new BorderLayout(8,0),BG,0,0);
        var tools=panel(new FlowLayout(FlowLayout.RIGHT,6,0),BG,0,0);
        tools.add(action("Guide","Read assumptions and limitations",this::guide));
        tools.add(action("Open","Recalculate a saved protocol",()->file(0)));tools.add(save);tools.add(csv);
        head.add(label("Gastronomica    /    Flow lab",22,INK,true));
        head.add(tools,BorderLayout.EAST);add(head,BorderLayout.NORTH);
        var controls=new Column();controls.setPreferredSize(new Dimension(238,540));
        controls.put(label("Turn the tide",20,INK,true),28,4);
        controls.put(tag("A   Hold the slope"),20,0);
        controls.put(tag("B   Reverse the slope"),20,12);
        controls.rule();
        controls.put(caption,20,0);controls.put(tilt,32,6);
        var initial=tag("");var moment=tag("");
        controls.put(initial,20,0);controls.put(plate,32,6);
        controls.put(moment,20,0);controls.put(turn,32,8);
        controls.put(here,31,12);
        controls.put(grid,32,8);controls.put(run,34,8);controls.put(status,20,0);
        controls.add(Box.createVerticalGlue());
        controls.put(tag("Liquid only  ·  pre-wetted"),18,0);
        controls.put(tag("No physical validation"),18,0);
        add(controls,BorderLayout.WEST);
        var content=panel(new BorderLayout(6,6),BG,0,0);
        var top=panel(new BorderLayout(6,0),BG,0,0);top.add(legend);top.add(field,BorderLayout.EAST);
        content.add(top,BorderLayout.NORTH);content.add(view);
        var below=panel(new BorderLayout(10,0),BG,0,0);below.add(parts);
        cell.setPreferredSize(new Dimension(155,30));below.add(cell,BorderLayout.EAST);
        content.add(below,BorderLayout.SOUTH);add(content);
        var foot=panel(new BorderLayout(10,0),PANEL,10,10);
        var left=panel(new FlowLayout(FlowLayout.LEFT,5,0),PANEL,0,0);
        left.add(action("Start","Return to zero",()->{pause();cursor.setValue(0);}));
        left.add(play);left.add(speed);foot.add(left,BorderLayout.WEST);foot.add(cursor);
        foot.add(time,BorderLayout.EAST);add(foot,BorderLayout.SOUTH);
        grid.setSelectedIndex(1);speed.setSelectedIndex(3);
        grid.getAccessibleContext().setAccessibleName("Resolution");
        speed.getAccessibleContext().setAccessibleName("Playback speed");
        field.getAccessibleContext().setAccessibleName("Displayed field");
        Runnable draft=()->{
            caption.setText(fmt("Slope     +%.1f°",tilt.getValue()*.1));
            initial.setText("Support     "+plate.getValue()+" °C");
            moment.setText("B reverses     "+turn.getValue()+" s");
            current();
        };
        for(var s:new JSlider[]{tilt,turn,plate})s.addChangeListener(e->draft.run());
        grid.addActionListener(e->draft.run());
        field.addActionListener(e->refresh());cell.addChangeListener(e->refresh());
        cursor.addChangeListener(e->{if(!updating)pause();refresh();});
        play.addActionListener(e->toggle());run.addActionListener(e->{if(task!=null)cancel();else compute();});
        save.addActionListener(e->file(1));csv.addActionListener(e->file(2));
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("alt P"),"transport");
        getActionMap().put("transport",new AbstractAction(){public void actionPerformed(ActionEvent e){toggle();}});
        draft.run();refresh();compute();
    }
    Input draft(){return new Input(24<<grid.getSelectedIndex(),tilt.getValue(),turn.getValue(),plate.getValue());}
    void current(){
        boolean busy=task!=null,ready=data!=null;
        boolean same=ready && draft().equals(data.p);
        save.setEnabled(same&&!busy);csv.setEnabled(same&&!busy);
        play.setEnabled(ready&&!busy);run.setText(busy?"Cancel":"Calculate");
        status.setText(busy?"Calculating…":same?"Showing calculated inputs":ready?"Draft · plots unchanged":"Choose inputs");
    }
    void compute(){
        pause();
        if(task!=null)return;
        final Input input=draft();
        task=new SwingWorker<>(){
            protected Result doInBackground(){return solve(input);}
            protected void done(){
                if(task!=this)return;
                task=null;
                try{
                    data=get();cell.setMaximum(data.p.grid);cell.setValue(data.p.grid/2);
                    current();refresh();
                }catch(Exception e){current();status.setText("Calculation failed · retry");}
            }
        };
        current();task.execute();
    }
    void cancel(){if(task!=null){var t=task;task=null;t.cancel(true);}current();}
    void shutdown(){pause();cancel();}
    void pause(){timer.stop();play.setText("Play");}
    void toggle(){
        if(timer.isRunning()){pause();return;}
        if(data==null || task!=null)return;
        if(cursor.getValue()==120)cursor.setValue(0);
        seconds=cursor.getValue();since=System.nanoTime();timer.start();play.setText("Pause");
    }
    void tick(){
        long now=System.nanoTime();
        seconds+=(now-since)*1e-9*new int[]{1,3,6,12,24}[speed.getSelectedIndex()];since=now;
        updating=true;cursor.setValue(Math.min((int)seconds,120));updating=false;
        if(seconds>=120)pause();
    }
    void refresh(){
        int i=cell.getValue()-1,s=cursor.getValue();
        here.setEnabled(s>0 && s<120);
        time.setText(fmt("Recorded   %3d / 120 s",s));
        legend.setText(switch(field.getSelectedIndex()){
            case 0->"Cyan 30 °C     →     amber 50 °C     ·     depth in mm";
            case 1->"Cyan 0%     →     amber 100%     ·     label smearing";
            default->"Depth in mm    ·    enlarged vertical scale";});
        if(data!=null && i<data.p.grid){
            var r=data.b.get(s).cells().get(i);
            parts.setText(fmt("B · %d/%d    %.3f mm    %.2f °C    %.1f%% from L    %+.3f mg/s",i+1,data.p.grid,
                r.depthMM(),r.tempC(),100*r.leftMG()/(r.leftMG()+r.rightMG()),r.fluxMGs()));
        }
        view.repaint();
    }
    void guide(){
        pause();
        JOptionPane.showMessageDialog(this,"A thin liquid layer covers a closed 120 × 30 mm strip. It starts at 32 °C and 1 mm.\n"+
            "Positive slope raises the right edge. The support has finite stored heat.\n"+
            "Choose a time, turn B there, then Calculate. A keeps its initial slope.\n"+
            "Both runs restart from the recipe. The parent is untouched. Select a column\n"+
            "to inspect B. Flux across its right face is positive towards the right.\n\n"+
            "Depth is shown normal to the strip on a separate 0–2 mm scale. Colour is\n"+
            "a field, not appearance. Left origin is a passive label. Numerical mixing\n"+
            "blurs its edge. No dry front, capillary forces, melting or separate liquids.\n"+
            "Viscosity uses sunflower oil measurements at 30 and 50 °C (Garcia Rojas\n"+
            "et al., 2013). Fixed density and heat properties, assumed contact.\n"+
            "Play reads recorded seconds. Option/Alt+P toggles play. Save writes a\n"+
            "versioned recipe. Open recalculates. CSV exports all B cells and energy.",
            "A gravity experiment",JOptionPane.INFORMATION_MESSAGE);
    }
    void file(int mode){
        pause();var chooser=new JFileChooser();
        if((mode==0?chooser.showOpenDialog(this):chooser.showSaveDialog(this))!=JFileChooser.APPROVE_OPTION)return;
        try{
            Path p=chooser.getSelectedFile().toPath();
            if(mode==0){
                Input spec=read(p);
                cancel();tilt.setValue(spec.tilt);turn.setValue(spec.turn);plate.setValue(spec.warmth);
                grid.setSelectedIndex(Integer.numberOfTrailingZeros(spec.grid/24));compute();return;
            }
            String ext=mode==1?".strip":".csv";
            if(!p.toString().endsWith(ext))p=Path.of(p+ext);
            Result snapshot=data;
            LipidFile.create(p,tmp->{
                if(mode==1)Files.writeString(tmp,encode(snapshot.p));
                else try(var w=new PrintWriter(Files.newBufferedWriter(tmp))){Strip.csv(w,snapshot.b);}
            });
        }catch(Exception ex){
            JOptionPane.showMessageDialog(this,"Check the file, version and free space. Choose a new filename.\n"+ex.getMessage(),
                "File operation failed",JOptionPane.ERROR_MESSAGE);
        }
    }

    final class Plot extends JPanel {
        Plot(){
            setBackground(PANEL);getAccessibleContext().setAccessibleName("Depth by cell and left half mass");
            addMouseListener(new MouseAdapter(){public void mousePressed(MouseEvent e){
                if(data==null || getWidth()<=80)return;
                double relative=(e.getX()-48.0)/(getWidth()-70);
                if(e.getY()>=34+2*((getHeight()-52)/3))
                    cursor.setValue(Math.clamp(Math.round(120*relative),0,120));
                else cell.setValue(1+Math.clamp((int)(relative*data.p.grid),0,data.p.grid-1));
            }});
        }
        @Override protected void paintComponent(Graphics source){
            super.paintComponent(source);
            if(data==null)return;
            var g=quality(source);
            int w=getWidth()-70,h=(getHeight()-52)/3,s=cursor.getValue();
            if(w<200||h<85){g.dispose();return;}
            g.setColor(SUB);g.setFont(font(12,true));
            g.drawString(fmt("Computed   /   %d cells     +%.1f°     %d °C support     B turns at %d s     ·     depth scale 0–2 mm",
                data.p.grid,data.p.tilt/10.0,data.p.warmth,data.p.turn),17,21);
            profile(g,"A    Hold",data.a.get(s),34,w,h,COOL);
            profile(g,"B    Reverse",data.b.get(s),34+h,w,h,WARM);
            int base=34+3*h-12;
            g.setColor(SUB);g.drawString("Left half    /    mass over 120 s",17,34+2*h+13);
            g.setFont(font(11,false));g.drawString("2.3 g",9,base-h+60);g.drawString("1.0 g",9,base);
            g.setColor(GRID);g.drawLine(48,base,48+w,base);g.drawLine(48,base-h+56,48+w,base-h+56);
            int turnX=48+w*data.p.turn/120;
            g.drawLine(turnX,base-h+56,turnX,base);
            g.setStroke(new BasicStroke(2));
            for(int j=0;j<2;j++){
                g.setColor(j==0?COOL:WARM);
                var frames=j==0?data.a:data.b;
                for(int k=1;k<=120;k++)g.drawLine(48+w*(k-1)/120,y(base,h,frames.get(k-1)),48+w*k/120,y(base,h,frames.get(k)));
            }
            g.setColor(INK);g.drawLine(48+w*s/120,base-h+56,48+w*s/120,base+4);
            g.setColor(SUB);g.drawString("0 s",48,base+16);g.drawString("120 s",w+20,base+16);
            g.dispose();
        }
        int y(int base,int h,Frame f){return base-(int)Math.round((h-56)*(f.leftGrams()-1)/1.3);}
        void profile(Graphics2D g,String title,Frame f,int y,int w,int h,Color color){
            int baseline=y+h-14,n=f.cells().size();
            g.setColor(color);g.setFont(font(14,true));g.drawString(title,17,y+16);
            g.drawString(fmt("%.3f g left     %+.1f°     support %.2f °C",f.leftGrams(),f.degrees(),f.ledger().plateC()),152,y+16);
            g.setFont(font(11,false));g.setColor(SUB);g.drawString("1 mm",8,baseline-(h-44)/2+4);
            for(int i=0;i<n;i++){
                var v=f.cells().get(i);
                int l=48+w*i/n,r=48+w*(i+1)/n;
                double fraction=switch(field.getSelectedIndex()){
                    case 0->(v.tempC()-30)/20;
                    case 1->v.leftMG()/(v.leftMG()+v.rightMG());
                    default->.5;};
                g.setColor(field.getSelectedIndex()==2?color:new Color((int)(73+182*fraction),(int)(188-15*fraction),(int)(201-118*fraction)));
                int height=(int)Math.round(v.depthMM()*(h-44)/2);
                g.fillRect(l,baseline-height,r-l,height);
            }
            g.setColor(INK);g.drawLine(48,baseline,48+w,baseline);
            int mark=48+w*(2*cell.getValue()-1)/(2*n);
            g.drawLine(mark,y+24,mark,baseline);
        }
    }
}
