package org.gastronomica;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import static java.lang.Math.*;

/**
 * Synthetic square-dilation specimen with four accessible margins. The contact and
 * film exchange energy with the same conductive plate. No pore-pressure field.
 * All coordinates referenced to the initial lower west corner. SI except °C.
 */
public final class IslandRig {
    public enum Gate { CLOSED, EAST, OPEN, LIMITED }
    public static final double CAP=12, HEATER=.6, AIR=.02, ACCESS=2.5e-5;
    private static final int MAGIC=0x49535201, HEADER=4*4+10*8;
    private IslandBody solid;
    private IslandFilm film;
    private final boolean compensate;
    private double heater, air, other, loss, onset=-1, pinned;
    private double[] plate, flux, totals=new double[4];
    private record Path(int source,int destination,int face,double demand,double drop){}
    public double sideKg(int face){return totals[face];}
    public double firstRelease(){return onset;}
    public double pinnedSeconds(){return pinned;}
    public double rate(int i){return flux[i];}
    public double plate(int i){return plate[i];}

    public IslandRig(int n,int m,boolean evolve,boolean freeze,boolean obstacle,double step,boolean compensate){
        this(new IslandBody(n,9.81,step,IslandBody.DRAG,evolve,true),new IslandFilm(m,freeze,obstacle),compensate);
    }
    private IslandRig(IslandBody s,IslandFilm f,boolean compensate){
        solid=s; film=f; this.compensate=compensate;
        plate=new double[f.nx()*f.nx()];flux=new double[plate.length];
        Arrays.fill(plate,15);
    }
    /** Inspect only. Change the physical state via advance. */
    public IslandBody body(){return solid;}
    public IslandFilm film(){return film;}
    public boolean compensated(){return compensate;}
    public double time(){return solid.time();}
    public double plateC(){return 15+plateJ()/CAP;}
    public double plateJ(){double q=0;for(double t:plate)q+=t-15;return q*CAP/plate.length;}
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
            film.enthalpy()+film.gravity()+film.dissipation()+loss+plateJ()-solid.work()-heat()-tiltWork()-film.wallWork();
    }
    public void audit(){
        for(int i=0;i<plate.length;i++)
            if(!(plate[i]>=10 && plate[i]<=55 && flux[i]>=0 && Double.isFinite(flux[i])))
                throw new ArithmeticException("Invalid surface record");
        for(double x:totals)if(!(x>=0))throw new ArithmeticException("Side inventory");
        if(!(solid.low()==film.low() && pinned>=0 && pinned<=time()+1e-8 &&
            (film.mass()==0?onset==-1:onset>0&&onset<=time()) &&
            abs(Arrays.stream(totals).sum()-film.mass())<1e-12 &&
            abs(film.gravity()+film.dissipation()-film.tiltWork()-film.lift()-film.wallWork())<1e-10 && abs(solid.residual())<1e-8 && loss>=0
           && abs(time()-film.time())<1e-8 && solid.ax()==film.ax() && solid.ay()==film.ay()
           && abs(massError())<1e-12 && abs(originError(0))<1e-12 && abs(originError(1))<1e-12
           && abs(plateJ()+solid.heat()+film.heat()-heat())<1e-8
           && abs(solid.exportedHeat()+film.heat()-film.enthalpy())<1e-8
           && abs(loss+film.lift()-solid.exportedPotential())<1e-10 && abs(residual())<1e-8))
            throw new ArithmeticException("Shared plate inventory, clock or energy mismatch");
    }

    // j measured rightwards from the left edge of the plate. Compute in mesh units.
    private double overlap(int cell,int row){
        int m=film.nx(),n=solid.resolution();
        double radius=m/6.-film.low()/film.dx();
        int k=row-m/2;
        double d=2*radius/n;
        double left=(2*cell-n)*radius/n,right=(2*cell+2-n)*radius/n;
        return max(0,min(right,k+1)-max(left,k))/d;
    }

    // Each edge is sampled from the same snapshot. Joint backwater limits at each
    // destination precede a single withdrawal from each donor. No serial side priority.
    private void release(double dt,Gate gate,double rate){
        int n=solid.resolution(),m=film.nx(),r=film.ring();
        int count=n*n*n;
        var paths=new java.util.ArrayList<Path>();
        double[] cap=new double[m*m],sum=new double[m*m],take=new double[count];
        Arrays.fill(cap,Double.POSITIVE_INFINITY);
        for(int side=0;side<(gate==Gate.EAST?1:4);side++){
            boolean rowAxis=(side&1)==0,positive=side<2;
            int normal=positive?m/2+r:m/2-1-r;
            for(int z=0;z<n;z++)for(int j=0;j<n;j++){
                double path=1;
                for(int depth=0;depth*4<n;depth++){
                    int u=positive?n-1-depth:depth;
                    int i=(rowAxis?u+n*j:j+n*u)+n*n*z;
                    double kg=solid.mobileKg(i);
                    if(kg==0)break;
                    if(gate==Gate.LIMITED)path=min(path,kg/solid.activeKg());
                    double width=min(1,n*.25-depth);
                    for(int row=m/2-1-r;row<=m/2+r;row++){
                        double b=overlap(j,row);
                        if(b==0)continue;
                        int k=rowAxis?normal+row*m:row+normal*m;
                        if(film.blocked(k))continue;
                        double head=solid.potential(i)+film.ax()*film.centroidX(k)+
                                film.ay()*film.centroidY(k)-film.az()*film.height(k);
                        if(head<=0)continue;
                        double demand=kg*width*b*(-expm1(-rate*900*head*dt*path*path));
                        if(demand==0)continue;
                        sum[k]+=demand;
                        cap[k]=min(cap[k],900*film.dx()*film.dx()*film.access(k)*head/film.az());
                        paths.add(new Path(i,k,side,demand,head));
                    }
                }
            }
        }
        for(Path p:paths)take[p.source]+=p.demand*min(1,cap[p.destination]/sum[p.destination]);
        double before=film.lift(),from=0;
        var parts=new IslandBody.Parcel[count];
        for(int i=0;i<count;i++)if(take[i]>0){
            parts[i]=solid.withdraw(i,take[i]/solid.mobileKg(i));
            from+=parts[i].gravitational();
        }
        for(Path p:paths){
            int i=p.source,k=p.destination;
            var part=parts[i];
            if(part==null||part.mass()==0)continue;
            double share=p.demand*min(1,cap[k]/sum[k])/take[i],kg=part.mass()*share;
            double lower=min(1,max(0,.5*n-i/(n*n)));
            film.add(k,lower*kg,(1-lower)*kg,part.heat()*share);
            if(film.az()*film.height(k)-film.ax()*film.centroidX(k)-film.ay()*film.centroidY(k)>
                    solid.potential(i)+1e-13)throw new ArithmeticException("Backwater limit");
            flux[k]+=kg/dt;totals[p.face]+=kg;
            if(onset<0)onset=time();
        }
        double fall=from-(film.lift()-before);
        if(!(fall>=0))throw new ArithmeticException("Unfunded discharge");
        loss+=fall;
    }
    private void split(double dt,double bath,Gate gate,double rate,double load,double mu,double gradient,boolean half,double[] outward){
        int n=solid.resolution(),m=film.nx(),size=m*m;
        double[][] w=new double[n][m];
        for(int i=0;i<n;i++)for(int j=0;j<m;j++)w[i][j]=overlap(i,j);
        double[] surface=new double[n*n],bodyQ=new double[n*n],debit=new double[size],layerQ=new double[size];
        for(int k=0;k<n*n;k++)for(int j=0;j<m;j++)if(w[k/n][j]!=0)
            for(int i=0;i<m;i++)surface[k]+=w[k%n][i]*w[k/n][j]*plate[i+j*m];
        boolean pin=film.pinned();
        if(pin)pinned+=dt;
        solid.distributed(dt,surface,bodyQ,pin,load,half);
        for(int k=0;k<n*n;k++)for(int j=0;j<m;j++)if(w[k/n][j]!=0)
            for(int i=0;i<m;i++)debit[i+j*m]+=w[k%n][i]*w[k/n][j]*bodyQ[k];
        film.move(solid.low());
        Arrays.fill(flux,0);
        if(gate!=Gate.CLOSED && rate!=0)release(dt,gate,rate);
        film.step(dt,plate,layerQ,mu);
        if(outward!=null){
            // External floor owns every joule. No sheet capacity or bypass here.
            for(int i=0;i<size;i++){
                outward[i]=debit[i]+layerQ[i];
                heater+=outward[i];
            }
            return;
        }
        // Thickness 2 mm, k=8 W/(m K), areal capacity CAP / .060². Insulated edges.
        double kSheet=.002*8,cell=CAP/size;
        int sub=(int)ceil(dt*(4*kSheet+(2*HEATER+AIR)/size)/(.8*cell));
        double ds=dt/sub;
        double[] delta=new double[size];
        for(int j=0;j<sub;j++){
            for(int i=0;i<size;i++){
                double t=plate[i],k=1+gradient*(film.x(i)-.010)/.030;
                double qh=ds*HEATER*k*(bath-t)/size,qa=ds*AIR*(15-t)/size;
                double qx=compensate?layerQ[i]/sub:0;
                heater+=qh;air+=qa;other+=qx;
                double transfer=(i%m==0?0:plate[i-1]-t)+(i%m==m-1?0:plate[i+1]-t)
                        +(i<m?0:plate[i-m]-t)+(i>=size-m?0:plate[i+m]-t);
                delta[i]=(qh+qa+qx-(debit[i]+layerQ[i])/sub+ds*kSheet*transfer)/cell;
            }
            for(int i=0;i<size;i++)plate[i]+=delta[i];
        }
    }
    /**
     * One horizontal direct-contact step. Restricted to a fresh rig or its
     * direct continuations. Use the outer HOB1 model tag for restart. In this
     * mode the sheet stays at its energy datum and is never sampled as matter.
     * The returned cell debits (J) must be applied to the external floor once.
     */
    public double[] floorStep(double dt,double[] surface,double rate){
        if(!(dt>0 && dt<=.25 && surface.length==plate.length && rate>=0 && rate<=.0001 &&
             air==0 && !compensate && plateJ()==0 && solid.ax()==0 && solid.ay()==0))
            throw new IllegalArgumentException("Direct floor interface");
        for(double c:surface)if(!(c>=10 && c<=55))throw new IllegalArgumentException("Floor outside 10–55 °C");
        byte[] before=checkpoint();
        double[] out=new double[plate.length];
        try{
            double[] original=plate;
            plate=surface;
            split(dt,15,Gate.OPEN,rate,0,1,0,false,out);
            plate=original;
            audit();return out;
        }catch(RuntimeException ex){
            IslandRig p=restore(before);
            onset=p.onset;pinned=p.pinned;totals=p.totals;flux=p.flux;solid=p.solid;film=p.film;plate=p.plate;heater=p.heater;air=p.air;other=p.other;loss=p.loss;
            throw ex;
        }
    }
    public void advance(double seconds,double bath,double ax,double ay,Gate gate,double rate,double topPa,double split){
        advance(seconds,bath,ax,ay,gate,rate,topPa,split,1,0,false);
    }
    /** One transaction. A turn is quasistatic work at fixed shape and mass. */
    public void advance(double seconds,double bath,double ax,double ay,Gate gate,double rate,double topPa,double split,
                        double viscosity,double gradient,boolean half){
        if(!(viscosity>=.5&&viscosity<=2&&abs(gradient)<=1&&seconds>0 && Double.isFinite(seconds) && bath>=10 && bath<=55 && gate!=null &&
                rate>=0 && rate<=.0001 && split>0 && split<=1 && seconds/split<Integer.MAX_VALUE))
            throw new IllegalArgumentException("Check time, plate or outlet settings");
        byte[] before=checkpoint();
        try{
            solid.orient(ax,ay);film.orient(ax,ay);
            int pieces=(int)ceil(seconds/split);
            double dt=seconds/pieces;
            for(int j=0;j<pieces;j++)split(dt,bath,gate,rate,topPa,viscosity,gradient,half,null);
            audit();
        }catch(RuntimeException ex){
            IslandRig p=restore(before);
            onset=p.onset;pinned=p.pinned;totals=p.totals;flux=p.flux;solid=p.solid;film=p.film;plate=p.plate;heater=p.heater;air=p.air;other=p.other;loss=p.loss;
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
        var buf=ByteBuffer.allocate(Math.addExact(HEADER+32+16*plate.length,Math.addExact(a.length,b.length)));
        buf.putInt(MAGIC).putInt(compensate?1:0).putInt(a.length).putInt(b.length);
        buf.putDouble(heater).putDouble(air).putDouble(other).putDouble(loss);
        buf.putDouble(onset).putDouble(pinned);
        for(double v:totals)buf.putDouble(v);
        buf.put(a).put(b);
        for(int i=0;i<plate.length;i++)buf.putDouble(plate[i]).putDouble(flux[i]);buf.put(digest(buf.array()));return buf.array();
    }
    public static IslandRig restore(byte[] data){
        int end=data.length-32;
        var buf=ByteBuffer.wrap(data);
        if(end<HEADER||buf.getInt()!=MAGIC||!MessageDigest.isEqual(digest(data),Arrays.copyOfRange(data,end,data.length)))
            throw new IllegalArgumentException("Damaged pan restart");
        int flag=buf.getInt(),a=buf.getInt(),b=buf.getInt();
        if(flag<0||flag>1||a<=0||b<=0||HEADER+(long)a+b>=end)throw new IllegalArgumentException("Island restart length or flags");
        var s=IslandBody.restore(Arrays.copyOfRange(data,HEADER,HEADER+a));
        var f=IslandFilm.restore(Arrays.copyOfRange(data,HEADER+a,HEADER+a+b));
        if(!s.rigCompatible())throw new IllegalArgumentException("Unmatched planar material");
        var result=new IslandRig(s,f,flag==1);
        result.heater=buf.getDouble();result.air=buf.getDouble();
        result.other=buf.getDouble();result.loss=buf.getDouble();
        result.onset=buf.getDouble();result.pinned=buf.getDouble();
        for(int i=0;i<4;i++)result.totals[i]=buf.getDouble();
        if(end!=HEADER+a+b+16L*result.plate.length)throw new IllegalArgumentException("Plate restart extent");
        buf.position(HEADER+a+b);
        for(int i=0;i<result.plate.length;i++){
            result.plate[i]=buf.getDouble();result.flux[i]=buf.getDouble();
        }
        if(flag==0 && result.other!=0)throw new IllegalArgumentException("Compensation inconsistent");
        result.audit();return result;
    }
}
