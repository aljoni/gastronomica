package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;

/**
 * Thermodynamic limit experiment. A pocket of dry air shares heat and vapour
 * with a finite pure-water supply at ambient liquid pressure. A frictionless
 * piston works against atmosphere and an optional linear spring. The alternate
 * rigid chamber allows a quasi-static isothermal discharge. No food wall law.
 */
public final class BatterPocket {
    public record Reading(double tempC,double airKg,double waterKg,double vaporKg,
                          double gasM3,double pressurePa,double fluidJ,double atmosphereJ,
                          double elasticJ,double heatJ,double outAirKg,double outVaporKg,
                          double outJ,double massResidualKg,double energyResidualJ) {
        public double liquidKg() { return waterKg-vaporKg; }
    }
    private static final double P=101325, RA=287.05, RV=461.5;
    private final double spring, gas0, initialKg, initialJ;
    private final boolean rigid;
    private Reading now;

    /** Liquid supply includes the initial water vapour. All temperatures in °C. */
    public BatterPocket(double tempC,double gasM3,double waterKg,boolean rigid,double stiffnessPa) {
        gas0=range("initial gas m3",gasM3,1e-10,.1);
        spring=range("pressure per unit fractional change",stiffnessPa,0,1e8);
        if (rigid && spring!=0) throw new IllegalArgumentException("Rigid chamber has no spring");
        this.rigid=rigid;
        range("total water",waterKg,0,1);
        double k=range("initial C",tempC,1,95)+273.15;
        double vapor=min(waterKg,Thermal.saturationPa(tempC)*gas0/(RV*k));
        double air=(P*gas0-vapor*RV*k)/(RA*k);
        initialKg=waterKg+air;
        initialJ=fluid(tempC,air,waterKg,vapor);
        now=state(tempC,air,waterKg,0,0,0,0);
    }
    private static double fluid(double c,double air,double water,double vapor) {
        // Liquid at constant pressure contributes enthalpy. Gas contributes U = H - pV.
        return (water-vapor)*Thermal.WATER_CP*c+air*(1006*c-RA*(c+273.15))
                +vapor*(MoistureLaw.vaporH(c)-RV*(c+273.15));
    }
    // Solve (P + K(x-1) - p_v) x = constant, x = V/V0. Positive root only.
    private double ratio(double partial,double constant) {
        if (rigid) return 1;
        double b=P-partial-spring;
        if (spring==0) return constant/b;
        double d=sqrt(b*b+4*spring*constant);
        return b>=0?2*constant/(b+d):(d-b)/(2*spring);
    }

    private Reading state(double c,double air,double water,double q,double outA,double outV,double outJ) {
        double k=c+273.15;
        double sat=Thermal.saturationPa(c);
        double x=ratio(sat,air*RA*k/gas0);
        double vapor=sat*x*gas0/(RV*k);
        if (vapor>=water) {
            vapor=water;
            x=ratio(0,(air*RA+vapor*RV)*k/gas0);
        }
        double v=x*gas0, pa=(air*RA+vapor*RV)*k/v;
        double u=fluid(c,air,water,vapor);
        double work=P*(v-gas0), stored=.5*spring*gas0*(x-1)*(x-1);
        return new Reading(c,air,water,vapor,v,pa,u,work,stored,q,outA,outV,outJ,
                initialKg-air-water-outA-outV,initialJ+q-u-work-stored-outJ);
    }
    public Reading read() { return now; }

    /** Backward Euler with constant external conductance. No heat is delivered
     * once the reservoir is reached. Reversible condensation on cooling. */
    public void step(double seconds,double reservoirC,double conductanceWK) {
        range("reservoir C",reservoirC,1,95);
        double g=range("step",seconds,1e-6,300)*range("conductance",conductanceWK,0,100);
        if(g==0 || reservoirC==now.tempC) return;
        double lo=min(now.tempC,reservoirC),hi=max(now.tempC,reservoirC);
        Reading trial=now;
        for(int i=0;i<60;i++) {
            double c=.5*(lo+hi);
            trial=state(c,now.airKg,now.waterKg,now.heatJ+g*(reservoirC-c),
                    now.outAirKg,now.outVaporKg,now.outJ);
            if(trial.energyResidualJ>0) lo=c; else hi=c;
        }
        if (!(abs(trial.energyResidualJ)<1e-8+1e-12*abs(initialJ)))
            throw new IllegalStateException("Energy root unresolved");
        now=trial;
    }

    /** Discharge to ambient at fixed temperature and volume. Saturated vapour
     * is replaced as it exits. Reject water exhaustion or reverse flow. */
    public void discharge() {
        if (!rigid || now.pressurePa<=P+1e-8 || now.liquidKg()<=0)
            throw new IllegalStateException("Needs saturated rigid chamber with excess pressure");
        double air=(P-Thermal.saturationPa(now.tempC))*gas0/(RA*(now.tempC+273.15));
        double outA=now.airKg-air, outV=now.vaporKg*log(now.airKg/air);
        if (!(outV<now.liquidKg())) throw new IllegalStateException("Insufficient water for saturated vent");
        double outJ=1006*now.tempC*outA+MoistureLaw.vaporH(now.tempC)*outV;
        double heat=outA*RA*(now.tempC+273.15)+outV*Thermal.latentHeatJPerKg(now.tempC);
        now=state(now.tempC,air,now.waterKg-outV,now.heatJ+heat,
                now.outAirKg+outA,now.outVaporKg+outV,now.outJ+outJ);
    }
}
