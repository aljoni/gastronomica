package org.gastronomica;

import static org.gastronomica.Checks.range;
import static org.gastronomica.Component.FAT;
import static org.gastronomica.Component.WATER;
import java.util.Arrays;
import java.util.Objects;
import org.gastronomica.oil.OilTransfer.Oil;

/**
 * Fixed Cartesian thermal volumes on a supported, draining bed.
 * Independent outlet paths per origin, two separate, stirred catch cups and
 * an isothermal plate. No resolved pore velocity field or tissue shrinkage.
 * This experimental model is independent of kitchen batches.
 */
public final class DrainageGrid {
    public static final String VERSION="drainage-grid/2";
    private static final double G=9.80665, CF=FAT.cp(), CW=WATER.cp();

    /** Lengths in metres. x varies fastest, z increases upwards. */
    public record Grid(int nx,int ny,int nz,double pitchM,double clearanceM) {
        public Grid {
            range("pitch",pitchM,1e-5,1);
            range("clearance",clearanceM,0,1);
            if(nx<1 || ny<1 || nz<1 || (double)nx*ny*nz>500000)
                throw new IllegalArgumentException("Invalid grid size");
        }
        public int size(){return nx*ny*nz;}
        public int index(int x,int y,int z){
            return Objects.checkIndex(x,nx)+nx*(Objects.checkIndex(y,ny)+ny*Objects.checkIndex(z,nz));
        }
        public double headM(int i){
            Objects.checkIndex(i,size());
            return clearanceM+(i/(nx*ny)+.5)*pitchM;
        }
    }

    /** Constant conductivity. Phase curve and matrix properties independent of the region label. */
    public record Zone(String origin,LipidHeating curve,double conductivity,double permeabilityM2) {
        public Zone {
            if(origin==null || origin.isBlank())throw new IllegalArgumentException("Origin");
            range("conductivity",conductivity,1e-5,1000);
            range("permeability",permeabilityM2,0,1e-6);
            var last=curve.knots().getLast();
            if(last.solidFraction()!=0)throw new IllegalArgumentException("No liquid datum");
            for(var k:curve.knots())
                if(k.solidFraction()==0 && k.transitionJPerKgFat()!=last.transitionJPerKgFat())
                    throw new IllegalArgumentException("Cannot drain before transition completes");
        }
    }

    /** A zero plate capacity denotes a prescribed constant-temperature reservoir. */
    public record Vessel(double initialC,double capacityJPerK,double airWPerK,
                         double contactWPerM2K,double cupWPerKgK) {
        public Vessel {
            range("plate",initialC,0,100);
            range("capacity",capacityJPerK,0,1e7);
            range("environment conductance",airWPerK,0,1e5);
            range("contact",contactWPerM2K,0,1e6);
            range("receiver conductance",cupWPerKgK,0,1e6);
            if(capacityJPerK==0 && airWPerK!=0)
                throw new IllegalArgumentException("Prescribed plate needs no heater");
        }
    }

    /** Uniform opening and water-bleed controls. Water extraction is imposed, never inferred from oil. */
    public record Exposure(double airC,double accessPerS,double bleedPerS) {
        public Exposure {
            range("air",airC,0,100);
            range("access",accessPerS,0,1e3);
            range("water",bleedPerS,0,1e3);
        }
    }

    /** Additional horizontal filter in series with each outlet. Parallel strips
     * have equal areas and collectively cover at most the bed footprint. */
    public record Filter(double lengthM,double permeabilityM2,double coverage) {
        public Filter {
            range("filter length",lengthM,0,1);
            range("filter permeability",permeabilityM2,1e-20,1e-6);
            range("coverage",coverage,1e-6,1);
        }
        /** Integrate dm/dt = -b m/(1 + lambda m) over a step.
         * Inputs are b times step and lambda times starting mobile mass. */
        public static double fraction(double bt,double resistanceRatio){
            range("unrestricted rate times step",bt,0,1e100);
            range("initial resistance ratio",resistanceRatio,0,1e100);
            if(bt==0)return 0;
            if(resistanceRatio==0)return -StrictMath.expm1(-bt);
            double u=bt/(1+resistanceRatio);
            for(int iter=0;iter<40;iter++){
                double part=-StrictMath.expm1(-u);
                double residual=u+resistanceRatio*part-bt;
                if(Math.abs(residual)<=16*Math.ulp(bt))return part;
                u-=residual/(1+resistanceRatio*StrictMath.exp(-u));
                if(!(u>=0))throw new ArithmeticException("Negative hydraulic log decrement");
            }
            throw new ArithmeticException("Series outlet did not converge");
        }
    }

