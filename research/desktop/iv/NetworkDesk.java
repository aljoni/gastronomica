package org.gastronomica.research.desktop;

import static org.gastronomica.research.desktop.Theme.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.GZIPInputStream;
import javax.swing.*;

/** Read-only playback of complete Lipids IV research records. No solver lives in this desk. */
@SuppressWarnings("serial") // Swing components are never serialised.
public final class NetworkDesk {
    static final int END=10800, INTERVAL=60, STEPS=1+END/INTERVAL, CELLS=12*8*8, TRAY=12*8;
    static final List<String> CASES=List.of("marbled","blocked","cap","base");
    static final String[] FILES={"network.csv","network-totals.csv","film.csv"};
    static final String[] HEADERS={
        "id,time_s,x,y,z,region,T_C,retained_mg,mobile_mg,p_Pa,fx_mg_s,fy_mg_s,fz_mg_s,west_mg,east_mg",
        "id,time_s,mean_C,plate_C,retained_g,mobile_g,storedW_g,storedE_g,west_g,east_g,pressureW_Pa,pressureE_Pa,residual_J",
        "time_s,x,y,depth_mm,oil_C,plate_C,starter_g,w0s0_g,w0s1_g,w1s0_g,w1s1_g"
    };
    static final List<String> FIELDS=List.of("Temperature","Retained oil","Mobile oil","Pressure","Flow · +X","Flow · +Y","Flow · +Z","To West","To East","Original region");
    static final String[] UNITS={"°C","mg","mg","Pa","mg/s","mg/s","mg/s","mg","mg","class"};
    static final List<String> TOTALS=List.of("Mean temperature","Plate temperature","Retained mass","Mobile mass","West storage","East storage","West delivered","East delivered","West pressure","East pressure","Energy residual");
    static final String[] TOTAL_UNITS={"°C","°C","g","g","g","g","g","g","Pa","Pa","J"};
    static final List<String> FILM=List.of("Depth","Oil temperature","Plate temperature","Initial oil","West background","West deposit","East background","East deposit");
    static final String[] FILM_UNITS={"mm","°C","°C","mg","mg","mg","mg","mg"};

