package org.gastronomica.cli;

import org.gastronomica.*;
import org.gastronomica.forming.Sheet;
import org.gastronomica.layered.LayeredOven;
import org.gastronomica.layered.LayeredOven.Layer;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/** Recipe and recording client. All mass, energy, geometry and phase evolution is in Core. */
public final class LayersStudy {
    private LayersStudy() {}
    static final double AREA = .30*.20;
    static final Ingredient GRATED = new Ingredient("aged_curd",
        Map.of(WATER,.314,PROTEIN,.324,FAT,.297,SALT,.016,OTHER,.049),
        0,0,0,5.3,.05,.001,850,0,30,0,75);
    static final String PREP_HEADER = "t,kg,tempC,water,fat,gel,hydration,denatured,brown,uniformity,evapG,particleMm,panC,viscosity,work,thicknessMm,lengthMm,widthMm,strain,stress,stage,stirring,liquidFatKg,dispersed,softening,gluten,cpJPerK,inputKg,inputJ,heatJ,roomJ,vaporJ,residualJ,powerW,proteinKg,starchKg,action";
    static final String CELLS = "t,layer,cell,kind,loMm,hiMm,kg,tempC,water,fat,gel,hydration,denatured,brown,melt,dishC,evapG,cpJPerK,starchKg,proteinKg,gluten,activity,peakC";
    static final String BALANCE = "t,kg,waterKg,meanC,initialKg,initialJ,storedJ,lowHeatJ,highHeatJ,conversionJ,vaporJ,netEvapKg,dishJ,dishInputJ,dishC,residualKg,residualJ";
    static class Csv implements AutoCloseable {
        private final BufferedWriter out;
        private final int fields;
        Csv(Path path,String header) throws IOException {
            fields=header.split(",").length;
            out=Files.newBufferedWriter(path,StandardOpenOption.CREATE_NEW);
            out.write(header+"\n");
        }
        void row(Object... values) throws IOException {
            if(values.length!=fields) throw new IllegalStateException("Column count");
            for(int i=0;i<values.length;i++){
                if(values[i] instanceof Double v && !Double.isFinite(v)) throw new ArithmeticException("Nonfinite recording");
                if(i>0) out.write(',');
                out.write(values[i].toString());
            }
            out.write('\n');
        }
        @Override public void close() throws IOException {out.close();}
    }

