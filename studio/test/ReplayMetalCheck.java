package org.gastronomica.studio;

import java.awt.image.DataBufferInt;
import java.util.Arrays;
import javax.swing.SwingUtilities;
import org.gastronomica.Observation;

/** Same projected camera after the process-wide backend draws a different window. */
public final class ReplayMetalCheck {
    private static int[] image(NativeView v,Session s,boolean upload,double yaw) {
        var o=new Observation[5];
        for(int i=0;i<5;i++)o[i]=s.at(i);
        var b=v.render(580,410,yaw,.91,1,0,0,3,2,o,null,
                new int[]{20,20,20,145,20,20},upload);
        return ((DataBufferInt)b.getRaster().getDataBuffer()).getData().clone();
    }
    public static void main(String[] args)throws Exception{
        if(!NativeView.READY)throw new AssertionError(NativeView.DEVICE);
        SwingUtilities.invokeAndWait(()->{
            var a=new NativeView();var b=new NativeView();
            var s=new Session();s.add(3,"egg",100,20);
            for(String batch:new String[]{"empty","water","egg"}){
                var t=new Session();
                if(!batch.equals("empty"))t.add(3,batch,45,20);
                var expected=image(a,s,true,.12);
                image(a,s,false,.44);
                var other=image(b,t,true,.12);
                if(Arrays.equals(expected,other))throw new AssertionError("indistinct preparations");
                if(!Arrays.equals(expected,image(a,s,false,.12)))throw new AssertionError("wrong first view");
                if(!Arrays.equals(other,image(b,t,false,.12)))throw new AssertionError("wrong second view");
            }
        });
        System.out.println("PASS Metal camera-only draws across alternating windows, "+NativeView.DEVICE);
    }
}
