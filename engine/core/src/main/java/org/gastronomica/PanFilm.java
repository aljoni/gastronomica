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
public final class PanFilm {
    public static final String VERSION="pan-film/2";
    public static final double RHO=900, G=9.81, CP=1000, MU=1, CONTACT=100;
    public static final double MELT=20, FUSION=75000, OFFSET=60000, LIMIT=.010;
    private static final double WIDTH=FUSION/CP, ZERO=OFFSET/CP+MELT-WIDTH;
    private static final int MAGIC=0x50463102, HEADER=12+9*8, HASH=32;
    private final int m,n;
    private final double dx,line,rate;
    private final boolean freeze,obstacle;
    private final double[] a,b,c,d,e,da,db,de,h,l,reserve;
    private double ax,ay,az=G,time,heat,lift,tilt,diss;
    private long steps,underflows;

    /** Columns run from x=20..60 mm, y=-10..30 mm with x varying fastest. */
    public PanFilm(int m,boolean freeze,boolean obstacle){
        this.m=m; this.n=count(m); this.freeze=freeze; this.obstacle=obstacle;
        dx=.040/m;
        line=RHO*dx*dx;
        rate=RHO/(3*MU*dx*dx);
        a=new double[n]; b=new double[n]; c=new double[n]; d=new double[n];
        e=new double[n]; da=new double[n]; db=new double[n]; de=new double[n];
        h=new double[n]; l=new double[n]; reserve=new double[5*n];
    }
    private static int count(int m){
        long sq=(long)m*m;
        if(m<4 || m%4!=0 || sq>(Integer.MAX_VALUE-HEADER-HASH)/40 ||
                sq*200>Runtime.getRuntime().maxMemory()/2)
            throw new IllegalArgumentException("Use a positive multiple of four and enough heap for film and restart");
        return (int)sq;
    }
    public int nx(){return m;}
    public double dx(){return dx;}
    public boolean freeze(){return freeze;}
    public boolean obstacle(){return obstacle;}
    public boolean blocked(int i){
        return obstacle && i%m>=m/2 && i%m<3*m/4 && i/m>=m/4 && i/m<m/2;
    }
    public double x(int i){return .020+(i%m+.5)*dx;}
    public double y(int i){return -.010+(i/m+.5)*dx;}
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
    public double height(int i){return mass(i)/line;}
    public double thicknessSolid(int i){return (c[i]+d[i])/line;}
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
    private double datum(int i){return -ax*x(i)-ay*y(i);}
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
        if(newKg>LIMIT*line)throw new ArithmeticException("Film delivery exceeds 10 mm column limit at "+i);
        double value=lift+kg*(datum(i)+az*(height(i)+.5*kg/line));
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
        double f=factor*flow/u;
        if(!(f>=0 && f<=.201))throw new ArithmeticException("Outgoing film fraction bound");
        // A subnormal transfer moves neither label nor energy.
        if(f*liquidMass(i)<Double.MIN_NORMAL){underflows=Math.incrementExact(underflows);return 0;}
        double p=f*a[i],q=f*b[i],dm=p+q;
        double energy=dm*(OFFSET+CP*temperature(i));
        da[i]-=p; da[j]+=p; db[i]-=q; db[j]+=q; de[i]-=energy; de[j]+=energy;
        return dm*drop;
    }
    private double substep(double left,double plate){
        double max=0;
        for(int i=0;i<n;i++){
            h[i]=height(i); l[i]=liquidMass(i)/line;
            max=Math.max(max,h[i]);
        }
        double rateBound=rate*max*max*(az*max+3*dx*Math.max(Math.abs(ax),Math.abs(ay)));
        double dt=rateBound==0 ? left : Math.min(left,.2/rateBound);
        if(!(dt>0 && left-dt<left && Double.isFinite(dt*rate)))
            throw new ArithmeticException("Unresolved tilted film step");
        steps=Math.incrementExact(steps);
        if(max==0)return dt;
        Arrays.fill(da,0); Arrays.fill(db,0); Arrays.fill(de,0);
        double drop=0,correction=0,q=0,factor=.25*dt*rate;
        for(int i=0;i<n;i++)if(!blocked(i)){
            if(i%m<m-1)drop+=face(i,i+1,ax,factor);
            if(i<n-m)drop+=face(i,i+m,ay,factor);
        }
        double conductance=CONTACT*dx*dx*dt/CP;
        for(int i=0;i<n;i++){
            double dm=da[i]+db[i];
            correction+=.5*az*dm*(dm/line);
            a[i]+=da[i]; b[i]+=db[i]; e[i]+=de[i];
            double kg=mass(i);
            admissible(a[i],b[i],c[i],d[i],e[i],kg);
            if(kg==0)continue;
            if(kg>line*LIMIT)throw new ArithmeticException("Redistribution exceeds 10 mm at "+i);
            // Advection can change phase before plate exchange.
            equilibrate(i);
            kg=mass(i);
            double old=e[i];
            e[i]=thermal(old,kg,conductance/kg,plate);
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
    public void step(double dt,double plateC){
        if(!(dt>0 && time+dt>time && Double.isFinite(time+dt) && plateC>=10 && plateC<=55))
            throw new IllegalArgumentException("Positive increment and plate 10..55 °C required");
        double q=heat,u=diss;long s=steps,v=underflows;
        backup(true);
        try{
            double left=dt;
            while(left>0){
                if(Thread.currentThread().isInterrupted())throw new CancellationException("Film interrupted");
                left-=substep(left,plateC);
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
        for(int i=0;i<n;i++)out.putDouble(a[i]).putDouble(b[i]).putDouble(c[i]).putDouble(d[i]).putDouble(e[i]);
        out.put(digest(out.array()));
        return out.array();
    }
    public static PanFilm restore(byte[] bytes){
        if(bytes.length<HEADER+HASH ||
                !Arrays.equals(digest(bytes),Arrays.copyOfRange(bytes,bytes.length-HASH,bytes.length)))
            throw new IllegalArgumentException("Damaged tilted film checkpoint");
        ByteBuffer in=ByteBuffer.wrap(bytes);
        int version=in.getInt(),m=in.getInt(),flags=in.getInt();
        if(version!=MAGIC || flags<0 || flags>3 || bytes.length!=HEADER+40*count(m)+HASH)
            throw new IllegalArgumentException("Incompatible film extent or version");
        PanFilm f=new PanFilm(m,(flags&1)!=0,(flags&2)!=0);
        f.ax=in.getDouble(); f.ay=in.getDouble(); f.az=normal(f.ax,f.ay);
        f.time=in.getDouble(); f.heat=in.getDouble(); f.lift=in.getDouble();
        f.tilt=in.getDouble(); f.diss=in.getDouble(); f.steps=in.getLong(); f.underflows=in.getLong();
        if(!(f.time>=0 && f.steps>=0 && f.underflows>=0 && f.diss>=0 && (f.time==0)==(f.steps==0) &&
                Double.isFinite(f.time+Math.abs(f.heat)+Math.abs(f.lift)+Math.abs(f.tilt)+f.diss)))
            throw new IllegalArgumentException("Invalid film ledgers");
        for(int i=0;i<f.n;i++){
            f.a[i]=in.getDouble(); f.b[i]=in.getDouble(); f.c[i]=in.getDouble();
            f.d[i]=in.getDouble(); f.e[i]=in.getDouble();
            double kg=f.mass(i),t=f.temperature(i);
            if(!(f.a[i]>=0 && f.b[i]>=0 && f.c[i]>=0 && f.d[i]>=0 &&
                    (f.freeze || f.c[i]+f.d[i]==0) && kg<=LIMIT*f.line*(1+1e-14) &&
                    (kg==0 ? f.e[i]==0 : !f.blocked(i) && kg>=Double.MIN_NORMAL &&
                    t> -273.15 && Double.isFinite(t) &&
                    Math.abs(f.e[i]/kg-(CP*t+OFFSET-FUSION*(f.c[i]+f.d[i])/kg))<1e-7)))
                throw new IllegalArgumentException("Invalid film column at "+i);
        }
        return f;
    }
}
