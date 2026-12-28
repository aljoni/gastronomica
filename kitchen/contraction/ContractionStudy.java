import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.gastronomica.*;
import static java.lang.StrictMath.*;

/** One-way mechanical release probes on conserved drying profiles. */
public final class ContractionStudy implements AutoCloseable {
    private static final double GRAVITY=9.80665;
    private static final Boundary AIR=Boundary.air(25,10,.9,.008,1200);
    private static final String HEADER="case,region,pan_C,s,mass_g,water_g,water_loss,mean_C,volume_ml,condensed_ml,pore_ml,"
        +"deficit_ml,area_cm2,depth_mm,length_mm,stretch,modulus_Pa,axial_Nm,moment_N,bending_Nm,natural_inv_m,"
        +"edge_mm,center_mm,peak_mm,contact_fraction,flat_cm2,load_Pa,max_slope,edge_G_Jm2,regime,outside,"
        +"cells,dt_s,net_export_g,heat_J,vapor_J,conversion_J,stored_J,error_J,error_kg,flat_Jm2,free_Jm2,"
        +"max_mismatch,root_Nm,tip_Nm,distributed_Nm,h_over_L,span0_mm,low_water,high_water,coagulation,"
        +"steam_g,internal_liquid_g,internal_vapor_g";
    private final List<PrintWriter> files=new ArrayList<>();
    private final PrintWriter trace,summary,adhesion,profiles,bench;
    private final Path dir;
    private PrintWriter file(String name,String header)throws IOException{
        var f=new PrintWriter(dir.resolve(name+".csv").toFile(),StandardCharsets.UTF_8);
        files.add(f);f.print(header+"\n");return f;
    }
    private ContractionStudy(Path dest)throws IOException{
        dir=dest;
        trace=file("trace",HEADER);
        summary=file("summary",HEADER);
        adhesion=file("adhesion","case,s,cost_Jm2,drive_Jm2,arm_mm,edge_mm,flat_fraction,net_drop_Jm,front_G_Jm2,regime,outside");
        profiles=file("profiles","case,s,half_step,x_mm,lift_mm");
        bench=file("bench","regime,k_per_m,p_Pa,D_Nm,length_m,N,theory_contact,beam_contact,peak_mm,node_error_mm,reaction_error_N,limited");
    }
    private static void row(PrintWriter f,Object... fields) {DryingStudy.row(f,fields);}
    @Override public void close()throws IOException{
        for(var w:files){w.close();if(w.checkError())throw new IOException("Write failure");}
    }

    // Match the existing discrete beam against continuum contact branches at small slopes.
    void benchmarks(){
        double l=.1, w=.005, d=.01, q=10;
        for(double k:new double[]{0,.32,2,-.25,-.8,-1.1,-2}){
            var theory=ReleaseStrip.release(l,k,d,q,0);
            var section=new StripMechanics.Section(0,k,d*w,.002,l*w,q*l*w/GRAVITY);
            for(int n:new int[]{8,16,32,64,128,256}){
                var discrete=StripMechanics.solve(l,List.of(section),false,GRAVITY,n,0);
                var station=discrete.stations().getFirst();
                double worst=0;
                for(int i=0;i<=n;i++){
                    double x=l*((double)i/n-.5);
                    worst=max(worst,abs(theory.liftM(x)-discrete.points().get(i).liftM()));
                }
                row(bench,theory.form(),k,q,d,l,n,theory.flatFraction(),station.contact(),1000*theory.peakM(),
                        1000*worst,station.reactionN()-q*l*w,discrete.limited()?1:0);
            }
        }
    }

    // Remove the drying factor in axial stiffness and recompute isotropic axial equilibrium.
    // The parent volume, inventory and exposure remain fixed.
    static DryingSlab.Shape uniform(Geometry original,DryingSlab.Shape a){
        double e=0;
        for(int i=0;i<original.cells();i++)
            e+=a.layers().get(i).preferredLogStretch()*original.volumeM3(i)/original.volumeM3();
        var layers=new ArrayList<DryingSlab.Layer>();
        var faces=new ArrayList<Double>();
        faces.add(0.);
        double area=original.scale()*exp(2*e);
        for(int i=0;i<original.cells();i++){
            var p=a.layers().get(i);
            layers.add(new DryingSlab.Layer(p.deficit(),p.ratio(),1,p.preferredLogStretch(),e-p.preferredLogStretch()));
            faces.add(faces.getLast()+original.volumeM3(i)*p.ratio()/area);
        }
        return new DryingSlab.Shape(new Geometry(Geometry.Kind.SLAB,faces.getLast(),area,original.cells(),faces),e,layers);
    }

