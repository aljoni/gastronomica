package org.gastronomica;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.concurrent.CancellationException;

/**
 * Tilted hydrostatic columns, two origin labels, independently mobile and
 * immobilised inventories. Synthetic single-temperature equilibrium option.
 * SI except degrees Celsius. No capillarity, air, resolved inertia or nucleation.
 * Thread-confined. Use a complete checkpoint for scientific continuation.
 */
public final class IslandFilm {
    public static final String VERSION="island-film/1";
    public static final double RHO=900, G=9.81, CP=1000, MU=1, CONTACT=100;
    public static final double MELT=20, FUSION=75000, OFFSET=60000, LIMIT=.010;
    private static final double WIDTH=FUSION/CP, ZERO=OFFSET/CP+MELT-WIDTH;
    private static final int MAGIC=0x49534601, HEADER=12+12*8, HASH=32;
    private final int m,n;
    private final double dx,line,rate;
    private final boolean freeze,obstacle;
    private final double[] a,b,c,d,e,da,db,de,h,l,reserve;
    private final double[] open, cx, cy, cover, next, X;
    private double lo, wall, swept;
    private double ax,ay,az=G,time,heat,lift,tilt,diss;
    private long steps,underflows;

    /** Columns run from x,y=-20..40 mm with x varying fastest. */
    public IslandFilm(int m,boolean freeze,boolean obstacle){
        this.m=m; this.n=count(m); this.freeze=freeze; this.obstacle=obstacle;
        dx=.060/m;
        line=RHO*dx*dx;
        rate=RHO/(3*MU*dx*dx);
        a=new double[n]; b=new double[n]; c=new double[n]; d=new double[n];
        e=new double[n]; da=new double[n]; db=new double[n]; de=new double[n];
        h=new double[n]; l=new double[n]; reserve=new double[5*n];
        open=new double[n];cx=new double[n];cy=new double[n];
        cover=new double[m];next=new double[m];X=new double[m];
        for(int i=0;i<m;i++)X[i]=.010+(i+.5-.5*m)*dx;
        geometry(0);
    }
    private static int count(int m){
        long sq=(long)m*m;
        if(m<12 || m%6!=0 || sq>(Integer.MAX_VALUE-HEADER-HASH)/40 ||
                sq*320>Runtime.getRuntime().maxMemory()/2)
            throw new IllegalArgumentException("Use a multiple of six ≥ 12 and enough heap for film and restart");
        return (int)sq;
    }
    public int nx(){return m;}
    public double dx(){return dx;}
    public boolean freeze(){return freeze;}
    public boolean obstacle(){return obstacle;}
    public boolean blocked(int i){return open[i]==0;}
    public boolean obstacleAt(int i){
        return obstacle && i%m>=5*m/6 && i/m>=m/2 && i/m<2*m/3;
    }
    public double low(){return lo;}
    public double high(){return .020-lo;}
    public double access(int i){return open[i];}
    public double x(int i){return X[i%m];}
    public double y(int i){return X[i/m];}
    public double centroidX(int i){return cx[i];}
    public double centroidY(int i){return cy[i];}
    public double wallWork(){return wall;}
    public double sweptKg(){return swept;}
    // Distance to the inner grid line in cell units. Identical for reflected indices.
    private double extent(int j,double left){
        double r=m/6.-left/dx;
        return Math.max(0,Math.min(1,r-Math.max(j-m/2,m/2-1-j)));
    }
    public int ring(){return (int)Math.floor(m/6.-lo/dx);}
    public boolean pinned(){
        int r=ring();
        for(int k=0;k<n;k++)if((c[k]+d[k])>0){
            int i=k%m,j=k/m;
            int x=Math.max(i-m/2,m/2-1-i), y=Math.max(j-m/2,m/2-1-j);
            if((x==r && cover[j]>0)||(y==r && cover[i]>0))return true;
        }
        return false;
    }
    private void geometry(double left){
        if(!(left>-.009 && left<.005))throw new IllegalArgumentException("Square outside clearing");
        lo=left;
        for(int i=0;i<m;i++)cover[i]=extent(i,lo);
        for(int k=0;k<n;k++){
            int i=k%m,j=k/m;
            double u=cover[i],v=cover[j];
            open[k]=obstacleAt(k)?0:1-u*v;
            double t=open[k]==0?0:.5*dx*u*v/open[k];
            cx[k]=X[i]+(i<m/2?-t:t)*(1-u);
            cy[k]=X[j]+(j<m/2?-t:t)*(1-v);
        }
    }
    // One split with a prescribed moving wall. The coupling owner restores on failure.
    void move(double left){
        if(left==lo)return;
        if(pinned()||Math.abs(left-lo)>.5*dx)
            throw new ArithmeticException("Pinned contact or wall crosses half a cell. Refine coupling");
        double before=gravity();
        if(left<lo){
            for(int i=0;i<m;i++)next[i]=extent(i,left);
            Arrays.fill(da,0);Arrays.fill(db,0);Arrays.fill(de,0);
            for(int k=0;k<n;k++)if(mass(k)>0){
                int i=k%m,j=k/m;
                double u=next[i],v=next[j],w=1-u*v;
                if(w>=open[k])continue;
                if(c[k]+d[k]!=0)throw new ArithmeticException("Wall hit immobilised material");
                // Symmetric average of x-first and y-first swept rectangles.
                double sx=(u-cover[i])*(v+cover[j]),sy=(v-cover[j])*(u+cover[i]);
                double fx=sx/(sx+sy),retain=w/open[k];
                int p=k+(i<m/2?-1:1),q=k+(j<m/2?-m:m);
                // Never create a subnormal column by a geometric split. Keep that
                // unresolved parcel in its donor if space remains there.
                double moved=mass(k)*(1-retain);
                if(retain>0 && (fx>0&&fx*moved<Double.MIN_NORMAL || fx<1&&(1-fx)*moved<Double.MIN_NORMAL)){
                    underflows=Math.incrementExact(underflows);continue;
                }
                if(retain*mass(k)<Double.MIN_NORMAL && retain>0)
                    throw new ArithmeticException("Unresolved cut-cell residue");
                double aa=a[k]*(1-retain),bb=b[k]*(1-retain),ee=e[k]*(1-retain);
                swept+=aa+bb;
                da[p]+=fx*aa;db[p]+=fx*bb;de[p]+=fx*ee;
                da[q]+=(1-fx)*aa;db[q]+=(1-fx)*bb;de[q]+=(1-fx)*ee;
                a[k]*=retain;b[k]*=retain;e[k]*=retain;
            }
            for(int k=0;k<n;k++){
                a[k]+=da[k];b[k]+=db[k];e[k]+=de[k];
                if(mass(k)>0){
                    if(!(mass(k)>=Double.MIN_NORMAL))throw new ArithmeticException("Subnormal sweep "+mass(k)+" at "+k);
                    admissible(a[k],b[k],c[k],d[k],e[k],mass(k));equilibrate(k);
                    if(mass(k)>line*(obstacleAt(k)?0:1-next[k%m]*next[k/m])*LIMIT)
                        throw new ArithmeticException("Swept liquid cannot enter adjacent cell");
                }
            }
        }
        geometry(left);
        wall+=gravity()-before;
    }
    public double ax(){return ax;}
    public double ay(){return ay;}
    public double az(){return az;}
    public long steps(){return steps;}
    public long underflows(){return underflows;}
    public double time(){return time;}
    public double heat(){return heat;}
    public double dissipation(){return diss;}
    public double tiltWork(){return tilt;}
    public double lift(){return lift;}
    public double mass(int i){return (a[i]+b[i])+(c[i]+d[i]);}
    public double liquidMass(int i){return a[i]+b[i];}
    public double height(int i){return blocked(i)?0:mass(i)/(line*open[i]);}
    public double thicknessSolid(int i){return blocked(i)?0:(c[i]+d[i])/(line*open[i]);}
    public double origin0(int i){return a[i]+c[i];}
    public double origin1(int i){return b[i]+d[i];}
    public double frozenOrigin0(int i){return c[i];}
    public double frozenOrigin1(int i){return d[i];}
    public double enthalpy(int i){return e[i];}
    private static double sum(double[] v){
        double s=0,y=0;
        for(double x:v){double p=x-y,q=s+p;y=(q-s)-p;s=q;}
        return s;
    }
    public double liquidMass(){return sum(a)+sum(b);}
    public double origin0(){return sum(a)+sum(c);}
    public double origin1(){return sum(b)+sum(d);}
    public double mass(){return origin0()+origin1();}
    public double enthalpy(){return sum(e);}
    public double temperature(int i){
        double kg=mass(i);
        if(kg==0)return Double.NaN;
        double w=e[i]/kg/CP-ZERO;
        if(!freeze || w>WIDTH)return MELT+w-WIDTH;
        return w<0 ? MELT+w : MELT;
    }
    private double datum(int i){return -ax*cx[i]-ay*cy[i];}
    public double gravity(){
        double value=0;
        for(int i=0;i<n;i++)value+=mass(i)*(datum(i)+.5*az*height(i));
        return value;
    }
    private static double normal(double x,double y){
        double h=x*x+y*y;
        if(!(h<=1))throw new IllegalArgumentException("Film tangent acceleration exceeds 1 m/s²");
        return StrictMath.sqrt(G*G-h);
    }
    /** Quasistatic change of orientation, signed support work at fixed inventories. */
    public void orient(double x,double y){
        double z=normal(x,y);
        if(ax==x && ay==y)return;
        double before=gravity();
        ax=x; ay=y; az=z;
        tilt+=gravity()-before;
    }
    private static void admissible(double u,double v,double w,double z,double energy,double kg){
        if(!(u>=0 && v>=0 && w>=0 && z>=0 && Double.isFinite(energy) &&
                (kg==0 ? energy==0 : kg>=Double.MIN_NORMAL && Double.isFinite(energy/kg))))
            throw new ArithmeticException("Invalid column mass or energy");
    }
    /** Move phase shares only within each donor phase. Total origin survives a cycle. */
    private void equilibrate(int i){
        if(!freeze)return;
        double liq=a[i]+b[i],frozen=c[i]+d[i],kg=liq+frozen;
        if(kg==0)return;
        double r=(e[i]/kg/CP-ZERO)/WIDTH;
        if(r<=0){
            c[i]+=a[i]; d[i]+=b[i]; a[i]=0; b[i]=0;
        }else if(r>=1){
            a[i]+=c[i]; b[i]+=d[i]; c[i]=0; d[i]=0;
        }else if(kg*r<liq){
            double fraction=1-kg*r/liq;
            double v=a[i]*fraction,w=b[i]*fraction;
            a[i]-=v; b[i]-=w; c[i]+=v; d[i]+=w;
        }else if(kg*(1-r)<frozen){
            double fraction=1-kg*(1-r)/frozen;
            double v=c[i]*fraction,w=d[i]*fraction;
            c[i]-=v; d[i]-=w; a[i]+=v; b[i]+=w;
        }
    }
    /** Accept liquid enthalpy from a donor. The caller supplies the signed filling work. */
    public void add(int i,double lowerKg,double upperKg,double totalHeatJ){
        double kg=lowerKg+upperKg;
        if(i<0 || i>=n || blocked(i) || !(lowerKg>=0 && upperKg>=0 && Double.isFinite(totalHeatJ)))
            throw new IllegalArgumentException("Invalid port or parcel");
        if(kg==0 && totalHeatJ==0)return;
        double t=(totalHeatJ/kg-OFFSET)/CP;
        if(!(kg>=Double.MIN_NORMAL && t>=0 && t<=100))
            throw new IllegalArgumentException("Require represented liquid parcel in 0..100 °C domain");
        double u=a[i]+lowerKg,v=b[i]+upperKg,w=e[i]+totalHeatJ;
        double newKg=(u+v)+(c[i]+d[i]);
        admissible(u,v,c[i],d[i],w,newKg);
        if(newKg>LIMIT*line*open[i])throw new ArithmeticException("Film delivery exceeds 10 mm column limit at "+i);
        double value=lift+kg*(datum(i)+az*(height(i)+.5*kg/(line*open[i])));
        if(!Double.isFinite(value))throw new ArithmeticException("Film filling work overflow");
        a[i]=u; b[i]=v; e[i]=w; lift=value;
        equilibrate(i);
    }

