package org.gastronomica;

import static org.gastronomica.BowlMotion.*;
import static org.gastronomica.Component.*;
import static java.lang.StrictMath.*;

/** Contact coupling of persistent through-depth porous parcels to any HeatedShell.
 * The mechanical IDs and thermochemical histories are never re-sorted.
 */
final class ShellLoad {
    static final Boundary AIR=Boundary.air(22,12,.90,.008,1200);
    static final Pose REST=new Pose(0,0,0);
    static final class Piece {
        final Body body;
        final PorousFood food;
        double contactSeconds,airSeconds,carriedSeconds,heatJ;
        Piece(Body body,PorousFood food) {
            this.body=body; this.food=food;
            if(food.grid.kind()!=Geometry.Kind.SLAB || food.totals.seconds!=0 ||
                abs(food.totals.initialKg-body.mass)>1e-12 ||
                abs(food.grid.scale()-PI*body.r*body.r)>1e-12 ||
                abs(food.grid.lengthM()-2*body.d)>1e-12)throw new IllegalArgumentException("Inconsistent load");
        }
        double mean(){
            double sum=0;
            for(Batch b:food.cells)sum+=b.massKg()*b.temperatureC;
            return sum/body.mass;
        }
    }
    final Piece[] pieces;
    final BowlMotion motion;
    private static final int N=13;
    private final int[] tiles=new int[N];
    private final double[] h=new double[N];
    private final double[] u=new double[N],v=new double[N];
    ShellLoad(HeatedShell surface,Piece[] pieces,double friction){
        this.pieces=pieces.clone();
        Body[] bodies=new Body[pieces.length];
        for(int j=0;j<pieces.length;j++){
            bodies[j]=pieces[j].body;
            for(int k=0;k<j;k++)if(pieces[k].food==pieces[j].food)throw new IllegalArgumentException("shared state");
        }
        motion=new BowlMotion(surface.radius,surface.height,bodies,REST,friction);
        for(int k=1;k<N;k++){
            double r=k<=4?.44:.83, a=k<=4?k*PI/2:k*PI/4+PI/8;
            u[k]=r*cos(a); v[k]=r*sin(a);
        }
    }
    void move(double dt,Pose pose,Blade blade){
        motion.step(dt,pose,blade);
        for(Piece p:pieces){
            if(p.body.contact)p.contactSeconds+=dt;
            if(p.body.carried)p.carriedSeconds+=dt;
            if(p.body.airborne)p.airSeconds+=dt;
        }
    }
    void exchange(HeatedShell s,double dt){
        for(Piece p:pieces){
            Body b=p.body;
            PorousFood food=p.food;
            var a=food.totals;
            double sumH=0,sumHT=0;
            Boundary bottom=AIR;
            if(b.contact){
                // A disk projected onto the local horizontal coordinates, contracting
                // along the steepest slope. No lateral conduction inside this face.
                double r=hypot(b.x,b.z), c=r==0?1:b.x/r,d=r==0?0:b.z/r;
                double width=b.r/s.metric(r);
                for(int k=0;k<N;k++){
                    int i=s.tile(b.x+width*u[k]*c-b.r*v[k]*d,b.z+width*u[k]*d+b.r*v[k]*c);
                    tiles[k]=i;
                    sumH+=h[k]=s.filmH(i); sumHT+=h[k]*s.t[i];
                }
                bottom=Boundary.contact(sumHT/sumH,sumH/N);
            }
            double before=b.flipped?a.highHeat:a.lowHeat;
            new PorousSolver(food,b.flipped?AIR:bottom,b.flipped?bottom:AIR,false,false).step(dt);
            a.seconds+=dt;
            b.mass=0;
            for(Batch cell:food.cells){cell.seconds+=dt; b.mass+=cell.massKg();}
            if(b.contact){
                double heat=(b.flipped?a.highHeat:a.lowHeat)-before;
                p.heatJ+=heat;
                // Recover the implicit mean interface temperature and apportion the
                // actual integrated heat. The last sample closes the roundoff remainder.
                double trace=(sumHT-heat*N/(dt*food.grid.scale()))/sumH;
                double used=0;
                for(int k=0;k<N;k++){
                    int i=tiles[k];
                    double q=k==N-1?heat-used:dt*food.grid.scale()/N*h[k]*(s.t[i]-trace);
                    used+=q;s.take[i]+=q;
                }
            }
        }
    }
    static double brown(Batch b){
        return -expm1(-(250*b.kg(MAILLARD)+35*b.kg(CARAMEL))/b.massKg());
    }
}
