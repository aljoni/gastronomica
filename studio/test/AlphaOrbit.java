package org.gastronomica.research;
import static org.gastronomica.research.HobView.*;
import static org.gastronomica.research.HobView.Environment.*;
import org.gastronomica.studio.HobMetal;
import java.nio.file.*;
import java.util.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/** Render through the actual Metal adapter, not a mock policy. No alternate solver. */
public final class AlphaOrbit {
    private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    private static Camera edge(double eyeZ){
        return new Camera(180,60,2*(-700-eyeZ),0,0,0,false);
    }
    private static void mustFail(HobView view,Hob.State s,Camera c){
        try{view.render(s,c,Field.Culinary);throw new AssertionError("silent fallback");}
        catch(IllegalStateException expected){check(expected.getMessage().contains("locked"),"wrong refusal");}
    }
    public static void main(String[] args)throws Exception{
        Path out=Files.createDirectory(Path.of(args[1]));
        var record=Hob.Record.open(Path.of(args[0]));
        var original=record.digest();
        var state=record.frame(record.last());
        byte[] physical=state.bytes();
        HobView.factory=HobMetal::new;
        var orbit=new CameraPolicy.Orbit();
        check(orbit.next(Automatic,edge(-964))==Automatic,"initial safe camera");
        check(orbit.next(Automatic,edge(-966))==Detail,"wall");
        for(int k=0;k<100;k++)check(orbit.next(Automatic,edge(-962+k%4))==Detail,"chatter");
        check(orbit.next(Automatic,edge(-952))==Automatic,"room return");
        var view=new HobView(800,450);
        for(int pitch:new int[]{8,39,89,90,-30}){
            long begin=System.nanoTime();int inside=0,changes=0;
            boolean last=false;
            for(int yaw=0;yaw<=360;yaw+=5){
                Camera c=new Camera(yaw,pitch,pitch==90?444:545,29,0,10,false);
                var chosen=orbit.next(Automatic,c);
                view.environment(chosen);
                view.render(state,c,Field.Culinary);
                boolean in=view.inRoom();
                check((chosen!=Detail)==in,"unexpected frame "+pitch+" / "+yaw+" "+view.notice());
                if(in)inside++;else{view.environment(Kitchen);if(!warning(c).isEmpty())mustFail(view,state,c);}
                if(yaw!=0&&in!=last)changes++;
                last=in;
            }
            System.out.printf(Locale.ROOT,"pitch=%d kitchen=%d detail=%d changes=%d 800x450 ms/frame=%.3f%n",pitch,inside,73-inside,changes,(System.nanoTime()-begin)/73e6);
            check(pitch==90?inside==73:(pitch<0||pitch==89)?inside==0:inside>0&&inside<73,"orbit");
        }
        var close=new Camera(-24,43,111,0,0,7,false);
        for(var c:new Camera[]{new Camera(0,10,100,0,0,7,true),new Camera(180,15,2000,0,0,0,false),
                              new Camera(90,30,600,0,0,0,false),new Camera(0,90,600,0,0,0,false)}){
            view.environment(Kitchen);mustFail(view,state,c);
            view.environment(Detail);view.render(state,c,Field.Depth);check(!view.inRoom(),"Detail lock");
        }
        for(var mode:new Environment[]{Kitchen,Detail}){
            view.environment(mode);
            view.lens(.5);view.render(state,new Camera(20,40,45,0,0,6,false),Field.Stress);
            view.lens(2);view.render(state,HOME,Field.Temperature);view.lens(1);
            for(int i=0;i<4;i++){
                view.look(new Look((i&1)!=0,i==2,i==3,i==3?0:10));
                var image=view.render(state,close,Field.Culinary);
                check(view.inRoom()==(mode==Kitchen),"lock lost");
                ImageIO.write(image,"png",out.resolve(mode+"-"+i+".png").toFile());
                check(view.pick(400,225)>=SPEC,"lost specimen pick");
            }
        }
        for(int k=0;k<48;k++){
            view.environment(k%2==0?Kitchen:Detail);view.look(new Look(k%3==0,k%4==0,k%5==0,10));
            Field field=Field.values()[k%Field.values().length];
            view.render(state,close,supports(state,field)?field:Field.Temperature);
            check(view.inRoom()==(k%2==0),"environment leak");
        }
        check(Arrays.equals(physical,state.bytes())&&Arrays.equals(record.digest(),original),"render mutated science");
        System.out.println("PASS locks, camera limits, 100 clearance jitters, 48 repeated switches, picks, state and recording bytes");
    }
}