    // w=(H/m−5000)/1000. Heating may cross both phase boundaries in one call.
    private static double warm(double w,double bath,double tau){
        if(w<0){
            if(bath==0)return w*StrictMath.exp(-tau);
            double approach=StrictMath.log1p(-w/bath);
            if(tau<approach)return w+(bath-w)*(-StrictMath.expm1(-tau));
            w=0; tau-=approach;
        }
        if(w<WIDTH){
            if(bath==0)return w;
            double hold=(WIDTH-w)/bath;
            if(tau<hold)return w+bath*tau;
            w=WIDTH; tau-=hold;
        }
        return w+(WIDTH+bath-w)*(-StrictMath.expm1(-tau));
    }
    private double thermal(double value,double kg,double tau,double plate){
        if(!freeze)return value+(kg*(OFFSET+CP*plate)-value)*(-StrictMath.expm1(-tau));
        double w=value/kg/CP-ZERO,bath=plate-MELT;
        double target=bath>=0?warm(w,bath,tau):WIDTH-warm(WIDTH-w,-bath,tau);
        return kg*CP*(ZERO+target);
    }

    // Potential drop per kg to the adjacent column. The frozen bed remains in place.
    private double face(int i,int j,double tangent,double factor){
        if(blocked(j))return 0;
        int u0=i%m,v0=i/m;
        int row=j==i+1?v0:u0;
        int edge=j==i+1?u0+1:v0+1;
        double aperture=Math.abs(edge-m/2)<=m/6.-lo/dx?1-cover[row]:1;
        if(aperture==0)return 0;
        // Symmetric conductance stabilisation as a cut volume vanishes.
        double kappa=Math.min(aperture,Math.min(open[i],open[j]));
        tangent=(datum(i)-datum(j))/dx;
        double drop=az*(h[i]-h[j])+tangent*dx;
        if(drop==0)return 0;
        if(drop<0){int k=i;i=j;j=k;drop=-drop;tangent=-tangent;}
        double u=l[i];
        if(u==0)return 0;
        // Secant mobility over the available vertical overlap, referenced to donor bed.
        double v=h[j]>=h[i] ? u : Math.max(0,u-(h[i]-h[j]));
        // Only the downhill advective part uses the full donor mobility.
        // Using secant mobility for both terms creates a spurious crest.
        double secant=(u+v)*(u*u+v*v);
        double flow=drop*secant;
        if(tangent>0 && h[i]>h[j])
            flow=az*(h[i]-h[j])*secant+tangent*dx*4*u*u*u;
        double f=factor*(kappa/open[i])*flow/u;
        if(!(f>=0 && f<=.201))throw new ArithmeticException("Outgoing film fraction bound");
        // A subnormal transfer moves neither label nor energy.
        if(f*liquidMass(i)<Double.MIN_NORMAL){underflows=Math.incrementExact(underflows);return 0;}
        double p=f*a[i],q=f*b[i],dm=p+q;
        double energy=dm*(OFFSET+CP*temperature(i));
        da[i]-=p; da[j]+=p; db[i]-=q; db[j]+=q; de[i]-=energy; de[j]+=energy;
        return dm*drop;
    }
    private double substep(double left,double[] plate,double[] debit,double mu){
        double max=0;
        for(int i=0;i<n;i++){
            h[i]=height(i); l[i]=blocked(i)?0:liquidMass(i)/(line*open[i]);
            max=Math.max(max,h[i]);
        }
        double rateBound=rate/mu*max*max*(az*max+4*dx*Math.max(Math.abs(ax),Math.abs(ay)));
        double dt=rateBound==0 ? left : Math.min(left,.2/rateBound);
        if(!(dt>0 && left-dt<left && Double.isFinite(dt*rate)))
            throw new ArithmeticException("Unresolved tilted film step");
        steps=Math.incrementExact(steps);
        if(max==0)return dt;
        Arrays.fill(da,0); Arrays.fill(db,0); Arrays.fill(de,0);
        double drop=0,correction=0,q=0,factor=.25*dt*rate/mu;
        for(int i=0;i<n;i++)if(!blocked(i)){
            if(i%m<m-1)drop+=face(i,i+1,ax,factor);
            if(i<n-m)drop+=face(i,i+m,ay,factor);
        }
        double conductance=CONTACT*dx*dx*dt/CP;
        for(int i=0;i<n;i++){
            if(blocked(i))continue;
            double dm=da[i]+db[i];
            correction+=.5*az*dm*(dm/(line*open[i]));
            a[i]+=da[i]; b[i]+=db[i]; e[i]+=de[i];
            double kg=mass(i);
            admissible(a[i],b[i],c[i],d[i],e[i],kg);
            if(kg==0)continue;
            if(kg>line*open[i]*LIMIT)throw new ArithmeticException("Redistribution exceeds 10 mm at "+i);
            // Advection can change phase before plate exchange.
            equilibrate(i);
            kg=mass(i);
            double old=e[i];
            e[i]=thermal(old,kg,conductance*open[i]/kg,plate[i]);
            debit[i]+=e[i]-old;
            q+=e[i]-old;
            equilibrate(i);
            if(!Double.isFinite(e[i]) || !(temperature(i)>-273.15))
                throw new ArithmeticException("Invalid film temperature");
        }
        double loss=drop-correction;
        if(!(loss>=0 && Double.isFinite(heat+q) && Double.isFinite(diss+loss)))
            throw new ArithmeticException("Tilted gravity descent or heat failed");
        heat+=q; diss+=loss;
        return dt;
    }
    private void backup(boolean save){
        double[][] arrays={a,b,c,d,e};
        for(int i=0;i<arrays.length;i++){
            if(save)System.arraycopy(arrays[i],0,reserve,i*n,n);
            else System.arraycopy(reserve,i*n,arrays[i],0,n);
        }
    }
    /** One frozen-temperature split. Debit plate by the change in heat(). */
    void step(double dt,double[] plateC,double[] debit,double mu){
        if(!(dt>0 && time+dt>time && Double.isFinite(time+dt) && mu>=.5 && mu<=2))
            throw new IllegalArgumentException("Positive increment and plate 10..55 °C required");
        double q=heat,u=diss;long s=steps,v=underflows;
        backup(true);
        try{
            double left=dt;
            while(left>0){
                if(Thread.currentThread().isInterrupted())throw new CancellationException("Film interrupted");
                left-=substep(left,plateC,debit,mu);
            }
            time+=dt;
        }catch(RuntimeException ex){
            backup(false); heat=q; diss=u; steps=s; underflows=v;
            throw ex;
        }
    }

