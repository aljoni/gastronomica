import java.io.IOException;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Record the existing Lipids VII split scheme, including its two material origins.
 * No additions to the physical state. Outputs use little-endian binary64. */
final class Fields {
    private Fields() { }
    static String sha(byte[] data) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    static void write(Path f,byte[] data) throws IOException {
        Path tmp=f.resolveSibling(f.getFileName()+".part");
        Files.write(tmp,data,StandardOpenOption.CREATE_NEW);
        Files.move(tmp,f);
    }

    static void capture(ThermalVII m, Path out, String stem, double[] vap, double[] origin)
            throws IOException, NoSuchAlgorithmException {
        Coupled c=m.c;
        ByteBuffer grid=ByteBuffer.allocate(12*8*c.n).order(ByteOrder.LITTLE_ENDIAN);
        ByteBuffer flux=ByteBuffer.allocate(4*8*c.u.length).order(ByteOrder.LITTLE_ENDIAN);
        for (int i=0;i<c.n;i++) {
            if(c.tracked[i]!=c.rich[i])throw new IOException("mask");
            grid.putDouble(c.t[i]).putDouble(c.pressure(i)).putDouble(c.alpha[i]);
            for(int s=0;s<2;s++) {
                double toMg=Coupled.RHO[s]*1e6;
                grid.putDouble(c.ret[s][i]*toMg).putDouble(c.mob[s][i]*toMg).putDouble(c.label(s,i)*toMg);
            }
            grid.putDouble(c.rich[i]?1:0).putDouble(vap[i]).putDouble(origin[i]);
        }
        double[][] divergence = new double[2][c.N];
        for(int j=0;j<c.u.length;j++){
            flux.putDouble(c.u[j]).putDouble(c.v[j]);
            for(int s=0;s<2;s++){
                double flow=s==0?c.network.first(j):c.network.second(j);
                double rate=flow*Coupled.RHO[s]*1e6/c.dt;
                divergence[s][c.u[j]]+=rate;
                if(c.v[j]>=0)divergence[s][c.v[j]]-=rate;
                flux.putDouble(rate);
            }
        }
        for(int s=0;s<2;s++) for(int i=0;i<c.N;i++){
            if(!(Math.abs(divergence[s][i]-c.last[s][i])<1e-12))
                throw new IOException("link rate does not reproduce transport ledger");
        }
        double h=1000*c.dx,w=h*Math.sqrt(m.bed.J);
        StringBuilder meta=new StringBuilder("{\"format\":\"VII.fine.1\",\"case\":\""+m.id+"\",\"t_s\":"+c.time()
                +",\"dt_s\":"+c.dt+",\"J\":"+m.bed.J+",\"pitch_mm\":["+w+","+w+","+h+"]"
                +",\"shape\":[24,24,36,12],\"edges\":"+c.u.length+",\"centre_C\":"+c.centre()
                +",\"air_C\":"+c.air()+",\"plate_C\":"+c.plate+",\"kp\":"+m.rate
                +",\"vapour_g\":"+m.vapour*1000+",\"marked_g\":"+m.marked*1000);
        for(int s=0;s<2;s++){
            String key=s==0?"W":"L";
            double gram=Coupled.RHO[s]*1e3;
            meta.append(",\"").append(key).append("_cups_g\":").append(c.caught(s));
            meta.append(",\"").append(key).append("_apparatus_g\":[");
            for(int j=0;j<2;j++){
                if(j!=0)meta.append(',');
                meta.append('[').append(c.mob[s][c.n+j]*gram).append(',').append(c.tag[s][c.n+j]*gram)
                        .append(',').append(c.cup[s][j]*gram).append(',').append(c.cupTag[s][j]*gram).append(']');
            }
            meta.append(']');
        }
        meta.append(",\"sha256\":\"").append(sha(grid.array())).append("\",\"flux_sha256\":\"")
                .append(sha(flux.array())).append("\"}\n");
        write(out.resolve(stem+".bin"),grid.array());
        write(out.resolve(stem+".flux"),flux.array());
        write(out.resolve(stem+".json"),meta.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        System.out.println(stem+" "+c.time()+" "+c.centre()+" "+sha(grid.array()));
    }

    public static void main(String[] args) throws Exception {
        Path ref=Path.of(args[0]), manifest=Path.of(args[1]),out=Path.of(args[2]);
        String key=args[3];
        boolean half=key.equals("half");
        if (!List.of("step","ramp","half").contains(key)) throw new IllegalArgumentException("unknown study");
        String digest=sha(Files.readAllBytes(ref));
        if(!Files.readAllLines(manifest).contains(digest+"  fine/history.csv"))throw new IOException("fine record digest");
        ThermalVII m=new ThermalVII(key.equals("ramp")?"ramp":"moving",3,.5,half?"lessRate":"open",
                half?ThermalVII.K*.5:ThermalVII.K,1,1,.1);
        var lines=Files.readAllLines(ref).stream().filter(l->l.startsWith(m.id+",")).toList();
        Coupled c=m.c;
        if(c.nx!=36 || c.ny!=24 || c.nz!=24)throw new IOException("mesh");
        double[] vap=new double[c.n],origin=new double[c.n],previous=new double[c.n],marked=new double[c.n];
        int top=c.n-c.nx*c.ny,rows=0,count=0;
        StringBuilder history=new StringBuilder(ThermalVII.HISTORY+"\n");
        Writer discard=Writer.nullWriter();
        while(true){
            double t=c.time();
            boolean hit=t==c.firstMatch;
            if(hit || t%60==0){
                String row=m.row();
                if(!half && !row.equals(lines.get(rows)+"\n"))throw new IOException("history mismatch "+t);
                history.append(row);
                rows++;
                if(hit || t==1800 || t==2700 || t==3600 || t==9000){
                    capture(m,out,key+"_"+(hit?"hit":Integer.toString((int)t)),vap,origin);
                    count++;
                }
            }
            if(t==Coupled.END)break;
            if(t<Coupled.REST){
                System.arraycopy(c.mob[0],top,previous,top,c.n-top);
                System.arraycopy(c.tag[0],top,marked,top,c.n-top);
                m.evaporate(discard);
                for(int i=top;i<c.n;i++){
                    vap[i]+=(previous[i]-c.mob[0][i])*Coupled.RHO[0]*1e6;
                    origin[i]+=(marked[i]-c.tag[0][i])*Coupled.RHO[0]*1e6;
                }
            } else m.evaporate(discard);
            m.bed.step();
        }
        if(count!=5 || rows!=182 || (!half && lines.size()!=rows))throw new IOException("schedule");
        write(out.resolve(key+".csv"),history.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }
}
