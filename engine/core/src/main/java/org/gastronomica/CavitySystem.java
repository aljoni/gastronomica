package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.PoreBalance.*;
import static org.gastronomica.MoistureLaw.*;
import static org.gastronomica.Checks.range;

/** Optional communicating ports and a second, unilateral compliance in
 * series with the dilating matrix. All gas stays with labelled cells. */
public final class CavitySystem {
    public record Law(boolean faces,double throatM,double sealM,boolean vent,
                      double normalScale,double gravityMs2,double lateralPa) {
        public Law {
            range("hydraulic aperture",throatM,0,.001);
            range("occluded height",sealM,0,.01);
            range("normal resistance multiplier",normalScale,.01,100);
            range("reference gravity",gravityMs2,0,100);
            range("lateral stiffness",lateralPa,0,1e6);
            if(!faces && (gravityMs2!=0 || lateralPa!=0) || vent && throatM==0)
                throw new IllegalArgumentException("Incompatible mechanisms");
        }
        public static Law reference() { return new Law(true,1.e-5,1.e-4,true,1,9.80665,500); }
    }
    public record Stats(int edges,int components,int linksOpened,int linksClosed,double movedAirKg,
                        double movedVaporKg,double movedJ,double maxJumpPa,double faceJ,
                        double gravityJ,double peakPa) {}
    public record Face(int ring,int cell,int group,double lowerM,double upperM,double reactionPa,
                       double stressPa,double energyJ) {}
    public record Link(int left,int right,double apertureM) {}
    record Memory(double stress,double energy,double reaction) {}
    record Snapshot(Law law,Stats stats,Memory[] sites,Link[] links,double coupling,double deadPa) {}
    private final Law law;
    private final double dead;
    private final int n,m,bands,span;
    private final Memory[] sites;
    private int opened,shut;
    private double air,vapor,heat,peak,coupling;
    private Stats stats;
    private Link[] links;
    private int[] group;
    CavitySystem(Law law,CellularSlab[] s,double kg,double area) {
        this.law=Objects.requireNonNull(law);
        dead=law.gravityMs2*kg/area;
        n=s.length; m=s[0].cells.length; bands=s[0].cavities.law().bands(); span=m/bands;
        if(n<2 || n*m>16384) throw new IllegalArgumentException("Requires 2 or more rings and at most 16384 cells");
        sites=new Memory[n*bands];
        Arrays.fill(sites,new Memory(0,0,0));
        links=new Link[0];
        update(s);
    }
    private CavitySystem(CavitySystem c) {
        law=c.law; dead=c.dead; n=c.n; m=c.m; bands=c.bands; span=c.span;
        sites=c.sites.clone(); opened=c.opened; shut=c.shut;
        air=c.air; vapor=c.vapor; heat=c.heat; peak=c.peak; coupling=c.coupling;
        stats=c.stats; links=c.links; group=c.group;
    }
    CavitySystem branch() { return new CavitySystem(this); }
    Law law() {return law;}
    Stats stats() {return stats;}
    List<Link> links() {return List.of(links);}
    double coupling() {return coupling;}
    double weight(int j) {return dead*(m-j-.5)/m;}
    private double strain(CellularSlab s,int b) {
        int j=s.cavities.plane()[b];
        return j<0?0:max(0,s.cells[j].x-s.cavities.onset()[b])/span;
    }
    private double volume(CellularSlab s) { return s.cells[0].ref*span; }
    private double joint(CellularSlab a,CellularSlab b) {
        return 2*law.lateralPa/(1/volume(a)+1/volume(b));
    }
    private double lateral(CellularSlab[] s) {
        double total=0;
        for(int i=1;i<n;i++) for(int b=0;b<bands;b++) {
            double d=strain(s[i],b)-strain(s[i-1],b);
            total+=.5*joint(s[i],s[i-1])*d*d;
        }
        return total;
    }
    /** Frozen neighbours, local implicit contact. y is opening volume / cell reference volume.
     * Compressible pore ratio z and free gap y share the same pressure and x=z+y. */
    static final class Pair {
        final double y0,k,loss,load,slope,external,oldStress,oldJ,ref;
        double y,dz,reaction,stress,energy,work,loadWork;
        Pair(double y0,double k,double loss,double load,double slope,double external,
             double oldStress,double oldJ,double ref) {
            this.y0=y0; this.k=k; this.loss=loss; this.load=load; this.slope=slope;
            this.external=external; this.oldStress=oldStress; this.oldJ=oldJ; this.ref=ref;
        }
        double solve(double dx,double initial,double bulk) {
            double h=k+loss+slope;
            double trial=initial+bulk*dx-oldStress-load-external-slope*y0;
            y=max(0,y0+trial/(bulk+h));
            dz=dx-(y-y0);
            double p=initial+bulk*dz;
            reaction=y==0?max(0,oldStress-(k+loss)*y0+load+external-p):0;
            return p;
        }
        double tangent(double bulk) {
            double h=k+loss+slope;
            return y==0?bulk:bulk*h/(bulk+h);
        }
        double cost() {
            double change=y-y0;
            stress=oldStress+k*change;
            energy=oldJ+.5*(stress+oldStress)*change*ref;
            loadWork=(external+.5*slope*(y+y0))*change*ref;
            work=energy-oldJ+load*change*ref+loadWork;
            return work;
        }
    }
    Pair[][] prepare(CellularSlab[] s,double dt) {
        if(!law.faces) return null;
        Pair[][] out=new Pair[n][m];
        for(int i=0;i<n;i++) for(int b=0;b<bands;b++) {
            int j=s[i].cavities.plane()[b];
            if(j<0) continue;
            Cell c=s[i].cells[j];
            var mode=s[i].response(j);
            double slope=0,external=0;
            for(int r:new int[]{i-1,i+1}) if(r>=0 && r<n) {
                double k=joint(s[i],s[r])/volume(s[i]);
                slope+=k/span;
                external-=k*strain(s[r],b);
            }
            var old=sites[i*bands+b];
            out[i][j]=new Pair(max(0,c.x-s[i].cavities.onset()[b]),
                    law.normalScale*mode.modulus(c.support),
                    law.normalScale*mode.viscosity(c.b.temperatureC,c.support)/dt,
                    weight(j),slope,external,old.stress,old.energy,c.ref);
        }
        return out;
    }
    double settle(CellularSlab[] s,Pair[][] pairs) {
        if(pairs==null) return 0;
        double linkWork=0;
        for(int i=0;i<n;i++) for(int j=0;j<m;j++) {
            var p=pairs[i][j];
            if(p==null) continue;
            sites[i*bands+j/span]=new Memory(p.stress,p.energy,p.reaction);
            linkWork+=p.loadWork;
        }
        double next=lateral(s);
        double heatBack=linkWork-(next-coupling);
        coupling=next;
        return heatBack;
    }
    List<Face> faces(CellularSlab[] s) {
        List<Face> result=new ArrayList<>();
        for(int i=0;i<n;i++) {
            var geom=s[i].geometry();
            for(int b=0;b<bands;b++) {
                int j=s[i].cavities.plane()[b];
                if(j<0) continue;
                var a=sites[i*bands+b]; var g=geom.get(j);
                result.add(new Face(i,j,group[i*m+j],g.gapLowM(),g.gapHighM(),a.reaction,a.stress,a.energy));
            }
        }
        return List.copyOf(result);
    }
    private static int root(int[] g,int i) {
        while(g[i]!=i) i=g[i];
        return i;
    }
    static int[] groups(boolean[] active,Link[] edges) {
        int[] g=new int[active.length];
        for(int i=0;i<g.length;i++) g[i]=active[i]?i:-1;
        for(var e:edges) if(e.right>=0) {
            int a=root(g,e.left),b=root(g,e.right);
            g[max(a,b)]=min(a,b);
        }
        for(int i=0;i<g.length;i++) if(active[i]) g[i]=root(g,i);
        return g;
    }
    private static long id(Link l) {return ((long)l.left<<32)+(l.right+3);}
    void update(CellularSlab[] s) {
        var all=new ArrayList<Link>();
        boolean[] active=new boolean[n*m];
        double energy=coupling,gravity=0,jump=0;
        var geometry=new Cavities.Section[n][];
        for(int i=0;i<n;i++) geometry[i]=Cavities.geometry(s[i].cells,s[i].cavities,s[i].tin);
        int inter=0;
        for(int i=0;i<n;i++) for(int j=0;j<m;j++) {
            var a=geometry[i][j]; var cell=s[i].cells[j];
            peak=max(peak,cell.p);
            int label=i*m+j;
            if(s[i].cavities.plane()[j/span]==j) {
                energy+=sites[i*bands+j/span].energy;
                gravity+=weight(j)*cell.ref*span*strain(s[i],j/span);
            }
            if(a.gapHighM()<=a.gapLowM()) continue;
            active[label]=true;
            if(law.throatM==0) continue;
            if(i+1<n) for(int k=0;k<m;k++) {
                var b=geometry[i+1][k];
                double h=min(a.gapHighM(),b.gapHighM())-max(a.gapLowM(),b.gapLowM())-law.sealM;
                if(h<=0) continue;
                all.add(new Link(label,(i+1)*m+k,min(h,law.throatM))); inter++;
                jump=max(jump,abs(cell.p-s[i+1].cells[k].p));
            }
            if(law.vent) for(int side:new int[]{-1,1}) {
                int r=i+side;
                if(r<0) continue;
                double top=r==n?s[i].tin.rimM():0;
                if(r<n) for(Cell c:s[r].cells) top+=c.volume()/s[r].tin.areaM2();
                double h=a.gapHighM()-max(a.gapLowM(),top)-law.sealM;
                if(h>0) all.add(new Link(label,side<0?-1:-2,min(h,law.throatM)));
            }
        }
        var past=new HashSet<Long>();
        for(Link e:links) if(e.right>=0) past.add(id(e));
        links=all.toArray(Link[]::new);
        for(Link e:links) if(e.right>=0 && !past.remove(id(e))) opened++;
        shut+=past.size();
        group=groups(active,links);
        int count=0;
        for(int i=0;i<group.length;i++) if(group[i]==i) count++;
        stats=new Stats(inter,count,opened,shut,air,vapor,heat,jump,energy,gravity,peak);
    }
    /** Parallel plate transmissivity for q = sum(mass * specific gas constant).
     * Freeze mean pressure, temperatures, geometry and composition per sweep. */
    static double flow(double a,double b,double ca,double cb,double width,double throat,
                       double length,double kelvin,double dt) {
        double h=width*throat*throat*throat/(12*PoreFlow.MU*length);
        return RingExchange.transfer(a,b,ca,cb,h*dt*(a+b)/(2*kelvin));
    }
    void exchange(CellularSlab[] s,double[] r,Boundary ambient,double dt) {
        for(int pass=0;pass<2;pass++) for(int j=0;j<links.length;j++) {
            var e=links[pass==0?j:links.length-1-j];
            int i=e.left/m;
            boolean out=e.right<0;
            var a=s[i].cells[e.left%m];
            var b=out?null:s[i+1].cells[e.right%m];
            double pa=a.p,pb=out?ATM:b.p;
            double ta=a.b.temperatureC,tb=out?ambient.airC():b.b.temperatureC;
            double ca=a.ref*a.x/(ta+K0),cb=out?Double.POSITIVE_INFINITY:b.ref*b.x/(tb+K0);
            double width=2*PI*r[e.right==-1?i:i+1];
            double length=.5*(r[out?i+1:i+2]-r[i]);
            double f=flow(pa,pb,ca,cb,width,e.apertureM,length,.5*(ta+tb)+K0,.5*dt);
            double ya=a.air*RA/(a.air*RA+a.vap*RV);
            double yb=out?(ATM-ambient.vaporPa())/ATM:b.air*RA/(b.air*RA+b.vap*RV);
            double y=f>0?ya:yb,t=f>0?ta:tb;
            double da=f*y/RA,dv=f*(1-y)/RV,joules=da*CA*t+dv*vaporH(t);
            RingExchange.apply(s[i],a,0,-da,-dv,-joules);
            if(out) s[i].outlet(da,dv,joules);
            else {
                RingExchange.apply(s[i+1],b,0,da,dv,joules);
                air+=abs(da); vapor+=abs(dv); heat+=abs(joules);
            }
        }
    }
    Snapshot save() {return new Snapshot(law,stats,sites,links,coupling,dead);}
    static CavitySystem restore(Snapshot f,CellularSlab[] s,double mass,double area) {
        var a=new CavitySystem(f.law,s,mass,area);
        var st=f.stats;
        if(f.deadPa!=a.dead || f.sites.length!=a.sites.length || st.movedAirKg<0 || st.movedVaporKg<0 ||
                st.movedJ<0 || st.linksOpened<0 || st.linksClosed<0 || st.linksOpened-st.linksClosed!=st.edges)
            throw new IllegalArgumentException("Inconsistent cavity traffic");
        for(int l=0;l<f.sites.length;l++) {
            var site=f.sites[l];
            var ring=s[l/a.bands]; int band=l%a.bands,j=ring.cavities.plane()[band];
            if(site.energy< -1.e-10 || site.reaction<0 ||
                    ((j<0 || !f.law.faces) && !site.equals(new Memory(0,0,0))))
                throw new IllegalArgumentException("Invalid surface history");
            if(j>=0 && f.law.faces) {
                Cell c=ring.cells[j];
                if((c.x>ring.cavities.onset()[band] && site.reaction!=0) ||
                    c.ref*site.stress*site.stress/(2*f.law.normalScale*ring.response(j).modulus(c.support))>site.energy+1e-10)
                    throw new IllegalArgumentException("Incompatible pair");
            }
            a.sites[l]=site;
        }
        a.coupling=f.law.faces?a.lateral(s):0;
        if(f.coupling!=a.coupling || !Arrays.equals(a.links,f.links))
            throw new IllegalArgumentException("Cavity topology mismatch");
        a.air=st.movedAirKg; a.vapor=st.movedVaporKg; a.heat=st.movedJ;
        a.opened=st.linksOpened; a.shut=st.linksClosed; a.peak=max(a.peak,st.peakPa);
        a.update(s);
        if(!a.stats.equals(st)) throw new IllegalArgumentException("Cavity ledger mismatch");
        return a;
    }
}
