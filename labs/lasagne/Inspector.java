package org.gastronomica.lab.layers;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.function.IntConsumer;
import java.util.Locale;

import static org.gastronomica.lab.layers.Fields.*;
import static org.gastronomica.lab.layers.Fields.Field.*;

/** Scientific readout. Every cursor position resolves to a recorded row, never an interpolated material. */
@SuppressWarnings("serial")
final class Inspector extends JComponent {
    static final Color BASE=new Color(0x161719), BAR=new Color(0x202225), LINE=new Color(0x373a3f),
        PAPER=new Color(0xf6f1e9), ASH=new Color(0xb3b7bf), EMBER=new Color(0xff9c52),
        TEAL=new Color(0x73dbca), SKY=new Color(0x84b9ff), PLUM=new Color(0x242629);
    static Font font(int pt,boolean bold) {return new Font(Font.SANS_SERIF,bold?Font.BOLD:Font.PLAIN,pt);}
    static Graphics2D graphics(Graphics g) {
        var c=(Graphics2D)g.create();
        c.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        c.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return c;
    }
    static void text(Graphics2D g,Color c,int pt,boolean bold,String label,int x,int y) {
        g.setFont(font(pt,bold)); g.setColor(c); g.drawString(label,x,y);
    }
    static void right(Graphics2D g,Color c,int pt,boolean bold,String label,int edge,int y) {
        g.setFont(font(pt,bold)); g.setColor(c);
        g.drawString(label,edge-g.getFontMetrics().stringWidth(label),y);
    }
    static void title(Graphics2D g,String name,int x,int y) {
        g.setFont(new Font(Font.SERIF,Font.PLAIN,28)); g.setColor(PAPER); g.drawString(name,x,y);
    }

