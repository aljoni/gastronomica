import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import org.gastronomica.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.ThermalJoint.*;

/** A boundary-condition screen at independent instants of the inherited strip experiment. */
public final class ContactStudy implements AutoCloseable {
    private static final Boundary AIR=Boundary.air(25,10,.9,.008,1200);
    private static final int N=512;
    private static final double G=9.80665;
    // The first four closures are exported throughout. Remaining probes isolate individual assumptions.
    record Probe(String name, double contact, double wet, Law law) {}
    static Probe make(String name,double contact,double wet,double solidH,double seriesH,double um,double jumpUm){
        return new Probe(name,contact,wet,new Law(solidH,seriesH,um*1e-6,jumpUm*1e-6,.026,.6));
    }
    private static final List<Probe> LAWS=List.of(
        make("air",1,0,250,250,0,0),
        make("rough",.1,0,250,250,20,0),
        make("wet",.1,1,250,250,20,0),
        make("direct",.1,0,1000,250,20,0),
        make("less",.1,0,250,250,2,0),
        make("more",.1,0,250,250,100,0),
        make("jump",.1,0,250,250,20,.2),
        make("half",.1,.5,250,250,20,0),
        make("spots",.5,0,250,250,20,0),
        make("series",.1,0,250,500,20,0),
        make("equal",1,0,250,500,52,0),
        make("waterA",1,1,250,250,0,0),
        make("waterB",1,1,250,500,52,0));
    private static final String FIELDS="case,pan_C,s,mass_g,water_g,mean_C,water_loss,area_cm2,depth_mm,length_mm,"
            +"low_water,high_water,low_C,stiffness_Pa,max_mismatch,max_slope,h_over_L,outside,regime,"
            +"natural_inv_m,bending_Nm,load_Pa,flat,peak_um,mean_um,above2,above50,"
            +"binary_H,average_gap_H,air_H,rough_H,wet_H,direct_H,air_WK,binary_WK,air_R,rough_R,wet_R,"
            +"wet_required_uL,source_error_J,source_error_kg";
    private final List<PrintWriter> files=new ArrayList<>();
    private final PrintWriter trace,summary,paths,profile,grid,pulses,wedge;
    private final Path out;
    private PrintWriter open(String name,String header)throws IOException{
        var w=new PrintWriter(out.resolve(name+".csv").toFile(),StandardCharsets.UTF_8);
        files.add(w);w.print(header+"\n");return w;
    }
    private ContactStudy(Path dest)throws IOException{
        out=dest;
        trace=open("trace",FIELDS);summary=open("summary",FIELDS);
        paths=open("paths","case,s,law,closed_share,wet_share,solid_H,series_H,clearance_um,jump_um,gas_k,liquid_k,"
            +"s_WK,g_WK,l_WK,gas_uL,liquid_uL,H,R,outside");
        profile=open("profile","case,s,half_index,x_mm,lift_um,air_H,rough_H,wet_H");
        grid=open("grid","case,s,n,mean_um,air_H,rough_H,wet_H,above2,above50");
        pulses=open("pulse","case,s,law,steps,H,base_J,other_J,vapor_J,conversion_J,stored_change_J,loss_g,"
            +"evap_net_g,water_drop_g,low_C,mean_C,area_cm2,error_J,error_kg");
        wedge=open("wedge","n,peak_um,analytic_H,integrated_H,mean_gap_H,halving_ratio");
    }
    @Override public void close()throws IOException{
        for(var w:files){w.close();if(w.checkError())throw new IOException("Write failure");}
    }
    private static void row(PrintWriter w,Object... fields){DryingStudy.row(w,fields);}

