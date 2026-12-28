import java.util.*;
import org.gastronomica.SharedPores;
import org.gastronomica.SharedPores.Store;
import org.gastronomica.SharedPores.Path;

/** Known charge, one calibrated-by-construction pressure compliance, two collection rates. */
final class Fixture {
    public static void main(String[] args){
        System.out.println("setting,dt_s,water_m3,lipid_m3,water_cup_m3,lipid_cup_m3,p_Pa,stored_J,dissipated_J,work_error_J");
        for(String setting:List.of("equal","unequal","resist","sealed","pair","dry"))
            for(int n=1;n<=32;n*=2)drain(setting,1./n);
        for(double k:new double[]{0,1000,12000,1e8}){
            SharedPores.Support s=SharedPores.support(1e-5,12000,k,1.2e-6);
            double strain=(1.2e-6-s.outwardVolume())/1e-5;
            double elastic=.5*(12000*strain*strain*1e-5+k*s.outwardVolume()*s.outwardVolume()/1e-5);
            if(Math.abs(elastic-s.storedJ())>1e-16 || Math.abs(12000*strain-s.pressure())>1e-9)
                throw new ArithmeticException("support");
        }
    }
    static void drain(String id,double dt){
        double K=id.equals("pair")?4000:2000,ref=12e-6;
        double c=5e-10*(id.equals("pair")?.5:id.equals("resist")?.2:1);
        Store store=new Store(ref,K,ref);
        SharedPores test=new SharedPores(List.of(store),List.of(new Path(0,-1,c,id.equals("unequal")?c*.25:c)));
        double[] a={6e-6},b={id.equals("dry")?0:2e-6},v={a[0]+b[0]},r={0},gate={id.equals("sealed")?0:1};
        double start=store.energy(v[0],0),loss=0,x=0,y=0;
        for(int i=0;i<180/dt;i++){
            test.solve(dt,v,r,a,b,gate,false);
            a[0]-=test.first(0);b[0]-=test.second(0);x+=test.first(0);y+=test.second(0);
            v[0]=a[0]+b[0];loss+=test.loss();
        }
        double end=store.energy(v[0],0);
        System.out.println(id+","+dt+","+a[0]+","+b[0]+","+x+","+y+","+store.pressure(v[0],0)+","+end+","+loss+","+(end+loss-start));
    }
}
