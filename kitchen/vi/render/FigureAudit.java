import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import javax.imageio.ImageIO;

import static java.lang.Math.*;

/** Probe decoded native sections by forward projection independent of the span rasteriser. */
final class FigureAudit {
    private final double scale;
    private int decoded,matrix,slits,walls;
    private static final double ELEV=toRadians(21),CUT=.22;
    FigureAudit(double scale) { this.scale=scale; }

    private BufferedImage read(Path file,int w) throws IOException {
        BufferedImage image=ImageIO.read(file.toFile());
        if(image==null||image.getWidth()!=w||image.getHeight()!=w*9/16)
            throw new IOException("Invalid figure or dimensions "+file);
        decoded++;
        return image;
    }
    private void check(Path plate,BufferedImage pixels,int arm,double r,double h,int color) throws IOException {
        double x=r/hypot(1,CUT),y=CUT*x;
        int u=(int)floor(2*(arm==0?522:1452)+scale*x);
        int v=(int)floor(1400-scale*(h*cos(ELEV)+y*sin(ELEV)));
        int actual=pixels.getRGB(u,v)&0xffffff;
        if(actual!=color)throw new IOException("Pixel mismatch in "+plate.getFileName()+" at "+u+","+v+
            " for r="+r+" mm z="+h+" mm. Expected RGB "+Integer.toHexString(color)+
            ", saw "+Integer.toHexString(actual));
    }
    private boolean resolved(double lo,double hi){return (hi-lo)*scale*cos(ELEV)>=3;}
    private void verify(Path nativePng,Path reduced,Cup.Body[] pair,Cup.View view) throws IOException {
        var image=read(nativePng,3840);
        read(reduced,1920);
        boolean links=view.id().equals("links"),contact=view.id().equals("contact");
        boolean showGas=links||view.id().equals("gas")||view.id().equals("pressure");
        if(view.id().equals("geometry"))return; // illustrative shading
        for(int k=0;k<2;k++){
            var body=pair[k];
            for(var ring:body.rings)for(var c:ring)for(int side=-1;side<=1;side+=2){
                double r=side*(c.ri()+c.ro())/2;
                for(int j=0;j<2;j++){
                    double lo=j==0?c.low():c.b(),hi=j==0?c.a():c.high();
                    if(resolved(lo,hi)){
                        check(nativePng,image,k,r,(lo+hi)/2,view.tone(c));matrix++;
                    }
                    if(contact&&c.ro()==32&&resolved(lo,min(hi,30))&&(c.off()||c.wet()>0)){
                        check(nativePng,image,k,side*31.63,(lo+min(hi,30))/2,
                              c.off()?Cup.RELEASED:Cup.WET);walls++;
                    }
                }
                if(showGas&&resolved(c.a(),c.b())){
                    int code=links?(body.count.get(c.group())==1?Cup.ISOLATED:Cup.LINKED):view.tone(c);
                    check(nativePng,image,k,r,(c.a()+c.b())/2,code);slits++;
                }
            }
        }
    }
    static void run(Path folder,double nativeScale,java.util.List<Double> times,
                    java.util.List<Cup.View> views,java.util.Map<Double,Cup.Body[]> bodies) throws IOException {
        var proof=new FigureAudit(nativeScale);
        proof.read(folder.resolve("Timeline.png"),3840);
        proof.read(folder.resolve("Atlas.png"),3840);
        for(int i=0;i<times.size();i++)for(var view:views){
            String basename=String.format(java.util.Locale.ROOT,"%02d-%s.png",i+1,view.id());
            proof.verify(folder.resolve("UHD").resolve(basename),folder.resolve("HD").resolve(basename),
                         bodies.get(times.get(i)),view);
        }
        if(proof.matrix==0||proof.walls==0)throw new IOException("Empty projection test");
        String report="PNG files decoded with expected dimensions "+proof.decoded+"\n"+
                      "Exact native RGB probes of unshaded material "+proof.matrix+"\n"+
                      "Exact native RGB probes of colour-coded slits "+proof.slits+"\n"+
                      "Exact native RGB probes of wall status "+proof.walls+"\n"+
                      "Midpoints of cut intervals projecting to at least 3 pixels in height.\n";
        Files.writeString(folder.resolve("pixels.txt"),report);
        System.out.print(report);
    }
}
