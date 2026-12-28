import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.gastronomica.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.DryingSlab.Footprint.*;

/** Controlled contact-drying comparisons. Initial loads match the Lab direct egg projection. */
public final class DryingStudy implements AutoCloseable {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Boundary AIR = Boundary.air(25,10,.9,.008,1200);
    private static final int SLOW = 10800, FAST = 600;
    private final List<PrintWriter> files=new ArrayList<>();
    private final Path output;
    private final PrintWriter trace,profiles,summary,limits,conditional,history;
    private static final String HEADER="case,region,law,pan_C,cells,dt_s,s,mass_g,water_g,mean_C,volume_ml,area_cm2,depth_mm,"
            +"density_kg_m3,condensed_ml,pore_ml,deficit_ml,low_C,middle_C,top_C,low_water,mid_water,high_water,"
            +"low_J,mid_J,high_J,evap_g,cond_g,steam_g,internal_liquid_g,internal_vapor_g,heat_J,vapor_J,conversion_J,"
            +"stored_J,error_J,error_kg,base_J,air_J,contact_cm2,low_depth_ratio,mid_depth_ratio,high_depth_ratio,"
            +"low_stiff,mid_stiff,high_stiff,bend_index,restraint,excess_volume_ml,coagulated,water_loss,transport_pore_fraction";

    DryingStudy(Path path) throws IOException {
        output=path;
        trace=file("trace",HEADER);
        history=file("lab","case,s,bytes,sha256,matches");
        summary=file("summary",HEADER);
        profiles=file("profiles","case,s,i,center_mm,width_mm,width_ratio,volume_ratio,mass_g,water_g,wet_fraction,"
                +"temp_C,activity,density_kg_m3,condensed_ml,signed_void_ml,porosity,gel,network_stiffness,"
                +"crust,dry_weight,preferred_log_stretch,mismatch");
        limits=file("limits","case,last_record_s,target_s,error");
        conditional=file("conditional","water_lost_fraction,law,ratio,thickness_ratio,area_ratio,new_void_ratio");
    }

    private PrintWriter file(String name,String header) throws IOException {
        var f=new PrintWriter(output.resolve(name+".csv").toFile(),StandardCharsets.UTF_8);
        files.add(f);
        f.print(header+"\n");
        return f;
    }

    @Override public void close() throws IOException {
        for(var f:files) {
            f.close();
            if(f.checkError()) throw new IOException("Output failed");
        }
    }

    static void row(PrintWriter w,Object... fields){
        for(int i=0;i<fields.length;i++){
            if(i>0) w.print(',');
            w.print(fields[i]);
        }
        w.print('\n');
    }

    static PorousFood start(String region,int n){
        boolean thin=region.equals("thin"), dome=region.equals("dome");
        var grid=Geometry.slab(dome?.015:thin?.002:.005,dome?.0012:thin?.0045:.004,n);
        var white=STOCK.get("egg_white");
        if(!dome){
            var material=region.equals("carrot")?STOCK.get("carrot"):white;
            var mix=new Mixture().add(material,material.densityKgM3()*grid.volumeM3(),12);
            return PorousFood.uniform(mix,grid,Transport.defaults(),MoistureMaterial.defaults());
        }
        var yolk=STOCK.get("yolk");
        var layers=new ArrayList<Mixture>();
        for(int i=0;i<n;i++){
            double f=clamp(2.0*n/15-i,0,1), v=grid.volumeM3(i);
            var m=new Mixture();
            if(f>0)m.add(white,v*f*white.densityKgM3(),12);
            if(f<1)m.add(yolk,v*(1-f)*yolk.densityKgM3(),12);
            layers.add(m);
        }
        return PorousFood.layers(layers,grid,Transport.defaults(),Collections.nCopies(n,MoistureMaterial.defaults()));
    }

    static DryingSlab.Law law(String name){
        return switch(name){
            case "soft" -> new DryingSlab.Law(.01,LAMINATE);
            case "free" -> new DryingSlab.Law(.1,LAMINATE);
            case "similar" -> new DryingSlab.Law(.1,SIMILAR);
            case "pinned" -> new DryingSlab.Law(.1,PINNED);
            case "resistant" -> new DryingSlab.Law(1,LAMINATE);
            default -> throw new IllegalArgumentException("Unknown law");
        };
    }

    static final List<String> ARMS=List.of("fixed","half","ideal","free","similar","pinned","soft","resistant");
    static final List<String> ZONES=List.of("thin","thick","dome","carrot");

