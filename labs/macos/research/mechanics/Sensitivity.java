import java.util.*;
import org.gastronomica.*;

/** Additional development diagnostics. Inputs are perturbations, not fitted material values. */
public final class Sensitivity {
    static void run(double delta, double stiffness) {
        var base=Experiment.LEAN;
        var fractions=new EnumMap<>(base.fractions());
        fractions.merge(Component.WATER,delta,Double::sum);
        fractions.merge(Component.FAT,-delta,Double::sum);
        var matrix=new Ingredient("matrix",fractions,base.glutenFraction(),base.yeastFraction(),
                base.emulsifierFraction(),base.ph(),base.bufferCapacity(),base.particleSizeM(),
                base.densityKgM3(),base.umami(),base.fatMeltC(),base.coagulableFraction(),base.denaturationC());
        var s=new Experiment.Sample("bacon",19383,4,8,40,true);
        var st=StripTrial.start(s,new Experiment.Exposure(170,22,310,true,false),"coupled",11).strip().body();
        List<List<StripAssembly.Lane>> rows=new ArrayList<>();
        for(int j=0;j<st.size();j++){
            List<StripAssembly.Lane> row=new ArrayList<>();
            for(int k=0;k<st.lanes(j);k++){
                var col=st.copyColumn(j,k);
                if(k==0) col=s.slab("A",matrix,4,col.geometry().scale(),MoistureMaterial.muscle()).copy();
                var m=st.material(j,k);
                var law=new StripMechanics.Material(m.rawPa()*stiffness,m.setPa()*stiffness,
                        m.crystalPa()*stiffness,m.parallel(),m.transverse(),m.angleRad());
                row.add(new StripAssembly.Lane(col,law,st.drainRatePerS(j,k)));
            }
            rows.add(row);
        }
        st=StripAssembly.start(1,.152,9.80665,true,rows,PanPool.empty(170),st.environment());
        double peak=0, support=0, first=0;
        int limited=0;
        for(int tick=0;tick<=480;tick++){
            for(int phase=0;phase<2;phase++) {
                if(phase==1){
                    if(tick==0 || tick==480 || tick%120!=0)break;
                    var e=st.environment();
                    st=st.change(new StripAssembly.Environment(170,310,e.air(),true,!e.turned()));
                }
                double lift=st.shape().points().stream().mapToDouble(StripMechanics.Node::liftM).max().orElseThrow()*1000;
                if(tick==120 && phase==1)first=lift;
                peak=Math.max(peak,lift);
                if(st.shape().limited())limited++;
            }
            if(tick==480)break;
            support+=st.supported()/480;
            st=st.advance(1,1);
        }
        double grams=0;
        for(int j=0;j<st.size();j++)for(int k=0;k<st.lanes(j);k++)grams+=1000*st.profile(j,k).massKg();
        if(delta==0 && stiffness==1 && Math.abs(grams-23.0723557788)>1e-7)
            throw new IllegalStateException("Control drifted");
        System.out.printf(Locale.ROOT,"%.3f,%.3f,%.2f,%.5f,%.5f,%.6f,%d,%.6f%n",
                fractions.get(Component.WATER),fractions.get(Component.FAT),stiffness,first,peak,support,limited,grams);
    }
    public static void main(String[] args) {
        System.out.println("leanWater,leanFat,modulusScale,afterTurnMm,peakMm,meanSupport,limitedFrames,massG");
        for(double delta:new double[]{-.05,0,.05}) run(delta,1);
        for(double factor:new double[]{.5,2})run(0,factor);
    }
}
