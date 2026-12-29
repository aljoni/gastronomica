package org.gastronomica.studio;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import static org.gastronomica.studio.LipidProject.*;

/** Separate, bounded, checksummed instruction file. Reopen recomputes and verifies both histories. */
final class LipidFile {
    private LipidFile() {}
    private static final String MAGIC="Gastronomica Lipids 1";
    private static final int LIMIT=8192;
    record Opened(Pair data, int record, int cell) {}
    private static MessageDigest sha() {
        try {return MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e) {throw new AssertionError(e);}
    }
    static String digest(Run run) throws IOException {
        MessageDigest hash=sha();
        try (var out=new DataOutputStream(new BufferedOutputStream(new DigestOutputStream(
                OutputStream.nullOutputStream(),hash)))) {
            out.writeUTF(MODEL);
            for (var f : run.frames()) {
                cancelled();
                out.writeLong(f.tick());
                var l=f.ledger();
                for (double v : new double[]{l.meanC(),l.minC(),l.maxC(),l.solidKg(),l.liquidKg(),
                        l.sensibleJ(),l.excessJ(),l.removedKg(),l.removedJ(),l.bathJ(),l.bathInJ(),l.bathOutJ(),l.massErrorKg(),
                        l.heatErrorJ(),l.worstChannelErrorKg(),l.maxCfl()}) out.writeDouble(v);
                for(int k=0;k<4;k++) out.writeDouble(f.removedKg(k));
                for(int i=0;i<f.setup().cells();i++) {
                    var s=f.state(i);
                    out.writeDouble(s.temperatureC()); out.writeDouble(s.peakC());
                    for(int k=0;k<4;k++) out.writeDouble(s.removedKg(k));
                    out.writeDouble(s.crystallineKg()); out.writeDouble(s.liquidKg());
                    out.writeDouble(s.enthalpyJ());
                }
            }
        }
        return HexFormat.of().formatHex(hash.digest());
    }

    private static Programme programme(DataInputStream in) throws IOException {
        return new Programme(in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt());
    }
    private static void file(Path path,String ext) throws IOException {
        if (path.getFileName()==null || !path.getFileName().toString().endsWith(ext) || Files.isSymbolicLink(path))
            throw new IOException("Choose a regular "+ext+" file.");
    }
    private static void selection(int record,int cell,Fixture f) throws IOException {
        if(record<0 || record>LAST || cell<0 || cell>=f.cells()) throw new IOException("Invalid inspection cursor.");
    }
    static Opened read(Path path,java.util.function.IntConsumer progress) throws IOException {
        file(path,".lipid");
        if (!Files.isRegularFile(path) || Files.size(path)>LIMIT) throw new IOException("Expected a small regular .lipid project.");
        byte[] data;
        try(var input=Files.newInputStream(path)){data=input.readNBytes(LIMIT+1);}
        int len=data.length-32;
        if (len<1 || data.length>LIMIT || !Arrays.equals(DcwFile.hash(Arrays.copyOf(data,len)),Arrays.copyOfRange(data,len,data.length)))
            throw new IOException("Project checksum failed. Keep the original and retry a verified copy.");
        try(var in=new DataInputStream(new ByteArrayInputStream(data,0,len))) {
            if (!MAGIC.equals(in.readUTF()) || !MODEL.equals(in.readUTF())) throw new IOException("Incompatible lipid model or parameters.");
            var f=new Fixture(in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt());
            var project=new LipidProject(f,programme(in),programme(in));
            int record=in.readInt(), cell=in.readInt();
            selection(record,cell,f);
            String a=in.readUTF(), b=in.readUTF();
            if(in.read()!=-1) throw new IOException("Unexpected trailing content.");
            var calculated=project.calculate(null,progress);
            if(!a.equals(digest(calculated.a())) || !b.equals(digest(calculated.b())))
                throw new IOException("Computed history differs from saved reference. No substitution made.");
            return new Opened(calculated,record,cell);
        }
    }

    static void save(Path path, Pair pair,int record,int cell) throws IOException {
        file(path,".lipid");
        var input=pair.input();
        var f=input.fixture();
        selection(record,cell,f);
        var buf=new ByteArrayOutputStream();
        try(var out=new DataOutputStream(buf)) {
            out.writeUTF(MAGIC);out.writeUTF(MODEL);
            out.writeInt(f.initial());out.writeInt(f.mm());out.writeInt(f.contact());out.writeInt(f.scale());out.writeInt(f.rate());
            for(var p:List.of(input.a(),input.b())) {
                out.writeInt(p.first());out.writeInt(p.middle());out.writeInt(p.last());out.writeInt(p.at());out.writeInt(p.percent());
            }
            out.writeInt(record);out.writeInt(cell);
            out.writeUTF(digest(pair.a()));out.writeUTF(digest(pair.b()));
            out.write(DcwFile.hash(buf.toByteArray()));
        }
        if (buf.size()>LIMIT) throw new IOException("Exceeded project budget.");
        create(path,tmp->Files.write(tmp,buf.toByteArray()));
    }