    // Homogeneous water-loss control. Water is an independent coordinate, not a time series.
    void limits(){
        var white=STOCK.get("egg_white");
        double x=white.densityKgM3()*start("thin",2).observe().cells().getFirst().food().moisture();
        for(int i=0;i<=20;i++)for(String name:ARMS){
            double lost=i/20., ratio=switch(name){
                case "fixed" -> 1;
                case "half" -> 1-.5*x*lost/1000;
                case "ideal" -> 1-x*lost/1000;
                default -> law(name).ratio(x*lost/997);
            };
            double area=name.equals("pinned")?1:pow(ratio,2./3);
            row(conditional,lost,name,ratio,ratio/area,area,ratio-1+x*lost/997);
        }
    }

    record Trial(String id,String region,String law,int pan,int n,double dt) {}
    void record(Trial t,MoistureProfile f,Geometry initial,DryingSlab.Shape shape,boolean terminal,boolean layers){
        var g=f.geometry();
        var b=f.balance();
        double volume=g.volumeM3(), area=g.scale();
        double condensed=0,pore=0,over=0,restraint=0,bend=0,coag=0,protein=0;
        var cells=f.cells();
        int n=t.n,mid=n/2;
        for(int i=0;i<n;i++){
            var c=cells.get(i);
            double v=DryingSlab.condensedM3(c.food()), diff=c.volumeM3()-v;
            condensed+=v; pore+=max(diff,0); over+=max(-diff,0);
            protein+=c.food().kg(Component.PROTEIN);
            coag+=c.food().kg(Component.PROTEIN)*c.food().texture().coagulated();
            var a=shape==null?null:shape.layers().get(i);
            if(a!=null){
                double force=a.constrainedMinusPreferred()*a.relativeStiffness()*initial.volumeM3(i)/initial.volumeM3();
                restraint+=force;
                bend+=force*(initial.centerM(i)/initial.lengthM()-.5);
            }
            if(layers)row(profiles,t.id,f.seconds(),i,1000*c.centerM(),1000*g.widthM(i),
                    g.widthM(i)/initial.widthM(i),c.volumeM3()/initial.volumeM3(i),c.food().massKg()*1000,
                    c.food().kg(Component.WATER)*1000,c.food().moisture(),c.food().temperatureC(),c.activity(),
                    c.densityKgM3(),v*1e6,diff*1e6,c.porosity(),c.structure().gel(),c.structure().stiffness(),
                    c.structure().crust(),a==null?"":a.relativeStiffness(),a==null?"":a.preferredLogStretch(),
                    a==null?"":a.constrainedMinusPreferred());
        }
        var lo=cells.getFirst();var m=cells.get(mid);var hi=cells.getLast();
        if(b.dripKg()!=0||b.ventedCo2Kg()!=0||b.lipidKg()!=0||b.linkJ()!=0||b.edgeJ()!=0)
            throw new AssertionError("Unexpected outlet");
        Object[] fields={t.id,t.region,t.law,t.pan,n,t.dt,f.seconds(),1000*f.massKg(),1000*f.waterKg(),
                f.meanC(),volume*1e6,area*1e4,g.lengthM()*1000,f.massKg()/volume,condensed*1e6,pore*1e6,
                over*1e6,lo.food().temperatureC(),m.food().temperatureC(),hi.food().temperatureC(),
                lo.food().moisture(),m.food().moisture(),hi.food().moisture(),lo.volumeM3()/initial.volumeM3(0),
                m.volumeM3()/initial.volumeM3(mid),hi.volumeM3()/initial.volumeM3(n-1),
                1000*b.evaporatedKg(),1000*b.condensedKg(),1000*b.steamKg(),1000*b.internalLiquidKg(),
                1000*b.internalVaporKg(),b.lowHeatJ()+b.highHeatJ(),b.vaporJ(),b.conversionJ(),
                b.storedJ(),b.residualJ(),b.residualKg(),b.lowHeatJ(),b.highHeatJ(),area*1e4,
                g.widthM(0)/initial.widthM(0),g.widthM(mid)/initial.widthM(mid),g.widthM(n-1)/initial.widthM(n-1),
                lo.structure().stiffness(),m.structure().stiffness(),hi.structure().stiffness(),
                shape==null?"":bend,shape==null?"":restraint,(volume-initial.volumeM3()
                    +(b.evaporatedKg()-b.condensedKg())/997)*1e6,coag/protein,
                (b.evaporatedKg()-b.condensedKg())/(f.waterKg()+b.evaporatedKg()-b.condensedKg()),pore/volume};
        row(trace,fields);
        if(terminal)row(summary,fields);
    }

