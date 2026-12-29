package org.gastronomica;

import java.util.Arrays;
import java.util.Objects;
import static org.gastronomica.Checks.range;

/**
 * Fully wetted, level, square-cell gravity current on a spatially conducting
 * plate. Single liquid with passive provenance. No dry front, crystallisation,
 * evaporation, capillary, inertial or slip model. All units SI except °C.
 * Mutable experiment, one writer. Endpoints of distinct transfers must use
 * the same origin dictionary. The scientific caller owns that dictionary.
 */
public final class ReceivingFilm {
    public static final String VERSION="receiving-film/1";
    private static final double G=9.80665;

    /** Log viscosity interpolated in Celsius between supplied endpoints. */
    public record Liquid(double density, double cp, double lowC, double highC, double muLow, double muHigh) {
        public Liquid {
            range("density kg/m3",density,100,2000);
            range("cp J/kg/K",cp,1,1e5);
            range("low C",lowC,0,100);
            range("high C",highC,lowC+1e-4,100);
            range("viscosity Pa s",muLow,1e-5,100);
            range("viscosity Pa s",muHigh,1e-5,100);
        }
        public double viscosity(double temperatureC){
            range("liquid C",temperatureC,lowC,highC);
            if(muLow==muHigh)return muLow;
            return muLow*StrictMath.exp(StrictMath.log(muHigh/muLow)*(temperatureC-lowC)/(highC-lowC));
        }
    }

    /** Per-area heat capacity J/(m² K), conductivity times thickness W/K,
     * film and bath heat exchange W/(m² K), bath temperature. */
    public record Plate(double arealCapacity, double sheet, double contact, double bath, double bathC){
        public Plate {
            range("capacity",arealCapacity,1,1e9);
            range("sheet",sheet,0,100);
            range("contact",contact,0,1e6);
            range("bath",bath,0,1e6);
            range("bath C",bathC,0,100);
        }
    }

    /** Load is positive into this film. The potential datum is its bed. */
    public record Ledger(double kg,double filmJ,double plateJ,double potentialJ,double viscousLossJ,
                         double inputKg,double inputJ,double loadingWorkJ,double bathJ,double plateToFilmJ){}

    private final int nx,ny,n,tags;
    private final Liquid fluid;
    private final Plate plate;
    private final double pitch,scale,cap,filmW,bathW;
    private final double[] mass,j,bed,source,dm,dj,ds,dp,h,mu;
    private double inputKg,inputJ,loading,bath,exchange,loss;
    private long steps;

    /** Begin with a real uniform initial charge attributed to origin 0. */
    public ReceivingFilm(int nx,int ny,double pitchM,int tags,Liquid fluid,Plate plate,
                         double depthM,double initialC,double plateC) {
        if(nx<1 || ny<1 || tags<1 || (double)nx*ny*tags>2_000_000)
            throw new IllegalArgumentException("Grid and tag budget");
        this.nx=nx;this.ny=ny;n=nx*ny;this.tags=tags;
        this.fluid=Objects.requireNonNull(fluid);
        this.plate=Objects.requireNonNull(plate);
        pitch=range("pitch m",pitchM,1e-5,1);
        double area=pitch*pitch;
        scale=area*fluid.density;
        cap=area*plate.arealCapacity;
        filmW=area*plate.contact;
        bathW=area*plate.bath;
        fluid.viscosity(initialC);
        fluid.viscosity(plateC);
        if(bathW>0)fluid.viscosity(plate.bathC);
        double m=scale*range("prewet depth m",depthM,1e-8,.1);
        mass=new double[n];j=new double[n];bed=new double[n];source=new double[n*tags];
        dm=new double[n];dj=new double[n];ds=new double[n*tags];dp=new double[n];
        h=new double[n];mu=new double[n];
        Arrays.fill(mass,m);Arrays.fill(j,m*fluid.cp*initialC);Arrays.fill(bed,plateC);
        for(int i=0;i<n;i++)source[i*tags]=m;
    }
    public int index(int x,int y){return Objects.checkIndex(x,nx)+nx*Objects.checkIndex(y,ny);}
    public double depthM(int i){return mass[i]/scale;}
    public double temperatureC(int i){return j[i]/(mass[i]*fluid.cp);}
    public double plateC(int i){return bed[i];}
    public double sourceKg(int i,int tag){return source[Objects.checkIndex(i,n)*tags+Objects.checkIndex(tag,tags)];}
    public long steps(){return steps;}

