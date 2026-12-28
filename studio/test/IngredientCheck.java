package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.nio.file.*;
import static java.awt.event.MouseEvent.*;
import static java.lang.Math.*;

/** Drive the kitchen's actual screen controls on the EDT. No system mouse or global events. */
public final class IngredientCheck {
    final Studio app=new Studio();
    final Workspace w=app.lens.house;
    final Room room=w.room;
    final DirectPan tool=room.direct;
    final Path out;
    IngredientCheck(Path out){this.out=out;}
    private void check(boolean value,String message){
        if(!value)throw new AssertionError(message+" / "+app.alert.getText());
    }
    private void click(AbstractButton b){
        app.frame.validate();
        check(b.isEnabled()&&b.isShowing()&&b.getHeight()>10,"unavailable "+b.getText());
        b.doClick(0);app.frame.validate();
    }
    private void shot(String title)throws Exception{
        app.frame.validate();
        var root=app.frame.getRootPane();
        var image=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();root.printAll(g);g.dispose();
        check(room.warning().isEmpty(),room.warning());
        if(title!=null)ImageIO.write(image,"png",out.resolve(title+".png").toFile());
    }
    private void event(int what,Point p){
        int mask=what==MOUSE_RELEASED?0:BUTTON1_DOWN_MASK;
        room.dispatchEvent(new MouseEvent(room,what,System.currentTimeMillis(),mask,p.x,p.y,1,false,what==MOUSE_DRAGGED?NOBUTTON:BUTTON1));
    }
    private Point p(double x,double z){return tool.point(x,z);}
    private void start(){event(MOUSE_PRESSED,p(-83,10));}
    private void finish(){event(MOUSE_RELEASED,p(83,-6));}
    private void open(String name)throws Exception{app.open(out.resolve(name+".gstudio"));app.frame.validate();}
    private void save(String name)throws Exception{
        app.session.save(out.resolve(name+".gstudio"));app.session.export(out.resolve(name+".tsv"));
    }
    private void equal(String one,String two)throws Exception{
        check(Files.mismatch(out.resolve(one+".gstudio"),out.resolve(two+".gstudio"))==-1,one+" != "+two);
    }
    private void set(int i,String id,int g)throws Exception{
        w.pick(i);w.drawer(false);
        int index=Session.INGREDIENTS.indexOf(id);
        check(index>=0,id);
        app.ingredients.setSelectedIndex(index);
        app.grams.setText(""+g);
        app.start.setText("20");
        click(app.add);
        check(app.session.at(i)!=null,"add "+id);
    }
    private void create()throws Exception{
        Files.createDirectory(out);
        System.out.println(NativeView.DEVICE);
        check(NativeView.READY,"Requires Metal for optical checks");
        w.graphics.setSelectedIndex(3);
        set(2,"oil",10);
        var fill=IngredientSurface.level(2,app.session.at(2));
        check(Math.abs(fill.volumeM3()-app.session.at(2).volumeM3())<1e-15,"volume");
        System.out.println("Oil in bowl "+fill);
        click(w.approach);shot("Level");save("BowlOil");
        click(w.inspect);app.destination.setSelectedIndex(3);click(app.move);
        check(app.session.at(2)==null&&app.session.at(3)!=null,"transfer");
        set(2,"egg",100);click(w.stir);click(app.step10);click(w.stir);
        w.pick(3);check(w.layer.isVisible(),"no film action");
        click(w.layer);check(app.session.film()!=null&&app.session.at(2)==null,"transfer");
        shot("Admitted");save("Admitted");
        check(app.extendBtn.isEnabled(),"film extension missing");
        app.pan.setText("145");click(app.panApply);
        app.step(110);
        check(app.session.panAge()==110,"elapsed");
        click(w.spatula);shot("Before");save("Before");
        start();finish();shot("Across");save("Across");
        var s=app.session;
        check(s.panAge()==111&&s.bed().bladeEngaged()>0,"blade contact");
        check(s.film().toFoodJ()>0&&s.film().massKg()==.01,"film mass or heat");
        check(Math.abs(s.at(3).kg(org.gastronomica.Component.FAT)-.01)<1e-11,"fat uptake");
        System.out.println("Film at 111 s "+s.film());
        System.out.println("Kitchen "+s.account());
        for(int i=0;i<4;i++){
            w.graphics.setSelectedIndex(i);shot(null);
            check(room.quality()==i,"renderer");
            save("Display"+i);equal("Across","Display"+i);
        }
        for(Runnable r:new Runnable[]{()->s.projectFlow(33),()->s.move(3,1),()->s.add(3,"oil",10,20),s::layer}){
            try{r.run();throw new AssertionError("Unsupported");}catch(IllegalArgumentException|IllegalStateException ok){}
        }
        save("AfterRejected");equal("Across","AfterRejected");
        click(w.mesh);shot("Columns");click(w.mesh);
        w.pick(3);click(w.inspect);app.change(()->s.remove(3),"Export both");
        check(s.film()==null&&s.at(3)==null,"paired export");s.verify();
        check(s.account().storedKg()<1e-10,"missing layer");
        save("BothOut");
        for(String id:new String[]{"beef","egg_white","yolk","egg","butter","flour","milk"}){
            app.setSession(new Session(),null);
            int slot=id.equals("beef")||id.equals("egg")||id.equals("egg_white")||id.equals("yolk")?3:2;
            set(slot,id,id.equals("beef")?180:id.equals("yolk")?18:id.equals("egg_white")?40:100);
            click(w.approach);shot(id);save(id);
            System.out.println(id+" "+IngredientSurface.form(app.session.at(slot)));
            if(id.equals("egg_white")){
                click(w.spread);app.pan.setText("130");click(app.panApply);
                click(w.spatula);shot("Clear");app.step(80);shot("Opaque");
                save("HeatedWhite");
            }
        }
        var blend=new Session();blend.add(2,"flour",40,20);blend.add(2,"water",55,20);
        blend.stir(2,true);blend.advance(20);blend.stir(2,false);
        app.setSession(blend,null);w.pick(2);shot("Mixture");save("Mixture");blend.verify();
        for(String id:new String[]{"butter","milk","water"}){
            var bad=new Session();bad.add(2,"egg",100,20);bad.add(3,id,10,20);
            bad.save(out.resolve(id+"Source.gstudio"));
            try{bad.layer();throw new AssertionError("Unsupported layer");}catch(IllegalArgumentException expected){}
            bad.save(out.resolve(id+"Rejected.gstudio"));
            equal(id+"Source",id+"Rejected");
        }
        var e=new Session();e.add(3,"egg",100,20);e.projectPan();e.extend();
        app.setSession(e,null);w.pick(3);app.step(5);
        check(!app.extendBtn.isEnabled()&&!app.exportBtn.isEnabled(),"mode controls");
        app.verify();app.save(out.resolve("Current.gstudio"));shot("Extended");
        System.out.println("PASS Layered kitchen, controls, component conservation, conditional shapes, graphic independence and rejected actions");
    }
    private void resume()throws Exception{
        for(String suffix:new String[]{"gstudio","tsv"}){
            app.open(out.resolve("Across."+suffix));
            check(app.session.film()!=null&&app.session.panAge()==111,"resume");
            app.session.stroke(75,-4,0,-40);
            app.session.stroke(0,-40,-64,12);app.session.heat(3,20);app.session.advance(20);
            app.session.verify();save("Rest"+suffix);
        }
        equal("Restgstudio","Resttsv");
        System.out.println("PASS Independent binary and TSV continuation, two linked strokes and cooling");
    }
    public static void main(String[] args)throws Exception{
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeAndWait(()->{
            var t=new IngredientCheck(Path.of(args[1]));
            try{t.app.show();if(args[0].equals("create"))t.create();else t.resume();}
            catch(Exception ex){throw new IllegalStateException(ex);}
            finally{t.app.shutdown();}
        });
    }
}
