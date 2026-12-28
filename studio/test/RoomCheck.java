package org.gastronomica.studio;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.nio.file.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import static java.awt.event.MouseEvent.*;

/** Dispatch real component events, then verify the resulting Core kitchen through public replay. */
public final class RoomCheck {
    private final Studio app=new Studio();
    private final Lens lens=app.lens;
    private final Workspace world=lens.house;
    private final Room room=world.room;
    private final Path out;
    private RoomCheck(Path to){out=to;}
    private static void require(boolean ok,String action){if(!ok)throw new AssertionError(action);}
    private void click(AbstractButton b){
        app.frame.validate();require(b.isShowing()&&b.getHeight()>6&&b.isEnabled(),"Inactive button "+b.getText());
        b.doClick(0);app.frame.validate();
    }
    private void draw(String name)throws Exception{
        app.frame.validate();var root=app.frame.getRootPane();
        var image=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();root.printAll(g);g.dispose();
        if(name!=null)ImageIO.write(image,"png",out.resolve(name+".png").toFile());
    }
    private void pick(int i)throws Exception{
        if(!room.markers())click(world.markers);
        draw(null);
        require(room.isShowing(),"Room hidden");
        Point p=room.stationPoint(i);require(p!=null&&room.contains(p),"Missing pick target "+i);
        for(int event:new int[]{MOUSE_PRESSED,MOUSE_RELEASED,MOUSE_CLICKED}){
            room.dispatchEvent(new MouseEvent(room,event,System.currentTimeMillis(),0,p.x,p.y,1,false,BUTTON1));
        }
        require(world.tin?i==5:i==app.selected,"Pick "+i+" gave "+app.selected+" tin "+world.tin);
    }
    private void add(String key,String grams){
        app.ingredients.setSelectedIndex(Session.INGREDIENTS.indexOf(key));app.grams.setText(grams);
        click(app.add);require(app.session.at(app.selected)!=null,"Add "+key);
    }
    private void replay()throws Exception{
        app.open(out.resolve("kitchen.gstudio"));
        require(lens.mode==3&&world.tin&&!app.running,"Restore to kitchen");
        require(app.session.seconds()==190&&app.session.tinElapsedSeconds()==180,"Restored shared time");
        pick(5);click(lens.room);
        pick(3);click(world.inspect);app.destination.setSelectedIndex(0);click(app.move);
        double hot=app.session.at(0).temperatureC();
        click(app.step10);require(app.session.at(0).temperatureC()<hot,"Rest");
        require(app.session.tinTarget()==20&&app.session.tinElapsedSeconds()==190,"Concurrent continuation");
        app.save(out.resolve("cooling.gstudio"));app.verify();draw("Cooling");
        app.open(out.resolve("kitchen.tsv"));
        require(app.session.seconds()==190&&app.session.target(3)==85&&app.session.tinTarget()==180,"Original branch");
        System.out.println("PASS new process, kitchen restore, transfer to rest, tin cooling, independent earlier branch and export replay");
    }
    private void write()throws Exception{
        require(lens.mode==3&&room.isShowing()&&!app.running&&app.session.seconds()==0,"Initial kitchen");
        Files.createDirectory(out);draw("Welcome");
        if(NativeView.READY)require(room.quality()==2,"Metal available");
        for(int i:new int[]{1,3,2,4,5,0})pick(i);
        add("water","160");click(world.inspect);app.destination.setSelectedIndex(3);click(app.move);
        require(app.session.at(3)!=null&&app.session.at(0)==null,"Transfer");
        pick(3);app.pan.setText("85");click(app.panApply);
        pick(2);add("water","90");add("flour","30");click(world.stir);click(world.inspect);
        app.destination.setSelectedIndex(4);click(app.split);
        require(app.session.stirring(2)&&Math.abs(app.session.at(4).massKg()-.06)<1e-9,"Mix and division");
        pick(4);app.oven.setText("130");click(app.ovenApply);
        pick(1);add("egg","55");
        click(app.step10);
        pick(5);click(lens.admit);click(lens.apply);
        double t=app.session.at(3).temperatureC();
        for(int i=0;i<18;i++)click(app.step10);
        require(app.session.seconds()==190&&app.session.tinElapsedSeconds()==180,"Shared clock");
        require(app.session.at(3).temperatureC()>t&&app.session.at(4).temperatureC()>app.session.at(2).temperatureC(),"Heat");
        pick(0);add("flour","75");pick(3);draw("Kitchen");click(world.markers);draw("Natural");
        if(NativeView.READY){click(world.approach);draw("PanView");click(world.reset);}
        click(world.markers);
        app.save(out.resolve("kitchen.gstudio"));app.session.export(out.resolve("kitchen.tsv"));
        click(world.inspect);draw("Transfer");click(world.detail);require(lens.mode==1,"Selected 3D pan");draw("Selected");
        click(world.home);pick(5);click(world.inspect);lens.probe.setValue(4);
        click(world.detail);require(lens.mode==2,"Tin section");
        require(lens.temp.getText().equals(Look.deg(app.session.slab().layers().get(3).c())),"Actual cell");
        draw("Probe");click(lens.grid);draw("Overview");click(world.home);click(world.top);draw("Plan");
        for(int i=5;i>=0;i--)pick(i);
        click(world.reset);app.frame.setSize(1100,780);pick(2);click(world.inspect);draw("Small");
        Rectangle r=SwingUtilities.convertRectangle(app.remove.getParent(),app.remove.getBounds(),world.drawer);
        require(world.drawer.contains(r.x,r.y+r.height-1),"Bottom action clipped");
        app.session.save(out.resolve("after-views.gstudio"));
        require(Files.mismatch(out.resolve("after-views.gstudio"),out.resolve("kitchen.gstudio"))==-1,"Presentation mutated authoritative state");
        app.verify();
        for(int i=0;i<world.graphics.getItemCount();i++){
            world.graphics.setSelectedIndex(i);draw(null);
            require(room.quality()==i,"quality preset");
        }
        app.session.save(out.resolve("visual.gstudio"));
        require(Files.mismatch(out.resolve("visual.gstudio"),out.resolve("kitchen.gstudio"))==-1,"quality changed state");
        app.setSession(new Session(),null);pick(5);lens.fidelity.setSelectedIndex(1);
        click(lens.admit);click(lens.apply);click(app.step10);click(world.inspect);
        lens.probe.setValue(24);click(world.detail);draw("Refinement");
        require(!lens.fidelity.isEnabled()&&app.session.tinLayers()==24&&app.session.tinHz()==8&&lens.probe.getMaximum()==24,"grid not locked");
        app.save(out.resolve("fine.gstudio"));app.open(out.resolve("fine.gstudio"));
        require(app.session.slab().layers().size()==24&&lens.fidelity.getSelectedIndex()==1,"saved resolution");
        app.verify();
        System.out.println("PASS six picks in two camera poses, all stations active, pan, oven, mixing, splitting, transfer, tin probe, dashboard and byte-identical inspection");
    }
    private void legacy(Path dir)throws Exception{
        for(String name:new String[]{"cells.gstudio","cells.tsv"}){
            Path before=dir.resolve(name);
            Path copy=Files.createTempFile(out,"compat-",".tmp");
            Files.copy(before,copy,StandardCopyOption.REPLACE_EXISTING);
            app.open(before);
            require(app.session.importedEarlier()&&app.saved==null,"Station preview import");
            app.verify();
            try{app.session.save(copy);throw new AssertionError("Older source overwritten");}
            catch(IOException expected){require(Files.mismatch(copy,before)==-1,"File changed");}
        }
        System.out.println("PASS 0.1.1 save and export independently replayed with no overwrite of either copied input");
    }
    public static void main(String[] args)throws Exception{
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeAndWait(()->{
            var test=new RoomCheck(Path.of(args[1]));
            try{
                test.app.show();
                switch(args[0]){
                    case "create"->test.write();
                    case "resume"->test.replay();
                    case "import"->test.legacy(Path.of(args[2]));
                    default->throw new IllegalArgumentException();
                }
            }catch(Exception e){throw new IllegalStateException(e);}
            finally{test.app.shutdown();}
        });
    }
}