    private static byte[] digest(byte[] bytes){
        try{
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            md.update(bytes,0,bytes.length-HASH);
            return md.digest();
        }catch(NoSuchAlgorithmException ex){throw new AssertionError(ex);}
    }
    public byte[] checkpoint(){
        ByteBuffer out=ByteBuffer.allocate(HEADER+40*n+HASH);
        out.putInt(MAGIC).putInt(m).putInt((freeze?1:0)+(obstacle?2:0));
        out.putDouble(ax).putDouble(ay).putDouble(time).putDouble(heat).putDouble(lift);
        out.putDouble(tilt).putDouble(diss).putLong(steps).putLong(underflows);
        out.putDouble(lo).putDouble(wall).putDouble(swept);
        for(int i=0;i<n;i++)out.putDouble(a[i]).putDouble(b[i]).putDouble(c[i]).putDouble(d[i]).putDouble(e[i]);
        out.put(digest(out.array()));
        return out.array();
    }
    public static IslandFilm restore(byte[] bytes){
        if(bytes.length<HEADER+HASH ||
                !Arrays.equals(digest(bytes),Arrays.copyOfRange(bytes,bytes.length-HASH,bytes.length)))
            throw new IllegalArgumentException("Damaged tilted film checkpoint");
        ByteBuffer in=ByteBuffer.wrap(bytes);
        int version=in.getInt(),m=in.getInt(),flags=in.getInt();
        if(version!=MAGIC || flags<0 || flags>3 || bytes.length!=HEADER+40*count(m)+HASH)
            throw new IllegalArgumentException("Incompatible film extent or version");
        IslandFilm f=new IslandFilm(m,(flags&1)!=0,(flags&2)!=0);
        f.ax=in.getDouble(); f.ay=in.getDouble(); f.az=normal(f.ax,f.ay);
        f.time=in.getDouble(); f.heat=in.getDouble(); f.lift=in.getDouble();
        f.tilt=in.getDouble(); f.diss=in.getDouble(); f.steps=in.getLong(); f.underflows=in.getLong();
        f.geometry(in.getDouble());f.wall=in.getDouble();f.swept=in.getDouble();
        if(!(Double.isFinite(f.wall+f.swept)&&f.swept>=0&&f.time>=0 && f.steps>=0 && f.underflows>=0 && f.diss>=0 && (f.time==0)==(f.steps==0) &&
                Double.isFinite(f.time+Math.abs(f.heat)+Math.abs(f.lift)+Math.abs(f.tilt)+f.diss)))
            throw new IllegalArgumentException("Invalid film ledgers");
        for(int i=0;i<f.n;i++){
            f.a[i]=in.getDouble(); f.b[i]=in.getDouble(); f.c[i]=in.getDouble();
            f.d[i]=in.getDouble(); f.e[i]=in.getDouble();
            double kg=f.mass(i),t=f.temperature(i);
            if(!(f.a[i]>=0 && f.b[i]>=0 && f.c[i]>=0 && f.d[i]>=0 &&
                    (f.freeze || f.c[i]+f.d[i]==0) && kg<=LIMIT*f.line*f.open[i]*(1+1e-14) &&
                    (kg==0 ? f.e[i]==0 : !f.blocked(i) && kg>=Double.MIN_NORMAL &&
                    t> -273.15 && Double.isFinite(t) &&
                    Math.abs(f.e[i]/kg-(CP*t+OFFSET-FUSION*(f.c[i]+f.d[i])/kg))<1e-7)))
                throw new IllegalArgumentException("Invalid film column at "+i);
        }
        return f;
    }
}
