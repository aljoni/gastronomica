package org.gastronomica;

import java.util.Arrays;
import java.util.Locale;
import static java.lang.StrictMath.*;

/** Independent radial weak solution and positive explicit meridional reference. */
public final class HeatChecks {
    private HeatChecks() { }
    static final double K=167, C=2700*896, H=.004, R=.100, AREA=PI*R*R;
    static final double[] ROOTS={3.8317059702075123,7.015586669815619};
    static double largest;
    static void require(boolean ok,String s) { if(!ok) throw new AssertionError(s); }
    static void reject(Runnable f) {
        try { f.run(); } catch(IllegalArgumentException expected) { return; }
        throw new AssertionError("Simulation accepted a rejected condition");
    }
    static void row(String key,int n,double dt,String observable,double value,double target) {
        require(Double.isFinite(value),key+" nonfinite "+observable);
        System.out.printf(Locale.ROOT,"%s,%d,%.12g,%s,%.12g,%.12g,%.12g%n",
                          key,n,dt,observable,value,target,value-target);
    }
    static void budget(PanHeat p) {
        largest=max(largest,abs(p.residualJ()));
        require(largest<1e-8,"pan energy residual "+largest);
    }
    static void same(PanHeat a,PanHeat b) {
        require(Arrays.equals(a.base(),b.base()) && a.wall()==b.wall() && a.inputJ()==b.inputJ()
            && Arrays.equals(a.corrections(),b.corrections()) && a.lossJ()==b.lossJ() && a.transferJ()==b.transferJ() && a.storedJ()==b.storedJ(),
            "state failed exact comparison");
    }
    static void limits() {
        reject(()->new PanHeat(0,20));
        reject(()->new PanHeat(20,Double.NaN));
        PanHeat p=new PanHeat(11,30);
        PanHeat before=p.copy();
        p.step(17.5,0,false,30,0,0);
        same(p,before);
        reject(()->p.at(.121));
        reject(()->p.average(.10001));
        reject(()->p.step(0,0,false,20,0,0));
        reject(()->p.step(.1,0,false,20,0,1));
        reject(()->p.step(.1,-1,false,20,.001,1));
        reject(()->p.step(.1,Double.NaN,true,20,.001,1));
        reject(()->p.step(.1,0,false,20,.001,1e6));
        same(p,before);
        for(int j=0;j<300;j++) {
            p.step(.05,70,false,22,.0016,5);
            budget(p);
        }
        require(p.transferJ()==75 && p.average(.0016)==p.base()[0],"subcell patch");
        double[] t=p.base();
        PanHeat resumed=PanHeat.restore(30,t,p.wall(),p.inputJ(),p.lossJ(),p.transferJ(),p.corrections());
        double W=p.inputJ();
        reject(()->PanHeat.restore(30,t,p.wall(),W+1,p.lossJ(),p.transferJ()));
        reject(()->PanHeat.restore(30,t,p.wall(),W,p.lossJ(),p.transferJ(),new double[]{1,0,0}));
        t[0]=Double.NaN;
        reject(()->PanHeat.restore(30,t,p.wall(),W,p.lossJ(),p.transferJ()));
        same(p,resumed);
        before=p.copy();
        for (int j=0;j<750;j++) {
            p.step(.05,0,true,22,.016,-2);
            resumed.step(.05,0,true,22,.016,-2);
            budget(p);
            same(p,resumed);
        }
        require(abs(p.transferJ())<2e-12 && before.transferJ()==75 &&
                before.wall()==before.at(.105) && p.base()[10]==p.at(.1),"reverse, wall or alias");
    }

    // Area integral 2 int_0^r u J0(lambda u) du by the J1 power series, u = r_physical/R.
    static double primitive(double lambda,double r) {
        double z=-lambda*lambda*r*r/4,term=r*r,sum=term;
        for(int i=1;i<=40;i++) { term*=z/(i*(i+1)); sum+=term; }
        return sum;
    }
    static double moments(boolean annular,boolean spatial,int n,double dt,double lambda,String key) {
        int count=(int)round(5/dt);
        require(dt*count==5,"split");
        PanHeat p=new PanHeat(n,20,false,0,K,H);
        for(int s=0;s<count;s++) { p.step(dt,70,annular,20,0,0); budget(p); }
        require(abs((p.average(R)-20)-350/(AREA*H*C))<2e-11,"constant radial mode");
        double[] observed=p.base();
        double moment=0;
        for(int i=0;i<n;i++) {
            require(observed[i]>=20,"negative excursion");
            double rn=(double)(i+1)/n, rp=(double)i/n;
            moment+=(observed[i]-20)*(primitive(lambda,rn)-primitive(lambda,rp));
        }
        double a=annular?.5:0,b=annular?.8:.5;
        double shape=(primitive(lambda,b)-primitive(lambda,a))/(b*b-a*a);
        double scale=K/C*pow(lambda/R,2);
        double elapsed=spatial?count*log1p(scale*dt):5*scale;
        double exact=70/(AREA*H*C)*shape*(-expm1(-elapsed))/scale;
        row(key,n,dt,lambda==ROOTS[0]?"moment1_K":"moment2_K",moment,exact);
        return abs(moment-exact);
    }

