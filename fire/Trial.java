package org.gastronomica;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/** Experiment orchestrator, distinct from constitutive and solver code.
 * Each record describes state after t seconds plus the boundary for the next interval. */
public final class Trial {
    static final double PAN=220, H=310;
    static final int TURN=240, REMOVE=480, END=780;
    static final String KEYS="massG,waterG,iceG,midC,faceAC,faceBC,brownA,brownB,denatured,depthMm,latentJ,linkJ,evapG,condG,dripG,lipidG,heatJ,H0J,HJ,vaporJ,dripJ,lipidJ,conversionJ,residualJ,residualG,maillardMg,proteinG,iceShare";
    static final String COLUMNS="t,on,turned,evapGps,contactC,mobile,dripGps,fatG,panC,xCells,zCells,dtMax,lateral,collapse";
    static final String FIELD="temperatureC,moisture,denatured,coagulated,browning,degradation,liquidFatShare,activity,centerFraction,endFraction,mobilePerMass,proteinPerDry,iceShare,gel,crust,decomposition,depthMm,massG,waterG,iceG";
    final int nx,nz;
    final FreezingPanel panel;
    final double dt,collapse;
    final boolean lateral;
    final ByteBuffer data;
    final double[] baseIce=new double[2];
    double lastEvap,lastDrip;

