import java.io.*;
import java.nio.file.*;
import org.gastronomica.StripAssembly;

/** Additional post-forecast export for interactive inspection, in initial material order. */
public final class Trace {
    private static void emit(PrintWriter out,String mode,StripAssembly a,String event){
        var shape=a.shape();
        var line=new StringBuilder(mode).append(',').append(a.seconds()).append(',').append(event);
        for(var p:shape.points()) line.append(',').append(p.xM()*1000).append(',').append(p.liftM()*1000);
        for(int j=0;j<a.size();j++){
            var s=shape.stations().get(j);
            line.append(',').append(s.contact()).append(',').append(a.transfer(j).fluxWm2())
                .append(',').append(s.strain()).append(',').append(s.curvaturePerM());
        }
        out.println(line);
    }
    public static void main(String[] args)throws IOException{
        int n=StripTrial.COUNT;
        try(var out=new PrintWriter(Files.newBufferedWriter(Path.of(args[0])))){
            out.print("trial,s,event");
            for(int i=0;i<=4*n;i++)out.print(",xMm"+i+",liftMm"+i);
            for(int j=0;j<n;j++)out.print(",support"+j+",fluxWm2"+j+",strain"+j+",bendPerM"+j);
            out.println();
            for(String mode:new String[]{"oneway","dry","coupled","finite"}){
                var s=new Experiment.Sample("bacon",19383,4,8,40,true);
                var e=new Experiment.Exposure(170,22,310,true,false);
                var a=StripTrial.start(s,e,mode,n).strip().body();
                emit(out,mode,a,"sample");
                for(int t=1;t<=480;t++){
                    a=a.advance(1,1);
                    emit(out,mode,a,"sample");
                    if(t%120==0 && t<480){
                        e=new Experiment.Exposure(170,22,310,true,!e.turned());
                        a=a.change(StripTrial.control(e));
                        emit(out,mode,a,"turn");
                    }
                }
            }
            if(out.checkError())throw new IOException("Output failure");
        }
    }
}
