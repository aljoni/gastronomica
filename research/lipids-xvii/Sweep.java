package org.gastronomica.research;

import static java.lang.Math.*;
import static org.gastronomica.Bridge.*;
import static org.gastronomica.research.DoseRun.*;

public final class Sweep {
    private Sweep(){}
    static final Curve A=new Curve(.04629,.02718,.01807);
    static final Curve B=new Curve(.03527,.02232,.01487);
    static final Curve C=new Curve(.04249,.02579,.01721);
    static final Curve MIX=new Curve(.04078,.02475,.01647);
    static void point(String label,Curve c,int n,int sub,double ul,double load,double resistance,double bath){
        Rig r=new Rig(n,.00008,.0002,ul*1e-9,38,resistance,1.2,c);
        Plan p=new Plan(r,label,sub,java.util.List.of(new Stage(480,new Drive(load,bath))));
        long start=System.nanoTime();
        Journal j=run(p,null,0,p.last(),k->{});
        long wall=System.nanoTime()-start;
        State a=j.s(1),b=j.s(60),z=j.s(480);
        double worst=0,shear=0;
        for(int i=0;i<=j.end();i++){
            worst=max(worst,abs(j.s(i).residual(r)));
            shear=max(shear,j.field(i).shear());
        }
        double approx=1/(12*c.mu(a.mean())),exact=j.field(1).depth().m();
        System.out.println(label+","+n+","+sub+","+ul+","+load+","+resistance+","+bath+","+a.mean()+","+a.lid()+","+exact+","+(approx/exact-1)+","+b.gap()+","+j.field(60).peak()+","+z.edgeAt()+","+z.stopAt()+","+z.gap()+","+(r.volume()-r.volumeAt(z.gap()))*1e9+","+z.outJ()+","+z.heatJ()+","+worst+","+shear);
        System.err.println(label+","+n+","+sub+","+wall+","+(j.frames().size()*(64+8*n)));
    }
    static void standard(String label,Curve c,int n,int sub){point(label,c,n,sub,39,.005,0,60);}
    public static void main(String[] args){
        System.out.println("profile,n,sub,ul,load_N,base_R,bath_C,mean50ms_C,top50ms_C,M50ms,rel_mean_mobility_error,h3s_m,peak3s_Pa,edge_s,stop_s,final_m,out_uL,out_J,input_J,max_residual_J,shear_max_sampled");
        System.err.println("profile,n,sub,solve_ns,payload_bytes");
        standard("olive",A,32,40); standard("alias",A,32,40);standard("alias",B,32,40);
        standard("mid",MIX,32,40);standard("canola",C,32,40);
        double mu=A.mu(38);
        standard("frozen",new Curve(mu,mu,mu),32,40);
        for(int n:new int[]{1,2,4,8,16,32,64,128,256})standard("depth",A,n,100);
        for(int s:new int[]{1,2,5,10,20,40,80,160})standard("time",A,64,s);
        for(double v:new double[]{24,30,39,48,60})point("dose",A,32,40,v,.005,0,60);
        for(double f:new double[]{.002,.004,.007,.009})point("force",A,32,40,39,f,0,60);
        for(double r:new double[]{.0001,.0005,.001})point("interface",A,32,40,39,.005,r,60);
        for(double t:new double[]{37,43,50,55,62})point("bath",A,32,40,39,.005,0,t);
        for(int k=0;k<3;k++)for(int n:new int[]{4,16,32,128})standard("repeat"+k,A,n,40);
    }
}
