package org.gastronomica.studio;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CancellationException;
import org.gastronomica.Component;
import org.gastronomica.FlowLayer;
import org.gastronomica.studio.Score.Cue;

/**
 * A completely calculated Full journal. Editing and rendering never hold a live
 * solver reference. A new run becomes available only after all commands and
 * balances succeed. Shortcuts only reuse verified, independent prefixes.
 */
final class ScoreRun {
    record Trace(String name,String unit,double[] values) {
        public double[] values(){return values.clone();}
        double at(int second){return second<0||second>=values.length?Double.NaN:values[second];}
    }
    private record Step(Cue cue,boolean generated) {}
    private static final int STOPS=16;
    private final boolean fine;
    private final List<Step> steps;
    private final Score.Probe probe;
    private final List<Trace> traces;
    private final ReplayTimeline replay;
    private final List<Session> seeds;
    private final Session end;
    private final String digest;
    private final int reusedThrough;

    int duration(){return replay.duration();}
    Score.Probe probe(){return probe;}
    String digest(){return digest;}
    List<Trace> traces(){return traces;}
    int reusedThrough(){return reusedThrough;}
    boolean matches(Score score){
        return score.duration()==duration() && score.fine()==fine && score.probe().equals(probe)
                && compile(score).equals(steps);
    }
    synchronized Session at(int second){return replay.at(second);}
    synchronized ReplayBlade.Stroke stroke(double physicalSeconds){
        int t=(int)Math.floor(physicalSeconds);
        return replay.stroke(t,physicalSeconds-t);
    }

    private static void poll(){
        if(Thread.currentThread().isInterrupted())throw new CancellationException("Calculation cancelled");
    }
    private static IllegalArgumentException conflict(Cue c,String reason){
        return new IllegalArgumentException(c.second()+" s · #"+c.id()+" "+c.label()+" · "+reason);
    }
    private static int temperature(Cue c){
        int value;
        try{value=Integer.parseInt(c.args().getLast());}
        catch(NumberFormatException ex){throw conflict(c,"Use whole degrees Celsius.");}
        boolean tin=c.op().equals("tinHeat");
        if(tin?(value<20||value>200):(value<0||value>350))
            throw conflict(c,tin?"Use 20–200 °C.":"Use 0–350 °C. Spatial controls can be narrower.");
        return value;
    }

    // Compile before invalidation. Moving the right endpoint of a ramp can
    // change earlier seconds, while an annotation never changes the schedule.
    private static List<Step> compile(Score score){
        var plan=new ArrayList<Step>();
        var last=new HashMap<String,Cue>();
        for(Cue c:score.physical()){
            poll();
            plan.add(new Step(c,false));
            if(c.op().equals("heat")||c.op().equals("tinHeat")){
                String lane=c.op().equals("tinHeat")?"Tin":c.args().getFirst();
                if(c.op().equals("heat")&&!lane.equals("Pan")&&!lane.equals("Oven"))
                    throw conflict(c,"Select Pan or Oven.");
                int hi=temperature(c);
                Cue from=last.put(lane,c);
                if(from!=null&&from.linear()){
                    int n=c.second()-from.second(),lo=temperature(from),held=lo;
                    for(int k=1;k<n;k++){
                        // Exact nearest integral degree with positive half ties up.
                        int next=lo+Math.floorDiv(2*(hi-lo)*k+n,2*n);
                        if(next==held)continue;
                        held=next;
                        var args=new ArrayList<>(from.args());
                        args.set(args.size()-1,Integer.toString(next));
                        var key=new Cue(from.id(),from.second()+k,from.op(),args,true,false);
                        plan.add(new Step(key,true));
                    }
                }
            }
            if(plan.size()>Session.MAX_ACTIONS)
                throw conflict(c,"More than 512 Full interventions including ramp steps. Reduce keys or the ramp range.");
        }
        plan.sort(Comparator.comparingInt((Step s)->s.cue.second()).thenComparing(s->!s.generated).thenComparingInt(s->s.cue.id()));
        Cue stroke=null;
        for(Step s:plan){
            Cue c=s.cue;
            if(stroke!=null&&stroke.second()==c.second())
                throw conflict(c,"Sweep #"+stroke.id()+" already advances this second. Move this action or the sweep.");
            if(c.op().equals("stroke")){
                if(c.second()>=score.duration())throw conflict(c,"Extend the experiment to include the full one-second sweep.");
                stroke=c;
            }
        }
        return List.copyOf(plan);
    }

