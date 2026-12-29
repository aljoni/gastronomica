package org.gastronomica.research;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import org.gastronomica.GravityFilm;
import org.gastronomica.PanFilm;
import static java.lang.Math.*;

/** Isolated tilted-film controls. All numerical inputs are synthetic. */
public final class PanCheck {
    private static final double G=9.81,RHO=900,CP=1000,MU=1,H=.0001,AX=.9;
    private static final double AZ=sqrt(G*G-AX*AX),L=H*AZ/AX,C=RHO*AX*H*H/(3*MU);
    private static void require(boolean ok){if(!ok)throw new AssertionError();}
    private static void near(double a,double b,double limit){
        if(!(abs(a-b)<=limit))throw new AssertionError(a+" vs "+b+" tolerance "+limit);
    }
    private static void refuse(Runnable call){
        try{call.run();throw new AssertionError("Invalid request accepted");}
        catch(ArithmeticException|IllegalArgumentException expected){ /* expected refusal */ }
    }
    private static double kg(PanFilm f,double h){return RHO*h*f.dx()*f.dx();}
    private static void audit(PanFilm f,double a,double b,double input){
        near(f.origin0(),a,1e-12); near(f.origin1(),b,1e-12);
        near(f.enthalpy()-f.heat(),input,1e-8);
        near(f.gravity()+f.dissipation()-f.tiltWork(),f.lift(),1e-14);
        double g=0;
        for(int i=0;i<f.nx()*f.nx();i++){
            double mass=f.mass(i);
            if(f.blocked(i))require(mass==0);
            if(mass==0){require(Double.isNaN(f.temperature(i)));continue;}
            double frozen=f.frozenOrigin0(i)+f.frozenOrigin1(i);
            require(f.origin0(i)>=f.frozenOrigin0(i) && f.origin1(i)>=f.frozenOrigin1(i) &&
                    f.frozenOrigin0(i)>=0 && f.frozenOrigin1(i)>=0 && f.liquidMass(i)>=0);
            near(mass,frozen+f.liquidMass(i),1e-17);
            near(f.enthalpy(i)/mass,CP*(f.temperature(i)-15)+75000*f.liquidMass(i)/mass,1e-7);
            double ux=.020+f.dx()*(i%f.nx()+.5),uy=-.01+f.dx()*(i/f.nx()+.5);
            g+=mass*(.5*f.az()*mass/kg(f,1)-f.ax()*ux-f.ay()*uy);
        }
        near(g,f.gravity(),1e-14);
    }
    private static double primitive(double distance){
        if(distance<=0)return 0;
        double z=distance/L,lo=z,hi=z+1;
        for(int j=0;j<80;j++){
            double mid=(lo+hi)/2;
            if(mid-tanh(mid)>z)hi=mid;else lo=mid;
        }
        double w=(lo+hi)/2;
        return H*L*(log(cosh(w))-tanh(w)*tanh(w)/2);
    }
    private static void wave(int m,double front,int partitions){
        long start=System.nanoTime();
        var f=new PanFilm(m,false,false);
        double dx=f.dx(),a=0,b=0;
        f.orient(AX,0);
        for(int x=0;x<m;x++){
            double z=front-x*dx;
            double u=RHO*dx*(primitive(z)-primitive(z-dx));
            double lower=RHO*dx*(primitive(min(z,.002))-primitive(min(z-dx,.002)));
            a+=m*lower; b+=m*(u-lower);
            for(int y=0;y<m;y++)f.add(x+m*y,lower,u-lower,u*90000);
        }
        for(int k=0;k<partitions;k++)f.step(.003/C/partitions,30);
        if(partitions>1)require(f.steps()==partitions);
        audit(f,a,b,(a+b)*90000);
        double total=0,inner=0,outer=0,allErr=0,innerErr=0,outerErr=0,pos=0,cut=0,peak=0,far=0;
        double centre=0,centroid=0;
        for(int x=0;x<m;x++){
            if(x*dx+1e-14<front-.005)continue;
            double z=front+.003-x*dx;
            double u=RHO*dx*(primitive(z)-primitive(z-dx));
            double lower=RHO*dx*(primitive(min(z,.002))-primitive(min(z-dx,.002)));
            double along=(x+.5)*dx;
            total+=u; inner+=lower; outer+=u-lower;
            allErr+=abs(f.mass(x)-u); innerErr+=abs(f.origin0(x)-lower);
            outerErr+=abs(f.origin1(x)-(u-lower));
            centre+=lower*along; centroid+=f.origin0(x)*along;
            if(z<=1e-14)far+=f.mass(x);
            if(f.height(x)>0)pos=(x+1)*dx;
            if(f.height(x)>.1*H)cut=(x+1)*dx;
            peak=max(peak,f.height(x));
            for(int y=1;y<m;y++)near(f.height(y*m+x),f.height(x),1e-14);
        }
        if(PanFilm.VERSION.equals("pan-film/1")){
            if(m<=40)require(peak/H>1.10);
        }else{
            require(peak/H<=1.000001);
            if(m>=160)require(allErr/total<.014 && innerErr/inner<.42 && outerErr/outer<.12);
        }
        System.out.printf(Locale.ROOT,"wave,%d,%d,%.1f,%d,%.7g,%.7g,%.7g,%.7g,%.7g,%.7g,%.7g,%.7g,%.4f%n",
            partitions,m,front*1000,f.steps(),allErr/total,innerErr/inner,outerErr/outer,far/total,
            1000*(pos-front-.003),1000*(cut-front-.003),1000*(centroid-centre)/inner,peak/H,
            (System.nanoTime()-start)*1e-9);
    }
    private static void level(){
        int m=24;
        var p=new PanFilm(m,false,false);
        var old=new GravityFilm(m,m,p.dx(),900,1000,60000,1,100);
        double a=0,b=0,q=0;
        for(int y=5;y<20;y++)for(int x=7;x<17;x++){
            double u=(x>=9 && x<=12)?kg(p,.0007):kg(p,.0001);
            double r=y<11?.4:.9,w=0.5*(x+y),heat=u*(60000+1000*w);
            a+=u*r; b+=u*(1-r); q+=heat;
            p.add(y*m+x,u*r,u*(1-r),heat);old.add(y*m+x,u*r,u*(1-r),heat);
        }
        for(int i=0;i<800;i++){
            p.step(.01,38);old.step(.01,38);
        }
        audit(p,a,b,q);
        double err=0,local=0;
        for(int i=0;i<m*m;i++){
            err+=abs(p.mass(i)-old.mass(i));local+=abs(p.origin0(i)-old.origin0(i));
        }
        require(err<1e-15 && local<1e-15 && p.underflows()>0);
        System.out.printf(Locale.ROOT,"Level XIII mass and label L1 (kg) %.8g %.8g, subnormal trials %d%n",
                err,local,p.underflows());
    }
    private static void controls(){
        refuse(()->new PanFilm(9,true,false));
        var f=new PanFilm(12,true,true);int m=f.nx(),n=m*m;
        refuse(()->f.add(5*m+6,0,.000001,.1));
        refuse(()->f.add(0,-.00001,.00001,1));
        refuse(()->f.add(0,0,0,.001));
        refuse(()->f.add(0,1.01e-4,0,9));
        refuse(()->f.orient(.8,.8)); refuse(()->f.orient(Double.NaN,0));
        refuse(()->f.step(.2,56)); refuse(()->f.step(0,45));
        f.step(1,55);audit(f,0,0,0);
        double a=0;
        f.orient(.13,-.08);
        double[] start=new double[n];
        for(int i=0;i<n;i++)if(!f.blocked(i)){
            double depth=.0008+(.13*(f.x(i)-.04)-.08*(f.y(i)-.01))/f.az();
            start[i]=depth;
            double v=kg(f,depth);
            f.add(i,v,0,v*90000);a+=v;
        }
        f.step(10,30);audit(f,a,0,90000*a);
        double equilibrium=0;
        for(int i=0;i<n;i++)equilibrium=max(equilibrium,abs(f.height(i)-start[i]));
        near(equilibrium,0,1e-16);
        System.out.printf(Locale.ROOT,"Inclined equilibrium maximum error %.7g m, dissipation %.7g J%n",equilibrium,f.dissipation());
        byte[] ref=f.checkpoint(),bad=ref.clone();bad[bad.length/2]^=8;
        refuse(()->PanFilm.restore(bad));
        refuse(()->PanFilm.restore(Arrays.copyOf(ref,ref.length-1)));
        Thread.currentThread().interrupt();
        try{
            f.step(.5,10);throw new AssertionError("Cancellation ignored");
        }catch(CancellationException expected){ /* expected */ }
        finally{Thread.interrupted();}
        require(Arrays.equals(ref,f.checkpoint()));
        var high=new PanFilm(4,false,false);
        high.orient(.95,0);
        double v=kg(high,.00999);
        for(int i=0;i<16;i++)high.add(i,v,0,v*90000);
        byte[] safe=high.checkpoint();
        refuse(()->high.step(1,30));
        require(Arrays.equals(safe,high.checkpoint()));
        System.out.println("PASS invalid settings, dry, obstacle, interruption, damage, overflow rollback");
    }
    private static PanFilm flat(boolean freeze){
        var f=new PanFilm(8,freeze,false);
        double kg=kg(f,.0005);
        for(int i=0;i<64;i++)f.add(i,kg,0,kg*90000);
        return f;
    }
    private static void phase(){
        double decay=4.5*log(2),freeze=4.5*75/10,thaw=4.5*75/20;
        double input=900*.04*.04*.0005,q=input*90000;
        var f=flat(true);
        f.step(decay+.5*freeze,10);
        near(f.liquidMass()/input,.5,1e-12);near(f.temperature(1),20,1e-12);
        double latent=-f.heat()-input*10000;
        near(latent,input*37500,1e-12);
        f.step(.5*freeze+decay,10);
        near(f.temperature(0),15,1e-12);near(f.liquidMass(),0,0);audit(f,input,0,q);
        var restored=PanFilm.restore(f.checkpoint());
        restored.orient(.6,.7);
        restored.step(.1,15);
        near(restored.dissipation(),0,0);
        restored.orient(0,0);near(restored.tiltWork(),0,1e-16);
        double add=kg(restored,.0005);
        for(int i=0;i<64;i++)restored.add(i,0,add,add*80000);
        near(restored.frozenOrigin0(0)/add,1,1e-13);
        near(restored.frozenOrigin1(0)/add,1./15,1e-13);
        double fixed0=restored.frozenOrigin0(0),fixed1=restored.frozenOrigin1(0);
        restored.orient(.6,.7);restored.step(.05,20);
        near(restored.frozenOrigin0(0),fixed0,1e-17);near(restored.frozenOrigin1(0),fixed1,1e-17);
        require(restored.origin1(0)<add && restored.dissipation()>0);
        audit(restored,input,input,input*170000);
        double warm=4.5*log(1.25)+thaw+decay;
        f.step(warm,40);
        near(f.liquidMass(),input,1e-15);near(f.temperature(2),30,1e-12);
        near(f.heat(),0,1e-11);audit(f,input,0,q);
        var single=flat(true);single.step(2*decay+freeze,10);single.step(warm,40);
        near(f.enthalpy(),single.enthalpy(),1e-12);
        var held=flat(false);held.step(2*decay+freeze,10);near(held.liquidMass(),input,1e-15);
        System.out.printf(Locale.ROOT,"Cold time %.9g s, half-latent %.9g J, hot time %.9g s, round trip %.7g J, held %.9g C%n",
                2*decay+freeze,latent,warm,f.heat(),held.temperature(2));
    }
    // Independent finite-volume method of lines in one dimension. Positive downhill drop.
    private static double[] slope(double[] h){
        double[] dh=new double[h.length];
        double dx=.04/h.length,tilt=.6,normal=sqrt(G*G-tilt*tilt);
        for(int i=0;i<h.length-1;i++){
            double high=h[i],low=h[i+1];
            double gravity=tilt-normal*(low-high)/dx;
            require(gravity>0);
            double flux=low>=high?pow(high,3)*gravity:
                    tilt*pow(high,3)+.25*normal/dx*(pow(high,4)-pow(low,4));
            double q=RHO*flux/(3*MU*dx);
            dh[i]-=q;dh[i+1]+=q;
        }
        return dh;
    }
    private static double[] shift(double[] h,double[] v,double t){
        double[] r=h.clone();
        for(int i=0;i<h.length;i++)r[i]+=v[i]*t;
        return r;
    }
    private static double[] ode(int count){
        double dt=4./count;
        double[] h=new double[8];
        for(int i=0;i<h.length;i++)h[i]=.00060+.00005*cos(i);
        for(int j=0;j<count;j++){
            double[] a=slope(h),b=slope(shift(h,a,dt*.5)),c=slope(shift(h,b,dt*.5)),d=slope(shift(h,c,dt));
            for(int i=0;i<h.length;i++)h[i]+=dt*(a[i]+2*b[i]+2*c[i]+d[i])/6;
        }
        return h;
    }
    private static void time(){
        double[] exact=ode(512),alt=ode(256);double earlier=Double.NaN;
        for(int i=0;i<8;i++)near(exact[i],alt[i],1e-16);
        for(int intervals:new int[]{8,32,128,512}){
            var f=new PanFilm(8,false,false);
            f.orient(.6,0);
            for(int i=0;i<64;i++){
                double x=kg(f,.00060+.00005*cos(i%8));f.add(i,x,0,x*90000);
            }
            for(int j=0;j<intervals;j++)f.step(4./intervals,30);
            double err=0;
            for(int i=0;i<64;i++)err=max(err,abs(exact[i%8]-f.height(i)));
            System.out.printf(Locale.ROOT,"time,%d,%d,%.8g,%.5g%n",intervals,f.steps(),err,earlier/err);
            if(intervals>8)require(earlier/err>3.9 && earlier/err<4.15);
            earlier=err;
        }
    }
    private static PanFilm event(PanFilm f,int start,int end){
        int m=f.nx();
        for(int k=start;k<end;k++){
            if(k==300)f.orient(.25,.12);
            if(k==600)f.orient(-.25,-.12);
            if(k==1200)f.orient(0,0);
            if(k<500){
                double x=.00045/500/(m/2);
                for(int j=m/4;j<3*m/4;j++)f.add(j*m,.2*x,.8*x,90000*x);
            }
            f.step(.25,k>=550&&k<1180?15:45);
            if((k+1)%200==0)audit(f,.00009*min(500,k+1)/500,.00036*min(500,k+1)/500,
                    .00045*90000*min(500,k+1)/500);
        }
        return f;
    }
    private static void restart(String mode,Path state)throws Exception{
        if(mode.equals("stop")){
            var f=event(new PanFilm(40,true,true),0,800);
            require(f.liquidMass()>0 && f.liquidMass()<f.mass());
            Files.write(state,f.checkpoint(),StandardOpenOption.CREATE_NEW);
        }else if(mode.equals("resume")){
            byte[] mid=Files.readAllBytes(state);
            var original=event(new PanFilm(40,true,true),0,1600);
            var resumed=event(PanFilm.restore(mid),800,1600);
            require(Arrays.equals(original.checkpoint(),resumed.checkpoint()));
            double phase=PanFilm.restore(mid).liquidMass()/original.mass();
            System.out.printf(Locale.ROOT,"PASS mixed restart, mobile share %.7g, %d bytes, steps %d, heat %.8g J, work %.8g J, loss %.8g J%n",
                    phase,mid.length,original.steps(),original.heat(),original.tiltWork(),original.dissipation());
        }else throw new IllegalArgumentException("Unknown restart test");
    }
    private static void reflection(boolean obstacle){
        int n=20;
        var a=new PanFilm(n,false,obstacle);var b=new PanFilm(n,false,obstacle);
        var c=new PanFilm(n,false,obstacle);
        double total=0;
        for(int x=7;x<=8;x++)for(int y=10;y<=11;y++){
            double kg=kg(a,.0015);total+=kg;
            a.add(x+n*y,kg,0,kg*90000);
            b.add(n-1-y+n*(n-1-x),kg,0,kg*90000);
            c.add(x+n*y,kg,0,kg*90000);
        }
        a.orient(.6,-.6);b.orient(.6,-.6);c.orient(.6,-.6);
        a.step(16,30);b.step(16,30);c.step(16,30);
        a.orient(-.6,.6);b.orient(-.6,.6);
        a.step(24,30);b.step(24,30);c.step(24,30);
        double mx=0,x1=0,x2=0;
        for(int i=0;i<n*n;i++){
            int j=n-1-i/n+n*(n-1-i%n);
            mx=max(mx,abs(a.height(i)-b.height(j)));
            x1+=a.x(i)*a.mass(i);x2+=c.x(i)*c.mass(i);
        }
        audit(a,total,0,total*90000);audit(b,total,0,total*90000);audit(c,total,0,total*90000);
        near(mx,0,1e-12);require(x2>x1);
        System.out.printf(Locale.ROOT,"obstacle=%s reflected error %.5g m, mean x reversed %.6g and continuous %.6g mm%n",
                obstacle,mx,1000*x1/total,1000*x2/total);
    }
    public static void main(String[] args)throws Exception{
        if(args.length==2){restart(args[0],Path.of(args[1]));return;}
        boolean pilot=PanFilm.VERSION.equals("pan-film/1");
        require(args.length==0 || args[0].equals("extended"));
        System.out.println(PanFilm.VERSION);
        if(!pilot){
            controls();level();phase();time();reflection(false);reflection(true);
        }
        int limit=args.length==0?160:320;
        System.out.println("case,splits,n,start_mm,steps,depth_L1,tip_L1,back_L1,beyond,positive_mm,ten_percent_mm,tip_moment_mm,max_h_ratio,seconds");
        for(int m:new int[]{20,40,80,160,320})if(m<=limit){wave(m,.020,1);wave(m,.030,1);}
        for(int m:new int[]{20,40,80})wave(m,.020,512);
    }
}
