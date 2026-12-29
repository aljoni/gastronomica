package org.gastronomica.research;

import org.gastronomica.*;
import java.util.Arrays;
import java.io.IOException;
import java.nio.file.*;
import static org.gastronomica.research.IslandRun.*;

public final class Checks {
    interface Attempt {void run() throws Exception;}
    static void expectFailure(Attempt a)throws Exception{
        try{a.run();}catch(IllegalArgumentException|IOException|ArithmeticException ok){return;}
        throw new AssertionError("Accepted invalid input");
    }
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void locality(){
        IslandRig r=new IslandRig(4,30,true,false,false,1,false);
        r.advance(210,55,0,0,IslandRig.Gate.CLOSED,IslandRig.ACCESS,0,.25);
        check(r.body().latent()>0 && r.film().mass()==0);
        long previous=r.film().steps();
        r.advance(.001,55,0,0,IslandRig.Gate.EAST,IslandRig.ACCESS,0,.001);
        IslandFilm f=r.film();
        check(f.mass()>0 && f.steps()==previous+1);
        double credit=0;
        int m=f.nx(),x=m/2+f.ring();
        for(int i=0;i<m*m;i++){
            if(r.rate(i)>0)check(i%m==x && f.access(i)>0 && i/m>=m-1-x && i/m<=x);
            if(Math.abs(i%m-x)>1||i/m<m-2-x||i/m>x+1)check(f.mass(i)==0);
            credit+=r.rate(i)*.001;
        }
        check(Math.abs(credit-f.mass())<1e-18);
        double[] w=r.body().withdrawal();
        for(int i=0;i<w.length;i++)if(w[i]>0)check(i%4==3);
        System.out.println("PASS local east supply, dry region, sealed melt, credit and origin");
    }
    static IslandRun full(Plan plan)throws Exception{
        IslandRun r=new IslandRun(plan);r.calculate(plan.steps(),i->{},null);return r;
    }
    public static void main(String[] args)throws Exception{
        Path out=Files.createDirectory(Path.of(args[0]));
        locality();
        Plan p=new Plan(Trial.REVERSE,2,60,300,30,55,-3,12);
        IslandRun parent=full(p);byte[] seal=parent.proof().clone();
        Plan changed=new Plan(Trial.REVERSE,2,60,300,35,55,1.4,12);
        IslandRun fork=branch(parent,changed);fork.calculate(60,i->{},null);
        IslandRun fresh=full(changed);
        check(Arrays.equals(fork.proof(),fresh.proof())&&Arrays.equals(parent.proof(),seal));
        check(!Arrays.equals(parent.proof(),fresh.proof()));
        for(int i=0;i<=60;i++){
            check(Arrays.equals(fork.at(i,0),parent.at(i,0)));
            check(Arrays.equals(fork.at(i,0),fork.at(i,1))==(i<=35));
            check(Arrays.equals(fork.at(i,1),fresh.at(i,1)));
        }
        expectFailure(()->branch(parent,new Plan(Trial.REVERSE,2,60,300,35,53,2,12)));
        expectFailure(()->Plan.parse("ISLE-1 TURN 2 60 300 35 55 NaN 12 1 1"));
        expectFailure(()->Plan.parse("ISLE-1 TURN 2 60 300 35 55 5.01 12 1 1"));
        expectFailure(()->Plan.parse("ISLE-1 FIRST 2147483647 60 300 35 55 15 12 1 1"));
        expectFailure(()->Plan.parse("ISLE-1 REHEAT 2 60 300 35 55 15 12 1 1"));
        Path save=out.resolve("copy.gisland");
        fork.save(save);check(Arrays.equals(fork.proof(),IslandRun.load(save).proof()));
        byte[] damaged=Files.readAllBytes(save);
        damaged[damaged.length/2]^=1;
        Path bad=Files.write(out.resolve("bad.gisland"),damaged);
        expectFailure(()->IslandRun.load(bad));
        var replay=fork.state(36,1).rig;
        byte[] exact=replay.checkpoint();
        expectFailure(()->replay.advance(1,52,0,.1,IslandRig.Gate.OPEN,0,91,.1));
        check(Arrays.equals(exact,replay.checkpoint()));
        System.out.println("PASS parent immutable, direct equals branch, divergent controls, invalid input, rollback and corrupt history");
    }
}
