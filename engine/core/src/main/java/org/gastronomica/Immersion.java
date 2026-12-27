package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.Component.*;

/**
 * One population of radially symmetric particles and one finite, stirred bath.
 * Shells own reference dry mass. Mobile species carry their own sensible heat.
 * No boiling, membrane chemistry, flavour or safety model. SI, temperatures in °C.
 */
public final class Immersion {
    // Water, native soluble marker, NaCl, nonreacting acid-equivalent marker.
    private static final double[] CP={WATER.cp(),SUCROSE.cp(),SALT.cp(),OTHER.cp()};
    private static final double[] DENSITY={997,1550,2160,1550};
    /** BRINE carries only water and NaCl. SUSPENSION explicitly freezes the
     * structural state of nonmigrating solids and accounts for their capacity. */
    public enum Projection { BRINE, SUSPENSION }
    public record Admission(double seconds,MaterialLot.History history,Liquid liquid,Projection projection) {}
    private final List<Admission> receipts=new ArrayList<>();
    public List<Admission> admissions() { return List.copyOf(receipts); }
    /** Consume a prepared lot only after successful projection and inventory checks. */
    public void receive(MaterialLot lot,double acidKg,Projection projection) {
        var liquid=Liquid.from(lot.observe(),acidKg,projection);
        var receipt=new Admission(elapsed,lot.history(),liquid,projection);
        add(liquid);
        lot.retire();
        receipts.add(receipt);
    }
    // Bound the dissolved-only domain. This is not a food-specific solubility law.
    private static double saltLimit(double waterKg) {
        double limit=.35*waterKg;
        return limit+4*ulp(limit);
    }
    public record Liquid(double waterKg,double nativeKg,double saltKg,double acidKg,
                         double fixedKg,double fixedJK,double tempC) {
        public Liquid {
            range("liquid water",waterKg,1e-9,100);
            for (double x:new double[]{nativeKg,saltKg,acidKg,fixedKg}) range("component",x,0,100);
            range("dissolved salt (no crystals supported)",saltKg,0,saltLimit(waterKg));
            double limit=5000*fixedKg;
            range("nonmigrating capacity",fixedJK,0,limit==0?0:limit+4*ulp(limit));
            range("bath",tempC,0,100);
        }
        public double kg() { return fixedKg+waterKg+nativeKg+saltKg+acidKg; }
        public double capacity() { return fixedJK+CP[0]*waterKg+CP[1]*nativeKg+CP[2]*saltKg+CP[3]*acidKg; }
        public double joules() { return capacity()*tempC; }
        /** The marker is a subset of OTHER. All remaining constituents stay with the liquid. */
        public static Liquid from(Observation b,double acidKg) {
            return from(b,acidKg,Projection.BRINE);
        }
        public static Liquid from(Observation b,double acidKg,Projection projection) {
            Objects.requireNonNull(projection);
            range("marker",acidKg,0,b.kg(OTHER));
            if (b.iceKg()!=0 || b.temperatureC()<0)
                throw new IllegalArgumentException("No bath ice or fusion model");
            if (b.kg(FAT)>b.liquidFatKg() || b.kg(FAT)>=b.kg(WATER))
                throw new IllegalArgumentException("No melting or separate fat phase in this bath");
            if (b.kg(CO2)>0 || b.kg(ETHANOL)>0 || b.activeYeastKg()>0 || !b.modelMemory().isEmpty())
                throw new IllegalArgumentException("No gas, volatile, active culture or extension transport");
            if (projection==Projection.SUSPENSION && b.kg(WATER)*2<=b.massKg())
                throw new IllegalArgumentException("Requires a water-dominant suspension");
            double w=b.kg(WATER), s=b.kg(SALT);
            double rest=0,capacity=0;
            for (var c:Component.values()) if (c!=WATER && c!=SALT) {
                double kg=b.kg(c)-(c==OTHER?acidKg:0);
                rest+=kg; capacity+=kg*c.cp();
            }
            if (projection==Projection.BRINE && (rest>0 || acidKg>0))
                throw new IllegalArgumentException("Brine accepts only water and dissolved salt");
            return new Liquid(w,0,s,acidKg,rest,capacity,b.temperatureC());
        }
    }
    public record Solid(int count, double dryKg, double initialWaterPerDry, double solublePerDry,
                        double densityKgM3, double cpJKgK, double initialGas, double tempC) {
        public Solid {
            range("particles",count,1,1000000);
            range("initial dry",dryKg,1e-7,10);
            range("initial water per dry",initialWaterPerDry,.001,10);
            range("mobile fraction of dry",solublePerDry,0,.5);
            range("skeleton density",densityKgM3,300,3000);
            range("skeleton cp",cpJKgK,100,5000);
            range("initial gas",initialGas,0,.9);
            range("initial temperature",tempC,0,100);
        }
    }
    /** The material-coordinate option retains initial transport distances only.
     * The physical-volume diagnostic always follows the inventory. */
    public record Law(int cells, double coatM, double coatRatio, double referenceC, double diffusivityM2S,
                      double activationJMol, double equilibrium, double soluteRatio, double conductivity,
                      double bathH, boolean referenceDistances) {
        public Law {
            range("interior cells",cells,2,256);
            range("coat m",coatM,0,.01);
            range("coat ratio",coatRatio,0,100);
            range("reference T",referenceC,0,100);
            range("D",diffusivityM2S,0,1e-7);
            range("activation",activationJMol,0,80000);
            range("water per initial dry",equilibrium,.001,10);
            range("solute ratio",soluteRatio,0,10);
            range("conductivity",conductivity,.001,10);
            range("film",bathH,0,1e5);
        }
        double diffusion(double c) {
            return diffusivityM2S*exp(activationJMol/8.314462618*(1/(referenceC+273.15)-1/(c+273.15)));
        }
    }
    /** Separate constant-temperature benchmark. Do not apply outside the assay. */
    public record Relaxation(double perSecond,double plateau,double lagS) {
        public Relaxation {
            range("rate",perSecond,0,1e3); range("plateau",plateau,0,1);
            range("lag",lagS,0,1e7);
        }
        public double remaining(double seconds) {
            return plateau+(1-plateau)*exp(-perSecond*max(0,range("elapsed",seconds,0,1e9)-lagS));
        }
    }
    public record Shell(boolean coat,double outerM,double dryReferenceKg,double waterKg,double nativeKg,
                        double saltKg,double acidKg,double tempC,double voidFraction,double sensibleJ) {}
    public record Reading(double seconds,List<Shell> shells,Liquid bath,double inputKg,double inputJ,
                          double externalJ,double storedKg,double storedJ,double maxSpeciesErrorKg) {
        public Reading { shells=List.copyOf(shells); }
        public double massErrorKg() { return storedKg-inputKg; }
        public double energyErrorJ() { return storedJ-inputJ-externalJ; }
    }
    private final Solid a;
    private final Law law;
    private final int n;
    private final double[] ref, fixed, startV, startR;
    private final double[] species=new double[4];
    private double input, initial, external, elapsed, fixedBath, fixedBathJK;
    private double[] t;
    private double[][] m;

