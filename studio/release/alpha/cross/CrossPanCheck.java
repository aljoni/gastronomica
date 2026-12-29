package org.gastronomica.research;

import java.awt.*;
import java.util.HexFormat;
import java.util.concurrent.*;
import javax.swing.*;
import org.gastronomica.studio.Studio;

/** Native target integration only. This is compiled outside the shipped JARs. */
public final class CrossPanCheck {
    static final String DIRECT="fe09117fa4752080eee5ed9994091513a5025f51aeeef852b4b6e004eb87cab8";
    static void require(boolean test,String reason) { if(!test)throw new AssertionError(reason); }
    static boolean inspect(int stage){
        for(Window w:Window.getWindows()){
            if(!(w instanceof JFrame outer) || !outer.isShowing() || !(outer.getContentPane() instanceof HobLab lab))continue;
            if(lab.task!=null || lab.view.painter!=null || lab.view.dirty || lab.current==null || lab.view.left==null)continue;
            require(lab.current.last()==360 && HexFormat.of().formatHex(lab.current.digest()).equals(DIRECT),"Direct history changed");
            if(stage==0){
                lab.time.setValue(180);
                lab.room.setSelectedItem("Detail");
            } else if(stage==1){
                require(lab.view.left.s().tick==180 && !lab.view.left.model().inRoom(),"Expected isolated pan");
                lab.room.setSelectedItem("Kitchen");
            } else {
                require(lab.view.left.s().tick==180 && lab.view.left.model().inRoom(),"Expected Kitchen");
                require("Software".equals(lab.view.left.model().device()),"Expected software renderer");
                System.out.println("PASS visible Studio pan, Direct, seek, Detail and software Kitchen");
                HobLab.close();
            }
            return true;
        }
        return false;
    }
    public static void main(String[] args)throws Exception {
        require(!GraphicsEnvironment.isHeadless(),"Need interactive desktop");
        Thread.setDefaultUncaughtExceptionHandler((thread,e)->{e.printStackTrace();System.exit(1);});
        Studio.main(new String[]{"--hob"});
        long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(140);
        for(int i=0;i<3;){
            require(System.nanoTime()<until,"Timed out at stage "+i);
            int step=i;
            var check=new FutureTask<>(()->inspect(step));
            SwingUtilities.invokeAndWait(check);
            if(check.get())i++;
            Thread.sleep(150);
        }
        System.exit(0);
    }
}
