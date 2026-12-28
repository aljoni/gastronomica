import java.io.Writer;
import java.nio.file.Path;
import org.gastronomica.HeatingLayer;
import org.gastronomica.HeatingLayer.Boundary;
import org.gastronomica.LipidExtraction;
import org.gastronomica.oil.OilTransfer.Layer;
import org.gastronomica.oil.OilTransfer.Oil;

/** Grid and step series, structural sensitivity and assumption envelopes. */
public final class Sensitivity {
    static HeatingLayer layer(String path,int n,double dt,double start,double h,double k) {
        return new HeatingLayer(ReleaseStudy.path(path),new HeatingLayer.Setup(
                .020,.010,k,n,dt,start,new Boundary(90,h),ReleaseStudy.INSULATED));
    }

    static void heat(Writer w,String series,String path,int n,double dt,double start,double h,double k) throws Exception {
        var layer=layer(path,n,dt,start,h,k);
        var s=layer.initial();
        int stride=ReleaseStudy.samples(dt);
        for (int interval:new int[]{1,11,48}) {
            s=s.advance(stride*interval);
            var t=s.totals();
            ReleaseStudy.row(w,series,path,n,dt,start,h,k,s.timeS(),s.plateFaceC(),s.topFaceC(),
                t.meanC(),t.solidFatKg()*1000,t.sensibleJ(),t.transitionJ(),t.residualJ());
        }
    }
    static void discharge(Writer w,String series,double dt,double a,double k,double p,double mu) throws Exception {
        var outlet=new LipidExtraction.Outlet(new Oil(900,mu),new Layer(.002,.25,k),.04,0);
        var rig=new LipidExtraction.Fixture(.02,30,90,10*.02/(.001*920),20,dt,outlet);
        var l=new LipidExtraction(ReleaseStudy.path("tail40"),rig);
        var s=l.initial();
        for (int stride:new int[]{1,11,48}) {
            s=s.advance(new LipidExtraction.Drive(a,p),ReleaseStudy.samples(dt)*stride);
            ReleaseStudy.row(w,series,dt,a,k,p,mu,outlet.ratePerS(p),s.timeS(),s.temperatureC(),
                    s.collectedKg()==0?"":s.receiverC(),s.collectedKg()*1000,s.thermalResidualJ(),
                    s.massResidualKg(),s.donorResidualJ(),s.receiverResidualJ(),s.workResidualJ());
        }
    }

    public static void main(String[] args) throws Exception {
        var out=Path.of(args[0]);
        try (var w=ReleaseStudy.writer(out,"heat-series","series,path,n,dt_s,start_C,h,k,t_s,plate_face_C,top_face_C,mean_C,solid_g,sensible_J,transition_J,residual_J")) {
            for (String path:new String[]{"tail40","scan43"}) {
                for (int n:new int[]{4,8,16,32,64,128}) {
                    heat(w,"space",path,n,.005,30,200,.23);
                    if (path.equals("tail40")) heat(w,"liquid",path,n,.005,43,200,.23);
                }
                for (double dt:new double[]{.25,.125,.0625,.03125,.015625,.01,.005})
                    heat(w,"time",path,32,dt,30,200,.23);
            }
            for (String path:new String[]{"tail40","tail43","scan43"})
                for (double h:new double[]{50,200,800})
                    for (double k:new double[]{.18,.23,.30})
                        heat(w,"envelope",path,32,.01,30,h,k);
        }
        try (var w=ReleaseStudy.writer(out,"transfer-series","series,dt_s,a,K,p,mu,b,t_s,donor_C,receiver_C,out_g,residual_J,residual_kg,donor_residual_J,receiver_residual_J,work_residual_J")) {
            for (double dt:new double[]{1,.5,.25,.125,.0625,.05,.025,.0125,.00625})
                discharge(w,"time",dt,.005,2e-13,1000,.020);
            for (double a:new double[]{.001,.005,.010})
                for (double k:new double[]{1e-13,2e-13,4e-13})
                    for (double p:new double[]{500,1000})
                        for (double mu:new double[]{.01,.02,.04})
                            discharge(w,"envelope",.05,a,k,p,mu);
        }
        try (var w=ReleaseStudy.writer(out,"stop","path,n,dt_s,last_step,last_s,face_C,reason")) {
            for (int n:new int[]{8,32,64,128,256,512}) {
                HeatingLayer.State s=null;
                double dt=.000025;
                try {
                    s=layer("original",n,dt,30,200,.23).initial();
                    while (s.timeS()<1) s=s.advance(1);
                    throw new AssertionError("Missing legacy stop");
                } catch (IllegalStateException e) {
                    if (!e.getMessage().startsWith("Face outside")) throw e;
                    ReleaseStudy.row(w,"original",n,dt,s==null?"":s.step(),s==null?"":s.timeS(),
                        s==null?"":s.plateFaceC(),e.getMessage().replace(',','/'));
                }
            }
        }
    }
}
