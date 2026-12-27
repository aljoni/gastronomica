import java.nio.file.*;
import java.util.*;
import java.io.*;
import org.gastronomica.*;
import org.gastronomica.Immersion.*;
import static java.lang.StrictMath.*;

/** Deterministic research protocol. All radial solves and boundary transactions reside in Core. */
public final class Haricot {
    private final PrintWriter series,profiles,arms,heat,comparison,fits,relax;
    private static final double X0=.1032, XE=1.1437, DRY=.0215/(1+X0), R=.0030095, D=1.36e-10;
    private static final int[] TIMES={900,1800,3600,5400,7200,10800};
    private static PrintWriter open(Path path,String name,String header) throws IOException {
        var out=new PrintWriter(Files.newBufferedWriter(path.resolve(name+".csv"),StandardOpenOption.CREATE_NEW));
        row(out,header); return out;
    }
    private static void row(PrintWriter out,Object... vals) {
        var s=new StringJoiner(",");
        for (Object value:vals) {
            if(value instanceof Double f && !Double.isFinite(f)) throw new ArithmeticException("Nonfinite export");
            s.add(value.toString());
        }
        out.print(s+"\n");
    }
    private Haricot(Path path) throws IOException {
        Files.createDirectory(path);
        series=open(path,"trace","case,phase,stage_s,age_s,solid_kg,water_kg,water_per_ref,net_gain_kg,radius_m,volume_ratio,centre_C,outer_C,centre_X,outer_X,liquid_C,liquid_kg,liquid_water_kg,leached_kg,liquid_salt_kg,liquid_acid_kg,inside_salt_kg,inside_acid_kg,input_kg,stored_kg,input_J,external_J,stored_J,residual_kg,species_error_kg,residual_J");
        profiles=open(path,"shells","case,phase,stage_s,index,coat,outer_m,dry_ref_kg,water_kg,soluble_kg,salt_kg,acid_kg,temp_C,void_fraction,sensible_J");
        arms=open(path,"protocols","case,metric,coat_cells,particles,dry_kg,X0,soak_C,soak_s,add_s,interior_cells,coat_m,coat_ratio,D16_m2_s,Ea_J_mol,solute_ratio,reference_metric,dt_s,initial_radius_m,hot_centre_s_ge90,max_mass_error_kg,max_species_error_kg,max_energy_error_J");
        heat=open(path,"sauce","s,mass_kg,water_kg,salt_kg,acid_marker_kg,C,evaporated_kg,stored_J,heat_J,vapour_J,residual_kg");
        comparison=open(path,"challenge","case,C,t_min,predicted_gain_per100_initial_dry,predicted_gain_per100_as_is,graph_estimate,model_water_per_dry,volume_ratio,leached_g,centre_X");
        fits=open(path,"reference","variant,s,Fick_one,Fick_full,published_Weibull,simulated_fraction,X,volume_ratio");
        relax=open(path,"texture","series,k_per_min,plateau,minutes,relative_force_95C");
    }
    private static double r(Reading q) { return q.shells().getLast().outerM(); }
    private static double water(Reading q) { return q.shells().stream().mapToDouble(Shell::waterKg).sum(); }
    private static double radius(Solid a) {
        return cbrt(3*a.dryKg()*((1-a.solublePerDry())/a.densityKgM3()+a.solublePerDry()/1550+
                    a.initialWaterPerDry()/997)/(1-a.initialGas())/a.count()/(4*PI));
    }
    private static Liquid plain(double kg,double t) { return new Liquid(kg,0,0,0,0,0,t); }
    private static Solid seed(int count,double dry,double x,double c) {
        return new Solid(count,dry,x,.01,1450,1700,.05,c);
    }
    // Keep the Ghafoor D/R² ratio attached to the reference size across changes of count.
    private static final double REF=radius(seed(100,DRY,X0,16)), DM=D*pow(REF/R,2);
    private static Law material(int n,double coat,double ratio,double ea,double sol,boolean fixed) {
        return new Law(n,coat,ratio,16,DM,ea,XE,sol,.4,250,fixed);
    }
    private MaterialLot sauce(boolean record) {
        var cat=Ingredients.builtIn();
        var donor=new Mixture().add(cat.get("tomato"),.06,22).add(cat.get("salt"),.0005,22);
        var pot=donor.remove();
        if(donor.observe().massKg()!=0) throw new IllegalStateException("Duplicate mass");
        // Marker reclassifies part of the existing other solids, never adds acid mass.
        Liquid result=null;
        for (int t=0;t<=600;t+=30) {
            if(t>0) pot.advance(30,new Environment(95,2,.000015,.25),Action.STIR,.5);
            var b=pot.observe(); result=Liquid.from(b,.06*.006,Projection.SUSPENSION);
            var l=b.ledger();
            if (!(abs(result.joules()-b.unfrozenEnthalpyJ())<1e-8 && abs(l.residualKg(b.massKg()))<1e-12))
                throw new IllegalStateException("Sauce transfer");
            if(record) row(heat,t,b.massKg(),result.waterKg(),result.saltKg(),result.acidKg(),result.tempC(),
                    l.evaporatedKg(),result.joules(),l.heatJ(),l.vaporEnthalpyJ(),l.residualKg(b.massKg()));
        }
        return pot;
    }
    private void point(String name,String phase,int time,Reading q,double r0) {
        var list=q.shells(); var centre=list.getFirst(); var edge=list.getLast();
        var b=q.bath(); double w=water(q),kg=q.storedKg()-b.kg();
        row(series,name,phase,time,q.seconds(),kg,w,w/DRY,kg-.0215,r(q),pow(r(q)/r0,3),
                centre.tempC(),edge.tempC(),centre.waterKg()/centre.dryReferenceKg(),edge.waterKg()/edge.dryReferenceKg(),
                b.tempC(),b.kg(),b.waterKg(),b.nativeKg(),b.saltKg(),b.acidKg(),
                list.stream().mapToDouble(Shell::saltKg).sum(),list.stream().mapToDouble(Shell::acidKg).sum(),
                q.inputKg(),q.storedKg(),q.inputJ(),q.externalJ(),q.storedJ(),q.massErrorKg(),q.maxSpeciesErrorKg(),q.energyErrorJ());
        if (time%600!=0) return;
        int i=0;
        for(var z:list) row(profiles,name,phase,time,i++,z.coat(),z.outerM(),z.dryReferenceKg(),
                z.waterKg(),z.nativeKg(),z.saltKg(),z.acidKg(),z.tempC(),z.voidFraction(),z.sensibleJ());
    }
    private static void guard(Reading q) {
        if (!(abs(q.massErrorKg())<1e-10 && q.maxSpeciesErrorKg()<1e-10 && abs(q.energyErrorJ())<1e-4))
            throw new ArithmeticException("Balance at "+q.seconds()+" s: "+q.energyErrorJ()+" J");
    }
    private void treatment(String name,Observation preparation,boolean reference) {
        int count=switch(name){case "small"->200;case "large"->50;default->100;};
        int grid=switch(name){case "n12"->12;case "n48"->48;default->24;};
        int dt=switch(name){case "dt1"->1;case "dt10"->10;default->5;};
        int soak=name.equals("unsoaked")?0:10800;
        int added=switch(name){case "early","earlyBlank"->0;case "water"->-1;default->3600;};
        double soakC=name.equals("warm")?55:24;
        double coat=reference||name.equals("wholeFit")?0:59e-6;
        int skin=name.equals("skin4")?4:name.equals("skin16")?16:1;
        double ratio=switch(name){case "permeable"->1;case "barrier"->.001;default->.01;};
        double ea=switch(name){case "lowE"->18410;case "highE"->50180;case "constant"->0;default->25000;};
        double sol=switch(name){case "sealedSolute"->0;case "mobileSolute"->1;default->.1;};
        var law=material(grid,coat,ratio,ea,sol,reference||name.equals("fixed"));
        var p=new Immersion(seed(count,DRY,X0,24),law,plain(.100,soakC),skin);
        double r0=r(p.read()),maxK=0,maxJ=0,maxS=0,hot=0;
        // Each treatment is a separate world. Debit its own physical donor only once.
        String label=(reference?"effective_":"")+name;
        for (String phase:List.of("soak","hot","rest")) {
            int duration=switch(phase){case "soak"->soak;case "hot"->7200;default->1800;};
            double temperature=switch(phase){case "soak"->soakC;case "hot"->95;default->22;};
            double g=switch(phase){case "soak"->3;case "hot"->1.5;default->.2;};
            for (int t=0;t<=duration;t+=dt) {
                if(t>0) p.advance(dt,temperature,g);
                if (phase.equals("hot") && t==added) {
                    point(label,"before",t,p.read(),r0);
                    var material=sauce(false);
                    var state=material.observe();
                    p.receive(material,name.endsWith("Blank")?0:.06*.006,Projection.SUSPENSION);
                    if (!material.consumed() || !state.equals(preparation) || p.admissions().size()!=1
                            || !p.admissions().getFirst().history().snapshot().equals(state)
                            || p.admissions().getFirst().seconds()!=soak+t)
                        throw new IllegalStateException("Invalid sauce ownership");
                }
                var q=p.read(); guard(q);
                if (t>0 && q.shells().getFirst().tempC()>=90) hot+=dt;
                maxK=max(maxK,abs(q.massErrorKg())); maxJ=max(maxJ,abs(q.energyErrorJ())); maxS=max(maxS,q.maxSpeciesErrorKg());
                if (t%60==0) point(label,phase,t,q,r0);
            }
        }
        row(arms,label,reference?"effective":"sensitivity",coat==0?0:skin,count,DRY,X0,soakC,soak,added,grid,coat,ratio,DM,ea,sol,law.referenceDistances(),dt,r0,hot,maxK,maxS,maxJ);
    }
    private void references() {
        for (String variant:List.of("sphere","moving","shell","barrier")) {
            double coat=variant.equals("sphere")||variant.equals("moving")?0:59e-6;
            var law=material(48,coat,variant.equals("barrier")?.001:.01,25000,0,variant.equals("sphere"));
            var p=new Immersion(seed(100,DRY,X0,16),law,plain(DRY*5,16));
            for (int t=0;t<=28800;t+=5) {
                if(t>0) p.advance(5,16,3);
                if (t%900!=0) continue;
                double u=PI*PI*D*t/(R*R), y=1;
                for(int j=1;j<=60;j++) y-=6/(PI*PI*j*j)*exp(-u*j*j);
                double first=1-6/(PI*PI)*exp(-u);
                var q=p.read(); guard(q);
                double x=water(q)/DRY;
                row(fits,variant,t,first,t==0?0:y,-expm1(-pow(t/12719.87,1.13)),(x-X0)/(XE-X0),x,pow(r(q)/REF,3));
                if (variant.equals("sphere") && abs((x-X0)/(XE-X0)-(t==0?0:y))>.001)
                    throw new ArithmeticException("sphere at "+t);
            }
        }
        for(int c:new int[]{24,55}) for(String which:List.of("sphere","moving","shell","barrier","lowE","highE")) {
            double dry=.02/1.136;
            var law=material(24,which.equals("sphere")||which.equals("moving")?0:59e-6,
                    which.equals("barrier")?.001:.01,which.equals("lowE")?18410:which.equals("highE")?50180:25000,
                    .1,which.equals("sphere"));
            var p=new Immersion(seed(93,dry,.136,c),law,plain(.040,c));
            double[] data=c==24?new double[]{31,57,73,83,88,97}:new double[]{67,86,92,95,95,95};
            double initial=r(p.read());
            for(int i=0;i<TIMES.length;i++) {
                for(int t=i==0?0:TIMES[i-1];t<TIMES[i];t+=5) p.advance(5,c,3);
                var q=p.read(); guard(q); var h=q.shells().getFirst();
                double gain=q.storedKg()-q.bath().kg()-.020;
                row(comparison,which,c,TIMES[i]/60,100*gain/dry,100*gain/.020,data[i],water(q)/dry,
                        pow(r(q)/initial,3),q.bath().nativeKg()*1000,h.waterKg()/h.dryReferenceKg());
            }
        }
        String[] names={"excess","limited","demineralised","HCl","citrate","NaCl","CaCl2"};
        double[] rate={.034,.028,.039,.039,.050,.041,.061},plateau={.137,.405,.108,.100,.025,.095,.493};
        for(int i=0;i<rate.length;i++) {
            var model=new Relaxation(rate[i]/60,plateau[i],0);
            for(int m=0;m<=120;m+=5) row(relax,names[i],rate[i],plateau[i],m,model.remaining(m*60));
        }
    }
    public static void main(String[] args) throws Exception {
        var h=new Haricot(Path.of(args[0]));
        try {
            h.references();
            var sauce=h.sauce(true).observe();
            for(String v:List.of("delayed","early","unsoaked","warm","small","large","water","earlyBlank","lateBlank",
                    "permeable","barrier","wholeFit","lowE","highE","constant","fixed","sealedSolute","mobileSolute",
                    "n12","n48","dt1","dt10","skin4","skin16")) h.treatment(v,sauce,false);
            for(String v:List.of("delayed","early","unsoaked","warm","small","large","water","earlyBlank","lateBlank",
                    "lowE","highE","n12","n48","dt1","dt10")) h.treatment(v,sauce,true);
        } finally {
            for(var p:List.of(h.arms,h.heat,h.series,h.profiles,h.comparison,h.fits,h.relax)) {
                p.close(); if(p.checkError()) throw new IOException("CSV write failed");
            }
        }
    }
}