    Study study;
    View page=View.LAYERS;
    Field field=TEMP;
    boolean reference, assembly;
    int frame, cell;
    private Rectangle top,bottom;
    private int from;
    private BufferedImage heat;
    private double limit, height;
    private final IntConsumer move;
    Inspector(IntConsumer move) {
        this.move=move;
        var input=new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {pick(e.getPoint());}
            @Override public void mouseDragged(MouseEvent e) {pick(e.getPoint());}
        };
        addMouseListener(input);
        addMouseMotionListener(input);
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
    }
    void bind(Study data) {
        study=data;
        cell=data.main().size()/2;
        reference=false;assembly=false;
        showView(View.LAYERS);
    }
    void showView(View next) {
        page=next;
        frame=next==View.LAYERS?(int)(study.config().get("bake")/10):last();
        setField(page.fields[0]);
    }
    void setField(Field choice) {
        field=choice;
        heat=null;
        from=0;
        if (field.sheet()) {
            while (from<last() && prep().get(from,"thicknessMm")==0) from++;
        }
        repaint();
    }
    Study.Batch batch() {return reference?study.reference():study.main();}
    Study.Table prep() {
        return switch(page) {
            case RAGU -> study.ragu();
            case WHITE -> study.white();
            case PASTA -> study.pasta();
            case LAYERS -> throw new IllegalStateException("Not a preparation");
        };
    }
    int last() {return page==View.LAYERS?batch().frames()-1:prep().size()-1;}
    int seconds(int i) {return i*(page==View.LAYERS?10:1);}
    String action(int i) {
        if (page!=View.LAYERS) return prep().text(i,"stage");
        if (i==0) return "assembly";
        return seconds(i)<study.config().get("bake")?"oven":seconds(i)==study.config().get("bake")?"oven exit":"rest";
    }
    void pick(Point p) {
        if (study==null || top==null || bottom==null) return;
        if (page==View.LAYERS && strip().contains(p)) {
            int c=batch().probe(frame,height*(top.y+top.height-p.y-.5)/top.height);
            if (c>=0) {cell=c;repaint();}
            return;
        }
        boolean first=top.contains(p);
        if (!first && !bottom.contains(p)) return;
        Rectangle rect=first?top:bottom;
        int start=first && page!=View.LAYERS?from:0;
        int index=start+(int)Math.round((last()-start)*(p.x-rect.x)/(double)(rect.width-1));
        if (page==View.LAYERS && first) {
            int c=batch().probe(index,height*(rect.y+rect.height-p.y-0.5)/rect.height);
            if (c>=0) cell=c;
        }
        move.accept(index);
    }
    private Rectangle strip() {
        return new Rectangle(top.x+top.width+30,top.y,58,top.height);
    }

    @Override protected void paintComponent(Graphics original) {
        var g=graphics(original);
        int w=getWidth(),h=getHeight(), edge=w-318;
        g.setColor(BASE); g.fillRect(0,0,w,h);
        if (study==null) {
            title(g,"The Art of Lasagne",52,h/2-44);
            text(g,TEAL,14,true,"Open a complete recording or run an experiment.",52,h/2);
            text(g,ASH,14,false,"Track the preparations, probe each layer and compare two oven conditions.",52,h/2+30);
            text(g,ASH,13,false,"Each view reads its own simulation clock. No film frames are used.",52,h/2+58);
        } else {
            int left=82, available=edge-110, divide=(int)(h*.54);
            boolean layers=page==View.LAYERS;
            top=new Rectangle(left,68,available-(layers?90:0),divide-109);
            bottom=new Rectangle(left,divide+54,available,h-divide-99);
            g.setColor(new Color(0x1c1e20)); g.fillRect(edge,0,w-edge,h);
            g.setColor(LINE); g.drawLine(edge,0,edge,h); g.drawLine(22,divide,edge-23,divide);
            if (layers) {
                map(g,edge);
                compare(g,edge,divide);
                probe(g,edge,h);
            } else {
                history(g,edge,divide);
                mixture(g,edge,h);
            }
        }
        g.dispose();
    }

    private static Color material(String id) {
        return switch(id) {
            case "pasta" -> new Color(0xeeae4c);
            case "ragu" -> new Color(0xae5738);
            case "white" -> new Color(0xf4debc);
            case "cheese" -> new Color(0xf7d346);
            default -> ASH;
        };
    }
    private static Color ramp(Field field,double v) {
        if (Double.isNaN(v)) return LINE;
        Color[] stops=(field==TEMP || field==PEAK || field==BROWN)?
            HOT:COLD;
        double a=Math.max(0,Math.min(1,v))*(stops.length-1);
        int i=Math.min(stops.length-2,(int)a);
        Color lo=stops[i],hi=stops[i+1];
        double u=a-i;
        return new Color((int)(lo.getRed()*(1-u)+hi.getRed()*u),
            (int)(lo.getGreen()*(1-u)+hi.getGreen()*u),
            (int)(lo.getBlue()*(1-u)+hi.getBlue()*u));
    }
    private static final Color[] HOT={new Color(0x1c2545),new Color(0x484889),new Color(0xb44a64),
        new Color(0xee8042),new Color(0xffdc7d),new Color(0xfffae8)};
    private static final Color[] COLD={new Color(0x20223a),new Color(0x325084),new Color(0x258890),
        new Color(0x4ec7a7),new Color(0xe0f9c1)};

    private static int x(Rectangle r,int i,int start,int stop) {
        return r.x+(int)Math.round((r.width-1)*(i-start)/(double)Math.max(1,stop-start));
    }
    private static int y(Rectangle r,double n,double lo,double hi) {
        return r.y+r.height-(int)Math.round(r.height*(n-lo)/(hi-lo));
    }
    private void time(Graphics2D g,Rectangle r,int start) {
        int ticks=Math.min(5,last()-start);
        for (int j=0;j<=ticks;j++) {
            int i=start+(int)Math.round((last()-start)*j/(double)Math.max(1,ticks));
            String label=clock(seconds(i));
            int u=x(r,i,start,last());
            text(g,ASH,12,false,label,u-(j==0?0:j==ticks?35:17),r.y+r.height+21);
        }
    }
    private void raster() {
        height=Math.max(study.main().maxHeight(),study.reference().maxHeight());
        limit=field==BROWN?0:field.unit.equals("%")?100:120;
        for (var b:new Study.Batch[]{study.main(),study.reference()}) {
            for (int r=0;r<b.cells().size();r++) {
                double v=field.value(b.cells(),r);
                if (Double.isFinite(v)) limit=Math.max(limit,v);
            }
        }
        if (limit==0) limit=1;
        heat=new BufferedImage(top.width,top.height,BufferedImage.TYPE_INT_RGB);
        var b=batch();
        for (int u=0;u<top.width;u++) {
            int i=(int)Math.round(last()*u/(double)(top.width-1));
            int c=0;
            for (int v=top.height-1;v>=0;v--) {
                double z=height*(top.height-v-.5)/top.height;
                while (c<b.size() && z>=b.get(i,c,"hiMm")) c++;
                Color colour=c==b.size()?BASE:ramp(field,field.value(b.cells(),b.row(i,c))/limit);
                heat.setRGB(u,v,colour.getRGB());
            }
        }
    }
    private void map(Graphics2D g,int edge) {
        if (heat==null || heat.getWidth()!=top.width || heat.getHeight()!=top.height) raster();
        text(g,PAPER,15,true,field.label(),24,26);
        text(g,ASH,12,false,"Height from dish (mm)   /   Choose a point to follow one material cell",24,48);
        int e=edge-32;
        right(g,ASH,11,false,field.render(limit),e,27);
        for (int k=0;k<120;k++) {
            g.setColor(ramp(field,k/119.0)); g.drawLine(e-194+k,18,e-194+k,27);
        }
        right(g,ASH,11,false,"0",e-203,27);
        if (field==GEL || field==PROTEIN || field==MELT)
            right(g,ASH,11,false,"Grey indicates no substrate",e,47);
        Rectangle r=top;
        g.drawImage(heat,r.x,r.y,null);
        var b=batch();
        for (int j=0;j<=4;j++) {
            double z=j*height/4;
            int v=y(r,z,0,height);
            right(g,ASH,12,false,f("%.1f",z),r.x-13,v+5);
        }
        time(g,r,0);
        // Trace the moving cell centroid on the physical height axis.
        var path=new Path2D.Double();
        for (int i=0;i<=last();i++) {
            int v=y(r,(b.get(i,cell,"loMm")+b.get(i,cell,"hiMm"))/2,0,height);
            if (i==0) path.moveTo(r.x,v); else path.lineTo(x(r,i,0,last()),v);
        }
        int u=x(r,frame,0,last());
        int v=y(r,(b.get(frame,cell,"loMm")+b.get(frame,cell,"hiMm"))/2,0,height);
        g.setColor(new Color(0xbb18171a,true)); g.setStroke(new BasicStroke(3)); g.draw(path);
        g.drawLine(u,r.y,u,r.y+r.height);
        g.setStroke(new BasicStroke(1)); g.setColor(Color.WHITE); g.draw(path); g.drawLine(u,r.y,u,r.y+r.height);
        g.fillOval(u-5,v-5,11,11); g.setColor(BASE); g.fillOval(u-3,v-3,7,7);
        int strip=strip().x;
        // One strip shows material identity, at the current time and with the same vertical scale.
        for (int c=0;c<b.size();c++) {
            int a=y(r,b.get(frame,c,"hiMm"),0,height),z=y(r,b.get(frame,c,"loMm"),0,height);
            g.setColor(material(b.cells().text(b.row(frame,c),"kind")));g.fillRect(strip,a,58,z-a);
        }
        g.setColor(PAPER);g.fillPolygon(new int[]{strip-11,strip-2,strip-11},new int[]{v-5,v,v+5},3);
        text(g,ASH,11,true,"Material",strip+2,r.y+r.height+21);
    }

    private record Line(Study.Table t,Field metric,int stride,int offset,Color color,String name) {
        double at(int i) {return metric.value(t,i*stride+offset);}
        Line(Study.Table t,Field metric,Color color) {this(t,metric,1,0,color,metric.name);}
    }
    private void compare(Graphics2D g,int edge,int d) {
        text(g,PAPER,15,true,"Cell "+cell+"   /   "+field.label(),24,d+28);
        linePlot(g,bottom,0,new Line(study.main().cells(),field,batch().size(),cell,EMBER,
            f("%.1f °C oven",study.config().get("oven"))),
            new Line(study.reference().cells(),field,batch().size(),cell,TEAL,"160 °C reference"));
    }
    private void history(Graphics2D g,int edge,int d) {
        Study.Table t=prep();
        text(g,PAPER,15,true,field.label(),24,29);
        text(g,ASH,12,false,field.sheet()?"Rolling interval only   /   Pre-cut ribbon":
            field==VISC?"Model proxy   /   Gaps indicate unavailable estimates":
            "Recorded preparation   /   Select a point to inspect",24,49);
        linePlot(g,top,from,new Line(t,field,TEAL));
        boolean pasta=page==View.PASTA;
        text(g,PAPER,15,true,pasta?"Development indices   /   %":"Temperature   /   °C",24,d+28);
        linePlot(g,bottom,0,new Line(t,pasta?HYD:TEMP,EMBER),new Line(t,pasta?NET:PAN,SKY));
    }
    private void linePlot(Graphics2D g,Rectangle r,int start,Line... lines) {
        double hi=0,lo=0,lowReading=Double.POSITIVE_INFINITY;
        int edge=r.x+r.width;
        for (int k=lines.length-1;k>=0;k--) {
            var series=lines[k];
            for (int i=start;i<=last();i++) {
                double v=series.at(i);
                if (Double.isFinite(v)) {hi=Math.max(hi,v);lo=Math.min(lo,v);lowReading=Math.min(lowReading,v);}
            }
            String label=(lines.length>1?series.name+"   ":"")+series.metric.render(series.at(frame));
            right(g,series.color,12,true,label,edge,r.y-(r==top?39:26)); edge-=g.getFontMetrics().stringWidth(label)+24;
        }
        if (hi==lo) hi=1;
        if (lines[0].metric.unit.equals("%")) hi=Math.max(100,hi);
        // Magnify a warm cell's comparison without overstating sub-degree differences.
        if (page==View.LAYERS && lines[0].metric.unit.equals("°C") && lowReading>20 && lowReading<=hi) {
            lo=Math.max(0,Math.floor(Math.min(hi-10,lowReading-2)/5)*5);
            hi=Math.ceil((hi+2)/5)*5;
        }
        for (int j=0;j<=4;j++) {
            double v=lo+(hi-lo)*j/4;
            int z=y(r,v,lo,hi);
            g.setColor(LINE);g.drawLine(r.x,z,r.x+r.width,z);
            right(g,ASH,11,false,f(hi<.1?"%.2g":hi>=100?"%.0f":hi>=10?"%.1f":"%.2f",v),r.x-13,z+4);
        }
        if (page==View.LAYERS) {
            int exit=x(r,(int)(study.config().get("bake")/10),start,last());
            g.setColor(new Color(0x0fffffff,true)); g.fillRect(exit,r.y,r.x+r.width-exit,r.height);
            g.setColor(ASH); g.drawLine(exit,r.y,exit,r.y+r.height);
            right(g,ASH,10,true,"EXIT",Math.max(r.x+34,exit-6),r.y-7);
        }
        time(g,r,start);
        if (frame>=start) {
            int u=x(r,frame,start,last());
            g.setColor(ASH);g.drawLine(u,r.y,u,r.y+r.height);
        }
        for (var series:lines) {
            var path=new Path2D.Double();
            boolean pen=false;
            for (int i=start;i<=last();i++) {
                double v=series.at(i);
                if (!Double.isFinite(v)) {pen=false;continue;}
                int u=x(r,i,start,last()),z=y(r,v,lo,hi);
                if (pen) path.lineTo(u,z); else path.moveTo(u,z);
                pen=true;
            }
            g.setColor(series.color);g.setStroke(new BasicStroke(1.9f));g.draw(path);g.setStroke(new BasicStroke(1));
            if (frame>=start && Double.isFinite(series.at(frame))) {
                int u=x(r,frame,start,last()),z=y(r,series.at(frame),lo,hi);
                g.fillOval(u-5,z-5,10,10);g.setColor(BASE);g.fillOval(u-2,z-2,4,4);
            }
        }
    }

    private void row(Graphics2D g,int left,int y,String name,String value,Color c) {
        text(g,ASH,13,false,name,left,y);
        right(g,c,13,true,value,getWidth()-23,y);
    }
    private void probe(Graphics2D g,int edge,int h) {
        int left=edge+23;
        var b=batch();var cells=b.cells();int i=b.row(frame,cell);
        int layer=(int)cells.get(i,"layer");
        text(g,TEAL,11,true,"CELL "+cell+"    /    PROBE RANGE   0–"+(b.size()-1),left,28);
        title(g,kind(cells.text(i,"kind")),left,63);
        String range=f("%.3f – %.3f mm",cells.get(i,"loMm"),cells.get(i,"hiMm"));
        text(g,ASH,12,false,"Layer "+layer+"    /    "+range,left,85);
        int pitch=Math.min(31,(h-156)/14);
        int z=88;
        for (var metric:new Field[]{TEMP,PEAK,WATER,FAT,GEL,PROTEIN,MELT}) {
            row(g,left,z+=pitch,metric.name,metric.display(cells,i),metric==field?EMBER:PAPER);
        }
        row(g,left,z+=pitch,"Cell mass",f("%.3f g",1000*cells.get(i,"kg")),PAPER);
        g.setColor(LINE); g.drawLine(left,z+pitch-5,getWidth()-22,z+pitch-5);
        if (assembly) {
            var loads=study.transfer();
            double water=0;
            for (int c=0;c<b.size();c++) {
                if (b.get(frame,c,"layer")==layer) water+=b.get(frame,c,"kg")*b.get(frame,c,"water");
            }
            text(g,TEAL,11,true,"LAYER "+layer+"    /    "+loads.text(layer,"source")+".gmst",left,z+=pitch*2);
            row(g,left,z+=pitch,"Source age",clock((int)loads.get(layer,"sourceSeconds")),PAPER);
            row(g,left,z+=pitch,"Transferred",f("%.2f g",loads.get(layer,"kg")*1000),PAPER);
            row(g,left,z+=pitch,"At assembly",f("%.2f °C",loads.get(layer,"tempC")),PAPER);
            row(g,left,z+=pitch,"Initial water",f("%.2f g",loads.get(layer,"waterKg")*1000),PAPER);
            double difference=1000*(water-loads.get(layer,"waterKg"));
            row(g,left,z+pitch,"Water change",f("%+.3f g",Math.abs(difference)<.0005?0.:difference),EMBER);
        } else {
            text(g,TEAL,11,true,"WHOLE DISH",left,z+=pitch*2);
            row(g,left,z+=pitch,"Food mass",f("%.2f g",b.total(frame,"kg")*1000),PAPER);
            row(g,left,z+=pitch,"Net evaporation",f("%.2f g",b.total(frame,"netEvapKg")*1000),PAPER);
            row(g,left,z+=pitch,"Mean food",f("%.2f °C",b.total(frame,"meanC")),PAPER);
            row(g,left,z+=pitch,"Baking vessel",f("%.2f °C",b.total(frame,"dishC")),PAPER);
            row(g,left,z+pitch,"Energy residual",f("%.2g J",b.total(frame,"residualJ")),PAPER);
        }
        if (assembly || field==WATER) {
            text(g,ASH,11,false,"Moisture is sensitive to pore assumptions.",left,h-32);
            text(g,ASH,11,false,"Some cells exceed nominal packing.",left,h-15);
        } else text(g,ASH,11,false,"Up / down   ·   Step by one cell",left,h-19);
    }
    private void mixture(Graphics2D g,int edge,int h) {
        var t=prep();
        int left=edge+23;
        boolean pasta=page==View.PASTA;
        text(g,TEAL,11,true,"PREPARATION    /    "+clock(frame),left,28);
        title(g,page.title,left,63);
        String stage=action(frame);
        text(g,ASH,12,false,stage.substring(0,1).toUpperCase(Locale.ROOT)+stage.substring(1)
            +(pasta?"":"    /    "+t.text(frame,"action")),left,85);
        int pitch=Math.min(33,(h-153)/13);
        int z=90;
        for (var metric:new Field[]{TEMP,MASS,WATER,FAT}) {
            row(g,left,z+=pitch,metric.name,metric.display(t,frame),PAPER);
        }
        row(g,left,z+=pitch,"Protein",f("%.2f g",1000*t.get(frame,"proteinKg")),PAPER);
        row(g,left,z+=pitch,"Starch",f("%.2f g",1000*t.get(frame,"starchKg")),PAPER);
        g.setColor(LINE);g.drawLine(left,z+pitch-5,getWidth()-22,z+pitch-5);
        text(g,TEAL,11,true,pasta?"SHEET FORMING":"KETTLE",left,z+=pitch*2);
        Field[] group=pasta?new Field[]{THICK,LENGTH,STRAIN,STRESS,WORK}:
            new Field[]{PAN,POWER,EVAP,page==View.WHITE?GEL:PARTICLE,VISC};
        for (var metric:group) row(g,left,z+=pitch,metric.name,metric.display(t,frame),metric==field?EMBER:PAPER);
        if (pasta) {
            text(g,ASH,11,false,"Terminal cut inventory   /   "+study.cuts().size()+" pieces",left,h-36);
            text(g,ASH,11,false,f("Trim   %.2f g",1000*study.cuts().get(study.cuts().size()-1,"kg")),left,h-19);
        } else {
            text(g,ASH,11,false,"Ratios are specific to each flow model.",left,h-36);
            text(g,ASH,11,false,"A dash marks an unavailable estimate.",left,h-19);
        }
    }
}
