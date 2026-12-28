import java.nio.file.*;
import java.io.*;
import org.gastronomica.DrainageGrid;
import org.gastronomica.research.Joint;
import static org.gastronomica.research.Joint.*;

public final class JointStudy {
    static final String HEAD="id,t_s,plate_C,center_C,mean_C,solid_g,trapped_g,mobile_g,water_g,fixed_g,oil_g,drip_g,cup_oil_J,cup_water_J,specimen_J,external_J,dissipated_J,residual_J,residual_oil_kg,residual_water_kg,residual_gravity_J";
    static BufferedWriter file(Path out,String name,String header)throws IOException{
        var writer=Files.newBufferedWriter(out.resolve(name+".csv"),StandardOpenOption.CREATE_NEW);
        writer.write(header+"\n");
        return writer;
    }
    static void row(Writer out,Object... fields)throws IOException{
        for(int j=0;j<fields.length;j++){
            if(j!=0)out.write(',');
            out.write(fields[j].toString());
        }
        out.write('\n');
    }
    static void summary(Writer w,String name,DrainageGrid.Account a)throws IOException{
        if(!(Math.abs(a.energyResidualJ())<1e-5 && Math.abs(a.oilResidualKg())<1e-11 &&
           Math.abs(a.waterResidualKg())<1e-11 && Math.abs(a.mechanicalResidualJ())<1e-10))
            throw new AssertionError(a);
        row(w,name,a.timeS(),a.plateC(),a.centerC(),a.meanC(),1000*a.solidKg(),1000*a.trappedKg(),
            1000*a.mobileKg(),1000*a.waterKg(),1000*a.fixedKg(),1000*a.oilOutKg(),1000*a.waterOutKg(),
            a.oilJ(),a.waterJ(),a.specimenJ(),a.externalJ(),a.dissipatedJ(),a.energyResidualJ(),
            a.oilResidualKg(),a.waterResidualKg(),a.mechanicalResidualJ());
    }
    static void study(Path out,boolean full)throws IOException{
        try(var history=file(out,"histories",HEAD);
            var panels=full?file(out,"fields","id,t_s,x,y,z,region,T_C,solid_g,trapped_g,mobile_g,oil_g,water_g,drip_g,oil_J,drip_J"):null;
            var input=file(out,"cases","id,layout,pitch_m,plate_J_K,access_per_s,delay_s,bleed_per_s,initial_air_C,end_C,K_m2,mu_Pa_s,base_W_m2K,latent_J_kg,cup_W_kgK,k_scale")){
            for(String id:CASES){
                var p=plan(id);
                row(input,id,p.layout(),p.pitch(),p.plateCapacity(),p.access(),p.waitS(),p.bleed(),p.earlyAir(),
                    p.endMelt(),p.permeability(),p.viscosity(),p.contact(),p.latent(),p.cup(),p.kScale());
                var fixture=p.build(1,2);
                var s=fixture.begin();
                var grid=fixture.grid();
                for(int t=0;t<=END;t+=60){
                    if(t!=0)s.advance(p.drive(t-60),30);
                    if(full || t==END)summary(history,id,s.account());
                    if(full && t%600==0)for(int i=0;i<grid.size();i++){
                        var c=s.cell(i);
                        var d=c.delivered();
                        row(panels,id,t,i%grid.nx(),i/grid.nx()%grid.ny(),i/(grid.nx()*grid.ny()),d.origin(),
                            c.temperatureC(),1000*c.solidKg(),1000*c.trappedKg(),1000*c.mobileKg(),
                            1000*d.oilKg(),1000*c.waterKg(),1000*d.waterKg(),d.oilJ(),d.waterJ());
                    }
                }
                System.out.println(id+" "+s.account().centerC()+" C "+s.account().oilOutKg()*1000+" g");
            }
        }
    }
    public static void main(String[] args)throws Exception{
        if(args.length>2 || (args.length==2 && !args[1].equals("--final")))throw new IllegalArgumentException("OUT [--final]");
        study(Path.of(args[0]),args.length==1);
    }
}
