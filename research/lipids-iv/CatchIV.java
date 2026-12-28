import java.io.*;
import java.nio.file.*;

/** One-way handoff. Each minute's measured-by-model outflow is collected as a discrete batch. */
public final class CatchIV {
    public static void main(String[] args)throws Exception{
        var b=new HotBed(HotBed.Setup.standard("marbled"));
        try(var out=Files.newBufferedWriter(Path.of(args[0],"receipts.csv"),StandardOpenOption.CREATE_NEW)){
            out.write("time_s,well,source,kg,J\n");
            double[] previous=new double[4],energy=new double[4];
            while(b.t<HotBed.END){
                b.step();
                if(b.t%60!=0)continue;
                b.check();
                for(int w=0;w<2;w++)for(int s=0;s<2;s++){
                    int i=w*2+s;
                    double end=s==1?b.rich[w]:b.released[w]-b.rich[w];
                    double heat=s==1?b.richJ[w]:b.exitJ[w]-b.richJ[w];
                    double mass=end-previous[i],q=heat-energy[i];
                    if(!(mass>=0 && q>=0 && q<=2010*100*mass))throw new ArithmeticException("Receipt");
                    out.write(b.t+","+w+","+s+","+mass+","+q+"\n");
                    previous[i]=end;energy[i]=heat;
                }
            }
        }
    }
}
