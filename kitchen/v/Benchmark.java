package org.gastronomica;

import java.nio.file.Files;
import java.nio.file.Path;
import static java.lang.StrictMath.*;
import static java.nio.file.StandardOpenOption.CREATE_NEW;

/** Rigid, insulated cylinder. Compare the radial exchange operator with a
 * continuum Neumann eigenfunction, independently averaged on each annulus. */
public final class Benchmark {
    private Benchmark() {}
    private static final double ROOT=3.8317059702075125, R=.032, K=.46, FO=.04, BASE=20;
    private static void require(boolean ok,String what) {
        if(!ok) throw new AssertionError(what);
    }
    // J1 power series. Here 0 <= x <= first positive zero of J1.
    private static double j1(double x) {
        double term=x/2,s=term;
        for(int m=1;m<=30;m++) {
            term*=-.25*x*x/(m*(m+1));
            s+=term;
        }
        return s;
    }
    private static double average(double a,double b) {
        return 2*(b*j1(ROOT*b)-a*j1(ROOT*a))/(ROOT*(b*b-a*a));
    }
    private static double trial(StringBuilder table,String series,int n,int steps,double amplitude) {
        var cat=Ingredients.builtIn();
        var rings=new CellularSlab[n];
        double[] radii=new double[n+1],mode=new double[n];
        double e0=0,m0=0,capacity=0,depth=0;
        for(int i=0;i<n;i++) {
            double a=(double)i/n,b=(i+1.)/n,f=b*b-a*a,area=PI*R*R*f;
            mode[i]=average(a,b);
            radii[i+1]=R*b;
            var mix=new Mixture().add(cat.get("flour"),.02*f,BASE).add(cat.get("milk"),.02*f,BASE);
            var tin=new CellularSlab.Vessel(area,0,.03,10,0,0,0,0);
            var slab=rings[i]=new CellularSlab(mix,tin,BASE,2,.035,
                new CellularSlab.Network(20,15000,5,.016,1500,0,0),new Transport(0,0,K,false),
                MoistureMaterial.defaults(),new Cavities.Law(0,0,.25,.05,0,1));
            for(var c:slab.cells) {
                // Fixed amounts and fixed pore volumes after uniform initialisation.
                double old=c.storage(),t=BASE+amplitude*mode[i];
                c.b.temperatureC=c.b.surfaceC=t;
                c.p=(c.air*PoreBalance.RA+c.vap*MoistureLaw.RV)*(t+PoreBalance.K0)/(c.ref*c.x);
                slab.receive(0,c.storage()-old);
                e0+=c.storage();
                m0+=c.mass();
                if(i==0) { capacity=c.heatCapacity()/c.volume(); depth=2*c.volume()/area; }
                require(abs(c.heatCapacity()/c.volume()/capacity-1)<1e-12,"nonuniform volumetric capacity");
                require(abs(2*c.volume()/area/depth-1)<1e-12,"nonuniform depth");
            }
        }
        double seconds=FO*R*R*capacity/K,dt=seconds/steps;
        var mesh=new RingExchange.Mesh(rings,radii);
        var exchange=new RingExchange(new AnnularBody.Traffic(0,0,0,0,0,0));
        for(int k=0;k<steps;k++) exchange.transmit(mesh,rings,dt);
        double rms2=0,peak=0,e1=0,m1=0,axial=0;
        for(int i=0;i<n;i++) {
            double exact=BASE+amplitude*mode[i]*exp(-ROOT*ROOT*FO);
            for(var c:rings[i].cells) {
                double t=c.b.temperatureC,err=t-exact;
                require(abs(t-BASE)<=abs(amplitude)+1e-12,"extremum");
                rms2+=err*err*(2*i+1.)/(2*n*n);
                peak=max(peak,abs(err));
                axial=max(axial,abs(t-rings[i].cells[0].b.temperatureC));
                m1+=c.mass();
                e1+=c.storage();
            }
        }
        double rms=sqrt(rms2);
        require(m1==m0 && exchange.water==0 && exchange.air==0 && exchange.vapor==0,"mass transport");
        require(abs(e1-e0)<1e-8 && axial<1e-10,"energy or axial symmetry");
        require(amplitude==0 ? exchange.heat==0 && peak==0 : exchange.heat>0,"heat traffic");
        table.append(series+","+n+","+steps+","+seconds+","+dt+","+rms+","+peak+","+(e1-e0)+","+
                (m1-m0)+","+axial+","+exchange.heat+","+capacity+","+depth+"\n");
        return rms;
    }
    public static void main(String[] args) throws Exception {
        require(args.length==1,"Benchmark DEST");
        require(abs(j1(ROOT))<1e-14,"Bessel root");
        var table=new StringBuilder("series,rings,steps,s,dt_s,rms_K,max_K,delta_J,delta_kg,axial_K,traffic_J,capacity_J_m3K,depth_m\n");
        trial(table,"uniform",16,128,0);
        double last=0,order=0,fixed=0;
        for(int n:new int[]{4,8,16,32}) {
            fixed=trial(table,"fixed_steps",n,16,10);
            double error=trial(table,"refined",n,n*n*n/4,10);
            if(n>4) {
                order=log(last/error)/log(2);
                require(order>1.7 && order<2.3,"spatial order "+order);
            }
            last=error;
        }
        for(int steps:new int[]{1,4,16,64,256,1024,4096}) trial(table,"time",16,steps,10);
        var dest=Files.createDirectories(Path.of(args[0]));
        Files.writeString(dest.resolve("benchmark.csv"),table,CREATE_NEW);
        Files.writeString(dest.resolve("benchmark.txt"),
                "Rigid insulated cylinder, first nonconstant radial Neumann mode.\n"+
                "Fourier number "+FO+", J1 root "+ROOT+", residual "+j1(ROOT)+"\n"+
                "32 rings, 16 steps, RMS K "+fixed+"\n"+
                "32 rings, 8192 steps, RMS K "+last+"\n"+
                "Final joint refinement order "+order+"\n",CREATE_NEW);
    }
}
