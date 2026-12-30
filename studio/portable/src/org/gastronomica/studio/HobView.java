package org.gastronomica.research;

import java.util.Arrays;
import java.util.Locale;
import java.awt.image.*;
import static java.lang.Math.*;
import org.gastronomica.PanSample;
import org.gastronomica.research.Hob.State;

/** Read-only perspective renderer. World millimetres, up +z. Every face has a pick id. */
public final class HobView {
    /** Optional host scene. Receives millimetre vertices before projection. */
    public interface Backend {
        default String device(){return "Renderer";}
        default void lens(double m){}
        boolean begin(int width,int height,Camera camera);
        void triangle(double ax,double ay,double az,double bx,double by,double bz,double cx,double cy,double cz,int rgb,int style);
        BufferedImage finish();
    }
    public static java.util.function.Supplier<Backend> factory;
    private final Backend backend=factory==null?null:factory.get();
    private static final boolean ROOM_EXPORT=Boolean.getBoolean("hob.requireRoom");
    private boolean emitting;
    private boolean nativeFrame;
    private int style=2,surface=0x313b3e;
    public String device(){return backend==null?"Detail":backend.device();}
    public boolean inRoom(){return nativeFrame;}
    public enum Environment { Automatic, Kitchen, Detail }
    final CameraPolicy policy=new CameraPolicy();
    public void environment(Environment e){policy.environment=java.util.Objects.requireNonNull(e);}
    public void lens(double m){policy.lens(m);}
    public static String warning(Camera c){return CameraPolicy.warning(c);}
    public String notice(){return policy.notice;}
    public boolean nativeFrame(){return nativeFrame;}

    /** Display choices only. A threshold applies to whole solver columns before clipping.
     * A zero cutoff includes every strictly positive column, even if subpixel. */
    public record Look(boolean reconstruct,boolean mesh,boolean neutral,double cutoffUm){
        public static final Look ORIGINAL=new Look(false,false,false,10);
        public Look{Hob.need(cutoffUm>=0 && cutoffUm<=1000,"Film cutoff must be in 0–1000 µm");}
        boolean shown(double metres){return metres>0 && metres>=cutoffUm/1e6;}
    }
    private Look look=Look.ORIGINAL;
    public void look(Look style){look=java.util.Objects.requireNonNull(style);}
    public Look look(){return look;}
    private int tilted,flatFilm;
    public String reconstruction(){
        if(!look.reconstruct())return "Native cells";
        if(s==null||s.oil==null&&s.rig==null)return "Native only · no free surface";
        String b=s.rig!=null?"Q1 top":"";
        if(tilted+flatFilm==0)return b.isEmpty()?"No visible film":b;
        return b+(b.isEmpty()?"":" · ")+(tilted==0?"Flat film only":tilted+" slopes · "+flatFilm+" flat");
    }
    public enum Field { Culinary, Temperature, Transition, Depth, Viscosity, Liquid, Stress, Shift }
    private record Ledger(double mobileG,double outMl,double shownMl,double hiddenMl,int shown,int wet) {}
    private static Ledger ledger(State s,Look look){
        double mobileG=0,shownMl=0,hiddenMl=0;
        int shown=0,wet=0;
        if(s.rig!=null){
            var body=s.rig.body();
            int n=s.p.n();
            for(int k=0;k<n*n*n;k++)mobileG+=body.mobileKg(k)*1000;
            var f=s.rig.film();
            for(int k=0;k<f.nx()*f.nx();k++)if(f.mass(k)>0){
                double v=1e6*f.mass(k)/org.gastronomica.IslandFilm.RHO;
                wet++;
                if(look.shown(f.height(k))){shownMl+=v;shown++;}else hiddenMl+=v;
            }
        }else if(s.oil!=null){
            double pitch=2*org.gastronomica.PanOil.R/s.p.n();
            for(double h:s.oil.depth())if(h>0){
                double v=1e6*pitch*pitch*h;
                wet++;
                if(look.shown(h)){shownMl+=v;shown++;}else hiddenMl+=v;
            }
        }
        return new Ledger(mobileG,s.filmMl(),shownMl,hiddenMl,shown,wet);
    }
    public static String inventory(State s,Look look){
        if(s.rig==null&&s.oil==null)return s.column==null?"Empty pan":"Transition index only · no liquid inventory";
        Ledger l=ledger(s,look);
        String body=s.rig==null?"Oil ":fmt("Inside %.4f g · Out ",l.mobileG);
        return body+fmt("%.5f mL · Drawn %.5f mL · Below %.4g µL",l.outMl,l.shownMl,l.hiddenMl*1000);
    }
    public static String report(State s,Look look){
        StringBuilder msg=new StringBuilder(fmt("Observation %d s    •    Centre %.3f °C    •    Absorbed %.3f J%n",s.tick,s.pan.at(0),s.pan.inputJ()));
        if(s.rig==null&&s.oil==null){
            return msg.append(s.column==null?"Empty pan. No material inventory.":
                fmt("Mean transition index %.4f. The fixed disk supplies no liquid mass or release field.",s.index())).toString();
        }
        Ledger l=ledger(s,look);
        if(s.rig!=null){
            var b=s.rig.body();var f=s.rig.film();
            double vol=Arrays.stream(b.volume()).sum()*1e6;
            double inside=b.mass()*1000,external=f.mass()*1000,mobile=f.liquidMass()*1000;
            msg.append(fmt("%nSynthetic body    •    %s%n",s.patchMap==null?"instrumented insert":"direct contact"));
            msg.append(fmt("Peak height %.3f mm (%+.2f%%)    •    Contact %.2f mm² (%+.2f%%)%n",b.height()*1000,(b.height()/.020-1)*100,b.contact()*1e6,(b.contact()/.0004-1)*100));
            msg.append(fmt("Volume %.6f mL (%+.2f%%)    •    Bulk density %.2f kg/m³%n",vol,(vol/8-1)*100,inside*1000/vol));
            msg.append(fmt("Body %.6f g (%+.2f%%)    •    Body + film %.6f g%n",inside,(inside/7.2-1)*100,inside+external));
            msg.append(fmt("Active material originally 1.440 g    •    Matrix 5.760 g%n"));
            msg.append(fmt("Liquid retained inside %.6f g (%.2f%% of body)%n",l.mobileG,100*l.mobileG/inside));
            msg.append(fmt("Released %.6f g    •    External liquid %.6f g    •    Fixed %.6f g%n",external,mobile,external-mobile));
            msg.append(fmt("Total liquid %.6f g    •    Mean transition index %.4f%n",l.mobileG+mobile,s.index()));
            msg.append("The index includes past withdrawals. Interior liquid need not have an outlet.\n");
            msg.append("No route under the body or beyond the local 60 mm square. Outside this domain 0 mL.\n");
            msg.append("For Direct vs Continue, the tiny release difference changes sign with the film grid.\n");
        }else{
            msg.append("\nFree oil starts outside. No specimen or withdrawal. No rim escape.\n");
            msg.append("Viscosity follows local metal temperature. Oil heat capacity is omitted.\n");
            msg.append("Inclination changes the gravity vector. The view stays in pan coordinates.\n");
        }
        msg.append(fmt("%nFilm cutoff %.4g µm    •    %d of %d occupied cells included%n",look.cutoffUm,l.shown,l.wet));
        msg.append(fmt("All %.7f mL    •    Drawn %.7f mL    •    Below %.6g µL%n",l.outMl,l.shownMl,l.hiddenMl*1000));
        msg.append("Full inventory before section, projection and occlusion. Subpixel films can be invisible.\n");
        if(look.reconstruct())msg.append("Display only. Bilinear body top where available. Limited film slopes on full cells.\nDry neighbours, cut cells and isolated traces constrain or disable slopes. Steps can remain.\n");
        msg.append("No inferred wetting, lift, commercial butter behaviour or calibrated appearance.");
        return msg.toString();
    }

