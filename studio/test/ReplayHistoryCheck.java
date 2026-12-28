package org.gastronomica.studio;

import java.nio.file.Files;
import java.nio.file.Path;

/** Read only the supplied historical example set. Use no personal files. */
public final class ReplayHistoryCheck {
    public static void main(String[] args) throws Exception {
        Path base=Path.of(args[0]);
        int full=0, current=0, events=0;
        try (var files=Files.walk(base)) {
            for(Path f:files.filter(p->p.toString().endsWith(".gstudio")).sorted().toList()){
                var s=Session.load(f);
                if(s.extended()){
                    s.verify();
                    try {
                        new ReplayTimeline(s);
                        throw new AssertionError("Accepted incomplete history "+f);
                    }catch(IllegalStateException ex){
                        if(!ex.getMessage().contains("Extended"))throw ex;
                    }
                    current++;
                } else {
                    var ref=s.reference();
                    var replay=new ReplayTimeline(s);
                    replay.at(0);
                    for(var e:replay.events()){
                        var a=replay.before(e);
                        var b=replay.after(e);
                        if(a.recording().size()!=e.index()||b.recording().size()!=e.index()+1)
                            throw new AssertionError("Wrong boundary "+f+" "+e);
                        events++;
                    }
                    ref.check(replay.at(replay.duration()));
                    replay.at(replay.duration()/2);
                    ref.check(replay.at(replay.duration()));
                    ref.check(s);
                    full++;
                }
                System.out.printf("%s %s %d s%n",s.extended()?"CURRENT":"FULL",base.relativize(f),(int)s.seconds());
            }
        }
        if(full==0)throw new AssertionError("No Full fixtures");
        System.out.printf("PASS %d Full, %d recorded interventions each checked before and after, %d Extended round-trips with replay refused%n",full,events,current);
    }
}
