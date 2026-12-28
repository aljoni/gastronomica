package org.gastronomica.studio;

import static java.lang.Math.*;
import java.util.*;
import org.gastronomica.*;
import org.gastronomica.studio.MaterialSurface.Point;

/** Independent mesh integral and column-centre ray samples. Never feeds a solver step. */
public final class ReconstructionCheck {
    static final class Rays implements MaterialSurface.Sink {
        final List<PanSheet.Parcel> samples;
        final double[] heights;
        double volume, area;
        int faces;
        Rays(PanSheet.Reading s){
            samples=s.parcels();
            heights=new double[samples.size()];
        }
        static double twice(double x,double z,Point b,Point c){
            return (b.z()-z)*(c.x()-x)-(b.x()-x)*(c.z()-z);
        }
        public void face(Point a,Point b,Point c){
            double d=twice(a.x(),a.z(),b,c);
            if(d< -1e-7)throw new AssertionError("Folded surface");
            if(d<1e-12)return;
            volume+=d*(a.y()+b.y()+c.y())/6;
            area+=d*.5;
            faces++;
            for(var p:samples){
                double x=p.x()*1000,z=p.z()*1000;
                double u=twice(x,z,b,c)/d, v=twice(x,z,c,a)/d,w=1-u-v;
                if(min(u,min(v,w))>=-1e-9)
                    heights[p.id()]=max(heights[p.id()],u*a.y()+v*b.y()+w*c.y());
            }
        }
        double depthError(){
            double worst=0;
            for(var p:samples){
                if(!(heights[p.id()]>0))throw new AssertionError("Uncovered centre");
                worst=max(worst,abs(heights[p.id()]-1000*p.depth()));
            }
            return worst;
        }
    }
    // Reproduce unequal chord truncation. Both halves must still have
    // sidewalls even where the third site clips the opposite cap first.
    static void junction(){
        var b=PanSheet.spread(new Mixture().add(Ingredients.builtIn().get("egg"),.08,20).save()).read();
        var p=b.parcels().getFirst();
        double d=p.pitch();
        var r=new PanSheet.Reading(0,List.of(
            SurfaceCheck.variant(p,0,0,0,0,0,0),
            SurfaceCheck.variant(p,1,d,0,0,0,0),
            new PanSheet.Parcel(2,.4*d,1.05*d,0,d,p.depth(),0,2,false,p.cells(),0,0,0)),
            b.massKg(),20,b.moisture(),0,0,b.contactM2(),0,0,0,0,3,0,0,0);
        int[] skirts={0};
        MaterialSurface.reconstruct(r,(a,q,c)->{
            double x=500*d;
            if(abs(a.x()-x)+abs(q.x()-x)+abs(c.x()-x)<1e-7&&
                    min(a.y(),min(q.y(),c.y()))==0)skirts[0]++;
        });
        if(skirts[0]<4)throw new AssertionError("Unclosed paired sidewalls");
    }
    public static void main(String[] args){
        junction();
        System.out.println("material,t_s,display,angular,radial,top_triangles,area_mm2,volume_mm3,rel_volume_error,worst_centre_mm");
        for(String id:new String[]{"egg","egg_white"}){
            var p=PanSheet.spread(new Mixture().add(Ingredients.builtIn().get(id),.08,20).save());
            for(int step=0;step<=180;step++){
                PanSheet.Stroke stroke=step==111?new PanSheet.Stroke(-.083,.010,.083,-.006):null;
                if(step>0)p.advance(145,false,stroke);
                if(step%10!=0&&step!=111)continue;
                var before=p.save();var s=p.read();
                var u=Continuum.support(s);
                if(step>110&&u!=null)throw new AssertionError("Displacement lost");
                for(int q:new int[]{1,2,4}){
                    if(u==null&&q!=2)continue;
                    var m=new Rays(s);
                    if(u!=null)Continuum.sample(s,u,m,56*q,11*q);
                    else MaterialSurface.reconstruct(s,m);
                    double e=abs(m.volume/(1e9*p.observe().volumeM3())-1);
                    double centre=m.depthError();
                    if(e>=1e-9||centre>(u==null?1e-7:.15))throw new AssertionError(e+" "+centre);
                    System.out.printf(Locale.ROOT,"%s,%d,%s,%d,%d,%d,%.12g,%.12g,%.12g,%.12g%n",
                        id,step,u==null?"patch":"connected",u==null?0:56*q,u==null?0:11*q,
                        m.faces,m.area,m.volume,e,centre);
                }
                if(!Arrays.equals(before,p.save()))throw new AssertionError("Physical mutation");
            }
        }
    }
}
