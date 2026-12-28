import java.io.Writer;
import java.nio.file.Path;
import java.util.Arrays;
import org.gastronomica.ConfinedDrainage;
import org.gastronomica.HeatingLayer;
import org.gastronomica.oil.OilTransfer.Oil;

/** Separate isothermal compression and sealed heating experiments. See Butter.md. */
public final class ButterStudy {
    static final double M=.020, L=.010, A=M/(920*L), K=1e-13;
    static final Oil OIL=new Oil(900,.020);

    private static void drain(Writer log,Writer profiles,String id,double dt,int n,
                              double modulus,double close,double far,double valve) throws Exception {
        double[] k=new double[n];
        Arrays.fill(k,0,n/2,close);
        Arrays.fill(k,n/2,n,far);
        var fixture=new ConfinedDrainage.Fixture(A,L,.15,modulus,1000,valve,.02,OIL,2010,20,10,dt);
        var rig=new ConfinedDrainage(fixture,k);
        var state=rig.initial();
        int step=java.math.BigDecimal.valueOf(15).divide(java.math.BigDecimal.valueOf(dt)).intValueExact();
        double fixed=M-rig.initialLiquidKg();
        for (int t=0;t<=300;t+=15) {
            if (t>0) state=state.advance(step);
            if (state.timeS()!=t || Math.abs(state.liquidResidualKg())>1e-14 ||
                    Math.abs(state.sensibleResidualJ())>1e-10 || Math.abs(state.workResidualJ())>1e-15)
                throw new AssertionError(id+" failed balance t="+t);
            ReleaseStudy.row(log,id,n,dt,t,1000,valve,modulus,close,far,
                    1e3*state.lengthM(),state.meanStrain(),1e3*state.mobileKg(),1e3*state.collectedKg(),
                    1e3*(fixed+state.mobileKg()),state.loadWorkJ(),state.storedJ(),state.viscousJ(),
                    state.valveJ(),state.carriedJ(),state.liquidResidualKg(),state.workResidualJ(),
                    state.sensibleResidualJ());
            if (n==32 && dt==.01) {
                double x=0;
                for (int i=0;i<n;i++) {
                    double width=1e3*L/n*(1-state.strain(i));
                    ReleaseStudy.row(profiles,id,t,i,1e3*(i+.5)*L/n,x+.5*width,
                            state.porePressurePa(i),state.strain(i),1e3*state.mobileKg(i));
                    x+=width;
                }
            }
        }
        var direct=rig.initial().advance(step*20);
        if (direct.collectedKg()!=state.collectedKg() || direct.viscousJ()!=state.viscousJ())
            throw new AssertionError("advance mismatch");
    }

    private static HeatingLayer.State patch(int n,double h) {
        var cfg=new HeatingLayer.Setup(M/2,L,.23,n,.01,30,
                new HeatingLayer.Boundary(90,h),ReleaseStudy.INSULATED);
        return new HeatingLayer(ReleaseStudy.path("tail40"),cfg).initial();
    }

    private static void heat(Writer w,int n,double a,double b) throws Exception {
        var u=patch(n,a);
        var v=patch(n,b);
        for (int t=0;t<=300;t+=5) {
            if (t>0) {
                u=u.advance(500);
                v=v.advance(500);
            }
            var x=u.totals();
            var y=v.totals();
            if (Math.max(Math.abs(x.residualJ()),Math.abs(y.residualJ()))>1e-8)
                throw new AssertionError("heat balance");
            ReleaseStudy.row(w,n,a,b,t,x.meanC(),y.meanC(),.5*(x.meanC()+y.meanC()),
                    (x.solidFatKg()+y.solidFatKg())*1e3,(x.liquidFatKg()+y.liquidFatKg())*1e3,
                    x.plateJ()+y.plateJ(),x.sensibleJ()+y.sensibleJ(),x.transitionJ()+y.transitionJ(),
                    x.residualJ(),y.residualJ());
        }
    }

    public static void main(String[] args) throws Exception {
        Path dir=Path.of(args[0]);
        try (var w=ReleaseStudy.writer(dir,"butter-drain",
                "id,n,dt_s,t_s,load_Pa,valve_Pa,modulus_Pa,kNear_m2,kFar_m2,thickness_mm,mean_strain,mobile_g,collected_g,retained_g,work_J,stored_J,viscous_J,valve_J,carried_J,mass_residual_kg,work_residual_J,heat_residual_J");
             var p=ReleaseStudy.writer(dir,"butter-profile","id,t_s,i,x0_mm,x_mm,p_Pa,strain,mobile_g")) {
            drain(w,p,"standard",.01,32,1e5,K,K,0);
            drain(w,p,"tight-face",.01,32,1e5,K/4,K,0);
            drain(w,p,"tight-back",.01,32,1e5,K,K/4,0);
            drain(w,p,"closed",.01,32,1e5,K,K,1000);
            drain(w,p,"stiff",.01,32,2e5,K,K,0);
            drain(w,p,"soft",.01,32,5e4,K,K,0);
            drain(w,p,"slow",.01,32,1e5,K/2,K/2,0);
            drain(w,p,"fast",.01,32,1e5,2*K,2*K,0);
            drain(w,p,"valved",.01,32,1e5,K,K,500);
            drain(w,p,"degenerate",.01,32,5e4,2*K,2*K,500);
            for (int n:new int[]{8,16,32,64,128})
                drain(w,p,"grid-"+n,.0025,n,1e5,K,K,0);
            for (int j:new int[]{1,2,4,8})
                drain(w,p,"step-"+j,.05/j,32,1e5,K,K,0);
        }
        try (var w=ReleaseStudy.writer(dir,"butter-heat",
                "n,h1,h2,t_s,T1_C,T2_C,mean_C,solid_g,liquid_g,plate_J,sensible_J,transition_J,residual1_J,residual2_J")) {
            for (int n:new int[]{32,64,128})
                for (double h:new double[]{0,50,100,150,200}) heat(w,n,h,400-h);
        }
    }
}
