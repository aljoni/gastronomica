package org.gastronomica.research;

import java.nio.file.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import javax.swing.*;
import javax.imageio.ImageIO;
import static org.gastronomica.research.GapRun.*;
import static org.gastronomica.research.GapView.*;

/** Replay on the Swing event thread using the actual experimental panel. */
public final class GapDeskTest {
    static GapLab lab;
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void ui(Runnable r)throws Exception{SwingUtilities.invokeAndWait(r);}
    static void ready()throws Exception{
        for(int k=0;k<3000;k++){
            ui(()->{});
            if(lab.task==null){ui(()->{});return;}
            Thread.sleep(20);
        }
        throw new AssertionError("Timed out");
    }
    public static void main(String[] args)throws Exception{
        Path out=Files.createDirectory(Path.of(args[0]));
        ui(()->lab=new GapLab(null));ready();
        Journal first=lab.current;
        check(first!=null);
        byte[] a=encode(first);
        ui(()->{
            lab.time.setValue(240);lab.speed.setSelectedIndex(3);lab.toggle();lab.next();lab.toggle();
            check(lab.time.getValue()==252);lab.time.setValue(240);
            lab.mode.setSelectedItem(Mode.BELOW);lab.cell.setValue(31);
            lab.calculate(PULSE.replace("480 0 0","480 600 0"),true);
        });
        ready();
        check(lab.parent==first&&lab.compare.isSelected()&&lab.current.s(480).lift()>0);
        save(out.resolve("child.gap"),lab.current);
        Journal child=open(out.resolve("child.gap"));
        check(Arrays.equals(encode(child),encode(lab.current)));
        byte[] corrupt=Files.readAllBytes(out.resolve("child.gap"));corrupt[400]^=1;
        Path damaged=Files.write(out.resolve("broken.gap"),corrupt);
        try{open(damaged);throw new AssertionError();}catch(java.io.IOException good){/* SHA rejection */}
        ui(()->{lab.calculate(PULSE.replace("0 10\n","0 5000\n"),false);lab.cancel();});
        ready();
        check(Arrays.equals(encode(child),encode(lab.current)));
        long start=System.nanoTime();
        BufferedImage im=new BufferedImage(1440,810,BufferedImage.TYPE_INT_RGB);
        ui(()->{
            lab.screen.setSize(1440,810);
            for(int i=0;i<60;i++){
                lab.field.setSelectedIndex(i%6);
                lab.time.setValue(240+i*3);
                var g=im.createGraphics();lab.screen.paint(g);g.dispose();
            }
            check(lab.cell.getValue()==31);
        });
        System.out.println("60 paired 1440×810 repaints s "+(System.nanoTime()-start)*1e-9);
        check(Arrays.equals(a,encode(first))&&Arrays.equals(encode(child),encode(lab.current)));
        ImageIO.write(im,"png",out.resolve("paired.png").toFile());
        System.out.println("PASS seek, 12x, section, fork, save, reopen, integrity, cancellation, previous history");
    }
}
