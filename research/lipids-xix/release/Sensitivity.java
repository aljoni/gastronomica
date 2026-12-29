package org.gastronomica.research;

import java.util.Arrays;
import java.util.Locale;
import org.gastronomica.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.research.Hob.*;

/** Projection and stepping from DirectChecks. No production changes. JDK 21. */
public final class Sensitivity {
    private Sensitivity() {}
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    private static double dot(double[] a,double[] b){
        double s=0;for(int i=0;i<a.length;i++)s+=a[i]*b[i];return s;
    }

    // Independent geometry: clip a quadrant by subtracting nonoverlapping
    // circular segments. Work in cell widths, use inclusion-exclusion for a cell.
    private static double cap(double x,double r){
        return x>=r?0:.5*(r*r*acos(x/r)-x*sqrt((r-x)*(r+x)));
    }
    private static double box(int a,int b,double r){
        if(a*b==0)return 0;
        if(r*r>=a*a+b*b)return a*b;
        return PI*r*r*.25-cap(a,r)-cap(b,r);
    }
    private static double fraction(int x,int y,double r){
        if(r<=hypot(x,y))return 0;
        if(r>=hypot(x+1,y+1))return 1;
        return box(x+1,y+1,r)-box(x+1,y,r)-box(x,y+1,r)+box(x,y,r);
    }
    private static double[][] overlap(int m,int rings){
        double[][] weights=new double[m*m][rings];
        for(int k=0;k<m*m;k++){
            int x=max(k%m-m/2,m/2-1-k%m),y=max(k/m-m/2,m/2-1-k/m);
            double prev=0;
            for(int i=0;i<rings;i++){
                double curr=fraction(x,y,((i+1.)*5*m)/(3*rings));
                check(curr>=prev && curr<=1,"Monotonic overlap");
                weights[k][i]=curr-prev;prev=curr;
            }
            check(prev==1,"Missing area");
        }
        return weights;
    }
    // Comparison only. The first alternative merges the patch to a uniform disk
    // on both sides of the exchange. The second varies the receiving grid alone.
    private static void alternate(State s,boolean disk,double[][] w){
        Plan p=s.p;Drive d=p.at(s.tick);
        double dt=1./p.steps();
        double[] tile=new double[w.length];
        for(int j=0;j<p.steps();j++){
            double[] c=s.pan.base();
            if(disk)Arrays.fill(tile,s.pan.average(PATCH));
            else for(int i=0;i<tile.length;i++)tile[i]=dot(w[i],c);
            double[] q=s.rig.floorStep(dt,tile,IslandRig.ACCESS*p.rate());
            if(disk)s.pan.step(dt,d.watts(),d.ring(),22,PATCH,Arrays.stream(q).sum()/dt);
            else {
                double[] out=new double[c.length];
                for(int k=0;k<q.length;k++)if(q[k]!=0)
                    for(int i=0;i<c.length;i++)out[i]+=w[k][i]*q[k]/dt;
                s.pan.exchange(dt,d.watts(),d.ring(),22,out);
            }
            for(double t:s.pan.base())check(t>=10 && t<=55,"Drive domain");
        }
        s.tick++;s.audit();
    }

    public static void main(String[] args) {
        System.out.println("side,hz,access,off_mL,continued_mL,difference_uL,peak_abs_difference_uL,peak_s,off_peak_depth_mm,continued_peak_depth_mm,off_last_second_uL,continued_last_second_uL,max_balance_J");
        for(int[] cond:new int[][]{{30,4,4},{24,4,4},{36,4,4},{42,4,4},{48,4,4},{60,4,4},
                {30,8,4},{30,16,4},{30,4,0},{30,4,1},{30,4,8},{30,4,16}}){
            int m=cond[0],hz=cond[1];
            double rate=cond[2]*.25;
            var w=overlap(m,64);
            var a=example("Direct");
            Plan p=new Plan(a.kind(),64,4,hz,49,15,a.ml(),a.a(),a.b(),a.c(),a.contact(),a.latent(),rate,a.stages());
            State x=new State(p),y=new State(p.fork(180,32,false,0));
            if(m!=30){
                x.rig=new IslandRig(4,m,true,true,false,1,false);
                y.rig=new IslandRig(4,m,true,true,false,1,false);
            }
            double peak=0,maxJ=0,lastX=0,lastY=0;
            int peakTime=0;
            for(int t=1;t<=360;t++){
                lastX=x.filmMl();lastY=y.filmMl();
                for(State s:new State[]{x,y}){
                    if(m==30)s.advance();else alternate(s,false,w);
                    maxJ=max(maxJ,abs(s.residual()));
                    check(abs(s.rig.massError())<1e-12,"Mass");
                }
                if(t<=180)check(Arrays.equals(x.bytes(),y.bytes()),"Prefix");
                double d=1000*abs(y.filmMl()-x.filmMl());
                if(d>peak){peak=d;peakTime=t;}
            }
            double dx=0,dy=0;
            for(int i=0;i<m*m;i++){
                dx=max(dx,1000*x.rig.film().height(i));
                dy=max(dy,1000*y.rig.film().height(i));
            }
            System.out.printf(Locale.ROOT,"%d,%d,%.3f,%.12g,%.12g,%.12g,%.12g,%d,%.10g,%.10g,%.10g,%.10g,%.4g%n",
                    m,hz,rate,x.filmMl(),y.filmMl(),1000*(y.filmMl()-x.filmMl()),peak,peakTime,
                    dx,dy,1000*(x.filmMl()-lastX),1000*(y.filmMl()-lastY),maxJ);
        }
    }
}
