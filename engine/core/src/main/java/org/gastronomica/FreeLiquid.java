package org.gastronomica;

import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.CancellationException;

/**
 * A synthetic, isothermal-property, incompressible marker/pressure experiment.
 * Dimensions in metres, time in seconds, temperatures in Celsius. The fixed box
 * is impermeable and free slip. Ambient gauge pressure is prescribed on exposed
 * grid faces. No gas dynamics, surface tension, contact-line law or hidden matrix.
 * Mutable and thread-confined. Reuse a completed checkpoint after interruption.
 */
public final class FreeLiquid {
    public static final String VERSION="marker-projection/1";
    public static final double G=9.81, RHO=1000, CP=3000;
    private static final double X=.12, Y=.06, Z=.09;
    private static final int MAGIC=0x464c3101;
    private final int n, nx, ny, nz, sy, sz, cells, markers;
    private final int[] stride, count, wet;
    private final boolean column;
    private final double dx, nu, transfer, stepScale, dm;
    private final double[] pos, vel, temp, gauge, q, rhs, direction, product, diagonal;
    private final double[][] weight, mass, raw, face;
    private double time, degrees, heat, work, viscous, projected, mapping, mismatch, maxDivergence, peakSpeed;
    private long steps, iterations;
    private boolean broken;

    /** n even cells per 30 mm. Column releases at t=0, otherwise a level pool. */
    public FreeLiquid(int n,boolean column) { this(n,column,.0001,.4,1); }

    /**
     * Independent controls for kinematic viscosity in m²/s, dimensionless
     * particle-transfer filter rate and timestep cap multiplier in (0,1].
     * A positive infinite filter rate selects pure PIC.
     */
    public FreeLiquid(int n,boolean column,double viscosity,double filter,double stepScale) {
        if(n<2 || n%2!=0 || !(viscosity>=0 && viscosity<=.01) ||
                !(filter>=0) || !(stepScale>0 && stepScale<=1)) throw new IllegalArgumentException("Invalid liquid controls");
        this.n=n; this.column=column; nu=viscosity; transfer=filter; this.stepScale=stepScale;
        dx=.03/n; dm=RHO*markerVolume();
        long scale=Math.multiplyExact(Math.multiplyExact((long)n,n),n);
        markers=Math.toIntExact(Math.multiplyExact(scale,column?16:64));
        nx=4*n; ny=2*n; nz=3*n;
        sy=nx+2; sz=Math.multiplyExact(sy,ny+2); cells=Math.multiplyExact(sz,nz+2);
        if(estimatedBytes(n,column)>Runtime.getRuntime().maxMemory()/2)
            throw new IllegalArgumentException("Insufficient heap allowance for liquid grid and restart");
        stride=new int[]{1,sy,sz};
        count=new int[cells]; wet=new int[cells];
        q=new double[cells]; rhs=new double[cells]; direction=new double[cells];
        product=new double[cells]; diagonal=new double[cells];
        weight=new double[3][cells]; mass=new double[3][cells];
        raw=new double[3][cells]; face=new double[3][cells];
        pos=new double[3*markers]; vel=new double[3*markers]; temp=new double[markers]; gauge=new double[markers];
        int m=0;
        for(int k=0;k<(column?4:2)*n;k++) for(int j=0;j<(column?2:4)*n;j++) for(int i=0;i<(column?2:8)*n;i++){
            pos[3*m]=(i+.5)*dx/2;
            pos[3*m+1]=(j+.5+(column?n:0))*dx/2;
            pos[3*m+2]=(k+.5)*dx/2;
            temp[m]=20;
            gauge[m]=RHO*G*dx*((column?2:1)*n-k/2-.5);
            m++;
        }
    }

    /** Working arrays, copies, checkpoint buffers and headroom, excluding stored histories. */
    public static long estimatedBytes(int n,boolean column) {
        if(n<2 || n%2!=0)throw new IllegalArgumentException("Use even resolution");
        long cells=Math.multiplyExact(Math.multiplyExact(4L*n+2,2L*n+2),3L*n+2);
        long particles=Math.multiplyExact(Math.multiplyExact((long)n*n,n),column?16:64);
        return Math.addExact(65536,Math.addExact(Math.multiplyExact(208,cells),Math.multiplyExact(352,particles)));
    }

