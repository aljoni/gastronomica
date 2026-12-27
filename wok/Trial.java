package org.gastronomica;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import static java.lang.StrictMath.*;
import static java.nio.file.StandardOpenOption.CREATE_NEW;

/** Offline driver for a three-minute loaded trial. File timestamps are physical time. */
public final class Trial {
    private Trial() {}
    static final List<String> NAMES=List.of("still","stir","toss","dry","fine","time","depth","friction","centre","flat","only","plane");
    static final String HEADER="tick,absorbedW,action,coatG,insert";
    static String action(String run,int i) {
        int phase=i-93*60;
        if(phase<0 || run.equals("still") || run.equals("plane"))return "rest";
        if((phase/180)%2==0)return run.equals("only")?"rest":"stir";
        return run.equals("stir")?"rest":"toss";
    }
    static String command(String name,int i) {
        return i+","+(i<86*60?1650:950)+","+action(name,i)+","+
            (i==86*60&&!name.equals("dry")?12:0)+","+(i==90*60?1:0);
    }
    public static void main(String[] args)throws IOException{
        if(args.length<2||args.length>3||!NAMES.contains(args[0]))throw new IllegalArgumentException("Trial ("+NAMES+") OUTPUT [PREVIOUS]");
        String name=args[0];
        Path out=Files.createDirectories(Path.of(args[1]));
        Path previous=args.length>2?Path.of(args[2]):null;
        WokExperiment e=new WokExperiment(!name.equals("flat")&&!name.equals("plane"),!name.equals("centre"),22,
            name.equals("fine")?18:12,name.equals("fine")?32:24,name.equals("depth")?12:6,
            name.equals("time")?2:1,name.equals("friction")?.4:.25);
        int end=(name.equals("centre")?60:270)*60;
        List<String> actions=previous==null?null:Files.readAllLines(previous.resolve(name+"-actions.csv"));
        if(actions!=null && (actions.size()!=end+2||!actions.get(0).equals(HEADER)))throw new IOException("Action file shape");
        ByteBuffer frame=ByteBuffer.allocate(4*(20*WokExperiment.N+e.shell.n*2)).order(ByteOrder.LITTLE_ENDIAN);
        try(var log=Files.newBufferedWriter(out.resolve(name+".csv"),CREATE_NEW);
            var act=Files.newBufferedWriter(out.resolve(name+"-actions.csv"),CREATE_NEW);
            var bytes=new BufferedOutputStream(Files.newOutputStream(out.resolve(name+".f32"),CREATE_NEW),1<<20);
            var ids=Files.newBufferedWriter(out.resolve(name+"-parcels.csv"),CREATE_NEW)){
            act.write(HEADER+"\n");
            ids.write("t,id,kind,contactS,airS,carriedS,turns,heatJ,travelMm,massG,meanC\n");
            for(int i=0;i<=end;i++){
                String line=actions==null?command(name,i):actions.get(i+1);
                String[] token=line.split(",",-1);
                if(token.length!=5 || Integer.parseInt(token[0])!=i || !Set.of("0","1").contains(token[4]))throw new IOException("Action at "+i);
                act.write(line);act.write('\n');
                int oil=Integer.parseInt(token[3]);
                if(oil!=0)e.addOil(oil);
                if(token[4].equals("1"))e.insert();
                var f=e.snapshot();
                if(i==0)log.write(String.join(",",f.stats().keySet())+"\n");
                StringJoiner row=new StringJoiner(",");
                for(double n:f.stats().values()){
                    if(!Double.isFinite(n))throw new IllegalStateException("Invalid observation");
                    row.add(Double.toString(n));
                }
                log.write(row.toString());log.write('\n');
                frame.clear();
                for(float[] fields:List.of(f.parcels(),f.steel()))for(float x:fields){
                    if(!Float.isFinite(x))throw new IllegalStateException("Invalid field");
                    frame.putFloat(x);
                }
                bytes.write(frame.array());
                if(i%60==0&&e.load!=null)for(int j=0;j<e.load.pieces.length;j++){
                    var p=e.load.pieces[j];
                    p.food.validate();
                    ids.write((i/60)+","+j+","+e.kind[j]+","+p.contactSeconds+","+p.airSeconds+","+p.carriedSeconds+","+p.body.turns+","+p.heatJ+","+(p.body.travel*1000)+","+(p.body.mass*1000)+","+p.mean()+"\n");
                }
                if(i==end){System.out.println(name+" "+f.stats());break;}
                e.advance(Double.parseDouble(token[1]),token[2]);
            }
        }
        if(previous!=null)for(String suffix:List.of(".csv",".f32","-parcels.csv","-actions.csv")){
            String f=name+suffix;
            if(Files.mismatch(out.resolve(f),previous.resolve(f))!=-1)throw new IOException("Replay mismatch "+f);
        }
    }
}
