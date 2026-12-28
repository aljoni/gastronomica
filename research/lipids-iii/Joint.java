package org.gastronomica.research;

import org.gastronomica.*;
import org.gastronomica.DrainageGrid.*;
import org.gastronomica.oil.OilTransfer.Oil;
import java.util.List;
import java.util.Map;

/** Versioned scenario definitions. No reference to graphical code. */
public final class Joint {
    private Joint(){}
    public static final String VERSION="supported-joint/2";
    public static final int END=10800;
    public static final List<String> CASES=List.of("marbled","closed","cap","base","seam","delayed",
            "prescribed","bleed","warm-up","early-end");

    public record Plan(String layout,double pitch,double plateCapacity,double access,double waitS,
                       double bleed,double earlyAir,double endMelt,double permeability,
                       double viscosity,double contact,double latent,double cup,double kScale){
        public Exposure drive(double t){
            return new Exposure(t<3600?earlyAir:90,t<waitS?0:access,bleed);
        }
        public DrainageGrid build(int refine,double dt){return build(refine,dt,false,true);}
        public DrainageGrid build(int refine,double dt,boolean equalRate,boolean followSfc){
            return build(refine,dt,equalRate,followSfc,new Filter(0,1e-12,1));
        }
        public DrainageGrid build(int refine,double dt,boolean equalRate,boolean followSfc,Filter filter){
            if(refine<1 || refine>4)throw new IllegalArgumentException("Refinement 1 to 4");
            var mesh=new Grid(12*refine,8*refine,8*refine,pitch/refine,.005);
            Zone lean=region("lean",.0784,.7023,.45,followSfc);
            Zone deposit=layout.equals("seam")?region("seam",.638,.29,.26,followSfc):
                    region("deposit",.724,.199,.23,followSfc);
            Zone[] zones=new Zone[mesh.size()];
            for(int i=0;i<zones.length;i++){
                int x=i%mesh.nx()/refine, y=i/mesh.nx()%mesh.ny()/refine, z=i/(mesh.nx()*mesh.ny())/refine;
                boolean inside=switch(layout){
                    case "cap" -> z==7;
                    case "base" -> z==0;
                    case "marbled" -> (x+3*y+5*z)%8==0;
                    case "seam" -> y==3;
                    default -> throw new IllegalArgumentException("layout");
                };
                Zone a=inside?deposit:lean;
                // Scale permeability with head to give all cells the same hydraulic residence time.
                zones[i]=equalRate?new Zone(a.origin(),a.curve(),a.conductivity(),
                    a.permeabilityM2()*mesh.headM(i)/.045):a;
            }
            return new DrainageGrid(mesh,zones,10,dt,14,
                    new Vessel(90,plateCapacity,plateCapacity==0?0:3,contact,cup),new Oil(900,viscosity),.25,filter);
        }
        private Zone region(String id,double fat,double water,double k,boolean followSfc){
            return new Zone(id,path(id,fat,water,endMelt,latent,followSfc),k*kScale,permeability);
        }
    }

    /** All coefficients are specified in the accompanying transfer register. */
    public static Plan plan(String name){
        if(!CASES.contains(name))throw new IllegalArgumentException("Unknown comparison "+name);
        String layout=switch(name){case "cap","base","seam"->name;default->"marbled";};
        return new Plan(layout,.01,name.equals("prescribed")?0:1200,name.equals("closed")?0:.0002,
                name.equals("delayed")?5400:0,name.equals("bleed")?.00001:0,
                name.equals("warm-up")?60:90,name.equals("early-end")?45:50,1e-12,.02,60,58790,8,1);
    }

    // Transfer of the NMR shape to inclusions is a hypothesis. Use independent
    // DSC areas only as conditional work scales, never as instantaneous heats.
    public static LipidHeating path(String id,double fat,double water,double end,double latent,boolean followSfc){
        var material=new Ingredient(id,Map.of(Component.FAT,fat,Component.WATER,water,
                Component.PROTEIN,1-fat-water),0,0,0,6,0,.001,1000,0,35,0,75);
        double[] t={10,15,20,25,30,35,40,end,100};
        double[] s={.59,.55,.47,.35,.25,.18,.11,0,0};
        var knots=new java.util.ArrayList<LipidHeating.Knot>();
        for(int i=0;i<t.length;i++){
            double fraction=(1440*Math.min(1,(t[i]-10)/10)+57350*Math.clamp((t[i]-35)/(end-35),0,1))/58790;
            if(followSfc)fraction=(s[0]-s[i])/s[0];
            knots.add(new LipidHeating.Knot(t[i],s[i],latent*fraction));
        }
        return new LipidHeating(material,VERSION+(followSfc?"/sfc-trial-":"/B1-B2-trial-")+end+"-"+latent,knots);
    }
}
