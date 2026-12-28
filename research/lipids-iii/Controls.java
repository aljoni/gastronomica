import java.nio.file.*;
import java.io.*;
import java.util.Arrays;
import org.gastronomica.*;
import org.gastronomica.DrainageGrid.*;
import org.gastronomica.research.Joint.Plan;
import org.gastronomica.oil.OilTransfer.Oil;
import static org.gastronomica.research.Joint.*;

/** Controlled differences from the declared full runs. Only sample a completed step. */
public final class Controls {
    static void compare(Writer w,String tag,Plan plan,int scale,double dt,boolean equal,boolean follow)throws Exception{
        var fixture=plan.build(scale,dt,equal,follow);
        var s=fixture.begin();
        boolean hit=false;
        int steps=java.math.BigDecimal.valueOf(120).divide(java.math.BigDecimal.valueOf(dt)).intValueExact();
        for(int t=0;t<END;t+=120){
            s.advance(plan.drive(t),steps);
            if(s.timeS()!=t+120)throw new AssertionError("Wrong duration");
            var a=s.account();
            if(!hit && a.centerC()>=65){
                JointStudy.summary(w,tag+"-cross",a);
                hit=true;
            }
            if(t+120==3600 || t+120==END)JointStudy.summary(w,tag,a);
        }
        System.out.println(tag+" end "+s.account().centerC()+" C, "+s.account().oilOutKg()*1000+" g");
    }
    static void atTemperature(Writer w,String id)throws Exception{
        Plan plan=plan(id);
        var s=plan.build(1,2).begin();
        for(int sec=0;sec<END;sec+=2){
            s.advance(plan.drive(sec),1);
            if(s.account().centerC()>=65){
                JointStudy.summary(w,id+"-first65",s.account());
                return;
            }
        }
        throw new AssertionError("No crossing");
    }
    static void sweep(Writer w)throws Exception{
        for(String layout:new String[]{"marbled","base","cap"}){
            var p=plan(layout);
            compare(w,layout+"-equal",p,1,2,true,true);
            compare(w,layout+"-peak",p,1,2,false,false);
            compare(w,layout+"-refined",p,2,2,false,true);
        }
        for(double dt:new double[]{8,4,2,1,.5})
            compare(w,"dt-"+dt,plan("marbled"),1,dt,false,true);
        compare(w,"n3",plan("marbled"),3,2,false,true);
        compare(w,"warm-up",plan("warm-up"),1,2,false,true);
        for(double factor:new double[]{.5,2}){
            for(String variant:new String[]{"mu","a","K","plate","contact","latent","k","cup"}){
                var p=plan("marbled");
                var test=new Plan(p.layout(),p.pitch(),p.plateCapacity()*(variant.equals("plate")?factor:1),
                    p.access()*(variant.equals("a")?factor:1),0,0,90,50,
                    p.permeability()*(variant.equals("K")?factor:1),
                    p.viscosity()*(variant.equals("mu")?factor:1),
                    p.contact()*(variant.equals("contact")?factor:1),
                    p.latent()*(variant.equals("latent")?factor:1),
                    p.cup()*(variant.equals("cup")?factor:1),variant.equals("k")?factor:1);
                compare(w,variant+"-"+factor,test,1,2,false,true);
            }
        }
    }
    static void liquid(Writer w)throws IOException{
        // Uniform sensible slab, same Robin condition on six faces. Mean and 8 centre cells.
        for(int m:new int[]{1,2,3}){
            Grid g=new Grid(6*m,4*m,4*m,.02/m,0);
            Zone[] z=new Zone[g.size()];
            Arrays.fill(z,new Zone("check",path("check",.25,.6,50,58790,false),.4,0));
            var model=new DrainageGrid(g,z,50,2,20,new Vessel(90,0,0,20,0),new Oil(900,.02),.25);
            var r=model.begin();
            for(int t=600;t<=3600;t+=600){
                r.advance(new Exposure(90,0,0),300);
                JointStudy.summary(w,"sensible-"+m,r.account());
            }
        }
    }
    static void isolated(Writer w)throws IOException{
        for(boolean fraction:new boolean[]{false,true}){
            var curve=path("isolate",1,0,50,58790,fraction);
            for(int i=10;i<=90;i++){
                var p=curve.at(i);
                JointStudy.row(w,fraction?"sfc":"peak",i,p.solidFraction(),p.transitionJPerKg(),
                        p.sensibleJPerKg(),curve.temperatureC(p.enthalpyJPerKg()));
            }
        }
    }
    public static void main(String[] args)throws Exception{
        var out=Path.of(args[0]);
        try(var w=JointStudy.file(out,"isolated","path,T_C,solid_fraction,transition_J_kg,sensible_J_kg,inverse_C")){
            isolated(w);
        }
        try(var w=JointStudy.file(out,"controls",JointStudy.HEAD)){
            liquid(w);
            sweep(w);
            atTemperature(w,"marbled");
            atTemperature(w,"warm-up");
        }
    }
}
