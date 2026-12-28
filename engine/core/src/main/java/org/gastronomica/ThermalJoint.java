package org.gastronomica;

import java.util.List;
import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;

/**
 * Steady conduction between two isothermal faces through parallel area elements.
 * Callers supply contact fractions and non-overlapping projected areas. No adhesion,
 * film motion, phase change, mass, thermal storage or radiation in the joint itself.
 * A contact geometry alone does not supply the path properties.
 */
public final class ThermalJoint {
    private ThermalJoint() {}

    /**
     * Area in m². A positive resolved separation forbids solid contact.
     * Liquid share is conditional on the area left after solid contacts.
     */
    public record Patch(double areaM2, double gapM, double solidFraction, double liquidShare) {
        public Patch {
            range("patch area",areaM2,1e-18,1e6);
            range("geometric gap",gapM,0,10);
            range("solid fraction",solidFraction,0,1);
            range("liquid share of remaining area",liquidShare,0,1);
            if(gapM>0 && solidFraction>0)
                throw new IllegalArgumentException("No solid path across a resolved separation");
        }
    }

    /**
     * Direct coefficient per solid area and series conductance per non-solid area
     * at zero path length. Micro-clearance is a physical void depth in addition
     * to the resolved gap. Gas jump is an equivalent length for heat only.
     */
    public record Law(double solidWm2K, double seriesWm2K, double clearanceM, double gasJumpM,
                      double gasWmK, double liquidWmK) {
        public Law {
            range("direct conductance",solidWm2K,0,1e6);
            range("zero-depth conductance",seriesWm2K,0,1e6);
            range("unresolved clearance",clearanceM,0,1);
            range("gas jump length",gasJumpM,0,1);
            range("gas conductivity",gasWmK,1e-8,1e3);
            range("liquid conductivity",liquidWmK,1e-8,1e3);
        }

        public double gasH(double gapM){
            range("geometric gap",gapM,0,10);
            return seriesWm2K/(1+seriesWm2K*(gapM+clearanceM+gasJumpM)/gasWmK);
        }
        public double liquidH(double gapM){
            range("geometric gap",gapM,0,10);
            return seriesWm2K/(1+seriesWm2K*(gapM+clearanceM)/liquidWmK);
        }
    }

    public record Exchange(double firstC, double secondC, double firstToSecondJ) {}

    /** Conductances in W/K. Volumes indicate required fill, not supplied inventory. */
    public static final class Reading {
        private final double area, solid, gas, liquid, gasVolume, liquidVolume;
        private Reading(double area,double solid,double gas,double liquid,double gasVolume,double liquidVolume){
            this.area=area;
            this.solid=solid;
            this.gas=gas;
            this.liquid=liquid;
            this.gasVolume=gasVolume;
            this.liquidVolume=liquidVolume;
        }
        public double areaM2(){return area;}
        public double solidWK(){return solid;}
        public double gasWK(){return gas;}
        public double liquidWK(){return liquid;}
        public double gasM3(){return gasVolume;}
        public double liquidM3(){return liquidVolume;}
        public double totalWK(){return solid+gas+liquid;}
        public double meanWm2K(){return totalWK()/area;}

        /** Exact step between two finite, constant-capacity lumps with no other flux. */
        public Exchange exchange(double firstC, double firstJK, double secondC, double secondJK, double seconds){
            range("first temperature",firstC,-273.15,1e4);
            range("second temperature",secondC,-273.15,1e4);
            range("first heat capacity",firstJK,1e-12,1e12);
            range("second heat capacity",secondJK,1e-12,1e12);
            range("seconds",seconds,0,1e12);
            double reciprocal=1/firstJK+1/secondJK;
            double q=(firstC-secondC)*(-expm1(-totalWK()*reciprocal*seconds))/reciprocal;
            return new Exchange(firstC-q/firstJK,secondC+q/secondJK,q);
        }
    }

    public static Reading evaluate(Law law,List<Patch> patches){
        if(patches.isEmpty())throw new IllegalArgumentException("Empty joint");
        double area=0,s=0,g=0,l=0,vg=0,vl=0;
        for(Patch p:patches){
            double a=p.areaM2*(1-p.solidFraction);
            double wet=a*p.liquidShare;
            double dry=a*(1-p.liquidShare);
            double depth=p.gapM+law.clearanceM;
            area+=p.areaM2;
            s+=p.areaM2*p.solidFraction*law.solidWm2K;
            g+=dry*law.gasH(p.gapM);
            l+=wet*law.liquidH(p.gapM);
            vg+=dry*depth;
            vl+=wet*depth;
        }
        return new Reading(area,s,g,l,vg,vl);
    }
}
