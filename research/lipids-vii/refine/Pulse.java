import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashSet;
import java.util.Set;

/** Diffusion of three exhaustive origins on a static mesh in cumulative liquid volume. */
final class Pulse {
    private static final double K=1./8192, MG=512;
    private static final int OBS=64;
    private static final double[] TOTAL={3./32,1./8,25./32};

    enum Mesh {uniform, focus, shifted}
    record Trial(Mesh mesh, int n, int k, int stages) {
        String id(){ return mesh+"_"+n+"_"+k+"_"+stages; }
    }
    private final Trial trial;
    private final int n;
    private final int[] observation;
    private final double[] width,left,right,stay;
    private final double[][] origin,stage,result;
    private double maxDebit,maxDrift,maxPartition;

    Pulse(Trial trial) {
        this.trial=trial;
        n=trial.n;
        if(n<128 || n%64!=0 || n>4096 || trial.k<=0 || trial.k>65536
                || (trial.stages!=1 && trial.stages!=2))
            throw new IllegalArgumentException("invalid case");
        observation=new int[n];
        width=new double[n]; left=new double[n];right=new double[n];stay=new double[n];
        origin=new double[3][n];stage=new double[3][n];result=new double[3][n];
        // Integer edges in units of 1/(2n) eliminate ambiguity at initial and output faces.
        final int units=2*n, start=trial.mesh==Mesh.focus?9:3;
        int edge=0;
        for(int i=0;i<n;i++){
            int x=16*edge/units; // position in sixteenths, rounded down
            int size=trial.mesh==Mesh.uniform?2:
                (x>=start && x<start+4?1:x>=start-2 && x<start+6?2:4);
            observation[i]=edge*OBS/units;
            if(observation[i]!=(edge+size-1)*OBS/units)
                throw new IllegalArgumentException("unaligned observation bin");
            width[i]=(double)size/units;
            int tag=edge>=units*7/8?1:(edge>=units*5/8 && edge<units*23/32?0:2);
            origin[tag][i]=width[i];
            if(i>0){
                double exchange=(2*K/trial.k)/(width[i]+width[i-1]);
                right[i-1]=exchange/width[i-1];
                left[i]=exchange/width[i];
            }
            edge+=size;
        }
        if(edge!=units) throw new IllegalArgumentException("mesh coverage");
        for(int i=0;i<n;i++){
            double debit=left[i]+right[i];
            if(!(debit>=0 && debit<=1))throw new IllegalArgumentException("explicit exchange exceeds capacity");
            stay[i]=1-debit;
            maxDebit=Math.max(maxDebit,debit);
        }
        check(origin);
    }

    // Move fractions of the old mass to neighbours. Each column totals one.
    private void exchange(double[][] a, double[][] b){
        for(int s=0;s<3;s++){
            double[] x=a[s],y=b[s];
            y[0]=stay[0]*x[0]+left[1]*x[1];
            for(int i=1;i<n-1;i++)
                y[i]=stay[i]*x[i]+right[i-1]*x[i-1]+left[i+1]*x[i+1];
            y[n-1]=stay[n-1]*x[n-1]+right[n-2]*x[n-2];
        }
    }

    private void check(double[][] x) {
        double a=0,b=0,c=0,p=0;
        for(int i=0;i<n;i++){
            double u=x[0][i],v=x[1][i],w=x[2][i];
            if(!(u>=0 && v>=0 && w>=0))throw new ArithmeticException("invalid stock");
            a+=u;b+=v;c+=w;
            p=Math.max(p,Math.abs(u+v+w-width[i])/width[i]);
        }
        maxPartition=Math.max(maxPartition,p);
        maxDrift=Math.max(maxDrift,MG*Math.max(Math.abs(a-TOTAL[0]),
                            Math.max(Math.abs(b-TOTAL[1]),Math.abs(c-TOTAL[2]))));
        if(!(maxPartition<=1e-11 && maxDrift<=MG*1e-12))
            throw new ArithmeticException("inventory drift: "+maxPartition+", "+maxDrift);
    }

