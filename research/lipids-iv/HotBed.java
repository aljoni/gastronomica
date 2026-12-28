import java.util.*;
import java.io.*;
import org.gastronomica.LiquidCircuit;
import org.gastronomica.LiquidCircuit.*;
import static org.gastronomica.LiquidCircuit.G;

/** A hot porous fixture. Only transfer equations in the reusable Core, no presentation dependency. */
final class HotBed {
    static final String VERSION="hot-bed/1";
    static final double RHO=900,CP=2010, FULL=1200;
    static final int END=10800;
    record Setup(String id,int r,int dt,String layout,double k,double mu,double lateral,
                 double gate,double wellKg,double discharge,double heat,double air0,double heightScale,boolean viscous,double join){
        Setup {
            if(r<1||r>4||dt<=0||60%dt!=0||!(k>=0 && mu>0 && lateral>=0 && gate>=0 && gate<=1
                    && wellKg>0 && discharge>=0 && heat>=0 && air0>=55 && air0<=90 && heightScale>0 && join>=0))
                throw new IllegalArgumentException("Fixture");
        }
        static Setup standard(String id){
            return new Setup(id,1,4,switch(id){case "base","cap","seam"->id; default->"marbled";},
                    2e-12,.020,1,id.equals("blocked")?.02:1,.008,6e-8,60,90,1,false,2e-8);
        }
    }
    final Setup cfg;
    final int n,nx,ny,nz,ne,interior,dt;
    final Chamber[] node;
    final Link[] edge;
    final LiquidCircuit circuit;
    final int[] region,axis;
    final double[] thermal,base,air,dry,loss,opening;
    final double[] r,m,tag,T,cap,wat,delta,inc,hot,nextHot,nextTag;
    final double[] released=new double[2],rich=new double[2],exitJ=new double[2],richJ=new double[2];
    final double initialMass,initialTag,initialHeat,initialMech;
    int t;
    double pan=90,external,friction,returned,charged,peakFill;
    private static double boundary(double h,double k,double d,double a){
        return h*a/(1+h*d/(2*k));
    }
    HotBed(Setup cfg){
        this.cfg=cfg;
        int f=cfg.r;dt=cfg.dt;
        nx=12*f;ny=nz=8*f;n=nx*ny*nz;
        double d=.01/f,z=d*cfg.heightScale,vol=d*d*z;
        node=new Chamber[n+2];
        var links=new ArrayList<Link>();
        r=new double[n];wat=new double[n];region=new int[n];base=new double[n];air=new double[n];
        loss=new double[n];dry=new double[n];m=new double[n+2];tag=new double[n+2];
        T=new double[n+2];cap=new double[n+2];hot=new double[n+2];nextHot=new double[n+2];
        nextTag=new double[n+2];delta=new double[n+2];inc=new double[n];
        double[] k=new double[n];
        for(int i=0;i<n;i++){
            int x=i%nx,y=i/nx%ny,h=i/(nx*ny);
            boolean deposit=switch(cfg.layout){
                case "marbled" -> (x/f+3*(y/f)+5*(h/f))%8==0;
                case "seam" -> y/f==3;
                case "cap" -> h/f==7;
                case "base" -> h/f==0;
                default -> throw new IllegalArgumentException("Unknown map");
            };
            boolean seam=cfg.layout.equals("seam");
            region[i]=deposit?1:0;
            double mass=1000*vol;
            wat[i]=mass*(deposit?(seam?.29:.199):.7023);
            r[i]=mass*(deposit?(seam?.638:.724):.0784);
            dry[i]=wat[i]*4180+(mass-wat[i]-r[i])*2030;
            k[i]=deposit?(seam?.26:.23):.45;
            node[i]=new Chamber(240*vol,FULL,.005+(h+.5)*z);
            T[i]=55;
            air[i]=((x==0||x==nx-1?1:0)+(y==0||y==ny-1?1:0))*boundary(14,k[i],d,d*z)
                    +(h==nz-1?boundary(14,k[i],z,d*d):0);
            base[i]=h==0?boundary(cfg.heat,k[i],z,d*d):0;
            loss[i]=air[i]+base[i];
        }
        for(int j=n;j<n+2;j++){node[j]=new Chamber(cfg.wellKg,FULL,0);T[j]=90;}
        // A link is oriented towards the positive coordinate. Thermal faces use identical indexing.
        double g=RHO*cfg.k/cfg.mu;
        for(int i=0;i<n;i++){
            if(i%nx<nx-1)links.add(new Link(i,i+1,g*cfg.lateral*z));
            if(i/nx%ny<ny-1)links.add(new Link(i,i+nx,g*cfg.lateral*z));
            if(i/(nx*ny)<nz-1)links.add(new Link(i,i+nx*ny,g*d*d/z));
        }
        interior=links.size();
        thermal=new double[interior];axis=new int[interior];
        for(int j=0;j<interior;j++){
            var e=links.get(j);int a=e.a(),b=e.b();
            axis[j]=b-a==1?0:b-a==nx?1:2;
            thermal[j]=2*(axis[j]==2?d*d/z:z)/(1/k[a]+1/k[b]);
            loss[a]+=thermal[j];loss[b]+=thermal[j];
        }
        for(int i=0;i<nx*ny;i++)links.add(new Link(i,n+(i%nx<nx/2?0:1),g*d*d/(.005+z/2)));
        links.add(new Link(n,n+1,cfg.join));
        links.add(new Link(n,-1,cfg.discharge));
        links.add(new Link(n+1,-1,cfg.discharge));
        edge=links.toArray(Link[]::new);ne=edge.length;
        opening=new double[ne];Arrays.fill(opening,1);
        circuit=new LiquidCircuit(Arrays.asList(node),links,RHO);
        double total=0,enriched=0;
        for(int i=0;i<n;i++){total+=r[i];enriched+=r[i]*region[i];}
        initialMass=total;initialTag=enriched;
        initialHeat=thermalEnergy();initialMech=mechanicalEnergy();
    }
    double thermalEnergy(){
        double u=1200*pan;
        for(int i=0;i<n+2;i++)u+=T[i]*((i<n?dry[i]+r[i]*CP:0)+m[i]*CP);
        return u+exitJ[0]+exitJ[1];
    }
    double mechanicalEnergy(){
        double u=0;
        for(int i=0;i<n+2;i++){
            u+=circuit.stored(i,m[i]);
            if(i<n)u+=r[i]*(FULL/RHO+node[i].height()*G);
        }
        return u;
    }
    // On refusal the job is discarded. Only completed, audited records can be published.
    void step(){
        if(t>=END)throw new IllegalStateException("End");
        double temp=t<3600?cfg.air0:90;
        double plateQ=0,oven=3*(temp-pan),plateG=3;
        for(int i=0;i<n;i++){
            cap[i]=dry[i]+CP*(m[i]+r[i]);
            if(loss[i]*dt>cap[i])throw new ArithmeticException("Thermal CFL");
            double qa=air[i]*(temp-T[i]),qb=base[i]*(pan-T[i]);
            delta[i]=qa+qb;plateQ+=qb;oven+=qa;plateG+=base[i];
        }
        for(int i=n;i<n+2;i++){
            cap[i]=m[i]*CP;
            delta[i]=8*m[i]*(pan-T[i]);plateQ+=delta[i];plateG+=8*m[i];
        }
        if(plateG*dt>1200)throw new ArithmeticException("Plate CFL");
        for(int j=0;j<interior;j++){
            int u=edge[j].a(),v=edge[j].b();
            double q=thermal[j]*(T[v]-T[u]);
            delta[u]+=q;delta[v]-=q;
        }
        pan+=dt*(3*(temp-pan)-plateQ)/1200;external+=dt*oven;
        double access=-StrictMath.expm1(-.0002*dt);
        for(int i=0;i<n+2;i++){
            if(cap[i]>0)T[i]+=dt*delta[i]/cap[i];
            if(i<n){
                double add=r[i]*access*(1-m[i]/node[i].capacity());
                double upfront=node[i].gauge(m[i]);
                r[i]-=add;m[i]+=add;tag[i]+=region[i]*add;inc[i]=add;
                double drop=add*(FULL-.5*(upfront+node[i].gauge(m[i])))/RHO;
                if(drop<0)throw new ArithmeticException("Negative input loss");
                friction+=drop;charged+=add;
            }
            hot[i]=m[i]*CP*T[i];
        }
        if(cfg.viscous){
            for(int j=0;j<ne;j++){
                var e=edge[j];
                double mid=e.b()<0?T[e.a()]:(T[e.a()]+T[e.b()])*.5;
                // Independent hypothesis: viscosity doubles over a 35 K decrease.
                opening[j]=StrictMath.exp((mid-90)*StrictMath.log(2)/35);
            }
        }else opening[ne-2]=1;
        if(t>=3600 && t<7200)opening[ne-2]*=cfg.gate;
        circuit.solve(m,dt,opening,true);
        friction+=circuit.dissipatedJ();
        circuit.advect(hot,nextHot);
        circuit.advect(tag,nextTag);
        for(int j=interior;j<ne-3;j++)if(circuit.sent(j)<0)returned-=circuit.sent(j);
        for(int w=0;w<2;w++){
            int j=ne-2+w,u=n+w;
            double q=circuit.sent(j),colored=tag[u]*circuit.fraction(j);
            released[w]+=q;rich[w]+=colored;exitJ[w]+=q*CP*T[u];richJ[w]+=colored*CP*T[u];
        }
        for(int i=0;i<n+2;i++){
            m[i]=circuit.remaining(i);tag[i]=nextTag[i];
            double c=i<n?dry[i]+CP*r[i]:0;
            if(c+m[i]*CP>0)T[i]=(c*T[i]+nextHot[i])/(c+m[i]*CP);
            if(!(T[i]>=55-1e-8 && T[i]<=90+1e-8 && tag[i]>=0 && tag[i]<=m[i]+1e-14))
                throw new ArithmeticException("Transfer failed at "+t+" cell "+i);
            peakFill=Math.max(peakFill,m[i]/node[i].capacity());
        }
        t+=dt;
    }
    record Totals(double mean,double trapped,double moving,double residual,double oilError,double tagError,
                  double workError,double waterMass,double center){}
    Totals check(){
        double retained=0,moving=0,col=tag[n]+tag[n+1]+rich[0]+rich[1],water=0,center=0;
        double mt=0,mass=0;
        for(int i=0;i<n;i++){
            retained+=r[i];moving+=m[i];col+=tag[i]+region[i]*r[i];water+=wat[i];
            double here=(dry[i]-wat[i]*4180)/2030+wat[i]+r[i]+m[i];
            mass+=here;mt+=T[i]*here;
            if(Math.abs(2*(i%nx)+1-nx)==1 && Math.abs(2*(i/nx%ny)+1-ny)==1 &&
                    Math.abs(2*(i/(nx*ny))+1-nz)==1)center+=T[i]/8;
        }
        double residual=thermalEnergy()-initialHeat-external;
        double oilError=retained+moving+m[n]+m[n+1]+released[0]+released[1]-initialMass;
        double workError=mechanicalEnergy()+friction-initialMech;
        if(!(Math.abs(residual)<1e-5 && Math.abs(oilError)<1e-11 && Math.abs(col-initialTag)<1e-11
                && Math.abs(workError)<1e-10))throw new AssertionError("Budget at "+t+" "+residual+" "+oilError+" "+workError);
        return new Totals(mt/mass,retained,moving,residual,oilError,col-initialTag,workError,water,center);
    }
}