    static void refinement() {
        for (double lambda:ROOTS) {
            require(abs(primitive(lambda,1))<1e-13,"radial mode root");
            for(boolean ring:new boolean[]{false,true}) {
                String id=ring?"ring":"disk";
                double last=0;
                for(int n:new int[]{10,20,40,80,160}) {
                    double e=moments(ring,true,n,.0625,lambda,id+"Space");
                    if(n>=80) require(last>3.5*e,"radial convergence "+last+" "+e);
                    last=e;
                }
                require(last<.001,"radial error");
                for(int j=0;j<6;j++) {
                    double dt=.5/(1<<j);
                    double e=moments(ring,false,640,dt,lambda,id+"Time");
                    if(j>=4) require(last>1.8*e,"time convergence "+last+" "+e);
                    last=e;
                }
            }
        }
    }

    // Independent explicit Euler balances on raw energies. Reference integrates from the heat
    // source outward. Separate annular cells along the frustum are an alternate closure.
    static double[] explicit(int n,int m,double dt,int count,boolean annular) {
        int size=n+m;
        double[] cap=new double[size],links=new double[size],heat=new double[size];
        double[] t=new double[size],energy=new double[size],loss=new double[size];
        double dr=R/n,ds=hypot(.02,.043)/m;
        Arrays.fill(t,38);
        double total=0;
        for(int i=0;i<size;i++) {
            boolean base=i<n;
            double radius=base?(i+.5)*dr:.1+.020*(i-n+.5)/m;
            double area=2*PI*radius*(base?dr:ds);
            cap[i]=area*(base?.004:.003)*C;
            loss[i]=20*area;
            if(base && (annular?radius>.05 && radius<.08:radius<.05)) {
                heat[i]=area;
                total+=area;
            }
            double face=base?(i+1)*dr:.1+.020*(i-n+1)/m;
            double resist=(base?dr/.004:ds/.003)/2+(i<n-1?dr/.004:ds/.003)/2;
            if(i<size-1) links[i]=2*PI*face*K/resist;
        }
        for(int i=0;i<size;i++) {
            require((loss[i]+links[i]+(i==0?0:links[i-1]))*dt<cap[i],"explicit steps too long");
            heat[i]*=70/total;
        }
        for(int step=0;step<count;step++) {
            for(int i=0;i<size;i++) energy[i]=(heat[i]-loss[i]*(t[i]-22))*dt;
            for(int i=0;i<size-1;i++) {
                double q=dt*links[i]*(t[i]-t[i+1]);
                energy[i]-=q;
                energy[i+1]+=q;
            }
            for(int i=0;i<size;i++) t[i]+=energy[i]/cap[i];
        }
        return t;
    }

    static PanHeat run(int n,double dt,int count,boolean ring,boolean wall,double h,double k,double height) {
        PanHeat p=new PanHeat(n,38,wall,h,k,height);
        for(int s=0;s<count;s++) { p.step(dt,70,ring,22,0,0); budget(p); }
        return p;
    }

