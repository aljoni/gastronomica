package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Offscreen interaction, cancellation and branch tests. No desktop, user files or system dialogs. */
public final class LipidPanelCheck {
    static void check(boolean yes){if(!yes)throw new AssertionError();}
    static LipidDesk d;
    static void layout(Container parent){
        parent.doLayout();for(Component c:parent.getComponents())if(c instanceof Container child)layout(child);
    }
    static void snapshot(Path dst,String name,int w,int h) {
        var root=d.root;
        root.setSize(w,h);
        layout(root);layout(root);
        var im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        var g=im.createGraphics();root.printAll(g);g.dispose();
        try{check(ImageIO.write(im,"PNG",dst.resolve(name+".png").toFile()));}
        catch(Exception ex){throw new IllegalStateException(ex);}
    }
    static void waitIdle()throws Exception{
        long start=System.nanoTime();
        var busy=new AtomicReference<Boolean>();
        do{
            Thread.sleep(15);
            SwingUtilities.invokeAndWait(()->busy.set(d.busy()));
            if(System.nanoTime()-start>90_000_000_000L)throw new AssertionError("No completion");
        }while(busy.get());
        SwingUtilities.invokeAndWait(()->System.out.println(d.notice()));
    }
    static void mouse(JComponent c,int kind,int x,int y){
        c.dispatchEvent(new MouseEvent(c,kind,0,0,x,y,1,false,MouseEvent.BUTTON1));
    }
    public static void main(String[] args)throws Exception{
        Path dst=Files.createDirectory(Path.of(args[0]));
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        try {
            SwingUtilities.invokeAndWait(()->{
                d=new LipidDesk(null);
                check(!d.load.isEnabled()&&d.data()==null);
                snapshot(dst,"Welcome",1130,750);
                d.agree.doClick(0);
                check(d.busy()&&d.cancel.isVisible());
                d.cancel.doClick(0);
                check(!d.busy()&&d.data()==null&&d.example.isEnabled());
                d.example.doClick(0);
            });
            waitIdle();
            SwingUtilities.invokeAndWait(()->{
                check(d.data()!=null&&d.record()==36);
                snapshot(dst,"LipidDesk",1360,860);
                d.seek(60);
                d.play.doClick(0);check(d.playing()&&d.record()==0);
                d.advance(9.99);check(d.record()==0);d.advance(.02);check(d.record()==1);
                d.speed.setSelectedIndex(3);
                d.play.doClick(0);check(!d.playing());
                mouse(d.timeline,MouseEvent.MOUSE_PRESSED,d.timeline.x(300),50);
                check(d.record()==30);
                int before=d.cell();
                mouse(d.left,MouseEvent.MOUSE_PRESSED,d.left.getWidth()/2,d.left.getHeight()/2);
                check(before!=d.cell());
                d.slice.setSelectedIndex(1);d.depth.setValue(2);
                d.field.setSelectedIndex(2);check(d.report().contains("Z 02"));
                snapshot(dst,"Layer",1130,750);
                d.slice.setSelectedIndex(2);
                d.field.setSelectedIndex(1);
                snapshot(dst,"History",1270,810);
                d.slice.setSelectedIndex(3);d.depth.setValue(4);check(d.report().contains("X 04"));
                mouse(d.timeline,MouseEvent.MOUSE_PRESSED,d.timeline.x(180),62);
                mouse(d.timeline,MouseEvent.MOUSE_DRAGGED,d.timeline.x(210),62);
                mouse(d.timeline,MouseEvent.MOUSE_RELEASED,d.timeline.x(210),62);
                check(d.at.getSelectedItem().equals("210")&&d.calculate.isEnabled()&&!d.save.isEnabled());
                var prior=d.data();
                d.calculate.doClick(0);d.cancel.doClick(0);
                check(d.data()==prior);
                d.discard.doClick(0);check(d.save.isEnabled());
                d.match.doClick(0);check(d.percent.getSelectedItem().equals("0"));
                d.discard.doClick(0);
                d.last.setSelectedItem("22");
                d.calculate.doClick(0);
            });
            waitIdle();
            SwingUtilities.invokeAndWait(()->{
                check(d.data().b().resumedAt()==360&&d.data().a().programme().last()==34);
                d.seek(58);d.slice.setSelectedIndex(0);d.field.setSelectedIndex(0);d.depth.setValue(3);
                snapshot(dst,"Gentle",1360,860);
                d.saveTo(dst.resolve("Gentle.lipid"));
            });
            waitIdle();
            SwingUtilities.invokeAndWait(()->{
                check(Files.isRegularFile(dst.resolve("Gentle.lipid")));
                d.seek(0);d.restore(dst.resolve("Gentle.lipid"));
            });
            waitIdle();
            SwingUtilities.invokeAndWait(()->{
                check(d.record()==58&&d.report().contains("Z 03"));
                d.seek(-100);check(d.record()==0);d.seek(120);check(d.record()==60);
                check(d.save.isEnabled()&&d.csv.isEnabled()&&d.balance.isEnabled());
                System.out.println("PASS consent, async cancel/retry, transport, cell pick, four planes, drag, reset, draw, branch, save, reopen.");
            });
        }finally{
            SwingUtilities.invokeAndWait(()->{if(d!=null)d.dispose();});
        }
    }
}
