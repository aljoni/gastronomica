import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.Immersion;
import org.gastronomica.Immersion.*;
import static java.lang.StrictMath.*;

/** Challenge a second transport assumption without modifying any of the forward scenarios. */
public final class Entry {
    private static final double X=.1032,XE=1.1437;
    private static final double REFD=1.36e-10*pow(cbrt(3*(.000215/(1+X))*(.99/1450+.01/1550+X/997)
            /.95/(4*PI))/.0030095,2);
    private record Case(boolean coated,double scale,double ratio) {
        private Immersion make(double temp,boolean external,int n) {
            double x=external?.136:X;
            double mass=external?.020:.0215;
            var seed=new Solid(external?93:100,mass/(1+x),x,.01,1450,1700,.05,temp==93?24:temp);
            var bath=new Liquid(external?.040:temp==93?.5:5*mass/(1+x),0,0,0,0,0,temp);
            var law=new Law(n,coated?59e-6:0,ratio,16,REFD*scale,25000,XE,.1,.4,250,false);
            return new Immersion(seed,law,bath,n/6);
        }
        private double training(int n,int step) {
            var p=make(16,false,n);
            double sums=0;
            for (int t=step;t<=28800;t+=step) {
                p.advance(step,16,0);
                if(t%900!=0) continue;
                double u=-expm1(-pow(t/12719.87,1.13));
                var q=p.read();
                double x=q.shells().stream().mapToDouble(Shell::waterKg).sum()/(.0215/(1+X));
                sums+=pow((x-X)/(XE-X)-u,2);
            }
            return sqrt(sums/32);
        }
    }
    private static void row(PrintWriter out,Object... values) {
        var line=new StringJoiner(",");
        for (var v:values) line.add(v.toString());
        out.print(line+"\n");
    }
    private static void challenge(String tag,Case c,PrintWriter test) {
        for (int temp:new int[]{24,55,93}) {
            boolean ohio=temp!=93;
            var p=c.make(temp,ohio,48);
            for (int t=0;t<=10800;t+=5) {
                if(t>0) p.advance(5,temp,ohio?0:30);
                if(t%300!=0) continue;
                var q=p.read(); var a=q.shells().getFirst(); var b=q.shells().getLast();
                double dry=ohio?.02/1.136:.0215/(1+X);
                double x=q.shells().stream().mapToDouble(Shell::waterKg).sum()/dry;
                double y=100*((q.storedKg()-q.bath().kg())/dry-(ohio?1.136:1+X));
                if(!(abs(q.energyErrorJ())<1e-4 && q.maxSpeciesErrorKg()<1e-11)) throw new ArithmeticException();
                row(test,tag,temp,t/60,y,x,a.waterKg()/a.dryReferenceKg(),b.waterKg()/b.dryReferenceKg(),a.tempC(),b.tempC(),q.energyErrorJ(),q.maxSpeciesErrorKg());
            }
        }
    }
    public static void main(String[] args) throws Exception {
        var path=Path.of(args[0]);
        Files.createDirectory(path);
        try (var out=new PrintWriter(Files.newBufferedWriter(path.resolve("training.csv")));
             var test=new PrintWriter(Files.newBufferedWriter(path.resolve("predictions.csv")))) {
            row(out,"coated,scale,D16,ratio,rmse");
            row(test,"trial,temp_C,minutes,gain_g_per100dry,X,centre_X,edge_X,centre_C,edge_C,error_J,max_species_error_kg");
            for(boolean coated:new boolean[]{false,true}) {
                Case best=null;
                double score=Double.POSITIVE_INFINITY;
                // 13 interior scales and 17 shell ratios on logarithmic grids. No external points in score.
                for(int i=-6;i<=6;i++) for(int j=0;j<=(coated?16:0);j++) {
                    var c=new Case(coated,pow(2,i/2.0),pow(10,-j/4.0));
                    double error=c.training(24,15);
                    row(out,coated,c.scale,REFD*c.scale,c.ratio,error);
                    if(error<score) { score=error; best=c; }
                }
                var optimum=Objects.requireNonNull(best);
                System.out.println(optimum+" UK normalised RMSE "+score+" refined "+optimum.training(48,5));
                challenge(coated?"shell_fit":"uniform_fit",optimum,test);
            }
            challenge("nominal_shell",new Case(true,1,.01),test);
            challenge("uncalibrated_moving",new Case(false,1,1),test);
            if(out.checkError() || test.checkError()) throw new IOException("Export failed");
        }
    }
}
