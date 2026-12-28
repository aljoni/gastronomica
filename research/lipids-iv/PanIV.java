import static org.gastronomica.ReceivingFilm.*;
import org.gastronomica.ReceivingFilm;
import java.nio.file.*;
import java.io.*;
import java.util.*;

/** One-way oil catch from the reference 3D run plus isolated receiving experiments. */
public final class PanIV {
    private static final double D=.02, CP=2010, RHO=900;
    private static final Liquid OIL=new Liquid(RHO,CP,0,100,.02,.02);
    private static final Plate PAN=new Plate(12000,.06,15,20,80);
    private static final String COLUMNS="kg,film_J,plate_J,potential_J,dissipated_J,net_kg,net_J,load_J,bath_J,exchange_J";
    private static final String TAGS="starter_g,w0s0_g,w0s1_g,w1s0_g,w1s1_g";
    private record In(double kg,double heat){}
    private static BufferedWriter writer(Path dir,String name,String columns)throws IOException{
        var w=Files.newBufferedWriter(dir.resolve(name+".csv"),StandardOpenOption.CREATE_NEW);
        w.write(columns+"\n");
        return w;
    }
    private static In[][] input(Path path)throws IOException{
        var data=new In[181][4];
        var rows=Files.readAllLines(path.resolve("receipts.csv"));
        if(rows.size()!=721 || !rows.getFirst().equals("time_s,well,source,kg,J"))
            throw new IllegalArgumentException("Oil receipts header or length");
        for(String row:rows.subList(1,rows.size())){
            String[] f=row.split(",",-1);
            if(f.length!=5)throw new IllegalArgumentException(row);
            double t=Double.parseDouble(f[0]),m=Double.parseDouble(f[3]),q=Double.parseDouble(f[4]);
            int minute=(int)(t/60),w=Integer.parseInt(f[1]),s=Integer.parseInt(f[2]);
            if(!(minute>=1 && minute<=180 && minute*60==t && w>=0 && w<2 && s>=0 && s<2 &&
                 data[minute][2*w+s]==null && Double.isFinite(m) && Double.isFinite(q) &&
                 ((m==0 && q==0) || (m>0 && q>0 && q<=m*CP*100))))
                throw new IllegalArgumentException("Invalid receipt "+row);
            data[minute][2*w+s]=new In(m,q);
        }
        return data;
    }
    private static String ledger(ReceivingFilm s) {
        var a=s.ledger();
        return a.kg()+","+a.filmJ()+","+a.plateJ()+","+a.potentialJ()+","+a.viscousLossJ()+","+
               a.inputKg()+","+a.inputJ()+","+a.loadingWorkJ()+","+a.bathJ()+","+a.plateToFilmJ();
    }
    private static String tags(ReceivingFilm s,int i){
        return ","+1000*s.sourceKg(i,0)+","+1000*s.sourceKg(i,1)+","+1000*s.sourceKg(i,2)+","+
                1000*s.sourceKg(i,3)+","+1000*s.sourceKg(i,4);
    }
    // Deposit the same physical patch footprint on every grid.
    private static void deliver(ReceivingFilm film,In[] batch,int scale,int pulses){
        for(int a=0;a<4;a++){
            if(batch[a].kg==0)continue;
            int denominator=pulses*4*scale*scale;
            int x0=(a<2?2:8)*scale;
            for(int y=3*scale;y<5*scale;y++)for(int x=x0;x<x0+2*scale;x++)
                film.add(film.index(x,y),1+a,batch[a].kg/denominator,batch[a].heat/denominator);
        }
    }
    private static ReceivingFilm catchOil(Path path,In[][] receipts,Writer totals,String id,
                                         int scale,int pulses,double step,Plate plate)throws IOException{
        int nx=12*scale,ny=8*scale;
        var s=new ReceivingFilm(nx,ny,D/scale,5,OIL,plate,.00015,70,70);
        boolean record=id.equals("main");
        try(var fields=record?writer(path,"film","time_s,x,y,depth_mm,oil_C,plate_C,"+TAGS):null;
            var log=record?writer(path,"film-ledger","time_s,steps,"+COLUMNS):null){
            for(int t=0;t<=180;t++){
                if(t!=0)for(int k=0;k<pulses;k++){
                    s.advance(60./pulses,step);
                    deliver(s,receipts[t],scale,pulses);
                }
                if(record){
                    log.write(t*60+","+s.steps()+","+ledger(s)+"\n");
                    for(int i=0;i<nx*ny;i++)
                        fields.write(t*60+","+(i%nx)+","+(i/nx)+","+1000*s.depthM(i)+","+
                                 s.temperatureC(i)+","+s.plateC(i)+tags(s,i)+"\n");
                }
                if(t%30==0){
                    double cross=0,local=0,peak=0,cold=100,hot=0;
                    for(int i=0;i<nx*ny;i++){
                        int a=i%nx>=nx/2?1:3;
                        cross+=s.sourceKg(i,a)+s.sourceKg(i,a+1);
                        local+=Math.abs(s.sourceKg(i,1)+s.sourceKg(i,2)-s.sourceKg(i,3)-s.sourceKg(i,4));
                        peak=Math.max(peak,s.depthM(i));
                        cold=Math.min(cold,s.plateC(i));hot=Math.max(hot,s.plateC(i));
                    }
                    totals.write(id+","+t*60+","+s.steps()+","+ledger(s)+","+1000*cross+","+
                        1000*local+","+1000*peak+","+cold+","+hot+"\n");
                }
            }
        }
        return s;
    }
    // Independent branch from the terminal catch. Deposit on an already wetted test patch at elevation.
    private static void baste(Path path,ReceivingFilm s)throws IOException{
        var patch=new ReceivingFilm(2,2,D,5,OIL,new Plate(12000,.06,15,0,60),.00015,60,60);
        try(var log=writer(path,"film-baste","stage,bed,work_J,"+COLUMNS+","+TAGS)){
            double work=0;
            for(int stage=0;stage<4;stage++){
                if(stage==1 || stage==2){
                    for(int k=0;k<4;k++)
                        work+=s.moveTo(s.index((stage==1?2:8)+k%2,3+k/2),patch,k,.5,.06);
                }else if(stage==3){
                    s.advance(30,.5);patch.advance(30,.5);
                }
                for(int b=0;b<2;b++){
                    var f=b==0?s:patch;
                    log.write(stage+","+b+","+work+","+ledger(f));
                    for(int a=0;a<5;a++){
                        double total=0;
                        for(int i=0;i<(b==0?96:4);i++)total+=f.sourceKg(i,a);
                        log.write(","+1000*total);
                    }
                    log.write("\n");
                }
            }
        }
    }
    // Linearisation of the no-flux continuum equation and an isolated viscosity-law sensitivity.
    private static void modes(Path path)throws IOException{
        try(var w=writer(path,"film-modes","nx,ny,step_s,steps,ratio")){
            for(int n:new int[]{1,2,4,8})for(double dt:new double[]{.04,.02,.01,.005}){
                int nx=6*n,ny=4*n;
                double dx=.04/n;
                var f=new ReceivingFilm(nx,ny,dx,2,OIL,new Plate(12000,0,0,0,60),.0009999,60,60);
                double[] basis=new double[nx*ny];
                double before=0,after=0;
                for(int i=0;i<nx*ny;i++){
                    double phi=StrictMath.cos(Math.PI*((i%nx)+.5)/nx)*StrictMath.cos(Math.PI*((i/nx)+.5)/ny);
                    double kg=(1+phi)*1e-7*RHO*dx*dx;
                    basis[i]=phi;
                    f.add(i,1,kg,kg*CP*60);
                    before+=phi*(f.depthM(i)-.001);
                }
                f.advance(12,dt);
                for(int i=0;i<nx*ny;i++)after+=basis[i]*(f.depthM(i)-.001);
                w.write(nx+","+ny+","+(12./f.steps())+","+f.steps()+","+after/before+"\n");
            }
        }
        try(var w=writer(path,"film-viscosity","case,"+COLUMNS+",rms_mm,mean_C")){
            for(String id:new String[]{"constant","secant","secant-insulated"}){
                var l=id.equals("constant")?OIL:new Liquid(RHO,CP,54.4,85,.0308,.016223);
                var p=id.endsWith("insulated")?new Plate(12000,.06,0,20,80):new Plate(12000,.06,15,20,80);
                var f=new ReceivingFilm(12,8,D,2,l,p,.0002,60,80);
                for(int x=5;x<=6;x++)for(int y=3;y<=4;y++)
                    f.add(f.index(x,y),1,.00036,.00036*CP*60);
                f.advance(120,.1);
                double moment=0;
                for(int i=0;i<96;i++){
                    double x=(i%12-5.5)*20,y=(i/12-3.5)*20;
                    moment+=f.sourceKg(i,1)*(x*x+y*y);
                }
                w.write(id+","+ledger(f)+","+StrictMath.sqrt(moment/.00144)+","+
                        f.ledger().filmJ()/(CP*f.ledger().kg())+"\n");
            }
        }
    }
    public static void main(String[] args)throws IOException{
        var path=Path.of(args[0]);
        In[][] receipts=input(path);
        modes(path);
        try(var w=writer(path,"film-cases","id,time_s,steps,"+COLUMNS+
                ",opposite_g,distinction_g,peak_mm,min_plate_C,max_plate_C")){
            var s=catchOil(path,receipts,w,"main",1,1,.5,PAN);
            baste(path,s);
            catchOil(path,receipts,w,"fine",2,1,.5,PAN);
            catchOil(path,receipts,w,"short",1,1,.125,PAN);
            catchOil(path,receipts,w,"six-pulses",1,6,.5,PAN);
            catchOil(path,receipts,w,"uncoupled",1,1,.5,new Plate(12000,.06,0,20,80));
            catchOil(path,receipts,w,"local",1,1,.5,new Plate(12000,0,15,20,80));
        }
    }
}
