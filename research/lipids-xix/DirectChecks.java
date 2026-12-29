package org.gastronomica.research;

import java.util.Arrays;
import java.util.Locale;
import org.gastronomica.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.research.Hob.*;

/** Independent projection checks and direct-floor sensitivity controls. JDK 21. */
public final class DirectChecks {
    private DirectChecks() {}
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    private static void reject(Runnable f){
        try{f.run();}catch(IllegalArgumentException refused){return;}
        throw new AssertionError("Missing refusal");
    }
    private static double dot(double[] a,double[] b){
        double s=0;for(int i=0;i<a.length;i++)s+=a[i]*b[i];return s;
    }

    // Independent geometry: clip a quadrant by subtracting nonoverlapping
    // circular segments. Work in cell widths, use inclusion-exclusion for a cell.
    private static double cap(double x,double r){
        return x>=r?0:.5*(r*r*acos(x/r)-x*sqrt((r-x)*(r+x)));
    }
    private static double box(int a,int b,double r){
        if(a*b==0)return 0;
        if(r*r>=a*a+b*b)return a*b;
        return PI*r*r*.25-cap(a,r)-cap(b,r);
    }
    private static double fraction(int x,int y,double r){
        if(r<=hypot(x,y))return 0;
        if(r>=hypot(x+1,y+1))return 1;
        return box(x+1,y+1,r)-box(x+1,y,r)-box(x,y+1,r)+box(x,y,r);
    }
    private static double[][] overlap(int m,int rings){
        double[][] weights=new double[m*m][rings];
        for(int k=0;k<m*m;k++){
            int x=max(k%m-m/2,m/2-1-k%m),y=max(k/m-m/2,m/2-1-k/m);
            double prev=0;
            for(int i=0;i<rings;i++){
                double curr=fraction(x,y,((i+1.)*5*m)/(3*rings));
                check(curr>=prev && curr<=1,"Monotonic overlap");
                weights[k][i]=curr-prev;prev=curr;
            }
            check(prev==1,"Missing area");
        }
        return weights;
    }
    private static void verify(){
        double maxArea=0,maxT=0,maxW=0,maxBilinear=0;
        for(int n:new int[]{2,17,32,64,128,257}){
            PanPatch map=PanPatch.of(n);
            double[][] w=overlap(30,n);
            double[] c=new double[n],debit=new double[900],expected=new double[n];
            for(int i=0;i<n;i++)c[i]=30+15*sin(i);
            double[] tile=map.read(c);
            for(int k=0;k<900;k++){
                maxT=max(maxT,abs(dot(w[k],c)-tile[k]));
                debit[k]=cos(k);
                for(int i=0;i<n;i++)expected[i]+=w[k][i]*debit[k]*4;
            }
            double[] actual=map.watts(debit,.25);
            for(int i=0;i<n;i++)maxW=max(maxW,abs(actual[i]-expected[i]));
            maxBilinear=max(maxBilinear,abs(dot(c,actual)-4*dot(tile,debit)));
            Arrays.fill(debit,.002*.002);
            double covered=0;
            actual=map.watts(debit,1);
            for(int i=0;i<n;i++){
                covered+=actual[i];
                double exact=4*box(15,15,50.*(i+1)/n)*.002*.002;
                maxArea=max(maxArea,abs(covered-exact));
            }
            Arrays.fill(debit,0);debit[9]=1;debit[20]=-1;
            for(double x:map.watts(debit,1))check(x==0,"Broken mirror symmetry");
        }
        System.err.printf(Locale.ROOT,"max |area| %.5g m2, |temperature| %.5g K, |power| %.5g W, |transpose| %.5g W K%n",
                maxArea,maxT,maxW,maxBilinear);
        check(maxArea<1e-14 && maxT<1e-9 && maxW<1e-9 && maxBilinear<1e-9,"Projection");
        State x=new State(example("Direct"));
        byte[] b=x.bytes();double[] t=x.patchMap.read(x.pan.base());
        reject(()->x.rig.floorStep(.2501,t,0));
        reject(()->x.rig.floorStep(.25,t,.000101));
        t[899]=Double.NaN;reject(()->x.rig.floorStep(.25,t,0));
        t[899]=55.01;reject(()->x.rig.floorStep(.25,t,0));
        reject(()->x.rig.floorStep(.25,new double[899],0));
        reject(()->x.patchMap.watts(new double[900],0));
        check(Arrays.equals(x.bytes(),b),"Refusal changed state");
    }
    // Comparison only. The first alternative merges the patch to a uniform disk
    // on both sides of the exchange. The second varies the receiving grid alone.
    private static void alternate(State s,boolean disk,double[][] w){
        Plan p=s.p;Drive d=p.at(s.tick);
        double dt=1./p.steps();
        double[] tile=new double[w.length];
        for(int j=0;j<p.steps();j++){
            double[] c=s.pan.base();
            if(disk)Arrays.fill(tile,s.pan.average(PATCH));
            else for(int i=0;i<tile.length;i++)tile[i]=dot(w[i],c);
            double[] q=s.rig.floorStep(dt,tile,IslandRig.ACCESS*p.rate());
            if(disk)s.pan.step(dt,d.watts(),d.ring(),22,PATCH,Arrays.stream(q).sum()/dt);
            else {
                double[] out=new double[c.length];
                for(int k=0;k<q.length;k++)if(q[k]!=0)
                    for(int i=0;i<c.length;i++)out[i]+=w[k][i]*q[k]/dt;
                s.pan.exchange(dt,d.watts(),d.ring(),22,out);
            }
            for(double t:s.pan.base())check(t>=10 && t<=55,"Drive domain");
        }
        s.tick++;s.audit();
    }
    private static State run(String id,int n,int m,int r,int hz,double rate){
        boolean disk=id.equals("Disk");
        Plan a=example(rate==0?"Closed":"Direct");
        Plan p=new Plan(a.kind(),r,n,hz,a.initial(),a.sample(),a.ml(),a.a(),a.b(),a.c(),a.contact(),
                a.latent(),rate,a.stages());
        State s=new State(p);
        double[][] w=overlap(m,r);
        if(m!=30)s.rig=new IslandRig(n,m,true,true,false,1,false);
        double maxJ=0,maxKg=0,maxEdgeKg=0,maxDiff=0;
        int firstEdge=-1;
        while(s.tick<p.end()){
            if(disk || m!=30)alternate(s,disk,w);
            else s.advance();
            var rig=s.rig;var film=rig.film();var body=rig.body();
            double edge=0,peak=0;
            for(int i=0;i<m*m;i++){
                if(i<m || i>=m*m-m || i%m==0 || i%m==m-1)edge+=film.mass(i);
                peak=max(peak,film.height(i));
            }
            if(edge>0 && firstEdge<0)firstEdge=s.tick;
            maxEdgeKg=max(maxEdgeKg,edge);
            maxJ=max(maxJ,max(abs(s.residual()),abs(s.pan.transferJ()-body.heat()-film.heat())));
            maxKg=max(maxKg,max(abs(rig.massError()),max(abs(rig.originError(0)),abs(rig.originError(1)))));
            for(int i=1;i<4;i++)maxDiff=max(maxDiff,abs(rig.sideKg(i)-rig.sideKg(0)));
            check(maxJ<1e-6 && maxKg<1e-12 && rig.plateJ()==0,"Direct balance");
            if(s.tick==180 || s.tick==360){
                var line=new StringBuilder(id+","+s.tick+","+n+","+m+","+r+","+hz+","+rate+","+firstEdge);
                for(double val:new double[]{rig.firstRelease(),s.pan.at(0),s.mean(),s.index(),s.height()*1000,
                    body.contact()*1e6,body.mass()*1000,s.filmMl(),peak*1000,film.mass()*1000,
                    film.origin0()*1000,film.liquidMass()*1000,s.pan.transferJ(),body.heat(),film.heat(),
                    body.exportedHeat(),film.enthalpy(),maxEdgeKg,maxDiff,maxJ,maxKg})
                    line.append(',').append(String.format(Locale.ROOT,"%.12g",val));
                System.out.println(line);
                if(s.tick==180 && id.equals("Direct")){
                    byte[] b=s.bytes();State copy=State.restore(p,b);
                    for(int i=0;i<5;i++){copy.advance();s.advance();}
                    check(Arrays.equals(copy.bytes(),s.bytes()),"Restart divergence");
                    s=State.restore(p,b);
                }
            }
        }
        return s;
    }
    public static void main(String[] args){
        verify();
        System.out.println("trial,s,bodyN,filmN,rings,Hz,accessFactor,firstEdge_s,onset_s,central_C,bodyMean_C,bodyIndex,maxZ_mm,contact_mm2,body_g,film_mL,peakFilm_mm,film_g,origin0_g,liquid_g,fromPan_J,toBody_J,toFilm_J,exported_J,filmEnthalpy_J,maxEdge_kg,maxSideDelta_kg,maxBalance_J,maxLedger_kg");
        State direct=run("Direct",4,30,64,4,1);
        check(direct.filmMl()>0 && direct.filmMl()<1.6,"Partial delivery");
        check(run("Closed",4,30,64,4,0).filmMl()==0,"Sealed");
        run("High",4,30,64,4,4);
        run("Disk",4,30,64,4,1);
        run("Body3",3,30,64,4,1);
        run("Body5",5,30,64,4,1);
        run("Ring32",4,30,32,4,1);
        run("Ring128",4,30,128,4,1);
        run("Film24",4,24,64,4,1);
        run("Film36",4,36,64,4,1);
        run("Time8",4,30,64,8,1);
        run("Time16",4,30,64,16,1);
    }
}
