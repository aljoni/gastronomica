package org.gastronomica.studio;

import java.nio.file.*;
import java.util.concurrent.*;
import javax.swing.*;
import static org.gastronomica.studio.ReplayWindowCheck.*;

/** Measure one continuous three-minute 1x playback. No synthetic clock. */
public final class ReplayPaceCheck {
    public static void main(String[] args)throws Exception{
        try{
            out=Files.createDirectory(Path.of(args[0]));
            var s=new Session();
            s.add(2,"egg",100,20);s.stir(2,true);s.advance(20);s.stir(2,false);
            s.move(2,3);s.heat(3,130);s.advance(25);
            s.stir(3,true);s.advance(40);s.stir(3,false);
            s.heat(3,105);s.advance(30);s.move(3,1);s.advance(65);
            s.save(out.resolve("Stir-180.gstudio"));
            var ref=s.reference();
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            ui(()->{app=new Studio();app.show();app.setSession(s,null);});
            enter();
            long start=System.nanoTime();
            int previous=-1;
            while(previous<180){
                int pos=query(()->(int)watch.session.seconds());
                if(pos!=previous){
                    check(pos==previous+1,"missing second after "+previous);
                    previous=pos;
                    System.out.printf(java.util.Locale.ROOT,"%d\t%.6f%n",pos,(System.nanoTime()-start)*1e-9);
                }
                if((System.nanoTime()-start)>210_000_000_000L)throw new AssertionError("Timing overrun");
                Thread.sleep(20);
            }
            ui(()->{
                check(!player.playing && watch.alert.getText().contains("byte for byte"),"terminal status");
                ref.check(watch.session);click(player.back);check(app.session==s&&app.dirty,"parked editor");
                app.shutdown();
            });
            System.out.println("PASS 181 displayed states including time zero and final byte match");
        }catch(Throwable e){e.printStackTrace();System.exit(1);}
        System.exit(0);
    }
}
