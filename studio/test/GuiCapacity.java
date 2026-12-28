package org.gastronomica.studio;
import java.nio.*;
import java.awt.image.*;
import org.gastronomica.*;
public class GuiCapacity {
 public static void main(String[] args){
    FloatBuffer b=ByteBuffer.allocateDirect(56<<20).order(ByteOrder.nativeOrder()).asFloatBuffer();
    var r=new Room(i->{});
    r.setSize(876,518);
    BufferedImage buffer=new BufferedImage(876,518,BufferedImage.TYPE_INT_RGB);
    var g=buffer.createGraphics();
    for(int size:new int[]{49,21,33}){
      var s=new Session();
      for(int i=0;i<5;i++)s.add(i,i==0?"beef":"egg",100,20);
      s.addTin(10,15,15,20,24,8);
      s.tinHeat(145);s.heat(4,145);s.projectFlow(size);s.heat(3,145);s.advance(51);
      s.pour(20,6,-28,0);s.stroke(-83,10,83,-6);s.verify();
      var flow=s.flow();
      var o=new Observation[]{s.at(0),s.at(1),s.at(2),s.at(3),s.at(4)};
      int[] targets={20,20,20,145,145,145};
      for(boolean grid:new boolean[]{false,true}){
        var nr=new NaturalRoom();
        nr.parcels=grid;nr.flow=flow;
        var lm=new LabMesh(160,b);
        b.clear();nr.fixed(lm);nr.live(lm,o,s.slab(),targets);
        System.out.println("N="+size+" grid="+grid+" geometry bytes="+4*b.position()+" cap="+4*b.capacity());
        r.flow(flow);r.sheet(3,null);r.parcels(grid);
        r.update(o,s.slab(),3,targets,new boolean[5]);
        for(int mode:new int[]{3,1,0,2,0}){
          r.quality(mode);r.framePan();r.paint(g);
          if(r.quality()!=mode||!r.warning().isEmpty())throw new Error(r.warning());
          if(!s.flow().equals(flow))throw new Error();
        }
      }
      s.verify();r.sheet(-1,null);r.flow(null);r.paint(g);
    }
    g.dispose();
    System.out.println("OK");
    System.exit(0);
 }
}
