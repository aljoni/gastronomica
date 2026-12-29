import java.util.concurrent.CancellationException;
import org.gastronomica.TiltingFilm;
import org.gastronomica.TiltingFilm.Fluid;
import org.gastronomica.research.Strip;

/** Standalone public API checks. No test framework or -ea needed. */
public final class Verify {
    private static final double RHO=900., CP=2000., MU=.03, G=9.80665;
    private static final Fluid F = new Fluid(RHO,CP,0,5,60,MU,MU);
    private static void check(boolean ok,String what) {
        if(!ok) throw new AssertionError(what);
    }
    private static void near(double a,double b,double tol,String quantity) {
        check(Math.abs(a-b)<=tol,quantity+" "+a+" vs "+b);
    }
    private static void refused(Class<? extends RuntimeException> expected, Runnable action) {
        try { action.run(); }
        catch(RuntimeException x) { if(expected.isInstance(x)) return; throw x; }
        throw new AssertionError("Missing refusal "+expected.getName());
    }
    private static TiltingFilm pair(Fluid f, double depth,double plate) {
        return new TiltingFilm(f,.1,.02,new double[]{depth,depth},new double[]{15,45},plate,8,0);
    }
    private static void same(TiltingFilm a,TiltingFilm b) {
        check(a.budget().equals(b.budget()) && a.cells()==b.cells(),"ledger");
        for(int i=0;i<a.cells();i++) {
            near(a.temperature(i),b.temperature(i),0,"T");
            near(a.originA(i),b.originA(i),0,"left label");
            near(a.originB(i),b.originB(i),0,"right label");
            near(a.flux(i),b.flux(i),0,"flux");
        }
    }

    private static void thermal() {
        // Discrete antisymmetric thermal mode. Insulated ends and zero flow.
        var f=pair(new Fluid(RHO,CP,1,5,60,MU,MU),.001,30);
        double dt=.125, rate=2/(RHO*CP*.05*.05);
        f.advanceTo(125,dt,.8);
        check(f.budget().steps()==1000,"thermal steps");
        double delta=15*Math.pow(1-rate*dt,1000);
        near(f.temperature(0),30-delta,5e-12,"left heat");
        near(f.temperature(1),30+delta,5e-12,"right heat");
        near(f.budget().plateC(),30,0,"plate");
        near(f.flux(0),0,0,"no flow");
        near(f.budget().residualJ(),0,1e-10,"conduction budget");
    }

    private static void advection() {
        // Equal starting depths. A tilted strip conveys a predictable mass in one step.
        for(int sign:new int[]{-1,1}) {
            var f=pair(F,.001,30);
            f.tilt(sign*.4);
            double mass=.05*.02*.001*RHO, dt=.125;
            double moved=dt*.02*RHO*RHO*G*1e-9*Math.sin(Math.toRadians(.4))/(3*MU);
            int donor=sign>0?1:0, receiver=1-donor;
            double td=f.temperature(donor), tr=f.temperature(receiver);
            var initial=f.budget();
            f.advanceTo(dt,dt,.8);
            var end=f.budget();
            check(end.steps()==1,"advection steps");
            near(f.temperature(donor),td,0,"donor");
            near(f.temperature(receiver),(mass*tr+moved*td)/(mass+moved),1e-12,"mix");
            near(sign>0?f.originB(receiver):f.originA(receiver),moved,1e-18,"advected label");
            near(end.liquidJ(),initial.liquidJ(),1e-12,"liquid enthalpy");
            double release=initial.potentialJ()-end.potentialJ();
            check(release>0,"positive mechanical release");
            near(end.dissipatedJ(),release,1e-18,"potential loss");
            near(8*(end.plateC()-30),release,2e-14,"assumed support partition");
        }
    }

    private static void replay() {
        var p=new Strip.Plan(24,.4,45,32,48,25,.8,"primary");
        var full=Strip.record(p);
        var a=p.init();
        var b=p.init();
        for(int s=0;s<=Strip.END;s++) {
            a.advanceTo(s,1,.8);
            b.advanceTo(s,1,.8);
            if(s==0 || s==45) {
                double angle=s==0?.4:-.4;
                a.tilt(angle); b.tilt(angle);
            }
            // Identical event barriers, including extra reads and zero-duration advances.
            if(s%3==0) { a.advanceTo(s,1,.8); a.flux(2); a.temperature(3); a.budget(); }
            same(a,b);
            check(full.get(s).ledger().equals(b.budget()),"recording at "+s);
            if(s==37) {
                Thread.currentThread().interrupt();
                try { refused(CancellationException.class,()->a.advanceTo(38,1,.8)); }
                finally { check(Thread.interrupted(),"preserve interrupt"); }
                same(a,b);
            }
        }
    }

