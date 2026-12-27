package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.PoreBalance.*;

/**
 * Lagrangian column of a wet matrix with locally equilibrated, deformable gas pores.
 * The area is fixed, sides may exchange with a finite container or free surroundings.
 * Input projection is independent of the source batch. No heater schedule or recipe.
 */
public final class CellularSlab {
    /** Effective axial moduli, viscosity scales, temperature slope and vent conductances.
     * New set junctions enter stress free at the current void dilation. */
    public record Network(double nativePa,double settingPa,double liquidPas,double slopePerK,
                          double setPas,double reliefPerS,double exchangePerS) {
        public Network {
            range("native modulus",nativePa,1,1e7);
            range("set modulus",settingPa,0,1e7);
            range("liquid viscosity",liquidPas,0,1e7);
            range("viscosity slope",slopePerK,0,.2);
            range("set viscosity",setPas,0,1e7);
            range("pressure relief",reliefPerS,0,1e4);
            range("gas exchange",exchangePerS,0,1e3);
        }
        public double modulus(double support) { return nativePa+settingPa*support; }
        public double viscosity(double c,double support) {
            return liquidPas*exp(-slopePerK*(clamp(c,10,50)-20))+setPas*support;
        }
    }

    /** Insulated lateral walls if perimeter is zero. Body remains on the base during rest. */
    public record Vessel(double areaM2,double perimeterM,double rimM,double capacityJK,
                         double baseWM2K,double sideWM2K,double outsideM2,double emissivity) {
        public Vessel {
            range("area",areaM2,1e-6,1);
            range("perimeter",perimeterM,0,10);
            range("rim",rimM,0,1);
            range("tin capacity",capacityJK,.1,1e6);
            range("base contact",baseWM2K,0,1e4);
            range("side contact",sideWM2K,0,1e4);
            range("exposed tin",outsideM2,0,10);
            range("tin emissivity",emissivity,0,1);
        }
    }

    /** The upper face and any exposed sides see this boundary. The rack is a reservoir. */
    public record Forcing(Boundary air,double rackC,double rackWK) {
        public Forcing {
            Objects.requireNonNull(air);
            range("rack",rackC,0,275);
            range("rack conductance",rackWK,0,500);
            range("ambient vapour",air.vaporPa(),0,100000);
        }
    }

    public record Layer(double lowM,double highM,double c,double dryKg,double waterKg,double vaporKg,
                        double airKg,double gasM3,double pressurePa,double activity,double gelatinized,
                        double denatured,double coagulated,double support,double stiffnessPa,
                        double viscosityPas,double stressPa,double elasticJ,double conductivityWMK,
                        double proteinKg,double starchKg,double enthalpyJ) {}
    public record Balance(double initialKg,double initialJ,double storedKg,double storageJ,
                          double heatJ,double outJ,double inJ,double atmosphereJ,double dissipationJ,
                          double springJ,double outAirKg,double outVaporKg,double inAirKg,double inVaporKg,
                          double evaporatedKg,double condensedKg,double surfaceOutKg,double surfaceInKg,
                          double tinToFoodJ,double freeHeatJ,double endpointDefectJ) {
        public double massErrorKg() {return initialKg+inAirKg+inVaporKg-outAirKg-outVaporKg-storedKg;}
        public double energyErrorJ() {return initialJ+heatJ+inJ-outJ-atmosphereJ-storageJ;}
    }
    public record Reading(double seconds,double tinC,List<Layer> layers,Balance balance) {
        public Reading { layers=List.copyOf(layers); }
    }
    static final class Meters {
        double outAir,inAir,outV,inV,evap,cond,loss,gain,diss,numeric,work,heat,surfaceIn,surfaceOut,contact,free;
        Meters() {}
        Meters(Meters f) {
            outAir=f.outAir; inAir=f.inAir; outV=f.outV; inV=f.inV; evap=f.evap; cond=f.cond;
            loss=f.loss; gain=f.gain; diss=f.diss; numeric=f.numeric; work=f.work; heat=f.heat;
            surfaceIn=f.surfaceIn; surfaceOut=f.surfaceOut; contact=f.contact; free=f.free;
        }
    }
    Vessel tin;
    private final Network network;
    private final Transport transport;
    private final MoistureMaterial sorption;
    private final Parameters initialParameters;
    // For an embedded annular control volume these are reference amounts
    // plus net exchanges. AnnularBody retains the immutable initial stocks.
    private double initialKg,initialJ;
    // Convert an internal receiver transaction into a measured external exchange.
    void outlet(double air,double steam,double energy) {
        receive(air+steam,energy);
        m.outAir+=max(0,air); m.inAir+=max(0,-air);
        m.outV+=max(0,steam); m.inV+=max(0,-steam);
        m.loss+=max(0,energy); m.gain+=max(0,-energy);
    }
    void receive(double kg,double j) { initialKg+=kg; initialJ+=j; }
    void metal(double c) { receive(0,(c-tinC)*tin.capacityJK); tinC=c; }
    double metal() { return tinC; }
    Transport properties() { return transport; }
    boolean compatible(CellularSlab other) {
        return transport.equals(other.transport) && network.equals(other.network) &&
                sorption.equals(other.sorption) && initialParameters.equals(other.initialParameters);
    }
    Cell[] cells;
    private double time,tinC;
    private Meters m=new Meters();
    Cavities.State cavities;

