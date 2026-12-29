package org.gastronomica.research;

import java.util.Locale;
import static org.gastronomica.Clearance.*;
import static org.gastronomica.research.GapChecks.near;
import static java.lang.Math.*;

/**
 * Two exposed ideal standpipes exchange fluid through a fixed flooded section.
 * Atmospheric surfaces. No entry loss. The left feed never reverses. The right
 * header stores effluent energy and origins separately, with no return flow.
 */
public final class Headers {
    static final double TANK=25e-6, LEFT=.040, RIGHT=.010;
    static final double H=.0002, MU=.02, B=RHO*G;
    static double potential(double l,double r){return .5*B*TANK*(l*l+r*r);}
    public static void main(String[] args) {
        System.out.println("dt_s,restricted_length_m,delta_error_m,in_mg,out_mg,old_liquid_right_mg,lift_constraint_N,loss_J,pipe_loss_J,energy_error_J");
        for(double extension:new double[]{0,L,3*L}){
            double conductance=W*pow(H,3)/(12*MU*(L+extension));
            double lambda=2*B*conductance/TANK;
            for(int sub:new int[]{50,100,200,400}){
                double dt=1./sub;
                Rig r=new Rig(32,H,0,MU,0);
                State first=prime(r,0),s=first;
                double l=LEFT,u=RIGHT,lost=0;
                for(int k=0;k<40*sub;k++){
                    // Solve midpoint volume constraint before using the two pressure ports.
                    double predicted=conductance*B*(l-u)/(1+.5*dt*lambda);
                    double series=predicted*12*MU*extension/(W*pow(H,3));
                    Drive d=new Drive(B*(l-.5*dt*predicted/TANK)-series,B*(u+.5*dt*predicted/TANK),0,0,0,20,0.);
                    double flow=inspect(r,s,d).flux()[0]*W;
                    if(flow<0)throw new AssertionError("Reverse flow needs a mixed return boundary");
                    near(flow,predicted,1e-19);
                    s=advance(r,s,d,dt);
                    l-=dt*flow/TANK;u+=dt*flow/TANK;
                    lost+=series*flow*dt;
                }
                Budget b=s.sums();
                double dm=(LEFT-l)*RHO*TANK;
                double gain=(u-RIGHT)*RHO*TANK;
                near(dm,b.incoming(),1e-14);near(gain,b.expelled(),1e-14);
                double old=-b.seedNet(),other=dm-s.total(1);
                if(old<0||other<0||s.total(2)!=0)throw new AssertionError("Invalid delivery");
                near(old+other,gain,1e-14);
                double column=potential(LEFT,RIGHT)-potential(l,u);
                near(column,b.loss()+lost,1e-13);
                double rightGain=dm*CP*FEED-b.advected();
                double err=s.thermal()-first.thermal()+rightGain-dm*CP*FEED-b.heating()+lost-column;
                near(err,0,1e-9);
                double exact=(LEFT-RIGHT)*exp(-lambda*40);
                double force=MASS*G-AREA*.5*(B*(l+u)-conductance*B*(l-u)*12*MU*extension/(W*pow(H,3)));
                System.out.printf(Locale.ROOT,"%.8g,%.8g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g%n",
                        dt,extension,l-u-exact,dm*1e6,gain*1e6,old*1e6,force,b.loss(),lost,err);
            }
        }
    }
}
