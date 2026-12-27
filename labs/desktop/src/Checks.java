import java.nio.file.*;
import java.util.*;
import com.google.gson.*;

/** Packaged regression entry point. No network, GPU or sound device required. */
final class Checks {
    static void check(boolean test,String message) {
        if (!test) throw new AssertionError(message);
    }
    private static void table(Session s, String job,int count) {
        String[] lines=s.export(job).split("\n");
        check(lines.length>1, "Empty "+job);
        for (String line:lines) check(line.split(",",-1).length==count,job+" columns: "+line);
    }
    private static void reject(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException e) { return; }
        throw new AssertionError("Accepted invalid input.");
    }
    static void sessions(Path examples, boolean quick) throws Exception {
        long started=System.nanoTime();
        for(String name:List.of("Cooking","Fire","Mince","Egg","Stir"))
            check(Files.size(Lab.STUDIES.resolve(name+".html"))>0,"Missing study "+name);
        int count=0;
        try(var files=Files.list(examples)) {
            for(var p:files.sorted().filter(f->f.toString().endsWith(".json")).toList()) {
                if(quick && !p.endsWith("egg-moving.json")) continue;
                String input=Session.read(p);
                Session s=Session.open(input,true);
                JsonObject end=s.current;
                int n=end.has("strip")?66:end.has("oven")?58:53;
                table(s,"profile",n);
                table(s,"trace",end.has("vessel")||end.has("oven")?26:21);
                Session resumed=Session.open(s.archive(),false);
                check(s.send("step 1").equals(resumed.send("step 1")),p+" checkpoint continuation");
                System.out.printf(Locale.ROOT,"Verified %-21s %4d s   %10.5f g%n",p.getFileName(),
                        Session.tick(end),end.get("massG").getAsDouble());
                count++;
            }
        }
        check(count == (quick?1:17),"Missing examples");
        Session s=new Session();
        s.send(Session.INITIAL);
        s.send("step 2");
        var before=s.archive();
        reject(()->s.send("step 61"));
        reject(()->s.send("heat 50 12 NaN"));
        reject(()->s.send("step 1\nturn"));
        reject(()->s.send("insert steak 17 25 4 40"));
        check(before.equals(s.archive()),"Rejected input changed experiment.");
        var doc=Session.JSON.fromJson(before, JsonObject.class);
        check(doc.get("solver").getAsString().equals("gastronomica/0.10.0"),"Current solver label");
        for(String old:List.of("gastronomica/0.7.0","gastronomica/0.8.0","gastronomica/0.9.0")) {
            doc.addProperty("solver",old);
            check(Session.open(doc.toString(),true).current.equals(s.current),"Format 4 compatibility "+old);
        }
        doc.getAsJsonArray("actions").get(0).getAsJsonObject().addProperty("command",Session.INITIAL.replace("1845","1846"));
        try { Session.open(doc.toString(),true); throw new AssertionError("Tampered replay accepted."); }
        catch(IllegalArgumentException expected) {check(expected.getMessage().contains("differs"),"Unexpected error");}
        s.recover();
        check(s.archive().equals(before),"Recovery changed state.");
        var reference=Session.open(before,true);
        check(reference.send("step 1").equals(s.send("step 1")),"Recovery continuation.");
        s.send("empty steak 38452 28 8 40 232 22 410");
        s.send("step 20"); s.send("butter 15 4"); s.send("step 3"); s.send("insert steak 38452 28 8 40");
        s.send("rest"); s.send("pan");
        table(s,"trace",26);
        check(Session.open(s.archive(),true).current.equals(s.current),"Pan replay");
        if(!quick) {
            s.send("oven 210 22 35 1200 12");
            for(int i=0;i<334;i++)s.send("step 60");
            check(Session.open(s.archive(),true).current.equals(s.current),"Rolled origin");
        }
        System.out.printf(Locale.ROOT,"PASS %d replays, CSV, recovery, rejection and checkpoints in %.3f s%n",
                count,(System.nanoTime()-started)*1e-9);
    }

    static void speed() {
        Session s=new Session();
        for(String command:List.of(Session.INITIAL,"new bacon 19383 4 8 40 170 22 310 coupled",
                "new steak 38452 28 8 40 232 22 410","oven 210 22 35 1200 12")) {
            s.send(command);
            if(command.startsWith("oven")) s.send("bake 2743 45 26 40 300 .65 3600");
            for(int i=0;i<10;i++)s.send("step 1");
            long t=System.nanoTime();
            for(int i=0;i<90;i++)s.send("step 1");
            System.out.printf(Locale.ROOT,"%s 90 single steps after 10 warm-up, %.1f ticks/s%n",
                    s.current.get("sample").getAsString(),90e9/(System.nanoTime()-t));
        }
    }
    public static void main(String[] args) throws Exception {
        sessions(Path.of(args[0]),args.length>1);
        if(args.length==1)speed();
    }
}
