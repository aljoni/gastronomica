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
public final class IncorporationCheck {
    final Studio app=new Studio();
    final Workspace w=app.lens.house;
    final Room room=w.room;
    final DirectPan tool=room.direct;
    final Path out;
    IncorporationCheck(Path out){this.out=out;}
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

    private void pour(){
        app.position.setSelectedIndex(0);app.dose.setText("20");app.chill.setText("6");
        click(app.add);check(app.session.hasPour()&&!app.add.isEnabled(),"admission");
    }
    private void arm(){if(!tool.active)click(w.spatula);}
    private void sweep(double x0,double z0,double x1,double z1){
        arm();double prior=app.session.seconds();
        event(MOUSE_PRESSED,p(x0,z0));event(MOUSE_DRAGGED,p(.5*(x0+x1),.5*(z0+z1)));event(MOUSE_RELEASED,p(x1,z1));
        check(app.session.seconds()==prior+1,"no intervention");
    }
    private void advance(int n){
        double prior=app.session.seconds();
        for(int i=0;i<n/10;i++)click(app.step10);
        for(int i=0;i<n%10;i++)click(app.step);
        check(app.session.seconds()==prior+n,"failed to advance");
    }
    private void follow(String id,boolean inspect)throws Exception{
        sweep(70,-30,-75,12);
        if(inspect)shot(id+"-52");
        advance(20);sweep(-62,27,61,-19);advance(27);
        check(app.session.panAge()==100,"end time");app.session.verify();save(id);
        if(!inspect)return;
        System.out.println(id+" "+app.session.flowBudget()+" "+app.session.account());
        shot(id+"-100");click(w.mesh);shot(id+"-mesh");click(w.mesh);
        click(w.detail);var probe=app.lens.flow;
        check(probe.isShowing(),"no inspector");probe.field.setSelectedIndex(1);
        Point pt=probe.point(-28,0);
        probe.dispatchEvent(new MouseEvent(probe,MOUSE_PRESSED,System.currentTimeMillis(),BUTTON1_DOWN_MASK,pt.x,pt.y,1,false,BUTTON1));
        check(probe.chosen>=0&&probe.chosen!=544,"probe");shot(id+"-probe");
        for(int i=0;i<7;i++){probe.field.setSelectedIndex(i);shot(null);}
        click(w.home);w.pick(3);
        for(int i=0;i<4;i++){
            w.graphics.setSelectedIndex(i);shot(null);check(room.quality()==i,"graphics");
            save(id+"-display"+i);equal(id,id+"-display"+i);
        }
        check(!room.parcels(),"mesh persistent");w.graphics.setSelectedIndex(3);
    }
    private void create()throws Exception{
        Files.createDirectory(out);
        check(NativeView.READY,"Requires Metal for optical checks");
        System.out.println(NativeView.DEVICE);
        for(String id:new String[]{"Control","Early","During"}){
            app.setSession(new Session(),null);w.graphics.setSelectedIndex(3);
            set(3,"egg",100);app.grid.setSelectedIndex(1);click(app.fluid);
            check(app.session.flowing()&&app.session.flow().n()==33,"projection");
            if(id.equals("Early"))pour();
            app.pan.setText("145");click(app.panApply);
            advance(50);sweep(-83,10,83,-6);
            if(id.equals("During")){
                shot("Guide");save("Guide");pour();
                check(app.session.flow().emulsionKg()>.01999,"dose");
            }
            shot(id+"-51");save(id+"-51");
            follow(id,true);
        }
        for(String id:new String[]{"butter","chicken"}){
            app.setSession(new Session(),null);w.pick(3);w.drawer(false);
            app.pan.setText("90");click(app.panApply);
            app.ingredients.setSelectedIndex(Session.INGREDIENTS.indexOf(id));app.grams.setText("20");app.start.setText("30");
            click(app.add);check(app.session.at(3)!=null,"missing material");
            save(id+"-start");click(app.step);
            check(app.alert.getText().contains("No bulk lipid fusion enthalpy")&&app.session.seconds()==0,"missing guard");
            shot(id+"-paused");save(id+"-refused");equal(id+"-start",id+"-refused");
        }
        open("Guide");w.pick(3);w.drawer(false);
        app.position.setSelectedIndex(2);app.dose.setText("10");app.chill.setText("9");
        click(app.add);check(app.session.hasPour(),"custom dose");
        save("Right");app.setSession(new Session(),null);open("Right");
        check(app.position.getSelectedIndex()==2&&Double.parseDouble(app.dose.getText())==10&&Double.parseDouble(app.chill.getText())==9,"wrong admission after restore");
        System.out.println("PASS three controls, Metal, mouse and fresh probes, all graphics retain identical save bytes");
    }
    private void resume()throws Exception{
        for(String suffix:new String[]{"gstudio","tsv"}){
            app.open(out.resolve("Guide."+suffix));w.pick(3);w.drawer(false);
            w.graphics.setSelectedIndex(3);arm();pour();save("Readded-"+suffix);equal("During-51","Readded-"+suffix);
            follow("Replayed-"+suffix,false);equal("During","Replayed-"+suffix);
            app.open(out.resolve("During-51."+suffix));w.pick(3);w.drawer(false);
            arm();follow("Resumed-"+suffix,false);equal("During","Resumed-"+suffix);
        }
        System.out.println("PASS new VM, exact restoration of Guide and poured state by both formats through two live strokes");
    }
    public static void main(String[] args)throws Exception{
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeAndWait(()->{
            var t=new IncorporationCheck(Path.of(args[1]));
            try{t.app.show();if(args[0].equals("create"))t.create();else t.resume();}
            catch(Exception ex){throw new IllegalStateException(ex);}
            finally{t.app.shutdown();}
        });
    }
}
