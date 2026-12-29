import org.gastronomica.ConfinedBed;
import static org.gastronomica.ConfinedBed.*;

class Probe {
  public static void main(String[] args) {
    var m = new Material(.35,.2,.2,.25,1000,900,2000,75000,22,30,.4,50000,2e-12,true,1e7,1000,10000);
    var bed = new ConfinedBed(m,1,.006,.0004,15);
    var start=bed.layer(0);
    bed.step(.125,new Drive(15,0,1e-12,true,0));
    System.out.println("trace unchanged oil? "+(start.carrierKg()==bed.layer(0).carrierKg())+" out "+bed.totals().collectedKg());
    var md = new Material(.35,1e-13,.4,.25-1e-13,1000,900,2000,75000,22,30,.4,50000,2e-12,true,1e7,1000,10000);
    var dry = new ConfinedBed(md,1,.006,.0004,15);
    var ds=dry.layer(0);
    dry.step(.125,new Drive(15,0,4000,true,0));
    System.out.println("dry unchanged oil? "+(ds.carrierKg()==dry.layer(0).carrierKg())+" out "+dry.totals().collectedKg());
    var stiff = new Material(.35,.2,.2,.25,1000,900,2000,75000,22,30,.4,2e6,2e-12,false,2e6,0,0);
    var high = new ConfinedBed(stiff,1,.006,.0004,15);
    high.step(.5,new Drive(15,0,0,true,.0012));
    System.out.println("load "+high.totals().loadPa()+" unloading from "+high.layer(0).framePa()+" yields absolute pressure "+(101325.-high.layer(0).framePa()));
    high.step(1,new Drive(15,0,0,false,0));
    System.out.println("accepted step, absolute pressure after relaxation "+(101325.+high.layer(0).pressurePa()));
  }
}
