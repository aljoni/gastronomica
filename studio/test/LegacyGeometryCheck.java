package org.gastronomica.research;
import java.security.MessageDigest;
import java.util.HexFormat;
import static org.gastronomica.research.Hob.*;
import static org.gastronomica.research.HobView.*;

/** Compile against XIX and run unmodified against each renderer using the
 * original observation settings. Digest pixels and frontmost IDs together. */
public final class LegacyGeometryCheck {
    private LegacyGeometryCheck(){}
    public static void main(String[] args)throws Exception{
        var digest=MessageDigest.getInstance("SHA-256");
        var viewer=new HobView(640,360);
        int frames=0;
        for(String name:new String[]{"Direct","Release","Reverse","Matched","Ring"}){
            var record=Hob.Record.run(example(name));
            for(int tick:new int[]{0,record.last()/2,record.last()}){
                var state=record.frame(tick);
                for(Camera cam:new Camera[]{HOME,new Camera(-25,38,80,0,0,6,false),new Camera(-25,38,80,0,0,6,true)})
                    for(Field field:new Field[]{Field.Culinary,Field.Temperature,Field.Transition,Field.Depth,Field.Viscosity})
                        if(supports(state,field)){
                            var img=viewer.render(state,cam,field);
                            for(int[] data:new int[][]{img.getRGB(0,0,640,360,null,0,640),viewer.id})
                                for(int v:data)for(int i=0;i<32;i+=8)digest.update((byte)(v>>i));
                            frames++;
                        }
            }
            System.out.println(name+" "+HexFormat.of().formatHex(digest.digest()));
        }
        System.out.println("Frames "+frames);
    }
}
