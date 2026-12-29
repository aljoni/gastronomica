package org.gastronomica.research;

import java.io.*;
import java.nio.file.*;
import java.util.concurrent.FutureTask;
import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import static org.gastronomica.research.Comparison.*;

public final class LabCheck {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void ui(Runnable r)throws Exception{SwingUtilities.invokeAndWait(r);}
    static FatLab lab;
    static void ready()throws Exception{
        for(int i=0;i<500;i++){
            var t=new FutureTask<Boolean>(()->lab.work==null && lab.data!=null);
            ui(t);if(t.get())return;
            Thread.sleep(50);
        }
        throw new AssertionError("timeout");
    }
    static void desktop(Path path)throws Exception{
        try{
            ui(()->{FatLab.open();lab=(FatLab)FatLab.active.getContentPane();});
            ready();
            ui(()->{
                check(lab.data.plan().equals(DEMO));
                var original=lab.data;
                var shifted=Reel.parse(Reel.ORIGINAL.replace("300 600","300 300"));
                lab.apply(shifted);
                check(lab.data==original && lab.reel.at(300,24,8).record()==30);
                lab.apply(Reel.DEFAULT);
                check(lab.data==original);
                lab.demo.doClick();check(lab.movie>=0);
            });
            Thread.sleep(1100);
            ui(()->{
                check(lab.movie>0);
                lab.demo.doClick();lab.section.setValue(2);lab.field.setSelectedIndex(0);lab.time.setValue(55);
                var win=FatLab.active;
                int w=lab.getWidth(),h=lab.getHeight();
                BufferedImage im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
                var g=im.createGraphics();lab.paint(g);g.dispose();
                try{ImageIO.write(im,"png",path.toFile());}catch(IOException e){throw new UncheckedIOException(e);}
                check(win.isShowing() && lab.data.plan().equals(DEMO));
                lab.a.setSelectedIndex(1);lab.b.setSelectedIndex(0);lab.mesh.setSelectedIndex(2);
                check(!lab.csv.isEnabled());lab.run.doClick();
            });
            ready();
            ui(()->{
                check(lab.data.plan().a()==Sample.AMF41 && lab.data.plan().scale()==3);
                lab.start.setSelectedIndex(1);lab.run.doClick(0);lab.run.doClick(0);
                check(lab.work==null && lab.data.plan().start()==10);
            });
            System.out.println("PASS native tour, seek, section, swapped samples, recompute and interrupted draft");
        }finally{ui(FatLab::close);}
    }
    public static void main(String[] args)throws Exception{
        if(args.length==1){desktop(Path.of(args[0]));return;}
        var stock=ShotEditor.read(Path.of("Matched.gshot"));
        check(stock.equals(Reel.DEFAULT)&&stock.plan().equals(DEMO));
        var fork=Reel.parse(Reel.ORIGINAL.replace("10 34","20 34").replace("time 300 600","time 300 600\ntime 420 0"));
        check(fork.at(360,24,8).record()==30&&fork.at(420,24,8).record()==0);
        var path=Path.of(args[0]).toAbsolutePath().getParent().getParent().resolve("Branch.gshot");
        ShotEditor.save(path,fork);
        check(fork.equals(ShotEditor.read(path)));
        try{ShotEditor.save(path,stock);throw new AssertionError();}catch(FileAlreadyExistsException ok){}
        for(String bad:new String[]{"time 300 4","field 0 liquid","camera 1 0 0","cut 0 102","time 432 0","field 410 steam"})
            try{Reel.parse(Reel.ORIGINAL+bad);throw new AssertionError();}catch(IllegalArgumentException ok){}
        for(int k=0;k<216;k++)check(stock.at(2*k,24,8).equals(stock.at(5*k,60,8)));
        for(int k=0;k<1080;k++)check(stock.at(k,60,8).record()==Math.min(60,2*k/25));
        System.out.println("PASS portable shot, reverse, no overwrite, invalid keys and 24/60 fps");
        var pair=solve(DEMO);
        var replay=solve(new Plan(Sample.AMF41,Sample.AMF,10,34,140,2,2,false));
        int count=0;
        for(int j=0;j<2;j++){
            var arm=j==0?pair.a():pair.b();var swap=j==0?replay.b():replay.a();
            try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(Path.of(args[j]))))){
                for(int t=0;t<61;t++){
                    var q=arm.get(t);
                    check(q.ledger().equals(swap.get(t).ledger()));
                    for(int i=0;i<q.setup().cells();i++){
                        var s=q.state(i);
                        check(s.temperatureC()==swap.get(t).state(i).temperatureC());
                        if(t<=24)for(double x:new double[]{s.temperatureC(),s.peakC(),s.crystallineKg(),s.liquidKg(),s.enthalpyJ()}){
                            check(in.readDouble()==x);count++;
                        }
                    }
                }
            }
            var fresh=arm.get(29).resume();
            for(int i=0;i<620;i++)fresh.advance(34,0);
            check(arm.getLast().ledger().equals(fresh.frame().ledger()));
        }
        check(count==768000);
        for(int k=0;k<ArrayScene.LENGTH;k++){
            var pose=ArrayScene.shot(k,8);
            check(pose.record()==Math.min(60,k/5)&&pose.layer()>=0&&pose.layer()<8);
        }
        var same=solve(new Plan(Sample.AMF41,Sample.AMF41,20,20,140,1,2,false));
        check(same.a().getLast().ledger().bathJ()==0);
        check(same.a().getLast().ledger().equals(same.b().getLast().ledger()));
        try{new Plan(Sample.AMF,Sample.AMF41,20,18,140,1,2,false);throw new AssertionError();}
        catch(IllegalArgumentException ok){}
        System.out.println("PASS 768000 VIII prefix doubles, swapped arms, restart and isothermal control");
    }
}
