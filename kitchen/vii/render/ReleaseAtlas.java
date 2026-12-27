import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Diagnostic projection. Uses Phase VI's exact annular ray intersections. */
final class ReleaseAtlas {
    static final int BG=0x101818, TEXT=0xf7efdd, SOFT=0xb5c7c3, FAINT=0x93aba5, LINE=0x314644;
    static final int A=0x78dfcc, B=0xffbf76, RED=0xfb8a75;
    static final int[] DIV={0x428bbc,0x84d0de,0xc3e5db,0xeee9d3,0xffc662,0xea874a,0xc94d34};
    static final String[] ARMS={"closed","opened"};
    static final String[] LABEL={"A    Uninterrupted","B    Door open from 480 to 500 s"};
    record Key(String arm,double s,double ms) {
        Key(Map<String,String> r){this(r.get("arm"),d(r,"s"),d(r,"ms"));}
    }
    record Field(String slug,String title,int[] palette,double low,double high,String units,String caption) {
        Cup.View style(){
            // Cup's temperature channel is the per-half scalar on the flat material cut.
            return new Cup.View(palette==null?"geometry":"temperature",title,units,palette,low,high,caption);
        }
        double scalar(Map<String,String> r){
            return switch(slug){
                case "shift" -> d(r,"displacement_mm");
                case "temperature" -> d(r,"temp_C");
                default -> 0;
            };
        }
    }
    static final Field GEOM=new Field("geometry","Axial release",null,0,0,"",
        "Illustrative matte material and metal. Thin openings can fall below the pixel scale.");
    final Path dest;
    final boolean preview;
    final Map<String,Cup.Body> past=new HashMap<>();
    final Map<Key,Map<String,String>> frames=new HashMap<>();
    final Map<Key,List<Map<String,String>>> slabs=new HashMap<>(),bodies=new HashMap<>(),bonds=new HashMap<>();
    final SortedSet<Double> times=new TreeSet<>();
    final List<Field> fields=new ArrayList<>();
    final double scale,ceiling,pLimit;
    final StringBuilder log=new StringBuilder();
    BufferedImage image;
    Graphics2D g;
    int factor,decoded,probes,chamberProbes;
    static String fmt(String s,Object... args){return String.format(Locale.ROOT,s,args);}
    static String time(double t){return fmt("%.2f",t).replaceFirst("\\.0+$","").replaceFirst("(\\.[1-9])0$","$1")+" s";}
    static double d(Map<String,String> row,String field){return Cup.d(row,field);}
    static int i(Map<String,String> row,String field){return Cup.i(row,field);}
    List<Map<String,String>> read(String file)throws IOException{
        List<Map<String,String>> result=new ArrayList<>();
        try(var reader=Files.newBufferedReader(dest.resolve(file+".csv"))){
            var header=reader.readLine().split(",");
            for(String line;(line=reader.readLine())!=null;){
                var values=line.split(",",-1);
                if(values.length!=header.length)throw new IOException("Unexpected internal record "+line);
                Map<String,String> row=new HashMap<>();
                for(int j=0;j<header.length;j++)row.put(header[j],values[j]);
                result.add(row);
            }
        }
        return result;
    }
    static String id(String phase,String arm,double t){return phase+"-"+arm+"-"+t;}
    // The alternatives use the same absolute projection fixed by the primary atlas.
    ReleaseAtlas(Path folder,double height){
        dest=folder;preview=false;ceiling=height;pLimit=Double.NaN;
        scale=min(11.15,440/(Cup.COS*ceiling+Cup.SIN*(Cup.WALL+Cup.PEN)));
    }
    ReleaseAtlas(Path folder,boolean trial)throws IOException{
        dest=folder;preview=trial;
        double top=30,shift=0,p=0,temp=200,minTemp=0;
        for(var row:read("controls")){
            String k=id(row.get("phase"),row.get("arm"),d(row,"s"));
            past.computeIfAbsent(k,x->new Cup.Body(row)).add(new Cup.Cell(row));
            top=max(top,d(row,"high_mm"));
        }
        for(var r:read("frames")){
            frames.put(new Key(r),r);
            times.add(d(r,"s"));
        }
        for(var r:read("geometry")){
            slabs.computeIfAbsent(new Key(r),k->new ArrayList<>()).add(r);
            top=max(top,d(r,"high_mm"));
            shift=max(shift,abs(d(r,"displacement_mm")));
            temp=max(temp,d(r,"temp_C")); minTemp=min(minTemp,d(r,"temp_C"));
            if(d(r,"ms")==10&&!r.get("gauge_kPa").isEmpty())p=max(p,abs(d(r,"gauge_kPa")));
        }
        for(var r:read("bodies"))bodies.computeIfAbsent(new Key(r),k->new ArrayList<>()).add(r);
        for(var r:read("bridges"))bonds.computeIfAbsent(new Key(r),k->new ArrayList<>()).add(r);
        if(times.size()!=11)throw new IOException("Unexpected study schedule");
        ceiling=ceil(top);scale=min(11.15,440/(Cup.COS*ceiling+Cup.SIN*(Cup.WALL+Cup.PEN)));
        pLimit=max(1,ceil(p/5)*5);
        double extent=max(.1,ceil(shift*10)/10);
        fields.add(GEOM);
        fields.add(new Field("temperature","Inherited temperature",Cup.HEAT,20*floor(minTemp/20),20*ceil(temp/20),"°C",
            "Frozen Phase VI temperatures follow the translating material. No new heat solve during release."));
        fields.add(new Field("shift","Vertical displacement",DIV,-extent,extent,"mm",
            "Signed translation since release. Positive is up. Each piece moves as a rigid body."));
        fields.add(new Field("pressure","Chamber pressure",DIV,-pLimit,pLimit,"kPa",
            "Colour in open slits only. Gauge relative to 101.325 kPa. Closed chambers remain in the table."));
    }
    Cup.Body body(Key key,Field field){
        var b=new Cup.Body(frames.get(key));
        for(var r:slabs.get(key)){
            int ring=i(r,"ring"),index=2*i(r,"cell")+i(r,"half");
            double lo=d(r,"low_mm"),hi=d(r,"high_mm"),end=max(hi,d(r,"next_mm"));
            // Half-cell owns its upper slit, if any. Its neighbour supplies the next solid interval.
            b.add(new Cup.Cell(ring,index,d(r,"inner_mm"),d(r,"outer_mm"),lo,end,hi,end,
                field.scalar(r),0,0,0,0,false,false,0,-1));
        }
        return b;
    }
    void begin(int f){
        factor=f;
        image=new BufferedImage(f*1920,f*1080,BufferedImage.TYPE_INT_RGB);
        g=image.createGraphics();g.scale(f,f);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        box(0,0,1920,1080,BG);
    }
    void box(double x,double y,double w,double h,int color){
        g.setColor(new Color(color));g.fill(new Rectangle2D.Double(x,y,w,h));
    }
    void line(int x,int y,int w){box(x,y,w,1,LINE);}
    static String font(String preferred,String fallback){
        return new Font(preferred,Font.PLAIN,14).getFamily(Locale.ROOT).equals("Dialog")?fallback:preferred;
    }
    static final String SERIF=font("Georgia","Serif"),SANS=font("Helvetica Neue","SansSerif");
    void put(String s,double x,int y,int size,int color,double width,boolean right){
        var face=new Font(size>=31?SERIF:SANS,size==16?Font.BOLD:Font.PLAIN,size);
        double advance=face.getStringBounds(s,g.getFontRenderContext()).getWidth();
        if(advance>width){
            if(advance>width*1.42)throw new IllegalArgumentException("Insufficient label width for "+s);
            face=face.deriveFont((float)(width*size/advance));advance=width;
        }
        g.setColor(new Color(color));g.setFont(face);
        g.drawString(s,(float)(x-(right?advance:0)),(float)y);
    }
    void text(String s,double x,int y,int size,int color,double w){put(s,x,y,size,color,w,false);}
    void right(String s,double x,int y,int size,int color,double w){put(s,x,y,size,color,w,true);}
    void header(String title,String note,String label){
        text("Gastronomica",68,48,28,TEXT,236);
        text("THE BRITISH KITCHEN     /     PHASE VII",310,46,16,B,485);
        right("AXISYMMETRIC RECONSTRUCTION      /      "+label,1852,46,16,SOFT,1000);
        line(68,73,1784);
        text(title,66,137,49,TEXT,890);right(note,1852,131,26,TEXT,850);
    }
    void footer(String note){
        text(note,68,980,21,B,1784);line(68,1004,1784);
        text("Four annuli, sixteen cells each. No physical validation or food safety assessment.",68,1046,17,SOFT,774);
        right("Alex Nicholson    /    Developed with substantial AI assistance from OpenAI Codex and ChatGPT",1852,1046,17,SOFT,959);
    }
    void cup(Cup.Body b,Field field,int cx,int base,double rel){
        var shade=new Cup.View("temperature","","",new int[]{0x45585d,0x45585d},0,1,"");
        cup(b,field.slug.equals("pressure")?shade:field.style(),cx,base,rel);
    }
    static double x(double r){return r/hypot(1,Cup.CUT);}
    static double z(double r,double h){return Cup.COS*h+Cup.SIN*Cup.CUT*x(r);}
    void pressure(Key key,int cx,int base,Field f){
        // Colour only measured open gaps on the section plane. Keep borders inside each opening.
        for(var r:slabs.get(key))if(!r.get("gauge_kPa").isEmpty()){
            double lo=d(r,"high_mm"),hi=d(r,"next_mm");
            if(hi<=lo)continue;
            var color=f.style().sample((d(r,"gauge_kPa")+pLimit)/(2*pLimit));
            for(var sign:new int[]{-1,1}){
                double a=d(r,"inner_mm"),b=d(r,"outer_mm");
                var poly=new Path2D.Double();
                for(int j=0;j<4;j++){
                    double radius=sign*(j==1||j==2?b:a),h=j>1?lo:hi;
                    double xx=cx+x(radius)*scale,yy=base-z(radius,h)*scale;
                    if(j==0)poly.moveTo(xx,yy);else poly.lineTo(xx,yy);
                }
                poly.closePath();g.setColor(new Color(color));g.fill(poly);
                var clip=g.getClip();g.clip(poly);g.setColor(new Color(BG));
                g.setStroke(new BasicStroke(1.35f));
                for(double radius:new double[]{sign*a,sign*b})if(radius!=0)
                    g.draw(new Line2D.Double(cx+x(radius)*scale,base-z(radius,lo)*scale,
                                           cx+x(radius)*scale,base-z(radius,hi)*scale));
                g.setClip(clip);
            }
        }
    }
    void ruler(int cx,int base){
        int xx=cx-401;
        for(int h=0;h<=ceiling;h+=max(10,10*(int)ceil(ceiling/60))){
            int y=(int)round(base-scale*Cup.COS*h);
            right(""+h,xx,y+6,17,FAINT,38);box(xx+8,y,11,1,FAINT);
        }
        right("mm",xx+7,base+36,16,FAINT,40);
    }
    void legend(Field f,int y){
        if(f.palette!=null){
            for(int i=0;i<600;i++)box(68+i,y,1,13,f.style().sample(i/599.));
            for(int j=0;j<3;j++){
                double val=f.low+(f.high-f.low)*j/2;
                text(fmt("%.1f %s",val,f.units),68+j*260,y+43,19,SOFT,143);
            }
        }else{
            box(68,y,18,18,0xefcc97);text("Material",101,y+16,20,TEXT,160);
            box(270,y,18,18,0x879598);text("Tin section",303,y+16,20,TEXT,147);
            box(495,y,3,19,TEXT);text("Ring divider",511,y+16,20,TEXT,172);
        }
        text(f.caption,745,y+16,21,TEXT,1100);
        text("Vertical rules indicate grid divisions only. Separate releases start afresh at each Phase VI time.",745,y+48,19,SOFT,1100);
    }
    void plate(double t,Field f)throws IOException{
        begin(preview?1:2);
        String name=frames.get(new Key("closed",t,10)).get("plate")+"-"+f.slug+".png";
        var m=frames.get(new Key("closed",t,10));
        header(f.title,m.get("title")+"     /     "+time(t)+"     +     10 ms","SECTION "+m.get("plate"));
        box(960,167,1,667,LINE);
        String[] fields={"MEAN TOP","MAX   | SHIFT |","BASE REACTION","FAILED BONDS"};
        for(int j=0;j<2;j++){
            int left=68+920*j,cx=510+920*j;
            var key=new Key(ARMS[j],t,10);var r=frames.get(key);
            text(LABEL[j],left,209,26,j==0?A:B,440);
            right(fmt("Axis %.2f   /   Rim %.2f mm",d(r,"centre_mm"),d(r,"rim_mm")),left+864,209,21,SOFT,370);
            cup(body(key,f),f,cx,682,1);ruler(cx,682);
            if(f.slug.equals("pressure"))pressure(key,cx,682,f);
            String[] values={fmt("%.3f mm",d(r,"mean_top_mm")),fmt("%.3f mm",d(r,"max_shift_mm")),
                fmt("%.4g N",d(r,"base_N")),r.get("broken")+" / "+r.get("bonds")};
            for(int col=0;col<4;col++){
                int at=left+col*221;
                text(fields[col],at,779,16,SOFT,190);text(values[col],at,824,33,TEXT,206);
            }
        }
        line(68,851,1784);legend(f,880);
        footer(d(m,"max_shift_mm")>30?"Extreme motion in the sealed model. The gas law persists beyond the tin rim. Mean top includes lift and cannot measure expansion alone.":
            "Rigid translation. Mean top is area-weighted and includes open gaps and any lift above the base. The pressure footprint is assumed.");
        var file=finish(name,true);
        if(f.palette!=null)for(int j=0;j<2;j++){
            var key=new Key(ARMS[j],t,10);
            for(var row:slabs.get(key)){
                boolean gap=f.slug.equals("pressure");
                if(gap&&row.get("gauge_kPa").isEmpty())continue;
                double lo=d(row,gap?"high_mm":"low_mm"),hi=d(row,gap?"next_mm":"high_mm");
                if((hi-lo)*scale*factor*Cup.COS<4)continue;
                double t0=gap?d(row,"gauge_kPa"):f.scalar(row);
                int tone=f.style().sample((t0-f.low)/(f.high-f.low));
                for(int sign:new int[]{-1,1}){
                    double radius=sign*(d(row,"inner_mm")+d(row,"outer_mm"))*.5;
                    int u=(int)floor(factor*(510+920*j+x(radius)*scale));
                    int v=(int)floor(factor*(682-z(radius,(lo+hi)*.5)*scale));
                    if((file.getRGB(u,v)&0xffffff)!=tone)throw new IOException("Probe mismatch "+name+" "+u+","+v);
                    if(gap)chamberProbes++;else probes++;
                }
            }
        }
    }
    BufferedImage write(BufferedImage output,Path path)throws IOException{
        if(Files.exists(path)||!ImageIO.write(output,"png",path.toFile()))throw new IOException("Write "+path);
        var decodedImage=ImageIO.read(path.toFile());
        if(decodedImage==null||decodedImage.getWidth()!=output.getWidth()||decodedImage.getHeight()!=output.getHeight())
            throw new IOException("Failed readback "+path);
        decoded++;
        return decodedImage;
    }
    BufferedImage finish(String name,boolean pair)throws IOException{
        g.dispose();
        BufferedImage result=write(image,pair?dest.resolve(factor==2?"UHD":"HD").resolve(name):dest.resolve(name));
        if(pair&&factor==2){
            var small=new BufferedImage(1920,1080,BufferedImage.TYPE_INT_RGB);
            var gg=small.createGraphics();
            gg.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            gg.drawImage(result,0,0,1920,1080,null);
            gg.dispose();write(small,dest.resolve("HD").resolve(name));
        }
        return result;
    }
    void comparison()throws IOException{
        begin(preview?1:2);
        header("At oven removal","One geometry test from each Phase VI arm","1200 s");
        String[] caps={"Phase V    /    original","Phase VI    /    before release","Phase VII    /    after 10 ms"};
        for(int col=0;col<3;col++){
            int left=69+604*col;
            line(left,167,570);
            text(caps[col],left,207,24,col==2?B:TEXT,540);
            for(int side=0;side<2;side++){
                String arm=ARMS[side];
                var b=col==2?body(new Key(arm,1200,10),GEOM):past.get(id(col==0?"V":"VI",arm,1200));
                int at=237+359*side;
                text(side==0?"A":"B",left,at+28,28,side==0?A:B,39);
                cup(b,GEOM,left+292,at+295,.625);
                right(fmt("Centre %.2f mm   /   Rim %.2f mm",b.height(0),b.height(3)),left+550,at+344,18,SOFT,474);
                line(left,at+356,570);
            }
        }
        footer("A uninterrupted    /    B door intervention. Red marks historical wall release. Vertical lines are grid markers. The sealed law extrapolates above the tin.");
        finish("Comparisons.png",false);
    }
    void onset()throws IOException{
        begin(preview?1:2);
        header("Where the probes begin","Thermal history of the uninterrupted arm","PHASE VI    /    BEFORE RELEASE");
        double[] marks={0,120,160.5,165.75,555,1200,1500};
        for(int j=0;j<marks.length;j++){
            double t=marks[j];
            var b=past.get(id("VI","closed",t));
            var m=frames.get(new Key("closed",t,0));
            int left=68+448*(j%4),top=168+393*(j/4);
            line(left,top,430);
            text(time(t),left,top+44,33,TEXT,177);right(m.get("title"),left+429,top+43,19,B,250);
            cup(b,new Cup.View("links","Links","",null,0,0,""),left+215,top+298,.51);
            text(fmt("%.3f mm",d(m,"source_mm")),left,top+360,21,SOFT,145);
            right(m.get("chambers")+(i(m,"chambers")==1?" opening":" openings")+"    /    "+m.get("edges")+(i(m,"edges")==1?" link":" links"),left+423,top+360,19,SOFT,270);
        }
        line(1412,561,430);
        text("VI gas graph",1412,612,34,TEXT,420);
        box(1413,652,18,18,Cup.ISOLATED);text("Isolated opening",1447,669,22,SOFT,386);
        box(1413,699,18,18,Cup.LINKED);text("Opening with a gas route",1447,716,22,SOFT,386);
        text("The first gas path does not establish",1413,790,21,TEXT,426);
        text("that the gas pressure is uniform or",1413,824,21,TEXT,426);
        text("that material can carry shear.",1413,858,21,TEXT,426);
        footer("Depth averages the full bore. Thin slits may be invisible. These pre-release connections do not identify the active paths after motion.");
        finish("Onset.png",false);
    }
    void sheet()throws IOException{
        begin(preview?1:2);
        header("Eleven independent releases","Each pair shows 10 ms of motion","MATCHED THERMAL HISTORIES");
        int at=0;
        for(double t:times){
            int left=70+452*(at%4),top=170+257*(at/4);
            var m=frames.get(new Key("closed",t,10));
            line(left,top,422);
            text(time(t),left,top+40,32,TEXT,142);right(m.get("title"),left+422,top+38,18,B,266);
            for(int j=0;j<2;j++){
                var key=new Key(ARMS[j],t,10);
                int x=left+106+210*j;
                cup(body(key,GEOM),GEOM,x,top+180,.263);
                text(fmt("%s    %.3f mm",j==0?"A":"B",d(frames.get(key),"mean_top_mm")),x-80,top+227,20,j==0?A:B,186);
            }
            at++;
        }
        line(1426,684,422);text("How to read",1426,729,32,TEXT,413);
        text("A     Uninterrupted oven",1426,771,21,A,416);
        text("B     Door open from 480 to 500 s",1426,807,21,B,416);
        text("Each clock marks a Phase VI state.",1426,856,19,SOFT,416);
        text("Numbers report mean top elevation",1426,885,19,SOFT,416);
        text("after independent rigid translations.",1426,914,19,SOFT,416);
        footer("Maxima belong to Phase VI. Extreme motion above the rim exposes a limit of the sealed test. Vertical lines mark grid divisions only.");
        finish("Sections.png",false);
    }
    void cup(Cup.Body b,Cup.View view,int cx,int base,double rel){
        double u=scale*rel;
        int w=2*(int)ceil(34*u+2),top=(int)ceil(447*rel+3),h=top+(int)ceil(5*u+4);
        var drawing=Cup.draw(w*factor,h*factor,top*factor,u*factor,b,view,BG);
        g.drawImage(drawing,cx-w/2,base-top,w,h,null);
    }
    void loads()throws IOException{
        begin(preview?1:2);
        header("Where does the load go?","Removal at 1200 s    /    Uninterrupted oven","BODY FORCES    /    A");
        Key key=new Key("closed",1200,10);
        Field field=fields.get(2);
        for(int j=0;j<2;j++){
            int x=68+568*j;
            var k=j==0?new Key(key.arm,key.s,0):key;
            line(x,173,543);
            text(j==0?"Before release":"After 10 ms",x,213,25,TEXT,260);
            right(j==0?"Reference":"Upward positive",x+535,210,18,SOFT,240);
            cup(body(k,field),field,x+266,516,.625);
        }
        text("Vertical shift",68,602,21,SOFT,200);
        for(int j=0;j<540;j++)box(362+j,585,1,18,field.style().sample(j/539.));
        right(fmt("%.1f mm",field.low),340,603,20,TEXT,150);
        text(fmt("+%.1f mm",field.high),926,603,20,TEXT,189);
        int left=1232;
        line(left,173,620);
        text("Inter-ring bonds at 10 ms",left,213,25,TEXT,618);
        text("BODIES",left,256,16,SOFT,153);
        right("AREA mm²",1546,256,16,SOFT,139);right("SHEAR kPa",1717,256,16,SOFT,151);right("LOAD N",1851,256,16,SOFT,128);
        var links=bonds.getOrDefault(key,List.of()).stream().sorted(Comparator.comparingDouble(
            (Map<String,String> a)->d(a,"area_m2")).reversed()).toList();
        int n=min(12,links.size());
        for(int j=0;j<n;j++){
            var b=links.get(j); int y=287+25*j;
            boolean broken=i(b,"broken")==1;
            int c=broken?RED:A;
            text(b.get("left")+" ↔ "+b.get("right"),left,y,19,TEXT,137);
            right(fmt("%.3f",1e6*d(b,"area_m2")),1546,y,19,SOFT,139);
            right(broken?"Failed":fmt("%+.4g",d(b,"shear_Pa")/1000),1717,y,19,c,151);
            right(fmt("%+.4g",d(b,"force_N")),1851,y,19,c,128);
        }
        text(n+" of "+links.size()+" bonds by initial area. Signs refer to the left body.",left,599,18,SOFT,615);
        line(68,634,1784);
        text("Heaviest piece in each ring at 10 ms",68,677,28,TEXT,854);
        right("Forces in N    /    Reaction includes the base and neighbouring faces",1852,675,21,SOFT,850);
        String[] labels={"RING","BODY","SHIFT mm","VELOCITY m/s","PRESSURE","SHEAR","REACTION","GRAVITY","SUM"};
        int[] xs={128,290,517,734,970,1174,1407,1622,1852};
        for(int j=0;j<xs.length;j++)right(labels[j],xs[j],725,16,SOFT,175);
        int j=0;
        for(int ring=0;ring<4;ring++){
            int r=ring;
            var b=bodies.get(key).stream().filter(o->i(o,"ring")==r).max(Comparator.comparingDouble(o->d(o,"weight_N"))).orElseThrow();
            double reaction=d(b,"base_N");
            for(var q:read("chambers"))if(new Key(q).equals(key))
                reaction+=d(q,"contact_N")*((i(q,"upper")==i(b,"body")?1:0)-(i(q,"lower")==i(b,"body")?1:0));
            double gas=d(b,"pressure_N"),shear=d(b,"shear_N"),w=d(b,"weight_N");
            String[] row={""+ring,b.get("body"),fmt("%+.4f",d(b,"displacement_m")*1000),
                fmt("%+.5g",d(b,"velocity_ms")),fmt("%+.5g",gas),fmt("%+.5g",shear),
                fmt("%+.5g",reaction),fmt("%+.5g",-w),fmt("%+.5g",gas+shear+reaction-w)};
            for(int col=0;col<row.length;col++)right(row[col],xs[col],766+41*j,23,col==8?B:TEXT,183);
            j++;
        }
        text("Bond stresses average the assumed interface and cannot resolve local stress concentrations. See the inspector for every body.",68,932,19,SOFT,1782);
        footer("Extreme motion in the sealed test. Vertical rules mark grid divisions only. The assumed bonds can break. Their strengths remain unmeasured.");
        finish("Loads.png",false);
    }
    void motion()throws IOException{
        begin(preview?1:2);
        header("The first ten milliseconds","Independent release from 1200 s","SEALED TEST    /    DISPLACEMENT");
        var f=fields.get(2);
        int col=0;
        for(int ms:new int[]{0,1,5,10}){
            int left=68+451*col++;
            line(left,173,426);
            text(ms+" ms",left,222,33,TEXT,130);
            for(int j=0;j<2;j++){
                var key=new Key(ARMS[j],1200,ms);
                int y=235+j*330;
                var m=frames.get(key);
                text(j==0?"A":"B",left,y+57,27,j==0?A:B,47);
                cup(body(key,f),f,left+214,y+250,.535);
                text(fmt("Top %.2f mm",d(m,"mean_top_mm")),left,y+303,19,SOFT,162);
                right(m.get("broken")+" / "+m.get("bonds")+" failed",left+423,y+303,19,SOFT,192);
                line(left,y+321,427);
            }
        }
        text("A uninterrupted    /    B door intervention",68,932,19,TEXT,550);
        right(fmt("%.1f mm",f.low),819,932,18,SOFT,154);
        for(int j=0;j<540;j++)box(843+j,917,1,14,f.style().sample(j/539.));
        text(fmt("+%.1f mm",f.high),1408,932,18,SOFT,151);
        right("Upward positive",1852,932,19,TEXT,261);
        footer("Mean top includes airborne motion. Vertical rules mark annuli. The sealed law still acts outside the cookware. Such ejection is unverified.");
        finish("Motion.png",false);
    }
    void run()throws IOException{
        Files.createDirectory(dest.resolve("HD"));
        if(!preview)Files.createDirectory(dest.resolve("UHD"));
        sheet();comparison();onset();loads();motion();
        for(double t:times)if(!preview||t==1200)for(var field:fields)plate(t,field);
        if(probes==0||chamberProbes==0)throw new IOException("Empty projection audit");
        log.append(fmt("Scale at 1920 width %.12f px/mm, z ceiling %.1f mm%n",scale,ceiling));
        log.append("Sheet factors 0.263 for Sections, 0.625 for Comparisons and Loads, 0.51 for Onset, 0.535 for Motion.\n");
        log.append("Decoded PNGs "+decoded+"\nExact RGB samples on translated material "+probes+
                   "\nExact RGB samples in open chambers "+chamberProbes+"\n");
        Files.writeString(dest.resolve("projection.txt"),log.toString());
        System.out.print(log);
    }
    public static void main(String[] args)throws IOException{
        ImageIO.setUseCache(false);
        new ReleaseAtlas(Path.of(args[0]),args[1].equals("preview")).run();
    }
}
