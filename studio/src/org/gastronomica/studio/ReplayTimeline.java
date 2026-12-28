package org.gastronomica.studio;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;

/**
 * Reads the canonical Full journal, never wall time. A nonnegative event index
 * stops just before that command. Clock seeks include instantaneous commands
 * at the target, but never a stroke which has not yet finished.
 *
 * The cursor and bounded cache belong to a single worker. Only independent
 * copies cross the boundary to the desktop. No snapshot files are required.
 */
final class ReplayTimeline {
    record Event(int index, int second, String description, boolean stroke) {}
    private record Cursor(int next, Session session) {}
    private final List<Session.Entry> entries;
    private final List<Event> events;
    private final Map<Integer,double[]> strokes = new HashMap<>();
    private final boolean fine;
    private final int duration;
    private final Session.Reference end;
    private final Map<Integer,Cursor> recent = new LinkedHashMap<>();
    private Cursor latest;
    // Solver-owned, immutable after construction. read always takes a branch.
    private final List<Cursor> seeds = new ArrayList<>();

    ReplayTimeline(Session source) { this(source,List.of()); }

    ReplayTimeline(Session source, List<Session> checkpoints) {
        entries=source.recording();
        end=source.reference();
        fine=source.tinLayers()==SpatialTin.FINE_LAYERS;
        duration=(int)source.seconds();
        var ordered=new ArrayList<Event>();
        for(int i=0;i<entries.size();i++) {
            var e=entries.get(i);
            if (e.command().startsWith("advance\t")) continue;
            int second=Math.toIntExact(e.tick());
            boolean stroke=e.command().startsWith("stroke\t");
            ordered.add(new Event(i,second,e.description(),stroke));
            if (stroke) {
                var v=e.command().split("\t");
                strokes.put(second,new double[]{Double.parseDouble(v[1]),Double.parseDouble(v[2]),
                        Double.parseDouble(v[3]),Double.parseDouble(v[4])});
            }
        }
        events=List.copyOf(ordered);
        if(checkpoints.size()>16)throw new IllegalArgumentException("Too many seek seeds");
        for(var checkpoint:checkpoints)seed(checkpoint);
    }

    // DCW captures these immediately after instantaneous actions, before any
    // stroke at this second. Its last advance may have coalesced subsequently.
    private void seed(Session checkpoint) {
        int t=(int)checkpoint.seconds();
        if(t<0||t>duration)throw new IllegalArgumentException("Checkpoint time");
        var prefix=checkpoint.recording();
        int i=0;
        for(var e:prefix) {
            if(i>=entries.size())throw new IllegalArgumentException("Long checkpoint prefix");
            var recorded=entries.get(i);
            if(e.equals(recorded)){i++;continue;}
            if(i==prefix.size()-1 && e.tick()==recorded.tick() && e.tick()<t &&
                e.command().equals("advance\t"+(t-e.tick())) && recorded.command().startsWith("advance\t")
                && e.tick()+Integer.parseInt(recorded.command().substring(8))>t)break;
            throw new IllegalArgumentException("Divergent checkpoint at "+t+" s");
        }
        seeds.add(new Cursor(i,checkpoint));
    }
    int duration(){return duration;}
    List<Event> events(){return events;}
    ReplayBlade.Stroke stroke(int second,double phase) {
        double[] v=strokes.get(second);
        if (v==null || !(phase>=0 && phase<1)) return null;
        return new ReplayBlade.Stroke(v[0],v[1],v[2],v[3],phase);
    }
    Session before(int second) {
        int stop=0;
        while(stop<entries.size() && entries.get(stop).tick()<second) stop++;
        return read(second,stop);
    }
    Session at(int second){return read(second,entries.size());}
    Session before(Event e) { return read(e.second,e.index); }

    Session after(Event e) { return read(e.second+(e.stroke?1:0), e.index+1); }

    private Session read(int target,int stop) {
        if(target<0||target>duration)throw new IllegalArgumentException("Outside recording");
        Cursor from=latest;
        if(from!=null && (from.session.seconds()>target||from.next>stop)) from=null;
        for(Cursor c:seeds){
            double t=c.session.seconds();
            if(t<=target && c.next<=stop && (from==null||t>from.session.seconds()))from=c;
        }
        for(Cursor c:recent.values()){
            double t=c.session.seconds();
            if(t<=target && c.next<=stop && (from==null||t>from.session.seconds()))from=c;
        }
        Session s=from==null ? new Session() : from.session.replayCopy();
        int i=from==null?0:from.next;
        while(i<stop) {
            if(Thread.currentThread().isInterrupted())throw new CancellationException();
            var e=entries.get(i);
            int now=(int)s.seconds();
            if(e.command().startsWith("advance\t")){
                if(now==target)break;
                int bound=Math.toIntExact(e.tick())+Integer.parseInt(e.command().substring(8));
                // Break long seeks into cancellable segments. advance() merges
                // the journal entries again, including an interrupted interval.
                int count=Math.min(Math.min(target,bound)-now,s.panStation()>=0||s.slab()!=null?4:120);
                if(count<=0 || now<e.tick())throw new IllegalStateException("Invalid advance");
                s.advance(count);
                if(now+count==bound)i++;
            } else {
                if(now==target && e.command().startsWith("stroke\t"))break;
                s.replayEntry(e,fine);
                i++;
            }
        }
        if(s.seconds()!=target)throw new IllegalStateException("Incomplete replay");
        if(target==duration && stop==entries.size()) {
            if(i!=entries.size())throw new IllegalStateException("Incomplete journal");
            end.check(s);
        }
        latest=new Cursor(i,s);
        if(stop==entries.size() && (target%30==0||strokes.containsKey(target))) {
            recent.put(target,latest);
            if(recent.size()>12)recent.remove(recent.keySet().iterator().next());
        }
        return s.replayCopy();
    }
}