    public record Camera(double yaw,double pitch,double distance,double cx,double cy,double cz,boolean section) {
        public Camera {
            Hob.need(abs(yaw)<=3600 && abs(pitch)<=90 && distance>=45 && distance<=2000 &&
                abs(cx)<=500 && abs(cy)<=500 && abs(cz)<=150,"Camera outside stage");
        }
    }
    static final Camera HOME=new Camera(-27,39,545,29,0,10,false);
    static final int WALL=1<<28, TILE=2<<28, FILM=3<<28, SPEC=4<<28;
    static String fmt(String f,Object... args){return String.format(Locale.ROOT,f,args);}
    static int rgb(double r,double g,double b){
        return min(255,max(0,(int)(r+.5)))<<16 | min(255,max(0,(int)(g+.5)))<<8 | min(255,max(0,(int)(b+.5)));
    }
    static int scale(int a,double v,double l){
        return rgb((a>>16)*v+l,((a>>8)&255)*v+l,(a&255)*v+l);
    }
    static int mix(int a,int b,double x){
        double t=min(1,max(0,x)),u=1-t;
        return rgb((a>>16)*u+(b>>16)*t,((a>>8)&255)*u+((b>>8)&255)*t,(a&255)*u+(b&255)*t);
    }
    static final int[] HEAT={0x233064,0x12668b,0x129d9d,0x73d1ae,0xffdb7f,0xf5814a,0xcf3447};
    static final int[] PHASE={0x263560,0x158398,0x45d2c4,0xffdb82,0xf26229};
    static int ramp(double f,int[] map){
        double x=min(1,max(0,f))*(map.length-1);int i=min(map.length-2,(int)x);
        return mix(map[i],map[i+1],x-i);
    }
    static int heat(double t){return ramp((t-10)/70,HEAT);}
    static String key(Field f,State s){
        return switch(f){
            case Liquid -> "Cell liquid mass fraction   0 – 20%";
            case Stress -> "Axial compression     −100 – 200 Pa";
            case Shift -> "Vertical shift     −20 – 20 mm";
            case Culinary -> "True scale   /   illustrative finish";
            case Temperature -> "Temperature     10 – 80 °C";
            case Depth -> "Film depth     0 – 1 mm";
            case Viscosity -> "Viscosity     12 – 48 mPa·s";
            case Transition -> s.column!=null?"Thermal index     0 – 1":"Active spectrum     0 – 1";
        };
    }
    static boolean supports(State s,Field f){
        return switch(f){
            case Liquid,Stress,Shift -> s.rig!=null;
            case Culinary,Temperature -> true;
            case Depth -> s.oil!=null || s.rig!=null;
            case Viscosity -> s.oil!=null;
            case Transition -> s.column!=null || s.rig!=null;
        };
    }
    static final class V {
        double x,y,z,r,g,b,wx,wy,wz;
        V(double x,double y,double z,int c){this.x=x;this.y=y;this.z=z;r=c>>16;g=c>>8&255;b=c&255;}
    }
    private final int w,h;
    final BufferedImage image;
    final int[] id;
    private final int[] rgb;
    private final float[] depth;
    private State s;
    private Camera camera;
    private Field field;
    private double co,si,up,flat,focal,ex,ey,ez;
    private int tag;
    public HobView(int width,int height){
        this.w=width;this.h=height;
        image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        rgb=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        depth=new float[w*h];id=new int[w*h];
    }
    int pick(int x,int y){return x<0||x>=w||y<0||y>=h?0:id[y*w+x];}
    V v(double x,double y,double z,int colour){
        double a=x-camera.cx,b=y-camera.cy,c=z-camera.cz;
        double u=-a*si+b*co;
        V v=new V(a*co+b*si,u*up+c*flat,camera.distance+u*flat-c*up,colour);
        v.wx=x;v.wy=y;v.wz=z;return v;
    }
    private V cross(V a,V b) {
        double t=(2-a.z)/(b.z-a.z);
        return new V(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,2,rgb(a.r+(b.r-a.r)*t,a.g+(b.g-a.g)*t,a.b+(b.b-a.b)*t));
    }
    void quad(V a,V b,V c,V d){tri(a,b,c);tri(a,c,d);}
    void tri(V a,V b,V c){
        if(emitting){
            int tint=field==Field.Culinary?surface:rgb(a.r,a.g,a.b);
            backend.triangle(a.wx,a.wy,a.wz,b.wx,b.wy,b.wz,c.wx,c.wy,c.wz,tint,field==Field.Culinary?style:6);
        }
        if(!emitting || !ROOM_EXPORT || look.mesh())raster(a,b,c);
    }
    void raster(V a,V b,V c){
        if(a.z<2||b.z<2||c.z<2){
            if(a.z<2&&b.z<2&&c.z<2)return;
            if(a.z>=2){raster(b,c,a);return;}
            if(b.z<2){raster(c,cross(b,c),cross(a,c));return;}
            if(c.z<2){raster(b,cross(c,b),cross(a,b));return;}
            V d=cross(a,b);raster(d,b,c);raster(d,c,cross(a,c));return;
        }
        double ia=1/a.z,ib=1/b.z,ic=1/c.z;
        double ax=w*.5+focal*a.x*ia,ay=h*.5-focal*a.y*ia;
        double bx=w*.5+focal*b.x*ib,by=h*.5-focal*b.y*ib;
        double cx=w*.5+focal*c.x*ic,cy=h*.5-focal*c.y*ic;
        int top=max(0,(int)ceil(min(ay,min(by,cy))-.5)),bottom=min(h-1,(int)floor(max(ay,max(by,cy))-.5));
        if(top>bottom||max(ax,max(bx,cx))<0||min(ax,min(bx,cx))>=w)return;
        double det=(bx-ax)*(cy-ay)-(cx-ax)*(by-ay);
        if(abs(det)<1e-11)return;
        double u=(cy-ay)/det,t=(ax-cx)/det,f=(ay-by)/det,g=(bx-ax)/det;
        double dz=u*(ib-ia)+f*(ic-ia);
        for(int y=top;y<=bottom;y++){
            double yy=y+.5;
            boolean ab=(ay<=yy)!=(by<=yy),ac=(ay<=yy)!=(cy<=yy);
            if(!ab&&!ac)continue;
            double l=ab?ax+(bx-ax)*(yy-ay)/(by-ay):bx+(cx-bx)*(yy-by)/(cy-by);
            double r=ac?ax+(cx-ax)*(yy-ay)/(cy-ay):bx+(cx-bx)*(yy-by)/(cy-by);
            int start=max(0,(int)ceil(min(l,r)-.5)),end=min(w-1,(int)floor(max(l,r)-.5));
            double tx=start+.5-ax,ty=yy-ay;
            double j=u*tx+t*ty,k=f*tx+g*ty,iz=ia+(ib-ia)*j+(ic-ia)*k;
            for(int pos=y*w+start,last=y*w+end;pos<=last;pos++,j+=u,k+=f,iz+=dz){
                if((float)iz<=depth[pos])continue;
                depth[pos]=(float)iz;id[pos]=tag;
                double d1=j*ib/iz,d2=k*ic/iz,d0=1-d1-d2;
                rgb[pos]=((int)(d0*a.r+d1*b.r+d2*c.r+.5)<<16) | ((int)(d0*a.g+d1*b.g+d2*c.g+.5)<<8) | (int)(d0*a.b+d1*b.b+d2*c.b+.5);
            }
        }
    }
    // Distant rectangular soft boxes, reflected by a local normal. All finishes illustrative.
    int lit(int base,double x,double y,double z,double nx,double ny,double nz,double shine){
        double dx=ex-x,dy=ey-y,dz=ez-z,dist=sqrt(dx*dx+dy*dy+dz*dz);
        double view=(dx*nx+dy*ny+dz*nz)/dist;
        double rx=2*nx*view-dx/dist,ry=2*ny*view-dy/dist,rz=2*nz*view-dz/dist;
        double roof=max(0,-rx*.60+ry*.29+rz*.744);
        double flank=max(0,rx*.906+ry*.27+rz*.324);
        double stripe=exp(-100*pow(ry-.52,2)-4*pow(rz-.27,2));
        double light=pow(roof,18)*98+pow(flank,48)*161+stripe*132+92*exp(-350*(rx+.85)*(rx+.85)-3*rz*rz)+
            (18+23*cos(8*rx+2*rz)+9*sin(18*ry))*max(0,1-rz*rz)+60*pow(1-abs(view),4);
        return scale(base,.52+.46*max(0,-.52*nx+.46*ny+.72*nz)+.19*max(0,nx-.2*ny+.4*nz),shine*light);
    }
    V at(double r,double angle,double z,int col){return v(r*cos(angle),r*sin(angle),z,col);}
    void band(double r0,double z0,double r1,double z1,int c,int n,double arc){
        V a=at(r0,0,z0,c),b=at(r1,0,z1,c);
        for(int i=1;i<=n;i++){double q=arc*i/n;V d=at(r0,q,z0,c),e=at(r1,q,z1,c);quad(a,b,e,d);a=d;b=e;}
    }
    void bench(){
        tag=0;
        // Glass and metal worktop, with a schematic induction marking. Hidden below the base.
        for(int j=-14;j<14;j++)for(int i=-14;i<14;i++){
            V[] q=new V[4];
            for(int k=0;k<4;k++){
                double x=(i+(k==1||k==2?1:0))*55,y=(j+(k>=2?1:0))*55;
                double l=exp(-pow((x+150)/230,2)-pow((y-220)/160,2));
                q[k]=v(x,y,-10,mix(0x0e1420,0x435264,l));
            }quad(q[0],q[1],q[2],q[3]);
        }
        for(int i=-12;i<12;i++)for(int j=-11;j<11;j++){
            V[] q=new V[4];
            for(int k=0;k<4;k++){
                double x=(i+(k==1||k==2?1:0))*17,y=(j+(k>=2?1:0))*17;
                double lit=exp(-pow((x-.8*y+172)/55,2))+.32*exp(-pow((x-.9*y-145)/45,2));
                int c=mix(0x0d1520,0x2c4150,lit);
                if(hypot(x,y)<140)c=mix(0x03070a,c,(hypot(x,y)-98)/42);
                q[k]=v(x,y,-7,c);
            }
            quad(q[0],q[1],q[2],q[3]);
        }
        for(int i=0;i<4;i++){
            double u=i%2==0?1:-1,j=i<2?1:-1;
            double a=204*u,b=187*j;
            quad(v(a,b,-7,0x486071),v(-a,b,-7,0x354455),v(-a,b,-10,0x040508),v(a,b,-10,0x05070a));
            quad(v(a,b,-7,0x536779),v(a,-b,-7,0x405162),v(a,-b,-10,0x050709),v(a,b,-10,0x060809));
        }
        band(139,-6.95,139.55,-6.95,0x415b69,224,2*PI);
        band(136,-6.95,136.33,-6.95,0x354350,224,2*PI);
        for(int i=0;i<120;i++){
            double q=PI*i/60;
            quad(at(141,q,-6.85,0x69858f),at(i%10==0?145:142,q,-6.85,0x69858f),
                at(i%10==0?145:142,q+.002,-6.85,0x69858f),at(141,q+.002,-6.85,0x69858f));
        }
        for(int k=0;k<8;k++)band(103+2*k,-6.8,105+2*k,-6.8,mix(0x201916,0x060b10,k/7.),192,2*PI);
        band(106,-6.79,107,-6.79,0x040609,192,2*PI);
        band(99,-6.76,99,-4,0x131517,192,2*PI);
    }
    static final double[][] PROFILE={
        // radius, elevation, base RGB, specular multiplier
        {100,0,0x202d39,.30},{103,.5,0x253643,.48},{106,2.2,0x425360,.54},{108,4.9,0x445663,.55},
        {109.6,9,0x42515a,.56},{111,14,0x3e4d55,.62},{114,25,0x475867,.74},{117,39.6,0x53636e,.75},
        {117.2,41.7,0xb8bec0,1.1},{117.7,42.7,0xd9dce0,1.4},{118.3,43,0xdad6ce,1.3},
        {119.3,42.9,0xeae9e1,1.3},{120,42.4,0xbbc4cc,1.6},{120,41.2,0xa8adae,1.4},
        {119.7,40.4,0x768088,1.2},{119.55,40,0x69727c,.95},{119.45,39.5,0x813d2b,1},
        {119,37,0xda8048,1},{117,26,0xc16b39,.9},{114,14,0xae5930,1},{112,7,0x9e4c27,1.2},
        {110,3,0xaa562b,1.2},{108,.2,0xce7745,1.25},{106,-1.7,0x9f522c,1.15},{102.5,-3.4,0x7c3920,1},
        {100,-4,0x6d7174,1},{98,-4,0x98989a,.7}};
    void vessel(){
        int seg=w>=1800?360:180;double arc=camera.section?PI:2*PI;
        tag=WALL;
        if(camera.section)seg/=2;
        V[] prev=null;
        for(int i=0;i<=seg;i++){
            double a=arc*i/seg,l=cos(a),m=sin(a);
            V[] cur=new V[PROFILE.length];
            for(int j=0;j<cur.length;j++){
                double[] p=PROFILE[j],b=PROFILE[max(0,j-1)],e=PROFILE[min(PROFILE.length-1,j+1)];
                double dr=e[0]-b[0],dz=e[1]-b[1],len=hypot(dr,dz),x=p[0]*l,y=p[0]*m;
                int c=field==Field.Temperature?heat(s.pan.wall()):lit((int)p[2],x,y,p[1],-dz*l/len,-dz*m/len,dr/len,p[3]);
                cur[j]=v(x,y,p[1],c);
                surface=j<8?0x34393c:j<16?0xb1b6b9:j<25?0xbb7042:0x686f73;style=j<8?2:1;
                if(i>0 && j>0)quad(prev[j-1],prev[j],cur[j],cur[j-1]);
            }
            prev=cur;
        }
        if(camera.section){
            for(double sign:new double[]{-1,1}){
                for(int j=0;j<9;j++){
                    double[] a=PROFILE[j],b=PROFILE[j+1],d=PROFILE[25-j],c=PROFILE[24-j];
                    int col=field==Field.Temperature?heat(s.pan.wall()):0xf2c499;
                    quad(v(sign*a[0],0,a[1],col),v(sign*b[0],0,b[1],col),v(sign*c[0],0,c[1],col),v(sign*d[0],0,d[1],col));
                }
                quad(v(sign*117.7,0,42.7,0xefcf9e),v(sign*120,0,43,0xefcf9e),v(sign*119.45,0,39.5,0xefcf9e),v(sign*117,0,39.6,0xefcf9e));
            }
        }
        double[] base=s.pan.base();int rings=base.length;surface=0x505558;style=2;
        for(int j=0;j<rings;j++){
            tag=j+1;
            double r1=100.*j/rings,r2=100.*(j+1)/rings;
            int c=heat(base[j]);
            if(field==Field.Temperature)band(r1,0,r2,0,c,seg,arc);
            if(camera.section)for(double f:new double[]{-1,1}){
                int col=field==Field.Temperature?c:0x9fabb4;
                quad(v(f*r1,0,0,col),v(f*r2,0,0,col),v(f*r2,0,-4,col),v(f*r1,0,-4,col));
            }
            if(camera.pitch<0)band(r1,-4,r2,-4,field==Field.Temperature?c:scale(0x85939c,.78+.12*cos(j*1.72),0),seg,arc);
        }
        if(field!=Field.Temperature){
            for(int j=0;j<rings;j++){
                tag=j+1;
                double r0=100.*j/rings,r1=100.*(j+1)/rings;
                int m=seg;
                // Same vertex count at every shared circle prevents gaps.
                V a=floorV(r0,0),b=floorV(r1,0);
                for(int i=1;i<=m;i++){
                    double phi=arc*i/m;
                    V d=floorV(r0,phi),e=floorV(r1,phi);quad(a,b,e,d);a=d;b=e;
                }
            }
        }
    }
    V floorV(double r,double q){
        double x=r*cos(q),y=r*sin(q);
        double sheen=exp(-pow((x+55+y*.55)/61,2));
        int c=mix(0x131d29,0x586977,.15+.63*sheen+.13*cos(q*2.0)*r/100);
        c=scale(c,1-.54*pow(r/100,8),2*cos(1.99*r));
        if(s.column!=null)c=scale(c,1-.45*exp(-abs(r-20)/3),0);
        return v(x,y,0,c);
    }
    // Forged ferrule and flattened grip. The handle and glass are visual context.
    void handle(){
        tag=0;
        double[][] loop={{117,9,6,26,0x745143},{117,14,8,27,0x969b9f},{123,15,8.5,29,0xd3ccc4},
         {127,14,7,31,0x797d85},{141,10,6.3,37,0x9fa8af},{150,11,7,40,0xbdc6c9},
         {151,12,7.7,40,0x422f24},{153,12,8,41,0xe6aa6d},{155,12,8,41.5,0x955533},
         {156,12,8,42,0x111a20},{160,13,9,43,0x293439},{167,13,9,44,0x34434a},
         {188,12,8.4,48,0x29373e},{225,11,8.4,53,0x202c34},{257,12.5,9,57,0x2c3638},
         {277,14,9.2,59,0x344244},{285,13,9,59,0x1f2b35},{287,12,8,59,0xc88a57},
         {289,11,7,59,0x955333},{291,8,6,59,0x172832},{292,0,0,59,0x344555}};
        V[] prev=null;
        for(double[] b:loop){
            V[] cur=new V[49];
            style=b[0]>158&&b[0]<286?3:1;surface=style==3?0x69402c:(int)b[4];
            for(int i=0;i<cur.length;i++){
                double y=cos(i*PI/24),z=sin(i*PI/24);
                double x=b[0],yy=y*b[1],zz=b[3]+z*b[2];
                cur[i]=v(x,yy,zz,lit((int)b[4],x,yy,zz,0,y,z,b[4]>0x500000?1.2:.23));
                if(prev!=null && i>0)quad(prev[i-1],prev[i],cur[i],cur[i-1]);
            }prev=cur;
        }
        style=1;surface=0xb1b6b9;
        for(double y:new double[]{-7,7})for(int i=0;i<32;i++){
            if(camera.section && y<0)continue;
            double a=i*PI/16,b=(i+1)*PI/16;
            tri(v(111,y,26,0xfff2df),v(113,y+3*cos(a),26+3*sin(a),0x61656a),
                v(113,y+3*cos(b),26+3*sin(b),0x61656a));
        }
    }
    int sampleCol(double temp,double fraction,int face){
        if(field==Field.Temperature)return heat(temp);
        if(field==Field.Transition)return ramp(fraction,PHASE);
        int c=look.neutral()?0xccd2d3:mix(0xfff6d8,0xfed080,fraction);surface=c;style=2;
        return scale(c,switch(face){case 0->1.;case 1->.88;case 2->.67;default->.76;},0);
    }
    void column(){
        double[] ts=s.column.temperatures();
        double arc=camera.section?PI:PI*2;
        for(int i=0;i<ts.length;i++){
            tag=SPEC+i;
            double z=i*5./ts.length,zz=(i+1)*5./ts.length;
            int c=sampleCol(ts[i],PanSample.progress(ts[i]),0);
            for(int j=0;j<144;j++){
                double a=j*arc/144,b=(j+1)*arc/144;
                int m=field==Field.Culinary?lit(c,20*cos(a),20*sin(a),z,cos(a),sin(a),0,.15):c;
                quad(at(20,a,z,m),at(20,b,z,m),at(20,b,zz,m),at(20,a,zz,m));
            }
            if(i==ts.length-1)band(0,zz,20,zz,c,144,arc);
            if(camera.section)quad(v(-20,0,z,c),v(20,0,z,c),v(20,0,zz,c),v(-20,0,zz,c));
        }
    }
    V node(double[] xyz,int i,int c){return v(xyz[3*i]*1000-10,xyz[3*i+1]*1000-10,xyz[3*i+2]*1000+(s.patchMap==null?2:0),c);}
    private static double liquidShare(State s,int k){
        var b=s.rig.body();
        return b.mobileKg(k)/b.cellMass(k);
    }
    private static double shiftMm(State s,int k){
        int n=s.p.n();
        return 1000*s.rig.body().elevation(k)-20.*(k/(n*n)+.5)/n;
    }
    private int bodyColour(int k,double temp,double fraction,int face,double[] stress){
        if(field==Field.Liquid)return ramp(liquidShare(s,k)/.2,PHASE);
        if(field==Field.Stress)return ramp((stress[k]+100)/300,PHASE);
        if(field==Field.Shift)return ramp((shiftMm(s,k)+20)/40,PHASE);
        return sampleCol(temp,fraction,face);
    }
    /** Exact Q1 surface samples. Each of the four subpatches is a fan from
     * its bilinear centre. Under affine in-plane dilation the integral of each
     * fan matches the local volume, even on a twisted quad. No edge rounding. */
    private void bilinear(V a,V b,V c,V d,int col){
        V[] grid=new V[9];
        for(int j=0;j<=2;j++)for(int i=0;i<=2;i++){
            double u=i*.5,v=j*.5;
            grid[i+3*j]=interpolate(a,b,c,d,u,v,col);
        }
        for(int q=0;q<4;q++){
            int i=q%2,j=q/2,k=i+j*3;
            V centre=interpolate(a,b,c,d,.25+.5*i,.25+.5*j,col);
            tri(grid[k],grid[k+1],centre);
            tri(grid[k+1],grid[k+4],centre);
            tri(grid[k+4],grid[k+3],centre);
            tri(grid[k+3],grid[k],centre);
        }
    }
    private V interpolate(V a,V b,V c,V d,double u,double t,int col){
        double x=(1-u)*a.wx+u*b.wx, y=(1-t)*a.wy+t*d.wy;
        double z=(1-t)*((1-u)*a.wz+u*b.wz)+t*((1-u)*d.wz+u*c.wz);
        if(field==Field.Culinary){
            double px=-((1-t)*(b.wz-a.wz)+t*(c.wz-d.wz))/(b.wx-a.wx);
            double py=-((1-u)*(d.wz-a.wz)+u*(c.wz-b.wz))/(d.wy-a.wy);
            double len=sqrt(1+px*px+py*py);
            col=lit(col,x,y,z,px/len,py/len,1/len,.025);
        }
        return v(x,y,z,col);
    }

