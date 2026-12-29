package org.gastronomica.research;

import static org.gastronomica.Clearance.*;
import static org.gastronomica.research.GapRun.*;
import static org.gastronomica.research.GapChecks.*;
import static java.lang.Math.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;

/** Reproduce and refine each observable separately. */
public final class Qualification {
    static void summary(Plan p,String id){
        double t=System.nanoTime();
        Journal j=run(p,null,0,p.last(),i->{});
        double cpu=(System.nanoTime()-t)*1e-9;
        double max=0,me=0,te=0,fe=0,closing=0,contact=0;
        State start=j.s(0);
        for(int i=0;i<=j.end();i++){
            State s=j.s(i);
            Budget b=s.sums();
            ledger(start,s);
            max=max(max,s.lift());
            me=max(me,abs(s.kg()-start.kg()-b.incoming()+b.expelled()));
            te=max(te,abs(s.thermal()-start.thermal()-b.heating()-b.advected()-b.loss()));
            Field f=j.field(i);
            fe=max(fe,abs(f.force()+f.reaction()+f.actuator()-p.at(i).down()-SPRING*s.lift()));
            if(f.reaction()>0&&i>240&&contact==0)contact=i*.05;
            if(s.lift()>0)closing=i*.05;
        }
        State peak=j.s(240),end=j.s(j.end());
        System.out.printf(Locale.ROOT,"%s,%d,%.8g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g%n",
           id,p.rig().n(),.05/p.sub(),max*1e6,peak.lift()*1e6,peak.top(),end.top(),end.sums().expelled()*1e6,
           j.s(110).total(1)*1e6,j.s(110).at(p.rig().n()/2).temp(),end.sums().loss(),closing,contact,me,te,fe,cpu);
    }
    public static void main(String[] args)throws Exception{
        Plan a=parse(PULSE);
        Journal j=run(a,null,0,480,k->{});
        Plan other=parse(Files.readString(Path.of("lab/Keep.slit")));
        Journal revised=run(other,j,240,480,k->{});
        if(!Arrays.equals(encode(revised),encode(run(other,null,0,480,k->{})))||j.s(480).lift()!=0||revised.s(480).lift()<=0)
            throw new AssertionError("Branch disagreement");
        reject(()->run(other,j,241,480,k->{}));
        System.out.println("trial,n,dt_s,max_um,h12minusStop_um,T12_C,T24_C,expelled_mg,west5_5_mg,midcell5_5_C,diss_J,lastAbove_s,firstStopAfter12_s,maxKg,maxJ,maxN,wall_s");
        for(String id:new String[]{"Pulse","Keep","Load","Fixed","Steady","Reverse"})
            summary(parse(Files.readString(Path.of("lab/"+id+".slit"))),id);
        for(int n:new int[]{8,16,32,64,128,256})summary(new Plan(new Rig(n,80e-6,0,.02,.016),0,40,a.list()),"dx");
        for(int sub:new int[]{5,10,20,40,80})summary(new Plan(a.rig(),0,sub,a.list()),"dt");
    }
}