    public int resolution(){return n;}
    public boolean column(){return column;}
    /** Check that this is a laboratory preset with the expected geometry. */
    public boolean conforms(int scale,boolean released){
        return n==scale && column==released && nu==.0001 && transfer==.4 && stepScale==1;
    }
    public double width(){return X;}
    public double depth(){return Y;}
    public double height(){return Z;}
    public double pitch(){return dx;}
    public double markerVolume(){return dx*dx*dx/8;}
    public double mass(){return markers*dm;}
    public double time(){return time;}
    /** Heat delivered via the fixed, right-hand, near-floor thermostat. */
    public double heat(){return heat;}
    public double residual(){
        double s=0,error=0;
        for(double t:temp){
            double y=t-20-error,b=s+y;
            error=(b-s)-y;s=b;
        }
        return s*dm*CP-heat;
    }
    public double[] xyz(){check();return pos.clone();}
    public double[] velocity(){check();return vel.clone();}
    public double[] temperature(){check();return temp.clone();}
    /** Cell-centre gauge pressure on entry to the last substep, before advection.
     * Initial reading is the hydrostatic state before the release. */
    public double[] pressure(){check();return gauge.clone();}
    /** Persistent origin labels of this one liquid, assigned by initial x half. */
    public double[] origin(){
        double[] o=new double[markers];
        int row=(column?2:8)*n;
        for(int i=0;i<markers;i++)o[i]=i%row<row/2?0:1;
        return o;
    }

    /** Mechanical-energy terms in J. Projection and viscosity are grid losses.
     * The signed transfer and gravity discrepancies are numerical diagnostics.
     * None of the mechanical terms enter the one-way thermal tracer. */
    public record Ledger(long steps,long iterations,double maxDivergence,double peakSpeed,
                         double centreX,double centreY,double centreZ,double kinetic,double potential,
                         double externalWork,double viscousLoss,double projectionLoss,
                         double transferChange,double gravityDiscrepancy,double mechanicalChange,
                         double projectedBudgetResidual,int activeCells,int mostMarkersPerCell) {}

    private double kinetic(){
        double s=0;
        for(double v:vel)s+=v*v;
        return .5*dm*s;
    }
    private double potential(double angle){
        double ax=StrictMath.sin(Math.toRadians(angle)), az=StrictMath.cos(Math.toRadians(angle)), e=0;
        for(int p=0;p<pos.length;p+=3)e+=az*pos[p+2]-ax*pos[p];
        return e*dm*G;
    }
    public Ledger ledger(){
        check();
        double x=0,y=0,z=0;
        int cellsNow=0, most=0;
        Arrays.fill(count,0);
        for(int p=0;p<pos.length;p+=3){
            x+=pos[p]; y+=pos[p+1]; z+=pos[p+2];
            int c=++count[cell(p)];
            if(c==1)cellsNow++;
            most=Math.max(most,c);
        }
        double k=kinetic(), u=potential(degrees), change=k+u-mass()*G*(column?.03:.015)-work;
        return new Ledger(steps,iterations,maxDivergence,peakSpeed,x/markers,y/markers,z/markers,k,u,
                work,viscous,projected,mapping,mismatch,change,change+viscous+projected-mapping-mismatch,cellsNow,most);
    }

    private void check(){if(broken)throw new IllegalStateException("Restore a completed liquid checkpoint");}
    private int cell(int p){
        int i=(int)(pos[p]/dx), j=(int)(pos[p+1]/dx), k=(int)(pos[p+2]/dx);
        if(i>=nx || j>=ny || k>=nz || !(pos[p]>=0 && pos[p+1]>=0 && pos[p+2]>=0))
            throw new IllegalStateException("Marker outside box");
        return i+1+(j+1)*sy+(k+1)*sz;
    }

    // Pressure cells have one ghost layer. Faces are indexed at the lower side
    // of each cell. Their dual volume fractions are 1, 1/2 or 0.
    private int classify(){
        Arrays.fill(count,0);
        for(int p=0;p<pos.length;p+=3)count[cell(p)]++;
        int num=0;
        for(int a=0;a<3;a++){
            Arrays.fill(weight[a],0); Arrays.fill(mass[a],0); Arrays.fill(raw[a],0); Arrays.fill(face[a],0);
        }
        for(int k=1;k<=nz;k++)for(int j=1;j<=ny;j++)for(int i=1;i<=nx;i++){
            int c=i+j*sy+k*sz;
            if(count[c]==0)continue;
            wet[num++]=c;
            double d=0;
            for(int a=0;a<3;a++){
                int l=a==0?i:a==1?j:k, h=a==0?nx:a==1?ny:nz, s=stride[a];
                if(l>1){weight[a][c]+=.5; d+=count[c-s]==0?2:1;}
                if(l<h){weight[a][c+s]+=.5; d+=count[c+s]==0?2:1;}
            }
            diagonal[c]=d;
            if(d==0)throw new IllegalStateException("No pressure boundary");
        }
        if(num==0 || num==nx*ny*nz)throw new IllegalStateException("Need both liquid and gas cells");
        return num;
    }

