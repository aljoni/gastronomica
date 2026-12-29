package org.gastronomica.research;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.gastronomica.PanSample;
import static java.lang.StrictMath.*;
import static org.gastronomica.research.Hob.*;

/** Integrated pan controls. Input comparison and refusal checks run without a graphics context. */
public final class Coupling {
    private Coupling() { }
    static Plan variant(Plan p, Kind kind, int r, int n, int hz, double sample, double contact,
                        double latent, double rate, List<Drive> drives) {
        return new Plan(kind,r,n,hz,p.initial(),sample,p.ml(),p.a(),p.b(),p.c(),contact,latent,rate,drives);
    }
    static Plan grid(Plan p, int r, int n, int hz) {
        return variant(p,p.kind(),r,n,hz,p.sample(),p.contact(),p.latent(),p.rate(),p.stages());
    }
    static Plan drives(Plan p, Drive... stages) {
        return variant(p,p.kind(),p.rings(),p.n(),p.steps(),p.sample(),p.contact(),p.latent(),p.rate(),List.of(stages));
    }
    static Plan empty(Plan p) {
        return variant(p,Kind.EMPTY,p.rings(),p.n(),p.steps(),p.sample(),p.contact(),p.latent(),p.rate(),p.stages());
    }
    private static final double NA=Double.NaN;
    static void row(String id,State s,double maxJ,double maxMass,double maxGrav) {
        int channels=0;
        if(s.rig!=null) for(int i=0;i<4;i++) if(s.rig.sideKg(i)>0) channels++;
        Plan p=s.p;
        String out=id+","+s.tick+","+p.rings()+","+p.n()+","+p.steps()+","+channels;
        double[] v={s.pan.at(0), s.pan.at(.1), s.pan.wall(), s.pan.inputJ(),
            s.pan.transferJ(), s.pan.storedJ(), s.pan.lossJ(),s.mean(),s.index(),s.height()*1000,
            s.filmMl(),s.x(), s.rig==null?NA:s.rig.body().contact()*1e6, s.rig==null?NA:s.rig.firstRelease(),
            s.rig==null?NA:s.rig.body().mass()*1000,s.rig==null?NA:s.rig.film().heat(),
            s.column==null?NA:s.column.temperatures()[0], s.column==null?NA:s.column.temperatures()[p.n()-1],
            maxJ,maxMass,maxGrav};
        StringBuilder b=new StringBuilder(out);
        for(double x:v) b.append(',').append(Double.isNaN(x)?"":String.format(Locale.ROOT,"%.12g",x));
        System.out.println(b);
    }
    static State run(String key,Plan p) {
        return run(key,p,false);
    }
    static State run(String key,Plan p,boolean replace) {
        State s=new State(p);
        if(replace)s.rig=new org.gastronomica.IslandRig(p.n(),30,true,true,false,1,true);
        double maxJ=0,maxMass=0,maxGrav=0;
        int half=p.end()/2;
        while(s.tick<p.end()){
            try { s.advance(); } catch(RuntimeException e){
                System.err.println(key+" refused after "+s.tick+" completed seconds");
                throw e;
            }
            if(s.tick==half){
                byte[] cut=s.bytes();
                s=State.restore(p,cut);
                need(Arrays.equals(s.bytes(),cut),"restart state");
            }
            maxJ=max(maxJ,abs(s.residual()));
            if(s.rig!=null) {
                need(s.rig.compensated()==replace,"compensator changed");
                if(replace) need(abs(s.rig.compensationJ()-s.rig.film().heat())<1e-8,"film compensation");
                double kg=s.rig.body().mass()+s.rig.film().mass();
                maxMass=max(maxMass,abs(kg-.0072));
                need(kg>0 && maxMass<1e-12,"total tile mass");
            }
            if(s.oil!=null){
                maxMass=max(maxMass,abs(s.oil.volume()-p.ml()*1e-6)*org.gastronomica.PanOil.RHO);
                maxGrav=max(maxGrav,abs(s.gravityError()));
            }
            if(s.tick==p.end()||s.tick==half) row(key,s,maxJ,maxMass,maxGrav);
        }
        return s;
    }
    static void independent() {
        // Same constants and imposed wall as the separate Python heat control.
        PanSample x=new PanSample(16,18,105000,200);
        double energy=0;
        for(int i=0;i<3600;i++) energy+=x.advance(.05,38)*.05;
        double[] t=x.temperatures();
        double mean=Arrays.stream(t).average().orElseThrow();
        double index=Arrays.stream(t).map(PanSample::progress).average().orElseThrow();
        need(abs(energy-x.storedJ())<1e-8 && abs(energy/PanSample.AREA-262630.22644675)<1e-6 &&
             abs(mean-24.048199720266)<1e-10 && abs(t[0]-32.470002338726)<1e-10 &&
             abs(t[15]-21.008004906426)<1e-10 && abs(index-.451679604188715)<1e-10,
             "38 C reference calculation disagrees");
        System.err.println("Fixed 38 C: "+mean+" C   "+index+"   "+energy/PanSample.AREA+" J/m2");
    }
    static void refuse(String id,Plan p,String reason) {
        State s=new State(p);
        try { while(s.tick<p.end()) s.advance(); }
        catch(IllegalArgumentException expected) {
            need(expected.getMessage().contains(reason),id+" unexpected refusal: "+expected);
            System.err.println(id+" last complete second "+s.tick+"   "+expected.getMessage());
            return;
        }
        throw new AssertionError("No refusal "+id);
    }
    static void cooling(Plan p){
        // Identify substep onset independently of one-second journal granularity.
        State s=new State(p);
        double dt=1./p.steps();
        int j=0;
        try {
            while(j<180*p.steps()){
                double w=s.column.advance(dt,s.pan.average(PanSample.R));
                s.pan.step(dt,0,true,22,PanSample.R,w);
                j++;
            }
        } catch(IllegalArgumentException e) {
            need(e.getMessage().contains("Local cooling"),"residual diagnostic refusal");
            System.err.println("first prohibited increment begins at "+((double)j/p.steps())+" s");
            return;
        }
        throw new AssertionError("No substep refusal");
    }
    static Plan sequence(Plan p,boolean allRing,double middle){
        double first=allRing?34:12;
        return drives(p,new Drive(60,first,allRing,0),new Drive(120,middle,true,0),
                      new Drive(180,72-first-middle,true,0));
    }
    static double matched(Plan p,boolean allRing,double target){
        double lo=allRing?8:40,hi=allRing?11:42;
        for(int i=0;i<28;i++){
            double m=(lo+hi)/2;
            State s=new State(sequence(p,allRing,m));
            while(s.tick<180)s.advance();
            if(s.pan.at(0)>target)lo=m; else hi=m;
        }
        System.err.println("allRing "+allRing+" middle_W "+hi);
        return hi;
    }
    public static void main(String[] args) {
        System.out.println("case,t_s,rings,cells,steps_s,wet_sides,centre_C,edge_C,wall_C,input_J,transfer_J,metal_J,loss_J,"+
            "object_or_base_C,index,height_mm,film_mL,oil_centroid_mm,tile_contact_mm2,onset_step_s,tile_body_g,"+
            "tile_film_heat_J,sample_bottom_C,sample_top_C,max_balance_J,max_mass_kg,max_oil_work_defect_J");
        Plan p=example("Column"),res=example("Residual"),tile=example("Release");
        if(args.length==1 && args[0].equals("--high")){
            for(int n:new int[]{6,8})run("ReleaseN",grid(tile,64,n,4));
            return;
        }
        if(args.length==1 && args[0].equals("--replace")){
            for(int n:new int[]{3,4,5})run("ReplacedFilmHeat",grid(tile,64,n,4),true);
            return;
        }
        need(args.length==0,"Use --high or --replace alone");
        independent();
        refuse("tooSlow",grid(p,64,16,2),"timestep");
        refuse("tooHot",drives(p,new Drive(180,400,false,0)),"temperature window");
        for(int j:new int[]{20,40,80,160}){
            Plan extended=drives(grid(res,64,16,j),new Drive(180,0,true,0));
            refuse("residual"+j,extended,"Local cooling");
            cooling(extended);
        }
        State metal=run("Metal",empty(p));
        State main=run("Column",p);
        need(main.pan.at(0)<metal.pan.at(0),"reciprocal cooling");
        double target=main.pan.at(0);
        double middle=matched(p,true,target);
        State same=run("Matched",sequence(p,true,middle));
        need(abs(same.pan.at(0)-target)<1e-8 && abs(same.pan.inputJ()-main.pan.inputJ())<1e-8,"common endpoint");
        Plan fine=grid(p,128,64,256);
        run("Fine",fine);
        run("MatchedFine",sequence(fine,true,middle));
        double pulse=matched(p,false,target);
        run("UnstableMatch",sequence(p,false,pulse));
        refuse("Unstable32",sequence(grid(p,64,32,80),false,pulse),"Local cooling");
        refuse("Unstable64",sequence(fine,false,pulse),"Local cooling");
        run("Warmer",example("Warmer"));
        run("Residual",res);
        run("ResidualBare",empty(res));
        for(int r:new int[]{16,32,128,256})run("ColumnR",grid(p,r,16,20));
        for(int n:new int[]{4,8,16,32,64})run("ColumnN",grid(p,64,n,256));
        for(int hz:new int[]{10,40,80,160})run("ColumnTime",grid(p,64,16,hz));
        for(double h:new double[]{0,100,400})
            run("Contact"+(int)h,variant(p,p.kind(),64,16,20,12,h,105,1,p.stages()));
        for(double l:new double[]{94.5,115.5})
            run("Latent"+l,variant(p,p.kind(),64,16,20,12,200,l,1,p.stages()));
        for(int n:new int[]{3,4,5})run("ReleaseN",grid(tile,64,n,4));
        run("ReleaseFine",grid(tile,64,4,8));
        run("ReleaseR",grid(tile,128,4,4));
        run("Retain",example("Retain"));
        run("TileBare",empty(tile));
        for(String oil:new String[]{"Olive","Reverse","Canola","Safflower","Level"}) run(oil,example(oil));
        Plan oil=example("Reverse");
        run("ReverseN",grid(oil,64,128,10));
        run("ReverseTime",grid(oil,64,64,20));
        run("ReverseR",grid(oil,128,64,10));
        System.err.println("PASS integrated comparison and refusal controls");
    }
}
