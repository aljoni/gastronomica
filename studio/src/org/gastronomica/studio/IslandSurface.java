package org.gastronomica.research;

import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import static java.lang.Math.*;
import static org.gastronomica.research.IslandRun.*;

/**
 * Read-only sampling boundary. No toolkit, camera, renderer, ingredient names or mutable
 * simulation references. Positions in plate metres, z up. All quantities SI except °C.
 * Optical constants, measured roughness and crystal microstructure are unavailable.
 */
public record IslandSurface(
        double seconds,int n,int m,double pitch,double low,double high,
        Point up,List<Point> nodes,List<Element> elements,List<Column> columns,Summary totals) {
    public static final String VERSION="ISLAND-SURFACE-1";
    public IslandSurface {
        nodes=List.copyOf(nodes);elements=List.copyOf(elements);columns=List.copyOf(columns);
    }
    public record Point(double x,double y,double z){}
    public record Element(double celsius,double compression,double set,double modulus,double mass,
                          double mobile,double withdrawn,double volume,double liquidShare,double outShare){}
    public record Column(double x,double y,double cx,double cy,double open,boolean obstacle,double plateC,double release,
                         double depth,double filmC,double mass,double mobile,double frozenDepth,
                         double lower,double upper,double lowerFrozen,double upperFrozen){}
    public record Summary(double meanC,double bodyMass,double filmMass,double filmLiquid,double height,
                          double baseArea,double heat,double tiltWork,double linkLoss,double residual){}

    /** x changes fastest. Corner bits 1, 2, 4 select high x, y and z respectively. */
    public Point vertex(int i,int v){
        int k=n+1;
        return nodes.get(i%n+(v&1)+k*(i/n%n+((v>>1)&1)+k*(i/n/n+(v>>2))));
    }
    static IslandSurface sample(State state){
        var r=state.rig;var s=state.s;var f=state.f;
        int n=s.resolution(),m=f.nx();
        double[] xyz=s.xyz(),temp=s.temperature(),set=s.plastic(),stress=s.stress(),
            volume=s.volume(),phase=s.liquid(),taken=s.withdrawal();
        var nodes=new ArrayList<Point>(xyz.length/3);
        var cells=new ArrayList<Element>(temp.length);
        var columns=new ArrayList<Column>(m*m);
        for(int j=0;j<xyz.length;j+=3)nodes.add(new Point(xyz[j],xyz[j+1],xyz[j+2]));
        for(int i=0;i<temp.length;i++)cells.add(new Element(temp[i],stress[i],set[i],s.stiffness(i),
                s.cellMass(i),s.mobileKg(i),s.activeKg()*taken[i],volume[i],phase[i],taken[i]));
        for(int i=0;i<m*m;i++)columns.add(new Column(f.x(i),f.y(i),f.access(i)>0?f.centroidX(i):Double.NaN,
                f.access(i)>0?f.centroidY(i):Double.NaN,f.access(i),f.obstacleAt(i),
                r.plate(i),r.rate(i),f.height(i),f.mass(i)>0?f.temperature(i):Double.NaN,
                f.mass(i),f.liquidMass(i),f.thicknessSolid(i),f.origin0(i),f.origin1(i),
                f.frozenOrigin0(i),f.frozenOrigin1(i)));
        double g=hypot(hypot(f.ax(),f.ay()),f.az());
        return new IslandSurface(state.time(),n,m,f.dx(),f.low(),f.high(),
                new Point(-f.ax()/g,-f.ay()/g,f.az()/g),nodes,cells,columns,
                new Summary(r.plateC(),s.mass(),f.mass(),f.liquidMass(),s.height(),s.contact(),
                    r.heat(),r.tiltWork(),r.linkLoss(),r.residual()));
    }

    /** Portable cell and current-geometry export. Blanks mean absent or undefined. */
    static void cells(IslandRun run,int k,Path path)throws IOException{
        try(var w=Files.newBufferedWriter(path,StandardOpenOption.CREATE_NEW)){
            w.write("schema,arm,record,state_sha256,time_s,n,m,pitch_m,low_m,high_m,up_x,up_y,up_z,"+
                "region,id,x_m,y_m,z_m,T_C,compression_Pa,axial_set,stiffness_Pa,mass_kg,liquid_kg,"+
                "withdrawn_kg,volume_m3,open_fraction,obstacle,plate_C,release_kg_s,film_m,solid_m,"+
                "lower_kg,upper_kg,lower_frozen_kg,upper_frozen_kg,open_x_m,open_y_m");
            for(int j=0;j<8;j++)for(String a:List.of("x","y","z"))w.write(","+a+j+"_m");
            w.write("\n");
            for(int side=0;side<2;side++){
                var s=sample(run.state(k,side));
                String prefix=VERSION+","+(side==0?"A":"B")+","+k+","+hex(hash().digest(run.at(k,side)))+
                    ","+s.seconds+","+s.n+","+s.m+","+s.pitch+","+s.low+","+s.high+
                    ","+s.up.x+","+s.up.y+","+s.up.z+",";
                for(int i=0;i<s.elements.size();i++){
                    Element e=s.elements.get(i);double x=0,y=0,z=0;
                    var coords=new StringBuilder();
                    for(int j=0;j<8;j++){
                        Point v=s.vertex(i,j);x+=v.x;y+=v.y;z+=v.z;
                        coords.append(',').append(v.x).append(',').append(v.y).append(',').append(v.z);
                    }
                    w.write(prefix+"body,"+i+","+x/8+","+y/8+","+z/8+","+e.celsius+","+e.compression+
                        ","+e.set+","+e.modulus+","+e.mass+","+e.mobile+","+e.withdrawn+","+e.volume+
                        ",".repeat(12)+coords+"\n");
                }
                for(int i=0;i<s.columns.size();i++){
                    Column c=s.columns.get(i);
                    w.write(prefix+"column,"+i+","+c.x+","+c.y+","+c.depth*.5+","+
                        (Double.isNaN(c.filmC)?"":Double.toString(c.filmC))+",,,,"+c.mass+","+c.mobile+
                        ",,"+c.open*s.pitch*s.pitch*c.depth+","+c.open+","+c.obstacle+","+c.plateC+","+c.release+
                        ","+c.depth+","+c.frozenDepth+","+c.lower+","+c.upper+","+c.lowerFrozen+","+c.upperFrozen+
                        (c.open==0?",,":","+c.cx+","+c.cy)+",".repeat(24)+"\n");
                }
            }
        }
    }
}
