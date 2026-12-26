import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import static java.lang.Math.*;

/**
 * Immutable input snapshot → render-owned arrays. All dimensions and changes
 * of phase originate in LabEngine. No per-frame reconstruction of the cells.
 */
final class SceneFields {
    final JsonObject source;
    final String sample;
    final boolean inside;
    final long seed;
    final boolean dough;
    final double x, focusY;
    final float[] layers, rows;
    final Map<String,float[]> uniforms = new LinkedHashMap<>();

    private final float[] optical = new float[4], zones = new float[4], rates = new float[4];
    private final float[] stretch = {1,1,1,1};
    private int intervals, n;
    private double depth, initialDepth, initialFace, thin, thick;

    private static float[] v(double a, double b, double c, double d) {
        return new float[]{(float)a,(float)b,(float)c,(float)d};
    }

    private static double number(JsonObject o, String name) {
        return o==null ? 0 : o.get(name).getAsDouble();
    }

    private static JsonObject at(JsonArray a, int i) { return a.get(i).getAsJsonObject(); }

    private static double sat(double x) { return clamp(x,0,1); }

    Mesh.Shape shape(boolean cut) {
        return new Mesh.Shape(sample,seed,cut,intervals,initialDepth,initialFace,thin,thick);
    }

    boolean steam() { return uniforms.get("effect")[0]>.001; }
    boolean plume() { return uniforms.get("film")[1]>.001; }
    boolean block() { return uniforms.get("butter")[0]>0; }

    SceneFields(JsonObject s) {
        source = s;
        sample=s.get("sample").getAsString();
        seed=s.get("seed").getAsLong();
        dough=sample.equals("dough");
        boolean on=s.get("onPan").getAsBoolean(), turned=s.get("turned").getAsBoolean();
        boolean baking=sample.equals("oven") || dough;
        inside=sample.equals("oven") || dough && on;
        int code=switch (sample) {
            case "egg" -> 10;
            case "bacon" -> 11;
            case "steak" -> 12;
            case "dough" -> 13;
            case "empty", "oven" -> 0;
            default -> throw new IllegalArgumentException("No optical model for " + sample);
        };
        JsonObject strip=s.getAsJsonObject("strip"), bath=s.getAsJsonObject("medium");
        JsonObject pool=s.getAsJsonObject("vessel");
        if (pool==null && strip!=null) pool=strip.getAsJsonObject("pool");
        JsonArray regions=s.getAsJsonArray("regions");
        boolean empty=regions.isEmpty();
        JsonObject first=empty ? null : at(regions,0);
        int lanes=regions.size();
        n=empty ? 0 : first.getAsJsonArray("cells").size();
        JsonArray stations=strip==null ? null : strip.getAsJsonArray("stations");
        int count=stations==null ? 1:stations.size();
        layers=new float[max(1,n*lanes*count)*16];
        x=on || empty ? 0:351;
        double evaporation=number(s,"evaporationGPS");
        double offset=0;
        if (stations==null) {
            rows=new float[8];
            depth=empty ? number(s,"thicknessMm") : 0;
            double area=0,volume=0;
            for (int i=0;i<lanes;i++) {
                JsonObject r=at(regions,i);
                double face=number(r,"faceMm2"), d=number(r,"depthMm"), ref=number(r,"initialDepthMm");
                area+=face;
                volume+=face*d;
                depth=max(depth,d);
                initialFace+=number(r,"initialFaceMm2");
                initialDepth=max(initialDepth,ref);
                stretch[i+1]=(float)(d/ref);
                rates[i]=(float)(number(r,"localVaporGPS")/max(1e-14,evaporation));
                pack(i,r);
            }
            if (!empty) stretch[0]=(float)sqrt(area/initialFace);
            if (s.get("rim").getAsBoolean()) zones[0]=(float)sqrt(number(first,"faceMm2")/area);
            if (sample.equals("egg")) {
                thin=number(first,"initialDepthMm");
                thick=number(at(regions,1),"initialDepthMm");
                zones[2]=(float)sqrt(1-number(first,"faceMm2")/area);
                zones[3]=(float)sqrt(number(at(regions,2),"faceMm2")/area/(1200/9700.0));
            } else if (sample.equals("bacon")) {
                stretch[1]=(float)(volume/area/number(s,"thicknessMm"));
            }
            uniforms.put("sweep",new float[4]);
            uniforms.put("survey",new float[4]);
        } else {
            double width=0;
            for (int i=0;i<count;i++) {
                JsonObject st=at(stations,i);
                depth=max(depth,number(st,"thicknessMm"));
                width=max(width,number(st,"widthMm"));
                for (int j=0;j<lanes;j++) pack(i*lanes+j,at(st.getAsJsonArray("regions"),j));
            }
            offset=max(23,2.05+.59*width);
            rows=stationRows(strip,stations);
            double reference=number(strip,"referenceMm");
            double area=0;
            for (JsonElement r:at(stations,0).getAsJsonArray("regions"))
                area+=number(r.getAsJsonObject(),"initialFaceMm2");
            uniforms.put("sweep",v(intervals,count,lanes,reference));
            uniforms.put("survey",v(0,-1,area*count/reference/(code==11?2:1),number(s,"thicknessMm")));
        }
        focusY=(baking?max(19,depth*.43):depth*.33)+number(strip,"maxLiftMm")*.28;
        // Contact-weighted heat and mobile moisture drive local bead visibility.
        var footprint=ContactFootprint.of(s);
        double temperature=footprint.temperature(), moisture=footprint.moisture();
        optical[3]=on ? (float)(sat((temperature-60)/70)*sat(moisture*2)):0;
        double edge=cbrt(number(bath,"blockVolumeM3"))*1000;
        double radius=sqrt(number(bath,"filmAreaM2")/PI)*1000;
        double added=number(bath,"vaporKgPerS")*1000;
        double released=number(pool,"vaporGPS");
        double water=number(pool,"waterG"), lipid=number(pool,"lipidG");
        uniforms.put("scene",v(x,number(pool==null?s:pool,"panC"),0,0));
        uniforms.put("config",v(code,turned?1:0,n,seed%65363*.001));
        uniforms.put("effect",v(sat(evaporation*15),number(s,"dripGPS"),number(s,"liquidFatG"),on?1:0));
        uniforms.put("optical",optical);
        uniforms.put("stretch",stretch);
        uniforms.put("zones",zones);
        uniforms.put("rates",rates);
        uniforms.put("butter",v(edge,radius,number(bath,"browning"),number(bath,"degradation")));
        uniforms.put("film",v(number(bath,"foam"),sat((added+released)*9),number(bath!=null?bath:pool,"temperatureC"),0));
        uniforms.put("pool",v(sqrt(number(pool,"areaMm2")/PI),water/max(1e-12,water+lipid),lipid,number(pool,"depthMm")));
        uniforms.put("sources",v(sat(released*9),added/max(1e-10,added+released),offset,0));
        uniforms.put("bake",v(inside?1:0,sqrt(number(first,"faceMm2")/PI),depth,number(first,"initialDepthMm")));
    }

