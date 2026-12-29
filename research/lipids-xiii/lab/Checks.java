package org.gastronomica.research;
import org.gastronomica.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import static org.gastronomica.research.MemoryRun.*;

public final class Checks {
    static void check(boolean b){if(!b)throw new AssertionError();}
    interface Try {void action()throws Exception;}
    static void fail(Try task)throws Exception{
        try{task.action();throw new AssertionError("Unsupported operation accepted");}
        catch(IllegalArgumentException|ArithmeticException|java.io.IOException|CancellationException expected){ /* expected */ }
    }
    public static void main(String[] args)throws Exception{
        Path d=Files.createDirectory(Path.of(args[0]));
        fail(()->new MemoryRig(3,true,true,1,15));
        fail(()->new Plan(Trial.COOL,4,100,100,50,5,90));
        for(int a:new int[]{0,1}){
            var mat=new MemoryBody(3,0,1,MemoryBody.DRAG,true,a==1);
            mat.advance(20,15,0);
            check(mat.plasticHeat()==0&&mat.height()==.02&&mat.heat()==0&&mat.exportedKg()==0);
            fail(()->mat.withdraw(0,1.01));
            mat.advance(180,55,0);
            double kg=mat.mass(),t=mat.temperature()[0],m=mat.mobileKg(0);
            var parcel=mat.withdraw(0,1);
            check(m>0&&m==parcel.mass()&&mat.mobileKg(0)==0&&Math.abs(mat.mass()+m-kg)<1e-15);
            check(Math.abs(parcel.heat()-m*(60000+1000*t))<1e-11);
            check(Math.abs(mat.temperature()[0]-t)<1e-10&&Math.abs(mat.residual())<1e-8);
            check(mat.withdraw(0,1).mass()==0);
            mat.advance(100,15,0);mat.advance(100,55,0);
            check(mat.exportedKg()==m && mat.mass()==kg-m && Math.abs(mat.residual())<1e-8);
        }
        var r=new MemoryRig(3,true,true,1,16);
        r.advance(80,55,0,MemoryRig.ACCESS,.25);
        var ref=r.checkpoint();
        var other=MemoryRig.restore(ref);
        check(r.film().mass()>0&&r.linkLoss()>0&&r.body().plasticHeat()>0);
        for(int i=0;i<12;i++){
            r.advance(1,15,0,MemoryRig.ACCESS,.25);other.advance(1,15,0,MemoryRig.ACCESS,.25);
            check(Arrays.equals(r.checkpoint(),other.checkpoint()));
        }
        byte[] st=r.checkpoint();st[16]^=8;
        fail(()->MemoryRig.restore(st));fail(()->MemoryRig.restore(Arrays.copyOf(ref,ref.length-1)));
        fail(()->r.advance(1,56,0,0,.25));
        Thread.currentThread().interrupt();
        try{fail(()->r.advance(1,15,0,0,.25));}finally{Thread.interrupted();}
        check(Arrays.equals(r.checkpoint(),other.checkpoint()));
        for(Trial trial:Trial.values()){
            var plan=example(trial);
            var original=new MemoryRun(plan);
            original.calculate(plan.steps(),i->{},null);
            byte[] seal=original.proof().clone();
            var path=d.resolve(trial+".gmem");original.save(path);
            var loaded=load(path,true);check(Arrays.equals(seal,loaded.proof()));
            byte[] bad=Files.readAllBytes(path);bad[bad.length/2]^=1;
            Path changed=d.resolve(trial+".bad");Files.write(changed,bad);
            fail(()->load(changed));
            if(plan.branchable()){
                int j=plan.steps()/3;
                Plan q=new Plan(trial,plan.n(),plan.steps(),plan.seconds(),j,plan.a(),25);
                var child=branch(loaded,q);
                child.calculate(q.steps(),i->{},null);
                var direct=new MemoryRun(q);direct.calculate(q.steps(),i->{},null);
                check(Arrays.equals(child.proof(),direct.proof())&&Arrays.equals(child.at(j,1),original.at(j,0)));
                check(!Arrays.equals(child.at(q.steps(),1),original.at(q.steps(),1)));
            }else fail(()->branch(loaded,plan));
            var view=new MemoryView(loaded.state(plan.steps(),1));
            for(int axis=0;axis<3;axis++)for(int field=0;field<(plan.tray()?12:10);field++){
                view.render(384,240,new MemoryView.Pose(40,24,1,0,0,field,axis,55));
                check(Math.abs(view.meshVolume-view.visibleVolume)<1e-16&&view.shown>0);
            }
            check(Arrays.equals(loaded.proof(),seal));
            System.out.println("PASS "+trial+" sections, mesh, integrity, reopen and branch rules");
        }
        var p=new Plan(Trial.SEALED,2,200,10800.1,101,15,15);
        var drift=new MemoryRun(p);drift.calculate(p.steps(),i->{},null);
        double end=drift.state(p.steps(),1).time();
        var file=d.resolve("fractional.gmem");drift.save(file);
        check(Arrays.equals(drift.proof(),load(file).proof()));
        System.out.println("PASS fractional clock replay. Sum of substeps minus nominal time in s "+(end-p.seconds()));
    }
}
