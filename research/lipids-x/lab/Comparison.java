package org.gastronomica.research;

import java.util.*;
import java.io.*;
import org.gastronomica.LipidHeating.Knot;
import org.gastronomica.ThermalArray;
import org.gastronomica.ThermalArray.Frame;

/** Inputs to the common fixed-compartment operator. No free liquid or mechanics. */
public final class Comparison {
    private Comparison() {}
    // Gerlei et al. Foods 13 (2024) 3305 Tables 3–4 CC BY 4.0. Percentage points.
    public enum Sample {
        AMF("Anhydrous milk fat",61.96,new double[]{42.40,13.89,2.71,.23},new double[]{49.07,14.87,1.10,.01}),
        AMF41("Milk-fat stearin",76.14,new double[]{67.99,44.36,23.29,13.40},new double[]{78.06,69.37,44.32,26.16});
        final String label;
        final double fusion;
        private final double[] nmr,dsc;
        Sample(String label,double fusion,double[] nmr,double[] dsc){
            this.label=label; this.fusion=fusion; this.nmr=nmr; this.dsc=dsc;
        }
        List<Knot> curve(boolean flat){
            var out=new ArrayList<Knot>();
            for(int j=0;j<4;j++){
                double part=flat?(dsc[0]/100-dsc[3]/100)*(nmr[0]/100-nmr[j]/100)/(nmr[0]/100-nmr[3]/100):
                    dsc[0]/100-dsc[j]/100;
                out.add(new Knot(new int[]{10,20,30,35}[j],nmr[j]/100,fusion*1000*part));
            }
            return out;
        }
    }
    public record Plan(Sample a,Sample b,int start,int bath,int h,int scale,int rate,boolean flat){
        public Plan{
            Objects.requireNonNull(a);Objects.requireNonNull(b);
            if(start<10||bath>35||bath<start||h<0||h>140||scale<1||rate<1)
                throw new IllegalArgumentException("Require 10 ≤ start ≤ bath ≤ 35 °C and contact 0–140");
            long cells=Math.multiplyExact(Math.multiplyExact(384L*scale,scale),scale);
            if(cells>Integer.MAX_VALUE || cells>Runtime.getRuntime().maxMemory()/24000L || rate>Integer.MAX_VALUE/600)
                throw new IllegalArgumentException("Grid exceeds memory or step budget");
        }
        ThermalArray.Setup grid(Sample sample){
            var base=new ArrayList<Double>();
            for(int j=0;j<8*scale;j++)for(int i=0;i<12*scale;i++)
                base.add(i>=scale&&i<9*scale&&j>=2*scale&&j<7*scale?h:h/12.);
            return new ThermalArray.Setup(12*scale,8*scale,4*scale,.004/scale,1./rate,917,2000,.175,
                    start,sample.curve(flat),base);
        }
    }
    public static final Plan DEMO=new Plan(Sample.AMF,Sample.AMF41,10,34,140,2,2,false);
    public record Pair(Plan plan,List<Frame> a,List<Frame> b){}
    static List<Frame> run(Plan p,Sample s){
        var array=new ThermalArray(p.grid(s));
        var frames=new ArrayList<Frame>();
        frames.add(array.frame());
        for(int tick=1;tick<=600*p.rate;tick++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            array.advance(p.bath,0);
            if(tick%(10*p.rate)==0){
                Frame f=array.frame();
                if(!(f.ledger().minC()>=p.start-1e-10&&f.ledger().maxC()<=p.bath+1e-10))
                    throw new IllegalStateException("Bath bounds");
                frames.add(f);
            }
        }
        return List.copyOf(frames);
    }
    public static Pair solve(Plan p){return new Pair(p,run(p,p.a),run(p,p.b));}

    public static void write(Pair pair, PrintWriter out){
        var p=pair.plan;
        out.println("arm,sample,start_C,bath_C,contact,scale,rate,flat,s,mean_C,min_C,max_C,solid_g,liquid_g,bath_J,excess_J,residual_J,residual_kg,max_cfl");
        for(int j=0;j<2;j++){
            int seconds=0;
            for(var f:j==0?pair.a:pair.b){
                var r=f.ledger();
                out.println((j==0?"A,"+p.a:"B,"+p.b)+","+p.start+","+p.bath+","+p.h+","+p.scale+","+p.rate+
                    ","+p.flat+","+seconds+","+r.meanC()+","+r.minC()+","+r.maxC()+","+1000*r.solidKg()+","+
                    1000*r.liquidKg()+","+r.bathJ()+","+r.excessJ()+","+r.heatErrorJ()+","+r.massErrorKg()+","+r.maxCfl());
                seconds+=10;
            }
        }
        if(out.checkError())throw new UncheckedIOException(new IOException("Output interrupted"));
    }
    public static void main(String[] argv){
        if(argv.length!=7 || !(argv[6].equals("split")||argv[6].equals("flat")))
            throw new IllegalArgumentException("B_sample initial_C bath_C contact scale steps_per_s split|flat");
        var p=new Plan(Sample.AMF,Sample.valueOf(argv[0]),Integer.parseInt(argv[1]),Integer.parseInt(argv[2]),
                Integer.parseInt(argv[3]),Integer.parseInt(argv[4]),Integer.parseInt(argv[5]),argv[6].equals("flat"));
        write(solve(p),new PrintWriter(System.out));
    }
}
