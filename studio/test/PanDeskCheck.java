package org.gastronomica.research;
import java.awt.*;
import java.io.UncheckedIOException;
import java.awt.event.*;
import java.awt.image.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.util.concurrent.*;

public final class PanDeskCheck {
    static PanLab d;
    static void check(boolean b){if(!b)throw new AssertionError(d==null?"No lab":d.status.getText());}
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
            ui(()->{PanLab.open();d=PanLab.live;});ready();
            var initial=d.data;
            ui(()->{
                check(initial!=null&&d.frame.isShowing());photo(out.resolve("Pair.png"));
                d.seek.setValue(70);
                d.field.setSelectedIndex(1);d.cut.setValue(50);
                var c=d.views[1].canvas;
                var m=d.views[1].m;
                int j=0;
                while(j<m.id.length&&(m.id[j]<0||m.id[j]>=m.count))j++;
                check(j<m.id.length);
                int x=j%m.w,y=j/m.w;double yaw=d.yaw;
                c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_CLICKED,0,0,x,y,1,false));
                check(d.selected>=0);
                c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_PRESSED,0,0,x,y,1,false));
                c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_DRAGGED,0,0,x+35,y+15,1,false));
                check(d.yaw!=yaw);
                d.play.doClick(0);
            });
            Thread.sleep(500);
            ui(()->{
                d.pause();check(d.record()>70);
                d.seek.setValue(120);photo(out.resolve("Inspect.png"));
                check(!d.split.isEnabled());d.handle("gplate",out.resolve("Saved.gplate"));
            });ready();
            ui(()->d.handle("Open",out.resolve("Saved.gplate")));ready();
            ui(()->{
                check(d.data!=initial&&java.util.Arrays.equals(d.data.proof(),initial.proof()));
                d.handle("Open",Path.of(args[1]));
            });ready();
            ui(()->{
                check(d.data.p.trial()==PanRun.Trial.FIRST);
                d.handle("Camera",Path.of(args[2]));check(d.shot!=null);
                d.seek.setValue(620);photo(out.resolve("Camera.png"));d.display(d.data);
                d.field.setSelectedIndex(10);d.frame.setSize(1150,680);
            });Thread.sleep(400);
            ui(()->{
                var view=d.views[1];var m=view.m;
                int j=0;
                while(j<m.id.length&&(m.id[j]<m.count||m.data.f.height(m.id[j]-m.count)<PanView.DRAW_DEPTH))j++;
                check(j<m.id.length);
                view.canvas.dispatchEvent(new MouseEvent(view.canvas,MouseEvent.MOUSE_PRESSED,0,0,j%m.w,j/m.w,1,false));
                view.canvas.dispatchEvent(new MouseEvent(view.canvas,MouseEvent.MOUSE_RELEASED,0,0,j%m.w,j/m.w,1,false));
                view.canvas.dispatchEvent(new MouseEvent(view.canvas,MouseEvent.MOUSE_CLICKED,0,0,j%m.w,j/m.w,1,false));
                check(d.selected==m.id[j]);
                photo(out.resolve("Film.png"));
                d.handle("cells.csv",out.resolve("Cells.csv"));
            });ready();
            try(var rows=Files.lines(out.resolve("Cells.csv"))){
                check(rows.allMatch(line->line.split(",",-1).length==22));
            }
            ui(()->d.handle("Open",Path.of(args[3])));ready();
            var source=d.data;
            ui(()->{
                check(source.p.trial()==PanRun.Trial.REVERSE);
                d.seek.setValue(source.last()/2);d.b.setText("-1.5");d.split.doClick(0);
            });ready();
            ui(()->{
                check(d.data!=source && d.parent==source);
                check(java.util.Arrays.equals(d.data.at(source.last()/2,1),source.at(source.last()/2,0)));
                check(!java.util.Arrays.equals(d.data.at(source.last(),1),source.at(source.last(),1)));
                d.restore.doClick(0);check(d.data==source);
                d.b.setText("65");d.start.doClick(0);check(d.job==null&&d.status.getText().contains("Stopped"));
                d.b.setText("-3");d.start.doClick(0);d.cancel.doClick(0);
            });ready();
            ui(()->{
                check(d.data==source);
                d.trial.setSelectedIndex(PanRun.Trial.OBSTACLE.ordinal());d.film.setText("8");
                check(!d.split.isEnabled());d.start.doClick(0);
            });ready();
            ui(()->{
                check(d.data.p.trial()==PanRun.Trial.OBSTACLE&&d.data.p.m()==8);
                check(d.views[1].m.data.f.blocked(20));photo(out.resolve("Obstacle.png"));
            });
            System.out.println("PASS orbit, comparison, sections, probe, seek, live playback, save/reopen, camera, film pick, export, exact branch, parent, refusal and cancellation");
        }finally{ui(PanLab::close);}
    }
}
