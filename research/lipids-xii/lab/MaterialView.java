package org.gastronomica.research;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.*;
import static java.lang.Math.*;
import static org.gastronomica.research.MaterialRun.*;

/** Orthographic, direct finite-element boundary and Lagrangian marker inspection. */
final class MaterialView {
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
        return s?new String[]{"Material","Temperature  °C","Melt  %","Compression  Pa","Volume  % ref","Raw mesh"}:
                new String[]{"Material","Temperature  °C","Origin label","Incoming  Pa","Speed  m/s","Raw points"};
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
    final boolean solid;
    final double[] xyz,temp,phase,pressure,aux;
    final int n,count;
    final double spanX,spanY,spanZ,baseZ;
    double lo,hi,pixels,ca,sa,ce,se;
    int w,h;
    int[] id,canvas;
    double[] depth;
    Pose pose;
    double visibleVolume, meshVolume;
    int shown;
    MaterialView(State state){
        data=state;solid=state.s!=null;
        var s=data.s;var f=data.f;
        xyz=solid?s.xyz():f.xyz();
        temp=solid?s.temperature():f.temperature();
        count=temp.length;
        phase=solid?s.liquid():f.origin();
        pressure=solid?s.stress():f.pressure();
        n=solid?s.resolution():f.resolution();
        spanX=solid?.02:f.width();spanY=solid?.02:f.depth();spanZ=solid?.02:f.height();
        baseZ=solid?.009:.028;
        if(solid){
            aux=s.volume();
            for(int i=0;i<count;i++)aux[i]*=100*count/8e-6;
        }else{
            aux=new double[count];double[] vel=f.velocity();
            for(int i=0;i<count;i++)aux[i]=V.of(vel,i).norm();
        }
    }
    double value(int i){
        return switch(pose.field){case 1->temp[i];case 2->phase[i]*(solid?100:1);
            case 3->pressure[i];case 4->aux[i];default->0;};
    }
    int paint(int i){
        if(pose.field==5)return 0xbcdfeb;
        if(pose.field==0)return solid?0xf3b957:0x59dbcb;
        return scale((value(i)-lo)/(hi-lo));
    }
    String details(int i){
        if(i<0||i>=count)return "Click the specimen to inspect a "+(solid?"cell":"marker");
        V p=solid?centre(i):V.of(xyz,i);
        return fmt("#%d   (%.2f, %.2f, %.2f) mm   %.2f °C   %.2f Pa   ",i,p.x*1000,p.y*1000,p.z*1000,temp[i],pressure[i])+
            (solid?fmt("%.1f%% melt   V %.1f%%",100*phase[i],aux[i]):fmt("label %.0f   %.3f m/s",phase[i],aux[i]));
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
        lo=switch(p.field){case 1->solid?15:20;case 3->solid?-50:0;case 4->solid?50:0;default->0;};
        hi=switch(p.field){case 1->solid?45:55;case 3->solid?250:650;case 4->solid?150:1;default->solid?100:1;};
        pixels=p.zoom*(solid?min(w/.044,h/.040):min(w/.166,h/.14));
        ca=cos(toRadians(p.yaw));sa=sin(toRadians(p.yaw));ce=cos(toRadians(p.elev));se=sin(toRadians(p.elev));
        var im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0,0,new Color(0x09131d),0,h,new Color(0x1b3240)));
        g.fillRect(0,0,w,h);
        g.setStroke(new BasicStroke(max(.7f,w/1500f)));
        g.setColor(new Color(128,176,199,39));
        double d=solid?.005:.01,b=solid?-.02:0;
        for(int i=0;i<=12;i++){
            double x=b+i*d;
            gridLine(g,new V(x,b,0),new V(x,spanY-b,0));
            if(x<spanY-b+1e-7)gridLine(g,new V(b,x,0),new V(spanX-b,x,0));
        }
        if(solid && p.keep==100){
            var foot=new Path2D.Double();
            for(int i=0;i<n*n;i++){
                for(int j=0;j<4;j++){
                    V a=project(vertex(i,FACES[4][j]));
                    if(j==0)foot.moveTo(a.x,a.y);else foot.lineTo(a.x,a.y);
                }
                foot.closePath();
            }
            g.setColor(new Color(3,11,15,190));g.fill(foot);
        }else if(!solid){
            g.setColor(new Color(170,225,230,110));
            for(int i=0;i<4;i++){
                V a=new V((i&1)*spanX,(i>>1)*spanY,0),up=new V(0,0,spanZ);
                gridLine(g,a,a.add(up));
                for(int j=1;j<=2;j++)if((i&j)==0){
                    var delta=new V(j==1?spanX:0,j==2?spanY:0,0);
                    gridLine(g,a.add(up),a.add(up).add(delta));gridLine(g,a,a.add(delta));
                }
            }
        }
        g.dispose();
        id=new int[w*h];Arrays.fill(id,-1);
        depth=new double[w*h];Arrays.fill(depth,Double.NEGATIVE_INFINITY);
        canvas=((DataBufferInt)im.getRaster().getDataBuffer()).getData();
        shown=0;meshVolume=visibleVolume=0;
        if(solid)surface();else markers();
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
        if(pose.field==0)fill=mix(mix(0x492216,fill,bright),0xfffae3,pow(max(0,light.dot(new V(-.3,-.54,.78))),16)*.64);
        double threshold=max(.68,w/1400.)*hypot(u.x,u.y)/abs(det);
        int line=mix(fill,0x101c29,pose.field==5?.88:.32);
        for(int y=top;y<=bottom;y++)for(int x=left;x<=right;x++){
            double dx=x+.5-a.x,dy=y+.5-a.y,r=(dx*v.y-dy*v.x)/det,t=(dy*u.x-dx*u.y)/det;
            if(r < -1e-10 || t < -1e-10 || r+t>1+1e-10)continue;
            int j=x+w*y;double z=a.z+r*u.z+t*v.z;
            if(z>depth[j]){id[j]=i;depth[j]=z;canvas[j]=t<threshold?line:fill;}
        }
    }
    void markers(){
        double radius=cbrt(data.f.markerVolume()*3/(4*PI))*pixels;
        double size=pose.field==5?max(.65,radius*.18):radius;
        double cut=pose.keep/100.*new double[]{spanX,spanY,spanZ}[pose.axis];
        for(int i=0;i<count;i++){
            if((pose.axis==1?spanY-xyz[3*i+1]:xyz[3*i+pose.axis])>cut)continue;
            shown++;
            V a=project(V.of(xyz,i));int fill=paint(i);
            int right=min(w-1,(int)(a.x+size)),bottom=min(h-1,(int)(a.y+size));
            for(int y=max(0,(int)(a.y-size));y<=bottom;y++)for(int x=max(0,(int)(a.x-size));x<=right;x++){
                double dx=(x+.5-a.x)/size,dy=(y+.5-a.y)/size,r=1-dx*dx-dy*dy;
                if(r<0)continue;
                double f=sqrt(r),z=a.z+size*f;int j=x+w*y;
                if(z<=depth[j])continue;
                id[j]=i;depth[j]=z;
                double light=max(0,-.42*dx-.6*dy+.68*f);
                canvas[j]=pose.field==0?mix(mix(0x10394a,fill,.12+.85*light),0xdefff1,pow(light,22)*.65):fill;
            }
        }
        visibleVolume=shown*data.f.markerVolume();
    }
}
