import org.gastronomica.ConfinedBed;
import static org.gastronomica.ConfinedBed.*;
class DryRefine {
  public static void main(String[] args) {
    for (int n=1;n<=4096;n*=2) {
      double f=1e-6;
      var m = new Material(.35,f,.4,.25-f,1000,900,2000,75000,22,30,.4,50000,2e-12,true,1e7,1000,10000);
      var bed = new ConfinedBed(m,1,.006,.0004,15);
      double dt=.01/n, speed=.5*f*.006/.01;
      for(int i=0;i<n;i++)bed.step(dt,new Drive(15,0,0,true,speed));
      System.out.printf("n=%d f=%.3e p=%.4e W=%.8f T=%.4f la=%.4e lb=%.4e E=%.2e%n",n,f,bed.totals().loadPa(),bed.totals().workJ(),bed.layer(0).temperatureC(),bed.layer(0).liquidAkg(),bed.layer(0).liquidBkg(),bed.totals().errorJ());
    }
  }
}
