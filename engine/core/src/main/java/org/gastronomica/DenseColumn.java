package org.gastronomica;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * Isobaric synthetic dilatometer. Equal original masses, constant area, compliant top.
 * Each material layer has a separately metered side takeoff. No pressure or drainage law.
 * Energy is enthalpy relative to all solid at 15 C. Thread confined.
 */
public final class DenseColumn {
    public static final String VERSION="dense-stack/1";
    private static final long MAGIC=0x44454e5345000001L;
    private static final double REF=15;
    private static void check(boolean ok,String why) {
        if(!ok)throw new IllegalArgumentException(why);
    }
    private static double finite(double x) {
        check(Double.isFinite(x),"Non-finite physical value");
        return x;
    }
    private static double positive(double x) {
        check(finite(x)>0,"Expected positive quantity");
        return x;
    }
    /** Constant intrinsic densities in kg/m3, common heat capacity, uniform transition spectrum. */
    public record Material(double convertible,double matrixDensity,double crystalDensity,double liquidDensity,
            double cpJkgK,double latentJkg,double lowC,double highC,double conductivityWmK) {
        public Material {
            check(convertible>=0 && convertible<=1,"Convertible mass fraction");
            positive(matrixDensity);
            positive(crystalDensity);
            positive(liquidDensity);
            positive(cpJkgK);
            positive(latentJkg);
            check(lowC>-273.15,"Transition outside temperature domain");
            positive(highC-lowC);
            positive(conductivityWmK);
        }
    }
    /** Positive infinity denotes perfect contact. A zero coefficient insulates the base. */
    public record Drive(double bathC,double contactWm2K,double perSecond) {
        public Drive {
            check(finite(bathC)>-273.15 && contactWm2K>=0 && finite(perSecond)>=0,"Invalid drive");
            if(contactWm2K==0)contactWm2K=0; // canonical positive zero in reciprocal
        }
    }
    /** Fractions w and f refer to the original convertible population, solidKg excludes matrix. */
    public record Cell(double temperatureC,double w,double f,double matrixKg,double solidKg,
                       double liquidKg,double enthalpyJ,double thicknessM) {}
    /** Mean is over equal initial masses. Current mass weights change upon extraction. */
    public record Balance(double meanC,double solidKg,double liquidKg,double receiverKg,double volumeM3,
                          double insideJ,double bathJ,double receiverJ,double errorJ) {}

    private final Material p;
    private final int n;
    private final double m,totalMass,area,initialC,initialJ;
    private double[] heat,draw,nextHeat,nextDraw;
    private final double[] t,dx,g;
    private double clock,bath,out;
    private long steps;

    public DenseColumn(Material material,int layers,double massKg,double areaM2,double startC) {
        check(layers>0 && material!=null && finite(startC)>-273.15,"Invalid initial state");
        p=material;
        n=layers;
        totalMass=positive(massKg); m=positive(totalMass/n);
        area=positive(areaM2);
        initialC=startC;
        double h=finite(m*(p.cpJkgK*(startC-REF)+p.convertible*p.latentJkg*spectrum(startC)));
        initialJ=finite(n*h);
        heat=new double[n];
        draw=new double[n];
        nextHeat=new double[n];
        nextDraw=new double[n];
        t=new double[n];
        dx=new double[n];
        g=new double[n];
        Arrays.fill(heat,h);
        validate(heat,draw,0,0);
        check(Math.abs(invert(h,0)-startC)<=1e-8,"Initial enthalpy lacks temperature resolution");
    }

    public int layers(){return n;}
    public double seconds(){return clock;}
    public long steps(){return steps;}
    private double spectrum(double temp) {
        if(temp<=p.lowC)return 0;
        if(temp>=p.highC)return 1;
        return (temp-p.lowC)/(p.highC-p.lowC);
    }
    private double phase(double temp,double w) {
        return p.convertible==0 ? 0 : Math.max(w,spectrum(temp));
    }
    private double invert(double h,double w) {
        double cp=p.cpJkgK*(1-p.convertible*w);
        double range=p.highC-p.lowC;
        double left=p.lowC+range*w;
        double l=p.latentJkg*p.convertible;
        double specific=h/m;
        if(specific<=cp*(left-REF) || l==0)return REF+specific/cp;
        if(specific>=cp*(p.highC-REF)+l*(1-w))return REF+(specific-l*(1-w))/cp;
        return left+(specific-cp*(left-REF))/(cp+l/range);
    }
    private double volume(double f,double w) {
        return m*((1-p.convertible)/p.matrixDensity+p.convertible*
                ((1-f)/p.crystalDensity+(f-w)/p.liquidDensity));
    }
    public Cell cell(int i) {
        double w=draw[i],temp=invert(heat[i],w),f=phase(temp,w),a=m*p.convertible;
        return new Cell(temp,w,f,m*(1-p.convertible),a*(1-f),a*(f-w),heat[i],volume(f,w)/area);
    }
    public Balance balance() {
        double mean=0,solid=0,liquid=0,taken=0,v=0,h=0;
        for(int i=0;i<n;i++){
            Cell c=cell(i);
            mean+=c.temperatureC;
            solid+=c.solidKg;
            liquid+=c.liquidKg;
            taken+=m*p.convertible*c.w;
            v+=area*c.thicknessM;
            h+=heat[i];
        }
        return new Balance(mean/n,solid,liquid,taken,v,h,bath,out,h+out-initialJ-bath);
    }
    private void validate(double[] h,double[] w,double q,double export) {
        double total=0;
        for(int i=0;i<n;i++){
            check(w[i]>=0 && w[i]<=1 && p.convertible*w[i]<1 && (p.convertible>0 || w[i]==0),
                    "Extraction or residual support invalid");
            double temp=finite(invert(h[i],w[i]));
            double f=phase(temp,w[i]);
            check(temp>-273.15 && f>=w[i] && f<=1,"Invalid phase or temperature");
            positive(volume(f,w[i])/area);
            total+=h[i];
        }
        check(Math.abs(total+export-initialJ-q)<=1e-8,"Column heat budget outside test domain");
    }

