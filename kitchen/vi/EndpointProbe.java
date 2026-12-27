import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.*;
import static java.lang.StrictMath.*;

/** Reconstruct the end forces of each mechanical substep from public readings.
 * Distinguish those pressures from the gas pressure after the final exchange. */
public final class EndpointProbe {
    private static final double DT=.25, ATM=101325;
    private static final int RINGS=4, CELLS=16, BANDS=4, SPAN=CELLS/BANDS;
    private static final String HEADER="arm,start_s,end_s,site_steps,over_1kPa,mean_abs_Pa,max_abs_Pa,"+
        "time_s,ring,cell,mechanical_Pa,final_Pa,matrix_check_Pa,face_work_J,face_viscous_J,"+
        "spring_quadrature_J,link_quadrature_J,closure_J,work_identity_J,endpoint_meter_J,"+
        "depth_m,mass_kg,storage_J,links_opened,links_closed";
    private static final String LOADS="arm,ring,cell,spring_Pa,viscous_Pa,lateral_Pa,dead_Pa,reaction_Pa,"+
        "mechanical_gauge_Pa,final_gauge_Pa,pre_area_m2,post_area_m2,old_gap_m3,gap_m3";
    private static void require(boolean ok,String message) {
        if(!ok) throw new IllegalStateException(message);
    }

    private static final class Window {
        final int start;
        final double initialMeter;
        double spring,coupling,contact,viscous,work,drift,force,absolute,largest=-1,time=-1,mechanical,gas;
        int count,above,ring=-1,cell=-1;
        Window(int start,AnnularBody body) {
            this.start=start;
            initialMeter=body.totals().endpointDefectJ();
        }
        void reading(int i,int j,double t,double face,double matrix,double finalPa) {
            count++;
            double diff=abs(finalPa-face);
            if(diff>1000) above++;
            absolute+=diff;
            if(diff>largest) {
                largest=diff; ring=i; cell=j; time=t; mechanical=face; gas=finalPa;
            }
            force=max(force,abs(face-matrix));
        }
        void output(PrintWriter out,String arm,int end,AnnularBody a) {
            var traffic=a.communication();
            var b=a.totals();
            ConnectedStudy.row(out,arm,start,end,count,above,count==0?"":absolute/count,
                count==0?"":largest,count==0?"":time,count==0?"":ring,count==0?"":cell,
                count==0?"":mechanical,count==0?"":gas,force,work,viscous,spring,coupling,contact,drift,
                b.endpointDefectJ()-initialMeter,ConnectedStudy.depth(a),b.storedKg(),b.storageJ(),
                traffic.linksOpened(),traffic.linksClosed());
        }
    }

