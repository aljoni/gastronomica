package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;

/**
 * One well mixed two-phase compartment between two guided masses. SI units, kelvin.
 * Passive structure, two sacrificial ties, one finite wall and dry external air.
 * State is immutable. The externally applied wall power is prescribed per interval.
 * See kitchen/ix/Model.md for discrete equations, scope and conditioning limits.
 */
public record WetChamber(Law law, State state) {
    public static final double RA=287.05, RV=461.5, ATM=101325, ZERO=273.15;
    private static final double G=9.80665, LOW=273.16, HIGH=500, CA=1006, CV=1735, CL=4180;
    private static final int MAGIC=0x57434831;
    public enum Phase { FROZEN, FINITE, EQUILIBRIUM }

    /** The tensile limit is expressed as a force. A negative extension can transmit compression. */
    public record Tie(double stiffnessNm, double limitN) {
        public Tie {
            range("stiffness",stiffnessNm,0,1e9);
            range("capacity",limitN,0,1e9);
        }
    }

    /** Slit width is total effective width after both failures. The porous path is in parallel. */
    public record Port(double fixedM2, double widthM, double porousM2, double permeabilityM2, double pathM) {
        public Port {
            range("opening",fixedM2,0,1);
            range("width",widthM,0,10);
            range("porous area",porousM2,0,1);
            range("permeability",permeabilityM2,0,1e-8);
            range("length",pathM,1e-6,10);
        }
    }

    public record Law(double areaM2,double deadM3,double restM,double lowerKg,double upperKg,
                      boolean fixed,Tie first,Tie second,Port port,double faceM2,double wallJK,
                      double hWm2K,double outsideK,Phase phase,double transferMs) {
        public Law {
            range("loaded area",areaM2,0,1);
            range("residual volume",deadM3,1e-12,1);
            range("rest opening",restM,0,1);
            range("lower mass",lowerKg,1e-9,100);
            range("upper mass",upperKg,1e-9,100);
            range("interface area",faceM2,0,1);
            range("wall heat capacity",wallJK,1e-8,1e8);
            range("film coefficient",hWm2K,0,1e6);
            range("inlet",outsideK,LOW,HIGH);
            range("mass transfer speed",transferMs,0,1e5);
            if(first==null||second==null||port==null||phase==null)throw new IllegalArgumentException("Missing law");
        }
    }

    /** Broken bit 0 denotes first and bit 1 second. Positive speeds are upwards. */
    public record State(double airKg,double vaporKg,double liquidKg,double fluidK,double wallK,
                        double baseM,double gapM,double lowerMs,double upperMs,int broken) {
        public State {
            range("air",airKg,0,100);
            range("vapour",vaporKg,0,100);
            range("condensate",liquidKg,0,100);
            range("fluid",fluidK,LOW,HIGH);
            range("wall",wallK,LOW,HIGH);
            range("base",baseM,0,100);
            range("gap",gapM,0,100);
            range("lower speed",lowerMs,-1e4,1e4);
            range("upper speed",upperMs,-1e4,1e4);
            range("damage mask",broken,0,3);
            if(airKg+vaporKg<=0)throw new IllegalArgumentException("No gas");
        }
    }

    /** Exchanges, endpoint forces and losses for one step. Ties act up to the instant of failure. */
    public record Step(WetChamber next,double appliedPa,double portM2,double floorN,double contactN,double tieN,
                       double airInKg,double airOutKg,double vaporOutKg,double enthalpyJ,double heatJ,
                       double gaugeWorkJ,double ambientJ,double impactJ,double fractureJ,double implicitJ,
                       double fixtureNs,int pressureTrials) {}

    public WetChamber {
        if(law==null||state==null)throw new IllegalArgumentException("Missing state");
        if(law.fixed&&(state.lowerMs!=0||state.upperMs!=0))throw new IllegalArgumentException("Moving clamp");
    }
    public byte[] save(){return KitchenWire.encode(this,MAGIC);}
    public static WetChamber restore(byte[] b){return KitchenWire.decode(b,WetChamber.class,MAGIC);}

