package org.gastronomica.research;
import java.util.HexFormat;
/** Compare actual HOB1 observation digests across JVMs without changing record tolerances. */
public final class LinuxHistories {
  private LinuxHistories(){}
  public static void main(String[] args){
    for(String trial:args.length==0?Hob.TRIALS:args){
      long start=System.nanoTime();
      var run=Hob.Record.run(Hob.example(trial));
      System.out.println(trial+" "+HexFormat.of().formatHex(run.digest())+" "+(run.last()+1)+" "+(System.nanoTime()-start)*1e-9);
    }
  }
}
