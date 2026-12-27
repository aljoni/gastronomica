import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static java.lang.Math.*;

/** Orthographic section through concentric finite volumes, in millimetres.
 * Pixel columns integrate analytic annulus intersections. No mesh smoothing. */
final class Cup {
    private Cup() {}
    static final double SIN = sin(toRadians(21)), COS = cos(toRadians(21));
    static final double CUT = .22, WALL = 32, RIM = 30, PEN = .68;
    static final int INTACT=0x4fbcb5, BROKEN=0xf28a64, RELEASED=0xff826a, WET=0x6ce5d4;
    static final int ISOLATED=0xf5c86d, LINKED=0x5fd4e3, CONTACT=0x84a3af;
    static final int[] HEAT={0x29225d,0x483d8c,0x80519b,0xba4b7d,0xe96a5a,0xfaa03f,0xffd983,0xfff6d6};
    static final int[] FLOW={0x243a68,0x366b99,0x1e9fa8,0x79c99d,0xe6dc87,0xffc562,0xff8648};
    static final int[] GAS={0x28235b,0x354980,0x336fa0,0x248e9a,0x31b8ac,0x8ee6bd,0xfff1ad};
    static final int[] GEL={0x2a345a,0x525682,0x8c7193,0xde9292,0xffcca0,0xfff6ce};
    static double d(Map<String,String> r,String key) { return Double.parseDouble(r.get(key)); }
    static int i(Map<String,String> r,String key) { return Integer.parseInt(r.get(key)); }
    record Cell(int ring,int index,double ri,double ro,double low,double high,double a,double b,
                double temperature,double gauge,double gas,double dispersed,double support,boolean damaged,boolean off,
                double wet,int group) {
        Cell(Map<String,String> r) {
            this(i(r,"ring"),i(r,"cell"),d(r,"inner_mm"),d(r,"outer_mm"),d(r,"low_mm"),d(r,"high_mm"),
                    d(r,"gap_low_mm"),d(r,"gap_high_mm"),d(r,"temp_C"),(d(r,"pressure_Pa")-101325)/1000,
                    100*d(r,"gas_fraction"),100*d(r,"dispersed"),100*d(r,"support"),d(r,"broken")==1,d(r,"detached")==1,
                    d(r,"contact_m2"),i(r,"group"));
        }
    }
    static final class Body {
        final List<List<Cell>> rings = new ArrayList<>();
        final java.util.Map<Integer,Integer> count=new java.util.HashMap<>();
        final Map<String,String> frame;
        Body(Map<String,String> row) { frame=row; }
        double value(String k) { return d(frame,k); }
        double height(int j) { return rings.get(j).getLast().high; }
        void add(Cell c) {
            if (c.ring==rings.size()) rings.add(new ArrayList<>());
            var ring=rings.get(c.ring);
            if (ring.size()!=c.index) throw new IllegalStateException("Expected sequential cells");
            ring.add(c);
            if (c.group>=0) count.merge(c.group,1,Integer::sum);
        }
    }
    record View(String id,String name,String units,int[] palette,double lo,double hi,String note) {
        double scalar(Cell c) {
            return switch(id) {
                case "temperature" -> c.temperature;
                case "pressure" -> c.gauge;
                case "gas" -> c.gas;
                case "dispersed" -> c.dispersed;
                case "setting" -> c.support;
                default -> throw new IllegalStateException(id);
            };
        }
        int sample(double t) {
            double v=clamp(t,0.,1.)*(palette.length-1);
            int k=min((int)v,palette.length-2);
            return mix(palette[k],palette[k+1],v-k);
        }
        int tone(Cell c) {
            return switch(id){
                case "geometry" -> 0xefcc97;
                case "contact" -> CONTACT;
                case "links" -> 0x4c6069;
                case "damage" -> c.damaged?BROKEN:INTACT;
                default -> sample((scalar(c)-lo)/(hi-lo));
            };
        }
    }
    static int rgb(double r,double g,double b) {
        return clamp((int)(r+.5),0,255)<<16 | clamp((int)(g+.5),0,255)<<8 | clamp((int)(b+.5),0,255);
    }
    static int mix(int a,int b,double t){
        return rgb((a>>16)*(1-t)+(b>>16)*t,(a>>8&255)*(1-t)+(b>>8&255)*t,(a&255)*(1-t)+(b&255)*t);
    }
    static int dim(int a,double k){
        return rgb((a>>16)*k,(a>>8&255)*k,(a&255)*k);
    }
    // z vertical, eye in negative y, positive z. Retain y >= CUT*x.
    private record Slice(int ring,double front,double back,double nx,double ny,boolean section){}
    private static final int METAL=-1;
    private static void segment(List<Slice> spans,int ring,double x,double start,double end,boolean inner) {
        double y=max(start,x*CUT);
        if(y>=end) return;
        boolean section=y==x*CUT;
        double a=section?CUT:inner?-x:x,b=section?-1:inner?-y:y;
        double inverse=1/sqrt(a*a+b*b);
        spans.add(new Slice(ring,y,end,a*inverse,b*inverse,section));
    }
    private static void intersect(List<Slice> spans,int ring,double x,double inner,double outer) {
        if(abs(x)>=outer) return;
        double far=sqrt(outer*outer-x*x);
        if(abs(x)<inner) {
            double near=sqrt(inner*inner-x*x);
            segment(spans,ring,x,-far,-near,false);
            segment(spans,ring,x,near,far,true);
        } else segment(spans,ring,x,-far,far,false);
    }
    private static int steel(double x,double z,Slice s,boolean horizontal){
        if(horizontal) return mix(0x879598,0xfff1d6,.4+.4*cos(x*.15));
        if(s.section) return mix(0x75848b,0xd6d6c6,.24+.56*clamp(z/RIM,0.,1.));
        double h=.35+.14*s.ny-.19*s.nx;
        // Broad area lights on an ideal cylindrical reference surface.
        h+=.52*exp(-pow((s.nx-.73)/.16,2))+.22*exp(-pow((s.nx+.27)/.32,2));
        h*=.45+.52*clamp((z+4)/RIM,0.,1.);
        h+=.13*exp(-pow((s.nx+.72)/.12,2));
        return mix(0x192224,0xd5d8d6,clamp(h,0.,1.));
    }
    private static final class Column {
        final int[] pixels;
        final Body body;
        final View view;
        final double scale,origin,step;
        final List<Slice> spans = new ArrayList<>();
        final boolean natural,showGaps,network;
        double x,cut;
        Column(int count,double scale,double origin,Body body,View view){
            this.pixels=new int[count];this.scale=scale;this.origin=origin;
            this.step=1/scale;this.body=body;this.view=view;
            natural=view.id.equals("geometry");
            network=view.id.equals("links");
            showGaps=network||view.id.equals("pressure")||view.id.equals("gas");
        }
        int edge(double y,double z) {
            return clamp((int)ceil(origin-(y*SIN+z*COS)*scale-.5),0,pixels.length);
        }
        double height(int k,double y){return ((origin-k-.5)*step-y*SIN)/COS;}
        double depth(int k,double z){return ((origin-k-.5)*step-z*COS)/SIN;}
        void metal(Slice s,double lo,double hi) {
            int a=edge(s.back,hi),b=edge(s.front,hi),c=edge(s.front,lo);
            for(int i=a;i<b;i++) pixels[i]=steel(x,hi,s,true);
            for(int i=b;i<c;i++) pixels[i]=steel(x,height(i,s.front),s,false);
        }
        void material(Slice s,Cell c,double lo,double hi,boolean top,double ceiling,int color) {
            int a=edge(s.back,hi),b=edge(s.front,hi),d=edge(s.front,lo);
            if(top) {
                for(int k=a;k<b;k++) {
                    double y=depth(k,hi),r=sqrt(x*x+y*y);
                    // A shading cue from the highest surrounding rim and neighbouring ledges.
                    // A flat, unbroken surface must not acquire artificial concentric bands.
                    double rim=max(0,RIM-hi);
                    double ao=.30*rim/(rim+.12+3.5*max(0,WALL-r));
                    for(var ring:body.rings){
                        Cell edge=ring.getLast();
                        if(edge.high<=hi||edge.ring==s.ring)continue;
                        double distance=max(edge.ri-r,r-edge.ro);
                        ao=max(ao,.26*(edge.high-hi)/(edge.high-hi+.12+2.*max(0,distance)));
                    }
                    double light=(.97-.07*x/WALL+.065*y/WALL)*(1-ao);
                    if(ceiling>0) light*=.17+.57*exp(-max(0,y-cut)/(.01+.8*ceiling));
                    pixels[k]=dim(mix(color,0xfffdf2,.15),light);
                }
            }
            if(!s.section) {
                double foot=s.ring==0?0:body.height(s.ring-1);
                for(int k=b;k<d;k++) {
                    double z=height(k,s.front);
                    double key=.58+.24*max(0,-.69*s.nx-.55*s.ny)+.14*max(0,.8*s.nx+.36*s.ny);
                    double shade=1-.33*exp(-max(0,z-foot)*.65);
                    pixels[k]=dim(color,key*shade);
                }
                return;
            }
            for(int k=b;k<d;k++) {
                double z=height(k,s.front);
                if(natural) {
                    double side=max(0,WALL-abs(x)*sqrt(1+CUT*CUT));
                    double ao=.16*exp(-side*.9)+.11*exp(-z*.7);
                    pixels[k]=dim(color,.9-.08*x/WALL+.082*z/RIM-ao);
                } else pixels[k]=color;
            }
        }
        void layer(Slice s) {
            List<Cell> ring=body.rings.get(s.ring);
            for(Cell c:ring) {
                int color=view.tone(c);
                if(!s.section&&!natural) color=mix(color,0x84867d,.33);
                boolean top=c==ring.getLast();
                if(c.b>c.a){
                    material(s,c,c.low,c.a,true,c.b-c.a,color);
                    material(s,c,c.b,c.high,top,0,color);
                } else material(s,c,c.low,c.high,top,0,color);
            }
        }
        void overlay(Slice s) {
            List<Cell> ring=body.rings.get(s.ring);
            for(Cell c:ring){
                double radius=abs(x)*sqrt(1+CUT*CUT);
                double wallDistance=WALL-radius;
                if((natural||view.id.equals("damage")||view.id.equals("contact"))
                        && wallDistance<(view.id.equals("contact")?.74:.36) && s.ring==body.rings.size()-1) {
                    int status=c.off?RELEASED:WET;
                    if(c.off||c.wet>0) {
                        for(int j=0;j<2;j++) {
                            double lo=j==0?c.low:c.b,hi=min(RIM,j==0?c.a:c.high);
                            int stop=edge(cut,lo);
                            for(int k=edge(cut,hi);k<stop;k++)pixels[k]=status;
                        }
                    }
                }
                if(c.b<=c.a)continue;
                int top=edge(cut,c.b),bottom=edge(cut,c.a);
                double d=min(c.ro-radius,c.ri>0?radius-c.ri:100.);
                int color=network?(body.count.get(c.group)==1?ISOLATED:LINKED):showGaps?view.tone(c):0;
                for(int k=top;k<bottom;k++){
                    double z=height(k,cut);
                    if(showGaps)pixels[k]=color;
                    else pixels[k]=mix(pixels[k],0x061317,natural?.11:.49);
                    // Mark a numerical boundary, even where two openings appear adjacent.
                    if(d<.085) {
                        // A shared graph label is neither a common pressure nor a common gas volume.
                        int next=radius-c.ri < c.ro-radius?s.ring-1:s.ring+1;
                        if(next<0||next>=body.rings.size())continue;
                        boolean joint=false;
                        if(c.group>=0)for(Cell adjacent:body.rings.get(next)){
                            if(adjacent.group==c.group && z>adjacent.a && z<adjacent.b)joint=true;
                        }
                        if(!joint || (int)(z*1.6)%2==0)
                            pixels[k]=showGaps?0x0d131a:0xf3e8cb;
                        else pixels[k]=mix(pixels[k],0x080d10,.30);
                    }
                }
            }
        }
        void trace(double x,int background){
            this.x=x;cut=CUT*x;
            java.util.Arrays.fill(pixels,background);
            spans.clear();
            intersect(spans,METAL,x,WALL,WALL+PEN);
            for(List<Cell> ring:body.rings){
                Cell c=ring.getFirst();
                intersect(spans,c.ring,x,c.ri,c.ro);
            }
            double half=sqrt(max(0,(WALL+PEN)*(WALL+PEN)-x*x));
            if(half>cut && half>0)metal(new Slice(METAL,max(-half,cut),half,0,-1,true),-PEN,0);
            spans.sort(Comparator.comparingDouble(Slice::front).reversed());
            for(Slice s:spans){
                if(s.ring==METAL)metal(s,0,RIM);
                else layer(s);
            }
            for(Slice s:spans)if(s.section && s.ring>=0)overlay(s);
        }
    }
    static BufferedImage draw(int w,int h,double base,double scale,Body body,View view,int background){
        final int samples=3;
        var image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        int[] data=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        var column=new Column(h*samples,scale*samples,base*samples,body,view);
        int[] red=new int[h],green=new int[h],blue=new int[h];
        for(int x=0;x<w;x++){
            for(int p=0;p<samples;p++){
                column.trace((x+(p+.5)/samples-w*.5)/scale,background);
                for(int y=0;y<h;y++)for(int q=0;q<samples;q++){
                    int v=column.pixels[y*samples+q];
                    red[y]+=v>>16;green[y]+=v>>8&255;blue[y]+=v&255;
                }
            }
            for(int y=0;y<h;y++){
                double area=samples*samples;
                data[y*w+x]=rgb(red[y]/area,green[y]/area,blue[y]/area);
                red[y]=green[y]=blue[y]=0;
            }
        }
        return image;
    }
}
