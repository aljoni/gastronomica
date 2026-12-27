package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;

/** Independent quasistatic diagnostic for a rigid planar boundary above
 * a fixed stop. Uniform exterior pressure, no sidewall reaction.
 * Sealed gas assumes constant T, mass and gas phase. An optional
 * compression-only member has a known unstressed length. SI units. */
public final class NormalSupport {
    private NormalSupport() {}
    public record Load(double heightM,double gaugePa,double thrustN,double propN,double stopN,
                       double unbalancedN,double elasticJ) {}
    public record Section(double areaM2,double weightN,double ambientPa,double propM,double stiffnessNm1) {
        public Section {
            range("area",areaM2,1e-12,100);
            range("weight",weightN,1e-12,1e7);
            range("ambient",ambientPa,1,1e7);
            range("prop height",propM,0,100);
            range("prop stiffness",stiffnessNm1,0,1e12);
        }
        /** A measured or hypothesised snapshot. Positive imbalance means upward. */
        public Load assess(double heightM,double pressurePa) {
            range("clearance",heightM,0,1e15);
            range("absolute pressure",pressurePa,0,1e18);
            double gauge=pressurePa-ambientPa,f=gauge*areaM2;
            double x=max(0,propM-heightM),prop=stiffnessNm1*x;
            double net=f+prop-weightN;
            double stop=heightM==0?max(0,-net):0;
            return new Load(heightM,gauge,f,prop,stop,net+stop,.5*prop*x);
        }
        /** Free communication to the exterior. */
        public Load vented() {
            return assess(stiffnessNm1==0?0:max(0,propM-weightN/stiffnessNm1),ambientPa);
        }
        /** Nonzero pV confined to the gap. Compression support, if engaged,
         * is solved simultaneously. */
        public Load sealed(double pvJ) {
            range("gas pV",pvJ,1e-16,1e8);
            double required=weightN+ambientPa*areaM2;
            double h=pvJ/required;
            if(h<propM && stiffnessNm1>0) {
                double b=required-stiffnessNm1*propM;
                double root=hypot(b,2*sqrt(stiffnessNm1*pvJ));
                h=b>=0?2*pvJ/(root+b):(root-b)/(2*stiffnessNm1);
            }
            return assess(h,pvJ/(areaM2*h));
        }
    }
}
