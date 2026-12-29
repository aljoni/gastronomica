package org.gastronomica.research;

import java.util.Arrays;
import java.util.Locale;
import org.gastronomica.PanOil;

/** Independent test calculations for the gravity-only oil control. CSV on stdout. */
public final class OilChecks {
    private OilChecks(){}
    static final double[] A={.04629,.02718,.01807}, B={.04249,.02579,.01721}, C={.03527,.02232,.01487};
    static final double V=1.6e-6, R=.032;
    private static void require(boolean good,String why) {
        if(!good) throw new AssertionError(why);
    }
    private static void refuse(Runnable r){
        try {r.run();} catch(IllegalArgumentException expected){return;}
        throw new AssertionError("Invalid experiment accepted");
    }
    private static double[] bath(int n,double celsius,double slope) {
        double[] t=new double[n*n];
        for(int i=0;i<t.length;i++) t[i]=celsius+slope*(i%n+.5-n*.5)*.2/n;
        return t;
    }
    private static double maxBalance, maxLeak;
    private static void balance(PanOil f,double e0,double work,double tilt,double volume) {
        double e=Math.abs(e0+work-f.potential(tilt)-f.loss());
        double leak=Math.abs(f.volume()-volume);
        require(e<5e-17 && leak<3e-17 && f.loss()>=0,"Work or volume mismatch");
        maxBalance=Math.max(maxBalance,e); maxLeak=Math.max(maxLeak,leak);
    }
    private record Stats(double x,double rms,double peak,double area,double edge,double positive,double area100) {}
    private static Stats stats(int n,PanOil pan) {
        double[] d=pan.depth();
        double dx=.2/n, x=0, m=0, peak=0, mask=0, total=0, edge=0, positive=0, mask100=0;
        for(int i=0;i<d.length;i++){
            double u=(i%n+.5-n*.5)*dx, v=(i/n+.5-n*.5)*dx;
            require(d[i]>=0 && (pan.inside(i)||d[i]==0),"Escaped material");
            x+=d[i]*u; m+=d[i]*(u*u+v*v); peak=Math.max(peak,d[i]); total+=d[i];
            if(d[i]>0) positive+=dx*dx;
            if(d[i]>=1e-4) mask100+=dx*dx;
            if(d[i]>=1e-5) mask+=dx*dx;
            if(u*u+v*v>.08*.08) edge+=d[i]*dx*dx;
        }
        return new Stats(1000*x/total,1000*Math.sqrt(m/total),peak*1000,mask*1e4,edge*1e6,positive*1e4,mask100*1e4);
    }
    private static void row(String name,int n,double dt,double stop,double tilt,PanOil f,double error,double shape) {
        Stats s=stats(n,f);
        System.out.printf(Locale.ROOT,"%s,%d,%.8f,%.2f,%.2f,%d,%.8f,%.8f,%.8f,%.8f,%.8f,%.8f,%.9g,%.9g,%.8f,%.8f%n",
            name,n,dt,stop,tilt,f.steps(),s.x,s.rms,s.peak,s.area,s.edge,1e6*f.loss(),error,shape,s.positive,s.area100);
    }

    // Fixed-volume axisymmetric current, measured relative to a positive initial age.
    private static double similarity(int n) {
        double dx=.2/n,r0=.038,H=.00045,K=900*9.80665/(3*.02718);
        double seconds=10,dt=.005;
        double r1=r0*Math.pow(1+16*K*H*H*H*seconds/(3*r0*r0),.125);
        double h1=H*Math.pow(r0/r1,2);
        PanOil f=new PanOil(n,A,0);
        double[] start=new double[n*n],exact=new double[n*n];
        double total=0;
        for(int i=0;i<start.length;i++) {
            double x=(i%n+.5-n*.5)*dx, y=(i/n+.5-n*.5)*dx, a=x*x+y*y;
            start[i]=H*Math.cbrt(Math.max(0,1-a/(r0*r0)));
            exact[i]=h1*Math.cbrt(Math.max(0,1-a/(r1*r1)));
            total+=start[i]*dx*dx;
        }
        double target=.75*Math.PI*r0*r0*H;
        for(int i=0;i<start.length;i++) start[i]*=target/total;
        f.restore(start);
        double e=f.potential(0);
        double[] t=bath(n,50,0);
        for(int j=0;j<2000;j++) f.advance(t,dt,0);
        require(f.steps()==2000,"Timestep changed in spatial test");
        balance(f,e,0,0,target);
        double[] end=f.depth();
        double l1=0;
        for(int i=0;i<end.length;i++) l1+=Math.abs(end[i]-exact[i])*dx*dx;
        Stats s=stats(n,f);
        double err=Math.abs(s.rms/(1000*r1*Math.sqrt(3./7))-1);
        require(Math.abs(s.x)<1e-10,"Horizontal symmetry broken");
        row("Similarity",n,dt,seconds,0,f,err,l1/target);
        return err;
    }

