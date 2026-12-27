package org.gastronomica;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import static org.gastronomica.Component.*;
import static java.lang.StrictMath.*;

/** Matched experimental fixtures. No material names reach MovingBed. */
public final class Study {
    static final String HEAD = "t,count,egg,panC,blade,bx,bz,ux,uz,by,massG,waterG,fatG,proteinG,moisture,moltenG,"
        +"meanC,sdC,minC,maxC,contactC,topC,denatured,coagulated,freeProtein,gel,brown,maillardMg,"
        +"contactMm2,exposedMm2,speedMmS,pathMm,displacementMm,turns,linksMade,broken,groups,largestG,singleG,"
        +"poolFatG,poolWaterG,poolAreaMm2,evapGps,dripGps,evapG,condG,dripG,externalDripG,poolEvapG,"
        +"H0J,foodJ,poolJ,plateJ,airJ,conversionJ,vaporJ,externalDripJ,linkNetJ,exchangedJ,residualG,residualJ,"
        +"contactMeanMm2,exposedMeanMm2,dt,levels,maxCourant,breakStrain,toolStep,seed,rotationG,attachedG,openG";
    static final String FIELDS="x,z,radiusMm,heightMm,liftMm,angleRad,tempC,moisture,denatured,coagulated,brown,degradation,"
        +"fatShare,liquidFatShare,meanC,set,clusterId,clusterCount,speedMmS,pathMm,downC,downBrown,contact,massG";
    static final int SEED=19383;
    final MovingBed bed;
    final boolean egg, full;
    final int period, seconds, sub;
    final double dt;
    double prevV,prevDrip,cArea,eArea;
    final ByteBuffer packet;
    final double[] clusters;

    Study(boolean egg,int period,int rings,int depth,int refinement,double strain,int motion,boolean full) {
        this.egg=egg; this.period=period; this.full=full;
        seconds=egg?240:318;
        if (refinement!=1 && refinement!=2 || motion!=1 && motion!=2 || rings<3 || rings>14)
            throw new IllegalArgumentException("refinement");
        dt=.1/refinement;
        sub=5*motion;
        List<double[]> sites=new ArrayList<>();
        for(int j=-2*rings;j<=2*rings;j++) for(int i=-2*rings;i<=2*rings;i++) {
            double x=i+j*.5,z=j*sqrt(3)/2;
            if(x*x+z*z<=rings*rings+1e-6)sites.add(new double[]{x,z});
        }
        int n=sites.size();
        double area=.017/n, pitch=sqrt(area*2/sqrt(3)), m=(egg?.100:.150)/n;
        double thick=m/(area*1030);
        var profile=egg?MoistureMaterial.defaults():MoistureMaterial.muscle();
        var ing=Ingredients.builtIn();
        var lipid=new Ingredient("lipid", Map.of(FAT,1.0),0,0,0,5.6,0,.001,925,0,ing.get("beef").fatMeltC(),0,80);
        var random=new Random(SEED);
        double[] w=new double[n];
        double sum=0;
        for(int i=0;i<n;i++) {
            double[] xy=sites.get(i);
            w[i]=.15+random.nextDouble()+.35*pow(cos(xy[0]*.7+xy[1]),2);
            sum+=w[i];
        }
        var ps=new MovingBed.Parcel[n];
        for(int i=0;i<n;i++) {
            var mix=new Mixture();
            if(egg) mix.add(ing.get("egg"),m,8);
            else {
                double glucose=.002;
                double f=(.15-.049*(1-glucose))/(1-.049)*n*w[i]/sum;
                mix.add(ing.get("beef"),m*(1-f-glucose),8).add(lipid,m*f,8).add(ing.get("glucose"),m*glucose,8);
            }
            PorousFood food=PorousFood.uniform(mix,Geometry.slab(thick,area,depth),Transport.defaults(),profile)
                    .deform(Deformation.isotropic(.5));
            double[] xy=sites.get(i);
            ps[i]=new MovingBed.Parcel(i,xy[0]*pitch,xy[1]*pitch,food);
        }
        bed=new MovingBed(ps,new MovingBed.Law(.106,strain,!egg,egg,egg?0:PanPool.DEFAULT_DRAIN_RATE,310,22,dt/sub),egg?125:170);
        packet=ByteBuffer.allocate(24*4*n).order(ByteOrder.LITTLE_ENDIAN);
        clusters=new double[n];
    }

