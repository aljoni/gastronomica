package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.PoreBalance.*;
import static org.gastronomica.Checks.range;

/** Reduced planar separation model. A process zone follows a fixed interval of
 * material labels, independent of the number of thermal control volumes. */
public final class Cavities {
    private Cavities() {}
    public record Law(double permeabilityM2,double diffusivityM2s,double separationJm2,
                      double adhesionJm2,double openPerS,int bands,
                      boolean planeVentOnly,boolean fixedChannels,boolean instantRewet) {
        public Law(double k,double d,double separation,double adhesion,double open,int count,
                   boolean planeVentOnly,boolean fixedChannels) {
            this(k,d,separation,adhesion,open,count,planeVentOnly,fixedChannels,false);
        }
        public Law(double k,double d,double separation,double adhesion,double open,int count) {
            this(k,d,separation,adhesion,open,count,false,false);
        }
        public Law {
            range("effective permeability",permeabilityM2,0,1e-11);
            range("binary diffusion",diffusivityM2s,0,1e-4);
            range("separation energy",separationJm2,1e-6,1e6);
            range("wall adhesion",adhesionJm2,1e-6,1e6);
            range("edge leakage",openPerS,0,10000);
            range("material zones",bands,1,4096);
        }
    }
    public record Section(double gapLowM,double gapHighM,boolean broken,boolean detached,
                          double contactM2,double freeM2,double voidFraction,double fractureJ) {}
    public record History(double throughAirKg,double throughVaporKg,double interfaceJ,
                          int brokenBands,int detachedBands) {}
    // Private to the solver and its codec. Accepted arrays are never edited in place.
    record State(Law law,boolean[] broken,boolean[] detached,double[] onset,double[] fractureJ,
                 int[] plane,double throughAirKg,double throughVaporKg,double interfaceJ) {
        State {
            int n=law.bands;
            if(broken.length!=n || detached.length!=n || plane.length!=n ||
                    onset.length!=n || fractureJ.length!=n) throw new IllegalArgumentException("Zone count");
            double energy=0;
            for(int b=0;b<n;b++) {
                if((broken[b] ? plane[b]<0 || !(onset[b]>0 && onset[b]<100) : plane[b]!=-1 || onset[b]!=0)
                        || !(fractureJ[b]>=0) || (broken[b]||detached[b])!=(fractureJ[b]>0))
                    throw new IllegalArgumentException("Inconsistent separation state");
                energy+=fractureJ[b];
            }
            if(!(throughAirKg>=0 && throughVaporKg>=0 && Double.isFinite(throughAirKg+throughVaporKg+energy)
                    && energy==interfaceJ)) throw new IllegalArgumentException("Interface ledger");
        }
        void validate(int cells) {
            if(cells%law.bands!=0) throw new IllegalArgumentException("Nonintegral zone width");
            int span=cells/law.bands;
            for(int b=0;b<law.bands;b++) if(broken[b] && plane[b]/span!=b)
                throw new IllegalArgumentException("Mismatched separation site");
        }
        History history() {
            int r=0,d=0;
            for(int b=0;b<law.bands;b++) { if(broken[b]) r++; if(detached[b]) d++; }
            return new History(throughAirKg,throughVaporKg,interfaceJ,r,d);
        }
    }
    static State start(Law law,int cells) {
        int n=law.bands;
        int[] plane=new int[n];
        Arrays.fill(plane,-1);
        var state=new State(law,new boolean[n],new boolean[n],new double[n],new double[n],plane,0,0,0);
        state.validate(cells);
        return state;
    }
    static Section[] geometry(Cell[] cells,State state,CellularSlab.Vessel cup) {
        int n=cells.length,span=n/state.law.bands;
        var result=new Section[n];
        double z=0;
        for(int i=0;i<n;i++) {
            int b=i/span;
            Cell c=cells[i];
            double dz=c.volume()/cup.areaM2();
            double wall=clamp(cup.rimM()-z,0,dz);
            double gap=state.plane[b]==i?max(0,c.x-state.onset[b])*c.ref/cup.areaM2():0;
            double bottom=z+.5*(dz-gap),top=bottom+gap;
            double wet=wall-clamp(z+wall-bottom,0,gap);
            result[i]=new Section(bottom,top,state.broken[b],state.detached[b],
                    state.detached[b]?0:cup.perimeterM()*wet,
                    (i+1==n?cup.areaM2():0)+cup.perimeterM()*max(0,dz-gap-wet),
                    c.x*c.ref/c.volume(),i%span==0?state.fractureJ[b]:0);
            z+=dz;
        }
        return result;
    }

