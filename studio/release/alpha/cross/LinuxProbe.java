package org.gastronomica.research;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;
import javax.swing.*;
import org.gastronomica.studio.Studio;

/** CI only. Run in a new JVM with its own X display. Inspect live Swing
 * documents opened by the actual application. No desktop-wide input. */
public final class LinuxProbe {
    private LinuxProbe(){}
    private static <T> T edt(Callable<T> action) throws Exception{
        var worker=new FutureTask<>(action);
        SwingUtilities.invokeAndWait(worker);
        return worker.get();
    }
    static <T> T waitFor(Callable<T> query) throws Exception{
        long start=System.nanoTime();
        while(System.nanoTime()-start<90_000_000_000L){
            T value=edt(query);
            if(value!=null)return value;
            Thread.sleep(75);
        }
        throw new AssertionError("Window, control or render timeout");
    }
    private static AbstractButton button(Container root,String text){
        for(Component c:root.getComponents())if(c.isShowing()){
            if(c instanceof AbstractButton b && text.equals(b.getText()) && b.isEnabled())return b;
            if(c instanceof Container inner){
                var match=button(inner,text);
                if(match!=null)return match;
            }
        }
        return null;
    }
    private static void capture(Component c,Path out) throws Exception{
        var image=new BufferedImage(c.getWidth(),c.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();
        try{c.printAll(g);}finally{g.dispose();}
        if(!ImageIO.write(image,"png",out.toFile()))throw new AssertionError("Missing writer");
    }
    public static void main(String[] args) throws Exception{
        if(GraphicsEnvironment.isHeadless() || !System.getProperty("os.name").equals("Linux"))
            throw new AssertionError("Linux X session required");
        Path out=Path.of(args[0]);
        try{
            Studio.main(new String[0]);
            waitFor(()->{
                for(Frame frame:Frame.getFrames())if(frame.isShowing()){
                    var pan=button(frame,"Frying pan");
                    if(pan!=null){capture(frame,out.resolve("Studio.png"));pan.doClick(0);return true;}
                }
                return null;
            });
            HobLab lab=waitFor(()->{
                for(Frame frame:Frame.getFrames())
                    if(frame instanceof JFrame f && f.isShowing() && f.getContentPane() instanceof HobLab pan
                      &&pan.current!=null&&pan.task==null&&pan.view.left!=null)return pan;
                return null;
            });
            var digest=edt(()->{
                lab.room.setSelectedItem("Detail");
                lab.shape.setSelectedItem("Reconstructed");
                lab.mesh.doClick(0);
                button(lab,"Close").doClick(0);
                lab.time.setValue(360);
                return lab.current.digest();
            });
            waitFor(()->{
                if(lab.view.painter!=null||lab.view.dirty||lab.view.left.s().tick!=360)return null;
                if(lab.view.unavailable||lab.view.left.model().inRoom())throw new AssertionError("Detail lock");
                capture(lab,out.resolve("Detail.png"));
                button(lab,"Section").doClick(0);button(lab,"Liquid").doClick(0);
                return true;
            });
            waitFor(()->{
                if(lab.view.painter!=null||lab.view.dirty)return null;
                if(lab.view.unavailable||lab.view.left.field()!=HobView.Field.Liquid||
                        !lab.view.left.pose().section()||!java.util.Arrays.equals(digest,lab.current.digest()))
                    throw new AssertionError("Section, field or record mismatch");
                capture(lab,out.resolve("Section.png"));
                return true;
            });
            System.out.println("PASS Linux Studio window → frying pan → Detail, reconstructed mesh, seek, section, Liquid, journal unchanged.");
        }finally{
            edt(()->{for(Window w:Window.getWindows())w.dispose();return true;});
        }
        System.exit(0);
    }
}
