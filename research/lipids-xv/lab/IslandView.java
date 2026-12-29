package org.gastronomica.research;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.*;
import static java.lang.Math.*;
import static org.gastronomica.research.IslandSurface.*;

/** Direct Q1 mesh and finite-volume columns on the same plate. SI coordinates and orthographic camera. */
final class IslandView {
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
    static String[] fields(){
        return new String[]{"Material","Temperature  °C","Retained melt  %","Compression  Pa","Volume  % ref","Raw mesh",
            "Axial set  × 100","Stiffness  Pa","Withdrawn  %","Contact  % ref","Film depth  µm","Lower origin  %","Film solid  %",
            "Plate  °C","Open area  %","Release  µg/s"};
    }
    record Pose(double yaw,double elev,double zoom,double dx,double dy,int field,int axis,int keep,double light){
        boolean plateMap(){return field>=13;}
    }
    record V(double x,double y,double z){
        V add(V b){return new V(x+b.x,y+b.y,z+b.z);}
        V sub(V b){return new V(x-b.x,y-b.y,z-b.z);}
        V mul(double a){return new V(x*a,y*a,z*a);}
        V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        double dot(V b){return x*b.x+y*b.y+z*b.z;}
        double norm(){return sqrt(dot(this));}
        static V of(IslandSurface.Point p){return new V(p.x(),p.y(),p.z());}
    }
    static final int[][] FACES={{0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6}};
    final IslandSurface data;
    final int n,m,count;
    final V vertical;
    static final double DRAW_DEPTH=1e-6;
    double lo,hi,pixels,ca,sa,ce,se,cl,sl;
    int w,h;
    int[] id,canvas;
    double[] depth;
    Pose pose;
    double visibleVolume,meshVolume,drawnVolume;
    int shown;
    IslandView(IslandSurface state){
        data=state;n=state.n();m=state.m();count=state.elements().size();
        vertical=V.of(data.up());
    }
    Element body(int i){return data.elements().get(i);}
    IslandSurface.Column column(int k){return data.columns().get(k);}
    double contact(int i){
        if(i>=n*n)return 0;
        V a=vertex(i,0),b=vertex(i,1),c=vertex(i,3),d=vertex(i,2);
        return abs(c.sub(a).cross(d.sub(b)).z)*50*n*n/.0004;
    }
    double value(int i){
        Element e=body(i);
        return switch(pose.field){
            case 1->e.celsius();case 2->e.liquidShare()*100;case 3->e.compression();
            case 4->e.volume()*100*count/8e-6;case 6->100*e.set();case 7->e.modulus();
            case 8->100*e.outShare();case 9->contact(i);default->0;};
    }
    double tilt(){return toDegrees(atan2(-vertical.x,vertical.z));}
    int paint(int i){
        if(i>=count){
            IslandSurface.Column c=column(i-count);
            if(pose.plateMap())return scale((switch(pose.field){
                case 13->c.plateC();case 14->100*c.open();default->1e9*c.release();}-lo)/(hi-lo));
            if(c.obstacle())return 0x18222c;
            if(c.depth()<DRAW_DEPTH)return pose.field==1?scale((c.plateC()-lo)/(hi-lo)):0x495962;
            double frozen=c.frozenDepth()/c.depth();
            return switch(pose.field){
                case 10->scale(c.depth()*1e6/hi);
                case 11->scale(c.lower()/c.mass());
                case 12->scale(frozen);
                case 5->0x7ccfd3;
                case 1->scale((c.filmC()-lo)/(hi-lo));
                default->mix(mix(0xffce4f,0xb84d0b,min(1,c.depth()/.0007)),0xffefc2,frozen);
            };
        }
        if(pose.field==5)return 0xbcdfeb;
        if(pose.field==0)return mix(0xffedb6,0xffbe62,body(i).liquidShare());
        if(pose.field>=10||pose.field==9&&i>=n*n)return 0x465766;
        return scale((value(i)-lo)/(hi-lo));
    }
    String details(int i){
        if(i>=count){
            int k=i-count;var c=column(k);
            String base=fmt("Plate #%d   %.2f °C   %.1f%% open   %.3g µg/s",k,c.plateC(),100*c.open(),1e9*c.release());
            if(c.obstacle())return base+"   ·   obstacle";
            if(c.open()==0)return base+"   ·   covered";
            if(c.mass()==0)return base+"   ·   dry";
            if(pose.plateMap())return base+fmt("   ·   %.3g µm",1e6*c.depth());
            return fmt("Film #%d   %.3g µm   %.3g mg   %.1f °C   lower %.1f%%   solid %.1f%%",k,1e6*c.depth(),
                1e6*c.mass(),c.filmC(),100*c.lower()/c.mass(),100*c.frozenDepth()/c.depth());
        }
        if(i<0)return "Select a body cell or plate column to inspect both histories";
        var e=body(i);
        return fmt("#%d   %.2f °C   %.1f Pa   p %+.3f   melt %.1f%%   out %.1f%%   μ %.0f Pa",
            i,e.celsius(),e.compression(),e.set(),100*e.liquidShare(),100*e.outShare(),e.modulus());
    }
    V vertex(int i,int v){return V.of(data.vertex(i,v));}
    V project(V p){
        // Rotate the full computational frame so Earth up is constant on both sides.
        double a=p.x-.010,b=p.y-.010,c=p.z;
        double vx=vertical.x,vy=vertical.y,vz=vertical.z;
        double r=(vx*a+vy*b)/(1+vz)+c;
        double x=a-vx*r,y=b-vy*r,z=vx*a+vy*b+vz*c-(pose.plateMap()?0:.0075),d=x*sa-y*ca;
        return new V(w*(.5+pose.dx)+pixels*(x*ca+y*sa),h*(.51+pose.dy)+pixels*(d*se-z*ce),pixels*(d*ce+z*se));
    }
    void gridLine(Graphics2D g,V a,V b){
        V x=project(a),y=project(b);g.draw(new Line2D.Double(x.x,x.y,y.x,y.y));
    }
    BufferedImage render(int width,int height,Pose p){
        pose=p;w=width;h=height;
        lo=switch(p.field){case 1,13->10;case 3->-50;case 4->50;case 6->-10;default->0;};
        hi=switch(p.field){case 1,13->55;case 3->250;case 4->150;case 6->40;case 7->1600;case 9->300;case 10->800;case 15->50;default->100;};
        pixels=p.zoom*min(w/.079,h/.067);
        cl=cos(toRadians(p.light));sl=sin(toRadians(p.light));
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
        shown=0;meshVolume=visibleVolume=drawnVolume=0;
        receiver();
        if(!pose.plateMap())surface();
        annotate(im);
        depth=null;canvas=null;
        return im;
    }
    Path2D square(double a,double b){
        var outline=new Path2D.Double();
        for(V p:new V[]{new V(a,a,0),new V(b,a,0),new V(b,b,0),new V(a,b,0)}){
            V t=project(p);
            if(outline.getCurrentPoint()==null)outline.moveTo(t.x,t.y);else outline.lineTo(t.x,t.y);
        }
        outline.closePath();return outline;
    }
    void plate(Graphics2D g){
        var deck=square(-.020,.040);
        g.setPaint(new GradientPaint(.1f*w,.96f*h,new Color(0x253849),.86f*w,.12f*h,new Color(0x8295a0)));
        g.fill(deck);
        if(pose.field==0){
            float x=(float)(.46*w*cl),y=(float)(.46*w*sl+.07*h*cl);
            g.setPaint(new LinearGradientPaint(.5f*w-x,.5f*h-y,.5f*w+x,.5f*h+y,new float[]{0,.37f,.60f,.81f,1},
                new Color[]{new Color(2,8,15,42),new Color(35,57,65,18),new Color(210,240,255,39),
                    new Color(29,44,71,16),new Color(4,9,18,37)}));
            g.fill(deck);
            var foot=square(data.low(),data.high());
            g.setClip(deck);g.setColor(new Color(2,8,20,37));
            for(int k=1;k<=8;k++){
                g.setStroke(new BasicStroke((float)max(.4,pixels*.00040*k),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.draw(foot);
            }
            g.setClip(null);
        }
        g.setColor(new Color(207,232,248,25));g.setStroke(new BasicStroke(max(.55f,w/1900f)));
        for(int i=0;i<=12;i++){
            double a=-.020+i*.005;
            gridLine(g,new V(a,-.020,0),new V(a,.040,0));
            gridLine(g,new V(-.020,a,0),new V(.040,a,0));
        }
        g.setColor(new Color(195,226,246,169));
        g.setStroke(new BasicStroke(max(1f,w/1050f)));g.draw(deck);
    }
    void annotate(BufferedImage im){
        if(w<32||h<32)return;
        var g=im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        double u=h/430.;
        if(pose.plateMap()){
            g.setColor(new Color(255,255,255,194));
            g.setStroke(new BasicStroke((float)max(1,1.35*u)));g.draw(square(data.low(),data.high()));
        }
        g.setColor(TEXT);g.setStroke(new BasicStroke((float)max(1,1.4*u)));
        g.setFont(new Font("SansSerif",Font.PLAIN,max(8,(int)round(12*u))));
        int x=(int)(15*u),y=(int)(h-15*u),l=(int)round(.005*pixels);
        if(l>12&&x+l+45*u<w*.55){
            g.setColor(new Color(7,16,27,172));
            g.fillRoundRect((int)(7*u),(int)(y-14*u),l+(int)(62*u),(int)(25*u),6,6);
            g.setColor(TEXT);g.drawLine(x,y,x+l,y);
            g.drawString("5 mm",x+l+(int)(9*u),y+(int)(4*u));
        }
        V c=project(new V(.010,.010,0));
        for(int i=0;i<2;i++){
            V p=project(new V(i==0?.015:.010,i==0?.010:.015,0)).sub(c);
            double x0=w-45*u,y0=h-45*u,dy=p.y/hypot(p.x,p.y),dx=p.x/hypot(p.x,p.y);
            g.setColor(i==0?MINT:TEXT);
            g.draw(new Line2D.Double(x0,y0,x0+dx*20*u,y0+dy*20*u));
            g.drawString(i==0?"+x":"+y",(float)(x0+(dx*29-7)*u),(float)(y0+(dy*29+4)*u));
        }
        g.dispose();
    }
    void surface(){
        int[] dims={n,n,n};
        dims[pose.axis]=(int)ceil(n*pose.keep/100.);
        for(int i=0;i<count;i++){
            int[] k={i%n,i/n%n,i/n/n};
            if(pose.axis==1){k[1]-=n-dims[1];if(k[1]<0)continue;}
            if(k[pose.axis]>=dims[pose.axis])continue;
            shown++;visibleVolume+=body(i).volume();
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
        boolean body=i<count,natural=pose.field==0;
        boolean wet=!body&&!pose.plateMap()&&column(i-count).depth()>=DRAW_DEPTH;
        boolean obstacle=!body&&!pose.plateMap()&&column(i-count).obstacle()&&pose.field!=1;
        if(natural&&body){
            double diffuse=light.dot(new V(-.50*cl+.69*sl,-.69*cl-.50*sl,.51));
            double bright=.36+.64*max(0,diffuse);
            double spec=pow(max(0,(diffuse+light.z)/1.738),24)*.54;
            fill=mix(mix(0x824418,fill,bright),0xfffae3,spec);
        }
        if(natural&&wet)fill=mix(0x943b07,fill,.66+.34*abs(light.z));
        double lineWidth=max(.65,h/840.);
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
            else if(wet||body||pose.field==5||pose.field==1||pose.plateMap()){
                double edge=min(1,distance*t/lineWidth);
                int ink=fill;
                if(natural&&body){
                    double up=((h*(.51+pose.dy)-y-.5)*ce+z*se)*unit+.375;
                    ink=mix(fill,0x753708,.29*max(0,1-up));
                    ink=mix(ink,0xffffe8,.28*max(0,min(1,up-.1)));
                }else if(natural&&wet){
                    double glint=max(0,1-abs(((x-.5*w)*cl+(y-.5*h)*sl)*sweep-.13)*6);
                    ink=mix(fill,0xfff4bd,glint*glint*.33);
                }
                canvas[j]=edge>=1?ink:mix(line,ink,edge);
            }
        }
    }
    // Split the open part of each column into disjoint rectangles around the live footprint.
    double visibleDepth(int i){
        if(i<0||i>=m*m)return 0;
        double high=column(i).depth();return high<DRAW_DEPTH?0:high;
    }
    void receiver(){
        double d=data.pitch(),a=data.low(),b=data.high();
        for(int i=0;i<m*m;i++){
            IslandSurface.Column cell=column(i);
            double x=cell.x()-d*.5,y=cell.y()-d*.5,X=x+d,Y=y+d;
            double depth=visibleDepth(i);
            if(pose.plateMap()||depth==0||cell.open()>=1){
                tile(i,x,y,X,Y,pose.plateMap()?0:depth);
                continue;
            }
            double l=max(x,a),r=min(X,b),t=max(y,a),u=min(Y,b);
            if(l>=r||t>=u){tile(i,x,y,X,Y,depth);continue;}
            tile(i,x,y,l,Y,depth);tile(i,r,y,X,Y,depth);
            tile(i,l,y,r,t,depth);tile(i,l,u,r,Y,depth);
        }
    }
    void tile(int i,double x,double y,double X,double Y,double high){
        if(X<=x||Y<=y)return;
        drawnVolume+=(X-x)*(Y-y)*high;
        V[] p=new V[8];
        for(int l=4;l<8;l++)p[l]=project(new V((l&1)==0?x:X,(l&2)==0?y:Y,high));
        for(int face=5;face>=0;face--){
            if(face==4){
                if(high==0)return;
                continue;
            }
            int[] side=FACES[face];
            if(face<4){
                IslandSurface.Column c=column(i);double d=.5*data.pitch();
                boolean edge=abs(switch(face){
                    case 0->x-(c.x()-d);case 1->X-(c.x()+d);case 2->y-(c.y()-d);default->Y-(c.y()+d);})<1e-12;
                double lower=edge?visibleDepth(switch(face){
                    case 0->i%m==0?-1:i-1;case 1->i%m==m-1?-1:i+1;case 2->i-m;default->i+m;}):0;
                if(lower>=high)continue;
                for(int v:side)if(v<4)p[v]=project(new V((v&1)==0?x:X,(v&2)==0?y:Y,lower));
            }
            V c=p[side[0]].add(p[side[2]]).mul(.5);
            for(int j=0;j<4;j++)triangle(p[side[j]],p[side[(j+1)%4]],c,i+count);
        }
    }
}
