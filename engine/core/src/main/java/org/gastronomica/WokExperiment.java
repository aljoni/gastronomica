package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.BowlMotion.*;

/**
 * Research fixture. Each instance owns the vessel, clock, action path and optional
 * column assembly. Single writer. Consume detached frames on other threads.
 * Reset after any solver failure. This is not a cooking safety assessment.
 */
public final class WokExperiment {
    public record Frame(Map<String,Double> stats,float[] parcels,float[] steel) {}
    static final int N=91;
    static final long SEED=19383;
    final HeatedShell shell;
    final int levels, steps;
    final double mu;
    final int[] kind=new int[N];
    private final double[] temps=new double[4],masses=new double[4];
    private double evaporated,rate;
    private int actionTick, strokes;
    private String previous="rest";
    private boolean coated;
    int tick;
    double watts;
    Pose pose=ShellLoad.REST;
    Blade blade;
    ShellLoad load;

    public WokExperiment(boolean curved, boolean ring, double initialC) {
        this(curved,ring,initialC,12,24,6,1,.25);
    }
    WokExperiment(boolean curved,boolean ring,double initialC,int nr,int ns,int depth,int steps,double friction){
        if((steps!=1 && steps!=2) || depth<2 || depth>24)throw new IllegalArgumentException("resolution");
        shell=new HeatedShell(.18,curved?.095:0,.0015,nr,ns,ring,initialC);
        this.steps=steps;levels=depth;mu=friction;
    }
    /** Deposit a single room-temperature annulus. */
    public void addOil(double grams){
        if(coated)throw new IllegalStateException("Already coated");
        shell.coat(Checks.range("grams",grams,0,20)*.001);
        coated=true;
    }
    /** Matched cut samples. Pepper colours are two visual labels of one formulation. */
    public void insert(){
        if(load!=null || blade!=null || !pose.equals(ShellLoad.REST))throw new IllegalStateException("Insert once at rest");
        Ingredient pepper=new Ingredient("pepper",Map.of(WATER,.9221,PROTEIN,.0099,FAT,.003,
            FIBRE,.021,GLUCOSE,.04,MINERALS,.004),0,0,0,5.5,.015,.01,965,.1,-10,.6,80);
        var catalogue=Ingredients.builtIn();
        Ingredient[] materials={catalogue.get("beef"),pepper,pepper,catalogue.get("onion")};
        double[] d={.004,.003,.003,.0035};
        var pieces=new ShellLoad.Piece[N];
        var random=new Random(SEED);
        int i=0;
        for(int row=-5;row<=5;row++)for(int col=-5;col<=5;col++)if(abs(row+col)<=5){
            int draw=random.nextInt(10);
            int group=kind[i]=draw<4?0:draw<6?1:draw<8?2:3;
            Ingredient material=materials[group];
            double r=.0095,area=PI*r*r,depth=2*d[group],kg=area*depth*material.densityKgM3();
            var mix=new Mixture();
            if(group==0)mix.add(material,kg*.998,8).add(catalogue.get("glucose"),kg*.002,8);
            else mix.add(material,kg,8);
            var food=PorousFood.uniform(mix,Geometry.slab(depth,area,levels),Transport.defaults(),
                group==0?MoistureMaterial.muscle():MoistureMaterial.defaults());
            var body=new Body(.021*(col+row*.5),.021*row*sqrt(.75),r,d[group],kg,random.nextDouble()*2*PI);
            pieces[i++]=new ShellLoad.Piece(body,food);
        }
        if(i!=N)throw new IllegalStateException("incomplete fixture");
        load=new ShellLoad(shell,pieces,mu);
    }
    static Blade sweep(double sec,int stroke){
        if(sec<0 || sec>=1.25)return null;
        double a=stroke*(.75*PI),u=cos(a),v=sin(a),x=-.125*cos(PI*sec/1.25);
        double lift=max(0,(x-.095)*.2);
        return new Blade(u*x,v*x,u,v,lift,.088,.045);
    }
    /** Advance by 1/60 second. A three-second action contains one burst or pass.
     * Repeating an action starts another cycle. Changes are allowed at cycle boundaries. */
    public void advance(double power,String action){
        watts=Checks.range("absorbed W",power,0,2400);
        if(!"rest".equals(action)&&!"stir".equals(action)&&!"toss".equals(action))throw new IllegalArgumentException("action");
        if(!action.equals(previous)){
            if(!previous.equals("rest") && actionTick!=0)throw new IllegalArgumentException("Finish active cycle");
            actionTick=0;
        }
        previous=action;
        double dt=1.0/(60*steps);
        for(int it=0;it<steps;it++){
            for(int k=1;k<=5;k++){
                double sub=(actionTick+(it+k*.2)/steps)/60;
                pose=action.equals("toss")?BowlMotion.toss(sub):ShellLoad.REST;
                blade=action.equals("stir")?sweep(sub,strokes):null;
                if(load!=null)load.move(dt/5,pose,blade);
            }
            if(load!=null)load.exchange(shell,dt);
            shell.step(dt,watts,pose.pitch());
        }
        double now=0;
        if(load!=null)for(var p:load.pieces)now+=p.food.totals.evaporated;
        rate=(now-evaporated)*60000;
        evaporated=now;
        tick++;
        if(!action.equals("rest") && ++actionTick==180){
            if(action.equals("stir"))strokes++;
            actionTick=0;
        }
    }

