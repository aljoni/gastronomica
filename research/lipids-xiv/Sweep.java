package org.gastronomica.research;

import org.gastronomica.*;
import java.nio.file.*;
import java.io.*;
import static org.gastronomica.PanRig.Gate.*;

/** Seconds, SI except the bath in Celsius. Hold other inputs fixed within each series. */
public final class Sweep {
    static void one(Path root,String name,int n,int m,double body,double split,PanRig.Gate gate,double gain,boolean compensated)throws IOException{
        long start=System.nanoTime();
        var rig=new PanRig(n,m,true,true,false,body,compensated);
        // Same three-degree inclination, drain, then cool. Every intervention on a split boundary.
        for(int i=0;i<75;i++)rig.advance(4,i<45?55:15,9.81*StrictMath.sin(StrictMath.toRadians(3)),0,gate,PanRig.ACCESS*gain,0,split);
        long ns=System.nanoTime()-start;
        var f=rig.film();
        double[][] bins=new double[2][144];
        for(int i=0;i<m*m;i++){
            int k=i%m*12/m+12*(i/m*12/m);
            bins[0][k]+=f.origin0(i);bins[1][k]+=f.origin1(i);
        }
        try(var out=Files.newBufferedWriter(root.resolve(name+".csv"))){
            out.write(PanStudies.HEADER+"\n"+PanStudies.line(name,rig)+"\n");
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
            for(int n:new int[]{2,4,6,8})one(root,"skin"+n,n,24,1,.25,SKIN,1,false);
        }
        default -> throw new IllegalArgumentException("body, film, time or coupling");
        }
    }
}