    @FunctionalInterface interface Write { void put(Path staging) throws IOException; }
    static void create(Path dest, Write write) throws IOException {
        if (Files.exists(dest,LinkOption.NOFOLLOW_LINKS))
            throw new FileAlreadyExistsException("Use a new filename. Existing files are preserved.");
        Path tmp=Files.createTempFile(dest.toAbsolutePath().getParent(),".gas-lipids-",".part");
        try {
            write.put(tmp);
            try(var file=java.nio.channels.FileChannel.open(tmp,StandardOpenOption.WRITE)){file.force(true);}
            cancelled();
            // Atomic, no-clobber publication, even if two instances choose the same name.
            // Reject filesystems lacking hard links instead of opening an existing destination.
            try {Files.createLink(dest,tmp);}
            catch(UnsupportedOperationException e) {
                throw new IOException("Choose a local filesystem supporting hard links.",e);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** One aligned row per recording time. Values in kg and J refer to whole arrays.
     * A and B always share geometry and probe. Δ is B minus A, with percentages in points. */
    static void compare(Path path,Pair pair,int cell) throws IOException {
        file(path,".csv");
        var f=pair.input().fixture();
        selection(0,cell,f);
        var quantities=List.of("cell_C","peak_C","peak_minus_cell_K","solid_pct_remaining","liquid_pct_remaining",
                "drawn_pct_initial","cell_kJ_per_initial_kg","total_solid_kg","total_liquid_kg","total_drawn_kg",
                "total_bath_net_J","total_drawn_J");
        create(path,tmp->{
            try(var w=Files.newBufferedWriter(tmp)){
                w.write("AMF_split_v1_frozen,initial_C,thickness_mm,contact_W_m2K,scale,Hz,x0,y0,z0,pitch_m");
                var grid=f.setup();
                var prefix=new StringBuilder("predicted,").append(f.initial()).append(',').append(f.mm()).append(',')
                        .append(f.contact()).append(',').append(f.scale()).append(',').append(f.rate()).append(',')
                        .append(cell%grid.nx()).append(',').append(cell/grid.nx()%grid.ny()).append(',')
                        .append(cell/(grid.nx()*grid.ny())).append(',').append(grid.pitchM());
                for(var name:List.of("A","B")){
                    for(var key:List.of("first_C","at240_C","at360_C","draw_s","draw_pct"))
                        w.write(","+name+"_"+key);
                    var p=name.equals("A")?pair.input().a():pair.input().b();
                    prefix.append(',').append(p.first()).append(',').append(p.middle()).append(',').append(p.last())
                            .append(',').append(p.at()).append(',').append(p.percent());
                }
                w.write(",s");
                for(var q:quantities)w.write(",A_"+q+",B_"+q+",B_minus_A_"+q.replace("_pct_","_pp_"));
                w.write("\n");
                for(int k=0;k<=LAST;k++){
                    cancelled();
                    var a=comparisonRow(pair.a(),k,cell);var b=comparisonRow(pair.b(),k,cell);
                    w.write(prefix.toString()+","+k*SAMPLE);
                    for(int i=0;i<quantities.size();i++)w.write(","+a[i]+","+b[i]+","+(b[i]-a[i]));
                    w.write("\n");
                }
            }
        });
    }
    private static double[] comparisonRow(Run run,int k,int cell){
        var f=run.frame(k);var s=f.state(cell);var l=f.ledger();
        return new double[]{s.temperatureC(),s.peakC(),LipidView.Field.GAP.read(s),LipidView.Field.SOLID.read(s),
                LipidView.Field.LIQUID.read(s),LipidView.Field.REMOVED.read(s),LipidView.Field.ENERGY.read(s),
                l.solidKg(),l.liquidKg(),l.removedKg(),l.bathJ(),l.removedJ()};
    }

    /** Selected probe history or complete selected frame. Repeated totals are labelled separately. */
    static void export(Path path, Pair pair, int record, int cell, boolean volume) throws IOException {
        file(path,".csv");
        var f=pair.input().fixture();
        selection(record,cell,f);
        create(path,tmp->{
            try(var w=Files.newBufferedWriter(tmp)) {
                w.write("run,AMF_split_v1_frozen,initial_C,thickness_mm,contact_W_m2K,scale,Hz,first_C,at240_C,at360_C,draw_s,draw_pct,"
                        +"s,x0,y0,z0,pitch_m,cell_C,peak_C,solid_kg,liquid_kg,removed0_kg,removed1_kg,removed2_kg,removed3_kg,cell_J,"
                        +"total_solid_kg,total_liquid_kg,total_removed_kg,total_removed_J,total_sensible_J,total_excess_J,total_bath_net_J,total_bath_in_J,total_bath_out_J,"
                        +"mass_error_kg,energy_error_J,max_channel_error_kg,max_CFL\n");
                for(int side=0;side<2;side++){
                    var r=side==0 ? pair.a() : pair.b();
                    var p=r.programme();
                    var prefix=(side==0 ? "A," : "B,")+"predicted,"+f.initial()+","+f.mm()+","+f.contact()+","+f.scale()+","+f.rate()+","
                            +p.first()+","+p.middle()+","+p.last()+","+p.at()+","+p.percent()+",";
                    for(int k=volume ? record : 0;k<=(volume ? record : LAST);k++) {
                        var frame=r.frame(k);
                        var grid=frame.setup();
                        var l=frame.ledger();
                        String total=","+l.solidKg()+","+l.liquidKg()+","+l.removedKg()+","+l.removedJ()+","+l.sensibleJ()+","
                                +l.excessJ()+","+l.bathJ()+","+l.bathInJ()+","+l.bathOutJ()+","+l.massErrorKg()+","+l.heatErrorJ()+","+l.worstChannelErrorKg()+","+l.maxCfl()+"\n";
                        for(int i=volume ? 0 : cell;i<(volume ? grid.cells() : cell+1);i++) {
                            cancelled();
                            var s=frame.state(i);
                            w.write(prefix+k*SAMPLE+","+i%grid.nx()+","+i/grid.nx()%grid.ny()+","+i/(grid.nx()*grid.ny())
                                    +","+grid.pitchM()+","+s.temperatureC()+","+s.peakC()+","+s.crystallineKg()+","+s.liquidKg()
                                    +","+s.removedKg(0)+","+s.removedKg(1)+","+s.removedKg(2)+","+s.removedKg(3)+","+s.enthalpyJ()+total);
                        }
                    }
                }
            }
        });
    }
}
