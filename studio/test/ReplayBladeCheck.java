package org.gastronomica.studio;

import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import static java.lang.Math.*;
import org.gastronomica.studio.ReplayBlade.Stroke;

/** Pose and rendering checks with no running kitchen, timer or display device. */
public final class ReplayBladeCheck {
    private static void check(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    private static int[] draw(double phase,boolean flow){
        var image=new BufferedImage(300,400,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();
        ReplayBlade.plan(g,new Stroke(-70,-12,69,20,phase),flow,150,156,1.,275);
        g.dispose();
        return image.getRGB(0,0,300,400,null,0,300);
    }
    public static void main(String[] args){
        for(int k=0;k<32;k++){
            double theta=k*PI/16,dx=cos(theta),dz=sin(theta);
            for(int step=0;step<=100;step++){
                var s=new Stroke(-90*dx,-90*dz,90*dx,90*dz,step*.01);
                double d=min(step,90)*2.-90;
                for(boolean flow:new boolean[]{true,false}){
                    var pose=new ReplayBlade(s,flow,Point2D.Double::new);
                    var reference=pose.project(flow?-19:0,0);
                    check(reference.distance(d*dx,d*dz)<1.e-10,"travel");
                    var front=pose.project(0,0);
                    check(abs(front.distance(reference)-(flow?19:0))<1.e-10,"reference");
                    check(abs(front.distance(pose.project(-38,0))-38)<1.e-10,"length");
                    check(abs(pose.project(0,-32).distance(pose.project(0,32))-64)<1.e-10,"width");
                }
            }
        }
        int[] mid=draw(.45,true);
        check(Arrays.stream(mid).anyMatch(pixel->pixel!=0),"missing overlay");
        check(Arrays.stream(draw(1,true)).allMatch(pixel->pixel==0),"lingering overlay");
        check(!Arrays.equals(mid,draw(.45,false)),"different reference points");
        check(!Arrays.equals(mid,draw(.05,true)),"stationary overlay");
        check(Arrays.equals(mid,draw(.45,true)),"seek changed output");
        System.out.println("PASS 6,464 pose checks, both stroke conventions, travel, clearance and repeatable drawing");
    }
}
