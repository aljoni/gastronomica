package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.WetChamber.*;

/**
 * One guided gas pocket and a pre-existing population of retained water droplets.
 * Temperatures in kelvin, SI units. The suspension is a conditional model, with
 * no nucleation, coalescence, vent entrainment, slip or sensible wall deposition.
 * See kitchen/xii/Model.md for the separate pressure and exchange substeps.
 */
public record SeededChamber(FilmChamber chamber, Cloud cloud, double waterKg, double dropK) {
    private static final double CA=1006, CV=1735, CL=4180, LOW=273.16, HIGH=500;
    private static final int MAGIC=0x53444331;

    /** FIXED is an artificial fixed-area transfer control, not a changing population. */
    public enum Area { GROWING, FIXED }
    /** COMMON enforces instantaneous thermal equilibrium only in the cloud substep. */
    public enum Coupling { DISTINCT, COMMON }
    /** Each split applies one gas-cloud exchange and one moving-chamber solve. */
    public enum Order { CLOUD_FIRST, CLOUD_LAST }

    /** seedKg and radiusM set an effective initial population of identical spheres.
     * activeFraction multiplies mass exchange only. Thermal exchange uses all area.
     */
    public record Cloud(double seedKg, double radiusM, double densityKgM3,
                        double activeFraction, double speedMs, double conductivityWmK,
                        Area area, Coupling thermal) {
        public Cloud {
            range("initial suspended water",seedKg,1e-15,1);
            range("initial radius",radiusM,1e-9,.1);
            range("density",densityKgM3,1,1e4);
            range("accessible fraction",activeFraction,0,1);
            range("exchange speed",speedMs,0,1e4);
            range("conductivity",conductivityWmK,0,100);
            if(area==null||thermal==null)throw new IllegalArgumentException("Missing cloud law");
        }
        public double count(){return seedKg/(densityKgM3*(4*PI/3)*radiusM*radiusM*radiusM);}
    }

    public SeededChamber {
        if(chamber==null||cloud==null)throw new IllegalArgumentException("Missing chamber or cloud");
        range("suspended water",waterKg,0,1);
        range("suspension temperature",dropK,LOW,HIGH);
    }
    public byte[] save(){return KitchenWire.encode(this,MAGIC);}
    public static SeededChamber restore(byte[] bytes){return KitchenWire.decode(bytes,SeededChamber.class,MAGIC);}
    public double radiusM(){return cloud.radiusM*cbrt(waterKg/cloud.seedKg);}
    public double geometricM2(){return waterKg==0?0:3*waterKg/(cloud.densityKgM3*radiusM());}
    private double exchangeM2(){
        if(waterKg==0)return 0;
        return cloud.area==Area.GROWING?geometricM2():3*cloud.seedKg/(cloud.densityKgM3*cloud.radiusM);
    }
    public double activeM2(){return exchangeM2()*cloud.activeFraction;}
    public double conductanceWK(){
        if(waterKg==0||cloud.thermal==Coupling.COMMON)return 0;
        return exchangeM2()*cloud.conductivityWmK/(cloud.area==Area.GROWING?radiusM():cloud.radiusM);
    }
    public double suspendedJ(){return waterKg*CL*(dropK-ZERO);}
    public double energyJ(){return chamber.energyJ()+suspendedJ();}

    /** Positive phase mass, phase enthalpy and conducted heat go to gas.
     * Latent is already included in phase enthalpy. No extra source is added.
     */
    public record Exchange(SeededChamber next,double phaseKg,double phaseJ,double latentJ,
                           double heatJ,double areaM2,double conductanceWK,int trials) {}
    public record Step(SeededChamber next, FilmChamber.Step mechanics, Exchange exchange,
                       double pressureChangePa) {}

    public Step step(double dtS,double watts,Order order){
        if(order==null)throw new IllegalArgumentException("Choose split order");
        if(order==Order.CLOUD_FIRST){
            Exchange e=exchange(dtS);
            var m=e.next.chamber.step(dtS,watts);
            var next=new SeededChamber(m.next(),cloud,e.next.waterKg,e.next.dropK);
            return new Step(next,m,e,next.chamber.pressurePa()-m.appliedPa());
        }
        var m=chamber.step(dtS,watts);
        Exchange e=new SeededChamber(m.next(),cloud,waterKg,dropK).exchange(dtS);
        return new Step(e.next,m,e,e.next.chamber.pressurePa()-m.appliedPa());
    }

