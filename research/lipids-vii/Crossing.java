import java.util.Arrays;
import org.gastronomica.ConfinedColumn.State;

/** Compare sealed-end cumulative order with a mixed-cell donor on the same calculated flows.
 * End before unloading. No piston backflow admitted. */
final class Crossing {
    static void run(String name,int n,double dt){
        run(name,n,dt,false,false);
    }
    static void run(String name,int n,double dt,boolean mixed,boolean fractionFirst){
        Column c=new Column(name,n,dt);
        final double phi=.941,V=Column.H*Column.A/n;
        State s=c.model.start();
        // Clear initial chamber. Mark an initial band 0.4–0.6 mm below piston.
        double[] tag=new double[n],transfer=new double[n+1];
        Arrays.fill(tag,17*n/20,18*n/20,V*phi);
        double initial=Column.A*.0002*phi;
        double[] stored={0,0},bath={0,0},exported={0,0};
        double err=0,bulk=0;
        while(s.seconds()<160){
            double t=s.seconds()+dt;
            var result=mixed ? c.model.advanceMixed(s,dt,c.load(t),c.outlet(t,60,name.equals("restricted")?10:100))
                             : c.model.advance(s,dt,c.load(t),c.outlet(t,60,name.equals("restricted")?10:100));
            double[] q=result.rate();
            if(q[n]<0 || result.drain()<0) throw new ArithmeticException("early reversal");
            for(int f=1;f<=n;f++){
                int donor=q[f]<0?f:f-1;
                double available=V*(phi-s.at(donor));
                // Form the bounded fraction before multiplying a tiny label.
                transfer[f]=fractionFirst ? (dt*q[f]/available)*tag[donor]
                                          : dt*q[f]*tag[donor]/available;
            }
            double total=0;
            for(int i=0;i<n;i++){
                double old=V*(phi-s.at(i)),now=V*(phi-result.state().at(i));
                if(dt*(Math.max(q[i+1],0)+Math.max(-q[i],0))>old)throw new ArithmeticException("donor CFL");
                tag[i]+=transfer[i]-transfer[i+1];
                if(!(tag[i]>=0 && tag[i]<=now+1e-20)) throw new ArithmeticException("tag capacity");
                total+=tag[i];
            }
            double before=c.receiver.stock()+c.receiver.compliance()*s.pressure();
            s=result.state();
            bulk=Math.max(bulk,Math.abs(c.model.residual(s)));
            if(!(bulk<1e-15) || (before>0 && dt*result.drain()>before))
                throw new ArithmeticException("displacement balance or receiver availability");
            // Only the first min(Vout - clear overburden, Vtag) can cross under ordering.
            double gross=s.bath()+c.receiver.compliance()*s.pressure();
            double exact=Math.min(initial,Math.max(0,gross-Column.A*.0004*phi));
            for(int m=0;m<2;m++){
                double incoming=m==0?exact-exported[0]:transfer[n];
                if(incoming<0 || incoming>dt*q[n]+1e-20)throw new ArithmeticException("inlet amount");
                exported[m]+=incoming;
                double leaving=before==0?incoming:dt*result.drain()*stored[m]/before;
                stored[m]+=incoming-leaving;
                bath[m]+=leaving;
                if(!(stored[m]>=0 && stored[m]<=c.receiver.stock()+c.receiver.compliance()*s.pressure()+1e-20))
                    throw new ArithmeticException("chamber");
                double residual=(m==0?initial-exact:total)+stored[m]+bath[m]-initial;
                err=Math.max(err,Math.abs(residual));
            }
        }
        if(!(err<1e-18 && (name.equals("base")||name.equals("restricted"))==(exported[0]==0)))
            throw new AssertionError("unexplained attributed arrival or residual");
        System.out.println(name+","+n+","+dt+","+1e9*(s.bath()+c.receiver.compliance()*s.pressure())
            +","+1e9*exported[0]+","+1e9*exported[1]+","+1e9*bath[0]+","+1e9*bath[1]+"," +err+","+bulk);
    }
    public static void main(String[] args){
        System.out.println("case,n,dt_s,expelled_uL,ordered_uL,donor_uL,ordered_bath_uL,donor_bath_uL,error_m3,bulk_error_m3");
        for(String key:new String[]{"base","restricted","calibrated","drained"}){
            for(int n:new int[]{20,40,80,160})run(key,n,.0625);
            if(key.equals("base")) for(int n:new int[]{320,640,1280})run(key,n,.0625);
            for(double dt:new double[]{1,.5,.25,.125})run(key,80,dt);
        }
    }
}
