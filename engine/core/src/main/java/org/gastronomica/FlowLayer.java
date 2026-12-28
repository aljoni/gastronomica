package org.gastronomica;

import java.io.*;
import java.util.*;
import java.util.zip.CRC32;
import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/**
 * Two co-moving constituents on a horizontal finite-volume mesh. State per
 * constituent is dry mass, water, sensible energy and two protein histories.
 * All units SI except degrees Celsius. Depth-averaged, creeping, no inertia.
 * No plate heat capacity, fracture, droplet kinetics or mechanical work.
 */
public final class FlowLayer {
    public record Cell(int id,double x,double z,double depth,double massKg,double temperatureC,
                       double moisture,double fat,double protein,double setting,double emulsion,
                       double emulsionC,double matrixC) {}
    public record Reading(int n,double dx,List<Cell> cells,int seconds,int touched,double meanC,
                          double kg,double emulsionKg,double setting,double contactM2) {
        public Reading { cells=List.copyOf(cells); }
    }
    /** The second feed enters already dispersed. Resistance parameters are hypotheses. */
    public record Law(int n,int hz,double viscosityPaS,double emulsionRatio,double exchangeWm2K,
                      double panWm2K,double vaporConductance,double drag) {
        public Law {
            if(n<15||n>65||n%2==0||hz<10||hz>200) throw new IllegalArgumentException("Odd grid 15–65 and 10–200 Hz required");
            Checks.range("effective viscosity",viscosityPaS,.1,200);
            Checks.range("relative viscosity",emulsionRatio,.1,20);
            Checks.range("exchange",exchangeWm2K,0,3000);
            Checks.range("plate",panWm2K,0,800);
            Checks.range("mass transfer",vaporConductance,0,1e-7);
            Checks.range("tool entrainment",drag,0,1);
        }
        public static Law standard(int n){ return new Law(n,25,2,2,300,300,2e-8,.74); }
    }
    public record Budget(double matrixWaterLossKg,double dispersedWaterLossKg,double toMatrixJ,
                         double boundaryJ,double vaporJ,double travelKgM,long steps,double peakDepthM) {}
    private static final int MAGIC=0x464c5931;
    private static final double R=.106;
    private final Law law;
    private final int n,count;
    private final double dx,area;
    private final boolean[] inside;
    private final double[] x,z;
    private static final int D=0,W=1,E=2,U=3,G=4,F=5;
    private final double[][] q,delta;
    private final double[] depth,conduct,ux,uz;
    private final boolean[] hit;
    private final Feed[] feed=new Feed[2];
    private int seconds,touched;
    private long steps;
    private double boundary,vapor,inter,travel,peak;
    private final double[] loss=new double[2];