    private static PanOil trial(String key,int n,int count,double half,double angle,boolean reverse,
                                double x,double edge,double[] mu,double temp,double gradient,PanOil ref) {
        PanOil f=new PanOil(n,mu,edge);
        f.seed(V,R,x,0);
        double initial=f.potential(0),work=f.potential(angle)-initial;
        double dt=half/count;
        double[] t=bath(n,temp,gradient);
        for(int k=0;k<count;k++) f.advance(t,dt,angle);
        balance(f,initial,work,angle,V);
        if(reverse && key.equals("Switch")) row(key,n,dt,half,angle,f,Double.NaN,Double.NaN);
        double after=reverse?-angle:angle;
        work+=f.potential(after)-f.potential(angle);
        for(int k=0;k<count;k++) f.advance(t,dt,after);
        balance(f,initial,work,after,V);
        if(ref!=null) require(f.steps()==2L*count,"Unexpected refinement in fixed-step run");
        if(!key.isEmpty()) {
            double error=Double.NaN,l1=Double.NaN;
            if(ref!=null) {
                error=Math.abs(stats(n,f).x-stats(n,ref).x);
                double[] u=f.depth(),v=ref.depth();
                l1=0;
                for(int i=0;i<u.length;i++) l1+=Math.abs(u[i]-v[i]);
                l1*=.04/(n*n*V);
            }
            row(key,n,dt,2*half,after,f,error,l1);
        }
        return f;
    }
    private static void guards() {
        int n=48;
        PanOil f=new PanOil(n,A,.0005);
        double[] h=f.depth(),t=bath(n,50,0);
        for(int i=0;i<h.length;i++) if(f.inside(i)) h[i]=.001-f.bed(i);
        f.restore(h);
        f.advance(t,1,0);
        require(Arrays.equals(f.depth(),h),"Hydrostatic rest drift");
        refuse(()->new PanOil(n,new double[]{-.01,.05,.05},0));
        refuse(()->f.advance(t,.1,Double.NaN));
        refuse(()->f.advance(t,-1,0));
        refuse(()->f.viscosity(34.999999));
        refuse(()->f.viscosity(65.000001));
        refuse(()->f.seed(V,R,.075,0));
        h[0]=1e-6;
        refuse(()->f.restore(h));
        h[0]=0;h[n*n/2]=-1e-6;
        refuse(()->f.restore(h));
        f.seed(V,R,0,0);
        double[] snapshot=f.depth();
        t[n*n/2+n/2]=66;
        refuse(()->f.advance(t,.1,1));
        require(Arrays.equals(snapshot,f.depth()) && f.steps()==0,"Failure changed state");
        t[n*n/2+n/2]=50;
        f.advance(t,.5,2.5);
        PanOil other=new PanOil(n,A,.0005);
        other.restore(f.depth(),f.loss(),f.steps());
        f.advance(t,.9,-2.5);
        other.advance(t,.9,-2.5);
        require(Arrays.equals(f.depth(),other.depth()) && f.loss()==other.loss() && f.steps()==other.steps(),"Restart mismatch");
        f.restore(new double[n*n]);f.advance(t,1,2);
        require(f.volume()==0 && f.loss()==0,"Dry start created material");
        require(f.viscosity(35)==A[0] && f.viscosity(50)==A[1] && Math.abs(f.viscosity(65)-A[2])<1e-16,
                "Viscosity knots moved");
    }

    public static void main(String[] args) {
        guards();
        System.out.println("case,n,dt_limit_s,t_s,last_deg,substeps,com_x_mm,rms_r_mm,peak_mm,area10_cm2,outer_mL,dissipation_uJ,err_rms_rel_or_x_mm,err_L1_rel,areaPositive_cm2,area100_cm2");
        double coarse=similarity(20);
        for(int n:new int[]{40,80,160}) similarity(n);
        double fine=similarity(320);
        require(fine<.01 && fine<coarse,"Unresolved radial RMS");
        PanOil ref=trial("FineTime",64,16000,10,2.5,true,.048,.0005,A,50,0,null);
        require(ref.steps()==32000,"Time reference was subdivided");
        for(int m:new int[]{1000,2000,4000,8000})
            trial("Time",64,m,10,2.5,true,.048,.0005,A,50,0,ref);

        for(int n:new int[]{32,64,128}) {
            PanOil fixed=trial("TiltGrid",n,5000,10,2.5,true,.048,.0005,A,50,0,null);
            require(fixed.steps()==10000,"Timestep changed in tilted spatial test");
            PanOil reverse=trial("Switch",n,600,30,2.5,true,0,0,A,50,0,null);
            PanOil straight=trial("Constant",n,600,30,2.5,false,0,0,A,50,0,null);
            PanOil reflected=trial("",n,600,30,-2.5,false,0,0,A,50,0,null);
            require(Math.abs(stats(n,straight).x+stats(n,reflected).x)<1e-8,"Reflection");
            require(stats(n,straight).x>stats(n,reverse).x,"Tilt had no effect");
            trial("Flat",n,400,20,2.5,false,.048,0,A,50,0,null);
            trial("Upturn",n,400,20,2.5,false,.048,.0005,A,50,0,null);
        }
        trial("Olive",80,600,30,2.5,false,0,0,A,50,0,null);
        trial("Canola",80,600,30,2.5,false,0,0,B,50,0,null);
        trial("Safflower",80,600,30,2.5,false,0,0,C,50,0,null);
        trial("Cool",80,600,30,2.5,false,0,0,A,35,0,null);
        trial("Hot",80,600,30,2.5,false,0,0,A,65,0,null);
        trial("Gradient",80,600,30,2.5,false,0,0,A,50,150,null);
        trial("Opposite",80,600,30,2.5,false,0,0,A,50,-150,null);
        for(double c:new double[]{.9,1.1}) {
            double[] p={c*A[0],c*A[1],c*A[2]};
            trial("Sensitivity"+c,80,600,30,2.5,false,0,0,p,50,0,null);
        }
        System.err.printf(Locale.ROOT,"PASS volume and work residual maxima %.4g m³ %.4g J%n",maxLeak,maxBalance);
    }
}
