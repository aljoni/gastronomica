package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.CellularSlab.*;
import static java.lang.StrictMath.*;

class CellularSlabTest {
    private static final double AREA=.003, GAS=.04, P0=101325;
    private static final Transport PASSIVE=new Transport(0,0,.46,false);
    private static final Network SEALED=new Network(3200,0,190,0,0,0,0);
    private static final Vessel ISOLATED=new Vessel(AREA,0,0,20,0,0,0,0);
    private static final Forcing QUIET=new Forcing(Boundary.insulated(),20,0);

    private static Mixture matrix() {
        var book=Ingredients.builtIn();
        return new Mixture().add(book.get("flour"),.01,20).add(book.get("egg"),.012,20)
                .add(book.get("water"),.018,20);
    }
    private static CellularSlab passive(Vessel v,double tinC) {
        return new CellularSlab(matrix(),v,tinC,8,GAS,SEALED,PASSIVE,MoistureMaterial.defaults());
    }
    private static Forcing flux(double q) {
        return new Forcing(new Boundary(20,0,20,0,0,0,q),20,0);
    }
    private static void gasLaw(Layer l) {
        double nR=287.05*l.airKg()+461.5*l.vaporKg();
        assertEquals(nR*(273.15+l.c()),l.pressurePa()*l.gasM3(),1e-12);
    }
    private static double water(Reading r) {
        return r.layers().stream().mapToDouble(l->l.waterKg()+l.vaporKg()).sum();
    }
    private static double gas(Reading r) {
        return r.layers().stream().mapToDouble(Layer::gasM3).sum();
    }

    // Reconstruct gas internal energy from enthalpy minus measured pV.
    private static double storage(Reading r,Vessel vessel) {
        double joules=vessel.capacityJK()*r.tinC();
        for(var l:r.layers()) {
            double h=1006*l.c()*l.airKg()+(2674400+1735*(l.c()-100))*l.vaporKg();
            joules+=l.enthalpyJ()+l.elasticJ()+h-l.pressurePa()*l.gasM3();
        }
        return joules;
    }

    @Test void initialHumidityComesFromTheSuppliedWaterAndOnlyDryAirAddsMass() {
        var source=matrix();
        var saved=source.save();
        var body=new CellularSlab(source,ISOLATED,20,8,GAS,SEALED,PASSIVE,MoistureMaterial.defaults());
        var start=body.read();
        double air=0,vapor=0;
        for(var l:start.layers()) {
            gasLaw(l);
            assertEquals(P0,l.pressurePa());
            assertTrue(l.vaporKg()>0 && l.airKg()>0);
            air+=l.airKg();
            vapor+=l.vaporKg();
        }
        var supplied=source.observe();
        double condensed=BatterColumn.condensedM3(supplied);
        assertEquals(condensed*GAS/(1-GAS),gas(start),1e-18);
        assertEquals(condensed+gas(start)-vapor/997,AREA*start.layers().getLast().highM(),1e-18);
        assertEquals(supplied.kg(Component.WATER),water(start),1e-15);
        assertEquals(supplied.massKg()+air,start.balance().storedKg(),1e-15);
        body.step(.5,flux(850));
        assertArrayEquals(saved,source.save());
    }

    @Test void passiveInsulatedUniformEquilibriumHasNoDriftOrArtificialFlows() {
        var body=passive(ISOLATED,20);
        var before=body.read();
        for(int i=0;i<200;i++) body.step(.5,QUIET);
        var r=body.read();
        assertEquals(100,r.seconds());
        assertEquals(gas(before),gas(r),1e-16);
        for(var l:r.layers()) {
            assertEquals(20,l.c(),1e-9);
            assertEquals(P0,l.pressurePa(),1e-7);
            gasLaw(l);
        }
        var b=r.balance();
        assertEquals(0,b.inJ()+b.outJ());
        assertEquals(0,b.inAirKg()+b.outAirKg()+b.inVaporKg()+b.outVaporKg());
        assertEquals(0,b.heatJ());
        assertEquals(0,b.massErrorKg(),1e-14);
        assertEquals(0,b.energyErrorJ(),1e-8);
    }