    // Trilinear transfers. Solid-wall nodes participate as zero normal values.
    // Missing tangential samples (gas or exterior) are omitted and the support
    // renormalised. A point in a wet cell necessarily sees its two faces.
    private final double[] coeff=new double[8];
    private final int[] index=new int[8];
    private double stencil(int p,int a){
        double x=pos[p]/dx+(a==0?1:.5),y=pos[p+1]/dx+(a==1?1:.5),z=pos[p+2]/dx+(a==2?1:.5);
        int i=(int)x,j=(int)y,k=(int)z;
        x-=i; y-=j; z-=k;
        int base=i+j*sy+k*sz;
        double s=0;
        int limit=a==0?nx:a==1?ny:nz;
        for(int t=0;t<8;t++){
            int u=t&1,v=(t>>1)&1,w=t>>2;
            int c=base+u+v*sy+w*sz,l=a==0?i+u:a==1?j+v:k+w;
            double r=0;
            if(weight[a][c]!=0 || ((l==1 || l==limit+1) && i+u>0 && i+u<=nx+(a==0?1:0)
                && j+v>0 && j+v<=ny+(a==1?1:0) && k+w>0 && k+w<=nz+(a==2?1:0)))
                r=(u==0?1-x:x)*(v==0?1-y:y)*(w==0?1-z:z);
            index[t]=c; coeff[t]=r;
            s+=r;
        }
        if(!(s>0))throw new ArithmeticException("No face support");
        return 1/s;
    }
    private void scatter(){
        for(int p=0;p<pos.length;p+=3)for(int a=0;a<3;a++){
            double inv=stencil(p,a);
            for(int j=0;j<8;j++){
                int c=index[j];
                double w=coeff[j]*inv;
                mass[a][c]+=w;raw[a][c]+=w*vel[p+a];
            }
        }
        for(int a=0;a<3;a++)for(int c=0;c<cells;c++){
            if(weight[a][c]==0)raw[a][c]=0;
            else{
                if(!(mass[a][c]>0))throw new ArithmeticException("Unsupported face");
                raw[a][c]/=mass[a][c];
            }
        }
    }
    private double gridEnergy(double[][] f){
        double energy=0;
        for(int a=0;a<3;a++)for(int c=0;c<cells;c++)energy+=weight[a][c]*f[a][c]*f[a][c];
        return energy*(4*dm);
    }

    // Symmetric graph diffusion on face velocities. Free boundaries have
    // zero external graph flux, normal velocities vanish on the fixed walls.
    private void diffuse(double h){
        double factor=nu*h/(dx*dx);
        for(int a=0;a<3;a++)for(int c=0;c<cells;c++){
            double w=weight[a][c];
            if(w==0)continue;
            double u=raw[a][c], lap=0;
            for(int b=0;b<3;b++){
                int s=stride[b];
                for(int sign=-1;sign<=1;sign+=2){
                    int next=c+s*sign;
                    double k=weight[a][next];
                    if(k!=0)lap+=Math.min(w,k)*(raw[a][next]-u);
                    else if(b==a){
                        int loc=a==0?next%sy:a==1?next%sz/sy:next/sz;
                        if(loc==1 || loc==(a==0?nx:a==1?ny:nz)+1)lap-=w*u;
                    }
                }
            }
            face[a][c]=u+lap*(factor/w);
        }
    }

