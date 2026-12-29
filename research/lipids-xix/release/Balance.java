package org.gastronomica.research;

import org.gastronomica.*;
import java.util.*;
import java.io.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import static java.lang.Math.*;
import static org.gastronomica.research.Hob.*;

/** Audit the published 4 x 4 x 4 level-floor comparison. No changes to Core.
 * Reconstruct candidate discharges, compare actual withdrawals and integrate
 * the pre-projection triangles presented to the optional room backend. */
public final class Balance {
    private Balance() {}
    static void close(double a,double b,double tol,String name) {
        need(abs(a-b)<=tol,name+" "+a+" vs "+b);
    }

    static final class Capture implements HobView.Backend {
        double film,body,area;
        public boolean begin(int w,int h,HobView.Camera camera){film=body=area=0;return true;}
        public BufferedImage finish(){return null;}
        public void triangle(double x,double y,double z,double a,double b,double c,
                             double p,double q,double r,int colour,int style){
            double da=abs((a-x)*(q-y)-(b-y)*(p-x))*.5;
            double ml=da*(z+c+r)/3000;
            if(style==4)film+=ml;
            // Isolate top of specimen on the floor. Exclude handle, wall and pan.
            if(style==2 && min(z,min(c,r))>0 && max(abs(x),abs(y))<19){
                area+=da;body+=ml;
            }
        }
    }

