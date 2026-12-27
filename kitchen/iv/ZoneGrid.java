import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.*;
import static java.lang.StrictMath.*;

/** Cross thermal resolution and timestep at fixed process-zone count, then
 * challenge the channel closure. Guard failures are separate, typed evidence. */
public final class ZoneGrid {
    static void run(PrintWriter series,PrintWriter end,String name,int n,int hz,boolean challenge) {
        var c=SeparationStudy.settings(name);
        var v=SeparationStudy.CUP;
        var oven=ExpansionStudy.oven(c.oven());
        var s=new CellularSlab(SeparationStudy.prepare(c),v,SeparationStudy.tin(c,oven),
                n,c.porosity(),c.law(),Transport.defaults(),MoistureMaterial.defaults(),c.mechanics());
        oven.place("cup",false);
        double p=0,phi=0,mass=0,energy=0,hmax=0,maxGap=0,maxSpeed=0,tv=0,reversal=0;
        double prev=0,last=0,split=-1,debond=-1,exceed=-1;
        int openings=0,closings=0;
        boolean[] active=new boolean[n];
        String status="complete";
        for(int i=0;i<=1500*hz;i++) {
            var r=s.read();
            var geo=s.geometry();
            var b=r.balance();
            var m=s.history();
            double h=r.layers().getLast().highM(),dv=h-last;
            if(i>0) {
                tv+=abs(dv);
                if(dv*prev<0) reversal=max(reversal,min(abs(dv),abs(prev))*hz);
                maxSpeed=max(maxSpeed,abs(dv)*hz);
            }
            prev=dv;last=h;
            double gaps=0,contact=0,dispersion=0;
            for(int j=0;j<n;j++) {
                var l=r.layers().get(j);
                var f=geo.get(j);
                var w=f.gapHighM()-f.gapLowM();
                gaps+=w;
                if(active[j] && w==0) closings++;
                if(!active[j] && w>0) openings++;
                active[j]=w>0;
                contact+=f.contactM2();
                dispersion=max(dispersion,(l.gasM3()/v.areaM2()-w)/(l.highM()-l.lowM()-w));
                p=max(p,l.pressurePa()-101325);
            }
            double time=(double)i/hz;
            if(split<0 && m.brokenBands()>0) split=time;
            if(debond<0 && m.detachedBands()>0) debond=time;
            if(exceed<0 && dispersion>=.74) exceed=time;
            hmax=max(hmax,h);maxGap=max(maxGap,gaps);phi=max(phi,dispersion);
            energy=max(energy,abs(b.energyErrorJ()));mass=max(mass,abs(b.massErrorKg()));
            if(i%hz==0) ExpansionStudy.row(series,name,n,hz,i/hz,h,ExpansionStudy.mid(r.layers(),h),
                    b.storedKg(),gaps*v.areaM2(),contact,m.brokenBands(),m.detachedBands(),
                    m.interfaceJ(),dispersion);
            if(i==1500*hz) break;
            oven.door(c.pulse() && i>=480*hz && i<500*hz);
            try { s.step(1./hz,ExpansionStudy.ambient(oven.read(),i>=1200*hz)); }
            catch(IllegalStateException ex) {
                if(!challenge || !(ex.getMessage().startsWith("Incompatible pore state") ||
                        ex.getMessage().startsWith("Void dilation outside domain") ||
                        ex.getMessage().startsWith("Gas face budget"))) throw ex;
                status=ex.getMessage().replace(',',' ');
                if(!s.read().equals(r) || !s.history().equals(m) || !s.geometry().equals(geo))
                    throw new IllegalStateException("Failed step committed state",ex);
                break;
            }
            if(i<1200*hz) oven.advance(8/hz);
        }
        ExpansionStudy.row(end,name,n,hz,s.read().seconds(),hmax,maxGap,p,phi,exceed,debond,split,
                openings,closings,maxSpeed,reversal,tv,energy,mass,status);
        System.out.println(name+" "+n+" "+hz+" "+status);
    }
    public static void main(String[] args) throws IOException {
        var root=Path.of(args[0]);
        try(var w=new PrintWriter(Files.newBufferedWriter(root.resolve("grid.csv"),StandardOpenOption.CREATE_NEW));
            var e=new PrintWriter(Files.newBufferedWriter(root.resolve("steps.csv"),StandardOpenOption.CREATE_NEW))) {
            w.print("arm,cells,hz,s,depth_m,centre_C,mass_kg,gap_m3,contact_m2,broken_bands,detached_bands,interface_J,peak_dispersed\n");
            e.print("arm,cells,hz,accepted_s,peak_depth_m,peak_combined_gap_m,peak_gauge_Pa,peak_dispersed,first_high_void_s,first_debond_s,first_split_s,openings,closures,peak_speed_ms,reversal_ms,variation_m,max_error_J,max_error_kg,status\n");
            for(String arm:List.of("closed","opened","popover_240"))
                for(int n:new int[]{8,16,32,64}) for(int hz:new int[]{2,4,8}) run(w,e,arm,n,hz,false);
            for(int n:new int[]{8,16,32,64}) for(int hz:new int[]{2,4,8}) run(w,e,"instant_rewet",n,hz,false);
            for(String arm:List.of("fixed_channels","free_diffusion"))
                for(int n:new int[]{8,16,32,64}) run(w,e,arm,n,4,true);
            if(w.checkError()||e.checkError()) throw new IOException("Incomplete grid");
        }
    }
}