    private static void put(float[] v,int offset,double... values){
        for(double d:values)v[offset++]=(float)d;
    }
    public Frame snapshot(){
        var m=new LinkedHashMap<String,Double>();
        var s=shell;
        float[] food=new float[20*N],vessel=new float[2*s.n];
        double area=0,avg=0,oil=0,stored=0,oilMoment=0;
        for(int i=0;i<s.n;i++){
            area+=s.area[i];avg+=s.t[i]*s.area[i];oil+=s.oil[i];oilMoment+=s.oil[i]*(i/s.ns+.5)*s.dr;
            stored+=s.steelKg[i]*HeatedShell.sensible(s.t[i])+s.oil[i]*HeatedShell.OIL_CP*s.t[i];
            put(vessel,2*i,s.t[i],s.depth[i]*1000);
        }
        double init=0,initJ=0,kg=0,water=0,cond=0,out=0,temp=0,airJ=0,conv=0,vapor=0,foodJ=0;
        double contact=0,air=0,carried=0,contactArea=0,travel=0,brown=0,turns=0,hot=0,den=0,protein=0;
        double airTime=0,onTime=0,maxGap=0,heat=0,damage=0;
        Arrays.fill(temps,0);Arrays.fill(masses,0);
        if(load!=null)for(int i=0;i<N;i++){
            var p=load.pieces[i];Body b=p.body;
            var foodState=p.food;var a=foodState.totals;
            Batch bottom=foodState.cells[b.flipped?levels-1:0],top=foodState.cells[b.flipped?0:levels-1];
            double localDen=0,localProtein=0,wet=0;
            for(Batch cell:foodState.cells){
                wet+=cell.kg(WATER);localProtein+=cell.kg(PROTEIN);
                localDen+=cell.kg(PROTEIN)*cell.denatured;
                brown+=ShellLoad.brown(cell)*cell.massKg();
                damage+=cell.degradation*cell.massKg();
                foodJ+=cell.heatCapacity()*cell.temperatureC;
            }
            den+=localDen;protein+=localProtein;
            init+=a.initialKg;initJ+=a.initialJ;kg+=b.mass;water+=wet;cond+=a.condensed;
            out+=a.evaporated+a.gasKg;vapor+=a.vaporJ+a.gasJ;conv+=a.conversion;
            heat+=p.heatJ;airJ+=a.lowHeat+a.highHeat-p.heatJ;
            double mean=p.mean();
            temp+=mean*b.mass;hot=max(hot,max(top.temperatureC,bottom.temperatureC));
            temps[kind[i]]+=mean*b.mass;masses[kind[i]]+=b.mass;
            travel+=b.travel;turns+=b.turns;onTime+=p.contactSeconds;airTime+=p.airSeconds;
            if(b.contact){contact++;contactArea+=foodState.grid.scale();}
            if(b.airborne)air++;
            if(b.carried)carried++;
            maxGap=max(maxGap,b.gap);
            put(food,20*i,b.x*1000,b.z*1000,b.y*1000,b.angle,b.r*1000,b.d*1000,kind[i],b.contact?1:0,
                top.temperatureC,bottom.temperatureC,mean,wet/b.mass,ShellLoad.brown(top),ShellLoad.brown(bottom),
                localProtein>0?localDen/localProtein:0,b.mass*1000,b.speed*1000,b.travel*1000,b.gap*1000,b.carried?1:b.airborne?2:0);
        }
        double balance=s.initialJ+s.oilInJ+s.supplyJ+s.environmentJ+initJ+airJ+conv-vapor-stored-foodJ;
        double missing=s.oilInKg-oil+init+cond-out-kg;
        m.put("t",tick/60.0);m.put("count",(double)N);m.put("nr",(double)s.nr);m.put("ns",(double)s.ns);
        m.put("loaded",load==null?0.:1.);m.put("radius",1000*s.radius);m.put("height",1000*s.height);
        m.put("tx",1000*pose.x());m.put("ty",1000*pose.y());m.put("pitch",pose.pitch());
        m.put("blade",blade==null?0.:1.);m.put("bx",blade==null?0.:1000*blade.x());m.put("bz",blade==null?0.:1000*blade.z());
        m.put("ux",blade==null?1.:blade.ux());m.put("uz",blade==null?0.:blade.uz());
        m.put("lift",blade==null?0.:1000*blade.lift());m.put("width",blade==null?88.:1000*blade.width());
        m.put("length",blade==null?45.:1000*blade.length());
        m.put("steelC",avg/area);m.put("peakC",s.peak);m.put("minC",s.minimum);
        m.put("oilG",oil*1000);m.put("oilRadius",oil==0?0:1000*oilMoment/oil);
        m.put("foodC",kg==0?0:temp/kg);m.put("massG",kg*1000);m.put("waterG",1000*water);
        m.put("contact",contact/N);m.put("air",air/N);m.put("carried",carried/N);m.put("turns",turns);
        m.put("evap",rate);m.put("lostG",1000*(out-cond));m.put("travel",travel*1000/N);
        m.put("brown",kg==0?0:brown/kg);m.put("damage",kg==0?0:damage/kg);
        m.put("denatured",protein==0?0:den/protein);m.put("hotC",hot);
        m.put("areaCm2",contactArea*10000);m.put("airS",airTime/N);m.put("onS",onTime/N);m.put("gapMm",maxGap*1000);
        m.put("powerW",watts);m.put("inputJ",s.supplyJ);m.put("roomJ",s.environmentJ);m.put("contactJ",s.contactJ);
        m.put("startJ",s.initialJ+s.oilInJ+initJ);m.put("shellJ",stored);m.put("foodJ",foodJ);m.put("airJ",airJ);
        m.put("conversionJ",conv);m.put("vaporJ",vapor);m.put("residualG",missing*1000);m.put("residualJ",balance);
        m.put("rimHits",load==null?0.:(double)load.motion.rimHits);m.put("maxOverlap",load==null?0.:load.motion.peakOverlap);
        m.put("maxFourier",s.maxFourier);m.put("filmLimits",(double)s.limited);
        for(int i=0;i<4;i++)m.put("mean"+i,masses[i]==0?0:temps[i]/masses[i]);
        if(!(abs(balance)<1e-4 && abs(missing)<1e-10 && abs(s.contactJ-heat)<1e-6))
            throw new IllegalStateException("Budget mismatch "+balance+" J, "+missing+" kg");
        return new Frame(Collections.unmodifiableMap(m),food,vessel);
    }
}