    private static final class Feed {
        final byte[] bytes;
        final Batch b;
        final double dry,cp,v,fat,protein,susceptible;
        Feed(byte[] packet,boolean second) {
            bytes=packet.clone();
            b=Checkpoint.read(bytes,List.of()).batch();
            double m=b.massKg();
            Checks.range("mass g",m*1000,second?2-1e-9:40-1e-9,second?40+1e-9:150+1e-9);
            Checks.range("temperature",b.temperatureC,1,95);
            if(b.particleSizeM>.0001 || b.iceKg!=0||b.yeastKg!=0||b.kg(CO2)!=0||b.kg(ETHANOL)!=0||
               b.kg(STARCH)!=0||b.kg(FIBRE)!=0||b.kg(WATER)/m<.30||b.kg(WATER)/m>.95||
               b.kg(PROTEIN)/m<.005 || b.specificVolume<.0008 || b.specificVolume>.0013 ||
               !second && (b.coagulableKg/m<.03 || b.kg(WATER)/m<.55 || b.kg(FAT)/m>.25))
                throw new IllegalArgumentException("Requires a fine liquid protein matrix (≤100 µm), without gas, starch, ice or fibre.");
            dry=m-b.kg(WATER); cp=b.dryCapacity()/dry;
            v=(m*b.specificVolume-b.kg(WATER)/1000)/dry;
            if(v<=0)throw new IllegalArgumentException("Incompatible density and water fraction");
            fat=b.kg(FAT)/dry;protein=b.kg(PROTEIN)/dry;susceptible=b.coagulableKg/dry;
        }
    }
    private FlowLayer(Law law){
        this.law=law;n=law.n;count=n*n;dx=2*R/n;area=dx*dx;
        inside=new boolean[count];hit=new boolean[count];x=new double[count];z=new double[count];
        depth=new double[count];conduct=new double[count];ux=new double[count];uz=new double[count];
        q=new double[2*F][count];delta=new double[2*F][count];
        for(int i=0;i<count;i++){
            x[i]=(i%n-n/2)*dx; z[i]=(i/n-n/2)*dx;
            inside[i]=hypot(abs(x[i])+dx/2,abs(z[i])+dx/2)<=R;
        }
    }
    public static FlowLayer spread(byte[] source,Law law){
        var a=new FlowLayer(law);
        a.deposit(source,0,0,0,.077);
        a.verify();
        return a;
    }
    /** One already emulsified feed. Coordinates and radius in metres. No instantaneous bulk blend. */
    public FlowLayer withEmulsion(byte[] packet,double centreX,double centreZ,double radius){
        if(feed[1]!=null)throw new IllegalStateException("Only one secondary liquid admission is supported.");
        Checks.range("deposit radius m",radius,.028,.060);
        Checks.range("deposit offset m",hypot(centreX,centreZ),0,.07);
        var result=branch();
        result.deposit(packet,1,centreX,centreZ,radius);
        result.verify();return result;
    }
    private void deposit(byte[] packet,int f,double cx,double cz,double radius){
        var a=feed[f]=new Feed(packet,f==1);
        // Cell quadrature of prescribed pour footprint, compact and normalised on the active domain.
        double[] weight=new double[count];double sum=0;
        for(int i=0;i<count;i++)if(inside[i]){
            for(int k=0;k<4;k++)for(int j=0;j<4;j++){
                double xx=x[i]+dx*((j+.5)/4-.5)-cx,zz=z[i]+dx*((k+.5)/4-.5)-cz;
                double r2=(xx*xx+zz*zz)/(radius*radius);
                if(r2<1)weight[i]+=f==0?1:1-r2;
            }
            sum+=weight[i];
        }
        if(!(sum>0))throw new IllegalArgumentException("No receiving area");
        int j=F*f;
        for(int i=0;i<count;i++){
            double p=weight[i]/sum;
            q[j+D][i]=p*a.dry;q[j+W][i]=p*a.b.kg(WATER);q[j+E][i]=p*a.b.enthalpy();
            q[j+U][i]=p*a.b.denatured*a.b.kg(PROTEIN);
            q[j+G][i]=p*a.b.coagulated*a.b.kg(PROTEIN);
            peak=max(peak,height(i));
        }
    }
    public FlowLayer branch(){
        var b=new FlowLayer(law);
        System.arraycopy(feed,0,b.feed,0,2);
        for(int j=0;j<q.length;j++)System.arraycopy(q[j],0,b.q[j],0,count);
        b.seconds=seconds;b.touched=touched;b.steps=steps;
        b.boundary=boundary;b.vapor=vapor;b.inter=inter;b.travel=travel;b.peak=peak;
        System.arraycopy(loss,0,b.loss,0,2);return b;
    }
    public Law law(){return law;}
    public int seconds(){return seconds;}
    public boolean hasEmulsion(){return feed[1]!=null;}
    public Budget budget(){return new Budget(loss[0],loss[1],inter,boundary,vapor,travel,steps,peak);}
    private double cap(int i,int j){return q[j+D][i]*feed[j/F].cp+q[j+W][i]*4180;}
    private double vol(int i,int j){return q[j+D][i]*feed[j/F].v+q[j+W][i]*.001;}
    private double height(int i){return (vol(i,0)+(hasEmulsion()?vol(i,F):0))/area;}
    private double mass(int i,int j){return q[j+D][i]+q[j+W][i];}
    private double setting(int i){
        double a=feed[0].susceptible*q[D][i];return a>0?min(1,q[G][i]/a):0;
    }
    private static double cover(double h){return min(1,h/.0007);}
    public Reading read(){
        var cells=new ArrayList<Cell>(count);
        double heat=0,c=0,kg=0,em=0,gel=0,patch=0;
        for(int i=0;i<count;i++){
            double b=mass(i,F),m=mass(i,0)+b,h=height(i);
            double a=cap(i,0),d=hasEmulsion()?cap(i,F):0;
            double fat=feed[0].fat*q[D][i],pro=feed[0].protein*q[D][i];
            if(hasEmulsion()){fat+=feed[1].fat*q[F+D][i];pro+=feed[1].protein*q[F+D][i];}
            double e=q[E][i]+q[F+E][i],den=m>0?m:1;
            heat+=e;c+=a+d;kg+=m;em+=b;gel+=q[G][i];patch+=area*cover(h);
            cells.add(new Cell(i,x[i],z[i],h,m,a+d>0?e/(a+d):0,(q[W][i]+q[F+W][i])/den,
                fat/den,pro/den,setting(i),b/den,d>0?q[F+E][i]/d:0,a>0?q[E][i]/a:0));
        }
        return new Reading(n,dx,cells,seconds,touched,heat/c,kg,em,gel/feed[0].b.coagulableKg,patch);
    }
    public Kitchen.Account account(){
        double m0=0,e0=0,m=0,e=0;
        for(var f:feed)if(f!=null){m0+=f.b.massKg();e0+=f.b.enthalpy();}
        for(int i=0;i<count;i++){m+=mass(i,0)+mass(i,F);e+=q[E][i]+q[F+E][i];}
        return new Kitchen.Account(m0,e0,m,e,0,boundary,0,loss[0]+loss[1],vapor);
    }
    public Observation observe(){
        Batch total=null;double volume=0;
        for(int k=0;k<2;k++)if(feed[k]!=null){
            var a=feed[k].b.copy();int j=k*F;
            double water=0,u=0,g=0;
            for(int i=0;i<count;i++){water+=q[j+W][i];u+=q[j+U][i];g+=q[j+G][i];volume+=vol(i,j);}
            a.setKg(WATER,water);a.evaporatedKg+=loss[k];
            a.denatured=u/a.kg(PROTEIN);a.coagulated=g/a.kg(PROTEIN);
            a.temperatureC=a.surfaceC=0;
            if(total==null)total=a;else total.combine(a,false);
        }
        total.temperatureC=total.surfaceC=account().storedJ()/total.heatCapacity();
        total.seconds=seconds+feed[0].b.seconds;
        total.specificVolume=volume/total.massKg();total.heatJ+=boundary;total.vaporEnthalpyJ+=vapor;
        return total.observe(List.of());
    }


