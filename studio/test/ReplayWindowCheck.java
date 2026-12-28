package org.gastronomica.studio;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import javax.swing.*;

/** GUI acceptance using the real controls. Never opens a user's kitchens. */
public final class ReplayWindowCheck {
    static Studio app, watch;
    static ReplayPlayer player;
    static Path out;
    static volatile Throwable error;
    static <T> T query(Callable<T> c) throws Exception {
        FutureTask<T> task=new FutureTask<>(c);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
    static void ui(Runnable r) throws Exception {query(()->{r.run();return null;});}
    static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    static void waitFor(BooleanSupplier test) throws Exception{
        long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(45);
        while(!query(test::getAsBoolean)){
            if(error!=null)throw new AssertionError(error);
            if(System.nanoTime()>limit)throw new AssertionError("Timeout at "+query(()->watch.alert.getText()));
            Thread.sleep(12);
        }
    }
    static void click(AbstractButton b){
        check(b.isEnabled()&&b.isShowing()&&b.getWidth()>0,"Missing "+b.getText());b.doClick(0);
    }
    static void shot(Studio studio,String name)throws Exception{
        var image=query(()->{
            var f=studio.frame.getRootPane();
            var b=new BufferedImage(f.getWidth(),f.getHeight(),BufferedImage.TYPE_INT_RGB);
            var g=b.createGraphics();f.printAll(g);g.dispose();return b;
        });
        ImageIO.write(image,"png",out.resolve(name+".png").toFile());
    }
    static void enter()throws Exception{
        ui(()->{click(app.replay);watch=app.watching;player=watch.viewer;});
        waitFor(()->!player.pending);
        check(query(()->watch.frame.isShowing()&&!app.frame.isVisible()),"Editor parking");
    }
    static void seek(int s)throws Exception{
        ui(()->player.slider.setValue(s));
        waitFor(()->!player.pending&&watch.session.seconds()==s);
    }
    static void same(Path expected)throws Exception{
        query(()->{watch.session.save(out.resolve("shown.gstudio"));return true;});
        check(Files.mismatch(expected,out.resolve("shown.gstudio"))==-1,"Different from "+expected);
    }
    static void checkCream(Path src)throws Exception{
        var original=src.resolve("Return/Cream.gstudio");
        query(()->{app.open(original);return true;});
        var originalSession=query(()->app.session);
        shot(app,"Editor");
        enter();
        check(query(()->player.playing),"autoplay");
        ui(()->click(player.play));
        check(query(()->!player.playing&&!watch.running),"viewer clock isolation");
        ui(()->{
            try{watch.change(()->watch.session.advance(1),"test");throw new AssertionError("write in replay");}
            catch(IllegalStateException expected){}
            check(!watch.add.isShowing()&&!watch.lens.house.spatula.isShowing(),"mutable tools");
            player.rates.setSelectedIndex(1);
        });
        seek(50);
        ui(()->click(player.play));
        waitFor(()->watch.replayStroke()!=null&&watch.replayStroke().phase()>.26);
        ui(()->click(player.play));
        double at=query(()->watch.replayStroke().phase());
        Thread.sleep(160);
        check(query(()->watch.replayStroke().phase()==at),"motion while paused");
        shot(watch,"Blade");
        ui(()->{click(watch.lens.house.top);click(watch.lens.house.mesh);});
        shot(watch,"Overhead");
        ui(()->{click(watch.lens.house.mesh);click(player.next);});
        waitFor(()->!player.pending);same(src.resolve("Admission/Dosed.gstudio"));
        ui(()->click(player.previous));waitFor(()->!player.pending&&watch.session.seconds()==50);
        ui(()->click(player.next));waitFor(()->!player.pending);same(src.resolve("Admission/Dosed.gstudio"));
        ui(()->click(watch.lens.house.detail));
        shot(watch,"Inspector");
        ui(()->{
            click(watch.lens.house.home);
            click(watch.lens.house.reset);
            player.actions.setSelectedIndex(4);
        });
        waitFor(()->!player.pending);
        same(src.resolve("Admission/Fork.gstudio"));
        shot(watch,"Before");
        ui(()->click(player.after));waitFor(()->!player.pending);
        same(src.resolve("Admission/Dosed.gstudio"));
        ui(()->{
            var menu=watch.lens.house.graphics;
            int saved=menu.getSelectedIndex();
            for(int i=0;i<menu.getItemCount();i++)menu.setSelectedIndex(i);
            menu.setSelectedIndex(saved);
        });
        same(src.resolve("Admission/Dosed.gstudio"));
        ui(()->{player.slider.setValue(91);player.slider.setValue(12);player.slider.setValue(52);});
        waitFor(()->!player.pending);
        same(src.resolve("Return/Swept.gstudio"));
        ui(()->{player.rates.setSelectedIndex(5);click(player.restart);});
        waitFor(()->!player.pending&&watch.session.seconds()<5);
        waitFor(()->!player.playing&&!player.pending&&watch.session.seconds()==100);
        same(original);
        check(query(()->watch.alert.getText().contains("byte for byte")),"completion verification");
        shot(watch,"Verified");
        ui(()->click(player.back));
        check(query(()->app.session==originalSession&&app.frame.isShowing()&&!app.dirty&&app.saved.equals(original)&&!app.running),"return identity");
        System.out.println("PASS replay, pause, restart, slider, ±1, camera, inspector, before and after, complete, original");
        ui(()->{app.pan.setText("147");click(app.panApply);});
        var unsaved=query(()->app.session.reference());
        enter();
        ui(()->player.actions.setSelectedIndex(4));
        waitFor(()->!player.pending);
        same(src.resolve("Admission/Fork.gstudio"));
        ui(()->click(player.branch));
        Studio edit=player.branched;
        check(query(()->edit.frame.isShowing()&&edit.saved==null&&edit.dirty&&edit.session.seconds()==51&&!edit.session.hasPour()),"branch");
        query(()->{
            check(edit.protectedPath.equals(original),"wrong protected path");
            var alias=out.resolve("Source-copy.gstudio");
            Files.copy(original,alias);
            edit.protectedPath=alias;
            try { edit.save(alias);throw new AssertionError("overwrote source"); }
            catch(java.io.IOException expected){check(expected.getMessage().contains("original kitchen"),"wrong refusal");}
            check(Files.mismatch(alias,original)==-1,"changed protected file");
            edit.protectedPath=original;
            edit.save(out.resolve("Branch.gstudio"));
            return 0;
        });
        check(Files.mismatch(out.resolve("Branch.gstudio"),src.resolve("Admission/Fork.gstudio"))==-1,"branch checkpoint");
        ui(()->{click(edit.add);click(edit.step);edit.shutdown();});
        ui(()->{
            check(app.dirty&&app.saved.equals(original)&&app.session==originalSession&&app.frame.isShowing(),"dirty owner");
            unsaved.check(app.session);
        });
        System.out.println("PASS independent editable branch, original dirty state, checkpoint, save path and identity retained");
    }
    static void bulk()throws Exception{
        ui(()->{
            app.setSession(new Session(),null);
            check(!app.replay.isEnabled(),"empty");
            app.lens.house.pick(2);click(app.add);click(app.lens.house.inspect);click(app.stir);
            click(app.step);click(app.step);click(app.stir);app.destination.setSelectedIndex(3);click(app.move);
            app.pan.setText("130");click(app.panApply);click(app.step);
        });
        var ref=query(()->app.session.reference());
        enter();
        check(query(()->watch.session.stirring(2)),"bulk treatment");
        long start=System.nanoTime();
        waitFor(()->!player.playing&&!player.pending&&watch.session.seconds()==3);
        double seconds=(System.nanoTime()-start)*1e-9;
        check(seconds>2.5&&seconds<5,"1x time "+seconds);
        ui(()->{
            ref.check(watch.session);click(player.back);
            app.session.extend();app.revision++;app.refresh();
            check(!app.replay.isEnabled(),"Extended available");
            try{app.watch();throw new AssertionError("Extended viewer");}catch(IllegalStateException expected){}
        });
        System.out.println("PASS UI stir, transfer, heating, Extended refusal. 3 s at 1× observed "+seconds+" wall seconds");
    }
    public static void main(String[] args)throws Exception{
        Thread.setDefaultUncaughtExceptionHandler((t,e)->{error=e;e.printStackTrace();});
        try{
            out=Files.createDirectory(Path.of(args[0]));
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            ui(()->{app=new Studio();app.show();});
            System.out.println(NativeView.DEVICE);
            checkCream(Path.of(args[1]));bulk();
            if(error!=null)throw new AssertionError(error);
            System.out.println("PASS desktop controls");
        }catch(Throwable ex){ex.printStackTrace();System.exit(1);}
        finally{if(app!=null)ui(app::shutdown);}
        System.exit(0);
    }
}
