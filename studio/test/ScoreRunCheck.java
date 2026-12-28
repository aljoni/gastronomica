package org.gastronomica.studio;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CancellationException;
import org.gastronomica.studio.Score.Cue;

/** Run from the repository root. Optional parameters point to preserved fixtures. */
public final class ScoreRunCheck {
    private static void check(boolean b,String reason){if(!b)throw new AssertionError(reason);}
    private static void invalid(Score score,ScoreRun prev,String reason){
        try{ScoreRun.compute(score,prev);throw new AssertionError("Accepted "+reason);}
        catch(IllegalArgumentException ex){check(ex.getMessage().contains(reason),ex.getMessage());}
    }
    private static void exact(ScoreRun a,ScoreRun b){
        check(a.digest().equals(b.digest()),"final digest differs");
        check(a.traces().size()==b.traces().size(),"channel count");
        for(int j=0;j<a.traces().size();j++)
            check(Arrays.equals(a.traces().get(j).values(),b.traces().get(j).values()),"different trace "+j);
    }
    private static Cue key(int id,int t,String op,String... args){
        return new Cue(id,t,op,List.of(args),true,false);
    }
    private static void automation(){
        var start=new Cue(2,0,"heat",List.of("Pan","20"),true,true);
        var oven=new Cue(3,0,"heat",List.of("Oven","110"),true,true);
        var score=new Score(8,false,List.of(key(1,0,"add","Pan","egg","80","20"),
            start,oven,key(4,4,"heat","Pan","25"),key(5,4,"heat","Oven","105"),
            key(6,4,"heat","Oven","100"),key(7,2,"stir","Pan","true")));
        var first=ScoreRun.compute(score,null);
        var expected=new Session();
        expected.add(3,"egg",80,20);
        int[] pan={20,21,23,24,25};
        int[] ovenKeys={110,109,108,106,105};
        for(int t=0;t<5;t++){
            if(t>0)expected.advance(1);
            expected.heat(3,pan[t]);
            expected.heat(4,ovenKeys[t]);
            if(t==2)expected.stir(3,true);
            if(t==4)expected.heat(4,100);
            expected.reference().check(first.at(t));
        }
        expected.advance(4);
        expected.reference().check(first.at(8));
        check(Double.isNaN(first.traces().get(5).at(4)),"fake bulk probe");
        check(Double.isNaN(first.traces().get(3).at(4)),"fake bulk setting");
        var change=score.put(key(4,4,"heat","Pan","40"));
        var changed=ScoreRun.compute(change,first);
        check(changed.reusedThrough()==0&&changed.at(1).target(3)==25,"missed ramp dependency");
        exact(changed,ScoreRun.compute(change,null));
        var hold=score.put(key(4,4,"heat","Pan","21"));
        var one=ScoreRun.compute(hold,first);
        check(one.at(1).target(3)==20&&one.at(2).target(3)==21,"rounding");
        check(one.at(8).recording().stream().filter(e->e.command().startsWith("heat\tPan")).count()==3,
            "redundant generated steps or lost authored endpoint");
        var changedDuration=new Score(16,false,score.cues());
        var expanded=ScoreRun.compute(changedDuration,first);
        exact(expanded,ScoreRun.compute(changedDuration,null));
        var cut=ScoreRun.compute(score,expanded);
        exact(cut,first);
        invalid(score.put(key(8,2,"heat","Bowl","90")),first,"Pan or Oven");
        invalid(score.put(key(8,2,"sheetExport","Pan")),first,"spatial material");
        var maxed=new Score(720,false,List.of(start,new Cue(3,350,"heat",List.of("Pan","350"),true,true),
            key(4,700,"heat","Pan","0")));
        invalid(maxed,null,"512");
        var empty=ScoreRun.compute(new Score(0,false,List.of()),null);
        check(empty.at(0).seconds()==0&&Double.isNaN(empty.traces().getFirst().at(0)),"empty");
        Thread.currentThread().interrupt();
        try{
            ScoreRun.compute(score,first);throw new AssertionError("ignored cancellation");
        }catch(CancellationException ex){check(Thread.interrupted(),"lost interrupt");}
        expected.reference().check(first.at(8));
        System.out.println("PASS thermal rounding, holds, same-second order, ramp invalidation, length edits, cancellation and conflicts");
    }
    private static void boundary(){
        var s=new Session();
        s.advance(Session.MAX_SECONDS);
        var project=Score.imported(s);
        var sparse=project.put(key(1,0,"probe","Pan","0","0","3600"));
        var run=ScoreRun.compute(sparse,null);
        for(int second:new int[]{0,43200,10,86399,5400,86400}){
            var control=new Session();control.advance(second);
            control.reference().check(run.at(second));
        }
        var dense=ScoreRun.compute(project,null);
        check(dense.digest().equals(run.digest()),"sample interval altered result");
        check(Double.isNaN(run.traces().get(7).at(1))&&run.traces().get(7).at(3600)==0,"hourly cadence");
        check(run.traces().get(0).values().length==86401,"time limit");
        System.out.println("PASS 86,400 s empty kitchen, dense and hourly telemetry, bidirectional seeks");
    }
    private static void tinSignals(){
        var plain=new Score(18,false,List.of());
        var fill=key(1,6,"tin","10","15","15","20");
        var heat=key(2,8,"tinHeat","180");
        var withTin=plain.put(fill).put(heat);
        var baseline=ScoreRun.compute(plain,null);
        var tin=ScoreRun.compute(withTin,baseline);
        check(tin.reusedThrough()>=0&&tin.reusedThrough()<6,"prefix before tin");
        exact(tin,ScoreRun.compute(withTin,null));
        check(baseline.traces().size()==9&&tin.traces().size()==13,"optional equipment readings");
        var direct=new Session();
        for(int t=0;t<=18;t++){
            if(t>0)direct.advance(1);
            if(t==6)direct.addTin(10,15,15,20);
            if(t==8)direct.tinHeat(180);
            if(t<6){
                for(int j=9;j<13;j++)check(Double.isNaN(tin.traces().get(j).at(t)),"readout before fill");
            }else{
                var r=direct.slab();
                double[] values={r.layers().getFirst().c(),r.layers().getLast().c(),
                    1000*r.balance().storedKg(),1000*r.layers().getLast().highM()};
                for(int j=0;j<4;j++)check(tin.traces().get(9+j).at(t)==values[j],"tin reading "+j+" @ "+t);
            }
        }
        direct.reference().check(tin.at(18));
        var sparse=ScoreRun.compute(withTin.put(key(3,0,"probe","Board","0","0","3")),tin);
        check(sparse.digest().equals(tin.digest()),"probe edit changed tin");
        for(int j=9;j<13;j++)for(int t=6;t<=18;t++){
            double v=sparse.traces().get(j).at(t);
            check(t%3==0?v==tin.traces().get(j).at(t):Double.isNaN(v),"tin cadence");
        }
        exact(baseline,ScoreRun.compute(plain.put(fill.toggle()).put(heat.toggle()),tin));
        System.out.println("PASS tin-only channels, optional prefix reuse, admission, direct layer readings, cadence and disabling");
    }
    private static void mainExamples()throws Exception{
        var root=Path.of("studio/examples");
        Session source=Session.replay(root.resolve("Cream.tsv"));
        var score=Score.imported(source);
        var run=ScoreRun.compute(score,null);
        var sourceRef=source.reference();
        sourceRef.check(run.at(100));
        check(source.recording().equals(run.at(100).recording()),"journal");
        var fork=Session.replay(root.resolve("Fork.tsv"));
        var control=Session.replay(root.resolve("Control.tsv"));
        var pour=score.lane("pour").getFirst();
        var muted=ScoreRun.compute(score.put(pour.toggle()),run);
        check(muted.reusedThrough()>0&&muted.reusedThrough()<51,"incorrect prefix reuse");
        fork.reference().check(muted.at(51));control.reference().check(muted.at(100));
        exact(muted,ScoreRun.compute(Score.imported(control),null));
        var forkRun=ScoreRun.compute(Score.imported(fork),null);
        fork.reference().check(forkRun.at(51));
        check(run.stroke(49.99)==null&&run.stroke(50.25).phase()==.25&&run.stroke(51.25).phase()==.25,
            "sweep positions");
        var moved=score.put(pour.at(60));
        var late=ScoreRun.compute(moved,run);
        exact(late,ScoreRun.compute(moved,null));
        check(!late.digest().equals(run.digest()),"did not invalidate moved cue");
        check(!late.at(59).hasPour()&&late.at(60).hasPour(),"wrong delayed time");
        check(ScoreRun.compute(score.put(key(score.nextId(),51,"mark","Test only")),run)==run,"recomputed presentation");
        check(ScoreRun.compute(score.put(key(score.nextId(),30,"time","0.5","2")),run)==run,"time changed physiology");
        var offset=score.put(key(score.nextId(),0,"probe","Pan","-28","0","3"));
        var sample=ScoreRun.compute(offset,run);
        check(sample.digest().equals(run.digest())&&sample.reusedThrough()==100,"probe changed solution");
        var traces=sample.traces();
        var at51=run.at(51);
        var flow=at51.flow();
        int x=(int)Math.floor(-.028/flow.dx()+flow.n()*.5),z=flow.n()/2;
        double tc=flow.cells().get(z*flow.n()+x).temperatureC();
        check(traces.get(5).at(51)==tc&&Double.isNaN(traces.get(5).at(52)),"unsampled/probe");
        check(Math.abs(traces.get(4).at(51)-20)<1e-9,"added mass");
        var v=traces.get(0).values();v[51]=-500;
        check(traces.get(0).at(51)==at51.at(3).temperatureC(),"mutable output trace");
        var reference=new ReplayTimeline(source);
        for(int r=0;r<3;r++){
            for(int t:new int[]{51,72,73,50,51,52,51,0,100,21,59,74}){
                var read=run.at(t);
                reference.at(t).reference().check(read);
                if(t==51)read.advance(1);
            }
        }
        for(int t=0;t<=100;t++){
            check(Math.abs(run.traces().get(7).at(t))<1e-4,"joules at "+t);
            check(Math.abs(run.traces().get(8).at(t))<1e-9,"kilograms at "+t);
        }
        invalid(score.put(key(score.nextId(),51,"heat","Pan","145")),run,"already advances");
        invalid(score.put(score.lane("stroke").getFirst().at(100)),run,"full one-second");
        invalid(score.put(score.lane("flow").getFirst().toggle()),run,"spatial");
        invalid(score.put(key(score.nextId(),4,"heat","Pan","220")),run,"1–180");
        invalid(score.put(key(score.nextId(),40,"remove","Pan")),run,"sheetExport");
        sourceRef.check(run.at(100));sourceRef.check(source);
        for(var r:List.of(run,late,muted)){
            var t=r.at(100);
            System.out.printf(java.util.Locale.ROOT,"t=100 s %s %.9f °C, %.9f g, %+.3e J, %+.3e kg%n",
                r.digest(),t.at(3).temperatureC(),t.at(3).massKg()*1000,t.account().energyErrorJ(),t.account().massErrorKg());
        }
        System.out.println("PASS matched Fork, Control and Cream, edited pour at 60 s equals independent rerun, probes, timing, seeking, conflicts, two-way isolation");
    }
    private static void history(Path root)throws Exception{
        int tested=0,excluded=0;
        try(var paths=Files.walk(root)){
            for(var p:paths.filter(p->p.toString().endsWith(".gstudio")).sorted().toList()){
                Session s=Session.load(p);
                if(s.extended()){
                    try{Score.imported(s);throw new AssertionError("invented history");}
                    catch(IllegalStateException ex){check(ex.getMessage().contains("Extended"),"other error");}
                    excluded++;
                }else{
                    var run=ScoreRun.compute(Score.imported(s),null);
                    var rebuilt=run.at((int)s.seconds());
                    s.reference().check(rebuilt);
                    check(s.recording().equals(rebuilt.recording()),"journal mismatch "+p);
                    tested++;
                }
            }
        }
        check(tested>0,"no fixtures");
        System.out.println("PASS "+tested+" Full terminal and journal matches, "+excluded+" Extended excluded");
    }
    public static void main(String[] args)throws Exception{
        automation();
        boundary();
        tinSignals();
        mainExamples();
        if(args.length>0)history(Path.of(args[0]));
    }
}
