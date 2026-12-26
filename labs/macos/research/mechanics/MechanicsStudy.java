import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.*;
import static org.gastronomica.Component.*;

/** Controlled 0.3 station trials. Outputs contain SI units except indicated display units. */
public final class MechanicsStudy {
    private static PrintWriter main, local;
    private static double maxKg,maxJ;

    private static void row(PrintWriter writer, Object... values) {
        for (int i=0;i<values.length;i++) {
            if (i>0) writer.print(',');
            if (values[i]!=null) writer.print(values[i]);
        }
        writer.println();
    }
    private static Experiment start(String food,String mode,int n,int cells,double d,double angle,double contrast) {
        var s=new Experiment.Sample(food,19383,d,8,cells,!mode.equals("fixed"));
        var e=new Experiment.Exposure(food.equals("bacon")?170:232,22,food.equals("bacon")?310:410,true,false);
        return StripTrial.MODES.contains(mode) ? StripTrial.start(s,e,mode,n,angle,contrast)
                :new Experiment(s,e,s.project(),0,0);
    }

    private static void inspect(String key,Experiment x,double dt,String event,boolean detail) {
        var e=x.exposure();
        var a=x.strip()==null?null:x.strip().body();
        var pool=a==null?null:a.pool().orElse(null);
        int n=a==null?1:a.size(), lanes=x.columns().size()/n;
        double mass=0,initial=0,water=0,fat=0,area=0,evap=0,drip=0,contact=0,volume=0;
        double m=0,u=0,lipid=0,gross=0,coag=0,gel=0,exposure=0,brown=0;
        double bottom=0,mid=0,top=0,weight=0,thickness=0;
        double central=0;
        for (int j=0;j<n;j++) {
            var st=a==null?null:a.shape().stations().get(j);
            for(int k=0;k<lanes;k++) {
                var col=x.columns().get(j*lanes+k);
                var p=col.profile;
                var b=p.balance();
                var g=p.geometry();
                double lo=p.cells().getFirst().food().temperatureC();
                double hi=p.cells().getLast().food().temperatureC();
                var low=a==null?x.face(false):a.face(j,k,false);
                var high=a==null?x.face(true):a.face(j,k,true);
                double center=ThermalProbe.atM(p,g.lengthM()*.5,low,high);
                double first=e.turned()?hi:lo,last=e.turned()?lo:hi;
                if(k==0) {
                    bottom+=first*g.scale(); top+=last*g.scale(); mid+=center*g.scale();
                    weight+=g.scale();
                    if(j==n/2) central=center;
                }
                area+=g.scale(); volume+=g.volumeM3();
                thickness=Math.max(thickness,g.lengthM());
                contact+=g.scale()*(a==null?1:st.contact());
                mass+=p.massKg(); initial+=b.initialKg(); water+=p.waterKg();
                evap+=b.evaporatedKg(); drip+=b.dripKg(); lipid+=b.lipidKg();
                m+=b.initialKg()+b.condensedKg()-p.massKg()-b.evaporatedKg()-b.dripKg()-b.ventedCo2Kg();
                u+=b.initialJ()+b.lowHeatJ()+b.highHeatJ()+b.conversionJ()-b.vaporJ()-b.dripJ()-b.gasJ()-b.storedJ();
                for(var cell:p.cells()){
                    var f=cell.food();
                    fat+=f.kg(FAT);
                    gross+=f.kg(PROTEIN);
                    coag+=f.kg(PROTEIN)*f.texture().coagulated();
                    gel+=f.kg(PROTEIN)*cell.structure().gel();
                    exposure+=f.kg(PROTEIN)*cell.decomposition();
                    brown+=f.kg(MAILLARD)+f.kg(CARAMEL);
                }
                if(detail && st!=null) {
                    var lastStep=a.transfer(j);
                    row(local,key,x.seconds(),event,j,k,st.xM()*1000,st.lengthM()*1000,st.widthM()*1000,st.thicknessM()*1000,
                        st.gapM()*1000,st.liftM()*1000,st.strain(),st.naturalPerM(),st.curvaturePerM(),st.reactionN(),st.contact(),
                        lastStep.fluxWm2(),lastStep.conductance(),lastStep.wet(),first,center,last,p.massKg()*1000,p.waterKg()*1000,
                        g.scale()*1e6,b.lipidKg()*1000);
                }
            }
        }
        if(pool!=null){
            m+=pool.dripKg()-pool.massKg()-pool.evaporatedKg();
            u+=pool.dripJ()+pool.panJ()+pool.airJ()-pool.toFoodJ()-pool.vaporJ()-pool.enthalpyJ()+pool.plateResidualJ();
            if(Math.abs(pool.lipidKg()-lipid)>1e-11) throw new AssertionError("Lipid mismatch");
        }
        if(x.medium()!=null){m+=x.medium().residualKg();u+=x.medium().residualJ();}
        if(!(Math.abs(m)<1e-9 && Math.abs(u)<1e-4)) throw new AssertionError(key+" residual "+m+" "+u);
        maxKg=Math.max(maxKg,Math.abs(m));maxJ=Math.max(maxJ,Math.abs(u));
        row(main,key,x.seconds(),event,e.turned(),e.onPan(),n,x.sample().cells(),x.sample().thicknessMm(),dt,
            pool==null?e.panC():pool.panC(),mass*1000,100*mass/initial,water*1000,fat*1000,evap*1000,drip*1000,lipid*1000,
            bottom/weight,mid/weight,top/weight,central,thickness*1000,volume*1e6,area*1e6,
            a==null?null:a.shape().lengthM()*1000,a==null?null:a.shape().spanM()*1000,
            a==null?null:a.shape().points().stream().mapToDouble(StripMechanics.Node::liftM).max().orElseThrow()*1000,
            contact/area,a==null?null:a.shape().limited(),pool==null?null:pool.waterKg()*1000,
            pool==null?null:pool.evaporatedKg()*1000,pool==null?null:pool.toFoodJ(),pool==null?null:pool.directJ(),
            pool==null?null:pool.suppliedJ(),x.medium()==null?null:x.medium().toFoodJ(),coag/gross,gel/gross,exposure/gross,brown*1000,m,u);
    }
    private static Experiment advance(Experiment x,int t,double dt) {
        return x.strip()==null ? x.step(t) : x.strip().step(x,t,dt);
    }
    private static void run(String key,String mode,int stations,int cells,double mm,double angle,double contrast,
                            double dt,boolean detail) {
        boolean steak=key.startsWith("steak");
        var x=start(steak?"steak":"bacon",mode,stations,cells,mm,angle,contrast);
        if(key.endsWith("butter")) x=x.addButter(15,4);
        int end=steak?868:480;
        int stride=detail?1:10;
        for(int t=0;;) {
            inspect(key,x,dt,"sample",detail && t%10==0);
            if(t==end) break;
            boolean turn=steak?t==260:(t>0 && t%120==0);
            if(turn || (steak && t==400)){
                var e=x.exposure();
                x=x.change(new Experiment.Exposure(e.panC(),e.ambientC(),e.h(),turn,e.turned()!=turn));
                inspect(key,x,dt,turn?"turn":"rest",detail);
                String frame=LabCheckpoint.save(x,false);
                if(detail && !frame.equals(LabCheckpoint.save(LabCheckpoint.load(frame),false)))
                    throw new AssertionError("Checkpoint "+key);
            }
            int step=Math.min(end-t,stride);
            x=advance(x,step,dt);
            t+=step;
        }
    }
    public static void main(String[] args)throws IOException {
        var folder=Files.createDirectories(Path.of(args[0]));
        try(var f=new PrintWriter(Files.newBufferedWriter(folder.resolve("trials.csv")));
            var l=new PrintWriter(Files.newBufferedWriter(folder.resolve("stations.csv")))) {
            main=f;local=l;
            f.println("trial,s,event,turned,onPan,stations,cells,mm,dt,plateC,massG,yieldPct,waterG,fatG,evapG,dripG,outFatG,bottomC,midC,topC,centreStationC,maxLaneMm,volumeMl,areaMm2,lengthMm,spanMm,liftMm,support,limited,poolWaterG,poolEvapG,poolToFoodJ,directJ,suppliedJ,butterToFoodJ,coag,gel,dose,brownG,residualKg,residualJ");
            l.println("trial,s,event,j,lane,xMm,lengthMm,widthMm,depthMm,gapMm,liftMm,strain,freePerM,bendPerM,reactionN,support,fluxWm2,dryH,wet,bottomC,midC,topC,massG,waterG,areaMm2,lipidG");
            for(String mode:List.of("fixed","moving","oneway","dry","coupled","finite"))
                run(mode,mode,11,40,4,0,.2,1,true);
            for(int n:new int[]{5,21,31}) run("axial"+n,"coupled",n,40,4,0,.2,1,false);
            for(int n:new int[]{16,64,96}) run("depth"+n,"coupled",11,n,4,0,.2,1,false);
            for(double dt:new double[]{.5,.25}) run("dt"+dt,"coupled",11,40,4,0,.2,dt,false);
            for(int mm:new int[]{2,6}) run("mm"+mm,"coupled",11,40,mm,0,.2,1,false);
            run("uniform_width","coupled",11,40,4,0,0,1,false);
            run("transverse","coupled",11,40,4,Math.PI/2,.2,1,false);
            for(String mode:List.of("moving","dry","coupled","finite","coupled-butter","finite-butter"))
                run("steak-"+mode,mode.split("-")[0],11,40,28,0,.2,1,false);
            var s=new Experiment.Sample("egg",1845,15,12,40,true);
            var x=new Experiment(s,new Experiment.Exposure(184,22,250,true,false),s.project(),0,0);
            for(int i=0;i<=9600;i+=30){
                if(i==300)x=x.change(new Experiment.Exposure(260,22,250,true,false));
                if(i==8400)x=x.change(new Experiment.Exposure(260,45,600,true,false));
                inspect("egg",x,1,"sample",false);
                if(i<9600)x=x.step(30);
            }
            if (f.checkError() || l.checkError()) throw new IOException("Write failure");
            System.out.println("Maximum absolute combined residuals "+maxKg+" kg and "+maxJ+" J");
        }
    }
}
