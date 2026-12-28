package org.gastronomica.studio;

import org.gastronomica.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;

import static java.nio.charset.StandardCharsets.UTF_8;

/** End-to-end experiment through the public API. Run create and resume in separate JVMs. */
public final class SessionSpatialCheck {
    private static final int BOARD = 1, BOWL = 2, PAN = 3;
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }
    private static void near(double a, double b, double tolerance, String why) {
        check(Math.abs(a-b) < tolerance, why + " " + a + " vs " + b);
    }
    private static void reject(Runnable attempt) {
        try { attempt.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Accepted unsupported operation");
    }
    @FunctionalInterface interface FileOperation { void run() throws IOException; }
    private static void rejectFile(FileOperation operation) {
        try { operation.run(); }
        catch (IOException expected) { return; }
        throw new AssertionError("Accepted damaged or legacy overwrite");
    }
    private static void balance(Session s) {
        var a = s.account();
        near(a.massErrorKg(), 0, 1e-9, "Mass balance");
        near(a.energyErrorJ(), 0, 1e-4, "Energy balance");
        if (s.bed() != null) {
            var p = s.bed();
            check(p.seconds() == s.panAge(), "Spatial clock");
            near(p.massKg(), s.at(s.panStation()).massKg(), 1e-12, "Owner mass");
            near(p.temperatureC(), s.at(s.panStation()).temperatureC(), 1e-9, "Owner temperature");
        }
    }
    private static void record(Session s, Path out, String name) throws IOException {
        balance(s);
        s.save(out.resolve(name + ".gstudio"));
        s.export(out.resolve(name + ".tsv"));
        System.out.printf(Locale.ROOT, "%s at %.0f s, station %d, spatial age %d s, residuals %.4g kg / %.4g J%n",
                name, s.seconds(), s.panStation(), s.panAge(), s.account().massErrorKg(),s.account().energyErrorJ());
    }
    private static void match(Session s, Path out, String name) throws IOException {
        balance(s);
        Path copy = out.resolve("copy.gstudio");
        s.save(copy);
        check(Files.mismatch(copy, out.resolve(name+".gstudio")) == -1, "Diverged at " + name);
    }

    private static Session prepare() {
        var s = new Session();
        s.add(BOWL, "egg", 80, 20);
        s.add(4, "water", 110, 20);
        s.heat(4, 100);
        s.stir(BOWL, true);
        s.advance(7);
        s.stir(BOWL, false);
        s.move(BOWL, PAN);
        s.heat(PAN, 125);
        var before = s.at(PAN);
        var a = s.account();
        s.projectPan();
        var after = s.at(PAN);
        check(s.at(BOWL) == null && s.panStation() == PAN && s.name(PAN).equals("egg"), "Ownership");
        for (var c : Component.values()) near(before.kg(c), after.kg(c), 1e-12, c.name());
        near(before.temperatureC(), after.temperatureC(), 1e-9, "Projection temperature");
        near(before.seconds(), after.seconds(), 1e-10, "Preparation history");
        near(before.texture().dispersed(), after.texture().dispersed(), 1e-10, "Mix history");
        check(before.texture().dispersed() > 0, "No bulk mixing effect");
        near(before.volumeM3(), after.volumeM3(), 1e-12, "Initial volume");
        near(before.ledger().evaporatedKg(), after.ledger().evaporatedKg(), 1e-12, "Earlier loss");
        near(a.storedJ(), s.account().storedJ(), 1e-5, "Transfer energy");
        near(a.exportedKg(), s.account().exportedKg(), 1e-10, "Double counted transfer");
        balance(s);
        return s;
    }
    private static void continueRun(Session s, boolean grouped) {
        var start = s.seconds();
        var before = s.bed().travelM();
        s.stroke(79,6,-79,6);
        check(s.bed().travelM() > before, "No displacement during stroke");
        s.heat(PAN,145);
        if (grouped) s.advance(8);
        else for (int i=0; i<8; i++) s.advance(1);
        s.stroke(-76,-11,76,-11);
        check(s.seconds() == start + 10 && s.at(4).seconds() == s.seconds(), "Shared advancement");
        check(s.tinElapsedSeconds() == s.panAge(), "Tin and bed out of step");
        var last = s.bed();
        s.move(PAN, BOARD);
        check(s.bed().equals(last) && s.at(PAN) == null && s.panStation() == BOARD, "State after transfer");
        s.advance(5);
        check(s.bed().temperatureC() != last.temperatureC(), "No evolution on board");
        balance(s);
    }
    private static void create(Path out) throws Exception {
        Files.createDirectory(out);
        var s = prepare();
        record(s,out,"spread");
        s.addTin(10,15,15,20,24,8);
        s.tinHeat(180);
        s.advance(60);
        s.stroke(-80,0,80,0);
        check(s.bed().travelM()>0 && s.bed().seconds()==61, "No mechanical response");
        record(s,out,"stroke");
        reject(s::projectPan);
        reject(() -> s.advance(900));
        reject(() -> s.move(PAN,4));
        reject(() -> s.move(4,PAN));
        reject(() -> s.stir(PAN,true));
        reject(() -> s.add(PAN,"water",10,20));
        reject(() -> s.split(PAN,BOARD,.5));
        reject(() -> s.split(4,PAN,.5));
        reject(() -> s.stroke(-101,0,90,0));
        reject(() -> s.stroke(Double.NaN,0,90,0));
        reject(() -> s.stroke(1,2,1,3));
        reject(() -> s.heat(PAN,221));
        match(s,out,"stroke");
        continueRun(s, true);
        record(s,out,"board");
        reject(() -> s.stroke(-70,0,70,0));
        reject(() -> s.stir(BOARD,true));
        match(s,out,"board");
        s.verify();
        s.heat(PAN,230);
        reject(() -> s.move(BOARD,PAN));
        s.heat(PAN,150);
        s.add(PAN,"water",100,20);
        reject(() -> s.move(BOARD,PAN));
        s.remove(PAN);
        s.move(BOARD,PAN);
        s.advance(2);
        s.remove(PAN);
        check(s.panStation()==-1 && s.bed()==null && s.at(PAN)==null && s.panAge()==0, "No sheet after export");
        check(s.spatialSecondsLeft()==822, "Cumulative clock");
        s.add(PAN,"egg_white",60,20);
        s.projectPan();
        s.advance(1);
        record(s,out,"second");
        s.verify();

        var rollback = prepare();
        rollback.remove(4);
        rollback.add(4,"milk",100,20);
        rollback.heat(4,180);
        rollback.save(out.resolve("rollback.gstudio"));
        reject(() -> rollback.advance(120));
        match(rollback,out,"rollback");

        var bad = new Session();
        bad.add(PAN,"water",80,20);
        bad.save(out.resolve("rejected.gstudio"));
        reject(bad::projectPan);
        match(bad,out,"rejected");
        var limit = new Session();
        limit.add(PAN,"egg",80,20);
        limit.projectPan();
        limit.advance(Session.MAX_PAN_SECONDS);
        check(limit.spatialSecondsLeft()==0, "End of spatial time");
        record(limit,out,"limit");
        reject(() -> limit.stroke(-40,0,40,0));
        match(limit,out,"limit");
        limit.remove(PAN);
        limit.add(PAN,"egg",65,20);
        reject(limit::projectPan);
        limit.advance(1);
        record(limit,out,"after-limit");
        System.out.println("PASS projection, ownership, thermal history, actuator, refusal and rollback");
    }

    private static void resume(Path out) throws Exception {
        var a = Session.load(out.resolve("stroke.gstudio"));
        var b = Session.replay(out.resolve("stroke.tsv"));
        for (var s : new Session[]{a,b}) {
            match(s,out,"stroke");
            continueRun(s,s==a);
            match(s,out,"board");
        }
        var still=Session.load(out.resolve("stroke.gstudio"));
        still.advance(10);
        still.move(PAN,BOARD);
        still.advance(5);
        check(a.seconds()==still.seconds() && !still.bed().equals(a.bed()),"No effect from changing intervention");
        check(a.slab().equals(still.slab()) && a.at(4).equals(still.at(4)), "Independent batch changed");
        var limit=Session.load(out.resolve("limit.gstudio"));
        limit.remove(PAN);
        limit.add(PAN,"egg",65,20);
        limit.advance(1);
        match(limit,out,"after-limit");
        match(Session.load(out.resolve("second.gstudio")),out,"second");
        match(Session.replay(out.resolve("second.tsv")),out,"second");
        var raw=Files.readAllBytes(out.resolve("stroke.gstudio"));
        Path invalid=out.resolve("corrupt.bin");
        Files.write(invalid, Arrays.copyOf(raw, raw.length-1));
        rejectFile(() -> Session.load(invalid));
        raw[raw.length-8] ^= 1;
        Files.write(invalid,raw);
        rejectFile(() -> Session.load(invalid));
        String original=Files.readString(out.resolve("stroke.tsv"));
        String base=original.substring(0,original.lastIndexOf("# record_sha256\t"));
        for (String changed : new String[]{base.replace("stroke\t-80.0","stroke\t-10.0"),
                base.replace("100 Hz blade","50 Hz blade"),base.replace("advance\t60\n","advance\t901\n")}) {
            check(!changed.equals(base), "Missing fixture operation");
            String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(changed.getBytes(UTF_8)));
            Files.writeString(invalid,changed+"# record_sha256\t"+hash+"\n");
            rejectFile(() -> Session.replay(invalid));
        }
        System.out.println("PASS fresh process, replay, changed branch, grouped steps and rejection of re-signed changes");
    }

    private static void legacy(Path out, Path save, Path tsv) throws IOException {
        for (var s : new Session[]{Session.load(save),Session.replay(tsv)}) {
            check(s.importedEarlier() && s.tinLayers()==24 && s.tinHz()==8 && s.panStation()==-1, "Fine-grid import");
            for (var f : new Path[]{save,tsv}) {
                Path copy=Files.copy(f,Files.createTempDirectory(out,"earlier-").resolve("unnamed"));
                rejectFile(() -> s.save(copy));
                rejectFile(() -> s.export(copy));
                check(Files.mismatch(copy,f)==-1,"Old file changed");
            }
            s.save(out.resolve("migrated.gstudio"));
            s.verify();
            var current=Session.load(out.resolve("migrated.gstudio"));
            check(!current.importedEarlier() && current.slab().equals(s.slab()), "Fine-grid state differs");
        }
        System.out.println("PASS 0.1.3 refined tin save and TSV migration, no overwrite");
    }

    public static void main(String[] args) throws Exception {
        switch(args[0]) {
            case "create" -> create(Path.of(args[1]));
            case "resume" -> resume(Path.of(args[1]));
            case "import" -> legacy(Path.of(args[1]),Path.of(args[2]),Path.of(args[3]));
            default -> throw new IllegalArgumentException("Use create or resume with a test directory, or import with directory and 0.1.3 fine-grid pair");
        }
    }
}
