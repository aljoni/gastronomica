import org.gastronomica.research.Strip;
import org.gastronomica.research.Strip.Plan;
import java.nio.file.*;
import java.io.*;

class Study {
    public static void main(String[] args)throws IOException{
        Path out=Path.of(args[1]);
        try(var ledger=new PrintWriter(Files.newBufferedWriter(out.resolve("runs.csv"),StandardOpenOption.CREATE_NEW))){
            ledger.println("case,s,left_g,centre_flux_mg_s,loss_J,plate_C,steps,peak_error_J,peak_error_kg,seconds");
            for(String row:Files.readAllLines(Path.of(args[0]))){
                if(row.startsWith("#") || row.isBlank())continue;
                var a=row.split(",");
                if(a.length!=9 || !a[0].matches("[a-zA-Z0-9_-]+"))throw new IllegalArgumentException(row);
                var p=new Plan(Integer.parseInt(a[1]),Double.parseDouble(a[2]),Integer.parseInt(a[3]),
                    Double.parseDouble(a[4]),Double.parseDouble(a[5]),Double.parseDouble(a[6]),
                    Double.parseDouble(a[7]),a[8]);
                long start=System.nanoTime();
                var frames=Strip.record(p);
                double wall=(System.nanoTime()-start)*1e-9;
                double mass=0,error=0;
                var zero=frames.getFirst().ledger();
                for(var f:frames){
                    var b=f.ledger();
                    mass=Math.max(mass,Math.abs(b.leftOriginKg()-zero.leftOriginKg())+
                                       Math.abs(b.rightOriginKg()-zero.rightOriginKg()));
                    error=Math.max(error,Math.abs(b.residualJ()));
                    if(!(mass<1e-13 && error<1e-8 && b.dissipatedJ()>=0))throw new ArithmeticException(row+" "+b);
                    ledger.println(a[0]+","+b.timeS()+","+f.leftGrams()+","+f.cells().get(p.cells()/2-1).fluxMGs()
                        +","+b.dissipatedJ()+","+b.plateC()+","+b.steps()+","+error+","+mass+","+wall);
                }
                try(var w=new PrintWriter(Files.newBufferedWriter(out.resolve(a[0]+".csv"),StandardOpenOption.CREATE_NEW))){
                    Strip.csv(w,frames);
                }
            }
            if(ledger.checkError())throw new IOException("incomplete ledger");
        }
    }
}
