package org.gastronomica.research;

import java.util.*;
import static java.lang.Math.*;
import static org.gastronomica.Bearing.*;
import static org.gastronomica.research.LiftRun.*;

/** Independent parameter changes, preserving label neutrality and full balance tests. */
public final class LiftChecks {
    static void need(boolean b){if(!b)throw new AssertionError();}
    static State last(Plan p){return run(p,null,0,p.last(),i->{}).s(p.last());}
    static void refuse(String text){
        try{last(parse(text));throw new AssertionError("Accepted "+text);}
        catch(IllegalArgumentException ex){System.err.println("Refused "+ex.getMessage());}
    }
    static Plan change(int index,String value){
        String[] tokens=PULSE.split("\\s+");
        tokens[index]=value;
        return parse(String.join(" ",Arrays.copyOf(tokens,20))+"\n"+PULSE.substring(PULSE.indexOf('\n')+1));
    }
    static Journal test(String id,Plan p)throws Exception{
        long start=System.nanoTime();
        Journal j=run(p,null,0,p.last(),k->{});
        double seconds=(System.nanoTime()-start)*1e-9;
        Rig r=p.rig();State s=j.s(j.end());
        double back=0,peak=0;
        for(int i=0;i<=j.end();i++){
            Field f=j.field(i);back=max(back,f.back());peak=max(peak,f.peakShear());
            need(f.rail()>=0&&f.rail()*(j.s(i).gap()-r.stop())==0);
        }
        System.err.println(id+","+seconds+","+encode(j).length);
        System.out.println(id+","+r.rings()+","+r.n()+","+p.sub()+","+s.liftAt()+","+s.peakAt()+","+s.top()*1e6+","+s.stopAt()+","+s.out()*1e9+
           ","+j.s(20).lid()+","+j.s(60).lid()+","+j.s(60).pressure()+","+j.s(1).at(0)+","+j.field(60).p()[0]+","+s.heatJ()+","+s.workError(r)+","+s.residual(r)+","+back*1e9+","+peak);
        return j;
    }
    public static void main(String[] args)throws Exception{
        Plan p=parse(PULSE);
        Rig r=p.rig();
        Journal a=run(p,null,0,480,k->{}),b=run(parse(PULSE.replace("Through","Anonymous")),null,0,480,k->{});
        need(Arrays.equals(encode(a),encode(new Journal(p,b.frames()))));
        refuse(PULSE.replace("8e-5","0"));
        refuse(PULSE.replace(" 38 "," 34 "));
        refuse(PULSE.replace(" 0.095 "," 0.110 "));
        refuse(PULSE.replace("FREE 0","STAGE -1e-6"));
        refuse(PULSE.replace("FREE 0","STAGE 1e-6"));
        refuse(PULSE.replace(" 100 "," NaN "));
        State empty=last(change(7,"0"));need(empty.out()==0&&empty.top()==r.stop());
        System.out.println("case,rings,layers,sub,lift_s,peak_s,top_um,stop_s,out_uL,lid1_C,lid3_C,source3_Pa,bottom005_C,center3_Pa,heat_J,work_error_J,heat_error_J,max_back_uLs,max_shear_s");
        test("Base",p);
        for(int i:new int[]{8,16,32,64,128,256,512})test("R"+i,change(3,""+i));
        for(int i:new int[]{2,4,8,16,32,64,128})test("Z"+i,change(2,""+i));
        for(int i:new int[]{1,2,5,10,20,40,80,160})test("T"+i,change(19,""+i));
        for(double v:new double[]{0,100,600,1200,3000})test("K"+v,change(11,""+v));
        for(int v:new int[]{1,3,5,7,9,11,13,15})test("W"+v,parse(PULSE.replace("0.095",Double.toString(.1-.001*v))));
        for(int v:new int[]{50,60,70,90,100,120,140})test("H"+v,parse(PULSE.replace("8e-5",v+"e-6")));
        for(Ports z:Ports.values()){
            String cfg=PULSE.replace("ALL",z.name()).replace("1.28e-7",Double.toString(1.28e-7*switch(z){case ALL->1.;case CORE->4.;case RIM->4./3;}));
            test("equal"+z,parse(cfg));
        }
        for(String mode:new String[]{"FREE","STAGE"})for(String bypass:new String[]{"0","0.15"}){
            test(mode+bypass,parse(PULSE.replace("FREE",mode).replace(" 0.15 "," "+bypass+" ")));
        }
        for(int v=0;v<16;v++){
            String c=PULSE.replace("8e-5",(v%2==0?"78":"82")+"e-6").replace(" 100 ",(v%4<2?" 95 ":" 105 "))
                          .replace("1.28e-7",v%8<4?"1.024e-7":"1.536e-7").replace("0.095",v<8?"0.0915":"0.0925");
            try{test("Corner"+v,parse(c));}
            catch(IllegalArgumentException e){
                if(v!=9||!e.getMessage().startsWith("Unresolved lift"))throw e;
                System.err.println("Corner9 unresolved "+e.getMessage());
            }
        }
        // Local upper-body control volume at a simultaneous return/delivery step.
        boolean found=false;
        State m=prime(r);
        for(int k=0;k<3600;k++){
            State y=advance(r,m,p.at(0),.0025);
            if(!found&&inspect(r,m,p.at(0)).back()>0){
                double pm=(m.pressure()+y.pressure())/2;
                Drive velocity=new Drive(.1,.095,60,Gate.THERMAL,Mode.STAGE,(y.gap()-m.gap())/.0025);
                State mid=new State(m.time(),m.gap(),m.lid(),m.t(),pm,m.out()+r.storage()*(m.pressure()-pm),
                    m.outJ()+org.gastronomica.Bridge.CV*r.storage()*(m.pressure()-pm)*m.lid(),m.heatJ(),
                    m.workJ()+r.storage()*(pm*pm-m.pressure()*m.pressure())/2,m.actuatorJ(),m.wallJ(),m.filmJ(),
                    m.liftAt(),m.stopAt(),m.top(),m.peakAt(),m.fluxDefect(),m.forceDefect());
                Field f=inspect(r,mid,velocity);
                double cv=org.gastronomica.Bridge.CV;
                double lhs=r.capacity()*(y.lid()-m.lid())+cv*(y.remaining(r)*y.lid()-m.remaining(r)*m.lid())
                    +r.latent()*(fraction(y.lid())-fraction(m.lid()));
                double rhs=.0025*(f.wallLoss()+2*.15*PI*.01*.01*r.n()/y.gap()*(y.at(r.n()-1)-y.lid())
                    +cv*(f.back()*m.at(r.n()-1)-(f.back()+f.flow())*m.lid()));
                if(f.back()>3e-13){
                    System.err.println("Local heat "+lhs+" "+rhs+" "+(.0025*cv*f.back()*(m.at(r.n()-1)-m.lid())));
                    need(f.flow()>0&&abs(lhs-rhs)<1e-11&&abs(.0025*cv*f.back()*(m.at(r.n()-1)-m.lid()))>1e-11);
                    found=true;
                }
            }
            m=y;
        }
        need(found);
        Rig transientRig=new Rig(4,64,2e-4,2e-4,45,400,1e-11,1e-6,Ports.ALL,0,1,1,0,0,
            new org.gastronomica.Bridge.Curve(.05,.05,.05));
        Drive brief=new Drive(.032,0,45,Gate.OPEN,Mode.FREE,0);
        for(int parts:new int[]{1,2,16,256,2048}){
            State trial=prime(transientRig);
            for(int t=0;t<parts;t++)trial=advance(transientRig,trial,brief,.1/parts);
            need(trial.top()>2e-4&&trial.stopAt()>0);
            System.err.println("Transient "+parts+" "+trial.top()+" "+trial.stopAt());
        }
        String fixed=PULSE.replace("0.04629 0.02718 0.01807","0.03 0.03 0.03").replace("THERMAL","OPEN");
        for(int n:new int[]{8,16,32,64,128,256,512}){
            Plan q=parse(fixed.replace(" 48 "," "+n+" ").replace("FREE","STAGE"));
            Field f=inspect(q.rig(),prime(q.rig()),q.at(0));
            Rig h=parse(fixed.replace(" 48 "," "+n+" ").replace("8e-5 8e-5","8e-5 1e-4")).rig();
            Drive d=new Drive(.005,0,38,Gate.CLOSED,Mode.FREE,0);
            Field g=inspect(h,prime(h),d);
            double ref=-2*.011*pow(h.initial(),3)/(3*PI*.03*pow(.01,4));
            need(abs(g.speed()/ref-1)<1.1/n/n);
            System.out.println("fixed"+n+","+n+","+f.force()+","+f.outlet()+","+g.speed()+","+ref);
        }
        for(int n:new int[]{16,32,64,128,256}){
            Plan q=parse(fixed.replace(" 48 "," "+n+" ").replace(" 20\n"," "+(n/2)+"\n"));
            Journal j=run(q,null,0,180,k->{});
            System.out.println("moving"+n+","+n+","+j.s(60).gap()+","+j.s(60).pressure()+","+j.s(180).stopAt());
        }
    }
}