    /** Explicit operator split. Return a new physical state, never partially advance this one. */
    public FlowLayer evolved(double plateC,int duration,PanSheet.Stroke sweep){
        Checks.range("plate C",plateC,1,180);
        if(duration<1||duration>86400-seconds||sweep!=null&&duration!=1)throw new IllegalArgumentException("Invalid layer duration");
        var t=branch();
        for(int s=0;s<duration;s++)t.second(plateC,sweep);
        return t;
    }
    private void second(double plate,PanSheet.Stroke sweep){
        Arrays.fill(hit,false);
        double dt=1./law.hz;
        for(int k=0;k<law.hz;k++){
            double t=k*dt,end=(k+1)*dt;
            int calls=0;
            while(end-t>1e-13){
                if(++calls>512) throw new IllegalStateException("Flow substep limit. State retained.");
                double sub=motion(t,end-t,sweep);
                t+=sub;steps++;
            }
            for(int i=0;i<count;i++)if(inside[i])thermal(i,plate,dt);
        }
        seconds++;touched=0;for(boolean a:hit)if(a)touched++;verify();
    }
    private double motion(double t,double left,PanSheet.Stroke s){
        double maxD=0,tool=0,vx=0,vz=0;
        if(law.drag>0&&s!=null && t<.9-1e-13){
            vx=(s.x1()-s.x0())/.9;vz=(s.z1()-s.z0())/.9;
            tool=hypot(vx,vz);left=min(left,min(.01,.9-t));
        }
        for(int i=0;i<count;i++)if(inside[i]){
            double m=mass(i,0)+mass(i,F);
            double h=depth[i]=height(i);peak=max(peak,h);
            if(h>.032)throw new IllegalStateException("Layer outside 32 mm shallow domain. Try a smaller addition or a shorter stroke.");
            conduct[i]=0;ux[i]=uz[i]=0;
            if(m<=1e-14)continue;  // retained, immobile trace
            double c=cap(i,0)+(hasEmulsion()?cap(i,F):0);
            double temp=(q[E][i]+q[F+E][i])/c;
            double gel=(q[G][i]+q[F+G][i])/m;
            double free=min(1,(q[W][i]+q[F+W][i])/(.35*m));
            double mobility=free*free/(1+pow(gel/.035,3));
            double mu=law.viscosityPaS*(1+(law.emulsionRatio-1)*mass(i,F)/m)*exp(-.009*(min(100,temp)-20));
            // h_t = div( K grad h^4 ), K=rho g/(12 mu) with mobility carried by donor.
            conduct[i]=mobility*(m/(area*h))*9.80665*h*h*h/(12*mu*area);
            maxD=max(maxD,conduct[i]);
            ux[i]=mobility;
        }
        // Four gravity faces, two possible outgoing blade faces. Leave a
        // positive donor reserve. Also limit the diffusive stencil near a flat layer.
        double dt=min(left,.78/(16*maxD+sqrt(2)*tool*law.drag/dx+1e-30));
        if(tool>0){
            double px=s.x0()+vx*(t+.5*dt),pz=s.z0()+vz*(t+.5*dt);
            for(int i=0;i<count;i++)if(inside[i]){
                double a=x[i]-px,b=z[i]-pz;
                double along=abs((a*vx+b*vz)/tool),across=abs((a*vz-b*vx)/tool);
                double grip=Checks.unit((.019+dx*.5-along)/dx)*Checks.unit((.032+dx*.5-across)/dx);
                if(grip>0 && depth[i]>1e-6)hit[i]=true;
                double f=grip*law.drag*sqrt(ux[i]);
                ux[i]=vx*f;uz[i]=vz*f;
            }
        }
        for(double[] d:delta)Arrays.fill(d,0);
        for(int i=0;i<count;i++)if(inside[i]){
            if(inside[i+1])face(i,i+1,dt,tool>0?ux:null);
            if(inside[i+n])face(i,i+n,dt,tool>0?uz:null);
        }
        for(int k=0;k<(hasEmulsion()?2*F:F);k++)
            for(int i=0;i<count;i++)q[k][i]+=delta[k][i];
        return dt;
    }
    private void face(int i,int j,double dt,double[] v){
        if(depth[i]!=depth[j]){
            int a=depth[i]>depth[j]?i:j,b=a==i?j:i;
            double r=depth[b]/depth[a];r*=r;
            transfer(a,b,dt*conduct[a]*(1-r*r));
        }
        if(v!=null){
            if(v[i]>0)transfer(i,j,dt*v[i]/dx);
            if(v[j]<0)transfer(j,i,-dt*v[j]/dx);
        }
    }
    private void transfer(int from,int to,double fraction){
        if(fraction==0)return;
        for(int k=0;k<(hasEmulsion()?2*F:F);k++){
            double amt=q[k][from]*fraction;
            delta[k][from]-=amt;delta[k][to]+=amt;
        }
        travel+=dx*fraction*(mass(from,0)+mass(from,F));
    }

