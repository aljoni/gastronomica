package org.gastronomica.research;
import org.gastronomica.*;
import java.util.List;
import static java.lang.Math.*;

/** A synthetic pressure filter with two elastic receivers. SI except temperature in Celsius. */
public final class Expression {
    static final double RHO=900, AREA=4e-4, INITIAL=.0072, ACCESS=3e-5, LINK=2e-10;
    static final MeltSpectrum LAW=new MeltSpectrum(List.of(
        new LipidHeating.Knot(10,1,0),new LipidHeating.Knot(30,.5,25000),
        new LipidHeating.Knot(50,.1,45000)),2000,MeltSpectrum.Cooling.REJECT);
    static final class Cup {
        double a,b,h;
        double v(){return (a+b)/RHO;}
        void add(double x,double y,double heat){
            a+=x;b+=y;h+=heat;
            if(!(min(a,b)>=0 && h>=0 && Double.isFinite(a+b+h)))throw new ArithmeticException("Receiver");
        }
    }
    final Cup one=new Cup(),two=new Cup();
    MeltSpectrum.State sample;
    double input,work,loss;
    final double startJ,stiff;
    Expression(double c,double stiffness){
        sample=LAW.start(INITIAL,c); startJ=sample.enthalpyJ();stiff=stiffness;
        if(!(stiff>=0 && Double.isFinite(stiff)))throw new IllegalArgumentException();
    }
    double length(){return sample.kg()/(RHO*AREA);}
    double energyError(){
        return sample.enthalpyJ()+one.h+two.h-startJ-input+
            .5*stiff*(one.v()*one.v()+two.v()*two.v())+loss-work;
    }
    void step(double dt,double jacketC,double pa,boolean varies){
        if(!(dt>0 && dt<=1 && jacketC>=sample.temperatureC() && jacketC<=50 && pa>=0 && pa<=2000))
            throw new IllegalArgumentException("Outside heating protocol");
        double q=dt*280*.08*(varies?length():.02)*(jacketC-sample.temperatureC());
        var s=sample.supply(q);
        if(s.temperatureC()>jacketC)throw new ArithmeticException("Time step overshoots bath");
        double p=stiff*one.v();
        double f=-expm1(-dt*ACCESS*max(0,pa-p));
        var out=s.draw(0,f,f);
        double da=out.residual().removedKg(1)-s.removedKg(1);
        double db=out.residual().removedKg(2)-s.removedKg(2);
        double dv=out.kg()/RHO;
        if(dv>0 && p+stiff*dv>pa)throw new ArithmeticException("Resolve pressure crossover");
        double charge=(pa-p-.5*stiff*dv)*dv;
        // Exact exchange of two linear elastic reservoirs. Flow is one-way for this protocol.
        double start=one.v()+dv-two.v();
        if(start<0)throw new ArithmeticException("Reversed collector gradient");
        double share=start==0?0:.5*start*(-expm1(-2*stiff*LINK*dt))/(one.v()+dv);
        if(!(share>=0 && share<=.5))throw new ArithmeticException("Exchange");
        one.add(da,db,out.enthalpyJ());
        double moved=one.v()*share;
        double x=one.a*share,y=one.b*share,h=one.h*share;
        one.add(-x,-y,-h);two.add(x,y,h);
        sample=out.residual();input+=q;work+=pa*dv;loss+=charge+stiff*moved*(start-moved);
        if(!(abs(sample.kg()+RHO*(one.v()+two.v())-INITIAL)<1e-12 &&
            abs(sample.removedKg(1)-one.a-two.a)<1e-12 && abs(sample.removedKg(2)-one.b-two.b)<1e-12 &&
            abs(energyError())<1e-8 && sample.crystallineKg()>=0 && sample.liquidKg()>=0))
            throw new ArithmeticException("Broken ledger");
    }
    static void require(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        var test=new Expression(30,0);
        for(int i=0;i<120;i++)test.step(1,30,1000,true);
        require(abs(test.sample.liquidKg()-.0036*exp(-3.6))<1e-15);
        var cold=new Expression(10,1e8);cold.step(.2,10,2000,true);
        require(cold.one.v()==0 && cold.two.v()==0);
        try{cold.step(.01,9,100,true);throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("protocol,steps_s,t_s,temperature_C,length_m,crystal_kg,retained_liquid_kg,cup1_kg,cup2_kg,cup2_late_kg,input_J,work_J,dissipated_J,balance_J");
        for(String protocol:List.of("closed","fixed-area","changing","unload")){
            double prev=Double.NaN,err=Double.POSITIVE_INFINITY;
            for(int n:new int[]{2,4,8,16,32,64}){
                var z=new Expression(10,3e8);
                for(int i=0;i<=120*n;i++){
                    if(i%n==0)System.out.println(protocol+","+n+","+(i/n)+","+z.sample.temperatureC()+","+z.length()+","+
                        z.sample.crystallineKg()+","+z.sample.liquidKg()+","+RHO*z.one.v()+","+RHO*z.two.v()+","+z.two.b+","+
                        z.input+","+z.work+","+z.loss+","+z.energyError());
                    if(i<120*n)z.step(1./n,48,protocol.equals("closed")||protocol.equals("unload")&&i>=60*n?0:1200,!protocol.equals("fixed-area"));
                }
                if(protocol.equals("closed"))require(z.one.v()==0 && z.two.v()==0);
                else require(z.two.a>0 && z.one.a>0);
                double t=z.sample.temperatureC();
                if(Double.isFinite(prev)){require(abs(t-prev)<err);err=abs(t-prev);}
                prev=t;
            }
        }
    }
}
