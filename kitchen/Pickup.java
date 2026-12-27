import org.gastronomica.*;
import org.gastronomica.oil.OilTransfer;
import org.gastronomica.oil.OilTransfer.*;
import java.util.List;

import static java.lang.StrictMath.*;

/** Branch at separation. Each row describes a complete alternative inventory. */
public final class Pickup {
    record Fork(MoistureProfile start, MoistureProfile end, PanBalance balance,
                double area, double kg, double celsius, double joulesPerKg) {}

    // Replay only Carry's retained plate. The other plates have no coupling to it.
    static Fork separate(boolean butter, int n) {
        var pan = PanPool.empty(Carry.ROOM).finite(700,900,2.5).setpoint(Carry.TARGET);
        var a = Carry.slab(Ingredients.builtIn().get("beef"), n, true);
        var b = Carry.slab(Carry.PROBE, n, false);
        var start = b.observe();
        double dt = .125;
        for (int i = 0; i < 435/dt; i++) {
            double t = i*dt;
            if (t == 180 && butter) pan = pan.add(CookingMedium.butter(.015,4));
            if (t == 375) {
                pan = PanPool.restore(pan.save());
                a = PorousFood.restore(a.save());
                b = PorousFood.restore(b.save());
            }
            if (t >= 345) a.advance(dt, Carry.AIR, Carry.AIR);
            pan = Carry.tick(pan, t >= 375 ? b : t >= 225 && t < 345 ? a : null,
                    dt, t >= 375 ? 0 : PanPool.DEFAULT_DRAIN_RATE);
        }
        var end = b.observe();
        Carry.require(pan.seconds()==435 && a.observe().seconds()==210 && end.seconds()==60, "clocks");
        Carry.require(end.cells().stream().allMatch(x -> x.food().kg(Component.FAT)==0), "baseline fat");
        var ledger = PanBalance.of(pan, Carry.ROOM, List.of(a.observe(),end));
        double footprint = end.geometry().scale(), wet = pan.wetFraction(0);
        if (!butter) {
            Carry.require(pan.waterKg()==0 && pan.lipidKg()>0, "lipid only");
            return new Fork(start,end,ledger,footprint*wet,pan.lipidKg(),pan.temperatureC(),
                    pan.enthalpyJ()/pan.lipidKg());
        }
        // Exclude all overlaps with the tissue pool. Keep the charge's solids on the plate.
        var bath = pan.medium();
        var q = bath.charge();
        Carry.require(bath.filmLiquidFatKg()==q.fatKg() && bath.waterKg()==0 &&
                q.onsetC()<0 && q.clearC()>0, "fully melted dry charge");
        double h = Component.FAT.cp()*bath.temperatureC() + q.fusionJPerKg()*q.clearC()/(q.clearC()-q.onsetC());
        double solidsJ = (q.dryCapacityJPerK()-q.fatKg()*Component.FAT.cp())*bath.temperatureC();
        Carry.require(abs(h*q.fatKg()+solidsJ-bath.enthalpyJ())<1e-8, "fusion");
        return new Fork(start,end,ledger,footprint*(pan.wetFraction(0,footprint)-wet),
                q.fatKg(),bath.temperatureC(),h);
    }

