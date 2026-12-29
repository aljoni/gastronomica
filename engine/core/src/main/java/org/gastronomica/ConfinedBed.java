package org.gastronomica;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * Saturated one-dimensional small-strain reference-column experiment.
 * SI except temperature in degrees Celsius. Thread confined, atomic steps.
 * Permanent skeleton, one carrier and two sharp reversible populations.
 * No empty pores, surface tension, gravity, inlet, reaction or density change on conversion.
 */
public final class ConfinedBed {
    public static final String VERSION="confined-bed/2";
    private static final long TAG=0x4342454400000002L;
    private static final double REF=15;
    /** Synthetic piston rating, not an estimate of admissible material pressure. */
    public static final double MAX_LOAD_PA=2e6;
    private static void require(boolean ok,String why) {
        if(!ok)throw new IllegalArgumentException(why);
    }
    private static double finite(double x) {
        require(Double.isFinite(x),"Non-finite input or state");
        return x;
    }
    private static double positive(double x) {
        require(finite(x)>0,"Expected a positive value");
        return x;
    }

    /** Initial volume fractions. Mobility in m²/(Pa s), constrained modulus in Pa.
     * Infinite set viscosity selects an elastic frame. Threshold slope in Pa per crystal volume fraction. */
    public record Material(double frame,double carrier,double a,double b,double frameDensity,double poreDensity,
            double cp,double latent,double lowC,double highC,double conductivity,double modulus,
            double mobility,boolean variableAccess,double setViscosity,double yieldPa,double yieldSlope) {
        public Material {
            require(frame>0 && frame<1 && carrier>=0 && a>=0 && b>=0 &&
                    Math.abs(frame+carrier+a+b-1)<1e-15,"Initial volume incompatible with saturation");
            positive(frameDensity); positive(poreDensity); positive(cp); positive(latent);
            require(finite(lowC)>-273.15 && finite(highC)>lowC,"Unordered transition temperatures");
            positive(conductivity); positive(modulus);
            require(finite(mobility)>=0 && setViscosity>0 && finite(yieldPa)>=0 &&
                    finite(yieldSlope)>=0,"Invalid mobility or frame resistance");
        }
    }
    /** Thermal contact W/(m² K), gauge load Pa. Speed in m/s positive for compression.
     * Zero speed selects force control. Positive speed determines the load. Series filter resistance in Pa s/m. */
    public record Drive(double bathC,double contact,double loadPa,boolean open,double speed,double filter) {
        public Drive(double bathC,double contact,double loadPa,boolean open,double speed){
            this(bathC,contact,loadPa,open,speed,0);
        }
        public Drive {
            require(finite(filter)>=0,"Invalid filter resistance");
            require(finite(bathC)>-273.15 && finite(contact)>=0 && finite(loadPa)>=0 && finite(speed)>=0 &&
                    (speed==0 || (open && loadPa==0)),"Incompatible temperature, force, outlet or speed");
        }
    }
    /** Phase masses are subsets of A and B. Pressure uses the most recent load.
     * Face rate is the preceding step average through the lower face, positive downwards. */
    public record Layer(double temperatureC,double carrierKg,double aKg,double bKg,double liquidAkg,
            double liquidBkg,double enthalpyJ,double thicknessM,double strain,double set,double framePa,
            double pressurePa,double faceM3s,double liquidFraction,double thresholdPa) {}
    public record Totals(double seconds,long steps,double heightM,double loadPa,double carrierOutKg,
            double aOutKg,double bOutKg,double bathJ,double workJ,double exportedJ,double thermalJ,
            double elasticJ,double hydraulicJ,double plasticJ,double errorJ) {
        public double collectedKg(){return carrierOutKg+aOutKg+bOutKg;}
    }
    private static final class State {
        double oil,a,b,h,e,z,rate;
        double t,la,lb;
        // Keep the roundoff of internal species exchanges in the restart state.
        double oilLow,aLow,bLow;
        static double residual(double prior,double delta,double sum){
            double d=sum-prior;
            return (prior-(sum-d))+(delta-d);
        }
        void add(double x,double y,double z){
            double u=oil+x,w=a+y,r=b+z;
            oilLow+=residual(oil,x,u);
            aLow+=residual(a,y,w);
            bLow+=residual(b,z,r);
            oil=u+oilLow;a=w+aLow;b=r+bLow;
            oilLow-=oil-u;aLow-=a-w;bLow-=b-r;
            require((oil>0||oilLow>=0)&&(a>0||aLow>=0)&&(b>0||bLow>=0),"Negative species remainder");
        }
        double mobile(){return oil+la+lb;}
    }
    private final Material m;
    private final int n;
    private final double area,height,dx,v,solid,scale,initialC,start;
    private State[] live,stage,next;
    private final double[] conduct,flux,loss,moved;
    private double time,load,out0,out1,out2,bath,work,export,hydraulic,plastic;
    private long steps;

