import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Immutable, build-bound restart generations for a scalar outlet intervention. */
final class ForkVI {
    static byte[] digest(byte[] bytes)throws Exception{return MessageDigest.getInstance("SHA-256").digest(bytes);}
    static byte[] build()throws Exception{
        var md=MessageDigest.getInstance("SHA-256");
        for(Class<?> cl:List.of(AffineBed.class,SeriesVI.class,ForkVI.class,org.gastronomica.AffineSupport.class,
            org.gastronomica.AffineSupport.Solution.class,RunV.class)){
            try(InputStream s=cl.getResourceAsStream("/"+cl.getName().replace('.','/')+".class")){md.update(s.readAllBytes());}
        }
        return md.digest();
    }
    static byte[] state(AffineBed m)throws Exception{
        if(!m.name.equals("moving") || m.c.r!=1 || m.c.dt!=4 || m.c.time()%300!=0)throw new IllegalArgumentException("unsupported generation");
        m.balance();
        var b=new ByteArrayOutputStream();
        try(var stream=new DataOutputStream(b)){
            stream.writeUTF("affine-06/1");stream.write(build());stream.write(digest(RunV.encode(m.c)));
            for(double x:new double[]{m.J,m.spring,m.applied,m.creepLoss,m.maxForceError,m.minGap})stream.writeDouble(x);
            stream.writeInt(m.intervention);stream.writeInt(m.percent);stream.write(digest(b.toByteArray()));
        }
        return b.toByteArray();
    }
    static AffineBed load(Path dir)throws Exception{
        Path header=dir.resolve("affine.vi");
        if(Files.isSymbolicLink(dir)||Files.isSymbolicLink(header)||Files.size(header)>512)throw new IOException("path");
        byte[] data=Files.readAllBytes(header);
        if(data.length<=32||!Arrays.equals(digest(Arrays.copyOf(data,data.length-32)),Arrays.copyOfRange(data,data.length-32,data.length)))
            throw new IOException("affine integrity");
        Coupled c=RunV.read(dir.resolve("carrier.bin"));
        if(!c.id.equals("fast")||c.r!=1||c.dt!=4||c.time()%300!=0)throw new IOException("carrier");
        AffineBed m=new AffineBed("moving",c);
        try(var d=new DataInputStream(new ByteArrayInputStream(data))){
            if(!d.readUTF().equals("affine-06/1")||!Arrays.equals(d.readNBytes(32),build())
                ||!Arrays.equals(d.readNBytes(32),digest(RunV.encode(c))))throw new IOException("foreign generation");
            m.J=d.readDouble();m.spring=d.readDouble();m.applied=d.readDouble();m.creepLoss=d.readDouble();
            m.maxForceError=d.readDouble();m.minGap=d.readDouble();m.intervention=d.readInt();m.percent=d.readInt();
        }
        if(!(m.J>0&&m.J<=1&&m.maxForceError>=0&&m.maxForceError<=1e-8&&m.minGap>=0&&m.minGap<=1
            &&Double.isFinite(m.creepLoss)&&m.intervention<=m.c.time()&&(m.intervention==-1?m.percent==100:
            m.intervention>=0&&m.intervention<9000&&m.intervention%300==0&&List.of(0,10,50,100).contains(m.percent))))
            throw new IOException("mechanical state");
        for(int i=0;i<c.n;i++)if(c.neutral[i]!=c.v0[i]*(1-c.drive*c.alpha[i])+(m.J-1)*c.vol)
            throw new IOException("neutral volume");
        if(!Arrays.equals(data,state(m)))throw new IOException("noncanonical");
        return m;
    }
    static void save(AffineBed m,Path dest)throws Exception{
        if(Files.exists(dest,LinkOption.NOFOLLOW_LINKS))throw new FileAlreadyExistsException(dest.toString());
        Path stage=Files.createDirectory(dest.resolveSibling(dest.getFileName()+".pending"));
        RunV.save(m.c,stage.resolve("carrier.bin"));
        byte[] header=state(m);
        Files.write(stage.resolve("affine.vi"),header,StandardOpenOption.CREATE_NEW,StandardOpenOption.SYNC);
        if(!Arrays.equals(header,state(load(stage))))throw new IOException("roundtrip");
        Files.move(stage,dest,StandardCopyOption.ATOMIC_MOVE);
    }
    public static void main(String[] args)throws Exception{
        Path path=Path.of(args[1]);
        if(args[0].equals("prepare")){
            AffineBed m=new AffineBed("moving",1,4);
            Files.createDirectory(path);
            for(int i=0;i<=10800;i+=300){
                SeriesVI.run(m,i,null,null);
                save(m,path.resolve(""+i));
            }
        }else{
            if(path.getFileName().toString().endsWith(".pending"))throw new IOException("incomplete");
            AffineBed m=load(path);
            if(args[0].equals("fork"))m.branch(Integer.parseInt(args[2]),Integer.parseInt(args[3]));
            else if(!args[0].equals("resume"))throw new IllegalArgumentException("mode");
            try(var w=new BufferedWriter(new OutputStreamWriter(System.out,java.nio.charset.StandardCharsets.UTF_8))){
                w.write("[");SeriesVI.run(m,Integer.parseInt(args[4]),null,w);w.write("]\n");
            }
            if(args.length>5)save(m,Path.of(args[5]));
        }
    }
}
