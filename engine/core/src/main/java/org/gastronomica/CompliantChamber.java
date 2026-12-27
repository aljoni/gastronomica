package org.gastronomica;

import static java.lang.StrictMath.*;

/**
 * Dimensionless, closed ideal-gas cylinder with an elastic piston and radial wall.
 * Radius and height scale with their initial values, pressure with external
 * pressure, and energy with external pressure times initial volume. The time
 * scale sets the generalised axial inertia to one. No wall mass or stiffness
 * is inferred from a food state.
 */
public record CompliantChamber(double pressureRatio,double gamma,double axialStiffness,
                               double radialStiffness,double radialInertia,boolean fixedRadius) {
    public CompliantChamber {
        Checks.range("initial pressure ratio",pressureRatio,1.e-6,1.e6);
        Checks.range("heat capacity ratio",gamma,1.000001,2);
        Checks.range("axial stiffness",axialStiffness,0,1.e6);
        Checks.range("radial stiffness",radialStiffness,0,1.e6);
        Checks.range("radial inertia",radialInertia,1.e-6,1.e6);
    }

    /** Integrated works use gauge pressure. Frozen-area work is a diagnostic only. */
    public record State(double time,double radius,double height,double radialSpeed,double axialSpeed,
                        double radialWork,double axialWork,double frozenAreaWork) {
        public State {
            if(!(time>=0 && radius>0 && height>0 && Double.isFinite(time+radius+height+abs(radialSpeed)
                    +abs(axialSpeed)+abs(radialWork)+abs(axialWork)+abs(frozenAreaWork))))
                throw new IllegalArgumentException("Cylinder outside positive finite domain");
        }
        public double volume(){return radius*radius*height;}
    }
    public record Forces(double radial,double axial,double gauge) {}
    public State start(){return new State(0,1,1,0,0,0,0,0);}

    /** Conjugate pressures times volume derivatives. A fixed wall has a reaction and zero stroke. */
    public Forces forces(State s) {
        double q=pressureRatio*pow(s.volume(),-gamma)-1;
        return new Forces(2*q*s.radius*s.height,q*s.radius*s.radius,q);
    }
    public double kinetic(State s) {
        return .5*(s.axialSpeed*s.axialSpeed+radialInertia*s.radialSpeed*s.radialSpeed);
    }
    public double elastic(State s) {
        double dx=s.height-1,dr=s.radius-1;
        return .5*(axialStiffness*dx*dx+radialStiffness*dr*dr);
    }
    /** Analytic decrease in gas internal energy, less atmospheric displacement work. */
    public double available(State s) {
        double v=s.volume();
        return -pressureRatio*expm1((1-gamma)*log(v))/(gamma-1)-(v-1);
    }

    /** Velocity Verlet. Pressure work is integrated independently by the trapezoid rule. */
    public State step(State s,double dt) {
        Checks.range("cylinder step",dt,0,1);
        if(fixedRadius && (s.radius!=1 || s.radialSpeed!=0))
            throw new IllegalArgumentException("Fixed wall cannot move");
        var f=forces(s);
        double az=f.axial-axialStiffness*(s.height-1);
        double ar=fixedRadius?0:(f.radial-radialStiffness*(s.radius-1))/radialInertia;
        double dz=dt*(s.axialSpeed+.5*dt*az),dr=dt*(s.radialSpeed+.5*dt*ar);
        double r=s.radius+dr,z=s.height+dz;
        var next=forces(new State(s.time+dt,r,z,0,0,0,0,0));
        double bz=next.axial-axialStiffness*(z-1);
        double br=fixedRadius?0:(next.radial-radialStiffness*(r-1))/radialInertia;
        return new State(s.time+dt,r,z,s.radialSpeed+.5*dt*(ar+br),s.axialSpeed+.5*dt*(az+bz),
                s.radialWork+.5*dr*(f.radial+next.radial),s.axialWork+.5*dz*(f.axial+next.axial),
                s.frozenAreaWork+.5*dz*(f.gauge+next.gauge));
    }
}