    @Test void unloadedRackResponseFollowsBackwardEulerAndConvergesToTheExponential() {
        var forcing=new Forcing(Boundary.insulated(),120,2);
        double previous=Double.POSITIVE_INFINITY;
        for(double dt:new double[]{1,.5,.25,.125}) {
            var body=passive(ISOLATED,20);
            int steps=(int)(10/dt);
            for(int i=0;i<steps;i++) body.step(dt,forcing);
            var r=body.read();
            assertEquals(120-100*pow(1+dt/10,-steps),r.tinC(),1e-10);
            assertEquals(20*(r.tinC()-20),r.balance().heatJ(),1e-9);
            assertEquals(0,r.balance().tinToFoodJ());
            double error=abs(120-100*exp(-1)-r.tinC());
            assertTrue(error<.53*previous);
            previous=error;
        }
    }

    @Test void finiteHotMetalSuppliesTheSampleWithoutExternalHeatingOrGasExchange() {
        var vessel=new Vessel(AREA,.18,.02,20,200,40,.008,.85);
        var body=passive(vessel,140);
        var start=body.read();
        for(int i=0;i<160;i++) body.step(.25,QUIET);
        var r=body.read();
        var b=r.balance();
        assertTrue(r.tinC()>20 && r.tinC()<140);
        assertTrue(r.layers().getFirst().c()>r.layers().getLast().c());
        assertEquals((140-r.tinC())*20,b.tinToFoodJ(),1e-8);
        assertEquals(0,b.heatJ());
        assertEquals(water(start),water(r),1e-14);
        assertTrue(b.evaporatedKg()>0);
        assertEquals(0,b.inAirKg()+b.outAirKg()+b.inVaporKg()+b.outVaporKg());
        assertEquals(b.initialJ(),b.storageJ()+b.atmosphereJ(),1e-7);
        double work=P0*(gas(r)-gas(start));
        assertEquals(work,b.atmosphereJ(),1e-11);
        assertEquals(storage(start,vessel),storage(r,vessel)+work,1e-7);
    }

    @Test void pressureWorkSplitsIntoAtmosphericElasticViscousAndTimeDiscretisationTerms() {
        var body=passive(ISOLATED,20);
        var before=body.read();
        double reference=BatterColumn.condensedM3(matrix().observe())/8;
        double total=0,elastic=0,loss=0,defect=0;
        double dt=.5;
        for(int s=0;s<40;s++) {
            body.step(dt,flux(5000));
            var after=body.read();
            for(int i=0;i<8;i++) {
                var a=before.layers().get(i);
                var b=after.layers().get(i);
                gasLaw(b);
                double dv=b.gasM3()-a.gasM3();
                assertEquals(3200*dv/reference,b.stressPa()-a.stressPa(),1e-8);
                assertEquals(P0+b.stressPa()+190*dv/(reference*dt),b.pressurePa(),1e-7);
                elastic+=.5*(a.stressPa()+b.stressPa())*dv;
                loss+=190*dv*dv/(reference*dt);
                defect+=1600*dv*dv/reference;
                total+=b.pressurePa()*dv;
            }
            before=after;
        }
        var b=before.balance();
        assertTrue(elastic>0 && loss>0 && defect>0);
        assertEquals(elastic,b.springJ(),1e-13);
        assertEquals(loss,b.dissipationJ(),1e-13);
        assertEquals(defect,b.endpointDefectJ(),1e-13);
        assertEquals(total,b.atmosphereJ()+elastic+loss+defect,1e-11);
        assertEquals(AREA*5000*dt*40,b.heatJ(),1e-10);
        assertEquals(0,b.energyErrorJ(),1e-7);
    }

