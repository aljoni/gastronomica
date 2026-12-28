package org.gastronomica.studio;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import static org.gastronomica.studio.ReplayWindowCheck.*;

/** Integration of both clocks with actual editor controls and the Metal monitor. */
public final class DcwScreenCheck {
    static Arrangement v;static Path folder;
    static void capture(String name)throws Exception{
        var pic=query(()->{
            v.frame.validate();
            var p=v.frame.getRootPane();
            var image=new BufferedImage(p.getWidth(),p.getHeight(),BufferedImage.TYPE_INT_RGB);
            var g=image.createGraphics();p.printAll(g);g.dispose();
            return image;
        });
        ImageIO.write(pic,"png",folder.resolve(name+".png").toFile());
    }
    static void ready()throws Exception{
        for(int k=0;k<1600;k++){
            if(query(()->v.conflict))throw new AssertionError(query(()->v.status.getText()));
            if(query(()->v.a!=null&&v.stateA!=null&&!v.waiting))return;
            Thread.sleep(25);
        }
        throw new AssertionError("Calculation timeout");
    }
    public static void main(String[] args)throws Exception{
        try{
            folder=Files.createDirectory(Path.of(args[0]));
            Thread.setDefaultUncaughtExceptionHandler((t,ex)->{ex.printStackTrace();error=ex;});
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            ui(()->{Arrangement.demo();v=Arrangement.windows.iterator().next();});ready();
            var result=query(()->v.a.digest());
            ui(()->v.seek(50));ready();
            ui(()->v.present(v.clock.show(50)+.6));ready();capture("Studio");
            ui(()->v.present(v.clock.show(51)+.8));ready();capture("Field");
            ui(()->{v.frame.setSize(1120,730);v.frame.validate();});capture("Small");
            ui(()->{v.frame.setSize(1400,867);v.frame.validate();click(v.solo);click(v.desk.numbers);});ready();capture("Comparison");
            ui(()->{v.expand();v.seek(100);});ready();
            ui(()->v.expand());check(query(()->v.desk.report.getText().contains("100 s")),"stale full screen reading");
            ui(()->{v.desk.create("camera",79);v.dolly(v.desk.draft(),81,660);});ready();
            check(query(()->v.project.a().lane("camera").stream().filter(c->c.second()==79||c.second()==81).count()==2
                && Math.abs(v.clock.camera(v.clock.show(79)).planeHeight()-v.clock.camera(v.clock.show(81)).planeHeight())<1e-8),"two distinct dolly poses");
            ui(()->click(v.backward));ready();
            ui(()->v.select(v.project.a().lane("pour").getFirst().id()));ready();
            var ref=new Score(1,false,java.util.List.of(new Score.Cue(1,0,"heat",java.util.List.of("Pan","150"),true,false)));
            var edit=ref.put(new Score.Cue(1,0,"mark",java.util.List.of("start"),true,false));
            check(new DcwFile.Project(edit,ref).differences().contains("heat"),"marker hiding change");
            System.out.println("PASS measurement refresh, fresh dolly pair and change list after ID reuse");
            ui(()->{click(v.solo);click(v.desk.properties);click(v.clean);v.seek(62);});ready();capture("Clean");
            ui(()->{
                click(v.clean);
                check(v.desk.key.op().equals("pour"),"Select pour");
                v.desk.when.setText("60");click(v.desk.update);
            });ready();
            check(query(()->!v.a.digest().equals(result)),"pour edit");
            ui(()->click(v.backward));ready();check(query(()->v.a.digest().equals(result)),"undo");
            ui(()->{v.monitor.set(Shot.preset(3));v.seek(42);});ready();
            ui(v::capture);ready();check(query(()->v.a.digest().equals(result)),"camera change");
            ui(()->{v.desk.create("view",42);v.desk.inputs.get(0).getAccessibleContext();click(v.desk.update);});ready();
            check(query(()->v.a.digest().equals(result)),"projection changed kitchen");
            ui(()->{v.present(v.clock.show(42)+.35);});ready();capture("NewField");
            ui(()->{v.expand();});capture("Expansion");ui(()->{v.expand();});
            query(()->{v.saveTo(folder.resolve("angles.dcw"));return 0;});
            ui(()->{v.shutdown();});query(()->{Arrangement.open(folder.resolve("angles.dcw"));v=Arrangement.windows.iterator().next();return 0;});
            ready();check(query(()->v.a.digest().equals(result)&&v.project.a().lane("view").size()==5),"restored camera and field");
            ui(()->v.shutdown());query(()->{Arrangement.open(Path.of(args[1]));v=Arrangement.windows.iterator().next();return 0;});ready();
            ui(()->v.present(v.clock.show(100)+1.6));ready();capture("Section");
            ui(()->v.present(v.clock.show(100)+4.92));ready();capture("Water");
            ui(()->v.shutdown());
            if(error!=null)throw new AssertionError(error);
            System.out.println("PASS two projects, composition edits, undo, camera key capture, scientific view insertion, exact persisted restart, frozen tin, panel sizes and matched comparison");
        }catch(Throwable ex){ex.printStackTrace();System.exit(1);}
        System.exit(0);
    }
}
