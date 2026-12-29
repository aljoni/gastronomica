package org.gastronomica.research;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.*;
import static java.lang.Math.*;
import static org.gastronomica.research.PanRun.*;

/** Direct Q1 mesh and finite-volume columns on the same plate. SI coordinates and orthographic camera. */
final class PanView {
    static final Color TEXT=new Color(0xf3f3ea),DIM=new Color(0x9fb4be),MINT=new Color(0x8aebc6);
    static final int[] SCALE={0x392469,0x305e9b,0x008d9b,0x55b781,0xe4d363,0xfff4bf};
    static int rgb(int r,int g,int b){return (r<<16)|(g<<8)|b;}
    static int mix(int a,int b,double k){
        return rgb((int)(((a>>16)&255)*(1-k)+((b>>16)&255)*k),(int)(((a>>8)&255)*(1-k)+((b>>8)&255)*k),
                (int)((a&255)*(1-k)+(b&255)*k));
    }
    static int scale(double k){
        double v=max(0,min(1,k))*(SCALE.length-1);
        int i=min(SCALE.length-2,(int)v);return mix(SCALE[i],SCALE[i+1],v-i);
    }
    static String fmt(String f,Object...a){return String.format(Locale.ROOT,f,a);}
    static String[] fields(boolean s){
        return new String[]{"Material","Temperature  °C","Retained melt  %","Compression  Pa","Volume  % ref","Raw mesh",
            "Axial set  × 100","Stiffness  Pa","Withdrawn  %","Contact  % ref","Film depth  µm","Lower origin  %","Film solid  %"};
    }
    record Pose(double yaw,double elev,double zoom,double dx,double dy,int field,int axis,int keep) {
        static Pose start(){return new Pose(24,31,1,0,0,0,1,100);}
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
    final int m;
    final V vertical;
    final double[] xyz,temp,phase,pressure,aux,plastic,taken;
    final int n,count;
    static final double DRAW_DEPTH=1e-6;
    double lo,hi,pixels,ca,sa,ce,se;
    int w,h;
    int[] id,canvas;
    double[] depth;
    Pose pose;
    double visibleVolume, meshVolume;
    int shown;
    PanView(State state){
        data=state;
        var film=state.f;
        m=film.nx();
        V up=new V(-film.ax(),-film.ay(),film.az());
        vertical=up.mul(1./up.norm());
        var s=data.s;
        xyz=s.xyz();temp=s.temperature();count=temp.length;
        phase=s.liquid();pressure=s.stress();n=s.resolution();
        plastic=s.plastic();taken=s.withdrawal();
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
    double tilt(){return toDegrees(atan2(data.f.ax(),data.f.az()));}
    int paint(int i){
        if(i>=count){
            int k=i-count;var f=data.f;
            if(f.blocked(k))return 0x18222c;
            if(f.height(k)<DRAW_DEPTH)return 0x495962;
            double frozen=f.thicknessSolid(k)/f.height(k);
            return switch(pose.field){
                case 10->scale(f.height(k)*1e6/hi);
                case 11->scale(f.origin0(k)/f.mass(k));
                case 12->scale(frozen);
                case 5->0x7ccfd3;
                case 1->scale((f.temperature(k)-lo)/(hi-lo));
                default->mix(mix(0xffc53d,0xba5211,min(1,f.height(k)/.0008)),0xffefc2,frozen);
            };
        }
        if(pose.field==5)return 0xbcdfeb;
        if(pose.field==0||pose.field>=10)return mix(0xffebae,0xffbd65,phase[i]);
        if(pose.field==9&&i>=n*n)return 0x465766;
        return scale((value(i)-lo)/(hi-lo));
    }
    String details(int i){
        if(i>=count){
            var f=data.f;int k=i-count;
            if(f.blocked(k))return "Blocked column #"+k+"    •    impermeable obstacle";
            if(f.mass(k)==0)return "Film #"+k+"    dry    •    no temperature or origin share";
            return fmt("Film #%d   %.3g µm   %.3g mg   %.1f °C   lower %.1f%%   solid %.1f%%",k,1e6*f.height(k),
                1e6*f.mass(k),f.temperature(k),100*f.origin0(k)/f.mass(k),100*f.thicknessSolid(k)/f.height(k));
        }
        if(i<0)return "Select a solid element or film column to inspect both histories";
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
        // Rotate the full computational frame so Earth up is constant on both sides.
        double a=p.x-.020,b=p.y-.010,c=p.z;
        double vx=vertical.x,vy=vertical.y,vz=vertical.z;
        double r=(vx*a+vy*b)/(1+vz)+c;
        double x=a-vx*r,y=b-vy*r,z=vx*a+vy*b+vz*c-.0055,d=x*sa-y*ca;
        return new V(w*(.5+pose.dx)+pixels*(x*ca+y*sa),h*(.51+pose.dy)+pixels*(d*se-z*ce),pixels*(d*ce+z*se));
    }
    void gridLine(Graphics2D g,V a,V b){
        V x=project(a),y=project(b);g.draw(new Line2D.Double(x.x,x.y,y.x,y.y));
    }
    BufferedImage render(int width,int height,Pose p){
        pose=p;w=width;h=height;
        lo=switch(p.field){case 1->10;case 3->-50;case 4->50;case 6->-10;default->0;};
        hi=switch(p.field){case 1->55;case 3->250;case 4->150;case 6->40;case 7->1600;case 9->300;case 10->800;default->100;};
        pixels=p.zoom*min(w/.097,h/.061);
        ca=cos(toRadians(p.yaw));sa=sin(toRadians(p.yaw));ce=cos(toRadians(p.elev));se=sin(toRadians(p.elev));
        var im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new RadialGradientPaint(w*.52f,h*.66f,h*.98f,new float[]{0,.65f,1},new Color[]{new Color(0x1e3746),new Color(0x10202c),new Color(0x09141f)}));
        g.fillRect(0,0,w,h);
        plate(g);
        g.dispose();
        id=new int[w*h];Arrays.fill(id,-1);
        depth=new double[w*h];Arrays.fill(depth,Double.NEGATIVE_INFINITY);
        canvas=((DataBufferInt)im.getRaster().getDataBuffer()).getData();
        shown=0;meshVolume=visibleVolume=0;
        receiver();
        surface();
        depth=null;canvas=null;
        return im;
    }
    void plate(Graphics2D g){
        // The physical surface is the upper plane. Perimeter lines are annotations.
        V[] plate={new V(-.020,-.010,0),new V(.060,-.010,0),new V(.060,.030,0),new V(-.020,.030,0)};
        var deck=new Path2D.Double();
        for(int i=0;i<4;i++){
            V t=project(plate[i]);if(i==0)deck.moveTo(t.x,t.y);else deck.lineTo(t.x,t.y);
        }
        deck.closePath();
        V a=project(plate[0]),b=project(plate[2]);
        if(pose.field==1)g.setColor(new Color(scale((data.rig.plateC()-lo)/(hi-lo))));
        else g.setPaint(new GradientPaint((float)a.x,(float)a.y,new Color(0x374952),
                    (float)b.x,(float)b.y,new Color(0x8696a1)));
        g.fill(deck);
        if(pose.field==0){
            // A narrow studio reflection, purely illustrative and independent of bath temperature.
            g.setPaint(new LinearGradientPaint(.10f*w,0f,.86f*w,.24f*h,new float[]{0,.44f,.60f,.83f,1},
                new Color[]{new Color(2,8,15,22),new Color(35,57,65,18),new Color(210,240,255,26),
                    new Color(29,44,71,16),new Color(4,9,18,37)}));
            g.fill(deck);
        }
        g.setStroke(new BasicStroke(max(.55f,w/1900f)));
        g.setColor(new Color(207,232,248,pose.field==5?52:25));
        for(int i=0;i<=16;i++)gridLine(g,new V(-.020+i*.005,-.010,0),new V(-.020+i*.005,.030,0));
        for(int i=0;i<=8;i++)gridLine(g,new V(-.020,-.010+i*.005,0),new V(.060,-.010+i*.005,0));
        g.setColor(new Color(195,226,246,169));
        g.setStroke(new BasicStroke(max(1f,w/1050f)));g.draw(deck);
        gridLine(g,new V(.020,-.010,0),new V(.020,.030,0));
        if(pose.field==0){
            // Soft contact accent on the visible guide, derived from the deformed base.
            var foot=new Path2D.Double();
            for(int i=0;i<4*n;i++){
                int j=i%n,side=i/n;
                int cell=switch(side){case 0->j;case 1->n-1+j*n;case 2->n*n-1-j;default->(n-1-j)*n;};
                V t=project(vertex(cell,switch(side){case 0->0;case 1->1;case 2->3;default->2;}));
                if(i==0)foot.moveTo(t.x,t.y);else foot.lineTo(t.x,t.y);
            }
            foot.closePath();g.setClip(deck);g.setColor(new Color(7,16,23,34));
            for(int k=1;k<=6;k++){
                g.setStroke(new BasicStroke((float)max(.4,pixels*.00032*k),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.draw(foot);
            }
            g.setClip(null);
        }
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
        int fill=paint(i);
        boolean body=i<count, natural=body?(pose.field==0||pose.field>=10):
            (pose.field<10&&pose.field!=1&&pose.field!=5);
        boolean wet=!body&&data.f.height(i-count)>=DRAW_DEPTH;
        boolean obstacle=!body&&data.f.blocked(i-count);
        if(natural&&body){
            double bright=.45+.55*max(0,light.dot(new V(-.50,-.69,.51)));
            double spec=pow(max(0,light.dot(new V(-.30,-.53,.79))),20)*.57;
            fill=mix(mix(0x824418,fill,bright),0xfffae3,spec);
        }
        if(natural&&wet)fill=mix(0x943b07,fill,.66+.34*abs(light.z));
        double lineWidth=max(.65,w/1500.);
        double distance=abs(det)/hypot(u.x,u.y);
        int line=mix(fill,0x101c29,pose.field==5?.93:natural?.08:.33);
        double unit=1./(pixels*.020),sweep=1./max(w,h);
        for(int y=top;y<=bottom;y++)for(int x=left;x<=right;x++){
            double dx=x+.5-a.x,dy=y+.5-a.y,r=(dx*v.y-dy*v.x)/det,t=(dy*u.x-dx*u.y)/det;
            if(r < -1e-10 || t < -1e-10 || r+t>1+1e-10)continue;
            int j=x+w*y;double z=a.z+r*u.z+t*v.z;
            if(z<=depth[j])continue;
            id[j]=i;depth[j]=z;
            if(obstacle)canvas[j]=floorMod(x+y,max(8,w/72))<lineWidth*2?0xa2a8b3:fill;
            else if(wet||body||pose.field==5){
                double edge=min(1,distance*t/lineWidth);
                int ink=fill;
                if(natural&&body){
                    double up=((h*(.51+pose.dy)-y-.5)*ce+z*se)*unit+.275;
                    ink=mix(fill,0x753708,.18*max(0,1-up));
                    ink=mix(ink,0xffffe8,.24*max(0,min(1,up-.1)));
                }else if(natural&&wet){
                    double glint=max(0,1-abs((x+.36*y)*sweep-.68)*6);
                    ink=mix(fill,0xfff4bd,glint*glint*.33);
                }
                canvas[j]=edge>=1?ink:mix(line,ink,edge);
            }
        }
    }
    // Draw each column on its resolved support. Conceal sub-micron heights optically only.
    double visibleDepth(int i){
        if(i<0||i>=m*m)return 0;
        double high=data.f.height(i);return high<DRAW_DEPTH?0:high;
    }
    void receiver(){
        double d=data.f.dx();
        for(int i=0;i<m*m;i++){
            double x=.020+i%m*d,y=-.010+i/m*d,high=visibleDepth(i);
            V[] p=new V[8];
            for(int l=4;l<8;l++)p[l]=project(new V(x+(l&1)*d,y+((l>>1)&1)*d,high));
            for(int face=0;face<6;face++){
                if(face==4)continue;
                int[] side=FACES[face];
                if(face<4){
                    if(high==0)continue;
                    double lower=visibleDepth(switch(face){
                        case 0->i%m==0?-1:i-1;case 1->i%m==m-1?-1:i+1;case 2->i-m;default->i+m;});
                    if(lower>=high)continue;
                    for(int v:side)if(v<4)p[v]=project(new V(x+(v&1)*d,y+((v>>1)&1)*d,lower));
                }
                V c=p[side[0]].add(p[side[2]]).mul(.5);
                for(int j=0;j<4;j++)triangle(p[side[j]],p[side[(j+1)%4]],c,i+count);
            }
        }
    }
}
