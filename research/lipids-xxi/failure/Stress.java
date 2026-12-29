package org.gastronomica;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gastronomica.ConfinedBed;
import static org.gastronomica.ConfinedBed.*;
class Stress {
 public static void main(String[] args) throws java.io.IOException{
 var lines=Files.readAllLines(Path.of(args[0]));
 for(String line:lines.subList(1,lines.size())){
 var proto=BedStudy.Case.parse(line);
 if(!proto.id().equals("SameRateCold")&&!proto.id().equals("Continuous")) continue;
 for(int nhz:new int[]{16,32,64,128,256,512}){
 var p=proto.grid(proto.id(),16,nhz);var bed=p.bed();
 double near=Double.NaN,far=Double.NaN,maxT=15,maxP=0;
 try{
 for(int i=0;i<720*p.hz();i++){
 bed.step(1./p.hz(),p.at((double)i/p.hz()));
 var layer=bed.layer(0);double load=bed.totals().loadPa();
 if(Double.isNaN(near)&&load>1e5)near=bed.totals().seconds();
 if(Double.isNaN(far)&&load>1e6)far=bed.totals().seconds();
 maxP=Math.max(maxP,load);maxT=Math.max(maxT,layer.temperatureC());
 }
 }catch(Exception e){var z=bed.layer(0);System.out.printf("%s hz %d valid %.6f near %.6f far %.6f maxP %.3e Tmax %.6f base_e %.10f phi %.6g W %.5g reason %s%n",p.id(),nhz,bed.totals().seconds(),near,far,maxP,maxT,z.strain(),z.liquidFraction(),bed.totals().workJ(),e.getMessage());}
 }
 }
 }
}
