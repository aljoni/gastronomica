package org.gastronomica.studio;
import java.nio.file.*;
import java.util.Arrays;
import java.util.List;
public final class ContinueCheck {
 static void yes(boolean state){if(!state)throw new AssertionError();}
 static void store(Session s,Path p,String name)throws Exception{s.save(p.resolve(name+".gstudio"));}
 static Session load(Path p,String name)throws Exception{return Session.load(p.resolve(name+".gstudio"));}
 static void same(Path p,String a,String b)throws Exception{yes(Files.mismatch(p.resolve(a+".gstudio"),p.resolve(b+".gstudio"))==-1);}
 static void after(Session s){s.stroke(76,-12,-80,14);s.heat(3,80);s.advance(32);}
 static void setup(Session s,boolean film){
     s.add(4,"water",120,30);s.heat(4,80);
     if(film){s.add(3,"oil",10,20);s.add(2,"egg",100,20);s.layer();}
     else{s.add(3,"egg",100,20);s.projectFlow(33);}
     s.heat(3,145);s.advance(55);s.stroke(-80,0,80,0);
     if(!film)s.pour(20,6,-28,0);
 }
 public static void main(String[] args)throws Exception{
    Path p=Path.of(args[1]);
    if(args[0].equals("create")){
        Files.createDirectory(p);
        for(boolean film:List.of(false,true)){
            String n=film?"oil":"flow";
            Session s=new Session();setup(s,film);
            s.verify();store(s,p,n+"-full");
            Session b=load(p,n+"-full");after(b);
            store(b,p,n+"-control");
            s.extend();store(s,p,n+"-extended");s.verify();after(s);
            yes(b.account().equals(s.account())&&java.util.Objects.equals(b.film(),s.film())&&java.util.Objects.equals(b.flow(),s.flow()));
            System.out.println(n+" endpoint "+s.seconds()+" s "+s.account());store(s,p,n+"-end");
            if(film){s.heat(3,53);s.advance(820);store(s,p,"oil-long");}
            else{store(s,p,"intact");try{s.pour(5,6,0,0);throw new AssertionError();}catch(IllegalStateException ok){}
                 try{s.move(3,1);throw new AssertionError();}catch(IllegalStateException ok){}
                 try{s.heat(3,190);throw new AssertionError();}catch(IllegalArgumentException ok){}
                 store(s,p,"failed");same(p,"intact","failed");
                 s.heat(3,53);s.advance(820);store(s,p,"flow-long");}
            s.remove(3);s.verify();yes(s.at(3)==null);
            System.out.println("PASS "+n+" removal and other station");
        }
    }else if(args[0].equals("resume")){
        for(String n:List.of("oil","flow")){
            Session s=load(p,n+"-extended");after(s);store(s,p,n+"-resumed");same(p,n+"-resumed",n+"-end");
            Session f=load(p,n+"-full");after(f);store(f,p,n+"-replayed");same(p,n+"-replayed",n+"-control");
            {
                s.heat(3,53);for(int i=0;i<82;i++)s.advance(10);store(s,p,n+"-restarted");same(p,n+"-restarted",n+"-long");
                System.out.println(n+" "+s.seconds()+" s "+s.account());
            }
            System.out.println("PASS new process "+n+" both policies");
        }
    }else if(args[0].equals("legacy")){
        Path root=Path.of(args[2]);Files.createDirectory(p);
        try(var fs=Files.walk(root)){
            for(var f:fs.filter(Files::isRegularFile).sorted().toList()){
                var copy=p.resolve(root.relativize(f));Files.createDirectories(copy.getParent());Files.copy(f,copy);
                boolean binary=f.toString().endsWith(".gstudio");
                Session s=binary?Session.load(copy):Session.replay(copy);
                yes(s.importedEarlier());s.verify();
                try{if(binary)s.save(copy);else s.export(copy);throw new AssertionError("overwrite "+f);}catch(java.io.IOException good){}
                yes(Files.mismatch(f,copy)==-1);
                Path dst=copy.resolveSibling("new-"+f.getFileName()+".gstudio");s.save(dst);
                var r=Session.load(dst);yes(r.account().equals(s.account())&&java.util.Objects.equals(r.film(),s.film())&&java.util.Objects.equals(r.bed(),s.bed())&&!r.importedEarlier());
                System.out.println("PASS "+root.relativize(f));
            }
        }
    }else throw new IllegalArgumentException();
 }
}
