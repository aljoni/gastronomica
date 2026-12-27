import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Companion to loads.py. Static explanatory figure, no force model here. */
final class Support {
    static final int BG=0x101716, TEXT=0xf8f0df, DIM=0xb9c8c5, LINE=0x394b47;
    static final int YES=0x74d9c9, NO=0xf39a71, GOLD=0xffc17b;
    final BufferedImage out=new BufferedImage(3840,2160,BufferedImage.TYPE_INT_RGB);
    final Graphics2D g=out.createGraphics();
    final Scanner in=new Scanner(System.in).useLocale(Locale.ROOT);
    static String f(String s,Object...args){return String.format(Locale.ROOT,s,args);}
    void text(String s,double x,double y,int size,int c,boolean right,int w){
        Font font=new Font(size>31?"Georgia":"Helvetica Neue",size==17?Font.BOLD:Font.PLAIN,size);
        double a=font.getStringBounds(s,g.getFontRenderContext()).getWidth();
        if(a>w) {
            if(a>1.35*w)throw new IllegalStateException("Long label "+s);
            font=font.deriveFont((float)(size*w/a));a=w;
        }
        g.setFont(font);g.setColor(new Color(c));g.drawString(s,(float)(x-(right?a:0)),(float)y);
    }
    void line(double x,double y,double x1,double y1){
        g.setColor(new Color(LINE));g.draw(new Line2D.Double(x,y,x1,y1));
    }
    void box(double x,double y,double w,double h,int c){
        g.setColor(new Color(c));g.fill(new Rectangle2D.Double(x,y,w,h));
    }
    void phase(Path dir,boolean vi) throws Exception {
        var image=ImageIO.read(dir.resolve(vi?"VI/UHD/11-geometry.png":"V/UHD/09-geometry.png").toFile());
        if(image.getWidth()!=3840||image.getHeight()!=2160)throw new IllegalArgumentException("Image dimensions");
        text(vi?"VI    With face mechanics":"V    Inherited calculation",0,170,27,vi?YES:GOLD,false,490);
        text("Side contact   0.000 cm²",864,170,20,DIM,true,320);
        // Existing left-hand section with its reference tin. No retouching.
        g.drawImage(image,0,187,398,457,248,474,1840,1554,null);
        double[] xs={466,571,670,769,866};
        String[] cols={"Ring","Area mm²","Δp kPa","Lift N","Wt N"};
        for(int k=0;k<5;k++)text(cols[k],xs[k],217,17,DIM,true,84);
        double force=0,weight=0;
        double[] edges=new double[5];
        for(int i=0;i<4;i++){
            double a=in.nextDouble(),b=in.nextDouble(),area=in.nextDouble();
            double p=in.nextDouble(),lift=in.nextDouble(),wt=in.nextDouble();
            force+=lift;weight+=wt;
            edges[i]=a;edges[i+1]=b;
            int y=261+i*42;
            String[] values={""+i,f("%.1f",area),f("%.3f",p),f("%.3f",lift),f("%.3f",wt)};
            for(int k=0;k<5;k++)text(values[k],xs[k],y,21,k==3?GOLD:TEXT,true,90);
        }
        line(423,404,865,404);
        text("Sum",425,436,21,DIM,false,105);
        text(f("%.3f",force),769,436,25,GOLD,true,124);
        text(f("%.3f",weight),866,436,22,TEXT,true,85);
        double offset=in.nextDouble();
        int n=in.nextInt();
        text("MATERIAL    /    GEOMETRIC REACHABILITY",0,494,17,DIM,false,415);
        text("CONDITIONAL STATIC CHECK",427,494,17,DIM,false,430);
        double base=715, unit=7.25;
        for(int j=0;j<=2;j++){
            int mm=j*10;
            text(""+mm,28,base-mm*unit+5,16,DIM,true,27);
            line(34,base-mm*unit,399,base-mm*unit);
        }
        text("mm",0,526,16,DIM,false,42);
        for(int j=0;j<n;j++){
            int i=in.nextInt();
            double lo=in.nextDouble(),hi=in.nextDouble();
            box(42+edges[i]*11,base-hi*unit,(edges[i+1]-edges[i])*11,(hi-lo)*unit,in.nextInt()==1?YES:NO);
        }
        for(int i=0;i<4;i++){
            double x=42+11*edges[i];
            line(x,507,x,base);
            text("R"+i,x+11*(edges[i+1]-edges[i])/2-12,739,17,DIM,false,44);
        }
        text(f("%.3f N",force-weight),425,551,49,TEXT,false,385);
        text("Extra downward load for equilibrium",427,587,23,GOLD,false,439);
        text("if only gas pressure and weight act.",427,615,21,DIM,false,435);
        text(vi?"R2 and R3 share "+f("%.3f mm",offset)+" of material":"The basal gaps overlap by "+f("%.3f mm",-offset),427,669,21,TEXT,false,440);
        text(vi?"height. A path to the base is possible.":"at R2–R3. No roof path to the base.",427,698,21,TEXT,false,440);
        text(vi?"No traction is resolved on this bridge.":"The gap law can hold this shape numerically.",427,731,19,DIM,false,441);
    }
    void compose(Path dir) throws Exception {
        g.scale(2,2);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        box(0,0,1920,1080,BG);
        text("Gastronomica      /      THE BRITISH KITCHEN      /      SUPPORT STUDY",68,42,17,GOLD,false,835);
        text("UNINTERRUPTED OVEN      /      REMOVAL AT 1200 s",1852,42,17,DIM,true,822);
        text("What supports the roof?",66,107,50,TEXT,false,677);
        text("The computed openings persist. Neither model establishes vertical force balance.",1852,101,25,TEXT,true,1075);
        line(68,129,1852,129);line(960,151,960,747);
        g.translate(68,0);phase(dir,false);g.translate(918,0);phase(dir,true);g.translate(-986,0);
        box(68,767,16,16,YES);text("Route to base",97,782,18,TEXT,false,149);
        box(252,767,16,16,NO);text("Isolated",280,782,18,TEXT,false,115);
        text("Radial cut at 1.52× horizontal scale. Dark gaps may fall below one pixel. A route assumes touching material can transmit load.",401,782,18,DIM,false,1451);
        line(68,804,1852,804);
        text("VI    /    FACE SOLVE",68,842,17,YES,false,260);
        text("Force scales in N",68,881,22,TEXT,false,242);
        double[] terms=new double[6];
        for(int j=0;j<6;j++)terms[j]=in.nextDouble();
        String[] captions={"Spring","Viscous","Lateral","Dead load","Reaction","Solved total"};
        String[] ops={"","+","+","+","−","="};
        for(int j=0;j<6;j++){
            int x=356+253*j;
            text(captions[j],x,842,19,DIM,false,197);
            if(j>0)text(terms[j]<0?"−":ops[j],x-58,882,24,DIM,false,39);
            text(f("%.5f",Math.abs(terms[j])),x,882,31,j==5?GOLD:TEXT,false,188);
        }
        text("The face solve uses pre-step areas. Gas exchange and radial motion change the final pressure and area. The lateral term can have either sign.",68,925,20,TEXT,false,1780);
        text("Above, lift = final gauge pressure × annular area at cell 0. Weight uses dry material and liquid above each cut, including half of cell 0, at 9.80665 m/s².",68,959,20,DIM,false,1780);
        text("The mechanical dead load uses initial inventory. None of these terms demonstrates a supporting shell or a measured load path.",68,991,20,DIM,false,1780);
        line(68,1011,1852,1011);
        text("Red tin markers show release. No physical validation or food safety assessment.",68,1046,17,DIM,false,792);
        text("Alex Nicholson    /    Developed with substantial AI assistance from OpenAI Codex and ChatGPT",1852,1046,17,DIM,true,960);
        g.dispose();
        var path=dir.resolve("Support.png");
        if(Files.exists(path)||!ImageIO.write(out,"png",path.toFile()))throw new IllegalStateException("PNG output");
        var copy=ImageIO.read(path.toFile());
        if(copy.getWidth()!=3840||copy.getHeight()!=2160)throw new IllegalStateException("PNG readback");
    }
    public static void main(String[] args) throws Exception {
        ImageIO.setUseCache(false);
        new Support().compose(Path.of(args[0]));
    }
}
