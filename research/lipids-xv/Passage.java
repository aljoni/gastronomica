package org.gastronomica.research;

import org.gastronomica.*;
import static org.gastronomica.IslandRig.Gate.*;
import java.util.Arrays;

/** Separate one-sided input from later motion, and prior motion from remelting. */
public final class Passage {
    private static void sample(String test,IslandRig r){
        var f=r.film();int m=f.nx();
        double mx=0,my=0,west=0,opposite=0,w=0,north=0,south=0;
        for(int i=0;i<m*m;i++){
            double kg=f.mass(i);
            mx+=kg*f.centroidX(i);my+=kg*f.centroidY(i);
            if(f.x(i)<0)west+=kg;
            // Strict western corridor. Entire grid square between original y faces.
            if(i%m<m/3 && i/m>=m/3 && i/m<2*m/3)opposite+=kg;
            if(f.x(i)<.010)w+=kg;
            if(f.y(i)>.020)north+=kg;
            if(f.y(i)<0)south+=kg;
        }
        System.out.println(test+","+m+","+r.time()+","+f.ax()+","+f.ay()+","+f.mass()*1e6+","+
            f.liquidMass()*1e6+","+mx/f.mass()*1000+","+my/f.mass()*1000+","+west*1e6+","+w*1e6+","+
            north*1e6+","+south*1e6+","+IslandStudies.ring(f,1e-6)+","+IslandStudies.ring(f,1e-5)+","+
            r.residual()+","+r.originError(0)+","+r.originError(1)+","+r.pinnedSeconds()+","+opposite*1e6);
    }
    private static void run(IslandRig r,int seconds,double bath,double ax,double ay,IslandRig.Gate gate){
        for(int i=0;i<seconds;i+=10)
            r.advance(10,bath,ax,ay,gate,IslandRig.ACCESS,0,.25);
    }
    private static double[] frozen(IslandFilm f){
        double[] d=new double[f.nx()*f.nx()*2];
        for(int i=0;i<d.length/2;i++){
            d[2*i]=f.frozenOrigin0(i);d[2*i+1]=f.frozenOrigin1(i);
        }
        return d;
    }
    public static void main(String[] args){
        System.out.println("test,m,t_s,ax_m_s2,ay_m_s2,mg,mobile_mg,x_mm,y_mm,x_below_0_mg,x_below_10_mg,y_above_20_mg,y_below_0_mg,ring1,ring10,error_J,lower_kg,upper_kg,lock_s,west_middle_mg");
        for(int m:new int[]{24,48,96}){
            var r=new IslandRig(3,m,true,true,false,.25,false);
            run(r,400,55,0,0,EAST);
            sample("feed",r);
            double seed=r.film().mass();
            for(int i=1;i<=4;i++){
                run(r,300,55,-.84,0,CLOSED);
                sample("around",r);
                if(Math.abs(seed-r.film().mass())>1e-12)throw new AssertionError();
            }
            run(r,100,55,0,0,CLOSED);sample("level",r);
            run(r,500,10,0,.6,CLOSED);sample("cold",r);
            if(r.film().liquidMass()!=0)throw new AssertionError("Residual liquid");
            var saved=frozen(r.film());
            run(r,100,10,0,-.6,CLOSED);sample("reverse",r);
            if(!Arrays.equals(saved,frozen(r.film())))throw new AssertionError("Frozen redistribution");
            run(r,300,55,0,-.6,CLOSED);sample("warm",r);
        }
    }
}
