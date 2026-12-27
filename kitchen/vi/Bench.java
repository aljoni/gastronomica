package org.gastronomica;
import static java.lang.StrictMath.*;
import java.nio.file.*;
import java.io.*;
import static org.gastronomica.CavitySystem.*;

/** Manufactured mechanics and transport cases in SI. */
public final class Bench {
    private static void check(boolean b) { if(!b) throw new AssertionError(); }
    private static void record(PrintWriter w,String name,int n,double exact,double got) {
        w.println(name+","+n+","+exact+","+got+","+abs(exact-got));
    }
    public static void main(String[] args) throws IOException {
        try(var w=new PrintWriter(Files.newBufferedWriter(Path.of(args[0],"bench.csv"),StandardOpenOption.CREATE_NEW))) {
            w.println("experiment,steps,exact,numerical,absolute_error");
            for(int ratio:new int[]{1,3}) {
                double ca=1e-6/350,cb=ratio*ca,p=150000,q=100000,dt=.3;
                double equil=(p*ca+q*cb)/(ca+cb);
                double beta=(cb-ca)/(2*(ca+cb)),k=.025*1e-15/(12*.00002*.008*350)*(1/ca+1/cb);
                double ex=exp(-k*equil*dt);
                double target=(p-q)*ex/(1+beta*(p-q)/equil*(1-ex));
                double previous=Double.POSITIVE_INFINITY;
                for(int n:new int[]{1,4,16,64,256,1024}) {
                    double a=p,b=q;
                    for(int i=0;i<n;i++) {
                        double f=flow(a,b,ca,cb,.025,1e-5,.008,350,dt/n);
                        a-=f/ca; b+=f/cb;
                        check(a>=b && b>=q && a<=p && abs(a*ca+b*cb-p*ca-q*cb)<1e-16);
                    }
                    double e=abs(target-(a-b));
                    record(w,"slit_"+ratio+"_Pa",n,target,a-b);
                    check(ratio==1?e<2.e-8:e<previous*.35);
                    previous=e;
                }
            }
            // Fixed total increment 0.1. Matrix and face share 20 Pa s and
            // 40 Pa s viscosity. Both start relaxed before instantaneous loading.
            // Test the subsequent creep IVP with prescribed y(0)=0.
            double previous=1;
            for(int n:new int[]{1,4,16,64,256,1024}) {
                double h=.02/n,y=0;
                for(int i=0;i<n;i++) {
                    var f=new Pair(y,1000,40/h,20,0,0,1000*y,500*y*y,1);
                    double p=f.solve(0,2000*(.1-y),2000+20/h);
                    f.cost();
                    check(abs(f.energy-500*f.y*f.y)<1e-12 && abs(p-20-f.stress-(f.y-y)*40/h)<1e-7);
                    y=f.y;
                }
                double exact=.06*(-expm1(-1));
                record(w,"creep_ratio",n,exact,y);
                check(abs(y-exact)<previous*.35); previous=abs(y-exact);
            }
            for(double support:new double[]{0,100}) {
                var a=new NormalSupport.Section(.001,.2,100000,.004,support);
                var v=a.vented(); var s=a.sealed(.1002);
                record(w,"vented_"+support+"_m",1,support==0?0:.002,v.heightM());
                double h=support==0?.001:2*.1002/(99.8+sqrt(99.8*99.8+4*100*.1002));
                record(w,"sealed_"+support+"_m",1,h,s.heightM());
                check(abs(h-s.heightM())<1e-14 && abs(v.unbalancedN())<1e-12 && abs(s.unbalancedN())<1e-12);
                record(w,"vented_stop_"+support+"_N",1,support==0?.2:0,v.stopN());
                record(w,"open_at_2mm_"+support+"_N",1,support==0?-.2:0,a.assess(.002,100000).unbalancedN());
            }
            if(w.checkError()) throw new IOException();
        }
    }
}