    /** Conservative explicit heat step then isothermal withdrawal, committed only on success. */
    public void step(double dt,Drive d) {
        double later=finite(clock+positive(dt));
        check(later>clock && steps<Long.MAX_VALUE,"Unresolved time");
        check(p.convertible<1 || d.perSecond==0,"Metered stack needs residual support");
        for(int i=0;i<n;i++){
            t[i]=invert(heat[i],draw[i]);
            dx[i]=volume(phase(t[i],draw[i]),draw[i])/area;
            double r=dx[i]/(2*p.conductivityWmK);
            g[i]=i>0 ? area/(r+dx[i-1]/(2*p.conductivityWmK)) : area/(r+1/d.contactWm2K);
            nextHeat[i]=heat[i];
        }
        double input=0,carried=0;
        double rate=-StrictMath.expm1(-finite(d.perSecond*dt));
        for(int i=0;i<n;i++){
            double c=m*(1-p.convertible*draw[i])*p.cpJkgK;
            check(dt*(g[i]+(i+1<n?g[i+1]:0))<=c,"Explicit heat step exceeds current layer capacity");
            double joules=dt*g[i]*((i>0?t[i-1]:d.bathC)-t[i]);
            nextHeat[i]+=joules;
            if(i>0)nextHeat[i-1]-=joules;
            else input=joules;
        }
        for(int i=0;i<n;i++){
            double temp=invert(nextHeat[i],draw[i]);
            double f=phase(temp,draw[i]);
            nextDraw[i]=draw[i]+rate*(f-draw[i]);
            check(nextDraw[i]>=draw[i] && nextDraw[i]<=f,"Exceeded mobile inventory");
            double dm=m*p.convertible*(nextDraw[i]-draw[i]);
            double exported=dm*(p.latentJkg+p.cpJkgK*(temp-REF));
            nextHeat[i]-=exported;
            if(nextDraw[i]!=draw[i]){
                double after=invert(nextHeat[i],nextDraw[i]);
                check(Math.abs(after-temp)<=1e-8 && Math.abs(phase(after,nextDraw[i])-f)<=1e-10,
                        "Insufficient precision for isothermal withdrawal");
            }
            carried+=exported;
        }
        validate(nextHeat,nextDraw,bath+input,out+carried);
        double[] swap=heat;
        heat=nextHeat;
        nextHeat=swap;
        swap=draw;
        draw=nextDraw;
        nextDraw=swap;
        clock=later;
        steps++;
        bath+=input;
        out+=carried;
    }

    private static byte[] digest(byte[] data) {
        try {
            var hash=MessageDigest.getInstance("SHA-256");
            hash.update(data,0,data.length-32);
            return hash.digest();
        } catch(NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
    /** Full, big-endian scientific state. The digest detects accidental corruption only. */
    public byte[] checkpoint() {
        var b=ByteBuffer.allocate(Math.addExact(172,Math.multiplyExact(16,n)));
        b.putLong(MAGIC).putInt(n).putLong(steps);
        for(double x:new double[]{p.convertible,p.matrixDensity,p.crystalDensity,p.liquidDensity,p.cpJkgK,
                p.latentJkg,p.lowC,p.highC,p.conductivityWmK,totalMass,area,initialC,clock,bath,out})b.putDouble(x);
        for(int i=0;i<n;i++)b.putDouble(heat[i]).putDouble(draw[i]);
        b.put(digest(b.array()));
        return b.array();
    }
    public static DenseColumn restore(byte[] bytes) {
        check(bytes.length>=188 && Arrays.equals(digest(bytes),Arrays.copyOfRange(bytes,bytes.length-32,bytes.length)),
                "Damaged dense column record");
        var b=ByteBuffer.wrap(bytes);
        check(b.getLong()==MAGIC,"Unsupported dense column version");
        int n=b.getInt();
        check(n>0 && bytes.length==172L+16L*n,"Invalid length");
        long count=b.getLong();
        var p=new Material(b.getDouble(),b.getDouble(),b.getDouble(),b.getDouble(),b.getDouble(),
                b.getDouble(),b.getDouble(),b.getDouble(),b.getDouble());
        double total=b.getDouble();
        var s=new DenseColumn(p,n,total,b.getDouble(),b.getDouble());
        s.steps=count;
        s.clock=finite(b.getDouble());
        check(count>=0 && s.clock>=0 && (count==0)==(s.clock==0),"Invalid clock");
        s.bath=finite(b.getDouble());
        s.out=finite(b.getDouble());
        for(int i=0;i<n;i++){
            s.heat[i]=b.getDouble();
            s.draw[i]=b.getDouble();
        }
        s.validate(s.heat,s.draw,s.bath,s.out);
        return s;
    }
}
