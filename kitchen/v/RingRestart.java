import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import org.gastronomica.*;
import static org.gastronomica.Kitchen.*;
import static org.gastronomica.CellularSlab.*;
import static java.lang.StrictMath.*;

/** Three independent preparations. The chamber provides a shared
 * one-way forcing. The two continuations run in separate processes. */
public final class RingRestart {
    private static final Follow HEAT=new Follow("chamber",12,.9,.012,.14);
    private static final Exposure REST=new Exposure(new Forcing(Boundary.air(20,8,.9,.006,1200),20,0));
    private static final double AREA=PI*.032*.032;
    private static final String HEADER="tick,owner,climate,seconds,temperature_C,depth_m,gas_m3,gap_m3,interface_J,"
            +"broken,detached,stored_kg,stored_J,in_kg,in_J,out_kg,out_J,electric_J,heat_J,work_J,"
            +"conversion_J,operations,pending,state_sha256,rings,axis_m,rim_m,contact_m2,max_move_m,shape_J,ring_storage_J";

    private static Kitchen start() {
        var o=ExpansionStudy.oven(210);
        double hot=o.holder("cup").tinC();
        o.place("cup",false);
        var legacy=new CellularSlab(ExpansionStudy.prepare(ExpansionStudy.settings("closed")),
                ExpansionStudy.CUP,hot,16,.035,new Network(20,15000,5,.016,1500,0,0),
                Transport.defaults(),MoistureMaterial.defaults(),new Cavities.Law(1e-16,1e-8,.25,.05,50,4));
        var seed=new Packet(SpatialStudy.body("closed",hot).save());
        // Two physically distinct admissions. Each is charged to the ledger.
        var k=new Kitchen(1);
        k.apply(new Kitchen.Oven("chamber",new Packet(o.save())),
                new Deform("main",seed,4,HEAT),
                new Deform("moved",seed,4,HEAT),
                new Deform("legacy",new Packet(legacy.save()),4,HEAT));
        k.schedule(660,new Expose("moved",REST));
        k.schedule(820,new Expose("moved",HEAT));
        k.schedule(960,new Expose("moved",REST));
        k.schedule(1200,new Expose("main",REST));
        k.schedule(1200,new Expose("legacy",REST));
        return k;
    }
    private static void rejected(Kitchen k) {
        var before=k.save();
        try {
            k.apply(new Expose("main",REST),new Blend("main","moved","joined","chamber"));
            throw new IllegalStateException("Unexpected transfer");
        } catch(IllegalArgumentException expected) {
            if(!Arrays.equals(before,k.save())) throw new IllegalStateException("Partial commit");
        }
    }
    private static String digest(byte[] data) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)); }
        catch(NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static void writeSnapshot(PrintWriter w,Kitchen k) {
        var a=k.account();
        var o=k.oven("chamber");
        ExpansionStudy.row(w,k.tick(),"kitchen","all",k.seconds(),"","","","","","","",a.storedKg(),a.storedJ(),
                a.inputKg(),a.inputJ(),a.exportedKg(),a.exportedJ(),a.electricJ(),a.boundaryJ(),0,
                a.conversionJ(),k.history().size(),k.pending().size(),digest(k.save()),"","","","","","","");
        ExpansionStudy.row(w,k.tick(),"chamber",o.open()?"open":"closed",o.seconds(),o.airC(),"","","","","","",
                o.vaporKg(),o.airJ()+10500*o.wallC()+480*o.rackC()+21*k.tin("chamber","cup").tinC(),
                0,0,o.ventKg()+o.gasKg(),o.ventJ()+o.gasJ(),o.electricJ(),-o.shellJ(),0,o.conversionJ(),"","","","","","","","","","");
        for(var id:k.bodies()) {
            byte[] bytes=k.bodyFrame(id);
            List<Reading> readings;
            List<List<Cavities.Section>> geometry;
            List<Cavities.History> history;
            double[] areas,radii;
            double shape=0;
            var b=k.bodyBalance(id);
            if(k.isAnnular(id)) {
                AnnularBody body=AnnularBody.restore(bytes);
                readings=body.read(); geometry=body.geometry(); history=body.history();
                areas=body.areasM2(); radii=body.radiiM(); shape=body.shapeJ();
                if(!readings.equals(k.rings(id)) || !body.totals().equals(b))
                    throw new IllegalStateException("Changed spatial reading");
            } else {
                var s=CellularSlab.restore(bytes);
                readings=List.of(s.read()); geometry=List.of(s.geometry()); history=List.of(s.history());
                areas=new double[]{AREA}; radii=new double[]{0,.032};
                if(!s.read().equals(k.body(id)) || !s.read().balance().equals(b))
                    throw new IllegalStateException("Changed column reading");
            }
            double volume=0,gas=0,gap=0,interfaceJ=0,contact=0,move=0;
            int broken=0,detached=0;
            int n=readings.size();
            for(int i=0;i<n;i++) {
                var r=readings.get(i);
                var h=history.get(i);
                var g=geometry.get(i);
                if(r.seconds()!=k.seconds()) throw new IllegalStateException("Body clock");
                volume+=areas[i]*r.layers().getLast().highM();
                for(var cell:r.layers()) gas+=cell.gasM3();
                for(var f:g) {
                    gap+=areas[i]*(f.gapHighM()-f.gapLowM());
                    contact+=f.contactM2();
                }
                interfaceJ+=h.interfaceJ();
                broken+=h.brokenBands(); detached+=h.detachedBands();
                move=max(move,abs(radii[i]-radii[n]*i/n));
            }
            var r=readings.getFirst();
            ExpansionStudy.row(w,k.tick(),id,k.climate(id).equals(HEAT)?"oven":"room",r.seconds(),r.tinC(),
                    volume/AREA,gas,gap,interfaceJ,broken,detached,
                    b.storedKg(),b.storageJ(),b.inAirKg()+b.inVaporKg(),b.inJ(),
                    b.outAirKg()+b.outVaporKg(),b.outJ(),0,b.heatJ(),b.atmosphereJ(),0,"","",digest(bytes),
                    n,r.layers().getLast().highM(),readings.getLast().layers().getLast().highM(),contact,move,shape,
                    readings.stream().mapToDouble(q->q.balance().storageJ()).sum());
        }
    }
    private static void save(Path dir,String name,Kitchen k,boolean replay) throws IOException {
        var file=dir.resolve(name+".gki");
        if(!replay) Files.write(file,k.save(),StandardOpenOption.CREATE_NEW);
        else if(!Arrays.equals(k.save(),Files.readAllBytes(file)))
            throw new IllegalStateException("Changed continuation at "+name);
    }
    private static void record(Path dir,boolean replay) throws IOException {
        if(!replay) Files.createDirectory(dir);
        var k=replay?Kitchen.restore(Files.readAllBytes(dir.resolve("mid.gki"))):start();
        var log=dir.resolve(replay?"replay.csv":"direct.csv");
        try(var w=new PrintWriter(Files.newBufferedWriter(log,StandardOpenOption.CREATE_NEW))) {
            w.print(HEADER+"\n");
            for(int t=(int)k.tick();t<=1500;t+=20) {
                if(replay) k.advanceTo(t);
                else while(k.tick()<t) k.advanceTo(min(t,k.tick()+7));
                if(t==480) { rejected(k); save(dir,"mid",k,replay); }
                if(t==700) save(dir,"rest",k,replay);
                writeSnapshot(w,k);
            }
            save(dir,"end",k,replay);
            if(w.checkError()) throw new IOException("Trace write");
        }
        var branch=Kitchen.restore(Files.readAllBytes(dir.resolve("mid.gki")));
        branch.apply(new Door("chamber",true));
        branch.schedule(500,new Door("chamber",false));
        var dialogue=new StringWriter();
        try(var w=new PrintWriter(dialogue)) {
            w.print(HEADER+"\n");
            for(int t=480;t<=1500;t+=20) {
                if(replay) while(branch.tick()<t) branch.advanceTo(min(t,branch.tick()+11));
                else branch.advanceTo(t);
                if(t==500) save(dir,"shut",branch,replay);
                writeSnapshot(w,branch);
            }
        }
        if(!replay) Files.writeString(dir.resolve("opened.csv"),dialogue.toString(),StandardOpenOption.CREATE_NEW);
        else if(!dialogue.toString().equals(Files.readString(dir.resolve("opened.csv"))))
            throw new IllegalStateException("Changed intervention");
        save(dir,"opened",branch,replay);
        if(Arrays.equals(k.bodyFrame("main"),branch.bodyFrame("main")))
            throw new IllegalStateException("Intervention not transmitted");
        if(replay) {
            var rest=Kitchen.restore(Files.readAllBytes(dir.resolve("rest.gki")));
            rest.advanceTo(1500);
            save(dir,"end",rest,true);
            List<String> full=Files.readAllLines(dir.resolve("direct.csv"));
            List<String> later=Files.readAllLines(log);
            if(!full.subList(1+24*5,full.size()).equals(later.subList(1,later.size())))
                throw new IllegalStateException("Changed trajectory");
        }
        System.out.println(replay?"Matched fresh restart, re-entry, intervention, end state and sampled frames.":
                "Recorded three active specimens and two continuations with rollback.");
    }
    public static void main(String[] args) throws IOException {
        if(args.length!=2 || !Set.of("prepare","resume").contains(args[0]))
            throw new IllegalArgumentException("RingRestart prepare|resume OUTPUT");
        record(Path.of(args[1]),args[0].equals("resume"));
    }
}
