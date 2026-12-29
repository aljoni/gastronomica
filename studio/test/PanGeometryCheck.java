package org.gastronomica.research;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static org.gastronomica.research.Hob.*;
import static org.gastronomica.research.HobView.*;

/** Integrate the actual unsectioned triangles before projection. The recorder
 * is a test sink. Native graphics and window checks run separately. */
public final class PanGeometryCheck {
    private PanGeometryCheck(){}
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static void close(double a,double b,double limit,String why){
        if(!(abs(a-b)<=limit))throw new AssertionError(why+" "+a+" vs "+b);
    }
    private static final Camera CLOSE=new Camera(-23,38,80,0,0,6,false);
    private static final Look RECON=new Look(true,false,false,10);
    private static final Look ALL=new Look(true,false,false,0);
    private static final Look GRID=new Look(true,true,true,10);
    private static Path out;

    private static final class Capture implements Backend {
        private final BufferedImage stub=new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB);
        double[] h,area,v,high,column;
        int side;
        int m;
        double d,bottom,half;
        double body,footprint,film,visible,diff,maxSlope;
        double areaErr,volumeErr,bodyErr,columnErr,cellErr,shapeErr,peak;
        double[] previous;
        double slopeJump;
        int cells,slopes,count;
        boolean setup,rig;
        final HobView view;
        Capture(){
            factory=()->this;
            try{view=new HobView(32,18);}finally{factory=null;}
        }
        public boolean begin(int w,int ht,Camera cam){
            check(setup,"Unprepared capture");
            body=footprint=film=visible=diff=maxSlope=0;
            cells=slopes=0;
            return true;
        }
        public BufferedImage finish(){return stub;}
        public void triangle(double x,double y,double z,double a,double b,double c,
                             double r,double s,double t,int rgb,int style){
            double da=((a-x)*(s-y)-(b-y)*(r-x))*.5;
            if(style==4){
                if(da==0)return;
                check(da>0,"Film top orientation");
                int i=(int)floor((x+a+r)/(3*d)+.5*m);
                int j=(int)floor((y+b+s)/(3*d)+.5*m);
                int k=i+m*j;
                check(i>=0 && i<m && j>=0 && j<m && h[k]>0,"Bridged dry cell");
                double left=(i-m*.5)*d,low=(j-m*.5)*d;
                check(min(min(x,a),r)>=left-1e-9 && max(max(x,a),r)<=left+d+1e-9 &&
                      min(min(y,b),s)>=low-1e-9 && max(max(y,b),s)<=low+d+1e-9,"Escaped cell");
                if(rig)check(min(x,min(a,r))>=half-1e-9||max(x,max(a,r))<=-half+1e-9||
                             min(y,min(b,s))>=half-1e-9||max(y,max(b,s))<=-half+1e-9,"Under body");
                check(min(z,min(c,t))>=bottom,"Below floor");
                double lo=min(z,min(c,t))-bottom,hi=max(z,max(c,t))-bottom;
                double dev=max(abs(h[k]-lo),abs(h[k]-hi));
                high[k]=max(high[k],dev);
                if(dev>1e-11){
                    double u=h[k],w=h[k];
                    if(i>0){u=min(u,h[k-1]);w=max(w,h[k-1]);}
                    if(i+1<m){u=min(u,h[k+1]);w=max(w,h[k+1]);}
                    if(j>0){u=min(u,h[k-m]);w=max(w,h[k-m]);}
                    if(j+1<m){u=min(u,h[k+m]);w=max(w,h[k+m]);}
                    check(lo>=u-1e-10 && hi<=w+1e-10,"Unbounded slope");
                    check(lo>0,"Dry vertex");
                }
                area[k]+=da;v[k]+=da*((z+c+t)/3-bottom)/1000;
            }else if(style==2 && rig && min(z,min(c,t))>bottom && max(abs(x),abs(y))<19 && da!=0){
                check(da>0,"Body top orientation");
                footprint+=da;body+=da*((z+c+t)/3-bottom)/1000;
                int i=(int)floor((.5+(x+a+r)/(6*half))*side);
                int j=(int)floor((.5+(y+b+s)/(6*half))*side);
                check(i>=0 && i<side && j>=0 && j<side,"Body top outside basal footprint");
                column[i+j*side]+=da*((z+c+t)/3-bottom)/1000;
            }
        }
        void observe(State state,Look look){
            check(!look.neutral()&&!look.mesh(),"Capture uses standard room material IDs");
            setup=true;rig=state.rig!=null;
            m=rig?state.rig.film().nx():state.p.n();
            bottom=rig && state.patchMap==null?2:0;
            half=rig?10-state.rig.body().low()*1000:0;
            side=rig?state.p.n():0;
            column=new double[side*side];
            d=(rig?60.:200.)/m;
            h=rig?new double[m*m]:state.oil.depth();
            area=new double[h.length];v=new double[h.length];high=new double[h.length];
            for(int i=0;i<h.length;i++){
                double z=rig?state.rig.film().height(i):h[i];
                h[i]=look.shown(z)?z*1000:0;
            }
            byte[] saved=state.bytes();
            view.look(look);view.render(state,CLOSE,Field.Culinary);
            check(view.inRoom(),"Uncaptured frame");
            check(Arrays.equals(saved,state.bytes()),"Render changed state");
            for(int k=0;k<h.length;k++){
                double base=h[k]>0?d*d*(rig?state.rig.film().access(k):1):0;
                double expected=h[k]*base/1000;
                double a=abs(area[k]-base),b=abs(v[k]-expected);
                areaErr=max(areaErr,a);cellErr=max(cellErr,b);
                close(a,0,1e-9,"Cell area mm2");close(b,0,1e-11,"Cell volume mL");
                if(h[k]>0)cells++;
                if(high[k]>1e-11)slopes++;
                if(previous!=null && previous.length==h.length)
                    slopeJump=max(slopeJump,abs(high[k]-previous[k]));
                peak=max(peak,high[k]);maxSlope=max(maxSlope,high[k]);
                film+=v[k];visible+=expected;
            }
            previous=high;
            volumeErr=max(volumeErr,abs(film-visible));
            close(film,visible,1e-10,"Film volume mL");
            if(look.cutoffUm()==0)close(film,state.filmMl(),1e-10,"All drops");
            if(rig){
                var mat=state.rig.body();
                double[] cellsM3=mat.volume();
                double a=mat.contact()*1e6,z=Arrays.stream(cellsM3).sum()*1e6;
                for(int k=0;k<column.length;k++){
                    double vol=0;
                    for(int l=k;l<cellsM3.length;l+=column.length)vol+=cellsM3[l]*1e6;
                    columnErr=max(columnErr,abs(column[k]-vol));
                    close(column[k],vol,1e-11,"Local body volume mL");
                }
                close(footprint,a,1e-8,"Body footprint mm2");close(body,z,1e-10,"Body volume mL");
                bodyErr=max(bodyErr,abs(body-z));
                shapeErr=max(shapeErr,abs(footprint-a));
            }
            count++;
        }
        void summary(String label){
            System.out.printf(Locale.ROOT,"%s states %d worst body mL %.4g local body mL %.4g footprint mm2 %.4g film mL %.4g cell mL %.4g area mm2 %.4g max film corner shift mm %.7g peak change per observation mm %.7g%n",
                label,count,bodyErr,columnErr,shapeErr,volumeErr,cellErr,areaErr,peak,slopeJump);
        }
    }
    private static void exercise(Hob.Record record,String label){
        byte[] preserved=record.digest();
        Capture capture=new Capture(),all=new Capture();
        int first=-1,drawn=-1;
        double hidden=0,bodyChange=0,previous=0,jump=0;
        for(int t=0;t<=record.last();t++){
            State s=record.frame(t);
            capture.observe(s,RECON);all.observe(s,ALL);
            for(int k=0;k<capture.h.length;k++)if(capture.h[k]>0)
                close(capture.high[k],all.high[k],0,"Cutoff changed slope of retained visual cell");
            // Rectangles used for corner cutouts must not inflate the count.
            if(capture.slopes>0){
                var m=java.util.regex.Pattern.compile("(\\d+) slopes · (\\d+) flat$").matcher(capture.view.reconstruction());
                check(m.find() && Integer.parseInt(m.group(1))+Integer.parseInt(m.group(2))==capture.cells,"Column count");
            }
            if(first<0 && all.cells>0)first=t;
            if(drawn<0 && capture.cells>0)drawn=t;
            hidden=max(hidden,1000*(all.film-capture.film));
            if(s.rig!=null){
                int n=s.p.n(),m=n+1;
                double[] xyz=s.rig.body().xyz();
                for(int j=0;j<n;j++)for(int i=0;i<n;i++){
                    int a=3*(n*m*m+j*m+i)+2;
                    // Absolute maximum mismatch between bilinear Q1 and the
                    // original diagonal occurs at (1/2, 1/2) in a square.
                    bodyChange=max(bodyChange,250*abs(xyz[a]+xyz[a+3*m+3]-xyz[a+3]-xyz[a+3*m]));
                }
            }
            if(t>0)jump=max(jump,abs(1000*(all.film-capture.film)-previous));
            previous=1000*(all.film-capture.film);
        }
        check(Arrays.equals(preserved,record.digest()),"Journal changed");
        capture.summary(label);
        System.out.printf(Locale.ROOT,"  first %d drawn %d final mL %.12g included %.12g max hidden uL %.10g jump uL %.10g Q1 vs diagonal mm %.10g terminal slopes %d / %d%n",
               first,drawn,all.film,capture.film,hidden,jump,bodyChange,capture.slopes,capture.cells);
        if(label.equals("Direct")){
            check(first==11 && drawn==44,"Wrong first visible sample");
            close(all.film,.336283016626,1e-11,"Direct mL");
            close(capture.film,.335852044652,1e-11,"Drawn mL");
            check(capture.slopes>0,"Missing film reconstruction");
        }
    }
    private static void masks(){
        var s=new State(parse(example("Level").text().replace("OIL 64 64","OIL 64 16")));
        var g=new Capture();
        for(int bits=1;bits<512;bits++){
            double[] height=new double[16*16];
            for(int q=0;q<9;q++)if((bits>>q&1)!=0)height[6+q%3+16*(6+q/3)]=(q+1)*.00012;
            s.oil.restore(height);
            g.observe(s,ALL);
            check(g.cells==Integer.bitCount(bits),"Lost small region");
        }
        g.summary("Synthetic oil masks");
    }
    private static int[] photo(HobView view,State s,Camera cam,Field f,Look look,String name)throws Exception{
        var ref=s.bytes();
        view.look(look);var img=view.render(s,cam,f);
        check(Arrays.equals(ref,s.bytes()),"Fields changed state");
        if(name!=null&&out!=null)ImageIO.write(img,"png",out.resolve(name+".png").toFile());
        return img.getRGB(0,0,img.getWidth(),img.getHeight(),null,0,img.getWidth());
    }
    private static void interactive(Hob.Record direct)throws Exception{
        State s=direct.frame(360);
        HobView view=new HobView(960,540);
        view.environment(Environment.Detail);
        var original=photo(view,s,CLOSE,Field.Culinary,Look.ORIGINAL,"Raw");
        int[] ids=view.id.clone();
        var wire=photo(view,s,CLOSE,Field.Culinary,new Look(false,true,false,10),"Mesh");
        check(!Arrays.equals(original,wire)&&Arrays.equals(ids,view.id),"Mesh or pick error");
        var smooth=photo(view,s,CLOSE,Field.Culinary,RECON,"Reconstructed");
        check(!Arrays.equals(smooth,original),"Unchanged reconstruction");
        var mono=photo(view,s,CLOSE,Field.Culinary,new Look(true,false,true,10),"Neutral");
        check(!Arrays.equals(mono,smooth),"No neutral mode");
        boolean pickedBody=false,pickedFilm=false;
        for(int i=0;i<view.id.length;i++){
            int k=view.pick(i%960,i/960);
            pickedBody|=k>=SPEC;pickedFilm|=k>=FILM&&k<SPEC;
        }
        check(pickedBody&&pickedFilm,"Missing material pick");
        for(Field f:Field.values())if(supports(s,f)){
            photo(view,s,new Camera(-25,29,75,0,0,6,true),f,GRID,"Slice-"+f);
            check(!probe(s,SPEC,f).isEmpty() && !key(f,s).isEmpty(),"Reading");
        }
        check(Arrays.equals(original,photo(view,s,CLOSE,Field.Culinary,Look.ORIGINAL,null)),"Stale frame");
        for(double q:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1,1001}){
            boolean rejected=false;
            try{new Look(false,false,false,q);}catch(IllegalArgumentException expected){rejected=true;}
            check(rejected,"Invalid cutoff");
        }
        String text=report(s,RECON);
        check(text.contains("41.29%")&&text.contains("53.32%")&&text.contains("4.20%")&&text.contains("1.137345 g"),"Dimensions and liquid");
        check(inventory(s,RECON).contains("0.33585"),"Ledger");
        System.out.println(text);
    }
    public static void main(String[] args)throws Exception{
        if(args.length>0)out=Files.createDirectory(Path.of(args[0]));
        // Permit the capture sink to avoid unnecessary depth rasterization.
        System.setProperty("hob.requireRoom","true");
        var direct=Hob.Record.run(example("Direct"));
        interactive(direct);
        exercise(direct,"Direct");
        exercise(Hob.Record.run(example("Closed")),"Closed");
        exercise(Hob.Record.run(example("Release")),"Insert");
        exercise(Hob.Record.run(example("Reverse")),"Reverse");
        masks();
        System.out.println("PASS state identity, cell areas, reconstructed volume, sections, mesh, neutral, masks, inventory");
    }
}