    private void thermal(int i,double plate,double dt){
        double a=vol(i,0),b=hasEmulsion()?vol(i,F):0,h=(a+b)/area;
        if(h<1e-12)return;
        peak=max(peak,h);
        double active=cover(h)*area;
        double u=law.panWm2K/(1+law.panWm2K*h/(2*.50));
        if(a>1e-24)expose(i,0,active*(a/(a+b)),plate,u,dt);
        if(b>1e-24)expose(i,F,active*(b/(a+b)),plate,u,dt);
        if(a>1e-24 && b>1e-24){
            double ca=cap(i,0),cb=cap(i,F),reduced=ca*cb/(ca+cb);
            double g=law.exchangeWm2K*active*4*(a/(a+b))*(b/(a+b));
            double heat=(q[F+E][i]/cb-q[E][i]/ca)*reduced*-expm1(-dt*g/reduced);
            q[E][i]+=heat;q[F+E][i]-=heat;inter+=heat;
            boil(i,0);boil(i,F);
        }
        if(a>1e-24)transform(i,0,dt);
        if(b>1e-24)transform(i,F,dt);
    }
    private void expose(int i,int j,double surf,double plate,double u,double dt){
        double c=cap(i,j),t=q[j+E][i]/c;
        // Analytic lumped exchange at frozen geometry and heat capacity.
        double heat=((plate*u+20*8)/(u+8)-t)*c*-expm1(-dt*surf*(u+8)/c);
        q[j+E][i]+=heat;boundary+=heat;
        boil(i,j);
        c=cap(i,j);t=q[j+E][i]/c;
        double w=q[j+W][i];
        if(w==0||t<=1)return;
        double drive=Thermal.saturationPa(min(100,t))*w/(w+.1*q[j+D][i])-.5*Thermal.saturationPa(20);
        if(drive>0){
            double latent=Thermal.latentHeatJPerKg(t);
            double dm=min(w,min(dt*surf*law.vaporConductance*drive,c*(t-1)/(latent+4180*(t-1))));
            escape(i,j,dm,latent+4180*t);
        }
    }
    private void boil(int i,int j){
        double excess=q[j+E][i]-100*cap(i,j);
        if(excess>0)escape(i,j,min(q[j+W][i],excess/2256400),2256400+418000);
    }
    private void escape(int i,int j,double dm,double enthalpy){
        loss[j/F]+=dm;vapor+=dm*enthalpy;
        q[j+W][i]-=dm;q[j+E][i]-=dm*enthalpy;
    }
    private void transform(int i,int j,double dt){
        // Extensive version of Structure.setProtein. Concentration is local
        // to the shared volume. Each source retains its own reaction temperature.
        Feed a=feed[j/F];
        double p=a.protein*q[j+D][i],r=a.susceptible*q[j+D][i];
        if(r==0)return;
        double t=80+q[j+E][i]/cap(i,j)-a.b.denaturationC;
        if(t<=30)return;
        double access=min(1,q[j+W][i]/(.5*p));
        double x=log(2)/72*exp(430000/8.314462618*(1/353.15-1/(min(90,t)+273.15)))*access*dt;
        double y=.025*r/(mass(i,0)+mass(i,F))/.1*Checks.unit((t-50)/30)*access*dt;
        double nativeKg=max(0,r-q[j+U][i]),gap=abs(x-y);
        double mid=(q[j+U][i]-q[j+G][i])*exp(-y)+nativeKg*x*exp(-min(x,y))*(gap==0?1:-expm1(-gap)/gap);
        q[j+U][i]+=nativeKg*-expm1(-x);
        q[j+G][i]=min(q[j+U][i],max(q[j+G][i],q[j+U][i]-mid));
    }


