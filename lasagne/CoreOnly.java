import java.util.List;
import org.gastronomica.*;
import org.gastronomica.forming.ShearSpectrum;
import org.gastronomica.forming.Sheet;
import org.gastronomica.kettle.Kettle;
import org.gastronomica.layered.LayeredOven;

/** An external consumer of the library alone. A two-material coupon, no recipe or recorded data. */
public final class CoreOnly {
    static void check(boolean ok) { if(!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        var p=new Parameters(1,0,1,.06);
        var catalogue=Ingredients.builtIn();
        var vat=new Kettle(new Kettle.Vessel(400,1,1,10,0,20,.5),20,p);
        vat.add(catalogue.get("milk"),.06,20);
        vat.add(catalogue.get("flour"),.01,18);
        for(int i=0;i<40;i++) vat.step(.5,350,Action.STIR,.5,Kettle.Flow.SUSPENSION);
        check(vat.vesselC()>20 && Math.abs(vat.residualJ())<1e-7);
        var blend=new Mixture(p).add(catalogue.get("flour"),.08,20)
                     .add(catalogue.get("egg"),.04,12).advance(30,Environment.insulated(),Action.KNEAD,.7);
        var strip=new Sheet(blend,.1,.008,2).press(.004,2);
        var pieces=strip.cut(.1);
        check(Math.abs(pieces.piece().food().massKg()+pieces.remainder().food().massKg()-.12)<1e-14);
        var layer=vat.copyBatch();
        var first=new LayeredOven.Layer("A",pieces.piece().material(),.004,3);
        var second=new LayeredOven.Layer("B",layer,vat.food().volumeM3()/.01,4);
        var start=new LayeredOven(List.of(first,second),.01,.25,true);
        var hot=start.copy().bake(30,165).rest(20,20);
        var cold=start.copy().rest(50,20);
        check(start.observe().seconds()==0 && hot.observe().meanC()>cold.observe().meanC());
        check(Math.abs(hot.ledger().residualJ())<1e-7 && Math.abs(hot.ledger().residualKg())<1e-12);
        var shear=new ShearSpectrum(List.of(new ShearSpectrum.Mode(.1,8000),new ShearSpectrum.Mode(5,10000)));
        var h=shear.relaxed().ramp(.0001,.5);
        var resume=shear.restore(h.end().elasticShear());
        check(h.end().stressPa()==resume.stressPa());
        check(resume.ramp(0,1).end().stressPa()<resume.stressPa());
        System.out.println("PASS java.base + Core, seven cells, independent branches and detached shear state");
        System.out.println(hot.ledger());
    }
}
