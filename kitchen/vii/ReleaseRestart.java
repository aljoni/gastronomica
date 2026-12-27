import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.*;
import static org.gastronomica.Kitchen.*;

/** Save complete mechanical fixtures and compare with an uninterrupted control in a new JVM. */
public final class ReleaseRestart {
    private static final String OWNER="sample";
    private static final int RATE=128;
    private static final Exposure RACK=new Exposure(new CellularSlab.Forcing(
            Boundary.air(20,8,.9,.006,1200),20,0));
    private static void check(boolean ok,String why) {
        if(!ok) throw new IllegalStateException(why);
    }
    private static AxialAssembly.Law law(double strengthPa) {
        return new AxialAssembly.Law(1./131072,50000,strengthPa,1,500,0);
    }
    private static Kitchen heat() {
        var oven=ExpansionStudy.oven(210);
        var body=ConnectedStudy.body("closed",oven.holder("cup").tinC());
        oven.place("cup",false);
        Kitchen k=new Kitchen(4);
        k.apply(new Kitchen.Oven("source",new Packet(oven.save())),
                new Deform(OWNER,new Packet(body.save()),4,new Follow("source",12,.9,.012,.14)));
        k.advanceTo(1200*4);
        check(!AnnularBody.restore(k.bodyFrame(OWNER)).faces().isEmpty(),"No damaged interfaces at release");
        return k;
    }
    private static Kitchen load(byte[] prepared) {
        Kitchen k=new Kitchen(RATE);
        // A separate empty appliance tests event ordering alongside the sealed probe.
        var observer=new KitchenOven(new KitchenOven.Design(RATE,20,1200,.052,10500,480,2400,4,
                12,5,2,3,.015,.30,.05));
        observer.target(170);
        k.apply(new Kitchen.Oven("peer",new Packet(observer.save())),
                new Deform(OWNER,new Packet(prepared),RATE,RACK));
        k.schedule(1,new Door("peer",true));
        k.schedule(2,new Target("peer",160));
        k.schedule(2,new Door("peer",false));
        return k;
    }
    private static void unchanged(Kitchen k) {
        byte[] before=k.save();
        try {
            k.apply(new Door("peer",true),new Expose(OWNER,RACK));
            throw new IllegalStateException("Unimplemented reheating accepted");
        } catch(IllegalArgumentException ex) {
            check(Arrays.equals(before,k.save()),"Failed batch modified the clock or owner");
        }
        long token=k.schedule(2,new Divide(OWNER,"part",.5));
        byte[] pending=k.save();
        try {
            k.advanceTo(3);
            throw new IllegalStateException("Unimplemented division accepted");
        } catch(IllegalArgumentException ex) {
            check(Arrays.equals(pending,k.save()),"Failed advance modified an active probe");
            k.cancel(token);
        }
    }
    private static void observe(StringBuilder b,Kitchen k,String arm) {
        var s=k.releaseBalance(OWNER);
        var r=s.report();
        var a=k.account();
        check(Math.abs(s.seconds()-k.seconds())<1e-12,"Fixture clock drift");
        check(k.oven("peer").open()==(k.tick()==1),"Door ordering");
        check(Math.abs(a.massErrorKg())<1e-10 && Math.abs(a.energyErrorJ())<1e-5,"Kitchen balance");
        var line=new StringJoiner(",");
        for(Object item:new Object[]{arm,k.tick(),k.seconds(),s.seconds(),k.oven("peer").open(),
                k.pending().size(),r.broken(),r.massKg(),r.gasKg(),r.transferKg(),r.kineticJ(),r.energyJ(),
                r.pressureWorkJ(),r.lossJ(),s.storedKg(),s.storageJ(),s.massErrorKg(),s.energyErrorJ(),
                a.massErrorKg(),a.energyErrorJ()}) line.add(item.toString());
        b.append(line).append('\n');
    }
    private static void write(Path dir,String file,byte[] data) throws IOException {
        Files.write(dir.resolve(file),data,StandardOpenOption.CREATE_NEW);
    }
    private static void save(Path dir,String name,Kitchen k) throws IOException {
        write(dir,name+".gki",k.save());
    }
    private static byte[] read(Path dir,String name) throws IOException {
        return Files.readAllBytes(dir.resolve(name+".gki"));
    }
    private static void prepare(Path dir) throws IOException {
        Files.createDirectory(dir);
        var origin=heat();
        save(dir,"thermal",origin);
        byte[] data=origin.bodyFrame(OWNER);
        var base=load(data);
        save(dir,"base",base);
        var csv=new StringBuilder("arm,tick,kitchen_s,mechanical_s,peer_open,pending,broken,condensed_kg,"+
                "mobile_gas_kg,net_gas_kg,kinetic_J,mechanical_J,gauge_work_J,loss_J,stored_kg,storage_J,"+
                "probe_error_kg,probe_error_J,kitchen_error_kg,kitchen_error_J\n");
        for(String arm:List.of("sealed","alternative")) {
            boolean control=arm.equals("sealed");
            Kitchen k=base.branch();
            var rule=law(control?2000:200000);
            k.schedule(0,new Release(OWNER,rule));
            if(control) save(dir,"pending",k);
            var direct=AxialAssembly.from(AnnularBody.restore(data),rule);
            for(int i=0;i<=3;i++) {
                k.advanceTo(i);
                if(i>0) direct.advance(1./RATE);
                check(Arrays.equals(k.releaseSource(OWNER),data),"Source changed");
                check(Arrays.equals(k.releaseFrame(OWNER),direct.save()),"Motion differs from direct calculation");
                if(i==0) check(k.account().equals(base.account()),"Transition changed stocks");
                if(i==1) {
                    save(dir,control?"moving":"variant",k);
                    unchanged(k.branch());
                }
                observe(csv,k,arm);
            }
            save(dir,arm,k);
            check(Arrays.equals(read(dir,"base"),base.save()),"Branches share state");
        }
        write(dir,"release.csv",csv.toString().getBytes(StandardCharsets.UTF_8));
    }
    private static Kitchen restored(Path dir,String name) throws IOException {
        byte[] raw=read(dir,name);
        var k=Kitchen.restore(raw);
        check(Arrays.equals(raw,k.save()),"Different checkpoint "+name);
        return k;
    }
    private static void resume(Path dir) throws IOException {
        var original=restored(dir,"thermal").bodyFrame(OWNER);
        var base=restored(dir,"base");
        check(Arrays.equals(original,base.bodyFrame(OWNER)),"Different source");
        for(String start:List.of("pending","moving","variant")) {
            String end=start.equals("variant")?"alternative":"sealed";
            Kitchen k=restored(dir,start);
            k.advanceTo(3);
            check(Arrays.equals(k.releaseSource(OWNER),original),"Changed archived preparation");
            check(Arrays.equals(read(dir,end),k.save()),"Different terminal state from "+start);
        }
        base.apply(new Release(OWNER,law(200000)));
        base.advanceTo(3);
        check(Arrays.equals(read(dir,"alternative"),base.save()),"Branch changed after restart");
        write(dir,"continuation.txt",("Exact GKI2 continuation from pending, moving and variant.\n"+
                "Thermal origin, simultaneous peer events and independent rebranch checked.\n")
                .getBytes(StandardCharsets.UTF_8));
    }
    public static void main(String[] args) throws IOException {
        if(args.length!=2) throw new IllegalArgumentException("ReleaseRestart prepare|resume DIRECTORY");
        switch(args[0]) {
            case "prepare" -> prepare(Path.of(args[1]));
            case "resume" -> resume(Path.of(args[1]));
            default -> throw new IllegalArgumentException("Unknown action");
        }
    }
}
