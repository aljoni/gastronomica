import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;

public class Icon {
    public static void main(String[] args)throws Exception{
        var out=Files.createDirectory(Path.of(args[0]));
        for(int s:new int[]{16,32,128,256,512})for(int density:new int[]{1,2}){
            int w=s*density;
            var im=new BufferedImage(w,w,BufferedImage.TYPE_INT_ARGB);var g=im.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.scale(w/1024.,w/1024.);
            g.setPaint(new GradientPaint(160,80,new Color(0x26373d),815,875,new Color(0x101619)));
            g.fillRoundRect(78,78,868,868,202,202);
            g.setStroke(new BasicStroke(63,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.setColor(new Color(0xffb167));g.draw(new Arc2D.Double(221,225,581,581,44,313,Arc2D.OPEN));
            g.drawLine(803,548,569,548);
            g.setColor(new Color(0x94dac4));g.setStroke(new BasicStroke(47,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.drawLine(372,574,372,497);g.drawLine(477,574,477,385);g.drawLine(582,449,582,405);g.dispose();
            ImageIO.write(im,"png",out.resolve("icon_"+s+"x"+s+(density==1?"":"@2x")+".png").toFile());
        }
    }
}
