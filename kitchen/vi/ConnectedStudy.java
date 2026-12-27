import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.*;
import static java.lang.StrictMath.*;

/** Prescribed operators and experimental hypotheses only. */
public final class ConnectedStudy {
    static final String MAIN="closed opened repeat inherited blocked internal legacy_ports legacy_vent "
            +"no_weight no_links soft_face stiff_face narrow wide no_seal thick_seal fixed_area "
            +"weaker_wall stronger_wall high_flow low_flow softer stiffer plain_150 plain_200 plain_240";
    static final double A=ExpansionStudy.CUP.areaM2();
    static String mode(String arm){return arm.endsWith("_door")?arm.substring(0,arm.length()-5):arm;}
    static CavitySystem.Law law(String arm) {
        String a=mode(arm);
        boolean face=!List.of("inherited","legacy_ports","legacy_vent").contains(a);
        double throat=switch(a) {case "inherited","blocked"->0;case "narrow"->3.e-6;case "wide"->3.e-5;default->1.e-5;};
        double seal=switch(a) {case "no_seal"->0;case "thick_seal"->5.e-4;default->1.e-4;};
        double scale=switch(a) {case "soft_face"->.25;case "stiff_face"->4;default->1;};
        return new CavitySystem.Law(face,throat,seal,throat>0&&!a.equals("internal")&&!a.equals("legacy_ports"),
                scale,face&&!a.equals("no_weight")?9.80665:0,face&&!a.equals("no_links")?500:0);
    }
    static AnnularBody body(String arm,double tinC) {return body(arm,tinC,4,16);}
    static AnnularBody.Coupling coupling(String arm,int n) {return SpatialStudy.coupling(mode(arm),n);}
    static SeparationStudy.Case recipe(String arm) {
        return SpatialStudy.recipe(switch(mode(arm)){
            case "weaker_wall"->"weak_wall";case "stronger_wall"->"strong_wall";default->mode(arm);});
    }
    static boolean pulse(String arm) {return arm.equals("opened")||arm.endsWith("_door");}
    static AnnularBody body(String arm,double tinC,int n,int m) {
        var c=recipe(arm);
        return new AnnularBody(SeparationStudy.prepare(c),ExpansionStudy.CUP,tinC,m,c.porosity(),c.law(),
                Transport.defaults(),MoistureMaterial.defaults(),c.mechanics(),coupling(arm,n),law(arm));
    }
    static PrintWriter writer(Path dir,String name,String header) throws IOException {return SpatialStudy.writer(dir,name,header);}
    static void row(PrintWriter w,Object... fields){SpatialStudy.row(w,fields);}
    static final String INPUTS=SpatialStudy.INPUTS+",instant_rewet,exposed,faces,throat_m,seal_m,vent,normal_scale,gravity_ms2,lateral_Pa";
    static final String TRACES=SpatialStudy.TRACES+",in_air_kg,in_vapor_kg,out_air_kg,out_vapor_kg,evap_kg,condensed_kg,dissipation_J,defect_J,shape_loss_J,max_correction_K"
            +",edges,components,links_opened,links_closed,moved_air_kg,moved_vapor_kg,moved_J,max_jump_Pa,face_J,gravity_J,history_peak_Pa,coupling_J";
    static final String FIELDS=SpatialStudy.FIELDS+",group,reaction_Pa,face_stress_Pa,face_J,gravity_J";
    static final Map<String,Map<String,Integer>> events=new LinkedHashMap<>();
    static double depth(AnnularBody a) {
        double sum=0; var r=a.read(); var area=a.areasM2();
        for(int i=0;i<area.length;i++) sum+=area[i]*r.get(i).layers().getLast().highM();
        return sum/A;
    }
    static void output(PrintWriter traces,PrintWriter fields,String arm,AnnularBody a,double temp,boolean door,boolean event) {
        var readings=a.read();
        var geo=a.geometry();
        var h=a.history();
        var r=a.radiiM(); var area=a.areasM2();
        int n=area.length;
        String t=event?Double.toString(a.seconds()):Integer.toString((int)a.seconds());
        var stats=a.communication();
        var faces=new CavitySystem.Face[n][16];
        for(var p:a.faces()) faces[p.ring()][p.cell()]=p;
        double dead=a.cavityLaw().gravityMs2()*a.totals().initialKg()/A;
        double vol=0,move=0,contact=0,free=0,liquid=0,vap=0,air=0,gas=0,pressure=0,peak=0,widest=0;
        double mean=0,mass=0,gap=0,set=0,dry=0,cost=0;
        int broken=0,detached=0;
        double[] heights=new double[n];
        for(int i=0;i<n;i++) {
            var layers=readings.get(i).layers();
            cost+=h.get(i).interfaceJ(); broken+=h.get(i).brokenBands(); detached+=h.get(i).detachedBands();
            heights[i]=layers.getLast().highM();
            vol+=heights[i]*area[i];
            move=max(move,abs(r[i]-.032*i/n));
            for(int j=0;j<layers.size();j++) {
                var l=layers.get(j);
                var g=geo.get(i).get(j);
                double opening=g.gapHighM()-g.gapLowM(),m=l.waterKg()+l.dryKg();
                double dispersed=(l.gasM3()/area[i]-opening)/(l.highM()-l.lowM()-opening);
                liquid+=l.waterKg(); air+=l.airKg(); vap+=l.vaporKg(); gas+=l.gasM3();
                mean+=m*l.c(); mass+=m; set+=l.dryKg()*l.support(); dry+=l.dryKg();
                pressure=max(pressure,l.pressurePa());peak=max(peak,dispersed);widest=max(widest,opening);
                gap+=area[i]*opening; contact+=g.contactM2(); free+=g.freeM2();
                var face=faces[i][j];
                if(event || a.seconds()%20==0) row(fields,arm,t,i,j,r[i],r[i+1],l.lowM(),l.highM(),g.gapLowM(),g.gapHighM(),
                        l.c(),l.waterKg()/m,l.pressurePa(),l.stressPa(),l.support(),l.gelatinized(),l.coagulated(),
                        g.broken()?1:0,g.detached()?1:0,g.contactM2(),g.freeM2(),l.gasM3(),l.dryKg(),l.waterKg(),
                        l.airKg(),l.vaporKg(),l.conductivityWMK(),dispersed,l.elasticJ(),l.enthalpyJ(),g.fractureJ(),l.proteinKg(),l.stiffnessPa(),
                        face==null?-1:face.group(),face==null?0:face.reactionPa(),face==null?0:face.stressPa(),
                        face==null?0:face.energyJ(),dead*(16-j-.5)/16*opening*area[i]);
            }
        }
        var f=a.traffic(); var b=a.totals();
        row(traces,arm,t,temp,readings.getFirst().tinC(),door?1:0,vol/A,heights[0],heights[n-1],
                b.storedKg(),liquid,vap,air,gas,gap,contact,free,pressure,mean/mass,set/dry,broken,detached,move,
                cost,a.shapeJ(),f.heatJ(),f.liquidKg(),f.airKg(),f.vaporKg(),b.heatJ(),b.outJ(),b.inJ(),b.atmosphereJ(),
                b.storageJ(),b.energyErrorJ(),b.massErrorKg(),peak,widest,a.wallLoadPa(),
                b.inAirKg(),b.inVaporKg(),b.outAirKg(),b.outVaporKg(),b.evaporatedKg(),b.condensedKg(),
                b.dissipationJ(),b.endpointDefectJ(),f.shapeLossJ(),f.maxCorrectionK(),
                stats.edges(),stats.components(),stats.linksOpened(),stats.linksClosed(),stats.movedAirKg(),
                stats.movedVaporKg(),stats.movedJ(),stats.maxJumpPa(),stats.faceJ(),stats.gravityJ(),
                stats.peakPa(),a.couplingJ());
    }
    static void trial(String arm,PrintWriter inputs,PrintWriter traces,PrintWriter fields,Set<Integer> requested) {
        var c=recipe(arm);
        var oven=ExpansionStudy.oven(c.oven());
        double tin=SeparationStudy.tin(c,oven);
        oven.place("cup",false);
        var a=body(arm,tin);
        var u=coupling(arm,a.areasM2().length);var f=c.mechanics();
        var law=a.cavityLaw();
        double peak=0;
        var times=new LinkedHashMap<String,Integer>();
        if(requested==null) row(inputs,arm,u.rings(),16,4,f.bands(),c.oven(),c.temp(),c.porosity(),A,c.flour(),c.egg(),c.fluid(),
                c.liquid(),tin,c.law().settingPa(),f.permeabilityM2(),f.diffusivityM2s(),f.separationJm2(),f.adhesionJm2(),
                f.openPerS(),u.shearPa(),u.viscosityPas(),u.radialScale(),u.bridgeM(),u.dampingS(),f.instantRewet()?1:0,u.exposed()?1:0,
                law.faces()?1:0,law.throatM(),law.sealM(),law.vent()?1:0,law.normalScale(),law.gravityMs2(),law.lateralPa());
        for(int i=0;i<=6000;i++) {
            boolean door=pulse(arm) && i>=1920 && i<2000;
            oven.door(door);
            var boundary=ExpansionStudy.ambient(oven.read(),i>=4800);
            if(i%1200==0) {
                var x=AnnularBody.restore(a.save());
                if(!x.read().equals(a.read()) || !x.geometry().equals(a.geometry()) || !x.totals().equals(a.totals()))
                    throw new IllegalStateException("Restore mismatch");
                a=x;
            }
            if(requested==null && (arm.equals("closed") || arm.equals("opened"))) {
                double d=depth(a);
                if(d>peak) { peak=d; times.put("peak",i); }
                if(!times.containsKey("first_break") && !a.faces().isEmpty()) times.put("first_break",i);
                if(a.communication().components()>0) times.putIfAbsent("first_gap",i);
                if(a.communication().edges()>0) times.putIfAbsent("first_link",i);
            }
            if(requested==null?i%20==0:requested.contains(i))
                output(traces,fields,arm,a,boundary.air().airC(),door,requested!=null);
            if(i==6000) break;
            try { a.step(.25,boundary); }
            catch(RuntimeException e) { throw new IllegalStateException(arm+" at "+i*.25,e); }
            if(i<4800) oven.advance(2);
        }
        if(!times.isEmpty()) events.put(arm,times);
        System.out.println("Recorded "+arm);
    }
    public static void main(String[] args) throws IOException {
        var dest=Path.of(args[0]); Files.createDirectories(dest);
        try(var w=writer(dest,"inputs",INPUTS);var t=writer(dest,"traces",TRACES);var f=writer(dest,"fields",FIELDS);
            var u=writer(dest,"events","arm,event,s");var h=writer(dest,"events-traces",TRACES);
            var g=writer(dest,"events-fields",FIELDS)) {
            for(String arm:MAIN.split(" ")) trial(arm,w,t,f,null);
            Set<Integer> selected=new TreeSet<>();
            for(var arm:events.entrySet()) for(var e:arm.getValue().entrySet()) {
                row(u,arm.getKey(),e.getKey(),e.getValue()*.25);
                selected.add(e.getValue());
            }
            for(var arm:events.keySet()) trial(arm,null,h,g,selected);
            for(var stream:List.of(w,t,f,u,h,g)) if(stream.checkError()) throw new IOException("Recording failure");
        }
    }
}
