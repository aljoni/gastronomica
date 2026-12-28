package org.gastronomica.research.desktop;

import static org.gastronomica.research.desktop.Theme.*;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import java.util.List;
import java.util.concurrent.CancellationException;
import org.gastronomica.DrainageGrid;
import org.gastronomica.DrainageGrid.*;
import org.gastronomica.research.Joint;

/** Standalone Lipids III live fixture and sampled scientific display. */
@SuppressWarnings("serial") // Swing components are never serialised.
public final class LipidDesk {
    record Sample(Account totals, Cell[] cells){}
    record History(String id, Sample[] samples){}
    static History compute(String id){
        var plan=Joint.plan(id);
        var run=plan.build(1,2).begin();
        Sample[] history=new Sample[181];
        for(int i=0;i<=180;i++){
            if(Thread.currentThread().isInterrupted())throw new CancellationException();
            if(i!=0)run.advance(plan.drive(60*(i-1)),30);
            Cell[] field=new Cell[run.cells()];
            for(int j=0;j<field.length;j++)field[j]=run.cell(j);
            var a=run.account();
            if(!(Math.abs(a.energyResidualJ())<1e-5 && Math.abs(a.oilResidualKg())<1e-11 &&
                 Math.abs(a.waterResidualKg())<1e-11 && Math.abs(a.mechanicalResidualJ())<1e-10))
                throw new ArithmeticException("Conservation check failed at "+clock(a.timeS()));
            history[i]=new Sample(a,field);
        }
        return new History(id,history);
    }

