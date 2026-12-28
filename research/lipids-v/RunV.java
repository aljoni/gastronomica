import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.gastronomica.SharedPores;

/** Numerical experiments and deterministic recording. No desktop dependency. */
final class RunV {
    static final String[] DEMO={"fast","slow","oilsealed","watersealed","cap","blocked"};
    static final String[] TITLES={"Step to 90 °C","75 min ramp","Lipid paths closed","Water paths closed","Fat-rich cap","West restriction"};
    static final String[] SUMMARY=("centre plate air water lipid Wtag Ltag Wwest Lwest Weast Least "
            +"Wwtag Lwtag Wetag Letag pWest pEast wellWest wellEast").split(" ");
    static final String HEADER="id,r,dt_s,time_s,centre_C,alpha,pressure_Pa,water_g,lipid_g,west_water_g,west_lipid_g,tag_water_g,tag_lipid_g,"
        +"ret_water_g,ret_lipid_g,mob_water_g,mob_lipid_g,well_water_g,well_lipid_g,local_water_mg,local_lipid_mg,local_tag_water_mg,local_tag_lipid_mg,"
        +"max_mass_error_kg,max_tag_error_kg,max_heat_error_J,max_work_error_J,work_J,loss_J,air_J,exit_J,plate_C,peak_Pa,max_row,max_thermal,min_void,match_s,well_cross_g,dry_g,initial_water_g,initial_lipid_g";
    static String stamp() throws Exception {
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        for(Class<?> cl:List.of(RunV.class,Coupled.class,SharedPores.class,SharedPores.Store.class,SharedPores.Path.class,SharedPores.Support.class))
            try(InputStream in=cl.getResourceAsStream("/"+cl.getName().replace('.','/')+".class")){md.update(in.readAllBytes());}
        return HexFormat.of().formatHex(md.digest());
    }
    static double[][] rows(Coupled c){
        return new double[][]{c.alpha,c.t,c.neutral,c.ret[0],c.ret[1],c.mob[0],c.mob[1],c.tag[0],c.tag[1],
                c.last[0],c.last[1],c.cup[0],c.cup[1],c.cupTag[0],c.cupTag[1]};
    }
    static byte[] encode(Coupled c) throws Exception {
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(buf)){
            out.writeUTF(Coupled.VERSION);out.writeUTF(stamp());out.writeUTF(c.id);
            out.writeInt(c.r);out.writeDouble(c.dt);out.writeLong(c.tick);
            for(double q:new double[]{c.plate,c.ambientJ,c.sinkJ,c.workJ,c.lossJ,c.peakP,c.peakRow,c.peakThermal,c.minVoid,
                    c.massError,c.tagError,c.thermalError,c.workError,c.wellExchange,c.firstMatch})out.writeDouble(q);
            for(double[] row:rows(c))for(double q:row)out.writeDouble(q);
            out.write(MessageDigest.getInstance("SHA-256").digest(buf.toByteArray()));
        }
        return buf.toByteArray();
    }
    static Coupled read(Path f) throws Exception {
        if(Files.isSymbolicLink(f)||Files.size(f)>4_000_000)throw new IOException("oversize/link");
        byte[] buf=Files.readAllBytes(f);
        int end=buf.length-32;
        if(end<1||!Arrays.equals(Arrays.copyOfRange(buf,end,buf.length),MessageDigest.getInstance("SHA-256").digest(Arrays.copyOf(buf,end))))
            throw new IOException("digest");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(buf,0,end))){
            if(!in.readUTF().equals(Coupled.VERSION)||!in.readUTF().equals(stamp()))throw new IOException("version/build");
            Coupled c=new Coupled(in.readUTF(),in.readInt(),in.readDouble());
            c.tick=in.readLong();
            if(c.tick<0||c.time()>Coupled.END)throw new IOException("time");
            c.plate=in.readDouble();c.ambientJ=in.readDouble();c.sinkJ=in.readDouble();c.workJ=in.readDouble();c.lossJ=in.readDouble();
            c.peakP=in.readDouble();c.peakRow=in.readDouble();c.peakThermal=in.readDouble();c.minVoid=in.readDouble();
            c.massError=in.readDouble();c.tagError=in.readDouble();c.thermalError=in.readDouble();c.workError=in.readDouble();
            c.wellExchange=in.readDouble();c.firstMatch=in.readDouble();
            for(double[] row:rows(c))for(int i=0;i<row.length;i++){
                row[i]=in.readDouble();if(!Double.isFinite(row[i]))throw new IOException("nonfinite");
            }
            if(in.available()!=0)throw new IOException("trailing bytes");
            c.refresh();c.balance();return c;
        }
    }
    static void save(Coupled c,Path dest) throws Exception {
        if(Files.exists(dest,LinkOption.NOFOLLOW_LINKS))throw new FileAlreadyExistsException(dest.toString());
        Path tmp=dest.resolveSibling(dest.getFileName()+".pending");
        byte[] b=encode(c);
        Files.write(tmp,b,StandardOpenOption.CREATE_NEW,StandardOpenOption.SYNC);
        if(!Arrays.equals(b,encode(read(tmp))))throw new IOException("roundtrip");
        Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE);
    }
    static double scale(int s){return Coupled.RHO[s]*1e3;}
    static double g(Coupled c,int s,int d){return c.cup[s][d]*scale(s);}
    static double gt(Coupled c,int s,int d){return c.cupTag[s][d]*scale(s);}
    static double well(Coupled c,int i){return c.mob[0][i]*scale(0)+c.mob[1][i]*scale(1);}
    static void frame(Coupled c,Writer out)throws IOException {
        StringBuilder b=new StringBuilder(185000);
        b.append("{\"s\":").append((int)c.time()).append(",\"summary\":{");
        double[] sum={c.centre(),c.plate,c.air(),c.caught(0),c.caught(1),gt(c,0,0)+gt(c,0,1),gt(c,1,0)+gt(c,1,1),
            g(c,0,0),g(c,1,0),g(c,0,1),g(c,1,1),gt(c,0,0),gt(c,1,0),gt(c,0,1),gt(c,1,1),
            c.pressure(c.n),c.pressure(c.n+1),well(c,c.n),well(c,c.n+1)};
        for(int i=0;i<sum.length;i++){
            if(i>0)b.append(',');b.append('"').append(SUMMARY[i]).append("\":").append(sum[i]);
        }
        b.append("},\"grid\":[");
        for(int i=0;i<c.n;i++){
            if(i>0)b.append(',');
            b.append('[').append(c.t[i]).append(',').append(c.alpha[i]).append(',').append(c.pressure(i));
            for(int s=0;s<2;s++)b.append(',').append(c.ret[s][i]*scale(s)*1000).append(',').append(c.mob[s][i]*scale(s)*1000);
            for(int s=0;s<2;s++)b.append(',').append(c.label(s,i)*scale(s)*1000);
            b.append(',').append(c.last[0][i]).append(',').append(c.last[1][i]).append(']');
        }
        out.write(b.append("]}").toString());
    }
    static String summary(Coupled c){
        double[] ret=new double[2],mob=new double[2],w=new double[2],local=new double[2],origin=new double[2];
        double alpha=0,pressure=0;
        for(int i=0;i<c.N;i++){
            if(i<c.n){alpha+=c.alpha[i];pressure+=c.pressure(i);}
            for(int s=0;s<2;s++){
                double mult=scale(s);
                if(i<c.n){
                    ret[s]+=c.ret[s][i]*mult;mob[s]+=c.mob[s][i]*mult;
                    if(i%c.nx/c.r==5 && i/c.nx%c.ny/c.r==3 && i/c.nx/c.ny/c.r==0){
                        local[s]+=(c.ret[s][i]+c.mob[s][i])*mult*1000;
                        origin[s]+=c.label(s,i)*mult*1000;
                    }
                }else w[s]+=c.mob[s][i]*mult;
            }
        }
        StringBuilder b=new StringBuilder(c.id+","+c.r+","+c.dt);
        for(double x:new double[]{c.time(),c.centre(),alpha/c.n,pressure/c.n,c.caught(0),c.caught(1),g(c,0,0),g(c,1,0),
                gt(c,0,0)+gt(c,0,1),gt(c,1,0)+gt(c,1,1),ret[0],ret[1],mob[0],mob[1],w[0],w[1],
                local[0],local[1],origin[0],origin[1],c.massError,c.tagError,c.thermalError,c.workError,c.workJ,c.lossJ,c.ambientJ,c.sinkJ,
                c.plate,c.peakP,c.peakRow,c.peakThermal,c.minVoid,c.firstMatch,c.wellExchange,Arrays.stream(c.dry).sum()*1000,c.initial[0]*scale(0),c.initial[1]*scale(1)})b.append(',').append(x);
        return b.toString();
    }
    static void run(Coupled c,int stop,Writer frames,Writer trace)throws IOException{
        if(stop<c.time()||stop>Coupled.END||stop%c.dt!=0)throw new IllegalArgumentException("off grid or rewind");
        boolean first=true;
        while(true){
            if(c.time()%60==0||c.time()==c.firstMatch){
                c.balance();if(trace!=null)trace.write(summary(c)+"\n");
            }
            if(frames!=null&&c.time()%300==0){if(!first)frames.write(",");frame(c,frames);first=false;}
            if(c.time()==stop){c.balance();break;}
            c.advance();
        }
    }
    static void view(Path root)throws Exception {
        Files.createDirectory(root);
        try(Writer out=Files.newBufferedWriter(root.resolve("view.json"),StandardCharsets.UTF_8);
            Writer trace=Files.newBufferedWriter(root.resolve("history.csv"))){
            trace.write(HEADER+"\n");
            out.write("{\"shape\":[12,8,8],\"pitch_mm\":10,\"fields\":[\"T\",\"alpha\",\"pressure\",\"Wr\",\"Wm\",\"Lr\",\"Lm\",\"Wtag\",\"Ltag\",\"Wout\",\"Lout\"],\"cases\":[");
            for(int i=0;i<DEMO.length;i++){
                Coupled c=new Coupled(DEMO[i],1,4);
                if(i>0)out.write(",");
                out.write("{\"id\":\""+c.id+"\",\"title\":\""+TITLES[i]+"\",\"frames\":[");
                run(c,Coupled.END,out,trace);out.write("]}");save(c,root.resolve(c.id+".bin"));
            }
            out.write("]}\n");
        }
    }
    public static void main(String[] args)throws Exception {
        if(args[0].equals("view")){view(Path.of(args[1]));return;}
        if(args[0].equals("header")){System.out.println(HEADER);return;}
        Coupled c;
        if(args[0].equals("resume"))c=read(Path.of(args[1]));
        else if(args[0].equals("run"))c=new Coupled(args[1],Integer.parseInt(args[2]),Double.parseDouble(args[3]));
        else throw new IllegalArgumentException("command");
        int j=args[0].equals("run")?4:2;
        run(c,Integer.parseInt(args[j]),null,null);
        if(args.length>j+1)save(c,Path.of(args[j+1]));
        System.out.println(summary(c));
    }
}