    static void transientWall() {
        for(boolean ring:new boolean[]{false,true}) {
            String name=ring?"Ring":"Disk";
            double old=0;
            for(int j=0;j<5;j++) {
                int n=20,count=9000<<j;
                double dt=90.0/count;
                double[] x=explicit(n,1,dt,count,ring);
                PanHeat p=run(n,dt,count,ring,true,10,K,H);
                double[] y=p.base();
                double err=abs(x[n]-p.wall());
                for(int i=0;i<n;i++) err=max(err,abs(x[i]-y[i]));
                row("independent"+name,n,dt,"max_difference_K",err,0);
                if(j>0) require(old>1.95*err,"independent time convergence");
                old=err;
            }
            require(old<.002,"independent max difference");
            for(int factor:new int[]{1,2}) {
                int n=factor*40;
                double dt=.002/(factor*factor);
                int steps=(int)round(90/dt);
                double[] many=explicit(n,factor*20,dt,steps,ring);
                double[] one=explicit(n,1,dt,steps,ring);
                row("resolvedWall"+name,n,dt,"center_C",many[0],one[0]);
                row("resolvedWall"+name,n,dt,"edge_C",many[n-1],one[n-1]);
                row("resolvedWall"+name,n,dt,"tip_C",many[many.length-1],one[n]);
            }
        }
    }
    // Uniform, laterally insulated slab. Flux at z=0, zero flux at z=H. The
    // depth integral is the disk control when heating is supplied through the patch.
    static double skin(double z,double time,double flux) {
        double fo=K/C*time/(H*H);
        double series=1.0/3-z+.5*z*z;
        for(int n=1;n<=80;n++) {
            double w=n*PI;
            series-=2*exp(-w*w*fo)*cos(w*z)/(w*w);
        }
        return flux*H/K*series;
    }
    static void thickness() {
        PanHeat p = new PanHeat(37,38,false,0,K,H);
        int ticks=0;
        for(int count:new int[]{1,10,100,1000}) {
            for(;ticks<count;ticks++) { p.step(.001,0,false,22,R,-280); budget(p); }
            double time=ticks*.001, mean=38+280*time/(AREA*H*C);
            require(abs(p.average(R)-mean)<2e-11,"uniform mode");
            double underside=skin(0,time,280/AREA);
            double top=skin(1,time,280/AREA);
            row("depthBenchmark",37,.001,"t"+count+"ms_hot_face_C",mean+underside,p.average(R));
            row("depthBenchmark",37,.001,"t"+count+"ms_cold_face_C",mean+top,p.average(R));
        }
    }

    static void afterglow(int n,double dt,double h,double k,double thickness) {
        PanHeat p=run(n,dt,(int)round(90/dt),true,true,h,k,thickness);
        double atOff=p.at(0),peak=atOff;
        int arg=0;
        for(int step=1;step<=round(30/dt);step++) {
            p.step(dt,0,true,22,0,0);
            budget(p);
            if(p.at(0)>peak) { peak=p.at(0); arg=step; }
        }
        String name="offH"+(int)h+"K"+(int)k+"D"+(int)round(thickness*1000);
        row(name,n,dt,"centre_peak_C",peak,atOff);
        row(name,n,dt,"time_after_off_s",arg*dt,0);
    }

    static void comparisons() {
        for(boolean ring:new boolean[]{false,true}) {
            String name=ring?"ring":"disk";
            PanHeat p=run(100,.1,900,ring,true,10,K,H);
            String[] labels={"noWall","loss0","loss20","thin","thick","k154","k180"};
            double[] h={10,0,20,10,10,10,10}, thickness={H,H,H,.003,.005,H,H};
            double[] k={K,K,K,K,K,154,180};
            for(int i=0;i<labels.length;i++) {
                PanHeat q=run(100,.1,900,ring,i!=0,h[i],k[i],thickness[i]);
                row(name+labels[i],100,.1,"centre_C",q.at(0),p.at(0));
                row(name+labels[i],100,.1,"edge_C",q.at(.1),p.at(.1));
            }
            double prior=p.at(0),max=p.at(0);
            int when=0;
            for(int step=1;step<=300;step++) {
                p.step(.1,0,ring,22,0,0);
                if(p.at(0)>max) { max=p.at(0); when=step; }
                budget(p);
            }
            row(name+"Off",100,.1,"centre_peak_C",max,prior);
            row(name+"Off",100,.1,"time_after_off_s",when*.1,0);
        }
    }
    public static void main(String[] args) {
        System.out.println("case,rings,dt_s,quantity,test,control,signed_difference");
        limits();
        refinement();
        transientWall();
        thickness();
        comparisons();
        for(int n:new int[]{40,80,160,320}) afterglow(n,.025,10,K,H);
        for(double dt:new double[]{.2,.1,.05,.0125}) afterglow(160,dt,10,K,H);
        for(double h:new double[]{0,20})
            for(double k:new double[]{154,180})
                for(double d:new double[]{.003,.005}) afterglow(100,.05,h,k,d);
        row("flash",0,0,"diffusivity_cm2_s",1e4*K/C,.7539);
        // A failed ledger. Same power and duration as "independentDisk" at its finest step.
        double naive=0;
        PanHeat precision=new PanHeat(20,38);
        for(int j=0;j<144000;j++) {
            naive+=.000625*70;
            precision.step(.000625,70,false,22,0,0);
            if(j==66116) {
                PanHeat q=PanHeat.restore(38,precision.base(),precision.wall(),precision.inputJ(),
                                          precision.lossJ(),precision.transferJ(),precision.corrections());
                same(precision,q);
                precision=q;
            }
            budget(precision);
        }
        row("rejected",20,.000625,"naive_input_J",naive-6300,0);
        row("ledger",20,.000625,"compensated_input_J",precision.inputJ()-6300,0);
        row("ledger",0,0,"abs_max_residual_J",largest,0);
        System.err.println("PASS radial modes, clock, explicit wall, controls, integrity and energy");
    }
}
