import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;
import org.gastronomica.LipidHeating.Knot;
import org.gastronomica.MeltSpectrum;
import org.gastronomica.MeltSpectrum.State;

/** Fixed conductance fixture. Each node holds an independent isolated lipid aliquot. */
public final class ArrayTrial {
    static final double CP=2000, RHO=917, K=.175;
    static final int END=600;
    final int n, rate, nx, ny, nz, count, drawAt;
    final double h, dt, original, initial, base, finish, draw, contact;
    final String sample, closure, inputs;
    final MeltSpectrum law;
    final State[] cells;
    final double[] heat, plate, transfers=new double[4];
    final Path out;
    double supplied, capturedHeat, capturedMass, maxMass, maxEnergy, maxChannel, maxCfl;
    int tick;

    static void check(boolean ok, String what) {
        if (!ok) throw new IllegalArgumentException(what);
    }
    static double number(String arg, double low, double high) {
        double v=Double.parseDouble(arg);
        check(v>=low && v<=high,"Outside fixture limits: "+arg);
        return v;
    }
    ArrayTrial(String[] args) throws Exception {
        check(args.length==12 || args.length==13,
            "table.csv newDir sample split|flat scale stepsPerSec startC firstC h drawSecond drawFraction lastC [state]");
        var file=Path.of(args[0]);
        inputs=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        out=Path.of(args[1]);
        sample=args[2]; closure=args[3];
        check(Set.of("AMF","AMF41").contains(sample) && Set.of("split","flat").contains(closure),"Unknown path");
        n=Integer.parseInt(args[4]); rate=Integer.parseInt(args[5]);
        check(n>0 && rate>0 && rate<=Integer.MAX_VALUE/END,"Invalid resolution");
        long size=Math.multiplyExact(Math.multiplyExact(384L*n,n),n);
        check(size<=(Runtime.getRuntime().maxMemory()-16_777_216L)/512,"Increase heap for grid");
        nx=12*n; ny=8*n; nz=4*n; count=(int)size;
        dt=1./rate; h=.004/n; original=RHO*h*h*h;
        initial=number(args[6],10,35); base=number(args[7],10,35); contact=number(args[8],0,Double.MAX_VALUE);
        drawAt=Integer.parseInt(args[9]);
        check(drawAt>120 && drawAt<300,"Draw must be strictly between 120 and 300 s");
        draw=number(args[10],0,1);
        finish=number(args[11],10,35);
        List<double[]> rows=new ArrayList<>();
        for (String line:Files.readAllLines(file)) {
            String[] r=line.split(",");
            if (r[0].equals(sample)) rows.add(new double[]{Double.parseDouble(r[1]),
                    Double.parseDouble(r[2])/100,Double.parseDouble(r[4])/100,Double.parseDouble(r[6])*1000});
        }
        check(rows.size()==4,"Expected four landmarks");
        double[] a=rows.getFirst(), b=rows.getLast();
        var knots=new ArrayList<Knot>();
        for (var r:rows) {
            double part=closure.equals("split") ? a[2]-r[2] : (a[2]-b[2])*(a[1]-r[1])/(a[1]-b[1]);
            knots.add(new Knot(r[0],r[1],a[3]*part));
        }
        law=new MeltSpectrum(knots,CP,MeltSpectrum.Cooling.FROZEN_INVENTORIES);
        cells=new State[count]; heat=new double[count]; plate=new double[count];
        Arrays.fill(cells,law.start(original,initial));
        for (int j=0;j<ny;j++) for (int i=0;i<nx;i++) {
            double hc=(i>=n && i<9*n && j>=2*n && j<7*n) ? contact : contact/12;
            plate[j*nx+i]=hc==0 ? 0 : h*h/(1/hc+h/(2*K));
        }
        checkStep();
        if (args.length==13) resume(Path.of(args[12]));
        Files.createDirectory(out);
        Files.writeString(out.resolve("config.txt"),signature(END*rate)+"\nresumed_at_s="+tick/rate+"\n");
    }

    void checkStep() {
        for (int i=0;i<count;i++) {
            int x=i%nx,y=i/nx%ny,z=i/(nx*ny);
            int edges=6-(x==0 || x==nx-1?1:0)-(y==0 || y==ny-1?1:0)-(z==0 || z==nz-1?1:0);
            double r=dt*(edges*K*h+plate[i])/(CP*cells[i].kg());
            check(r<=1,"Reduce timestep for positivity");
            maxCfl=Math.max(maxCfl,r);
        }
    }
    void pair(int i,int j) {
        double q=dt*K*h*(cells[j].temperatureC()-cells[i].temperatureC());
        heat[i]+=q; heat[j]-=q;
    }
    void step() {
        double source=tick<240*rate ? base : tick<360*rate ? 11 : finish;
        Arrays.fill(heat,0);
        double q=0;
        for (int i=0;i<count;i++) {
            if (i%nx>0) pair(i,i-1);
            if (i/nx%ny>0) pair(i,i-nx);
            if (i>=nx*ny) pair(i,i-nx*ny);
            if (plate[i]>0) {
                double v=dt*plate[i]*(source-cells[i].temperatureC());
                q+=v; heat[i]+=v;
            }
        }
        supplied+=q;
        for (int i=0;i<count;i++) cells[i]=cells[i].supply(heat[i]);
        if (++tick==drawAt*rate) {
            double[] f={draw,draw,draw,draw};
            for (int i=0;i<count;i++) {
                var d=cells[i].draw(f);
                capturedMass+=d.kg();
                capturedHeat+=d.enthalpyJ();
                for (int r=0;r<4;r++) transfers[r]+=d.residual().removedKg(r)-cells[i].removedKg(r);
                cells[i]=d.residual();
            }
            checkStep();
        }
    }

