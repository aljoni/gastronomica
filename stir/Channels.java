package org.gastronomica;

import java.nio.file.*;
import java.io.*;
import java.util.*;
import static org.gastronomica.Component.*;

/**
 * With the main trajectory prescribed, delete one or more feedback paths. All
 * secondary beds use positions of the full solution. They do not drive their own
 * kinematics. A thermal counterfactual can be mechanically inconsistent.
 */
public final class Channels {
    enum Arm { FULL, SLIDE, LIFT_ONLY, INVERT_ONLY, NO_SIDE_FILM, NO_LINKS }
    static Study setup(boolean egg) { return new Study(egg,4,7,6,1,.20,1,false); }
    static void apply(Arm what, MovingBed b, MovingBed base) {
        for(int i=0;i<b.n;i++){
            var a=b.p[i];
            var ref=base.p[i];
            a.x=ref.x; a.z=ref.z;
            a.gap=what==Arm.SLIDE||what==Arm.INVERT_ONLY?0:ref.gap;
            a.flipped=what!=Arm.SLIDE && what!=Arm.LIFT_ONLY && ref.flipped;
        }
        b.nearby(); b.interfaces(.1);
        if(what==Arm.NO_SIDE_FILM)for(int i=0;i<b.n;i++){
            var p=b.patches[i];
            b.patches[i]=new PanPool.Patch(p.food(),p.down(),Boundary.air(b.law.room(),10,.9,.008,1200),p.gapM(),p.drainRatePerS());
        }
        if(what==Arm.NO_LINKS)for(double[] row:b.links)Arrays.fill(row,0);
        b.pool=b.pool.movingStep(.1,b.law.room(),b.patches,b.reverse,b.links,b.zero);
        for(var a:b.p)a.refresh();
    }
    static void observe(String label,Arm arm,MovingBed v,int t,BufferedWriter out)throws IOException {
        double m=0,pro=0,mT=0,mT2=0,c=0,d=0,w=0,H=0,dm=0,dh=0;
        for(var a:v.p){
            a.food.validate();
            double h=0;
            for(var cell:a.food.cells){
                double g=cell.massKg(),p=cell.kg(PROTEIN);
                w+=cell.kg(WATER); m+=g; pro+=p; mT+=g*cell.temperatureC;
                mT2+=g*cell.temperatureC*cell.temperatureC;c+=p*cell.coagulated;d+=p*cell.denatured;
                h+=cell.heatCapacity()*cell.temperatureC;
            }
            H+=h;
            var b=a.food.totals.balance(a.mass,h);
            dm+=b.residualKg(); dh+=b.residualJ();
        }
        if(Math.abs(dm)>1e-6||Math.abs(dh)>.1)throw new IllegalStateException("closure");
        out.write(label+","+arm.name()+",");
        Study.line(out,t,1000*m,1000*w,mT/m,Math.sqrt(Math.max(0,mT2/m-mT*mT/m/m)),c/pro,d/pro,H,v.pool.suppliedJ(),1000*v.pool.lipidKg(),dm*1000,dh);
    }
    public static void main(String[] args)throws Exception{
        try(var out=Files.newBufferedWriter(Path.of(args[0]))){
            out.write("fixture,arm,t,massG,waterG,meanC,sdC,coagulated,denatured,foodJ,plateJ,poolFatG,foodResidualG,foodResidualJ\n");
            for(boolean egg:new boolean[]{true,false}){
                String name=egg?"egg":"mince";
                Study live=setup(egg);
                var arms=new EnumMap<Arm,MovingBed>(Arm.class);
                for(Arm a:Arm.values())arms.put(a,setup(egg).bed);
                double park=4+Math.floor((live.seconds-7.)/4)*4+2.7;
                var last=Study.tool(0,4);
                for(int k=1;k<=live.seconds*50;k++){
                    var blade=Study.tool(Math.min(park,k/50.),4);
                    live.bed.move(last,blade,.02);last=blade;
                    if(k%5!=0)continue;
                    live.bed.heat(.1);
                    for(var e:arms.entrySet()) {
                        var v=e.getValue();
                        apply(e.getKey(),v,live.bed);
                        if(k%500==0||k==live.seconds*50)observe(name,e.getKey(),v,k/50,out);
                    }
                }
                MovingBed twin=arms.get(Arm.FULL);
                if(twin.pool.suppliedJ()!=live.bed.pool.suppliedJ())throw new AssertionError("pool mismatch");
                for(int i=0;i<twin.n;i++)
                    if(!Arrays.equals(twin.p[i].food.save(),live.bed.p[i].food.save()))
                        throw new AssertionError("reference mismatch");
                System.out.println(name+" channel control reproduced all "+twin.n+" terminal columns byte for byte");
            }
        }
    }
}
