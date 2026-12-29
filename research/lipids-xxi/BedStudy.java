package org.gastronomica;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;
import static java.lang.Math.*;
import static org.gastronomica.ConfinedBed.*;

public final class BedStudy {
    private BedStudy(){}
    static final double LENGTH=.006,AREA=.0004,V=LENGTH*AREA,SCALE=V*900;
    record Case(String id,int n,int hz,Material m,double load,double reduced,boolean open,double hot,
                double cold,int off,int reheat,double speed) {
        Case {
            if(!id.matches("[A-Za-z][A-Za-z0-9]*") || off<0 || reheat<off || reheat>720 || n<=0
                    || hz<=0 || hz>Integer.MAX_VALUE/720)throw new IllegalArgumentException("Plan format");
        }
        static boolean flag(String f){
            if(!f.equals("true")&&!f.equals("false"))throw new IllegalArgumentException("Switch");
            return Boolean.parseBoolean(f);
        }
        static Case parse(String r){
            String[] x=r.split(",");
            if(x.length!=20)throw new IllegalArgumentException("Fields");
            var f=new double[x.length];
            for(int i=3;i<f.length;i++)if(i!=8 && i!=14)f[i]=Double.parseDouble(x[i]);
            return new Case(x[0],Integer.parseInt(x[1]),Integer.parseInt(x[2]),new Material(.35,f[3],f[4],f[5],
                1000,900,2000,75000,22,30,.4,f[6],f[7],flag(x[8]),f[9],f[10],f[11]),f[12],f[13],
                flag(x[14]),f[15],f[16],Integer.parseInt(x[17]),Integer.parseInt(x[18]),f[19]);
        }
        Case grid(String name,int layers,int steps){
            return new Case(name,layers,steps,m,load,reduced,open,hot,cold,off,reheat,speed);
        }
        Drive at(double t){
            boolean cool=t>=off && t<reheat;
            return new Drive(cool?cold:hot,120,cool?reduced:load,open,speed);
        }
        ConfinedBed bed(){return new ConfinedBed(m,n,LENGTH,AREA,15);}
    }
    static final int[] TIMES={0,30,60,120,180,181,210,270,360,450,540,541,600,660,720};
    static class Logs implements AutoCloseable {
        final Path dir;
        final PrintWriter hist,cells,limits,summary,refused;
        Logs(Path dir)throws IOException {
            this.dir=dir;
            refused=file("refused");
            refused.println("case,last_s,rejected_end_s,height_mm,out_g,base_phi,base_strain,last_load_Pa,reason");
            hist=file("history");cells=file("layers");limits=file("checks");summary=file("samples");
            String header="case,n,hz,s,height_mm,load_Pa,mean_C,mean_set,oil_g,a_g,b_g,in_liquid_g,crystal_g,"+
                "out_oil_g,out_a_g,out_b_g,total_out_g,bath_J,work_J,out_J,thermal_J,elastic_J,hydraulic_J,plastic_J,error_J,base_Pa,top_Pa,bath_C";
            hist.println(header);summary.println(header);
            cells.println("case,s,i,T_C,oil_kg,a_kg,b_kg,la_kg,lb_kg,z,H_J,dx_m,e,frame_Pa,p_Pa,face_m3_s,phi,Y_Pa");
            limits.println("case,max_species_kg,max_geom_m3,max_local_m3,max_H_J,max_work_J,first_s,peak_exit_rate_m3_s");
        }
        PrintWriter file(String name)throws IOException{return new PrintWriter(Files.newBufferedWriter(dir.resolve(name+".csv")));}
        public void close(){
            for(var w:List.of(hist,cells,limits,summary,refused)){
                w.close();
                if(w.checkError())throw new IllegalStateException("Export");
            }
        }
    }
    static void run(Logs l,Case plan,boolean regular,boolean reverse)throws IOException{
        ConfinedBed s=plan.bed();
        int n=plan.n;
        double mass=0,volume=0,local=0,heat=0,mechanical=0,first=-1,peak=0;
        for(int j=0;j<=720;j++){
            if(j>0){
                Drive d=plan.at(j-1);
                for(int k=0;k<plan.hz;k++){
                    try {
                        s.step(1./plan.hz,d,reverse);
                    } catch(IllegalArgumentException ex){
                        String reason=ex.getMessage();
                        if(!(plan.id.equals("Continuous") && reason.equals("Outside small-strain study")
                            ||plan.id.equals("SameRateCold") && reason.equals("Piston rating")))throw ex;
                        var t=s.totals();
                        l.refused.println(plan.id+","+t.seconds()+","+(t.seconds()+1./plan.hz)+","+1000*t.heightM()+
                            ","+1000*t.collectedKg()+","+s.layer(0).liquidFraction()+","+s.layer(0).strain()+","+
                            t.loadPa()+","+reason);
                        Files.write(l.dir.resolve(plan.id+".partial.state"),s.checkpoint(),StandardOpenOption.CREATE_NEW);
                        return;
                    }
                    double rate=s.layer(0).faceM3s();
                    if(first<0 && rate>0)first=s.totals().seconds();
                    peak=max(peak,rate);
                }
            }
            var t=s.totals();
            boolean sample=Arrays.binarySearch(TIMES,j)>=0;
            boolean save=sample || regular && j%10==0;
            double temp=0,set=0,oil=0,a=0,b=0,liquid=0,crystal=0;
            for(int i=0;i<n;i++){
                var c=s.layer(i);
                oil+=c.carrierKg();a+=c.aKg();b+=c.bKg();
                liquid+=c.carrierKg()+c.liquidAkg()+c.liquidBkg();
                crystal+=(c.aKg()-c.liquidAkg())+(c.bKg()-c.liquidBkg());
                temp+=c.temperatureC();set+=c.set();
                local=max(local,abs(AREA*c.thicknessM()-(V*.35/n+(c.carrierKg()+c.aKg()+c.bKg())/900)));
                if(save)l.cells.println(plan.id+","+j+","+i+","+c.temperatureC()+","+c.carrierKg()+","+c.aKg()+","+
                    c.bKg()+","+c.liquidAkg()+","+c.liquidBkg()+","+c.set()+","+c.enthalpyJ()+","+c.thicknessM()+","+
                    c.strain()+","+c.framePa()+","+c.pressurePa()+","+c.faceM3s()+","+c.liquidFraction()+","+c.thresholdPa());
            }
            mass=max(mass,max(abs(oil+t.carrierOutKg()-SCALE*plan.m.carrier()),
                max(abs(a+t.aOutKg()-SCALE*plan.m.a()),abs(b+t.bOutKg()-SCALE*plan.m.b()))));
            volume=max(volume,abs((LENGTH-t.heightM())*AREA-t.collectedKg()/900));
            heat=max(heat,abs(t.errorJ()));
            mechanical=max(mechanical,abs(t.workJ()-t.elasticJ()-t.hydraulicJ()-t.plasticJ()));
            if(regular||sample){
                String row=plan.id+","+n+","+plan.hz+","+j+","+1000*t.heightM()+","+t.loadPa()+","+temp/n+","+
                    set/n+","+oil*1000+","+a*1000+","+b*1000+","+liquid*1000+","+crystal*1000+","+
                    1000*t.carrierOutKg()+","+1000*t.aOutKg()+","+1000*t.bOutKg()+","+t.collectedKg()*1000+","+
                    t.bathJ()+","+t.workJ()+","+t.exportedJ()+","+t.thermalJ()+","+t.elasticJ()+","+t.hydraulicJ()+
                    ","+t.plasticJ()+","+t.errorJ()+","+s.layer(0).pressurePa()+","+s.layer(n-1).pressurePa()+","+plan.at(max(0,j-1)).bathC();
                if(regular)l.hist.println(row);
                if(sample)l.summary.println(row);
            }
        }
        l.limits.println(plan.id+","+mass+","+volume+","+local+","+heat+","+mechanical+","+first+","+peak);
        if(regular)Files.write(l.dir.resolve(plan.id+".state"),s.checkpoint(),StandardOpenOption.CREATE_NEW);
    }
    static void slab(Path dir)throws IOException {
        try(var w=new PrintWriter(Files.newBufferedWriter(dir.resolve("slab.csv")))){
            w.println("n,hz,s,mean_U,max_cell_p_Pa,volume_m3");
            for(int n:new int[]{4,8,16,32,64,128}){
                var m=new Material(.35,.65,0,0,1000,900,2000,75000,22,30,.4,50000,2e-12,false,
                    Double.POSITIVE_INFINITY,0,0);
                var s=new ConfinedBed(m,n,LENGTH,AREA,15);
                var d=new Drive(15,0,4000,true,0);
                for(int i=0;i<2048*36;i++)s.step(1./2048,d);
                var t=s.totals();
                w.println(n+",2048,36,"+(1-t.heightM()/LENGTH)/.08+","+s.layer(n-1).pressurePa()+","+t.collectedKg()/900);
            }
            if(w.checkError())throw new IOException("Slab output");
        }
    }
    static void replay(Case plan,Path dir,String action)throws IOException {
        int fork=plan.hz*127+plan.hz/2;
        Path record=dir.resolve("mid.state");
        ConfinedBed s=action.startsWith("resume")?ConfinedBed.restore(Files.readAllBytes(record)):plan.bed();
        var cool=new Drive(12,120,1000,false,0);
        for(long j=s.totals().steps();j<720L*plan.hz;j++){
            if(j==fork && action.equals("parent"))Files.write(record,s.checkpoint(),StandardOpenOption.CREATE_NEW);
            s.step(1./plan.hz,j>=fork && action.endsWith("Fork")?cool:plan.at((double)j/plan.hz));
        }
        Files.write(dir.resolve(action+".state"),s.checkpoint(),StandardOpenOption.CREATE_NEW);
        System.out.println(action+" "+s.totals());
    }
    public static void main(String[] args)throws IOException {
        Path dir=Path.of(args[0]);
        List<String> input=Files.readAllLines(Path.of("Cases.csv"));
        Case ref=Case.parse(input.get(1));
        if(args.length==2){replay(ref,dir,args[1]);return;}
        try(var l=new Logs(dir)){
            for(String line:input.subList(1,input.size())){
                var plan=Case.parse(line);
                System.out.println("Run "+plan.id);
                run(l,plan,true,false);
            }
            run(l,ref.grid("Order",ref.n,ref.hz),true,true);
            run(l,ref.grid("Oracle",6,8),false,false);
            for(int hz:new int[]{2,4,8,16,32,64,128})run(l,ref.grid("time"+hz,8,hz),false,false);
            for(int n:new int[]{4,8,16,32,64,128}){
                System.out.println("Spatial "+n);
                run(l,ref.grid("space"+n,n,512),false,false);
            }
        }
        slab(dir);
    }
}
