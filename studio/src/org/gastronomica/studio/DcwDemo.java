package org.gastronomica.studio;

import java.io.*;
import java.nio.file.*;
import java.util.List;
import org.gastronomica.studio.DcwFile.Project;
import org.gastronomica.studio.Score.Cue;

/** Example built from the supplied Full action record. No treatment of named recipes in the engine. */
final class DcwDemo {
    static Project build(Session kitchen){
        var src=Score.imported(kitchen);
        int id=src.nextId();
        var pan=Shot.preset(3);
        var wide=Shot.preset(-1);
        var high=new Shot(pan.x(),pan.y(),pan.z(),-12,79,635,26.5,false,false,true);
        var angle=new Shot(pan.x(),pan.y(),pan.z(),26,45,440,35,true,true,true);
        var finish=new Shot(pan.x(),pan.y(),pan.z(),-21,49,505,33,false,false,true);
        var m=src.put(new Cue(id++,0,"probe",List.of("Pan","-28","0","1"),true,false));
        m=m.put(new Cue(id++,0,"mark",List.of("Shared start"),true,false));
        m=m.put(new Cue(id++,51,"mark",List.of("20 g · B"),true,false));
        m=m.put(new Cue(id++,62,"mark",List.of("20 g · A"),true,false));
        m=m.put(new Cue(id++,0,"camera",ShowClock.args(wide,"Kitchen","Smooth"),true,false));
        m=m.put(new Cue(id++,34,"camera",ShowClock.args(high,"Overhead","Smooth"),true,false));
        m=m.put(new Cue(id++,50,"camera",ShowClock.args(pan,"First sweep","Cut"),true,false));
        m=m.put(new Cue(id++,51,"camera",ShowClock.args(angle,"Probe","Dolly"),true,false));
        m=m.put(new Cue(id++,56,"camera",ShowClock.args(angle.dolly(870),"Pull back","Smooth"),true,false));
        m=m.put(new Cue(id++,72,"camera",ShowClock.args(high,"Crossing","Smooth"),true,false));
        m=m.put(new Cue(id++,100,"camera",ShowClock.args(finish,"Finish","Cut"),true,false));
        m=m.put(new Cue(id++,0,"time",List.of("5","0"),true,false));
        m=m.put(new Cue(id++,49,"time",List.of("0.65","0"),true,false));
        m=m.put(new Cue(id++,51,"time",List.of("1","2"),true,false));
        m=m.put(new Cue(id++,55,"time",List.of("2","0"),true,false));
        m=m.put(new Cue(id++,71,"time",List.of("1","0"),true,false));
        m=m.put(new Cue(id++,74,"time",List.of("4","0"),true,false));
        return new Project(m.put(m.lane("pour").getFirst().at(62)),m);
    }
    public static void main(String[] args)throws Exception{
        var s=Session.replay(Path.of(args[0]));
        var project=build(s);
        var b=ScoreRun.compute(project.b(),null);s.reference().check(b.at(100));
        var a=ScoreRun.compute(project.a(),b);
        DcwFile.save(Path.of(args[1]),project,a,b);
        System.out.println(project.differences());
        System.out.println("A "+a.digest()+" B "+b.digest()+" reused through "+a.reusedThrough());
        for(int t:new int[]{0,50,51,52,61,62,72,100}){
            System.out.println(t+" s · A then B");
            for(int i=0;i<a.traces().size();i++){
                var q=a.traces().get(i);System.out.println(q.name()+" ("+q.unit()+") "+q.at(t)+" "+b.traces().get(i).at(t));
            }
        }
    }
}
