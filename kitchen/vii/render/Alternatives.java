import java.nio.file.*;
import java.util.*;
import java.io.IOException;

import static java.lang.Math.*;

/** All six comparisons use exactly the primary atlas camera, shading and vertical limits. */
final class Alternatives {
    private static final String[] TITLE={"Initial","Sealed","Exposed slits","All slits vented","Stiff and strong","Zero active area"};
    private static final String[] NOTE={"Before motion","No external vent","Vent by exposure","Finite vent rate","Sealed, high strength","No pressure thrust"};
    private static final int GOLD=ReleaseAtlas.B, GREEN=ReleaseAtlas.A, DIM=ReleaseAtlas.SOFT,
                             INK=ReleaseAtlas.TEXT, RED=ReleaseAtlas.RED;
    final ReleaseAtlas atlas;
    final List<Map<String,String>> cases;
    static int i(Map<String,String> m,String k){return Cup.i(m,k);}
    static double d(Map<String,String> m,String k){return Cup.d(m,k);}
    static String mm(Map<String,String> m,String k){return ReleaseAtlas.fmt("%.2f mm",max(0,d(m,k)));}
    static String bonds(Map<String,String> m){return i(m,"failed")+" / "+i(m,"total");}
    static String path(Map<String,String> m){return i(m,"core_path")==1?"Intact":"Broken";}
    Alternatives(Path dest,double roof)throws IOException{
        atlas=new ReleaseAtlas(dest,roof);
        cases=atlas.read("summary");
        for(var r:cases)atlas.frames.put(new ReleaseAtlas.Key(r),r);
        for(var r:atlas.read("geometry"))
            atlas.slabs.computeIfAbsent(new ReleaseAtlas.Key(r),unused->new ArrayList<>()).add(r);
    }
    void specimen(int k,int centre,int base,double fraction){
        var field=ReleaseAtlas.GEOM;
        atlas.cup(atlas.body(new ReleaseAtlas.Key(cases.get(k)),field),field,centre,base,fraction);
    }
    void sheet()throws IOException{
        var a=atlas;
        a.begin(2);a.header("Above the rim","Uninterrupted removal    /    1200 s","SAME SCALE    /    FIVE TESTS");
        for(int k=0;k<cases.size();k++){
            var r=cases.get(k);
            int x=68+598*(k%3), y=165+380*(k/3);
            a.line(x,y,579);
            a.text(TITLE[k],x,y+34,26,INK,355);
            a.right(i(r,"ms")+" ms",x+572,y+33,19,GOLD,124);
            specimen(k,x+148,y+333,.638);
            int left=x+299;
            a.text(NOTE[k],left,y+92,20,GOLD,270);
            String[] names={"Highest point","Mean top","Axis floor gap","Failed bonds","Path 1 to 0"};
            String[] values={mm(r,"peak_mm"),mm(r,"mean_mm"),mm(r,"underside_mm"),bonds(r),path(r)};
            for(int j=0;j<5;j++){
                a.text(names[j],left,y+146+44*j,18,DIM,142);
                int col=j==4?(i(r,"core_path")==1?GREEN:RED):INK;
                a.right(values[j],x+571,y+146+44*j,21,col,123);
            }
        }
        a.line(68,921,1784);
        a.text("A top above 30 mm need not mean detachment. Path 1 to 0 checks intact bonds between the heaviest central piece and its basal piece, which may also lift.",68,949,19,DIM,1782);
        a.footer("The sealed law persists outside the tin. Venting is hypothetical. Vertical lines mark ring divisions. Extreme lift indicates an extrapolation.");
        var result=a.finish("Alternatives.png",false);
        var small=new java.awt.image.BufferedImage(1920,1080,java.awt.image.BufferedImage.TYPE_INT_RGB);
        var graphics=small.createGraphics();
        graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(result,0,0,1920,1080,null);graphics.dispose();
        a.write(small,a.dest.resolve("Preview.png"));
    }
    void compare(int k)throws IOException{
        var a=atlas;
        a.begin(2);a.header("Pressure and separation","Uninterrupted removal    /    1200 s","MATCHED INTERVENTIONS");
        for(int col=0;col<2;col++){
            int j=col==0?1:k,left=68+920*col,cx=510+920*col;
            var r=cases.get(j);
            a.text(TITLE[j]+"    /    "+i(r,"ms")+" ms",left,209,26,col==0?GREEN:GOLD,430);
            a.right(NOTE[j],left+864,209,21,DIM,371);
            specimen(j,cx,682,1);a.ruler(cx,682);
            String[] names={"HIGHEST POINT","AXIS FLOOR GAP","FAILED BONDS","PATH 1 TO 0"};
            String[] values={mm(r,"peak_mm"),mm(r,"underside_mm"),bonds(r),path(r)};
            for(int m=0;m<4;m++){
                a.text(names[m],left+m*221,779,16,DIM,193);
                a.text(values[m],left+m*221,824,33,m==3&&i(r,"core_path")==0?RED:INK,203);
            }
        }
        a.box(960,167,1,667,ReleaseAtlas.LINE);a.line(68,851,1784);
        a.text("The 30 mm rim defines a height only. The path follows intact modelled bonds from the heaviest central piece to its original basal piece.",68,894,22,INK,1784);
        a.text("The floor gap is the distance under the central annulus. A bonded assembly may lift together. Vertical rules mark grid boundaries only.",68,932,20,DIM,1784);
        a.footer("The sealed model extrapolates pressure confinement beyond the cup. Actual vents, strength and lift are unknown. Plain shading is illustrative.");
        a.finish(k==0?"initial.png":cases.get(k).get("arm")+".png",false);
    }
    public static void main(String[] args)throws IOException{
        javax.imageio.ImageIO.setUseCache(false);
        var v=new Alternatives(Path.of(args[0]),Double.parseDouble(args[1]));
        v.sheet();
        for(int j=0;j<v.cases.size();j++)if(j!=1)v.compare(j);
        String report=ReleaseAtlas.fmt("Primary px/mm at 1920 width %.12f. Sheet multiplier 0.638. Decoded PNGs %d.%n",
            v.atlas.scale,v.atlas.decoded);
        Files.writeString(v.atlas.dest.resolve("projection.txt"),report);
        System.out.print(report);
    }
}