    @Test void freeFluxSeesOnlyTheTopAndTheSideAboveTheRim() {
        var body=passive(new Vessel(AREA,.18,.005,20,0,0,0,0),20);
        double exposed=body.read().layers().getLast().highM()-.005;
        assertTrue(exposed>0);
        body.step(.25,flux(3200));
        var b=body.read().balance();
        assertEquals(3200*.25*(AREA+exposed*.18),b.freeHeatJ(),1e-11);
        assertEquals(b.freeHeatJ(),b.heatJ());
        assertEquals(0,b.tinToFoodJ());
    }

    @Test void signedFilmExchangeCarriesUpstreamEnthalpyWithoutDryAirTransfer() {
        for(double ambient:new double[]{0,6000}) {
            var body=passive(ISOLATED,20);
            var start=body.read();
            body.step(.5,new Forcing(Boundary.air(45,0,0,.01,ambient),20,0));
            var r=body.read();
            var b=r.balance();
            var top=r.layers().getLast();
            double pv=461.5*(273.15+top.c())*top.vaporKg()/top.gasM3();
            double flow=.5*AREA*.01*(pv-ambient)/(461.5*(273.15+top.c()));
            assertTrue(ambient==0 ? flow>0 : flow<0);
            assertEquals(flow,b.surfaceOutKg()-b.surfaceInKg(),1e-15);
            assertEquals(flow,b.outVaporKg()-b.inVaporKg(),1e-15);
            assertEquals(flow,water(start)-water(r),1e-14);
            assertEquals(0,b.inAirKg()+b.outAirKg());
            double upstream=flow>0 ? top.c():45;
            assertEquals(flow*(2674400+1735*(upstream-100)),b.outJ()-b.inJ(),1e-9);
            assertEquals(0,b.energyErrorJ(),1e-8);
        }
    }

    @Test void branchesCopyThermalAndStructuralMemoryAndCanDivergeWithoutAliasing() {
        var body=new CellularSlab(matrix(),new Vessel(AREA,.2,.03,20,100,25,.008,.85),
                200,8,GAS,new Network(20,15000,5,.016,1500,50,.01),
                Transport.defaults(),MoistureMaterial.defaults());
        var hot=new Forcing(Boundary.air(200,12,.9,.012,1200),200,.14);
        for(int i=0;i<960;i++) body.step(.25,hot);
        var checkpoint=body.read();
        assertTrue(checkpoint.layers().stream().anyMatch(l->l.support()>0));
        assertTrue(checkpoint.balance().outVaporKg()>0 && checkpoint.balance().inAirKg()>0);
        assertThrows(UnsupportedOperationException.class,checkpoint.layers()::clear);
        var copy=body.branch();
        body.step(.25,hot);
        assertEquals(checkpoint,copy.read());
        copy.step(.25,hot);
        assertEquals(body.read(),copy.read());
        body.step(.25,hot);
        copy.step(.25,QUIET);
        assertNotEquals(body.read().tinC(),copy.read().tinC());
        for(var state:new Reading[]{body.read(),copy.read()}) {
            var b=state.balance();
            assertEquals(water(checkpoint)+checkpoint.balance().outVaporKg()-checkpoint.balance().inVaporKg(),
                    water(state)+b.outVaporKg()-b.inVaporKg(),1e-13);
            assertEquals(0,b.massErrorKg(),1e-13);
            assertEquals(0,b.energyErrorJ(),1e-7);
        }
    }

    @Test void unsupportedProjectionsCannotMutateTheStartingMixture() {
        var book=Ingredients.builtIn();
        for(var source:new Mixture[]{new Mixture().add(book.get("water"),.02,20),
                matrix().add(book.get("yeast"),.001,20),new Mixture().add(book.get("egg"),.01,-10)}) {
            var original=source.save();
            assertThrows(IllegalArgumentException.class,()->new CellularSlab(source,ISOLATED,20,8,GAS,
                    SEALED,PASSIVE,MoistureMaterial.defaults()));
            assertArrayEquals(original,source.save());
        }
        assertThrows(IllegalArgumentException.class,()->new CellularSlab(matrix(),ISOLATED,20,8,GAS,
                SEALED,PASSIVE,MoistureMaterial.muscle()));
        assertThrows(IllegalArgumentException.class,()->new CellularSlab(matrix(),ISOLATED,20,8,0,
                SEALED,PASSIVE,MoistureMaterial.defaults()));
    }