    // IAPWS supplementary release on saturation, as used by the Phase VIII isolated probe.
    public static double saturationPa(double t) {
        range("saturation temperature K",t,LOW,HIGH);
        double z=1-t/647.096,y=sqrt(z),z2=z*z;
        return 22064000*exp(647.096/t*z*(-7.85951783+1.84408259*y-11.7866497*z2+
                22.6807411*z2*y-15.9618719*z2*z+1.80122502*z2*z2*z2*y));
    }
    private static double ha(double t){return CA*(t-ZERO);}
    private static double hv(double t){return MoistureLaw.vaporH(t-ZERO);}
    private static double u(double a,double v,double l,double t){
        return a*(ha(t)-RA*t)+v*(hv(t)-RV*t)+l*CL*(t-ZERO);
    }
    private static double sq(double x){return x*x;}
    private static double stiffness(Law d,int bits){
        return ((bits&1)==0?d.first.stiffnessNm:0)+((bits&2)==0?d.second.stiffnessNm:0);
    }
    public double volumeM3(){return law.deadM3+law.areaM2*state.gapM;}
    public double pressurePa(){return (RA*state.airKg+RV*state.vaporKg)*state.fluidK/volumeM3();}
    public double fluidJ(){return u(state.airKg,state.vaporKg,state.liquidKg,state.fluidK);}
    public double wallJ(){return law.wallJK*(state.wallK-ZERO);}
    public double elasticJ(){return .5*stiffness(law,state.broken)*sq(state.gapM-law.restM);}
    public double kineticJ(){return .5*(law.lowerKg*sq(state.lowerMs)+law.upperKg*sq(state.upperMs));}
    public double gravityJ(){return G*(law.lowerKg*state.baseM+law.upperKg*(state.baseM+state.gapM));}
    public double energyJ(){return fluidJ()+wallJ()+kineticJ()+gravityJ()+elasticJ();}
    public double momentumNs(){return law.lowerKg*state.lowerMs+law.upperKg*state.upperMs;}

    /** Backward Euler solve for an interval with constant wall power, positive into the wall. */
    public Step step(double dtS,double watts){
        range("step",dtS,1e-10,1);
        range("power",watts,-1e6,1e6);
        return new Trial(dtS,watts).solve();
    }

    // Upstream volumetric flux divided by area, ideal gas. Nozzle component stops at Mach one.
    private static double nozzle(double ratio,double rt,double gamma){
        double e=(gamma-1)/gamma;
        double y=max(2/(gamma+1),pow(ratio,e));
        return pow(y,1/(gamma-1))*sqrt(2*rt*(1-y)/e);
    }

    // Only the accepted trial becomes visible. No changes to state on rejection.
    private final class Trial {
        final State s=state;
        final Law d=law;
        final double dt,wallInput,k=stiffness(d,s.broken),startV=volumeM3(),startU=fluidJ();
        final double w=s.vaporKg+s.liquidKg,ml=d.lowerKg,mu=d.upperKg;
        double b,g,vl,vu,floor,contact,tie,volume,aperture,q,in,air,t,v,l,tw,heat,hnet,p;
        int count;

        Trial(double dt,double watts){this.dt=dt;wallInput=watts*dt;}

        // Dual contact constraints. First solve the free pair, then activate the base if necessary.
        void motion(){
            double force=d.areaM2*(p-ATM);
            b=s.baseM;g=s.gapM;vl=vu=contact=floor=0;
            if(!d.fixed){
                double compliance=dt*dt*(1/ml+1/mu);
                double free=g+dt*(s.upperMs-s.lowerMs);
                g=max(0,(free+compliance*(force+k*d.restM))/(1+compliance*k));
                double net=force-k*(g-d.restM);
                if(g==0)contact=max(0,-free/compliance-net);
                vl=s.lowerMs-dt*(G+(net+contact)/ml);
                vu=s.upperMs+dt*((net+contact)/mu-G);
                b=s.baseM+dt*vl;
                if(b<0){
                    b=0;vl=-s.baseM/dt;
                    compliance=dt*dt/mu;
                    free=s.baseM+s.gapM+dt*(s.upperMs-dt*G);
                    g=max(0,(free+compliance*(force+k*d.restM))/(1+compliance*k));
                    net=force-k*(g-d.restM);
                    contact=g==0?max(0,-free/compliance-net):0;
                    vu=s.upperMs+dt*((net+contact)/mu-G);
                    floor=ml*((vl-s.lowerMs)/dt+G)+net+contact;
                    if(floor< -1e-9)throw new IllegalStateException("Negative floor reaction");
                    floor=max(0,floor);
                }
            }
            tie=k*(g-d.restM);
            volume=d.deadM3+d.areaM2*g;
        }

