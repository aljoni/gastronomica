import java.io.Writer;
import java.nio.file.Path;
import java.util.Arrays;
import org.gastronomica.*;
import org.gastronomica.research.Joint;
import org.gastronomica.oil.OilTransfer.Oil;

/** Frozen 3D oil cup, one split, then mutually exclusive placement trials. See Decant.md. */
public final class Decant {
    private static final double LENGTH=.48, WIDTH=.10, AREA=.12*WIDTH, RHO=900;
    private static final double CP=Component.FAT.cp(), G=9.80665;

    private static void require(boolean ok,String detail) {
        if (!ok) throw new AssertionError(detail);
    }

    private static double rms(GravityCurrent.State film) {
        double m=0,r=0;
        for (int i=0;i<film.cells();i++) {
            double x=LENGTH*((i+.5)/film.cells()-.5);
            double h=film.depthM(i);
            r+=x*x*h;
            m+=h;
        }
        return StrictMath.sqrt(r/m);
    }

    private static OilReceipt.Portion split(Writer out) throws Exception {
        var plan=Joint.plan("marbled");
        var fixture=plan.build(1,2);
        var run=fixture.begin();
        for (int t=0;t<Joint.END;t+=60) run.advance(plan.drive(t),30);
        var cup=run.account();
        require(cup.waterOutKg()==0 && Math.abs(cup.energyResidualJ())<1e-5
                && Math.abs(cup.oilResidualKg())<1e-11, "upstream balance");
        var ledger=OilReceipt.capture(run);
        var drawn=ledger.withdraw(.5);
        var reserve=ledger.remaining();
        var grid=fixture.grid();
        require(Math.abs(cup.oilOutKg()-drawn.massKg()-reserve.massKg())<1e-13 &&
                Math.abs(cup.oilJ()-drawn.mixedJ()-reserve.mixedJ())<1e-8,"split");
        for (int i=0;i<run.cells();i++) {
            var original=run.cell(i).delivered();
            var d=drawn.sources().get(i);
            var r=reserve.sources().get(i);
            require(d.source()==i && r.source()==i && original.origin().equals(d.origin())
                    && original.oilKg()==d.kg()+r.kg() && original.oilJ()==d.entryJ()+r.entryJ(),"source split");
            JointStudy.row(out,i,i%grid.nx(),i/grid.nx()%grid.ny(),i/(grid.nx()*grid.ny()),
                    d.origin(),original.oilKg()*1000,original.oilJ(),d.kg()/drawn.massKg(),
                    d.kg()*1000,d.mixedJ(),r.kg()*1000,r.mixedJ());
        }
        System.out.println("Oil kg "+cup.oilOutKg()+" cup J "+cup.oilJ()+" landed J "+
                (reserve.entryJ()+drawn.entryJ())+" cup C "+drawn.temperatureC());
        return drawn;
    }

    private static GravityCurrent.State trial(Writer log,Writer profile,OilReceipt.Portion draw,
                String id,int n,double mu,double h,double startC,double dt,int compareAt) throws Exception {
        double dx=LENGTH/n;
        double[] depth=new double[n],temp=new double[n];
        Arrays.fill(temp,startC);
        Arrays.fill(depth,3*n/8,5*n/8,draw.massKg()/(RHO*AREA));
        var trough=new GravityCurrent(new Oil(RHO,mu),dx,WIDTH,CP,100,h);
        var s=trough.initial(depth,temp);
        double conditioning=CP*draw.massKg()*(startC-draw.temperatureC());
        double initial=s.potentialJ();
        double analytical=draw.massKg()*G*depth[n/2]/2;
        require(Math.abs(initial-analytical)<1e-14,"placement work");
        GravityCurrent.State comparison=null;
        int stride=(int)Math.round(1/dt);
        require(stride*dt==1,"sample step");
        for (int t=0;t<=8;t++) {
            if (t>0) s=s.advance(dt,stride);
            if (t==compareAt) comparison=s;
            double massError=s.massKg()-draw.massKg();
            double heatError=s.energyJ()-s.heatJ()-conditioning-draw.mixedJ();
            double workError=s.potentialJ()+s.dissipationJ()-initial;
            require(Math.abs(massError)<1e-13 && Math.abs(heatError)<1e-7 &&
                    Math.abs(workError)<1e-12 && Math.abs(s.timeS()-t)<1e-9,"trough balances");
            double mean=s.energyJ()/(s.massKg()*CP);
            if (h==0) require(Math.abs(mean-startC)<1e-10,"isolated temperature");
            if (id.equals("reference")) {
                for (int i=0;i<n;i++) {
                    JointStudy.row(profile,t,i,1000*((i+.5)*dx-.5*LENGTH),s.depthM(i)*1000,
                        s.depthM(i)>0?s.temperatureC(i):"");
                }
            }
            JointStudy.row(log,id,n,dt,mu,h,t,startC,mean,1000*s.massKg(),1000*rms(s),
                    draw.mixedJ(),conditioning,s.heatJ(),s.energyJ(),initial,s.potentialJ(),s.dissipationJ(),
                    massError,heatError,workError);
        }
        return comparison;
    }

    private static void sameProfile(GravityCurrent.State a,GravityCurrent.State b) {
        for (int i=0;i<a.cells();i++) require(a.depthM(i)==b.depthM(i),"viscosity scaling");
    }

    public static void main(String[] args) throws Exception {
        Path out=Path.of(args[0]);
        try (var source=JointStudy.file(out,"decant-source",
                "i,x,y,z,origin,received_g,entry_J,mass_fraction,draw_g,draw_J,reserve_g,reserve_J");
             var log=JointStudy.file(out,"decant",
                "id,n,dt_s,mu_Pa_s,h_W_m2_K,t_s,start_C,mean_C,mass_g,rms_mm,draw_J,conditioning_J,plate_J,stored_J,placement_J,potential_J,dissipated_J,residual_kg,thermal_residual_J,work_residual_J");
             var field=JointStudy.file(out,"decant-profile","t_s,i,x_mm,depth_mm,T_C")) {
            var draw=split(source);
            double c=draw.temperatureC();
            var nominal=trial(log,field,draw,"reference",240,.02,10,c,.001,4);
            sameProfile(nominal,trial(log,field,draw,"low-mu",240,.01,10,c,.0005,2));
            sameProfile(nominal,trial(log,field,draw,"high-mu",240,.04,10,c,.002,8));
            sameProfile(nominal,trial(log,field,draw,"isolated",240,.02,0,c,.001,4));
            sameProfile(nominal,trial(log,field,draw,"better-contact",240,.02,50,c,.001,4));
            for(int n:new int[]{120,240,480})
                trial(log,field,draw,"grid-"+n,n,.02,10,c,.0005,8);
            // Goodrum et al. Table 1 pure tallow, apparent viscosity at 1/s.
            // Uniform thermostatted sensitivity controls, not a local flow law.
            trial(log,field,draw,"probe-54",240,.030800,0,54.4,.001,8);
            trial(log,field,draw,"probe-71",240,.020839,0,71.1,.001,8);
            trial(log,field,draw,"probe-85",240,.016223,0,85,.001,8);
        }
    }
}
