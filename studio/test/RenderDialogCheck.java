package org.gastronomica.studio;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Runs the actual render sheet and worker without a file chooser or global input. */
public final class RenderDialogCheck {
    private static RenderDialog ui;
    private static void waitForWorker()throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(60);
        while(RenderDialog.busy()){
            if(System.nanoTime()>deadline)throw new AssertionError("Render stalled");
            Thread.sleep(10);
        }
        SwingUtilities.invokeAndWait(()->{if(!ui.close.isEnabled())throw new AssertionError("Close not restored");});
    }
    private static void shot(Path f)throws Exception{
        var root=ui.getRootPane();
        var image=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();root.printAll(g);g.dispose();
        ImageIO.write(image,"png",f.toFile());
    }
    public static void main(String[] args)throws Exception{
        var dest=Files.createDirectory(Path.of(args[0]));
        var session=Session.replay(Path.of(args[1]));
        var score=DcwDemo.build(session).a();
        var run=ScoreRun.compute(score,null);
        var check=run.at(run.duration()).reference();
        var clock=new ShowClock(score);
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        try{
            var test=dest.resolve("Trim.mp4");
            SwingUtilities.invokeAndWait(()->{
                ui=new RenderDialog(null,clock,run,51,56,false);
                if(Double.parseDouble(ui.from.getText())!=clock.show(51)||
                   Double.parseDouble(ui.to.getText())!=clock.show(56))
                    throw new AssertionError("Selection mapping");
                try{shot(dest.resolve("Render.png"));}catch(Exception e){throw new AssertionError(e);}
                ui.whole.doClick(0);
                if(Double.parseDouble(ui.to.getText())!=clock.length)throw new AssertionError("Whole range");
                ui.from.setText("-1");
                if(ui.start.isEnabled())throw new AssertionError("Negative start accepted");
                ui.selection.doClick(0);
                ui.to.setText(Double.toString(clock.show(51)+.25));
                if(!ui.start.isEnabled())throw new AssertionError("Invalid short trim");
                ui.size.setSelectedIndex(2);ui.fps.setSelectedItem("24");
                ui.render(test);
                if(!RenderDialog.busy()||ui.start.isEnabled())throw new AssertionError("Missing guard");
            });
            waitForWorker();
            if(Files.size(test)<100)throw new AssertionError("Missing movie");
            var cancel=dest.resolve("cancelled");
            SwingUtilities.invokeAndWait(()->{
                ui.format.setSelectedIndex(1);
                ui.whole.doClick(0);
                ui.render(cancel);
                ui.close.doClick(0);
            });
            waitForWorker();
            if(Files.exists(cancel))throw new AssertionError("Published cancelled job");
            var still=dest.resolve("Frames");
            SwingUtilities.invokeAndWait(()->{
                ui.selection.doClick(0);ui.overlays.setSelectedIndex(1);
                ui.to.setText(Double.toString(clock.show(51)+.25));
                ui.render(still);
            });
            waitForWorker();
            try(var entries=Files.list(still)){
                if(entries.count()!=6)throw new AssertionError("Frame count");
            }
            if(Files.mismatch(still.resolve("frame-00000000.png"),still.resolve("frame-00000005.png"))==-1)
                throw new AssertionError("Static camera during hold");
            if(clock.physical(clock.show(51)+.25)!=51)throw new AssertionError("Physical drift");
            check.check(run.at(run.duration()));
            System.out.println("PASS modal controls, trim mapping, guard, cancellation, 6 PNG and 6 MP4 inputs, moving camera on frozen food, exact final state");
        }finally{SwingUtilities.invokeAndWait(()->{if(ui!=null)ui.dispose();});}
    }
}