    /** One texel for each of the four vec4s in a Metal Layer. */
    private void pack(int index, JsonObject r) {
        JsonArray cells=r.getAsJsonArray("cells");
        double face=number(r,"faceMm2"), d=number(r,"depthMm");
        double edge=0, opacity=0;
        double base=2.0*n/number(r,"initialDepthMm");
        for (int i=0; i<n; i++) {
            JsonObject c=at(cells,i);
            double dz=number(c,"volumeMm3")/face/d;
            edge+=dz;
            double t=number(c,"temperatureC"), denat=number(c,"denatured"), gel=number(c,"gel");
            double set=number(c,dough?"setFraction":"coagulated");
            double mass=number(c,"massG"), mobile=number(c,"mobileG")/mass;
            double state=dough ? number(c,"aeration"):number(c,"liquidFatG")/max(1e-15,number(c,"fatG"));
            int k=16*(index*n+i);
            layers[k]=(float)t;
            layers[k+1]=(float)number(c,"moisture");
            layers[k+2]=(float)denat;
            layers[k+3]=(float)set;
            layers[k+4]=(float)number(c,"browning");
            layers[k+5]=(float)number(c,"degradation");
            layers[k+6]=(float)state;
            layers[k+7]=(float)number(c,"activity");
            layers[k+8]=(float)(number(c,"centerMm")/d);
            layers[k+9]=(float)edge;
            layers[k+10]=(float)mobile;
            layers[k+11]=(float)(number(c,"proteinG")/max(1e-15,mass-number(c,"waterG")));
            layers[k+12]=(float)(dough?number(c,"gelatinised"):gel);
            layers[k+13]=(float)number(c,"stiffness");
            layers[k+14]=(float)number(c,"crust");
            layers[k+15]=(float)number(c,"decomposition");
            opacity+=dz*(index==2 ? gel:denat*.38+number(c,"coagulated")*.62);
            if (sample.equals("egg") && index==2) zones[1]+=(float)(sat(base-i)*dz);
        }
        if (index<3) optical[index]=(float)opacity;
    }

