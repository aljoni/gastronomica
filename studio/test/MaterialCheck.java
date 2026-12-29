package org.gastronomica.research;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import static org.gastronomica.research.MaterialRun.*;
import static org.gastronomica.research.MaterialView.*;

public final class MaterialCheck {
    static void check(boolean good){if(!good)throw new AssertionError();}
    interface Test { void execute() throws IOException; }
    static void reject(Test job) {
        try{job.execute();throw new AssertionError("Invalid accepted");}
        catch(IllegalArgumentException|IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        Path output=Files.createDirectory(Path.of(args[0]));
        reject(()->Plan.parse("GMAT-1 HEAT 4 60 60 0 15 57"));
        reject(()->Plan.parse("GMAT-1 TILT 3 50 0.5 12 8 -8"));
        reject(()->Plan.parse("GMAT-1 PRESS 4 2 NaN 1 40 0"));
        reject(()->Plan.parse("GMAT-1 PRESS 4 2 40 2 40 0"));
        for(int i=1;i<args.length;i++){
            Path file=Path.of(args[i]);
            var r=load(file);Plan p=r.p;
            byte[] seal=r.proof().clone();
            double maxDiff=0;
            for(int j:new int[]{0,r.last()/2,r.last()})for(int arm=0;arm<2;arm++){
                var v=new MaterialView(r.state(j,arm));
                var old=v.data.record();
                check(Math.abs(v.solid?v.data.s.residual():v.data.f.residual())<(v.solid?1e-9:1e-7));
                for(int k=0;k<6;k++){
                    var im=v.render(470,360,new Pose(30-40*k,18,1,0,0,k,k%3,k==0?100:50));
                    check(Arrays.stream(v.id).anyMatch(z->z>=0));
                    if(k==0)check(v.shown==v.count);
                    if(v.solid){
                        maxDiff=Math.max(maxDiff,Math.abs(v.meshVolume-v.visibleVolume)/v.visibleVolume);
                        check(maxDiff<1e-10);
                    }else if(k==0)check(Math.abs(v.visibleVolume*1000-v.data.f.mass())<1e-14);
                    if(k==2 && v.solid){
                        int id=v.id[235+470*180];
                        if(id>=0)check(v.phase[id]>=0&&v.phase[id]<=1);
                    }
                }
                check(Arrays.equals(old,v.data.record()));
            }
            var z=branch(r,p);z.calculate(p.steps(),j->{},null);check(Arrays.equals(z.proof(),seal));
            var q=new Plan(p.trial(),p.n(),p.steps(),p.seconds(),p.steps()/2,p.a(),p.a());
            var different=branch(r,q);
            different.calculate(q.steps(),j->{},null);
            for(int j=0;j<=q.steps();j++){
                check(Arrays.equals(different.at(j,1),r.at(j,0)));
                if(j<=p.fork())check(Arrays.equals(r.at(j,0),r.at(j,1)));
            }
            check(!Arrays.equals(r.at(r.last(),0),r.at(r.last(),1)));
            check(Arrays.equals(r.proof(),seal));
            var bad=output.resolve("corrupt"+i+".gtape");
            byte[] saved=Files.readAllBytes(file);saved[saved.length/2]^=4;Files.write(bad,saved);
            reject(()->load(bad));
            System.out.println("PASS "+p.text()+" geometry, restart, branch, corruption • max relative ΔV "+maxDiff);
        }
    }
}