    /** One compliant displacement mode per damaged material interval.
     * Normalise the strain increment by the interval's reference volume. */
    static CellularSlab.Network response(State s,int n,int i,CellularSlab.Network intact) {
        int span=n/s.law.bands,b=i/span;
        if((!s.detached[b] || s.law.planeVentOnly) && s.plane[b]!=i) return intact;
        if(s.plane[b]!=i) span=1;
        return new CellularSlab.Network(intact.nativePa(),intact.settingPa()/span,
                intact.liquidPas(),intact.slopePerK(),intact.setPas()/span,
                s.detached[b]?s.law.openPerS:0,0);
    }
    /** Trial release of the recoverable tensile part at the current tangent.
     * Only the interface creation cost is removed. Remaining stress is
     * obtained by unloading every eligible spring by the same fraction. */
    static State advance(Cell[] cells,State s,CellularSlab.Vessel cup,CellularSlab.Network net,
                         PoreFlow.Flow gas) {
        int n=cells.length,span=n/s.law.bands;
        boolean[] broke=s.broken.clone(),off=s.detached.clone();
        double[] at=s.onset.clone(),cost=s.fractureJ.clone();
        int[] plane=s.plane.clone();
        double sum=0,z=0;
        double[] release=new double[n];
        for(int b=0;b<s.law.bands;b++) {
            int start=b*span,end=start+span,site=-1;
            double value=0,maxDensity=0,wet=0;
            for(int i=start;i<end;i++) {
                Cell c=cells[i];
                double dz=c.volume()/cup.areaM2();
                double wall=clamp(cup.rimM()-z,0,dz);
                double gap=plane[b]==i?max(0,c.x-at[b])*c.ref/cup.areaM2():0;
                wet+=cup.perimeterM()*(wall-clamp(wall-.5*(dz-gap),0,gap));
                z+=dz;
                if(c.stress<=0 || c.support<=0 || c.p<=MoistureLaw.ATM) continue;
                double k=response(s,n,i,net).modulus(c.support);
                double u=max(0,min(c.elastic,c.ref*c.stress*c.stress/(2*k)));
                release[i]=u; value+=u;
                if(u/c.ref>maxDensity) { maxDensity=u/c.ref; site=i; }
            }
            double cleavage=broke[b]?Double.POSITIVE_INFINITY:cup.areaM2()*s.law.separationJm2;
            double peel=off[b] || wet<=0?Double.POSITIVE_INFINITY:wet*s.law.adhesionJm2;
            double price=min(cleavage,peel);
            if(value>=price && site>=0) {
                if(cleavage<=peel) {
                    broke[b]=true; plane[b]=site; at[b]=cells[site].x;
                } else off[b]=true;
                cost[b]+=price;
                double fraction=price/value;
                for(int i=start;i<end;i++) if(release[i]>0) {
                    var c=cells[i];
                    c.elastic-=fraction*release[i];
                    c.stress*=sqrt(1-fraction);
                }
                if(cleavage<=peel) {
                    // Transfer the remaining spring energy to the zone-scaled
                    // tangent without creating an artificial energy impulse.
                    var c=cells[site];
                    double oldK=net.modulus(c.support);
                    double newK=net.nativePa()+net.settingPa()*c.support/span;
                    c.stress*=sqrt(newK/oldK);
                }
            }
            sum+=cost[b];
        }
        return new State(s.law,broke,off,at,cost,plane,
                s.throughAirKg+gas.throughAir(),s.throughVaporKg+gas.throughVapor(),sum);
    }
}