    public Immersion(Solid solid,Law material,Liquid bath) {
        this(solid,material,bath,1);
    }
    public Immersion(Solid solid,Law material,Liquid bath,int coatCells) {
        a=Objects.requireNonNull(solid); law=Objects.requireNonNull(material);
        range("coat cells",coatCells,1,128);
        n=law.cells+(law.coatM>0?coatCells:0);
        t=new double[n+1]; m=new double[4][n+1];
        ref=new double[n]; fixed=new double[n]; startV=new double[n]; startR=new double[n];
        double v=a.dryKg*((1-a.solublePerDry)/a.densityKgM3+a.solublePerDry/DENSITY[1]
                +a.initialWaterPerDry/DENSITY[0])/(1-a.initialGas);
        double radius=cbrt(3*v/(4*PI*a.count));
        if (law.coatM>0) range("coat",law.coatM,1e-9*coatCells,.8*radius);
        double prev=0;
        for (int i=0;i<n;i++) {
            startR[i]=i==n-1?radius:i<law.cells?(radius-law.coatM)*(i+1)/law.cells:
                    radius-law.coatM*(n-i-1)/coatCells;
            double part=pow(startR[i]/radius,3);
            ref[i]=(part-prev)*a.dryKg; startV[i]=(part-prev)*v;
            fixed[i]=ref[i]*(1-a.solublePerDry);
            m[0][i]=ref[i]*a.initialWaterPerDry; m[1][i]=ref[i]*a.solublePerDry;
            t[i]=a.tempC; prev=part;
        }
        input=a.dryKg*(1+a.initialWaterPerDry);
        species[0]=a.dryKg*a.initialWaterPerDry; species[1]=a.dryKg*a.solublePerDry;
        initial=(a.dryKg*(1-a.solublePerDry)*a.cpJKgK+species[0]*CP[0]+species[1]*CP[1])*a.tempC;
        add(bath);
    }
    /** Add an external import once. No implicit drainage, evaporation or replenishment. */
    public void add(Liquid b) {
        double old=capacity(n,m);
        range("total input",input+b.kg(),0,100);
        double mixed=old==0?b.tempC:(old*t[n]+b.joules())/(old+b.capacity());
        // Validate the aggregate as read() would, before changing either owner.
        var candidate=new Liquid(m[0][n]+b.waterKg,m[1][n]+b.nativeKg,
                m[2][n]+b.saltKg,m[3][n]+b.acidKg,fixedBath+b.fixedKg,
                fixedBathJK+b.fixedJK,clamp(mixed,min(t[n],b.tempC),max(t[n],b.tempC)));
        t[n]=candidate.tempC;
        double[] p={b.waterKg,b.nativeKg,b.saltKg,b.acidKg};
        for (int s=0;s<4;s++) { species[s]+=p[s]; m[s][n]+=p[s]; }
        fixedBath=candidate.fixedKg; fixedBathJK=candidate.fixedJK;
        initial+=b.joules(); input+=b.kg();
    }
    private double capacity(int i,double[][] x) {
        double c=i==n?fixedBathJK:fixed[i]*a.cpJKgK;
        for (int s=0;s<4;s++) c+=x[s][i]*CP[s];
        return c;
    }
    private double condensed(int i) {
        double v=fixed[i]/a.densityKgM3;
        for (int s=0;s<4;s++) v+=m[s][i]/DENSITY[s];
        return v;
    }
    private double[] radii() {
        double[] r=new double[n]; double v=0;
        for (int i=0;i<n;i++) {
            v+=max(startV[i],condensed(i));
            r[i]=cbrt(3*v/(4*PI*a.count));
        }
        return r;
    }
    public Reading read() {
        var bath=new Liquid(m[0][n],m[1][n],m[2][n],m[3][n],fixedBath,fixedBathJK,t[n]);
        List<Shell> out=new ArrayList<>();
        double[] r=radii();
        double kg=bath.kg(), j=bath.joules(), error=0;
        for (int i=0;i<n;i++) {
            double energy=capacity(i,m)*t[i];
            j+=energy; kg+=fixed[i];
            for (int s=0;s<4;s++) kg+=m[s][i];
            out.add(new Shell(i>=law.cells,r[i],ref[i],m[0][i],m[1][i],m[2][i],m[3][i],
                    t[i],max(0,1-condensed(i)/startV[i]),energy));
        }
        for (int s=0;s<4;s++) error=max(error,abs(Arrays.stream(m[s]).sum()-species[s]));
        return new Reading(elapsed,out,bath,input,initial,external,kg,j,error);
    }

