package org.gastronomica.studio;

import org.gastronomica.studio.DcwFile.Project;
import org.gastronomica.studio.Score.Cue;
import java.util.*;
import java.nio.file.*;
import static java.lang.Math.*;

final class DcwExamples {
    static Shot offset(Shot s,double mm){
        return new Shot(s.x()+mm*cos(toRadians(s.yaw())),s.y(),s.z()-mm*sin(toRadians(s.yaw())),
          s.yaw(),s.pitch(),s.distance(),s.fov(),false,false,s.blade());
    }
    static Score view(Score s,int t,String field,String source,double delay,double fade,double travel,String note){
        return s.put(new Cue(s.nextId(),t,"view",List.of(field,""+delay,""+fade,"0.06","0.94",""+travel,source,note,"-28","0","true"),true,false));
    }
    static Score chart(Score s){
        for(var c:s.lane("camera"))if(c.second()==51||c.second()==56){
            var a=c.args();var pose=offset(ShowClock.shot(c),109);
            s=s.put(new Cue(c.id(),c.second(),"camera",ShowClock.args(pose,a.get(0),a.get(1)),true,false));
        }
        s=view(s,51,"Temperature","Flow",.12,.25,0,"After the first sweep");
        s=view(s,51,"Moisture","Flow",1.25,.4,0,"Water distribution");
        s=view(s,53,"Setting","Flow",0,.3,0,"Matrix only");
        s=view(s,56,"Natural","Flow",0,.38,0,"-");
        return s;
    }
    static Project cream(Session s){
        var p=DcwDemo.build(s);return new Project(chart(p.a()),chart(p.b()));
    }
    static Score key(Score s,int tick,String op,String... args){return s.put(new Cue(s.nextId(),tick,op,List.of(args),true,false));}
    static Score pose(Score s,int tick,Shot shot,String name,String mode){
        return s.put(new Cue(s.nextId(),tick,"camera",ShowClock.args(shot,name,mode),true,false));
    }
    static Project tin(){
        Score s=new Score(160,false,List.of());
        s=key(s,0,"tin","10","15","15","20");
        s=s.put(new Cue(2,0,"tinHeat",List.of("140"),true,true));
        s=key(s,80,"tinHeat","190");
        s=key(s,0,"time","20","0");
        s=key(s,100,"time","6","6");
        s=key(s,100,"mark","Section · fixed physical state");
        s=key(s,130,"tinHeat","20");
        var tin=Shot.preset(5);
        var deep=new Shot(tin.x(),tin.y(),tin.z(),22,47,151,36,false,false,false);
        var side=new Shot(tin.x(),tin.y(),tin.z(),-32,56,163,34,false,false,false);
        s=pose(s,0,tin,"Tin","Smooth");
        s=pose(s,100,offset(deep,35),"Section","Smooth");
        s=pose(s,105,offset(side,35),"Arc","Smooth");
        s=pose(s,130,tin,"Return","Cut");
        s=view(s,100,"Cutaway","Tin",.12,.23,2.7,"Revolved layer geometry");
        s=view(s,100,"Temperature","Tin",3.0,.32,0,"At 100 simulated seconds");
        s=view(s,100,"Moisture","Tin",4.2,.4,0,"Through the depth");
        s=view(s,100,"Natural","Tin",5.45,.38,0,"-");
        return new Project(s,null);
    }
    public static void main(String[] args)throws Exception{
        var s=Session.replay(Path.of(args[0]));
        for(String name:List.of("Cream-timing","Tin-section")){
            var p=name.startsWith("Cream")?cream(s):tin();
            var b=p.b()==null?null:ScoreRun.compute(p.comparison(),null);
            if(b!=null)s.reference().check(b.at(100));
            var a=ScoreRun.compute(p.a(),b);
            var path=Path.of(args[1]).resolve(name+".dcw");
            DcwFile.save(path,p,a,b);
            var restored=DcwFile.open(path);
            if(!restored.project().equals(p))throw new AssertionError("round trip");
            System.out.println(name+"  "+a.digest()+"  B "+(b==null?"—":b.digest()));
            System.out.println("show duration "+new ShowClock(p.a()).length+" s    reused prefix through "+a.reusedThrough());
            for(var q:a.traces()){
                double peak=0;
                for(double v:q.values())if(Double.isFinite(v))peak=max(peak,abs(v));
                System.out.println(q.name()+" · "+q.unit()+" · max |A| "+peak+" · end "+q.at(a.duration()));
            }
        }
    }
}
