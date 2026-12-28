import java.util.*;
import java.nio.file.*;
import org.gastronomica.LiquidCircuit;
import org.gastronomica.LiquidCircuit.*;

/** Two identical pressure compliances, shared third store and a switchable sink. */
public final class ForkIV {
    public static void main(String[] a)throws Exception{
        var c=new Chamber(1,100,0);
        var network=new LiquidCircuit(List.of(c,c,c),List.of(new Link(0,2,.001),
                new Link(1,2,.001),new Link(2,-1,.001)),900);
        try(var w=Files.newBufferedWriter(Path.of(a[0],"fork.csv"),StandardOpenOption.CREATE_NEW)){
            w.write("mode,dt_s,t_s,a_kg,b_kg,shared_kg,exit_kg,catchA_kg,backB_kg,heat_J,work_J,loss_J\n");
            for(String mode:new String[]{"open","partial","shut","recover","one"})
                for(double dt:new double[]{1,.5,.25,.125,.0625}){
                    double[] m={.80,mode.equals("one")?0:.04,0},color={.8,0,0},e={.8*2010*90,m[1]*2010*55,0};
                    double[] valve={1,mode.equals("one")?0:1,1},next=new double[3];
                    double sent=0,loss=0,tag=0,back=0,heat=0;
                    double u=e[0]+e[1],s=network.stored(0,m[0])+network.stored(1,m[1]);
                    for(int step=1;step<=80/dt;step++){
                        double time=dt*step;
                        valve[2]=switch(mode){
                            case "partial" -> .05;
                            case "shut" -> 0;
                            case "recover" -> time>10 && time<=40 ? 0 : 1;
                            default -> 1;
                        };
                        network.solve(m,dt,valve,false);
                        sent+=network.sent(2);
                        loss+=network.dissipatedJ();
                        tag+=network.fraction(2)*color[2];
                        if(network.sent(1)<0)back-=network.sent(1);
                        heat+=network.fraction(2)*e[2];
                        network.advect(e,next);var tmp=e;e=next;next=tmp;
                        network.advect(color,next);tmp=color;color=next;next=tmp;
                        for(int j=0;j<3;j++)m[j]=network.remaining(j);
                        double err=heat+e[0]+e[1]+e[2]-u,mech=loss-s;
                        for(int j=0;j<3;j++)mech+=network.stored(j,m[j]);
                        if(!(Math.abs(color[0]+color[1]+color[2]+tag-.8)<1e-12 && Math.abs(err)<1e-8 &&
                             Math.abs(mech)<1e-13))throw new ArithmeticException("Closed accounts");
                        if(time%5==0)w.write(mode+","+dt+","+time+","+m[0]+","+m[1]+","+m[2]+","+sent+","+tag+","+back+","+err+","+mech+","+loss+"\n");
                    }
                }
        }
    }
}
