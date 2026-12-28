package org.gastronomica.studio;

import java.util.*;
import static java.lang.Integer.parseInt;

/** Immutable experiment instructions. Identity breaks ties at a shared clock tick. */
record Score(int duration,boolean fine,List<Score.Cue> cues) {
    record Probe(int station,double x,double z,int interval) {}
    static final Map<String,Integer> COUNTS=Map.ofEntries(
        Map.entry("heat",2),Map.entry("tinHeat",1),Map.entry("add",4),Map.entry("pour",4),
        Map.entry("move",2),Map.entry("sheetMove",2),Map.entry("split",3),Map.entry("remove",1),
        Map.entry("sheetExport",1),Map.entry("tin",4),Map.entry("flow",1),Map.entry("spread",1),
        Map.entry("layer",1),Map.entry("stroke",4),Map.entry("stir",2),
        Map.entry("probe",4),Map.entry("mark",1),Map.entry("time",2),Map.entry("camera",12),Map.entry("view",11));
    record Cue(int id,int second,String op,List<String> args,boolean enabled,boolean linear) {
        Cue {
            args=List.copyOf(args);
            if(id<1||second<0||COUNTS.getOrDefault(op,-1)!=args.size())throw new IllegalArgumentException("Invalid "+op+" event");
            if(linear&&!op.equals("heat")&&!op.equals("tinHeat"))throw new IllegalArgumentException("Only thermal keys can ramp");
            for(String a:args)if(a.isBlank()||a.length()>240||a.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Use 1–240 printable characters per field.");
            if(op.equals("probe")&&second!=0)throw new IllegalArgumentException("The probe spans the arrangement. Leave it at 0 s.");
            if(op.equals("stir")&&!List.of("true","false").contains(args.get(1)))throw new IllegalArgumentException("Choose stirring on or off");
        }
        boolean physical(){return switch(op){case "camera","mark","probe","time","view"->false;default->true;};}
        Cue at(int tick){return new Cue(id,tick,op,args,enabled,linear);}
        Cue withId(int n){return new Cue(n,second,op,args,enabled,linear);}
        Cue toggle(){return new Cue(id,second,op,args,!enabled,linear);}
        String label(){
            String a=args.getFirst();
            return switch(op){
                case "heat" -> a+" "+args.get(1)+" °C";
                case "tinHeat" -> "Tin "+a+" °C";
                case "add" -> args.get(2)+" g "+args.get(1).replace('_',' ')+" → "+a;
                case "pour" -> a+" g cream · "+args.get(1)+" °C";
                case "stir" -> (args.get(1).equals("true")?"Stir ":"Stop stirring ")+a;
                case "move","sheetMove" -> a+" → "+args.get(1);
                case "split" -> "Divide "+a+" → "+args.get(1);
                case "remove","sheetExport" -> "Remove · "+a;
                case "flow" -> "Flow · "+a+"²";
                case "spread" -> "Spread sheet";
                case "layer" -> "Layer bowl on oil";
                case "tin" -> "Fill tin";
                case "stroke" -> "Sweep";
                case "camera","mark" -> a;
                case "view" -> a+"  +"+args.get(1)+" s";
                case "time" -> a+"×  ·  "+args.get(1)+" s hold";
                case "probe" -> a+" · every "+args.get(3)+" s";
                default -> op;
            };
        }
    }
    Score {
        if(duration<0||duration>Session.MAX_SECONDS)throw new IllegalArgumentException("Length must be 0–86400 whole seconds.");
        if(cues.size()>2048)throw new IllegalArgumentException("At most 2048 keys including presentation.");
        cues=cues.stream().sorted(Comparator.comparingInt(Cue::second).thenComparingInt(Cue::id)).toList();
        Set<Integer> ids=new HashSet<>();
        Set<String> keys=new HashSet<>();
        for(var c:cues){
            if(!ids.add(c.id))throw new IllegalArgumentException("Duplicate event identifier");
            if(c.second>duration)throw new IllegalArgumentException("Extend the arrangement before placing an event past its end.");
            if(c.enabled&&List.of("probe","camera","time").contains(c.op)&&!keys.add(c.op+"@"+c.second))
                throw new IllegalArgumentException("Already a "+c.op+" key here. Select it to edit.");
            if(c.op.equals("probe")){
                int i=parseInt(c.args.get(3));
                if(i<1||i>3600||!Session.SLOTS.contains(c.args.get(0))||
                   !(Math.hypot(Double.parseDouble(c.args.get(1)),Double.parseDouble(c.args.get(2)))<=106))
                    throw new IllegalArgumentException("Select a station, pan radius ≤106 mm and interval of 1–3600 s.");
            }
        }
    }
    int nextId(){return Math.addExact(1,cues.stream().mapToInt(Cue::id).max().orElse(0));}
    Cue get(int id){for(var c:cues)if(c.id==id)return c;return null;}
    Score put(Cue cue){
        var list=new ArrayList<>(cues);list.removeIf(c->c.id==cue.id);list.add(cue);
        return new Score(duration,fine,list);
    }
    Score remove(int id){return new Score(duration,fine,cues.stream().filter(c->c.id!=id).toList());}
    List<Cue> physical(){return cues.stream().filter(c->c.enabled&&c.physical()).toList();}
    List<Cue> lane(String op){return cues.stream().filter(c->c.enabled&&c.op.equals(op)).toList();}
    Probe probe(){
        for(var c:lane("probe")){
            var a=c.args;return new Probe(Session.SLOTS.indexOf(a.get(0)),Double.parseDouble(a.get(1)),Double.parseDouble(a.get(2)),parseInt(a.get(3)));
        }
        return new Probe(3,0,0,1);
    }
    static Score imported(Session session){
        var list=new ArrayList<Cue>();
        for(var e:session.recording()){
            var cmd=e.command().split("\t",-1);
            if(cmd[0].equals("advance"))continue;
            int n=COUNTS.getOrDefault(cmd[0],-1);
            boolean hash=switch(cmd[0]){case "flow","pour","spread","layer","sheetExport"->true; default->false;};
            if(n<0||cmd.length!=1+n+(hash?1:0))throw new IllegalArgumentException("Unknown recording operation "+cmd[0]);
            list.add(new Cue(list.size()+1,Math.toIntExact(e.tick()),cmd[0],Arrays.asList(cmd).subList(1,n+1),true,false));
        }
        return new Score((int)session.seconds(),session.tinLayers()==24,list);
    }
}
