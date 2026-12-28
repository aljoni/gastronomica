import java.io.*;
import java.nio.file.*;
import java.util.Locale;

/** V-compatible records plus explicitly reported affine kinematics. */
final class SeriesVI {
    static final String[] CASES={"moving","fixed","ramp","cap","base","restricted"};
    static String frame(AffineBed m) throws IOException {
        StringWriter w=new StringWriter();
        RunV.frame(m.c,w);
        String f=w.toString();
        int at=f.indexOf("},\"grid\"");
        return f.substring(0,at)+",\"J\":"+m.J+",\"area_cm2\":"+(96*m.J)+",\"work_J\":"+m.applied
            +",\"elastic_J\":"+(m.spring+m.poreEnergy())+",\"loss_J\":"+m.c.lossJ
            +",\"density\":"+m.density()+",\"void_min\":"+m.voidFraction()+f.substring(at);
    }
    static String header(){
        return "design,"+RunV.HEADER.replace("work_J","net_pore_work_J")
            +",J,area_cm2,density_kgm3,min_void_current,free_strain,spring_J,elastic_J,applied_J,relax_loss_J,max_force_residual_Pa";
    }
    static String line(AffineBed m){
        return m.name+","+RunV.summary(m.c)+","+m.J+","+96*m.J+","+m.density()+","+m.minGap+","+m.stressFree()
            +","+m.spring+","+(m.spring+m.poreEnergy())+","+m.applied+","+m.creepLoss+","+m.maxForceError;
    }
    static void run(AffineBed m,int stop,Writer trace,Writer frames) throws Exception {
        if(stop<m.c.time()||stop>10800||stop%m.c.dt!=0)throw new IllegalArgumentException("invalid endpoint");
        boolean first=true;
        while(true){
            double t=m.c.time();
            if(t%60==0 || t==m.c.firstMatch || t==stop){
                m.balance();
                if(trace!=null)trace.write(line(m)+"\n");
            }
            if(frames!=null&&t%300==0){if(!first)frames.write(",");frames.write(frame(m));first=false;}
            if(t==stop)return;
            m.step();
        }
    }
    static void series(Path dest)throws Exception{
        Files.createDirectory(dest);
        try(Writer out=Files.newBufferedWriter(dest.resolve("view.json"));
            Writer tr=Files.newBufferedWriter(dest.resolve("history.csv"))){
            tr.write(header()+"\n");
            out.write("{\"shape\":[12,8,8],\"pitch_mm\":10,\"fields\":[\"T\",\"alpha\",\"pressure\",\"Wr\",\"Wm\",\"Lr\",\"Lm\",\"Wtag\",\"Ltag\",\"Wout\",\"Lout\"],\"cases\":[");
            for(String id:CASES){
                if(!id.equals(CASES[0]))out.write(",");
                AffineBed m=new AffineBed(id,1,4);
                out.write("{\"id\":\""+id+"\",\"title\":\""+id+"\",\"frames\":[");
                run(m,10800,tr,out);
                out.write("]}");
                System.out.println(line(m));
            }
            out.write("]}\n");
        }
    }
    public static void main(String[] argv)throws Exception{
        Locale.setDefault(Locale.ROOT);
        if(argv[0].equals("series")){series(Path.of(argv[1]));return;}
        AffineBed m=new AffineBed(argv[0],Integer.parseInt(argv[1]),Double.parseDouble(argv[2]));
        try(Writer out=Files.newBufferedWriter(Path.of(argv[3]),StandardOpenOption.CREATE_NEW)){
            out.write(header()+"\n");run(m,10800,out,null);System.out.println(line(m));
        }
    }
}
