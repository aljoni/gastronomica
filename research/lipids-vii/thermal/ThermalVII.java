import java.io.*;
import java.nio.file.*;
import org.gastronomica.EvaporatingFace;
import static org.gastronomica.EvaporatingFace.*;

/** Closed-bookkeeping extension of a warm artificial specimen. No change to V or VI. */
final class ThermalVII {
    static final double H=14, K=2e-8;
    final AffineBed bed;
    final Coupled c;
    final String id;
    final double rate, exposure, rh;
    final int power;
    double patch, patchMarked, vapour, marked, sensible, phase, extraHeat, poreLoss, maxFraction, maxFluxResidual;

    ThermalVII(String design, int r, double dt, String scenario, double rate,
               double exposure, int power, double rh) {
        bed=new AffineBed(design,r,dt);
        c=bed.c;
        id=design+"_"+r+"_"+dt+"_"+scenario;
        this.rate=rate;
        this.exposure=exposure;
        this.power=power;
        this.rh=rh;
        if (!(CP==Coupled.HEAT[0] && rate>=0 && rate<=K && exposure>=0 && exposure<=1
                && (power==1||power==2) && rh>=0 && rh<=1))
            throw new IllegalArgumentException("unsupported configuration");
    }

    void evaporate(Writer faces) throws IOException {
        if (rate==0 || c.time()>=Coupled.REST) return;
        double dA=c.dx*c.dx*bed.J;
        int start=c.n-c.nx*c.ny;
        for (int i=start;i<c.n;i++) {
            double source=c.mob[0][i];
            if (source==0) continue;
            double t=c.t[i], a=source/(c.vol*bed.J), g=2*c.k[i]/c.dx;
            double wet=exposure*(power==1?a:a*a);
            var face=EvaporatingFace.solve(t,c.air(),g,H,rate,wet,rh);
            double temperature=face.correctedC(t,H,dA*c.dt,c.cp[i],source*Coupled.RHO[0]);
            double dm=face.massFlux()*(dA*c.dt), dv=dm/Coupled.RHO[0];
            double tagged=dv*(c.tag[0][i]/source);
            if (c.time()%60==0 && i==start+c.nx*(c.ny/2)+c.nx/2)
                faces.write(id+","+c.time()+","+i+","+c.air()+","+t+","+c.cp[i]+","+g+","+dA+","+wet
                    +","+face.faceC()+","+face.massFlux()+","+temperature+"\n");
            c.mob[0][i]-=dv;
            c.tag[0][i]-=tagged;
            if (!(c.mob[0][i]>=0 && c.tag[0][i]>=0 && c.tag[0][i]<=c.mob[0][i]+1e-19))
                throw new ArithmeticException("surface stock or origin");
            c.t[i]=temperature;
            maxFraction=Math.max(maxFraction,dv/source);
            maxFluxResidual=Math.max(maxFluxResidual,Math.abs(face.residual()));
            vapour+=dm;
            marked+=tagged*Coupled.RHO[0];
            // Fixed 1 cm² reference patch on a lean tile next to an enriched one.
            if (i%c.nx/c.r==5 && i/c.nx%c.ny/c.r==3) {
                patch+=dm;
                patchMarked+=tagged*Coupled.RHO[0];
            }
            sensible+=dm*CP*face.faceC();
            phase+=dm*latent(face.faceC());
            extraHeat+=c.dt*dA*H*(face.dryC()-face.faceC());

            // Remove the energy of decompression from the mechanical ledger only.
            double newTotal=(c.mob[0][i]+c.mob[1][i])+(c.ret[0][i]+c.ret[1][i]);
            double released=c.stores[i].energy(c.total[i],c.neutral[i])
                           -c.stores[i].energy(newTotal,c.neutral[i]);
            if (!(released>=0)) throw new ArithmeticException("pore energy increased during loss");
            poreLoss+=released;
        }
        c.refresh();
    }

    static final String HISTORY="case,r,dt_s,kp,exposure,power,rh,t_s,hit70,central_C,plate_C,J,void_min,alpha,peak_Pa"
        +",W_initial,W_retained,W_mobile,W_wells,W_cups,W_mark_initial,W_mark_now"
        +",L_initial,L_retained,L_mobile,L_wells,L_cups,L_mark_initial,L_mark_now"
        +",vapour_kg,marked_kg,sensible_J,latent_J,E0_J,E_J,heat_J,extra_J,work_J,elastic_J,loss_J,pore_loss_J"
        +",max_step_fraction,max_face_error_Wm2,patch_kg,patch_marked_kg";
    String row() {
        double elastic=bed.poreEnergy()+bed.spring;
        if (!(Math.abs(c.energy()+sensible+phase-c.energy0-c.ambientJ-extraHeat)<1e-6
                && Math.abs(elastic+c.lossJ+poreLoss-bed.applied)<1e-9
                && Math.abs(bed.applied-c.workJ-bed.spring)<1e-11
                && Math.abs(bed.spring-bed.springAt(bed.stressFree()))<1e-11
                && bed.voidFraction()>=0 && marked>=0 && marked<=vapour+1e-15))
            throw new ArithmeticException("energy or volume");
        String line=id+","+c.r+","+c.dt+","+rate+","+exposure+","+power+","+rh+","+c.time()+","
            +(c.firstMatch==c.time()?1:0)+","+c.centre()+","+c.plate+","+bed.J+","+bed.minGap
            +","+bed.meanAlpha()+","+c.peakP;
        for (int s=0;s<2;s++) {
            double held=0,mobile=0,origin=c.cupTag[s][0]+c.cupTag[s][1],rho=Coupled.RHO[s];
            for (int i=0;i<c.N;i++) {
                held+=c.ret[s][i];
                if (i<c.n) mobile+=c.mob[s][i];
                origin+=c.label(s,i);
            }
            double wells=c.mob[s][c.n]+c.mob[s][c.n+1], cups=c.caught(s)*.001;
            if (!(Math.abs((held+mobile+wells-c.initial[s])*rho+cups+(s==0?vapour:0))<1e-11
                    && Math.abs((origin-c.startTag[s])*rho+(s==0?marked:0))<1e-11))
                throw new ArithmeticException("constituent or origin");
            line+=","+c.initial[s]*rho+","+held*rho+","+mobile*rho+","+wells*rho+","+cups+","
                 +c.startTag[s]*rho+","+origin*rho;
        }
        return line+","+vapour+","+marked+","+sensible+","+phase+","+c.energy0+","+c.energy()+","
             +c.ambientJ+","+extraHeat+","+bed.applied+","+elastic+","+c.lossJ+","+poreLoss+","
             +maxFraction+","+maxFluxResidual+","+patch+","+patchMarked+"\n";
    }

