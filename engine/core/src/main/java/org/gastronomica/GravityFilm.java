package org.gastronomica;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.concurrent.CancellationException;

/**
 * Single Newtonian liquid on a dry horizontal tray, two conserved origin labels.
 * Overdamped, hydrostatic, long-wave gravity limit with a free upper surface.
 * No wetting, surface tension, slip, phase kinetics, gas or resolved inertia.
 * SI except temperature in Celsius. Thread-confined. Advance on the solver clock.
 */
public final class GravityFilm {
    public static final String VERSION="gravity-film/1";
    public static final double G=9.81;
    private static final int MAGIC=0x47463101, HEADER=3*4+14*8, DIGEST=32;
    private final int nx,nz,n;
    private final double dx,rho,cp,offset,mu,conductance,lineMass,rate;
    private final boolean[] wall;
    private final double[] a,b,h,da,db,dh,depth,oldA,oldB,oldH;
    private double time,heat,lift,dissipation,lossRateIntegral,heatMagnitude;
    private long steps,underflows;

    /**
     * Square side dx (m), density (kg/m^3), specific heat (J/kg/K),
     * enthalpy at 0 C (J/kg), viscosity (Pa s), base conductance (W/m^2/K).
     * x increases fastest. A caller can place these axes in any horizontal frame.
     */
    public GravityFilm(int nx,int nz,double dx,double rho,double cp,double offset,double mu,double conductance) {
        int count=count(nx,nz);
        if(!(dx>0 && rho>0 && cp>0 && mu>0 && conductance>=0 &&
                Double.isFinite(dx+rho+cp+mu+conductance) && Double.isFinite(offset)))
            throw new IllegalArgumentException("Invalid film properties");
        this.nx=nx; this.nz=nz; this.n=count; this.dx=dx; this.rho=rho;
        this.cp=cp; this.offset=offset; this.mu=mu; this.conductance=conductance;
        lineMass=rho*dx*dx;
        rate=rho*G/(12*mu*dx*dx);
        if(!(lineMass>0 && rate>0 && Double.isFinite(lineMass+rate+conductance*dx*dx)))
            throw new IllegalArgumentException("Film scales outside floating-point domain");
        wall=new boolean[n];
        a=new double[n]; b=new double[n]; h=new double[n];
        oldA=new double[n]; oldB=new double[n]; oldH=new double[n];
        da=new double[n]; db=new double[n]; dh=new double[n]; depth=new double[n];
    }
    private static int count(int x,int z) {
        if(x<1 || z<1 || (long)x*z>(Integer.MAX_VALUE-HEADER-DIGEST)/25 ||
                (long)x*z*128>Runtime.getRuntime().maxMemory()/2)
            throw new IllegalArgumentException("Invalid dimensions or insufficient heap for film and restart");
        return x*z;
    }
    public int nx(){return nx;}
    public int nz(){return nz;}
    public double dx(){return dx;}
    public double rho(){return rho;}
    public double cp(){return cp;}
    public double offset(){return offset;}
    public double mu(){return mu;}
    public double conductance(){return conductance;}
    public double time(){return time;}
    public long steps(){return steps;}
    public long underflows(){return underflows;}
    public double mass(int i){return a[i]+b[i];}
    public double origin0(int i){return a[i];}
    public double origin1(int i){return b[i];}
    public double height(int i){return mass(i)/lineMass;}
    public double enthalpy(int i){return h[i];}
    public boolean blocked(int i){return wall[i];}
    /** Dry cells have no liquid temperature. */
    public double temperature(int i){return mass(i)>0 ? (h[i]/mass(i)-offset)/cp : Double.NaN;}
    public double mass(){return origin0()+origin1();}
    public double origin0(){return sum(a);}
    public double origin1(){return sum(b);}
    public double enthalpy(){return sum(h);}
    public double heat(){return heat;}
    public double heatMagnitude(){return heatMagnitude;}
    public double lift(){return lift;}
    public double dissipation(){return dissipation;}
    public double lossRateIntegral(){return lossRateIntegral;}
    public double gravity(){
        double value=0;
        for(int i=0;i<n;i++) value+=.5*G*mass(i)*height(i);
        return value;
    }
    private static double sum(double[] v){
        double s=0,c=0;
        for(double r:v){double y=r-c,t=s+y;c=(t-s)-y;s=t;}
        return s;
    }
    /** Fixed impermeable cell, set before adding material or taking a step. */
    public void block(int i){
        if(steps!=0 || mass()!=0) throw new IllegalStateException("Film geometry already fixed");
        wall[i]=true;
    }
    private boolean admissible(double x,double y,double e){
        double m=x+y;
        if(!(x>=0 && y>=0 && Double.isFinite(m) && Double.isFinite(e))) return false;
        if(m==0) return e==0;
        double t=(e/m-offset)/cp;
        return Double.isFinite(t) && t> -273.15 && Double.isFinite(m/lineMass) && m/lineMass>0;
    }
    /** Caller must debit exactly these amounts. lift() registers column filling work. */
    public void add(int i,double origin0Kg,double origin1Kg,double enthalpyJ){
        double m=origin0Kg+origin1Kg;
        if(wall[i] || (m!=0 && m<Double.MIN_NORMAL) || !admissible(origin0Kg,origin1Kg,enthalpyJ))
            throw new IllegalArgumentException("Invalid film port or transfer");
        double work=G*m*(height(i)+.5*m/lineMass);
        double x=a[i]+origin0Kg,y=b[i]+origin1Kg,e=h[i]+enthalpyJ;
        if(!Double.isFinite(lift+work) || !admissible(x,y,e))
            throw new ArithmeticException("Film deposition overflow");
        a[i]=x; b[i]=y; h[i]=e; lift+=work;
    }
    /** One conservative face transfer, explicit in the old state, with upwind constituents. */
    private double face(int i,int j,double factor){
        if(wall[j] || depth[i]==depth[j]) return 0;
        if(depth[i]<depth[j]) {int k=i; i=j; j=k;}
        double u=depth[i],v=depth[j];
        double f=factor*((u-v)/u)*(u+v)*(u*u+v*v);
        if(!(f>=0 && f<=.21)) throw new ArithmeticException("Film flux bound");
        // An unrepresentably small face parcel stays entirely with the donor.
        // Never advance its enthalpy without a corresponding material parcel.
        if(f*mass(i)<Double.MIN_NORMAL){underflows=Math.incrementExact(underflows);return 0;}
        double x=f*a[i],y=f*b[i],dm=x+y,e=dm*(h[i]/mass(i));
        da[i]-=x; da[j]+=x; db[i]-=y; db[j]+=y; dh[i]-=e; dh[j]+=e;
        return G*dm*(u-v);
    }
    private double substep(double remaining,double bath){
        double max=0;
        for(int i=0;i<n;i++){
            depth[i]=height(i);
            max=Math.max(max,depth[i]);
        }
        double dt=max==0 ? remaining : Math.min(remaining,.05/(rate*max*max*max));
        if(!(dt>0 && remaining-dt<remaining && Double.isFinite(dt*rate)))
            throw new ArithmeticException("Unresolved film substep");
        steps=Math.incrementExact(steps);
        if(max==0) return dt;
        Arrays.fill(da,0); Arrays.fill(db,0); Arrays.fill(dh,0);
        double decrease=0,correction=0,q=0,magnitude=0,factor=dt*rate;
        for(int i=0;i<n;i++) if(!wall[i]){
            if(i%nx<nx-1) decrease+=face(i,i+1,factor);
            if(i<n-nx) decrease+=face(i,i+nx,factor);
        }
        double uaDt=conductance*dx*dx*dt;
        for(int i=0;i<n;i++){
            double dm=da[i]+db[i];
            correction+=.5*G*dm*(dm/lineMass);
            a[i]+=da[i]; b[i]+=db[i]; h[i]+=dh[i];
            double m=mass(i);
            if(m>0 && uaDt>0){
                double old=h[i];
                h[i]+=(m*bath-old)*(-StrictMath.expm1(-uaDt/(cp*m)));
                q+=h[i]-old; magnitude+=Math.abs(h[i]-old);
            }
            if(!admissible(a[i],b[i],h[i])) throw new ArithmeticException("Invalid film state");
        }
        double loss=decrease-correction;
        if(!(loss>=0) || !Double.isFinite(lift+decrease+lossRateIntegral+magnitude+heatMagnitude))
            throw new ArithmeticException("Film descent failed");
        lossRateIntegral+=decrease; dissipation+=loss;
        heat+=q; heatMagnitude+=magnitude;
        return dt;
    }
    /** Advances the requested time or rolls back the entire request on failure. */
    public void step(double seconds,double plateC){
        double bath=offset+cp*plateC;
        if(!(seconds>0 && time+seconds>time && Double.isFinite(time+seconds) &&
             plateC> -273.15 && Double.isFinite(bath))) throw new IllegalArgumentException("Invalid film interval or plate");
        double q=heat,d=dissipation,r=lossRateIntegral,hm=heatMagnitude;
        long s=steps,u=underflows;
        System.arraycopy(a,0,oldA,0,n); System.arraycopy(b,0,oldB,0,n); System.arraycopy(h,0,oldH,0,n);
        try {
            double left=seconds;
            while(left>0) {
                if(Thread.currentThread().isInterrupted()) throw new CancellationException("Film interrupted");
                left-=substep(left,bath);
            }
            time+=seconds;
        } catch(RuntimeException ex) {
            System.arraycopy(oldA,0,a,0,n); System.arraycopy(oldB,0,b,0,n); System.arraycopy(oldH,0,h,0,n);
            heat=q; dissipation=d; lossRateIntegral=r; heatMagnitude=hm; steps=s; underflows=u;
            throw ex;
        }
    }
    private static byte[] digest(byte[] bytes){
        try {
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            md.update(bytes,0,bytes.length-DIGEST);
            return md.digest();
        } catch(NoSuchAlgorithmException ex){throw new AssertionError(ex);}
    }
    public byte[] checkpoint(){
        ByteBuffer out=ByteBuffer.allocate(HEADER+25*n+DIGEST);
        out.putInt(MAGIC).putInt(nx).putInt(nz);
        out.putDouble(dx).putDouble(rho).putDouble(cp).putDouble(offset).putDouble(mu).putDouble(conductance);
        out.putDouble(time).putDouble(heat).putDouble(lift).putDouble(dissipation);
        out.putDouble(lossRateIntegral).putDouble(heatMagnitude).putLong(steps).putLong(underflows);
        for(int i=0;i<n;i++) out.put((byte)(wall[i]?1:0)).putDouble(a[i]).putDouble(b[i]).putDouble(h[i]);
        out.put(digest(out.array()));
        return out.array();
    }
    public static GravityFilm restore(byte[] bytes){
        if(bytes.length<HEADER+DIGEST || !Arrays.equals(digest(bytes),Arrays.copyOfRange(bytes,bytes.length-DIGEST,bytes.length)))
            throw new IllegalArgumentException("Damaged film state");
        ByteBuffer in=ByteBuffer.wrap(bytes);
        int version=in.getInt(),x=in.getInt(),z=in.getInt();
        if(version!=MAGIC || bytes.length!=HEADER+25*count(x,z)+DIGEST)
            throw new IllegalArgumentException("Unsupported film record or extent");
        GravityFilm f=new GravityFilm(x,z,in.getDouble(),in.getDouble(),in.getDouble(),in.getDouble(),in.getDouble(),in.getDouble());
        f.time=in.getDouble(); f.heat=in.getDouble(); f.lift=in.getDouble(); f.dissipation=in.getDouble();
        f.lossRateIntegral=in.getDouble(); f.heatMagnitude=in.getDouble();
        f.steps=in.getLong(); f.underflows=in.getLong();
        if(!(f.time>=0 && f.lift>=0 && f.dissipation>=0 && f.lossRateIntegral>=0 && f.heatMagnitude>=0 &&
             f.steps>=0 && f.underflows>=0 && (f.steps==0)==(f.time==0) &&
             Double.isFinite(f.time+Math.abs(f.heat)+f.lift+f.dissipation+f.lossRateIntegral+f.heatMagnitude)))
            throw new IllegalArgumentException("Invalid film ledger");
        for(int i=0;i<f.n;i++){
            int w=in.get();
            f.wall[i]=w==1; f.a[i]=in.getDouble(); f.b[i]=in.getDouble(); f.h[i]=in.getDouble();
            if(w<0 || w>1 || !f.admissible(f.a[i],f.b[i],f.h[i]) || (f.wall[i] && f.mass(i)!=0))
                throw new IllegalArgumentException("Invalid film column");
        }
        return f;
    }
}
