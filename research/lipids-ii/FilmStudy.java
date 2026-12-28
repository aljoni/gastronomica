import java.nio.file.*;
import java.util.Arrays;
import org.gastronomica.GravityCurrent;
import org.gastronomica.oil.OilTransfer.Oil;

/** A transfer between independent fixtures with explicit reinitialisation of the geometry. */
public final class FilmStudy {
    static final double WIDTH=.10, LENGTH=.32, CP=2010, RHO=900, R=.04, H=.001;
    static final double AGE=3*R*R/(40*(RHO*9.80665/(12*.02))*H*H*H);

    private static double exact(double x,double age) {
        double scale=StrictMath.pow(age/AGE,.2);
        double u=x/(R*scale);
        return Math.abs(u)>=1 ? 0 : H*StrictMath.cbrt(1-u*u)/scale;
    }

    private static double average(int i,int n,double age) {
        double sum=0;
        int bins=2048;
        for (int j=0;j<bins;j++) sum+=exact(LENGTH*((i+(j+.5)/bins)/n-.5),age);
        return sum/bins;
    }

    private static double rms(GravityCurrent.State s) {
        double sum=0, norm=0, dx=LENGTH/s.cells();
        for (int i=0;i<s.cells();i++) {
            double x=(i+.5)*dx-LENGTH/2;
            sum+=s.depthM(i)*(x*x+dx*dx/12);
            norm+=s.depthM(i);
        }
        return StrictMath.sqrt(sum/norm);
    }

    static void similarity(Path out) throws Exception {
        try (var w=ReleaseStudy.writer(out,"similarity",
                "n,steps,dt_s,age_s,end_age_s,relative_L1,rms_m,exact_rms_m,residual_kg,gravity_residual_J")) {
            for (int n : new int[]{40,80,160,320}) {
                var film=new GravityCurrent(new Oil(RHO,.02),LENGTH/n,WIDTH,CP,60,0);
                double[] d=new double[n], t=new double[n], target=new double[n];
                for (int i=0;i<n;i++) {
                    d[i]=average(i,n,AGE);
                    t[i]=60;
                    target[i]=average(i,n,4*AGE);
                }
                var s=film.initial(d,t);
                for (int steps:n==160?new int[]{1000,2000,4000,8000,16000}:new int[]{16000}) {
                    double dt=3*AGE/steps;
                    var end=s.advance(dt,steps);
                    double err=0,mass=0;
                    for (int i=0;i<n;i++) {
                        err+=Math.abs(end.depthM(i)-target[i]);
                        mass+=target[i];
                    }
                    // Integral x^2 h / integral h = 3 R(t)^2 / 11.
                    ReleaseStudy.row(w,n,steps,dt,AGE,4*AGE,err/mass,rms(end),
                        R*StrictMath.pow(4,.2)*StrictMath.sqrt(3./11),end.massKg()-s.massKg(),
                        end.potentialJ()+end.dissipationJ()-s.potentialJ());
                }
            }
        }
    }

    static void trough(Path out) throws Exception {
        var input=Files.readAllLines(out.resolve("extraction.csv"));
        var head=Arrays.asList(input.getFirst().split(","));
        String[] row=input.stream().map(l->l.split(",")).filter(v->v[0].equals("open")
                && Double.parseDouble(v[1])==300).findFirst().orElseThrow();
        double kg=Double.parseDouble(row[head.indexOf("collected_g")])/1000;
        double initial=Double.parseDouble(row[head.indexOf("pool_C")]);
        double receiver=Double.parseDouble(row[head.indexOf("receiver_J")]);
        try (var w=ReleaseStudy.writer(out,"trough",
                  "n,mu_Pa_s,h_W_m2_K,t_s,dt_s,rms_m,mass_kg,mean_C,heat_J,stored_J,initial_potential_J,potential_J,dissipated_J,residual_kg,residual_J,gravity_residual_J");
             var p=ReleaseStudy.writer(out,"film-profile","t_s,i,x_mm,height_mm,T_C")) {
            for (int n:new int[]{80,160,320}) {
                for (double mu:n==160 ? new double[]{.01,.02,.04} : new double[]{.02}) {
                    double dx=LENGTH/n;
                    var film=new GravityCurrent(new Oil(RHO,mu),dx,WIDTH,CP,90,10);
                    double[] depth=new double[n], temperature=new double[n];
                    Arrays.fill(temperature,initial);
                    Arrays.fill(depth,3*n/8,5*n/8,kg/(RHO*WIDTH*2*R));
                    var start=film.initial(depth,temperature);
                    // Thermal datum changes from 10 to 0 C. No mass or sensible energy is discarded.
                    if (Math.abs(start.energyJ()-10*CP*kg-receiver)>1e-9) throw new AssertionError("handoff");
                    var s=start;
                    double dt=.0005;
                    for (int j=0;j<=10;j++) {
                        if (j>0) s=s.advance(dt,2000);
                        double err=s.energyJ()-start.energyJ()-s.heatJ();
                        double mech=s.potentialJ()-start.potentialJ()+s.dissipationJ();
                        ReleaseStudy.row(w,n,mu,10,j,dt,rms(s),s.massKg(),s.energyJ()/(s.massKg()*CP),
                                s.heatJ(),s.energyJ(),start.potentialJ(),s.potentialJ(),s.dissipationJ(),
                                s.massKg()-kg,err,mech);
                        if (!(Math.abs(err)<1e-7 && Math.abs(mech)<1e-12 && Math.abs(s.massKg()-kg)<1e-13))
                            throw new AssertionError("film balance");
                        if (n==160 && mu==.02) for (int i=0;i<n;i++)
                            ReleaseStudy.row(p,j,i,1000*((i+.5)*dx-LENGTH/2),1000*s.depthM(i),
                                    s.depthM(i)>0 ? s.temperatureC(i) : "");
                    }
                }
            }
        }
    }
    public static void main(String[] args) throws Exception {
        Path out=Path.of(args[0]);
        similarity(out);
        trough(out);
    }
}
