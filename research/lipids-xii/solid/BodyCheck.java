import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import org.gastronomica.SoftBody;

/** Plain JDK 21 tests. No assertions flag required. */
public final class BodyCheck {
    private BodyCheck() {}
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }
    private static void near(double a, double b, double epsilon, String key) {
        check(Math.abs(a-b) <= epsilon, key + " " + a + " vs " + b);
    }
    private static void reject(Runnable r) {
        try { r.run(); }
        catch (IllegalArgumentException ok) { return; }
        throw new AssertionError("invalid state accepted");
    }

    private static double sum(double[] a) { return Arrays.stream(a).sum(); }
    private static double mean(double[] a) { return sum(a) / a.length; }
    private static double max(double[] a) { return Arrays.stream(a).max().orElseThrow(); }
    private static double min(double[] a) { return Arrays.stream(a).min().orElseThrow(); }

    // Eight-node hex volume by four triangles around each face centroid,
    // using the divergence theorem. Independent of Gauss Jacobians.
    private static final int[][] FACES = {
        {0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6}
    };
    private static double geometric(int n, double[] xyz, double[] volume) {
        double tot = 0;
        int m = n+1;
        for (int i=0; i<volume.length; i++) {
            int p = i%n + m*(i/n%n) + m*m*(i/n/n);
            int[] a = {p,p+1,p+m,p+m+1,p+m*m,p+m*m+1,p+m*m+m,p+m*m+m+1};
            double v = 0;
            for (var face:FACES) {
                double x = 0, y = 0, z = 0;
                for (int b:face) {
                    x += xyz[3*a[b]];
                    y += xyz[3*a[b]+1];
                    z += xyz[3*a[b]+2];
                }
                for (int j=0; j<4; ++j) {
                    int r=3*a[face[j]], s=3*a[face[(j+1)%4]];
                    v += x*(xyz[r+1]*xyz[s+2]-xyz[r+2]*xyz[s+1])
                       + y*(xyz[r+2]*xyz[s]-xyz[r]*xyz[s+2])
                       + z*(xyz[r]*xyz[s+1]-xyz[r+1]*xyz[s]);
                }
            }
            near(v/24, volume[i], 1e-17, "geometry volume");
            tot += v / 24;
        }
        return tot;
    }

    private static void constraints(SoftBody s) {
        near(s.mass(), .0072, 1e-16, "mass");
        double[] x = s.xyz(), f = s.liquid(), v = s.volume(), t = s.temperature();
        check(min(f)>=0 && max(f)<=1 && min(v)>0, "phase, volume");
        check(min(t)>9.99 && max(t)<55.01, "scenario temperature");
        check(s.dragLoss() >= -1e-13, "dissipation");
        near(s.residual(), 0, 1e-9*(1+s.absoluteHeat()+Math.abs(s.work())), "energy residual");
        near(geometric(s.resolution(),x,v),sum(v),1e-17,"total volume");
        int m = s.resolution()+1;
        for (int a=0; a<x.length/3; a++) {
            int i=a%m, j=a/m%m, k=a/m/m;
            int b = j + i*m + k*m*m, c = m-1-i + j*m + k*m*m;
            if(k==0) near(x[3*a+2],0,0,"sliding guide");
            near(x[3*a],x[3*b+1],1e-11,"xy");
            near(x[3*a]+x[3*c],.02,1e-11,"mirror");
            near(x[3*a+2],x[3*c+2],1e-11,"z");
        }
    }

    private static void staticLimit() {
        // Pxx=Pyy=0 reduces axial dead loading to one scalar equation.
        double lo=1, hi=1.2;
        for(int i=0;i<60;i++){
            double a=(lo+hi)/2, b=Math.exp((1-a*a)/3)/(a*a);
            if(1600*(a*a-b*b)/b>80) hi=a;
            else lo=a;
        }
        double b=Math.exp((1-lo*lo)/3)/(lo*lo);
        var s=new SoftBody(3,0,1,SoftBody.DRAG,true);
        s.advance(1,15,0);
        near(s.height(),.02,0,"stationary");
        near(s.heat(),0,0,"adiabatic");
        near(s.contact(),.0004,1e-17,"stationary area");
        s.advance(60,15,80);
        double z=s.height();
        near(z,.02*b,1e-11,"uniaxial height");
        near(s.contact(),.0004*lo*lo,1e-12,"uniaxial footprint");
        near(sum(s.reaction()),.032,1e-10,"total reaction");
        near(mean(s.stress()),80/(lo*lo),1e-6,"axial Cauchy stress");
        constraints(s);
        s.advance(60,15,0);
        near(s.height(),.02,1e-11,"recovery");
        near(s.elastic(),0,1e-11,"elastic recovery");
        near(s.dragLoss(),s.work(),1e-11,"cycle");
        System.out.println("Static axial solution m " + .02*b + ", computed " + z + ", unload " + s.height());
    }

    private static void regular() {
        staticLimit();
        reject(()->new SoftBody(1));
        var s=new SoftBody(3);
        reject(()->s.advance(3,56,0));
        reject(()->s.advance(4,20,81));
        reject(()->s.advance(4,10,-.1));
        reject(()->s.advance(Double.NaN,10,0));
        reject(()->s.advance(0,10,0));
        reject(()->s.advance(4,Double.NaN,0));
        s.advance(100,55,40);
        constraints(s);
        var record=s.checkpoint();
        check(s.conforms(3) && !s.conforms(4), "grid metadata");
        check(!new SoftBody(3,9.81,.5,SoftBody.DRAG,true).conforms(3), "time control metadata");
        check(!new SoftBody(3,9.81,1,SoftBody.DRAG,false).conforms(3), "contact metadata");
        Thread.currentThread().interrupt();
        try {
            s.advance(1,55,0);
            throw new AssertionError("missing cancellation");
        } catch (CancellationException ok) {
            check(Thread.interrupted(),"interrupted status");
            check(Arrays.equals(record,s.checkpoint()),"cancellation rollback");
        }
        byte[] corrupt=record.clone();
        corrupt[corrupt.length/2]^=4;
        reject(()->SoftBody.restore(corrupt));
        reject(()->SoftBody.restore(Arrays.copyOf(record,record.length-1)));
        var b=SoftBody.restore(record);
        b.advance(80,15,0);
        constraints(b);
        check(Arrays.equals(record,s.checkpoint()),"parent changed");
        s.advance(80,55,40);
        constraints(s);
        check(s.height()<b.height() && s.heat()>b.heat(),"no branch response");
        System.out.println("Warm and released heights m " + s.height() + " " + b.height());
        var fixed=new SoftBody(3,9.81,1,SoftBody.DRAG,false);
        var moving=new SoftBody(3);
        fixed.advance(180,55,0);
        moving.advance(180,55,0);
        constraints(fixed);
        constraints(moving);
        check(moving.heat()>fixed.heat(),"footprint ablation");
        System.out.println("Fixed and current footprint heat J " + fixed.heat() + " " + moving.heat());
    }

    private static void restart(Path p, boolean resume) throws IOException {
        SoftBody s;
        if(!resume) {
            s=new SoftBody(4);
            s.advance(90,55,0);
            Files.write(p.resolve("body.bin"),s.checkpoint());
        } else {
            s=SoftBody.restore(Files.readAllBytes(p.resolve("body.bin")));
        }
        s.advance(90,55,20);
        s.advance(60,15,0);
        constraints(s);
        if(!resume) Files.write(p.resolve("goal.bin"),s.checkpoint());
        else check(Arrays.equals(s.checkpoint(),Files.readAllBytes(p.resolve("goal.bin"))),"restart differs");
        System.out.println("Restart " + (resume?"byte identical":"reference") + " at t=" + s.time());
    }

    private static void output(SoftBody s) {
        System.out.printf(Locale.ROOT,
            "%d,%g,%d,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%.14g,%d%n",
            s.resolution(),s.time(),s.steps(),s.height()*1e3,s.contact()*1e6,sum(s.volume())*1e6,
            min(s.temperature()),max(s.temperature()),mean(s.liquid()),max(s.stress()),min(s.reaction()),
            s.heat(),s.latent(),s.elastic(),s.gravityChange(),s.work(),s.dragLoss(),s.firstOrderDrag(),s.residual(),
            s.checkpoint().length);
    }

    private static void run(String[] a) {
        long before=System.nanoTime();
        var s=new SoftBody(Integer.parseInt(a[1]),Double.parseDouble(a[2]),Double.parseDouble(a[3]),
                           SoftBody.DRAG*Double.parseDouble(a[4]),Boolean.parseBoolean(a[5]));
        System.out.println("n,s,steps,height_mm,contact_mm2,volume_ml,Tmin_C,Tmax_C,fusible_liquid,max_compression_Pa,min_reaction_N,heat_J,latent_J,elastic_J,gravity_J,work_J,dissipation_J,linear_drag_J,residual_J,restart_B");
        for(int i=0; i<240; i++) {
            s.advance(1,55,Double.parseDouble(a[6]));
            if(i==59 || i==119 || i==179 || i==239){
                constraints(s);
                output(s);
            }
        }
        System.err.printf(Locale.ROOT,"run and diagnostics %.4f s%n",(System.nanoTime()-before)*1e-9);
    }

    private static void negative() {
        var s = new SoftBody(5);
        for(int i=0; i<300; i++){
            byte[] prev = s.checkpoint();
            try {
                s.advance(1,55,80);
            } catch (ArithmeticException expected) {
                check(expected.getMessage().contains("injectivity"),"unexpected refusal");
                check(Arrays.equals(prev,s.checkpoint()),"failed step mutated parent");
                System.out.println("Last accepted second " + s.time() + ". " + expected.getMessage());
                return;
            }
        }
        throw new AssertionError("revisit negative control");
    }

    private static void snapshot() {
        var s = new SoftBody(2);
        s.advance(130,55,20);
        constraints(s);
        System.out.println(s.steps());
        for(double[] q:new double[][]{s.xyz(),s.temperature(),s.liquid(),s.volume(),s.stress(),s.reaction()}){
            for(double x:q) System.out.print(x+" ");
            System.out.println();
        }
    }

    private static void cooling() {
        var s=new SoftBody(6);
        double exported=0, previous=0, minimum=Double.POSITIVE_INFINITY, minForce=minimum;
        System.out.println("second,height_mm,area_mm2,mean_f,net_heat_J,entropy_J_K,bath_entropy_J_K,min_generated_J_K,min_reaction_N");
        for(int i=1; i<=240; i++) {
            double bath=i<=120?55:15, q=s.heat();
            s.advance(1,bath,0);
            double[] x=s.temperature(), f=s.liquid();
            double entropy=0;
            for(int j=0; j<x.length; j++)
                entropy+=Math.log((x[j]+273.15)/288.15)*1000+1500*Math.log(1+10*f[j]/293.15);
            entropy*=s.mass()/x.length;
            exported-=(s.heat()-q)/(bath+273.15);
            minimum=Math.min(minimum,entropy+exported-previous);
            minForce=Math.min(minForce,min(s.reaction()));
            previous=entropy+exported;
            check(minimum>=-1e-11, "entropy");
            if(i%60==0) {
                constraints(s);
                System.out.printf(Locale.ROOT,"%d,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g%n",
                        i,s.height()*1e3,s.contact()*1e6,mean(f),s.heat(),entropy,exported,minimum,minForce);
            }
        }
    }

    private static void robin() {
        for(int n:new int[]{2,4,8,16,32}){
            // One second: sample first- and second-layer response without phase change.
            var s=new SoftBody(n,0,1,SoftBody.DRAG,true);
            s.advance(1,19,0);
            constraints(s);
            System.out.print(n+" ");
            double[] t=s.temperature();
            for(int i=0;i<n;i++)System.out.print(t[n*n*i]+" ");
            System.out.println();
        }
    }

    public static void main(String[] a) throws IOException {
        switch(a[0]) {
            case "check" -> regular();
            case "record" -> restart(Path.of(a[1]),false);
            case "resume" -> restart(Path.of(a[1]),true);
            case "run" -> run(a);
            case "negative" -> negative();
            case "snapshot" -> snapshot();
            case "robin" -> robin();
            case "cooling" -> cooling();
            default -> throw new IllegalArgumentException("Unknown operation");
        }
    }
}
