package org.gastronomica.research;

import org.gastronomica.*;
import java.util.Arrays;
import java.io.IOException;
import java.nio.file.*;
import static org.gastronomica.research.PanRun.*;

public final class Checks {
    interface Attempt {void run() throws Exception;}
    static void expectFailure(Attempt a)throws Exception{
        try{a.run();}catch(IllegalArgumentException|IOException|ArithmeticException ok){return;}
        throw new AssertionError("Accepted invalid input");
    }
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void locality(){
        PanRig r=new PanRig(4,32,true,false,false,1,false);
        r.advance(210,55,0,0,PanRig.Gate.CLOSED,PanRig.ACCESS,0,.25);
        check(r.body().latent()>0 && r.film().mass()==0);
        // At most one flux sweep can follow deposition on rows 14..17.
        long previous=r.film().steps();
        r.advance(.001,55,0,0,PanRig.Gate.SLOT,PanRig.ACCESS,0,.001);
        PanFilm f=r.film();
        check(f.mass()>0 && f.steps()==previous+1);
        for(int i=0;i<1024;i++){
            int row=i/32,x=i%32;
            if(x+Math.max(0,Math.max(14-row,row-17))>1)check(f.mass(i)==0);
            if(x==0 && row>=14 && row<=17)check(f.mass(i)>0);
        }
        double[] w=r.body().withdrawal();
        for(int i=0;i<w.length;i++)if(w[i]>0)check(i%4==3&&(i/4%4==1||i/4%4==2));
        System.out.println("PASS single-step paths, dry region, sealed melt, centred slot footprint");
    }
    static PanRun full(Plan plan)throws Exception{
        PanRun r=new PanRun(plan);r.calculate(plan.steps(),i->{},null);return r;
    }
    public static void main(String[] args)throws Exception{
        Path out=Files.createDirectory(Path.of(args[0]));
        locality();
        Plan p=new Plan(Trial.REVERSE,2,60,300,30,55,-3,12);
        PanRun parent=full(p);byte[] seal=parent.proof().clone();
        Plan changed=new Plan(Trial.REVERSE,2,60,300,35,55,1.4,12);
        PanRun fork=branch(parent,changed);fork.calculate(60,i->{},null);
        PanRun fresh=full(changed);
        check(Arrays.equals(fork.proof(),fresh.proof())&&Arrays.equals(parent.proof(),seal));
        check(!Arrays.equals(parent.proof(),fresh.proof()));
        for(int i=0;i<=60;i++){
            check(Arrays.equals(fork.at(i,0),parent.at(i,0)));
            check(Arrays.equals(fork.at(i,0),fork.at(i,1))==(i<=35));
            check(Arrays.equals(fork.at(i,1),fresh.at(i,1)));
        }
        expectFailure(()->branch(parent,new Plan(Trial.REVERSE,2,60,300,35,53,2,12)));
        expectFailure(()->Plan.parse("PAN-1 TURN 2 60 300 35 55 NaN 12"));
        expectFailure(()->Plan.parse("PAN-1 TURN 2 60 300 35 55 5.01 12"));
        expectFailure(()->Plan.parse("PAN-1 FIRST 2147483647 60 300 35 55 15 12"));
        expectFailure(()->Plan.parse("PAN-1 REHEAT 2 60 300 35 55 15 12"));
        Path save=out.resolve("copy.gplate");
        fork.save(save);check(Arrays.equals(fork.proof(),PanRun.load(save).proof()));
        byte[] damaged=Files.readAllBytes(save);
        damaged[damaged.length/2]^=1;
        Path bad=Files.write(out.resolve("bad.gplate"),damaged);
        expectFailure(()->PanRun.load(bad));
        var replay=fork.state(36,1).rig;
        byte[] exact=replay.checkpoint();
        expectFailure(()->replay.advance(1,52,0,.1,PanRig.Gate.OPEN,0,91,.1));
        check(Arrays.equals(exact,replay.checkpoint()));
        System.out.println("PASS parent immutable, direct equals branch, divergent controls, invalid input, rollback and corrupt history");
    }
}