    /** A cumulative delivery before heat exchange with the vessel. All energy uses the liquid 0 C datum. */
    public record Parcel(int source,String origin,double oilKg,double waterKg,double oilJ,double waterJ) {}

    /** An immutable point sample. Fractions of starting lipid can be computed with the source charge. */
    public record Cell(double temperatureC,double solidKg,double trappedKg,double mobileKg,
                       double waterKg,double fixedKg,Parcel delivered) {}

    /** Cup sensible energies include subsequent plate heat. No entrainment between the cups. */
    public record Account(double timeS,double plateC,double centerC,double meanC,double solidKg,
                          double trappedKg,double mobileKg,double waterKg,double fixedKg,double oilOutKg,
                          double waterOutKg,double oilJ,double waterJ,double specimenJ,double externalJ,
                          double dissipatedJ,double energyResidualJ,double oilResidualKg,double waterResidualKg,
                          double mechanicalResidualJ) {}

    private static final class Field {
        final double[] t,solid,trapped,mobile,water,out,drip,oilJ,waterJ;
        Field(int n){
            t=new double[n]; solid=new double[n]; trapped=new double[n]; mobile=new double[n];
            water=new double[n]; out=new double[n]; drip=new double[n]; oilJ=new double[n]; waterJ=new double[n];
        }
    }
    private final Grid grid;
    private final Vessel plate;
    private final Zone[] zone;
    private final double dt,startC;
    private final double[] fat,fixed,dryC,rate,bt,ratio,ambient,base,loss,dx,dy,dz;
    private final double totalFat,totalWater,totalDry,startJ,startPotential;
    private final double plateBase;

    public DrainageGrid(Grid grid,Zone[] layout,double startC,double stepS,double ambientWPerM2K,
                        Vessel plate,Oil liquid,double porosity){
        this(grid,layout,startC,stepS,ambientWPerM2K,plate,liquid,porosity,new Filter(0,1e-12,1));
    }

    public DrainageGrid(Grid grid,Zone[] layout,double startC,double stepS,double ambientWPerM2K,
                        Vessel plate,Oil liquid,double porosity,Filter filter){
        this.grid=Objects.requireNonNull(grid);
        this.plate=Objects.requireNonNull(plate);
        this.startC=range("initial",startC,0,100);
        this.dt=range("step",stepS,1e-9,3600);
        range("porosity",porosity,1e-8,1);
        range("oven coefficient",ambientWPerM2K,0,1e6);
        int n=grid.size();
        if(layout.length!=n)throw new IllegalArgumentException("Grid/layout mismatch");
        zone=layout.clone();
        fat=new double[n];fixed=new double[n];dryC=new double[n];rate=new double[n];bt=new double[n];ratio=new double[n];
        ambient=new double[n];base=new double[n];loss=new double[n];
        dx=new double[n];dy=new double[n];dz=new double[n];
        double d=grid.pitchM, f=0,w=0,m=0,u=0,v=0,p=0;
        for(int i=0;i<n;i++){
            int x=i%grid.nx,y=i/grid.nx%grid.ny,z=i/(grid.nx*grid.ny);
            Zone a=zone[i];
            Ingredient material=a.curve.material();
            var point=a.curve.at(startC);
            double mass=material.densityKgM3()*d*d*d;
            fat[i]=mass*material.fraction(FAT);
            double water=mass*material.fraction(WATER);
            fixed[i]=mass*(1-material.fraction(FAT)-material.fraction(WATER));
            dryC[i]=mass*material.specificHeatJPerKgK()-fat[i]*CF-water*CW;
            if(fixed[i]<0 || (fixed[i]==0 && a.permeabilityM2>0))
                throw new IllegalArgumentException("Need a stationary support to drain");
            double length=grid.headM(i);
            double b=a.permeabilityM2*liquid.densityKgM3()*G/(porosity*liquid.viscosityPaS()*length);
            bt[i]=dt*b;
            rate[i]=-StrictMath.expm1(-bt[i]);
            double stripArea=d*d*filter.coverage/grid.nz;
            ratio[i]=a.permeabilityM2*filter.lengthM/(filter.permeabilityM2*stripArea*
                    liquid.densityKgM3()*porosity*length*length);
            f+=fat[i]; w+=water; m+=fixed[i];
            u+=mass*material.specificHeatJPerKgK()*startC+mass*point.transitionJPerKg()
                    -fat[i]*a.curve.knots().getLast().transitionJPerKgFat();
            v+=G*length*(fat[i]+water);
            int faces=(x==0?1:0)+(x==grid.nx-1?1:0)+(y==0?1:0)+(y==grid.ny-1?1:0)+(z==grid.nz-1?1:0);
            ambient[i]=faces*boundary(d,a.conductivity,ambientWPerM2K);
            if(z==0)base[i]=boundary(d,a.conductivity,plate.contactWPerM2K);
            p+=base[i];
            loss[i]+=ambient[i]+base[i];
            if(x>0)dx[i]=join(i,i-1,d);
            if(y>0)dy[i]=join(i,i-grid.nx,d);
            if(z>0)dz[i]=join(i,i-grid.nx*grid.ny,d);
        }
        totalFat=f;totalWater=w;totalDry=m;startJ=u;startPotential=v;plateBase=p;
        if(dt*plate.cupWPerKgK>Math.min(CF,CW))throw new IllegalArgumentException("Receiver step");
    }

