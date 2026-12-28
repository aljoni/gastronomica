package org.gastronomica.studio;

import java.nio.file.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.event.MouseEvent;

/** Real window, deterministic inspection test. Run on a graphical desktop. */
public final class ViewCheck {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    private static void press(AbstractButton b){
        check(b.isShowing()&&b.isEnabled());b.doClick(0);
    }
    private static void shot(Studio s,Path out,String name)throws Exception{
        s.frame.validate();
        var p=s.frame.getRootPane();
        var image=new BufferedImage(p.getWidth(),p.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();p.printAll(g);g.dispose();
        ImageIO.write(image,"PNG",out.resolve(name+".png").toFile());
    }
    private static void run(Path out,boolean restore)throws Exception{
        var s=new Studio();
        try{
            s.show();
            var l=s.lens;press(l.grid);
            if(restore){
                s.open(out.resolve("cells.gstudio"));
                press(l.tin);
                check(l.mode==2&&s.session.tinElapsedSeconds()==360&&!s.running);
                check(Double.parseDouble(l.water.getText())==17);
                press(l.room);press(s.step10);
                check(s.session.tinTarget()==20&&s.session.seconds()==380);
                s.verify();s.save(out.resolve("rest.gstudio"));
                check(Session.load(out.resolve("cells.gstudio")).seconds()==370);
                System.out.println("PASS fresh process, temperatures and actions restored, cooling branch, original preserved");
                return;
            }
            Files.createDirectory(out);
            s.ingredients.setSelectedIndex(Session.INGREDIENTS.indexOf("water"));
            press(s.add);press(s.move);s.pan.setText("75");press(s.panApply);press(s.step10);
            press(l.local);shot(s,out,"Pan");
            press(l.tin);l.water.setText("60");press(l.admit);
            check(s.session.slab()==null&&s.alert.getForeground().equals(Look.WARN));
            l.water.setText("17");press(l.admit);press(l.apply);check(s.session.tinTarget()==180);
            double before=s.session.at(3).temperatureC();
            for(int i=0;i<36;i++)press(s.step10);
            check(s.session.seconds()==370&&s.session.tinElapsedSeconds()==360);
            check(before<s.session.at(3).temperatureC()&&s.session.slab().layers().size()==12);
            s.save(out.resolve("cells.gstudio"));
            l.probe.setValue(3);shot(s,out,"Section");
            check(l.temp.getText().equals(Look.deg(s.session.slab().layers().get(2).c())));
            for(int i=0;i<4;i++){
                l.fields.setSelectedIndex(i);l.probe.setValue(12-i);
                if(i==0){press(l.cut);shot(s,out,"Tin");press(l.cut);}
                if(i==2)shot(s,out,"Moisture");
            }
            l.mesh.dispatchEvent(new MouseEvent(l.mesh,MouseEvent.MOUSE_DRAGGED,1,0,160,65,1,false));
            l.mesh.overhead();l.mesh.resetCamera();press(l.grid);shot(s,out,"Stations");
            press(s.stations[3]);press(l.local);l.bulkFields.setSelectedIndex(1);
            shot(s,out,"Bulk");
            press(l.tin);s.frame.setSize(1100,780);shot(s,out,"Compact");
            s.session.save(out.resolve("inspected.gstudio"));
            check(Files.mismatch(out.resolve("cells.gstudio"),out.resolve("inspected.gstudio"))==-1);
            s.session.export(out.resolve("cells.tsv"));s.open(out.resolve("cells.tsv"));s.verify();
            check(s.session.seconds()==370&&s.saved==null);
            System.out.println("PASS tin admitted 10 s into one shared clock, concurrent heat, tin input refusal, map, section, probe, orbit, byte-identical checkpoint and TSV");
        }finally{s.shutdown();}
    }
    public static void main(String[] args)throws Exception{
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeAndWait(()->{
            try{run(Path.of(args[1]),args[0].equals("resume"));}
            catch(Exception e){throw new IllegalStateException(e);}
        });
    }
}
