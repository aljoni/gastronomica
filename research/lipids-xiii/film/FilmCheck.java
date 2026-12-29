package org.gastronomica.research;

import org.gastronomica.GravityFilm;
import java.nio.file.*;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import static java.lang.Math.*;

/** Independent references and verification. SI, Celsius, open synthetic parameters. */
public final class FilmCheck {
    static final double RHO=900,CP=1000,OFF=35000,G=9.81,MU=1,D=.002;
    static void need(boolean ok){if(!ok)throw new AssertionError();}
    static void near(double a,double b,double tol){if(!(abs(a-b)<=tol))throw new AssertionError(a+" vs "+b);}
    static void rejects(Runnable operation){
        try {operation.run();throw new AssertionError("Accepted unsupported state");}
        catch(IllegalArgumentException|IllegalStateException|ArithmeticException expected){}
    }
    static GravityFilm film(int nx,int nz,double d,double u){
        return new GravityFilm(nx,nz,d,RHO,CP,OFF,MU,u);
    }
    static void audit(GravityFilm f,double a,double b,double e) {
        near(f.origin0(),a,1e-12); near(f.origin1(),b,1e-12); near(f.mass(),a+b,1e-12);
        near(f.enthalpy()-f.heat(),e,1e-8); near(f.gravity()+f.dissipation(),f.lift(),1e-15);
        need(f.lossRateIntegral()+1e-15>=f.dissipation() && f.dissipation()>=0);
        for(int i=0;i<f.nx()*f.nz();i++){
            need(f.origin0(i)>=0 && f.origin1(i)>=0);
            if(f.mass(i)>0) need(!f.blocked(i) && Double.isFinite(f.temperature(i)));
            else need(f.enthalpy(i)==0 && Double.isNaN(f.temperature(i)));
        }
    }
    static void limits(){
        GravityFilm f=film(5,3,D,100);
        f.block(2); f.block(7); f.block(12);
        rejects(()->f.add(2,1e-6,0,.02));
        rejects(()->f.add(1,-1e-6,1e-6,0));
        rejects(()->f.add(1,1e-6,0,-1));
        rejects(()->f.add(1,0,0,.01));
        rejects(()->f.add(1,0,1e-6,Double.NaN));
        rejects(()->film(0,1,D,100));
        rejects(()->film(20,Integer.MAX_VALUE,D,100));
        rejects(()->film(1,1,D,-1));
        rejects(()->f.step(0,20)); rejects(()->f.step(1,-300));
        f.step(1,40);
        audit(f,0,0,0);
        f.add(5,1e-5,0,.6);
        double initial=f.gravity();
        rejects(()->f.block(0));
        f.step(4,40);
        near(f.height(0),f.height(10),1e-17);
        need(f.mass(6)>0 && f.mass(8)==0 && initial>f.gravity());
        audit(f,1e-5,0,.6);
        byte[] saved=f.checkpoint();
        Thread.currentThread().interrupt();
        try {f.step(5,20);throw new AssertionError();}
        catch(CancellationException expected){need(Thread.interrupted());}
        need(Arrays.equals(saved,f.checkpoint()));
        saved[55]^=1; rejects(()->GravityFilm.restore(saved));
        rejects(()->GravityFilm.restore(Arrays.copyOf(saved,17)));
        GravityFilm t=film(3,3,D,100);
        double m=RHO*D*D*.001;
        for(int i=0;i<9;i++) t.add(i,m,0,m*(OFF+CP*15));
        t.step(2.5,55);
        double hot=55-40*exp(-2.5*100*D*D/(m*CP));
        t.step(1.25,15);
        double cool=15+(hot-15)*exp(-1.25*100*D*D/(m*CP));
        for(int i=0;i<9;i++){
            near(t.temperature(i),cool,1e-11);
            need(t.mass(i)==m && t.dissipation()==0);
        }
        audit(t,9*m,0,9*m*(OFF+CP*15));
        GravityFilm tiny=film(2,1,D,0);
        tiny.add(0,1e-200,0,5e-196); tiny.step(1,30);
        need(tiny.underflows()==1 && tiny.mass(0)==1e-200 && tiny.mass(1)==0);
        GravityFilm massive=film(2,1,D,0);
        massive.add(0,1e70,0,5e74);
        byte[] saved2=massive.checkpoint();
        rejects(()->massive.step(1,40));
        need(Arrays.equals(saved2,massive.checkpoint()));
        System.out.println("PASS dry, heat, cooling, symmetry, sealed wall, underflow, refusal, rollback, damage detection");
    }

