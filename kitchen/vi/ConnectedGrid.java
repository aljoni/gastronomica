import java.io.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import org.gastronomica.*;
import static java.lang.StrictMath.*;

/** Independent deterministic replicates. Buffer each run and concatenate in submission order. */
public final class ConnectedGrid {
    static final String KEY="arm,rings,cells,hz,";
    static final String STEPS=KEY+"accepted_s,peak_m,peak_s,local_m,peak_gauge_Pa,peak_dispersed,"
            +"max_link_jump_Pa,max_overlap_jump_Pa,max_intersect_m,peak_slit_m,peak_components,max_edges,"
            +"links_opened,links_closed,openings,closures,closures_100um,largest_increment_m,variation_m,"
            +"air_kg,vapor_kg,traffic_J,max_error_kg,max_error_J,status";
    static final String SERIES=KEY+"s,depth_m,axis_m,rim_m,mass_kg,gap_m3,side_m2,mean_C,edges,components,jump_Pa";
    record Run(String arm,int n,int m,int hz) implements Callable<String[]> {
        public String[] call() {
            StringWriter summary=new StringWriter(),series=new StringWriter();
            PrintWriter w=new PrintWriter(summary),t=new PrintWriter(series);
            var c=ConnectedStudy.recipe(arm);
            var oven=ExpansionStudy.oven(c.oven());
            var a=ConnectedStudy.body(arm,SeparationStudy.tin(c,oven),n,m);
            oven.place("cup",false);
            String status="complete";
            double peak=0,at=0,local=0,jump=0,phi=0,slit=0,p=0,overlap=0,intersect=0;
            double dm=0,de=0,last=0,tv=0,maxStep=0;
            double[] before=new double[n*m],cycle=new double[n*m];
            int opens=0,closes=0,large=0,components=0,edges=0,i=0;
            for(;i<=1500*hz;i++) {
                var b=a.totals(); var stats=a.communication();
                var cells=a.read(); var sections=a.geometry(); var areas=a.areasM2();
                dm=max(dm,abs(b.massErrorKg())); de=max(de,abs(b.energyErrorJ()));
                double d=0,gap=0,side=0,thermal=0,food=0;
                components=max(components,stats.components()); edges=max(edges,stats.edges());
                jump=max(jump,stats.maxJumpPa());
                for(int r=0;r<n;r++) {
                    double height=cells.get(r).layers().getLast().highM();
                    d+=areas[r]*height; local=max(local,height);
                    for(int j=0;j<m;j++) {
                        var l=cells.get(r).layers().get(j); var f=sections.get(r).get(j);
                        thermal+=l.c()*(l.dryKg()+l.waterKg()); food+=l.dryKg()+l.waterKg();
                        double g=f.gapHighM()-f.gapLowM();
                        phi=max(phi,(l.gasM3()/areas[r]-g)/(l.highM()-l.lowM()-g));
                        side+=f.contactM2(); gap+=g*areas[r]; slit=max(slit,g);
                        p=max(p,l.pressurePa()-101325);
                        int k=r*m+j;
                        maxStep=max(maxStep,abs(g-before[k]));
                        if(g>0 && before[k]==0) opens++;
                        if(g==0 && before[k]>0) {
                            closes++; if(cycle[k]>=1e-4) large++;
                            cycle[k]=0;
                        }
                        before[k]=g; cycle[k]=max(cycle[k],g);
                        if(g>0 && r+1<n) for(int q=0;q<m;q++) {
                            var o=sections.get(r+1).get(q);
                            double u=min(f.gapHighM(),o.gapHighM())-max(f.gapLowM(),o.gapLowM());
                            if(u>0) {
                                intersect=max(intersect,u);
                                overlap=max(overlap,abs(l.pressurePa()-cells.get(r+1).layers().get(q).pressurePa()));
                            }
                        }
                    }
                }
                d/=ConnectedStudy.A;
                if(d>peak) {peak=d;at=1.*i/hz;}
                if(i>0) tv+=abs(d-last);
                last=d;
                if(i%(5*hz)==0) ConnectedStudy.row(t,arm,n,m,hz,i/hz,d,cells.getFirst().layers().getLast().highM(),
                        cells.getLast().layers().getLast().highM(),b.storedKg(),gap,side,thermal/food,stats.edges(),stats.components(),stats.maxJumpPa());
                if(i==1500*hz) break;
                oven.door(ConnectedStudy.pulse(arm) && i>=480*hz && i<500*hz);
                var forcing=ExpansionStudy.ambient(oven.read(),i>=1200*hz);
                try { a.step(1./hz,forcing); }
                catch(IllegalStateException ex) {
                    if(!ex.getMessage().matches("^(Exhausted pore matrix|Void dilation outside domain.*|Incompatible pore state.*|Energy root outside domain.*|Radial exchange outside domain|Excess shape temperature correction)$")) throw ex;
                    if(!a.read().equals(cells)||!a.totals().equals(b)||!a.communication().equals(stats)||
                            !a.geometry().equals(sections)) throw new AssertionError("Partial update",ex);
                    byte[] previous=a.save();
                    try {a.step(1./hz,forcing); throw new AssertionError("Changed failure");}
                    catch(IllegalStateException rerun) {
                        if(!ex.getMessage().equals(rerun.getMessage()) || !Arrays.equals(previous,a.save()))
                            throw new AssertionError("Nonrepeatable",rerun);
                    }
                    status=ex.getMessage().replace(',',' '); break;
                }
                if(i<1200*hz) oven.advance(8/hz);
            }
            var u=a.communication();
            ConnectedStudy.row(w,arm,n,m,hz,1.*i/hz,peak,at,local,p,phi,jump,overlap,intersect,slit,components,edges,
                    u.linksOpened(),u.linksClosed(),opens,closes,large,maxStep,tv,
                    u.movedAirKg(),u.movedVaporKg(),u.movedJ(),dm,de,status);
            return new String[]{summary.toString(),series.toString()};
        }
    }
    public static void main(String[] args) throws Exception {
        var dest=Path.of(args[0]);
        try(var w=ConnectedStudy.writer(dest,"steps",STEPS);var t=ConnectedStudy.writer(dest,"grid",SERIES);
                var pool=Executors.newFixedThreadPool(4)) {
            List<Future<String[]>> list=new ArrayList<>();
            for(int n:new int[]{2,4,8}) for(int m:new int[]{8,16,32}) for(int h:new int[]{2,4,8})
                for(String a:List.of("closed","opened")) list.add(pool.submit(new Run(a,n,m,h)));
            for(String a:List.of("inherited","blocked","internal","legacy_ports","legacy_vent","no_weight","no_links",
                    "narrow","wide","no_seal","thick_seal","soft_face","stiff_face","fixed_area","high_flow","stronger_wall"))
                for(int h:new int[]{2,4,8}) for(String suffix:List.of("","_door"))
                    list.add(pool.submit(new Run(a+suffix,4,16,h)));
            for(var job:list) {
                var pair=job.get();w.print(pair[0]); t.print(pair[1]);
                if(w.checkError() || t.checkError()) throw new IOException("Grid write failure");
            }
        }
    }
}
