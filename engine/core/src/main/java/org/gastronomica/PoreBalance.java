package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.MoistureLaw.*;

/** One deformable air/water control volume. No independent source of steam.
 * The two scalar roots close the water inventory and the first law, respectively. */
final class PoreBalance {
    static final double RA=287.05, CA=1006, K0=273.15;

    static final class Cell {
        Batch b;
        final double ref, dry;
        double air,vap,x,p=ATM,activity,support,stress,elastic;
        Cell(Batch material,double ref) {
            b=material; this.ref=ref; dry=b.massKg()-b.kg(WATER);
        }
        // The original dry inventory is stored directly. Recomputing it after
        // water transport by subtracting two rounded masses can lose a bit.
        Cell(Batch material,double ref,double dry) {
            b=material; this.ref=ref; this.dry=dry;
        }
        Cell(Cell old) {
            b=old.b.copy(); ref=old.ref; dry=old.dry;
            air=old.air; vap=old.vap; x=old.x; p=old.p; activity=old.activity;
            support=old.support; stress=old.stress; elastic=old.elastic;
        }
        double volume() {
            double w=b.kg(WATER),protein=b.kg(PROTEIN),fat=b.kg(FAT);
            return ref*x+w/997+protein/1330+fat/925+(dry-protein-fat)/1550;
        }
        double heatCapacity() {
            return b.heatCapacity()+(CA-RA)*air+(1735-RV)*vap;
        }
        double storage() {
            return b.enthalpy()+gasEnergy(b.temperatureC,air,vap)+elastic;
        }
        double mass() { return b.massKg()+air+vap; }
    }
    static double gasEnergy(double c,double a,double v) {
        return a*(CA*c-RA*(c+K0))+v*(vaporH(c)-RV*(c+K0));
    }

    static void initialise(Cell s, double ratio, MoistureLaw law,Transport transport) {
        s.x=ratio;
        var b=s.b;
        double w=b.kg(WATER),c=b.temperatureC,k=c+K0;
        law.prepare(b,s.volume(),c,transport);
        double lo=0, hi=w;
        // Entrained gas is specified independently. Its humidity draws on the admitted water.
        for(int i=0;i<64;i++) {
            double mid=(lo+hi)*.5;
            law.evaluate(w-mid,c);
            if(mid*RV*k > law.pressure*s.x*s.ref) hi=mid; else lo=mid;
        }
        s.vap=(lo+hi)*.5;
        b.setKg(WATER,w-s.vap);
        law.evaluate(b.kg(WATER),c);
        s.air=(ATM-law.pressure)*s.x*s.ref/(RA*k);
        if(!(s.air>0)) throw new IllegalArgumentException("No dry air at initial pressure");
        s.activity=law.activity; s.support=MaterialState.thermalGel(b);
    }

    private final Cell old;
    private final MoistureLaw law;
    private final double target,water,spring,stiff,slip,diff,film,outerAir,outerVap,ambientC;
    private double x,pressure,liquid,a,v,aFlow,vFlow,surface,stress,elastic,loss,gain;

    PoreBalance(Cell old,MoistureLaw law,CellularSlab.Network network,double dt,Boundary exterior,
                double freeArea,double water,double target) {
        this.old=old; this.law=law; this.target=target; this.water=water;
        spring=network.modulus(old.support);
        stiff=spring+network.viscosity(old.b.temperatureC,old.support)/dt;
        slip=dt*network.reliefPerS(); diff=dt*network.exchangePerS();
        film=dt*freeArea*exterior.transferMPerS();
        outerVap=exterior.vaporPa(); outerAir=ATM-outerVap; ambientC=exterior.airC();
    }

