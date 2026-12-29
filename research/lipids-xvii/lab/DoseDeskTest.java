package org.gastronomica.research;

import java.nio.file.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import javax.swing.*;
import javax.imageio.ImageIO;
import static org.gastronomica.research.DoseRun.*;
import static org.gastronomica.research.DoseView.*;

/** Replay on the Swing event thread using the actual experimental panel. */
public final class DoseDeskTest {
    static DoseLab lab;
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
        ui(()->lab=new DoseLab(null));ready();
        Journal first=lab.current;
        check(first!=null);
        byte[] a=encode(first);
        ui(()->{
            lab.time.setValue(240);lab.speed.setSelectedIndex(3);lab.toggle();lab.next();lab.toggle();
            check(lab.time.getValue()==252);lab.time.setValue(60);
            lab.mode.setSelectedItem(Mode.BELOW);lab.cell.setValue(31);
            lab.calculate(PULSE.replace("480 0.005 60","480 0.005 36"),true);
        });
        ready();
        check(lab.parent==first&&lab.compare.isSelected()&&lab.current.s(480).stopAt()>20);
        save(out.resolve("child.bridge"),lab.current);
        Journal child=open(out.resolve("child.bridge"));
        check(Arrays.equals(encode(child),encode(lab.current)));
        byte[] corrupt=Files.readAllBytes(out.resolve("child.bridge"));corrupt[400]^=1;
        Path damaged=Files.write(out.resolve("broken.bridge"),corrupt);
        try{open(damaged);throw new AssertionError();}catch(java.io.IOException good){/* SHA rejection */}
        ui(()->{lab.calculate(PULSE.replace("7 40\n","7 5000\n"),false);lab.cancel();});
        ready();
        check(Arrays.equals(encode(child),encode(lab.current)));
        ui(()->{
            lab.showJournal(child,300);
            check(lab.time.getValue()==300);
            try{lab.calculate(PULSE.replace("60 0.005 60","60 0.005 81"),false);throw new AssertionError();}
            catch(IllegalArgumentException good){lab.error(good);}
            check(lab.status.getText().contains("Stopped")&&lab.current==child);
            lab.calculate(PULSE.replace("60 0.005 60","60 0.005 58"),true);
        });
        ready();
        ui(()->{
            check(lab.status.getText().contains("before fork")&&lab.current==child);
            lab.showJournal(first,60);lab.showJournal(child,60);
            lab.setSize(1180,690);lab.doLayout();
            lab.calculate(PULSE.replace("7 40\n","7 320\n"),false);
        });
        ready();
        check(lab.current!=child&&lab.current.end()==480&&lab.current.plan().sub()==320);
        save(out.resolve("long.bridge"),lab.current);
        check(Arrays.equals(encode(lab.current),encode(open(out.resolve("long.bridge")))));
        ui(()->{lab.showJournal(first,60);lab.showJournal(child,60);lab.cell.setValue(31);});
        System.out.println("PASS invalid input, historical edit refusal, restored timeline and 153600-step solve");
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
