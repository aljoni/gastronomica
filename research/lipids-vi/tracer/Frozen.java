import java.util.Arrays;
import java.util.Locale;

/**
 * Transport-only subdivision of unchanged Lipids V fluxes.
 * Never writes Coupled state. Cartesian, uniform, stationary cells only.
 */
final class Frozen {
    final Coupled c;
    final int q, pieces, nx, ny, nz, n;
    final int[] parent, stride;
    final double[] released, before, previous, out;
    final double[][] low, high;
    final Label up, limited, layer;
    double maxCourant, maxError, maxVolumeGap, maxVGap;
    static final double MG=900e6;

    static void check(boolean ok,String why) {
        if(!ok)throw new AssertionError(why);
    }

    Frozen(Coupled solver,int q) {
        check(q>=1 && q<=8,"subdivision");
        this.q=q;
        pieces=q*q*q;
        c=solver;
        nx=c.nx*q;ny=c.ny*q;nz=c.nz*q;n=c.n*pieces;
        stride=new int[]{1,nx,nx*ny};
        parent=new int[n+2];
        for(int i=0;i<n;i++)parent[i]=i%nx/q+c.nx*((i/nx%ny)/q+c.ny*(i/nx/ny/q));
        parent[n]=c.n;parent[n+1]=c.n+1;
        low=new double[3][c.n];high=new double[3][c.n];
        released=new double[c.N];before=new double[c.N];previous=c.ret[1].clone();
        out=new double[n+2];
        up=new Label(false,false);
        limited=new Label(true,false);
        layer=new Label(false,true);
    }

    /** Independent masks, never summed together. The complement is the unlabelled share. */
    final class Label {
        final boolean slope;
        final boolean[] origin=new boolean[c.N];
        final double[] labelled=new double[n+2], fraction=new double[n+2], delta=new double[n+2];
        double cups,initial;
        Label(boolean slope,boolean broad) {
            this.slope=slope;
            for(int i=0;i<c.n;i++) {
                origin[i]=broad ? (i/c.nx/c.ny/c.r==2) : c.tracked[i];
                if(origin[i])initial+=c.init[1][i];
            }
        }
        void prepare() {
            Arrays.fill(delta,0);
            for(int j=0;j<n+2;j++){
                int i=parent[j];
                if(origin[i])labelled[j]+=released[i];
                double x=labelled[j];
                check(x>=0 && x<=before[i]+1e-19,"pre bounds");
                fraction[j]=before[i]>0 ? x/before[i] : 0;
            }
        }
        void face(int a,int b,int back,double gross) {
            double f=fraction[a];
            if(slope && back>=0 && before[parent[b]]>0 && before[parent[back]]>0) {
                double d=f-fraction[back],e=fraction[b]-f;
                // Minmod slope with a single-face temporal predictor.
                if(d*e>0)f+=.5*(1-gross/before[parent[a]])*Math.copySign(Math.min(Math.abs(d),Math.abs(e)),d);
            }
            double amount=gross*f;
            check(amount>=0 && amount<=gross+1e-19,"flux bounds");
            delta[a]-=amount;
            if(b<0)cups+=amount;
            else delta[b]+=amount;
        }
        void finish() {
            for(int j=0;j<n+2;j++){
                int i=parent[j];
                double x=labelled[j]+=delta[j];
                check(x>=0 && x<=c.mob[1][i]/(j<n?pieces:1)+1e-19,"post bounds");
            }
        }
        double stock(int j) {
            int i=parent[j];
            return labelled[j]+(origin[i]?c.ret[1][i]/pieces:0);
        }
        void balance() {
            double total=cups;
            for(int j=0;j<n+2;j++)total+=stock(j);
            maxError=Math.max(maxError,Math.abs(total-initial)*900);
            check(maxError<1e-11,"label closure");
        }
        double recipient(boolean broad) {
            double sum=0;
            for(int j=0;j<nx*ny*q*c.r;j++)
                if(broad || (j%nx/q/c.r==5 && j/nx%ny/q/c.r==3))sum+=stock(j);
            return sum*MG;
        }
        double nearOrigin() {
            double sum=0;
            for(int j=0;j<n;j++)if(origin[parent[j]])sum+=stock(j);
            return sum*MG;
        }
        String describe() {
            return ","+recipient(false)+","+recipient(true)+","+nearOrigin()+","+cups*MG;
        }
    }

