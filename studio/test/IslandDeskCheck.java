package org.gastronomica.research;
import java.awt.*;
import java.io.UncheckedIOException;
import java.awt.event.*;
import java.awt.image.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.util.concurrent.*;

public final class IslandDeskCheck {
    static IslandLab d;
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
    static void dragSlider(){
        var v=d.seek;v.setValue(d.data.last()/2);
        int y=v.getHeight()/2,x=v.getWidth()/2,end=5*v.getWidth()/6,start=d.record();
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,0,InputEvent.BUTTON1_DOWN_MASK,x,y,1,false,1));
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_DRAGGED,20,InputEvent.BUTTON1_DOWN_MASK,end,y,0,false,0));
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,25,0,end,y,1,false,1));
        check(d.record()>start+10&&!v.getValueIsAdjusting());
        System.out.println("Slider drag "+start+" to "+d.record());
    }
    // Files: new output directory, Island.gisle or Island.gisland, Island.mshot, Turn.gisland.
    public static void main(String[] args)throws Exception{
        var out=Files.createDirectory(Path.of(args[0]));
        try{
            ui(()->{IslandLab.open();d=IslandLab.live;});ready();
            var initial=d.data;
            ui(()->{
                check(initial!=null&&d.frame.isShowing());photo(out.resolve("Pair.png"));
                dragSlider();
                d.seek.setValue(70);d.light.setValue(45);check(d.views[1].m.pose.light()==45);
                int index=d.record();int[] old=d.views[1].m.id;
                d.light.setValue(0);
                check(d.record()==index&&java.util.Arrays.equals(old,d.views[1].m.id));
                try{
                    var copy=new IslandPlate(d.data,d.script());
                    check(copy.duration()==8);
                }catch(java.io.IOException ex){throw new UncheckedIOException(ex);}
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
                check(!d.split.isEnabled());d.handle("gisland",out.resolve("Saved.gisland"));
            });ready();
            ui(()->d.handle("Open",out.resolve("Saved.gisland")));ready();
            ui(()->{
                check(d.data!=initial&&java.util.Arrays.equals(d.data.proof(),initial.proof()));
                d.handle("Open",Path.of(args[1]));
            });ready();
            ui(()->{
                check(d.data.p.trial()==IslandRun.Trial.FIRST);
                d.handle("Camera",Path.of(args[2]));check(d.shot!=null);
                d.seek.setValue(620);photo(out.resolve("Camera.png"));
                int held=d.shot.previous;
                var original=d.data;
                d.inspect();check(d.record()==held&&d.data==original);
                String script=d.script();
                try{
                    var revised=new IslandPlate(d.data,script.replace("Which edges","Which boundaries"));
                    check(!revised.source.equals(script));
                    d.preview(revised);d.seek.setValue(620);d.inspect();check(d.record()==held&&d.data==original);
                    try{new IslandPlate(d.data,script.replace("ISLAND-SHOT-1","INVALID"));throw new AssertionError("Bad shot accepted");}
                    catch(java.io.IOException expected){check(d.data==original);}
                }catch(java.io.IOException ex){throw new UncheckedIOException(ex);}
                d.reset();d.cut.setValue(100);
                d.field.setSelectedIndex(10);d.frame.setSize(1150,680);
            });Thread.sleep(400);
            ui(()->{
                var view=d.views[1];var m=view.m;
                int j=0;
                while(j<m.id.length&&(m.id[j]<m.count||m.column(m.id[j]-m.count).depth()<IslandView.DRAW_DEPTH||m.column(m.id[j]-m.count).release()==0))j++;
                check(j<m.id.length);
                view.canvas.dispatchEvent(new MouseEvent(view.canvas,MouseEvent.MOUSE_PRESSED,0,0,j%m.w,j/m.w,1,false));
                view.canvas.dispatchEvent(new MouseEvent(view.canvas,MouseEvent.MOUSE_RELEASED,0,0,j%m.w,j/m.w,1,false));
                view.canvas.dispatchEvent(new MouseEvent(view.canvas,MouseEvent.MOUSE_CLICKED,0,0,j%m.w,j/m.w,1,false));
                check(d.selected==m.id[j]);
                photo(out.resolve("Film.png"));
                int selected=d.selected,at=d.record();
                check(d.start.getY()+d.start.getHeight()<=d.start.getParent().getHeight());
                d.field.setSelectedIndex(11);
                check(d.info.getText().contains("Numerical mixing") && d.info.getToolTipText().contains("Grid-sensitive"));
                check(d.selected==selected && d.record()==at && d.views[1].m.column(selected-m.count).equals(m.column(selected-m.count)));
                photo(out.resolve("Origin.png"));
                d.field.setSelectedIndex(13);
                check(d.info.getToolTipText()==null && !d.info.getText().contains("Numerical mixing"));
                check(d.selected==selected&&d.record()==at&&d.views[1].detail.getText().contains("Plate #"));
                d.field.setSelectedIndex(14);
                check(d.views[1].m.shown==0);photo(out.resolve("Access.png"));
                d.field.setSelectedIndex(15);
                check(d.selected==selected&&d.record()==at&&d.views[1].m.column(selected-m.count).release()>0);
                photo(out.resolve("Release.png"));
                d.handle("cells.csv",out.resolve("Cells.csv"));
            });ready();
            try(var rows=Files.lines(out.resolve("Cells.csv"))){
                var list=rows.toList();
                check(list.stream().allMatch(line->line.split(",",-1).length==62));
                check(list.size()==1+2*(64+900));
                double sum=0;
                for(String line:list){
                    var c=line.split(",",-1);
                    if(c[1].equals("B")&&c[13].equals("column"))sum+=Double.parseDouble(c[25]);
                }
                check(Math.abs(sum*900-d.views[1].m.data.totals().filmMass())<1e-15);
            }
            ui(()->d.handle("Open",Path.of(args[3])));ready();
            var source=d.data;
            ui(()->{
                check(source.p.trial()==IslandRun.Trial.REVERSE);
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
                d.trial.setSelectedIndex(IslandRun.Trial.OBSTACLE.ordinal());d.film.setText("12");
                d.rate.setText("0");d.viscosity.setText("1.25");
                check(!d.split.isEnabled());d.start.doClick(0);
            });ready();
            ui(()->{
                check(d.data.p.trial()==IslandRun.Trial.OBSTACLE&&d.data.p.m()==12);
                check(d.views[1].m.column(82).obstacle()&&d.views[1].m.column(82).open()==0);
                check(d.data.p.rate()==0&&d.data.p.viscosity()==1.25&&d.views[1].m.data.totals().filmMass()==0);
                photo(out.resolve("Obstacle.png"));
            });
            System.out.println("PASS orbit, lighting, comparison, sections, probe, slider drag, playback, save/reopen, shot edits, held inspection, local fields, film pick, volume export, exact branch, parent, refusal, cancellation and zero release");
        }finally{ui(IslandLab::close);}
    }
}