    private static void sauce(Path dir,String name,Sauces.Result result) throws IOException {
        try(Csv f=new Csv(dir.resolve(name+".csv"),PREP_HEADER)){
            for(var s:result.series()){
                var a=s.food();var x=a.texture();var l=a.ledger();
                f.row(s.seconds(),a.massKg(),a.temperatureC(),a.moisture(),a.kg(FAT)/a.massKg(),
                    x.gelatinized(),x.hydration(),x.denatured(),a.sensory().browning(),x.uniformity(),
                    1000*l.evaporatedKg(),1000*a.particleSizeM(),s.vesselC(),s.viscosityRatio(),s.stirring(),
                    0,0,0,0,0,s.event(),s.stirring(),a.liquidFatKg(),x.dispersed(),s.softening(),x.gluten(),
                    a.heatCapacityJPerK(),l.inputKg(),s.inputJ(),s.heatJ(),s.roomJ(),l.vaporEnthalpyJ(),s.residualJ(),
                    s.powerW(),a.kg(PROTEIN),a.kg(STARCH),s.action());
            }
        }
        checkpoint(dir,name,result.batch());
    }
    static void checkpoint(Path dir,String name,Mixture m)throws IOException{
        byte[] bytes=m.save();
        if(!Arrays.equals(bytes,Mixture.restore(bytes).save()))throw new IllegalStateException("Checkpoint round trip");
        Files.write(dir.resolve(name+".gmst"),bytes,StandardOpenOption.CREATE_NEW);
    }
    public static void prepare(Path dir, Map<String,Double> p) throws IOException {
        double step=p.get("prepStep"),stir=p.get("stir");
        sauce(dir,"ragu",Sauces.ragu(p.get("watts"),stir,step));
        sauce(dir,"white",Sauces.white(p.get("flourG"),p.get("doses").intValue(),stir,step));
        var r=Ribbon.run(p.get("eggG"),p.get("gapMm"),p.get("knead"),p.get("halfLife"),step);
        try(Csv f=new Csv(dir.resolve("pasta.csv"),PREP_HEADER)){
            for(var s:r.series()){
                var a=s.food();var x=a.texture();var l=a.ledger();
                double inlet=s.inputJ();
                if(abs(inlet-a.unfrozenEnthalpyJ())>1e-8)throw new ArithmeticException("Isolated sheet energy");
                f.row(s.second(),a.massKg(),a.temperatureC(),a.moisture(),a.kg(FAT)/a.massKg(),
                    x.gelatinized(),x.hydration(),x.denatured(),a.sensory().browning(),x.uniformity(),0,
                    1000*a.particleSizeM(),0,0,s.work(),s.mm(),s.lengthMm(),s.widthMm(),s.strain(),
                    s.stress(),s.event(),0,a.liquidFatKg(),x.dispersed(),0,x.gluten(),a.heatCapacityJPerK(),
                    l.inputKg(),inlet,0,0,0,a.unfrozenEnthalpyJ()-inlet,0,a.kg(PROTEIN),a.kg(STARCH),s.event());
            }
        }
        try(Csv f=new Csv(dir.resolve("cuts.csv"),"piece,lengthM,widthM,thicknessM,kg,enthalpyJ,strain,stress")){
            int i=0;
            List<Sheet> all=new ArrayList<>(r.pieces());all.add(r.trim());
            for(Sheet s:all){
                String name=i==5?"trim":"sheet"+i;
                checkpoint(dir,name,s.material());
                f.row(name,s.lengthM(),s.widthM(),s.thicknessM(),s.food().massKg(),s.food().unfrozenEnthalpyJ(),
                    s.logStrain(),s.normalizedStress());
                i++;
            }
        }
        checkpoint(dir,"cheese",new Mixture(Ribbon.PARAMETERS).add(GRATED,.080,8));
    }

    static TreeMap<String,Double> defaults(){
        return new TreeMap<>(Map.ofEntries(Map.entry("eggG",150.),Map.entry("gapMm",1.10),Map.entry("knead",.8),
            Map.entry("halfLife",1.5),Map.entry("watts",265.),Map.entry("stir",.7),Map.entry("flourG",50.),
            Map.entry("doses",5.),Map.entry("prepStep",1.),Map.entry("oven",180.),Map.entry("bake",1800.),
            Map.entry("rest",900.),Map.entry("dt",.5),Map.entry("grid",1.),Map.entry("collapse",1.),
            Map.entry("contact",0.),Map.entry("mobility",1e-10),Map.entry("wait",0.)));
    }