    final JPanel root=panel(new BorderLayout(10,10),BG,15,19);
    final JComboBox<String> cases=choice(Joint.CASES);
    final JComboBox<String> field=choice(List.of("Temperature","Crystalline lipid","Retained liquid","Mobile oil","Delivered oil","Water in tissue","Composition"));
    final JSlider time=new JSlider(0,180,90),cut=new JSlider(0,7,3);
    final JLabel elapsed=label("",16,INK,true), status=label("",13,COOL,false), section=label("",13,INK,true);
    final Btn play=new Btn("Play","Advance through computed one-minute samples").primary();
    final Btn mesh=new Btn("Grid on","Toggle numerical boundaries");
    final Btn rewind=new Btn("Start","Seek to time zero");
    final Timer timer=new Timer(100,e->tick());
    final Canvas plot=new Canvas();
    History history;
    SwingWorker<History,Void> worker;
    boolean grid=true;
    int x=5,z=3;
    JFrame frame;
    LipidDesk(){
        var head=panel(new BorderLayout(6,10),BG,0,0);
        var title=panel(new BorderLayout(),BG,0,0);
        title.add(label("GASTRONOMICA    /    LIPIDS   III      +      RESEARCH",13,COOL,true));
        head.add(title,BorderLayout.NORTH);
        var choices=panel(new FlowLayout(FlowLayout.LEFT,10,6),PANEL,1,2);
        choices.add(label("Fixture",13,SUB,true)); choices.add(cases);
        choices.add(label("Field",13,SUB,true)); choices.add(field);
        choices.add(mesh);choices.add(section);
        cut.setPreferredSize(new Dimension(135,28));cut.setBackground(PANEL);cut.setOpaque(false);
        choices.add(cut);
        head.add(choices);
        head.add(status,BorderLayout.SOUTH);
        root.add(head,BorderLayout.NORTH);
        root.add(plot);
        var foot=panel(new BorderLayout(10,8),BG,0,0);
        var tools=panel(new FlowLayout(FlowLayout.LEFT,6,0),BG,0,0);
        tools.add(play);tools.add(rewind);tools.add(elapsed);elapsed.setPreferredSize(new Dimension(92,30));
        time.setOpaque(false);time.setBackground(BG);
        foot.add(tools,BorderLayout.WEST);foot.add(time);
        foot.add(label("3 h",13,INK,true),BorderLayout.EAST);
        foot.add(label("Conditional predictions   /   3D conduction, fixed support, assumed drains. No tissue flow between cells or physical validation.",12,SUB,false),BorderLayout.SOUTH);
        root.add(foot,BorderLayout.SOUTH);
        play.addActionListener(e->{
            if(timer.isRunning())stop();
            else if(history!=null){
                if(time.getValue()==180)time.setValue(0);
                timer.start();play.setText("Pause");
            }
        });
        time.addChangeListener(e->{
            if(time.getValueIsAdjusting())stop();
            elapsed.setText(clock(time.getValue()*60));
            plot.repaint();
        });
        rewind.addActionListener(e->{stop();time.setValue(0);});
        mesh.addActionListener(e->{grid=!grid;mesh.setText(grid?"Grid on":"Grid off");plot.repaint();});
        field.addActionListener(e->plot.repaint());
        cut.addChangeListener(e->refresh());
        cases.addActionListener(e->load());
        refresh();
    }
    void tick(){
        if(time.getValue()<180)time.setValue(time.getValue()+1);
        if(time.getValue()>=180)stop();
    }
    void stop(){timer.stop();play.setText("Play");}
    void refresh(){
        elapsed.setText(clock(time.getValue()*60));
        section.setText("Y plane  "+(cut.getValue()+1)+" / 8");
        plot.repaint();
    }
    void ready(History h){
        history=h;
        var p=Joint.plan(h.id);
        status.setText(fmt("120 × 80 × 80 mm   ·   768 cells   ·   Δt 2 s   ·   Air %s   ·   %s   ·   Access %.2g/s from %.0f min   ·   Bleed %.2g/s",
                p.earlyAir()==90?"90 °C":"60 → 90 °C at 1 h",p.plateCapacity()>0?"Plate 1200 J/K":"Plate fixed at 90 °C",p.access(),p.waitS()/60,p.bleed()));
        play.setEnabled(true);time.setEnabled(true);refresh();
    }
    void load(){
        String id=(String)cases.getSelectedItem();
        if(worker!=null)worker.cancel(true);
        stop();history=null;play.setEnabled(false);time.setEnabled(false);
        status.setText("Computing "+id+" with Core…");plot.repaint();
        worker=new SwingWorker<>(){
            @Override protected History doInBackground(){return compute(id);}
            @Override protected void done(){
                if(worker!=this || isCancelled())return;
                try{ready(get());}catch(Exception failure){status.setText("Rejected · "+failure.getMessage());}
            }
        };
        worker.execute();
    }
    void show(){
        frame=new JFrame("Gastronomica    /    Lipids III    ·    Research");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter(){
            @Override public void windowClosed(WindowEvent e){stop();if(worker!=null)worker.cancel(true);}
        });
        frame.setContentPane(root);
        frame.setMinimumSize(new Dimension(990,690));frame.setSize(1170,780);
        frame.setLocationRelativeTo(null);frame.setVisible(true);load();
    }

    static final Color[] RAMP={c(0x245a79),c(0x3c998f),c(0xf2df9a),c(0xe99052),c(0xa84240)};
    static Color shade(double value){
        double q=Math.clamp(value,0,1)*4;
        int i=Math.min((int)q,3);
        Color a=RAMP[i],b=RAMP[i+1];
        double t=q-i;
        return new Color((int)(a.getRed()*(1-t)+b.getRed()*t),
                (int)(a.getGreen()*(1-t)+b.getGreen()*t),(int)(a.getBlue()*(1-t)+b.getBlue()*t));
    }
    final class Canvas extends JComponent {
        int left,bottom,pitch,trace,width;
        Canvas(){
            var pointer=new MouseAdapter(){
                @Override public void mousePressed(MouseEvent e){pick(e);}
                @Override public void mouseDragged(MouseEvent e){pick(e);}
            };
            addMouseListener(pointer);addMouseMotionListener(pointer);
        }
        void pick(MouseEvent e){
            int a=e.getX()-left,b=bottom-e.getY()-1;
            if(pitch>0 && a>=0 && b>=0 && a<12*pitch && b<8*pitch){
                x=a/pitch;z=b/pitch;repaint();
            }else if(a>=0 && a<=width && width>0 && e.getY()>=trace && e.getY()<=trace+78){
                stop();time.setValue((int)Math.round(180.*a/width));
            }
        }
        double normalized(Cell c){
            return switch(field.getSelectedIndex()){
                case 0->(c.temperatureC()-10)/80;
                case 1->c.solidKg()/.00045;
                case 2->c.trappedKg()/.00075;
                case 3->c.mobileKg()/.00075;
                case 4->c.delivered().oilKg()/.00075;
                case 5->c.waterKg()/.00075;
                default->c.delivered().origin().equals("lean")?.12:.69;
            };
        }
        void text(Graphics2D g,String s,int px,int py,int size,Color color,boolean bold){
            g.setFont(font(size,bold));g.setColor(color);g.drawString(s,px,py);
        }
        @Override protected void paintComponent(Graphics gr){
            var g=quality(gr);
            try{
                int w=getWidth(),h=getHeight();
                g.setColor(PANEL);g.fillRoundRect(0,0,w,h,18,18);
                if(history==null){text(g,"Awaiting a complete, verified trajectory",24,50,17,SUB,false);return;}
                int minute=time.getValue(),y=cut.getValue();
                var f=history.samples[minute];var a=f.totals;
                int right=w-315;
                left=28;trace=h-99;width=right-left-26;
                pitch=Math.min((right-210)/12,(trace-135)/8);bottom=74+8*pitch;
                text(g,"SECTION    /    XZ       ·       Y = "+(5+10*y)+" mm",left,31,13,COOL,true);
                text(g,"Select a cell to trace its contribution",left,54,13,SUB,false);
                for(int i=0;i<12;i++)for(int j=0;j<8;j++){
                    Cell v=f.cells[i+12*y+96*j];
                    g.setColor(shade(normalized(v)));g.fillRect(left+i*pitch,bottom-(j+1)*pitch,pitch-(grid?1:0),pitch-(grid?1:0));
                }
                int px=left+x*pitch,py=bottom-(z+1)*pitch;
                g.setStroke(new BasicStroke(2));g.setColor(Color.BLACK);g.drawRect(px+1,py+1,pitch-4,pitch-4);
                g.setColor(Color.WHITE);g.drawRect(px+3,py+3,pitch-8,pitch-8);
                String key=switch(field.getSelectedIndex()){
                    case 0 -> "10 – 90 °C";
                    case 1 -> "0 – 450 mg";
                    case 6 -> "Lean  /  fat-rich";
                    default -> "0 – 750 mg";
                };
                for(int i=0;i<115;i++){
                    g.setColor(shade(field.getSelectedIndex()==6?(i<57?.12:.69):i/114.));
                    g.drawLine(left+i,bottom+12,left+i,bottom+22);
                }
                text(g,key,left+126,bottom+22,13,INK,true);
                int j=left+12*pitch+27;
                text(g,"EXPERIMENT",j,84,12,SUB,true);
                String[] names={"Centre","Plate","Oil caught","Water out"};
                String[] values={fmt("%.2f °C",a.centerC()),fmt("%.2f °C",a.plateC()),
                        fmt("%.3f g",a.oilOutKg()*1000),fmt("%.3f g",a.waterOutKg()*1000)};
                for(int i=0;i<4;i++){
                    text(g,names[i],j,112+51*i,13,SUB,false);
                    text(g,values[i],j,135+51*i,19,i==2?COOL:INK,true);
                }
                g.setColor(GRID);g.drawLine(right,22,right,h-20);
                int p=right+22;
                Cell v=f.cells[x+12*y+96*z];var d=v.delivered();
                text(g,"ORIGIN   /   "+d.origin().toUpperCase(java.util.Locale.ROOT),p,31,13,COOL,true);
                text(g,fmt("Cell %d   ·   (%d, %d, %d) mm",d.source(),5+10*x,5+10*y,5+10*z),p,57,15,INK,true);
                String[] titles={"Local temperature","Crystalline lipid","Trapped liquid","Mobile oil","Delivered oil","Retained water","Delivered water"};
                double[] numbers={v.temperatureC(),v.solidKg()*1e6,v.trappedKg()*1e6,v.mobileKg()*1e6,d.oilKg()*1e6,v.waterKg()*1e6,d.waterKg()*1e6};
                for(int i=0;i<titles.length;i++){
                    text(g,titles[i],p,98+34*i,13,SUB,false);
                    text(g,fmt("%.3f %s",numbers[i],i==0?"°C":"mg"),p+155,98+34*i,14,i==4?WARM:INK,true);
                }
                text(g,"BALANCE RESIDUALS",p,336,12,COOL,true);
                text(g,fmt("Energy   %+.2e J",a.energyResidualJ()),p,364,14,INK,false);
                text(g,fmt("Lipid       %+.2e kg",a.oilResidualKg()),p,387,14,INK,false);
                text(g,fmt("Water     %+.2e kg",a.waterResidualKg()),p,410,14,INK,false);
                text(g,"COLLECTED OIL    /    0–60 g",left,trace-9,12,COOL,true);
                text(g,"0 – 180 min   ·   click to seek",right-226,trace-9,12,SUB,false);
                g.setColor(GRID);g.drawLine(left,trace+74,left+width,trace+74);
                g.setColor(COOL);
                for(int i=0;i<180;i++){
                    double r=history.samples[i].totals.oilOutKg(),s=history.samples[i+1].totals.oilOutKg();
                    g.drawLine(left+i*width/180,trace+74-(int)(r/.06*74),left+(i+1)*width/180,trace+74-(int)(s/.06*74));
                }
                g.setColor(WARM);g.drawLine(left+minute*width/180,trace,left+minute*width/180,trace+74);
            }finally{g.dispose();}
        }
    }
    public static void main(String[] args)throws Exception{
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeLater(()->new LipidDesk().show());
    }
}
