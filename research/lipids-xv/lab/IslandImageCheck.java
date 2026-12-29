package org.gastronomica.research;

import java.nio.file.Path;
import java.awt.image.DataBufferByte;
import java.util.Arrays;
import static java.lang.Math.*;
import static org.gastronomica.research.IslandRun.*;
import static org.gastronomica.research.IslandView.*;

/** Deterministic replay, observation timing, cell exposure and camera/framing checks. */
final class IslandImageCheck {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static double clearance(IslandView m){
        double min=1;
        if(!m.pose.plateMap())for(var node:m.data.nodes())min=min(min,margin(m,V.of(node)));
        double d=.5*m.data.pitch();
        for(var c:m.data.columns()){
            if((m.pose.plateMap()?c.release()<=0:c.depth()<DRAW_DEPTH))continue;
            for(int j=0;j<8;j++){
                V v=new V(c.x()+((j&1)==0?-d:d),c.y()+((j&2)==0?-d:d),
                    m.pose.plateMap()||(j&4)==0?0:c.depth());
                min=min(min,margin(m,v));
            }
        }
        return min;
    }
    static double margin(IslandView m,V v){
        V p=m.project(v);
        return min(min(p.x()/m.w,1-p.x()/m.w),min(p.y()/m.h,1-p.y()/m.h));
    }
    public static void main(String[] args)throws Exception{
        var run=load(Path.of(args[0]));var shot=new IslandPlate(run,Path.of(args[1]));
        int total=(int)round(60*shot.duration());double min=1,limit=0;
        int previous=0,rewinds=0;double peakRate=0,peakVolumeError=0;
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
                var state=run.state(k,side);
                check(m.data.equals(IslandSurface.sample(state))&&Arrays.equals(state.record(),run.at(k,side)),"Changed sample");
                double volume=0,d=m.data.pitch();
                for(var c:m.data.columns()){
                    if(c.depth()>=DRAW_DEPTH&&!m.pose.plateMap())volume+=c.open()*c.depth()*d*d;
                    peakRate=max(peakRate,c.release());
                }
                peakVolumeError=max(peakVolumeError,abs(volume-m.drawnVolume));
                check(abs(volume-m.drawnVolume)<1e-17,"Film volume at "+i);
                check(abs(m.visibleVolume-m.meshVolume)<1e-16,"Exposed mesh volume");
                double c=clearance(m);if(c<min){min=c;limit=t;}
            }
        }
        var again=shot.frame((total/2)/60.,480);
        check(Arrays.equals(exact,((DataBufferByte)again.getRaster().getDataBuffer()).getData()),"Replay image mismatch");
        System.out.println(fmt("%s  %d frames  %d backwards  minimum margin %.2f%% at %.3f s",
                run.p.trial(),total,rewinds,100*min,limit));
        System.out.println(fmt("Peak rate %.4g µg/s  film volume error %.3g m³",peakRate*1e9,peakVolumeError));
        check(min>0,"Clipped matter");
        var view=new IslandView(IslandSurface.sample(run.state(run.last(),1)));
        for(int f=0;f<fields().length;f++){
            var a=view.render(420,340,new Pose(12,43,1,0,0,f,1,60,0));
            int[] ids=view.id;
            var b=view.render(420,340,new Pose(12,43,1,0,0,f,1,60,82));
            check(Arrays.equals(ids,view.id),"Light affected cell identity");
            check(Arrays.equals(a.getRGB(0,0,420,340,null,0,420),b.getRGB(0,0,420,340,null,0,420))==(f!=0),
                "Unexpected effect of lighting on field "+f);
        }
    }
}
