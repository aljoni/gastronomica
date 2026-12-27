import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

import static java.lang.Math.*;

/** Offline diagnostic plates. The calculations and material state stay in Core. */
public final class Plates {
    static final int BG=0x101716, TEXT=0xf8f0df, SOFT=0xb9c8c5, FAINT=0x8ba29c;
    static final int LINE=0x374342, A=0x7aded0, B=0xffc17b, WHITE=0xfffaf3;
    private static final String[] ARMS={"closed","opened"};
    private static final String[] NAMES={"Uninterrupted oven","Door open from 480 to 500 s"};
    private static String family(String preferred,String fallback) {
        String name=new Font(preferred,Font.PLAIN,12).getFamily(Locale.ROOT);
        return name.equals("Dialog")?fallback:preferred;
    }
    private static final String SERIF=family("Georgia","Serif");
    private static final String SANS=family("Helvetica Neue","SansSerif");
    private static String f(String raw,Object... a){return String.format(Locale.ROOT,raw,a);}
    private static Color ink(int c){ return new Color(c); }
    private final NavigableMap<Double,Cup.Body[]> bodies=new TreeMap<>();
    private final List<Cup.View> views;
    private final List<Double> frames;
    private final String phase;
    private final Path folder;
    private final double scale;
    private Graphics2D g;
    private static List<Map<String,String>> records(Path file) throws IOException {
        var rows=new ArrayList<Map<String,String>>();
        try(var reader=Files.newBufferedReader(file)){
            String[] keys=reader.readLine().split(",");
            for(String line;(line=reader.readLine())!=null;){
                String[] tokens=line.split(",",-1);
                if(tokens.length!=keys.length)throw new IOException("Invalid generated geometry");
                var row=new HashMap<String,String>();
                for(int i=0;i<keys.length;i++) row.put(keys[i],tokens[i]);
                rows.add(row);
            }
        }
        return rows;
    }
    private Plates(Path dest,String stage) throws IOException{
        folder=dest;phase=stage;
        for(var row:records(folder.resolve("frames.csv"))){
            var pair=bodies.computeIfAbsent(Cup.d(row,"s"),s->new Cup.Body[2]);
            pair[row.get("arm").equals(ARMS[0])?0:1]=new Cup.Body(row);
        }
        // Lock the crop to the tallest sampled Phase V cell, including over-rim material.
        // All plates in both versions use precisely the same projection.
        final double maxZ=30.538991086575937;
        double minP=0,maxP=0,maxC=200,minC=0;
        for(var row:records(folder.resolve("geometry.csv"))){
            var c=new Cup.Cell(row);
            bodies.get(Cup.d(row,"s"))[row.get("arm").equals(ARMS[0])?0:1].add(c);
            if(c.high()>maxZ+1e-10) throw new IOException("Section exceeds fixed camera bounds");
            minP=min(minP,c.gauge()); maxP=max(maxP,c.gauge());
            minC=min(minC,c.temperature());maxC=max(maxC,c.temperature());
        }
        scale=min(11.15,446/(Cup.COS*maxZ+Cup.SIN*(Cup.WALL+Cup.PEN)));
        var p0=min(-10,floor(minP/10)*10);
        var p1=max(110,ceil(maxP/10)*10);
        views=new ArrayList<>(List.of(
            new Cup.View("geometry","Material geometry","",null,0,0,
                "Neutral shading shows shape. Lines separate the computational gas cells."),
            new Cup.View("temperature","Temperature","°C",Cup.HEAT,floor(minC/20)*20,ceil(maxC/20)*20,
                "The section shows cell temperatures. Curved faces carry illustrative shading."),
            new Cup.View("pressure","Gas pressure","kPa",Cup.FLOW,p0,p1,
                "Gauge pressure relative to 101.325 kPa. Each slit shares its host cell’s pressure."),
            new Cup.View("gas","Gas fraction","%",Cup.GAS,0,100,
                "Gas volume divided by total cell volume. This includes pores and the planar opening."),
            new Cup.View("dispersed","Dispersed gas","%",Cup.GAS,0,100,
                "The dispersed fraction excludes the planar slit from gas volume and cell volume."),
            new Cup.View("damage","Separation history","",null,0,0,
                "A broken band retains its damage flag when a gap closes."),
            new Cup.View("setting","Structural support","%",Cup.GEL,0,100,
                "The thermal setting proxy does not measure load capacity."),
            new Cup.View("contact","Wall contact","",null,0,0,
                "The model removes wall contact without predicting how far the material pulls away.")
        ));
        if(phase.equals("VI")) views.add(new Cup.View("links","Gas connections","",null,0,0,
                "A shared gas path allows transport. Pressure can still vary along it."));
        frames=bodies.keySet().stream().filter(s->!bodies.get(s)[0].frame.get("title").isEmpty()).toList();
    }
    private void setup(BufferedImage image){
        g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setColor(ink(BG));g.fillRect(0,0,image.getWidth(),image.getHeight());
        g.scale(image.getWidth()/1920.,image.getHeight()/1080.);
    }
    private void type(String t,double x,double y,String family,int style,float size,int c,double align,double width){
        Font font=new Font(family,style,1).deriveFont(size);
        double w=font.getStringBounds(t,g.getFontRenderContext()).getWidth();
        if(w>width){
            if(w>1.28*width)throw new IllegalStateException("Text limits "+t);
            font=font.deriveFont((float)(size*width/w));
            w=width;
        }
        g.setFont(font);g.setColor(ink(c));g.drawString(t,(float)(x-w*align),(float)y);
    }
    private void text(String t,double x,double y,float size,int c,double w){
        type(t,x,y,SANS,Font.PLAIN,size,c,0,w);
    }
    private void small(String t,double x,double y,int c,double w){
        type(t,x,y,SANS,Font.BOLD,17,c,0,w);
    }
    private void right(String t,double x,double y,float size,int c,double w){
        type(t,x,y,SANS,Font.PLAIN,size,c,1,w);
    }
    private void title(String t,double x,double y,float size,int c,double w){
        type(t,x,y,SERIF,Font.PLAIN,size,c,0,w);
    }
    private void line(double x,double y,double a,double b,int c,double stroke){
        g.setStroke(new BasicStroke((float)stroke));g.setColor(ink(c));
        g.draw(new Line2D.Double(x,y,a,b));
    }
    private void mark(double x,double y,int c){
        g.setColor(ink(c));g.fill(new Ellipse2D.Double(x,y-11,11,11));
    }
    private void head(String name,String section){
        g.setColor(ink(B));g.setStroke(new BasicStroke(2.4f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.draw(new Polygon(new int[]{80,107,101,86},new int[]{45,45,52,52},4));
        for(int k=0;k<3;k++){
            double x=86+k*7;
            g.draw(new CubicCurve2D.Double(x,40,x+5,36,x-3,33,x+1,28));
        }
        type("Gastronomica",119,52,SANS,Font.BOLD,26,TEXT,0,220);
        small("THE BRITISH KITCHEN     /     PHASE "+phase,349,51,B,490);
        right("SPATIAL STUDY     /     "+section,1840,51,17,SOFT,830);
        line(80,78,1840,78,LINE,1.3);
        title(name,78,152,57,TEXT,770);
    }
    private void legend(Cup.View v){
        if(v.id().equals("links")){
            mark(80,922,Cup.ISOLATED);text("Single cell",103,922,20,TEXT,135);
            mark(244,922,Cup.LINKED);text("Linked cells",267,922,20,TEXT,146);
            line(428,900,428,930,TEXT,3);text("Separate",440,922,20,TEXT,123);
            for(int k=0;k<3;k++)line(572,900+12*k,572,906+12*k,TEXT,3);
            text("Same group",587,922,20,TEXT,165);
            text(v.note(),795,916,21,TEXT,1040);
            text("Shading inside slits marks membership in the recorded graph. A link can be smaller than a pixel.",795,946,19,SOFT,1040);
        }else if(v.palette()!=null){
            double x=80,w=650;
            int sections=520;
            for(int j=0;j<sections;j++){
                g.setColor(ink(v.sample(j/(sections-1.))));
                g.fill(new Rectangle2D.Double(x+w*j/sections,903,w/sections+1,12));
            }
            for(int j=0;j<5;j++){
                double pos=x+w*j/4.;
                double level=(v.hi()-v.lo())*j/4+v.lo();
                String number=level==rint(level)?f("%.0f",level):f("%.1f",level);
                type(number+" "+v.units(),pos,946,SANS,Font.PLAIN,19,SOFT,j==0?0:j==4?1:.5,130);
            }
            text(v.note(),795,916,21,TEXT,1040);
            text("Read colours on the flat cut. Lines mark radial divisions inside open slits.",795,946,19,SOFT,1040);
        }else{
            if(v.id().equals("damage")){
                mark(80,922,Cup.INTACT);text("Intact band",103,922,20,TEXT,162);
                mark(270,922,Cup.BROKEN);text("Damaged band",293,922,20,TEXT,181);
            }else{
                mark(80,922,v.id().equals("contact")?Cup.CONTACT:0xefcc97);text("Material",103,922,20,TEXT,125);
                mark(232,922,0x8d9a9a);text("Tin section",255,922,20,TEXT,145);
            }
            line(466,902,466,928,Cup.WET,5);text("In contact",482,922,20,TEXT,128);
            line(620,902,620,928,Cup.RELEASED,5);text("Released",636,922,20,TEXT,136);
            text(v.note(),795,916,21,TEXT,1040);
            text("The bore is 64 mm across. Section shading and tin wall thickness are illustrative.",795,946,19,SOFT,1040);
        }
    }
    private void warning(Cup.Body[] pair){
        double peak=0;
        for(var entry:bodies.values())if(pair==null||pair==entry)
            for(var b:entry)peak=max(peak,b.value("peak_dispersed"));
        String name=pair==null?"Peak sampled dispersed gas":"Highest local dispersed gas in this pair";
        String message=peak>=.9?"Implausibly high for the dispersed pore model. Treat these shapes as extrapolations.":
                peak>=.74?"The high dispersed fraction challenges the pore model. Actual film stability is unknown.":
                "Geometry follows the recorded cells. Small apertures can fall below pixel resolution.";
        text(f("%s   %.2f%%     /     %s",name,peak*100,message),80,984,19,peak>=.74?B:SOFT,1755);
    }
    private void footer(){
        line(80,1003,1840,1003,LINE,1.3);
        text("Simulation only. Geometry and pressure lack physical validation. No food safety assessment.",80,1041,18,FAINT,854);
        right("Conceived and directed by Alex Nicholson    /    Substantial AI assistance from OpenAI Codex and ChatGPT",1840,1041,17,FAINT,873);
    }
    private void number(String label,String v,double x){
        small(label,x,810,FAINT,200);
        title(v,x,855,36,TEXT,203);
    }
    private void specimen(Cup.Body body,Cup.View view,int id,double factor){
        double left=id==0?80:1010;
        int c=id==0?A:B;
        String lab=id==0?"A":"B";
        g.setColor(ink(c));g.fill(new RoundRectangle2D.Double(left,194,33,32,7,7));
        type(lab,left+16.5,217,SANS,Font.BOLD,19,BG,.5,25);
        type(NAMES[id],left+48,218,SANS,Font.BOLD,24,c,0,393);
        right(f("Axis %.2f   /   Wall %.2f mm",body.value("axis_m")*1e3,body.value("rim_m")*1e3),
              left+830,218,21,SOFT,380);
        final int x=(int)left+44, y=237;
        int w=(int)round(796*factor),h=(int)round(540*factor);
        BufferedImage scene=Cup.draw(w,h,463*factor,scale*factor,body,view,BG);
        g.drawImage(scene,x,y,796,540,null);
        for(int j=0;j<=3;j++){
            double level=700+scale*Cup.SIN*Cup.CUT*Cup.WALL/sqrt(1+Cup.CUT*Cup.CUT)-scale*Cup.COS*j*10;
            right(""+j*10,left+20,level+6,17,FAINT,36);
            line(left+28,level,left+40,level,FAINT,1);
        }
        small("mm",left,759,FAINT,40);
        if(view.id().equals("links")){
            number("GAS GROUPS",f("%.0f",body.value("components")),left);
            number("INTERNAL LINKS",f("%.0f",body.value("edges")),left+217);
            number("SLIT VOLUME",f("%.3f mL",body.value("gap_m3")*1e6),left+437);
            number("MEAN DEPTH",f("%.3f mm",body.value("depth_m")*1e3),left+654);
            return;
        }
        number("MEAN DEPTH",f("%.3f mm",body.value("depth_m")*1e3),left);
        number("SLIT VOLUME",f("%.3f mL",body.value("gap_m3")*1e6),left+217);
        number("SIDE CONTACT",f("%.3f cm²",body.value("contact_m2")*1e4),left+437);
        number("MASS",f("%.3f g",body.value("mass_kg")*1e3),left+654);
    }
    private static String clock(double s){
        return f("%02d:%02d",(int)(s/60),(int)(s%60))+(s==rint(s)?"":f("%.5f",s-floor(s)).substring(1).replaceFirst("0+$",""));
    }
    private BufferedImage page(double t,int index,Cup.View view,int w){
        var image=new BufferedImage(w,w*9/16,BufferedImage.TYPE_INT_RGB);
        setup(image);
        Cup.Body[] b=bodies.get(t);
        head(view.name(),f("SECTION %02d OF %02d",index+1,frames.size()));
        right(b[0].frame.get("title"),1550,134,24,TEXT,625);
        right("SIMULATED TIME",1550,160,15,FAINT,220);
        type(clock(t),1840,154,SERIF,Font.PLAIN,48,B,1,264);
        line(960,194,960,858,LINE,1.4);
        for(int i=0;i<2;i++) specimen(b[i],view,i,w/1920.);
        legend(view);warning(b);footer();
        g.dispose();return image;
    }
    private static void save(BufferedImage image,Path p) throws IOException{
        if(Files.exists(p))throw new IOException("Destination exists");
        if(!ImageIO.write(image,"png",p.toFile()))throw new IOException("PNG unavailable");
    }
    private static BufferedImage light(BufferedImage large){
        var image=new BufferedImage(1920,1080,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(large,0,0,1920,1080,null);
        g.dispose();
        return image;
    }
    // Timeline and field atlas. Both rows in a pair always use the same recorded time.
    private BufferedImage sheet(boolean timeline,int width){
        double factor=width/1920.;
        var image=new BufferedImage(width,width*9/16,BufferedImage.TYPE_INT_RGB);
        setup(image);
        double peak=frames.stream().max(Comparator.comparingDouble(t->bodies.get(t)[0].value("depth_m"))).orElseThrow();
        var first=frames.stream().filter(t->bodies.get(t)[0].value("gap_m3")>0).findFirst();
        double early=first.orElse(500.);
        double[] instants={0.,120.,early,peak,1200.,1500.};
        String[] stages={"Initial state","Early heating",first.isPresent()?"First open slit in A":"Door closes",
                         "Peak volume in A","Removal","After resting"};
        int[] grid={0,1,2,4,5,views.size()-1};
        head(timeline?"Six paired sections":phase.equals("V")?"Sampled peak in A":"Fields at peak volume",timeline?"TIME SERIES":"FIELD ATLAS");
        text("A   Uninterrupted oven",884,129,22,A,332);
        text("B   Door open from 480 to 500 s",1193,129,22,B,430);
        right(timeline?"Time in min:s":clock(peak)+" in A",1840,129,20,SOFT,221);
        line(960,196,960,952,LINE,1.3);
        for(int j=0;j<6;j++){
            final int x=j%2==0?80:1000,y=215+j/2*257;
            double t=timeline?instants[j]:peak;
            var view=views.get(timeline?0:grid[j]);
            String text=timeline?stages[j]:view.name();
            if(timeline && phase.equals("V") && (j==2||j==3))text+=" · sampled";
            type(text,x,y,SANS,Font.BOLD,22,TEXT,0,550);
            if(timeline)right(clock(t),x+838,y,23,B,245);
            else if(view.palette()!=null){
                double start=x+556;
                for(int k=0;k<120;k++){
                    g.setColor(ink(view.sample(k/119.)));
                    g.fill(new Rectangle2D.Double(start+78+k,y-13,1,9));
                }
                right(f("%.0f",view.lo()),start+70,y,18,SOFT,70);
                text(f("%.0f ",view.hi())+view.units(),start+207,y,18,SOFT,78);
            }else{
                String label=switch(view.id()){
                    case "damage" -> "Teal intact    /    Coral damaged";
                    case "links" -> "Amber single    /    Cyan linked";
                    case "contact" -> "Teal contact    /    Coral released";
                    default -> "Reference shading";
                };
                right(label,x+838,y,18,SOFT,330);
            }
            for(int i=0;i<2;i++){
                int px=x+22+i*429;
                var body=bodies.get(t)[i];
                var scene=Cup.draw((int)(368*factor),(int)(212*factor),184*factor,scale*.393*factor,body,view,BG);
                g.drawImage(scene,px,y+3,368,212,null);
                type(i==0?"A":"B",px-15,y+42,SANS,Font.BOLD,19,i==0?A:B,0,20);
                right(f("%.2f mm",body.value("depth_m")*1000),px+392,y+211,17,SOFT,93);
            }
            if(j<4)line(x,y+224,x+838,y+224,LINE,1.1);
        }
        text("Numbers below each cup give mean depth. The size of each opening follows the sampled section. The camera, lighting and illustrative tin thickness stay fixed.",80,962,18,SOFT,1730);
        warning(null);footer();g.dispose();
        return image;
    }
    private void render(boolean preview) throws IOException{
        save(sheet(true,preview?1920:3840),folder.resolve("Timeline.png"));
        save(sheet(false,preview?1920:3840),folder.resolve("Atlas.png"));
        Files.writeString(folder.resolve("projection.txt"),f("Elevation 21 deg, cut y >= 0.22 x%nSource radius 32 mm, rim 30 mm, illustrative wall 0.68 mm%nAt 3840 plate width %.12f horizontal px/mm, vertical %.12f px/mm%nFonts %s and %s%n",2*scale,2*scale*Cup.COS,SERIF,SANS));
        Path small=preview?folder:Files.createDirectory(folder.resolve("HD"));
        Path full=preview?folder:Files.createDirectory(folder.resolve("UHD"));
        for(int i=0;i<frames.size();i++){
            double t=frames.get(i);
            if(preview&&t!=1200)continue;
            for(var view:views){
                String tag=f("%02d-%s",i+1,view.id());
                var plate=page(t,i,view,preview?1280:3840);
                save(plate,full.resolve(tag+".png"));
                if(!preview)save(light(plate),small.resolve(tag+".png"));
                System.out.println(tag);
            }
        }
    }
    public static void main(String[] args) throws IOException{
        ImageIO.setUseCache(false);
        var plates=new Plates(Path.of(args[0]),args[1]);
        if(!args[2].equals("audit"))plates.render(args[2].equals("preview"));
        if(!args[2].equals("preview"))FigureAudit.run(plates.folder,plates.scale*2,
                plates.frames,plates.views,plates.bodies);
    }
}