    /** Pressure-driven upstream gas plus diffusive partial-pressure exchange.
     * The sum of both constituent fluxes, expressed as nRT, is
     * (slip+diff)*gasVolume*(p-ATM). Film exchange bypasses the pocket. */
    CavitySystem.Pair pair;
    private double onset,drag;
    void restrict(double opening,double ratio) { onset=opening; drag=spring*ratio; }
    static double apertureIncrement(double before,double after,double onset) {
        return max(0,after-onset)-max(0,before-onset);
    }
    private double extra(double dilation) { return drag*apertureIncrement(old.x,dilation,onset); }
    private void equilibrate(double c) {
        double k=c+K0;
        double airRT=old.air*RA*k/old.ref;
        double scale=old.ref/(RV*k), waterFilm=film/(RV*k);
        // Resolve a dilation increment directly. A stiff dashpot amplifies
        // rounding if the change is obtained by subtracting two large volumes.
        double lo=max(-old.x,-(ATM+old.stress)/stiff);
        if(pair!=null) lo=-old.x;
        // A trial temperature can demand much more vapour volume than the
        // energy-conserving root. Bracket the inner solve independently.
        double hi=lo+101;
        while(ATM+old.stress+stiff*hi < 7.e6 && hi < 1.e7) hi*=2;
        double u=clamp(0.,nextUp(lo),hi);
        for(int step=0;step<90;step++) {
            x=old.x+u;
            pressure=ATM+old.stress+stiff*u;
            double tangent=stiff;
            if(pair!=null) {
                pressure=ATM+pair.solve(u,old.stress,stiff);
                tangent=pair.tangent(stiff);
                if(pressure<=0) { lo=u; u=.5*(lo+hi); continue; }
            }
            if(drag>0) {
                pressure+=extra(x);
                if(x>onset) tangent+=drag;
                if(pressure<=0) { lo=u; u=.5*(lo+hi); continue; }
            }
            double excess=pressure-ATM;
            double d=1+diff+slip*max(0,excess)/pressure;
            double pa=(airRT/x+diff*outerAir-slip*min(0,excess)*outerAir/ATM)/d;
            double pv=pressure-pa;
            double total=pressure+(slip+diff)*excess;
            liquid=water-scale*(x*total-airRT)-waterFilm*(pv-outerVap);
            law.evaluate(max(0,liquid),c);
            double residual=pv-law.pressure;
            if(abs(residual)<2e-8 || nextUp(lo)>=hi) {
                if(!(liquid>=0 && pv>=0 && pa>0 && abs(residual)<.0001 && x>0))
                    throw new IllegalStateException("Incompatible pore state at "+c+" C");
                a=pa*old.ref*x/(RA*k);
                v=pv*scale*x;
                double gas=old.ref*x/k;
                // Meter the two paths directly, so even a sealed case has exact zero flow.
                double y=excess>0 ? pa/pressure : outerAir/ATM;
                aFlow=gas*(diff*(pa-outerAir)+slip*excess*y)/RA;
                vFlow=gas*(diff*(pv-outerVap)+slip*excess*(1-y))/RV;
                surface=waterFilm*(pv-outerVap);
                return;
            }
            if(residual>0) hi=u; else lo=u;
            double da=(-airRT/(x*x)-slip*tangent*(excess>0 ? pa*ATM/(pressure*pressure):outerAir/ATM))/d;
            double derivative=tangent-da;
            double lost=scale*(total+x*tangent*(1+slip+diff))+waterFilm*derivative;
            double next=u-residual/(derivative+(liquid>0?law.dpdw*lost:0));
            if(!(next>lo && next<hi) || next==u || step>24) next=.5*(lo+hi);
            u=next;
        }
        throw new IllegalStateException("Pore mass root did not converge");
    }
    private double outgoing(double c) {
        loss=max(0,aFlow)*CA*c+(max(0,vFlow)+max(0,surface))*vaporH(c);
        return loss;
    }
    private double incoming() {
        gain=max(0,-aFlow)*CA*ambientC+(max(0,-vFlow)+max(0,-surface))*vaporH(ambientC);
        return gain;
    }
    private double energyError(double c) {
        equilibrate(c);
        double dv=(x-old.x)*old.ref;
        double surfaceWork=0;
        if(pair!=null) {
            surfaceWork=pair.cost();
            stress=old.stress+spring*pair.dz;
            elastic=old.elastic+.5*(old.stress+stress)*pair.dz*old.ref;
            return (old.b.dryCapacity()+liquid*WATER.cp())*c+gasEnergy(c,a,v)+elastic+surfaceWork
                    +ATM*dv+outgoing(c)-incoming()-target;
        }
        stress=old.stress+spring*(x-old.x);
        elastic=old.elastic+.5*(old.stress+stress)*dv;
        loss=max(0,aFlow)*CA*c+(max(0,vFlow)+max(0,surface))*vaporH(c);
        gain=max(0,-aFlow)*CA*ambientC+(max(0,-vFlow)+max(0,-surface))*vaporH(ambientC);
        return (old.b.dryCapacity()+liquid*WATER.cp())*c+gasEnergy(c,a,v)+elastic
                +ATM*dv+loss-gain-target;
    }

    void solve(Cell next,CellularSlab.Meters m,double predictor) {
        double lo=.01,hi=275,t=clamp(predictor,lo,hi);
        double slope=old.heatCapacity(),previous=0,prior=0;
        for(int i=0;i<86;i++) {
            double error=energyError(t);
            if(error>0) hi=t; else lo=t;
            if(abs(error)<2e-11 || (nextUp(lo)>=hi && abs(error)<2e-9)) {
                if(!(x>0 && x<100)) throw new IllegalStateException("Void dilation outside domain: "+x);
                double dv=old.ref*(x-old.x);
                next.b.temperatureC=next.b.surfaceC=t;
                next.b.setKg(WATER,liquid);
                next.activity=law.activity;
                next.air=a; next.vap=v; next.p=pressure;
                next.stress=stress; next.elastic=elastic; next.x=x;
                m.outAir+=max(0,aFlow); m.inAir+=max(0,-aFlow);
                m.outV+=max(0,vFlow)+max(0,surface); m.inV+=max(0,-vFlow)+max(0,-surface);
                m.surfaceOut+=max(0,surface); m.surfaceIn+=max(0,-surface);
                m.evap+=max(0,water-old.vap-liquid); m.cond+=max(0,old.vap+liquid-water);
                m.work+=ATM*dv; m.loss+=loss; m.gain+=gain;
                if(pair!=null) {
                    double z=pair.dz,d=pair.y-pair.y0;
                    m.diss+=old.ref*((stiff-spring)*z*z+pair.loss*d*d);
                    m.numeric+=.5*old.ref*(spring*z*z+pair.k*d*d);
                } else m.diss+=(stiff-spring)*(x-old.x)*dv;
                if(drag>0) m.diss+=extra(x)*dv;
                if(pair==null) m.numeric+=.5*spring*(x-old.x)*dv;
                if(!(abs(a+aFlow-old.air)<1e-13 && abs(v+liquid+vFlow+surface-water)<1e-13 &&
                        next.elastic>=-1e-10 && next.p>0 && next.air>=0 && next.vap>=0 &&
                        abs(next.mass()-old.mass()-water+old.b.kg(WATER)+old.vap+
                        aFlow+vFlow+surface)<1e-12)) throw new IllegalStateException("Cell inventory");
                return;
            }
            if(i!=0 && t!=previous) slope=(error-prior)/(t-previous);
            double n=t-error/slope;
            previous=t; prior=error;
            if(!(n>lo && n<hi) || i>18) n=(lo+hi)*.5;
            if(n==t) throw new IllegalStateException("Energy root outside domain at "+t+" C, error "+error+" J");
            t=n;
        }
        throw new IllegalStateException("Energy solve failed");
    }
}
