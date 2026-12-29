package org.gastronomica;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import static java.lang.Math.*;

/**
 * Synthetic, guided outlet on a rectangular 80 x 40 mm plate. The contact and
 * film exchange energy with the same lumped plate. No pore-pressure field.
 * All coordinates referenced to the initial lower west corner. SI except °C.
 */
public final class PanRig {
    public enum Gate { CLOSED, SLOT, SKIN, OPEN, LIMITED }
    public static final double CAP=12, HEATER=.6, AIR=.02, ACCESS=2.5e-5;
    private static final int MAGIC=0x50523102, HEADER=4*4+5*8;
    private PanBody solid;
    private PanFilm film;
    private final boolean compensate;
    private double plate=15, heater, air, other, loss;

    public PanRig(int n,int m,boolean evolve,boolean freeze,boolean obstacle,double step,boolean compensate){
        this(new PanBody(n,9.81,step,PanBody.DRAG,evolve,true),new PanFilm(m,freeze,obstacle),compensate);
    }
    private PanRig(PanBody s,PanFilm f,boolean compensate){
        solid=s; film=f; this.compensate=compensate;
    }
    /** Inspect only. Change the physical state via advance. */
    public PanBody body(){return solid;}
    public PanFilm film(){return film;}
    public boolean compensated(){return compensate;}
    public double time(){return solid.time();}
    public double plateC(){return plate;}
    public double plateJ(){return (plate-15)*CAP;}
    public double heaterJ(){return heater;}
    public double compensationJ(){return other;}
    public double airJ(){return air;}
    public double heat(){return heater+air+other;}
    public double tiltWork(){return solid.tiltWork()+film.tiltWork();}
    public double linkLoss(){return loss;}
    public double massError(){return film.mass()-solid.exportedKg();}
    public double originError(int source){
        int n=solid.resolution();
        double q=0;
        double[] w=solid.withdrawal();
        for(int i=0;i<w.length;i++){
            double lower=min(1,max(0,.5*n-i/(n*n)));
            q+=w[i]*(source==0?lower:1-lower);
        }
        return (source==0?film.origin0():film.origin1())-q*solid.activeKg();
    }
    public double residual(){
        return solid.thermal()+solid.elastic()+solid.gravityChange()+solid.dragLoss()+
            film.enthalpy()+film.gravity()+film.dissipation()+loss+plateJ()-solid.work()-heat()-tiltWork();
    }
    public void audit(){
        if(!(plate>=10 && plate<=55 && abs(solid.residual())<1e-8 && loss>=0
           && abs(time()-film.time())<1e-8 && solid.ax()==film.ax() && solid.ay()==film.ay()
           && abs(massError())<1e-12 && abs(originError(0))<1e-12 && abs(originError(1))<1e-12
           && abs(plateJ()+solid.heat()+film.heat()-heat())<1e-8
           && abs(solid.exportedHeat()+film.heat()-film.enthalpy())<1e-8
           && abs(loss+film.lift()-solid.exportedPotential())<1e-10 && abs(residual())<1e-8))
            throw new ArithmeticException("Shared plate inventory, clock or energy mismatch");
    }

    // Vertical guide on +x fixes the transverse y coordinate. Material rows
    // 0..n-1 can deliver only to overlapping east neighbours, with no routing
    // along y or teleportation into the interior. The guide carries no storage.
    // Exact integer endpoints in units of EDGE/(8*n*m). Tangent rows have
    // zero communication even when doubles would round them across a seam.
    static double share(int n,int m,int y,int row,boolean slot){
        long lo=8L*m*y, hi=lo+8L*m;
        if(slot){lo=max(lo,3L*n*m);hi=min(hi,5L*n*m);}
        long edge=(row-m/4)*16L*n;
        return max(0L,min(hi,edge+16L*n)-max(lo,edge))/(8.*m);
    }
    private void release(double dt,Gate gate,double rate){
        int n=solid.resolution(),m=film.nx();
        double l=film.dx();
        double[] amounts=new double[m];
        double from=0,before=film.lift();
        for(int z=0;z<n;z++)for(int y=0;y<n;y++){
            double route=1;
            for(int x=n-1;x>=0;x--){
                double width=gate==Gate.SKIN?(x==n-1?1:0):min(1,max(0,(x+1)-.75*n));
                if(width==0)break;
                int i=x+n*(y+n*z);
                double kg=solid.mobileKg(i);
                if(!(kg>0))break;
                if(gate==Gate.LIMITED)route=min(route,kg/solid.activeKg());
                double total=0, supply=solid.potential(i);
                // Each overlap contributes a parallel conductance. An unfilled
                // subcell share is well mixed with its complete source cell.
                for(int row=m/4;row<3*m/4;row++){
                    int k=row*m;
                    double overlap=share(n,m,y,row,gate==Gate.SLOT);
                    double drop=supply+film.ax()*film.x(k)+film.ay()*film.y(k)-film.az()*film.height(k);
                    double q=0;
                    if(overlap>0 && drop>0){
                        double f=-expm1(-rate*900*drop*dt*route*route);
                        double demand=kg*width*overlap*f;
                        // Bound filling by the remaining downhill head at the
                        // destination, including previous donors in this sweep.
                        q=min(demand,900*l*l*drop/film.az());
                    }
                    amounts[row]=q;total+=q;
                }
                if(total==0)continue;
                var part=solid.withdraw(i,total/kg);
                if(part.mass()==0)continue;
                double lower=min(1,max(0,.5*n-z));
                from+=part.gravitational();
                for(int row=m/4;row<3*m/4;row++){
                    if(amounts[row]==0)continue;
                    double r=amounts[row]/total, v=part.mass()*r;
                    int k=row*m;
                    if(!(v>0))throw new ArithmeticException("Unrepresentable interface parcel");
                    film.add(k,lower*v,(1-lower)*v,part.heat()*r);
                    if(film.az()*film.height(k)-film.ax()*film.x(k)-film.ay()*film.y(k)>supply+1e-13)
                        throw new ArithmeticException("Outlet backwater. Reduce split duration");
                }
            }
        }
        double fall=from-(film.lift()-before);
        if(!(fall>=0))throw new ArithmeticException("Unfunded discharge");
        loss+=fall;
    }