    record PathShare(int i,int k,double fraction) {}
    record Rates(double limit,double[] melted,double[] mobile,double[] dry,double[] wet,double increment) {}
    static final class Trial {
        final State s;
        final String name;
        final Capture capture=new Capture();
        final HobView view;
        int capHits,flows;
        double cuts=0,firstCap=-1,lastCap=-1;
        double firstFull=-1,firstDraw=-1,maxHidden,maxHiddenTime,maxBodyGap,maxFilmGap,
               maxVolumeGap,maxTakeGap,maxRatio,late,firstAllEdges=-1;
        Trial(String label,Plan p){
            name=label;
            need(p.kind()==Kind.FLOOR && p.n()==4 && p.steps()==4 && p.rate()==1,"Direct mesh only");
            s=new State(p);
            HobView.factory=()->capture;
            view=new HobView(64,36);
            HobView.factory=null;
        }
        // Rebuild each 0.25 s transfer after body relaxation and wall displacement.
        // Withdrawal leaves the transition coordinate and the nodal geometry unchanged.
        Rates advance(){
            var drive=s.p.at(s.tick);
            IslandBody body=s.rig.body();
            var start=s.rig.film().checkpoint();
            double[] previous=body.withdrawal();
            double dt=.25;
            var debit=s.rig.floorStep(dt,s.patchMap.read(s.pan.base()),IslandRig.ACCESS);
            s.pan.exchange(dt,drive.watts(),drive.ring(),22,s.patchMap.watts(debit,dt));
            var f=WallSnapshot.beforeRelease(start,body.low());
            double[] phase=body.phase(),taken=body.withdrawal();
            double[] u=new double[64],dry=new double[64],wet=new double[64],sum=new double[900],cap=new double[900];
            Arrays.fill(cap,Double.POSITIVE_INFINITY);
            boolean full=true,edge=true;
            double radius=body.high()-.010, width=radius/2, dx=.002;
            int boundary=(int)floor(radius/dx);
            double increment=0,limit=0;
            double[] melted=new double[64],expected=new double[64];
            List<PathShare> routes=new ArrayList<>();
            for(int i=0;i<64;i++){
                int x=i%4,y=i/4%4;
                full &= phase[i]==1;
                if(x==0||x==3||y==0||y==3)edge &= phase[i]==1;
                melted[i]=.00144/64*phase[i];
                u[i]=.00144/64*(phase[i]-previous[i]);
                // All four original margins. Use physical lengths and pressures in SI.
                for(int dim=0;dim<2;dim++){
                    int normal=dim==0?x:y;
                    if(normal!=0&&normal!=3)continue;
                    int col=normal==0?14-boundary:15+boundary;
                    double left=-radius+(dim==0?y:x)*width;
                    double z=body.elevation(i);
                    dry[i]+=1-exp(-.000025*900*9.81*z*dt);
                    for(int j=0;j<30;j++){
                        double w=(min(left+width,(j-14)*dx)-max(left,(j-15)*dx))/width;
                        if(w<=0)continue;
                        int k=dim==0?col+30*j:j+30*col;
                        if(f.access(k)==0)continue;
                        double dz=z-f.height(k);
                        if(dz<=0)continue;
                        double fraction=w*(1-exp(-.000025*900*9.81*dz*dt));
                        wet[i]+=fraction;
                        if(u[i]>0 && fraction>0){
                            routes.add(new PathShare(i,k,fraction));
                            sum[k]+=u[i]*fraction;
                            cap[k]=min(cap[k],900*dx*dx*f.access(k)*dz);
                        }
                    }
                }
            }
            for(PathShare route:routes){
                int i=route.i,k=route.k;
                double demand=u[i]*route.fraction;
                double accepted=demand*min(1,cap[k]/sum[k]);
                expected[i]+=accepted;
                limit+=accepted-demand;
            }
            for(int i=0;i<64;i++){
                double actual=(taken[i]-previous[i])*.00144/64;
                increment+=actual;
                maxTakeGap=max(maxTakeGap,abs(actual-expected[i]));
                close(actual,expected[i],1e-17,"Capped donor kg");
            }
            for(int i=0;i<900;i++)if(sum[i]>0){
                flows++;
                if(sum[i]>cap[i]){
                    if(firstCap<0)firstCap=body.time();
                    lastCap=body.time();
                    capHits++;
                }
                maxRatio=max(maxRatio,sum[i]/cap[i]);
            }
            cuts+=limit;
            if(full && firstFull<0)firstFull=body.time();
            if(edge && firstAllEdges<0)firstAllEdges=body.time();
            if(body.time()>359)late+=increment;
            return new Rates(limit,melted,u,dry,wet,increment);
        }
        void sample(PrintWriter out){
            var b=s.rig.body();var f=s.rig.film();
            double[] xyz=b.xyz(),cells=b.volume(),taken=b.withdrawal(),phase=b.phase();
            double volume=0,total=0,liquid=0,core=0,transition=0,minimum=1e9,maximum=0;
            double[] layers=new double[4];
            double side=1000*(b.high()-b.low()),area=side*side;
            for(int i=0;i<64;i++){
                int x=i%4,y=i/4%4,z=i/16,base=x+5*y+25*z;
                // Q1 has affine x,y and a bilinear height. Four corner mean is exact.
                double dz=0;
                for(int j:new int[]{0,1,5,6})dz+=xyz[3*(base+j+25)+2]-xyz[3*(base+j)+2];
                double v=area/16*dz/4;
                close(v,cells[i]*1e6,1e-11,"Q1 cell mL");
                double g=(7.2-1.44*taken[i])/64;
                double rho=g/v*1000;
                minimum=min(minimum,rho);maximum=max(maximum,rho);
                total+=g;volume+=v;
                double mobile=1.44/64*(phase[i]-taken[i]);
                transition+=1.44/64*phase[i];
                liquid+=mobile;
                if(x>0&&x<3&&y>0&&y<3)core+=mobile;
                layers[z]+=1.6/64*taken[i];
            }
            double ml=0,visible=0,ice=0;
            for(int i=0;i<900;i++){
                double h=1000*f.height(i),v=h*4*f.access(i)/1000;
                ml+=v;
                if(h>=.010)visible+=v;
                ice+=1000*(f.mass(i)-f.liquidMass(i));
            }
            view.render(s,HobView.HOME,HobView.Field.Culinary);
            close(capture.area,area,1e-8,"Top area");
            maxFilmGap=max(maxFilmGap,abs(capture.film-visible));
            maxBodyGap=max(maxBodyGap,abs(capture.body-volume));
            maxVolumeGap=max(maxVolumeGap,abs(.9*ml+total-7.2));
            close(capture.film,visible,1e-12,"Drawn film mL");
            close(capture.body,volume,1e-10,"Body triangles mL");
            close(.9*ml+total,7.2,1e-12,"Original mass g");
            close(transition,liquid+.9*ml,1e-12,"Active mass g");
            close(b.mass()*1000,total,1e-12,"Retained g");
            if(capture.film>0 && firstDraw<0)firstDraw=s.tick;
            if(ml-visible>maxHidden){maxHidden=ml-visible;maxHiddenTime=s.tick;}
            double slack=volume-2.4-(total-5.76)/.9;
            out.print(name+","+s.tick);
            for(double v:new double[]{s.pan.inputJ(),s.pan.at(0),s.mean(),side,area,1000*b.height(),
                    1000*volume/area,volume,capture.body,total,1000*total/volume,minimum,maximum,
                    slack,transition,1.44-transition,liquid,liquid/total,core,liquid-core,
                    1000*f.mass(),ice,ml,capture.film,1000*(ml-visible),
                    layers[0],layers[1],layers[2],layers[3],b.thermal(),b.latent(),s.pan.transferJ(),
                    s.pan.residualJ(),s.residual()})out.printf(Locale.ROOT,",%.13g",v);
            out.println();
        }
        void report(){
            System.out.printf(Locale.ROOT,"%s summed_cap_adjustment_uL %.12g first_cap_s %.3f last_cap_s %.3f%n",name,cuts*1e6/.9,firstCap,lastCap);
            System.out.printf(Locale.ROOT,"%s margin_full_s %.3f full_s %.3f first_render_s %.0f "+
                "max_omitted_uL %.9g at_s %.0f last_s_uL %.9g cap_hits %d/%d max_demand_cap %.9g "+
                "worst_kg_donor %.4g body_mL_error %.4g visible_mL_error %.4g mass_g_error %.4g%n",
                name,firstAllEdges,firstFull,firstDraw,maxHidden*1000,maxHiddenTime,late*1e6/.9,
                capHits,flows,maxRatio,maxTakeGap,maxBodyGap,maxFilmGap,maxVolumeGap);
        }
    }
    public static void main(String[] args)throws IOException{
        System.setProperty("hob.requireRoom","true");
        Path root=Files.createDirectory(Path.of(args[0]));
        var p=example("Direct");
        Trial a=new Trial("Direct",p),b=new Trial("Continue",p.fork(180,32,false,0));
        var ref=Hob.Record.run(p);
        var heat=Hob.Record.run(b.s.p);
        if(args.length>1){
            ref.save(root.resolve("Replay.pan"));
            heat.save(root.resolve("Continue.pan"));
            need(Files.mismatch(root.resolve("Replay.pan"),Path.of(args[1]))==-1,"Baseline changed");
        }
        try(var out=new PrintWriter(Files.newBufferedWriter(root.resolve("Balance.csv")));
            var delta=new PrintWriter(Files.newBufferedWriter(root.resolve("Difference.csv")))){
            out.println("trial,s,input_J,centre_C,mean_C,width_mm,area_mm2,peak_mm,mean_mm,Q1_mL,mesh_mL,body_g,bulk_kg_m3,min_kg_m3,max_kg_m3,slack_mL,converted_g,unconverted_g,mobile_inside_g,liquid_mass_fraction,central_g,margin_g,out_g,film_fixed_g,film_mL,mesh_film_mL,omitted_uL,layer1_mL,layer2_mL,layer3_mL,layer4_mL,body_thermal_J,latent_J,load_J,pan_balance_J,balance_J");
            delta.println("s,more_heat_minus_direct_uL,phase_uL,prior_depletion_uL,dry_head_uL,receiving_correction_uL,cap_uL");
            double phase=0,caps=0,liquid=0,head=0,receiver=0,diff=0;
            for(int t=0;t<=360;t++){
                if(t>0)for(int k=0;k<4;k++){
                    Rates x=a.advance(),y=b.advance();
                    caps+=(y.limit-x.limit)*1e6/.9;
                    diff+=(y.increment-x.increment)*1e6/.9;
                    for(int i=0;i<64;i++){
                        double weight=.5*(x.mobile[i]+y.mobile[i])*1e6/.9;
                        phase+=(y.melted[i]-x.melted[i])*.5*(x.wet[i]+y.wet[i])*1e6/.9;
                        liquid+=(y.mobile[i]-x.mobile[i])*.5*(x.wet[i]+y.wet[i])*1e6/.9;
                        head+=weight*(y.dry[i]-x.dry[i]);
                        receiver+=weight*((y.wet[i]-y.dry[i])-(x.wet[i]-x.dry[i]));
                    }
                }
                a.s.tick=b.s.tick=t;
                need(Arrays.equals(a.s.bytes(),ref.states.get(t)) && Arrays.equals(b.s.bytes(),heat.states.get(t)),"Different replay");
                a.sample(out);b.sample(out);
                close(diff,liquid+head+receiver+caps,1e-8,"Difference uL");
                close(diff,(b.s.filmMl()-a.s.filmMl())*1000,1e-8,"Actual delta uL");
                delta.printf(Locale.ROOT,"%d,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g%n",t,diff,phase,liquid-phase,head,receiver,caps);
            }
            need(!out.checkError()&&!delta.checkError(),"Write failure");
        }
        a.report();b.report();
    }
}
