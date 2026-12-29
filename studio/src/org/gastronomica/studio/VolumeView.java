package org.gastronomica.research;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.stream.IntStream;

import static java.lang.Math.*;

/**
 * Orthographic traversal of a cell-constant scalar and its oil saturation.
 * Supply stable x-fastest arrays for the duration of a call. No simulation state is advanced.
 */
public final class VolumeView {
    private VolumeView() {}
    public record Grid(int n, double[] saturation, double[] values, double lo, double hi) {
        public Grid {
            if(n<=0 || saturation.length!=Math.multiplyExact(Math.multiplyExact(n,n),n)
                    || values.length!=saturation.length || !(lo<hi && Double.isFinite(hi-lo)))
                throw new IllegalArgumentException("Need a cubic field and a finite display range");
        }
    }
    /** Degrees, display scale, X/Y/Z = 0/1/2, zero-based layer, mode, cell lines and selected linear index. */
    public record Camera(double yaw,double tilt,double zoom,int axis,int layer,int mode,boolean grid,int probe) {
        public Camera {
            if(!Double.isFinite(yaw) || !(abs(tilt)<=90) || !(zoom>0 && Double.isFinite(zoom))
                    || axis<0 || axis>2 || mode<0 || mode>3 || layer<0 || probe< -1)
                throw new IllegalArgumentException("Invalid viewing parameters");
        }
    }
    public static final int VOLUME=0, CUT=1, SLICE=2, AMBER=3;
    public static final int MISSING=0x56717c;
    private static final int[] LUT={0x172843,0x314674,0x6e5682,0xb15f71,0xe98458,0xfec473,0xfff4c0};
    private static final double[] LINEAR=new double[256];
    private static final int[] SRGB=new int[8193];
    static {
        for(int i=0;i<LINEAR.length;i++){
            double x=i/255.;
            LINEAR[i]=x<=.04045?x/12.92:pow((x+.055)/1.055,2.4);
        }
        for(int i=0;i<SRGB.length;i++){
            double x=i/8192.;
            SRGB[i]=(int)round(255*(x<=.0031308?12.92*x:1.055*pow(x,1./2.4)-.055));
        }
    }
    /** Only the display saturates beyond its scale. An unavailable scalar has its own colour. */
    public static int rgb(double unit){
        if(Double.isNaN(unit))return MISSING;
        double x=clamp(unit,0.,1.)*(LUT.length-1);
        int i=min((int)x,LUT.length-2),out=0;
        for(int b=0;b<=16;b+=8)
            out|=(int)round(((LUT[i]>>b)&255)*(1-x+i)+((LUT[i+1]>>b)&255)*(x-i))<<b;
        return out;
    }
    private static int encode(double linear){return SRGB[min(8192,(int)(linear*8192+.5))];}
    private static int scalar(Grid g,int i){return rgb((g.values[i]-g.lo)/(g.hi-g.lo));}

