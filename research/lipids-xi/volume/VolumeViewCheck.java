package org.gastronomica.research;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;
import static java.lang.Math.*;
import static org.gastronomica.research.VolumeView.*;

/** Synthetic optical controls only. No transport experiment or empirical evidence. */
public final class VolumeViewCheck {
    private VolumeViewCheck(){}
    static void check(boolean valid){if(!valid)throw new AssertionError();}
    static BufferedImage render(Grid g,Camera c,int w){
        var img=new BufferedImage(w,w,BufferedImage.TYPE_INT_RGB);
        var b=img.createGraphics();
        try{paint(b,0,0,w,w,g,c);}finally{b.dispose();}
        return img;
    }
    static int[] pixels(Grid g,Camera c,int w){return render(g,c,w).getRGB(0,0,w,w,null,0,w);}
    static Camera pose(int axis,int slice,int mode){return new Camera(-33,29,1,axis,slice,mode,false,-1);}
    static Grid fixture(int n){
        var s=new double[n*n*n];var a=s.clone();
        for(int i=0;i<a.length;i++){
            s[i]=((317*i+714)%997)/997.;
            a[i]=((819*i+127)%1001)/1000.;
        }
        return new Grid(n,s,a,0,1);
    }
    static void sections(){
        int n=5,w=631;
        var grid=fixture(n);
        int count=0;
        for(int axis=0;axis<3;axis++)for(int slice=0;slice<n;slice++)for(int mode:new int[]{SLICE,CUT}){
            var c=pose(axis,slice,mode);
            var image=render(grid,c,w);
            double f=toRadians(-33),j=toRadians(29);
            for(int i=0;i<grid.values().length;i++){
                int[] q={i%n,i/n%n,i/n/n};
                if(q[axis]!=slice)continue;
                double[] d={(q[0]+.5)/n-.5,(q[1]+.5)/n-.5,(q[2]+.5)/n-.5};
                double x,y;
                if(mode==CUT){
                    d[axis]+=(axis==2?.5:-.5)/n;
                    x=(d[0]*cos(f)+d[1]*sin(f))/sqrt(3);
                    y=(d[2]*cos(j)+sin(j)*(d[1]*cos(f)-d[0]*sin(f)))/sqrt(3);
                }else{x=d[axis==0?1:0];y=d[axis==2?1:2];}
                int px=(int)(w*(.5+.926*x)),py=(int)(w*(.5-.926*y));
                check(pick(w,w,grid,c,px+.5,py+.5)==i);
                check((image.getRGB(px,py)&0xffffff)==rgb(grid.values()[i]));
                count++;
            }
        }
        check(count==750);
        check(pick(w,w,grid,new Camera(0,32,1,0,0,CUT,false,-1),w/2.,w/2.)==-1);
    }
    private record Span(double entry,double length,int cell) {}
    // Independent slab intersection against every voxel. Sort all chords and sum optical depths.
    static int reference(Grid g,Camera c,double x,double y){
        int n=g.n();double f=toRadians(c.yaw()),a=toRadians(c.tilt());
        double u=(x-.5)*n*sqrt(3)/.926,v=(.5-y)*n*sqrt(3)/.926;
        double[] o={n*.5+cos(f)*u-sin(f)*sin(a)*v,n*.5+sin(f)*u+cos(f)*sin(a)*v,n*.5+cos(a)*v};
        double[] d={-sin(f)*cos(a),cos(f)*cos(a),-sin(a)};
        var chords=new ArrayList<Span>();
        for(int i=0;i<n*n*n;i++){
            double lo=-10*n,hi=10*n;
            int[] corner={i%n,i/n%n,i/n/n};
            for(int k=0;k<3;k++){
                double r=(corner[k]-o[k])/d[k],s=(corner[k]+1-o[k])/d[k];
                lo=max(lo,min(r,s));hi=min(hi,max(r,s));
            }
            if(hi>lo)chords.add(new Span(lo,hi-lo,i));
        }
        chords.sort(Comparator.comparingDouble(Span::entry));
        int index=-1;double best=0,tau=0;
        for(var p:chords){
            double q=g.saturation()[p.cell],last=tau;
            tau+=(c.mode()==AMBER?4+16*q:6)*q*p.length/n;
            double w=exp(-last)-exp(-tau);
            if(w>best){best=w;index=p.cell;}
        }
        return index;
    }
    static void volume(){
        var g=fixture(7);var s=g.saturation().clone();var v=g.values().clone();
        var rng=new Random(501);
        for(int i=0;i<1024;i++){
            var c=new Camera(360*rng.nextDouble()-180,160*rng.nextDouble()-80,1,2,3,i%2==0?VOLUME:AMBER,false,-1);
            double x=rng.nextDouble(),y=rng.nextDouble();
            check(reference(g,c,x,y)==pick(500,500,g,c,x*500,y*500));
        }
        for(int mode:new int[]{VOLUME,AMBER}){
            var c=pose(0,2,mode);
            check(Arrays.equals(pixels(g,c,350),pixels(g,c,350)));
        }
        check(Arrays.equals(g.saturation(),s)&&Arrays.equals(g.values(),v));
        for(int yaw=-180;yaw<=180;yaw+=90)for(int tilt=-90;tilt<=90;tilt+=90){
            var c=new Camera(yaw,tilt,1,2,3,VOLUME,false,-1);
            check(pick(500,500,g,c,250,250)>=0);
            render(g,c,160);
        }
        Arrays.fill(s,0);
        check(pick(500,500,new Grid(7,s,v,0,1),pose(0,0,AMBER),250,250)==-1);
        s[0]=-1;
        try{render(new Grid(7,s,v,0,1),pose(0,0,VOLUME),180);throw new AssertionError();}
        catch(IllegalArgumentException expected){}
    }
    static void resolution(){
        // Homogeneous scalar and occupancy. The same optical depth should survive mesh changes.
        int[] first=null;
        for(int n:new int[]{1,4,17,64}){
            var s=new double[n*n*n]; Arrays.fill(s,.6);
            int[] p=pixels(new Grid(n,s,s,0,1),pose(1,0,VOLUME),192);
            if(first!=null)check(Arrays.equals(p,first));
            first=p;
        }
    }
    public static void main(String[] args){
        sections();volume();resolution();
        System.out.println("PASS 750 section cell/colour picks, 1024 independent chord comparisons, projection limits, replay, invalid saturation and homogeneous volume at 1/4/17/64 cubed.");
    }
}
