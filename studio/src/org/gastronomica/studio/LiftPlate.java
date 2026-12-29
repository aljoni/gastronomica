package org.gastronomica.research;

import static org.gastronomica.research.LiftRun.*;
import static org.gastronomica.research.LiftView.*;
import java.util.List;
import java.io.*;
import java.nio.file.*;
import java.awt.image.*;
import javax.imageio.ImageIO;

/** Integer frame edit points at 60 fps, integer observation ticks at 20 Hz. */
public final class LiftPlate {
    public record Key(int frame,int tick,Camera camera,String caption){}
    static List<Key> keys(String text,Journal j) {
        List<Key> a=text.lines().map(String::strip).filter(k->!k.isBlank()&&!k.startsWith("#")).map(k->{
            String[] t=k.split("\\s+",9);
            if(t.length!=9)throw new IllegalArgumentException("Expected 8 shot columns then caption");
            Camera c=new Camera(Mode.valueOf(t[2]),Map.valueOf(t[3]),num(t[4]),num(t[5]),num(t[6]),Integer.parseInt(t[7]));
            return new Key(Integer.parseInt(t[0]),Integer.parseInt(t[1]),c,t[8]);
        }).toList();
        int prev=-1;
        if(a.size()<2||a.getFirst().frame!=0)throw new IllegalArgumentException("Need at least two keys from zero");
        for(Key key:a){
            if(key.frame<=prev||key.tick<0||key.tick>j.end()||key.camera.cell()<0||key.camera.cell()>=(key.camera.field()==Map.PRESSURE?j.plan().rig().rings():j.plan().rig().n()))
                throw new IllegalArgumentException("Check frame order, probe and observation limits");
            prev=key.frame;
        }
        return a;
    }
    static Key at(List<Key> keys,int f){
        int k=0;
        while(k<keys.size()-2&&f>=keys.get(k+1).frame)k++;
        Key a=keys.get(k),b=keys.get(k+1);
        long len=b.frame-a.frame, rem=f-a.frame;
        if(rem<0||rem>=len)throw new IllegalArgumentException("Frame outside project");
        int tick=(int)((a.tick*(len-rem)+b.tick*rem)/len);
        Camera l=a.camera,r=b.camera;
        double x=l.mode()==r.mode()?rem/(double)len:0;
        return new Key(f,tick,new Camera(l.mode(),l.field(),l.yaw()+x*(r.yaw()-l.yaw()),l.pitch()+x*(r.pitch()-l.pitch()),l.zoom()+x*(r.zoom()-l.zoom()),l.cell()),a.caption);
    }
    static void draw(BufferedImage im,Journal j,Key k){
        var g=im.createGraphics();
        paint(g,im.getWidth(),im.getHeight(),j,k.tick,k.camera,k.caption);
        g.dispose();
    }
    public static void main(String[] args)throws Exception{
        Journal j=open(Path.of(args[0]));List<Key> a=keys(Files.readString(Path.of(args[1])),j);
        int w=Integer.parseInt(args[2]);
        BufferedImage im=new BufferedImage(w,w*9/16,BufferedImage.TYPE_3BYTE_BGR);
        if(args[4].equals("-")){
            if(!args[3].equals("60"))throw new IllegalArgumentException("60 fps");
            BufferedOutputStream out=new BufferedOutputStream(new FileOutputStream(FileDescriptor.out));
            for(int i=0;i<a.getLast().frame;i++){
                Key key=at(a,i);draw(im,j,key);
                out.write(((DataBufferByte)im.getRaster().getDataBuffer()).getData());
            }
            out.flush();
        }else{
            draw(im,j,at(a,Integer.parseInt(args[3])));
            try(var out=Files.newOutputStream(Path.of(args[4]),StandardOpenOption.CREATE_NEW)){ImageIO.write(im,"png",out);}
        }
    }
}