    /** Physical colour is never inferred. Amber uses a deliberately illustrative two-light extinction rule. */
    private static final class Optics {
        final double[] density,red,green,blue;
        static double opacity(double s,int n,boolean amber){
            if(!(s>=0&&s<=1))throw new IllegalArgumentException("Invalid display saturation");
            return (amber?16*s*s+4*s:6*s)/n;
        }
        Optics(Grid g,boolean amber){
            int size=g.saturation.length,n=g.n;
            red=new double[size];green=new double[size];blue=new double[size];density=new double[size];
            double[] above=amber?new double[n*n]:null;
            for(int z=n-1;z>=0;z--)for(int y=0;y<n;y++){
                double fromLeft=0;
                for(int x=0;x<n;x++){
                    int j=y*n+x,i=z*n*n+j;
                    double s=g.saturation[i];
                    if(!(s>=0 && s<=1) || Double.isInfinite(g.values[i]))
                        throw new IllegalArgumentException("Invalid field at cell "+i);
                    if(s==0) continue;
                    density[i]=opacity(s,n,amber);
                    if(amber){
                        double top=exp(-12*(above[j]+.5*s)/n),side=exp(-17*(fromLeft+.5*s)/n);
                        double rim=side*top;
                        above[j]+=s;fromLeft+=s;
                        red[i]=.125+.595*top+.28*side;
                        green[i]=.015+.385*top*top+.075*side+.255*rim;
                        blue[i]=.002+.065*top*top+.017*side+.307*rim*rim;
                    }else{
                        int c=scalar(g,i);
                        red[i]=LINEAR[c>>>16];green[i]=LINEAR[c>>>8&255];blue[i]=LINEAR[c&255];
                    }
                }
            }
        }
    }
    private static double clean(double v){return abs(v)<1e-14?0:v;}
    private static final class Projection {
        final int n,w,h,axis,a,b;
        final Camera c;
        final double[] right,up,front,low=new double[3],high;
        final double scale,plane;
        Projection(Grid g,Camera c,int w,int h){
            n=g.n;this.c=c;this.w=w;this.h=h;
            if(w<=0||h<=0||c.layer>=n||c.probe>=g.saturation.length)
                throw new IllegalArgumentException("Display, section or probe out of range");
            axis=c.axis;a=axis==0?1:0;b=axis==2?1:2;
            if(c.mode==SLICE){
                right=new double[3];up=new double[3];front=new double[3];
                right[a]=1;up[b]=1;front[axis]=1;
            }else{
                double cy=clean(cos(toRadians(c.yaw))),sy=clean(sin(toRadians(c.yaw)));
                double ct=clean(cos(toRadians(c.tilt))),st=clean(sin(toRadians(c.tilt)));
                right=new double[]{cy,sy,0};
                up=new double[]{-sy*st,cy*st,ct};
                front=new double[]{sy*ct,-cy*ct,st};
            }
            high=new double[]{n,n,n};
            plane=front[axis]>=0?c.layer+1:c.layer;
            if(c.mode==CUT){
                if(front[axis]>=0)high[axis]=plane;
                else low[axis]=plane;
            }
            double span=(c.mode==SLICE?1.:sqrt(3))*n;
            scale=c.zoom*min(w,h)*.926/span;
            if(!(scale>0 && Double.isFinite(scale*n)))throw new IllegalArgumentException("Invalid zoom");
        }
        Point2D project(double[] p){
            double x=w*.5,y=h*.5;
            for(int i=0;i<3;i++){
                x+=scale*(p[i]-n*.5)*right[i];
                y-=scale*(p[i]-n*.5)*up[i];
            }
            return new Point2D.Double(x,y);
        }
        double[] section(double u,double v){
            double[] p=new double[3];p[a]=u;p[b]=v;p[axis]=plane;return p;
        }
        int locate(double u,double v){
            if(front[axis]==0)return -1;
            double t=(plane-n*.5-u*right[axis]-v*up[axis])/front[axis];
            double r=n*.5+u*right[a]+v*up[a]+t*front[a];
            double s=n*.5+u*right[b]+v*up[b]+t*front[b];
            if(!(r>=0&&r<n&&s>=0&&s<n))return -1;
            return index((int)r,(int)s);
        }
        int index(int i,int j){
            return switch(axis){
                case 0->c.layer+n*(i+n*j);
                case 1->i+n*(c.layer+n*j);
                default->i+n*(j+n*c.layer);
            };
        }
        double u(double px){return (px-w*.5)/scale;}
        double v(double py){return (h*.5-py)/scale;}
        private static double entry(double x,double d,double lo,double hi){
            return d>0?(lo-x)/d:d<0?(hi-x)/d:x>=lo&&x<hi?Double.NEGATIVE_INFINITY:Double.POSITIVE_INFINITY;
        }
        private static double exit(double x,double d,double lo,double hi){
            return d>0?(hi-x)/d:d<0?(lo-x)/d:Double.POSITIVE_INFINITY;
        }
        private static double crossing(double x,int i,double d){
            return d==0?Double.POSITIVE_INFINITY:((d>0?i+1:i)-x)/d;
        }

