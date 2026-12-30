package org.gastronomica.research;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.FutureTask;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.swing.*;
import org.gastronomica.research.Hob.Plan;
import org.gastronomica.research.Hob.Record;

/** Exercises mounted Swing components on the event thread, without native windows or input devices. */
public final class HobDeskTest {
    private HobDeskTest(){}
    static HobLab app;
    static Path out;
    static void check(boolean ok,String problem){if(!ok)throw new AssertionError(problem);}
    static <T> T read(Supplier<T> supplier)throws Exception{
        FutureTask<T> f=new FutureTask<>(supplier::get);SwingUtilities.invokeAndWait(f);return f.get();
    }
    static void edt(Runnable r)throws Exception{SwingUtilities.invokeAndWait(r);}
    static void awaitReady()throws Exception{
        long deadline=System.nanoTime()+180_000_000_000L;
        while(!read(()->app.task==null && app.view.painter==null && !app.view.dirty)){
            check(System.nanoTime()<deadline,"UI worker timeout");Thread.sleep(20);
        }
    }
    static void ready()throws Exception{
        awaitReady();
        edt(()->check(app.current!=null&&!app.status.getForeground().equals(HobLab.ERROR),app.status.getText()));
    }
    static JButton find(Container c,String title){
        for(Component child:c.getComponents()){
            if(child instanceof JButton b&&b.getText().equals(title))return b;
            if(child instanceof Container nested){
                JButton b=find(nested,title);if(b!=null)return b;
            }
        }
        return null;
    }
    static void press(String title){
        JButton b=find(app,title);check(b!=null&&b.isEnabled(),"Missing control "+title);b.doClick(0);
    }
    static void layout(Container c){
        c.doLayout();for(Component child:c.getComponents())if(child instanceof Container box)layout(box);
    }
    static void resize(int w,int h){
        app.setSize(w,h);layout(app);app.view.request();
    }
    static void output(String filename)throws Exception{
        ready();
        var image=read(()->{
            layout(app);
            BufferedImage shot=new BufferedImage(app.getWidth(),app.getHeight(),BufferedImage.TYPE_INT_RGB);
            Graphics g=shot.createGraphics();
            try{app.printAll(g);}finally{g.dispose();}
            return shot;
        });
        ImageIO.write(image,"png",out.resolve(filename).toFile());
    }
    static void roundtrip(String op,String suffix)throws Exception{
        Path file=out.resolve(suffix);
        edt(()->app.dispatch(op,file));ready();check(Files.size(file)>0,"Empty export "+op);
    }
    static void click(int low,int high,String expected){
        var v=app.view;var s=v.left;var m=s.model();
        int w=s.image().getWidth(),h=s.image().getHeight();
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int id=m.pick(x,y);if(id<low||id>=high)continue;
            v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_CLICKED,0,0,x,y,1,false));
            check(app.detail.getText().startsWith(expected),"Probe "+expected+" got "+app.detail.getText());return;
        }
        throw new AssertionError("Location unavailable in viewport "+expected);
    }
    static void run()throws Exception{
        edt(()->{
            HobLab.earlier=()->{};
            app=new HobLab(()->{});resize(1300,800);
        });
        ready();
        edt(()->{
            check("Direct".equals(app.title),"Opening preset");
            app.previous=Record.run(Hob.example("Column"));
            app.compare.setEnabled(true);app.compare.setSelected(true);app.updateFields();
            check(!app.fields[HobView.Field.Transition.ordinal()].isEnabled(),"Different transition meanings");
            app.previous=null;app.compare.setSelected(false);app.compare.setEnabled(false);app.updateFields();
            String initial=app.status.getText();
            app.tell("<html>Plain text</html>",HobLab.MUTED);
            check(app.status.getClientProperty("html")==null,"Interpreted caption markup");
            app.tell(initial,HobLab.MINT);
            app.time.setValue(266);press("Close");
        });
        output("direct.png");
        edt(()->press("Liquid"));
        output("liquid.png");
        edt(()->{
            var state=app.view.left.s();
            var body=state.rig.body();
            var label=HobView.key(HobView.Field.Liquid,state);
            check(label.equals("Cell liquid mass fraction   0 – 20%") && app.view.left.field()==HobView.Field.Liquid,
                  "Local fraction legend");
            var phase=body.phase();
            var taken=body.withdrawal();
            double min=1,max=0;
            for(int i=0;i<phase.length;i++){
                // Independent mass ratio from phase and withdrawal in this 20% active material.
                double ratio=.2*(phase[i]-taken[i])/(1-.2*taken[i]);
                min=Math.min(min,ratio);max=Math.max(max,ratio);
                String reading=HobView.probe(state,HobView.SPEC+i,HobView.Field.Liquid);
                check(reading.contains(HobLab.fmt("liquid %.5f %%",100*ratio)),"Local fraction at "+i);
            }
            check(max-min>1e-3,"Need a nonuniform field to distinguish local and whole-body fractions");
            System.out.println(HobLab.fmt("Local liquid fractions %.5f to %.5f %% at %d s",100*min,100*max,state.tick));
            resize(1024,768);
        });
        output("liquid-compact.png");
        edt(()->{resize(1300,800);press("Culinary");});
        ready();
        edt(()->{
            click(HobView.SPEC,Integer.MAX_VALUE,"Element");
            click(HobView.FILM,HobView.SPEC,"Deposit");
            press("Section");press("Temperature");
        });
        output("section.png");
        edt(()->{
            press("Below");press("Above");press("Low");press("Home");
            var v=app.view;
            var initial=app.camera;
            Object right=v.getInputMap().get(KeyStroke.getKeyStroke("RIGHT"));
            v.getActionMap().get(right).actionPerformed(new ActionEvent(v,1,"RIGHT"));
            check(initial.yaw()!=app.camera.yaw(),"Keyboard orbit");
            v.dispatchEvent(new MouseWheelEvent(v,MouseEvent.MOUSE_WHEEL,0,0,20,20,0,false,MouseWheelEvent.WHEEL_UNIT_SCROLL,1,1));
            check(app.camera.distance()>initial.distance(),"Wheel zoom");
            v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,0,0,40,40,1,false));
            v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_DRAGGED,0,InputEvent.SHIFT_DOWN_MASK,70,80,1,false));
            check(app.camera.cx()!=initial.cx(),"Pan");
            press("Home");press("Rewind");app.speed.setSelectedItem("60×");press("Play");
            check(app.clock.isRunning(),"Playback");
        });
        Thread.sleep(180);
        edt(()->{
            press("Pause");check(app.time.getValue()>0,"Timer did not advance");
            press("Rewind");check(app.time.getValue()==0,"Rewind");
            app.trial.setSelectedItem("Reverse");press("Run");
        });
        ready();
        edt(()->{
            check(!app.fields[HobView.Field.Transition.ordinal()].isEnabled(),"Transition control in oil");
            click(1,HobView.WALL,"Ring");press("Viscosity");app.time.setValue(8);
            for(String name:Hob.TRIALS){
                var original=Hob.example(name);
                check(new HobLab.Editor(original).plan().equals(original),"Structured editor lost "+name);
            }
            HobLab.Editor e=new HobLab.Editor(app.current.p);
            e.oil.setSelectedItem("Canola");e.parameters[7].setText("1.2");
            e.drives.setValueAt("55.0",0,1);e.drives.setValueAt("1.25",0,3);
            Plan p=e.plan();
            check(p.ml()==1.2 && p.a()==42.49 && p.at(0).watts()==55 && p.at(0).tilt()==1.25,"Editing");
            e.drives.setValueAt("9",0,3);
            try{e.plan();throw new AssertionError("Excessive tilt accepted");}catch(IllegalArgumentException expected){}
            app.calculate(p,0,false,"Edited");
        });
        ready();
        var parent=read(()->app.current);
        byte[] digest=parent.digest();
        edt(()->{
            app.time.setValue(25);
            app.calculate(parent.p.fork(25,0,false,-1.25),25,true,"Branch 25 s");
        });
        ready();
        var child=read(()->app.current);
        check(Arrays.equals(child.digest(),Record.run(child.p).digest()),"Fork does not match fresh calculation");
        check(!Arrays.equals(child.digest(),digest)&&Arrays.equals(parent.digest(),digest),"Parent preservation or divergence");
        edt(()->{
            check(app.paired()&&app.view.right!=null&&app.previous==parent,"Paired records");
            check(app.time.getValue()==25,"Branch time");
            app.time.setValue(56);press("Depth");press("Above");resize(1080,690);
        });
        output("pair.png");
        edt(()->{
            click(HobView.FILM,HobView.SPEC,"Oil");
            app.compare.doClick(0);resize(1320,830);
            app.preview("0 0 -8 32 450 0 0 3 0 Culinary Begin\n300 40 0 12 120 0 0 8 1 Temperature Inspect\n");
            app.pose(150);check(app.time.getValue()==20,"Keyframe time");app.stop();
        });
        roundtrip("Save shot","edit.mshot");roundtrip("Inputs","edit.hob");
        roundtrip("CSV","edit.csv");roundtrip("Save","edit.pan");
        check(Files.readAllLines(out.resolve("edit.csv")).size()==child.last()+2,"Export row count");
        edt(()->app.dispatch("Open",out.resolve("edit.hob")));ready();
        check(Arrays.equals(read(()->app.current.digest()),child.digest()),"Plan reproduction");
        edt(()->app.dispatch("Open",out.resolve("edit.pan")));ready();
        var accepted=read(()->app.current);
        check(Arrays.equals(accepted.digest(),child.digest()),"Replay");
        byte[] broken=Files.readAllBytes(out.resolve("edit.pan"));broken[broken.length-1]^=1;
        Files.write(out.resolve("invalid.pan"),broken);
        edt(()->app.dispatch("Open",out.resolve("invalid.pan")));awaitReady();
        edt(()->{
            check(app.current==accepted&&app.status.getForeground().equals(HobLab.ERROR),"Damaged record replaced history");
            app.trial.setSelectedItem("Direct");press("Run");press("Cancel");
            check(app.task==null&&app.current==accepted,"Cancellation replaced history");
            app.trial.setSelectedItem("Column");press("Run");
        });
        ready();
        edt(()->{
            check(app.previous==accepted,"Retained history");
            check(!app.fields[HobView.Field.Depth.ordinal()].isEnabled(),"Depth control for column");
            press("Transition");press("Section");app.time.setValue(143);
        });
        output("disk.png");
        edt(()->click(HobView.SPEC,Integer.MAX_VALUE,"Layer"));
    }
    public static void main(String[] args)throws Exception{
        check(args.length==1,"Supply one new output directory");
        var many=Hob.parse("HOB1 EMPTY 10000 2 1 38 12 1.6 46.29 27.18 18.07 200 105 1\n1 24 Ring 0");
        check(HobView.probe(new Hob.State(many),10000).startsWith("Ring 10000 "),"Ring aliased wall");
        var warm=Hob.parse("HOB1 COLUMN 64 16 20 38 25.1 1.6 46.29 27.18 18.07 200 105 1\n5 24 Ring 0");
        var reference=Record.run(warm);
        for(int t=0;t<5;t++)
            check(Arrays.equals(reference.digest(),Record.run(warm,reference,t,5,i->{}).digest()),"Fractional restart "+t);
        out=Files.createDirectory(Path.of(args[0]));
        try{run();System.out.println("PASS Swing component qualification. Native dialogs, keyboard devices and packaging require separate checks.");}
        finally{edt(()->{if(app!=null)app.shutdown();});}
    }
}