    static Mixture read(Path dir,String id) throws IOException {
        Path file=dir.resolve(id+".gmst");
        if(Files.size(file)>8192) throw new IOException("Oversized checkpoint "+id);
        return Mixture.restore(Files.readAllBytes(file));
    }
    record Stack(List<Layer> layers,double coolingJ) {}
    static Stack assemble(Path in, Path out, Map<String,Double> p) throws IOException {
        int grid=p.get("grid").intValue();
        double wait=p.get("wait");
        var r=read(in,"ragu");var w=read(in,"white");var g=read(in,"cheese");
        double before=r.observe().unfrozenEnthalpyJ()+w.observe().unfrozenEnthalpyJ();
        var room=new Environment(22,1.5,0,.5);
        r.advance(wait,room);w.advance(wait,room);
        double cooling=r.observe().unfrozenEnthalpyJ()+w.observe().unfrozenEnthalpyJ()-before;
        var layers=new ArrayList<Layer>();
        var base=r.split(.10);
        layers.add(new Layer("ragu",base,base.observe().volumeM3()/AREA,2*grid));
        for (int i=0;i<5;i++) {
            var sheet=read(in,"sheet"+i);
            double h=sheet.observe().volumeM3()/AREA;
            if(abs(1000*h-p.get("gapMm"))>1e-9)throw new IllegalArgumentException("Sheet coverage");
            layers.add(new Layer("pasta",sheet,h,2*grid));
            int count=5-i;
            Mixture[] sources={r,w,g};
            String[] ids={"ragu","white","cheese"};
            for (int j=0;j<3;j++){
                Mixture m=count==1?sources[j]:sources[j].split(1.0/count);
                layers.add(new Layer(ids[j],m,m.observe().volumeM3()/AREA,(j==2?2:4)*grid));
            }
        }
        try(Csv f=new Csv(out.resolve("transfer.csv"),"layer,kind,source,sourceSeconds,kg,tempC,waterKg,proteinKg,fatKg,starchKg,gel,hydration,gluten,denatured,enthalpyJ,mm,cells,sourceSHA256")){
            double kg=0,h=0;
            for(int j=0;j<layers.size();j++){
                Layer layer=layers.get(j);var m=layer.load().observe();
                String source=layer.id().equals("pasta")?"sheet"+((j-1)/4):layer.id();
                f.row(j,layer.id(),source,m.seconds(),m.massKg(),m.temperatureC(),m.kg(WATER),m.kg(PROTEIN),m.kg(FAT),
                    m.kg(STARCH),m.texture().gelatinized(),m.texture().hydration(),m.texture().gluten(),
                    m.texture().denatured(),m.unfrozenEnthalpyJ(),layer.thicknessM()*1000,layer.cells(),hash(in.resolve(source+".gmst")));
                kg+=m.massKg();h+=m.unfrozenEnthalpyJ();
            }
            double err=kg,heat=h-cooling;
            for(String id:List.of("ragu","white","cheese","sheet0","sheet1","sheet2","sheet3","sheet4")){
                var m=read(in,id).observe();
                err-=m.massKg();heat-=m.unfrozenEnthalpyJ();
            }
            if(!(abs(err)<1e-12 && abs(heat)<1e-7))throw new ArithmeticException("Portioning ledger");
        }
        return new Stack(List.copyOf(layers),cooling);
    }