    private static double boundary(double d,double k,double h){
        return d*d*h/(1+h*d/(2*k));
    }
    private double join(int i,int j,double d){
        double g=2*d/(1/zone[i].conductivity+1/zone[j].conductivity);
        loss[i]+=g; loss[j]+=g;
        return g;
    }
    public Grid grid(){return grid;}
    public Zone zone(int i){return zone[i];}
    public double dtS(){return dt;}
    public double initialFatKg(){return totalFat;}
    public double initialWaterKg(){return totalWater;}
    public Run begin(){return new Run();}

    private double capacity(Field f,int i){
        return dryC[i]+f.water[i]*CW+(f.solid[i]+f.trapped[i]+f.mobile[i])*CF;
    }
    private double heat(int i,double t,double c,double joules){
        if(joules==0)return t;
        var law=zone[i].curve;
        var knots=law.knots();
        if(joules<0){
            double cold=t+joules/c;
            if(cold<law.minC() || (fat[i]!=0 && law.at(cold).solidFraction()>0))
                throw new IllegalStateException("Cooling outside liquid path at voxel "+i);
            return cold;
        }
        for(int j=1;j<knots.size();j++){
            var hi=knots.get(j);
            if(hi.temperatureC()<=t)continue;
            var lo=knots.get(j-1);
            double slope=c+fat[i]*(hi.transitionJPerKgFat()-lo.transitionJPerKgFat())
                    /(hi.temperatureC()-lo.temperatureC());
            double required=slope*(hi.temperatureC()-t);
            if(joules<=required)return t+joules/slope;
            joules-=required; t=hi.temperatureC();
        }
        throw new IllegalStateException("Heating beyond curve at voxel "+i);
    }