    public CellularSlab(Mixture input,Vessel tin,double initialTinC,int count,double gasFraction,
                        Network network,Transport transport,MoistureMaterial sorption,Cavities.Law law) {
        this(input,tin,initialTinC,count,gasFraction,network,transport,sorption);
        if(network.reliefPerS!=0 || network.exchangePerS!=0)
            throw new IllegalArgumentException("Connected gas replaces parallel vents");
        cavities=Cavities.start(law,count);
    }
    public Cavities.History history() {
        if(cavities==null) throw new IllegalStateException("No cohesive interfaces");
        return cavities.history();
    }


    public CellularSlab(Mixture input,Vessel tin,double initialTinC,int count,double gasFraction,
                        Network network,Transport transport,MoistureMaterial sorption) {
        this.tin=Objects.requireNonNull(tin); this.network=Objects.requireNonNull(network);
        this.transport=Objects.requireNonNull(transport); this.sorption=Objects.requireNonNull(sorption);
        tinC=range("vessel",initialTinC,.1,275);
        range("initial gas fraction",gasFraction,.0001,.6);
        initialParameters=input.parameters();
        var b=input.observe();
        range("start temperature",b.temperatureC(),1,95);
        double condensed=BatterColumn.condensedM3(b);
        if(!b.modelMemory().isEmpty() || b.kg(WATER)<=0 || !(b.massKg()>b.kg(WATER))
                || sorption.permeabilityM2()!=0)
            throw new IllegalArgumentException("Requires a wet, nonfermenting matrix without hydraulic or extension state");
        var grid=Geometry.slab(condensed/tin.areaM2,tin.areaM2,count);
        var column=SpatialFood.uniform(input,grid,transport);
        cells=new Cell[count];
        double kg=0,j=tinC*tin.capacityJK;
        for(int i=0;i<count;i++) {
            var s=cells[i]=new Cell(column.cells[i],condensed/count);
            initialise(s,gasFraction/(1-gasFraction),new MoistureLaw(sorption),transport);
            kg+=s.mass(); j+=s.storage();
        }
        initialJ=j; initialKg=kg;
    }
    private CellularSlab(CellularSlab p) {
        initialParameters=p.initialParameters;
        cavities=p.cavities; tin=p.tin; network=p.network; transport=p.transport; sorption=p.sorption;
        initialKg=p.initialKg; initialJ=p.initialJ; time=p.time; tinC=p.tinC;
        m=new Meters(p.m); cells=Arrays.stream(p.cells).map(Cell::new).toArray(Cell[]::new);
    }
    public CellularSlab branch() { return new CellularSlab(this); }
    public List<Cavities.Section> geometry() {
        if(cavities==null) throw new IllegalStateException("No cohesive interfaces");
        return List.of(Cavities.geometry(cells,cavities,tin));
    }
    private Balance account(Cell[] state,double vesselC,Meters f,Cavities.State zones) {
        double kg=0,j=tin.capacityJK*vesselC,elastic=0;
        for(var s:state) { kg+=s.mass(); j+=s.storage(); elastic+=s.elastic; }
        if(zones!=null) j+=zones.interfaceJ();
        return new Balance(initialKg,initialJ,kg,j,f.heat,f.loss,f.gain,f.work,f.diss,elastic,
                f.outAir,f.outV,f.inAir,f.inV,f.evap,f.cond,f.surfaceOut,f.surfaceIn,f.contact,f.free,f.numeric);
    }
    Network response(int i) {
        return cavities==null?network:Cavities.response(cavities,cells.length,i,network);
    }
    // Series resistance for a centred gap. Gas elsewhere is dispersed.
    private double conductivity(Cell a,double gap) {
        if(gap==0) return transport.conductivity(a.b,a.volume());
        double volume=a.volume(),dispersed=volume-gap*tin.areaM2;
        double k=transport.conductivity(a.b,dispersed);
        return volume/(dispersed/k+gap*tin.areaM2/.026);
    }
    public Reading read() {
        var shape=cavities==null?null:Cavities.geometry(cells,cavities,tin);
        var result=new ArrayList<Layer>();
        double z=0;
        for(var a:cells) {
            var b=a.b;
            double y=z+a.volume()/tin.areaM2;
            int i=result.size();
            var mode=response(i);
            double gap=shape==null?0:shape[i].gapHighM()-shape[i].gapLowM();
            result.add(new Layer(z,y,b.temperatureC,a.dry,b.kg(WATER),a.vap,a.air,a.ref*a.x,a.p,
                    a.activity,b.gelatinized,b.denatured,b.coagulated,a.support,mode.modulus(a.support),
                    mode.viscosity(b.temperatureC,a.support),a.stress,a.elastic,
                    conductivity(a,gap),b.kg(PROTEIN),b.kg(STARCH),b.enthalpy()));
            z=y;
        }
        return new Reading(time,tinC,result,account(cells,tinC,m,cavities));
    }

