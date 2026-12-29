package org.gastronomica.research;
import static org.gastronomica.Bridge.*;
import static java.lang.Math.*;

public final class DoseChecks {
    private DoseChecks(){}
    static void test(boolean ok){if(!ok)throw new AssertionError();}
    static void close(double a,double b,double e){if(!(abs(a-b)<e))throw new AssertionError(a+" vs "+b);}
    static void reject(Runnable f){try{f.run();throw new AssertionError();}catch(IllegalArgumentException expected){/* refused */}}
    public static void main(String[] args){
        Curve uniform=new Curve(.03,.03,.03);
        double h0=.0002,d=.00008,F=.005;
        for(int n:new int[]{1,3,16,48}){
            for(double h:new double[]{.00006,.00008,.00012,h0}){
                Rig r=new Rig(n,d,h0,AREA*h,38,0,1.2,uniform);
                State s=prime(r);
                Drive load=new Drive(F,60);
                Field f=inspect(r,s,load);
                close(f.depth().m(),1/(12*.03),1e-12);
                close(f.peak()*r.area(h0)/2,F,1e-14);
                double turn=3*.03*r.volume()*r.volume()/(8*PI*F)*(pow(max(d,h),-4)-pow(h0,-4));
                double stop=turn+(h>d?3*PI*.03*pow(R,4)/(4*F)*(pow(d,-2)-pow(h,-2)):0);
                for(int k=0;k<5000&&s.stopAt()<0;k++){
                    s=advance(r,s,load,.01);
                    close(s.residual(r),0,1e-8);
                }
                close(s.stopAt()/stop,1,1e-9);
                if(h>d&&h<h0)close(s.edgeAt()/turn,1,1e-9);
                if(h<d){test(s.edgeAt()==-1);close(s.outJ(),0,1e-14);}
                close(s.workJ(),F*(h0-d),1e-16);
                test(inspect(r,s,load).rail()==F);
            }
        }
        Drive load=new Drive(F,60);
        Rig dry=new Rig(8,d,d,0,38,0,1,uniform);
        State s=advance(dry,prime(dry),load,.1);
        test(s.mean()==38&&s.workJ()==0&&inspect(dry,s,load).rail()==F);
        reject(()->new Rig(4,d,h0,0,38,0,1,uniform));
        reject(()->new Rig(4,d,h0,AREA*h0*1.01,38,0,1,uniform));
        reject(()->new Curve(.03,.02,.01).mu(33));
        Rig ref=new Rig(64,d,h0,AREA*.000125,38,0,1,uniform);
        reject(()->advance(ref,prime(ref),new Drive(.1,60),1));
        State z=advance(ref,prime(ref),new Drive(0,38),.01);
        close(z.mean(),38,1e-10);test(z.gap()==h0);
        System.out.println("um,n,steps,lid,mean,mobility");
        for(int gap:new int[]{80,125,200,300,400,500})for(int n:new int[]{1,2,4,8,16,32,64,128})for(int steps:new int[]{60,600,6000}){
            double[] t=new double[n];java.util.Arrays.fill(t,20);
            double lid=20;
            for(int i=0;i<steps;i++)lid=conduct(t,lid,48,.0004,gap*1e-6,0,12,.06/steps);
            double mean=java.util.Arrays.stream(t).average().orElseThrow();
            if(n==128&&gap==200&&steps==6000){
                close(lid,20.00569414,.001);close(mean,30.69627091,.05);
            }
            // A separate viscosity test with a manufactured profile.
            for(int i=0;i<n;i++)t[i]=60-20*(i+.5)/n;
            System.out.println(gap+","+n+","+steps+","+lid+","+mean+","+profile(t,new Curve(.04,.02,.01)).m());
        }
    }
}
