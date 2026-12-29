package org.gastronomica.research;
import org.gastronomica.MemoryBody;
import org.gastronomica.SoftBody;
import java.util.*;
import java.io.*;
import java.nio.file.*;

public final class MemoryCheck {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void row(PrintWriter w, double... data){
        for(double x:data) w.print(x+" ");
        w.println();
    }
    public static void main(String[] args)throws IOException {
        var s=new MemoryBody(3);
        for(int i=0;i<120;i++)s.advance(1,55,0);
        try(var w=new PrintWriter(Files.newBufferedWriter(Path.of(args[0]),StandardOpenOption.CREATE_NEW))){
            w.println(s.steps());
            row(w,s.xyz());row(w,s.temperature());row(w,s.phase());row(w,s.volume());
            row(w,s.stress());row(w,s.reaction());row(w,s.plastic());
            row(w,s.plasticHeat(),s.heat(),s.dragLoss());
        }
        System.out.println(s.steps()+" "+s.height()+" "+s.plasticHeat()+" "+s.residual());
        for(boolean enabled:new boolean[]{false,true}){
            var a=new MemoryBody(4,9.81,1,MemoryBody.DRAG,true,enabled);
            var old=new SoftBody(4);
            for(int t=1;t<=600;t++){
                a.advance(1,t<=180?55:15,0);
                if(!enabled){
                    old.advance(1,t<=180?55:15,0);
                    check(Arrays.equals(a.xyz(),old.xyz())&&Arrays.equals(a.temperature(),old.temperature()));
                }
                check(Math.abs(a.residual())<1e-8);
                if(t%60==0){
                    a=MemoryBody.restore(a.checkpoint());
                    System.out.printf(Locale.ROOT,"%s %d %.6f %.7g %.5f %.4g %.3f %.2g%n",enabled,t,
                      a.height()*1000,a.contact()*1e6,Arrays.stream(a.plastic()).max().orElseThrow(),
                      a.plasticHeat(),Arrays.stream(a.temperature()).max().orElseThrow(),a.residual());
                }
            }
        }
    }
}