        void port(){
            Port z=d.port;
            aperture=z.fixedM2+.5*Integer.bitCount(s.broken)*z.widthM*max(0,g-d.restM);
            double up=max(p,ATM),down=min(p,ATM);
            double r=RA,cv=CA-RA,temp=d.outsideK;
            if(p>ATM){
                double y=s.vaporKg/(s.airKg+s.vaporKg);
                r+=(RV-RA)*y;cv+=(CV-RV-CA+RA)*y;temp=s.fluidK;
            }
            double flow=aperture==0?0:.7*aperture*nozzle(down/up,r*temp,1+r/cv);
            flow+=z.porousM2*z.permeabilityM2*(up-down)*(up+down)/(2*2e-5*z.pathM*up);
            q=p>ATM?dt*flow/volume:0;
            in=p<ATM?dt*flow*ATM/(RA*d.outsideK):0;
            air=(s.airKg+in)/(1+q);
        }

        // Solve vapour mass, liquid mass, wall and fluid heat balances at the given pressure.
        double residual(double temp){
            t=temp;
            double all=w/(1+q);
            double sat=saturationPa(t)*volume/(RV*t);
            double lambda=d.transferMs*d.faceM2*dt/volume;
            double candidate=switch(d.phase){
                case EQUILIBRIUM -> sat;
                case FROZEN -> s.vaporKg/(1+q);
                case FINITE -> (s.vaporKg+lambda*sat)/(1+q+lambda);
            };
            v=min(all,candidate);
            l=candidate>=all?0:max(0,w-(1+q)*v);
            double h=dt*d.hWm2K*d.faceM2;
            tw=s.wallK+(wallInput+h*(t-s.wallK))/(d.wallJK+h);
            heat=h*(tw-t);
            hnet=in*ha(d.outsideK)-q*(air*ha(t)+v*hv(t));
            return u(air,v,l,t)-startU-heat-hnet+p*(volume-startV);
        }

        double evaluate(double pressure) {
            count++;p=pressure;motion();port();
            double lo=LOW,hi=HIGH;
            double guess=s.fluidK;
            for(int i=0;i<70;i++){
                double err=residual(guess);
                if(abs(err)<min(5e-14,1e-15*scaleJ())||hi-lo<2e-13)break;
                if(err>0)hi=guess;else lo=guess;
                // Numerical tangent with safeguarded fallback at dry-out and contact.
                double other=guess<499.999?guess+1e-5:guess-1e-5;
                double slope=(residual(other)-err)/(other-guess);
                double proposal=guess-err/slope;
                guess=proposal>lo&&proposal<hi?proposal:.5*(lo+hi);
            }
            return (RA*air+RV*v)*t/volume-p;
        }

        // Tighten absolute tolerances for droplets with sub-nanojoule thermal inventories.
        double scaleJ(){return 1e6*(air+w);}

        Step solve(){
            double lo=0,hi=1e7;
            double guess=pressurePa(),old=0,prev=Double.NaN;
            if(guess>hi)throw new IllegalStateException("Initial pressure out of range");
            for(int i=0;i<90;i++){
                double err=evaluate(guess);
                if(abs(err)<min(1e-7,1e-9*p)) {
                    // A trial temperature pinned to the search interval can look converged
                    // in joules for a tiny sample. Require a bracket at the accepted pressure.
                    double root=t;
                    if(residual(LOW)>0||residual(HIGH)<0||abs(residual(root))>min(1e-10,1e-11*scaleJ()))
                        throw new IllegalStateException("No thermal root in 273.16 to 500 K");
                    return finish();
                }
                if(err>0)lo=guess;else hi=guess;
                double y=i==0?guess+err:guess-err*(guess-old)/(err-prev);
                old=guess;prev=err;
                guess=y>lo&&y<hi?y:.5*(lo+hi);
            }
            throw new IllegalStateException("No coupled pressure root within 90 evaluations");
        }

        Step finish(){
            double x=g-d.restM;
            int broken=s.broken;
            if(x*d.first.stiffnessNm>d.first.limitN)broken|=1;
            if(x*d.second.stiffnessNm>d.second.limitN)broken|=2;
            double loss=.5*(k-stiffness(d,broken))*x*x;
            double damp=.5*(ml*sq(vl-s.lowerMs)+mu*sq(vu-s.upperMs)+k*sq(g-s.gapM));
            double dv=volume-startV;
            var result=new WetChamber(d,new State(air,v,l,t,tw,b,g,vl,vu,broken));
            return new Step(result,p,aperture,floor,contact,tie,in,q*air,q*v,hnet,heat,
                    (p-ATM)*dv,ATM*dv,floor*s.baseM+contact*s.gapM,loss,damp,
                    d.fixed?(ml+mu)*G*dt:0,count);
        }
    }
}