        // Walk exact ray-cell chord lengths from the viewer inward. A tie crosses multiple faces.
        int trace(double u,double v,Optics o,int bg,Grid selection){
            boolean picking=selection!=null;
            double dx=-front[0],dy=-front[1],dz=-front[2];
            double x=n*.5+right[0]*u+up[0]*v,y=n*.5+right[1]*u+up[1]*v,z=n*.5+up[2]*v;
            double t=max(entry(x,dx,low[0],high[0]),max(entry(y,dy,low[1],high[1]),entry(z,dz,low[2],high[2])));
            double end=min(exit(x,dx,low[0],high[0]),min(exit(y,dy,low[1],high[1]),exit(z,dz,low[2],high[2])));
            if(t>=end)return picking?-1:bg;
            int ix=clamp((int)(x+t*dx),(int)low[0],(int)high[0]-1);
            int iy=clamp((int)(y+t*dy),(int)low[1],(int)high[1]-1);
            int iz=clamp((int)(z+t*dz),(int)low[2],(int)high[2]-1);
            double tx=crossing(x,ix,dx),ty=crossing(y,iy,dy),tz=crossing(z,iz,dz);
            int sx=dx>0?1:-1,sy=dy>0?1:-1,sz=dz>0?1:-1;
            double stepx=abs(1/dx),stepy=abs(1/dy),stepz=abs(1/dz);
            double r=0,g=0,b=0,through=1,best=0;
            int found=-1;
            while(t<end){
                int i=ix+n*(iy+n*iz);
                double next=min(end,min(tx,min(ty,tz)));
                double optical=picking?Optics.opacity(selection.saturation[i],n,c.mode==AMBER):o.density[i];
                if(optical>0&&next>t){
                    double weight=through*(-expm1(-optical*(next-t)));
                    if(picking){
                        if(weight>best){found=i;best=weight;}
                    }else{
                        double line=0;
                        if(c.grid&&c.mode!=CUT){
                            // Edge proximity on the entry face. No lines across empty cells.
                            double hx=x+t*dx,hy=y+t*dy,hz=z+t*dz;
                            double u0=abs(hx-rint(hx)),v0=abs(hy-rint(hy)),w0=abs(hz-rint(hz));
                            double toEdge=min(max(u0,v0),max(w0,min(u0,v0)));
                            double half=max(.68,.0016*min(w,h));
                            line=.28*min(1.,scale/(7*half))*clamp(half+.5-toEdge*scale,0.,1.);
                        }
                        double body=weight*(1-line),accent=weight*line;
                        r+=body*o.red[i]+accent;g+=body*o.green[i]+.885*accent;b+=body*o.blue[i]+.63*accent;
                    }
                    through-=weight;
                }
                if(next>=end)break;
                if(tx==next){ix+=sx;if(ix<low[0]||ix>=high[0])break;tx+=stepx;}
                if(ty==next){iy+=sy;if(iy<low[1]||iy>=high[1])break;ty+=stepy;}
                if(tz==next){iz+=sz;if(iz<low[2]||iz>=high[2])break;tz+=stepz;}
                t=max(t,next);
            }
            if(picking)return found;
            if(through==1)return bg;
            return encode(r+through*LINEAR[bg>>>16])<<16 |
                   encode(g+through*LINEAR[bg>>>8&255])<<8 |
                   encode(b+through*LINEAR[bg&255]);
        }
    }

    /** Local coordinates. Section modes select only the exposed plane. Volume modes select peak contribution. */
    public static int pick(int width,int height,Grid data,Camera camera,double x,double y){
        if(!(x>=0&&x<width&&y>=0&&y<height))return -1;
        var p=new Projection(data,camera,width,height);
        if(camera.mode==CUT || camera.mode==SLICE)return p.locate(p.u(x),p.v(y));
        return p.trace(p.u(x),p.v(y),null,0,data);
    }

