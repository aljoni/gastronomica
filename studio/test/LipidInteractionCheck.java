package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import static org.gastronomica.studio.LipidPanelCheck.*;
import static org.gastronomica.studio.LipidProject.*;
import static org.gastronomica.studio.LipidView.*;

/** Exercises real controls offscreen. Does not emulate a native window manager or file dialog. */
public final class LipidInteractionCheck {
    static void trigger(JComponent target,String key){
        var action=target.getActionForKeyStroke(KeyStroke.getKeyStroke(key));
        if(action==null)throw new AssertionError(key);
        action.actionPerformed(new ActionEvent(target,ActionEvent.ACTION_PERFORMED,key));
    }
    private static Point pixel(AffineTransform map,int u,int v){
        var p=map.transform(new Point2D.Double(u+.5,v+.5),null);
        return new Point((int)Math.floor(p.getX()),(int)Math.floor(p.getY()));
    }
    private static void match(BufferedImage image,Point p,int cell){
        var value=d.data().b().frame(d.record()).state(cell);
        if(image.getRGB(p.x,p.y)!=d.field().colour(value).getRGB())
            throw new AssertionError("Incorrect face sample at "+d.orbit()+" "+p+" cell "+cell);
    }
    private static void faces(){
        d.slice.setSelectedIndex(0);d.field.setSelectedIndex(1);d.depth.setValue(8);
        var grid=d.grid();var side=d.right;
        var image=new BufferedImage(side.getWidth(),side.getHeight(),BufferedImage.TYPE_INT_RGB);
        int n=grid.nx(),m=grid.ny();
        for(int a:new int[]{0,30,90,145,180,215,270,320}) {
            d.orbit(new LipidOrbit(a,36));
            var map=side.projection();
            var g=image.createGraphics();side.printAll(g);g.dispose();
            if(a%180!=90){
                int y=Math.cos(Math.toRadians(a))>0?0:m-1;
                match(image,pixel(map.xz(8),6,2),6+n*(y+m*2));
            }
            if(a%180!=0){
                int x=Math.sin(Math.toRadians(a))>0?n-1:0;
                match(image,pixel(map.yz(8),8,3),x+n*(8+m*3));
            }
            int z=coord(grid,d.cell(),2);
            int x=a%11+1, y=a%7+3;
            var point=pixel(map.top(),x,y);
            mouse(side,MouseEvent.MOUSE_PRESSED,point.x,point.y);
            check(d.cell()==x+n*(y+m*z));
            check(d.left.projection().top().equals(d.right.projection().top()));
        }
        trigger(d.left,"shift HOME");check(d.orbit().equals(LipidOrbit.HOME));
        int cell=d.cell();
        d.rotate.doClick(0);check(d.rotating());
        mouse(side,MouseEvent.MOUSE_PRESSED,120,120);
        mouse(side,MouseEvent.MOUSE_DRAGGED,300,100);
        mouse(side,MouseEvent.MOUSE_RELEASED,300,100);
        check(d.orbit().equals(new LipidOrbit(124,41))&&d.cell()==cell);
        trigger(side,"shift UP");check(d.orbit().elevation()==46);
        d.rotate.doClick(0);
        d.slice.setSelectedIndex(3);check(!d.rotate.isEnabled()&&!d.rotating());
        d.slice.setSelectedIndex(0);check(d.rotate.isEnabled());
        d.depth.setValue(6);
    }
    private static void doubleScale(Path dir){
        var image=new BufferedImage(d.root.getWidth()*2,d.root.getHeight()*2,BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();g.scale(2,2);d.root.printAll(g);g.dispose();
        try {check(ImageIO.write(image,"png",dir.resolve("Retina.png").toFile()));}
        catch(java.io.IOException failure){throw new AssertionError(failure);}
    }
    private static void csvCheck(Path out,Pair pair,int cell)throws Exception{
        LipidFile.compare(out,pair,cell);
        var lines=Files.readAllLines(out);check(lines.size()==LAST+2);
        var header=Arrays.asList(lines.getFirst().split(","));check(header.size()==57);
        check(header.contains("B_minus_A_solid_pp_remaining"));
        for(int k=0;k<=LAST;k++){
            var row=lines.get(k+1).split(",");
            check(row.length==header.size()&&Integer.parseInt(row[20])==k*SAMPLE);
            for(int i=21;i<row.length;i+=3)
                check(Double.parseDouble(row[i+1])-Double.parseDouble(row[i])==Double.parseDouble(row[i+2]));
            var frame=pair.b().frame(k);
            check(Double.parseDouble(row[header.indexOf("B_total_drawn_kg")])==frame.ledger().removedKg());
            check(Double.parseDouble(row[header.indexOf("B_peak_minus_cell_K")])==Field.GAP.read(frame.state(cell)));
        }
        try {LipidFile.compare(out,pair,cell);throw new AssertionError("Expected no-clobber");}
        catch(FileAlreadyExistsException expected){}
        Path pending=out.resolveSibling("Interrupted.csv");
        Thread.currentThread().interrupt();
        try{LipidFile.compare(pending,pair,cell);throw new AssertionError("Expected cancelled export");}
        catch(java.io.IOException|java.util.concurrent.CancellationException expected){check(!Files.exists(pending));}
        finally{Thread.interrupted();}
        try(var files=Files.list(out.getParent())){check(files.noneMatch(p->p.toString().endsWith(".part")));}
    }
    private static double channel(int n){
        double value=n/255.;
        return value<=.04045?value/12.92:Math.pow((value+.055)/1.055,2.4);
    }
    private static double luminance(Color colour){
        return .2126*channel(colour.getRed())+.7152*channel(colour.getGreen())+.0722*channel(colour.getBlue());
    }
    private static void resize(){
        var view=d.viewport();
        view.setSize(940,640);layout(view);layout(view);
        check(view.getVerticalScrollBar().isVisible()&&view.getHorizontalScrollBar().isVisible());
        check(d.root.getWidth()>=1130&&d.root.getHeight()>=750);
        view.setSize(1600,960);layout(view);layout(view);
        check(!view.getVerticalScrollBar().isVisible()&&!view.getHorizontalScrollBar().isVisible());
        check(d.root.getWidth()==1600&&d.root.getHeight()==960);
        view.setViewportView(null);
        for(int c=10;c<=35;c++){
            double text=luminance(Timeline.bathInk(c)),fill=luminance(palette((c-10)/25.));
            check((Math.max(text,fill)+.05)/(Math.min(text,fill)+.05)>=4.5);
        }
    }
    private static void bounded(){
        var history=new LipidEdits();var ref=example();
        history.reset(ref);
        for(int i=1;i<=100;i++)
            history.record(new LipidProject(ref.fixture(),ref.a(),new Programme(34,11,34,180,i%61)));
        int n=0;
        while(history.undoable()){history.step(false);n++;}
        check(n==64&&history.current().b().percent()==36);
        history.record(ref);check(!history.redoable());
    }
    public static void main(String[] args)throws Exception{
        Path out=Files.createDirectory(Path.of(args[0]));
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        bounded();
        try{
            SwingUtilities.invokeAndWait(()->{
                d=new LipidDesk(null);d.study.setSelectedIndex(LipidStudies.TIMING.ordinal());
                snapshot(out,"Studies",1130,750);d.agree.doClick(0);
            });
            waitIdle();
            var before=d.data();
            check(before.input().equals(LipidStudies.TIMING.project));
            var digest=LipidFile.digest(before.a());
            SwingUtilities.invokeAndWait(()->{
                check(d.record()==26&&d.field()==Field.REMOVED);
                resize();snapshot(out,"Timing",1360,860);
                faces();snapshot(out,"Orbit",1360,860);doubleScale(out);
                d.seek(0);
                check(!d.drawHere.isEnabled());
                d.next.doClick(0);check(d.record()==18);
                trigger(d.timeline,"DOWN");check(d.record()==24);
                trigger(d.timeline,"DOWN");check(d.record()==26);
                trigger(d.timeline,"UP");check(d.record()==24&&d.drawHere.isEnabled());
                trigger(d.timeline,"D");
                check(d.draftB().at()==240&&!d.save.isEnabled());
                trigger(d.root,"ctrl Z");check(d.draftB()==null&&d.save.isEnabled());
                trigger(d.root,"meta shift Z");check(d.draftB().at()==240);
                mouse(d.timeline,MouseEvent.MOUSE_PRESSED,d.timeline.x(240),86);
                mouse(d.timeline,MouseEvent.MOUSE_DRAGGED,d.timeline.x(150),86);
                mouse(d.timeline,MouseEvent.MOUSE_RELEASED,d.timeline.x(150),86);
                check(d.draftB().at()==150);
                d.middle.setSelectedItem("28");d.undo.doClick(0);
                check(d.draftB().middle()==11);
                d.first.setSelectedItem("32");check(!d.redo.isEnabled());
                d.undo.doClick(0);
                snapshot(out,"Draft",1130,750);
                check(before==d.data());
                trigger(d.root,"ctrl ENTER");check(d.busy()&&!d.undo.isEnabled());
            });
            waitIdle();
            var after=d.data();
            check(after.b().resumedAt()==140&&after.a().frame(60)==before.a().frame(60));
            check(LipidFile.digest(after.a()).equals(digest)&&before.b().programme().at()==260);
            var fresh=after.input().calculate(null,n->{});
            check(LipidFile.digest(fresh.b()).equals(LipidFile.digest(after.b())));
            csvCheck(out.resolve("Comparison.csv"),after,d.cell());
            LipidFile.save(out.resolve("Earlier.lipid"),after,d.record(),d.cell());
            var timing=out.resolve("Timing.lipid");
            LipidFile.save(timing,before,LipidStudies.TIMING.record,10);
            var damaged=out.resolve("Rejected.lipid");
            byte[] bytes=Files.readAllBytes(timing);bytes[bytes.length-1]^=1;
            Files.write(damaged,bytes,StandardOpenOption.CREATE_NEW);
            SwingUtilities.invokeAndWait(()->{
                d.undo.doClick(0);check(d.draftB().at()==240);
                d.redo.doClick(0);check(d.draftB()==null);
                d.restore(damaged);
            });
            waitIdle();
            SwingUtilities.invokeAndWait(()->{
                check(d.data()==after&&d.undo.isEnabled()&&d.notice().contains("checksum failed"));
                d.restore(timing);
            });
            waitIdle();
            check(d.data().input().equals(before.input())&&LipidFile.digest(d.data().a()).equals(digest));
            SwingUtilities.invokeAndWait(()->{
                check(!d.undo.isEnabled()&&!d.redo.isEnabled());d.dispose();
                d=new LipidDesk(null);d.study.setSelectedIndex(LipidStudies.MEMORY.ordinal());d.agree.doClick(0);
            });
            waitIdle();
            SwingUtilities.invokeAndWait(()->{
                check(d.field()==Field.GAP&&d.record()==36&&d.data().input().equals(LipidStudies.MEMORY.project));
                d.slice.setSelectedIndex(2);d.depth.setValue(9);
                snapshot(out,"Memory",1270,810);
            });
            LipidFile.save(out.resolve("Memory.lipid"),d.data(),d.record(),d.cell());
            for(var study:List.of(before,after,d.data())){
                var a=study.a();var b=study.b();
                System.out.printf(java.util.Locale.ROOT,"Bath and draw %s / %s. At 360 s, withdrawn A %.9f g B %.9f g. Cell means %.6f / %.6f C.%n",
                        a.programme(),b.programme(),a.frame(36).ledger().removedKg()*1000,b.frame(36).ledger().removedKg()*1000,
                        a.frame(36).ledger().meanC(),b.frame(36).ledger().meanC());
            }
            System.out.println("PASS guided studies, viewport resizing, 26 label contrasts, interrupted CSV, rotated picks and side colours, changed draw, bounded undo/redo, CSV, bad import retention, branch vs fresh, verified reopen.");
        }finally{
            SwingUtilities.invokeAndWait(()->{if(d!=null)d.dispose();});
        }
    }
}
