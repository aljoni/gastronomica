package org.gastronomica;

import java.util.Arrays;
import java.util.List;
import static org.gastronomica.Checks.range;

/**
 * A compliant liquid network, fixed elevations, SI. A link to -1 is a one-way
 * discharge to zero gauge pressure at the zero datum. A successful solve holds
 * one conservative transport operator until the next solve. Single writer.
 * No liquid is injected implicitly. Account for charge work upstream.
 */
public final class LiquidCircuit {
    public static final String VERSION="liquid-circuit/1";
    public static final double G=9.80665;
    /** Maximum accepted kg, pressure there in Pa, elevation in m. */
    public record Chamber(double capacity,double pressure,double height){
        public Chamber {
            range("capacity",capacity,1e-15,1e6);
            range("pressure",pressure,1e-6,1e10);
            range("height",height,-1000,1000);
        }
        public double gauge(double kg){
            range("liquid",kg,0,capacity);
            return pressure*(kg/capacity);
        }
    }
    /** Hydraulic conductance kg/(Pa s) at unit mobility. */
    public record Link(int a,int b,double conductance){
        public Link {
            range("conductance",conductance,0,1e3);
            if(a<0 || b< -1 || a==b)throw new IllegalArgumentException("Bad ends");
        }
    }
    private final Chamber[] nodes;
    private final Link[] links;
    private final double rho;
    private final double[] head,out,after,amount,fraction,degree;
    private boolean valid;
    private double loss,gradientWork,maxCourant;
    public LiquidCircuit(List<Chamber> nodes,List<Link> links,double density){
        rho=range("density",density,1,1e5);
        this.nodes=List.copyOf(nodes).toArray(Chamber[]::new);
        this.links=List.copyOf(links).toArray(Link[]::new);
        int n=nodes.size();
        if(n==0)throw new IllegalArgumentException("Empty circuit");
        for(var e:this.links)if(e.a>=n || e.b>=n)throw new IllegalArgumentException("Unknown chamber");
        head=new double[n];out=new double[n];degree=new double[n];after=new double[n];
        amount=new double[links.size()];fraction=new double[amount.length];
    }
    /** Elastic plus gravitational energy, in joules. */
    public double stored(int i,double kg){
        var c=nodes[i];
        return kg*(.5*c.gauge(kg)/rho+G*c.height);
    }
    /**
     * Evaluate a simultaneous explicit transfer. Multipliers in [0,1] model
     * obstructions. Linear mode is for saturated benchmarks away from bounds.
     * In variable mode mobility vanishes at empty donor or full recipient.
     * Never rescales a step to avoid instability.
     */
    public void solve(double[] kg,double dt,double[] multiplier,boolean variable){
        valid=false;
        range("seconds",dt,1e-12,1e7);
        if(kg.length!=nodes.length || multiplier.length!=links.length)throw new IllegalArgumentException("Shape");
        Arrays.fill(out,0);Arrays.fill(degree,0);maxCourant=0;
        for(int i=0;i<kg.length;i++){
            var c=nodes[i];
            head[i]=c.gauge(kg[i])+rho*G*c.height;
            after[i]=kg[i];
        }
        double work=0;
        for(int k=0;k<links.length;k++){
            Link e=links[k];
            double diff=head[e.a]-(e.b<0?0:head[e.b]);
            int a=diff<0?e.b:e.a, b=diff<0?e.a:e.b;
            double speed=e.conductance*range("opening",multiplier[k],0,1);
            double dm=0;
            if(a>=0 && speed!=0 && diff!=0 && kg[a]>0){
                double mobility=variable?(kg[a]/nodes[a].capacity)*(b<0?1:1-kg[b]/nodes[b].capacity):1;
                double effective=speed*mobility;
                degree[a]+=effective;
                if(b>=0)degree[b]+=effective;
                dm=dt*speed*mobility*Math.abs(diff);
                if(!Double.isFinite(dm) || dm>kg[a])throw new ArithmeticException("Link depleted donor, refine step");
                out[a]+=dm;
                after[a]-=dm;
                if(b>=0)after[b]+=dm;
                work+=dm*Math.abs(diff)/rho;
            }
            amount[k]=Math.copySign(dm,diff);
            fraction[k]=dm==0?0:amount[k]/kg[a];
        }
        // The exact quadratic drop is forward work less the explicit storage correction.
        double correction=0;
        for(int i=0;i<kg.length;i++){
            if(!(out[i]<=kg[i] && after[i]>=0 && after[i]<=nodes[i].capacity))
                throw new ArithmeticException("Capacity or positivity violation, refine step");
            // Gershgorin bound for the current active weighted graph, including reversed edges.
            double r=dt*nodes[i].pressure/nodes[i].capacity*degree[i];
            maxCourant=Math.max(maxCourant,r);
            if(r>.5)throw new ArithmeticException("Oscillatory pressure mode possible, refine step");
            double delta=after[i]-kg[i];
            correction+=.5*nodes[i].pressure/nodes[i].capacity*delta*delta/rho;
        }
        if(!(correction<=work && Double.isFinite(work)))throw new ArithmeticException("Uphill mechanical step");
        loss=work-correction;
        gradientWork=work;
        valid=true;
    }
    private void require(){if(!valid)throw new IllegalStateException("No valid step");}
    public double remaining(int i){require();return after[i];}
    public double dissipatedJ(){require();return loss;}
    public double pressureCourant(){require();return maxCourant;}
    public double forwardWorkJ(){require();return gradientWork;}
    public double sent(int k){require();return amount[k];}
    /** Signed donor fraction. Use on material before any edge moves. */
    public double fraction(int k){require();return fraction[k];}
    /**
     * Apply the last transfer to a passive extensive field such as sensible
     * enthalpy or one source mass. The result excludes boundary discharges.
     */
    public void advect(double[] from,double[] to){
        require();
        if(from==to || from.length!=nodes.length || from.length!=to.length)throw new IllegalArgumentException("Field");
        System.arraycopy(from,0,to,0,from.length);
        for(int k=0;k<links.length;k++){
            double f=fraction[k];
            if(f==0)continue;
            Link e=links[k];
            double moved=f*from[f<0?e.b:e.a];
            to[e.a]-=moved;
            if(e.b>=0)to[e.b]+=moved;
        }
        for(double x:to)if(!Double.isFinite(x))throw new ArithmeticException("Invalid field");
    }
    /**
     * Transpose of one material-transfer step for a scalar downstream query.
     * The payoff at a boundary is indexed by edge. The signed fractions must
     * come from the matching forward run. Source terms enter before transport.
     */
    public void pullback(double[] f,double[] finalWeight,double[] exitWeight,double[] initialWeight){
        if(f.length!=links.length || finalWeight.length!=nodes.length || exitWeight.length!=links.length ||
            initialWeight.length!=nodes.length || initialWeight==finalWeight || initialWeight==f ||
            initialWeight==exitWeight)throw new IllegalArgumentException("Query shape");
        System.arraycopy(finalWeight,0,initialWeight,0,nodes.length);
        for(int i=0;i<f.length;i++){
            double w=f[i];
            if(w==0)continue;
            var link=links[i];
            double a=finalWeight[link.a], b=link.b<0?exitWeight[i]:finalWeight[link.b];
            if(w>0 && w<=1)initialWeight[link.a]+=w*(b-a);
            else if(w<0 && w>=-1 && link.b>=0)initialWeight[link.b]+=w*(b-a);
            else throw new IllegalArgumentException("Bad transfer history");
        }
    }
}