    // Exact flat length and uniformly spaced midpoints only on the suspended arm.
    record Quadrature(double flat,double meanM,double above2,double above50,double[] lift) {
        Reading read(Probe p,double area){
            var patches=new ArrayList<Patch>();
            if(flat>0)patches.add(new Patch(flat*area,0,p.contact,p.wet));
            if(flat<1){
                double part=(1-flat)*area/lift.length;
                for(double h:lift) patches.add(new Patch(part,h,0,p.wet));
            }
            return evaluate(p.law,patches);
        }
    }
    private static Quadrature mesh(ReleaseStrip.Profile profile,double length,int n){
        double u=profile.flatFraction(), dy=(1-u)/n;
        double[] y=new double[n];
        double sum=0,above2=0,above50=0;
        if(u<1)for(int i=0;i<n;i++){
            y[i]=profile.liftM((length/2)*(u+dy*(i+.5)));
            if(y[i]>2e-6)above2+=dy;
            if(y[i]>50e-6)above50+=dy;
            sum+=dy*y[i];
        }
        return new Quadrature(u,sum,above2,above50,y);
    }
    private static double local(Probe p,double y,boolean flat){
        double f=flat?p.contact:0;
        return f*p.law.solidWm2K()+(1-f)*((1-p.wet)*p.law.gasH(y)+p.wet*p.law.liquidH(y));
    }
    private void wedge(){
        double peak=.001,k=.026,base=250,exact=k/peak*log1p(base*peak/k);
        double previous=0;
        for(int n=4;n<=1024;n*=2){
            var v=new ArrayList<Patch>();
            for(int i=0;i<n;i++)v.add(new Patch(1./n,peak*(i+.5)/n,0,0));
            var r=evaluate(LAWS.getFirst().law,v);
            double err=abs(exact-r.meanWm2K());
            row(wedge,n,peak*1e6,exact,r.meanWm2K(),LAWS.getFirst().law.gasH(peak/2),n==4?"":previous/err);
            previous=err;
        }
    }
    private static double h(Quadrature q,int index,double area){return q.read(LAWS.get(index),area).meanWm2K();}

    // One-second continuation of a copy. The bulk solver sees a single homogenised boundary.
    // The strip and its H do not evolve inside the probe. The parent never receives this state.
    private void pulse(String id,DryingSlab original,int pan,String name,double h){
        var a=original.observe();var b=a.balance();
        for(int n:new int[]{1,2,4,8}){
            var clone=original.copy();
            for(int j=0;j<n;j++)clone.advance(1./n,Boundary.contact(pan,h),AIR);
            var c=clone.observe();var d=c.balance();
            if(d.dripKg()!=0||d.lipidKg()!=0||d.gasJ()!=0||d.linkJ()!=0||d.edgeJ()!=0)
                throw new AssertionError("Unexpected transfer");
            row(pulses,id,a.seconds(),name,n,h,d.lowHeatJ()-b.lowHeatJ(),d.highHeatJ()-b.highHeatJ(),
                d.vaporJ()-b.vaporJ(),d.conversionJ()-b.conversionJ(),d.storedJ()-b.storedJ(),
                (a.massKg()-c.massKg())*1000,((d.evaporatedKg()-d.condensedKg())-(b.evaporatedKg()-b.condensedKg()))*1000,
                (a.waterKg()-c.waterKg())*1000,c.cells().getFirst().food().temperatureC(),c.meanC(),
                c.geometry().scale()*1e4,d.residualJ()-b.residualJ(),d.residualKg()-b.residualKg());
        }
    }

