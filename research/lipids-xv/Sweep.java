package org.gastronomica.research;

import org.gastronomica.*;
import java.nio.file.*;
import java.io.*;
import static org.gastronomica.IslandRig.Gate.*;

/** Seconds, SI except the bath in Celsius. Hold other inputs fixed within each series. */
public final class Sweep {
    static void one(Path root,String name,int n,int m,double body,double split,IslandRig.Gate gate,double gain,boolean compensated)throws IOException{
        long start=System.nanoTime();
        var rig=new IslandRig(n,m,true,true,false,body,compensated);
        // Same three-degree inclination, drain, then cool. Every intervention on a split boundary.
        double a=9.81*StrictMath.sin(StrictMath.toRadians(3));
        double x=a,y=0;
        if(name.equals("rotate")){x=0;y=a;}
        if(name.equals("diagonal")){x=y=a/StrictMath.sqrt(2);}
        if(name.equals("level")||name.equals("bias"))x=0;
        for(int i=0;i<75;i++)rig.advance(4,i<45?55:15,x,y,gate,IslandRig.ACCESS*gain,0,split,
                name.equals("viscous")?2:1,name.equals("bias")?.001:0,false);
        long ns=System.nanoTime()-start;
        var f=rig.film();
        double[][] bins=new double[2][144];
        for(int i=0;i<m*m;i++){
            int k=i%m*12/m+12*(i/m*12/m);
            bins[0][k]+=f.origin0(i);bins[1][k]+=f.origin1(i);
        }
        try(var out=Files.newBufferedWriter(root.resolve(name+".csv"))){
            out.write(IslandStudies.HEADER+"\n"+IslandStudies.line(name,rig)+"\n");
            for(double[] arr:bins){
                for(double value:arr)out.write(Double.toString(value)+" ");
                out.newLine();
            }
        }
        System.out.println(name+" "+ns*1e-9+" s");
    }
    public static void main(String[] args)throws IOException{
        Path root=Files.createDirectories(Path.of(args[0]));
        switch(args[1]){
        case "body" -> {for(int n:new int[]{2,3,4,5,6,8})one(root,"n"+n,n,24,1,.25,OPEN,1,false);}
        case "film" -> {for(int m:new int[]{12,24,48,96})one(root,"m"+m,4,m,1,.25,OPEN,1,false);}
        case "time" -> {
            for(int k:new int[]{1,2,4,8})one(root,"dt"+k,4,24,1./k,.25,OPEN,1,false);
            for(int k:new int[]{1,2,4,8,16})one(root,"split"+k,4,24,1,1./k,OPEN,1,false);
        }
        case "coupling" -> {
            one(root,"limited",4,24,1,.25,LIMITED,1,false);
            one(root,"compensate",4,24,1,.25,OPEN,1,true);
            one(root,"half",4,24,1,.25,OPEN,.5,false);
            one(root,"double",4,24,1,.25,OPEN,2,false);
            for(String key:new String[]{"rotate","diagonal","level","bias","viscous"})
                one(root,key,4,24,1,.25,OPEN,1,false);
        }
        default -> throw new IllegalArgumentException("body, film, time or coupling");
        }
    }
}