    static void solve(Path out,Stack stack,Map<String,Double> p, boolean comparison)throws IOException{
        var layers=stack.layers();
        int bake=p.get("bake").intValue(), stop=bake+p.get("rest").intValue();
        double set=comparison?160:p.get("oven");
        var oven=new LayeredOven(layers,AREA,p.get("dt"),LayeredOven.Dish.stainless(),
            new Transport(p.get("mobility"),25000,0,true),p.get("contact"),p.get("collapse"));
        try(Csv f=new Csv(out.resolve(comparison?"cool.csv":"cells.csv"),CELLS);
            Csv g=new Csv(out.resolve(comparison?"cool-balance.csv":"balance.csv"),BALANCE)){
            for(int t=0;t<=stop;t+=10){
                if(t>0){ if(t<=bake)oven.bake(10,set);else oven.rest(10,22); }
                var profile=oven.observe();var balance=profile.balance();var dish=oven.ledger();
                if(!(abs(dish.residualKg())<1e-10 && abs(dish.residualJ())<1e-5))
                    throw new ArithmeticException("Open inventory at "+t+" s");
                var geom=profile.geometry();
                double net=balance.evaporatedKg()-balance.condensedKg();
                for(int c=0;c<profile.cells().size();c++){
                    var cell=profile.cells().get(c);int idx=oven.layerIndex(c);
                    var a=cell.food();var x=a.texture();double fat=a.kg(FAT);
                    if(t==0) verifyTransfer(layers.get(idx),a);
                    f.row(t,idx,c,layers.get(idx).id(),1000*geom.faceM(c),1000*geom.faceM(c+1),
                        a.massKg(),a.temperatureC(),a.moisture(),fat/a.massKg(),x.gelatinized(),x.hydration(),
                        x.denatured(),a.sensory().browning(),fat>0?a.liquidFatKg()/fat:0,dish.dishC(),1000*net,
                        a.heatCapacityJPerK(),a.kg(STARCH),a.kg(PROTEIN),x.gluten(),cell.activity(),cell.peakC());
                }
                g.row(t,profile.massKg(),profile.waterKg(),profile.meanC(),balance.initialKg(),balance.initialJ(),
                    balance.storedJ(),balance.lowHeatJ(),balance.highHeatJ(),balance.conversionJ(),balance.vaporJ(),
                    net,dish.dishStoredJ(),dish.dishInputJ(),dish.dishC(),dish.residualKg(),dish.residualJ());
            }
        }
    }
    // Intensive state variables are copied. Derived texture scores may round differently at smaller masses.
    private static boolean sameHistory(Observation.Texture x, Observation.Texture y){
        return x.gelatinized()==y.gelatinized() && x.hydration()==y.hydration() && x.gluten()==y.gluten()
            && x.uniformity()==y.uniformity() && x.coagulated()==y.coagulated()
            && x.denatured()==y.denatured() && x.dispersed()==y.dispersed();
    }
    private static void verifyTransfer(Layer layer,Observation cell) {
        Observation bulk=layer.load().observe();
        if(!(abs(bulk.temperatureC()-cell.temperatureC())<1e-10 && sameHistory(bulk.texture(),cell.texture()) && cell.seconds()==bulk.seconds()
                && abs(bulk.unfrozenEnthalpyJ()-cell.unfrozenEnthalpyJ()*layer.cells())<1e-7))
            throw new ArithmeticException("Transfer of "+layer.id()+" changed thermal or chemical history");
        for(Component c:Component.values()){
            if(abs(bulk.kg(c)-cell.kg(c)*layer.cells())>1e-12)
                throw new ArithmeticException("Transfer of "+c+" changed a constituent");
        }
    }

    static String hash(Path p)throws IOException {
        try {
            var md=MessageDigest.getInstance("SHA-256");
            try(var in=Files.newInputStream(p)){
                byte[] buf=new byte[65536];int n;
                while((n=in.read(buf))!=-1)md.update(buf,0,n);
            }
            return HexFormat.of().formatHex(md.digest());
        } catch(NoSuchAlgorithmException e) {throw new AssertionError(e);}
    }
    static void saveConfig(Path out, Map<String,Double> p)throws IOException{
        var text=new StringBuilder();
        p.forEach((k,v)->text.append(k).append('=').append(v).append('\n'));
        Files.writeString(out.resolve("config.txt"),text.toString(),StandardOpenOption.CREATE_NEW);
    }

    private static Map<String,Double> parse(List<String> args){
        var p=defaults();Set<String> seen=new HashSet<>();
        for(String arg:args){
            String[] kv=arg.split("=",-1);
            if(kv.length!=2 || !p.containsKey(kv[0]) || !seen.add(kv[0]))
                throw new IllegalArgumentException("Unknown or duplicate setting "+arg);
            double value=Double.parseDouble(kv[1]);
            if(!Double.isFinite(value))throw new IllegalArgumentException("Nonfinite value");
            p.put(kv[0],value);
        }
        bounds(p,"doses",1,5,1);bounds(p,"oven",120,220,0);bounds(p,"bake",10,3600,10);
        bounds(p,"rest",0,1800,10);bounds(p,"dt",.125,1,0);bounds(p,"grid",1,4,1);
        bounds(p,"mobility",0,1e-8,0);bounds(p,"contact",0,.01,0);bounds(p,"collapse",0,1,0);
        bounds(p,"wait",0,3600,1);bounds(p,"stir",0,1,0);bounds(p,"flourG",30,70,0);
        bounds(p,"eggG",120,175,0);bounds(p,"knead",0,1,0);bounds(p,"halfLife",.1,60,0);
        bounds(p,"gapMm",.7,1.6,0);bounds(p,"watts",150,350,0);
        if(!List.of(1.,.5,.25).contains(p.get("prepStep")))throw new IllegalArgumentException("prepStep must be 1, 0.5 or 0.25");
        return p;
    }
    private static void bounds(Map<String,Double> p,String key,double low,double high,int increment){
        double v=p.get(key);
        if (v<low || v>high || (increment>0 && v%increment!=0))
            throw new IllegalArgumentException("Check "+key+" range "+low+" to "+high+(increment>0?" by "+increment:""));
    }

