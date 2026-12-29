package org.gastronomica.research;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.swing.*;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.io.*;
import static org.gastronomica.research.ArrayScene.*;
import static org.gastronomica.research.Comparison.*;

/** Source-only portable research client and shared DCW research workspace. */
public final class FatLab extends JPanel {
    static JFrame active;
    Pair data;
    Reel reel=Reel.DEFAULT, pending;
    final JButton shot=button("Shot…",()->{
        stop();
        var choice=ShotEditor.edit(this,Reel.parse(reel.encode(selected())));
        if(choice!=null)apply(choice);
    });
    void apply(Reel r){
        if(work!=null)throw new IllegalStateException("Calculation running");
        stop();
        var p=r.plan();inside=true;
        a.setSelectedItem(p.a());b.setSelectedItem(p.b());start.setSelectedItem(p.start());
        bath.setSelectedItem(p.bath());contact.setSelectedItem(p.h());mesh.setSelectedItem(p.scale());
        rule.setSelectedIndex(p.flat()?1:0);inside=false;
        if(data!=null && p.equals(data.plan())){reel=r;refresh();}
        else{pending=r;compute();}
    }
    SwingWorker<Pair,Void> work;
    final JComboBox<Sample> a=new JComboBox<>(Sample.values()),b=new JComboBox<>(Sample.values());
    final JComboBox<Integer> start=new JComboBox<>(new Integer[]{10,20}),
        bath=new JComboBox<>(new Integer[]{25,30,34,35}),contact=new JComboBox<>(new Integer[]{70,140}),
        mesh=new JComboBox<>(new Integer[]{1,2,3});
    final JComboBox<String> rule=new JComboBox<>(new String[]{"DSC","Uniform"}),field=new JComboBox<>(FIELDS);
    final JSlider time=slider("Time in 10 second records",0,60,60),section=slider("Layer from base",1,8,2);
    final JButton run=button("Calculate",this::compute),play=button("Play",this::toggle),
        demo=button("18 s tour",this::tour),png=button("4K PNG",()->save(true)),csv=button("CSV",()->save(false));
    final JLabel status=tag(""),inspect=tag("");
    final Timer timer=new Timer(25,e->advance());
    int movie=-1,marker;
    double yaw=26,tilt=29;
    long since;
    boolean inside;
    final JPanel viewport=new JPanel(){
        @Override protected void paintComponent(Graphics g){
            super.paintComponent(g);
            if(data!=null)ArrayScene.paint((Graphics2D)g,getWidth(),getHeight(),data,view());
        }
    };
    static JLabel tag(String s){var l=new JLabel(s);l.setForeground(INK);return l;}
    static JSlider slider(String name,int min,int max,int value){
        var s=new JSlider(min,max,value);s.setOpaque(false);
        s.getAccessibleContext().setAccessibleName(name);return s;
    }
    static JButton button(String s,Runnable command){
        var b=new JButton(s);b.addActionListener(e->command.run());return b;
    }
    static JPanel row(){var r=new JPanel(new FlowLayout(FlowLayout.CENTER,6,1));r.setOpaque(false);return r;}
    static void item(JPanel p,String s,JComponent x){
        var l=tag(s);l.setLabelFor(x);p.add(l);p.add(x);x.getAccessibleContext().setAccessibleName(s);
    }
    Plan selected(){return new Plan((Sample)a.getSelectedItem(),(Sample)b.getSelectedItem(),
            (int)start.getSelectedItem(),(int)bath.getSelectedItem(),(int)contact.getSelectedItem(),
            (int)mesh.getSelectedItem(),2,rule.getSelectedIndex()==1);}
    View view(){return movie>=0?reel.at(movie,24,data.plan().scale()*4):
            new View(time.getValue(),section.getValue()-1,field.getSelectedIndex(),yaw,tilt);}
    void refresh(){
        boolean available=data!=null;shot.setEnabled(work==null);
        boolean ready=available && selected().equals(data.plan()) && work==null;
        status.setText(work!=null?"Computing…":ready?"Recorded":available?"Draft · old run":"Set inputs");
        for(var j:new JComponent[]{play,demo,png,csv,time,section,field})j.setEnabled(ready);
        if(available){
            var v=view();
            var x=data.a().get(v.record());var y=data.b().get(v.record());var s=x.setup();
            int k=v.layer()*s.nx()*s.ny()+s.nx()*(s.ny()/2)+s.nx()/2;
            var i=x.state(k);var j=y.state(k);
            inspect.setText(f("Cell (%d, %d, %d)   /   A  %.2f °C  ·  %.2f%% solid      B  %.2f °C  ·  %.2f%% solid       Drag to orbit   ·   Home resets",
                s.nx()/2+1,s.ny()/2+1,v.layer()+1,i.temperatureC(),100*i.crystallineKg()/i.kg(),
                j.temperatureC(),100*j.crystallineKg()/j.kg()));
            viewport.repaint();
        }
    }
    void compute(){
        stop();
        if(work!=null){work.cancel(true);work=null;pending=null;run.setText("Calculate");refresh();return;}
        Plan p=selected();var draft=pending;pending=null;
        work=new SwingWorker<>(){
            protected Pair doInBackground(){return solve(p);}
            protected void done(){
                if(work!=this)return;
                work=null;run.setText("Calculate");
                try{
                    data=get();if(draft!=null)reel=draft;inside=true;section.setMaximum(4*p.scale());
                    section.setValue(p.scale());time.setValue(60);inside=false;refresh();
                }catch(Exception e){inside=false;refresh();status.setText("Failed · retry");}
            }
        };
        run.setText("Cancel");refresh();work.execute();
    }
    void stop(){timer.stop();movie=-1;play.setText("Play");demo.setText("18 s tour");}
    void toggle(){
        if(timer.isRunning()){stop();refresh();return;}
        marker=time.getValue()==60?0:time.getValue();time.setValue(marker);
        since=System.nanoTime();play.setText("Pause");timer.start();
    }
    void tour(){
        if(movie>=0){stop();refresh();return;}
        stop();movie=0;demo.setText("Stop tour");since=System.nanoTime();timer.start();advance();
    }
    void advance(){
        if(!timer.isRunning())return;
        double elapsed=(System.nanoTime()-since)*1e-9;
        inside=true;
        if(movie>=0){
            movie=Math.min(LENGTH-1,(int)(24*elapsed));
            var v=view();yaw=v.yaw();tilt=v.tilt();
            time.setValue(v.record());field.setSelectedIndex(v.field());section.setValue(v.layer()+1);
            if(movie==LENGTH-1)stop();
        }else{
            time.setValue(Math.min(60,marker+(int)(elapsed*1.2)));
            if(time.getValue()==60)stop();
        }
        inside=false;refresh();
    }
    void save(boolean picture){
        stop();
        var chooser=new JFileChooser();
        if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        var name=chooser.getSelectedFile().toString();String ext=picture?".png":".csv";
        Path dest=Path.of(name.endsWith(ext)?name:name+ext);
        var pair=data;var pose=view();
        try{
            var tmp=Files.createTempFile(dest.toAbsolutePath().getParent(),"fat-lab-",".part");
            try{
                if(picture){
                    if(!ImageIO.write(capture(pair,pose),"PNG",tmp.toFile()))throw new IOException("Missing PNG writer");
                }else try(var w=new PrintWriter(Files.newBufferedWriter(tmp))){Comparison.write(pair,w);}
                Files.createLink(dest,tmp);
            }finally{Files.deleteIfExists(tmp);}
        }catch(Exception ex){JOptionPane.showMessageDialog(this,"Choose a new local filename on a volume supporting hard links.\n"+ex);}
    }
    static final String GUIDE="""
            Compare anhydrous milk fat (AMF) and a milk-fat stearin sample (AMF41).
            Choose the same bath for both. Calculate, then play or scrub the 10 s records.
            Play runs at 12×. The original tour runs at 48× and holds. Use Shot to edit.
            The dashed box outlines omitted layers. Drag or use arrow keys on the view.
            All colours show calculated values. Numerical readout uses the centre-side cell.
            Mesh 1, 2 and 3 use 4, 2 and 1.33 mm cubic compartments. No liquid transfer.

            Solid content follows four pNMR anchors. DSC allocates transition heat
            from a different preparation. Uniform uses constant heat per changed mass.
            The two readings are proxies, with common assumed bulk properties and
            an uneven contact patch. Neither is validated for this heating schedule.
            No whole butter, free surface, softening, drainage or food safety model.
            Gerlei et al. (2024) · doi:10.3390/foods13203305 · CC BY 4.0
            AI-assisted research. CSV contains inputs and both whole-sample histories.
            """;
    FatLab(){
        setLayout(new BorderLayout());setBackground(B);
        b.setSelectedIndex(1);bath.setSelectedIndex(2);contact.setSelectedIndex(1);mesh.setSelectedIndex(1);
        var top=row();item(top,"A",a);item(top,"B",b);item(top,"Start °C",start);item(top,"Bath °C",bath);
        item(top,"Contact",contact);item(top,"Mesh",mesh);item(top,"Heat",rule);top.add(run);
        top.add(button("Guide",()->{stop();JOptionPane.showMessageDialog(this,GUIDE);}));
        add(top,BorderLayout.NORTH);
        viewport.setBackground(B);viewport.setFocusable(true);
        viewport.getAccessibleContext().setAccessibleName("Matched fixed arrays. Drag or use arrows to orbit.");
        add(viewport);
        var bottom=new JPanel(new BorderLayout());bottom.setOpaque(false);
        var mid=row();mid.add(status);mid.add(button("Start",()->{stop();time.setValue(0);refresh();}));
        mid.add(play);mid.add(demo);mid.add(shot);mid.add(png);mid.add(csv);item(mid,"Field",field);item(mid,"Layer",section);
        var lower=row();lower.add(inspect);bottom.add(mid,BorderLayout.NORTH);bottom.add(time);bottom.add(lower,BorderLayout.SOUTH);
        add(bottom,BorderLayout.SOUTH);
        for(var control:new JComboBox<?>[]{a,b,start,bath,contact,mesh,rule,field})
            control.addActionListener(e->{if(!inside){stop();refresh();}});
        for(var s:new JSlider[]{time,section})s.addChangeListener(e->{if(!inside){stop();refresh();}});
        var mouse=new MouseAdapter(){
            int x,y;
            public void mousePressed(MouseEvent e){viewport.requestFocusInWindow();stop();x=e.getX();y=e.getY();}
            public void mouseDragged(MouseEvent e){
                yaw=(yaw+e.getX()-x)%360;tilt=Math.clamp(tilt+e.getY()-y,12,80);
                x=e.getX();y=e.getY();refresh();
            }
        };
        viewport.addMouseListener(mouse);viewport.addMouseMotionListener(mouse);
        viewport.addKeyListener(new KeyAdapter(){
            public void keyPressed(KeyEvent e){
                stop();
                switch(e.getKeyCode()){
                    case KeyEvent.VK_HOME->{yaw=26;tilt=29;}
                    case KeyEvent.VK_RIGHT->yaw+=5;
                    case KeyEvent.VK_LEFT->yaw-=5;
                    case KeyEvent.VK_UP->tilt=Math.min(80,tilt+4);
                    case KeyEvent.VK_DOWN->tilt=Math.max(12,tilt-4);
                    default->{return;}
                }
                refresh();
            }
        });
        compute();
    }
    public static void close(){
        if(active!=null)active.dispose();
    }
    public static void open(){
        if(active!=null&&active.isDisplayable()){active.toFront();return;}
        var desk=new FatLab();
        var frame=new JFrame("Gastronomica    /    Comparative fat laboratory    ·    Experimental");
        active=frame;
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);frame.setContentPane(desk);
        frame.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){
            desk.stop();if(desk.work!=null){desk.work.cancel(true);desk.work=null;}
            if(active==frame)active=null;
        }});
        frame.pack();
        var area=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setMinimumSize(new Dimension(Math.min(frame.getWidth()+32,area.width),Math.min(590,area.height)));
        frame.setSize(Math.min(1330,area.width),Math.min(890,area.height));
        frame.setLocationRelativeTo(null);frame.setVisible(true);
    }
    public static void main(String[] args){SwingUtilities.invokeLater(FatLab::open);}
}
