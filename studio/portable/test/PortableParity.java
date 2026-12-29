package org.gastronomica.research;
import org.gastronomica.studio.HobMetal;
import java.nio.file.Path;
import java.awt.image.BufferedImage;
import static org.gastronomica.research.HobView.*;

public class PortableParity {
    public static void main(String[] args) throws Exception {
       factory=HobMetal::new;
       var exp=Hob.Record.open(Path.of(args[0]));
       HobView det=new HobView(960,540),kit=new HobView(960,540);
       det.environment(Environment.Detail);kit.environment(Environment.Kitchen);
       System.out.println("backend,obs_s,yaw_deg,field,body_pixels,different_body,film_pixels,different_film");
       for(int t:new int[]{0,329})for(double yaw:new double[]{-32,32,148,-148})for(Field f:new Field[]{Field.Temperature,Field.Stress}){
          var s=exp.frame(t);
          var c=new Camera(yaw,40,114,0,0,7,false);
          var look=new Look(true,false,false,10);det.look(look);kit.look(look);
          BufferedImage ref=det.render(s,c,f),actual=kit.render(s,c,f);
          int body=0,mismatch=0,film=0,other=0;
          for(int y=0;y<540;y++)for(int x=0;x<960;x++){
             int id=det.pick(x,y);
             boolean diff=ref.getRGB(x,y)!=actual.getRGB(x,y);
             if(id>=SPEC){body++;if(diff)mismatch++;}
             else if(id>=FILM){film++;if(diff)other++;}
          }
          System.out.println(kit.device()+","+t+","+yaw+","+f+","+body+","+mismatch+","+film+","+other);
       }
    }
}