    static double ease(double f){return .5-.5*cos(PI*clamp(f,0,1));}
    static MovingBed.Blade tool(double t,int period){
        if (t<3.5) return new MovingBed.Blade(-.060,0,1,0,.14,.064,.038);
        int cycle=(int)floor((t-4)/period);
        double u=t-4-cycle*period;
        double blend=ease((u-period+1.1)/.6);
        double phase=(cycle+blend)*2.399963229728653;
        double dx=cos(phase), dz=sin(phase);
        double lateral=.018*sin(phase*1.5);
        double reach=.060*(2*(ease(u/2)-blend)-1);
        double clearance=.140*(ease((u-2)/.5)-ease((u-period+.5)/.5));
        return new MovingBed.Blade(reach*dx-lateral*dz,reach*dz+lateral*dx,dx,dz,clearance,.064,.038);
    }

    static double brown(Batch b){
        return -expm1(-(250*b.kg(MAILLARD)+35*b.kg(CARAMEL))/b.massKg());
    }
    static void line(BufferedWriter o,double... values)throws IOException {
        StringBuilder s=new StringBuilder();
        for(double v:values){
            if(!Double.isFinite(v)) throw new ArithmeticException("nonfinite observation");
            if(s.length()>0)s.append(',');
            if(v==(long)v)s.append((long)v);else s.append(v);
        }
        o.write(s.append('\n').toString());
    }
    void sample(int step,MovingBed.Blade blade, BufferedWriter out,OutputStream raw, BufferedWriter hist,OutputStream profile)throws IOException{
        double t=step/10.;
        double m=0,w=0,f=0,pro=0,melt=0,heat=0,origin=0,conversion=0,vapor=0,drip=0,dripJ=0,evap=0,cond=0,link=0;
        double d=0,c=0,gel=0,path=0,offset=0,turns=0,brown=0,mg=0,temp=0,h2=0,speed=0;
        double lo=1e6,hi=-1e6,up=0,down=0,faceJ=0,init=0,rot=0;
        Arrays.fill(clusters,0);
        packet.clear();
        for(var a:bed.p){
            var food=a.food;
            var l=food.totals;
            origin+=l.initialJ;init+=l.initialKg;conversion+=l.conversion;link+=l.link;
            faceJ+=l.lowHeat+l.highHeat+l.edge;vapor+=l.vaporJ;drip+=l.drip;dripJ+=l.dripJ;
            evap+=l.evaporated;cond+=l.condensed;
            if(l.gasKg!=0)throw new IllegalStateException("gas path outside study");
            double ta=0,ag=0,pr=0;
            for(Batch b:food.cells) {
                double mass=b.massKg(), p=b.kg(PROTEIN), tc=b.temperatureC;
                heat+=b.heatCapacity()*tc; w+=b.kg(WATER); f+=b.kg(FAT); pr+=p; melt+=b.liquidFatKg();
                ta+=mass*tc; h2+=mass*tc*tc;
                hi=max(hi,tc);lo=min(lo,tc);d+=p*b.denatured; ag+=p*b.coagulated;
                brown+=mass*brown(b);mg+=b.kg(MAILLARD)*1e6;
            }
            double mass=a.mass;
            m+=mass;temp+=ta;pro+=pr;c+=ag;gel+=mass*a.gel;
            path+=mass*a.travel;speed+=mass*a.speed;offset+=mass*hypot(a.x-a.x0,a.z-a.z0);turns+=a.turns;
            if(a.flipped)rot+=mass;
            int group=bed.parent[a.id];
            clusters[group]+=mass;
            Batch b=a.layer(bed.levels-1), bottom=a.layer(0);
            up+=mass*b.temperatureC; down+=mass*bottom.temperatureC;
            if(full){
                double top=b.massKg();
                for(double v:new double[]{1000*a.x,1000*a.z,1000*sqrt(a.area()/PI),1000*a.depth(),1000*a.gap,a.angle,
                        b.temperatureC,b.kg(WATER)/top,b.denatured,b.coagulated,brown(b),b.degradation,b.kg(FAT)/top,
                        b.liquidFatKg()/b.kg(FAT),ta/mass,ag/pr,group,bed.sizes[group],a.speed*1000,a.travel*1000,
                        bottom.temperatureC,brown(bottom),a.gap==0?1:0,1000*mass})packet.putFloat((float)v);
            }
            if(step%100==0 || t==seconds)food.validate();
        }
        if(full)raw.write(packet.array());
        if(full && step%10==0){
            ByteBuffer slice=ByteBuffer.allocate(bed.n*bed.levels*12*4).order(ByteOrder.LITTLE_ENDIAN);
            for(var a:bed.p) for(int k=0;k<bed.levels;k++){
                int i=a.index(k);
                Batch b=a.layer(k);
                for(double v:new double[]{i,a.food.grid.widthM(i)*1000,b.massKg()*1000,b.kg(WATER)*1000,
                     b.kg(FAT)*1000,b.kg(PROTEIN)*1000,b.temperatureC,b.denatured,b.coagulated,
                     brown(b),b.heatCapacity()*b.temperatureC,b.kg(MAILLARD)*1e6})slice.putFloat((float)v);
            }
            profile.write(slice.array());
        }
        double single=0,largest=0,groups=0;
        for(int i=0;i<clusters.length;i++)if(clusters[i]>0){
            groups++;
            largest=max(largest,clusters[i]);
            if(bed.sizes[i]==1)single+=clusters[i];
            if(step%10==0)line(hist,t,i,bed.sizes[i],clusters[i]*1000);
        }
        var p=bed.pool;
        double air=faceJ-p.directJ()-p.toFoodJ()+p.airJ();
        double vaporJ=vapor+p.vaporJ(), externalJ=dripJ-p.dripJ(), external=drip-p.dripKg();
        double residual=origin+p.suppliedJ()+air+conversion-vaporJ-externalJ-heat-p.enthalpyJ();
        double lost=evap+p.evaporatedKg();
        double missing=init+cond-lost-external-m-p.massKg();
        if(abs(missing)>1e-6 || abs(residual)>.1 || !(m>0) || c>d+1e-10 || d>pro+1e-10)throw new ArithmeticException("balances");
        double mean=temp/m;
        line(out,t,bed.n,egg?1:0,p.panC(),period==0?0:1,blade.x()*1000,blade.z()*1000,blade.ux(),blade.uz(),blade.y()*1000,
             m*1000,w*1000,f*1000,pro*1000,w/m,melt*1000,mean,sqrt(max(0,h2/m-mean*mean)),lo,hi,down/m,up/m,d/pro,c/pro,1-c/pro,gel/m,brown/m,mg,
             bed.contact*1e6,bed.exposed*1e6,speed*1000/m,path*1000/m,offset*1000/m,turns,bed.formed,bed.broken,groups,largest*1000,single*1000,
             p.lipidKg()*1000,p.waterKg()*1000,p.areaM2()*1e6,(lost-prevV)*1e4,(drip-prevDrip)*1e4,evap*1000,cond*1000,drip*1000,external*1000,p.evaporatedKg()*1000,
             origin,heat,p.enthalpyJ(),p.suppliedJ(),air,conversion,vaporJ,externalJ,link,bed.exchangedJ,missing*1000,residual,
             (t==0?bed.contact:cArea/t)*1e6,(t==0?bed.exposed:eArea/t)*1e6,dt,bed.levels,bed.maxCourant,bed.law.breakStrain(),dt/sub,SEED,rot*1000,(m-single)*1000,single*1000);
        prevV=lost;prevDrip=drip;
    }