    public ConfinedBed(Material medium,int layers,double depthM,double areaM2,double startC) {
        require(medium!=null && layers>0 && finite(startC)>-273.15,"Invalid column");
        m=medium;
        n=layers;
        area=positive(areaM2);
        height=positive(depthM);
        dx=positive(height/n);
        v=positive(dx*area);
        solid=positive(v*m.frame*m.frameDensity);
        scale=positive(v*m.poreDensity);
        initialC=startC;
        live=new State[n]; stage=new State[n]; next=new State[n];
        conduct=new double[n];flux=new double[n];loss=new double[n];moved=new double[n];
        for(int i=0;i<n;i++){
            State c=new State();
            live[i]=c;stage[i]=new State();next[i]=new State();
            c.oil=scale*m.carrier;c.a=scale*m.a;c.b=scale*m.b;
            c.h=capacity(c)*(startC-REF)+m.latent*((startC>m.lowC?c.a:0)+(startC>m.highC?c.b:0));
            invert(c);
            require(Math.abs(c.t-startC)<1e-8,"Initial temperature inversion");
        }
        start=finite(live[0].h*n);
        audit(live,0,0,0,0,0,0,0);
    }
    public int size(){return n;}
    private double capacity(State c){return (solid+c.oil+c.a+c.b)*m.cp;}
    private double stress(State c){return m.modulus*(c.e-c.z);}
    private double yieldLimit(State c){return m.yieldPa+m.yieldSlope*((c.a-c.la)+(c.b-c.lb))/scale;}
    private double elastic(State c){return .5*v*stress(c)*(c.e-c.z);}
    private void invert(State c){
        require(c.oil>=0 && c.a>=0 && c.b>=0,"Negative local inventory");
        double cv=positive(capacity(c)),l=m.latent,lo=cv*(m.lowC-REF),hi=cv*(m.highC-REF);
        double ea=l*c.a,eb=l*c.b,h=finite(c.h);
        c.la=0;c.lb=0;
        if(h<=lo)c.t=REF+h/cv;
        else if(h<lo+ea){
            c.t=m.lowC;c.la=(h-lo)/l;
        } else if(h<=hi+ea){
            c.la=c.a;c.t=REF+(h-ea)/cv;
        } else if(h<hi+ea+eb){
            c.la=c.a;c.lb=(h-(hi+ea))/l;c.t=m.highC;
        } else {
            c.la=c.a;c.lb=c.b;c.t=REF+(h-ea-eb)/cv;
        }
        require(c.t>-273.15 && c.la>=0 && c.la<=c.a && c.lb>=0 && c.lb<=c.b &&
                Math.abs(cv*(c.t-REF)+l*(c.la+c.lb)-h)<1e-10,"Local enthalpy or phase loss of precision");
    }
    public Layer layer(int i){
        State c=live[i];
        return new Layer(c.t,c.oil,c.a,c.b,c.la,c.lb,c.h,dx*(1-c.e),c.e,c.z,stress(c),
                load-stress(c),c.rate,c.mobile()/(scale*(1-c.e)),yieldLimit(c));
    }
    public Totals totals(){
        double h=0,u=0,length=0;
        for(State c:live){h+=c.h;u+=elastic(c);length+=dx*(1-c.e);}
        return new Totals(time,steps,length,load,out0,out1,out2,bath,work,export,h,u,hydraulic,plastic,
                h+u+export-start-bath-work);
    }
    private void audit(State[] states,double oil,double a,double b,double q,double w,double carried,double force){
        double total=0,volume=0,co=oil,ca=a,cb=b;
        require(oil>=0 && a>=0 && b>=0 && finite(force)>=0 && force<=MAX_LOAD_PA,"Collector or load");
        for(State c:states){
            require(Math.abs(c.e)<=.2 && c.z>=0 && c.z<=.2,"Outside small-strain study");
            require(finite(force-stress(c))>-101325,"Non-positive absolute pressure");
            double actual=v*m.frame+(c.oil+c.a+c.b)/m.poreDensity;
            require(Math.abs(actual-v*(1-c.e))<=Math.min(3e-17,1e-10*v),"Local saturation discrepancy");
            volume+=actual;
            total+=c.h+elastic(c);
            co+=c.oil;ca+=c.a;cb+=c.b;
        }
        require(Math.abs(volume+(oil+a+b)/m.poreDensity-height*area)<=3e-17,"Total volume");
        require(Math.abs(co-scale*m.carrier*n)<=1e-12 && Math.abs(ca-scale*m.a*n)<=1e-12 &&
                Math.abs(cb-scale*m.b*n)<=1e-12,"Species budget");
        require(Math.abs(total+carried-start-q-w)<=1e-8,"Total energy budget");
    }
    private static void copy(State from,State to){
        to.oilLow=from.oilLow;to.aLow=from.aLow;to.bLow=from.bLow;
        to.oil=from.oil;to.a=from.a;to.b=from.b;to.e=from.e;to.z=from.z;to.h=from.h;
    }
    private double heat(double dt,Drive d){
        double q=0;
        for(int i=0;i<n;i++){
            State c=live[i];
            copy(c,stage[i]);
            double r=dx*(1-c.e)/(2*m.conductivity);
            conduct[i]=i>0?area/(r+dx*(1-live[i-1].e)/(2*m.conductivity)):
                    d.contact==0?0:area/(r+1/d.contact);
        }
        for(int i=0;i<n;i++){
            require(dt*(conduct[i]+(i+1<n?conduct[i+1]:0))<=capacity(live[i]),"Heat timestep");
            double delta=dt*conduct[i]*((i>0?live[i-1].t:d.bathC)-live[i].t);
            stage[i].h+=delta;
            if(i>0)stage[i-1].h-=delta;
            else q=delta;
        }
        for(int i=0;i<n;i++){invert(stage[i]);copy(stage[i],next[i]);}
        return q;
    }
    private double localG(State c){
        if(c.mobile()==0)return 0;
        double ratio=m.variableAccess?c.mobile()/((1-m.frame)*scale):1;
        return finite(area*m.mobility/dx*ratio*ratio);
    }
    private double faces(double dt,Drive d){
        double last=localG(stage[0]);
        conduct[0]=d.open?2*last:0;
        if(d.filter>0 && conduct[0]>0)conduct[0]=positive(1/(1/conduct[0]+d.filter/area));
        double force=d.loadPa;
        if(d.speed>0){
            require(conduct[0]>0,"Cannot prescribe motion without a connected liquid outlet");
            force=finite(stress(stage[0])+area*d.speed/conduct[0]);
            require(force>=0,"Would require tensile piston");
        }
        for(int i=1;i<n;i++){
            double here=localG(stage[i]);
            conduct[i]=last==0 || here==0?0:2/(1/last+1/here);
            last=here;
        }
        require(force<=MAX_LOAD_PA,"Piston rating");
        Arrays.fill(loss,0);Arrays.fill(moved,0);
        for(int i=0;i<n;i++){
            require(dt*m.modulus*(conduct[i]+(i+1<n?conduct[i+1]:0))<=v,"Hydraulic timestep");
            require(finite(force-stress(stage[i]))>-101325,"Pressure before flux");
            double dp=i==0?Math.max(0,force-stress(stage[0])):stress(stage[i-1])-stress(stage[i]);
            double dv=i==0 && d.speed>0?area*d.speed*dt:dt*conduct[i]*dp;
            flux[i]=dv;
            next[i].rate=finite(dv/dt);
            int donor=dv>=0?i:i-1;
            moved[donor]+=Math.abs(dv)*m.poreDensity;
            double joules=dv*dp;
            loss[i]+=i==0?joules:.5*joules;
            if(i>0)loss[i-1]+=.5*joules;
        }
        for(int i=0;i<n;i++)
            require(moved[i]<=stage[i].mobile(),"Disconnected or exhausted donor");
        return force;
    }
    public void step(double dt,Drive d){step(dt,d,false);}
    // The reverse pass is a numerical order probe. All demands come from one snapshot.
    void step(double dt,Drive d,boolean reverse){
        double later=finite(time+positive(dt));
        require(later>time && steps<Long.MAX_VALUE,"Clock precision");
        double q=heat(dt,d),force=faces(dt,d);
        double oil=out0,a=out1,b=out2,carried=export;
        double flowWork=force*flux[0],dh=0,dzHeat=0;
        for(int k=0;k<n;k++){
            int i=reverse?n-1-k:k;
            if(flux[i]==0)continue;
            int donor=flux[i]>0?i:i-1,receiver=flux[i]>0?i-1:i;
            State source=stage[donor],debit=next[donor];
            double mass=Math.abs(flux[i])*m.poreDensity;
            double share=mass/source.mobile();
            double x=share*source.oil,y=share*source.la,z=share*source.lb;
            require(share>0 && Math.abs(x+y+z-mass)<=1e-12*mass,"Unresolved liquid partition");
            double energy=m.cp*(source.t-REF)*(x+y+z)+m.latent*(y+z);
            debit.add(-x,-y,-z);debit.h-=energy;
            if(receiver<0){
                require((x==0||source.oil-x!=source.oil) && (y==0||source.a-y!=source.a)
                        && (z==0||source.b-z!=source.b),"Below outlet precision");
                oil+=x;a+=y;b+=z;carried+=energy;
            }else{
                State credit=next[receiver];
                credit.add(x,y,z);credit.h+=energy;
            }
        }
        for(int i=0;i<n;i++){
            State c=next[i];
            double de=(flux[i]-(i+1<n?flux[i+1]:0))/v;
            c.e+=de;
            require(finite(force-stress(c))>-101325,"Pressure before set");
            double r=loss[i]-.5*m.modulus*v*de*de;
            require(r>=0,"Unfunded hydraulic step");
            c.h+=r;dh+=r;
            invert(c);
            double over=stress(c)-yieldLimit(c);
            if(over>0 && Double.isFinite(m.setViscosity)){
                double before=elastic(c);
                c.z+=over/m.modulus*(-StrictMath.expm1(-m.modulus*dt/m.setViscosity));
                double diss=before-elastic(c);
                require(diss>=0,"Unfunded set");
                c.h+=diss;dzHeat+=diss;
                invert(c);
            }
        }
        audit(next,oil,a,b,bath+q,work+flowWork,carried,force);
        require(Math.abs(work+flowWork-(hydraulic+dh+plastic+dzHeat+stored(next)))<=1e-10,
                "Mechanical budget");
        State[] prior=live;
        live=next;next=prior;
        time=later;steps++;bath+=q;work+=flowWork;export=carried;
        out0=oil;out1=a;out2=b;load=force;
        hydraulic+=dh;plastic+=dzHeat;
    }
    private double stored(State[] states){
        double total=0;
        for(State c:states)total+=elastic(c);
        return total;
    }
    private static byte[] digest(byte[] b){
        try{
            var md=MessageDigest.getInstance("SHA-256");
            md.update(b,0,b.length-32);
            return md.digest();
        }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    /** Big endian. The final 32 bytes detect accidental corruption. */
    public byte[] checkpoint(){
        var b=ByteBuffer.allocate(Math.addExact(285,Math.multiplyExact(80,n)));
        b.putLong(TAG).putInt(n).putLong(steps).put((byte)(m.variableAccess?1:0));
        for(double val:new double[]{m.frame,m.carrier,m.a,m.b,m.frameDensity,m.poreDensity,m.cp,m.latent,
                m.lowC,m.highC,m.conductivity,m.modulus,m.mobility,m.setViscosity,m.yieldPa,m.yieldSlope,
                height,area,initialC,time,load,out0,out1,out2,bath,work,export,hydraulic,plastic})b.putDouble(val);
        for(State c:live)b.putDouble(c.oil).putDouble(c.a).putDouble(c.b).putDouble(c.h)
                .putDouble(c.e).putDouble(c.z).putDouble(c.rate).putDouble(c.oilLow).putDouble(c.aLow).putDouble(c.bLow);
        b.put(digest(b.array()));
        return b.array();
    }
    public static ConfinedBed restore(byte[] bytes){
        require(bytes.length>=365 && Arrays.equals(digest(bytes),
                Arrays.copyOfRange(bytes,bytes.length-32,bytes.length)),"Damaged bed record");
        var in=ByteBuffer.wrap(bytes);
        require(in.getLong()==TAG,"Bed record version");
        int n=in.getInt();
        long count=in.getLong();
        byte flag=in.get();
        require(count>=0 && n>0 && bytes.length==285L+80L*n && (flag==0||flag==1),"Record shape");
        var p=new Material(in.getDouble(),in.getDouble(),in.getDouble(),in.getDouble(),in.getDouble(),in.getDouble(),
                in.getDouble(),in.getDouble(),in.getDouble(),in.getDouble(),in.getDouble(),in.getDouble(),
                in.getDouble(),flag==1,in.getDouble(),in.getDouble(),in.getDouble());
        var s=new ConfinedBed(p,n,in.getDouble(),in.getDouble(),in.getDouble());
        s.steps=count;s.time=finite(in.getDouble());s.load=in.getDouble();
        s.out0=in.getDouble();s.out1=in.getDouble();s.out2=in.getDouble();
        s.bath=in.getDouble();s.work=in.getDouble();s.export=in.getDouble();
        s.hydraulic=in.getDouble();s.plastic=in.getDouble();
        for(State c:s.live){
            c.oil=in.getDouble();c.a=in.getDouble();c.b=in.getDouble();
            c.h=in.getDouble();c.e=in.getDouble();c.z=in.getDouble();c.rate=finite(in.getDouble());c.oilLow=finite(in.getDouble());
            c.aLow=finite(in.getDouble());c.bLow=finite(in.getDouble());s.invert(c);
            require(Math.abs(c.oilLow)<=Math.ulp(c.oil) && Math.abs(c.aLow)<=Math.ulp(c.a)
                    && Math.abs(c.bLow)<=Math.ulp(c.b),"Unresolved remainder");
        }
        require(s.time>=0 && (s.time==0)==(count==0) && s.hydraulic>=0 && s.plastic>=0 &&
                Math.abs(s.work-s.hydraulic-s.plastic-s.stored(s.live))<=1e-10,"Stored work or time");
        s.audit(s.live,s.out0,s.out1,s.out2,s.bath,s.work,s.export,s.load);
        return s;
    }
}