    void snapshot(String region,String name,int pan,int n,double dt,String suffix,Geometry original,DryingSlab slab,
                  boolean end) {
        String id=region+"_"+pan+"_"+name+suffix;
        var f=slab.observe();
        var a=slab.shape();
        if(name.equals("uniform"))a=uniform(original,a);
        var g=a.geometry();
        double e=switch(name){case "weak"->2000;case "stiff"->200000;default->20000;};
        double length0=switch(name){case "short"->.05;case "long"->.15;default->.1;};
        double stretch=exp(a.logStretch()), length=length0*stretch, area=g.scale();
        double q=f.massKg()*GRAVITY/area;
        var b=ReleaseStrip.section(a,e,true);
        boolean pinned=name.equals("pinned");
        var p=pinned?ReleaseStrip.held(length):ReleaseStrip.release(length,b.freePerM(),b.bendingNm(),q,0);
        double condensed=0,pore=0,deficit=0,protein=0,set=0;
        for(var c:f.cells()){
            double v=DryingSlab.condensedM3(c.food());
            condensed+=v;
            pore+=max(0,c.volumeM3()-v);
            deficit+=max(0,v-c.volumeM3());
            protein+=c.food().kg(Component.PROTEIN);
            set+=c.food().kg(Component.PROTEIN)*c.food().texture().coagulated();
        }
        var account=f.balance();
        double loss=account.evaporatedKg()-account.condensedKg();
        if(account.dripKg()!=0||account.lipidKg()!=0||account.ventedCo2Kg()!=0)throw new AssertionError("Outlet");
        double aspect=g.lengthM()/length;
        boolean outside=aspect>.1 || p.maxSlope()>.2 || b.maxMismatch()>.1;
        boolean upward=!pinned&&b.freePerM()>0;
        Object[] values={id,region,pan,f.seconds(),f.massKg()*1e3,f.waterKg()*1e3,loss/(f.waterKg()+loss),f.meanC(),
            g.volumeM3()*1e6,condensed*1e6,pore*1e6,deficit*1e6,area*1e4,g.lengthM()*1e3,length*1e3,stretch,e,
            b.axialNm(),b.momentN(),b.bendingNm(),b.freePerM(),1e3*p.liftM(length/2),1e3*p.liftM(0),
            1e3*p.peakM(),p.flatFraction(),p.flatFraction()*area*1e4,q,p.maxSlope(),
            upward?ReleaseStrip.edgeDriveJm2(b.freePerM(),b.bendingNm()):"",p.form(),outside?1:0,
            n,dt,loss*1e3,account.lowHeatJ()+account.highHeatJ(),account.vaporJ(),account.conversionJ(),
            account.storedJ(),account.residualJ(),account.residualKg(),b.flatJm2(),b.relaxedJm2(),b.maxMismatch(),
            p.rootReactionNm(),p.tipReactionNm(),q*length*p.flatFraction()/2,aspect,length0*1e3,
            f.cells().getFirst().food().moisture(),f.cells().getLast().food().moisture(),set/protein,
            account.steamKg()*1e3,account.internalLiquidKg()*1e3,account.internalVaporKg()*1e3};
        row(trace,values);
        if(end)row(summary,values);
        if(name.equals("free")&&suffix.isEmpty()){
            for(int j=0;j<=32;j++)row(profiles,id,f.seconds(),j,length*1e3*j/64,1e3*p.liftM(length*(j/64.)));
            if(upward){
                double d=b.bendingNm(),k=b.freePerM(),drive=ReleaseStrip.edgeDriveJm2(k,d);
                for(double cost:new double[]{0,.0001,.001,.01,.1,1}){
                    var trial=ReleaseStrip.release(length,k,d,q,cost);
                    double u=trial.armM(),v=q*u*u/d;
                    double drop=u*(d/2*(k*k-k*v/3+v*v/20)-cost);
                    row(adhesion,id,f.seconds(),cost,drive,u*1e3,trial.liftM(length/2)*1e3,trial.flatFraction(),
                            drop,d*.5*(k-v/2)*(k-v/2),trial.form(),outside?1:0);
                }
            }
        }
    }

    void run(String zone,String law,int pan,int n,double dt,String suffix){
        int stop=pan==53?10800:600, period=pan==53?120:10;
        var input=DryingStudy.start(zone,n);
        var initial=input.geometry();
        var slab=new DryingSlab(input,DryingStudy.law(law));
        var contact=Boundary.contact(pan,250);
        for(int s=0;s<=stop;s+=period){
            if(s>0){
                if(dt==1)slab.advance(period,contact,AIR);
                else for(int j=0;j<period/dt;j++)slab.advance(dt,contact,AIR);
            }
            snapshot(zone,law,pan,n,dt,suffix,initial,slab,s==stop);
            if(law.equals("free")&&suffix.isEmpty())
                for(var probe:List.of("weak","stiff","short","long","uniform"))
                    snapshot(zone,probe,pan,n,dt,suffix,initial,slab,s==stop);
        }
    }
    public static void main(String[] args)throws IOException{
        try(var t=new ContractionStudy(Path.of(args[0]))){
            t.benchmarks();
            for(int pan:new int[]{53,184}){
                for(String zone:DryingStudy.ZONES)for(var law:List.of("free","pinned","soft","resistant"))
                    t.run(zone,law,pan,40,1,"");
                for(String zone:List.of("thin","thick","dome"))for(int n:new int[]{20,40,80})
                    for(double dt:new double[]{1,.5})if(n!=40||dt!=1)
                        t.run(zone,"free",pan,n,dt,"_"+n+"_"+(int)(1/dt));
            }
        }
    }
}
