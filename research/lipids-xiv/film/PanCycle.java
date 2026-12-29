package org.gastronomica.research;

import java.util.Arrays;
import java.util.Locale;
import org.gastronomica.PanFilm;
import static java.lang.Math.*;

/** Rotation and cooling study. All fields, dimensions and plate schedules are synthetic. */
public final class PanCycle {
    private PanCycle(){}
    private static final int QUAD=640;
    private static final double R=.005,H=.0005;
    private static final double TILT=.8;
    private static void require(boolean ok){if(!ok)throw new AssertionError();}
    private static PanFilm initial(int m){
        require(QUAD%m==0);
        var f=new PanFilm(m,true,false);
        double[] inner=new double[m*m],outer=new double[m*m];
        double d=.04/QUAD;
        for(int i=0;i<QUAD;i++)for(int j=0;j<QUAD;j++){
            double x=(i+.5)*d-.02,y=(j+.5)*d-.02;
            double r=(x*x+y*y)/(R*R);
            if(r>=1)continue;
            double[] label=r<.25?inner:outer;
            label[i*m/QUAD+m*(j*m/QUAD)]+=900*d*d*H*(1-r);
        }
        for(int i=0;i<m*m;i++)f.add(i,inner[i],outer[i],90000*(inner[i]+outer[i]));
        require(abs(f.mass()/(.5*900*PI*R*R*H)-1)<.00001);
        return f;
    }
    private static double project(PanFilm f,double x,double y){
        double sum=0;
        for(int i=0;i<f.nx()*f.nx();i++)
            sum+=f.mass(i)*((f.x(i)-.04)*x+(f.y(i)-.01)*y);
        return sum*1000/f.mass();
    }
    private static double[] totals(PanFilm f){
        return new double[]{f.origin0(),f.origin1(),f.enthalpy()-f.heat(),f.gravity()+f.dissipation()-f.tiltWork()};
    }
    private static void audit(double[] a,PanFilm f){
        var b=totals(f);
        for(int k=0;k<a.length;k++)require(abs(b[k]-a[k])<(k==2?1e-10:1e-15));
    }
    private static double compare(PanFilm p,PanFilm q,int field){
        int m=p.nx(),n=q.nx();
        require(n%m==0);
        double[] data=new double[m*m];
        for(int j=0;j<n*n;j++){
            int i=j%n*m/n+m*(j/n*m/n);
            data[i]+=value(q,j,field);
        }
        double err=0,scale=0;
        for(int i=0;i<m*m;i++){
            err+=abs(data[i]-value(p,i,field));scale+=abs(data[i]);
        }
        return scale==0?Double.NaN:err/scale;
    }
    private static double value(PanFilm p,int i,int field){
        return switch(field){
            case 0 -> p.mass(i);
            case 1 -> p.origin0(i);
            case 2 -> p.origin1(i);
            case 3 -> p.liquidMass(i);
            default -> p.enthalpy(i);
        };
    }
    private static void advance(PanFilm p,PanFilm q,double bath,int steps,double split){
        for(int i=0;i<steps;i++){
            p.step(split,bath);
            q.step(split,bath);
        }
    }
    private static double[] masses(PanFilm p){
        double[] a=new double[p.nx()*p.nx()];
        for(int i=0;i<a.length;i++)a[i]=p.mass(i);
        return a;
    }
    private static byte[][] run(int m,double dt,byte[][] ref){
        long start=System.nanoTime();
        PanFilm p=initial(m),q=initial(m);
        double u=sqrt(.5),k=TILT*u;
        var a=totals(p);
        p.orient(TILT,0);q.orient(k,k);
        double[] ts={16,28,64,72,96},baths={30,10,10,10,40};
        byte[][] states=new byte[ts.length][];
        double[] fixedP={},fixedQ={};
        for(int j=0;j<ts.length;j++){
            double t=ts[j];
            advance(p,q,baths[j],(int)((t-p.time())/dt),dt);
            require(p.time()==t&&q.time()==t);
            if(dt<=.015625)require(p.steps()==t/dt && q.steps()==t/dt);
            audit(a,p);audit(a,q);
            if(t==64){
                require(p.liquidMass()==0 && q.liquidMass()==0);
                fixedP=masses(p);fixedQ=masses(q);
                p.orient(-TILT,0);q.orient(-k,-k);
            }
            if(t==72){
                require(Arrays.equals(fixedP,masses(p)) && Arrays.equals(fixedQ,masses(q)));
            }
            if(t==96)require(p.liquidMass()==p.mass() && q.liquidMass()==q.mass());
            states[j]=p.checkpoint();
            double area=0,peak=0;
            for(int i=0;i<m*m;i++){
                if(p.height(i)>=1e-5)area+=p.dx()*p.dx();
                peak=max(peak,p.height(i));
            }
            System.out.printf(Locale.ROOT,"fields,%d,%.6g,%.0f,%d,%.8g,%.8g,%.8g,%.8g,%.8g,%.8g,%.8g",
                m,dt,t,p.steps(),p.liquidMass()/p.mass(),p.heat(),area*1e6,peak*1e6,project(p,1,0),
                project(q,u,u),project(q,u,u)-project(p,1,0));
            if(ref!=null){
                PanFilm z=PanFilm.restore(ref[j]);
                for(int i=0;i<5;i++)System.out.printf(Locale.ROOT,",%.7g",compare(p,z,i));
            }else System.out.print(",na,na,na,na,na");
            System.out.println();
        }
        System.out.printf(Locale.ROOT,"case_seconds,%d,%.6g,%.5f%n",m,dt,(System.nanoTime()-start)*1e-9);
        return states;
    }
    public static void main(String[] args){
        System.out.println("case,n,split_s,t_s,steps,mobile_share,heat_J,area10_mm2,peak_um,x_mm,diagonal_mm,difference_mm,L1_mass,L1_origin0,L1_origin1,L1_liquid,L1_enthalpy");
        var ref=run(160,.015625,null);
        run(80,.015625,ref);
        var refTime=run(40,.015625,ref);
        run(20,.015625,ref);
        for(double dt:new double[]{.5,.125,.03125})run(40,dt,refTime);
    }
}
