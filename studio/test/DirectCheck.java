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
public final class DirectCheck {
    final Studio app=new Studio();
    final Workspace w=app.lens.house;
    final Room room=w.room;
    final DirectPan tool=room.direct;
    final Path out;
    DirectCheck(Path out){this.out=out;}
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
    private void compareSolver(String name)throws Exception{
        String row=Files.readAllLines(out.resolve(name+".tsv")).stream().filter(s->s.contains("\tstroke\t")).findFirst().orElseThrow();
        var values=row.split("\t");
        check(Long.parseLong(values[0])==110,"stroke timestamp");
        double x=Double.parseDouble(values[2]),z=Double.parseDouble(values[3]),u=Double.parseDouble(values[4]),v=Double.parseDouble(values[5]);
        check(hypot(x+83,z-10)<.65&&hypot(u-83,v+6)<.65,"cursor projection");
        var direct=Session.load(out.resolve("LateBefore.gstudio"));direct.stroke(x,z,u,v);
        direct.save(out.resolve(name+"Command.gstudio"));equal(name,name+"Command");
        System.out.println(name+" direct command matched "+row);
    }
    private void projection(){
        check(tool.active&&room.isShowing()&&app.lens.mode==3,"not kitchen input");
        double worst=0;
        for(int i=0;i<32;i++){
            double x=100*cos(PI*i/16),z=100*sin(PI*i/16);
            worst=max(worst,room.panProjection(x,z).distance(p(x,z)));
        }
        System.out.printf(java.util.Locale.ROOT,"tier %d projection, max %.5f logical px including pointer rounding%n",room.quality(),worst);
        check(worst<1.2,"projection error");
    }
    private void paired(String name,int seconds)throws Exception{
        open("Admitted");app.step(seconds);save(name+"Before");
        click(w.spatula);projection();shot(name+"Before");
        click(app.step);shot(name+"Still");save(name+"Still");
        var control=app.session.bed();
        check(control.bladeEngaged()==0,"control touched");
        open(name+"Before");click(w.spatula);
        start();event(MOUSE_DRAGGED,p(-20,4));event(MOUSE_DRAGGED,p(83,-6));shot(name+"Preview");
        check(app.session.panAge()==seconds,"drag advanced the clock");
        finish();shot(name+"Sweep");save(name+"Sweep");
        var b=app.session.bed();
        check(app.session.seconds()==seconds+11&&b.seconds()==seconds+1&&app.session.at(2).seconds()==seconds+1,"shared clock");
        check(b.bladeEngaged()>0&&b.travelM()>control.travelM()&&!b.parcels().equals(control.parcels()),"motion");
        System.out.printf(java.util.Locale.ROOT,
            "%s  %+d s  mean T %.4f C   coag %.5f   touched %d   travel %.4f mm   peak gap %.4f mm   turns %d   formed %d   broken %d%n",
            name,seconds+1,b.temperatureC(),b.coagulated(),b.bladeEngaged(),b.travelM()*1000,b.maxGapM()*1000,b.turns(),b.formed(),b.broken());
        click(w.mesh);shot(name+"Parcels");click(w.mesh);
        click(w.spatula);shot(name+"Kitchen");
        save(name+"View");equal(name+"Sweep",name+"View");
        check(!tool.active,"tool still active");
    }
    private void rejected()throws Exception{
        open("EarlyBefore");click(w.spatula);shot(null);
        start();event(MOUSE_RELEASED,p(-82,9));
        start();event(MOUSE_RELEASED,p(105,0));
        event(MOUSE_PRESSED,p(110,0));finish();
        start();click(w.mesh);finish();click(w.mesh);
        start();room.dispatchEvent(new MouseEvent(room,MOUSE_DRAGGED,System.currentTimeMillis(),BUTTON1_DOWN_MASK|SHIFT_DOWN_MASK,
            300,220,1,false,NOBUTTON));finish();
        synchronized(app.gate){
            start();click(app.play);check(!tool.active,"run did not disarm");click(app.play);finish();
        }
        click(w.spatula);
        start();click(w.reset);finish();
        click(w.spatula);start();click(w.detail);click(w.home);finish();
        click(w.spatula);start();app.pause();finish();
        start();w.pick(1);finish();w.pick(3);
        click(w.spatula);start();app.frame.setSize(1100,780);app.frame.validate();finish();
        shot("Compact");projection();
        start();room.dispatchEvent(new MouseWheelEvent(room,MOUSE_WHEEL,System.currentTimeMillis(),0,200,200,0,false,
            MouseWheelEvent.WHEEL_UNIT_SCROLL,1,1));finish();
        if(w.graphics.getItemCount()>1){
            for(int i=0;i<w.graphics.getItemCount();i++){
                if(!tool.active)click(w.spatula);
                start();w.graphics.setSelectedIndex(i);finish();check(!tool.active,"graphics did not disarm");
                shot(null);
            }
        }else click(w.spatula);
        event(MOUSE_PRESSED,new Point(200,200));event(MOUSE_DRAGGED,new Point(310,280));finish();
        save("Rejected");equal("EarlyBefore","Rejected");
        System.out.println("PASS no-op, rim, camera, mesh, precision view, stale revision, station, resize, wheel, graphics and orbit");
    }
    private void create()throws Exception{
        Files.createDirectory(out);
        System.out.println(NativeView.DEVICE);
        w.pick(2);app.grams.setText("80");click(app.add);click(w.stir);click(app.step10);click(w.stir);
        click(w.inspect);app.destination.setSelectedIndex(3);click(app.move);
        check(app.selected==3&&app.session.at(2)==null,"bulk transfer");
        app.pan.setText("145");click(app.panApply);
        click(w.spread);check(app.session.panStation()==3&&app.lens.mode==3,"in-room spread");
        shot("Spread");
        w.pick(2);app.ingredients.setSelectedIndex(Session.INGREDIENTS.indexOf("water"));click(app.add);w.pick(3);
        save("Admitted");
        paired("Early",6);paired("Late",100);
        for(int j=0;j<w.graphics.getItemCount();j++){
            open("LateBefore");w.graphics.setSelectedIndex(j);
            click(w.spatula);shot(j==0?"SoftwareBefore":null);projection();start();finish();
            check(app.session.panAge()==101&&app.session.bed().bladeEngaged()>0&&room.quality()==j,"renderer "+j);
            shot(j==0?"SoftwareSweep":null);
            save("Tier"+j);compareSolver("Tier"+j);
            if(j>0)equal("Tier"+j,"LateSweep");
        }
        rejected();
        System.out.println("PASS primary workspace, simultaneous preparation and paired branches");
    }
    private void resume()throws Exception{
        for(String suffix:new String[]{"gstudio","tsv"}){
            app.open(out.resolve("LateSweep."+suffix));check(app.session.panAge()==101,"restore");
            click(w.spatula);event(MOUSE_PRESSED,p(80,-6));event(MOUSE_RELEASED,p(-80,10));
            check(app.session.panAge()==102&&app.session.bed().bladeEngaged()>0,"repeat stroke");
            click(w.detail);click(app.lens.skillet.move);click(w.home);
            check(app.session.panStation()==1&&!w.spatula.isVisible(),"board tool");
            click(app.step10);save("Rest"+suffix);app.session.verify();
            app.tryAction(tool::toggle);check(!tool.active,"board armed");
            save("Rejected"+suffix);equal("Rest"+suffix,"Rejected"+suffix);
        }
        equal("Restgstudio","Resttsv");
        System.out.println("PASS fresh-process binary and TSV, subsequent sweep, board rejection and exact continuation");
    }
    public static void main(String[] args)throws Exception{
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeAndWait(()->{
            var t=new DirectCheck(Path.of(args[1]));
            try{t.app.show();if(args[0].equals("create"))t.create();else t.resume();}
            catch(Exception ex){throw new IllegalStateException(ex);}
            finally{t.app.shutdown();}
        });
    }
}
