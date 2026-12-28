package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.nio.file.*;
import static java.awt.event.MouseEvent.*;

public final class SweepCheck {
    final Studio a=new Studio();
    final Lens l=a.lens;
    final Workspace w=l.house;
    final Skillet pan=l.skillet;
    final Path out;
    SweepCheck(Path out){this.out=out;}
    private void check(boolean x,String message){if(!x)throw new AssertionError(message+" / "+a.alert.getText());}
    private void click(AbstractButton b){
        a.frame.validate();check(b.isEnabled()&&b.isShowing()&&b.getHeight()>10,"hidden "+b.getText());
        b.doClick(0);a.frame.validate();
    }
    private void shot(String title)throws Exception{
        a.frame.validate();var root=a.frame.getRootPane();
        var image=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();root.printAll(g);g.dispose();
        if(title!=null)ImageIO.write(image,"png",out.resolve(title+".png").toFile());
    }
    private void event(int type, Point p){
        pan.dispatchEvent(new MouseEvent(pan,type,System.currentTimeMillis(),0,p.x,p.y,1,false,BUTTON1));
    }
    private void create()throws Exception{
        Files.createDirectory(out);
        w.pick(2);a.grams.setText("80");click(a.add);click(w.stir);click(a.step10);click(w.stir);
        click(w.inspect);a.destination.setSelectedIndex(3);click(a.move);
        check(a.session.at(2)==null&&a.selected==3,"Bowl to pan");
        a.pan.setText("145");click(a.panApply);a.save(out.resolve("mix.gstudio"));
        click(a.spread);shot("Admission");
        check(a.session.bed()!=null&&pan.isShowing()&&!a.add.isEnabled(),"Spatial activation");
        click(w.home);click(w.approach);shot("Raw");w.pick(2);a.ingredients.setSelectedIndex(Session.INGREDIENTS.indexOf("water"));click(a.add);
        w.pick(3);click(w.detail);for(int t=0;t<10;t++)click(a.step10);
        a.save(out.resolve("before.gstudio"));
        click(pan.tool);Point p=pan.point(-83,10),q=pan.point(83,-6);
        event(MOUSE_PRESSED,p);event(MOUSE_RELEASED,p);
        check(a.session.seconds()==110,"no-op stroke");
        event(MOUSE_PRESSED,p);event(MOUSE_DRAGGED,pan.point(15,0));shot("Spatula");event(MOUSE_RELEASED,q);
        var bed=a.session.bed();
        check(a.session.seconds()==111&&bed.seconds()==101&&a.session.at(2).seconds()==101&&bed.travelM()>0&&bed.bladeEngaged()>0,"real stroke");
        System.out.println("Touched "+bed.bladeEngaged()+", travel "+bed.travelM()+", peak gap "+bed.maxGapM()+", turns "+bed.turns()+", formed "+bed.formed()+", broken "+bed.broken());
        event(MOUSE_PRESSED,q);event(MOUSE_DRAGGED,p);event(MOUSE_RELEASED,p);
        check(a.session.seconds()==112,"second stroke");
        a.save(out.resolve("sweep.gstudio"));a.session.export(out.resolve("sweep.tsv"));
        click(pan.probe);event(MOUSE_PRESSED,pan.point(29,0));
        pan.field.setSelectedIndex(1);shot("Temperatures");pan.field.setSelectedIndex(3);shot("Setting");
        click(w.home);
        for(int j=0;j<w.graphics.getItemCount();j++){
            w.graphics.setSelectedIndex(j);
            if(j>0)click(w.approach);
            shot(j==2?"Live":null);
            check(w.room.quality()==j,"tier");
        }
        click(w.detail);a.frame.setSize(1100,780);shot("CompactPan");
        a.session.save(out.resolve("view.gstudio"));
        check(Files.mismatch(out.resolve("view.gstudio"),out.resolve("sweep.gstudio"))==-1,"presentation changed state");
        System.out.println("PASS interactive bowl, heat, paired strokes, concurrent kitchen, view independence and compact window");
    }
    private void resume()throws Exception{
        a.open(out.resolve("sweep.gstudio"));check(a.selected==3&&a.session.panAge()==102,"restore");
        click(w.detail);click(pan.move);check(a.session.panStation()==1&&!pan.tool.isEnabled(),"rest");
        click(a.step10);shot("Rest");a.save(out.resolve("on-board.gstudio"));
        a.open(out.resolve("sweep.tsv"));click(w.detail);click(pan.move);click(a.step10);
        a.session.save(out.resolve("copy.gstudio"));
        check(Files.mismatch(out.resolve("on-board.gstudio"),out.resolve("copy.gstudio"))==-1,"TSV resume");
        click(pan.move);check(a.session.panStation()==3,"back to pan");a.verify();
        System.out.println("PASS fresh-process binary and TSV, rest, reheat and identical continuation");
    }
    public static void main(String[] args)throws Exception{
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeAndWait(()->{
            var t=new SweepCheck(Path.of(args[1]));
            try{t.a.show();if(args[0].equals("create"))t.create();else t.resume();}
            catch(Exception ex){throw new IllegalStateException(ex);}
            finally{t.a.shutdown();}
        });
    }
}
