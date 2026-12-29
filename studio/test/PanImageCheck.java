package org.gastronomica.research;

import java.nio.file.Path;
import java.awt.image.DataBufferByte;
import java.util.Arrays;
import static java.lang.Math.*;
import static org.gastronomica.research.PanRun.*;
import static org.gastronomica.research.PanView.*;

/** Deterministic replay, observation timing, cell exposure and camera/framing checks. */
final class PanImageCheck {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static double clearance(PanView m){
        double min=1;
        for(int i=0;i<m.xyz.length/3;i++)min=min(min,margin(m,V.of(m.xyz,i)));
        var f=m.data.f;double d=.5*f.dx();
        for(int i=0;i<m.m*m.m;i++){
            if(f.height(i)<DRAW_DEPTH)continue;
            for(int j=0;j<8;j++){
                V v=new V(f.x(i)+((j&1)==0?-d:d),f.y(i)+((j&2)==0?-d:d),(j&4)==0?0:f.height(i));
                min=min(min,margin(m,v));
            }
        }
        return min;
    }
    static double margin(PanView m,V v){
        V p=m.project(v);
        return min(min(p.x()/m.w,1-p.x()/m.w),min(p.y()/m.h,1-p.y()/m.h));
    }
    public static void main(String[] args)throws Exception{
        var run=load(Path.of(args[0]));var shot=new PanPlate(run,Path.of(args[1]));
        int total=(int)round(60*shot.duration());double min=1,limit=0;
        int previous=0,rewinds=0;
        byte[] exact=null;
        for(int i=0;i<total;i++){
            double t=i/60.;var cue=shot.sample(t);
            int k=0;
            while(k<run.last()&&run.p.when(k+1)<=cue.physical()+1e-10)k++;
            var img=shot.frame(t,480);
            check(k==shot.previous,"Wrong observation at frame "+i);
            if(k<previous)rewinds++;previous=k;
            if(i==total/2)exact=((DataBufferByte)img.getRaster().getDataBuffer()).getData();
            for(int side=0;side<2;side++){
                if(cue.side()!=2&&cue.side()!=side)continue;
                var m=shot.views[side];
                check(Arrays.equals(m.data.record(),run.at(k,side)),"Changed state");
                check(abs(m.visibleVolume-m.meshVolume)<1e-16,"Exposed mesh volume");
                double c=clearance(m);if(c<min){min=c;limit=t;}
            }
        }
        var again=shot.frame((total/2)/60.,480);
        check(Arrays.equals(exact,((DataBufferByte)again.getRaster().getDataBuffer()).getData()),"Replay image mismatch");
        System.out.println(fmt("%s  %d frames  %d backwards  minimum margin %.2f%% at %.3f s",
                run.p.trial(),total,rewinds,100*min,limit));
        check(min>0,"Clipped matter");
    }
}
