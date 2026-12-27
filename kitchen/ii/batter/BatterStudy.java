import java.io.*;
import java.nio.file.*;
import java.util.*;

import org.gastronomica.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/** External forcing experiment. No writing into or altering the original oven. */
public final class BatterStudy {
    private static void row(PrintWriter w,Object... values) {
        var line=new StringJoiner(",");
        for (Object value:values) {
            if(value instanceof Double x && !Double.isFinite(x)) throw new IllegalArgumentException("Nonfinite export");
            line.add(value.toString());
        }
        w.print(line+"\n");
    }
    private static PrintWriter csv(Path dir,String name,String header) throws IOException {
        var w=new PrintWriter(Files.newBufferedWriter(dir.resolve(name+".csv"),StandardOpenOption.CREATE_NEW));
        row(w,header);
        return w;
    }

    private static void inventory(Path dest,Mixture input) throws IOException {
        try(var out=csv(dest,"volume","source,mass_kg,water_kg,protein_kg,fat_kg,catalogue_m3,condensed_m3")) {
            var cat=Ingredients.builtIn();
            var sum=new Mixture();
            int i=0;
            for(String name: List.of("flour","egg","milk","combined","prepared")) {
                Observation b;
                if(i<3) {
                    double mass=new double[]{.010,.014,.016}[i++];
                    var ing=cat.get(name);
                    sum.add(ing,mass,20);
                    b=new Mixture().add(ing,mass,20).observe();
                } else b=name.equals("combined") ? sum.observe() : input.observe();
                row(out,name,b.massKg(),b.kg(WATER),b.kg(PROTEIN),b.kg(FAT),b.volumeM3(),BatterColumn.condensedM3(b));
            }
            if (!input.observe().equals(sum.advance(60,Environment.insulated(),Action.STIR,.8).rest(540).observe()))
                throw new IllegalStateException("Preparation mismatch");
            if(out.checkError()) throw new IOException("volume");
        }
    }
    private static void chambers(Path dest) throws IOException {
        try(var w=csv(dest,"chambers","mode,hz,s,stage,reservoir_C,G_WK,temp_C,air_kg,water_kg,vapor_kg,gas_m3,pressure_Pa,fluid_J,work_J,spring_J,heat_J,out_air_kg,out_vapor_kg,out_J,residual_kg,residual_J")) {
            for(String id: List.of("dry","wet","limited","elastic","rigid","release")) {
                for(int hz:new int[]{1,2,4}) {
                    double water=switch(id){case "dry"->0;case "limited"->1e-7;default->1e-4;};
                    boolean rigid=id.equals("rigid") || id.equals("release");
                    var chamber=new BatterPocket(20,1e-6,water,rigid,id.equals("elastic") ? 101325:0);
                    double g=.015;
                    for(int i=0;i<=360*hz;i++) {
                        double bath=i<=180*hz?80:20;
                        if(i>0) chamber.step(1./hz,bath,g);
                        if(i%hz!=0) continue;
                        for(int j=0;j<=1;j++) {
                            if(j==1) {
                                if(!id.equals("release") || i!=180*hz) break;
                                chamber.discharge();
                            }
                            var h=chamber.read();
                            row(w,id,hz,i/hz,j==1?"vent":i==0?"start":bath==80?"heat":"cool",
                                    bath,g,h.tempC(),h.airKg(),h.waterKg(),h.vaporKg(),h.gasM3(),h.pressurePa(),
                                    h.fluidJ(),h.atmosphereJ(),h.elasticJ(),h.heatJ(),h.outAirKg(),h.outVaporKg(),h.outJ(),
                                    h.massResidualKg(),h.energyResidualJ());
                        }
                    }
                }
            }
            if(w.checkError()) throw new IOException("chambers");
        }
    }
    private static double mid(MoistureProfile p) {
        double z=p.geometry().lengthM()*.5;
        var a=p.cells().getFirst();
        for(var b:p.cells()) {
            if (b.centerM()>=z) return a.food().temperatureC()+(z-a.centerM())/(b.centerM()-a.centerM())
                    *(b.food().temperatureC()-a.food().temperatureC());
            a=b;
        }
        throw new IllegalArgumentException("Unresolved centre");
    }
    private static double interp(double[] a,double[] b,int index,double theta) {
        return a[index]+(b[index]-a[index])*theta;
    }
    private static void exposure(PrintWriter rows,PrintWriter fields,Mixture input,
                                 KitchenOven.Holder cup,double[][] history,String arm,int n,int hz,
                                 BatterColumn.Response law) {
        var column=new BatterColumn(input,cup.profile().geometry().scale(),n,cup.profile().transport(),
                MoistureMaterial.defaults(),law);
        double peak=-1;
        for(int t=0;t<=1200;t++) {
            for(int j=0;t>0&&j<hz;j++) {
                var a=history[t-1]; var b=history[t];
                double f=(j+.5)/hz;
                var low=Boundary.contact(interp(a,b,7,f),cup.tin().contactWM2K());
                var high=new Boundary(interp(a,b,4,f),12,interp(a,b,5,f),.9,.012,interp(a,b,8,f),0);
                column.step(1./hz,low,high);
            }
            var p=column.observe();
            double condensed=0, held=0, starch=0, protein=0;
            for(int i=0;i<n;i++) {
                var cell=p.cells().get(i);
                var q=cell.food();
                double c=BatterColumn.condensedM3(q);
                condensed+=c;
                peak=max(peak,c/cell.volumeM3()-1);
                held+=column.support(i)/n;
                starch+=q.texture().gelatinized()*q.kg(STARCH);
                protein+=q.texture().coagulated()*q.kg(PROTEIN);
                if(t%60==0 || t==500) row(fields,law,arm,n,hz,t,i,cell.centerM(),q.temperatureC(),cell.volumeM3(),
                        c,cell.porosity(),q.massKg(),q.kg(WATER),q.kg(PROTEIN),q.kg(FAT),column.support(i),
                        q.texture().gelatinized(),q.texture().coagulated(),q.heatCapacityJPerK(),cell.activity());
            }
            var l=p.balance();
            if (peak>1e-10 || abs(l.residualKg())>=1e-10 || abs(l.residualJ())>=1e-4)
                throw new IllegalStateException("Volume or energy/mass discrepancy");
            if(t%5==0 || (t>=480&&t<=600)) row(rows,law,arm,n,hz,t,p.geometry().lengthM(),p.geometry().volumeM3(),
                    condensed,peak,p.meanC(),mid(p),p.cells().getLast().food().temperatureC(),p.massKg(),p.waterKg(),
                    held,starch,protein,l.initialJ(),l.lowHeatJ(),l.highHeatJ(),l.vaporJ(),l.conversionJ(),l.storedJ(),
                    l.evaporatedKg(),l.condensedKg(),l.steamKg(),l.residualKg(),l.residualJ());
        }
    }
    public static void main(String[] args) throws Exception {
        var out=Path.of(args[0]);
        var prior=Path.of(args[1]);
        var input=Mixture.restore(Files.readAllBytes(prior.resolve("batch.gast")));
        var cup=KitchenOven.restore(Files.readAllBytes(prior.resolve("loaded.gko"))).holder("cup");
        inventory(out,input);
        chambers(out);
        try(var rows=csv(out,"columns","response,arm,cells,hz,s,depth_m,total_m3,condensed_m3,peak_excess,mean_C,centre_C,top_C,mass_kg,water_kg,mean_support,gelatinized_kg,coagulated_kg,initial_J,low_J,high_J,vapor_J,conversion_J,stored_J,evaporated_kg,condensed_kg,steam_kg,residual_kg,residual_J");
            var fields=csv(out,"fields","response,arm,cells,hz,s,cell,z_m,temp_C,total_m3,condensed_m3,porosity,mass_kg,water_kg,protein_kg,fat_kg,support,gelatinized,coagulated,capacity_JK,activity")) {
            for(String arm:List.of("closed","opened")) {
                var history=Files.readAllLines(prior.resolve(arm+".csv")).stream().skip(1)
                        .map(s->Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray())
                        .toArray(double[][]::new);
                if(history.length!=1201) throw new IllegalArgumentException("Reference length");
                for(int i=0;i<history.length;i++) if(history[i][1]!=i) throw new IllegalArgumentException("Sample clock");
                for(var law:BatterColumn.Response.values()) exposure(rows,fields,input,cup,history,arm,16,4,law);
                for(int n:new int[]{8,32,64}) exposure(rows,fields,input,cup,history,arm,n,4,BatterColumn.Response.HEAT_SET);
                for(int hz:new int[]{1,2,8}) exposure(rows,fields,input,cup,history,arm,16,hz,BatterColumn.Response.HEAT_SET);
            }
            if(rows.checkError() || fields.checkError()) throw new IOException("study output");
        }
    }
}