    /** Isolated, constant-volume subproblem. No film exchange, mechanical work or external supply. */
    public Exchange exchange(double dtS){
        range("timestep",dtS,1e-10,1);
        if(waterKg==0)return new Exchange(this,0,0,0,0,0,0,0);
        return new Transfer(dtS).solve();
    }

    private final class Transfer {
        final State s=chamber.state();
        final double h,k,tg=s.fluidK(),v=s.vaporKg(),lv=MoistureLaw.vaporH(dropK-ZERO)-CL*(dropK-ZERO);
        double gas,drop;
        int trials;
        Transfer(double dt){
            h=dt*conductanceWK();
            k=dt*(activeM2()*cloud.speedMs);
        }
        double evaluate(double n){
            trials++;
            double a=s.airKg()*(CA-RA)+(v+n)*(CV-RV);
            double b=(waterKg-n)*CL;
            double q=n*(CL*(dropK-ZERO)-MoistureLaw.vaporH(tg-ZERO)+RV*tg);
            if(cloud.thermal==Coupling.COMMON){
                gas=drop=tg+(q+b*(dropK-tg))/(a+b);
            }else{
                double u=b+n*CV+h, det=a*u+b*h;
                if(!(det>0))throw new IllegalStateException("No thermal capacity");
                double r=-n*lv+h*(tg-dropK);
                gas=tg+(q*u-b*r)/det;
                drop=dropK+(a*r+h*q)/det;
            }
            // Only trial iterates may leave the correlation range.
            double t=clamp(drop,LOW,HIGH);
            double pv=(v+n)*RV*gas/chamber.volumeM3();
            return n-min(waterKg,k*(saturationPa(t)-pv)/(RV*t));
        }
        Exchange solve(){
            double lo=-v,hi=waterKg,guess=0;
            double scale=min(waterKg,v>0?v:waterKg);
            // A nonzero dry-air inventory is not needed for the interior root.
            // Bisection never evaluates a pure-steam, zero-gas lower endpoint.
            for(int i=0;i<90;i++){
                double error=evaluate(guess);
                if(i==0&&error<0){
                    if(evaluate(hi)==0)return finish(hi);
                    error=evaluate(guess);
                }
                if(abs(error)<=max(1e-14*scale,4*ulp(guess))||hi-lo<=2*ulp(guess))return finish(guess);
                if(error<0)lo=guess;else hi=guess;
                double dx=min(1e-7*scale,.25*(hi-lo));
                double other=error>0?max(lo,guess-dx):min(hi,guess+dx);
                double proposal=guess-error*(other-guess)/(evaluate(other)-error);
                guess=i<12&&proposal>lo&&proposal<hi?proposal:(lo+hi)*.5;
            }
            throw new IllegalStateException("No suspension root within 90 trials");
        }
        Exchange finish(double n){
            if(!(abs(evaluate(n))<=1e-12*(v+waterKg)))throw new IllegalStateException("Suspension residual");
            if(!(gas>=LOW&&gas<=HIGH&&drop>=LOW&&drop<=HIGH))
                throw new IllegalStateException("Suspension outside 273.16 to 500 K");
            State state=new State(s.airKg(),v+n,s.liquidKg(),gas,s.wallK(),
                    s.baseM(),s.gapM(),s.lowerMs(),s.upperMs(),s.broken());
            var next=new SeededChamber(new FilmChamber(chamber.body(),chamber.film(),state,chamber.interfaceK()),
                    cloud,waterKg-n,drop);
            double phase=n*MoistureLaw.vaporH(drop-ZERO);
            double heat=cloud.thermal==Coupling.COMMON?suspendedJ()-next.suspendedJ()-phase:h*(drop-gas);
            return new Exchange(next,n,phase,phase-n*CL*(drop-ZERO),heat,activeM2(),conductanceWK(),trials);
        }
    }
}