    private static void apply(Session s,Step step,boolean fine){
        Cue c=step.cue;
        try{
            if(c.second()!=s.seconds())throw new IllegalArgumentException("Command clock differs from the kitchen");
            // Moving the prerequisite must not change a prescribed bulk transfer
            // into a spatial one, or change which material would be discarded.
            var a=c.args();
            switch(c.op()){
                case "spread","layer" -> {
                    if(!a.getFirst().equals("Pan"))throw new IllegalArgumentException("Only Pan accepts this projection.");
                }
                case "move","remove","sheetMove","sheetExport" -> {
                    if(!Session.SLOTS.contains(a.getFirst()))throw new IllegalArgumentException("Unknown source.");
                    boolean spatial=Session.SLOTS.indexOf(a.getFirst())==s.panStation();
                    if(spatial!=c.op().startsWith("sheet"))throw new IllegalArgumentException(spatial?
                        "Source is spatial. Use sheetMove or sheetExport.":"This event requires spatial material at its source.");
                }
            }
            s.prescribe(c.op()+"\t"+String.join("\t",a),fine);
        }catch(CancellationException ex){throw ex;}
        catch(RuntimeException ex){
            throw conflict(c,(step.generated?"Ramp step · ":"")+(ex.getMessage()==null?"Unsupported input":ex.getMessage()));
        }
    }

    private static String hash(Session s){
        try{
            var h=MessageDigest.getInstance("SHA-256");
            var r=s.reference();
            for(byte[] part:new byte[][]{r.kitchen(),r.spatial(),r.record()}){
                h.update(ByteBuffer.allocate(4).putInt(part==null?-1:part.length).array());
                if(part!=null)h.update(part);
            }
            return HexFormat.of().formatHex(h.digest());
        }catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }

    static ScoreRun compute(Score score,ScoreRun prior){
        poll();
        var plan=compile(score);
        var probe=score.probe();
        boolean same=prior!=null&&score.duration()==prior.duration()&&score.fine()==prior.fine&&plan.equals(prior.steps);
        if(same&&probe.equals(prior.probe))return prior;
        return new ScoreRun(score,plan,probe,prior,same);
    }