    /** Tridiagonal elimination for a conservative frozen-coefficient transfer step. */
    private static final class Matrix {
        final double[] lhs,diag,rhs,q;
        Matrix(int n) {
            lhs=new double[n]; diag=new double[n]; rhs=new double[n]; q=new double[n];
        }
        void edge(int i,double a,double b) {
            diag[i]+=a; rhs[i]-=a; diag[i+1]+=b; lhs[i+1]-=b;
        }
        double[] solve() {
            int n=q.length;
            for(int i=1;i<n;i++) {
                double f=lhs[i]/diag[i-1];
                diag[i]-=f*rhs[i-1]; q[i]-=f*q[i-1];
            }
            q[n-1]/=diag[n-1];
            for(int i=n-2;i>=0;i--) q[i]=(q[i]-rhs[i]*q[i+1])/diag[i];
            return q;
        }
    }

    /** One communication interval. All cells commit together after closure. */
    public void step(double dt,Forcing env) { advance(dt,env,null,null,null); }
    void advance(double dt,Forcing env,AnnularBody.Coupling spatial,double[] ledge,double[] visible) {
        advance(dt,env,spatial,ledge,visible,null);
    }
    void advance(double dt,Forcing env,AnnularBody.Coupling spatial,double[] ledge,double[] visible,CavitySystem.Pair[] pairs) {
        range("time step",dt,1e-5,1);
        int n=cells.length;
        double[] width=new double[n],k=new double[n],resistance=new double[n],liquidG=new double[n];
        double[] wall=new double[n],free=new double[n],film=new double[n],source=new double[n];
        double z=0;
        var shape=cavities==null?null:Cavities.geometry(cells,cavities,tin);
        var water=new Matrix(n);
        var air=env.air;
        for(int i=0;i<n;i++) {
            var a=cells[i];
            double dz=width[i]=a.volume()/tin.areaM2;
            double diff=transport.diffusion(a.b.temperatureC);
            double gap=shape==null?0:shape[i].gapHighM()-shape[i].gapLowM();
            // A cracked cross-section need not heal when its faces recontact.
            // The alternative instant reconnection is a sensitivity control.
            boolean cut=shape!=null && (cavities.law().instantRewet()?gap>0:
                    cavities.plane()[i/(n/cavities.law().bands())]==i);
            resistance[i]=diff==0 || cut ? Double.POSITIVE_INFINITY : .5*dz*dz/(diff*a.dry);
            if(cut && spatial!=null && spatial.bridgeM()>0 && diff>0) {
                double recovery=max(0,1-gap/spatial.bridgeM());
                if(recovery>0) resistance[i]=.5*dz*dz/(diff*a.dry*recovery*recovery);
            }
            if(i>0) liquidG[i]=dt/(resistance[i-1]+resistance[i]);
            water.diag[i]=a.dry;
            water.q[i]=a.b.kg(WATER);
            k[i]=conductivity(a,gap);
            double side=clamp(tin.rimM-z,0,dz);
            wall[i]=shape==null?dt*tin.perimeterM*side*tin.sideWM2K:
                    dt*shape[i].contactM2()*tin.sideWM2K;
            if(i==0) wall[i]+=dt*tin.areaM2*tin.baseWM2K/(1+.5*dz*tin.baseWM2K/k[i]);
            free[i]=shape==null?(i==n-1?tin.areaM2:0)+tin.perimeterM*(dz-side):shape[i].freeM2();
            if(ledge!=null) free[i]+=ledge[i];
            double r=ThermalProbe.radiation(air,a.b.temperatureC);
            film[i]=dt*free[i]*(air.convectionWPerM2K()+r);
            source[i]=dt*free[i]*(air.convectionWPerM2K()*air.airC()+r*air.radiantC()+air.fluxWPerM2());
            z+=dz;
        }
        for(int i=1;i<n;i++) water.edge(i-1,liquidG[i],liquidG[i]);
        double[] dryBasis=water.solve();

        // Implicit diffusion and upwind sensible enthalpy. The finite metal node
        // couples to every wetted side. Eliminate the arrow by two tridiagonal solves.
        var heat=new Matrix(n);
        var influence=new Matrix(n);
        for(int i=0;i<n;i++) {
            var a=cells[i];
            heat.diag[i]=a.heatCapacity()+wall[i]+film[i];
            heat.q[i]=a.heatCapacity()*a.b.temperatureC+source[i];
            influence.q[i]=wall[i];
        }
        for(int i=1;i<n;i++) {
            double g=dt*tin.areaM2/(.5*width[i-1]/k[i-1]+.5*width[i]/k[i]);
            double adv=liquidG[i]*(dryBasis[i-1]-dryBasis[i])*WATER.cp();
            heat.edge(i-1,g+max(0,-adv),g+max(0,adv));
        }
        System.arraycopy(heat.lhs,0,influence.lhs,0,n);
        System.arraycopy(heat.rhs,0,influence.rhs,0,n);
        System.arraycopy(heat.diag,0,influence.diag,0,n);
        double[] h=heat.solve(),link=influence.solve();
        var outside=new Boundary(air.airC(),air.convectionWPerM2K(),air.radiantC(),air.emissivity()==0?0:tin.emissivity,0,0,0);
        double hc=dt*tin.outsideM2*air.convectionWPerM2K(),hr=dt*tin.outsideM2*ThermalProbe.radiation(outside,tinC);
        double g=hc+hr+dt*env.rackWK;
        double input=hc*air.airC()+hr*air.radiantC()+dt*env.rackWK*env.rackC;
        double num=tin.capacityJK*tinC+input,den=tin.capacityJK+g;
        for(int i=0;i<n;i++) {
            num+=wall[i]*h[i]; den+=wall[i]*(1-link[i]);
        }
        double metal=range("metal",num/den,0,275);
        var next=new Cell[n];
        var ledger=new Meters(m);
        double[] matrix=pairs==null?null:cavities.onset().clone();
        ledger.heat+=input-g*metal;
        var gas=cavities==null?null:PoreFlow.move(cells,width,cavities.law(),tin.areaM2,dt,air,ledger);
        var law=new MoistureLaw(sorption);
        for(int i=0;i<n;i++) {
            var a=cells[i];
            double predicted=h[i]+link[i]*metal;
            double heatFree=source[i]-film[i]*predicted;
            ledger.heat+=heatFree; ledger.free+=heatFree; ledger.contact+=wall[i]*(metal-predicted);
            double w=dryBasis[i]*a.dry;
            double target=a.storage()+a.heatCapacity()*(predicted-a.b.temperatureC)
                    +(w-a.b.kg(WATER))*WATER.cp()*predicted;
            var b=next[i]=new Cell(a);
            law.prepare(a.b,a.volume(),a.b.temperatureC,transport);
            if(gas!=null) {
                a=new Cell(a);
                a.air=gas.air()[i]; a.vap=gas.vapor()[i]; target+=gas.heat()[i];
            }
            var mode=response(i);
            if(visible!=null && visible[i]>0 && mode.reliefPerS()==0) {
                mode=new Network(mode.nativePa(),mode.settingPa(),mode.liquidPas(),mode.slopePerK(),
                        mode.setPas(),cavities.law().openPerS()*visible[i],0);
            }
            var phase=new PoreBalance(a,law,mode,dt,air,free[i],w+a.vap,target);
            if(pairs!=null) phase.pair=pairs[i];
            else if(spatial!=null && spatial.dampingS()>0) {
                int band=i/(n/cavities.law().bands());
                if(cavities.plane()[band]==i) phase.restrict(cavities.onset()[band],spatial.dampingS()/dt);
            }
            phase.solve(b,ledger,predicted);
            if(phase.pair!=null) {
                double remaining=b.x-phase.pair.y;
                if(!(remaining>0)) throw new IllegalStateException("Exhausted pore matrix");
                matrix[i/(n/matrix.length)]=remaining;
                receive(0,-phase.pair.work);
            }
            b.b.seconds+=dt;
            Structure.limitDispersion(b.b);
            if(transport.transformations()) {
                Structure.step(b.b,Action.REST,0,dt);
                b.support=max(a.support,MaterialState.thermalGel(b.b));
            }
        }
        if(matrix!=null) cavities=new Cavities.State(cavities.law(),cavities.broken(),cavities.detached(),matrix,
                cavities.fractureJ(),cavities.plane(),cavities.throughAirKg(),cavities.throughVaporKg(),cavities.interfaceJ());
        var updated=cavities==null?null:Cavities.advance(next,cavities,tin,network,gas);
        var balance=account(next,metal,ledger,updated);
        if(!(abs(balance.massErrorKg())<1e-10 && abs(balance.energyErrorJ())<1e-5))
            throw new IllegalStateException("Cellular ledger "+balance);
        cells=next; tinC=metal; time+=dt; m=ledger; cavities=updated;
    }

