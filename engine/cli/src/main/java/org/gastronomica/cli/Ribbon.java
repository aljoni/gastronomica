package org.gastronomica.cli;

import java.util.ArrayList;
import java.util.List;
import org.gastronomica.*;
import org.gastronomica.forming.Sheet;
import static java.lang.StrictMath.*;

/** An experimental work schedule. Stops if the ribbon is too short for the requested cuts. */
public final class Ribbon {
    private Ribbon() {}
    /** inputJ is cumulative inlet enthalpy immediately after any addition at this second. */
    public record Sample(int second, String event, Observation food, double work,
                         double mm, double lengthMm, double widthMm, double strain, double stress,
                         double inputJ) {}
    public record Result(List<Sample> series, List<Sheet> pieces, Sheet trim, double inputJ) {
        public Result { series = List.copyOf(series); pieces = List.copyOf(pieces); }
    }
    public static final Parameters PARAMETERS = new Parameters(1,0,1,.06);
    public static Result run(double eggG, double gapMm, double knead, double halfLifeS, double dt) {
        if (!(eggG>=120 && eggG<=175 && gapMm>=.7 && gapMm<=1.6 && knead>=0 && knead<=1 &&
              halfLifeS>=.1 && halfLifeS<=60 && (dt==1 || dt==.5 || dt==.25)))
            throw new IllegalArgumentException("Check egg, gap, work, relaxation and step bounds");
        var stock = Ingredients.builtIn();
        Ingredient flour = stock.get("flour"), egg = stock.get("egg");
        double input = flour.specificHeatJPerKgK()*.300*22;
        Mixture blend = new Mixture(PARAMETERS).add(flour,.3,22);
        var samples = new ArrayList<Sample>();
        for (int t=0;t<2355;t++) {
            if (t==15) {
                blend.add(egg,eggG/1000,12);
                input += egg.specificHeatJPerKgK()*eggG*.001*12;
            }
            String stage=t<15?"flour":t<75?"mix":t<555?"knead":"rest";
            double work=t<15?0:t<75?.75:t<555?knead:0;
            Action action=work==0?Action.REST:t<75?Action.STIR:Action.KNEAD;
            samples.add(new Sample(t,stage,blend.observe(),work,0,0,0,0,0,input));
            for(int j=0;j<1/dt;j++) blend.advance(dt,Environment.insulated(),action,work);
        }
        Sheet ribbon = new Sheet(blend,.2,.012,halfLifeS);
        double logRatio = log(12/gapMm);
        for(int t=2355;t<=2461;t++) {
            int pass=(t-2355)/12, u=(t-2355)%12;
            boolean roll=pass<8 && u<4;
            samples.add(new Sample(t,pass==8?"cut":roll?"roll":"pause",ribbon.food(),
                roll?1:0,ribbon.thicknessM()*1000,ribbon.lengthM()*1000,200,
                ribbon.logStrain(),ribbon.normalizedStress(),input));
            if (t==2461) break;
            for(int j=0;j<1/dt;j++) {
                double progress=(pass+(u+(j+1)*dt)/4)/8;
                double h=roll?.012*exp(-logRatio*progress):ribbon.thicknessM();
                ribbon=ribbon.press(h,dt);
            }
        }
        if (!(ribbon.lengthM()>1.50+1e-8))
            throw new IllegalArgumentException("Insufficient length for five 300 mm sheets plus trim: "+ribbon.lengthM()+" m");
        List<Sheet> pieces=new ArrayList<>();
        for(int n=0;n<5;n++) {
            var cut=ribbon.cut(.30);
            pieces.add(cut.piece());
            ribbon=cut.remainder();
        }
        return new Result(samples,pieces,ribbon,input);
    }
}