    private void advance(){
        for(int j=0;j<trial.k;j++){
            exchange(origin,stage);
            check(stage);
            if(trial.stages==2){
                exchange(stage,result);
                for(int s=0;s<3;s++){
                    double[] a=origin[s],b=result[s];
                    for(int i=0;i<n;i++)a[i]=.5*(a[i]+b[i]);
                }
                check(origin);
            } else {
                for(int s=0;s<3;s++)System.arraycopy(stage[s],0,origin[s],0,n);
            }
        }
    }

    private void snapshot(BufferedWriter out,int seconds) throws IOException {
        double[][] mass=new double[3][OBS];
        for(int i=0;i<n;i++)
            for(int s=0;s<3;s++)mass[s][observation[i]]+=origin[s][i]*MG;
        for(int i=0;i<OBS;i++)
            out.write(trial.id()+","+seconds+","+i+","+mass[0][i]+","+mass[1][i]+","+mass[2][i]+"\n");
    }

    private void run(BufferedWriter runs,BufferedWriter bins,BufferedWriter timing) throws IOException {
        long elapsed=0;
        for(int half=1;half<=2;half++){
            long start=System.nanoTime();
            advance();
            elapsed+=System.nanoTime()-start;
            snapshot(bins,half*128);
        }
        long updates=2L*n*trial.k*trial.stages*3;
        runs.write(trial.id()+","+trial.mesh+","+n+","+trial.k+","+trial.stages+","+updates+","
                +maxDebit+","+maxDrift+","+maxPartition+"\n");
        timing.write(trial.id()+","+elapsed+"\n");
    }

    private static void refuse(Trial trial){
        try {new Pulse(trial);}
        catch(IllegalArgumentException expected){return;}
        throw new AssertionError("invalid mesh or step accepted");
    }

    public static void main(String[] args) throws IOException {
        Path dest=Path.of(args[0]);
        refuse(new Trial(Mesh.focus,256,63,2));    // dt too large for fine zone
        refuse(new Trial(Mesh.uniform,256,15,2));
        refuse(new Trial(Mesh.focus,160,2048,2)); // misaligned observation bins
        Set<Trial> cases=new LinkedHashSet<>();
        cases.add(new Trial(Mesh.uniform,128,128,1)); // original Euler bridge
        for(Mesh mesh:Mesh.values()){
            for(int n=128;n<=2048;n*=2) cases.add(new Trial(mesh,n,8192,2));
            for(int k=128;k<=4096;k*=2) cases.add(new Trial(mesh,256,k,2));
            cases.add(new Trial(mesh,2048,16384,2));
        }
        for(int n=128;n<=2048;n*=2){
            int k=3*n*n/2048;
            cases.add(new Trial(Mesh.focus,n,k,2));
            cases.add(new Trial(Mesh.uniform,3*n/2,2*k/3,2));
        }
        for(int warm=0;warm<3;warm++)new Pulse(new Trial(Mesh.focus,256,1024,2)).advance();
        try(var runs=Files.newBufferedWriter(dest.resolve("runs.csv"),StandardOpenOption.CREATE_NEW);
            var bins=Files.newBufferedWriter(dest.resolve("bins.csv"),StandardOpenOption.CREATE_NEW);
            var timing=Files.newBufferedWriter(dest.resolve("timings.csv"),StandardOpenOption.CREATE_NEW)){
            runs.write("id,mesh,n,k,stages,tag_cell_stages,max_outgoing,max_source_error_mg,max_partition_error\n");
            bins.write("id,t_s,bin,A_mg,B_mg,C_mg\n");
            timing.write("id,elapsed_ns\n");
            for(Trial trial:cases)new Pulse(trial).run(runs,bins,timing);
        }
    }
}
