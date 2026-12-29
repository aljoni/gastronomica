package org.gastronomica.research;

import java.util.Arrays;
import java.io.*;
import java.nio.file.*;
import java.util.Locale;
import org.gastronomica.*;
import org.gastronomica.PoreVolume.*;

/** A controlled two-origin experiment, with gravity commands at integer seconds. */
public final class Column {
    private Column(){}
    public static final double L=.032,PHI=.6;
    public static final TiltingFilm.Fluid OIL=new TiltingFilm.Fluid(916.4,2179,.162,30,50,.041671,.021416);
    public static final int END=32;
    public static Medium medium(double bath,double multiplier,double stiffness){
        return new Medium(OIL,PHI,2.e-9*multiplier,stiffness,8.e5,.16,120,bath);
    }
    public static Gravity angle(double pitch,double heading){
        double a=StrictMath.toRadians(pitch),b=StrictMath.toRadians(heading);
        double lateral=9.80665*StrictMath.sin(a);
        return new Gravity(lateral*StrictMath.cos(b),lateral*StrictMath.sin(b),-9.80665*StrictMath.cos(a));
    }
    public static PoreVolume start(int n,Medium model, Gravity g,double startC){
        if(n<8||n%8!=0)throw new IllegalArgumentException("Use multiples of eight for the two deposits");
        int N=Math.multiplyExact(Math.multiplyExact(n,n),n);
        var a=new double[N];var b=a.clone();var t=a.clone();
        Arrays.fill(t,startC);
        for(int i=0;i<N;i++){
            int x=i%n/(n/8),y=i/n%n/(n/8),z=i/n/n/(n/8);
            if(x>=1&&x<4&&y>=2&&y<6&&z>=2&&z<6)a[i]=.72;
            if(x>=5&&x<7&&y>=1&&y<5&&z>=3&&z<7)b[i]=.60;
        }
        return new PoreVolume(model,n,L,g,a,b,t);
    }
    public record Plan(int n,int tilt,int heading,int turn,int bath,int start) {
        public Plan {
            if(n<8||n%8!=0||tilt<0||tilt>80||heading<0||heading>359||
                    turn<1||turn>END+1||bath<32||bath>48||start<31||start>44)
                throw new IllegalArgumentException("Check mesh, angle, times and heating interval");
        }
        public PoreVolume begin(){return Column.start(n,medium(bath,1,120),angle(tilt,heading),start);}
        public void next(PoreVolume volume,int second,double safety){
            if(second<1||second>END||volume.second()!=second-1)throw new IllegalArgumentException("Time");
            volume.advance(second,1,safety);
            if(second==turn)volume.tilt(angle(-tilt,heading));
        }
    }
    public static final Plan DEFAULT=new Plan(16,32,32,16,48,32);
    public static final String HEADER="s,steps,A_kg,B_kg,sensible_J,mechanical_J,work_J,bath_J,dissipated_J,error_J,contact_m2,x_m,y_m,z_m,belowHalf_kg,A_right_kg,maxS,hot_C,meanOil_C";
    public static String line(PoreVolume v){
        int n=v.size();
        var r=v.audit();double lower=0,right=0,max=0,hot=-1e9,temp=0;
        for(int i=0;i<n*n*n;i++){
            if(i<n*n*n/2)lower+=v.fraction(i)*v.fullKg();
            if(i%n>=n/2)right+=v.originA(i)*v.fullKg();
            max=Math.max(max,v.fraction(i));hot=Math.max(hot,v.temperature(i));
            temp+=v.temperature(i)*v.fraction(i)*v.fullKg();
        }
        return r.second()+","+r.steps()+","+r.aKg()+","+r.bKg()+","+r.sensibleJ()+","+r.potentialJ()+","+
            r.workJ()+","+r.bathJ()+","+r.heatingJ()+","+r.errorJ()+","+r.contactM2()+","+r.xM()+","+r.yM()+","+r.zM()+","+
            lower+","+right+","+max+","+hot+","+temp/(r.aKg()+r.bKg());
    }
    public static void main(String[] args)throws IOException {
        if(args.length<7||args.length>9)throw new IllegalArgumentException("n tilt heading turn bath start safety [recordDir [seconds]]");
        Plan p=new Plan(Integer.parseInt(args[0]),Integer.parseInt(args[1]),Integer.parseInt(args[2]),
            Integer.parseInt(args[3]),Integer.parseInt(args[4]),Integer.parseInt(args[5]));
        int end=args.length==9?Integer.parseInt(args[8]):END;
        if(end<1||end>END)throw new IllegalArgumentException("End");
        long need=Math.multiplyExact(144L,Math.multiplyExact(Math.multiplyExact(p.n,p.n),p.n));
        if(need>Runtime.getRuntime().maxMemory())throw new IllegalArgumentException("Increase heap or reduce mesh");
        var v=p.begin();Path dir=null;
        if(args.length>=8&&!args[7].equals("-")){
            dir=Files.createDirectory(Path.of(args[7]));
            if(Files.getFileStore(dir).getUsableSpace()<need*(end+1)/6+67108864L)
                throw new IOException("Not enough space for records");
        }
        System.out.println(HEADER);
        for(int t=0;t<=end;t++){
            if(t>0)p.next(v,t,Double.parseDouble(args[6]));
            System.out.println(line(v));
            if(System.out.checkError())throw new IOException("Broken output");
            if(dir!=null)try(var w=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(dir.resolve(t+".f64"),StandardOpenOption.CREATE_NEW)))){
                for(int i=0;i<p.n*p.n*p.n;i++){
                    w.writeDouble(v.originA(i));w.writeDouble(v.originB(i));w.writeDouble(v.temperature(i));
                }
            }
        }
    }
}
