import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import org.gastronomica.*;
import static org.gastronomica.Kitchen.*;
import static org.gastronomica.CellularSlab.*;
import static java.lang.StrictMath.*;

/** Three independent preparations. The chamber is an observed forcing, not
 * a common source of matter. The two continuations run in separate processes. */
public final class Restart {
    private static final Follow HEAT=new Follow("chamber",12,.9,.012,.14);
    private static final Exposure REST=new Exposure(new Forcing(Boundary.air(20,8,.9,.006,1200),20,0));
    private static final Ingredients BOOK=Ingredients.builtIn();
    private static final double RAD=.032;
    private static final CellularSlab.Vessel CUP=new CellularSlab.Vessel(
            PI*RAD*RAD,2*PI*RAD,.030,21,100,25,.008,.85);
    private static final String HEADER="tick,owner,climate,seconds,temperature_C,depth_m,gas_m3,gap_m,interface_J,"
            +"broken,detached,stored_kg,stored_J,in_kg,in_J,out_kg,out_J,electric_J,heat_J,work_J,"
            +"conversion_J,operations,pending,state_sha256";

    private static Packet load(double tinC,boolean legacy) {
        var batch=new Mixture().add(BOOK.get("flour"),.010,20).add(BOOK.get("egg"),.014,20)
                .add(BOOK.get("milk"),.016,20).advance(60,Environment.insulated(),Action.STIR,.8).rest(540);
        var transport=Transport.defaults();
        var material=MoistureMaterial.defaults();
        var network=new Network(20,15000,5,.016,1500,legacy?50:0,legacy?.01:0);
        var specimen=legacy?new CellularSlab(batch,CUP,tinC,16,.035,network,transport,material):
                new CellularSlab(batch,CUP,tinC,16,.035,network,transport,material,
                        new Cavities.Law(1e-16,1e-8,.25,.05,50,4));
        return new Packet(specimen.save());
    }
    private static Kitchen start() {
        var o=new KitchenOven(new KitchenOven.Design(8,20,1200,.052,10500,480,2400,4,12,5,2,3,.015,.30,.05));
        o.register("reference",new KitchenOven.Tin(21,.008,.14,100),20,true);
        o.target(210); o.advance(8*1800); o.door(true); o.advance(8*10); o.door(false);
        double hot=o.holder("reference").tinC();
        o.place("reference",false);
        var k=new Kitchen(1);
        k.apply(new Kitchen.Oven("chamber",new Packet(o.save())),
                new Deform("main",load(hot,false),4,HEAT),
                new Deform("moved",load(hot,false),8,HEAT),
                new Deform("legacy",load(hot,true),4,HEAT));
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
    private static void row(PrintWriter w,Object... values) {
        StringJoiner line=new StringJoiner(",");
        for(Object x:values) line.add(x.toString());
        w.print(line+"\n");
    }
    private static void writeSnapshot(PrintWriter w,Kitchen k) {
        var a=k.account();
        var o=k.oven("chamber");
        row(w,k.tick(),"kitchen","all",k.seconds(),"","","","","","","",a.storedKg(),a.storedJ(),
                a.inputKg(),a.inputJ(),a.exportedKg(),a.exportedJ(),a.electricJ(),a.boundaryJ(),0,
                a.conversionJ(),k.history().size(),k.pending().size(),digest(k.save()));
        row(w,k.tick(),"chamber",o.open()?"open":"closed",o.seconds(),o.airC(),"","","","","","",
                o.vaporKg(),o.airJ()+10500*o.wallC()+480*o.rackC()+21*k.tin("chamber","reference").tinC(),
                0,0,o.ventKg()+o.gasKg(),o.ventJ()+o.gasJ(),o.electricJ(),-o.shellJ(),0,o.conversionJ(),"","","");
        for(var id:k.bodies()) {
            byte[] bytes=k.bodyFrame(id);
            var s=CellularSlab.restore(bytes);
            var r=k.body(id);
            if(!s.read().equals(r)) throw new IllegalStateException("Incomplete reading");
            var b=r.balance();
            var h=id.equals("legacy")?null:s.history();
            row(w,k.tick(),id,k.climate(id).equals(HEAT)?"oven":"room",r.seconds(),r.tinC(),
                    r.layers().getLast().highM(),r.layers().stream().mapToDouble(Layer::gasM3).sum(),
                    h==null?"":s.geometry().stream().mapToDouble(g->g.gapHighM()-g.gapLowM()).sum(),
                    h==null?"":h.interfaceJ(),h==null?"":h.brokenBands(),h==null?"":h.detachedBands(),
                    b.storedKg(),b.storageJ(),b.inAirKg()+b.inVaporKg(),b.inJ(),
                    b.outAirKg()+b.outVaporKg(),b.outJ(),0,b.heatJ(),b.atmosphereJ(),0,"","",digest(bytes));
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
            throw new IllegalArgumentException("Restart prepare|resume OUTPUT");
        record(Path.of(args[1]),args[0].equals("resume"));
    }
}
