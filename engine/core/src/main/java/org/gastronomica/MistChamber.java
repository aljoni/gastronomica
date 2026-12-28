package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.WetChamber.*;

import org.gastronomica.FilmChamber.Film;
import org.gastronomica.FilmChamber.Guides;
import org.gastronomica.FilmChamber.Support;

/**
 * One guided chamber with two distinct condensation paths. SI units and kelvin.
 * State.liquidKg resides on the surface at interfaceK. Suspended condensate shares
 * the gas temperature and can leave via a vent. No droplet nucleation model.
 * See kitchen/xi/Model.md for the energy convention and scope of the ledgers.
 */
public record MistChamber(Guides body, Film film, State state, double interfaceK,
                          Suspension suspension, double mistKg) {
    private static final double G=9.80665, CA=1006, CV=1735, CL=4180, LOW=273.16, HIGH=500;
    private static final int MAGIC=0x4d434d31;

    /**
     * Prescribed accessible uptake area, reversible exchange speed, and fraction
     * of upstream gas volume flow sampling uniformly suspended water.
     */
    public record Suspension(double areaM2,double speedMs,double carry) {
        public Suspension {
            range("suspended active area",areaM2,0,1);
            range("mist exchange speed",speedMs,0,1e5);
            range("mist carry",carry,0,1);
        }
    }

    /** Phase and heat transfers positive towards gas. Latent is a component of phase enthalpy. */
    public record Step(MistChamber next,double appliedPa,double portM2,double portRateM3s,
                       double floorN,double contactN,double tieN,double lowerFixtureN,double upperFixtureN,
                       double airInKg,double airOutKg,double vaporOutKg,double enthalpyJ,
                       double heatJ,double backingHeatJ,double phaseKg,double phaseJ,double latentJ,
                       double gaugeWorkJ,double ambientJ,double impactJ,double fractureJ,double implicitJ,
                       int pressureTrials,double mistPhaseKg,double mistOutKg,double mistLatentJ,
                       double mistOutJ) {}

    public MistChamber {
        range("suspended liquid",mistKg,0,100);
        if(suspension==null||body==null||film==null||state==null)throw new IllegalArgumentException("Incomplete chamber");
        range("interface temperature",interfaceK,LOW,HIGH);
        if((body.support()!=Support.FLOOR&&state.lowerMs()!=0)||
           (body.support()==Support.CLAMPED&&state.upperMs()!=0))
            throw new IllegalArgumentException("Moving fixture");
    }
    public byte[] save(){return KitchenWire.encode(this,MAGIC);}
    public static MistChamber restore(byte[] data){return KitchenWire.decode(data,MistChamber.class,MAGIC);}
    private static double sq(double x){return x*x;}
    private static double ha(double t){return CA*(t-ZERO);}
    private static double hv(double t){return MoistureLaw.vaporH(t-ZERO);}
    private static double hl(double t){return CL*(t-ZERO);}
    private static double ua(double t){return ha(t)-RA*t;}
    private static double uv(double t){return hv(t)-RV*t;}
    public double volumeM3(){return body.deadM3()+body.areaM2()*state.gapM();}
    public double pressurePa(){return (RA*state.airKg()+RV*state.vaporKg())*state.fluidK()/volumeM3();}
    public double vaporPa(){return RV*state.vaporKg()*state.fluidK()/volumeM3();}
    public double gasJ(){return state.airKg()*ua(state.fluidK())+state.vaporKg()*uv(state.fluidK());}
    public double interfaceJ(){return film.surfaceJK()*(interfaceK-ZERO);}
    public double mistJ(){return mistKg*hl(state.fluidK());}
    public double liquidJ(){return state.liquidKg()*hl(interfaceK);}
    public double wallJ(){return film.wallJK()*(state.wallK()-ZERO);}
    public double kineticJ(){return .5*(body.lowerKg()*sq(state.lowerMs())+body.upperKg()*sq(state.upperMs()));}
    public double gravityJ(){return G*(body.lowerKg()*state.baseM()+body.upperKg()*(state.baseM()+state.gapM()));}
    public double elasticJ(){return .5*body.stiffness(state.broken())*sq(state.gapM()-body.restM());}
    public double energyJ(){return gasJ()+interfaceJ()+liquidJ()+wallJ()+kineticJ()+gravityJ()+elasticJ()+mistJ();}
    public double momentumNs(){return body.lowerKg()*state.lowerMs()+body.upperKg()*state.upperMs();}

    /** One backward Euler interval, constant external power applied to the backing. */
    public Step step(double dtS,double watts){
        range("timestep",dtS,1e-10,1);
        range("power",watts,-1e6,1e6);
        return new Trial(dtS,watts).solve();
    }

    private final class Trial {
        final State s=state;
        final Guides d=body;
        final Film f=film;
        final double dt,input,h,r,u,k=d.stiffness(s.broken()),v0=volumeM3(),ml=d.lowerKg(),mu=d.upperKg();
        double p,b,g,vl,vu,floor,contact,tie,lowerFixture,upperFixture,volume;
        double aperture,rate,q,in,air,v,l,m,t,ti,tw,n,drops;
        final double total=s.vaporKg()+s.liquidKg()+mistKg;
        int count;
        Trial(double seconds,double watts){
            dt=seconds;input=dt*watts;h=dt*f.gasWK();u=dt*f.backingWK();
            r=u*f.wallJK()/(u+f.wallJK());
        }

        // Project the relative coordinate with a unilateral gap, then test floor feasibility.
        double relative(double force,double free,double compliance){
            g=max(0,(free+compliance*(force+k*d.restM()))/(1+compliance*k));
            double net=force-k*(g-d.restM());
            contact=g==0?max(0,-free/compliance-net):0;
            return net+contact;
        }

        void motion(){
            double force=d.areaM2()*(p-ATM);
            b=s.baseM();g=s.gapM();vl=vu=floor=contact=lowerFixture=upperFixture=0;
            if(d.support()==Support.CLAMPED){
                double net=force-k*(g-d.restM());
                lowerFixture=ml*G+net;
                upperFixture=mu*G-net;
            } else {
                if(d.support()==Support.FLOOR){
                    double net=relative(force,g+dt*(s.upperMs()-s.lowerMs()),dt*dt*(1/ml+1/mu));
                    vl=s.lowerMs()-dt*(G+net/ml);
                    vu=s.upperMs()+dt*(net/mu-G);
                    b=s.baseM()+dt*vl;
                }
                if(b<0||d.support()==Support.BASE_HELD){
                    if(b<0)b=0;
                    vl=(b-s.baseM())/dt;
                    double free=s.baseM()-b+s.gapM()+dt*(s.upperMs()-dt*G);
                    double net=relative(force,free,dt*dt/mu);
                    vu=s.upperMs()+dt*(net/mu-G);
                    double reaction=ml*((vl-s.lowerMs())/dt+G)+net;
                    if(d.support()==Support.BASE_HELD)lowerFixture=reaction;
                    else{
                        if(reaction < -1e-9)throw new IllegalStateException("Negative floor reaction");
                        floor=max(0,reaction);
                    }
                }
            }
            tie=k*(g-d.restM());
            volume=d.deadM3()+d.areaM2()*g;
        }

        // Same upstream speed convention, gate delay and parallel conductances as Phase IX.
        void port(){
            Port z=d.port();
            aperture=z.fixedM2()+.5*Integer.bitCount(s.broken())*z.widthM()*max(0,g-d.restM());
            double up=max(p,ATM),down=min(p,ATM);
            double gasR=RA,cv=CA-RA,temp=d.outsideK();
            if(p>ATM){
                double y=s.vaporKg()/(s.airKg()+s.vaporKg());
                gasR+=(RV-RA)*y;cv+=(CV-RV-CA+RA)*y;temp=s.fluidK();
            }
            double gamma=1+gasR/cv,e=(gamma-1)/gamma;
            double y=max(2/(gamma+1),pow(down/up,e));
            double speed=pow(y,1/(gamma-1))*sqrt(2*gasR*temp*(1-y)/e);
            double flow=.7*aperture*speed+z.porousM2()*z.permeabilityM2()*(up-down)*(up+down)/(4e-5*z.pathM()*up);
            rate=p>ATM?flow:-flow;
            q=p>ATM?dt*flow/volume:0;
            in=p<ATM?dt*flow*ATM/(RA*d.outsideK()):0;
            air=(s.airKg()+in)/(1+q);
        }

        // At trial exchange m, eliminate the backing then solve the two thermal increments.
        // Increment form avoids cancellation between nearly equal reservoir energies.
        double thermal(double exchange,double fromMist){
            m=exchange;
            n=fromMist;
            v=(s.vaporKg()+m+n)/(1+q);
            drops=(mistKg-n)/(1+suspension.carry*q);
            l=s.liquidKg()-m;
            double tg=s.fluidK(),i=interfaceK;
            double cg=air*(CA-RA)+v*(CV-RV)+q*(air*CA+v*CV)+(mistKg-n)*CL;
            double ci=f.surfaceJK()+l*CL+r;
            double coupling=m*CV;
            double gas=m*hv(i)+h*(i-tg)+in*ha(d.outsideK())-q*(air*ha(tg)+v*hv(tg))
                       -p*(volume-v0)-(air-s.airKg())*ua(tg)-(v-s.vaporKg())*uv(tg)+n*hl(tg);
            double face=h*(tg-i)+r*(s.wallK()-i+input/f.wallJK())-m*(hv(i)-hl(i));
            double det=cg*(ci+coupling+h)+h*ci;
            if(!(det>0))throw new IllegalStateException("No thermal capacity");
            t=tg+((ci+coupling+h)*gas+(h+coupling)*face)/det;
            ti=i+((cg+h)*face+h*gas)/det;
            tw=s.wallK()+(input+u*(ti-s.wallK()))/(u+f.wallJK());
            // Only trial iterates may leave the saturation domain. Reject at acceptance.
            double ts=clamp(ti,LOW,HIGH);
            double drive=(saturationPa(ts)-v*RV*t/volume)/(RV*ts);
            double speed=drive>0?f.evaporateMs():f.condenseMs();
            return m-min(s.liquidKg(),dt*(f.activeM2()*speed)*drive);
        }

        // Positive n evaporates droplets. Negative n condenses vapour on dispersed sites.
        // Nested roots share one endpoint temperature, pressure, vapour and work.
        double mistError(){
            double ts=clamp(t,LOW,HIGH);
            double demand=dt*(suspension.areaM2*suspension.speedMs)*(saturationPa(ts)/(RV*ts)-v/volume);
            return n-min(mistKg,demand);
        }

        double massResidual(double exchange){
            if(suspension.areaM2==0||suspension.speedMs==0)return thermal(exchange,0);
            double lo=-(s.vaporKg()+exchange),hi=mistKg;
            // For an infeasible outer trial requiring more than the entire
            // vapour supply, report a negative film residual at zero vapour.
            // A final state must satisfy both unmodified exchange equations.
            if(lo>=hi)return thermal(exchange,hi);
            double guess=max(0,lo);
            for(int j=0;j<80;j++){
                double filmError=thermal(exchange,guess);
                double err=mistError();
                if(j==0&&err<0){
                    double edge=thermal(exchange,hi);
                    if(mistError()==0)return edge;
                    filmError=thermal(exchange,guess);
                }
                if(abs(err)<=5e-16*total||hi-lo<=2*ulp(guess)||guess==lo&&err>0)
                    return filmError;
                if(err>0)hi=guess;else lo=guess;
                double delta=min(1e-8*total,.25*(hi-lo));
                double other=err>0?max(lo,guess-delta):min(hi,guess+delta);
                thermal(exchange,other);
                double proposal=guess-err*(other-guess)/(mistError()-err);
                guess=j<16&&proposal>lo&&proposal<hi?proposal:.5*(lo+hi);
            }
            throw new IllegalStateException("No suspended phase root within 80 trials");
        }

        double evaluate(double pressure){
            p=pressure;count++;motion();port();
            double lo=-s.vaporKg()-mistKg,hi=s.liquidKg(),guess=0;
            double scale=total;
            for(int j=0;j<80;j++){
                double err=massResidual(guess);
                // Exhaustion is an active inventory bound, even for traces below root tolerance.
                if(j==0&&err<0){
                    if(massResidual(hi)==0)return (RA*air+RV*v)*t/volume-p;
                    err=massResidual(guess);
                }
                if(abs(err)<=5e-16*scale||hi-lo<=2*ulp(guess))
                    return (RA*air+RV*v)*t/volume-p;
                if(err>0)hi=guess;else lo=guess;
                double delta=min(1e-8*scale,.25*(hi-lo));
                double other=err>0?max(lo,guess-delta):min(hi,guess+delta);
                double slope=(massResidual(other)-err)/(other-guess);
                double proposed=guess-err/slope;
                // Returning to a dry endpoint can cycle between the two sides of a kink.
                // Insist on strict progress, then use pure bisection after 16 trials.
                guess=j<16&&proposed>lo&&proposed<hi?proposed:.5*(lo+hi);
            }
            throw new IllegalStateException("No phase root within 80 trials");
        }

        Step solve(){
            double guess=pressurePa(),lo=0,hi=1e7,last=0,prior=Double.NaN;
            if(guess>hi)throw new IllegalStateException("Initial pressure out of range");
            for(int j=0;j<90;j++){
                double err=evaluate(guess);
                if(abs(err)<min(1e-7,1e-9*p))return finish();
                if(err>0)lo=guess;else hi=guess;
                double proposal=j==0?guess+err:guess-err*(guess-last)/(err-prior);
                last=guess;prior=err;
                guess=proposal>lo&&proposal<hi?proposal:.5*(lo+hi);
            }
            throw new IllegalStateException("No pressure root within 90 trials");
        }

        Step finish(){
            if(!(ti>=LOW&&ti<=HIGH&&tw>=LOW&&tw<=HIGH&&t>=LOW&&t<=HIGH))
                throw new IllegalStateException("Thermal state outside 273.16 to 500 K");
            if(!(abs(thermal(m,n))<=1e-12*total&&abs(mistError())<=1e-12*total))
                throw new IllegalStateException("Unresolved phase balance");
            double x=g-d.restM();
            int broken=s.broken();
            if(x*d.first().stiffnessNm()>d.first().limitN())broken|=1;
            if(x*d.second().stiffnessNm()>d.second().limitN())broken|=2;
            double fracture=.5*(k-d.stiffness(broken))*x*x;
            double damp=.5*(ml*sq(vl-s.lowerMs())+mu*sq(vu-s.upperMs())+k*sq(g-s.gapM()));
            double dv=volume-v0;
            double mistOut=suspension.carry*q*drops;
            double enthalpy=in*ha(d.outsideK())-q*(air*ha(t)+v*hv(t))-mistOut*hl(t);
            var next=new MistChamber(d,f,new State(air,v,l,t,tw,b,g,vl,vu,broken),ti,suspension,drops);
            return new Step(next,p,aperture,rate,floor,contact,tie,lowerFixture,upperFixture,
                    in,q*air,q*v,enthalpy,h*(ti-t),u*(tw-ti),m,m*hv(ti),m*(hv(ti)-hl(ti)),
                    (p-ATM)*dv,ATM*dv,floor*s.baseM()+contact*s.gapM(),fracture,damp,count,n,mistOut,n*(hv(t)-hl(t)),mistOut*hl(t));
        }
    }
}