    private void snapshot(String id,DryingSlab slab,int pan,Geometry initial,String variant,boolean end){
        var a=slab.observe();var shape=slab.shape();
        boolean uniform=variant.equals("uniform");
        if(uniform)shape=ContractionStudy.uniform(initial,shape);
        double e=switch(variant){case "weak"->2000;case "stiff"->200000;default->20000;};
        double length=.1*exp(shape.logStretch()),area=shape.geometry().scale();
        double q=a.massKg()*G/area, depth=shape.geometry().lengthM();
        var b=ReleaseStrip.section(shape,e,true);
        var p=variant.equals("pinned")?ReleaseStrip.held(length):
            ReleaseStrip.release(length,b.freePerM(),b.bendingNm(),q,0);
        int invalid=(depth/length>.1||p.maxSlope()>.2||b.maxMismatch()>.1)?1:0;
        var account=a.balance();
        double loss=account.evaporatedKg()-account.condensedKg();
        var m=mesh(p,length,N);
        double binary=250*p.flatFraction(),avg=LAWS.getFirst().law.gasH(m.meanM);
        var dry=m.read(LAWS.getFirst(),area);
        var wet=m.read(LAWS.get(2),area);
        double rough=h(m,1,area);
        double t=a.seconds();
        Object[] values={id,pan,t,a.massKg()*1000,a.waterKg()*1000,a.meanC(),loss/(loss+a.waterKg()),
            area*1e4,depth*1e3,length*1e3,a.cells().getFirst().food().moisture(),a.cells().getLast().food().moisture(),
            a.cells().getFirst().food().temperatureC(),e,b.maxMismatch(),p.maxSlope(),depth/length,invalid,
            p.form(),b.freePerM(),b.bendingNm(),q,p.flatFraction(),p.peakM()*1e6,m.meanM*1e6,m.above2,m.above50,
            binary,avg,dry.meanWm2K(),rough,wet.meanWm2K(),h(m,3,area),dry.totalWK(),binary*area,
            1/dry.meanWm2K(),1/rough,1/wet.meanWm2K(),wet.liquidM3()*1e9,account.residualJ(),account.residualKg()};
        row(trace,values);
        if(end)row(summary,values);
        if(!id.matches(".*_[0-9]+_[12]")){
            for(int j=0;j<=64;j++){
                double x=length*(j/128.),y=p.liftM(x);
                boolean flat=p.flatFraction()>0 && j/64.<=p.flatFraction();
                row(profile,id,t,j,x*1e3,y*1e6,local(LAWS.getFirst(),y,flat),
                    local(LAWS.get(1),y,flat),local(LAWS.get(2),y,flat));
            }
        }
        if(t==0 || t==(pan==53?120:10) || t==(pan==53?600:120) || end){
            for(int n:new int[]{8,32,128,512,2048}){
                var u=mesh(p,length,n);
                row(grid,id,t,n,u.meanM*1e6,h(u,0,area),h(u,1,area),h(u,2,area),u.above2,u.above50);
            }
            for(Probe s:LAWS){
                var law=s.law;var r=m.read(s,area);
                row(paths,id,t,s.name,s.contact,s.wet,law.solidWm2K(),law.seriesWm2K(),law.clearanceM()*1e6,
                    law.gasJumpM()*1e6,law.gasWmK(),law.liquidWmK(),r.solidWK(),r.gasWK(),r.liquidWK(),
                    r.gasM3()*1e9,r.liquidM3()*1e9,r.meanWm2K(),1/r.meanWm2K(),invalid);
            }
            // Same through-thickness parent mesh and histories for all stiffnesses.
            if(invalid==0 && !uniform && (id.equals("thin_53_"+variant))){
                pulse(id,slab,pan,"parent",250);
                pulse(id,slab,pan,"binary",binary);
                pulse(id,slab,pan,"air",dry.meanWm2K());
                pulse(id,slab,pan,"rough",rough);
                pulse(id,slab,pan,"wet",wet.meanWm2K());
                pulse(id,slab,pan,"direct",h(m,3,area));
            }
        }
    }
    private void run(String region,int pan,String law,int n,int hz){
        int period=pan==53?120:10,stop=pan==53?10800:600;
        boolean nominal=n==40&&hz==1;
        var initial=DryingStudy.start(region,n);
        var slab=new DryingSlab(initial,DryingStudy.law(law));
        var low=Boundary.contact(pan,250);
        for(int s=0;s<=stop;s+=period){
            if(s>0){
                if(hz==1)slab.advance(period,low,AIR);
                else for(int i=0;i<hz*period;i++)slab.advance(1./hz,low,AIR);
            }
            String id=region+"_"+pan+"_";
            snapshot(id+law+(nominal?"":"_"+n+"_"+hz),slab,pan,initial.geometry(),law,s==stop);
            if(nominal && law.equals("free") && pan==53)
                for(String variant:List.of("weak","stiff","uniform"))
                    snapshot(id+variant,slab,pan,initial.geometry(),variant,s==stop);
        }
    }
    public static void main(String[] args)throws IOException{
        try(var study=new ContactStudy(Path.of(args[0]))){
            study.wedge();
            for(int n:new int[]{20,40,80})for(int hz:new int[]{1,2})study.run("thin",53,"free",n,hz);
            study.run("thin",53,"pinned",40,1);
            study.run("thin",184,"free",40,1);
            study.run("dome",184,"free",40,1);
        }
    }
}
