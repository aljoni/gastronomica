package org.gastronomica.research;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static org.gastronomica.research.VolumeRun.*;

/** Run in the directory with the projects. New output directory required. */
public final class VolumeCheck {
    private VolumeCheck(){}
    private static void test(boolean ok){if(!ok)throw new AssertionError();}
    interface Task { void call()throws Exception; }
    private static void reject(Task t)throws Exception{
        try{t.call();}catch(IllegalArgumentException|IOException|ArithmeticException e){return;}
        throw new AssertionError("Accepted invalid input");
    }
    public static void main(String[] args)throws Exception{
        var dir=Files.createDirectory(Path.of(args[0]));
        reject(()->tilt(9));reject(()->source(16,121));
        reject(()->tilt(65536).bytes());
        var file=dir.resolve("Unknown.gvol");
        Files.writeString(file,"GVOL-2 unknown\nsource 16 90\n");reject(()->load(file));
        for(String key:List.of("Return","Valve")){
            var q=load(Path.of(key+".gvol"));
            var run=new VolumeRun(q,k->{});
            run.save(dir.resolve(key+".gvol"));run.export(dir.resolve(key+".csv"));
            reject(()->run.save(dir.resolve(key+".gvol")));
            test(load(dir.resolve(key+".gvol")).proof().equals(run.proof));
            var p=run.project;
            if(p.feed()){
                test(run.frames[0][32].kg()==0&&run.frames[0][32].donor().donorLiquid()>0);
                test(run.frames[1][32].donor().underHalf()>0);
                var old=run.frames[1];
                Press.compute(p.n(),32,p.pressure(),.22,120,(r,v)->{
                    test(r.equals(old[r.second()].donor()));test(v.audit().equals(old[r.second()].book()));
                });
            }else{
                var plan=new Column.Plan(p.n(),p.tilt(),p.heading(),p.turn(),p.bath(),p.start());
                var v=plan.begin();
                for(int t=0;t<=32;t++){
                    if(t>0)plan.next(v,t,.8);
                    var f=run.frames[1][t];
                    test(f.book().equals(v.audit()));
                    test(f.row().equals(Column.line(v)));
                    for(int i=0;i<f.t().length;i++)test(f.a()[i]==v.originA(i)&&f.b()[i]==v.originB(i)&&f.t()[i]==v.temperature(i));
                    if(t<=p.turn())test(Arrays.equals(run.frames[0][t].a(),f.a()));
                }
                test(!Arrays.equals(run.frames[0][32].a(),run.frames[1][32].a()));
            }
            System.out.println(key+"  "+run.proof);
        }
        reject(()->new VolumeRun(new Input(tilt(8),"0".repeat(64)),t->{}));
        var shot=new VolumePlate(Path.of("Turning.gcam"));
        test(shot.length()==18&&shot.at(7).second()==16&&shot.at(14).second()==32);
        reject(()->shot.at(Double.NaN));reject(()->shot.at(18.01));
        for(double t:new double[]{0,1.5,4,7,13,17.999}){
            var key=shot.at(t);test(key.second()>=0&&key.second()<=32);
        }
        System.out.println("PASS exact fork, unreleased control, donor, full history, movie and refusal checks");
    }
}