    private static int unchanged(List<Step> plan,ScoreRun prior,int duration){
        int stop=Math.min(prior.duration(),duration);
        int p=0;
        while(p<plan.size()&&p<prior.steps.size()&&plan.get(p).equals(prior.steps.get(p)))p++;
        if(p<plan.size())stop=Math.min(stop,plan.get(p).cue.second()-1);
        if(p<prior.steps.size())stop=Math.min(stop,prior.steps.get(p).cue.second()-1);
        return stop;
    }
    private ScoreRun(Score score,List<Step> plan,Score.Probe probe,ScoreRun prior,boolean same){
        fine=score.fine();
        this.probe=probe;
        steps=plan;
        int duration=score.duration(),interval=probe.interval();
        var channels=new ArrayList<>(List.of(series("Mean temperature","°C",duration),series("Mass","g",duration),
            series("Water","g",duration),series("Matrix set","%",duration),series("Emulsion","g",duration),
            series("Probe temperature","°C",duration),series("Stored energy","J",duration),
            series("Energy residual","J",duration),series("Mass residual","kg",duration)));
        if(plan.stream().anyMatch(step->step.cue.op().equals("tin"))){
            channels.add(series("Tin base","°C",duration));
            channels.add(series("Tin top","°C",duration));
            channels.add(series("Tin content mass","g",duration));
            channels.add(series("Tin depth","mm",duration));
        }
        traces=List.copyOf(channels);
        if(same){
            // Probe edits retain the original solution. Re-read the canonical
            // session at sample times without keeping a full field per tick.
            digest=prior.digest;end=prior.end;seeds=prior.seeds;
            reusedThrough=duration;
            replay=new ReplayTimeline(end,seeds);
            for(int t=0;t<=duration;t+=interval){poll();sample(replay.at(t),t);}
            poll();
            return;
        }

        int stride=Math.max(1,(duration+STOPS-1)/STOPS);
        var cache=new ArrayList<Session>();
        Session state=new Session();
        int prefix=-1;
        if(prior!=null&&prior.fine==fine&&prior.probe.equals(probe)){
            int limit=unchanged(plan,prior,duration);
            // Keep earlier seeds where useful. Bound the number even when the
            // arrangement is repeatedly truncated and re-extended.
            for(Session seed:prior.seeds){
                int t=(int)seed.seconds();
                if(t>limit)break;
                if(t%stride==0&&t<duration)cache.add(seed);
                state=seed;prefix=t;
            }
            if(prior.duration()<=limit){state=prior.end;prefix=prior.duration();}
            if(prefix>=0){
                state=state.replayCopy();
                // Tin tracks are append-only and only exist after scheduling
                // admission. An added tin has no readings in the shared prefix.
                for(int j=0;j<Math.min(prior.traces.size(),traces.size());j++)
                    System.arraycopy(prior.traces.get(j).values,0,traces.get(j).values,0,prefix+1);
            }
        }
        reusedThrough=prefix;
        int i=0;
        while(i<plan.size()){
            var c=plan.get(i).cue;
            if(c.second()>prefix||(c.second()==prefix&&c.op().equals("stroke")))break;
            i++;
        }
        while(true){
            poll();
            int now=(int)state.seconds();
            while(i<plan.size() && plan.get(i).cue.second()==now && !plan.get(i).cue.op().equals("stroke")){
                poll();
                apply(state,plan.get(i++),fine);
            }
            if(now%interval==0)sample(state,now);
            if(now==duration)break;
            if(now%stride==0&&(cache.isEmpty()||cache.getLast().seconds()<now))cache.add(state.replayCopy());
            if(i<plan.size()&&plan.get(i).cue.second()==now){
                apply(state,plan.get(i++),fine);
            }else{
                int next=Math.min(duration,Math.min(now+interval-now%interval,now+stride-now%stride));
                if(i<plan.size())next=Math.min(next,plan.get(i).cue.second());
                // Poll even during a long unobserved interval.
                next=Math.min(next,now+(state.panStation()>=0||state.slab()!=null?4:120));
                try{state.advance(next-now);}
                catch(CancellationException ex){throw ex;}
                catch(RuntimeException ex){throw new IllegalArgumentException("Advance "+now+"–"+next+" s · "+ex.getMessage(),ex);}
            }
        }
        if(i!=plan.size())throw new IllegalStateException("Unapplied interventions");
        poll();
        end=state;
        digest=hash(end);
        seeds=List.copyOf(cache);
        replay=new ReplayTimeline(end,seeds);
    }

    private static Trace series(String name,String unit,int duration){
        var values=new double[duration+1];Arrays.fill(values,Double.NaN);
        return new Trace(name,unit,values);
    }
    private void sample(Session state,int t){
        var totals=state.account();
        var food=state.at(probe.station());
        if(food!=null){
            if(food.massKg()>0)traces.get(0).values[t]=food.temperatureC();
            traces.get(1).values[t]=food.massKg()*1000;
            traces.get(2).values[t]=food.kg(Component.WATER)*1000;
        }
        if(probe.station()==3&&state.flowing()){
            var field=state.flow();
            traces.get(3).values[t]=field.setting()*100;
            traces.get(4).values[t]=field.emulsionKg()*1000;
            traces.get(5).values[t]=local(field,probe.x(),probe.z());
        }
        traces.get(6).values[t]=totals.storedJ();
        traces.get(7).values[t]=totals.energyErrorJ();
        traces.get(8).values[t]=totals.massErrorKg();
        var tin=traces.size()>9?state.slab():null;
        if(tin!=null){
            traces.get(9).values[t]=tin.layers().getFirst().c();
            traces.get(10).values[t]=tin.layers().getLast().c();
            traces.get(11).values[t]=tin.balance().storedKg()*1000;
            traces.get(12).values[t]=tin.layers().getLast().highM()*1000;
        }
    }
    // Same half-open cell convention as FlowView. Unresolved or empty cells
    // have no probe reading. Never substitute the station mean.
    private static double local(FlowLayer.Reading field,double x,double z){
        int n=field.n();
        int i=(int)Math.floor(x/1000/field.dx()+n*.5),j=(int)Math.floor(z/1000/field.dx()+n*.5);
        if(i<0||j<0||i>=n||j>=n)return Double.NaN;
        var cell=field.cells().get(j*n+i);
        return cell.massKg()>0?cell.temperatureC():Double.NaN;
    }
}
