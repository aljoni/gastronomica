package org.gastronomica.oil;

import org.gastronomica.Component;
import org.gastronomica.Geometry;
import org.gastronomica.MoistureProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static java.lang.StrictMath.*;

/**
 * Isothermal, finite-supply hydraulic experiment on one exposed patch.
 * A sharp front invades connected layers in series. Water-filled and freely
 * vented pores are distinct experiments. The returned state owns the donor,
 * surface film, intruded oil and separately discharged water.
 */
public final class OilTransfer {
    private OilTransfer() {}

    private static double check(String key, double value, double low, double high) {
        if (!(value >= low && value <= high)) throw new IllegalArgumentException(key);
        return value;
    }

    public record Oil(double densityKgM3, double viscosityPaS) {
        public Oil {
            check("liquid density",densityKgM3,100,2000);
            check("dynamic viscosity",viscosityPaS,1e-5,100);
        }
    }

    /** Angle measured THROUGH OIL against the specified defending phase. */
    public record Meniscus(double radiusM, double tensionNm, double angleDeg) {
        public Meniscus {
            check("throat radius",radiusM,1e-9,.01);
            check("interfacial tension",tensionNm,0,1);
            check("contact angle",angleDeg,0,180);
        }
        public double suctionPa() {
            if (angleDeg == 90) return 0;
            return 2 * tensionNm * cos(toRadians(angleDeg)) / radiusM;
        }
    }

    /** Effective Darcy permeability based on gross cross section. */
    public record Layer(double lengthM, double accessibleFraction, double permeabilityM2) {
        public Layer {
            check("length",lengthM,1e-10,1);
            check("connected storage",accessibleFraction,0,1);
            check("permeability",permeabilityM2,permeabilityM2==0 ? 0 : 1e-45,1e-6);
        }
    }

    /**
     * A necessary space test, not a measurement of connectivity. Initial voids
     * are excluded. Stop at the first closed cell from the chosen face.
     * The caller supplies matched material-coordinate observations of one slab.
     */
    public static List<Layer> vacated(MoistureProfile initial, MoistureProfile cooked,
                                      boolean fromHigh, double permeabilityM2) {
        check("permeability",permeabilityM2,permeabilityM2==0 ? 0 : 1e-45,1e-6);
        Geometry g = cooked.geometry(), g0 = initial.geometry();
        if (g.kind()!=Geometry.Kind.SLAB || g0.kind()!=Geometry.Kind.SLAB ||
                g.scale()!=g0.scale() || g.cells()!=g0.cells() || cooked.seconds()<initial.seconds())
            throw new IllegalArgumentException("Expected matching slab histories");
        var layers = new ArrayList<Layer>();
        for (int j=0; j<g.cells(); j++) {
            int i = fromHigh ? g.cells()-1-j : j;
            var a = initial.cells().get(i);
            var b = cooked.cells().get(i);
            double loss = (a.food().kg(Component.WATER)-b.food().kg(Component.WATER))/997;
            double freed = min(loss, loss + (b.volumeM3()-a.volumeM3()));
            double space = min(b.porosity(), freed/b.volumeM3());
            if (!(space>0)) break;
            layers.add(new Layer(g.widthM(i),space,permeabilityM2));
        }
        return List.copyOf(layers);
    }

    /** Uniform connected skin with a moving storage limit. Returns total pore
     * inventory after pressure-driven filling or squeeze-out if capacity falls. */
    public static double poreKg(Oil oil, double pressurePa, double permeabilityM2,
                                double areaM2, double depthM, double spaceM3,
                                double internalKg, double sourceKg, double dt) {
        check("driving Pa",pressurePa,-1e8,1e8);
        check("permeability",permeabilityM2,permeabilityM2==0 ? 0 : 1e-45,1e-6);
        check("area",areaM2,0,100);
        check("length",depthM,1e-10,1);
        check("free volume",spaceM3,0,areaM2*depthM);
        check("stored oil",internalKg,0,1e4);
        check("available oil",sourceKg,0,1e4);
        check("interval",dt,0,1e6);
        double rho = oil.densityKgM3();
        double gain = 2*max(0,pressurePa)*permeabilityM2*dt*areaM2*spaceM3*rho*rho/
                (oil.viscosityPaS()*depthM);
        return min(min(internalKg+sourceKg,rho*spaceM3),sqrt(internalKg*internalKg+gain));
    }