    void run(Path path, Writer history, Writer faces) throws IOException {
        StringBuilder control=rate==0?new StringBuilder(SeriesVI.header()+"\n"):null;
        long start=System.nanoTime();
        while (true) {
            if (c.time()%60==0 || c.time()==c.firstMatch) {
                if (control!=null) {
                    bed.balance();
                    control.append(SeriesVI.line(bed)).append('\n');
                }
                history.write(row());
            }
            if (c.time()==Coupled.END) break;
            evaporate(faces);
            bed.step();
        }
        if (control!=null) Files.writeString(path.resolve(bed.name+"-"+c.r+"-"+(int)c.dt+".csv"),
                                          control,StandardOpenOption.CREATE_NEW);
        if (!(c.firstMatch>0)) throw new ArithmeticException("central threshold not reached");
        history.flush();
        faces.flush();
        System.out.println(id+"  "+(System.nanoTime()-start)*1e-9+" s   vapour_g="+vapour*1000
                             +"  central70_s="+c.firstMatch);
    }

    static void refuse(Runnable r) {
        try { r.run(); } catch (ArithmeticException|IllegalArgumentException e) {
            System.out.println("Expected refusal: "+e.getMessage());
            return;
        }
        throw new AssertionError("invalid condition accepted");
    }

    static void limits() {
        var dry=solve(60,80,70,H,K,0,.1);
        if (!(dry.massFlux()==0 && dry.faceC()==dry.dryC()
                && Math.abs(70*(dry.faceC()-60)-H*(80-dry.faceC()))<1e-10))
            throw new AssertionError("dry thermal resistance");
        var saturated=solve(70,70,90,H,K,1,1);
        if (!(saturated.faceC()==70 && saturated.massFlux()==0))
            throw new AssertionError("saturated equilibrium");
        refuse(()->solve(55,90,90,H,K,.1,.8));
        refuse(()->solve(55,55,90,H,K,.5,0));
        refuse(()->solve(40,65,90,H,K,.2,.1));
        refuse(()->solve(70,80,90,H,K,.5,0).correctedC(70,H,.001,2,1e-15));
    }

    public static void main(String[] args) throws IOException {
        limits();
        Path path=Path.of(args[0]);
        try (Writer history=Files.newBufferedWriter(path.resolve("history.csv"),StandardOpenOption.CREATE_NEW);
             Writer faces=Files.newBufferedWriter(path.resolve("faces.csv"),StandardOpenOption.CREATE_NEW);
             Writer props=Files.newBufferedWriter(path.resolve("properties.csv"),StandardOpenOption.CREATE_NEW)) {
            props.write("T_C,p_Pa,latent_Jkg\n");
            for (double t:new double[]{55,70,90})
                props.write(t+","+saturation(t)+","+latent(t)+"\n");
            history.write(HISTORY+"\n");
            faces.write("case,t_s,index,air_C,cell_C,capacity_JK,g_Wm2K,area_m2,wet,face_C,flux_kgm2s,split_C\n");
            if (args.length==2 && args[1].equals("fine")) {
                for (int r:new int[]{2,3})
                    for (String name:new String[]{"moving","ramp"})
                        new ThermalVII(name,r,.5,"open",K,1,1,.1).run(path,history,faces);
                return;
            }
            if (args.length!=1) throw new IllegalArgumentException("usage: ThermalVII NEW_OUTPUT [fine]");
            for (String name:new String[]{"moving","ramp","fixed","fixedRamp","axial","cap","tight","locked","sealed"}) {
                new ThermalVII(name,1,4,"closed",0,1,1,.1).run(path,history,faces);
                new ThermalVII(name,1,4,"open",K,1,1,.1).run(path,history,faces);
            }
            new ThermalVII("moving",1,4,"masked",K,1,2,.1).run(path,history,faces);
            new ThermalVII("moving",1,4,"lessArea",K,.5,1,.1).run(path,history,faces);
            new ThermalVII("moving",1,4,"lessRate",K*.5,1,1,.1).run(path,history,faces);
            new ThermalVII("moving",1,4,"humid",K,1,1,.2).run(path,history,faces);
            for (String name:new String[]{"moving","ramp"}) {
                for (double dt:new double[]{2,1,.5})
                    new ThermalVII(name,1,dt,"open",K,1,1,.1).run(path,history,faces);
            }
            for (String name:new String[]{"moving","ramp"})
                new ThermalVII(name,2,1,"open",K,1,1,.1).run(path,history,faces);
        }
    }
}
