package org.gastronomica.research;

import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.awt.image.BufferedImage;
import static org.gastronomica.research.HobView.*;
import static org.gastronomica.research.FilmProject.*;
import org.gastronomica.research.Hob.Record;

/** Use a fresh output directory. No display, renderer installation or encoder required. */
public final class DirectorCheck {
    private DirectorCheck(){}
    static void check(boolean condition,String error){if(!condition)throw new AssertionError(error);}
    interface Work {void run() throws IOException;}
    static int checks;
    static void reject(Work f)throws IOException{
        checks++;
        try{f.run();}
        catch(IOException | IllegalArgumentException | IllegalStateException ex){return;}
        throw new AssertionError("Expected refusal "+checks);
    }
    static int[] pixels(BufferedImage im){
        return im.getRGB(0,0,im.getWidth(),im.getHeight(),null,0,im.getWidth());
    }
    static Key key(int frame,int second,double yaw){return new Key(frame,second,yaw,30,90,0,0,5,1);}
    static void layout(java.awt.Container c){
        c.doLayout();
        for(var child:c.getComponents())if(child instanceof java.awt.Container sub)layout(sub);
    }
    static void editor(FilmProject film,Path dir)throws Exception{
        javax.swing.SwingUtilities.invokeAndWait(()->{
            var ui=new DirectorEditor(null,film,dir.resolve("take.film"));
            try{
                ui.ruler.setValue(8);
                check(ui.frame==8,"Slider seek");
                ui.insertKey();
                check(ui.project.shots.getFirst().keys().get(1).frame()==8,"Insert key");
                ui.title.setText("A new title");
                ui.rows.setValueAt("1.25",1,8);ui.apply();
                check(ui.project.shots.getFirst().at(8).lens()==1.25 && ui.project.shots.getFirst().title().equals("A new title"),"Applied edits");
                ui.duplicate();
                check(ui.chosen==1 && ui.project.shots.size()==3,"Duplicate");
                ui.removeShot();
                check(ui.chosen==1 && ui.project.shots.size()==2,"Remove");
                ui.ruler.setValue(0);
                check(ui.chosen==0 && ui.project.shots.get(1).ids().length==2,"Return");
                check(film.shots.getFirst().keys().size()==4 && film.shots.getFirst().title().equals("Direct"),"Modified original film");
                for(int w:new int[]{980,1410}){
                    int h=w==980?620:830;
                    ui.setSize(w,h);
                    for(int j=0;j<3;j++)layout(ui);
                    check(ui.preview.getWidth()>225 && ui.keys.getHeight()>80,"Layout lost controls");
                    var im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
                    var g=im.createGraphics();ui.printAll(g);g.dispose();
                    javax.imageio.ImageIO.write(im,"png",dir.resolve("layout-"+w+".png").toFile());
                }
            }catch(IOException e){throw new UncheckedIOException(e);}
            finally{ui.closed=true;ui.preview.end();}
        });
    }
    static void cancellation()throws Exception{
        var latch=new java.util.concurrent.CountDownLatch(1);
        var ok=new java.util.concurrent.atomic.AtomicBoolean();
        var task=new PanDirector.Operation<Void>(){
            @Override Void calculate(){
                try{Thread.sleep(20_000);}
                catch(InterruptedException e){Thread.currentThread().interrupt();}
                return null;
            }
            @Override void finished(boolean stopped){
                ok.set(stopped&&!PanDirector.busy());latch.countDown();
            }
        };
        javax.swing.SwingUtilities.invokeAndWait(()->{
            task.start();
            check(PanDirector.busy()&&!PanDirector.canClose(),"Active work must block close");
            task.stopWork();
            check(PanDirector.busy(),"Premature close");
        });
        check(latch.await(5,java.util.concurrent.TimeUnit.SECONDS)&&ok.get(),"Unconfirmed cancellation");
    }
    public static void main(String[] args)throws Exception{
        var dir=Files.createDirectory(Path.of(args[0]));
        var p=Hob.example("Direct");
        Record a=Record.run(p,null,0,16,k->{});
        Record b=Record.run(p.fork(4,0,false,0),a,4,16,k->{});
        var records=Map.of("A",a,"B",b);
        byte[] before=a.digest(),previous=b.digest();
        var keys=List.of(key(0,0,-15),key(13,16,5),key(19,16,8),key(26,5,10));
        var close=new Shot("A",Environment.Detail,Field.Culinary,new Look(true,true,false,0),
            Overlay.Full,Motion.Ease,false,"Direct","Current",keys);
        var pair=new Shot("A+B",Environment.Detail,Field.Temperature,Look.ORIGINAL,
            Overlay.Clean,Motion.Linear,true,"","",keys);
        var film=new FilmProject(records,List.of(close,pair));
        check(film.frames()==54 && film.shotAt(26)==0 && film.shotAt(27)==1,"Cut position");
        for(int f=0;f<=26;f++){
            int expected=f<=13?(16*f)/13:f<=19?16:(16*(26-f)+5*(f-19))/7;
            check(close.at(f).second()==expected&&pair.at(f).second()==expected,"Independent clock "+f);
        }
        check(close.at(13).camera().yaw()==5 && pair.at(0).camera().section(),"Endpoint");
        check(close.at(6).second()==pair.at(6).second()&&close.at(6).camera().yaw()!=pair.at(6).camera().yaw(),"Time changed with easing");
        var blocked=new Shot("A",Environment.Kitchen,Field.Culinary,Look.ORIGINAL,Overlay.Full,
            Motion.Ease,false,"","",List.of(new Key(0,0,-10,30,500,0,0,5,1),
            new Key(10,0,180,30,500,0,0,5,1)));
        check(!new FilmProject(records,List.of(blocked)).obstruction().isBlank(),"Obstruction warning");
        var unavailable=new Shot("A",Environment.Kitchen,Field.Culinary,Look.ORIGINAL,Overlay.Clean,Motion.Linear,false,"","",keys);
        var path=dir.resolve("take.film");film.save(path);
        var second=dir.resolve("another.film");film.save(second);
        check(Files.mismatch(path,second)==-1,"Repeated save");
        var restored=FilmProject.open(path,s->{});
        check(restored.shots.equals(film.shots),"Round trip");
        check(restored.sourceBytes()==Files.size(dir.resolve("Take-"+digest(a)+".pan"))+Files.size(dir.resolve("Take-"+digest(b)+".pan")),"Encoded file budget");
        editor(restored,dir);
        cancellation();
        var view=new DirectorFrame(320);
        int[] first=pixels(view.render(film,12));
        reject(()->view.render(new FilmProject(records,List.of(unavailable)),0));
        reject(()->new Shot("A",Environment.Automatic,Field.Culinary,Look.ORIGINAL,Overlay.Title,Motion.Linear,false,"","",keys));
        reject(()->new Shot("A",Environment.Kitchen,Field.Culinary,Look.ORIGINAL,Overlay.Title,Motion.Linear,true,"","",keys));
        reject(()->new FilmProject(records,List.of(new Shot("A",Environment.Detail,Field.Viscosity,Look.ORIGINAL,Overlay.Title,Motion.Linear,false,"","",keys))));
        reject(()->film.save(path));
        reject(()->film.shotAt(-1));reject(()->film.shotAt(54));
        reject(()->new DirectorFrame(3839));
        var bad=dir.resolve("bad.film");
        String baseline=Files.readString(path),d=digest(a);
        for(String changed:List.of(baseline.replace("Take-","../Take-"),baseline.replace(".pan "+d,".pan "+"0".repeat(64)),
                baseline.replace("DCW-FILM 1","DCW-FILM 2"),baseline.replace("Key 13 16","Key 13 17"),
                baseline.replace("Key 13 16","Key 27 16"),baseline.replace("Key 13 16","Key 0 16"),
                baseline.replace("A+B","A+X"),baseline.replace("A+B","A+B+A"),
                baseline.replace("Key 26 5","Key 216000 5"),baseline.replace("Key 26 5","Key 2147483646 5"),
                baseline.replace("Surface+Mesh 0.0","Surface+Mesh NaN"))){
            Files.writeString(bad,changed);
            reject(()->FilmProject.open(bad,s->{}));
        }
        for(int f=0;f<film.frames();f++){
            int[] image=pixels(view.render(restored,f));
            check(!imageEqualsUniform(image),"Missing image");
        }
        check(Arrays.equals(pixels(view.render(restored,12)),first),"Preview drift after seek");
        view.sequence(restored,dir.resolve("Movie"),n->{});
        var csv=Files.readAllLines(dir.resolve("Movie/frames.csv"));
        check(csv.size()==55&&Files.size(dir.resolve("Movie/Complete.txt"))>0,"Sequence incomplete");
        check(!Arrays.equals(first,pixels(view.render(restored,37))),"Different shot missing");
        check(Arrays.equals(before,a.digest())&&Arrays.equals(previous,b.digest()),"Presentation changed inputs");
        reject(()->view.sequence(restored,dir.resolve("Movie"),n->{}));
        var broken=Files.createDirectory(dir.resolve("Damaged"));
        Files.writeString(broken.resolve("Take-"+d+".pan"),"bad");
        Files.copy(path,broken.resolve("take.film"));
        reject(()->film.save(broken.resolve("wrong.film")));
        reject(()->FilmProject.open(broken.resolve("take.film"),s->{}));
        check(!Files.exists(broken.resolve("wrong.film")),"Unbound project");
        System.out.println("PASS Director 54 frames, paired section, eased movement, rational reverse & hold, locked Kitchen refusal, verified replay, clean sequence, seek, editor changes, cancellation and "+checks+" refusals");
    }
    private static boolean imageEqualsUniform(int[] image){
        for(int i:image)if(i!=image[0])return false;
        return true;
    }
}
