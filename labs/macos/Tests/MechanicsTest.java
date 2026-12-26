import java.util.Random;
import org.gastronomica.*;

/** Cross-check checkpoint, display decoupling, withheld contact and long hot exposures. */
public final class MechanicsTest {
    private static void verify(boolean condition, String diagnostic) {
        if (!condition) throw new AssertionError(diagnostic);
    }
    private static Experiment sample(String mode, int cells, double mm) {
        var s = new Experiment.Sample("bacon",19383,mm,8,cells,true);
        return StripTrial.start(s,new Experiment.Exposure(170,22,310,true,false),mode,11);
    }
    private static double mass(Experiment x) {
        return x.columns().stream().mapToDouble(c -> c.profile.massKg()*1000).sum();
    }
    private static Experiment flip(Experiment x) {
        var e=x.exposure();
        return x.change(new Experiment.Exposure(e.panC(),e.ambientC(),e.h(),e.onPan(),!e.turned()));
    }
    private static void playback() {
        var x=sample("coupled",40,4);
        var y=x;
        for(int i=1;i<=8;i++){
            x=x.step(60);
            for(int t=0;t<60;t++) {
                y=y.step(1);
                if(t%4==0) Snapshot.json(y);
            }
            String state=LabCheckpoint.save(x,false);
            verify(state.equals(LabCheckpoint.save(y,false)), "render frequency or batch changed history");
            y=LabCheckpoint.load(state);
            if(i%2==0 && i<8){
                var before=x.strip().body();
                x=flip(x); y=flip(y);
                if(i==2){
                    var after=x.strip().body();
                    verify(Math.abs(after.supported()-before.supported())>.03, "support redistributes on inversion");
                    verify(after.shape().limited(), "first turn reaches the angular limit");
                    verify(after.transfer(0).equals(before.transfer(0)), "no elapsed time");
                }
            }
        }
        verify(Math.abs(mass(x)-23.072)<.002,"8-minute mass regression");
        verify(x.strip().body().pool().orElseThrow().lipidKg()>.001,"retained pan lipid");
    }
    private static void extremes() {
        Random rng=new Random(19383);
        for(String mode : new String[]{"oneway","dry","coupled","finite"}) {
            Experiment x=sample(mode,12,mode.equals("coupled")?2:7);
            for(int step=0;step<60;step++) {
                int h=step<45?1200:rng.nextInt(1201);
                x=x.change(new Experiment.Exposure(step<45?260:5+rng.nextInt(256),22,h,
                        step<45 || rng.nextBoolean(),rng.nextBoolean())).step(60);
                var a=x.strip().body();
                verify(a.supported()>=0 && a.supported()<=1 && mass(x)>0, "invalid geometry");
                for(var c:x.columns()){
                    var b=c.profile.balance();
                    verify(Math.abs(b.residualKg())<1e-9 && Math.abs(b.residualJ())<1e-5,"food drift");
                }
                if(step%10==0) x=LabCheckpoint.load(LabCheckpoint.save(x,false));
            }
            verify(x.seconds()==3600,"explicit clock");
        }
    }
    public static void main(String[] args) {
        playback();
        if(args.length>0) extremes();
        System.out.println("PASS 480-tick coupled replay, snapshot isolation, inversion, lipid and mass"
                +(args.length>0?", four hour-long stress histories":""));
    }
}
