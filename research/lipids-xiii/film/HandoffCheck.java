package org.gastronomica.research;

import java.util.Locale;
import org.gastronomica.MemoryBody;
import org.gastronomica.MemoryRig;
import static java.lang.Math.*;

/** Independent transfer arithmetic on a preheated odd donor mesh and 2 mm tray. */
public final class HandoffCheck {
    static final double D=.002,RHO=900,G=9.81,DT=.25,ACTIVE=.0072*.20/27;
    static final int M=16,N=M*M;
    // Independent fields. kg of mixture, kg from original upper half, sensible J above 0 C.
    double[] m=new double[N], upper=new double[N], heat=new double[N];
    double source,loss,work,flow,plate,errMass,errHeat,errMech,errTemp;
    static boolean port(int i){return i%16<2 && i>=64 && i<192;}
    static void check(boolean b){if(!b)throw new AssertionError("handoff");}
    static double pe(double[] weights){
        double w=0;
        for(double mass:weights)w+=mass*mass;
        return w*(.5*G/(RHO*D*D));
    }
    static double elevation(double[] coords,int i){
        double z=0;
        int p=i%3 + 4*((i/3)%3)+16*(i/9);
        for(int dz=0;dz<=16;dz+=16)for(int dy=0;dy<=4;dy+=4)
            for(int dx=0;dx<=1;dx++)z+=coords[3*(p+dx+dy+dz)+2];
        return z/8;
    }
    void advance(MemoryRig rig,double temperature,double access){
        // Reuse the body solve up to the withdrawal boundary only.
        MemoryBody pre=MemoryBody.restore(rig.body().checkpoint());
        pre.advance(DT,temperature,0);
        double[] ordered=pre.phase(), drawn=pre.withdrawal(), c=pre.temperature(), xyz=pre.xyz();
        double total=0,fromUpper=0,thermal=0,potential=0,strip=0;
        for(int i=0;i<N;i++) if(port(i)) strip+=m[i];
        double backPressure=G*strip/(16*D*D);
        for(int i=0;i<27;i++){
            double head=.006+elevation(xyz,i);
            double rate=access*(RHO*G*head-backPressure);
            check(rate>=0);
            double amount=ACTIVE*(ordered[i]-drawn[i])*(1-exp(-DT*rate));
            drawn[i]+=amount/ACTIVE;
            total+=amount;
            fromUpper+=(i<9?0:i<18?.5:1)*amount;
            thermal+=amount*1000*c[i];
            potential+=G*amount*head;
        }
        double w=pe(m);
        for(int i=0;i<N;i++) if(port(i)){
            m[i]+=total/16;
            upper[i]+=fromUpper/16;
            heat[i]+=thermal/16;
        }
        double lifted=pe(m)-w;
        check(potential>=lifted);
        source+=thermal+60000*total;
        work+=lifted;
        loss+=potential-lifted;
        // Apply four-neighbour Laplacian independently for each cell.
        double[] next=m.clone(),nextU=upper.clone(),nextH=heat.clone();
        for(int i=0;i<N;i++){
            for(int j:new int[]{i-1,i+1,i-M,i+M}){
                if(j<0 || j>=N || abs(j%M-i%M)+abs(j/M-i/M)!=1 || m[j]==m[i])continue;
                double in=RHO*RHO*G*DT/12*(pow(m[j]/(RHO*D*D),4)-pow(m[i]/(RHO*D*D),4));
                int donor=m[j]>m[i]?j:i;
                next[i]+=in;
                nextU[i]+=in*(upper[donor]/m[donor]);
                nextH[i]+=in*(heat[donor]/m[donor]);
            }
            check(next[i]>=0);
            if(next[i]>0){
                double eq=temperature*1000*next[i];
                double warmed=eq+(nextH[i]-eq)*exp(-DT*100*D*D/(1000*next[i]));
                plate+=warmed-nextH[i];
                nextH[i]=warmed;
            }
        }
        flow+=pe(m)-pe(next);
        m=next; upper=nextU; heat=nextH;
        long before=rig.film().steps();
        rig.advance(DT,temperature,0,access,DT);
        var f=rig.film();
        check(f.steps()==before+1);
        double[] actual=rig.body().withdrawal(),after=rig.body().temperature();
        for(int i=0;i<27;i++){
            errMass=max(errMass,abs(actual[i]-drawn[i])*ACTIVE);
            errTemp=max(errTemp,abs(after[i]-c[i]));
        }
        for(int i=0;i<N;i++){
            errMass=max(errMass,max(abs(f.origin1(i)-upper[i]),abs(f.origin0(i)-m[i]+upper[i])));
            errHeat=max(errHeat,abs(f.enthalpy(i)-heat[i]-60000*m[i]));
        }
        errHeat=max(errHeat,max(abs(rig.body().exportedHeat()-source),abs(f.heat()-plate)));
        errMech=max(errMech,max(abs(loss-rig.linkLoss()),max(abs(f.dissipation()-flow),abs(f.lift()-work))));
        check(errMass<1e-18 && errHeat<1e-12 && errMech<1e-17 && errTemp<1e-10);
    }
    public static void main(String[] args){
        MemoryRig rig=new MemoryRig(3,true,true,1,16);
        rig.advance(180,55,0,0,1);
        HandoffCheck test=new HandoffCheck();
        for(int k=0;k<40;k++){
            if(k==18)rig=MemoryRig.restore(rig.checkpoint());
            test.advance(rig,k<22?55:15,k<32?2.5e-5:0);
        }
        var f=rig.film();
        check(f.origin0()>0 && f.origin1()>0 && f.mass(130)>0 && test.flow>0 && test.loss>0);
        System.out.printf(Locale.ROOT,"PASS handoff 3^3 -> 16^2, lower %.10g upper %.10g kg, source %.10g J%n"+
            "Max discrepancies mass %.5g kg heat %.5g J work %.5g J donor temperature %.5g K%n",
            f.origin0(),f.origin1(),test.source,test.errMass,test.errHeat,test.errMech,test.errTemp);
    }
}