    private void verify(){
        account().verify();
        if(seconds<0||seconds>86400||touched<0||touched>count||steps<seconds*law.hz||
           steps>512L*seconds*law.hz||!Double.isFinite(inter)||!Double.isFinite(travel)||travel<0||
           !(peak>0&&peak<=.032) || vapor<0)throw new IllegalStateException("Invalid layer clock or integrated state");
        for(int f=0;f<2;f++){
            int j=f*F;
            double dry=0,water=0;
            for(int i=0;i<count;i++){
                for(int k=j;k<j+F;k++)
                    if(!(q[k][i]>=0&&Double.isFinite(q[k][i]))||q[k][i]!=0&&(!inside[i]||feed[f]==null))
                        throw new IllegalStateException("Invalid finite-volume inventory");
                if(feed[f]==null)continue;
                dry+=q[j+D][i];water+=q[j+W][i];
                double c=cap(i,j);
                if(q[j+U][i]>q[j+D][i]*feed[f].susceptible+1e-16||q[j+G][i]>q[j+U][i]+1e-16||
                   q[j+E][i]>c*180.0001 || (c>0&&q[j+E][i]<.999*c) || height(i)>.032)
                    throw new IllegalStateException("Layer temperature, depth or protein state outside domain");
            }
            if(!(loss[f]>=0)||feed[f]==null&&loss[f]!=0||feed[f]!=null&&
                    (abs(dry-feed[f].dry)>1e-11||abs(water+loss[f]-feed[f].b.kg(WATER))>1e-11))
                throw new IllegalStateException("Layer constituent balance");
        }
    }
    /** Current state only. Inputs are preserved verbatim. The host owns the action history. */
    public byte[] save(){
        try{
            var buf=new ByteArrayOutputStream();var out=new DataOutputStream(buf);
            out.writeInt(MAGIC);out.writeInt(n);out.writeInt(law.hz);
            for(double v:new double[]{law.viscosityPaS,law.emulsionRatio,law.exchangeWm2K,law.panWm2K,law.vaporConductance,law.drag})out.writeDouble(v);
            for(var a:feed){out.writeInt(a==null?0:a.bytes.length);if(a!=null)out.write(a.bytes);}
            out.writeInt(seconds);out.writeInt(touched);out.writeLong(steps);
            for(double v:new double[]{boundary,vapor,inter,travel,peak,loss[0],loss[1]})out.writeDouble(v);
            for(var row:q)for(double v:row)out.writeDouble(v);
            var crc=new CRC32();crc.update(buf.toByteArray());out.writeInt((int)crc.getValue());
            return buf.toByteArray();
        } catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    public static FlowLayer restore(byte[] bytes){
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
            if(bytes.length>500000||in.readInt()!=MAGIC)throw new IOException("Bad flow version");
            var b=new FlowLayer(new Law(in.readInt(),in.readInt(),in.readDouble(),in.readDouble(),
                in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble()));
            for(int f=0;f<2;f++){
                int len=in.readInt();
                if(len<0||len>8192||f==0&&len==0)throw new IOException("Bad feed");
                if(len>0)b.feed[f]=new Feed(in.readNBytes(len),f==1);
            }
            b.seconds=in.readInt();b.touched=in.readInt();b.steps=in.readLong();
            b.boundary=in.readDouble();b.vapor=in.readDouble();b.inter=in.readDouble();
            b.travel=in.readDouble();b.peak=in.readDouble();b.loss[0]=in.readDouble();b.loss[1]=in.readDouble();
            for(var row:b.q)for(int i=0;i<b.count;i++)row[i]=in.readDouble();
            if(!Arrays.equals(bytes,b.save()))throw new IOException("Noncanonical or damaged flow checkpoint");
            b.verify();return b;
        }catch(IOException ex){throw new IllegalArgumentException("Invalid flow checkpoint",ex);}
    }
}