    private double deficit(int c){
        return face[0][c]-face[0][c+1]+face[1][c]-face[1][c+sy]+face[2][c]-face[2][c+sz];
    }
    private double project(int num){
        // Solve Aq = -dx div u, q = dt p / (rho dx).
        Arrays.fill(direction,0); Arrays.fill(q,0);
        double rr=0;
        for(int i=0;i<num;i++){
            int c=wet[i];
            double b=deficit(c);
            direction[c]=rhs[c]=b; rr+=b*b;
        }
        double tolerance=dx*1e-8;
        int it=0;
        while(rr>tolerance*tolerance){
            if(++it>num+32)throw new ArithmeticException("Unresolved pressure residual");
            double pap=0;
            for(int i=0;i<num;i++){
                int c=wet[i];
                product[c]=diagonal[c]*direction[c]
                    -direction[c-1]-direction[c+1]-direction[c-sy]-direction[c+sy]-direction[c-sz]-direction[c+sz];
                pap+=direction[c]*product[c];
            }
            if(!(pap>0))throw new ArithmeticException("Pressure matrix lost definiteness");
            double alpha=rr/pap,next=0;
            for(int i=0;i<num;i++){
                int c=wet[i];
                q[c]+=alpha*direction[c];
                rhs[c]-=alpha*product[c];
                next+=rhs[c]*rhs[c];
            }
            double beta=next/rr;
            for(int i=0;i<num;i++){
                int c=wet[i];direction[c]=rhs[c]+beta*direction[c];
            }
            rr=next;
        }
        double speed=0;
        for(int a=0;a<3;a++)for(int c=0;c<cells;c++)if(weight[a][c]!=0){
            face[a][c]+=(q[c-stride[a]]-q[c])/weight[a][c];
            speed=Math.max(speed,Math.abs(face[a][c]));
        }
        double divergence=0;
        for(int i=0;i<num;i++)divergence=Math.max(divergence,Math.abs(deficit(wet[i]))/dx);
        if(!(divergence<1e-6 && Double.isFinite(speed)))throw new ArithmeticException("Divergence or projected velocity");
        maxDivergence=Math.max(maxDivergence,divergence);
        iterations+=it;
        return speed;
    }

    private void gather(double h){
        double memory=StrictMath.exp(-transfer*StrictMath.sqrt(G*.03)*h/dx);
        double[] v=new double[3];
        double fraction=-StrictMath.expm1(-5*h),supplied=0,error=0;
        for(int p=0;p<pos.length;p+=3){
            int m=p/3;
            gauge[m]=q[cell(p)]*(RHO*dx/h);
            if(pos[p]>X/2 && pos[p+2]<.006){
                double change=(60-temp[m])*fraction;
                temp[m]+=change;
                double y=change-error,b=supplied+y;
                error=(b-supplied)-y;supplied=b;
            }
            double square=0;
            for(int a=0;a<3;a++){
                double inv=stencil(p,a);
                double pic=0,old=0;
                for(int i=0;i<8;i++){
                    int c=index[i];
                    pic+=coeff[i]*face[a][c];old+=coeff[i]*raw[a][c];
                }
                v[a]=pic*inv;
                vel[p+a]=v[a]+memory*(vel[p+a]-old*inv);
                square+=vel[p+a]*vel[p+a];
            }
            for(int a=0;a<3;a++)pos[p+a]+=h*v[a];
            cell(p);
            if(!Double.isFinite(square))throw new ArithmeticException("Nonfinite particle speed");
            peakSpeed=Math.max(peakSpeed,StrictMath.sqrt(square));
        }
        heat+=supplied*CP*dm;
    }

    private double step(double h,double ax,double az){
        int num=classify();
        scatter();
        double m0=kinetic(), u0=potential(degrees), g0=gridEnergy(raw);
        double g1,g2,g3;
        while(true){
            diffuse(h);
            g1=gridEnergy(face);
            for(int c=0;c<cells;c++){
                if(weight[0][c]!=0)face[0][c]+=ax*h;
                if(weight[2][c]!=0)face[2][c]+=az*h;
            }
            g2=gridEnergy(face);
            double max=project(num);
            if(max*h<.24*dx)break;
            h*=.5;
            if(!(time+h>time && h>=1e-12))throw new ArithmeticException("Time underflow");
        }
        g3=gridEnergy(face);
        gather(h);
        viscous+=g0-g1; projected+=g2-g3;
        mapping+=(g0-m0)+(kinetic()-g3);
        mismatch+=(g2-g1)+(potential(degrees)-u0);
        steps++;
        return h;
    }

