package org.gastronomica.research;

import java.nio.file.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import javax.swing.*;
import javax.imageio.ImageIO;
import static org.gastronomica.research.LiftRun.*;
import static org.gastronomica.research.LiftView.*;

/** Replay on the Swing event thread using the actual experimental panel. */
public final class LiftDeskTest {
    static LiftLab lab;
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
    // A uniform initial temperature gives a parabolic profile, 6z(1−z) in mean units.
    static double integral(double z){return z*z*(3-2*z);}
    static void checkRate(){
        var j=run(parse(PULSE.replace("THERMAL","OPEN")),null,0,0,k->{});
        var r=j.plan().rig();
        var f=j.field(0);
        Map m=Map.RATE;
        check(m.low==0&&m.high==1.6);
        for(int i=0;i<r.n();i++){
            double expected=r.n()*(integral((i+1.)/r.n())-integral((double)i/r.n()));
            check(Math.abs(value(j.s(0),r,f,i,m)-expected)<1e-12);
        }
        check(ramp(.8,m).getRGB()==new java.awt.Color(RAMP[2]).getRGB());
        check(ramp(1.6,m).equals(ramp(2,m))&&!ramp(1.5,m).equals(ramp(1.6,m)));

        // Check the text actually painted, using the local font for both masks.
        BufferedImage panel=new BufferedImage(1920,1080,BufferedImage.TYPE_INT_RGB);
        var g=panel.createGraphics();
        paint(g,1920,1080,j,0,new Camera(Mode.PROFILE,m,0,24,1,0),"");
        g.dispose();
        BufferedImage key=new BufferedImage(1920,40,BufferedImage.TYPE_INT_RGB);
        g=key.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        fit(g,"Radial flow density   0–1.6 × mean",356,27,25,TEXT,500);
        fit(g,fmt("Layer 0    %.2f × mean",r.n()*integral(1./r.n())),877,27,25,GOLD,330);
        g.dispose();
        int ink=0;
        for(int y=0;y<40;y++)for(int x=350;x<1210;x++){
            int pixel=key.getRGB(x,y);
            int actual=panel.getRGB(x,885+y);
            if(pixel==TEXT.getRGB()||pixel==GOLD.getRGB())ink++;
            if((pixel==TEXT.getRGB())!=(actual==TEXT.getRGB())||(pixel==GOLD.getRGB())!=(actual==GOLD.getRGB()))
                throw new AssertionError("RATE legend or probe mismatch");
        }
        check(ink>100);
        check(panel.getRGB(77,903)==ramp(0,m).getRGB());
        check(panel.getRGB(336,903)==ramp(1.6,m).getRGB());
        check(endpoint(-.125).equals("-0.125")&&endpoint(3).equals("3"));
        for(Map field:Map.values()){
            check(Double.parseDouble(endpoint(field.low))==field.low);
            check(Double.parseDouble(endpoint(field.high))==field.high);
        }
        System.out.println("PASS scale endpoints, RATE colours, rendered key and parabolic layer means");
    }
    public static void main(String[] args)throws Exception{
        checkRate();
        Path out=Files.createDirectory(Path.of(args[0]));
        ui(()->lab=new LiftLab(null));ready();
        Journal first=lab.current;
        check(first!=null);
        byte[] a=encode(first);
        ui(()->{
            lab.time.setValue(240);lab.speed.setSelectedIndex(3);lab.toggle();lab.next();lab.toggle();
            check(lab.time.getValue()==252);lab.time.setValue(60);
            lab.mode.setSelectedItem(Mode.BELOW);lab.cell.setValue(13);
            lab.calculate(PULSE.replace("480 0.1 0.095 60","480 0.1 0.095 36"),true);
        });
        ready();
        check(lab.parent==first&&lab.compare.isSelected()&&lab.current.s(480).stopAt()>6);
        save(out.resolve("child.lift"),lab.current);
        ui(()->lab.dispatch("Open",out.resolve("child.lift")));ready();
        check(lab.parent!=lab.current&&Arrays.equals(encode(lab.parent),encode(lab.current)));
        Journal child=open(out.resolve("child.lift"));
        check(Arrays.equals(encode(child),encode(lab.current)));
        byte[] corrupt=Files.readAllBytes(out.resolve("child.lift"));corrupt[400]^=1;
        Path damaged=Files.write(out.resolve("broken.lift"),corrupt);
        try{open(damaged);throw new AssertionError();}catch(java.io.IOException good){/* SHA rejection */}
        ui(()->lab.dispatch("Open",damaged));ready();
        check(lab.status.getText().contains("Damaged")&&Arrays.equals(encode(child),encode(lab.current)));
        ui(()->{lab.calculate(PULSE.replace("7 20\n","7 5000\n"),false);lab.cancel();});
        ready();
        check(Arrays.equals(encode(child),encode(lab.current)));
        ui(()->{
            lab.showJournal(child,300);
            check(lab.time.getValue()==300);
            try{lab.calculate(PULSE.replace("60 0.1 0.095 60","60 0.1 0.095 81"),false);throw new AssertionError();}
            catch(IllegalArgumentException good){lab.error(good);}
            check(lab.status.getText().contains("Stopped")&&lab.current==child);
            lab.calculate(PULSE.replace("60 0.1 0.095 60","60 0.1 0.095 58"),true);
        });
        ready();
        ui(()->{
            check(lab.status.getText().contains("before fork")&&lab.current==child);
            lab.showJournal(first,60);lab.showJournal(child,60);
            lab.setSize(1180,690);lab.doLayout();
            lab.calculate(PULSE.replace("7 20\n","7 320\n"),false);
        });
        ready();
        check(lab.current!=child&&lab.current.end()==480&&lab.current.plan().sub()==320);
        save(out.resolve("long.lift"),lab.current);
        check(Arrays.equals(encode(lab.current),encode(open(out.resolve("long.lift")))));
        ui(()->{lab.showJournal(first,60);lab.showJournal(child,60);lab.cell.setValue(13);});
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
            check(lab.cell.getValue()==13);
        });
        System.out.println("60 paired 1440×810 repaints s "+(System.nanoTime()-start)*1e-9);
        check(Arrays.equals(a,encode(first))&&Arrays.equals(encode(child),encode(lab.current)));
        ImageIO.write(im,"png",out.resolve("paired.png").toFile());
        System.out.println("PASS seek, 12x, section, fork, save, reopen, integrity, cancellation, previous history");
    }
}