    private static void guards() {
        var bad=IllegalArgumentException.class;
        var f=Strip.material("primary");
        near(f.viscosity(30),.041671,1e-16,"cold viscosity");
        near(f.viscosity(50),.021416,1e-16,"warm viscosity");
        double mid=2/(1/303.15+1/323.15)-273.15;
        near(f.viscosity(mid),Math.sqrt(.041671*.021416),2e-16,"inverse temperature law");
        refused(bad,()->f.viscosity(Math.nextDown(30.)));
        refused(bad,()->f.viscosity(Math.nextUp(50.)));
        refused(bad,()->new Fluid(RHO,CP,0,30,30,MU,MU));
        refused(bad,()->new Fluid(RHO,CP,0,5,60,0,MU));
        refused(bad,()->new Fluid(RHO,CP,Double.NaN,5,60,MU,MU));
        refused(bad,()->pair(F,Double.POSITIVE_INFINITY,20));
        var x=pair(F,.001,60);
        var y=pair(F,.001,60);
        x.advanceTo(1,1,.8); y.advanceTo(1,1,.8);
        refused(bad,()->x.advanceTo(.5,.5,.8));
        refused(bad,()->x.advanceTo(2,.5,0));
        refused(bad,()->x.tilt(6));
        refused(IndexOutOfBoundsException.class,()->x.flux(x.cells()));
        refused(ArithmeticException.class,()->x.advanceTo(2,Double.MIN_NORMAL,.8));
        same(x,y);
        // A finite loss would raise the insulated support beyond its upper bound.
        x.tilt(.4); y.tilt(.4);
        refused(ArithmeticException.class,()->x.advanceTo(2,.125,.8));
        same(x,y);
        x.tilt(0); y.tilt(0);
        x.advanceTo(2,.125,.8); y.advanceTo(2,.125,.8);
        same(x,y);
        // Full wetting cannot be maintained after gravity removes material at the floor.
        var u=pair(F,1.0001e-9,30);
        var v=pair(F,1.0001e-9,30);
        u.tilt(5);v.tilt(5);
        refused(ArithmeticException.class,()->u.advanceTo(1e10,1e10,.8));
        same(u,v);
    }

    private static void refine() {
        // Equal physical time steps on all grids, checked from each ledger.
        double[][] previous=null;
        double oldMass=Double.POSITIVE_INFINITY, oldTag=oldMass;
        for(int n:new int[]{12,24,48,96}) {
            var f=new Strip.Plan(n,.4,45,32,48,25,.8,"primary").init();
            double[][] next=new double[Strip.END+1][2];
            double dm=0,da=0;
            for(int s=0;s<=Strip.END;s++) {
                f.advanceTo(s,1./1024,.8);
                if(s==0||s==45) f.tilt(s==0?.4:-.4);
                check(f.budget().steps()==s*1024L,"not at fixed dt");
                near(f.budget().residualJ(),0,1e-8,"budget");
                near(f.budget().leftOriginKg(),.00164952,1e-13,"left origin");
                near(f.budget().rightOriginKg(),.00164952,1e-13,"right origin");
                for(int i=0;i<n/2;i++) {
                    next[s][0]+=1e6*(f.originA(i)+f.originB(i));
                    next[s][1]+=1e6*f.originA(i);
                }
                if(previous!=null) {
                    dm=Math.max(dm,Math.abs(next[s][0]-previous[s][0]));
                    da=Math.max(da,Math.abs(next[s][1]-previous[s][1]));
                }
            }
            if(previous!=null) {
                System.out.println("n="+n/2+" to "+n+" maximum left mass and left A differences (mg) "+dm+" "+da);
                check(dm>0 && dm<oldMass && da>0 && da<oldTag,"spatial trend");
                oldMass=dm;oldTag=da;
            }
            previous=next;
        }
    }

    public static void main(String[] args) {
        thermal();advection();replay();guards();refine();
        System.out.println("PASS conduction, advection, fixed barriers, cancellation, domain, step atomicity, fixed-dt refinement");
    }
}