    /** Height change over one full cell. Minmod rejects extrema and dry
     * transitions. A plane's corner heights therefore remain within the wet
     * face stencil. Slopes sum to zero volume correction on the centred cell. */
    static double slope(double a,double b,double c){
        double l=b-a,r=c-b;
        if(!(a>0&&b>0&&c>0))return 0;
        return l>0&&r>0?min(l,r):l<0&&r<0?max(l,r):0;
    }
    private double eligible(int k,double[] oil){
        // Use the entire numerical stencil, including traces that the observer
        // may have hidden. Cutoff changes visibility without moving neighbours.
        if(oil!=null)return 1000*oil[k];
        var f=s.rig.film();
        return f.access(k)==1?1000*f.height(k):0;
    }
    private double slope(int k,int stride,double[] oil){
        return slope(eligible(k-stride,oil),eligible(k,oil),eligible(k+stride,oil));
    }
    private void full(int k,int n,double[] oil,double x,double y,double d,
                      double base,double dep,double temp,double mu){
        double sx=0,sy=0;
        if(look.reconstruct()){
            if(k%n!=0&&k%n!=n-1)sx=slope(k,1,oil);
            if(k/n!=0&&k/n!=n-1)sy=slope(k,n,oil);
        }
        double bottom=camera.section?max(0,y):y;
        // The section can halve a central oil cell. Clip the same plane,
        // without silently rebuilding it using only the visible neighbours.
        double part=(bottom-y)/d;
        if(liquid(x,x+d,bottom,y+d,base,dep,temp,mu,sx,sy,part))tilted++;
        else flatFilm++;
    }
    void body(){
        var b=s.rig.body();
        int n=s.p.n(),m=n+1,p=m*m;
        var xyz=b.xyz();var t=b.temperature();var f=b.phase();
        double[] stress=field==Field.Stress?b.stress():null;
        int front=camera.section?n/2:0;
        for(int z=0;z<n;z++)for(int j=front;j<n;j++)for(int i=0;i<n;i++){
            int a=i+j*m+z*p,k=i+j*n+z*n*n;tag=SPEC+k;
            if(z==n-1){
                int c=bodyColour(k,t[k],f[k],0,stress);
                V p0=node(xyz,a+p,c),p1=node(xyz,a+p+1,c),p2=node(xyz,a+p+1+m,c),p3=node(xyz,a+p+m,c);
                if(look.reconstruct())bilinear(p0,p1,p2,p3,c);
                else quad(p0,p1,p2,p3);
            }
            if(j==front || j==n-1){
                int c=bodyColour(k,t[k],f[k],1,stress);
                for(int h1:new int[]{a,a+m}){
                    if((h1==a&&j==front)||(h1!=a&&j==n-1))
                        quad(node(xyz,h1,c),node(xyz,h1+1,c),node(xyz,h1+1+p,c),node(xyz,h1+p,c));
                }
            }
            if(i==0||i==n-1){
                int u=i==0?a:a+1,c=bodyColour(k,t[k],f[k],i==0?3:2,stress);
                quad(node(xyz,u,c),node(xyz,u+m,c),node(xyz,u+m+p,c),node(xyz,u+p,c));
            }
        }
    }
    void face(double l,double r,double b,double t,double z,int c){
        quad(v(l,b,z,c),v(r,b,z,c),v(r,t,z,c),v(l,t,z,c));
    }
    void liquid(double l,double r,double b,double t,double z0,double dep,double temp,double mu){
        liquid(l,r,b,t,z0,dep,temp,mu,0,0,0);
    }
    private boolean liquid(double l,double r,double b,double t,double z0,double dep,double temp,double mu,
                double sx,double sy,double clip){
        double z=z0+dep;
        double lo=(clip-.5)*sy,hi=.5*sy;
        double aa0=z-.5*sx+lo,ee0=z+.5*sx+lo,ii0=z+.5*sx+hi,oo0=z-.5*sx+hi;
        boolean tilt=(sx!=0||sy!=0)&&min(min(aa0,ee0),min(ii0,oo0))>z0;
        if(!tilt){sx=sy=0;aa0=ee0=ii0=oo0=z;}
        int c=switch(field){
            case Depth -> ramp(dep,PHASE);
            case Temperature -> heat(temp);
            case Viscosity -> ramp((mu*1000-12)/36,PHASE);
            default -> look.neutral() || field==Field.Liquid||field==Field.Stress||field==Field.Shift
                       ?0x79a3ad:mix(0x875b25,0xffcd58,.18+min(.82,dep));
        };
        if(field==Field.Culinary&&!look.neutral()){
            double x=(l+r)*.5,y=(b+t)*.5;
            c=scale(c,.94,70*exp(-pow((x+.64*y+14)/7,2))+25*exp(-pow((x+.6*y-23)/11,2)));
        }
        style=look.neutral()?2:4;
        surface=c;
        int top=c;
        if(field==Field.Culinary && (sx!=0||sy!=0)){
            double px=-sx/(r-l),py=-sy/(r-l),len=sqrt(1+px*px+py*py);
            top=lit(c,(l+r)*.5,(b+t)*.5,z,px/len,py/len,1/len,look.neutral()?.01:.15);
        }
        quad(v(l,b,aa0,top),v(r,b,ee0,top),v(r,t,ii0,top),v(l,t,oo0,top));
        int d=field==Field.Culinary?scale(c,.71,0):c;
        V a=v(l,b,z0,d),e=v(r,b,z0,d),i=v(r,t,z0,d),o=v(l,t,z0,d);
        V aa=v(l,b,aa0,d),ee=v(r,b,ee0,d),ii=v(r,t,ii0,d),oo=v(l,t,oo0,d);
        quad(a,e,ee,aa);quad(e,i,ii,ee);quad(i,o,oo,ii);quad(o,a,aa,oo);
        return tilt;
    }
    void tile(){
        var f=s.rig.film();int m=f.nx();double lo=f.low()*1000-10,hi=-lo;
        if(camera.section && s.patchMap==null){
            tag=0;
            quad(v(-30,0,0,0x2c343b),v(30,0,0,0x2c343b),v(30,0,2,0xa9947d),v(-30,0,2,0xa9947d));
        }
        for(int j=0;j<m;j++)for(int i=0;i<m;i++){
            int k=j*m+i;
            double x=i*60./m-30,y=j*60./m-30,d=60./m;
            if(camera.section && y<0)continue;
            if(s.patchMap==null){
            tag=TILE+k;style=2;surface=0x53626e;
            double e=max(max(x+d*.5-hi,lo-x-d*.5),max(y+d*.5-hi,lo-y-d*.5));
            int c=field==Field.Temperature?heat(s.rig.plate(k)):scale(0x53626e,1-.8*exp(-max(0,e)/3),0);
            face(x,x+d,y,y+d,2,c);
            if(j==0||j==m-1){
                double yy=j==0?-30:30;quad(v(x,yy,0,c),v(x+d,yy,0,c),v(x+d,yy,2,c),v(x,yy,2,c));
            }
            if(i==0||i==m-1){
                double xx=i==0?-30:30;quad(v(xx,y,0,c),v(xx,y+d,0,c),v(xx,y+d,2,c),v(xx,y,2,c));
            }
            }
            double base=s.patchMap==null?2:0;
            if(!look.shown(f.height(k)))continue;
            // Exact rectangle-minus-rectangle footprint of the cut column.
            tag=FILM+k;
            double a=max(x,lo),b=min(x+d,hi),c0=max(y,lo),c1=min(y+d,hi);
            double h1=f.height(k)*1000,temp=f.temperature(k);
            if(a>=b||c0>=c1)full(k,m,null,x,y,d,base,h1,temp,0);
            else{
                flatFilm++; // One cut column, possibly multiple disjoint rectangles.
                if(a>x)liquid(x,a,y,y+d,base,h1,temp,0);
                if(b<x+d)liquid(b,x+d,y,y+d,base,h1,temp,0);
                if(c0>y)liquid(a,b,y,c0,base,h1,temp,0);
                if(c1<y+d)liquid(a,b,c1,y+d,base,h1,temp,0);
            }
        }
        body();
    }
    void oil(){
        int n=s.p.n();double step=200./n;double[] heights=s.oil.depth();
        for(int j=0;j<n;j++)for(int i=0;i<n;i++){
            int k=i+j*n;double dep=heights[k]*1000;
            // Reporting is a visibility criterion only. Every cell remains in the budget.
            if(!look.shown(heights[k]))continue;
            double x=i*step-100,y=j*step-100;
            if(camera.section && y+step<=0)continue;
            tag=FILM+k;double temp=s.localT(k);
            full(k,n,heights,x,y,step,0,dep,temp,s.oil.viscosity(temp));
        }
    }
    static String probe(State s,int i){
        if(i<=0)return "Select the floor, wall or specimen";
        if(i<WALL && i<=s.p.rings())return fmt("Ring %d   r %.2f–%.2f mm   %.3f °C",i,(i-1)*100./s.p.rings(),i*100./s.p.rings(),s.pan.base()[i-1]);
        if(i==WALL)return fmt("Wall   lumped   %.3f °C",s.pan.wall());
        if(i>=TILE&&i<FILM&&s.patchMap==null&&s.rig!=null && i-TILE<900)return fmt("Insert %d   %.3f °C",i-TILE,s.rig.plate(i-TILE));
        if(i>=FILM && i<SPEC){
            int k=i-FILM;
            if(s.oil!=null && k<s.p.n()*s.p.n()){
                double t=s.localT(k);
                return fmt("Oil %d   %.4f mm   %.2f °C   %.2f mPa·s",k,s.oil.depth()[k]*1000,t,s.oil.viscosity(t)*1000);
            }
            if(s.rig!=null&&k<900){
                var f=s.rig.film();
                return f.mass(k)==0?"Dry cell "+k:fmt("Deposit %d   %.4f mm   %.2f °C   %.3f mg",k,f.height(k)*1000,f.temperature(k),f.mass(k)*1e6);
            }
        }
        if(i>=SPEC){
            int k=i-SPEC;
            if(s.column!=null&&k<s.p.n()){
                double t=s.column.temperatures()[k];return fmt("Layer %d   %.3f °C   index %.4f",k,t,PanSample.progress(t));
            }
            if(s.rig!=null&&k<pow(s.p.n(),3)){
                var b=s.rig.body();
                return fmt("Element %d   %.2f °C   f %.3f   mobile %.3f mg",k,b.temperature()[k],b.phase()[k],b.mobileKg(k)*1e6);
            }
        }
        return "Selection outside this grid";
    }
    /** Frontmost computational IDs in the pan projector. Outline cells and
     * layers only. Do not draw tessellation diagonals or rear grid lines. */
    private BufferedImage outline(BufferedImage target){
        if(!look.mesh())return target;
        int step=max(1,Math.min(w/1600,h/900));
        for(int y=0;y<h-step;y++)for(int x=0;x<w-step;x++){
            int i=x+y*w,t=id[i];
            if(t==0 || (t==id[i+step] && t==id[i+w*step]))continue;
            int col=target.getRGB(x,y);
            int contrast=(col>>16&255)*3+(col>>8&255)*6+(col&255)>1250?0x09151a:0xcce9ea;
            target.setRGB(x,y,0xff000000|mix(col&0xffffff,contrast,t<WALL?.22:.73));
        }
        return target;
    }
    public static String probe(State s,int id,Field field){
        if(id>=SPEC && s.rig!=null && id-SPEC<pow(s.p.n(),3)){
            int k=id-SPEC;
            var b=s.rig.body();
            switch(field){
                case Liquid: return fmt("Element %d   liquid %.5f %%   %.5f mg / %.5f mg",k,100*liquidShare(s,k),1e6*b.mobileKg(k),1e6*b.cellMass(k));
                case Stress: return fmt("Element %d   axial compression %+.4f Pa   (−σzz)",k,b.stress()[k]);
                case Shift: return fmt("Element %d   vertical shift %+.5f mm   (centre)",k,shiftMm(s,k));
                default: break;
            }
        }
        return probe(s,id);
    }
    public BufferedImage render(State state,Camera cam,Field mode){
        Hob.need(supports(state,mode),"No such field for this trial");
        Hob.need(!cam.section() || state.rig==null || state.p.n()%2==0,"Use even body resolution for the central section");
        Hob.need(state.p.rings()<WALL && (state.oil==null || (long)state.p.n()*state.p.n()<SPEC-FILM)
            && (state.column==null || state.p.n()<Integer.MAX_VALUE-SPEC),"Geometry exceeds viewer pick space");
        tilted=flatFilm=0;
        s=state;camera=cam;field=mode;
        co=cos(toRadians(cam.yaw));si=sin(toRadians(cam.yaw));flat=cos(toRadians(cam.pitch));up=sin(toRadians(cam.pitch));
        focal=policy.zoom*min(h*1.68,w*1.22);
        ex=cam.cx+si*flat*cam.distance;ey=cam.cy-co*flat*cam.distance;ez=cam.cz+up*cam.distance;
        Arrays.fill(depth,0);Arrays.fill(id,0);
        for(int i=0;i<h;i++)Arrays.fill(rgb,i*w,i*w+w,mix(0x1a2e40,0x050b12,i/(double)h));
        if(!cam.section && cam.pitch>=0 && (!ROOM_EXPORT || cam.pitch==0 || policy.environment==Environment.Detail))bench();
        nativeFrame=false;
        emitting=policy.begin(backend,w,h,cam);
        vessel();if(!cam.section)handle();
        if(s.column!=null)column();
        if(s.rig!=null)tile();
        if(s.oil!=null)oil();
        if(camera.section){
            for(int i=0;i<id.length-w-1;i++)if((id[i]>=SPEC||id[i]>=TILE&&id[i]<FILM) &&
              (id[i+1]!=id[i]||id[i+w]!=id[i]))rgb[i]=mix(rgb[i],0x081723,.34);
        }
        if(emitting){
            emitting=false;
            BufferedImage result=backend.finish();
            policy.check(result!=null);
            if(result!=null){nativeFrame=true;return outline(result);}
        }
        return outline(image);
    }
}