    Balance totals() { return account(cells,tinC,m,cavities); }
    /** GCS1 checkpoint, including all admission, material and boundary-flow history. */
    public byte[] save() {
        var elements=Arrays.stream(cells).map(c->SlabWire.pack(c,initialParameters))
                .toArray(SlabWire.Element[]::new);
        return KitchenWire.encode(new SlabWire.Frame(tin,network,transport,sorption,initialParameters,
                time,tinC,totals(),elements,cavities==null ? new Cavities.State[0] : new Cavities.State[]{cavities}),
                SlabWire.MAGIC);
    }
    private CellularSlab(SlabWire.Frame f) {
        tin=f.tin(); network=f.network(); transport=f.transport(); sorption=f.sorption();
        initialParameters=f.parameters();
        initialKg=f.balance().initialKg(); initialJ=f.balance().initialJ();
        time=range("simulation time",f.seconds(),0,1e12);
        tinC=range("tin temperature",f.tinC(),0,275);
        cells=SlabWire.cells(f);
        if(f.structure().length>1) throw new IllegalArgumentException("Unexpected second cavity state");
        if(f.structure().length==1) {
            if(network.reliefPerS!=0 || network.exchangePerS!=0)
                throw new IllegalArgumentException("Connected gas cannot have parallel vents");
            cavities=f.structure()[0];
            cavities.validate(cells.length);
        }
        SlabWire.mechanics(cells,network,cavities);
        m=SlabWire.meters(f.balance());
        if(!f.balance().equals(totals())) throw new IllegalArgumentException("Inconsistent column inventory");
    }
    public static CellularSlab restore(byte[] data) {
        var result=new CellularSlab(KitchenWire.decode(data,SlabWire.Frame.class,SlabWire.MAGIC));
        if(!Arrays.equals(data,result.save())) throw new IllegalArgumentException("Noncanonical column");
        return result;
    }
}