    // Positive outward link conductances. Directional entries also carry
    // donor enthalpy. Elimination is private to the proposed step.
    private static double[] solve(double[] cap,double[] rhs,double[] out,double[] in) {
        int end=cap.length-1;
        for(int i=0;i<end;i++) { cap[i]+=out[i]; cap[i+1]+=in[i]; }
        for(int i=0;i<end;i++) {
            double factor=out[i]/cap[i];
            cap[i+1]-=factor*in[i]; rhs[i+1]+=factor*rhs[i];
        }
        rhs[end]/=cap[end];
        for (int i=end-1;i>=0;i--) rhs[i]=(rhs[i]+in[i]*rhs[i+1])/cap[i];
        return rhs;
    }
    private double[] links(double[] r,double[] mobility,double edge,double dt) {
        double[] g=new double[n];
        for(int i=0;i<n;i++) {
            double gap=(r[i]-(i==0?0:r[i-1]))*.5;
            double right=i+1==n?edge:(r[i+1]-r[i])*.5/mobility[i+1];
            g[i]=dt*4*PI*a.count*r[i]*r[i]/(gap/mobility[i]+right);
        }
        return g;
    }
    /** Backward finite volumes in a closed, well stirred bath with a Newton
     * exchange to a prescribed reservoir. A dry-out rejection leaves state intact. */
    public void advance(double seconds,double reservoirC,double conductanceWK) {
        double dt=range("step",seconds,1e-6,300);
        range("reservoir",reservoirC,0,100);
        double drive=dt*range("external coupling",conductanceWK,0,1e5);
        var r=law.referenceDistances?startR:radii();
        double[] d=new double[n],v=new double[n],k=new double[n],cap=new double[n+1];
        double[] w=new double[n+1], area=new double[n];
        double[][] next=new double[4][n+1];
        for(int i=0;i<n;i++) {
            d[i]=law.diffusion(t[i])*(i>=law.cells?law.coatRatio:1);
            v[i]=law.referenceDistances?startV[i]:max(startV[i],condensed(i));
            k[i]=law.conductivity; cap[i]=ref[i]; w[i]=m[0][i];
            area[i]=d[i]*ref[i]/v[i];
        }
        double[] up=links(r,k,1/law.bathH,dt),down=up.clone();
        double[] g=links(r,area,0,dt);
        double water=m[0][n];
        double activity=water/(water+.018015*(m[1][n]/.3423+1.8*m[2][n]/.05844+m[3][n]/.19212));
        cap[n]=1; w[n]=law.equilibrium*activity;
        cap[n-1]+=g[n-1]; w[n-1]+=g[n-1]*w[n]; g[n-1]=0;
        var x=solve(cap,w,g,g);
        double taken=0;
        for (int i=0;i<n;i++) {
            next[0][i]=x[i]*ref[i]; taken+=next[0][i]-m[0][i];
            area[i]=d[i]*law.soluteRatio*next[0][i]/v[i];
        }
        next[0][n]=water-taken;
        if (!(next[0][n]>=1e-9)) throw new IllegalStateException("Immersion ended. Insufficient bath water");
        var diff=links(r,area,0,dt);
        for(int s=1;s<4;s++) {
            double[] conc=solve(next[0].clone(),m[s].clone(),diff,diff);
            for(int i=0;i<=n;i++) next[s][i]=conc[i]*next[0][i];
        }
        for(int s=0;s<4;s++) {
            double flux=0;
            for(int i=0;i<n;i++) {
                // Cumulative storage change inside a face is its net inflow.
                flux+=next[s][i]-m[s][i];
                up[i]+=CP[s]*max(0,-flux);
                down[i]+=CP[s]*max(0,flux);
            }
        }
        double[] rhs=new double[n+1];
        for(int i=0;i<=n;i++) {
            cap[i]=capacity(i,next); rhs[i]=capacity(i,m)*t[i];
            for (int s=0;s<4;s++) range("inventory",next[s][i],0,100);
        }
        cap[n]+=drive; rhs[n]+=drive*reservoirC;
        var temp=solve(cap,rhs,up,down);
        // M-matrix maximum principle. Only round-off at the extrema is admissible.
        double lo=t[0],hi=t[0];
        for(double v0:t) { lo=min(v0,lo); hi=max(v0,hi); }
        if(drive>0) { lo=min(lo,reservoirC); hi=max(hi,reservoirC); }
        for(int i=0;i<=n;i++) {
            range("temperature",temp[i],lo-1e-8,hi+1e-8);
            temp[i]=clamp(temp[i],lo,hi);
        }
        for(int i=0;i<=n;i++) if(next[2][i]>saltLimit(next[0][i]))
            throw new IllegalStateException("Salt concentration outside dissolved-only model");
        external+=drive*(reservoirC-temp[n]);
        m=next; t=temp; elapsed+=dt;
    }

