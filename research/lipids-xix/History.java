package org.gastronomica.research;

import java.util.Arrays;
import java.util.Locale;
import static org.gastronomica.research.Hob.*;

/** Question raised in the desktop experiment. Does doubling the heat input double the release? */
public final class History {
    private History(){}
    public static void main(String[] args) {
        System.out.println("n,steps_s,source_J,centre_C,mean_body_C,height_mm,film_mL,film_change_uL,balance_J");
        for(int[] mesh:new int[][]{{4,4},{3,4},{5,4},{4,8},{6,4}}){
            Plan p=parse(example("Direct").text().replace("FLOOR 64 4 4 ","FLOOR 64 "+mesh[0]+" "+mesh[1]+" "));
            Hob.Record original=Hob.Record.run(p);
            byte[] saved=original.digest();
            State a=original.frame(360);
            // Branch at the observation used in the desktop study. Drive actually diverges only at 180.
            Plan b=p.fork(56,32,false,0);
            Hob.Record edited=Hob.Record.run(b,original,56,360,i->{});
            for(int t=0;t<=180;t++)need(Arrays.equals(edited.states.get(t),original.states.get(t)),"Common state drift");
            need(Arrays.equals(original.digest(),saved),"Parent was changed");
            if(mesh[0]==4&&mesh[1]==4)
                need(Arrays.equals(Hob.Record.run(b).digest(),edited.digest()),"Different fresh history");
            for(State s:new State[]{a,edited.frame(360)})
                System.out.printf(Locale.ROOT,"%d,%d,%.8f,%.10f,%.10f,%.10f,%.10f,%.10f,%.4g%n",
                    p.n(),p.steps(),s.pan.inputJ(),s.pan.at(0),s.mean(),s.height()*1000,s.filmMl(),(s.filmMl()-a.filmMl())*1000,s.residual());
        }
    }
}
