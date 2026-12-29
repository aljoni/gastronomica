package org.gastronomica.research;
import java.awt.*;
import java.io.UncheckedIOException;
import java.awt.event.*;
import java.awt.image.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.util.concurrent.*;

public final class MaterialDeskCheck {
    static MaterialLab d;
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void ui(Runnable task)throws Exception{SwingUtilities.invokeAndWait(task);}
    static void ready()throws Exception{
        for(int i=0;i<900;i++){
            var idle=new FutureTask<Boolean>(()->d.job==null);
            ui(idle);if(idle.get())return;
            Thread.sleep(100);
        }
        throw new AssertionError("Timeout");
    }
    static void photo(Path file){
        var c=d.frame.getContentPane();var im=new BufferedImage(c.getWidth(),c.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=im.createGraphics();c.paint(g);g.dispose();
        try{ImageIO.write(im,"png",file.toFile());}catch(java.io.IOException ex){throw new UncheckedIOException(ex);}
    }
    public static void main(String[] args)throws Exception{
        var out=Files.createDirectory(Path.of(args[0]));
        try{
            ui(()->{MaterialLab.open();d=MaterialLab.live;});ready();
            var initial=d.data;
            ui(()->{
                check(initial!=null&&d.frame.isShowing());photo(out.resolve("Pair.png"));
                d.seek.setValue(70);
                d.field.setSelectedIndex(1);d.cut.setValue(50);
                var c=d.views[1].canvas;
                int x=c.getWidth()/2,y=c.getHeight()/2;
                c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_CLICKED,0,0,x,y,1,false));
                check(d.selected>=0);
                c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_PRESSED,0,0,x,y,1,false));
                c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_DRAGGED,0,0,x+35,y+15,1,false));
                check(d.yaw!=32);
                d.play.doClick(0);
            });
            Thread.sleep(500);
            ui(()->{
                d.pause();check(d.record()>70);
                d.seek.setValue(120);photo(out.resolve("Inspect.png"));
                d.b.setText("45");d.split.doClick(0);
            });ready();
            ui(()->{
                check(d.data!=initial&&d.parent==initial&&d.data.p.fork()==120);
                check(java.util.Arrays.equals(d.data.at(120,1),initial.at(120,0)));
                d.restore.doClick(0);check(initial==d.data);
                d.start.doClick(0);d.cancel.doClick(0);
            });ready();
            ui(()->{check(d.data==initial);d.handle("gtape",out.resolve("A.gtape"));});ready();
            ui(()->d.handle("Open",out.resolve("A.gtape")));ready();
            ui(()->{
                check(d.data!=initial&&java.util.Arrays.equals(d.data.proof(),initial.proof()));
                d.handle("Camera",Path.of(args[1]));check(d.shot!=null);d.seek.setValue(920);
                photo(out.resolve("Camera.png"));
                d.handle("Open",Path.of(args[2]));
            });ready();
            ui(()->{
                check(d.data!=null&&!d.data.p.body());d.field.setSelectedIndex(2);
                d.frame.setSize(1130,670);
            });
            Thread.sleep(250);
            ui(()->{photo(out.resolve("Liquid.png"));d.b.setText("65");d.start.doClick(0);check(d.job==null&&d.status.getText().contains("Stopped"));});
            System.out.println("PASS probe, camera drag, play, seek, fork, parent, cancel, full save, reopen, camera, liquid and invalid draft");
        }finally{ui(MaterialLab::close);}
    }
}