    void trial(String region,String name,int pan,int n,double dt,String suffix){
        var t=new Trial(region+"_"+pan+"_"+name+suffix,region,name,pan,n,dt);
        var src=start(region,n);
        if(suffix.equals("_balanced")){
            // Change only the initial thickness for the existing load and area.
            var start=src.observe();
            double condensed=start.cells().stream().mapToDouble(c->DryingSlab.condensedM3(c.food())).sum();
            var grid=Geometry.slab(condensed/src.geometry().scale(),src.geometry().scale(),n);
            var mix=new Mixture().add(STOCK.get("egg_white"),start.massKg(),12);
            src=PorousFood.uniform(mix,grid,Transport.defaults(),MoistureMaterial.defaults());
        }
        var initial=src.geometry();
        DryingSlab advanced=switch(name){
            case "fixed" -> null;
            case "half" -> {src.deform(Deformation.isotropic(.5));yield null;}
            case "ideal" -> {src.deform(Deformation.isotropic(1));yield null;}
            default -> new DryingSlab(src,law(name));
        };
        var hot=Boundary.contact(pan,250);
        int stop=pan==53?SLOW:FAST, every=pan==53?120:10;
        for(int s=0;s<=stop;s+=every){
            if(s>0){
                try{
                    if(dt==1){
                        if(advanced!=null)advanced.advance(every,hot,AIR);
                        else src.advance(every,hot,AIR,true,true);
                    }else for(int j=0;j<every/dt;j++){
                        if(advanced!=null)advanced.advance(dt,hot,AIR);
                        else src.advance(dt,hot,AIR,true,true);
                    }
                }catch(IllegalArgumentException failure){
                    row(limits,t.id,s-every,s,failure.getMessage().replace(',',' '));
                    System.out.println(t.id+" limited at "+s+" s "+failure.getMessage());
                    return;
                }
            }
            boolean layers=suffix.isEmpty()&&(s==0||s==every||s==stop/2||s==stop||s==600);
            if(advanced!=null)record(t,advanced.observe(),initial,advanced.shape(),s==stop,layers);
            else record(t,src.observe(),initial,null,s==stop,layers);
        }
    }
    // Independent Lab command grouping checks for complete egg specimens.
    void controls(int pan, boolean moving) throws Exception {
        var sample=new Experiment.Sample("egg",1845,15,12,40,moving);
        var exposure=new Experiment.Exposure(pan,22,250,true,false);
        var lab=new Experiment(sample,exposure,sample.project(),0,0);
        int stop=pan==53?SLOW:FAST;
        for(int s=0;s<stop;s+=60)lab=lab.step(60);
        var digest=MessageDigest.getInstance("SHA-256");
        for(int i=0;i<3;i++){
            var zone=ZONES.get(i);
            var src=start(zone,40);
            if(moving)src.deform(Deformation.isotropic(.5));
            byte[] a=src.advance(stop,Boundary.contact(pan,250),AIR,true,true).save();
            byte[] b=lab.columns().get(i).save();
            row(history,zone+"_"+pan+(moving?"_half":"_fixed"),stop,b.length,
                    HexFormat.of().formatHex(digest.digest(b)),Arrays.equals(a,b));
            if(!Arrays.equals(a,b))throw new AssertionError("Lab control differs for "+zone);
        }
    }

    public static void main(String[] args)throws Exception{
        try(var study=new DryingStudy(Path.of(args[0]))){
            study.limits();
            for(int pan:new int[]{53,184}){
                study.controls(pan,false);
                study.controls(pan,true);
                for(var region:ZONES)for(var law:ARMS){
                    if(!region.equals("thin")&&(law.equals("soft")||law.equals("resistant")))continue;
                    study.trial(region,law,pan,40,1,"");
                }
                for(var name:List.of("free","half","ideal"))study.trial("thin",name,pan,40,1,"_balanced");
                for(var zone:List.of("thick","dome"))for(int n:new int[]{20,80}){
                    study.trial(zone,"free",pan,n,1,"_"+n+"_1");
                    study.trial(zone,"free",pan,n,.5,"_"+n+"_2");
                }
                for(int n:new int[]{20,40,80})for(double dt:new double[]{1,.5,.25}){
                    if(n==40&&dt==1)continue;
                    study.trial("thin","free",pan,n,dt,"_"+n+"_"+(int)(1/dt));
                }
            }
        }
    }
}
