package org.gastronomica.studio;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import org.gastronomica.*;
import org.gastronomica.FlowLayer.*;
import org.gastronomica.studio.MaterialSurface.Point;
import static java.lang.Math.*;

/** Numerical display verification. No replay, stepping or graphics loop inside the renderer. */
public final class FlowSurfaceCheck {
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    private static final class Integral implements MaterialSurface.Sink {
        final Reading r;
        final double dx;
        final double[] byCell;
        int count;
        double sum,area;
        Integral(Reading r){
            this.r=r;dx=r.dx()*1000;byCell=new double[r.n()*r.n()];
        }
        private static void valid(Point p){
            double n=hypot(p.ny(),hypot(p.nx(),p.nz()));
            check(p.y()>=0&&Double.isFinite(p.y())&&abs(n-1)<1e-9,"normal or depth");
        }
        public void face(Point a,Point b,Point c){
            valid(a);valid(b);valid(c);count++;
            double twice=(b.z()-a.z())*(c.x()-a.x())-(c.z()-a.z())*(b.x()-a.x());
            if(abs(twice)<1e-11)return; // vertical skirt
            check(twice>0,"inverted top");
            double x=(a.x()+b.x()+c.x())/3,z=(a.z()+b.z()+c.z())/3;
            int i=(int)round(x/dx)+r.n()/2, j=(int)round(z/dx)+r.n()/2;
            var p=r.cells().get(i+j*r.n());
            check(p.depth()>0,"cap crossed into an empty site");
            validPosition(a,p);validPosition(b,p);validPosition(c,p);
            double amount=twice*(a.y()+b.y()+c.y())/6;
            byCell[p.id()]+=amount;sum+=amount;area+=twice*.5;
        }
        void validPosition(Point q,Cell p){
            check(abs(q.x()-p.x()*1000)<=dx/2+1e-10&&abs(q.z()-p.z()*1000)<=dx/2+1e-10,"outside footprint");
            if(hypot(q.x()-p.x()*1000,q.z()-p.z()*1000)<1e-10)
                check(abs(q.y()-p.depth()*1000)<1e-9,"centre changed");
        }
        double audit(){
            double target=0,largest=0;
            for(var p:r.cells()){
                double v=dx*dx*1000*p.depth();
                target+=v;largest=max(largest,abs(v-byCell[p.id()]));
            }
            check(abs(sum-target)<1e-9*max(1,target),"bad integral");
            return largest;
        }
    }
    // Independent connectivity audit by label relaxation on shared faces.
    private static int components(Integral m){
        int n=m.r.n();
        int[] labels=new int[n*n];
        for(Cell c:m.r.cells())labels[c.id()]=c.depth()>0?c.id():-1;
        boolean changed;
        do{
            changed=false;
            for(int j=0;j<labels.length;j++)if(labels[j]>=0){
                for(int k:new int[]{j-1,j+1,j-n,j+n})
                    if(k>=0&&k<labels.length&&labels[k]>=0&&labels[k]<labels[j]
                       &&abs(k%n-j%n)+abs(k/n-j/n)==1){
                        labels[j]=labels[k];changed=true;
                    }
            }
        }while(changed);
        double[] target=new double[n*n],actual=new double[n*n];
        for(Cell c:m.r.cells())if(c.depth()>0){
            target[labels[c.id()]]+=m.dx*m.dx*c.depth()*1000;
            actual[labels[c.id()]]+=m.byCell[c.id()];
        }
        int count=0;
        for(int j=0;j<labels.length;j++)if(target[j]>0){
            count++;
            check(abs(actual[j]/target[j]-1)<1e-9,"island quadrature");
        }
        return count;
    }
    private static void localMasks(){
        // Every nonempty 3 by 3 binary occupancy pattern, including diagonal touches.
        for(int mask=1;mask<512;mask++){
            var cells=new ArrayList<Cell>();
            for(int i=0;i<9;i++){
                double h=(mask&(1<<i))==0?0:(i+1)*.0004;
                cells.add(new Cell(i,(i%3-1)*.01,(i/3-1)*.01,h,h*.1,20,.7,.1,.1,.1,0,0,20));
            }
            var r=new Reading(3,.01,cells,0,0,20,cells.stream().mapToDouble(Cell::massKg).sum(),
                 0,.1,Integer.bitCount(mask)*.0001);
            for(int q:new int[]{1,4,8}){
                var m=new Integral(r);
                var v=FlowSurface.reconstruct(r,q,m);
                m.audit();
                check(components(m)==v.regions(),"component count");
            }
        }
    }
    private static void verify(String trial,Reading r){
        var raw=new Integral(r);
        FlowSurface.grid(r,raw);
        check(raw.audit()<1e-8,"grid volume");
        for(int q:new int[]{1,4,8}){
            var m=new Integral(r);
            var v=FlowSurface.reconstruct(r,q,m);
            double e=m.audit();
            check(abs(m.area-v.area())<1e-6&&abs(m.sum-v.volume())<1e-6,"independent quadrature");
            check(components(m)==v.regions(),"component count");
            check(v.maxRegionError()<1e-9&&v.maxAdjustment()<.5,"region constraint");
            if(trial.equals("islands"))check(v.regions()==3,"diagonal or open gap bridged");
            double discrepancy=0;
            for(int j=0;j<m.byCell.length;j++)discrepancy+=abs(m.byCell[j]-raw.byCell[j]);
            System.out.printf(Locale.ROOT,"%s,%d,%d,%d,%d,%d,%d,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g%n",
                trial,r.seconds(),r.n(),q,v.wet(),v.regions(),m.count,raw.area,m.area,m.sum,abs(m.sum/raw.sum-1),v.maxRegionError(),e,v.maxAdjustment(),discrepancy/(2*raw.sum));
        }
    }
    private static Reading islands(){
        var cells=new ArrayList<Cell>();int n=9;double dx=.01;
        for(int i=0;i<n*n;i++){
            int x=i%n,z=i/n;
            double h=(x==2&&z==2?.003:x==3&&z==3?.007:x>=5&&x<=7&&z>=1&&z<=7&&!(x==6&&z==3)?.001*z:0);
            cells.add(new Cell(i,(x-4)*dx,(z-4)*dx,h,1000*h*dx*dx,20,.7,.1,.1,.1,0,0,20));
        }
        return new Reading(n,dx,cells,0,0,20,cells.stream().mapToDouble(Cell::massKg).sum(),0,.1,22*dx*dx);
    }
    public static void main(String[] args)throws Exception{
        System.out.println("trial,seconds,n,curve_chords,wet_cells,regions,triangles,grid_mm2,projected_mm2,volume_mm3,volume_rel,worst_region_rel,worst_local_mm3,max_ring_scale_change,column_total_variation");
        localMasks();
        verify("islands",islands());
        for(int n:new int[]{21,33,49}){
            var a=FlowLayer.spread(new Mixture().add(Ingredients.builtIn().get("egg"),.1,20).save(),Law.standard(n));
            for(int t:new int[]{0,30,76,77,79,80,81,101,151}){
                int left=t-a.seconds();
                if(left>0) a=a.evolved(145,left,null);
                if(t==79)a=a.withEmulsion(Pour.packet(20,6),-.028,0,.043);
                var before=a.save();verify("flow",a.read());
                check(Arrays.equals(before,a.save()),"reading changed state");
                if(t==76||t==80)a=a.evolved(145,1,new PanSheet.Stroke(-.083,.010,.083,-.006));
            }
        }
        for(String f:args){
            var p=Path.of(f);
            var s=Session.load(p);
            var r=s.flow();check(r!=null,"expected active flow layer");
            verify(p.getFileName().toString(),r);
            check(r.equals(s.flow()),"render altered checkpoint");
        }
    }
}