    void run(Path root,String stem,Path replay) throws IOException {
        Path path=root.resolve(stem+"-tool.csv");
        if(replay!=null && replay.toAbsolutePath().normalize().equals(path.toAbsolutePath().normalize()))throw new IOException("separate replay output");
        try(var out=Files.newBufferedWriter(root.resolve(stem+".csv"));
            var history=Files.newBufferedWriter(root.resolve(stem+"-groups.csv"));
            var toolOut=Files.newBufferedWriter(path);
            var toolIn=replay==null?null:Files.newBufferedReader(replay);
            var profile=full?new BufferedOutputStream(Files.newOutputStream(root.resolve(stem+"-depth.f32"))):OutputStream.nullOutputStream();
            var raw=full?new BufferedOutputStream(Files.newOutputStream(root.resolve(stem+".f32"))):OutputStream.nullOutputStream()) {
            out.write(HEAD+"\n");history.write("t,group,parcels,massG\n");
            String header="t,xM,zM,ux,uz,yM,widthM,lengthM";
            if(toolIn!=null && !header.equals(toolIn.readLine()))throw new IOException("trajectory header");
            toolOut.write(header+"\n");
            MovingBed.Blade last=null;
            int hz=(int)round(sub/dt);
            for(int k=0;k<=seconds*hz;k++){
                double t=k/(double)hz;
                // Park after the last full stroke, including release.
                double parked=period==0?0:4+floor((seconds-7.)/period)*period+2.7;
                var blade=period==0?new MovingBed.Blade(0,0,1,0,.14,.064,.038):tool(min(t,parked),period);
                if(toolIn!=null){
                    String row=toolIn.readLine();
                    if(row==null)throw new IOException("truncated");
                    double[] u=Arrays.stream(row.split(",")).mapToDouble(Double::parseDouble).toArray();
                    if(u.length!=8 || u[0]!=t)throw new IOException("time base");
                    blade=new MovingBed.Blade(u[1],u[2],u[3],u[4],u[5],u[6],u[7]);
                }
                line(toolOut,t,blade.x(),blade.z(),blade.ux(),blade.uz(),blade.y(),blade.width(),blade.length());
                if(last!=null){
                    if((k-1)%sub==0)for(var v:bed.p)v.speed=0;
                    bed.move(last,blade,dt/sub);
                    if(k%sub==0) {
                        for(var v:bed.p)v.speed/=dt;
                        bed.heat(dt);
                        cArea+=bed.contact*dt; eArea+=bed.exposed*dt;
                    }
                }
                if(k%(hz/10)==0)sample(k/(hz/10),blade,out,raw,history,profile);
                last=blade;
            }
            if(toolIn!=null && toolIn.readLine()!=null)throw new IOException("excess trajectory");
        }
    }
    public static void main(String[] args)throws IOException {
        Locale.setDefault(Locale.ROOT);
        Path root=Path.of(args[0]);
        Files.createDirectories(root);
        String[] spec=args[1].split("-");
        boolean egg=spec[0].equals("egg");
        if(!egg && !spec[0].equals("mince"))throw new IllegalArgumentException("fixture");
        int period=switch(spec[1]){ case "still"->0;case "pulse"->24;case "often"->4;default->throw new IllegalArgumentException("schedule"); };
        Study run=new Study(egg,period,Integer.parseInt(args[2]),Integer.parseInt(args[3]),Integer.parseInt(args[4]),
                     Double.parseDouble(args[5]),Integer.parseInt(args[6]),"full".equals(args[7]));
        run.run(root,args[1],args.length>8?Path.of(args[8]):null);
        System.out.println(args[1]+" : "+run.bed.n+" parcels, "+run.seconds+"s");
    }
}