    // The kitchen archives its own transfer receipts. Never discard a standalone history.
    record Frame(Solid solid,Law material,int skin,double inputKg,double inputJ,double fluxJ,
                 double age,double fixedKg,double fixedJK,double[] sums,double[] c,double[][] mobile) {}
    Frame frame() {
        if(!receipts.isEmpty()) throw new IllegalStateException("External admission history");
        return new Frame(a,law,Math.max(1,n-law.cells),input,initial,external,elapsed,fixedBath,fixedBathJK,
                species.clone(),t.clone(),Arrays.stream(m).map(double[]::clone).toArray(double[][]::new));
    }
    static Immersion resume(Frame f) {
        var x=new Immersion(f.solid,f.material,new Liquid(.001,0,0,0,0,0,0),f.skin);
        if(f.c.length!=x.n+1 || f.sums.length!=4 || f.mobile.length!=4)
            throw new IllegalArgumentException("Bad immersion dimensions");
        for(var cols:f.mobile) {
            if(cols.length!=x.n+1) throw new IllegalArgumentException("Bad shell count");
            for(double q:cols) range("inventory",q,0,100);
        }
        for(double temp:f.c) range("cell",temp,0,100);
        x.t=f.c; x.m=f.mobile;
        System.arraycopy(f.sums,0,x.species,0,4);
        x.input=f.inputKg; x.initial=f.inputJ; x.external=f.fluxJ;
        x.elapsed=range("age",f.age,0,1e12);
        x.fixedBath=f.fixedKg; x.fixedBathJK=f.fixedJK;
        var q=x.read();
        if(!(abs(q.massErrorKg())<1e-9 && abs(q.energyErrorJ())<1e-4 && q.maxSpeciesErrorKg()<1e-9))
            throw new IllegalArgumentException("Immersion budget");
        return x;
    }
}