    /** Positive angles tip the gravity vector toward +x. Elapsed seconds,
     * with the call boundaries part of the reproducible numerical protocol. */
    public void advance(double seconds,double tiltDegrees){
        check();
        double target=time+seconds;
        if(!(seconds>=1e-9 && target>time && Double.isFinite(target) && Math.abs(tiltDegrees)<=45))
            throw new IllegalArgumentException("Duration ≥ 1 ns and tilt within ±45 degrees required");
        broken=true;
        work+=potential(tiltDegrees)-potential(degrees);
        degrees=tiltDegrees;
        double ax=G*StrictMath.sin(Math.toRadians(degrees)), az=-G*StrictMath.cos(Math.toRadians(degrees));
        double cap=stepScale*Math.min(.20*dx/StrictMath.sqrt(G*.06),nu==0?Double.POSITIVE_INFINITY:.12*dx*dx/nu);
        while(time<target){
            if(Thread.currentThread().isInterrupted())throw new CancellationException("Liquid calculation interrupted");
            double left=target-time;
            double h=left/Math.ceil(left/cap);
            if(!(time+h>time && h>=1e-12))throw new ArithmeticException("Time underflow");
            double done=step(h,ax,az);
            time=done==left?target:time+done;
        }
        broken=false;
    }

    private static byte[] digest(byte[] bytes,int n){
        try{
            MessageDigest d=MessageDigest.getInstance("SHA-256");
            d.update(bytes,0,n);return d.digest();
        }catch(NoSuchAlgorithmException e){ throw new IllegalStateException(e); }
    }
    /** Exact, versioned restart. The checksum detects accidental corruption. */
    public byte[] checkpoint(){
        check();
        try{
            var buffer=new ByteArrayOutputStream();
            var d=new DataOutputStream(buffer);
            d.writeInt(MAGIC); d.writeInt(n); d.writeBoolean(column);
            d.writeDouble(nu); d.writeDouble(transfer); d.writeDouble(stepScale);
            d.writeLong(steps);d.writeLong(iterations);
            for(double v:new double[]{time,degrees,heat,work,viscous,projected,mapping,mismatch,maxDivergence,peakSpeed})d.writeDouble(v);
            for(double[] a:new double[][]{pos,vel,temp,gauge})for(double v:a)d.writeDouble(v);
            d.write(digest(buffer.toByteArray(),buffer.size()));
            return buffer.toByteArray();
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    public static FreeLiquid restore(byte[] bytes){
        Objects.requireNonNull(bytes);
        int stop=bytes.length-32;
        if(stop<129 || !MessageDigest.isEqual(digest(bytes,stop),Arrays.copyOfRange(bytes,stop,bytes.length)))
            throw new IllegalArgumentException("Damaged liquid restart");
        try{
            var d=new DataInputStream(new ByteArrayInputStream(bytes,0,stop));
            if(d.readInt()!=MAGIC)throw new IllegalArgumentException("Unknown liquid restart");
            int n=d.readInt();boolean column=d.readBoolean();
            if(n<2 || n>Math.cbrt(Integer.MAX_VALUE/(column?1024:4096)) || 129L+(column?1024L:4096L)*n*n*n!=stop)
                throw new IllegalArgumentException("Liquid restart size");
            var e=new FreeLiquid(n,column,d.readDouble(),d.readDouble(),d.readDouble());
            e.steps=d.readLong(); e.iterations=d.readLong();
            e.time=read(d); e.degrees=read(d); e.heat=read(d); e.work=read(d);
            e.viscous=read(d); e.projected=read(d);e.mapping=read(d);e.mismatch=read(d);
            e.maxDivergence=read(d);e.peakSpeed=read(d);
            if(!(e.time>=0 && Math.abs(e.degrees)<=45 && e.steps>=0 && e.iterations>=0 &&
                    e.maxDivergence>=0 && e.maxDivergence<1e-6 && e.peakSpeed>=0))
                throw new IllegalArgumentException("Invalid liquid record");
            for(double[] a:new double[][]{e.pos,e.vel,e.temp,e.gauge})for(int i=0;i<a.length;i++)a[i]=read(d);
            for(int i=0;i<e.markers;i++){
                e.cell(3*i);
                if(!(e.temp[i]>=20 && e.temp[i]<=60))throw new IllegalArgumentException("Thermal range");
            }
            if(Math.abs(e.residual())>=1e-7)throw new IllegalArgumentException("Thermal ledger mismatch");
            return e;
        }catch(IOException x){throw new IllegalArgumentException("Truncated liquid restart",x);}
    }
    private static double read(DataInput d)throws IOException{
        double v=d.readDouble();
        if(!Double.isFinite(v))throw new IllegalArgumentException("Nonfinite marker state");
        return v;
    }
}
