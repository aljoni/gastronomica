package org.gastronomica.studio;
import java.util.Locale;
import java.util.Map;
import static java.lang.Math.*;
import org.gastronomica.*;
import static org.gastronomica.Component.*;

/** Prescribed SI sweeps at the exact endpoints from the Metal acceptance run. */
public final class FlowStudy {
    static final double[][] path={
        {-82.96650474981455,9.954999279865875,82.77322037853855,-5.916721609766745},
        {69.73007374214254,-30.070648681322606,-74.76702891752322,12.277571907127744},
        {-61.76119765102352,27.197210612349707,60.98276103776194,-19.104904630608377}};
    static final Ingredient WET=new Ingredient("wet_control",
        Map.of(WATER,.826,FAT,.137,PROTEIN,.016,LACTOSE,.017,MINERALS,.004),
        0,0,.004,6.7,.02,3e-6,940,0,30,.2,75);
    static void record(String id,FlowLayer p,String phase){
        var r=p.read();var b=p.budget();var a=p.account();if(abs(a.massErrorKg())>=1e-9||abs(a.energyErrorJ())>=1e-4)throw new AssertionError();
        double high=0,vol=0,x=0,z=0,var=0,peak=0,lost=b.dispersedWaterLossKg()+b.matrixWaterLossKg();
        double offset=r.emulsionKg()/r.kg(),fat=0,water=0,protein=0;
        for(var c:r.cells()){
            high=max(high,c.depth());vol+=c.depth()*r.dx()*r.dx();
            fat+=c.massKg()*c.fat();water+=c.massKg()*c.moisture();protein+=c.massKg()*c.protein();
            double w=c.massKg()*c.emulsion();
            x+=w*c.x();z+=w*c.z();var+=c.massKg()*pow(c.emulsion()-offset,2);
            if(c.massKg()>1e-7)peak=max(peak,c.emulsion());
        }
        if(abs(p.observe().volumeM3()-vol)>1e-14||abs(p.observe().kg(FAT)-fat)>1e-12||
            abs(p.observe().kg(WATER)-water)>1e-12||abs(p.observe().kg(PROTEIN)-protein)>1e-12||
            abs(lost+r.kg()-a.inputKg())>1e-12)throw new AssertionError();
        double norm=r.emulsionKg()>0?1000/r.emulsionKg():0;
        System.out.printf(Locale.ROOT,"%s,%d,%d,%d,%s",id,r.n(),p.law().hz(),r.seconds(),phase);
        for(double v:new double[]{r.meanC(),r.kg()*1e3,water*1e3,fat*1e3,protein*1e3,r.setting(),vol*1e6,
            high*1e3,r.contactM2()*1e4,r.emulsionKg()*1e3,x*norm,z*norm,sqrt(var/r.kg()),peak,
            b.matrixWaterLossKg()*1e3,b.dispersedWaterLossKg()*1e3,b.toMatrixJ(),b.boundaryJ(),b.vaporJ(),
            b.travelKgM(),r.touched(),b.steps(),a.massErrorKg(),a.energyErrorJ()})System.out.print(","+Double.toString(v));
        System.out.println();
    }
    static void trial(int n,int hz,String id){
        var law=new FlowLayer.Law(n,hz,id.equals("viscous")?6:2,id.equals("neutral")?1:2,
            id.equals("decoupled")?0:300,300,id.equals("dryAirOff")?0:2e-8,.74);
        FlowLayer p=FlowLayer.spread(new Mixture().add(Ingredients.builtIn().get("egg"),.1,20).save(),law);
        boolean rotated=id.equals("rotated");
        for(int i=0;i<=130;i++){
            if(i==0||i==50||i==51||i==52||i==72||i==73||i==100||i==130)record(id,p,"arrival");
            if(i==130)break;
            if(i==(id.equals("Early")?0:51)&&!id.equals("Control")){
                var material=id.equals("waterRich")?WET:Pour.DOUBLE;
                double temp=id.equals("warm")?60:6, mass=.020;
                if(id.equals("equalCapacity")){
                    material=WET;mass*=Pour.DOUBLE.specificHeatJPerKgK()/WET.specificHeatJPerKgK();
                }
                if(id.equals("preheated"))temp=p.read().meanC();
                var feed=new Mixture().add(material,mass,temp).save();
                double a=rotated?PI/4:0;
                p=p.withEmulsion(feed,-.028*cos(a),-.028*sin(a),.043);record(id,p,"added");
            }
            int k=i==50?0:i==51?1:i==72?2:-1;
            PanSheet.Stroke stroke=null;
            if(k>=0&&!id.equals("still")){
                var d=path[k];
                double a=rotated?PI/4:0,c=cos(a)*.001,s=sin(a)*.001;
                stroke=new PanSheet.Stroke(c*d[0]-s*d[1],s*d[0]+c*d[1],c*d[2]-s*d[3],s*d[2]+c*d[3]);
            }
            p=p.evolved(i<100?145:20,1,stroke);
        }
    }
    public static void main(String[] args){
        System.out.println("trial,n,hz,seconds,phase,mean_C,mass_g,water_g,fat_g,protein_g,matrix_set,ml,max_mm,contact_cm2,secondary_g,cx_mm,cz_mm,sd_fraction,max_fraction,matrix_loss_g,secondary_loss_g,to_matrix_J,net_input_J,vapor_J,travel_kg_m,swept_cells,steps,error_kg,error_J");
        for(int n:new int[]{21,33,49})for(String id:new String[]{"Control","Early","During","still","rotated"})
            trial(n,25,id);
        for(int hz:new int[]{10,50,100})trial(33,hz,"During");
        for(String id:new String[]{"neutral","decoupled","waterRich","equalCapacity","warm","preheated","viscous","dryAirOff"})trial(33,25,id);
    }
}
