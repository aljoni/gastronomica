package org.gastronomica.research;

import java.util.*;
import static org.gastronomica.research.Comparison.*;
import static java.lang.Math.*;

/** A single matched experiment and an independent 18 s presentation. No code or paths in the file. */
record Reel(Plan plan, List<Key> clock, List<Key> camera, List<Key> cut, List<Key> fields) {
    record Key(int tick,int x,int y) {}
    static final String ORIGINAL="""
            GSHOT-1 AMF AMF41 10 34 140 2 DSC
            time 0 0
            time 300 600
            camera 0 -34 19
            camera 431 31 33
            cut 0 0
            cut 40 0
            cut 130 100
            cut 330 100
            cut 430 0
            field 0 temperature
            field 308 solid
            """;
    static final List<String> MODES=List.of("solid","liquid","temperature");
    static final Reel DEFAULT=parse(ORIGINAL);
    static int num(String s,int lo,int hi) {
        int n=Integer.parseInt(s);
        if(n<lo||n>hi)throw new IllegalArgumentException("Expected "+lo+" to "+hi);
        return n;
    }
    static void require(boolean v){
        if(!v)throw new IllegalArgumentException("Check header, track columns and increasing ticks from 0");
    }
    static Reel parse(String text){
        require(text.length()<=32768);
        String[] lines=text.strip().split("\\R");
        String[] h=lines[0].split("\\s+");
        require(h.length==8 && h[0].equals("GSHOT-1") && Set.of("DSC","Uniform").contains(h[7]));
        Plan p=new Plan(Sample.valueOf(h[1]),Sample.valueOf(h[2]),num(h[3],10,20),num(h[4],25,35),
                num(h[5],70,140),num(h[6],1,3),2,h[7].equals("Uniform"));
        require(p.start()%10==0 && Set.of(25,30,34,35).contains(p.bath()) && p.h()%70==0);
        var keys=new LinkedHashMap<String,List<Key>>();
        for(String name:List.of("time","camera","cut","field"))keys.put(name,new ArrayList<>());
        for(int i=1;i<lines.length;i++){
            String[] a=lines[i].trim().split("\\s+");
            var list=keys.get(a[0]);
            require(list!=null && a.length==(a[0].equals("camera")?4:3));
            int t=num(a[1],0,431);
            require(list.isEmpty()?t==0:t>list.getLast().tick);
            list.add(switch(a[0]){
                case "time" -> {int v=num(a[2],0,600);require(v%10==0);yield new Key(t,v,0);}
                case "camera" -> new Key(t,num(a[2],-360,360),num(a[3],12,80));
                case "cut" -> new Key(t,num(a[2],0,100),0);
                default -> {int mode=MODES.indexOf(a[2]);require(mode>=0);yield new Key(t,mode,0);}
            });
        }
        for(var list:keys.values())require(!list.isEmpty());
        return new Reel(p,List.copyOf(keys.get("time")),List.copyOf(keys.get("camera")),
                List.copyOf(keys.get("cut")),List.copyOf(keys.get("field")));
    }
    String encode(Plan settings){
        StringBuilder text=new StringBuilder("GSHOT-1 "+settings.a()+" "+settings.b()+" "+settings.start()+" "+
                settings.bath()+" "+settings.h()+" "+settings.scale()+" "+(settings.flat()?"Uniform":"DSC")+"\n");
        for(var k:clock)text.append("time "+k.tick+" "+k.x+"\n");
        for(var k:camera)text.append("camera "+k.tick+" "+k.x+" "+k.y+"\n");
        for(var k:cut)text.append("cut "+k.tick+" "+k.x+"\n");
        for(var k:fields)text.append("field "+k.tick+" "+MODES.get(k.x)+"\n");
        return text.toString();
    }
    private static int index(List<Key> keys,long ticks,int fps){
        int i=0;
        while(i+1<keys.size() && (long)keys.get(i+1).tick*fps<=ticks)i++;
        return i;
    }
    private static double sample(List<Key> keys,long ticks,int fps,boolean ease,boolean y){
        int i=index(keys,ticks,fps);
        var a=keys.get(i);var b=keys.get(min(i+1,keys.size()-1));
        double u=a==b?0:(ticks-(long)a.tick*fps)/(double)((long)(b.tick-a.tick)*fps);
        if(ease)u=.5-.5*cos(PI*u);
        return y?a.y+u*(b.y-a.y):a.x+u*(b.x-a.x);
    }
    ArrayScene.View at(int frame,int fps,int nz){
        if(fps<=0||frame<0||frame>=18L*fps||nz<=0)throw new IllegalArgumentException("Frame");
        long t=24L*frame;
        int i=index(clock,t,fps);
        var a=clock.get(i);var b=clock.get(min(i+1,clock.size()-1));
        // Integer ratios avoid rounding a record down at exact sample boundaries.
        int record=a==b?a.x/10:(int)(((long)a.x*(b.tick*1L*fps-t)+b.x*(t-(long)a.tick*fps))/
                (10L*(b.tick-a.tick)*fps));
        int layer=nz-1-(int)round(sample(cut,t,fps,false,false)*(nz-1)/100);
        return new ArrayScene.View(record,layer,fields.get(index(fields,t,fps)).x,
                sample(camera,t,fps,true,false),sample(camera,t,fps,true,true));
    }
}
