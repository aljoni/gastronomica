package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.MoistureLaw.*;
import static org.gastronomica.PoreBalance.*;
import static org.gastronomica.Component.*;

/** Conservative split exchanges through actual radial overlap of moving cells. */
final class RingExchange {
    double heat,water,air,vapor,loss,correction;
    RingExchange(AnnularBody.Traffic t) {
        heat=t.heatJ(); water=t.liquidKg(); air=t.airKg(); vapor=t.vaporKg();
        loss=t.shapeLossJ(); correction=t.maxCorrectionK();
    }
    AnnularBody.Traffic total() { return new AnnularBody.Traffic(heat,water,air,vapor,loss,correction); }

    static final class Mesh {
        final double[] r;
        final double[][] ledge,z,exposed;
        final Cavities.Section[][] shape;
        Mesh(CellularSlab[] rings,double[] radii) {
            r=radii;
            int n=rings.length,m=rings[0].cells.length;
            exposed=new double[n][m]; z=new double[n][m+1]; ledge=new double[n][m];
            shape=new Cavities.Section[n][];
            for(int i=0;i<n;i++) {
                var s=rings[i];
                shape[i]=Cavities.geometry(s.cells,s.cavities,s.tin);
                for(int j=0;j<m;j++) z[i][j+1]=z[i][j]+s.cells[j].volume()/s.tin.areaM2();
            }
            for(int i=0;i<n;i++) for(int k:new int[]{i-1,i+1}) if(k>=0) {
                for(int j=0;j<m;j++) {
                    double a=max(z[i][j],k<n?z[k][m]:rings[i].tin.rimM()), b=z[i][j+1];
                    var gap=shape[i][j];
                    double width=gap.gapHighM()-gap.gapLowM();
                    if(width>0) exposed[i][j]+=r[max(i,k)]/(r[i]+r[i+1])*overlap(a,b,gap.gapLowM(),gap.gapHighM())/width;
                    if(k<n) ledge[i][j]+=2*PI*r[max(i,k)]*max(0,b-a-overlap(a,b,gap.gapLowM(),gap.gapHighM()));
                }
            }
        }
    }
    private static double overlap(double a,double b,double c,double d) { return max(0,min(b,d)-max(a,c)); }
    void transmit(Mesh mesh,CellularSlab[] s,double dt) {
        if(dt==0) return;
        // Symmetric sweep over ring interfaces. At each interface match physical heights.
        for(int pass=0;pass<2;pass++) for(int k=1;k<s.length;k++) {
            int u=pass==0?k:s.length-k;
            double[] a=mesh.z[u-1],b=mesh.z[u];
            int m=a.length-1;
            for(int i=0,j=0;i<m && j<m;) {
                double bot=max(a[i],b[j]),top=min(a[i+1],b[j+1]);
                if(top>bot) {
                    var l=mesh.shape[u-1][i]; var r=mesh.shape[u][j];
                    double x=overlap(bot,top,l.gapLowM(),l.gapHighM());
                    double y=overlap(bot,top,r.gapLowM(),r.gapHighM());
                    double both=overlap(bot,top,max(l.gapLowM(),r.gapLowM()),min(l.gapHighM(),r.gapHighM()));
                    double wet=max(0,top-bot-x-y+both);
                    pair(s[u-1],i,s[u],j,.5*(mesh.r[u]-mesh.r[u-1]),.5*(mesh.r[u+1]-mesh.r[u]),
                            PI*mesh.r[u]*dt,wet,top-bot,l.gapHighM()-l.gapLowM(),r.gapHighM()-r.gapLowM());
                }
                int turn=Double.compare(a[i+1],b[j+1]);
                if(turn<=0) i++;
                if(turn>=0) j++;
            }
        }
    }
    // Analytic decay of a two-storage difference with frozen conductance.
    static double transfer(double left,double right,double ca,double cb,double conductanceTime) {
        double b=1/ca+1/cb;
        return (left-right)*(-expm1(-b*conductanceTime))/b;
    }
    private void pair(CellularSlab left,int i,CellularSlab right,int j,double la,double lb,
                      double perimeterTime,double wet,double full,double ga,double gb) {
        var a=left.cells[i]; var b=right.cells[j];
        var src=left.properties();
        double ta=a.b.temperatureC,tb=b.b.temperatureC;
        double va=a.volume(),vb=b.volume();
        // Radial liquid and thermal paths use the remaining porous matrix.
        // Full volumes below are used only in the gas area approximation.
        double ma=va-ga*left.tin.areaM2(),mb=vb-gb*right.tin.areaM2();
        double da=src.diffusion(ta)*a.dry/ma,db=src.diffusion(tb)*b.dry/mb;
        double liquid=da>0 && db>0 ? transfer(a.b.kg(WATER)/a.dry,b.b.kg(WATER)/b.dry,
                a.dry,b.dry,perimeterTime*wet/(la/da+lb/db)):0;
        double g=perimeterTime*wet/(la/src.conductivity(a.b,ma)+lb/src.conductivity(b.b,mb));
        double q=transfer(ta,tb,a.heatCapacity(),b.heatCapacity(),g);
        // Ideal mixture. Exchange total molar content first, then a binary counterflux.
        double ha=a.ref*a.x,hb=b.ref*b.x,phi=ha/va,phj=hb/vb;
        double ka=ha/(ta+K0),kb=hb/(tb+K0);
        var law=left.cavities.law();
        if(law.fixedChannels()) phi=phj=1;
        double scale=perimeterTime*full*(a.p+b.p)/(ta+tb+2*K0);
        double f=transfer(a.p,b.p,ka,kb,scale*law.permeabilityM2()/PoreFlow.MU/(la/(phi*phi)+lb/(phj*phj)));
        double na=a.air*RA+a.vap*RV,nb=b.air*RA+b.vap*RV;
        double ya=a.air*RA/na,yb=b.air*RA/nb;
        double adv=f*(f>=0?ya:yb);
        double diff=transfer((a.air*RA-adv)/(na-f),(b.air*RA+adv)/(nb+f),na-f,nb+f,
                scale*law.diffusivityM2s()/(la/(phi*sqrt(phi))+lb/(phj*sqrt(phj))));
        double dry=(adv+diff)/RA,steam=(f-adv-diff)/RV;
        double e=q+liquid*WATER.cp()*(liquid>=0?ta:tb)+dry*CA*(dry>=0?ta:tb)+steam*vaporH(steam>=0?ta:tb);
        heat+=abs(q); water+=abs(liquid); air+=abs(dry); vapor+=abs(steam);
        apply(left,a,-liquid,-dry,-steam,-e);
        apply(right,b,liquid,dry,steam,e);
    }
    private static void apply(CellularSlab owner,Cell c,double water,double air,double vapor,double joules) {
        double before=c.storage();
        c.b.setKg(WATER,c.b.kg(WATER)+water);
        c.air+=air; c.vap+=vapor;
        double t=c.b.temperatureC+(before+joules-c.storage())/c.heatCapacity();
        if(!(c.b.kg(WATER)>=0 && c.air>0 && c.vap>=0 && t>=.01 && t<=275))
            throw new IllegalStateException("Radial exchange outside domain");
        c.b.temperatureC=c.b.surfaceC=t;
        c.p=(c.air*RA+c.vap*RV)*(t+K0)/(c.ref*c.x);
        owner.receive(water+air+vapor,joules);
    }
}
