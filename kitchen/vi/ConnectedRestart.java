import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import org.gastronomica.*;
import static org.gastronomica.Kitchen.*;
import static org.gastronomica.CellularSlab.*;
import static java.lang.StrictMath.*;

/** Kitchen integration under prescribed chamber and room boundaries. */
public final class ConnectedRestart {
    private static final Follow HOT=new Follow("oven",12,.9,.012,.14);
    private static final Exposure ROOM=new Exposure(new Forcing(Boundary.air(20,8,.9,.006,1200),20,0));
    private static final int SPLIT=480, END=1500;
    private final Path dir;
    private final boolean replay;

    private ConnectedRestart(Path path,boolean resume) { dir=path; replay=resume; }
    private static void check(boolean ok,String error) {
        if(!ok) throw new IllegalStateException(error);
    }
    private static String hash(byte[] buf) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(buf)); }
        catch(NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static void row(StringBuilder out,Object... values) {
        var line=new StringJoiner(",");
        for(Object v:values) {
            if(v instanceof Double x && !Double.isFinite(x)) throw new IllegalStateException("Nonfinite value");
            line.add(v.toString());
        }
        out.append(line).append('\n');
    }
    private static Kitchen load() {
        var oven=ExpansionStudy.oven(210);
        double tin=oven.holder("cup").tinC();
        oven.place("cup",false);
        var c=SeparationStudy.settings("closed");
        var column=new CellularSlab(SeparationStudy.prepare(c),ExpansionStudy.CUP,tin,c.n(),c.porosity(),
            c.law(),Transport.defaults(),MoistureMaterial.defaults(),c.mechanics());
        var annuli=SpatialStudy.body("closed",tin);
        var input=new Packet(ConnectedStudy.body("closed",tin).save());
        var k=new Kitchen(1);
        k.apply(new Kitchen.Oven("oven",new Packet(oven.save())),
            new Deform("column",new Packet(column.save()),4,HOT),
            new Deform("rings",new Packet(annuli.save()),4,HOT),
            new Deform("main",input,4,HOT),new Deform("moved",input,4,HOT));
        k.schedule(660,new Expose("moved",ROOM));
        k.schedule(820,new Expose("moved",HOT));
        k.schedule(960,new Expose("moved",ROOM));
        for(var id:List.of("main","column","rings")) k.schedule(1200,new Expose(id,ROOM));
        return k;
    }
    private static void verifyRollback(Kitchen k) {
        var before=k.save();
        try {
            k.apply(new Door("oven",true),new Expose("main",ROOM),new Divide("moved","part",.5));
            throw new IllegalStateException("Accepted unsupported operation");
        } catch(IllegalArgumentException expected) {
            check(Arrays.equals(before,k.save()),"Failed batch changed state");
        }
        var pending=k.schedule(k.tick()+2,new Export("main"));
        byte[] future=k.save();
        try {
            k.advanceTo(k.tick()+5);
            throw new IllegalStateException("Accepted unsupported future operation");
        } catch(IllegalArgumentException expected) {
            check(Arrays.equals(future,k.save()),"Failed interval changed state");
            k.cancel(pending);
        }
    }

    private static final class Evidence {
        final StringBuilder accounts=new StringBuilder("s,owner,tag,exposure,seconds,stored_kg,stored_J,in_kg,in_J,out_kg,out_J,heat_J,work_J,electric_J,conversion_J,events,pending,sha256\n");
        final StringBuilder bodies=new StringBuilder("s,owner,tin_C,depth_m,liquid_kg,vapor_kg,air_kg,dry_kg,gas_m3,gap_m3,contact_m2,interface_J,broken,detached,shape_J,material_J,peak_Pa,peak_C,support,in_air_kg,in_vapor_kg,out_air_kg,out_vapor_kg,evap_kg,condensed_kg\n");
        void observe(Kitchen k) {
            long s=k.tick();
            var a=k.account();
            row(accounts,s,"kitchen","GKI2","all",k.seconds(),a.storedKg(),a.storedJ(),a.inputKg(),a.inputJ(),
                a.exportedKg(),a.exportedJ(),a.boundaryJ(),0,a.electricJ(),a.conversionJ(),k.history().size(),
                k.pending().size(),hash(k.save()));
            var o=k.oven("oven");
            row(accounts,s,"oven","oven",o.open()?"open":"closed",o.seconds(),o.vaporKg(),
                o.airJ()+10500*o.wallC()+480*o.rackC()+21*k.tin("oven","cup").tinC(),0,0,
                o.ventKg()+o.gasKg(),o.ventJ()+o.gasJ(),-o.shellJ(),0,o.electricJ(),o.conversionJ(),"","","");
            for(String id:k.bodies()) {
                byte[] bytes=k.bodyFrame(id);
                var tag=new String(bytes,0,4,StandardCharsets.US_ASCII);
                var b=k.bodyBalance(id);
                List<Reading> rings;
                List<List<Cavities.Section>> geometry;
                List<Cavities.History> history;
                double[] areas;
                double shape=0;
                if(k.isAnnular(id)) {
                    var body=AnnularBody.restore(bytes);
                    rings=k.rings(id);
                    check(rings.equals(body.read()) && body.totals().equals(b),"Changed spatial frame");
                    geometry=body.geometry(); history=body.history();
                    areas=body.areasM2(); shape=body.shapeJ();
                    if(tag.equals("GRA2")) topology(s,id,body,rings);
                } else {
                    var slab=CellularSlab.restore(bytes);
                    rings=List.of(k.body(id));
                    check(rings.getFirst().equals(slab.read()) && slab.read().balance().equals(b),"Changed column");
                    geometry=List.of(slab.geometry()); history=List.of(slab.history());
                    areas=new double[]{ExpansionStudy.CUP.areaM2()};
                }
                row(accounts,s,id,tag,k.climate(id).equals(HOT)?"oven":"room",rings.getFirst().seconds(),
                    b.storedKg(),b.storageJ(),b.inAirKg()+b.inVaporKg(),b.inJ(),b.outAirKg()+b.outVaporKg(),
                    b.outJ(),b.heatJ(),b.atmosphereJ(),0,0,"","",hash(bytes));
                double v=0,liq=0,vap=0,air=0,dry=0,gas=0,gap=0,contact=0,cost=0,e=0,p=0,t=0,support=0;
                int broken=0,detached=0;
                for(int i=0;i<rings.size();i++) {
                    var r=rings.get(i);
                    check(r.seconds()==s && r.tinC()==rings.getFirst().tinC(),"Body or metal clock");
                    v+=areas[i]*r.layers().getLast().highM();
                    var h=history.get(i);
                    broken+=h.brokenBands(); detached+=h.detachedBands(); cost+=h.interfaceJ();
                    for(var g:geometry.get(i)) {
                        gap+=areas[i]*(g.gapHighM()-g.gapLowM());
                        contact+=g.contactM2();
                    }
                    for(var cell:r.layers()) {
                        liq+=cell.waterKg(); vap+=cell.vaporKg(); air+=cell.airKg(); dry+=cell.dryKg();
                        gas+=cell.gasM3(); support+=cell.dryKg()*cell.support();
                        p=max(p,cell.pressurePa()); t=max(t,cell.c());
                        e+=cell.enthalpyJ()+cell.elasticJ()+cell.airKg()*(1006*cell.c()-287.05*(cell.c()+273.15))
                            +cell.vaporKg()*(2674400+1735*(cell.c()-100)-461.5*(cell.c()+273.15));
                    }
                }
                row(bodies,s,id,rings.getFirst().tinC(),v/ExpansionStudy.CUP.areaM2(),liq,vap,air,dry,gas,
                    gap,contact,cost,broken,detached,shape,e,p,t,support/dry,b.inAirKg(),b.inVaporKg(),
                    b.outAirKg(),b.outVaporKg(),b.evaporatedKg(),b.condensedKg());
            }
        }
        final StringBuilder channels=new StringBuilder("s,owner,edges,components,opened,closed,moved_air_kg,moved_vapor_kg,moved_J,max_jump_Pa,face_J,gravity_J,peak_Pa,coupling_J,h0_m,h1_m,h2_m,h3_m\n");
        final StringBuilder edges=new StringBuilder("s,owner,left,right,aperture_m\n");
        final StringBuilder surfaces=new StringBuilder("s,owner,ring,cell,group,lower_m,upper_m,reaction_Pa,stress_Pa,energy_J,gas_m3,air_kg,vapor_kg,pressure_Pa,temp_C,area_m2\n");
        void topology(long s,String id,AnnularBody a,List<Reading> readings) {
            var v=a.communication();
            row(channels,s,id,v.edges(),v.components(),v.linksOpened(),v.linksClosed(),v.movedAirKg(),
                v.movedVaporKg(),v.movedJ(),v.maxJumpPa(),v.faceJ(),v.gravityJ(),v.peakPa(),a.couplingJ(),
                readings.get(0).layers().getLast().highM(),readings.get(1).layers().getLast().highM(),
                readings.get(2).layers().getLast().highM(),readings.get(3).layers().getLast().highM());
            for(var link:a.links()) row(edges,s,id,link.left(),link.right(),link.apertureM());
            var area=a.areasM2();
            for(var f:a.faces()) {
                var c=readings.get(f.ring()).layers().get(f.cell());
                row(surfaces,s,id,f.ring(),f.cell(),f.group(),f.lowerM(),f.upperM(),f.reactionPa(),
                    f.stressPa(),f.energyJ(),c.gasM3(),c.airKg(),c.vaporKg(),c.pressurePa(),c.c(),area[f.ring()]);
            }
        }
    }
    private void evidence(String name,byte[] data) throws IOException {
        Path file=dir.resolve(name);
        if(replay) check(Arrays.equals(data,Files.readAllBytes(file)),"Different replay at "+name);
        else Files.write(file,data,StandardOpenOption.CREATE_NEW);
    }
    private void record(String prefix,Evidence e) throws IOException {
        evidence(prefix+"-accounts.csv",e.accounts.toString().getBytes(StandardCharsets.UTF_8));
        evidence(prefix+"-bodies.csv",e.bodies.toString().getBytes(StandardCharsets.UTF_8));
        evidence(prefix+"-channels.csv",e.channels.toString().getBytes(StandardCharsets.UTF_8));
        evidence(prefix+"-ports.csv",e.edges.toString().getBytes(StandardCharsets.UTF_8));
        evidence(prefix+"-faces.csv",e.surfaces.toString().getBytes(StandardCharsets.UTF_8));
    }
    private Kitchen resume(String name) throws IOException {
        var bytes=Files.readAllBytes(dir.resolve(name+".gki"));
        var k=Kitchen.restore(bytes);
        check(Arrays.equals(k.save(),bytes),"Nonidentical restore "+name);
        return k;
    }
    private void advance(Kitchen k,int to) {
        if(replay) k.advanceTo(to);
        else while(k.tick()<to) k.advanceTo(min(to,k.tick()+7));
    }
    private void follow(Kitchen k,String arm) throws IOException {
        boolean door=arm.equals("opened");
        if(door) {
            k.apply(new Door("oven",true));
            k.schedule(500,new Door("oven",false));
        }
        var samples=new Evidence();
        for(int t=SPLIT;t<=END;t+=20) {
            advance(k,t);
            samples.observe(k);
            if(t==480 && door) evidence("pulse.gki",k.save());
            if(t==700 && !door) evidence("rest.gki",k.save());
        }
        evidence(arm+".gki",k.save());
        record(arm,samples);
    }
    private void configuration(Kitchen k) throws IOException {
        var law=AnnularBody.restore(k.bodyFrame("main")).cavityLaw();
        var s=new StringBuilder("throat_m,seal_m,vent,faces,normal_scale,gravity_m_s2,lateral_Pa\n");
        row(s,law.throatM(),law.sealM(),law.vent()?1:0,law.faces()?1:0,law.normalScale(),
            law.gravityMs2(),law.lateralPa());
        evidence("law.csv",s.toString().getBytes(StandardCharsets.UTF_8));
    }
    private void run() throws IOException {
        Kitchen direct;
        if(replay) direct=resume("mid");
        else {
            Files.createDirectory(dir);
            direct=load();
            var prior=new Evidence();
            for(int t=0;t<SPLIT;t+=20) {
                advance(direct,t);
                prior.observe(direct);
            }
            record("prior",prior);
            advance(direct,SPLIT);
        }
        configuration(direct);
        evidence("mid.gki",direct.save());
        var altered=replay?resume("mid"):direct.branch();
        verifyRollback(direct.branch());
        follow(direct,"closed");
        check(Arrays.equals(altered.save(),Files.readAllBytes(dir.resolve("mid.gki"))),"Cross-branch mutation");
        follow(altered,"opened");
        check(Arrays.equals(direct.save(),Files.readAllBytes(dir.resolve("closed.gki"))),"Cross-branch mutation");
        check(!Arrays.equals(direct.bodyFrame("main"),altered.bodyFrame("main")),"Absent branch effect");
        if(replay) {
            for(String start:List.of("rest","pulse")) {
                var continuation=resume(start);
                continuation.advanceTo(END);
                evidence(start.equals("rest")?"closed.gki":"opened.gki",continuation.save());
            }
            Files.writeString(dir.resolve("continuation.txt"),
                "Matched five GKI2 frames and both sets of continuation records.\n"+
                "Direct changes and delayed unsupported transfers rolled back byte for byte.\n"+
                "Rest and door checkpoints also reached matching terminal bytes in single advances.\n",
                StandardOpenOption.CREATE_NEW);
        }
    }
    public static void main(String[] args) throws IOException {
        if(args.length!=2 || !Set.of("prepare","resume").contains(args[0]))
            throw new IllegalArgumentException("ConnectedRestart prepare|resume DIRECTORY");
        new ConnectedRestart(Path.of(args[1]),args[0].equals("resume")).run();
    }
}
