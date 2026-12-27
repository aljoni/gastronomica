import java.io.PrintWriter;
import java.util.Arrays;
import static java.lang.StrictMath.*;

/** Track individual material pairs at every step, including same-step ties. */
final class FractureLog {
    private final PrintWriter output;
    private final String variant;
    private final double dt;
    private final double[] previous,peak;
    private final int[] peakStep;
    int failed;
    FractureLog(PrintWriter out,String name,double step,int n){
        output=out;variant=name;dt=step;previous=new double[n];peak=new double[n];peakStep=new int[n];
        Arrays.fill(peak,-1);
    }
    // Both dynamics use the end-of-step extension to test the pre-break spring.
    void sample(int id,int step,boolean last,int left,int right,double spring,double area,
                double strength,boolean broken,double displacement){
        if(Double.isNaN(previous[id])) {
            if(!broken)throw new AssertionError("Healed bond");
            return;
        }
        double stress=spring*abs(displacement)/area;
        if((stress>strength)!=broken)throw new AssertionError("Different rupture rule");
        if(stress>peak[id]){
            peak[id]=stress;peakStep[id]=step;
        }
        if(broken || last) {
            ConnectedStudy.row(output,variant,dt,id,left,right,step,step*dt,broken?1:0,previous[id],
                stress,strength,peak[id],peakStep[id]*dt,displacement,broken?.5*spring*displacement*displacement:0);
            if(broken)failed++;
        }
        previous[id]=broken?Double.NaN:stress;
    }
}
