import java.nio.file.*;
import java.io.*;
import java.util.*;
import org.gastronomica.*;
import org.gastronomica.CellularSlab.*;
import static java.lang.StrictMath.*;

/** Protocol only. Boundary schedules and experimental comparisons are outside Core. */
public final class ExpansionStudy {
    private static final double R=.032,AREA=PI*R*R;
    static final Vessel CUP=new Vessel(AREA,2*PI*R,.030,21,100,25,.008,.85);
    private static final Ingredients BOOK=Ingredients.builtIn();
    private static final String ARMS="closed opened repeat low_gas high_gas wetter colder cooler stiffer softer leaky tight fine_time fine_space coarse_time coarse_space plain_150 plain_200 plain_240 popover_150 popover_200 popover_240";
    record Case(String arm,int hz,int n,int oven,boolean pulse,double flour,double egg,String fluid,
                double liquid,double temp,double porosity,Network law) {}
    static Case settings(String name) {
        boolean plain=name.startsWith("plain_"),pop=name.startsWith("popover_");
        int oven=(pop||plain)?Integer.parseInt(name.split("_")[1]):name.equals("cooler")?180:210;
        int hz=switch(name){case "fine_time"->8; case "coarse_time"->2; default->4;};
        int n=switch(name){case "fine_space"->32;case "coarse_space"->8;default->16;};
        double gas=switch(name){case "low_gas"->.01;case "high_gas"->.05;default->.035;};
        double setting=switch(name){case "stiffer"->60000;case "softer"->3750;default->15000;};
        double flow=switch(name){case "leaky"->200;case "tight"->12.5;default->50;};
        var law=new Network(20,setting,5,.016,1500,flow,.01);
        boolean wet=name.equals("wetter");
        return new Case(name,hz,n,oven,name.equals("opened"),plain?.0105:pop?.0075:wet?.008:.010,
                plain?.0135:pop?.0075:.014,plain?"water":"milk",plain?.006:pop?.015:wet?.018:.016,
                name.equals("colder")?10:20,gas,law);
    }
    static Mixture prepare(Case c) {
        return new Mixture().add(BOOK.get("flour"),c.flour,c.temp).add(BOOK.get("egg"),c.egg,c.temp)
                .add(BOOK.get(c.fluid),c.liquid,c.temp)
                .advance(60,Environment.insulated(),Action.STIR,.8).rest(540);
    }
    static KitchenOven oven(int set) {
        var oven=new KitchenOven(new KitchenOven.Design(8,20,1200,.052,10500,480,2400,4,12,5,2,3,.015,.30,.05));
        oven.register("cup",new KitchenOven.Tin(21,.008,.14,100),20,true);
        oven.target(set); oven.advance(8*1800); oven.door(true); oven.advance(8*10); oven.door(false);
        return oven;
    }
    static void row(PrintWriter out,Object... values) {
        var s=new StringJoiner(",");
        for(Object v:values) {
            if(v instanceof Double d && !Double.isFinite(d)) throw new IllegalStateException("Nonfinite output");
            s.add(v.toString());
        }
        out.print(s+"\n");
    }
    private static PrintWriter csv(Path dest,String name,String fields) throws IOException {
        var out=new PrintWriter(Files.newBufferedWriter(dest.resolve(name+".csv"),StandardOpenOption.CREATE_NEW));
        row(out,fields);
        return out;
    }
    static double mid(List<Layer> cells,double depth) {
        var p=cells.getFirst();
        for(var q:cells) {
            if(q.lowM()+q.highM()>=depth) {
                if(q==p) return q.c();
                double u=(depth-p.lowM()-p.highM())/(q.lowM()+q.highM()-p.lowM()-p.highM());
                return p.c()+u*(q.c()-p.c());
            }
            p=q;
        }
        return p.c();
    }
    static void output(Case c,Reading r,Forcing f,boolean door,PrintWriter traces,PrintWriter fields) {
        var layers=r.layers();
        double depth=layers.getLast().highM();
        int t=(int)r.seconds();
        double gas=0, pv=0,peak=0,mean=0,liq=0,vap=0,air=0,gel=0,agg=0,hold=0,starch=0,protein=0,mass=0;
        int index=0;
        for(var l:layers) {
            double w=l.waterKg(),m=l.dryKg()+w;
            if(t%20==0) row(fields,c.arm,t,index,l.lowM(),l.highM(),l.c(),w,l.vaporKg(),l.airKg(),
                    l.gasM3(),l.pressurePa(),l.activity(),w/m,l.gelatinized(),l.coagulated(),l.support(),
                    l.stiffnessPa(),l.viscosityPas(),l.dryKg(),l.denatured(),l.stressPa(),l.elasticJ(),
                    l.conductivityWMK(),l.enthalpyJ(),l.proteinKg(),l.starchKg());
            index++;
            mass+=m;
            gas+=l.gasM3(); pv+=l.pressurePa()*l.gasM3(); peak=max(peak,l.pressurePa());
            mean+=l.c()*m; liq+=w; vap+=l.vaporKg(); air+=l.airKg();
            gel+=l.gelatinized()*l.starchKg(); agg+=l.coagulated()*l.proteinKg(); hold+=l.support();
            starch+=l.starchKg(); protein+=l.proteinKg();
        }
        var b=r.balance();
        row(traces,c.arm,t,f.air().airC(),r.tinC(),f.air().radiantC(),door?1:0,depth,depth*AREA,
                gas,mean/mass,mid(layers,depth),layers.getLast().c(),b.storedKg(),liq,vap,air,pv/gas,peak,
                gel/starch,agg/protein,hold/c.n,b.outAirKg(),b.outVaporKg(),b.inAirKg(),b.inVaporKg(),
                b.evaporatedKg(),b.condensedKg(),b.heatJ(),b.outJ(),b.inJ(),b.atmosphereJ(),b.springJ(),
                b.dissipationJ(),b.storageJ(),b.energyErrorJ(),b.massErrorKg(),b.surfaceOutKg(),b.surfaceInKg(),
                b.tinToFoodJ(),b.freeHeatJ(),f.rackC(),f.air().vaporPa(),b.endpointDefectJ());
    }
    static Forcing ambient(KitchenOven.Reading r,boolean outside) {
        if(outside) return new Forcing(Boundary.air(20,8,.9,.006,1200),20,0);
        return new Forcing(new Boundary(r.airC(),12,r.wallC(),.9,.012,r.vaporPa(),0),r.rackC(),.14);
    }
    static void trial(Case c,PrintWriter setups,PrintWriter traces,PrintWriter fields) {
        var src=prepare(c);
        var initial=src.observe();
        var oven=oven(c.oven);
        double tin=oven.holder("cup").tinC();
        oven.place("cup",false);
        var body=new CellularSlab(src,CUP,tin,c.n,c.porosity,c.law,Transport.defaults(),MoistureMaterial.defaults());
        var law=c.law;
        row(setups,c.arm,c.hz,c.n,c.oven,c.pulse?1:0,c.flour,c.egg,c.fluid,c.liquid,c.temp,c.porosity,
                law.nativePa(),law.settingPa(),law.liquidPas(),law.slopePerK(),law.setPas(),law.reliefPerS(),
                law.exchangePerS(),initial.massKg(),initial.kg(Component.WATER),BatterColumn.condensedM3(initial),
                initial.volumeM3(),initial.unfrozenEnthalpyJ(),tin,AREA);
        for(int i=0;i<=1500*c.hz;i++) {
            boolean door=c.pulse && i>=480*c.hz && i<500*c.hz;
            oven.door(door);
            var f=ambient(oven.read(),i>=1200*c.hz);
            if(i%(5*c.hz)==0) output(c,body.read(),f,door,traces,fields);
            if(i==1500*c.hz) break;
            if(i==480*c.hz) body=body.branch();
            try {
                body.step(1./c.hz,f);
                if(i<1200*c.hz) oven.advance(8/c.hz);
            } catch(RuntimeException ex) {
                throw new IllegalStateException(c.arm+" step "+i+" at "+(double)i/c.hz+" s",ex);
            }
        }
        System.out.println("Recorded "+c.arm);
    }
    public static void main(String[] args) throws IOException {
        var dest=Path.of(args[0]);Files.createDirectories(dest);
        try(var setups=csv(dest,"inputs","arm,hz,cells,oven_C,pulse,flour_kg,egg_kg,fluid,fluid_kg,initial_C,gas_fraction,native_Pa,set_Pa,liquid_Pas,slope_Kinv,set_Pas,relief_sinv,exchange_sinv,batch_kg,initial_water_kg,condensed_m3,catalogue_m3,initial_H_J,tin_C,area_m2");
            var traces=csv(dest,"traces","arm,s,air_C,tin_C,wall_C,door,depth_m,total_m3,gas_m3,mean_C,centre_C,top_C,mass_kg,liquid_kg,vapor_kg,air_kg,pressure_Pa,peak_Pa,gelatinized,coagulated,support,vent_air_kg,vent_vapor_kg,in_air_kg,in_vapor_kg,evap_kg,condensed_kg,heat_J,out_J,in_J,work_J,spring_J,dissipation_J,storage_J,residual_J,residual_kg,surface_out_kg,surface_in_kg,tin_to_food_J,free_heat_J,rack_C,vapor_Pa,endpoint_defect_J");
            var fields=csv(dest,"fields","arm,s,cell,low_m,high_m,temp_C,liquid_kg,vapor_kg,air_kg,gas_m3,pressure_Pa,activity,moisture,gelatinized,coagulated,support,stiffness_Pa,viscosity_Pas,dry_kg,denatured,stress_Pa,elastic_J,conductivity_WmK,enthalpy_J,protein_kg,starch_kg")) {
            for(String name:ARMS.split(" ")) trial(settings(name),setups,traces,fields);
            if(setups.checkError()||traces.checkError()||fields.checkError()) throw new IOException("Evidence write failure");
        }
    }
}
