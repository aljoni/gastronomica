import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Read-only sampling of the two coarse, open-surface ThermalVII reference designs. */
final class SpatialVII {
    private SpatialVII() { }
    static String digest(byte[] data) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }
    static void put(DataOutputStream out, double... values) throws IOException {
        for (double value : values) {
            if (!Double.isFinite(value)) throw new ArithmeticException("nonfinite sample");
            out.writeDouble(value);
        }
    }

    // Binary64 records. Volumes become mg per cell or g for the complete apparatus.
    static void frame(ThermalVII m, DataOutputStream out) throws IOException {
        Coupled c=m.c;
        if (c.nx!=12 || c.ny!=8 || c.nz!=8 || c.dx!=.01) throw new IOException("unexpected geometry");
        put(out,c.time(),c.air(),c.plate,c.centre(),m.bed.J,m.vapour*1e3,m.marked*1e3);
        for (int s=0;s<2;s++) {
            double scale=1e3*Coupled.RHO[s];
            put(out,c.caught(s),scale*(c.cupTag[s][0]+c.cupTag[s][1]),
                scale*(c.mob[s][c.n]+c.mob[s][c.n+1]),scale*(c.tag[s][c.n]+c.tag[s][c.n+1]));
        }
        for (int i=0;i<c.n;i++) {
            if (c.tracked[i]!=c.rich[i]) throw new IOException("unexpected source mask");
            put(out,c.t[i],c.pressure(i),c.alpha[i]);
            for (int s=0;s<2;s++) {
                double scale=1e6*Coupled.RHO[s];
                double a=scale*c.ret[s][i], b=scale*c.mob[s][i], d=scale*c.label(s,i);
                if (!(a>=0 && b>=0 && d>=0 && d<=a+b+1e-10)) throw new IOException("invalid origin");
                put(out,a,b,d);
            }
        }
    }

    static String extract(String name, List<String> history, DataOutputStream out) throws IOException {
        ThermalVII m=new ThermalVII(name,1,4,"open",ThermalVII.K,1,1,.1);
        List<String> expected=history.stream().filter(s->s.startsWith(m.id+",")).toList();
        Coupled c=m.c;
        int rows=0,frames=0;
        while (true) {
            boolean hit=c.time()==c.firstMatch;
            if (c.time()%60==0 || hit) {
                String row=m.row();
                if (rows>=expected.size() || !row.equals(expected.get(rows)+"\n"))
                    throw new IOException("unmatched history "+m.id+" at "+c.time()+" s");
                rows++;
                if (c.time()%600==0 || hit) {
                    frame(m,out);
                    frames++;
                }
            }
            if (c.time()==Coupled.END) break;
            m.evaporate(Writer.nullWriter());
            m.bed.step();
        }
        if (rows!=expected.size() || rows!=182 || frames!=20 || c.firstMatch<=0)
            throw new IOException("unexpected capture schedule");
        return "{\"case\":\""+m.id+"\",\"historyRowsMatched\":"+rows+
                ",\"first70_s\":"+c.firstMatch+",\"frames\":"+frames+"}";
    }

    public static void main(String[] args) throws Exception {
        Path root=Path.of(args[1]);
        byte[] raw=Files.readAllBytes(Path.of(args[0],"history.csv"));
        String sha=digest(raw);
        String manifest=Files.readString(Path.of("../thermal/reference.sha256"));
        if (!manifest.lines().anyMatch(r->r.equals(sha+"  main/history.csv")))
            throw new IOException("history.csv differs from thermal/main reference");
        List<String> history=new String(raw,StandardCharsets.US_ASCII).lines().toList();
        if (!history.getFirst().equals(ThermalVII.HISTORY)) throw new IOException("history schema");
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        String a,b;
        try (DataOutputStream out=new DataOutputStream(buffer)) {
            a=extract("moving",history,out);
            b=extract("ramp",history,out);
        }
        byte[] records=buffer.toByteArray();
        if (records.length!=40*(15+9*768)*8) throw new IOException("record count");
        String html=Files.readString(Path.of("spatial.html.in"));
        if (html.split("__DATA__", -1).length!=2) throw new IOException("invalid template");
        String result=html.replace("__DATA__",Base64.getEncoder().encodeToString(records));
        String receipt="{\"format\":\"VII.spatial.1\",\"dt_s\":4,\"cells\":768,\"runs\":["+a+","+b+
            "],\"historySHA256\":\""+sha+"\",\"dataSHA256\":\""+digest(records)+
            "\",\"htmlSHA256\":\""+digest(result.getBytes(StandardCharsets.UTF_8))+"\"}\n";
        Files.writeString(root.resolve("index.html"),result,StandardOpenOption.CREATE_NEW);
        Files.writeString(root.resolve("receipt.json"),receipt,StandardOpenOption.CREATE_NEW);
        System.out.print(receipt);
    }
}
