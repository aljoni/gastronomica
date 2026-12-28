package org.gastronomica.studio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.gastronomica.studio.DcwFile.Project;
import org.gastronomica.studio.Score.Cue;

/** Create and resume must be run in separate JVMs. All writes are inside a fresh fixture folder. */
public final class DcwFileCheck {
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);
    }
    private interface FileOperation { void run() throws IOException; }
    private static void reject(FileOperation op,String kind){
        try{op.run();throw new AssertionError("Accepted "+kind);}
        catch(IOException ex){System.out.println("Rejected "+kind+" · "+ex.getMessage());}
    }
    private static void invalidFile(Path dir,String suffix,byte[] payload)throws IOException{
        Path path=dir.resolve("Invalid-"+suffix+".dcw");
        Files.write(path,payload);
        reject(()->DcwFile.open(path),suffix);
    }
    private static void corruption(Path dir,byte[] clean)throws IOException{
        byte[] damaged=clean.clone(); damaged[clean.length/2]^=2;
        invalidFile(dir,"corrupt",damaged);
        invalidFile(dir,"truncated",Arrays.copyOf(clean,clean.length/2));
        // An unsupported version, even if written intact by a different program.
        byte[] old=clean.clone(); old[2+DcwFile.MAGIC.length()-1]^=1;
        int n=old.length-32;
        System.arraycopy(DcwFile.hash(Arrays.copyOf(old,n)),0,old,n,32);
        invalidFile(dir,"version",old);
        byte[] longer=Arrays.copyOf(clean,clean.length+1);
        System.arraycopy(DcwFile.hash(Arrays.copyOf(longer,n+1)),0,longer,n+1,32);
        invalidFile(dir,"trailing",longer);
    }
    private static Cue time(int id,int tick,String rate,String hold){
        return new Cue(id,tick,"time",List.of(rate,hold),true,false);
    }
    private static void clocks(Score score){
        var c=new ShowClock(score);
        for(int t=0;t<=score.duration();t++)check(c.physical(c.show(t))==t,"tick round trip "+t);
        check(Math.abs(c.show(49)-9.8)<1e-11,"5x clock");
        check(Math.abs(c.show(51)-(9.8+2/.65))<1e-11,"slow motion");
        double hold=c.show(51);
        check(c.physical(hold)==51&&c.physical(hold+1.99)==51&&c.physical(hold+2.5)==51.5,"hold");
        Shot start=c.camera(hold),middle=c.camera(hold+1),end=c.camera(c.show(56));
        check(!start.equals(middle)&&!middle.equals(end),"camera frozen on hold");
        check(Math.abs(start.planeHeight()-middle.planeHeight())<1e-9,"dolly scale drift");
        check(!c.camera(Math.nextDown(hold)).equals(start),"cut at key");
        double prior=-1;
        for(int f=0;f<=Math.ceil(c.length*60);f++){
            double t=c.physical(f/60.);
            check(t>=prior&&t>=0&&t<=c.duration,"non-monotone physical time");
            prior=t;
        }
        var finalHold=new ShowClock(score.put(time(score.nextId(),score.duration(),"3.5","1.25")));
        check(finalHold.length==c.length+1.25&&finalHold.physical(finalHold.length-.5)==100,"end hold");
        var zero=new ShowClock(new Score(0,false,List.of(time(1,0,"3","2"))));
        check(zero.length==2&&zero.physical(1)==0,"zero duration hold");
        var stress=new ShowClock(new Score(1090,false,List.of(time(1,0,"0.05","0"),time(2,1080,"61.3","0"))));
        for(int t=1080;t<=1090;t++){
            double back=stress.physical(stress.show(t));
            check(back==t,"long clock round-trip "+t+" returned "+back);
        }
        System.out.println("PASS physical/presentation times, slow and fast playback, moving hold, dolly, cuts, terminal hold and long clock");
    }
    private static void loop(Score score,ScoreRun run){
        var c=new ShowClock(score);
        Session.Reference[] refs=new Session.Reference[6];
        for(int k=0;k<4;k++){
            for(int step=0;step<6;step++){
                double p=c.show(49+step);
                int t=(int)c.physical(p);
                check(t==49+step,"loop tick");
                var s=run.at(t);
                if(k==0)refs[step]=s.reference();
                else refs[step].check(s);
                if(t==51) {
                    for(double delta:new double[]{0,.25,.5,1,1.75}){
                        c.camera(p+delta);
                        refs[step].check(run.at((int)c.physical(p+delta)));
                    }
                }
            }
        }
        System.out.println("PASS four simulated loop passes on [49,55) and camera samples on paused material");
    }
    private static void create(Path dir)throws Exception{
        Files.createDirectory(dir);
        Path original=Path.of("studio/examples/Cream.tsv");
        byte[] source=Files.readAllBytes(original);
        var kitchen=Session.replay(original);
        var project=DcwDemo.build(kitchen);
        var b=ScoreRun.compute(project.comparison(),null);
        var a=ScoreRun.compute(project.a(),b);
        kitchen.reference().check(b.at(100));
        Path file=dir.resolve("Decision.dcw");
        DcwFile.save(file,project,a,b);
        var image=Files.readAllBytes(file);
        check(project.equals(DcwFile.open(file).project()),"prescriptions changed");
        corruption(dir,image);
        reject(()->DcwFile.save(dir.resolve("Wrong.gstudio"),project,a,b),"kitchen overwrite");
        reject(()->DcwFile.save(file,project,null,b),"missing run");
        reject(()->DcwFile.save(file,project,b,a),"stale calculations");
        var moved=project.edit(project.a().put(project.a().lane("pour").getFirst().at(60)));
        reject(()->DcwFile.save(file,moved,a,b),"stale pour");
        var mixed=project.edit(project.a().put(new Cue(project.a().lane("probe").getFirst().id(),0,"probe",
            List.of("Pan","0","0","3"),true,false)));
        reject(()->DcwFile.save(file,mixed,a,b),"stale sampling");
        var alias=Files.createSymbolicLink(dir.resolve("Alias.dcw"),file.getFileName());
        reject(()->DcwFile.save(alias,project,a,b),"symbolic link");
        Score next=project.a().put(new Cue(project.a().nextId(),30,"camera",
            ShowClock.args(Shot.preset(2),"Bowl · α","Linear"),true,false));
        next=next.put(time(next.nextId(),30,"2","1"));
        for(var c:next.lane("view"))next=next.remove(c.id());
        next=next.put(new Cue(next.nextId(),51,"view",List.of("Temperature","0.25","0.5","0","1","1","Flow","Reading","0","0","true"),true,false));
        next=next.put(new Cue(next.nextId(),12,"heat",List.of("Pan","120"),false,true));
        check(ScoreRun.compute(next,a)==a,"presentation invalidated physics");
        DcwFile.save(dir.resolve("Alternate-view.dcw"),project.edit(next),a,b);
        a.at(100).save(dir.resolve("A.gstudio"));
        b.at(100).save(dir.resolve("B.gstudio"));
        check(Arrays.equals(image,Files.readAllBytes(file))&&Arrays.equals(source,Files.readAllBytes(original)),"modified parent or original");
        System.out.println("PASS source, alternative, armed and disabled fields, file verification and overwrite guards");
        clocks(project.a());
    }
    private static void resume(Path dir)throws Exception{
        var file=dir.resolve("Decision.dcw");
        var loaded=DcwFile.open(file);
        var a=ScoreRun.compute(loaded.project().a(),null);
        var b=ScoreRun.compute(loaded.project().comparison(),null);
        check(a.digest().equals(loaded.digestA())&&b.digest().equals(loaded.digestB()),"changed result after reopening");
        var alternative=DcwFile.open(dir.resolve("Alternate-view.dcw"));
        check(a.digest().equals(alternative.digestA())&&b.digest().equals(alternative.digestB()),"changed camera hashes");
        check(ScoreRun.compute(alternative.project().a(),a)==a,"camera changed parameters");
        check(alternative.project().a().lane("view").stream().anyMatch(k->k.second()==51),"view lane lost");
        check(alternative.project().a().cues().stream().anyMatch(k->k.linear()&&!k.enabled()&&k.second()==12),"disabled key lost");
        var gotView=new ShowClock(alternative.project().a());
        check(gotView.camera(gotView.show(30)).equals(Shot.preset(2)),"view lost");
        var card=gotView.views.getFirst();
        check(card.at()==gotView.show(51)+.25&&gotView.physical(card.at())==51,"view not offset into hold");
        check(card.slice(card.at())==0&&card.slice(card.at()+.5)==.5&&card.slice(card.at()+1)==1,
            "independent presentation slice changed");
        a.at(100).save(dir.resolve("A-again.gstudio")); b.at(100).save(dir.resolve("B-again.gstudio"));
        for(String id:List.of("A","B"))check(Files.mismatch(dir.resolve(id+".gstudio"),dir.resolve(id+"-again.gstudio"))==-1,id+" bytes");
        Path saved=dir.resolve("Copy.dcw");
        DcwFile.save(saved,loaded.project(),a,b);
        check(Files.mismatch(file,saved)==-1,"project bytes after fresh process");
        clocks(loaded.project().a());
        loop(loaded.project().a(),a);
        System.out.println("PASS fresh-process solve of both alternatives and byte-identical .dcw and .gstudio files");
    }
    public static void main(String[] args)throws Exception{
        switch(args[0]){
            case "create" -> create(Path.of(args[1]));
            case "resume" -> resume(Path.of(args[1]));
            default -> throw new IllegalArgumentException("create or resume then folder");
        }
    }
}
