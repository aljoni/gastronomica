package org.gastronomica.research.desktop;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.*;

public final class DeskCheck {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void save(LipidDesk d,int w,int h,Path path)throws Exception{
        d.root.setSize(w,h);
        layout(d.root);
        BufferedImage target=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        var g=target.createGraphics();d.root.printAll(g);g.dispose();
        try(var out=Files.newOutputStream(path,StandardOpenOption.CREATE_NEW)){
            ImageIO.write(target,"png",out);
        }
    }
    static void layout(Container c){
        c.doLayout();
        for(var v:c.getComponents())if(v instanceof Container child)layout(child);
    }
    public static void main(String[] args)throws Exception{
        var out=Path.of(args[0]);Files.createDirectory(out);
        var lines=Files.readAllLines(Path.of(args[1],"histories.csv"));
        var sample=LipidDesk.compute("marbled");
        for(var id:org.gastronomica.research.Joint.CASES){
            var history=id.equals("marbled")?sample:LipidDesk.compute(id);
            int n=0;
            for(var line:lines)if(line.startsWith(id+",")){
                var f=line.split(",");
                var a=history.samples()[n++].totals();
                double[] values={a.timeS(),a.plateC(),a.centerC(),a.meanC(),a.solidKg()*1000,a.trappedKg()*1000,
                        a.mobileKg()*1000,a.waterKg()*1000,a.fixedKg()*1000,a.oilOutKg()*1000,
                        a.waterOutKg()*1000,a.oilJ(),a.waterJ(),a.specimenJ(),a.externalJ(),a.dissipatedJ(),
                        a.energyResidualJ(),a.oilResidualKg(),a.waterResidualKg(),a.mechanicalResidualJ()};
                check(f.length==values.length+1);
                for(int j=0;j<values.length;j++)check(Double.parseDouble(f[j+1])==values[j]);
            }
            check(n==181);
            System.out.println(id+" matches 181 headless states");
        }
        SwingUtilities.invokeAndWait(()->{
            try{
                var d=new LipidDesk();d.ready(sample);
                var before=sample.samples()[180].totals();
                save(d,1160,740,out.resolve("mid.png"));
                d.play.doClick(0);check(d.timer.isRunning());d.tick();d.play.doClick(0);
                check(!d.timer.isRunning()&&d.time.getValue()==91);
                d.rewind.doClick(0);check(d.time.getValue()==0);
                d.mesh.doClick(0);check(!d.grid);
                d.cut.setValue(4);d.field.setSelectedIndex(4);d.time.setValue(180);
                d.plot.dispatchEvent(new MouseEvent(d.plot,MouseEvent.MOUSE_PRESSED,0,0,d.plot.left+5,d.plot.bottom-5,1,false));
                check(d.x==0 && d.z==0);
                save(d,978,641,out.resolve("origin.png"));
                d.plot.dispatchEvent(new MouseEvent(d.plot,MouseEvent.MOUSE_PRESSED,0,0,d.plot.left+d.plot.width,d.plot.trace+15,1,false));
                check(d.time.getValue()==180);
                for(int i=0;i<7;i++)d.field.setSelectedIndex(i);
                check(before.equals(d.history.samples()[180].totals()));
                System.out.println("PASS play/pause, restart, mesh, x/y/z, chart seek and presentation independence");
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
}
