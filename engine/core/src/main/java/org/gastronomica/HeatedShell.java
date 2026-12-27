package org.gastronomica;

import java.util.Arrays;
import static java.lang.StrictMath.*;

/** Finite-volume thin shell and co-thermal mobile coating in vessel coordinates.
 * SI units except Celsius. Each face is evaluated once with antisymmetric fluxes.
 * Deliberately independent of any specimen or menu. See wok/Model.md.
 */
final class HeatedShell {
    static final double ROOM=22, OIL_CP=Component.FAT.cp(), RHO=917;
    final int nr, ns, n;
    final double radius, height, dr, da, thickness;
    final double[] x,y,area,steelKg,oil,t,energy,input,take,depth;
    private final double[] delta,dm,head,conductivity,conductance;
    private final int[] a,b;
    private final double[] ratio,edgeWidth;
    private int edges;
    double initialJ, oilInJ, oilInKg, supplyJ, environmentJ, contactJ,peak,minimum, maxFourier;
    int limited;

    HeatedShell(double radius,double height,double thickness,int nr,int ns,boolean ring,double initialC) {
        this.radius=Checks.range("radius",radius,.10,.30);
        this.height=Checks.range("height",height,0,radius);
        this.thickness=Checks.range("wall",thickness,.001,.004);
        if(nr<4 || nr>32 || ns<6 || ns>64) throw new IllegalArgumentException("mesh");
        this.nr=nr; this.ns=ns; n=nr*ns; dr=radius/nr; da=2*PI/ns;
        x=new double[n]; y=new double[n]; area=new double[n]; steelKg=new double[n];
        t=new double[n]; energy=new double[n]; input=new double[n]; take=new double[n];
        depth=new double[n];oil=new double[n]; delta=new double[n]; dm=new double[n];
        head=new double[n]; conductivity=new double[n]; conductance=new double[n];
        a=new int[2*n]; b=new int[2*n]; ratio=new double[2*n]; edgeWidth=new double[2*n];
        double norm=0;
        peak=minimum=Checks.range("initialC",initialC,20,300);
        for(int i=0;i<nr;i++){
            double r=(i+.5)*dr, stretch=metric(r);
            for(int j=0;j<ns;j++){
                int k=i*ns+j;
                x[k]=r*cos((j+.5)*da);
                y[k]=level(r);
                area[k]=r*dr*da*stretch;
                steelKg[k]=7850*area[k]*thickness;
                t[k]=initialC; initialJ+=energy[k]=steelKg[k]*sensible(t[k]);
                double offset=ring?(r-.51*radius)/(.245*radius):r/(.485*radius);
                norm+=input[k]=area[k]*exp(-.5*offset*offset);
                edge(k,i*ns+(j+1)%ns,dr*stretch,r*da);
                if(i+1<nr)edge(k,k+ns,(i+1)*dr*da,dr*metric((i+1)*dr));
            }
        }
        for(int i=0;i<n;i++)input[i]/=norm;
    }
    double level(double r){return height*(r/radius)*(r/radius);}
    double metric(double r){return hypot(1,2*height*r/(radius*radius));}
    private void edge(int p,int q,double length,double distance){
        a[edges]=p; b[edges]=q; edgeWidth[edges]=length; ratio[edges++]=length/distance;
    }
    // EN 1993-1-2:2005 carbon steel, including the integral of cp over °C.
    static double cp(double c){return 425+c*(.773+c*(-.00169+c*2.22e-6));}
    static double sensible(double c){return c*(425+c*(.3865+c*(-.00169/3+c*5.55e-7)));}
    private void invert(int i){
        double v=t[i],m=steelKg[i],oa=oil[i]*OIL_CP;
        for(int k=0;k<5;k++){
            double d=(energy[i]-m*sensible(v)-oa*v)/(m*cp(v)+oa);
            v+=d;
            if(abs(d)<1e-12)break;
        }
        if(!(v>=19.999 && v<=300))throw new IllegalStateException("Shell outside 20–300 °C study range. Reset.");
        t[i]=v; depth[i]=oil[i]/(RHO*area[i]);
        peak=max(peak,v); minimum=min(minimum,v);
    }
    int tile(double u,double v){
        double theta=atan2(v,u);
        if(theta<0)theta+=2*PI;
        return min(nr-1,(int)(hypot(u,v)/dr))*ns+min(ns-1,(int)(theta/da));
    }
    // Initial ring coating. Add ambient enthalpy, never just prescribe a new film temperature.
    void coat(double kg){
        Checks.range("oil kg",kg,0,.02);
        oilInKg+=kg; oilInJ+=kg*ROOM*OIL_CP;
        double norm=0;
        for(int i=0;i<n;i++){
            double u=((i/ns+.5)*dr/radius-.59)/.105;
            norm+=delta[i]=area[i]*exp(-.5*u*u);
        }
        peak=0; minimum=Double.POSITIVE_INFINITY;
        for(int i=0;i<n;i++){
            double add=kg*delta[i]/norm;
            oil[i]+=add;energy[i]+=add*ROOM*OIL_CP;
            invert(i);
        }
    }
    double filmH(int i){
        double wet=min(1,depth[i]/.0001);
        return (1-wet)*310+wet/(1.0/600+depth[i]/.17);
    }
    void step(double dt,double watts,double pitch){
        Checks.range("step",dt,1e-6,.02);Checks.range("absorbed W",watts,0,2400);
        double s=sin(pitch),c=cos(pitch);
        Arrays.fill(conductance,0);Arrays.fill(dm,0);
        for(int i=0;i<n;i++){
            double v=t[i];
            conductivity[i]=54-.0333*v;
            head[i]=s*x[i]+c*(y[i]+depth[i]);
            double gain=dt*area[i]*(20*(ROOM-v)+.8*5.670374419e-8*(pow(ROOM+273.15,4)-pow(v+273.15,4)));
            environmentJ+=gain; contactJ+=take[i];
            delta[i]=dt*watts*input[i]+gain-take[i];take[i]=0;
        }
        supplyJ+=dt*watts;
        for(int e=0;e<edges;e++){
            int i=a[e],j=b[e];
            double g=thickness*ratio[e]*2/(1/conductivity[i]+1/conductivity[j]);
            conductance[i]+=g;conductance[j]+=g;
            double q=g*dt*(t[j]-t[i]);
            delta[i]+=q;delta[j]-=q;
            if(oilInKg==0 || head[i]==head[j])continue;
            int donor=head[i]>head[j]?i:j, dest=i+j-donor;
            double h=depth[donor];
            if(h<=0)continue;
            // Gravity lubrication flux, capped by the inviscid head and local donor inventory.
            double dh=abs(head[i]-head[j]);
            double visc=RHO*9.81*h*h*h*ratio[e]*dh/(3*.009);
            double vol=min(visc,h*edgeWidth[e]*sqrt(2*9.81*dh));
            // Each of at most four edges can relax at most 1/8 of a head
            // difference on either side. At fixed pitch the depth-to-head
            // Jacobian is cos(pitch)/area per transferred volume. This leaves
            // at least half of every head on its diagonal, preventing alternating
            // deep pools even where the explicit cubic flux is very stiff.
            double stable=.125*RHO*min(area[i],area[j])*dh/max(1e-12,c);
            double m=min(stable,min(.20*oil[donor],dt*RHO*vol));
            if(m<dt*RHO*visc)limited++;
            dm[donor]-=m;dm[dest]+=m;
            double adv=m*OIL_CP*t[donor];
            delta[donor]-=adv;delta[dest]+=adv;
        }
        peak=0;minimum=Double.POSITIVE_INFINITY;
        for(int i=0;i<n;i++){
            double f=dt*conductance[i]/(steelKg[i]*cp(t[i]));
            if(!(f<.90))throw new IllegalArgumentException("Use smaller shell step");
            maxFourier=max(maxFourier,f);
            oil[i]+=dm[i];energy[i]+=delta[i];
            if(!(oil[i]>=0))throw new IllegalStateException("Negative film");
            invert(i);
        }
    }
}