    private static double[][] openings(AnnularBody a,double[] volume) {
        var area=a.areasM2();
        double[][] strain=new double[RINGS][BANDS];
        for(var f:a.faces()) strain[f.ring()][f.cell()/SPAN]=
            (f.upperM()-f.lowerM())*area[f.ring()]/volume[f.ring()];
        return strain;
    }
    private static double joint(double[] volume,int i,int r,double lateral) {
        return 2*lateral/(1/volume[i]+1/volume[r]);
    }
    private static Window probe(String arm,PrintWriter blocks,PrintWriter summary,PrintWriter loads) {
        var recipe=ConnectedStudy.recipe(arm);
        var oven=ExpansionStudy.oven(recipe.oven());
        var a=ConnectedStudy.body(arm,SeparationStudy.tin(recipe,oven));
        oven.place("cup",false);
        var law=a.cavityLaw();
        require(law.faces() && recipe.mechanics().bands()==BANDS,"Reference face protocol required");
        double[] volume=new double[RINGS];
        var initial=a.read();
        for(int i=0;i<RINGS;i++) volume[i]=SPAN*initial.get(i).layers().getFirst().gasM3()*
            (1-recipe.porosity())/recipe.porosity();
        double weight=a.totals().initialKg()*law.gravityMs2()/ExpansionStudy.CUP.areaM2();
        var run=new Window(0,a);
        var block=new Window(0,a);
        double[][] old=openings(a,volume);
        for(int step=0;step<6000;step++) {
            var before=a.read();
            var prior=a.communication();
            var beforeArea=a.areasM2();
            boolean[][] active=new boolean[RINGS][CELLS];
            for(var f:a.faces()) active[f.ring()][f.cell()]=true;
            oven.door(ConnectedStudy.pulse(arm) && step>=1920 && step<2000);
            a.step(DT,ExpansionStudy.ambient(oven.read(),step>=4800));
            if(step<4800) oven.advance(2);
            var after=a.read();
            var state=a.communication();
            double[][] next=openings(a,volume);
            double contact=0,viscous=0,spring=0,coupling=0,work=0;
            for(var f:a.faces()) {
                int i=f.ring(),j=f.cell(),b=j/SPAN;
                if(!active[i][j]) {
                    require(next[i][b]==0,"Fresh rupture must start at zero opening");
                    if(step==4799) ConnectedStudy.row(loads,arm,i,j,"","","","","","",
                        after.get(i).layers().get(j).pressurePa()-ATM,beforeArea[i],a.areasM2()[i],0,0);
                    continue;
                }
                var oldCell=before.get(i).layers().get(j);
                var newCell=after.get(i).layers().get(j);
                double change=next[i][b]-old[i][b];
                double dv=change*volume[i],dy=SPAN*change;
                double dz=(newCell.gasM3()-oldCell.gasM3()-dv)*SPAN/volume[i];
                // Viscosity uses the 50 C plateau on these damaged cells.
                // Require independent pressure reconstruction from both sides.
                require(oldCell.c()>=50,"Pre-exchange viscosity may differ");
                double drag=oldCell.viscosityPas()/DT;
                double matrix=ATM+oldCell.stressPa()+(oldCell.stiffnessPa()+drag)*dz;
                double dead=weight*(CELLS-j-.5)/CELLS;
                double loss=law.normalScale()*drag*dy;
                double lateral=0;
                for(int r:new int[]{i-1,i+1}) if(r>=0 && r<RINGS)
                    lateral+=joint(volume,i,r,law.lateralPa())/volume[i]*(next[i][b]-old[r][b]);
                double gauge=f.stressPa()+dead+loss+lateral-f.reactionPa();
                double face=ATM+gauge;
                if(step==4799) ConnectedStudy.row(loads,arm,i,j,f.stressPa(),loss,lateral,dead,
                    f.reactionPa(),gauge,newCell.pressurePa()-ATM,beforeArea[i],a.areasM2()[i],
                    old[i][b]*volume[i],next[i][b]*volume[i]);
                require(abs(face-matrix)<1.e-5,"Mechanical pressures disagree at "+a.seconds()+" s");
                run.reading(i,j,a.seconds(),face,matrix,newCell.pressurePa());
                block.reading(i,j,a.seconds(),face,matrix,newCell.pressurePa());
                work+=(face-ATM)*dv;
                spring+=.5*law.normalScale()*oldCell.stiffnessPa()*dy*dv;
                viscous+=law.normalScale()*drag*dy*dv;
                contact+=f.reactionPa()*old[i][b]*volume[i];
            }
            // Compare end-force work to stored energy, viscous loss, and the
            // independent positive remainder for the frozen-neighbour solve.
            for(int i=1;i<RINGS;i++) for(int b=0;b<BANDS;b++) {
                double sum=next[i][b]-old[i][b]+next[i-1][b]-old[i-1][b];
                coupling+=.5*joint(volume,i,i-1,law.lateralPa())*sum*sum;
            }
            double delta=state.faceJ()-prior.faceJ()+state.gravityJ()-prior.gravityJ();
            double error=abs(work-delta-viscous-spring-contact-coupling);
            require(error<1e-12,"Face work identity at "+a.seconds()+" s");
            for(var w:new Window[]{run,block}) {
                w.work+=work; w.viscous+=viscous; w.spring+=spring; w.coupling+=coupling;
                w.contact+=contact; w.drift=max(w.drift,error);
            }
            old=next;
            if((step+1)%80==0) {
                block.output(blocks,arm,(step+1)/4,a);
                block=new Window((step+1)/4,a);
            }
        }
        require(run.count>0 && run.force<1.e-5,"No resolved mechanical comparison");
        run.output(summary,arm,1500,a);
        return run;
    }

    public static void main(String[] args) throws IOException {
        if(args.length!=1) throw new IllegalArgumentException("EndpointProbe DEST");
        var dir=Files.createDirectories(Path.of(args[0]));
        var notes=new StringBuilder("Mechanical closure and post-exchange pressure at damaged sites.\n");
        try(var blocks=ConnectedStudy.writer(dir,"endpoint-blocks",HEADER);
            var loads=ConnectedStudy.writer(dir,"face-loads",LOADS);
            var summary=ConnectedStudy.writer(dir,"endpoint",HEADER)) {
            for(String arm:List.of("closed","opened","blocked","wide","internal")) {
                var full=probe(arm,blocks,summary,loads);
                notes.append(arm+"  site-steps "+full.count+"  maximum difference Pa "+full.largest+
                    "  max matrix check Pa "+full.force+"  max work check J "+full.drift+"\n");
            }
            if(blocks.checkError() || summary.checkError() || loads.checkError()) throw new IOException("Output failure");
        }
        Files.writeString(dir.resolve("endpoint.txt"),notes,StandardOpenOption.CREATE_NEW);
    }
}
