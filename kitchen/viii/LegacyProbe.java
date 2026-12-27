import java.io.PrintWriter;
import java.util.List;
import org.gastronomica.*;
import static org.gastronomica.AxialAssembly.*;
import static java.lang.StrictMath.*;

/** Repeat the published isothermal experiments on the exact same launch state. */
final class LegacyProbe {
    static final int[] STEPS={250,500,1000,2000,4000,8000,16000,32000,64000,128000,256000};
    static void all(AnnularBody a,PrintWriter results,PrintWriter geometry,PrintWriter fracture){
        for(int n:STEPS)trial(a,results,geometry,fracture,"nominal",n);
        for(String name:List.of("exposed","vent"))trial(a,results,geometry,fracture,name,1000);
    }
    private static void trial(AnnularBody a,PrintWriter results,PrintWriter geometry,
                              PrintWriter fracture,String name,int n) {
        String tag="vii_"+name;
        double dt=.01/n;
        var old=ReleaseStudy.LAWS.get(name);
        var law=new Law(dt,old.modulusPa(),old.strengthPa(),old.areaFraction(),old.exchangePerS(),old.ventPerS());
        var x=AxialAssembly.from(a,law);
        var boundary=new AxialAssembly.Boundary(name.equals("exposed"),ExpansionStudy.CUP.rimM(),a.cavityLaw().sealM(),4096);
        var log=new FractureLog(fracture,tag,dt,x.bonds().size());
        double firstBreak=-1,crossing=-1;
        for(int i=1;i<=n;i++){
            x.advance(dt,boundary);
            var bodies=x.pieces();
            if(crossing<0)for(var p:bodies)
                if(p.highM()+p.displacementM()>ExpansionStudy.CUP.rimM())crossing=i*dt;
            int index=0;
            for(var b:x.bonds())log.sample(index++,i,i==n,b.left(),b.right(),b.stiffnessNm(),b.areaM2(),
                b.strengthPa(),b.broken(),bodies.get(b.right()).displacementM()-bodies.get(b.left()).displacementM());
            if(log.failed>0 && firstBreak<0)firstBreak=i*dt;
        }
        var z=x.report();var bodies=x.pieces();var area=a.areasM2();var radius=a.radiiM();
        double peak=0,mean=0,base=0;
        int id=0;
        for(var p:bodies){
            int ring=p.ring();
            double top=p.highM()+p.displacementM();
            if(p.lowM()==0)base+=p.displacementM()*area[ring];
            if(id+1==bodies.size() || bodies.get(id+1).ring()!=ring)mean+=top*area[ring];
            peak=max(peak,top);
            if(n==1000)ConnectedStudy.row(geometry,tag,10,id,ring,radius[ring],radius[ring+1],p.lowM(),p.highM(),
                p.displacementM(),p.velocityMs(),p.massKg(),p.baseN());
            id++;
        }
        if(log.failed!=z.broken())throw new AssertionError("Inconsistent failures");
        ConnectedStudy.row(results,tag,dt,firstBreak,crossing,peak,mean/ConnectedStudy.A,base/ConnectedStudy.A,
            z.broken(),z.kineticJ(),z.pressureWorkJ(),z.bathJ(),z.fractureJ(),z.implicitJ(),z.impactJ(),
            z.quadratureJ(),z.externalNs(),z.airKg(),z.vaporKg(),z.inAirKg(),z.inVaporKg());
    }
}
