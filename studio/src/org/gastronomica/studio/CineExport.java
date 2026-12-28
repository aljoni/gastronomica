package org.gastronomica.studio;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import javax.imageio.ImageIO;

/**
 * Pull, never capture. The callback receives presentation seconds on the
 * selected half-open interval. Endpoints come from frame number, never a
 * wall timer. The output location is published only after successful close.
 */
final class CineExport {
    private CineExport(){}
    private static Path executable(String name,String binary){
        if(name==null||name.isBlank())return null;
        try{
            Path p=Path.of(name);
            if(binary!=null)p=p.resolve(binary);
            return p.isAbsolute()&&Files.isRegularFile(p)&&Files.isExecutable(p)?p:null;
        }catch(java.nio.file.InvalidPathException|SecurityException bad){return null;}
    }
    private static Path encoder(){
        String override=System.getenv("GASTRONOMICA_FFMPEG");
        if(override!=null&&!override.isBlank()){
            Path p=executable(override,null);
            if(p!=null)return p;
            throw new IllegalStateException("Set GASTRONOMICA_FFMPEG to an absolute executable path or use PNG.");
        }
        // GUI launches may not inherit a login shell's PATH. Never search a
        // relative entry or take an encoder location from the open project.
        boolean win=java.io.File.separatorChar=='\\';
        if(!win)for(String dir:new String[]{"/opt/homebrew/bin","/usr/local/bin","/usr/bin"}){
            Path p=executable(dir,"ffmpeg");
            if(p!=null)return p;
        }
        String env=System.getenv("PATH");
        if(env!=null)for(String dir:env.split(java.io.File.pathSeparator)){
            Path p=executable(dir,win?"ffmpeg.exe":"ffmpeg");
            if(p!=null)return p;
        }
        throw new IllegalStateException("MP4 requires FFmpeg with libx264. Choose PNG frames instead.");
    }
    static boolean available(){
        try{encoder();return true;}catch(IllegalStateException missing){return false;}
    }
    static int frames(double start,double end,int fps){
        if(fps<1||fps>240||!(start>=0&&end>start&&Double.isFinite(end)))
            throw new IllegalArgumentException("Choose a positive presentation range and 1–240 fps.");
        double exact=(end-start)*fps;
        if(exact>Integer.MAX_VALUE)throw new IllegalArgumentException("Too many export frames");
        double nearest=Math.rint(exact);
        double eps=4*fps*(Math.ulp(end)+Math.ulp(start))+2*Math.ulp(exact);
        return Math.max(1,(int)(Math.abs(exact-nearest)<=eps?nearest:Math.ceil(exact)));
    }
    private static void check(BooleanSupplier cancelled){
        if(Thread.currentThread().isInterrupted()||cancelled.getAsBoolean())
            throw new CancellationException("Render cancelled");
    }
    private static void space(Path parent)throws IOException{
        long reserve=2L<<30;
        if(Files.getFileStore(parent).getUsableSpace()<reserve+(128L<<20))
            throw new IOException("Insufficient space for another frame and the 2 GiB export reserve");
    }
    private static Path picture(Path folder,int frame){
        return folder.resolve(String.format(Locale.ROOT,"frame-%08d.png",frame));
    }
    private static Process startMovie(Path output,int width,int height,int fps,Path log)throws IOException{
        return new ProcessBuilder(encoder().toString(),"-nostdin","-hide_banner","-loglevel","error","-n",
                "-f","rawvideo","-pixel_format","bgra","-video_size",width+"x"+height,
                "-framerate",Integer.toString(fps),"-i","pipe:0","-an",
                "-vf","scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv420p,"+
                        "setparams=range=tv:color_primaries=bt709:color_trc=iec61966-2-1:colorspace=bt709",
                "-c:v","libx264","-threads","4","-preset","medium","-crf","16","-color_range","tv",
                "-colorspace","bt709","-color_primaries","bt709","-color_trc","iec61966-2-1",
                "-movflags","+faststart","-f","mp4",output.toString())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(log.toFile()).start();
    }
    private static void send(BufferedImage image,OutputStream pipe,int[] rgb,ByteBuffer bytes,BooleanSupplier cancelled)throws IOException{
        int w=image.getWidth(),h=image.getHeight();
        for(int y=0;y<h;y+=32){
            check(cancelled);
            int n=Math.min(32,h-y);
            image.getRGB(0,y,w,n,rgb,0,w);
            bytes.asIntBuffer().put(rgb,0,n*w);
            pipe.write(bytes.array(),0,n*w*4);
        }
    }
    static void write(Path target,int width,int height,int fps,double start,double end,boolean movie,
                      DoubleFunction<BufferedImage> render,IntConsumer completed,BooleanSupplier cancelled)throws Exception{
        int count=frames(start,end,fps);
        if(width<1||height<1||width>8192||height>8192||(long)width*height>24_000_000||
           movie&&((width&1)!=0||(height&1)!=0))
            throw new IllegalArgumentException("Use valid frame dimensions and even sizes for MP4");
        check(cancelled);
        if(movie)encoder();
        target=target.toAbsolutePath().normalize();
        if(Files.exists(target,java.nio.file.LinkOption.NOFOLLOW_LINKS))
            throw new java.nio.file.FileAlreadyExistsException("Choose a new output path. "+target.getFileName()+" already exists.");
        Path parent=target.getParent();
        space(parent);
        Path stage=Files.createTempDirectory(parent,".gastronomica-render-");
        Path output=movie?stage.resolve("movie.mp4"):stage.resolve("frames");
        Path log=stage.resolve("encoder.log");
        Process process=null;
        int started=0;
        boolean moved=false;
        try{
            if(movie)process=startMovie(output,width,height,fps,log);
            else Files.createDirectory(output);
            int[] rgb=movie?new int[width*32]:null;
            ByteBuffer bytes=movie?ByteBuffer.allocate(width*32*4).order(ByteOrder.LITTLE_ENDIAN):null;
            try(OutputStream pipe=movie?process.getOutputStream():OutputStream.nullOutputStream()){
                for(int i=0;i<count;i++){
                    check(cancelled);space(parent);
                    var image=render.apply(start+i/(double)fps);
                    check(cancelled);
                    if(image==null||image.getWidth()!=width||image.getHeight()!=height)
                        throw new IOException("Unexpected size at frame "+i);
                    started=i+1;
                    if(movie)send(image,pipe,rgb,bytes,cancelled);
                    else try(var stream=Files.newOutputStream(picture(output,i),java.nio.file.StandardOpenOption.CREATE_NEW)){
                        if(!ImageIO.write(image,"png",stream))throw new IOException("No PNG writer available");
                    }
                    completed.accept(i+1);
                }
            }
            if(movie){
                while(!process.waitFor(150,java.util.concurrent.TimeUnit.MILLISECONDS))check(cancelled);
                if(process.exitValue()!=0||Files.size(output)==0)
                    throw new IOException("FFmpeg exited with status "+process.exitValue());
            }
            check(cancelled);
            Files.move(output,target);moved=true;
        }catch(IOException ex){
            if(Files.isRegularFile(log)&&Files.size(log)>0){
                try(var stream=Files.newInputStream(log)){
                    String why=new String(stream.readNBytes(2048),java.nio.charset.StandardCharsets.UTF_8).strip();
                    throw new IOException("Video encoder stopped. "+why,ex);
                }
            }
            throw ex;
        }finally{
            if(process!=null&&process.isAlive()){
                process.destroyForcibly();
                process.onExit().join();
            }
            if(!moved){
                if(!movie)for(int i=0;i<started;i++)Files.deleteIfExists(picture(output,i));
                Files.deleteIfExists(output);
            }
            Files.deleteIfExists(log);Files.deleteIfExists(stage);
        }
    }
}
