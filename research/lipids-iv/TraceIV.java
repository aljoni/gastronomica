import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
import java.util.zip.GZIPOutputStream;
import static java.nio.file.StandardOpenOption.CREATE_NEW;

/** One query at a time through the actual signed, sparse transfer history. */
public final class TraceIV {
    static final String FIELDS="id,time_s,x,y,z,region,T_C,retained_mg,mobile_mg,p_Pa,fx_mg_s,fy_mg_s,fz_mg_s,west_mg,east_mg";
    static final String TOTALS="id,time_s,mean_C,plate_C,retained_g,mobile_g,storedW_g,storedE_g,west_g,east_g,pressureW_Pa,pressureE_Pa,residual_J";
    final HotBed b;
    final double[][] fractions,input;
    final double[] exit,trace,down,up;
    double worst;
    TraceIV(String id){
        b=new HotBed(HotBed.Setup.standard(id));
        int length=HotBed.END/b.dt;
        fractions=new double[length][b.ne];
        input=new double[length][b.n];
        exit=new double[b.ne];
        trace=new double[b.n];
        down=new double[b.n+2];up=down.clone();
    }
    void advance(){
        int j=b.t/b.dt;
        b.step();
        for(int k=0;k<b.ne;k++)fractions[j][k]=b.circuit.fraction(k);
        System.arraycopy(b.inc,0,input[j],0,b.n);
    }
    // Queries are cumulative. Selecting an interval subtracts two queries.
    double[] origin(int w){
        Arrays.fill(exit,0);exit[b.ne-2+w]=1;
        Arrays.fill(trace,0);
        double[] next=down,now=up;
        Arrays.fill(next,0);
        for(int s=b.t/b.dt-1;s>=0;s--){
            b.circuit.pullback(fractions[s],next,exit,now);
            double[] source=input[s];
            for(int i=0;i<b.n;i++)trace[i]+=source[i]*now[i];
            double[] tmp=next;next=now;now=tmp;
        }
        double sum=0,dep=0;
        for(int i=0;i<b.n;i++){
            if(!(trace[i]>=0))throw new AssertionError("Negative attribution");
            sum+=trace[i];dep+=trace[i]*b.region[i];
        }
        worst=Math.max(worst,Math.max(Math.abs(sum-b.released[w]),Math.abs(dep-b.rich[w])));
        if(!(worst<1e-12))throw new AssertionError("Forward/backward discrepancy "+worst);
        return trace.clone();
    }
    void record(Writer grid,Writer totals)throws IOException{
        String id=b.cfg.id();
        double[] initial=b.r.clone();
        do{
            var q=b.check();
            int n=b.n;
            totals.write(id+","+b.t+","+q.mean()+","+b.pan+","+q.trapped()*1000+","+q.moving()*1000+","+
                b.m[n]*1000+","+b.m[n+1]*1000+","+b.released[0]*1000+","+b.released[1]*1000+","+
                b.node[n].gauge(b.m[n])+","+b.node[n+1].gauge(b.m[n+1])+","+q.residual()+"\n");
            double[] west=origin(0),east=origin(1);
            double[][] flow=new double[3][n];
            if(b.t>0)for(int k=0;k<b.interior;k++)flow[b.axis[k]][b.edge[k].a()]=b.circuit.sent(k)*1e6/b.dt;
            for(int i=0;i<n;i++){
                if(west[i]+east[i]+b.r[i]>initial[i]+1e-14)throw new AssertionError("Over-attribution");
                grid.write(id+","+b.t+","+i%b.nx+","+i/b.nx%b.ny+","+i/(b.nx*b.ny)+","+b.region[i]+","+
                    b.T[i]+","+1e6*b.r[i]+","+1e6*b.m[i]+","+b.node[i].gauge(b.m[i])+","+
                    flow[0][i]+","+flow[1][i]+","+flow[2][i]+","+1e6*west[i]+","+1e6*east[i]+"\n");
            }
            if(b.t==HotBed.END)break;
            for(int i=0;i<60/b.dt;i++)advance();
        }while(true);
        System.out.println(id+" maximum discrepancy in total or enriched provenance, kg "+worst);
    }
    public static void main(String[] args)throws Exception{
        var dir=Path.of(args[0]);
        try(var grid=new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(
                Files.newOutputStream(dir.resolve("network.csv.gz"),CREATE_NEW),65536),java.nio.charset.StandardCharsets.UTF_8));
            var history=Files.newBufferedWriter(dir.resolve("network-totals.csv"),CREATE_NEW)){
            grid.write(FIELDS+"\n");history.write(TOTALS+"\n");
            for(String id:new String[]{"marbled","blocked","cap","base"})new TraceIV(id).record(grid,history);
        }
    }
}
