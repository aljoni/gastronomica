package org.gastronomica;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Follow-up after coarse trials. Identical 15 reporting times. */
final class Refine {
    private Refine(){}
    public static void main(String[] args)throws IOException {
        try(var l=new BedStudy.Logs(Files.createDirectory(Path.of(args[0])))){
            for(String row:Files.readAllLines(Path.of("Cases.csv")).stream().skip(1).toList()){
                var c=BedStudy.Case.parse(row);
                boolean full=c.id().equals("Reference");
                if(!full&&!c.id().equals("FixedMobility")&&!c.id().equals("FixedYield"))continue;
                for(int n:new int[]{64,128,256}){
                    if(n>128&&!full)continue;
                    int hz=full?2048:512;
                    long start=System.nanoTime();
                    BedStudy.run(l,c.grid(c.id()+n,n,hz),false,false);
                    System.out.println(c.id()+n+" seconds "+(System.nanoTime()-start)/1e9);
                }
            }
        }
    }
}
