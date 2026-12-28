package org.gastronomica.studio;

import java.util.*;
import static java.lang.Double.parseDouble;
import static java.lang.Math.*;

/** Piecewise monotone clock map. t is physical, p is presentation. Intervals are half open. */
final class ShowClock {
    private record Part(int tick,double start,double hold,double rate){}
    private record Key(double at, Shot shot,String mode){}
    private final List<Part> pieces=new ArrayList<>();
    private final List<Key> keys=new ArrayList<>();
    record View(double at,Score.Cue cue,double fade,double first,double last,double travel){
        double slice(double p){return travel==0?first:first+(last-first)*clamp((p-at)/travel,0.,1.);}
    }
    static final List<String> MODES=List.of("Natural","Temperature","Moisture","Composition","Setting","Energy","Evaporation","Flow","Cutaway");
    static final List<String> SOURCES=List.of("Flow","Sheet","Tin","Bulk pan");
    final List<View> views=new ArrayList<>();
    final double length;
    final int duration;
    ShowClock(Score score){
        duration=score.duration();
        pieces.add(new Part(0,0,0,1));
        for(var c:score.lane("time")){
            double rate=parseDouble(c.args().get(0)),hold=parseDouble(c.args().get(1));
            if(!(rate>=.05&&rate<=64&&hold>=0&&hold<=3600))throw new IllegalArgumentException("Use 0.05–64× and 0–3600 s hold.");
            var part=new Part(c.second(),show(c.second()),hold,rate);
            if(c.second()==0)pieces.clear();
            pieces.add(part);
        }
        Part last=pieces.getLast();
        length=show(duration)+(last.tick==duration?last.hold:0);
        for(var c:score.lane("view")){
            var a=c.args();
            double offset=parseDouble(a.get(1)),fade=parseDouble(a.get(2)),lo=parseDouble(a.get(3)),hi=parseDouble(a.get(4)),travel=parseDouble(a.get(5));
            double at=show(c.second())+offset;
            if(!MODES.contains(a.get(0))||!SOURCES.contains(a.get(6))||!List.of("true","false").contains(a.get(10))||
                !(offset>=0&&at<=length&&fade>=0&&fade<=3600&&lo>=0&&lo<=1&&hi>=0&&hi<=1&&travel>=0&&travel<=3600)||
                !(hypot(parseDouble(a.get(8)),parseDouble(a.get(9)))<=106))throw new IllegalArgumentException("Check view #"+c.id()+". Use nonnegative show times within the project, slice 0–1, probe radius ≤106 mm.");
            views.add(new View(at,c,fade,lo,hi,travel));
        }
        views.sort(Comparator.comparingDouble(View::at));
        for(int i=1;i<views.size();i++)if(views.get(i).at-views.get(i-1).at<max(1e-8,views.get(i-1).fade)-1e-10)
          throw new IllegalArgumentException("View keys must have distinct show times and nonoverlapping fades.");
        for(var c:score.lane("camera")){
            String mode=c.args().get(1);
            if(!List.of("Cut","Linear","Smooth","Dolly").contains(mode))throw new IllegalArgumentException("Unknown camera interpolation");
            keys.add(new Key(show(c.second()),shot(c),mode));
        }
    }
    static Shot shot(Score.Cue c){
        var a=c.args();
        for(int j=9;j<12;j++)if(!List.of("true","false").contains(a.get(j)))throw new IllegalArgumentException("Choose overlay on or off.");
        return new Shot(parseDouble(a.get(2)),parseDouble(a.get(3)),parseDouble(a.get(4)),parseDouble(a.get(5)),parseDouble(a.get(6)),
                parseDouble(a.get(7)),parseDouble(a.get(8)),Boolean.parseBoolean(a.get(9)),Boolean.parseBoolean(a.get(10)),Boolean.parseBoolean(a.get(11)));
    }
    static List<String> args(Shot s,String name,String mode){
        return List.of(name,mode,""+s.x(),""+s.y(),""+s.z(),""+s.yaw(),""+s.pitch(),""+s.distance(),""+s.fov(),
                ""+s.labels(),""+s.probe(),""+s.blade());
    }
    double show(double t){
        t=clamp(t,0.,duration);
        Part p=pieces.getFirst();
        for(var q:pieces){if(q.tick>t)break;p=q;}
        return p.start+(p.tick==t?0:p.hold+(t-p.tick)/p.rate);
    }
    double physical(double time){
        time=clamp(time,0.,length);
        Part p=pieces.getFirst();
        for(var q:pieces){if(q.start>time)break;p=q;}
        double t=min(duration,p.tick+max(0,time-p.start-p.hold)*p.rate);
        return abs(t-rint(t))<=max(1e-10,4*(ulp(time)+ulp(p.start)+ulp(p.hold))*p.rate)?rint(t):t;
    }
    Shot camera(double p){
        if(keys.isEmpty())return Shot.preset(-1);
        Key a=keys.getFirst();
        if(p<=a.at)return a.shot;
        for(int i=1;i<keys.size();i++){
            Key b=keys.get(i);
            if(p<b.at)return Shot.blend(a.shot,b.shot,(p-a.at)/(b.at-a.at),a.mode);
            a=b;
        }
        return a.shot;
    }
}