    static List<String> inventory(boolean prepared) {
        List<String> names=new ArrayList<>(List.of("config.txt","white.csv","ragu.csv","pasta.csv","cuts.csv",
            "ragu.gmst","white.gmst","cheese.gmst","sheet0.gmst","sheet1.gmst","sheet2.gmst",
            "sheet3.gmst","sheet4.gmst","trim.gmst"));
        if(!prepared)names.addAll(List.of("transfer.csv","cells.csv","cool.csv","balance.csv","cool-balance.csv"));
        return names.stream().sorted().toList();
    }
    static String manifest(Path dir,boolean prepared)throws IOException{
        StringBuilder s=new StringBuilder();
        for(String name:inventory(prepared)){
            Path path=dir.resolve(name);
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Missing file "+name);
            s.append(hash(path)).append("  ").append(name).append('\n');
        }
        return s.toString();
    }
    static Map<String,Double> verify(Path dir,boolean prepared)throws IOException{
        var sums=dir.resolve("SHA256SUMS");
        if(Files.size(sums)>4096 || !manifest(dir,prepared).equals(Files.readString(sums)))
            throw new IOException("Recording manifest mismatch");
        if(Files.size(dir.resolve("config.txt"))>4096)throw new IOException("Overlong configuration");
        var lines=Files.readAllLines(dir.resolve("config.txt"));
        if(lines.size()!=defaults().size())throw new IOException("Incomplete configuration");
        return parse(lines);
    }

    /** Either compose both stages, or stop after preparation and later load its checkpoints. */
    public static void run(String[] args,PrintStream out)throws IOException{
        if(args.length==2 && args[1].equals("list")){
            out.println("prepare OUTPUT [key=value ...] | bake PREPARED OUTPUT | run OUTPUT [key=value ...] | replay PREVIOUS OUTPUT");
            defaults().forEach((k,v)->out.println(k+"="+v));
            return;
        }
        if(args.length<3)throw new IllegalArgumentException("Use --layers list for options");
        String mode=args[1];
        boolean prep=mode.equals("prepare"), bake=mode.equals("bake"), replay=mode.equals("replay");
        if(!(prep || bake || replay || mode.equals("run")) || ((bake||replay) && args.length!=4))
            throw new IllegalArgumentException("Use --layers list for options");
        Path in=bake||replay?Path.of(args[2]):null;
        Map<String,Double> p=in==null?parse(Arrays.asList(args).subList(3,args.length)):verify(in,bake);
        Path dir=Path.of(args[in==null?2:3]).toAbsolutePath();
        Files.createDirectories(dir.getParent());
        Files.createDirectory(dir);
        if(bake){
            for(String name:inventory(true)) Files.copy(in.resolve(name),dir.resolve(name));
            if(!manifest(dir,true).equals(Files.readString(in.resolve("SHA256SUMS"))))throw new IOException("Source changed while copying");
        }else{
            saveConfig(dir,p);
            prepare(dir,p);
        }
        if(!prep){
            var stack=assemble(dir,dir,p);
            solve(dir,stack,p,false);
            solve(dir,stack,p,true);
        }
        if(replay)for(String name:inventory(false))
            if(Files.mismatch(dir.resolve(name),in.resolve(name))!=-1)throw new IOException("Replay diverged in "+name);
        String result=manifest(dir,prep);
        Files.writeString(dir.resolve("SHA256SUMS"),result,StandardOpenOption.CREATE_NEW);
        out.println((replay?"Replayed and matched ":"Recorded ")+inventory(prep).size()+" files. Experimental model. No food safety assessment.");
    }
}
