import java.nio.file.*;
import java.io.*;
import java.util.*;
import org.gastronomica.*;
import org.gastronomica.Kitchen.*;
import org.gastronomica.oil.OilTransfer.*;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/** Protocol and data export only. All evolution, ownership and transfers are in Core. */
public final class Integrated {
    static final int SOAK=10800, FORK=400, END=1500;
    static final Ingredients C=Ingredients.builtIn();
    static final Boundary AIR=Boundary.air(22,8,.9,.006,1200);
    static final Zone QUIET=new Zone("insulated",Environment.insulated(),Action.REST,0);
    static final Zone COOL=new Zone("bench",new Environment(22,.15,.000003,.4),Action.REST,0);
    static final Zone HEAT=new Zone("heater",new Environment(96,2,.00001,.4),Action.STIR,.4);
    static final Zone POT=new Zone("pot",new Environment(95,2,.000015,.25),Action.STIR,.5);
    private static void require(boolean b,String description) {
        if(!b) throw new AssertionError(description);
    }
    static Import admit(String id, Zone z, Mixture m) { return new Import(id,z.id(),new Packet(m.save())); }
    static Mixture material(String name,double kg,double t) { return new Mixture().add(C.get(name),kg,t); }
    static void at(Kitchen k,int seconds,Task... actions) {
        for(var a:actions) k.schedule((long)(SOAK+seconds)*k.hz(),a);
    }
    static Bath start(int hz) {
        var solid=new Immersion.Solid(100,.0215/1.1032,.1032,.01,1450,1700,.05,24);
        var law=new Immersion.Law(24,59e-6,.01,16,1.7216506500799336e-10,25000,1.1437,.1,.4,250,false);
        return new Bath("bath",solid,law,new Immersion.Liquid(.100,0,0,0,0,0,24),4,24,3,hz);
    }
    static Kitchen world(Path root,int hz,int bathHz,int panHz) throws IOException {
        var k=new Kitchen(hz);
        k.apply(QUIET,COOL,HEAT,POT,start(bathHz));
        var tomato=material("tomato",.060,22).add(C.get("salt"),.0005,22);
        at(k,0,new Kitchen.Oven("oven",new Packet(Files.readAllBytes(root.resolve("oven/loaded.gko")))),
                new Plate("plate",22,700,900,2.5,22,170,panHz),new Drive("bath",95,1.5),
                admit("sauce",POT,tomato));
        var strip=StripTrial.start(new Experiment.Sample("bacon",19383,4,8,40,true),
                new Experiment.Exposure(170,22,310,true,false),"dry",StripTrial.COUNT).strip().body();
        at(k,180,new Mount("plate","first",new Packet(strip.save())));
        for(int t:new int[]{300,420,540}) at(k,t,new Turn("plate"));
        at(k,660,new Unload("plate",AIR),new Target("plate",184));
        var m=new OilPan.Model(new Oil(829.1,.0037),new Meniscus(10e-6,.0246,60),
                new Texture(new Meniscus(50e-6,.0246,60),150e-6,60e-6),
                2e-15,.0005,.0001,250,.17,250,0,true);
        var columns=EggFixture.egg(40).stream().map(f->new Packet(f.save())).toArray(Packet[]::new);
        at(k,720,new Coating("plate","second",columns,m,new Experiment.Exposure(184,22,250,true,false).face(true),AIR));
        at(k,920,new Lift("plate"));
        at(k,250,admit("water",QUIET,material("water",.200,70)),
                admit("ice",QUIET,material("water",.04,-12)),new Contact("water","ice","calorimeter",1));
        at(k,300,admit("parent",QUIET,material("egg_white",.048,12)),
                new Divide("parent","warm",.25),new Move("warm","heater"));
        at(k,480,new Blend("parent","warm","joint","bench"));
        at(k,600,new Pour("sauce","bath",.00036,Immersion.Projection.SUSPENSION));
        at(k,1200,new Target("oven",0),new Place("oven","cup",false),new Drive("bath",22,.2));
        return k;
    }
    static void go(Kitchen k,int seconds) { k.advanceTo((long)(SOAK+seconds)*k.hz()); }
    static void reject(Kitchen k,Import test) {
        byte[] old=k.save();
        try {
            k.apply(new Door("oven",true),test,new Pour(test.id(),"bath",0,Immersion.Projection.SUSPENSION));
            throw new AssertionError("Invalid projection accepted");
        } catch(IllegalArgumentException expected) {
            require(expected.getMessage().contains("bath"),expected.toString());
            require(Arrays.equals(k.save(),old),"Partial failure");
            System.out.println("Rejected "+test.id()+" with byte-identical rollback: "+expected.getMessage());
        }
    }
    static void write(PrintWriter o,Object... values) {
        var r=new StringJoiner(",");
        for(Object v:values) {
            if(v instanceof Double d && !Double.isFinite(d)) throw new AssertionError("Nonfinite value");
            r.add(v==null?"":v.toString());
        }
        o.print(r+"\n");
    }
    static PrintWriter file(Path dir,String name,String header) throws IOException {
        var out=new PrintWriter(Files.newBufferedWriter(dir.resolve(name),StandardOpenOption.CREATE_NEW));
        write(out,header);
        return out;
    }
    static void snapshots(Kitchen k,PrintWriter out,String arm,int t) {
        var b=k.bath("bath"); var l=b.bath();
        var centre=b.shells().getFirst();
        var oven=k.oven("oven"); var cup=k.tin("oven","cup"); var p=cup.profile();
        double mid=ThermalProbe.atM(p,p.geometry().lengthM()/2,Boundary.insulated(),Boundary.insulated());
        var plate=k.plate("plate"); var oil=plate.oil().orElse(null);
        var ice=t<250?null:k.contact("calorimeter");
        var a=k.account(); double bulkKg=0,bulkJ=0;
        for(String id:k.batches()) {
            var m=k.batch(id); bulkKg+=m.massKg(); bulkJ+=m.unfrozenEnthalpyJ();
        }
        var sauce=k.batches().contains("sauce")?k.batch("sauce"):null;
        var warm=k.batches().contains("warm")?k.batch("warm"):null;
        var joint=k.batches().contains("joint")?k.batch("joint"):null;
        require(k.seconds()==SOAK+t && b.seconds()==k.seconds() && plate.seconds()==t && oven.seconds()==1810+t,
                "Owner clock mismatch");
        if(t>=180) require(k.strip("plate","first",0,0).seconds()==t-180,"Detached strip age");
        if(t>=720) require(k.region("plate",0).host().seconds()==t-720,"Second load age");
        write(out,arm,t,k.seconds(),k.tick(),k.pending().size(),oven.open()?1:0,oven.heating()?1:0,
                oven.airC(),oven.wallC(),oven.rackC(),cup.tinC(),mid,p.massKg(),p.waterKg(),p.balance().storedJ(),
                oven.vaporKg(),oven.airJ(),plate.plateC(),plate.panWaterKg(),plate.panFatKg(),plate.receiverJ(),
                plate.stripsKg(),plate.stripsWaterKg(),plate.stripsJ(),plate.attached().isPresent()?1:0,
                plate.lifted()?1:0,oil==null?null:oil.surfaceKg(),oil==null?null:oil.absorbedKg(),
                oil==null?null:oil.storedKg(),oil==null?null:oil.storageJ(),
                l.kg(),l.waterKg(),l.tempC(),l.joules(),l.acidKg(),l.saltKg(),l.nativeKg(),
                b.storedKg()-l.kg(),b.storedJ()-l.joules(),centre.tempC(),centre.waterKg()/centre.dryReferenceKg(),
                b.shells().getLast().outerM(),b.externalJ(),b.massErrorKg(),b.energyErrorJ(),
                sauce==null?null:sauce.temperatureC(),sauce==null?null:sauce.massKg(),
                ice==null?null:ice.iceKg(),ice==null?null:ice.liquidC(),ice==null?0:ice.enthalpyJ(),
                warm==null?null:warm.temperatureC(),warm==null?null:k.batch("parent").temperatureC(),
                joint==null?null:joint.temperatureC(),joint==null?null:joint.texture().denatured(),
                bulkKg,bulkJ,a.inputKg(),a.inputJ(),a.storedKg(),a.storedJ(),a.electricJ(),a.boundaryJ(),
                a.conversionJ(),a.exportedKg(),a.exportedJ(),a.massErrorKg(),a.energyErrorJ());
    }
    private static final String FIELDS="arm,t_s,kitchen_s,tick,pending,door,heater,air_C,wall_C,rack_C,tin_C,centre_C,batter_kg,batter_water_kg,batter_J,vapour_kg,air_J,pan_C,pan_water_kg,pan_fat_kg,receiver_J,strip_kg,strip_water_kg,strip_J,attached,lifted,film_kg,pore_kg,oil_system_kg,oil_system_J,bath_kg,bath_water_kg,bath_C,bath_J,bath_acid_kg,bath_salt_kg,bath_native_kg,seeds_kg,seeds_J,seed_C,centre_X,radius_m,bath_flux_J,immersion_error_kg,immersion_error_J,sauce_C,sauce_kg,ice_kg,water_C,pair_J,heated_C,insulated_C,blend_C,denatured,bulk_kg,bulk_J,in_kg,in_J,stored_kg,stored_J,power_J,boundary_J,conversion_J,out_kg,out_J,residual_kg,residual_J";
    static void events(Path dest,String arm,Kitchen k) throws IOException {
        try(var a=file(dest,arm+"-events.csv","t_s,tick,seq,operation,admit_kg,admit_J,remove_kg,remove_J");
            var b=file(dest,arm+"-owners.csv","t_s,seq,operation,side,id,location,age_s,mass_kg,temp_C,water_kg,fat_kg,salt_kg,protein_kg,denatured,gelatinized,evaporated_kg,sensible_J,ice_kg,enthalpy_J")) {
            for(var e:k.history()) {
                var ev=e.event();String op=ev.operation().getClass().getSimpleName();
                double t=(double)ev.tick()/k.hz()-SOAK;
                write(a,t,ev.tick(),ev.order(),op,e.admittedKg(),e.admittedJ(),e.removedKg(),e.removedJ());
                for(String phase:List.of("before","after")) for(var s:phase.equals("before")?e.before():e.after()) {
                    var q=s.observation();
                    write(b,t,ev.order(),op,phase,s.id(),s.zone(),q.seconds(),q.massKg(),q.temperatureC(),
                            q.kg(WATER),q.kg(FAT),q.kg(SALT),q.kg(PROTEIN),q.texture().denatured(),
                            q.texture().gelatinized(),q.ledger().evaporatedKg(),q.temperatureC()*q.heatCapacityJPerK(),q.iceKg(),
                            q.temperatureC()*q.heatCapacityJPerK()-333600*q.iceKg());
                }
            }
            require(!a.checkError()&&!b.checkError(),"Event write failed");
        }
    }
    static void persist(Path dest,String name,Kitchen k) throws IOException {
        Files.write(dest.resolve(name+".gki"),k.save(),StandardOpenOption.CREATE_NEW);
    }
    static Kitchen run(Path dest,String name,Kitchen k,int initial) throws IOException {
        System.out.println("Recording "+name);
        try(var out=file(dest,name+".csv",FIELDS)) {
            for(int t=initial;t<=END;t++) {
                go(k,t);
                if(name.equals("closed") && (t==FORK||t==780||t==980)) persist(dest,"at-"+t,k);
                if(t==1200) require(k.oven("oven").targetC()==0 && !k.tin("oven","cup").inside(),"rest");
                snapshots(k,out,name,t);
            }
            require(!out.checkError(),"Record write failed");
        }
        events(dest,name,k);
        persist(dest,name,k);
        return k;
    }
    public static void main(String[] args) throws Exception {
        Path root=Path.of(args[0]),dest=Files.createDirectory(Path.of(args[1]));
        switch(args[2]) {
            case "reference" -> {
                var k=world(root,1,1,8);
                persist(dest,"start",k);
                try(var h=file(dest,"soak.csv","time_s,centre_C,centre_X,bath_kg,stored_kg,external_J,error_J")) {
                    for(int t=0;t<SOAK;t+=300) {
                        k.advanceTo(t); var r=k.bath("bath"); var a=r.shells().getFirst();
                        write(h,t,a.tempC(),a.waterKg()/a.dryReferenceKg(),r.bath().kg(),r.storedKg(),r.externalJ(),r.energyErrorJ());
                    }
                    require(!h.checkError(),"Soak write failed");
                }
                run(dest,"closed",k,0);
            }
            case "fine" -> run(dest,"fine",world(root,2,2,16),0);
            case "open","held","resume" -> {
                Path base=Path.of(args[3]);
                var k=Kitchen.restore(Files.readAllBytes(base.resolve("at-400.gki")));
                if(args[2].equals("open")) {
                    at(k,480,new Door("oven",true)); at(k,500,new Door("oven",false));
                    run(dest,"open",k,FORK);
                } else if(args[2].equals("held")) {
                    var pour=k.pending().stream().filter(e->e.operation() instanceof Pour).findFirst().orElseThrow();
                    k.cancel(pour.order());
                    at(k,600,new Move("sauce","bench"));
                    at(k,900,pour.operation());
                    run(dest,"held",k,FORK);
                } else {
                    reject(k,admit("ice_test",QUIET,material("water",.01,-5)));
                    reject(k,admit("solid_test",QUIET,material("butter",.01,4)));
                    reject(k,admit("liquid_test",QUIET,material("butter",.01,65)));
                    // Different observation cadence with three separate restarts.
                    for(int t:new int[]{780,980,END}) {
                        go(k,t);
                        byte[] standard=Files.readAllBytes(base.resolve(t==END?"closed.gki":"at-"+t+".gki"));
                        require(Arrays.equals(standard,k.save()),"Continuation at "+t);
                        System.out.println("Restored state equals uninterrupted run at "+t+" s");
                        k=Kitchen.restore(standard);
                    }
                    persist(dest,"resumed",k);
                }
            }
            default -> throw new IllegalArgumentException("Unknown arm");
        }
    }
}