    static void two(){
        double h1=.001,h2=.0005,H=h1+h2,m1=RHO*D*D*h1,m2=RHO*D*D*h2;
        double u=(h1-h2)/H,lambda=RHO*G*pow(H,3)/(12*MU*D*D),v=exp(-lambda);
        double exact=u*v/sqrt(1+u*u*(1-v*v));
        double previous=Double.POSITIVE_INFINITY;
        System.out.println("steps,contrast_abs_error,relative_gravity_rate_excess,heat_residual_J");
        for(int n=8;n<=256;n*=2){
            GravityFilm f=film(2,1,D,0);
            f.add(0,m1,0,m1*55000); f.add(1,0,m2,m2*75000);
            for(int i=0;i<n;i++){
                f.step(1.0/n,20);
                if(i==0) near(f.origin0(1),RHO*RHO*G*(pow(h1,4)-pow(h2,4))/(12*MU*n),1e-20);
            }
            need(f.steps()==n && f.origin1(0)==0);
            audit(f,m1,m2,m1*55000+m2*75000);
            near(f.temperature(0),20,1e-10);
            double error=abs((f.height(0)-f.height(1))/H-exact);
            System.out.printf("%d,%.9g,%.9g,%.9g%n",n,error,f.lossRateIntegral()/f.dissipation()-1,
                f.enthalpy()-(m1*55000+m2*75000));
            need(error<previous*.55);
            previous=error;
        }
    }
    static final double H=.0005,R=.016,T0=9*MU*R*R/(16*RHO*G*H*H*H);
    // Cell-average reference by independent midpoint integration of the compact analytical profile.
    static double[] profile(int n,int i,double t,double d,int samples){
        double u=0,v=0,radius=R*pow(t,.125);
        for(int j=0;j<samples;j++)for(int k=0;k<samples;k++){
            double x=(i%n-n/2+(k+.5)/samples)*d/radius;
            double z=(i/n-n/2+(j+.5)/samples)*d/radius;
            double r2=x*x+z*z;
            if(r2<1){if(r2<.25)u+=cbrt(1-r2);else v+=cbrt(1-r2);}
        }
        double scale=RHO*d*d*H*pow(t,-.25)/(samples*samples);
        return new double[]{u*scale,v*scale};
    }
    static double[] spread(int n,int samples){
        double d=.048/n;
        GravityFilm f=film(n,n,d,0);
        for(int i=0;i<n*n;i++){
            double[] v=profile(n,i,1,d,samples);
            f.add(i,v[0],v[1],v[0]*55000+v[1]*75000);
        }
        double a=f.origin0(),b=f.origin1(),m=a+b;
        f.step(3*T0,20);
        audit(f,a,b,a*55000+b*75000);
        double radius=R*pow(4,.125),peak=H*pow(4,-.25),r2=0,err=0,ea=0,eb=0,leak=0,area=0,mixed=0,ee=0;
        for(int i=0;i<n*n;i++){
            double x=(i%n-n/2+.5)*d,z=(i/n-n/2+.5)*d;
            double[] v=profile(n,i,4,d,samples);
            err+=abs(f.mass(i)-(v[0]+v[1]));
            ea+=abs(f.origin0(i)-v[0]);
            eb+=abs(f.origin1(i)-v[1]);
            ee+=abs(f.enthalpy(i)-(v[0]*55000+v[1]*75000));
            if(f.mass(i)>0){
                r2+=(x*x+z*z+d*d/6)*f.mass(i)/m;
                area+=d*d;
                double nearX=abs(x)-d/2,nearZ=abs(z)-d/2;
                if(hypot(nearX,nearZ)>=radius)leak+=f.mass(i)/m;
                mixed+=min(f.origin0(i),f.origin1(i))/m;
                near(f.temperature(i),20+20*f.origin1(i)/f.mass(i),1e-9);
            }
        }
        double eGravity=abs(f.gravity()/(.3*PI*RHO*G*radius*radius*peak*peak)-1);
        double eR=abs(sqrt(r2*7/3)/radius-1);
        double areaRatio=area/(PI*radius*radius);
        double e0=abs(m/(.75*PI*R*R*RHO*H)-1);
        System.out.printf("%d,%d,%d,%.7g,%.7g,%.7g,%.7g,%.7g,%.7g,%.7g,%.7g,%.7g,%.7g%n",
            n,samples,f.steps(),e0,err/m,ea/a,eb/b,ee/(a*55000+b*75000),eR,eGravity,leak,areaRatio,mixed);
        return new double[]{err/m,ea/a,eb/b,eR,eGravity};
    }
    static void space(boolean extensive){
        double[] prev=null;
        System.out.println("n,samples,steps,input_V_rel,depth_L1,tag0_L1,tag1_L1,enthalpy_L1,moment_radius_rel,PE_rel,outside_fraction,positive_area_ratio,minority_fraction");
        for(int n=24;n<=(extensive?192:96);n*=2){
            double[] e=spread(n,24);
            if(prev!=null)for(int i=0;i<e.length;i++)need(e[i]<prev[i]);
            prev=e;
        }
        spread(48,48);
    }
    static void feed(GravityFilm f,int from,int until,int calls,double cool){
        for(int k=from;k<until;k++){
            if(k<calls/2){
                double dm=.0003/(calls/2);
                f.add(240,dm*.25,dm*.75,dm*65000);
            }
            f.step(400.0/calls,k<calls/2?55:cool);
        }
    }
    static void datum(){
        GravityFilm f=film(30,16,D,100), k=new GravityFilm(30,16,D,RHO,CP,60000,MU,100);
        for(int step=0;step<400;step++){
            if(step<200){
                double dm=.0003/200;
                f.add(240,dm*.25,dm*.75,dm*65000);
                k.add(240,dm*.25,dm*.75,dm*90000);
            }
            for(GravityFilm g:new GravityFilm[]{f,k}) g.step(1,step<200?55:15);
            near(f.heat(),k.heat(),1e-10);
            for(int i=0;i<480;i++){
                need(f.mass(i)==k.mass(i));
                if(f.mass(i)>0) near(f.temperature(i),k.temperature(i),1e-9);
            }
        }
        audit(k,.000075,.000225,.0003*90000);
        System.out.println("PASS 35000 vs 60000 J/kg enthalpy reference shift");
    }
    static void bench(int calls){
        long start=System.nanoTime();
        GravityFilm f=film(30,16,D,100); feed(f,0,calls,calls,15);
        double elapsed=(System.nanoTime()-start)*1e-9;
        audit(f,.000075,.000225,.0003*65000);
        System.out.printf("%d,%d,%.6g,%d,%d,%.7g,%.7g,%.7g,%.7g%n",
                calls,f.steps(),elapsed,f.checkpoint().length,f.underflows(),
                f.mass()-.0003,f.enthalpy()-f.heat()-.0003*65000,
                f.gravity()+f.dissipation()-f.lift(),f.gravity());
    }
    public static void main(String[] args) throws Exception{
        Locale.setDefault(Locale.ROOT);
        if(args.length==2){
            Path state=Path.of(args[1]);
            GravityFilm f=film(30,16,D,100);
            if(args[0].equals("stop")){
                feed(f,0,143,400,15);
                Files.write(state,f.checkpoint(),StandardOpenOption.CREATE_NEW);
            }else if(args[0].equals("resume")){
                GravityFilm g=GravityFilm.restore(Files.readAllBytes(state));
                GravityFilm b=GravityFilm.restore(g.checkpoint());
                feed(g,143,400,400,15);
                feed(b,143,400,400,30);
                feed(f,0,400,400,15);
                need(Arrays.equals(f.checkpoint(),g.checkpoint()));
                need(abs(g.heat()-b.heat())>1 && b.mass()==g.mass() && b.gravity()==g.gravity());
                audit(b,.000075,.000225,.0003*65000);
                System.out.println("PASS independent resumed and edited thermal branches");
            }else throw new IllegalArgumentException();
        } else {
            boolean full=args.length==1 && args[0].equals("extended");
            limits(); datum(); two(); space(full);
            System.out.println("calls,steps,wall_s,bytes,tiny_transfers,mass_residual_kg,thermal_residual_J,mechanical_residual_J,gravity_J");
            for(int n:new int[]{400,4000,40000}) bench(n);
            if(full) bench(200000);
        }
    }
}
