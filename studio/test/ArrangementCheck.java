package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Local Mac only. Exercises live windows via the EDT. No OS input, screenshots of other apps or personal files. */
public final class ArrangementCheck {
    private static volatile Throwable error;
    private static Path out;
    private static Studio kitchen;
    private static Session original;
    private static Session.Reference snapshot;
    private static Arrangement window;
    private static final String CREAM="524638025f723dc163dbeae3608854941259779a9981f19f69655a347ac2f831";
    private static final String LATER="497d8c78f5a3773f58744e5e09debc162f51795f899530eb05db977666bfd723";
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static <T>T query(Callable<T> c)throws Exception {
        var task=new FutureTask<>(c);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
    private static void ui(Runnable r)throws Exception {query(()->{r.run();return null;});}
    @SuppressWarnings("unchecked")
    private static List<Studio> editors()throws Exception {
        var field=Studio.class.getDeclaredField("editors");
        field.setAccessible(true);
        return List.copyOf((Set<Studio>)field.get(null));
    }
    private static void until(BooleanSupplier test)throws Exception {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(40);
        while(!query(test::getAsBoolean)){
            if(error!=null)throw new AssertionError(error);
            if(System.nanoTime()>end)throw new AssertionError(query(()->"Timeout "+window.status.getText()+" sim "+window.t+" show "+window.show));
            Thread.sleep(14);
        }
    }
    private static void click(AbstractButton control){
        check(control.isEnabled()&&control.isShowing()&&control.getWidth()>0,"Unavailable "+control.getText());
        control.doClick(0);
    }
    private static AbstractButton button(Container p,String text){
        for(Component c:p.getComponents()){
            if(c instanceof AbstractButton b&&text.equals(b.getText()))return b;
            if(c instanceof Container q){var child=button(q,text);if(child!=null)return child;}
        }
        return null;
    }
    private static void shot(String name)throws Exception {
        var image=query(()->{
            var f=window.frame.getRootPane();
            var pic=new BufferedImage(f.getWidth(),f.getHeight(),BufferedImage.TYPE_INT_RGB);
            var pen=pic.createGraphics();try{f.printAll(pen);}finally{pen.dispose();}
            var field=Director.class.getDeclaredField("failure");field.setAccessible(true);
            check(field.get(window.monitor)==null,"Monitor failure "+field.get(window.monitor));
            return pic;
        });
        check(ImageIO.write(image,"png",out.resolve(name+".png").toFile()),"PNG writer");
        System.out.println(name+" "+image.getWidth()+"x"+image.getHeight());
    }
    private static void ready()throws Exception {
        until(()->{
            var w=window;
            check(!w.conflict,"Unexpected "+w.status.getText());
            if(w.restoring||w.waiting||w.a==null||w.stateA==null)return false;
            check(w.a.matches(w.project.a())&&w.stateA.seconds()==(int)w.t,"Wrong A");
            if(w.b!=null){
                check(w.b.matches(w.project.comparison()),"Wrong B");
                if(w.monitor.paired()&&w.t<=w.b.duration())check(w.stateB!=null&&w.stateB.seconds()==(int)w.t,"Out of sync B");
            }
            check(w.branch.isEnabled()&&w.play.isEnabled(),"Controls after settle");
            return true;
        });
    }
    private static void blocked(Arrangement w){
        check(w.a==null&&w.b==null&&w.stateA==null&&w.stateB==null,"Stale results visible");
        check(!(w.branch.isEnabled()||w.play.isEnabled()||w.save.isEnabled()||w.export.isEnabled()||w.strip.isEnabled()),"Unverified controls");
    }
    private static void unchanged(){
        check(kitchen.session==original&&kitchen.dirty&&kitchen.saved==null&&!kitchen.running,"Dirty original overwritten");
        snapshot.check(original);
    }
    private static void fromKitchen()throws Exception {
        original=Session.replay(Path.of("studio/examples/Cream.tsv"));snapshot=original.reference();
        ui(()->{
            kitchen=new Studio();kitchen.show();kitchen.setSession(original,null);unchanged();
            click(kitchen.arrange);window=Arrangement.windows.iterator().next();
            check(window.restoring,"No validation");blocked(window);
            try{window.edit(window.project.a(),1,0);throw new AssertionError("Outstanding import editable");}
            catch(IllegalStateException expected){check(expected.getMessage().contains("verify"),"Import guard");}
        });
        ready();var w=window;
        ui(()->{
            check(w.a.digest().equals(CREAM),w.a.digest());snapshot.check(w.a.at(100));
            w.seek(91);w.seek(5);w.seek(78);w.seek(51);
            check(w.waiting&&w.stateA==null&&!w.branch.isEnabled(),"Stale during seek");
        });
        ready();
        query(()->{
            check(w.t==51&&w.stateA.hasPour(),"Superseded seek");
            var fork=w.stateA.reference();click(w.branch);
            var copy=editors().stream().filter(s->s!=kitchen).findFirst().orElseThrow();
            check(copy.dirty&&copy.saved==null&&copy.session!=w.stateA,"Branch not independent");
            fork.check(copy.session);click(copy.step);
            check(copy.session.seconds()==52,"Branch +1");
            fork.check(w.stateA);unchanged();copy.shutdown();
            return null;
        });
        System.out.println("PASS unsaved Full import, pending verification, superseded seeks, branching, independent +1 s");
        ui(()->{
            var score=w.project.a();int id=score.nextId();
            w.edit(score.put(new Score.Cue(id,51,"heat",List.of("Pan","140"),true,false)),id,51);
            blocked(w);
        });
        until(()->w.conflict);
        ui(()->{
            blocked(w);check(w.status.getText().contains("Sweep"),w.status.getText());
            System.out.println("Expected "+w.status.getText());
        });
        shot("Conflict");
        ui(()->click(w.backward));ready();
        ui(()->{check(w.a.digest().equals(CREAM),"Undo conflict");click(w.forward);blocked(w);});
        until(()->w.conflict);
        ui(()->{blocked(w);click(w.backward);});ready();
        ui(()->{
            int pour=w.project.a().lane("pour").getFirst().id();
            w.move(pour,58);w.move(pour,66);w.move(pour,62);blocked(w);
        });
        ready();
        ui(()->{
            check(w.a.digest().equals(LATER),"Consecutive edits "+w.a.digest());
            unchanged();w.shutdown();
        });
        System.out.println("PASS conflict invalidation, undo/redo, supersession during recompute");
    }
    private static void loop(Arrangement w)throws Exception {
        ui(()->{w.range(50,53,true);if(w.showMode)click(w.domain);w.speed.setSelectedIndex(4);w.seek(50);});
        ready();
        var refs=query(()->List.of(w.a.at(50).reference(),w.a.at(51).reference(),w.a.at(52).reference()));
        ui(()->click(w.play));
        int[] cycles={0},last={50};
        until(()->{
            int now=(int)w.t;
            check(now>=50&&now<53&&w.playing&&w.looping,"Loop escaped "+w.t);
            check(w.stateA!=null&&w.stateA.seconds()==now&&w.stateB.seconds()==now,"Torn playback");
            if(now!=last[0]){
                refs.get(now-50).check(w.stateA);
                if(now<last[0])cycles[0]++;
                last[0]=now;
            }
            return cycles[0]>=3;
        });
        ui(()->{click(w.play);w.range(0,100,false);check(!w.playing,"Did not pause");});
        ready();
        ui(()->{click(w.domain);w.present(w.clock.show(51)+1.2);});
        ready();
        ui(()->{
            check(w.t==51,"Presentation hold advanced the simulation");
            refs.get(1).check(w.stateA);
            check(!w.stateA.hasPour()&&w.stateB.hasPour(),"Comparison intervention timing");
            click(w.desk.numbers);
        });
        System.out.println("PASS three live [50,53) loops at 4×, state comparison at crossed ticks, 51 s show hold");
    }
    private static void comparison()throws Exception {
        window=query(()->new Arrangement(DcwDemo.build(original),null,null,null));var w=window;ready();
        ui(()->{click(w.solo);w.seek(51);});
        ready();
        ui(()->{
            check(w.a.digest().equals(LATER)&&w.b.digest().equals(CREAM),"A/B digest");
            check(!w.stateA.hasPour()&&w.stateB.hasPour(),"Expected cream only in B");
            w.desk.when.setText("51");click(w.desk.update);blocked(w);
        });
        ready();
        ui(()->{
            check(w.a.digest().equals(w.b.digest())&&w.stateA.hasPour()&&w.stateB.hasPour(),"Aligned cream");
            w.stateA.reference().check(w.stateB);click(w.backward);
        });
        ready();loop(w);shot("Comparison");
        ui(()->{
            check(w.desk.report.getText().contains("51 s"),"Readout");
            click(w.desk.properties);click(w.solo);w.seek(61);
        });
        ready();
        ui(()->{
            var s=w.monitor.pose();
            long at=System.currentTimeMillis();
            w.monitor.dispatchEvent(new MouseEvent(w.monitor,MouseEvent.MOUSE_PRESSED,at,0,70,80,1,false,MouseEvent.BUTTON1));
            w.monitor.dispatchEvent(new MouseEvent(w.monitor,MouseEvent.MOUSE_DRAGGED,at+1,MouseEvent.BUTTON1_DOWN_MASK,140,130,0,false));
            check(!w.monitor.pose().equals(s)&&w.monitor.manual!=null,"No orbit");
            click(button(w.stage,"Key pose"));
        });
        ready();
        ui(()->{
            check(w.project.a().get(w.selected).op().equals("camera")&&w.monitor.manual==null,"Capture");
            check(w.a.digest().equals(LATER)&&w.b.digest().equals(CREAM),"Camera affected simulation");
            w.frame.setSize(1180,752);w.frame.validate();
        });
        shot("Camera");
        var file=out.resolve("comparison.dcw");
        var p=query(()->{
            w.saveTo(file);check(w.saved.equals(w.project),"Not saved");w.shutdown();unchanged();return w.project;
        });
        query(()->{Arrangement.open(file);window=Arrangement.windows.iterator().next();blocked(window);return null;});
        ready();
        ui(()->{
            check(window.project.equals(p)&&window.a.digest().equals(LATER)&&window.b.digest().equals(CREAM),"Reopen");
            window.seek(61);
        });
        ready();
        ui(()->{
            check(window.monitor.pose().equals(new ShowClock(p.a()).camera(window.clock.show(61))),"Reopened camera");
            window.shutdown();
            window=new Arrangement(p,null,new DcwFile.Opened(p,"0".repeat(64),CREAM),null);
        });
        until(()->window.conflict);
        ui(()->{
            blocked(window);check(window.restoring&&window.status.getText().contains("checksum"),window.status.getText());
            try{window.edit(p.a(),1,0);throw new AssertionError("Failed import editable");}
            catch(IllegalStateException expected){check(expected.getMessage().contains("verify"),"Failure guard");}
            unchanged();
        });
        System.out.println("PASS inspector 62→51 s, undo, monitor orbit, capture, save/reopen and failed import guard");
    }
    private static void tin()throws Exception {
        window=query(()->{
            window.shutdown();
            var a=DcwExamples.tin().a();
            var b=new Score(a.duration(),false,List.of());
            return new Arrangement(new DcwFile.Project(a,b),null,null,null);
        });
        ready();
        var w=window;
        ui(()->{
            check(w.a.traces().size()==13&&w.b.traces().size()==9,"Optional channels");
            w.present(w.clock.show(100)+3.5);
        });
        ready();
        ui(()->{
            click(w.desk.numbers);
            var text=w.desk.report.getText();
            check(text.contains("Tin depth")&&text.contains("Tin top")&&text.contains("Tin base"),"Missing measurements "+text);
            w.desk.report.setCaretPosition(text.length());
            check(w.t==100&&w.stateA.slab().layers().getFirst().c()==w.a.traces().get(9).at(100),"Tin readout");
            System.out.println("PASS 100 s tin base, top, mass, depth (B has no tin) "+w.a.digest());
        });
        shot("Tin");
        var before=query(()->w.stateA.reference());
        var run=query(()->w.a);
        var clock=query(()->w.clock);
        ui(()->{
            var ruler=w.strip;
            double scale=(ruler.getWidth()-78)/clock.length;
            int start=65+(int)Math.round((clock.show(100)+3.0)*scale);
            int end=65+(int)Math.round((clock.show(100)+3.7)*scale);
            long now=System.currentTimeMillis();
            ruler.dispatchEvent(new MouseEvent(ruler,MouseEvent.MOUSE_PRESSED,now,0,start,30,1,false,MouseEvent.BUTTON1));
            ruler.dispatchEvent(new MouseEvent(ruler,MouseEvent.MOUSE_DRAGGED,now+1,MouseEvent.BUTTON1_DOWN_MASK,end,30,0,false));
            ruler.dispatchEvent(new MouseEvent(ruler,MouseEvent.MOUSE_RELEASED,now+2,0,end,30,1,false,MouseEvent.BUTTON1));
        });
        ready();
        ui(()->{
            check(w.t==100&&Math.abs(w.show-clock.show(100)-3.7)<.03,"Wrong position after drag "+w.show);
            check(w.project.a().get(w.selected).op().equals("view")&&w.a==run,"View drag changed physical inputs");
            check(clock.camera(w.show).equals(w.monitor.pose()),"View drag changed camera");
            before.check(w.stateA);
            System.out.println("PASS view-key drag during 100 s hold, same state and camera at show "+w.show+" s");
            unchanged();w.shutdown();
        });
    }
    public static void main(String[] args)throws Exception{
        int exit=0;
        Thread.setDefaultUncaughtExceptionHandler((t,e)->{error=e;e.printStackTrace();});
        try{
            out=Files.createDirectory(Path.of(args[0]));
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            System.out.println(NativeView.DEVICE);check(NativeView.READY,"Metal required for this desktop check");
            fromKitchen();comparison();tin();
            if(error!=null)throw new AssertionError(error);
        }catch(Throwable e){e.printStackTrace();exit=1;}
        finally{
            try{query(()->{
                for(var w:List.copyOf(Arrangement.windows))w.shutdown();
                for(var e:editors())e.shutdown();
                for(var f:Frame.getFrames())if(f.isDisplayable())f.dispose();
                return null;
            });}
            catch(Throwable e){e.printStackTrace();exit=1;}
        }
        System.exit(error==null?exit:1);
    }
}