    /** Deposit an external liquid parcel, energy relative to liquid at 0 °C. */
    public void add(int i,int tag,double kg,double heatJ) {
        int k=Objects.checkIndex(i,n)*tags+Objects.checkIndex(tag,tags);
        if(!(kg>0 && heatJ>=0 && Double.isFinite(heatJ)))throw new IllegalArgumentException("Invalid charge");
        fluid.viscosity(heatJ/(kg*fluid.cp));
        accept(i,kg,heatJ);
        source[k]+=kg;
        apply(i,kg,heatJ);
    }
    private void accept(int i,double kg,double energy){
        double after=mass[i]+kg;
        if(!(after!=mass[i] && after/scale>=1e-8 && after/scale<=.1 && j[i]+energy>=0
                && (energy==0 || j[i]+energy!=j[i])))throw new IllegalArgumentException("Depth or precision limit");
    }
    private void apply(int i,double kg,double energy){
        loading+=G*kg*(mass[i]+.5*kg)/scale;
        mass[i]+=kg;j[i]+=energy;inputKg+=kg;inputJ+=energy;
    }
    /**
     * Transfer a fraction of a mixed cell to another wetted patch.
     * Return signed external gravitational work including the elevation of the
     * target bed above the donor bed. No kinetic or thermal changes in flight.
     */
    public double moveTo(int from,ReceivingFilm target,int to,double fraction,double liftM){
        if(this==target || tags!=target.tags || !fluid.equals(target.fluid))
            throw new IllegalArgumentException("Distinct compatible patches required");
        range("lift",liftM,-100,100);range("fraction",fraction,0,1);
        double kg=mass[from]*fraction,energy=j[from]*fraction;
        accept(from,-kg,-energy);
        target.accept(to,kg,energy);
        double work=G*kg*(liftM+(target.mass[to]+.5*kg)/target.scale-(mass[from]-.5*kg)/scale);
        for(int k=0;k<tags;k++){
            double q=source[from*tags+k]*fraction;
            source[from*tags+k]-=q;target.source[to*tags+k]+=q;
        }
        apply(from,-kg,-energy);
        target.apply(to,kg,energy);
        return work;
    }
    public Ledger ledger(){
        double m=0,u=0,p=0,v=0;
        for(int i=0;i<n;i++){
            m+=mass[i];u+=j[i];p+=cap*bed[i];v+=mass[i]*mass[i];
        }
        return new Ledger(m,u,p,.5*G*v/scale,loss,inputKg,inputJ,loading,bath,exchange);
    }

    /** Uniform upper bound for a block without injections, including a safety factor. */
    public double maxStepS(){
        double high=0,low=Double.POSITIVE_INFINITY;
        for(double m:mass){high=Math.max(high,m/scale);low=Math.min(low,m);}
        double nu=Math.min(fluid.muLow,fluid.muHigh)/fluid.density;
        double gravity=4*G*high*high*high/(3*nu*pitch*pitch);
        double thermal=Math.max(filmW/(low*fluid.cp),(4*plate.sheet+filmW+bathW)/cap);
        return .8/Math.max(gravity,thermal);
    }
    /** Equal substeps to reach the requested horizon. Refuse excessive work before starting. */
    public void advance(double seconds,double stepLimitS){
        range("interval",seconds,1e-10,1e6);
        range("step",stepLimitS,1e-10,1e6);
        double count=StrictMath.ceil(seconds/Math.min(stepLimitS,maxStepS()));
        if(count>10_000_000)throw new IllegalArgumentException("Substep budget");
        double dt=seconds/count;
        for(int it=0;it<(int)count;it++)step(dt);
    }
    // Integrated mass flux and work on a single interior edge.
    private double face(int a,int b,double dt){
        double u=h[a],v=h[b];
        double q=fluid.density*fluid.density*G*dt*(u-v)*(u+v)*(u*u+v*v)/(6*(mu[a]+mu[b]));
        double c=dt*plate.sheet*(bed[b]-bed[a]);
        dp[a]+=c;dp[b]-=c;
        if(q==0)return 0;
        int donor=q>0?a:b;
        double part=q/mass[donor];
        dm[a]-=q;dm[b]+=q;
        double energy=part*j[donor];dj[a]-=energy;dj[b]+=energy;
        for(int k=0;k<tags;k++){
            double tag=part*source[donor*tags+k];
            ds[a*tags+k]-=tag;ds[b*tags+k]+=tag;
        }
        return G*q*(u-v);
    }
    private void step(double dt){
        Arrays.fill(dm,0);Arrays.fill(dj,0);Arrays.fill(ds,0);Arrays.fill(dp,0);
        for(int i=0;i<n;i++){
            h[i]=depthM(i);
            mu[i]=fluid.viscosity(temperatureC(i));
        }
        double work=0;
        for(int i=0;i<n;i++){
            if((i+1)%nx!=0)work+=face(i,i+1,dt);
            if(i+nx<n)work+=face(i,i+nx,dt);
        }
        for(int i=0;i<n;i++){
            work-=.5*G*dm[i]*dm[i]/scale;
            mass[i]+=dm[i];j[i]+=dj[i];
            double q=dt*filmW*(bed[i]-temperatureC(i));
            double env=dt*bathW*(plate.bathC-bed[i]);
            bath+=env;exchange+=q;
            j[i]+=q;bed[i]+=(dp[i]+env-q)/cap;
            if(!(mass[i]>0 && Double.isFinite(j[i]) && j[i]>=0 && Double.isFinite(bed[i])))
                throw new ArithmeticException("Film or plate state");
        }
        for(int k=0;k<source.length;k++){
            source[k]+=ds[k];
            if(!(source[k]>=0))throw new ArithmeticException("Negative tracer");
        }
        if(!(work>=0))throw new ArithmeticException("Mechanical balance");
        loss+=work;steps++;
    }
}
