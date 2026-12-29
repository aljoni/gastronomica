package org.gastronomica.research;

import static org.gastronomica.Clearance.*;
import static java.lang.Math.*;
import java.util.Locale;

/** Analytical, dimensional and refusal tests. No graphics or measurement data. */
public final class GapChecks {
    static void near(double a,double b,double tol){
        if(!(abs(a-b)<=tol))throw new AssertionError(a+" vs "+b+" tol "+tol);
    }
    static void reject(Runnable r){
        try{r.run();}catch(IllegalArgumentException good){return;}
        throw new AssertionError("Expected refusal");
    }
    static Drive d(double west,double east,double u,Double v){
        return new Drive(west,east,0,u,0,20,v);
    }
    static void ledger(State a,State s){
        Budget b=s.sums();
        near(s.kg()-a.kg(),b.incoming()-b.expelled(),2e-14);
        near(s.total(0)-a.total(0),b.seedNet(),2e-14);
        near(s.total(1),b.westNet(),2e-14);
        near(s.total(2),b.eastNet(),2e-14);
        near(s.thermal()-a.thermal(),b.advected()+b.heating()+b.loss(),1e-8);
        near(s.spring()-a.spring()+b.loss(),b.ports()+b.gravity()+b.shear()+b.normal(),1e-12);
    }
    public static void main(String[] args){
        Locale.setDefault(Locale.ROOT);
        double h=.0001,mu=.02, v=-.00001;
        for(int n:new int[]{4,8,16,32,64,128,256}){
            Rig r=new Rig(n,h,0,mu,0);
            State a=prime(r,0);
            Field p=inspect(r,a,d(100,0,0,0.0));
            Field mirror=inspect(r,a,d(0,100,0,0.0));
            Field sq=inspect(r,prime(r,h),d(0,0,0,v));
            double exact=-W*mu*v*pow(L/(2*h),3);
            near(sq.force()/exact-1,2./(n*n),1e-12);
            near(p.flux()[0],100*h*h*h/(12*mu*L),1e-20);
            for(int i=0;i<n;i++){
                near(p.pressure()[i],100*(1-(i+.5)/n),1e-9);
                near(p.pressure()[i],mirror.pressure()[n-1-i],1e-9);
            }
            Field b=inspect(r,a,d(0,0,.005,0.0));
            near(b.flux()[0],.005*h/2,1e-18);
            near(b.force(),0,1e-12);
            near(b.shearW(),mu*.005*.005*AREA/h,1e-14);
            Field g=inspect(r,a,new Drive(0,RHO*G*.5*L,30,0,0,20,0.0));
            near(g.flux()[0],0,1e-17);
            Field rest=inspect(r,a,d(0,0,0,null));
            near(rest.reaction(),MASS*G,1e-12);
            Field half=inspect(r,a,d(MASS*G/AREA,0,0,null));
            near(half.reaction(),MASS*G*.5,1e-12);
            Rig taper=new Rig(n,h,h,mu,0);
            double wedge=inspect(taper,prime(taper,0),d(100,0,0,0.0)).flux()[0];
            double wref=100*h*h*h/(12*mu*L*.375);
            near(wedge/wref,1,1./(n*n));
            System.out.printf("%d %.12g %.12g%n",n,sq.force()/exact-1,1-wedge/wref);
            State t=prime(r,h);
            for(int j=0;j<400;j++)t=advance(r,t,d(80,50,.001,j<200?v:-v),.001);
            ledger(prime(r,h),t);
            near(t.lift(),h,1e-14);
        }
        Rig r=new Rig(40,h,0,mu,0);
        State s=prime(r,0);
        reject(()->new Rig(8,0,0,mu,0));
        reject(()->advance(r,s,d(0,0,0,-1e-6),.001));
        reject(()->advance(r,s,d(1500,0,0,0.0),3));
        reject(()->d(Double.NaN,0,0,null));
        reject(()->inspect(new Rig(40,30e-6,0,.1,0),prime(new Rig(40,30e-6,0,.1,0),0),d(0,0,0,.0001)));
        reject(()->advance(r,advance(r,s,d(0,0,0,null),.001),d(0,0,0,null),Double.MIN_VALUE));
        reject(()->advance(r,prime(r,.00024),d(0,0,0,null),2));
        State x=s;
        for(int j=0;j<4000;j++){
            x=advance(r,x,d(j<1500?520:0,0,0,null),.005);
            if(j==1499 && x.lift()<=0)throw new AssertionError("Lift");
        }
        ledger(s,x);
        near(x.lift(),0,0);
        near(inspect(r,x,d(0,0,0,null)).force(),0,1e-10);
        System.out.println("PASS squeeze, wedge, ports, shear, tilt, stops, three origins, energy and refusals");
    }
}