    @Test void invalidStepAndOutOfDomainHeatingLeaveEvenHiddenContinuationStateIntact() {
        // A thin matrix with a thermal impulse beyond the model domain.
        var body=passive(new Vessel(.4,0,0,20,0,0,0,0),20);
        body.step(.1,flux(100));
        var before=body.read();
        var control=body.branch();
        assertThrows(IllegalArgumentException.class,()->body.step(Double.NaN,QUIET));
        assertThrows(IllegalStateException.class,()->body.step(1,flux(100000)));
        assertEquals(before,body.read());
        body.step(.1,flux(100));
        control.step(.1,flux(100));
        assertEquals(control.read(),body.read());
    }

    @Test void stiffShortStepKeepsTheSmallDisplacementResolvable() {
        var net=new Network(2000,20000,1e7,.045,1e7,1,.01);
        var v=new Vessel(.0032,.2,.03,35,200,100,.006,.7);
        var air=new Forcing(Boundary.air(220,15,.9,0,1800),220,4);
        for(double c:new double[]{1,20,50}) {
            var book=Ingredients.builtIn();
            var src=new Mixture().add(book.get("flour"),.01,c).add(book.get("egg"),.014,c)
                    .add(book.get("milk"),.016,c);
            var s=new CellularSlab(src,v,220,8,.6,net,Transport.defaults(),MoistureMaterial.defaults());
            for(int k=0;k<20;k++) s.step(1e-5,air);
            var r=s.read();
            assertTrue(r.layers().getFirst().c()>c);
            r.layers().forEach(CellularSlabTest::gasLaw);
            assertEquals(0,r.balance().energyErrorJ(),1e-8);
            assertEquals(0,r.balance().massErrorKg(),1e-14);
        }
    }

    @Test void eachVentTransportsUpstreamCompositionInBothDirections() {
        // The first cooling stimulus gave no reversal. Diffusive dry-air
        // ingress can maintain positive pressure even as the matrix cools.
        assertFalse(checkVent(10,200));
        assertTrue(checkVent(5,1200));
    }

    private boolean checkVent(double cold,double conductance) {
        var s=new CellularSlab(matrix(),ISOLATED,20,8,GAS,new Network(3200,0,190,0,0,3,.02),
                PASSIVE,MoistureMaterial.defaults());
        double dt=.5;
        boolean inflow=false,outflow=false;
        for(int j=0;j<80;j++) {
            var old=s.read().layers();
            s.step(dt,j<35?flux(5000):new Forcing(Boundary.contact(cold,conductance),20,0));
            var current=s.read().layers();
            for(int i=0;i<old.size();i++) {
                var a=old.get(i);
                var b=current.get(i);
                double t=b.c()+273.15;
                double v=b.gasM3();
                double pa=b.airKg()*287.05*t/v;
                double dp=b.pressurePa()-P0;
                double y=dp>0?pa/b.pressurePa():1; // dry exterior
                double air=dt*v*(.02*(pa-P0)+3*dp*y)/(287.05*t);
                double steam=dt*v*(.02*(b.pressurePa()-pa)+3*dp*(1-y))/(461.5*t);
                assertEquals(a.airKg()-b.airKg(),air,1e-16);
                assertEquals(a.waterKg()+a.vaporKg()-b.waterKg()-b.vaporKg(),steam,1e-16);
                inflow|=dp<-.1;
                outflow|=dp>.1;
            }
        }
        assertTrue(outflow);
        return inflow;
    }
}