    Trial(int x,int z,double dt,double cold,boolean lateral,double collapse) {
        nx=x;nz=z;this.dt=dt;this.lateral=lateral;this.collapse=collapse;
        if(x%2!=0)throw new IllegalArgumentException("Even grid needed for equal halves");
        var ingredients=Ingredients.builtIn();
        var load=new Mixture().add(ingredients.get("beef"),.2962064/x,4)
                .add(ingredients.get("glucose"),.0005936/x,4);
        var ref=PorousFood.uniform(load,Geometry.slab(.028,.010/x,z),Transport.defaults(),
                MoistureMaterial.muscle()).deform(Deformation.pinned(collapse));
        var init=new double[x][z];
        for(int i=0;i<x;i++)Arrays.fill(init[i],i<x/2?4:cold);
        panel=new FreezingPanel(ref,.130,init,new FreezeCurve(-1.7,.4));
        data=ByteBuffer.allocate(20*4*nx*nz).order(ByteOrder.LITTLE_ENDIAN);
    }
    private static String key(String prefix){
        return String.join(",",Arrays.stream(KEYS.split(",")).map(k->prefix+k).toList());
    }
    void record(Path dest,String name,boolean save) throws IOException {
        var pan=Boundary.contact(PAN,H);
        var air=Boundary.air(25,10,.9,.008,1200);
        var rest=Boundary.air(22,8,.9,.006,1200);
        try(var out=Files.newBufferedWriter(dest.resolve(name+".csv"));
            var fields=save?new BufferedOutputStream(Files.newOutputStream(dest.resolve(name+".f32"))):OutputStream.nullOutputStream()){
            out.write(COLUMNS+","+key("L_")+","+key("R_")+"\n");
            for(int t=0;t<=END;t++){
                boolean on=t<REMOVE,turned=t>=TURN;
                read(t,on,turned,out,fields,save);
                if(t<END)panel.advance(1,dt,on?pan:rest,on?air:rest,turned,true,PanPool.DEFAULT_DRAIN_RATE,lateral);
            }
        }
    }
    private void read(int t, boolean on, boolean turned, BufferedWriter out, OutputStream fields,boolean save) throws IOException{
        double[][] halves=new double[2][KEYS.split(",").length];
        double melted=0,contact=0,mobile=0,evap=0,drip=0;
        data.clear();
        for(int j=0;j<nx;j++){
            PorousFood p=panel.columns[j];
            var a=p.totals;
            int h=j<nx/2?0:1;
            double[] v=halves[h];
            double weight=2.0/nx;
            double mass=0,energy=0;
            var g=p.grid;
            double mid=g.lengthM()/2;
            for(int i=0;i<nz;i++){
                Batch b=p.cells[i];
                double m=b.massKg(), w=b.kg(WATER), liquid=b.liquidWaterKg(), f=b.liquidFatKg(), temp=b.temperatureC;
                double brown=-expm1(-(250*b.kg(MAILLARD)+35*b.kg(CARAMEL))/m);
                if(!(m>0&&w>=0&&w<=m&&b.iceKg>=0&&b.iceKg<=w&&temp>=-40&&temp<=280))throw new ArithmeticException("State");
                mass+=m; energy+=b.enthalpy(); melted+=f*1000;
                v[0]+=m*1000;v[1]+=w*1000;v[2]+=b.iceKg*1000;
                if(i>0 && g.centerM(i-1)<mid && mid<=g.centerM(i)){
                    double u=(mid-g.centerM(i-1))/(g.centerM(i)-g.centerM(i-1));
                    v[3]+=weight*(p.cells[i-1].temperatureC*(1-u)+u*temp);
                }
                if(i==0||i==nz-1){
                    v[i==0?4:5]+=weight*temp;
                    v[i==0?6:7]+=weight*brown;
                }
                v[8]+=b.kg(PROTEIN)*b.denatured;
                v[25]+=b.kg(MAILLARD)*1e6;
                v[26]+=b.kg(PROTEIN)*1000;
                if(save||i==(turned?nz-1:0)){
                    var sorb=new MoistureLaw(p.materials.get(i));
                    sorb.prepare(b,g.volumeM3(i),p.peaks[i],p.transport);
                    sorb.evaluate(liquid,max(temp,0));
                    double mov=(liquid-sorb.associated)/m;
                    if(i==(turned?nz-1:0)){contact+=temp/nx;mobile+=mov/nx;}
                    if(save) {
                        double gel=MaterialState.thermalGel(b);
                        double crust=gel*(1-w/m)*(1-sorb.activity);
                        for(double d:new double[]{temp,w/m,b.denatured,b.coagulated,brown,b.degradation,
                            f/max(b.kg(FAT),1e-15),sorb.activity,g.centerM(i)/g.lengthM(),g.faceM(i+1)/g.lengthM(),
                            mov,b.kg(PROTEIN)/(m-w),b.iceKg/max(1e-15,w),gel,crust,p.decomposition[i],
                            g.lengthM()*1000,m*1000,w*1000,b.iceKg*1000})data.putFloat((float)d);
                    }
                }
            }
            var bal=a.balance(mass,energy);
            if(!(abs(bal.residualKg())<1e-10 && abs(bal.residualJ())<1e-4 && a.gasKg==0))throw new ArithmeticException("Balance at "+t+": "+bal);
            v[9]+=weight*g.lengthM()*1000;
            v[11]+=a.link; v[12]+=a.evaporated*1000; v[13]+=a.condensed*1000;
            v[14]+=a.drip*1000;v[15]+=a.lipid*1000;v[16]+=a.lowHeat+a.highHeat;
            v[17]+=a.initialJ;v[18]+=energy;v[19]+=a.vaporJ;v[20]+=a.dripJ;v[21]+=a.lipidJ;
            v[22]+=a.conversion;v[23]+=bal.residualJ();v[24]+=bal.residualKg()*1000;
            evap+=a.evaporated*1000;drip+=a.drip*1000;
        }
        if(save)fields.write(data.array());
        var row=new StringBuilder();
        row.append(t).append(on?",1":",0").append(turned?",1":",0");
        for(double value:new double[]{evap-lastEvap,contact,mobile,drip-lastDrip,melted,PAN})
            row.append(',').append(value);
        lastEvap=evap;lastDrip=drip;
        row.append(',').append(nx).append(',').append(nz).append(',').append(dt)
            .append(lateral?",1":",0").append(',').append(collapse);
        for(int i=0;i<2;i++){
            double[] v=halves[i];
            if(t==0)baseIce[i]=v[2];
            v[8]*=1000/v[26];
            v[10]=(baseIce[i]-v[2])*FreezeCurve.L/1000;
            v[27]=v[2]/v[1];
            for(double value:v)row.append(',').append(value);
        }
        out.write(row.append('\n').toString());
    }
    public static void main(String[] args) throws Exception{
        Path dest=Files.createDirectories(Path.of(args[0]));
        Files.writeString(dest.resolve("fields.txt"),FIELD+"\n");
        for(int i=1;i<args.length;i++){
            String[] c=args[i].split(":");
            System.out.println("Start "+args[i]);
            var trial=new Trial(Integer.parseInt(c[1]),Integer.parseInt(c[2]),Double.parseDouble(c[3]),
                    Double.parseDouble(c[4]),c[5].equals("1"),Double.parseDouble(c[6]));
            trial.record(dest,c[0],c[7].equals("1"));
            System.out.println("Finished "+c[0]);
        }
    }
}
