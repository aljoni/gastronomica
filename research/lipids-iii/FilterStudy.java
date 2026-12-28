import org.gastronomica.DrainageGrid.Filter;
import java.io.Writer;
import java.nio.file.Path;
import static org.gastronomica.research.Joint.*;

/** Independent resistance perturbations on each outlet. */
public final class FilterStudy {
    static void run(Writer w,String id,double aperture,int scale,int dt,boolean sameRate,boolean sfc,String tag)throws Exception{
        var p=plan(id);
        var filter=new Filter(.002,1e-12,aperture);
        var rig=p.build(scale,dt,sameRate,sfc,filter);
        var s=rig.begin();
        for(int sec=0;sec<END;sec+=600){
            s.advance(p.drive(sec),600/dt);
            if(s.timeS()!=sec+600)throw new AssertionError("Filter time");
            JointStudy.summary(w,id+"-"+aperture+"-"+tag,s.account());
        }
        System.out.println(id+" "+aperture+" "+tag+" "+s.account().oilOutKg()*1000);
    }
    public static void main(String[] args)throws Exception{
        try(var w=JointStudy.file(Path.of(args[0]),"filter",JointStudy.HEAD)){
            for(String id:new String[]{"base","cap","marbled"}){
                for(double aperture:new double[]{1,.25,.0625})run(w,id,aperture,1,2,false,true,"nominal");
                if(!id.equals("marbled")){
                    run(w,id,.25,2,2,false,true,"refined");
                    run(w,id,.25,1,1,false,true,"short");
                    run(w,id,.25,1,2,true,true,"equal");
                    run(w,id,.25,1,2,false,false,"peak");
                }
            }
        }
    }
}
