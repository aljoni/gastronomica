package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.CellularSlab.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.PoreBalance.*;

/** Closed record schema for a local research checkpoint. Each live cell retains
 * its material inventory, exact reference masses and lengths, and gas history. */
final class SlabWire {
    private SlabWire() {}
    static final int MAGIC=0x47435331; // GCS1
    record Element(byte[] reference,double tempC,double surfaceC,double waterKg,double ref,double dry,
                   double air,double vap,double x,double p,double activity,double support,double stress,double elastic) {}
    record Frame(Vessel tin,Network network,Transport transport,MoistureMaterial sorption,Parameters parameters,
                 double seconds,double tinC,Balance balance,Element[] elements,Cavities.State[] structure) {}

    static Element pack(Cell s,Parameters p) {
        // GAST validates bulk-water ledgers and imposes a bulk boiling limit.
        // Use a zero-temperature reference frame holding the admission ledger.
        // Actual transported water and both current temperatures travel separately.
        var b=PorousFood.reference(s.b);
        b.setKg(WATER,max(0,b.ledger().residualKg(s.dry)));
        return new Element(Checkpoint.save(p,List.of(),b),s.b.temperatureC,s.b.surfaceC,s.b.kg(WATER),
                s.ref,s.dry,s.air,s.vap,s.x,s.p,s.activity,s.support,s.stress,s.elastic);
    }
    static Cell[] cells(Frame f) {
        int n=f.elements.length;
        if(n<2 || n>512 || f.sorption.permeabilityM2()!=0)
            throw new IllegalArgumentException("Unsupported column state");
        var result=new Cell[n];
        for(int i=0;i<n;i++) {
            var e=f.elements[i];
            var decoded=Checkpoint.read(e.reference,List.of());
            var b=decoded.batch();
            if(!f.parameters.equals(decoded.parameters()) || b.temperatureC!=0 || b.surfaceC!=0 ||
                    b.iceKg!=0 || b.kg(CO2)!=0 || b.kg(ETHANOL)!=0 || b.yeastKg!=0 ||
                    b.seconds+1e-8<f.seconds || e.tempC!=e.surfaceC || e.dry<=0 || e.ref<=0 ||
                    abs((b.massKg()-b.kg(WATER))-e.dry)>max(1e-16,b.inputKg*1e-10))
                throw new IllegalArgumentException("Incompatible material frame");
            b.temperatureC=range("material temperature",e.tempC,.01,275);
            b.surfaceC=e.surfaceC;
            b.setKg(WATER,range("water",e.waterKg,0,1e6));
            var s=result[i]=new Cell(b,e.ref,e.dry);
            s.air=range("dry air",e.air,Double.MIN_VALUE,1e6);
            s.vap=range("steam",e.vap,0,1e6);
            s.x=range("dilation",e.x,Double.MIN_VALUE,nextDown(100.));
            s.p=range("pressure",e.p,Double.MIN_VALUE,Double.MAX_VALUE);
            s.activity=range("water activity",e.activity,0,1);
            s.support=range("setting",e.support,0,1);
            s.stress=e.stress;
            s.elastic=range("elastic energy",e.elastic,-1e-10,Double.MAX_VALUE);
            double pv=s.p*s.x*s.ref,nrt=(s.air*RA+s.vap*MoistureLaw.RV)*(s.b.temperatureC+K0);
            if(!(pv>0 && abs(pv-nrt)<=1e-10*pv)) throw new IllegalArgumentException("Pore gas balance");
        }
        return result;
    }
    // New stress-free springs may increase the tangent. Cauchy-Schwarz
    // therefore gives a lower bound, not a single-spring equality. Cleavage
    // rescales the stress, so use the post-release modulus at each site.
    static void mechanics(Cell[] cells,Network law,Cavities.State state) {
        for(int i=0;i<cells.length;i++) {
            var s=cells[i];
            var mode=state==null?law:Cavities.response(state,cells.length,i,law);
            double minimum=s.ref*s.stress*s.stress/(2*mode.modulus(s.support));
            if(!(s.elastic+1e-11>=minimum)) throw new IllegalArgumentException("Stress exceeds elastic budget");
        }
    }
    static Meters meters(Balance b) {
        var m=new Meters();
        m.outAir=b.outAirKg(); m.inAir=b.inAirKg(); m.outV=b.outVaporKg(); m.inV=b.inVaporKg();
        m.evap=b.evaporatedKg(); m.cond=b.condensedKg(); m.loss=b.outJ(); m.gain=b.inJ();
        m.diss=b.dissipationJ(); m.numeric=b.endpointDefectJ(); m.work=b.atmosphereJ();
        m.heat=b.heatJ(); m.surfaceIn=b.surfaceInKg(); m.surfaceOut=b.surfaceOutKg();
        m.contact=b.tinToFoodJ(); m.free=b.freeHeatJ();
        for(double v:new double[]{m.outAir,m.inAir,m.outV,m.inV,m.evap,m.cond,m.loss,m.gain,m.diss,
                m.numeric,m.surfaceIn,m.surfaceOut})
            if(v<0) throw new IllegalArgumentException("Negative cumulative traffic");
        if(m.surfaceOut>m.outV+1e-12 || m.surfaceIn>m.inV+1e-12 || b.initialKg()<=0 ||
                abs(b.massErrorKg())>=1e-10 || abs(b.energyErrorJ())>=1e-5)
            throw new IllegalArgumentException("Invalid column meters");
        return m;
    }
}
