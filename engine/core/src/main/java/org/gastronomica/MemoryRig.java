package org.gastronomica;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Ideal drain harness feeding a separate shallow tray. SI except Celsius. Single owner. */
public final class MemoryRig {
    public static final double DROP=.006, SIDE=.032, ACCESS=.000025, G=9.81;
    private static final int MAGIC=0x4d523101;
    private MemoryBody solid;
    private GravityFilm tray;
    private double pipe;
    // m is the number of film cells per side. User-facing defaults keep it separate from n.
    public MemoryRig(int n,boolean memory,boolean contact,double step,int m){
        if(m<=0||m%8!=0)throw new IllegalArgumentException("Tray dimension must be a positive multiple of eight");
        solid=new MemoryBody(n,G,step,MemoryBody.DRAG,contact,memory);
        tray=new GravityFilm(m,m,SIDE/m,900,1000,60000,1,100);
    }
    private MemoryRig(MemoryBody s,GravityFilm t,double loss){solid=s;tray=t;pipe=loss;}
    /** Views for inspection only. Never advance either subsystem separately. */
    public MemoryBody body(){return solid;}
    public GravityFilm film(){return tray;}
    public double linkLoss(){return pipe;}
    public double heat(){return solid.heat()+tray.heat();}
    public double time(){return solid.time();}
    public double massError(){return tray.mass()-solid.exportedKg();}
    public double residual(){
        return solid.thermal()+solid.elastic()+solid.gravityChange()+solid.dragLoss()+
            tray.enthalpy()+tray.gravity()-G*DROP*tray.mass()+tray.dissipation()+pipe-solid.work()-heat();
    }
    public double originError(int label){
        double[] z=solid.withdrawal();
        double sum=0;
        int n=solid.resolution();
        for(int i=0;i<z.length;i++){
            // Label the original lower and upper halves. Bisected cells split equally.
            double lower=Math.min(1,Math.max(0,.5*n-i/(n*n)));
            sum+=z[i]*(label==0?lower:1-lower);
        }
        return (label==0?tray.origin0():tray.origin1())-sum*solid.activeKg();
    }
    private void audit(){
        if(!(Math.abs(massError())<1e-12 && Math.abs(originError(0))<1e-12 &&
            Math.abs(originError(1))<1e-12 && Math.abs(residual())<1e-8 &&
            Math.abs(solid.residual())<1e-8 && Math.abs(tray.time()-time())<1e-8 &&
            Math.abs(tray.enthalpy()-tray.heat()-solid.exportedHeat())<1e-8 &&
            pipe>=0 && Math.abs(pipe+tray.lift()-G*DROP*tray.mass()-solid.exportedPotential())<1e-10))
            throw new ArithmeticException("Rig balance or time mismatch");
    }
    /** One complete call commits or rolls back both systems. No kinetic storage. */
    public void advance(double seconds,double bath,double load,double access,double interval){
        if(!(seconds>0&&Double.isFinite(seconds)&&access>=0&&access<=.0001&&interval>0&&interval<=1))
            throw new IllegalArgumentException("Unsupported exposure or manifold setting");
        int count=(int)Math.ceil(seconds/interval);
        double dt=seconds/count;
        if(!(dt>0&&dt<=interval*(1+1e-12)))throw new IllegalArgumentException("Time partition");
        byte[] before=checkpoint();
        try{
            for(int k=0;k<count;k++){
                solid.advance(dt,bath,load);
                if(access>0) discharge(dt,access);
                tray.step(dt,bath);
            }
            audit();
        }catch(RuntimeException ex){
            MemoryRig prior=restore(before);
            solid=prior.solid;tray=prior.tray;pipe=prior.pipe;
            throw ex;
        }
    }
    // Ideal parallel drains. Uniform pressure at the common manifold determined
    // by mean hydrostatic backpressure of the receiving strip. Uniform distributor.
    private void discharge(double dt,double access){
        int n=solid.resolution(),m=tray.nx();
        if (m%8!=0)throw new IllegalArgumentException("Use multiples of eight for the distributor");
        int ports=(m/8)*(m/2);
        double surface=0,peak=0;
        for(int j=m/4;j<3*m/4;j++)for(int x=0;x<m/8;x++){
            double h=tray.height(j*m+x);
            surface+=h/ports;
            peak=Math.max(peak,h);
        }
        double origin0=0,origin1=0,energy=0,fall=0,min=Double.POSITIVE_INFINITY;
        for(int i=0;i<n*n*n;i++){
            if(solid.mobileKg(i)==0)continue;
            double head=DROP+solid.elevation(i);
            if(head<=peak)continue;
            double fraction=-Math.expm1(-access*900*G*(head-surface)*dt);
            var part=solid.withdraw(i,fraction);
            if(part.mass()==0)continue;
            min=Math.min(min,head);
            double lower=Math.min(1,Math.max(0,.5*n-i/(n*n)));
            origin0+=lower*part.mass();
            origin1+=(1-lower)*part.mass();
            energy+=part.heat();
            fall+=part.gravitational()+part.mass()*G*DROP;
        }
        if(origin0+origin1==0)return;
        if(peak+(origin0+origin1)/(900*ports*tray.dx()*tray.dx())>min)
            throw new ArithmeticException("Port backwater during split step. Refine transfer interval");
        double before=tray.lift();
        for(int j=m/4;j<3*m/4;j++)for(int x=0;x<m/8;x++)
            tray.add(j*m+x,origin0/ports,origin1/ports,energy/ports);
        double dissipated=fall-(tray.lift()-before);
        if(!(dissipated>=0))throw new ArithmeticException("Unfunded lift");
        pipe+=dissipated;
    }
    private static byte[] hash(byte[] b,int len){
        try{
            var d=MessageDigest.getInstance("SHA-256");d.update(b,0,len);return d.digest();
        }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    public byte[] checkpoint(){
        byte[] a=solid.checkpoint(),b=tray.checkpoint();
        var buf=ByteBuffer.allocate(Math.addExact(52,Math.addExact(a.length,b.length)));
        buf.putInt(MAGIC).putDouble(pipe).putInt(a.length).putInt(b.length).put(a).put(b);
        buf.put(hash(buf.array(),buf.position()));
        return buf.array();
    }
    public static MemoryRig restore(byte[] data){
        int end=data.length-32;
        var buf=ByteBuffer.wrap(data);
        if(end<20||buf.getInt()!=MAGIC||!MessageDigest.isEqual(hash(data,end),Arrays.copyOfRange(data,end,data.length)))
            throw new IllegalArgumentException("Invalid rig checkpoint");
        double loss=buf.getDouble();
        int a=buf.getInt(),b=buf.getInt();
        if(a<=0||b<=0||20L+a+b!=end)throw new IllegalArgumentException("Rig record length");
        var s=MemoryBody.restore(Arrays.copyOfRange(data,20,20+a));
        var f=GravityFilm.restore(Arrays.copyOfRange(data,20+a,end));
        if(!(s.rigCompatible()&&f.nx()%8==0&&f.nx()==f.nz()&&f.dx()==SIDE/f.nx()&&f.rho()==900&&f.cp()==1000&&f.offset()==60000&&
             f.mu()==1&&f.conductance()==100))throw new IllegalArgumentException("Incompatible tray");
        for(int i=0;i<f.nx()*f.nz();i++)if(f.blocked(i))throw new IllegalArgumentException("Unexpected barrier");
        var result=new MemoryRig(s,f,loss);
        result.audit();
        return result;
    }
}
