import java.awt.*;
import java.awt.geom.Path2D;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import static java.lang.Math.*;

/** Use VI's analytic annulus intersections and VII's projection for every plate. */
final class SealAtlas {
    static final int A=ReleaseAtlas.A,B=ReleaseAtlas.B,INK=ReleaseAtlas.TEXT,DIM=ReleaseAtlas.SOFT;
    static final double CEILING=85;
    final ReleaseAtlas a;
    final Map<String,Map<String,String>> endpoints=new LinkedHashMap<>();
    final Map<String,List<Map<String,String>>> solids=new HashMap<>(),traces=new HashMap<>(),
        chambers=new HashMap<>();
    static String key(String name,int ms){return name+"/"+ms;}
    static int i(Map<String,String> r,String k){return Cup.i(r,k);}
    static double d(Map<String,String> r,String k){return Cup.d(r,k);}
    static String fmt(String s,Object... data){return ReleaseAtlas.fmt(s,data);}
    SealAtlas(Path source,Path out)throws IOException{
        var inputs=new ReleaseAtlas(source,CEILING);a=new ReleaseAtlas(out,CEILING);
        for(var r:inputs.read("vii"))if(d(r,"dt_s")==1e-5)endpoints.put(r.get("variant"),r);
        for(var r:inputs.read("runs"))if(d(r,"dt_s")==1e-5&&r.get("arm").equals("closed")&&d(r,"s")==1200
            &&i(r,"rings")==4&&i(r,"cells")==16&&i(r,"hz")==4)endpoints.put(r.get("variant"),r);
        for(var r:inputs.read("geometry"))
            solids.computeIfAbsent(key(r.get("variant"),i(r,"ms")),k->new ArrayList<>()).add(r);
        for(var r:inputs.read("pockets"))if(i(r,"ms")==1)
            chambers.computeIfAbsent(r.get("variant"),k->new ArrayList<>()).add(r);
        for(var r:inputs.read("trace"))
            traces.computeIfAbsent(r.get("variant"),k->new ArrayList<>()).add(r);
    }
    void specimen(String name,int ms,int cx,int base,double size){
        var rows=solids.get(key(name,ms));
        var b=new Cup.Body(endpoints.get(name));
        int index=0;
        double peak=0,mean=0;
        for(int j=0;j<rows.size();j++){
            var r=rows.get(j);int ring=i(r,"ring");
            if(j==0||i(rows.get(j-1),"ring")!=ring)index=0;
            double ri=1000*d(r,"inner_m"),ro=1000*d(r,"outer_m");
            double lo=1000*(d(r,"low_m")+d(r,"shift_m")),hi=1000*(d(r,"high_m")+d(r,"shift_m"));
            double next=hi;
            if(j+1<rows.size()&&i(rows.get(j+1),"ring")==ring){
                var u=rows.get(j+1);
                next=1000*(d(u,"low_m")+d(u,"shift_m"));
            }else mean+=hi*(ro*ro-ri*ri)/(32*32);
            if(hi>CEILING||lo< -1e-8||next<hi-1e-8)throw new IllegalArgumentException("Invalid section or crop");
            next=max(next,hi);peak=max(peak,hi);
            b.add(new Cup.Cell(ring,index++,ri,ro,lo,next,hi,next,0,0,0,0,0,false,false,0,-1));
        }
        var result=ms==10?endpoints.get(name):traces.get(name).get(100*ms);
        if(abs(mean-1000*d(result,"mean_m"))>1e-8||abs(peak-1000*d(result,"top_m"))>1e-8)
            throw new IllegalArgumentException("Projection disagrees with endpoint");
        a.cup(b,ReleaseAtlas.GEOM,cx,base,size);
    }
    void header(String title,String right){
        a.begin(2);
        a.text("Gastronomica",68,48,28,INK,236);
        a.text("THE BRITISH KITCHEN     /     PHASE VIII",310,46,16,B,485);
        a.right("UNINTERRUPTED OVEN     /     1,200 s     /     10 µs RELEASE STEP",1852,46,16,DIM,1015);
        a.line(68,73,1784);
        a.text(title,66,137,49,INK,1040);
        a.right(right,1852,131,25,DIM,705);
    }
    void finish(String filename,String note)throws IOException{
        a.footer(note);
        a.finish(filename+".png",true);
    }
    void controls()throws IOException{
        header("Gas supply and venting controls","Matched sections at 10 ms");
        String[] names={"vii_nominal","vii_exposed","vii_vent","sealed","exposure","vented"};
        String[] titles={"Sealed to the room","Exposure only","All slits vented"};
        for(int j=0;j<6;j++){
            String name=names[j];var r=endpoints.get(name);
            int left=68+600*(j%3),y=165+370*(j/3),color=j<3?B:A;
            a.line(left,y,573);
            a.text(titles[j%3],left,y+36,26,INK,350);
            a.right(j<3?"VII    /    Isothermal":"VIII    /    Finite heat",left+569,y+35,18,color,216);
            specimen(name,10,left+136,y+333,.615);
            int x=left+286;
            String[] labels={"Highest point","Mean top","Failed bonds","Heat to gas","Kinetic energy"};
            String[] values={fmt("%.2f mm",1000*d(r,"top_m")),fmt("%.2f mm",1000*d(r,"mean_m")),i(r,"broken")+" / 12",
                fmt("%.3f J",d(r,"heat_J")),fmt("%.4f J",d(r,"kinetic_J"))};
            for(int k=0;k<5;k++){
                a.text(labels[k],x,y+110+48*k,19,DIM,153);
                a.right(values[k],left+569,y+110+48*k,22,k==3?color:INK,128);
            }
        }
        a.line(68,906,1784);
        a.text("Same launch geometry, 64 mm bore and 30 mm rim. The base can lift. Vertical marks indicate ring divisions. Shading is illustrative.",68,946,22,INK,1784);
        finish("Controls","The gas energy and flow laws both change between rows. Phase VII uses binary exposure. Phase VIII weights the uncovered opening.");
    }
    void comparison()throws IOException{
        header("When a broken bond can open a vent","Two finite heat cases at 10 ms");
        for(int j=0;j<2;j++){
            int left=68+920*j,cx=510+920*j,color=j==0?A:B;
            String name=j==0?"exposure":"coupled";
            var r=endpoints.get(name);
            a.text(j==0?"Geometric exposure alone":"Exposure and bond failure",left,208,27,color,454);
            a.right(fmt("First outflow   %.2f ms",1000*d(r,"first_loss_s")),left+862,208,23,INK,382);
            specimen(name,10,cx,680,1);a.ruler(cx,680);
            String[] captions={"MEAN TOP","BASE LIFT","FAILED BONDS","GAS LOST"};
            String[] values={fmt("%.2f mm",1000*d(r,"mean_m")),fmt("%.2f mm",1000*d(r,"base_m")),
                i(r,"broken")+" / 12",fmt("%.3f mg",1e6*(d(r,"escaped_air_kg")+d(r,"escaped_vapor_kg")))};
            for(int k=0;k<4;k++){
                a.text(captions[k],left+219*k,777,16,DIM,202);
                a.text(values[k],left+219*k,821,33,INK,205);
            }
        }
        a.box(960,167,1,669,ReleaseAtlas.LINE);a.line(68,851,1784);
        a.text("Both releases start with ten slits and twelve bonds. The right test also permits leakage through a failed chain of bonds beside a slit.",68,894,23,INK,1784);
        a.text("Base lift and top height are area averages. Gas lost is cumulative outward mass. Any dry air drawn back in is counted separately.",68,933,21,DIM,1784);
        finish("Seal","The two projections share one scale and camera. Vertical marks denote annuli. The seal rule and extreme free motion are unverified.");
    }
    void chart(int left,int top,String label,String column,double scale,double bound){
        int w=790,h=166;
        a.text(label,left,top,21,INK,505);
        for(int j=0;j<=2;j++){
            int y=top+29+h*j/2;
            a.line(left,y,w);
            a.right(fmt("%.2f",bound*(1-j*.5)),left-12,y+5,16,DIM,53);
        }
        for(int j=0;j<=5;j++)a.right(""+(2*j),left+j*w/5+7,top+h+56,16,DIM,34);
        a.text("ms",left+w+19,top+h+56,16,DIM,34);
        for(String name:List.of("exposure","coupled")){
            var line=new Path2D.Double();int n=0;
            for(var r:traces.get(name)){
                double x=left+w*d(r,"time_s")/.01,v=d(r,column)*scale;
                double y=top+29+h*(1-v/bound);
                if(v>bound||v< -1e-8)throw new IllegalArgumentException("Chart out of bounds");
                if(n++==0)line.moveTo(x,y);else line.lineTo(x,y);
            }
            a.g.setColor(new Color(name.equals("coupled")?B:A));a.g.setStroke(new BasicStroke(2.6f));
            a.g.draw(line);
        }
    }
    void sequence()throws IOException{
        header("The first ten milliseconds","Exposure and bond failure");
        int j=0;
        for(int ms:new int[]{0,1,5,10}){
            int x=68+450*j++;
            a.line(x,164,423);a.text(ms+" ms",x,204,29,B,136);
            var r=traces.get("coupled").get(ms*100);
            a.right(i(r,"broken")+" of 12 bonds failed",x+421,201,20,DIM,240);
            specimen("coupled",ms,x+210,500,.64);
            a.text(fmt("Mean top   %.2f mm",1000*d(r,"mean_m")),x,555,22,INK,260);
            a.right(fmt("%.3f J",d(r,"kinetic_J")),x+421,555,22,DIM,153);
        }
        a.line(68,583,1784);
        a.text("Pressure work and leakage",68,628,28,INK,618);
        a.right("Exposure alone",1313,627,21,A,240);
        a.right("Exposure and bond failure",1852,627,21,B,492);
        chart(129,674,"Gauge work on the moving solids  (J)","work_J",1,.24);
        chart(1040,674,"Cumulative outward mass  (mg)","escaped_kg",1e6,3);
        finish("Sequence","Section values give mean top and kinetic energy. Both lines use every computed step. Extreme release is a conditional model result.");
    }
    static final double DETAIL=1.90;
    static final Cup.View GAUGE=new Cup.View("pressure","","kPa",
        new int[]{0x55d3f4,0x3283ae,0x143550,0xbb5337,0xffac45},-25,25,"");
    // Only the actual open gap on the cut plane receives a pressure colour.
    // The back of the solid and the tin keep the ordinary section shading.
    record Probe(int x,int y,int rgb) {}
    final List<Probe> samples=new ArrayList<>();
    void fillGap(String name,Map<String,String> chamber,int cx,int base){
        var rows=solids.get(key(name,1));
        var lower=rows.get(i(chamber,"lower"));var upper=rows.get(i(chamber,"upper"));
        double bottom=1000*(d(lower,"high_m")+d(lower,"shift_m"));
        double top=1000*(d(upper,"low_m")+d(upper,"shift_m"));
        if(top<=bottom)return;
        double inner=1000*d(lower,"inner_m"),outer=1000*d(lower,"outer_m");
        double kPa=(d(chamber,"pressure_Pa")-101325)*.001;
        if(abs(kPa)>25)throw new IllegalArgumentException("Pressure legend range");
        int color=GAUGE.sample((kPa+25)/50);
        double factor=DETAIL*a.scale;
        for(int side:new int[]{-1,1}){
            var poly=new Path2D.Double();
            for(int k=0;k<4;k++){
                double radius=side*(k==1||k==2?outer:inner);
                double x=cx+factor*ReleaseAtlas.x(radius);
                double y=base-factor*ReleaseAtlas.z(radius,k<2?top:bottom);
                if(k==0)poly.moveTo(x,y);else poly.lineTo(x,y);
            }
            poly.closePath();
            a.g.setColor(new Color(color));a.g.fill(poly);
            if((top-bottom)*factor*Cup.COS>6){
                double r=side*(inner+outer)/2;
                int px=(int)floor(a.factor*(cx+factor*ReleaseAtlas.x(r)));
                int py=(int)floor(a.factor*(base-factor*ReleaseAtlas.z(r,(top+bottom)/2)));
                samples.add(new Probe(px,py,color));
                if(i(chamber,"id")==6){
                    a.g.setColor(new Color(INK));a.g.setStroke(new BasicStroke(1.65f));a.g.draw(poly);
                }
            }
        }
    }
    void pressure()throws IOException{
        header("Pressure reverses in a covered slit","Pocket 6    /    1 ms after release");
        for(int j=0;j<2;j++){
            int left=68+920*j,cx=500+920*j,base=625,color=j==0?A:B;
            String name=j==0?"exposure":"coupled";
            var r=traces.get(name).get(100);var selected=chambers.get(name).get(6);
            if(i(selected,"id")!=6||i(selected,"lower")!=8||i(selected,"upper")!=9||d(selected,"exposed")!=0)
                throw new IllegalArgumentException("Pocket comparison changed");
            a.text(j==0?"Geometric exposure alone":"Exposure and bond failure",left,208,27,color,476);
            a.right(fmt("Total gauge work    %.4f J",d(r,"work_J")),left+862,208,21,INK,375);
            // The VII compositor allocates the full 85 mm sky above the cup.
            // At detail scale, clip empty sky so it cannot cover the heading.
            double height=max(30,1000*d(r,"top_m"));
            if(base-DETAIL*a.scale*(Cup.COS*height+Cup.SIN*(Cup.WALL+Cup.PEN))<232)
                throw new IllegalArgumentException("Pressure view would crop the specimen");
            Shape page=a.g.getClip();
            a.g.clipRect(left,230,864,462);
            specimen(name,1,cx,base,DETAIL);
            a.g.setClip(page);
            for(var c:chambers.get(name))fillGap(name,c,cx,base);
            double gauge=d(selected,"pressure_Pa")-101325;
            String[] labels={"GAUGE PRESSURE","SLIT FORCE ON 9","GAS TEMPERATURE","VENT FRACTION"};
            String[] values={fmt("%+.3f kPa",gauge/1000),fmt("%+.2f N",gauge*d(selected,"area_m2")),
                fmt("%.2f °C",d(selected,"gas_C")),fmt("%.3f",d(selected,"gate"))};
            for(int k=0;k<4;k++){
                a.text(labels[k],left+k*220,716,16,DIM,203);
                a.text(values[k],left+k*220,760,31,k==0?color:INK,208);
            }
        }
        a.box(960,167,1,623,ReleaseAtlas.LINE);a.line(68,810,1784);
        a.text("Gauge pressure relative to 101.325 kPa",68,859,20,INK,533);
        for(int i=0;i<500;i++)a.box(68+i,883,1,15,GAUGE.sample(i/499.));
        a.text("−25 kPa",68,928,18,DIM,105);a.text("0",313,928,18,DIM,54);a.right("+25 kPa",568,928,18,DIM,112);
        a.text("The white outlines mark both sides of one annular slit between pieces 8 and 9.",644,859,22,INK,1208);
        a.text("Here positive load pushes the upper piece up. A failed flank admits flow before direct exposure.",644,899,21,DIM,1208);
        a.text("The vent fraction scales the exchange rate. The pressure still acts on the full projected area.",644,937,21,DIM,1208);
        finish("Pressure","The moving model omits condensation. The isolated equilibrium test in phase_probe.py changes the right slit to +4.05 kPa gauge.");
        var file=javax.imageio.ImageIO.read(a.dest.resolve("UHD/Pressure.png").toFile());
        if(samples.isEmpty())throw new IOException("No pressure probes");
        for(var s:samples)if((file.getRGB(s.x,s.y)&0xffffff)!=s.rgb)
            throw new IOException("Pressure colour mismatch at "+s.x+","+s.y);
    }
    public static void main(String[] args)throws IOException{
        javax.imageio.ImageIO.setUseCache(false);
        var s=new SealAtlas(Path.of(args[0]),Path.of(args[1]));
        Files.createDirectory(s.a.dest.resolve("UHD"));Files.createDirectory(s.a.dest.resolve("HD"));
        s.controls();s.comparison();s.sequence();s.pressure();
        Files.writeString(s.a.dest.resolve("projection.txt"),fmt("Primary px/mm at HD %.12f, vertical ceiling %.0f mm.%n"+
            "Controls 0.615x, Seal 1x, Sequence 0.64x, Pressure 1.90x, all fixed within a plate.%nDecoded PNGs %d.%nVerified RGB samples in open slits %d.%n",
            s.a.scale,s.a.ceiling,s.a.decoded,s.samples.size()));
    }
}
