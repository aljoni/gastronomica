import java.util.Locale;
public final class External {
    private static Experiment advance(Experiment x,int seconds) {
        for(int t=0;t<seconds;t+=60) x=x.step(Math.min(seconds-t,60));
        return x;
    }
    static double yieldPct(Experiment x) {
        double initial=0,mass=0;
        for(var c:x.columns()){
            initial+=c.profile.balance().initialKg();
            mass+=c.profile.massKg();
        }
        return 100*mass/initial;
    }
    public static void main(String[] args) {
        System.out.println("model,nominalC,panC,min,immediateYield,restedYield");
        for(int nominal:new int[]{160,210}) for(int pan:new int[]{nominal,nominal-10,nominal+10})
            for(int m=nominal==160?3:2; m<=(nominal==160?6:3); m++)
                for(boolean pooled:new boolean[]{false,true}) {
                    var sample=new Experiment.Sample("bacon",19383,2,8,40,true);
                    var e=new Experiment.Exposure(pan,22,310,true,false);
                    var x=pooled?StripTrial.start(sample,e,"coupled",11):new Experiment(sample,e,sample.project(),0,0);
                    x=advance(x,m*30);
                    x=advance(x.change(new Experiment.Exposure(pan,22,310,true,true)),m*30);
                    double hot=yieldPct(x);
                    x=advance(x.change(new Experiment.Exposure(pan,22,310,false,true)),3600);
                    System.out.printf(Locale.ROOT,"%s,%d,%d,%d,%.8f,%.8f%n",pooled?"coupled":"moving",nominal,pan,m,hot,yieldPct(x));
                }
    }
}
