import org.gastronomica.PhaseCell;
import org.gastronomica.PhaseCell.*;
import java.util.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;

/** A non-spatial calorimeter. All imposed coefficients are sensitivity inputs. */
public final class Cycles {
    static final Rates K = new Rates(.010,.002,2);
    static final double CP = 2000;
    final List<double[]> data = new ArrayList<>();
    Cycles(Path file,String sample) throws Exception {
        for (String line: Files.readAllLines(file)) {
            var f=line.split(",");
            if (!sample.equals(f[0])) continue;
            data.add(new double[]{Double.parseDouble(f[1]),Double.parseDouble(f[2])*.01,
                    Double.parseDouble(f[4])*.01,Double.parseDouble(f[6])*1000});
        }
        if (data.size()!=4) throw new IllegalArgumentException("Need four paired landmarks");
        for (int i=0;i<4;i++) {
            var b=data.get(i);
            if (!(b[0]==new int[]{10,20,30,35}[i] && b[1]>=0 && b[1]<=1 && b[2]>=0 && b[2]<=1
                    && b[3]>0 && Double.isFinite(b[3]) && b[3]==data.getFirst()[3]
                    && (i==0 || b[1]<data.get(i-1)[1] && b[2]<data.get(i-1)[2])))
                throw new IllegalArgumentException("Invalid transition spectrum");
        }
    }
    List<Band> bands(String origin,int n,double kg) {
        var out=new ArrayList<Band>();
        out.add(new Band(origin+"/0",CP,0,null,0,kg*(1-data.getFirst()[1])));
        for (int j=1;j<=3;j++) {
            var a=data.get(j-1);
            var b=data.get(j);
            double mass=a[1]-b[1], latent=a[3]*(a[2]-b[2])/mass;
            for(int i=0;i<n;i++) out.add(new Band(origin+"/"+j+"/"+i,CP,latent,
                    a[0]+(i+.5)*(b[0]-a[0])/n,kg*mass/n,0));
        }
        out.add(new Band(origin+"/4",CP,0,null,kg*data.getLast()[1],0));
        return out;
    }
    static void require(boolean ok) { if(!ok) throw new AssertionError(); }
    static double liquid(PhaseCell c,String prefix) {
        double x=0;
        for (Band b:c.bands()) if (b.id().startsWith(prefix)) x+=b.liquidKg();
        return x;
    }
    static Draw draw(PhaseCell c,String prefix,double grams) {
        double ratio=.001*grams/liquid(c,prefix);
        return c.remove(c.bands().stream().mapToDouble(b->b.id().startsWith(prefix)?b.liquidKg()*ratio:0).toArray());
    }
    static void check(PhaseCell initial,PhaseCell c,List<PhaseCell> packets,double heat) {
        double loss=0;
        for (var p: packets) loss+=p.energyJ();
        require(Math.abs(c.energyJ()+loss-initial.energyJ()-heat)<2e-8);
        for(int i=0;i<c.bands().size();i++) {
            var a=initial.bands().get(i);
            var b=c.bands().get(i);
            double missing=a.liquidKg()+a.solidKg()-b.liquidKg()-b.solidKg();
            for(var p:packets) {
                var d=p.bands().get(i);
                require(d.id().equals(a.id()));
                missing-=d.liquidKg()+d.solidKg();
            }
            require(Math.abs(missing)<1e-16);
        }
    }
    void clamps(PrintWriter w,int n,double amount) {
        var init=new PhaseCell(10,35,10,bands("A",n,.020));
        var at=init.hold(20,1,PhaseCell.Path.REVERSIBLE,K);
        for (String origin:List.of("A/0","A/1/","A")) {
            var d=draw(at.next(),origin,amount);
            for (var path:PhaseCell.Path.values()) {
                PhaseCell c=d.next();
                double q=at.heatJ();
                for(int i=0;i<=4;i++) {
                    double input=0;
                    if(i>0) {
                        var step=c.hold(i%2==0?10:35,100,path,K);
                        c=step.next(); input=step.heatJ(); q+=input;
                    }
                    check(init,c,List.of(d.packet()),q);
                    w.println(String.join(",",path.name(),origin.split("/").length==1?"pool":
                            origin.endsWith("0")?"base":"band1",""+i,""+c.temperatureC(),""+(1000*c.liquidKg()),
                            ""+c.excessJ(),""+input,""+d.packet().energyJ(),""+q));
                }
            }
        }
    }
    // Finite thermal contact, common temperature, no mixing enthalpy or changed transition law.
    PrintWriter fields;
    void bath(Cycles other,PrintWriter w,int n,int subdivisions,Rates rates,String label) {
        var rows=bands("A",n,.014);
        rows.addAll(other.bands("B",n,.006));
        var init=new PhaseCell(10,35,10,rows);
        PhaseCell c=init;
        var packets=new ArrayList<PhaseCell>();
        double heat=0, max=0, exported=0, outA=0;
        for (int i=0;i<=480*subdivisions;i++) {
            int t=i/subdivisions;
            if(i>0) {
                var step=c.step(((i-1)/(120*subdivisions))%2==0?35:10,1,0,1./subdivisions,rates);
                heat+=step.heatJ(); c=step.next();
                max=Math.max(max,Math.abs(step.residualJ()));
            }
            if(i%subdivisions!=0) continue;
            if(t==90||t==330) {
                var d=draw(c,t==90?"":"B/",t==90?3:1);
                c=d.next(); packets.add(d.packet()); exported+=d.packet().energyJ();
                outA+=liquid(d.packet(),"A/");
            }
            check(init,c,packets,heat);
            if (t%2==0 && (label.equals("history") || label.equals("suppressed"))) {
                for (var band:c.bands()) if (band.id().startsWith("A/") && band.transitionC()!=null)
                    fields.println(label+","+t+","+band.transitionC()+","+band.solidKg()+","+band.liquidKg());
            }
            if(t%2==0) w.println(label+","+n+","+subdivisions+","+t+","+c.temperatureC()+","+
                    (1000*c.massKg())+","+(1000*liquid(c,"A/"))+","+(1000*liquid(c,"B/"))+","+
                    c.excessJ()+","+heat+","+exported+","+(1000*outA)+","+max+","+
                    (c.energyJ()+exported-init.energyJ()-heat));
        }
    }
    public static void main(String[] args) throws Exception {
        Path src=Path.of(args[0]), dest=Path.of(args[1]);
        int n=Integer.parseInt(args[2]), sub=Integer.parseInt(args[3]);
        double g=Double.parseDouble(args[4]);
        if(n<1||sub<1||n>Integer.MAX_VALUE/6-2||sub>Integer.MAX_VALUE/481||!(g>0&&g<=5.7))
            throw new IllegalArgumentException("Positive subdivisions and draw in (0,5.7] g required");
        var a=new Cycles(src,"AMF");
        var b=new Cycles(src,"AMF41");
        Files.createDirectory(dest);
        try(var w=new PrintWriter(Files.newBufferedWriter(dest.resolve("clamps.csv")))) {
            w.println("path,source,event,C,liquid_g,excess_J,step_J,exported_J,net_in_J");
            a.clamps(w,n,g);
            if(w.checkError()) throw new IOException();
        }
        try(var w=new PrintWriter(Files.newBufferedWriter(dest.resolve("bath.csv")));
            var fields=new PrintWriter(Files.newBufferedWriter(dest.resolve("bands.csv")))) {
            a.fields=fields;
            fields.println("case,s,threshold_C,solid_kg,liquid_kg");
            w.println("case,n,steps_per_s,s,C,remaining_g,liquidA_g,liquidB_g,excess_J,net_in_J,exported_J,exportedA_g,worst_step_J,balance_J");
            a.bath(b,w,n,sub,K,"history");
            a.bath(b,w,n,sub,new Rates(K.melt(),0,2),"suppressed");
            a.bath(b,w,n,sub,new Rates(K.melt(),K.freeze(),0),"no_lag");
            a.bath(b,w,n,sub,new Rates(K.melt(),K.freeze()*4,2),"fast");
            if(args.length==6 && args[5].equals("study")) {
                for(int m:new int[]{1,2,4,8,16,32,64,128,256}) a.bath(b,w,m,4,K,"space");
                for(int j:new int[]{1,2,4,8,16,32,64}) a.bath(b,w,32,j,K,"time");
            }
            if(w.checkError() || fields.checkError()) throw new IOException();
        }
    }
}