    /** An outlet is necessary to displace liquid. Gas resistance is neglected. */
    public record Defender(double densityKgM3, double viscosityPaS, double movableKg) {
        public Defender {
            check("available water",movableKg,0,1e4);
            if (densityKgM3 == 0 && (viscosityPaS != 0 || movableKg != 0))
                throw new IllegalArgumentException("Vented gas has no liquid inventory");
            if (densityKgM3 != 0) {
                check("water density",densityKgM3,500,1500);
                check("water viscosity",viscosityPaS,1e-5,1);
            }
        }
        public static Defender vented() { return new Defender(0,0,0); }
    }

    /** A fully liquid, externally isothermal oil. Specific enthalpy is relative to a chosen datum. */
    public record Patch(Oil oil, double areaM2, List<Layer> layers, Meniscus throat,
                        Defender resident, double initialOilKg, double oilJKg, double waterJKg) {
        public Patch {
            Objects.requireNonNull(oil);
            Objects.requireNonNull(throat);
            Objects.requireNonNull(resident);
            layers = List.copyOf(layers);
            check("wet area",areaM2,0,100);
            check("donor",initialOilKg,0,1e4);
            check("oil enthalpy",oilJKg,-1e7,1e7);
            check("water enthalpy",waterJKg,-1e7,1e7);
            if (resident.densityKgM3>0) {
                double capacity = 0;
                for (Layer l : layers) {
                    if (l.permeabilityM2==0 || l.accessibleFraction==0)
                        throw new IllegalArgumentException("No downstream liquid outlet");
                    capacity += areaM2*l.accessibleFraction*l.lengthM*resident.densityKgM3;
                }
                if (capacity-resident.movableKg>(layers.size()+4.0)*ulp(capacity))
                    throw new IllegalArgumentException("Insufficient mobile water for saturated network");
            }
        }
        public State start() { return new State(this,0,initialOilKg,0,0,0,0,false,0); }
    }

    /** Exterior recesses retain oil against gravity. A saturated, vented array
     * of cylindrical pits is an ideal roughness limit, not a food-specific fit. */
    public record Texture(Meniscus mouth, double pitchM, double depthM) {
        public Texture {
            check("pitch",pitchM,2*mouth.radiusM,1);
            check("recess depth",depthM,0,.1);
        }
        public double retainedM(Oil oil) {
            double head = max(0,mouth.suctionPa())/(oil.densityKgM3*9.80665);
            double radius = mouth.radiusM;
            return PI*radius*radius/(pitchM*pitchM)*min(head,depthM);
        }
    }

    /** This is a branchable state, not an instruction to add oil to another balance. */
    public static final class State {
        private final Patch p;
        private final double seconds, pan, film, absorbed, waterOut, front, retention;
        private final boolean lifted;
        private State(Patch p,double t,double pan,double film,double absorbed,double waterOut,
                      double front,boolean lifted,double retention) {
            this.p=p;
            this.seconds=t;
            this.pan=check("pan",pan,0,1e4);
            this.film=check("film",film,0,1e4);
            this.absorbed=check("absorbed",absorbed,0,1e4);
            this.waterOut=check("displaced",waterOut,0,p.resident.movableKg);
            this.front=front;
            this.lifted=lifted;
            this.retention=retention;
            if (!(abs(residualKg())<1e-12*max(1,p.initialOilKg)))
                throw new IllegalStateException("Unbalanced oil");
        }
        public double seconds() { return seconds; }
        public boolean lifted() { return lifted; }
        public double panKg() { return pan; }
        public double surfaceKg() { return film; }
        public double absorbedKg() { return absorbed; }
        public double waterOutKg() { return waterOut; }
        public double remainingWaterKg() { return p.resident.movableKg-waterOut; }
        public double frontM() { return front; }
        public double residualKg() { return p.initialOilKg-pan-film-absorbed; }
        public double residualJ() {
            return p.initialOilKg*p.oilJKg+p.resident.movableKg*p.waterJKg
                    -pan*p.oilJKg-film*p.oilJKg-absorbed*p.oilJKg
                    -remainingWaterKg()*p.waterJKg-waterOut*p.waterJKg;
        }

