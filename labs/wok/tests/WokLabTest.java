package org.gastronomica;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.*;
import static org.gastronomica.WokRun.*;

/** Drive actual controls. The optional capture folder gets only the workbench surface. */
public final class WokLabTest {
    static WokLab lab;
    static Window window;
    static Path out;
    static void require(boolean ok,String failure){if(!ok) throw new AssertionError(failure);}
    static void edt(Runnable action) throws Exception {SwingUtilities.invokeAndWait(action);}
    static void settle() throws Exception {
        for(int i=0;i<3000;i++){
            boolean[] ready={false};
            edt(()->ready[0]=lab.settled());
            if(ready[0])return;
            Thread.sleep(5);
        }
        throw new AssertionError("Timed out waiting for solver");
    }
    static AbstractButton find(Container panel,String label) {
        for(var c:panel.getComponents()){
            if(c instanceof AbstractButton b && label.equals(c.getName()))return b;
            if(c instanceof Container child) {
                var found=find(child,label);
                if(found!=null)return found;
            }
        }
        return null;
    }
    static void click(String name) throws Exception {
        edt(()->{
            var b=find(lab,name);
            require(b!=null&&b.isEnabled(),"Unavailable control "+name);
            b.doClick(0);
        });
        settle();
    }
    static void layout(Container root){
        root.doLayout();
        for(var c:root.getComponents())if(c instanceof Container child)layout(child);
    }
    static void paint(String name) throws Exception {
        edt(()->{
            for(int i=0;i<3;i++)layout(lab);
            var image=new BufferedImage(lab.getWidth(),lab.getHeight(),BufferedImage.TYPE_INT_RGB);
            Graphics2D g=image.createGraphics();
            try{lab.printAll(g);}finally{g.dispose();}
            for(String key:new String[]{"Play","Reset","Contact","New session…","Steel °C","Toss · 3 s"}){
                var b=find(lab,key);
                var box=SwingUtilities.convertRectangle(b.getParent(),b.getBounds(),lab);
                require(box.width>0&&box.height>0&&lab.getBounds().contains(box),"Layout "+key);
            }
            if(out!=null)try {
                ImageIO.write(image,"png",out.resolve(name+".png").toFile());
            } catch(IOException ex){throw new RuntimeException(ex);}
        });
    }

    private static void runControls() throws Exception {
        settle();
        edt(()->require(!lab.map.s.loaded()&&lab.map.s.tick()==0,"empty start"));
        paint("empty");
        click("1800");click("+1 s");click("+1 s");
        edt(()->require(lab.map.s.stat("peakC")>180,"empty heating"));
        click("12 g");click("Add oil");
        click("+1 s");
        edt(()->require(Math.abs(lab.map.s.stat("oilG")-12)<1e-7,"oil inventory"));
        paint("before-insertion");
        click("Insert sample");
        click("Stir · 3 s");
        for(int k=0;k<38;k++) click("+1 frame");
        paint("stir");
        edt(()->{
            var c=lab.map;
            c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_CLICKED,0,0,c.x(9),c.y(9),1,false));
            require(c.id!=0,"probe selection");
            require(lab.map.s.remaining()==142&&!find(lab,"Toss · 3 s").isEnabled(),"atomic cycle");
        });
        click("+1 s");click("+1 s");click("+1 s");
        click("Toss · 3 s");
        boolean airborne=false;
        click("Contact");
        for(int k=0;k<60;k++){
            click("+1 frame");
            boolean[] hit={false};
            edt(()->hit[0]=lab.map.s.stat("air")>0);
            if(!airborne && hit[0]) {airborne=true;paint("first-separation");}
            if(k==27){click("Elevation");paint("toss");}
        }
        require(airborne,"no separation observed during the prescribed toss");
        click("+1 s");click("+1 s");
        int[] identity={0,0};
        edt(()-> {identity[0]=lab.map.id;identity[1]=lab.map.s.tick();});
        for(var mode:WokChart.Field.values()){
            click(mode.label);paint(mode.name());
        }
        edt(()->require(lab.map.id==identity[0]&&lab.map.s.tick()==identity[1],"presentation isolation"));
        click("Verify replay");
        edt(()->require(lab.statusText().contains("matched"),lab.statusText()));
        click("Reset");
        edt(()->require(!lab.map.s.loaded()&&lab.map.s.tick()==0,"reset"));
        if(window==null) {
            edt(()->lab.setSize(1020,590));
            paint("small");
        }
        edt(()->lab.reset(new Setup(false,false,140)));
        settle();
        click("Off");click("Insert sample");click("+1 s");
        edt(()->require(lab.map.s.stat("height")==0&&lab.map.s.stat("steelC")<140,"flat and cooling"));
        edt(()->find(lab,"Play").doClick(0));
        Thread.sleep(300);
        edt(()->find(lab,"Play").doClick(0));
        settle();
        edt(()->require(lab.map.s.tick()>60,"clock controls"));
        System.out.println("Wok controls, display bindings, probe, cycle, power, replay, launch and reset passed. Airborne observed: "+airborne);
    }

    public static void main(String[] args)throws Exception{
        if(args.length>0){out=Path.of(args[0]);Files.createDirectories(out);}
        edt(()->{
            if(GraphicsEnvironment.isHeadless()){
                lab=new WokLab();lab.setSize(1260,790);
            }else{
                window=WokLab.open(null);
                lab=(WokLab)((JDialog)window).getContentPane();
            }
        });
        try{runControls();}
        finally{edt(()->{lab.stop();if(window!=null)window.dispose();});}
    }
}