    static void rest(String series, Fork f, String arm, double k, double angle, double depth) {
        var oil = new Oil(829.1,.0037);
        var pores = OilTransfer.vacated(f.start,f.end,false,k);
        var pits = new Texture(new Meniscus(100e-6,.0246,60),400e-6,depth);
        var p = new Patch(oil,f.area,pores,new Meniscus(10e-6,.0246,angle),
                Defender.vented(),f.kg,f.joulesPerKg,0);
        double capacity = f.area*oil.densityKgM3()*pores.stream()
                .mapToDouble(l -> l.accessibleFraction()*l.lengthM()).sum();
        var lift = p.start().liftPinned(pits);
        double coat = min(f.kg,f.area*oil.densityKgM3()*PI/16*depth);
        Carry.require(abs(lift.surfaceKg()-coat)<1e-14 && lift.absorbedKg()==0, "coat");
        var s = lift;
        var b = f.balance;
        for (double t : new double[]{0,.001,.01,.1,1,10,60}) {
            s = s.advance(t-s.seconds(),0);
            double gain = s.surfaceKg()+s.absorbedKg();
            double taken = f.kg-s.panKg();
            double massError = b.inputKg()-b.exportedKg()-(b.storedKg()-taken+gain);
            double energyError = b.inputJ()+b.netHeatJ()-b.exportedJ()-
                    (b.storedJ()-taken*f.joulesPerKg+gain*f.joulesPerKg);
            Carry.require(abs(massError)<1e-11 && abs(energyError)<1e-5 &&
                    abs(s.residualJ())<1e-9 && abs(s.residualKg())<1e-14, "ledger");
            Carry.require(s.panKg()==lift.panKg() && s.absorbedKg()<=capacity+1e-14 &&
                    abs(s.absorbedKg()-lift.advance(t,0).absorbedKg())<1e-14, "inventory or time split");
            if (k==0 || angle>=90 || depth==0) Carry.require(s.absorbedKg()==0, "control");
            else if (t==60) Carry.require(abs(s.absorbedKg()-min(coat,capacity))<1e-14, "end limit");
            System.out.println(series+","+f.end.geometry().cells()+","+arm+","+t+","+f.end.meanC()+","+
                    1000*f.end.massKg()+","+f.end.balance().lowHeatJ()+","+f.celsius+","+1e6*f.kg+","+
                    1e6*f.area+","+pores.size()+","+1e6*capacity+","+1e6*s.panKg()+","+1e6*s.surfaceKg()+","+
                    1e6*s.absorbedKg()+","+1e6*s.frontM()+","+gain*f.joulesPerKg+","+massError+","+energyError);
        }
    }

    // Independent saturated test. An outlet passes the displaced water.
    static void saturated() {
        var p = new Patch(new Oil(900,.04),1e-4,List.of(new Layer(.001,.2,1e-13)),
                new Meniscus(10e-6,.020,120),new Defender(1000,.001,1e-4*.2*.001*1000),50e-6,
                20*Component.FAT.cp(),20*Component.WATER.cp());
        Carry.require(p.start().advance(60,0).absorbedKg()==0, "entry barrier");
        for (double t : new double[]{1,10,20.5,60}) {
            var s = p.start().advance(t,4000);
            double x = s.frontM();
            double time = .2*(.001*.001*x+(.04-.001)*x*x/2)/(1e-13*2000);
            Carry.require(abs(time-min(t,20.5))<1e-10 && abs(s.waterOutKg()-x*1e-4*.2*1000)<1e-14 &&
                    abs(s.residualJ())<1e-9 && abs(s.absorbedKg()/900-s.waterOutKg()/1000)<1e-17,
                    "wet front");
        }
    }

    public static void main(String[] args) {
        saturated();
        System.out.println("donor,cells,arm,rest_s,probe_C,probe_g,contact_J,donor_C,initial_mg,wet_mm2,"+
                "layers,space_mg,pan_mg,surface_mg,internal_mg,front_um,carried_J,error_kg,error_J");
        for (boolean butter : new boolean[]{false,true}) for (int n : new int[]{16,32,64}) {
            var f = separate(butter,n);
            String label = butter ? "butter" : "rendered";
            rest(label,f,"connected",2e-15,60,100e-6);
            if (n == 64) {
                rest(label,f,"blocked",0,60,100e-6);
                rest(label,f,"nonwetting",2e-15,105,100e-6);
                rest(label,f,"no_pits",2e-15,60,0);
                rest(label,f,"permeable",12e-15,60,100e-6);
                rest(label,f,"shallow",2e-15,60,10e-6);
            }
        }
    }
}