    static final class Span {
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        void add(double value){min=Math.min(min,value);max=Math.max(max,value);}
        void signed(){max=Math.max(Math.abs(min),Math.abs(max));min=-max;}
        double unit(double value){return min==max?.5:(value-min)/(max-min);}
    }
    static final class Tape {
        final int size;
        final double[][] values;
        final Span[] spans;
        Tape(int size,int fields){this.size=size;values=new double[fields][STEPS*size];spans=new Span[fields];}
        Span bounds(int field){
            if(spans[field]==null){
                var span=new Span();
                for(double value:values[field])span.add(value);
                spans[field]=span;
            }
            return spans[field];
        }
        double at(int field,int t,int i){return values[field][t*size+i];}
        void load(int step,int i,String[] row,int offset,int count,int scaleFrom){
            int index=step*size+i;
            for(int f=0;f<count;f++){
                double value=Double.parseDouble(row[offset+f])*(f>=scaleFrom?1000:1);
                require(Double.isFinite(value),"Non-finite cell");
                values[f][index]=value;
            }
        }
    }
    static void require(boolean ok,String why){if(!ok)throw new IllegalArgumentException(why);}
    static int integer(String text,int exclusive){
        double v=Double.parseDouble(text);
        require(v>=0&&v<exclusive&&(int)v==v,"Missing or invalid coordinate");
        return (int)v;
    }
    static final class Archive {
        final Tape[] grids=new Tape[CASES.size()], totals=new Tape[CASES.size()];
        final Tape film=new Tape(TRAY,FILM.size());
        double discrepancy;
        Archive(Path dir)throws Exception{
            for(int i=0;i<grids.length;i++){grids[i]=new Tape(CELLS,FIELDS.size());totals[i]=new Tape(1,TOTALS.size());}
            for(int k=0;k<FILES.length;k++)read(dir,k);
            audit();
        }
        // SHA-256 of decompressed scientific records. Independent of the local data directory.
        static final String[] EXPECTED={
            "9580030293f8baea1709fcb4227669200e48272d295a0246d9f9c5323ae34f66",
            "3fabc6278c6eb39b3be6f672fc4dd2b5062e9cdd2628cc3bedd7ff588e78ea78",
            "1dce94cd357e1632d2ed15cac0283eb16415a7743837b0c3f53b2a6b7fe1b25c"
        };
        void read(Path dir,int k)throws Exception{
            String name=FILES[k];
            var digest=MessageDigest.getInstance("SHA-256");
            int size=switch(k){case 0->CELLS;case 1->1;default->TRAY;};
            int perCase=size*STEPS,columns=HEADERS[k].split(",").length,rows=0;
            boolean[] seen=new boolean[perCase*(k==2?1:CASES.size())];
            String pathName=k==0?name+".gz":name;
            Path file=dir.resolve(pathName);
            require(Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS),"Missing data file "+pathName);
            try(var raw=Files.newInputStream(file);
                var data=k==0?new GZIPInputStream(raw):raw;
                var in=new BufferedReader(new InputStreamReader(
                    new DigestInputStream(data,digest),StandardCharsets.US_ASCII))){
                require(HEADERS[k].equals(in.readLine()),"Unexpected header in "+name);
                for(String line;(line=in.readLine())!=null;){
                    String[] row=line.split(",",-1);
                    require(row.length==columns,"Incomplete row");
                    int step=integer(row[k==2?0:1],END+1);
                    require(step%INTERVAL==0,"Unexpected sample clock");step/=INTERVAL;
                    int id=k==2?0:CASES.indexOf(row[0]);
                    require(id>=0,"Unknown specimen");
                    int i=0;
                    if(k==0){
                        i=integer(row[2],12)+12*integer(row[3],8)+96*integer(row[4],8);
                        grids[id].load(step,i,row,6,9,9);
                        grids[id].values[9][step*CELLS+i]=integer(row[5],2);
                    }else if(k==1){
                        totals[id].load(step,i,row,2,11,11);
                    }else{
                        i=integer(row[1],12)+12*integer(row[2],8);
                        film.load(step,i,row,3,8,3);
                    }
                    int slot=id*perCase+step*size+i;
                    require(!seen[slot],"Duplicate sample");seen[slot]=true;rows++;
                }
            }
            require(rows==seen.length,"Missing samples in "+name);
            require(EXPECTED[k].equals(HexFormat.of().formatHex(digest.digest())),"SHA-256 mismatch for "+name);
        }
        void match(double a,double b,String label){
            discrepancy=Math.max(discrepancy,Math.abs(a-b));
            require(Math.abs(a-b)<=1e-4,"Mismatch in "+label+" ("+a+" vs "+b+" mg)");
        }
        void audit(){
            for(int c=0;c<grids.length;c++)for(int t=0;t<STEPS;t++){
                var grid=grids[c];
                for(int f=1;f<=2;f++){
                    double sum=0;
                    for(int i=0;i<CELLS;i++)sum+=grid.at(f,t,i);
                    match(sum,totals[c].at(f+1,t,0)*1000,"stock "+f+" at minute "+t);
                }
                for(int well=0;well<2;well++){
                    double[] byRegion=new double[2];
                    for(int i=0;i<CELLS;i++){
                        int region=(int)grid.at(9,0,i);
                        require(region==grid.at(9,t,i),"Changing source labels");
                        double mass=grid.at(7+well,t,i);
                        require(mass>=0&&grid.at(1,t,i)>=0&&grid.at(2,t,i)>=0,"Negative oil");
                        byRegion[region]+=mass;
                    }
                    match(byRegion[0]+byRegion[1],totals[c].at(6+well,t,0)*1000,"well "+well+" at minute "+t);
                    if(c==0)for(int r=0;r<2;r++){
                        double sum=0;
                        for(int j=0;j<TRAY;j++)sum+=film.at(4+2*well+r,t,j);
                        match(sum,byRegion[r],"tray, well "+well+" region "+r+" at minute "+t);
                    }
                }
            }
        }
    }
    final Archive archive;
    final JPanel root=panel(new BorderLayout(10,10),BG,13,16);
    final JComboBox<String> a=choice(CASES),b=choice(CASES),fields=choice(FIELDS),surface=choice(FILM);
    final JComboBox<String> axis=choice(List.of("XZ","YZ","XY")),metric=choice(
        java.util.stream.Stream.concat(java.util.stream.Stream.of("Local field"),TOTALS.stream()).toList());
    final Btn grid=new Btn("Grid on","Toggle cell edges");
    final Btn west=new Btn("West","Highlight original cells by cumulative oil sent to West");
    final Btn east=new Btn("East","Highlight original cells by cumulative oil sent to East");
    final Btn projection=new Btn("Flat slice","Switch between cut volume and flat section");
    final Btn pan=new Btn("Receiving tray","Show the level prewetted tray driven by marbled");
    final Btn swap=new Btn("⇄","Exchange the two specimens");
    final JLabel planeLabel=label("",13,INK,true),note=label("",12,SUB,false);
    final JSlider plane=new JSlider(0,7,3);
    final JPanel modes=new JPanel(new CardLayout());
    final View view=new View();
    final int[] point={5,3,3}, trayPoint={4,3};
    static final int[][] AXES={{0,2,1},{1,2,0},{0,1,2}};
    static final int[] N={12,8,8};
    boolean tray,mesh=true,volume=true,changing;
    static String axisName(int n){return "XYZ".substring(n,n+1);}
    int[] axes(){return tray?AXES[2]:AXES[axis.getSelectedIndex()];}
    int index(){return tray?trayPoint[0]+12*trayPoint[1]:point[0]+12*point[1]+96*point[2];}
    int selected(int slot){return (slot==0?a:b).getSelectedIndex();}
    int field(){return (tray?surface:fields).getSelectedIndex();}
    String unit(){return tray?FILM_UNITS[field()]:UNITS[field()];}
    Tape tape(int slot){return tray?archive.film:archive.grids[selected(slot)];}
    Tape bulk(int slot){return archive.totals[selected(slot)];}
    JPanel row(){return panel(new FlowLayout(FlowLayout.LEFT,8,2),PANEL,1,2);}
    static <T extends JComponent> T sized(T c,int w){c.setPreferredSize(new Dimension(w,30));return c;}

    NetworkDesk(Archive archive){
        this.archive=archive;
        var head=panel(new BorderLayout(8,8),BG,0,0);
        var banner=panel(new BorderLayout(0,0),BG,0,0);
        banner.add(label("GASTRONOMICA    /    LIPIDS  IV      +      RESEARCH",14,COOL,true));
        var buttons=panel(new FlowLayout(FlowLayout.RIGHT,8,0),BG,0,0);
        buttons.add(pan);banner.add(buttons,BorderLayout.EAST);
        head.add(banner,BorderLayout.NORTH);
        var specimen=row();b.setSelectedIndex(1);fields.setSelectedIndex(3);
        specimen.add(label(" A",14,COOL,true));specimen.add(sized(a,112));specimen.add(swap);
        specimen.add(label("B",14,WARM,true));specimen.add(sized(b,112));
        specimen.add(label("Field",13,SUB,true));specimen.add(sized(fields,174));
        specimen.add(label("Origins",13,SUB,true));specimen.add(west);specimen.add(east);
        specimen.add(sized(projection,106));specimen.add(grid);
        modes.add(specimen,"specimen");
        var film=row();film.add(label(" Marbled   /   downstream only",14,COOL,true));
        film.add(label("Field",13,SUB,true));film.add(sized(surface,202));
        film.add(label("240 × 160 mm    /    20 mm pitch    /    0.15 mm initial oil    /    deliveries every minute",13,INK,false));
        modes.add(film,"tray");
        head.add(modes);root.add(head,BorderLayout.NORTH);
        root.add(view);
        var bottom=panel(new BorderLayout(8,8),BG,0,0);
        var settings=panel(new BorderLayout(8,0),BG,0,0);
        var slice=panel(new FlowLayout(FlowLayout.LEFT,6,0),BG,0,0);
        slice.add(label("Slice",13,SUB,true));slice.add(sized(axis,68));
        planeLabel.setPreferredSize(new Dimension(109,27));slice.add(planeLabel);
        plane.setToolTipText("Position of the section through both specimens");plane.setOpaque(false);
        settings.add(slice,BorderLayout.WEST);settings.add(plane);
        var options=panel(new FlowLayout(FlowLayout.RIGHT,6,0),BG,0,0);
        options.add(label("History",13,SUB,true));options.add(sized(metric,206));
        var sliceOrTray=new JPanel(new CardLayout());
        sliceOrTray.add(settings,"specimen");
        var traySettings=panel(new BorderLayout(),BG,0,0);
        traySettings.add(label("Prewetted tray   ·   2D gravity spreading, depth averaged   ·   Separate oil and plate temperatures   ·   No thermal feedback to specimen",13,COOL,false));
        sliceOrTray.add(traySettings,"tray");settings.add(options,BorderLayout.EAST);
        bottom.add(sliceOrTray,BorderLayout.NORTH);bottom.add(controls());
        bottom.add(note,BorderLayout.SOUTH);root.add(bottom,BorderLayout.SOUTH);
        for(var m:List.of(a,b,fields,surface,metric))m.addActionListener(e->refresh());
        projection.addActionListener(e->{volume=!volume;projection.setText(volume?"Flat slice":"Cut block");view.repaint();});
        grid.addActionListener(e->{mesh=!mesh;grid.setText(mesh?"Grid on":"Grid off");view.repaint();});
        west.addActionListener(e->fields.setSelectedIndex(7));east.addActionListener(e->fields.setSelectedIndex(8));
        swap.addActionListener(e->{int old=selected(0);a.setSelectedIndex(selected(1));b.setSelectedIndex(old);});
        pan.addActionListener(e->{
            tray=!tray;
            pan.setText(tray?"Back to specimens":"Receiving tray");
            pan.setToolTipText(tray?"Return to the same recorded minute":"Show the downstream marbled tray");
            for(var p:List.of(modes,sliceOrTray))((CardLayout)p.getLayout()).show(p,tray?"tray":"specimen");
            refresh();
        });
        plane.addChangeListener(e->{if(!changing){point[axes()[2]]=plane.getValue();refresh();}});
        axis.addActionListener(e->{
            changing=true;int normal=axes()[2];plane.setMaximum(N[normal]-1);plane.setValue(point[normal]);changing=false;refresh();
        });
        refresh();
    }
    void refresh(){
        if(!tray){
            int normal=axes()[2];planeLabel.setText(fmt("%s = %d mm",axisName(normal),5+point[normal]*10));
        }
        note.setText("REPLAY   /   60 s samples   ·   Conditional research predictions   ·   "+(tray?
             "Source classes show fractional mixing only. No individual paths or wetting front.":
             "Fixed support, hypothetical pathways. Temperatures and transfers have no physical validation."));
        view.repaint();
    }
    // Read-only, monotonic replay of the last completed sample. Absolute elapsed
    // time selects frames even after a delayed event-dispatch cycle.
    static final int[] SPEEDS={1,12,60,300,600,1200};
    final JComboBox<String> speed=choice(List.of("1×","12×","60×","300×","600×","1200×"));
    final JSlider cursor=new JSlider(0,END,5400);
    final JLabel now=label("",15,INK,true), sample=label("",13,SUB,false);
    final Btn play=new Btn("Play","Play or pause the recorded history (space)").primary();
    final Btn reset=new Btn("Start","Return to the first sample");
    final Btn back=new Btn("− 1 min","Previous sample");
    final Btn next=new Btn("+ 1 min","Next sample");
    final Timer clockTimer=new Timer(33,e->tick(System.nanoTime()));
    long anchorNanos;
    double seconds=5400,startS;
    int rate=600;
    boolean internal;
    int step(){return cursor.getValue()/INTERVAL;}
    void setCursor(int t){
        internal=true;
        try{cursor.setValue(t);}finally{internal=false;}
    }
    void updateTime(){
        now.setText(clock(cursor.getValue()));
        sample.setText("Sample   "+clock(step()*INTERVAL));
        view.repaint();
    }
    void seek(int t){stop();seconds=Math.clamp(t,0,END);setCursor((int)seconds);}
    void start(long nanos){
        if(seconds>=END)seek(0);
        anchorNanos=nanos;startS=seconds;clockTimer.start();play.setText("Pause");
    }
    void tick(long nanos){
        if(!clockTimer.isRunning())return;
        long elapsed=nanos-anchorNanos;
        if(elapsed<0)return;
        seconds=Math.min(END,startS+elapsed*(double)rate/1e9);
        setCursor((int)Math.floor(seconds));
        if(seconds>=END)stop();
    }
    void stop(){clockTimer.stop();play.setText("Play");}
    JPanel controls(){
        var p=panel(new BorderLayout(12,0),BG,0,0);
        var buttons=panel(new FlowLayout(FlowLayout.LEFT,5,0),BG,0,0);
        play.setPreferredSize(new Dimension(79,30));
        speed.setPreferredSize(new Dimension(110,30));speed.setSelectedIndex(4);
        speed.setToolTipText("Replay speed in simulated seconds per real second");
        now.setPreferredSize(new Dimension(84,29));
        for(var widget:List.of(play,speed,reset,back,next,now))buttons.add(widget);
        cursor.setOpaque(false);cursor.setToolTipText("Playback cursor · the last completed sample stays visible");
        p.add(buttons,BorderLayout.WEST);p.add(cursor);p.add(sample,BorderLayout.EAST);
        cursor.addChangeListener(e->{if(!internal){stop();seconds=cursor.getValue();}updateTime();});
        play.addActionListener(e->{
            if(clockTimer.isRunning()){tick(System.nanoTime());stop();}
            else start(System.nanoTime());
        });
        reset.addActionListener(e->seek(0));
        back.addActionListener(e->seek(((cursor.getValue()-1)/INTERVAL)*INTERVAL));
        next.addActionListener(e->seek((step()+1)*INTERVAL));
        speed.addActionListener(e->{long at=System.nanoTime();tick(at);startS=seconds;anchorNanos=at;rate=SPEEDS[speed.getSelectedIndex()];});
        root.registerKeyboardAction(e->play.doClick(0),KeyStroke.getKeyStroke(KeyEvent.VK_SPACE,0),
                    JComponent.WHEN_IN_FOCUSED_WINDOW);
        updateTime();
        return p;
    }

    JFrame frame;
    void show(){
        frame=new JFrame("Gastronomica   /   Lipids IV   ·   Recorded predictions");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){stop();}});
        var bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int w=Math.min(1300,bounds.width-24), h=Math.min(858,bounds.height-22);
        if(w<1080 || h<750){
            root.setPreferredSize(new Dimension(Math.max(w-24,1070),Math.max(h-50,720)));
            frame.setContentPane(new JScrollPane(root));
        }else{
            frame.setContentPane(root);frame.setMinimumSize(new Dimension(1080,750));
        }
        frame.setSize(w,h);frame.setLocationRelativeTo(null);frame.setVisible(true);
    }

    static final Color[] HEAT={c(0x214473),c(0x309caa),c(0xa9deb8),c(0xffd976),c(0xe25434)};
    static final Color[] MASS={c(0x202e45),c(0x226683),c(0x39bcb1),c(0xf4e479),c(0xf0833f)};
    static final Color[] SIGNED={c(0x21acdb),c(0x287da1),c(0x29313b),c(0xd57338),c(0xffcf68)};
    static Color shade(double t,Color[] map){
        double u=Math.clamp(t,0,1)*(map.length-1);
        int i=Math.min((int)u,map.length-2);
        Color m=map[i],n=map[i+1];double q=u-i;
        return new Color((int)((1-q)*m.getRed()+q*n.getRed()),(int)((1-q)*m.getGreen()+q*n.getGreen()),(int)((1-q)*m.getBlue()+q*n.getBlue()));
    }
    static String value(double x){
        if(x==0)return "0";
        if(Math.abs(x)<.01||Math.abs(x)>=10000)return fmt("%.2e",x);
        return fmt(Math.abs(x)>=100?"%.2f":"%.3f",x);
    }
    static void text(Graphics2D g,String s,int x,int y,int pt,Color color,boolean bold){
        g.setFont(font(pt,bold));g.setColor(color);g.drawString(s,x,y);
    }
    static void right(Graphics2D g,String s,int x,int y,int pt,Color color){
        text(g,s,x-g.getFontMetrics(font(pt,true)).stringWidth(s),y,pt,color,true);
    }
    static void box(Graphics2D g,int x,int y,int w,int h){
        g.setColor(PANEL);g.fillRoundRect(x,y,w,h,16,16);
    }

    final class View extends JComponent {
        Rectangle chart=new Rectangle();
        record CellFace(Polygon face,int u,int v){}
        final java.util.ArrayList<CellFace> picks=new java.util.ArrayList<>();
        Span range;
        Color[] palette;
        View(){
            var pointer=new MouseAdapter(){
                public void mousePressed(MouseEvent e){pick(e);}
                public void mouseDragged(MouseEvent e){pick(e);}
            };
            addMouseListener(pointer);addMouseMotionListener(pointer);
        }
        void pick(MouseEvent e){
            if(chart.contains(e.getPoint())){
                seek(INTERVAL*(int)Math.round((STEPS-1.)*(e.getX()-chart.x)/(chart.width-1)));
                return;
            }
            for(var cell:picks)if(cell.face.contains(e.getPoint())){
                if(tray){trayPoint[0]=cell.u;trayPoint[1]=cell.v;}
                else{point[axes()[0]]=cell.u;point[axes()[1]]=cell.v;}
                repaint();return;
            }
        }
        int voxel(int u,int v,int d){
            int[] stride={1,12,96},ax=axes();
            return u*stride[ax[0]]+v*stride[ax[1]]+d*stride[ax[2]];
        }
        // A cut block retains coordinates 0..d on the normal. U,V on the
        // front face are the axes of the selected slice. No internal interpolation.
        void section(Graphics2D g,int slot,int x,int y,int w,int h,int f){
            int u=axes()[0],v=axes()[1],d=axes()[2],nu=N[u],nv=N[v];
            int depth=tray?0:point[d]+1;
            boolean proj=!tray&&volume;
            double skew=proj?.57:0,lift=proj?.34:0;
            double pitch=Math.min((w-40.)/(nu+skew*N[d]),(h-18.)/(nv+lift*N[d]));
            double dx=skew*pitch,dy=lift*pitch;
            int left=x+(int)Math.round((w-pitch*nu-depth*dx)/2);
            int bottom=y+(int)Math.round((h+pitch*nv+depth*dy)/2);
            var tape=tape(slot);
            if(proj)for(int layer=depth-1;layer>=0;layer--){
                double px=left+layer*dx,py=bottom-layer*dy;
                for(int i=0;i<nu;i++)
                    face(g,tape,f,voxel(i,nv-1,depth-1-layer),px+pitch*i,py-pitch*nv,pitch,0,dx,-dy);
                for(int j=0;j<nv;j++)
                    face(g,tape,f,voxel(nu-1,j,depth-1-layer),px+pitch*nu,py-pitch*j,dx,-dy,0,-pitch);
            }
            Polygon selectedCell=null;
            for(int j=0;j<nv;j++)for(int i=0;i<nu;i++){
                int cell=voxel(i,j,Math.max(depth-1,0));
                var polygon=face(g,tape,f,cell,left+i*pitch,bottom-j*pitch,pitch,0,0,-pitch);
                picks.add(new CellFace(polygon,i,j));
                var xyz=tray?trayPoint:point;
                if(i==xyz[u]&&j==xyz[v])selectedCell=polygon;
            }
            if(tray){
                g.setStroke(new BasicStroke(1.6f,0,0,10,new float[]{3,3},0));
                g.setColor(INK);
                for(int inlet:new int[]{2,8}){
                    var patch=new Rectangle2D.Double(left+inlet*pitch,bottom-5*pitch,2*pitch,2*pitch);
                    g.draw(patch);
                    int labelX=round(patch.getX()),labelY=round(patch.getY()-5);
                    g.setColor(BG);g.fillRoundRect(labelX-3,labelY-13,42,16,4,4);
                    text(g,inlet==2?"West":"East",labelX+1,labelY,12,INK,true);
                }
            }
            if(selectedCell!=null){
                g.setColor(Color.BLACK);g.setStroke(new BasicStroke(4));g.drawPolygon(selectedCell);
                g.setColor(Color.WHITE);g.setStroke(new BasicStroke(2));g.drawPolygon(selectedCell);
            }
            text(g,axisName(u)+" →",left+(int)(nu*pitch)-23,bottom+15,11,SUB,true);
            text(g,axisName(v)+" ↑",left-21,bottom-(int)(nv*pitch)+10,11,SUB,true);
        }
        Polygon face(Graphics2D g,Tape tape,int f,int i,double x,double y,double u,double v,double a,double b){
            var p=new Polygon();
            p.addPoint(round(x),round(y));p.addPoint(round(x+u),round(y+v));
            p.addPoint(round(x+u+a),round(y+v+b));p.addPoint(round(x+a),round(y+b));
            double value=tape.at(f,step(),i);
            g.setColor(!tray&&field()==9?(value==0?c(0x397083):WARM):shade(range.unit(value),palette));
            g.fillPolygon(p);
            if(mesh||tray){g.setStroke(new BasicStroke(.85f));g.setColor(new Color(10,18,24,145));g.drawPolygon(p);}
            return p;
        }
        int round(double x){return (int)Math.round(x);}
        void fields(Graphics2D g,int width,int h){
            int w=tray?width:(width-8)/2;
            range=new Span();
            int t=step();
            for(int k=0;k<(tray?1:2);k++){
                var span=tape(k).bounds(field());
                range.add(span.min);range.add(span.max);
            }
            boolean sign=!tray&&(field()>=4&&field()<=6||range.min<0);
            if(sign)range.signed();
            palette=sign?SIGNED:(tray?field()==1||field()==2:field()==0)?HEAT:MASS;
            for(int k=0;k<(tray?1:2);k++){
                int x=k*(w+8);
                box(g,x,0,w,h-46);
                String id=tray?"Marbled    /    receiving surface":(k==0?"A   ·   ":"B   ·   ")+CASES.get(selected(k));
                text(g,id,x+17,26,16,k==0?COOL:WARM,true);
                String summary=tray?"XY   ·   12 × 8 cells":fmt("Delivered  %.3f g",bulk(k).at(6,t,0)+bulk(k).at(7,t,0));
                right(g,summary,x+w-15,26,13,INK);
                String subtitle=tray?"Select a cell   ·   dotted outlines mark two delivery patches":switch(CASES.get(selected(k))){
                    case "cap"->"Deposit layer on top";
                    case "base"->"Deposit layer at base";
                    case "blocked"->"Marbled   ·   West restricted from 60 to 120 min";
                    default->"Dispersed deposits   ·   reference";
                };
                text(g,subtitle,x+17,47,12,SUB,false);
                section(g,k,x,51,w,h-121,field());
            }
            legend(g,width,h-17);
        }
        void legend(Graphics2D g,int w,int y){
            if(!tray&&field()==9){
                g.setColor(c(0x397083));g.fillRect(5,y-10,25,11);text(g,"0   Background",36,y,12,INK,true);
                g.setColor(WARM);g.fillRect(155,y-10,25,11);text(g,"1   Deposit",186,y,12,INK,true);
            }else{
                for(int j=0;j<110;j++){g.setColor(shade(range.max==range.min?.5:j/109.,palette));g.drawLine(4+j,y-10,4+j,y);}
                String scale=value(range.min)+" … "+value(range.max)+" "+unit();
                text(g,scale,130,y,13,INK,true);
            }
            String label=tray?"Fixed scale   ·   0–180 min":switch(field()){
                case 3->"Gauge pressure  ·  fixed scale";
                case 4,5,6->"Signed face flow, last step   ·   shared scale";
                case 7,8->"Contribution by original cell   ·   shared scale";
                default->"Fixed scale    ·    select a front cell";
            };
            right(g,label,w-6,y,12,SUB);
        }
        void inspector(Graphics2D g,int x,int w,int h){
            box(g,x,0,w,h);
            int t=step(),i=index();
            if(tray){
                text(g,fmt("Tray   /   (%d, %d) mm",10+20*trayPoint[0],10+20*trayPoint[1]),x+15,26,15,COOL,true);
                var f=archive.film;
                double mg=0;
                for(int j=3;j<FILM.size();j++)mg+=f.at(j,t,i);
                text(g,"Depth-averaged oil   ·   "+value(mg)+" mg",x+15,50,13,INK,true);
                for(int j=0;j<FILM.size();j++){
                    int y=76+j*(h-174)/7;
                    double q=f.at(j,t,i);Color color=field()==j?COOL:INK;
                    text(g,FILM.get(j),x+15,y,13,color,field()==j);
                    right(g,value(q)+" "+FILM_UNITS[j],x+w-78,y,13,color);
                    if(j>=3&&mg>0)right(g,q>0&&q/mg<.001?"<0.1%":fmt("%.1f%%",100*q/mg),x+w-14,y,12,SUB);
                }
                text(g,"Contributions by outlet and original region",x+15,h-60,12,COOL,true);
                text(g,"Percent of local oil, including the starter.",x+15,h-39,12,SUB,false);
                text(g,"Original cells are pooled within each class.",x+15,h-19,12,SUB,false);
                return;
            }
            text(g,fmt("Cell %d    /    (%d, %d, %d) mm",i,5+10*point[0],5+10*point[1],5+10*point[2]),x+15,26,15,INK,true);
            text(g,"Source",x+15,50,12,SUB,true);
            for(int k=0;k<2;k++){
                right(g,(k==0?"A   ":"B   ")+(tape(k).at(9,t,i)==0?"Background":"Deposit"),x+w-15-(1-k)*108,50,12,k==0?COOL:WARM);
            }
            String[] labels={"Local °C","Retained mg","Mobile mg","Gauge Pa","X face mg/s","Y face mg/s","Z face mg/s","To West mg","To East mg"};
            int gap=(h-164)/9;
            for(int j=0;j<labels.length;j++){
                int y=76+gap*j;
                text(g,labels[j],x+15,y,13,j==field()?COOL:SUB,j==field());
                for(int k=0;k<2;k++){
                    right(g,value(tape(k).at(j,t,i)),x+w-15-(1-k)*108,y,13,j==field()?COOL:INK);
                }
            }
            int well=field()==8?1:0;
            g.setColor(GRID);g.drawLine(x+15,h-89,x+w-15,h-89);
            text(g,(well==0?"WEST":"EAST")+"   /   delivered oil",x+15,h-66,12,COOL,true);
            text(g,"Well total  g",x+15,h-40,13,SUB,false);
            text(g,"From cell  %",x+15,h-17,13,SUB,false);
            for(int k=0;k<2;k++){
                double total=bulk(k).at(6+well,t,0);
                right(g,value(total),x+w-15-(1-k)*108,h-40,13,INK);
                right(g,total>0?value(100*tape(k).at(7+well,t,i)/(1000*total)):"—",x+w-15-(1-k)*108,h-17,13,INK);
            }
        }
        void history(Graphics2D g,int w,int y,int h){
            box(g,0,y,w,h);
            boolean local=tray||metric.getSelectedIndex()==0;
            int j=local?field():metric.getSelectedIndex()-1;
            String title=local?"Cell    /    "+(tray?FILM:FIELDS).get(j):"System    /    "+TOTALS.get(j);
            String u=local?unit():TOTAL_UNITS[j];
            text(g,title+"    ·    "+u,16,y+23,13,INK,true);
            Span span=new Span();
            var series=new double[tray?1:2][STEPS];
            for(int k=0;k<series.length;k++)for(int t=0;t<STEPS;t++){
                double z=local?tape(k).at(j,t,index()):bulk(k).at(j,t,0);
                series[k][t]=z;span.add(z);
            }
            int left=96,top=y+35,base=y+h-27,end=w-34;
            chart=new Rectangle(left,top,end-left+1,base-top+1);
            g.setColor(GRID);g.setStroke(new BasicStroke(1));
            g.drawLine(left,top,end,top);g.drawLine(left,base,end,base);
            right(g,value(span.max),left-10,top+4,12,SUB);
            right(g,value(span.min),left-10,base+4,12,SUB);
            for(int t=0;t<=180;t+=30){
                int px=left+t*(end-left)/180;
                g.setColor(GRID);g.drawLine(px,top,px,base);
                text(g,t+" min",px-17,base+17,11,SUB,false);
            }
            for(int k=0;k<series.length;k++){
                var p=new Path2D.Double();
                for(int t=0;t<STEPS;t++){
                    double xx=left+t*(end-left)/180.,yy=base-(base-top)*span.unit(series[k][t]);
                    if(t==0)p.moveTo(xx,yy);else{p.lineTo(xx,p.getCurrentPoint().getY());p.lineTo(xx,yy);}
                }
                Color color=k==0?COOL:WARM;
                g.setColor(color);
                g.setStroke(k==0?new BasicStroke(2):new BasicStroke(2,0,0,10,new float[]{5,4},0));
                g.draw(p);
                right(g,(tray?"Selected":k==0?"A  solid":"B  dashed")+"   "+value(series[k][step()]),
                        tray?w-20:w-410+k*184,y+23,13,color);
            }
            if(!tray)right(g,"B − A    "+value(series[1][step()]-series[0][step()]),w-20,y+23,13,INK);
            int marker=left+step()*(end-left)/180;
            g.setStroke(new BasicStroke(1.25f));g.setColor(INK);g.drawLine(marker,top,marker,base);
        }
        @Override protected void paintComponent(Graphics gr){
            var g=quality(gr);
            try{
                int w=getWidth(),h=getHeight(),chartH=Math.clamp(h/4,116,170);
                int upper=h-chartH-10,probe=345;
                picks.clear();
                g.setColor(BG);g.fillRect(0,0,w,h);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
                fields(g,w-probe-10,upper);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                inspector(g,w-probe,probe,upper);
                history(g,w,upper+10,chartH);
            }finally{g.dispose();}
        }
    }

    public static void main(String[] args){
        try{
            System.setProperty("apple.awt.application.name","Gastronomica • Lipids IV");
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            require(args.length==1,"Pass the verified Lipids IV Study directory");
            var archive=new Archive(Path.of(args[0]));
            SwingUtilities.invokeLater(()->new NetworkDesk(archive).show());
        }catch(Exception problem){
            SwingUtilities.invokeLater(()->JOptionPane.showMessageDialog(null,"Unable to verify the research records.\n"+problem,
                        "Lipids IV · playback refused",JOptionPane.ERROR_MESSAGE));
        }
    }
}
