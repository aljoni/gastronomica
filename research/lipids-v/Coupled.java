import java.util.*;
import org.gastronomica.SharedPores;
import org.gastronomica.SharedPores.Store;
import org.gastronomica.SharedPores.Path;

/** Fixed reference, two incompressible liquids, externally confined, thermally driven compliance test. */
final class Coupled {
    static final String VERSION="constrained-v/1";
    static final double[] RHO={1000,900}, HEAT={4180,2010};
    static final int END=10800, REST=9000;
    static final Set<String> CASES=Set.of("fast","slow","oilsealed","watersealed","cap","base",
        "blocked","sealed","locked","nochange","linear","seam","thin","transverse","axial","resist",
        "linearOilClosed","linearWaterClosed","resistOilClosed","resistWaterClosed","lowcontact","fixedcontact","wide","stiffer","doubleperm","halfdrive","retained",
        "unconnected","tracer","lipidfast","wateronly","oilonly","noaccess","permeable","doublehold","tight","slowclock","fastclock","slowscale","early","scaledpair");
    final String id;
    final int n,nx,ny,nz,N,r;
    final double dx,vol,dt,modulus,drive,well;
    final Store[] stores;
    final SharedPores network;
    final int[] u,v;
    final double[] gate,conduct,alpha,dry,k,t,cp,heat,neutral,total,v0;
    // All phases in m3. Source class by fixed reference mask. Last two storage nodes are wells.
    final double[][] ret,mob,tag,delta,dtag,cup,cupTag,init,last;
    final boolean[] rich,tracked;
    final double[] initial=new double[2],startTag=new double[2];
    double plate=55,energy0,ambientJ,sinkJ,workJ,lossJ,peakP,peakRow,peakThermal,minVoid=1;
    double massError,tagError,thermalError,workError,wellExchange,firstMatch=-1;
    long tick;
    final int inner;
    Coupled(String id,int r,double dt) {
        if (!CASES.contains(id)||r<1||r>3||!(dt>=.125 && dt<=60 && 60%dt==0))
            throw new IllegalArgumentException("unsupported case, grid or timestep");
        this.id=id;this.r=r;this.dt=dt;
        nx=(id.equals("wide")?16:12)*r;ny=8*r;nz=(id.equals("thin")?4:8)*r;
        n=nx*ny*nz;N=n+2;
        dx=.010/r;vol=dx*dx*dx;
        modulus=(id.equals("stiffer")||id.equals("scaledpair"))?24000:12000;
        drive=id.equals("nochange")?0:id.equals("halfdrive")?.06:.12;
        well=id.equals("doublehold")?24e-6:12e-6;
        stores=new Store[N];alpha=new double[N];dry=new double[N];k=new double[N];
        t=new double[N];Arrays.fill(t,55);cp=new double[N];heat=new double[N];
        neutral=new double[N];total=new double[N];v0=new double[N];
        rich=new boolean[N];tracked=new boolean[N];
        ret=two(N);mob=two(N);tag=two(N);delta=two(N);dtag=two(N);init=two(N);last=two(N);
        cup=two(2);cupTag=two(2);
        for (int i=0;i<n;i++) {
            int x=i%nx/r,y=i/nx%ny/r,z=i/nx/ny/r;
            rich[i]=switch(id){
                case "cap" -> z==nz/r-1;
                case "base" -> z==0;
                case "seam" -> y==3;
                default -> (x+3*y+5*z)%8==0;
            };
            tracked[i]=id.equals("tracer")?x==5&&y==3&&z==2:rich[i];
            double m=vol*900;
            double w=rich[i]?.199:.7023,l=rich[i]?.724:.0784;
            dry[i]=m*(1-w-l);
            k[i]=rich[i]?.23:.45;
            for(int s=0;s<2;s++) {
                double q=m*(s==0?w:l)/RHO[s];
                initial[s]+=q;
                if(tracked[i]) startTag[s]+=q;
                ret[s][i]=init[s][i]=q;v0[i]+=q;
            }
            neutral[i]=v0[i];
            stores[i]=new Store(v0[i],modulus,vol-dry[i]/1350);
        }
        for (int i=n;i<N;i++) stores[i]=new Store(well,id.equals("scaledpair")?4000:2000,well);
        ArrayList<Path> edges=new ArrayList<>();
        for (int i=0;i<n;i++) {
            if(i%nx<nx-1)face(edges,i,i+1,0);
            if(i/nx%ny<ny-1)face(edges,i,i+nx,1);
            if(i<n-nx*ny)face(edges,i,i+nx*ny,2);
        }
        inner=edges.size();
        for (int i=0;i<nx*ny;i++) face(edges,i,n+(i%nx<nx/2?0:1),2);
        double lateral=id.equals("unconnected")?0:2e-10;
        if(id.equals("scaledpair"))lateral*=.5;
        edges.add(new Path(n,n+1,lateral,lateral/4));
        double out=(id.equals("resist")||id.equals("resistWaterClosed")||id.equals("resistOilClosed"))?1e-10:5e-10;
        if(id.equals("scaledpair"))out*=.5;
        for (int i=n;i<N;i++) edges.add(new Path(i,-1,out,out/4));
        network=new SharedPores(Arrays.asList(stores),edges);
        u=new int[edges.size()];v=new int[u.length];
        gate=new double[u.length];conduct=new double[u.length];
        for(int j=0;j<u.length;j++){
            Path e=edges.get(j);u[j]=e.from();v[j]=e.to();gate[j]=1;
            if(j<inner) conduct[j]=2*dx/(1/k[u[j]]+1/k[v[j]]);
        }
        refresh();energy0=energy();
    }
    static double[][] two(int n){return new double[][]{new double[n],new double[n]};}
    void face(List<Path> paths,int a,int b,int axis){
        double g=2e-10*dx*(b>=n?2:1);
        if(id.equals("transverse")&&axis==0 || id.equals("axial")&&axis==2)g*=.25;
        if(id.equals("doubleperm"))g*=2;
        if(id.equals("tight"))g/=1250;
        if(id.equals("slowscale"))g*=.5;
        if(id.equals("scaledpair"))g*=.5;
        if(id.equals("locked"))g=0;
        paths.add(new Path(a,b,(id.equals("watersealed")||id.equals("resistWaterClosed")||id.equals("linearWaterClosed"))?0:g,
            (id.equals("oilsealed")||id.equals("resistOilClosed")||id.equals("linearOilClosed"))?0:g*(id.equals("lipidfast")?1:.25)));
    }
    double time(){return tick*dt;}
    double air(){
        if(time()>=REST)return 55;
        if(id.equals("early")&&time()>=4500)return 55;
        return id.equals("slow")?55+35*Math.min(1,time()/4500):90;
    }
    double centre(){
        double a=0;
        for(int z=nz/2-r;z<nz/2+r;z++)for(int y=ny/2-r;y<ny/2+r;y++)
            for(int x=nx/2-r;x<nx/2+r;x++)a+=t[x+nx*(y+ny*z)];
        return a/(8*r*r*r);
    }
    void refresh(){
        for (int i=0;i<N;i++){
            total[i]=(mob[0][i]+mob[1][i])+(ret[0][i]+ret[1][i]);
            cp[i]=dry[i]*2030;
            for(int s=0;s<2;s++)cp[i]+=(ret[s][i]+mob[s][i])*RHO[s]*HEAT[s];
            if(i<n)minVoid=Math.min(minVoid,(stores[i].limit()-total[i])/vol);
            peakP=Math.max(peakP,stores[i].pressure(total[i],neutral[i]));
        }
    }
    double energy(){
        double h=plate*1200+sinkJ;
        for(int i=0;i<N;i++)h+=t[i]*cp[i];
        return h;
    }
    void heatStep(){
        double air=air(),plateFlow=3*(air-plate),airFlow=plateFlow,plateConduct=3;
        Arrays.fill(heat,0);
        for (int j=0;j<inner;j++){
            int a=u[j],b=v[j];double q=(t[b]-t[a])*conduct[j];
            heat[a]+=q;heat[b]-=q;
        }
        for(int i=0;i<n;i++){
            int x=i%nx,y=i/nx%ny,z=i/nx/ny;
            int faces=(x==0||x==nx-1?1:0)+(y==0||y==ny-1?1:0)+(z==nz-1?1:0);
            boolean base=z==0,contact=base&&time()<REST;
            if(base&&!contact)faces++;
            double ca=faces*dx*dx/(.5*dx/k[i]+1./14);
            double q=ca*(air-t[i]);heat[i]+=q;airFlow+=q;
            double h=id.equals("lowcontact")?15:60;
            if(!id.equals("fixedcontact"))h*=1-.5*alpha[i];
            double ch=contact?dx*dx/(.5*dx/k[i]+1/h):0;
            q=ch*(plate-t[i]);heat[i]+=q;plateFlow-=q;plateConduct+=ch;
            double stability=dt*(ca+ch+6*dx*.45)/cp[i];
            peakThermal=Math.max(peakThermal,stability);
            if (!(stability<=1))throw new IllegalArgumentException("thermal step "+stability);
        }
        for (int i=n;i<N;i++) {
            double c=cp[i]/300;
            double q=c*(plate-t[i]);plateFlow-=q;plateConduct+=c;heat[i]=q;
        }
        if(!(dt*plateConduct<=1200 && dt<=300))throw new IllegalArgumentException("plate step");
        plate+=dt*plateFlow/1200;ambientJ+=airFlow*dt;
        for(int i=0;i<N;i++)if(cp[i]>0)t[i]+=dt*heat[i]/cp[i];
    }
    void evolve(){
        for(int i=0;i<n;i++){
            double f=(t[i]-55)/35;
            if(!(f>=-1e-10 && f<=1+1e-10))throw new ArithmeticException("thermal domain "+t[i]);
            // Hypothetical irreversible exposure clock. No kinetics below the starting state.
            double tau=id.equals("slowclock")?3600:id.equals("fastclock")?900:1800;
            double da=(1-alpha[i])*(-Math.expm1(-dt*f*f/tau));
            double old=neutral[i];
            alpha[i]+=da;
            if(!(alpha[i]>=0 && alpha[i]<=1))throw new ArithmeticException("structure");
            neutral[i]=v0[i]*(1-drive*alpha[i]);
            workJ+=stores[i].energy(total[i],neutral[i])-stores[i].energy(total[i],old);
            for(int s=0;s<2;s++){
                double accessible=s==0?.24:.60;
                if(id.equals("retained"))accessible*=.5;
                if(id.equals("noaccess")||id.equals(s==0?"oilonly":"wateronly"))accessible=0;
                double release=init[s][i]*accessible*da;
                ret[s][i]-=release;mob[s][i]+=release;
                if(tracked[i])tag[s][i]+=release;
            }
        }
        for(int j=0;j<gate.length;j++){
            if(v[j]==-1)gate[j]=id.equals("sealed")?0:
                id.equals("blocked")&&u[j]==n&&time()>=3600&&time()<7200?.02:1;
            else if(v[j]>=n&&u[j]<n&&time()>=REST)gate[j]=0; // lifted onto an impermeable support with basal air exchange
            else if(u[j]<n){
                double m=.5*(alpha[u[j]]+alpha[v[j]]);
                gate[j]=id.equals("permeable")?1:1-.5*m;
            }
        }
    }
    void advance(){
        if(time()>=END)throw new IllegalArgumentException("end of programme");
        heatStep();evolve();refresh();
        network.solve(dt,total,neutral,mob[0],mob[1],gate,!(id.equals("linear")||id.equals("linearOilClosed")||id.equals("linearWaterClosed")));
        lossJ+=network.loss();peakRow=Math.max(peakRow,network.factor());
        Arrays.fill(heat,0);
        for(int s=0;s<2;s++){
            Arrays.fill(delta[s],0);Arrays.fill(dtag[s],0);
            for(int j=0;j<u.length;j++){
                double x=s==0?network.first(j):network.second(j);
                if(x==0)continue;
                int from=x>0?u[j]:v[j],to=x>0?v[j]:u[j];
                double amount=Math.abs(x),q=amount*RHO[s]*HEAT[s]*t[from];
                double trace=amount*(tag[s][from]/mob[s][from]);
                delta[s][from]-=amount;dtag[s][from]-=trace;heat[from]-=q;
                if(to<0){
                    cup[s][from-n]+=amount;cupTag[s][from-n]+=trace;sinkJ+=q;
                }else{
                    delta[s][to]+=amount;dtag[s][to]+=trace;heat[to]+=q;
                    if(from>=n&&to>=n)wellExchange+=x*RHO[s];
                }
            }
            for(int i=0;i<N;i++){
                mob[s][i]+=delta[s][i];tag[s][i]+=dtag[s][i];last[s][i]=-delta[s][i]*RHO[s]*1e6/dt;
                if(!(ret[s][i]>=0 && mob[s][i]>=0 && tag[s][i]>=0 && tag[s][i]<=mob[s][i]+1e-19))
                    throw new ArithmeticException("inventory "+i);
            }
        }
        for(int i=0;i<N;i++)heat[i]+=t[i]*cp[i];
        refresh();
        for(int i=0;i<N;i++){
            if(cp[i]>0)t[i]=heat[i]/cp[i];
            if(!(t[i]>=55-1e-8&&t[i]<=90+1e-8))throw new ArithmeticException("temperature");
        }
        tick++;
        if(firstMatch<0 && centre()>=70)firstMatch=time();
    }
    double caught(int s){return (cup[s][0]+cup[s][1])*RHO[s]*1e3;}
    double label(int s,int i){return tag[s][i]+(tracked[i]?ret[s][i]:0);}
    double pressure(int i){return stores[i].pressure(total[i],neutral[i]);}
    void balance(){
        double elastic=0;
        for(int i=0;i<N;i++)elastic+=stores[i].energy(total[i],neutral[i]);
        workError=Math.max(workError,Math.abs(elastic+lossJ-workJ));
        thermalError=Math.max(thermalError,Math.abs(energy()-energy0-ambientJ));
        for(int s=0;s<2;s++){
            double mass=cup[s][0]+cup[s][1],tr=cupTag[s][0]+cupTag[s][1];
            for(int i=0;i<N;i++){mass+=ret[s][i]+mob[s][i];tr+=label(s,i);}
            massError=Math.max(massError,Math.abs(mass-initial[s])*RHO[s]);
            tagError=Math.max(tagError,Math.abs(tr-startTag[s])*RHO[s]);
        }
        if(!(workError<1e-9 && thermalError<1e-6 && massError<1e-11 && tagError<1e-11))
            throw new ArithmeticException("closure "+massError+" "+tagError+" "+workError+" "+thermalError);
    }
}
