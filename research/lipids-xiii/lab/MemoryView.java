package org.gastronomica.research;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.*;
import static java.lang.Math.*;
import static org.gastronomica.research.MemoryRun.*;

/** Orthographic, direct finite-element boundary and Lagrangian marker inspection. */
final class MemoryView {
    static final Color TEXT=new Color(0xf3f3ea),DIM=new Color(0x9fb4be),MINT=new Color(0x8aebc6);
    static final int[] SCALE={0x392469,0x305e9b,0x008d9b,0x55b781,0xe4d363,0xfff4bf};
    static int rgb(int r,int g,int b){return (r<<16)|(g<<8)|b;}
    static int mix(int a,int b,double k){
        return rgb((int)((a>>16)*(1-k)+(b>>16)*k),(int)(((a>>8)&255)*(1-k)+((b>>8)&255)*k),
                (int)((a&255)*(1-k)+(b&255)*k));
    }
    static int scale(double k){
        double v=max(0,min(1,k))*(SCALE.length-1);
        int i=min(SCALE.length-2,(int)v);return mix(SCALE[i],SCALE[i+1],v-i);
    }
    static String fmt(String f,Object...a){return String.format(Locale.ROOT,f,a);}
    static String[] fields(boolean s){
        return new String[]{"Specimen","Temperature  °C","Retained melt  %","Compression  Pa","Volume  % ref","Raw mesh",
            "Axial set  × 100","Stiffness  Pa","Withdrawn  %","Contact  % ref","Tray depth  µm","Lower origin  %"};
    }
    record Pose(double yaw,double elev,double zoom,double dx,double dy,int field,int axis,int keep) {
        static Pose start(){return new Pose(32,24,1,0,0,0,1,100);}
    }
    record V(double x,double y,double z){
        V add(V b){return new V(x+b.x,y+b.y,z+b.z);}
        V sub(V b){return new V(x-b.x,y-b.y,z-b.z);}
        V mul(double a){return new V(x*a,y*a,z*a);}
        V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        double dot(V b){return x*b.x+y*b.y+z*b.z;}
        double norm(){return sqrt(dot(this));}
        static V of(double[] p,int i){return new V(p[3*i],p[3*i+1],p[3*i+2]);}
    }
    static final int[][] FACES={{0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6}};
    final State data;
    final boolean tray;
    final double[] xyz,temp,phase,pressure,aux,plastic,taken;
    final int n,count;
    final double spanX,spanY,spanZ,baseZ;
    double lo,hi,pixels,ca,sa,ce,se;
    int w,h;
    int[] id,canvas;
    double[] depth;
    Pose pose;
    double visibleVolume, meshVolume;
    int shown;
    MemoryView(State state){
        data=state;tray=state.showTray;
        var s=data.s;
        xyz=s.xyz();temp=s.temperature();count=temp.length;
        phase=s.liquid();pressure=s.stress();n=s.resolution();
        plastic=s.plastic();taken=s.withdrawal();
        spanX=tray?.052:.02;spanY=.02;spanZ=.02;
        baseZ=tray?.005:.009;
        aux=s.volume();
        for(int i=0;i<count;i++)aux[i]*=100*count/8e-6;
    }
    double contact(int i){
        if(i>=n*n)return 0;
        V a=vertex(i,0),b=vertex(i,1),c=vertex(i,3),d=vertex(i,2);
        return abs(c.sub(a).cross(d.sub(b)).z)*50*n*n/.0004;
    }
    double value(int i){
        return switch(pose.field){
            case 1->temp[i];case 2->phase[i]*100;case 3->pressure[i];case 4->aux[i];
            case 6->100*plastic[i];case 7->data.s.stiffness(i);case 8->100*taken[i];case 9->contact(i);default->0;};
    }
    int paint(int i){
        if(i>=count){
            int k=i-count;var f=data.f;
            if(f.height(k)<1e-6)return 0x223d4a;
            return switch(pose.field){
                case 10->scale(f.height(k)*1e6/hi);
                case 11->scale(f.origin0(k)/f.mass(k));
                case 1->scale((f.temperature(k)-lo)/(hi-lo));
                default->mix(0x137b86,0x9fffe8,min(1,f.height(k)/.0012));
            };
        }
        if(pose.field==5)return 0xbcdfeb;
        if(pose.field==0||pose.field>=10)return mix(0xffdf92,0xe7903c,phase[i]);
        if(pose.field==9&&i>=n*n)return 0x465766;
        return scale((value(i)-lo)/(hi-lo));
    }
    String details(int i){
        if(i>=count){
            var f=data.f;int k=i-count;
            if(f.mass(k)==0)return "Tray "+k+"    dry    •    no temperature or origin share";
            return fmt("Tray %d    %.4g µm   %.4g mg    %.2f °C    lower origin %.1f%%",k,1e6*f.height(k),
                1e6*f.mass(k),f.temperature(k),100*f.origin0(k)/f.mass(k));
        }
        if(i<0)return "Select an element"+(tray?" or a tray cell":"")+" to inspect both histories";
        return fmt("#%d   %.2f °C   %.1f Pa   p %+.3f   melt %.1f%%   out %.1f%%   μ %.0f Pa",
            i,temp[i],pressure[i],plastic[i],100*phase[i],100*taken[i],data.s.stiffness(i));
    }
    V vertex(int i,int v){
        int m=n+1;
        return V.of(xyz,i%n+(v&1)+m*(i/n%n+((v>>1)&1)+m*(i/n/n+(v>>2))));
    }
    V centre(int i){
        V p=new V(0,0,0);for(int j=0;j<8;j++)p=p.add(vertex(i,j));return p.mul(.125);
    }
    V project(V p){
        double x=p.x-spanX/2,y=p.y-spanY/2,z=p.z-baseZ,d=x*sa-y*ca;
        return new V(w*(.5+pose.dx)+pixels*(x*ca+y*sa),h*(.51+pose.dy)+pixels*(d*se-z*ce),pixels*(d*ce+z*se));
    }
    void gridLine(Graphics2D g,V a,V b){
        V x=project(a),y=project(b);g.draw(new Line2D.Double(x.x,x.y,y.x,y.y));
    }
    BufferedImage render(int width,int height,Pose p){
        pose=p;w=width;h=height;
        lo=switch(p.field){case 1->10;case 3->-50;case 4->50;case 6->-10;default->0;};
        hi=switch(p.field){case 1->55;case 3->250;case 4->150;case 6->40;case 7->1600;case 9->300;case 10->1200;default->100;};
        pixels=p.zoom*(tray?min(w/.088,h/.068):min(w/.044,h/.040));
        ca=cos(toRadians(p.yaw));sa=sin(toRadians(p.yaw));ce=cos(toRadians(p.elev));se=sin(toRadians(p.elev));
        var im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0,0,new Color(0x09131d),0,h,new Color(0x1b3240)));
        g.fillRect(0,0,w,h);
        g.setStroke(new BasicStroke(max(.7f,w/1500f)));
        g.setColor(new Color(128,176,199,39));
        double d=.005,b=-.02;
        for(int i=0;i<=(tray?18:12);i++){
            double x=b+i*d;
            if(!tray||x<=.030)gridLine(g,new V(x,b,0),new V(x,spanY-b,0));
            if(x<spanY-b+1e-7)gridLine(g,new V(b,x,0),new V(tray?.030:spanX-b,x,0));
        }
        if(p.keep==100){
            var foot=new Path2D.Double();
            for(int i=0;i<n*n;i++){
                for(int j=0;j<4;j++){
                    V a=project(vertex(i,FACES[4][j]));
                    if(j==0)foot.moveTo(a.x,a.y);else foot.lineTo(a.x,a.y);
                }
                foot.closePath();
            }
            g.setColor(new Color(3,11,15,190));g.fill(foot);
        }
        g.dispose();
        id=new int[w*h];Arrays.fill(id,-1);
        depth=new double[w*h];Arrays.fill(depth,Double.NEGATIVE_INFINITY);
        canvas=((DataBufferInt)im.getRaster().getDataBuffer()).getData();
        shown=0;meshVolume=visibleVolume=0;
        surface();if(tray)receiver();
        depth=null;canvas=null;
        return im;
    }
    void surface(){
        int[] dims={n,n,n};
        dims[pose.axis]=(int)ceil(n*pose.keep/100.);
        for(int i=0;i<count;i++){
            int[] k={i%n,i/n%n,i/n/n};
            if(pose.axis==1){k[1]-=n-dims[1];if(k[1]<0)continue;}
            if(k[pose.axis]>=dims[pose.axis])continue;
            shown++;visibleVolume+=aux[i]*8e-6/(100*count);
            for(int side=0;side<6;side++){
                int axis=side/2;
                if(k[axis]!=(side%2==0?0:dims[axis]-1))continue;
                V c=new V(0,0,0);
                for(int v:FACES[side])c=c.add(vertex(i,v));
                c=c.mul(.25);
                for(int j=0;j<4;j++){
                    V a=vertex(i,FACES[side][j]),b=vertex(i,FACES[side][(j+1)%4]);
                    meshVolume+=a.dot(b.cross(c))/6;
                    triangle(project(a),project(b),project(c),i);
                }
            }
        }
    }
    void triangle(V a,V b,V c,int i){
        V u=b.sub(a),v=c.sub(a),normal=u.cross(v);
        double det=normal.z;
        if(abs(det)<1e-10)return;
        int left=max(0,(int)min(a.x,min(b.x,c.x))),right=min(w-1,(int)max(a.x,max(b.x,c.x)));
        int top=max(0,(int)min(a.y,min(b.y,c.y))),bottom=min(h-1,(int)max(a.y,max(b.y,c.y)));
        V light=normal.mul(signum(det)/normal.norm());
        double bright=.49+.51*max(0,light.dot(new V(-.49,-.75,.43)));
        int fill=paint(i);
        if((pose.field==0||pose.field>=10)&&i<count)fill=mix(mix(0x492216,fill,bright),0xfffae3,pow(max(0,light.dot(new V(-.3,-.54,.78))),16)*.64);
        double threshold=max(.68,w/1400.)*hypot(u.x,u.y)/abs(det);
        int line=mix(fill,0x101c29,pose.field==5?.88:.32);
        for(int y=top;y<=bottom;y++)for(int x=left;x<=right;x++){
            double dx=x+.5-a.x,dy=y+.5-a.y,r=(dx*v.y-dy*v.x)/det,t=(dy*u.x-dx*u.y)/det;
            if(r < -1e-10 || t < -1e-10 || r+t>1+1e-10)continue;
            int j=x+w*y;double z=a.z+r*u.z+t*v.z;
            if(z>depth[j]){id[j]=i;depth[j]=z;canvas[j]=t<threshold?line:fill;}
        }
    }
    // Flat-topped finite volumes at physical scale. A cut affects only the source.
    void receiver(){
        var f=data.f;int m=f.nx();
        for(int i=0;i<m*m;i++){
            double x=.032+i%m*f.dx(),y=-.006+i/m*f.dx(),z=-.006;
            double d=f.dx(),h=f.height(i);
            if(h<1e-6)h=0;
            V[] p=new V[8];
            for(int a=0;a<8;a++)p[a]=project(new V(x+(a&1)*d,y+((a>>1)&1)*d,z+(a>>2)*h));
            for(int face=0;face<6;face++){
                if(face==4||h==0&&face<4)continue;
                int[] side=FACES[face];
                V c=p[side[0]].add(p[side[2]]).mul(.5);
                for(int j=0;j<4;j++)triangle(p[side[j]],p[side[(j+1)%4]],c,i+count);
            }
        }
    }
}