    void transfer(int a,int b,int back,double volume) {
        if(volume==0)return;
        check(volume>0,"invalid face");
        out[a]+=volume;
        up.face(a,b,back,volume);
        limited.face(a,b,back,volume);
        layer.face(a,b,back,volume);
    }
    void cycle() {
        c.advance();
        for(int i=0;i<c.N;i++){
            released[i]=(previous[i]-c.ret[1][i])/pieces;
            previous[i]=c.ret[1][i];
            before[i]=(c.mob[1][i]-c.delta[1][i])/(i<c.n?pieces:1);
            check(before[i]>=0,"negative mobile");
        }
        Arrays.fill(out,0);
        up.prepare();limited.prepare();layer.prepare();
        // Low and high positive-axis signed fluxes. The bottom well face points in -z.
        for(int e=0;e<c.u.length;e++) {
            int a=c.u[e],b=c.v[e];
            double x=c.network.second(e);
            if(a>=c.n){
                if(x>0)transfer(a-c.n+n,b<0?-1:b-c.n+n,-1,x);
                if(x<0)transfer(b-c.n+n,a-c.n+n,-1,-x);
            }else if(b>=c.n)low[2][a]=-x;
            else {
                int axis=(b-a==1?0:(b-a==c.nx?1:2));
                high[axis][a]=x;low[axis][b]=x;
            }
        }
        for(int i=0;i<c.n;i++){
            double sum=0;
            for(int a=0;a<3;a++)sum+=low[a][i]-high[a][i];
            maxVolumeGap=Math.max(maxVolumeGap,Math.abs(sum-c.delta[1][i]));
        }
        for(int a=0;a<3;a++) {
            int step=stride[a],length=(a==0?nx:a==1?ny:nz);
            for(int j=0;j<n;j++) {
                int z=j/step%length;
                if(z==length-1)continue;
                int i=parent[j],m=z%q+1;
                double x=((q-m)*low[a][i]+m*high[a][i])/pieces;
                if(x>0)transfer(j,j+step,z>0?j-step:-1,x);
                else if(x<0)transfer(j+step,j,z+2<length?j+2*step:-1,-x);
            }
        }
        for(int j=0;j<nx*ny;j++){
            int i=parent[j],well=j%nx<nx/2?n:n+1;
            double x=low[2][i]/(q*q);
            if(x<0)transfer(j,well,-1,-x);
            if(x>0)transfer(well,j,-1,x);
        }
        for(int j=0;j<n+2;j++)if(out[j]>0)maxCourant=Math.max(maxCourant,out[j]/before[parent[j]]);
        if(!(maxCourant<=.5))throw new AssertionError("unsafe outgoing fraction "+maxCourant+" time "+c.time());
        up.finish();limited.finish();layer.finish();
        if(c.time()%60==0||c.time()==c.firstMatch) {
            c.balance();up.balance();limited.balance();layer.balance();
            if(q==1) {
                for(int j=0;j<n+2;j++)maxVGap=Math.max(maxVGap,Math.abs(up.labelled[j]-c.tag[1][j])*MG);
                maxVGap=Math.max(maxVGap,Math.abs(up.cups-c.cupTag[1][0]-c.cupTag[1][1])*MG);
                check(maxVGap<1e-8,"V tracer equivalence");
            }
        }
    }
    void lift(Label a,Label b){
        for(int j=0;j<n+2;j++)b.labelled[j]=a.labelled[parent[j]]/(j<n?pieces:1);
        b.cups=a.cups;
        b.balance();
    }
    void run(int start) {
        while(c.time()<Coupled.END)cycle();
        check(maxVolumeGap<1e-19,"incident flux reconstruction");
        System.out.println(c.r+","+q+","+c.dt+","+start+","+n+","+c.caught(1)+","+c.centre()+","+c.firstMatch
            +up.describe()+limited.describe()+layer.describe()+","+maxCourant+","+maxError+","+maxVolumeGap+","+(q==1?maxVGap:""));
    }
    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        if(args.length==0) {
            StringBuilder out=new StringBuilder("hydraulic_r,tracer_q,dt_s,lift_s,cells,cup_g,centre_C,match_s");
            for(String label:new String[]{"small_donor","small_limited","layer_donor"})
                for(String target:new String[]{"box","base","retained_at_origin","cup"})out.append(",").append(label).append("_").append(target).append("_mg");
            System.out.println(out+",max_C,max_balance_kg,max_flux_mismatch_m3,max_V_delta_mg");
            return;
        }
        Coupled solver=new Coupled("tracer",Integer.parseInt(args[0]),Double.parseDouble(args[2]));
        int split=Integer.parseInt(args[1]),start=Integer.parseInt(args[3]);
        check(start>=0 && start<3600 && start%60==0 && start%solver.dt==0,"start");
        Frozen coarse=new Frozen(solver,1);
        while(solver.time()<start)coarse.cycle();
        if(split==1)coarse.run(start);
        else {
            Frozen fine=new Frozen(solver,split);
            fine.lift(coarse.up,fine.up);
            fine.lift(coarse.limited,fine.limited);
            fine.lift(coarse.layer,fine.layer);
            fine.run(start);
        }
    }
}
