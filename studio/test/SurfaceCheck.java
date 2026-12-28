package org.gastronomica.studio;
import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import org.gastronomica.*;
import static java.lang.Math.*;

/** Render, recover and compare the measured-in-model volumes. No graphical device needed. */
public final class SurfaceCheck {
    static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static final class Mesh implements MaterialSurface.Sink {
        double volume;
        int faces;
        long checksum=47;
        public void face(MaterialSurface.Point a,MaterialSurface.Point b,MaterialSurface.Point c){
            for(var p:new MaterialSurface.Point[]{a,b,c}){
                require(Double.isFinite(p.x()+p.y()+p.z()+p.nx()+p.ny()+p.nz()),"Nonfinite vertex");
                require(p.y()>=0&&hypot(p.x(),p.z())<=106.00001,"Outside support");
                checksum=31*checksum+p.hashCode();
            }
            double twice=(b.z()-a.z())*(c.x()-a.x())-(b.x()-a.x())*(c.z()-a.z());
            require(twice>=-1e-7,"Inverted surface");
            volume+=twice*(a.y()+b.y()+c.y())/6;
            faces++;
        }
    }
    static PanSheet.Parcel variant(PanSheet.Parcel p,int id,double x,double gap,long attach,long torn,double gel){
        return new PanSheet.Parcel(id,x,0,gap,p.pitch(),p.depth(),0,0,false,p.cells(),attach,torn,gel);
    }
    static void controls(PanSheet.Parcel p){
        double a=p.pitch();
        var i=variant(p,0,0,0,2,0,1);
        require(MaterialSurface.joined(i,variant(p,1,1.01*a,0,1,0,1)),"Direct attachment");
        require(!MaterialSurface.joined(i,variant(p,1,1.1*a,0,1,0,1)),"Spanning a gap");
        require(!MaterialSurface.joined(i,variant(p,1,a,.001,1,0,1)),"Lift");
        require(!MaterialSurface.joined(i,variant(p,1,a,0,0,0,1)),"Indirect path");
        var left=variant(p,0,0,0,0,0,0);
        require(!MaterialSurface.continuous(left,variant(p,1,a*1.02,0,0,0,0)),"Open wet slit");
        require(!MaterialSurface.continuous(left,variant(p,1,a,.001,0,0,0)),"Wet lift");
        require(!MaterialSurface.continuous(left,variant(p,1,.99*a,0,0,1,0)),"Wet tear");
        var rotated=new PanSheet.Parcel(1,a*1.02,0,0,a,p.depth(),PI/6,0,false,p.cells(),0,0,0);
        require(MaterialSurface.continuous(left,rotated)&&MaterialSurface.continuous(rotated,left),"Rotated footprint overlap");
        require(!MaterialSurface.joined(variant(p,0,0,0,0,2,0),variant(p,1,a,0,0,1,0)),"Torn seam");
    }
    static int envelopes,local;
    static void series(String name,Mixture m,int first,int count) {
        PanSheet s=PanSheet.spread(m.save());
        int strokes=0;
        controls(s.read().parcels().get(0));
        for(int t=0;t<=210;t++){
            if(t!=0){
                PanSheet.Stroke stroke=null;
                if(strokes<count&&t-1==first+8*strokes){
                    double a=2.399963229728653*strokes++,x=.070*StrictMath.cos(a),z=.070*StrictMath.sin(a);
                    stroke=new PanSheet.Stroke(-x,-z,x,z);
                }
                s.advance(125,t>180,stroke);
            }
            var r=s.read();
            int formed=0,broken=0;
            for(var p:r.parcels()){
                for(var q:r.parcels())if(p.id()<q.id()){
                    require(p.attachedTo(q.id())==q.attachedTo(p.id())&&p.tornFrom(q.id())==q.tornFrom(p.id()),"Pair");
                    if(p.attachedTo(q.id()))formed++;
                    if(p.tornFrom(q.id()))broken++;
                }
            }
            require(formed+broken==r.formed()&&broken==r.broken(),"Direct network");
            Mesh mesh=new Mesh();
            var stats=MaterialSurface.reconstruct(r,mesh);
            if(Continuum.support(r)!=null){
                require(broken==0&&r.maxGapM()==0,"Envelope eligibility");
                envelopes++;
            }else local++;
            double v=s.observe().volumeM3()*1e9;
            require(mesh.faces>0&&abs(mesh.volume/v-1)<1e-9&&stats.maxVolumeError()<1e-9,"Cap volume "+stats);
            if(t==0)require(stats.joined()==90,"Initial adjacency "+stats);
            if(t%30==0){
                byte[] before=s.save();
                Mesh repeat=new Mesh();
                require(MaterialSurface.reconstruct(s.read(),repeat).equals(stats)&&repeat.checksum==mesh.checksum,"Unstable geometry");
                require(Arrays.equals(before,s.save()),"Display mutation");
            }
            String localMetrics=stats.clipped()<0?"envelope,,,":String.format(Locale.ROOT,
                "patch,%d,%.12g,%.12g",stats.clipped(),stats.maxAreaError(),stats.maxDepthCorrection());
            System.out.printf(Locale.ROOT,"%s,%d,%d,%d,%d,%s,%.12g,%.12g,%.12g,%d,%d%n",
                name,t,formed,broken,stats.joined(),localMetrics,stats.maxVolumeError(),v,mesh.volume,mesh.faces,mesh.checksum);
        }
    }
    static void importFiles(Path original,Path trial)throws Exception{
        Files.createDirectory(trial);
        try(var walk=Files.walk(original)){
            for(Path file:walk.filter(Files::isRegularFile).sorted().toList()){
                String name=file.getFileName().toString();
                if(!name.endsWith(".gstudio")&&!name.endsWith(".tsv"))continue;
                var copy=trial.resolve(name);
                Files.copy(file,copy);
                boolean binary=name.endsWith(".gstudio");
                var a=binary?Session.load(copy):Session.replay(copy);
                require(a.importedEarlier(),"Previous version");
                try{if(binary)a.save(copy);else a.export(copy);throw new AssertionError("Overwrite");}
                catch(IOException ok){require(ok.getMessage().contains("preserve"),"Wrong refusal");}
                require(Arrays.equals(Files.readAllBytes(copy),Files.readAllBytes(file)),"Earlier bytes");
                var next=trial.resolve("new-"+name+".gstudio");
                a.save(next);
                var b=Session.load(next);
                require(!b.importedEarlier()&&Objects.equals(a.bed(),b.bed())&&a.account().equals(b.account()),"Migration");
                a.advance(1);b.advance(1);
                require(Objects.equals(a.bed(),b.bed())&&a.account().equals(b.account()),"Continuation");
                System.out.println("PASS "+name);
            }
        }
    }
    static void timing(){
        var s=PanSheet.spread(new Mixture().add(Ingredients.builtIn().get("egg"),.08,20).save());
        long[] compute=new long[120],surface=new long[120];
        long sum=0;
        for(int i=-30;i<120;i++){
            long a=System.nanoTime();s.advance(125,false,null);long b=System.nanoTime();
            var m=new Mesh();MaterialSurface.reconstruct(s.read(),m);long c=System.nanoTime();sum+=m.faces;
            if(i>=0){compute[i]=b-a;surface[i]=c-b;}
        }
        Arrays.sort(compute);Arrays.sort(surface);
        System.out.printf(Locale.ROOT,"one simulated second median %.3f ms p95 %.3f ms · reconstruction plus auditing median %.3f ms p95 %.3f ms · %d faces%n",
            (compute[59]+compute[60])*5e-7,compute[113]*1e-6,(surface[59]+surface[60])*5e-7,surface[113]*1e-6,sum);
    }
    public static void main(String[] args)throws Exception{
        if(args.length==2){importFiles(Path.of(args[0]),Path.of(args[1]));return;}
        if(Arrays.equals(args,new String[]{"timing"})){timing();return;}
        var foods=Ingredients.builtIn();
        var a=new Mixture().add(foods.get("egg"),.080,20).advance(6,Environment.insulated(),Action.STIR,.75);
        System.out.println("case,t_s,intact,torn,eligible_pairs_or_seams,surface,area_limited,max_area_rel,max_inner_ring_correction_mm,max_volume_rel,solver_mm3,cap_mm3,triangles,display_hash");
        series("still",a,0,0);series("early",a,8,6);series("late",a,104,6);series("regular",a,8,22);
        var b=new Mixture().add(foods.get("water"),.06,20).add(foods.get("flour"),.02,20)
            .advance(6,Environment.insulated(),Action.STIR,.75);
        series("slurry",b,8,22);
        require(envelopes>0&&local>0,"Both surface paths");
        System.err.println("Equal-area "+envelopes+" local "+local);
    }
}
