import org.gastronomica.PhaseCell;
import org.gastronomica.PhaseCell.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.PrintWriter;
import java.util.List;
import java.util.Locale;
import static org.gastronomica.PhaseCell.Path.*;

/**
 * Matched cooling challenges. Gram inputs at the experiment boundary.
 * All conversion and withdrawal through the existing independent-bands/1 Core.
 */
public final class Pairs {
    private static final double CELSIUS = 273.15;
    private static final List<String> MODES = List.of("constant","delayed","noLag","arrested","reversible");
    private static final List<String> DRAWS = List.of(
        "intact", "base", "half", "first", "low", "high", "blind", "slowHalf");
    private static double minEntropy=Double.POSITIVE_INFINITY, maxClosure=0, maxMass=0, maxHeat=0;
    private static long steps=0;
    private static void require(boolean ok) {
        if(!ok) throw new IllegalArgumentException("Invalid matched challenge");
    }
    private static double entropy(PhaseCell x) {
        double sum=0;
        for (var b:x.bands()){
            double m=b.solidKg()+b.liquidKg();
            sum+=m*b.cpJkgK()*StrictMath.log((CELSIUS+x.temperatureC())/(CELSIUS+10));
            if(b.transitionC()!=null) sum+=b.liquidKg()*b.latentJkg()/(CELSIUS+b.transitionC());
        }
        return sum;
    }
    private static void auditStep(PhaseCell old, Exchange step){
        var next=step.next();
        double t=CELSIUS+next.temperatureC(), t0=CELSIUS+old.temperatureC();
        double d=0,q=0;
        for(int k=0;k<old.bands().size();k++){
            var b=old.bands().get(k);
            double c=(b.solidKg()+b.liquidKg())*b.cpJkgK();
            double dh=(next.bands().get(k).liquidKg()-b.liquidKg())*b.latentJkg();
            double sigma=b.transitionC()==null?0:dh*(1/(b.transitionC()+CELSIUS)-1/t);
            require(sigma>=0);
            d+=sigma+c*(StrictMath.log(t/t0)-(t-t0)/t);
            q+=dh+c*(t-t0);
        }
        double discrepancy=entropy(next)-entropy(old)-q/t-d;
        maxClosure=Math.max(maxClosure,Math.abs(discrepancy));
        maxHeat=Math.max(maxHeat,Math.abs(q-step.heatJ()));
        minEntropy=Math.min(minEntropy,d);
        require(d>=0 && Math.abs(discrepancy)<1e-11 && Math.abs(q-step.heatJ())<2e-8);
        steps++;
    }
    private static void ledger(PhaseCell before, PhaseCell x, PhaseCell p, double q){
        var packets=p==null ? List.<PhaseCell>of() : List.of(p);
        Cycles.check(before,x,packets,q);
        double e=x.energyJ()+(p==null?0:p.energyJ())-before.energyJ()-q;
        double dm=x.massKg()+(p==null?0:p.massKg())-before.massKg();
        maxHeat=Math.max(maxHeat,Math.abs(e));
        maxMass=Math.max(maxMass,Math.abs(dm));
        require(Math.abs(dm)<1e-14);
    }
    private static boolean first(Band b){ return b.id().startsWith("A/1/"); }
    private static Draw split(PhaseCell x,String kind,double grams){
        var b=x.bands();
        double[] kg=new double[b.size()];
        double d=grams*.001, left=d;
        switch(kind){
            case "intact": return new Draw(x,null);
            case "half": case "slowHalf": case "first":
                double weight=(kind.equals("first")?1:.5)*d/Cycles.liquid(x,"A/1/");
                for(int i=1;i<b.size();i++) if(first(b.get(i))) kg[i]=weight*b.get(i).liquidKg();
                left=kind.equals("first")?0:d*.5;
                break;
            case "low": case "high": case "blind":
                for(int j=0;j<b.size() && left>0;j++){
                    int i=kind.equals("high")?b.size()-1-j:j;
                    Band a=b.get(i);
                    if(first(a) && (!kind.equals("blind") || a.transitionC()<=12)){
                        kg[i]=Math.min(a.liquidKg(),left);
                        left-=kg[i];
                    }
                }
                require(kind.equals("blind") || left==0);
                break;
            case "base": break;
            default: throw new IllegalArgumentException();
        }
        kg[0]=left;
        var out=x.remove(kg);
        require(Math.abs(out.packet().massKg()-d)<1e-14);
        require(Math.abs(entropy(x)-entropy(out.next())-entropy(out.packet()))<1e-12);
        return out;
    }
    /** The only age dependence is in a cooling segment after a temperature step.
     * The exact integrated exposure over [a,b] replaces the freeze coefficient. */
    private static Exchange advance(PhaseCell c, String mode, boolean slow, double t, int a,int b){
        double k=.002*(slow?.5:1)*(mode.equals("delayed")?(a+b)/100.:1);
        var rates=new Rates(.010,k,mode.equals("noLag")?0:2);
        var path=switch(mode){
            case "constant","delayed","noLag" -> KINETIC;
            case "arrested" -> ONE_WAY;
            case "reversible" -> REVERSIBLE;
            default -> throw new IllegalArgumentException();
        };
        var e=c.hold(t,b-a,path,rates);
        auditStep(c,e);
        return e;
    }
    private static void trial(PrintWriter w,PhaseCell at,String mode,String draw,double grams,boolean hot){
        var d=split(at,draw,grams);
        var packet=d.packet();
        PhaseCell c=d.next();
        double net=0;
        var order=hot ? new int[]{35,10,35,10} : new int[]{10,20,10};
        for(int cycle=0;cycle<order.length;cycle++){
            int target=order[cycle];
            double from=c.temperatureC(), q=0;
            for(int i=0;i<100;i++){
                var e=advance(c,mode,draw.equals("slowHalf"),target,i,i+1);
                q+=e.heatJ();
                net+=e.heatJ();
                c=e.next();
                ledger(at,c,packet,net);
                double excess=q-(target-from)*c.massKg()*Cycles.CP;
                w.println(String.join(",",mode,draw,hot?"full":"partial",""+(cycle+1),""+(i+1),""+target,
                    ""+q,""+excess,""+(1000*c.liquidKg()),""+c.excessJ(),
                    ""+(packet==null?0:1000*Cycles.liquid(packet,"A/1/")),
                    ""+(packet==null?0:packet.energyJ())));
            }
        }
    }
    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        if(args.length!=4) throw new IllegalArgumentException("table output n withdrawal_g");
        int n=Integer.parseInt(args[2]);
        double grams=Double.parseDouble(args[3]);
        require(n>=1 && grams>=.001 && grams<=5.7);
        var spec=new Cycles(Path.of(args[0]),"AMF");
        var start=new PhaseCell(10,35,10,spec.bands("A",n,.020));
        var init=start.hold(20,1,REVERSIBLE,Cycles.K);
        auditStep(start,init);
        try(var out=new PrintWriter(Files.newBufferedWriter(Path.of(args[1]),java.nio.file.StandardOpenOption.CREATE_NEW))){
            out.println("return,draw,protocol,step,second,C,Q_J,Q_phase_J,liquid_g,excess_J,draw_first_g,packet_J");
            for(var m:MODES) for(var d:DRAWS) for(boolean hot:new boolean[]{false,true})
                trial(out,init.next(),m,d,grams,hot);
            if(out.checkError()) throw new java.io.IOException("output");
        }
        System.out.println("{\"n\":"+n+",\"draw_g\":"+grams+",\"heat_error_J\":"+maxHeat+
            ",\"entropy_error_J_K\":"+maxClosure+",\"minimum_generation_J_K\":"+minEntropy+
            ",\"mass_error_kg\":"+maxMass+",\"holds\":"+steps+"}");
    }
}