    /** Single writer. One call can complete multiple steps. A rejected step never replaces the last valid state. */
    public final class Run {
        private Field now=new Field(grid.size()), next=new Field(grid.size());
        private final double[] heatW=new double[grid.size()];
        private long step;
        private double pan=plate.initialC, oil,water,oilEnergy,waterEnergy,supply,friction;
        private Run(){
            for(int i=0;i<zone.length;i++){
                var food=zone[i].curve.material();
                now.water[i]=massAt(i)*food.fraction(WATER);
                now.t[i]=startC;
                now.solid[i]=fat[i]*zone[i].curve.at(startC).solidFraction();
                now.trapped[i]=fat[i]-now.solid[i];
            }
        }
        public int cells(){return zone.length;}
        public long step(){return step;}
        public double timeS(){return step*dt;}
        public Cell cell(int i){
            return new Cell(now.t[i],now.solid[i],now.trapped[i],now.mobile[i],now.water[i],fixed[i],
                    new Parcel(i,zone[i].origin,now.out[i],now.drip[i],now.oilJ[i],now.waterJ[i]));
        }
        public Account account(){
            double u=0,v=0,s=0,b=0,m=0,w=0,mt=0,center=0;
            int nc=0;
            for(int i=0;i<zone.length;i++){
                int x=i%grid.nx,y=i/grid.nx%grid.ny,z=i/(grid.nx*grid.ny);
                if(Math.abs(2*x+1-grid.nx)<=1 && Math.abs(2*y+1-grid.ny)<=1 && Math.abs(2*z+1-grid.nz)<=1){
                    center+=now.t[i];nc++;
                }
                var law=zone[i].curve;
                double solid=now.solid[i],liquid=now.trapped[i]+now.mobile[i];
                s+=solid;b+=now.trapped[i];m+=now.mobile[i];w+=now.water[i];
                double mass=fixed[i]+solid+liquid+now.water[i];
                mt+=mass*now.t[i];
                u+=capacity(now,i)*now.t[i]+(massAt(i)*law.at(now.t[i]).transitionJPerKg()
                        -fat[i]*law.knots().getLast().transitionJPerKgFat());
                v+=(solid+liquid+now.water[i])*grid.headM(i)*G;
            }
            return new Account(timeS(),pan,center/nc,mt/(s+b+m+w+totalDry),s,b,m,w,totalDry,oil,water,
                    oilEnergy,waterEnergy,u,supply,friction,
                    u-startJ+plate.capacityJPerK*(pan-plate.initialC)+oilEnergy+waterEnergy-supply,
                    s+b+m+oil-totalFat,w+water-totalWater,v+friction-startPotential);
        }
        private double massAt(int i){
            double d=grid.pitchM;
            return zone[i].curve.material().densityKgM3()*d*d*d;
        }
        public void advance(Exposure exposure,int steps){
            if(steps<0)throw new IllegalArgumentException("negative duration");
            double a=-StrictMath.expm1(-exposure.accessPerS*dt);
            double bleed=-StrictMath.expm1(-exposure.bleedPerS*dt);
            for(int j=0;j<steps;j++)advanceOne(exposure.airC,a,bleed);
        }
        private void pass(int i,int j,double g){
            double flux=g*(now.t[j]-now.t[i]);
            heatW[i]+=flux;heatW[j]-=flux;
        }
        private void advanceOne(double air,double a,double bleed){
            if(plate.capacityJPerK>0 && dt*(plateBase+plate.airWPerK+plate.cupWPerKgK*(oil+water))>plate.capacityJPerK)
                throw new IllegalStateException("Finite plate step too large");
            Arrays.fill(heatW,0);
            double bottom=0,oven=0;
            for(int i=0;i<zone.length;i++){
                if(dx[i]!=0)pass(i,i-1,dx[i]);
                if(dy[i]!=0)pass(i,i-grid.nx,dy[i]);
                if(dz[i]!=0)pass(i,i-grid.nx*grid.ny,dz[i]);
                double q=ambient[i]*(air-now.t[i]);
                double r=base[i]*(pan-now.t[i]);
                oven+=q;bottom+=r;
                heatW[i]+=q+r;
            }
            double oilHeat=plate.cupWPerKgK*dt*(oil*pan-oilEnergy/CF);
            double waterHeat=plate.cupWPerKgK*dt*(water*pan-waterEnergy/CW);
            double fromPlate=bottom*dt+oilHeat+waterHeat;
            double external=plate.capacityJPerK==0 ? fromPlate : dt*plate.airWPerK*(air-pan);
            double plateNext=plate.capacityJPerK==0 ? pan : pan+(external-fromPlate)/plate.capacityJPerK;
            double dm=0,dw=0,du=0,dv=0,dg=0;
            for(int i=0;i<zone.length;i++){
                if(bleed>0 && fixed[i]==0 && now.water[i]>0)
                    throw new IllegalStateException("Water extraction needs a fixed support");
                double c=capacity(now,i);
                if(!(c>0 && dt*loss[i]<=c))throw new IllegalStateException("Heat step unsafe at voxel "+i);
                double t=heat(i,now.t[i],c,dt*heatW[i]);
                double s=fat[i]*zone[i].curve.at(t).solidFraction();
                double unlocked=now.trapped[i]+(now.solid[i]-s);
                double opened=unlocked*a;
                double mobile=now.mobile[i]+opened;
                double outlet=ratio[i]==0 || mobile==0 ? rate[i] : Filter.fraction(bt[i],ratio[i]*mobile);
                double sent=mobile*outlet, aqueous=now.water[i]*bleed;
                if(!(s>=0 && unlocked>=0 && opened<=unlocked && sent<=mobile && aqueous<=now.water[i]))
                    throw new ArithmeticException("Invalid transfer");
                double oilJ=sent*CF*t,waterJ=aqueous*CW*t;
                next.t[i]=t;next.solid[i]=s;next.trapped[i]=unlocked-opened;
                next.mobile[i]=mobile-sent;next.water[i]=now.water[i]-aqueous;
                next.out[i]=now.out[i]+sent;next.drip[i]=now.drip[i]+aqueous;
                next.oilJ[i]=now.oilJ[i]+oilJ;next.waterJ[i]=now.waterJ[i]+waterJ;
                dm+=sent;dw+=aqueous;du+=oilJ;dv+=waterJ;dg+=(sent+aqueous)*G*grid.headM(i);
            }
            if(!Double.isFinite(plateNext+du+dv+dg+external+oven))throw new ArithmeticException("Nonfinite step");
            step=Math.incrementExact(step);
            oil+=dm;water+=dw;oilEnergy+=du+oilHeat;waterEnergy+=dv+waterHeat;
            supply+=external+oven*dt;friction+=dg;pan=plateNext;
            var old=now;now=next;next=old;
        }
    }
}
