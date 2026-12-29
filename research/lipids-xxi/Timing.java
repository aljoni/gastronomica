package org.gastronomica;

import static org.gastronomica.ConfinedBed.*;

/** One fully liquid pore population. Same 300 s stroke, opposite order of hold and stroke. */
final class Timing {
    private Timing(){}
    static void record(String order,int hz,ConfinedBed bed){
        var b=bed.totals();
        var c=bed.layer(0);
        System.out.println(order+","+hz+","+b.seconds()+","+b.heightM()*1000+","+b.collectedKg()*1000+","+
            c.temperatureC()+","+c.strain()+","+c.set()+","+c.framePa()+","+b.loadPa()+","+c.pressurePa()+
            ","+b.workJ()+","+b.plasticJ()+","+b.errorJ());
    }
    public static void main(String[] args){
        System.out.println("stroke,hz,s,height_mm,out_g,T_C,e,z,stress_Pa,load_Pa,p_Pa,work_J,plastic_J,error_J");
        for(int hz:new int[]{1,16,256})for(boolean early:new boolean[]{true,false}){
            var m=new Material(.35,.65,0,0,1000,900,2000,75000,22,30,.4,50000,2e-12,false,1e7,1000,0);
            var bed=new ConfinedBed(m,1,.006,.0004,15);
            var move=new Drive(15,120,0,true,1e-6);
            var hold=new Drive(15,120,2000,false,0);
            var drain=new Drive(15,120,2000,true,0);
            for(int j=0;j<721*hz;j++){
                bed.step(1./hz,j>=601*hz?drain:j>=600*hz?hold:(early==(j<300*hz))?move:hold);
                if((j+1)%hz==0)switch((j+1)/hz){
                    case 300,600,601,602,610,660,721 -> record(early?"early":"late",hz,bed);
                    default -> {}
                }
            }
        }
    }
}