    /** Knots retain solver displacement. Only widths and shading normals are interpolated. */
    private float[] stationRows(JsonObject strip, JsonArray stations) {
        JsonArray points=strip.getAsJsonArray("points");
        int p=points.size(), count=stations.size();
        intervals=p-1;
        float[] result=new float[(p+count)*8];
        double[] rate=new double[count];
        double total=0, acc=0, origin=number(strip,"spanMm")/2;
        for (int i=0;i<count;i++) {
            for (JsonElement r:at(stations,i).getAsJsonArray("regions"))
                rate[i]+=max(0,number(r.getAsJsonObject(),"localVaporGPS"));
            total+=rate[i];
        }
        for (int i=0;i<count;i++) {
            JsonObject station=at(stations,i);
            int k=(p+i)*8;
            acc+=rate[i];
            result[k]=(float)(number(station,"xMm")-origin);
            result[k+1]=(float)number(station,"liftMm");
            result[k+2]=(float)number(station,"slope");
            result[k+3]=(float)number(station,"thicknessMm");
            result[k+4]=(float)number(station,"widthMm");
            result[k+5]=(float)number(station,"lean");
            result[k+6]=(float)number(station,"contact");
            result[k+7]=(float)(total>0 ? acc/total : (i+1.0)/count);
        }
        for (int i=0;i<p;i++) {
            JsonObject q=at(points,i), a=at(points,max(0,i-1)), b=at(points,min(p-1,i+1));
            double slope=(number(b,"liftMm")-number(a,"liftMm"))/max(1e-9,number(b,"xMm")-number(a,"xMm"));
            int k=i*8;
            result[k]=(float)(number(q,"xMm")-origin);
            result[k+1]=(float)number(q,"liftMm");
            result[k+2]=(float)slope;
            double u=(double)i*count/intervals-.5;
            int lo=clamp((int)floor(u),0,count-1), hi=min(lo+1,count-1);
            float f=(float)sat(u-lo);
            for (int j=3;j<8;j++) {
                float l=result[(p+lo)*8+j], h=result[(p+hi)*8+j];
                result[k+j]=l+f*(h-l);
            }
        }
        return result;
    }

    /** Refresh only presentation-dependent channels between simulation steps. */
    void position(View view, int width, int height) {
        double a=view.yaw, t=view.pitch;
        Mesh.V focus=new Mesh.V(x+view.offsetX,focusY,view.offsetZ);
        Mesh.V eye=focus.add(new Mesh.V(cos(t)*sin(a),sin(t),cos(t)*cos(a)).scale(view.distance));
        Mesh.V origin=new Mesh.V(x,0,0);
        double aspect=(double)width/height, f=3.06*min(1,aspect/1.15), z=3200.0/(3-3200);
        uniforms.put("vp",project(eye,focus,f/aspect,f,z,-1,3*z,0));
        uniforms.put("sun",project(origin.add(new Mesh.V(-315,500,-260)),origin,1./298,1./298,-1./1300,0,0,1));
        uniforms.put("eye",v(eye.x(),eye.y(),eye.z(),0));
        uniforms.put("right",v(cos(a),0,-sin(a),0));
        uniforms.put("up",v(-sin(a)*sin(t),cos(t),-cos(a)*sin(t),0));
        uniforms.get("scene")[2]=view.phase;
        uniforms.get("scene")[3]=view.field;
        uniforms.put("probe",v(view.region,view.cell,view.highlight?1:0,view.cut?1:0));
        uniforms.get("film")[3]=view.contact?1:0;
        if (intervals>0) {
            uniforms.get("survey")[0]=view.contactMap?1:0;
            uniforms.get("survey")[1]=view.station;
        }
    }

    // Column-major projection with Metal clip depth. The vertex shader maps z into GL clip space.
    private static float[] project(Mesh.V eye, Mesh.V target, double sx, double sy,
                                   double sz, double sw, double dz, double dw) {
        Mesh.V z=eye.sub(target).normal(), x=new Mesh.V(0,1,0).cross(z).normal(), y=z.cross(x);
        float[] m=new float[16];
        double[] xs={x.x(),x.y(),x.z(),-eye.dot(x)};
        double[] ys={y.x(),y.y(),y.z(),-eye.dot(y)};
        double[] zs={z.x(),z.y(),z.z(),-eye.dot(z)};
        for (int i=0;i<4;i++) {
            m[i*4]=(float)(xs[i]*sx); m[i*4+1]=(float)(ys[i]*sy);
            m[i*4+2]=(float)(zs[i]*sz+(i==3?dz:0)); m[i*4+3]=(float)(zs[i]*sw+(i==3?dw:0));
        }
        return m;
    }
}
