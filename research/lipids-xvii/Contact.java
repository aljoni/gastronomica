import org.gastronomica.PhaseCell;
import java.util.List;
import java.nio.file.Path;

/** A static resistance upstream of the IX calorimeter. No withdrawal and no change of gap. */
public final class Contact {
    private Contact(){}
    public static void main(String[] args)throws Exception {
        System.out.println("bands_per_interval,substeps,path,U_Wm2K,time_s,temperature_C,liquid_g,bath_J,residual_J");
        var amf=new Cycles(Path.of("../lipids-viii/phase/material.csv"),"AMF");
        double area=Math.PI*1e-4,air=.0264/8e-5,wet=.15/8e-5;
        for(int n:new int[]{8,32,64})for(int sub:new int[]{1,4,16}){
            int k=0;
            for(double u:new double[]{air,1000,(air+wet)/2,wet,3000}){
                var initial=new PhaseCell(10,35,10,amf.bands("A",n,.001));
                var cell=initial;
                double q=0;
                String path=List.of("air","low","half","wet","high").get(k++);
                for(int i=1;i<=180*sub;i++){
                    var next=cell.step(((i-1)/(60*sub))%2==0?35:10,u*area,0,1./sub,Cycles.K);
                    q+=next.heatJ();
                    cell=next.next();
                    if(i%(30*sub)==0){
                        Cycles.check(initial,cell,List.of(),q);
                        System.out.println(n+","+sub+","+path+","+u+","+(i/sub)+","+cell.temperatureC()+","+cell.liquidKg()*1000+","+q+","+(cell.energyJ()-initial.energyJ()-q));
                    }
                }
            }
        }
    }
}