        public State liftPinned(Texture texture) {
            return lift(texture.retainedM(p.oil),max(0,texture.mouth.suctionPa()));
        }
        /** Fully wet, smooth plate limit. No assumption of pinned recesses. */
        public State liftVertical(double oilAirNm, double speedMS) {
            return lift(Withdrawal.thicknessM(p.oil.densityKgM3,p.oil.viscosityPaS,oilAirNm,speedMS),0);
        }
        private State lift(double depth,double retentionPa) {
            if (lifted) throw new IllegalStateException("Already lifted");
            double coat = min(pan,p.areaM2*depth*p.oil.densityKgM3);
            return new State(p,seconds,pan-coat,coat,absorbed,waterOut,front,true,retentionPa);
        }
        /** Positive external pressure assists entry. Gas back-pressure is negative.
         * Irreversible advancing branch only. Reverse pressure arrests the front. */
        public State advance(double dt, double inletMinusOutletPa) {
            check("time",dt,0,1e6);
            check("pressure difference",inletMinusOutletPa,-1e7,1e7);
            if (dt==0) return this;
            double drive = p.throat.suctionPa()+inletMinusOutletPa-retention;
            double available = lifted ? film : pan;
            double left = dt, x = front, start = 0, upstream = 0, dm = 0;
            if (available>0 && drive>0 && p.areaM2>0) {
                for (int i=0; i<p.layers.size() && left>0 && dm<available; i++) {
                    Layer l = p.layers.get(i);
                    if (l.permeabilityM2==0 || l.accessibleFraction==0) break;
                    double end = start+l.lengthM;
                    if (x<end) {
                        double ahead = end-x;
                        double downstream = ahead/l.permeabilityM2;
                        if (p.resident.viscosityPaS>0) for (int j=i+1; j<p.layers.size(); j++) {
                            Layer z = p.layers.get(j);
                            downstream += z.lengthM/z.permeabilityM2;
                        }
                        // Integral of Darcy resistance, affine inside each layer.
                        // Use the positive, cancellation-safe root of a s + b s²/2 = drive * time / phi.
                        double a = p.oil.viscosityPaS*(upstream+(x-start)/l.permeabilityM2)
                                + p.resident.viscosityPaS*downstream;
                        double b = (p.oil.viscosityPaS-p.resident.viscosityPaS)/l.permeabilityM2;
                        double scale = p.areaM2*l.accessibleFraction*p.oil.densityKgM3;
                        double possible = min(ahead,(available-dm)/scale);
                        double cost = l.accessibleFraction*possible*(a+.5*b*possible)/drive;
                        double u = drive*left/l.accessibleFraction;
                        double distance = cost<=left ? possible : 2*u/(a+sqrt(max(0,a*a+2*b*u)));
                        distance = min(distance,possible);
                        dm = min(available,dm+distance*scale);
                        x = distance==ahead ? end : min(end,x+distance);
                        if (cost>left || distance<ahead) break;
                        left -= cost;
                    }
                    upstream += l.lengthM/l.permeabilityM2;
                    start = end;
                }
            }
            double displaced = min(p.resident.movableKg,waterOut+dm*p.resident.densityKgM3/p.oil.densityKgM3);
            return new State(p,seconds+dt,lifted?pan:pan-dm,lifted?film-dm:film,
                    absorbed+dm,displaced,x,lifted,retention);
        }
    }
}
