import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import org.gastronomica.*;
import org.gastronomica.oil.OilTransfer.*;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/** No ingredient-specific laws. Four matched plate histories, one ratio challenge and paired controls. */
public final class EggStudy {
    private static final String[] ZONES={"thin","thick","dome"};
    private static final double RHO=829.1;
    private static final Boundary AIR=new Experiment.Exposure(184,22,250,true,false).face(true);
    private final PrintWriter history,ledger,fields,local,ends,prior;
    private final Map<Integer,String> fingerprints=new HashMap<>();
    private static void row(PrintWriter out,Object... values) {
        var line=new StringJoiner(",");
        for (var v:values) {
            if (v instanceof Double d && !Double.isFinite(d)) throw new ArithmeticException("Invalid record");
            line.add(v.toString());
        }
        out.print(line+"\n");
    }
    private static PrintWriter table(Path dir,String name,String fields) throws IOException {
        var p=new PrintWriter(Files.newBufferedWriter(dir.resolve(name+".csv"),StandardOpenOption.CREATE_NEW));
        row(p,fields); return p;
    }
    private EggStudy(Path root) throws IOException {
        Files.createDirectory(root);
        history=table(root,"admission","arm,cells,egg_sha256,plate_s,plate_C,target_C,capacity_J_K,power_W,loss_W_K,preheat_J,loss_J,charge_kg,receiver_lipid_kg,receiver_water_kg,liquid_C,bacon_kg,residual_kg,residual_J");
        prior=table(root,"earlier","arm,elapsed_s,bacon_kg,base_input_kg,base_stored_kg,base_export_kg,base_input_J,base_stored_J,base_export_J,base_net_J");
        ledger=table(root,"balance","arm,variant,elapsed_s,phase,kitchen_s,plate_C,liquid_C,wet_or_at_lift,pan_kg,surface_kg,pore_kg,electric_J,room_J,stored_J,initial_J,vapour_J,gas_J,conversion_J,initial_kg,stored_kg,export_kg,residual_J,residual_kg,oil_error_kg");
        fields=table(root,"profiles","arm,elapsed_s,phase,column,cell,origin,centre_m,volume_m3,temp_C,peak_C,mass_kg,water_kg,lipid_kg,coagulable_kg,set,denatured,maillard_kg,porosity");
        local=table(root,"columns","arm,variant,elapsed_s,phase,column,mass_kg,water_kg,net_evap_kg,native_fat_kg,mean_C,bottom_C,top_C,set,denatured,maillard_kg,low_J,high_J,link_J,surface_kg,pore_kg,available_m3,in_kg,expressed_kg");
        ends=table(root,"summary","arm,variant,cells,dt_s,elapsed_s,phase,plate_C,matrix_kg,mean_C,set,denatured,maillard_kg,water_kg,net_evap_kg,pan_kg,surface_kg,pore_kg,oil_attached_kg,max_mass_error_kg,max_energy_error_J,max_oil_error_kg");
    }
    private static OilPan.Model physics(String v) {
        double k=switch(v){case "contact","pinned"->0; case "highK"->1.2e-14;case "slow"->1e-17;default->2e-15;};
        double pits=switch(v){case "contact"->0;case "rough"->240e-6;default->60e-6;};
        double angle=v.equals("nonwet")?105:60;
        return new OilPan.Model(new Oil(RHO,v.equals("viscous")?.02:.0037),
                new Meniscus(10e-6,.0246,angle),new Texture(new Meniscus(50e-6,.0246,60),150e-6,pits),
                k,v.equals("shallow")?.0001:.0005,.0001,250,.17,250,v.equals("pressure")?5000:0,!v.equals("cool"));
    }
    private record Totals(double kg,double c,double j,double prot,double set,double den,double products,double water,double evap) {}
    private Totals capture(String arm,String v,String phase,int t,OilPan system,boolean trace) {
        double mass=0,c=0,j=0,w=0,s=0,d=0,m=0,water=0,evap=0;
        for (int i=0;i<3;i++) {
            var z=system.region(i);
            var p=z.host(); var b=p.balance(); var a=p.cells();
            if (!(p.seconds()==t && z.surfaceKg()>=0 && z.absorbedKg()>=0
                    && abs(z.absorbedKg()-z.grossInKg()+z.expelledKg())<1e-12
                    && z.absorbedKg()<=RHO*z.availableM3()+1e-14 && abs(b.residualJ())<1e-5))
                throw new IllegalStateException("Ownership or elapsed time");
            double den=0,set=0,protein=0,product=0,fat=0;
            for (int k=0;k<a.size();k++) {
                var cell=a.get(k); var f=cell.food();
                double weight=f.traits().coagulableKg(),u=f.texture().coagulated(),r=f.texture().denatured();
                set+=u*weight; den+=r*weight; protein+=weight;
                product+=f.kg(MAILLARD); fat+=f.kg(FAT);
                c+=f.heatCapacityJPerK(); j+=f.temperatureC()*f.heatCapacityJPerK();
                if (v.equals("open") && t%10==0) {
                    String id=i<2?"white":15*(k+1)<=2*a.size()?"support":15*k>=2*a.size()?"yolk":"interface";
                    row(fields,arm,t,phase,ZONES[i],k,id,cell.centerM(),cell.volumeM3(),f.temperatureC(),
                            cell.peakC(),f.massKg(),f.kg(WATER),f.kg(FAT),weight,u,r,f.kg(MAILLARD),cell.porosity());
                }
            }
            double net=b.evaporatedKg()-b.condensedKg();
            if (trace) row(local,arm,v,t,phase,ZONES[i],p.massKg(),p.waterKg(),net,fat,p.meanC(),
                a.getFirst().food().temperatureC(),a.getLast().food().temperatureC(),set/protein,den/protein,
                product,b.lowHeatJ(),b.highHeatJ(),b.linkJ(),z.surfaceKg(),z.absorbedKg(),z.availableM3(),z.grossInKg(),z.expelledKg());
            mass+=p.massKg(); w+=protein; s+=set; d+=den; m+=product; water+=p.waterKg(); evap+=net;
        }
        return new Totals(mass,c,j,w,s,d,m,water,evap);
    }
    private void run(String arm,String v,int n,EggFixture.Station st) throws Exception {
        boolean trace=Set.of("open","contact","pinned").contains(v);
        int hz=v.equals("fine")?16:v.equals("finer")?32:8;
        double dt=1.0/hz;
        var egg=EggFixture.egg(n);
        var hash=MessageDigest.getInstance("SHA-256");
        for (var f:egg) hash.update(f.save());
        String fp=HexFormat.of().formatHex(hash.digest());
        if (!fp.equals(fingerprints.computeIfAbsent(n,key->fp))) throw new IllegalStateException("Egg mismatch");
        var source=st.pan();
        var system=new OilPan(source,egg,physics(v),22,AIR,EggFixture.RACK);
        var bacon=st.bacon().stream().map(PorousFood::copy).toList();
        double maxJ=0,maxMass=0,maxOil=0;
        for(int tick=0;tick<=260*hz+1;tick++) {
            int time=tick>200*hz?tick-1:tick;
            boolean lift=tick==200*hz+1;
            if (lift) system.lift();
            else if (time>0) {
                system.advance(dt,tick>200*hz);
                if (v.equals("open")) for (var f:bacon) f.advance(dt,EggFixture.RACK,EggFixture.RACK,true,true);
            }
            var b=system.read();
            maxJ=max(maxJ,abs(b.residualJ())); maxMass=max(maxMass,abs(b.residualKg())); maxOil=max(maxOil,abs(b.lipidResidualKg()));
            if (!(b.panKg()>=0 && b.seconds()==720+time*dt && maxJ<1e-5 && maxOil<1e-12 && maxMass<1e-11))
                throw new IllegalStateException("Balance "+b);
            if (time%hz!=0) continue;
            int t=time/hz;
            String phase=lift?"lift":t<=200?"pan":"rack";
            if (v.equals("open") && !lift) {
                var pp=bacon.stream().map(PorousFood::observe).toList();
                var base=PanBalance.of(source,22,pp);
                double kg=pp.stream().mapToDouble(MoistureProfile::massKg).sum();
                if (!(abs(base.residualJ())<1e-5 && abs(base.residualKg())<1e-11)) throw new IllegalStateException("Prior rack");
                row(prior,arm,t,kg,base.inputKg(),base.storedKg(),base.exportedKg(),base.inputJ(),base.storedJ(),base.exportedJ(),base.netHeatJ());
                if (t==0) row(history,arm,n,fp,b.seconds(),b.plateC(),source.targetC(),source.capacityJPerK(),source.powerW(),
                        source.lossWPerK(),source.suppliedJ(),source.lossJ(),source.medium()==null?0:source.medium().fatKg(),
                        source.lipidKg(),source.waterKg(),b.panKg()==0?"":b.oilC(),kg,base.residualKg(),base.residualJ());
            }
            if (trace) row(ledger,arm,v,t,phase,b.seconds(),b.plateC(),b.panKg()==0?"":b.oilC(),b.wetFraction(),b.panKg(),b.surfaceKg(),b.absorbedKg(),
                    b.electricityJ(),b.roomJ(),b.storageJ(),b.initialJ(),b.vaporJ(),b.gasJ(),b.conversionJ(),b.initialKg(),b.storedKg(),b.outKg(),
                    b.residualJ(),b.residualKg(),b.lipidResidualKg());
            if (!trace && t!=200 && t!=260) continue;
            var x=capture(arm,v,phase,t,system,trace);
            if(t==200 || t==260) row(ends,arm,v,n,dt,t,phase,b.plateC(),x.kg,x.j/x.c,x.set/x.prot,x.den/x.prot,x.products,x.water,x.evap,
                    b.panKg(),b.surfaceKg(),b.absorbedKg(),b.surfaceKg()+b.absorbedKg(),maxMass,maxJ,maxOil);
        }
        ends.flush();
        System.out.println(arm+" "+v+" passed");
    }
    public static void main(String[] args) throws Exception {
        var trial=new EggStudy(Path.of(args[0]));
        try {
            for (String arm:List.of("dry","thin","deep","bacon","ratio")) {
                var st=EggFixture.station(arm,40,.125);
                for(String v:List.of("open","contact","pinned","fine","finer","coarseGrid","fineGrid",
                        "slow","highK","pressure","cool","nonwet","rough","shallow","viscous")) {
                    if (arm.equals("dry") && v.equals("slow")) break;
                    trial.run(arm,v,v.equals("coarseGrid")?20:v.equals("fineGrid")?80:40,st);
                }
            }
        } finally {
            for (var p:List.of(trial.ledger,trial.local,trial.prior,trial.fields,trial.history,trial.ends)) {
                p.close(); if (p.checkError()) throw new IOException("CSV write failed");
            }
        }
    }
}
