package org.gastronomica.research;
import org.gastronomica.PoreVolume;
import static org.gastronomica.research.Column.*;

/** One-at-a-time contrasts. No fitted probability distribution. */
public final class Sensitivity {
    private Sensitivity(){}
    static void run(String id,double perm,double pressure,double h,double start,double azimuth){
        var m=new PoreVolume.Medium(OIL,PHI,2e-9*perm,pressure,8e5,.16,h,48);
        var v=start(16,m,angle(32,azimuth),start);
        for(int t=1;t<=32;t++){
            v.advance(t,1,.8);
            if(t==16)v.tilt(angle(-32,azimuth));
        }
        System.out.println(id+","+line(v));
    }
    public static void main(String[] args){
        System.out.println("case,"+HEADER);
        run("control",1,120,120,32,32);
        run("kHalf",.5,120,120,32,32);
        run("kTwice",2,120,120,32,32);
        run("soft",1,60,120,32,32);
        run("stiff",1,240,120,32,32);
        run("insulate",1,120,0,32,32);
        run("warm",1,120,120,39,32);
        run("east",1,120,120,32,0);
    }
}