    /** One transaction. A turn is quasistatic work at fixed shape and mass. */
    public void advance(double seconds,double bath,double ax,double ay,Gate gate,double rate,double topPa,double split){
        if(!(seconds>0 && Double.isFinite(seconds) && bath>=10 && bath<=55 && gate!=null &&
                rate>=0 && rate<=.0001 && split>0 && split<=1 && seconds/split<Integer.MAX_VALUE))
            throw new IllegalArgumentException("Check time, plate or outlet settings");
        byte[] before=checkpoint();
        try{
            solid.orient(ax,ay);film.orient(ax,ay);
            int pieces=(int)ceil(seconds/split);
            double dt=seconds/pieces;
            for(int j=0;j<pieces;j++){
                double old=solid.heat(), start=film.heat();
                solid.advance(dt,plate,topPa);
                if(gate!=Gate.CLOSED && rate!=0)release(dt,gate,rate);
                film.step(dt,plate);
                double qS=solid.heat()-old,qL=film.heat()-start;
                double qH=dt*HEATER*(bath-plate),qA=dt*AIR*(15-plate),qX=compensate?qL:0;
                heater+=qH;air+=qA;other+=qX;
                plate+=(qH+qA+qX-qS-qL)/CAP;
                if(!(plate>=10 && plate<=55))throw new ArithmeticException("Plate outside working interval");
            }
            audit();
        }catch(RuntimeException ex){
            PanRig p=restore(before);
            solid=p.solid;film=p.film;plate=p.plate;heater=p.heater;air=p.air;other=p.other;loss=p.loss;
            throw ex;
        }
    }
    private static byte[] digest(byte[] data){
        try{
            var hash=MessageDigest.getInstance("SHA-256");
            hash.update(data,0,data.length-32);return hash.digest();
        }catch(NoSuchAlgorithmException ex){throw new AssertionError(ex);}
    }
    public byte[] checkpoint(){
        byte[] a=solid.checkpoint(),b=film.checkpoint();
        var buf=ByteBuffer.allocate(Math.addExact(HEADER+32,Math.addExact(a.length,b.length)));
        buf.putInt(MAGIC).putInt(compensate?1:0).putInt(a.length).putInt(b.length);
        buf.putDouble(plate).putDouble(heater).putDouble(air).putDouble(other).putDouble(loss);
        buf.put(a).put(b);buf.put(digest(buf.array()));return buf.array();
    }
    public static PanRig restore(byte[] data){
        int end=data.length-32;
        var buf=ByteBuffer.wrap(data);
        if(end<HEADER||buf.getInt()!=MAGIC||!MessageDigest.isEqual(digest(data),Arrays.copyOfRange(data,end,data.length)))
            throw new IllegalArgumentException("Damaged pan restart");
        int flag=buf.getInt(),a=buf.getInt(),b=buf.getInt();
        if(flag<0||flag>1||a<=0||b<=0||HEADER+(long)a+b!=end)throw new IllegalArgumentException("Pan restart length or flags");
        var s=PanBody.restore(Arrays.copyOfRange(data,HEADER,HEADER+a));
        var f=PanFilm.restore(Arrays.copyOfRange(data,HEADER+a,end));
        if(!s.rigCompatible())throw new IllegalArgumentException("Unmatched guided material");
        var result=new PanRig(s,f,flag==1);
        result.plate=buf.getDouble();result.heater=buf.getDouble();result.air=buf.getDouble();
        result.other=buf.getDouble();result.loss=buf.getDouble();
        if(flag==0 && result.other!=0)throw new IllegalArgumentException("Compensation inconsistent");
        result.audit();return result;
    }
}