    private static int background(double x,double y){
        double l=max(0,1-x*x-y*y);
        return 0x091620+((int)(10*l)<<16)+((int)(22*l)<<8)+(int)(28*l);
    }
    private static void edge(Graphics2D g,Point2D a,Point2D b){g.draw(new Line2D.Double(a,b));}
    private static void frame(Graphics2D g,Projection p){
        double n=p.n;
        var camera=p.c;
        float s=(float)max(.8,min(p.w,p.h)/575.);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        if(camera.mode!=SLICE){
            Shape clip=g.getClip();
            if(camera.mode==CUT&&p.front[p.axis]!=0){
                // Keep the actual specimen grid free of hidden edges.
                Path2D mask=new Path2D.Double(Path2D.WIND_EVEN_ODD);
                mask.append(new Rectangle(0,0,p.w,p.h),false);
                var c0=p.project(p.section(0,0));
                mask.moveTo(c0.getX(),c0.getY());
                for(double[] pt:new double[][]{p.section(n,0),p.section(n,n),p.section(0,n)}){
                    var q=p.project(pt);mask.lineTo(q.getX(),q.getY());
                }
                mask.closePath();g.setClip(mask);
            }
            for(int d=0;d<3;d++)for(int q=0;q<4;q++){
                int a=(d+1)%3,b=(d+2)%3;
                double[] origin=new double[3];origin[a]=q%2*n;origin[b]=q/2*n;
                var dest=origin.clone();dest[d]=n;
                boolean near=(p.front[a]*(origin[a]-n*.5)>0)||(p.front[b]*(origin[b]-n*.5)>0);
                boolean ghost=camera.mode==CUT && (origin[p.axis]<p.low[p.axis]||dest[p.axis]>p.high[p.axis]);
                g.setColor(new Color(157,210,221,ghost?68:near?110:40));
                g.setStroke(ghost?new BasicStroke(s,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER,5,
                    new float[]{4*s,5*s},0):new BasicStroke(near?s*1.15f:s));
                edge(g,p.project(origin),p.project(dest));
            }
            g.setClip(clip);
        }
        boolean section=camera.mode==SLICE||camera.mode==CUT;
        if(section&&p.front[p.axis]!=0){
            var a=p.project(p.section(0,0));var b=p.project(p.section(n,0));
            var c=p.project(p.section(n,n));var d=p.project(p.section(0,n));
            g.setStroke(new BasicStroke(1.35f*s));g.setColor(new Color(209,247,238,210));
            edge(g,a,b);edge(g,b,c);edge(g,c,d);edge(g,d,a);
            if(camera.grid){
                float xLines=(float)min(1,p.scale*abs(p.front[p.axis])/(3*s));
                g.setStroke(new BasicStroke(.8f*s));g.setColor(new Color(231,249,245,round(62*xLines)));
                for(int i=1;i<p.n;i++){
                    edge(g,p.project(p.section(i,0)),p.project(p.section(i,n)));
                    edge(g,p.project(p.section(0,i)),p.project(p.section(n,i)));
                }
            }
        }
        if(p.w>=270&&p.h>=270&&p.c.zoom<=1.12&&(!section||camera.mode==CUT||p.w>p.h*1.5)){
            double ox=50*s,oy=p.h-51*s,length=31*s;
            g.setFont(new Font("SansSerif",Font.BOLD,1).deriveFont(12*s));
            for(int k=0;k<3;k++){
                double dx=p.right[k],dy=-p.up[k];
                if(hypot(dx,dy)<.16)continue;
                double x=ox+dx*length,y=oy+dy*length;
                g.setStroke(new BasicStroke(1.3f*s));
                g.setColor(new Color(new int[]{0x89e6cd,0xffb665,0xabcef0}[k]));
                g.draw(new Line2D.Double(ox,oy,x,y));
                g.fill(new Ellipse2D.Double(x-1.8*s,y-1.8*s,3.6*s,3.6*s));
                double norm=hypot(dx,dy);
                g.drawString("XYZ".substring(k,k+1),(float)(x+dx/norm*11*s-4*s),(float)(y+dy/norm*11*s+4*s));
            }
        }
        if(camera.probe!=-1){
            int i=camera.probe;
            double[] point={i%p.n+.5,i/p.n%p.n+.5,i/(p.n*p.n)+.5};
            if(section){
                if((int)point[p.axis]!=camera.layer||p.front[p.axis]==0)return;
                point[p.axis]=p.plane;
            }
            var center=p.project(point);
            double r=s*6;
            var cursor=new Ellipse2D.Double(center.getX()-r,center.getY()-r,2*r,2*r);
            g.setStroke(new BasicStroke(4*s));g.setColor(new Color(7,18,25,235));g.draw(cursor);
            g.setStroke(new BasicStroke(1.9f*s));g.setColor(new Color(255,250,220));g.draw(cursor);
        }
    }
    /** Render at the device resolution even inside a scaled cinematic/HiDPI panel. */
    public static void paint(Graphics2D source,int x,int y,int width,int height,Grid data,Camera camera){
        if(width<=0||height<=0)return;
        var tr=source.getTransform();
        int w=toIntExact(max(1L,round(width*hypot(tr.getScaleX(),tr.getShearY()))));
        int h=toIntExact(max(1L,round(height*hypot(tr.getScaleY(),tr.getShearX()))));
        var p=new Projection(data,camera,w,h);
        var pixels=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        int[] rgb=((DataBufferInt)pixels.getRaster().getDataBuffer()).getData();
        var optics=new Optics(data,camera.mode==AMBER);
        var rows=IntStream.range(0,h);
        if(rgb.length>65536)rows=rows.parallel();
        rows.forEach(j->{
            double v=p.v(j+.5);
            for(int i=0,k=j*w;i<w;i++,k++){
                double u=p.u(i+.5);
                if(camera.mode==CUT||camera.mode==SLICE){
                    int cell=p.locate(u,v);
                    if(cell>=0){rgb[k]=scalar(data,cell);continue;}
                }
                int bg=background((i+.5)*2/w-1,(j+.5)*2/h-1);
                rgb[k]=camera.mode==SLICE?bg:p.trace(u,v,optics,bg,null);
            }
        });
        Graphics2D g=pixels.createGraphics();
        try{frame(g,p);}finally{g.dispose();}
        source.drawImage(pixels,x,y,width,height,null);
    }
}