    String signature(int step) {
        return "array/1 "+MeltSpectrum.VERSION+" "+inputs+" "+sample+" "+closure+" "+n+" "+rate+" "
            +initial+" "+base+" "+contact+" "+(step>=300*rate ? drawAt+" "+draw : "pending")
            +" "+(step>360*rate ? finish : "pending");
    }
    void checkpoint() throws IOException {
        Path dst=out.resolve("t"+tick/rate+".bin"), tmp=out.resolve("frame.part");
        try (var b=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
            b.writeInt(tick);
            b.writeUTF(signature(tick));
            for (double d:new double[]{supplied,capturedHeat,capturedMass,maxMass,maxEnergy,maxChannel,maxCfl})
                b.writeDouble(d);
            for (double d:transfers) b.writeDouble(d);
            for (var s:cells) {
                b.writeDouble(s.temperatureC()); b.writeDouble(s.peakC());
                for (int j=0;j<4;j++) b.writeDouble(s.removedKg(j));
            }
        }
        Files.move(tmp,dst,StandardCopyOption.ATOMIC_MOVE);
        Files.writeString(receipt(dst),hash(dst)+"\n",StandardOpenOption.CREATE_NEW);
    }
    static Path receipt(Path p) { return p.resolveSibling(p.getFileName()+".sha256"); }
    static String hash(Path p) throws IOException {
        try {
            var digest=MessageDigest.getInstance("SHA-256");
            try (var in=new java.security.DigestInputStream(Files.newInputStream(p),digest)) {
                in.transferTo(OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    void resume(Path path) throws IOException {
        check(Files.readString(receipt(path)).strip().equals(hash(path)),"Checkpoint checksum mismatch");
        try (var b=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            tick=b.readInt();
            check((tick==120*rate || tick==300*rate) && signature(tick).equals(b.readUTF()),"Incompatible prefix");
            supplied=b.readDouble(); capturedHeat=b.readDouble(); capturedMass=b.readDouble();
            maxMass=b.readDouble(); maxEnergy=b.readDouble(); maxChannel=b.readDouble(); maxCfl=b.readDouble();
            for (int i=0;i<4;i++) transfers[i]=b.readDouble();
            for (int i=0;i<count;i++) {
                double c=b.readDouble(),peak=b.readDouble();
                double[] removed=new double[4];
                for (int j=0;j<4;j++) removed[j]=b.readDouble();
                cells[i]=law.restore(original,c,peak,removed);
            }
            check(b.read()==-1,"Trailing checkpoint bytes");
            checkStep();
        }
    }

    void observe(BufferedWriter ledger, DataOutputStream frames) throws IOException {
        double liquid=0, solid=0, sensible=0, excess=0, temp=0, lo=35, hi=10;
        double[] ledgerMass=new double[4];
        for (State s:cells) {
            liquid+=s.liquidKg(); solid+=s.crystallineKg();
            sensible+=s.sensibleJ(); excess+=s.transitionJ();
            double c=s.temperatureC();
            temp+=c; lo=Math.min(lo,c); hi=Math.max(hi,c);
            for (int j=0;j<4;j++) ledgerMass[j]+=s.removedKg(j);
            if (frames!=null) {
                frames.writeDouble(c); frames.writeDouble(s.peakC());
                frames.writeDouble(s.crystallineKg()); frames.writeDouble(s.liquidKg());
                frames.writeDouble(s.enthalpyJ());
            }
        }
        double me=solid+liquid+capturedMass-original*count;
        double ee=sensible+excess+capturedHeat-law.start(original,initial).enthalpyJ()*count-supplied;
        maxMass=Math.max(maxMass,Math.abs(me));
        maxEnergy=Math.max(maxEnergy,Math.abs(ee));
        for (int j=0;j<4;j++) maxChannel=Math.max(maxChannel,Math.abs(ledgerMass[j]-transfers[j]));
        check(maxMass<1e-12 && maxChannel<1e-12 && maxEnergy<1e-7,"Ledger drift");
        ledger.write(tick/rate+","+temp/count+","+lo+","+hi+","+solid+","+liquid+","+capturedMass
                +","+sensible+","+excess+","+capturedHeat+","+supplied+","+me+","+ee+","+maxChannel+","+maxCfl+"\n");
    }

    void run() throws IOException {
        try (var ledger=Files.newBufferedWriter(out.resolve("ledger.csv"));
             var frames=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(out.resolve("field.f64"))))) {
            ledger.write("s,cellMean_C,min_C,max_C,solid_kg,liquid_kg,draw_kg,sensible_J,excess_J,draw_J,bath_J,massError_kg,energyError_J,maxChannelError_kg,maxCFL\n");
            for (;;) {
                if (tick%(10*rate)==0 || tick==drawAt*rate) {
                    observe(ledger, tick%(10*rate)==0 && (n<=2 || tick%(120*rate)==0) ? frames : null);
                    if (tick==120*rate || tick==300*rate || tick==END*rate) checkpoint();
                }
                if (tick==END*rate) break;
                step();
            }
        }
        Files.writeString(out.resolve("OK"),"ledger checked through "+END+" s\n");
    }
    public static void main(String[] args) throws Exception { new ArrayTrial(args).run(); }
}
