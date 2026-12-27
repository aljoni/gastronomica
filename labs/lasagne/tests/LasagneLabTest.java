package org.gastronomica.lab.layers;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;

import static org.gastronomica.lab.layers.Fields.*;

public final class LasagneLabTest {
    private static void check(boolean value,String failure) {
        if (!value) throw new AssertionError(failure);
    }

    private static Study solver(Solver solver,Path tmp) throws Exception {
        var values=solver.defaults();
        check(values.size()==18,"Missing CLI inputs");
        values.put("oven",165.5);values.put("bake",30.);values.put("rest",20.);
        Path run=tmp.resolve("New study & spaces");
        Study data=solver.simulate(run,values,null);
        check(data.main().frames()==6 && data.config().equals(values),"Edited settings");
        try {
            solver.simulate(run,values,null);
            throw new AssertionError("Accepted existing destination");
        } catch (FileAlreadyExistsException expected) { /* Correct. */ }
        var replay=solver.simulate(tmp.resolve("Replay"),null,run);
        check(Files.mismatch(run.resolve("SHA256SUMS"),replay.directory().resolve("SHA256SUMS"))==-1,
            "SHA256SUMS differ after replay");
        Files.writeString(run.resolve("config.txt"),"unexpected=0\n",StandardOpenOption.APPEND);
        expectInvalid(run);
        System.out.println("CLI defaults, edited run, fresh destination guard, byte replay and checksum failure checked.");
        return replay;
    }

    private static void expectInvalid(Path path) {
        try {
            Study.read(path);
            throw new AssertionError("Accepted invalid study");
        } catch (IOException expected) { /* Correct. */ }
    }

    private static void layout(Container p) {
        p.doLayout();
        for (var c:p.getComponents()) if (c instanceof Container child) layout(child);
    }
    private static void paint(LasagneLab panel,Path destination,String name) throws IOException {
        layout(panel);
        var image=new BufferedImage(panel.getWidth(),panel.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();panel.printAll(g);g.dispose();
        if (destination!=null) ImageIO.write(image,"png",destination.resolve(name+".png").toFile());
    }
    private static void controls(LasagneLab p,Path capture) throws IOException {
        Inspector i=p.inspector;
        Study data=i.study;
        check(data!=null && i.page==View.LAYERS && i.seconds(i.frame)==data.config().get("bake"),
            "Wrong opening observation");
        check(i.getWidth()>0 && i.getHeight()>0,"Empty chart area");
        check(i.action(i.frame).equals("oven exit"),"Exit marker");
        paint(p,capture,"layers");
        var b=i.batch();
        for (int row=0;row<b.frames();row++) {
            for (int c=0;c<b.size();c++) {
                double middle=(b.get(row,c,"loMm")+b.get(row,c,"hiMm"))/2;
                check(b.probe(row,middle)==c,"Height probe");
            }
            check(b.probe(row,b.maxHeight()+1)==-1,"Probe outside food");
        }
        i.pick(new Point(82,68+i.getHeight()/5));check(i.frame==0,"Click-to-seek");
        p.next.doClick(0);check(i.frame==1,"Next frame");
        p.previous.doClick(0);check(i.frame==0,"Previous frame");
        int c=i.cell;
        p.seek(i.last());check(i.cell==c,"Lost material identity");
        p.stepCell(Integer.MIN_VALUE);check(i.cell==0,"Lower bound");
        p.stepCell(i.batch().size());check(i.cell==b.size()-1,"Upper bound");
        p.reference.doClick(0);check(i.batch()==data.reference(),"Comparison");
        p.primary.doClick(0);check(i.batch()==data.main(),"Primary");
        p.play.doClick(0);p.advance(System.nanoTime()+1_000_000_000L);p.pause();
        check(i.frame>0,"Playback did not advance");
        p.seek(i.last());
        p.metric(Field.WATER);paint(p,capture,"moisture");
        p.transfer.doClick(0);
        check(i.assembly,"Missing transfer readout");
        int firstSheet=0;
        while (!b.cells().text(firstSheet,"kind").equals("pasta")) firstSheet++;
        p.stepCell(firstSheet-i.cell);
        check(i.cell==firstSheet,"Sheet selection");
        paint(p,capture,"transfer");
        p.transfer.doClick(0);
        int count=0;
        for (var v:View.values()) {
            p.tabs[v.ordinal()].doClick(0);
            check(i.page==v,"Missing view");
            if (v!=View.LAYERS) paint(p,capture,v.name().toLowerCase(java.util.Locale.ROOT));
            for (var f:v.fields) {
                p.metric(f);
                paint(p,null,null);
                count++;
            }
            p.timeline.setValue(0);
            check(i.frame==0,"Timeline");
            paint(p,null,null);
        }
        check(!Double.isFinite(Field.VISC.value(data.white(),0)),"Missing viscosity shown as zero");
        check(!Double.isFinite(Field.THICK.value(data.pasta(),0)),"Missing geometry shown as zero");
        check(Field.THICK.value(data.pasta(),data.pasta().size()-1)>0,"Terminal ribbon");
        for (Study.Table sauce:new Study.Table[]{data.ragu(),data.white()}) {
            for (int r=0;r<sauce.size();r++) {
                double g=Field.MASS.value(sauce,r)+Field.EVAP.value(sauce,r);
                check(Math.abs(g-1000*sauce.get(r,"inputKg"))<1e-7,"Displayed mass or evaporation unit");
                check(Field.LIQUID.value(sauce,r)==1000*sauce.get(r,"liquidFatKg"),"Displayed fat unit");
            }
        }
        System.out.printf("Checked %d selectable fields, %d frames × %d cells per oven, playback and probes.%n",
            count,b.frames(),b.size());
    }
    public static void main(String[] args) throws Exception {
        Solver solver=Solver.from(args[0]);
        if (args[1].equals("--smoke")) {
            if (args.length>3) throw new IllegalArgumentException("Use --bundled --smoke [RECORDING]");
            Path tmp=Files.createTempDirectory("gastronomica-layers-");
            try {
                Study study=solver(solver,tmp);
                if (args.length==3) {
                    study=Study.read(Path.of(args[2]));
                    check(study.checked(),"Missing study manifest");
                    Study replay=solver.simulate(tmp.resolve("External replay"),null,study.directory());
                    check(Files.mismatch(study.directory().resolve("SHA256SUMS"),
                        replay.directory().resolve("SHA256SUMS"))==-1,"External replay mismatch");
                    System.out.println("Verified SHA-256 and CLI replay of supplied recording.");
                }
                inspect(solver,study,false,tmp,null);
            } finally {
                try (var paths=Files.walk(tmp)) {
                    for (Path path:paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
                }
            }
            return;
        }
        Study study=Study.read(Path.of(args[1]));
        boolean live=args[2].equals("window");
        Path tmp=Path.of(args[args.length-1]);
        Path capture=args.length==6?Files.createDirectory(Path.of(args[4])):null;
        if (args[3].equals("cli")) solver(solver,tmp);
        inspect(solver,study,live,tmp,capture);
    }

    private static void inspect(Solver solver,Study study,boolean live,Path tmp,Path capture) throws Exception {
        var bad=tmp.resolve("bad");
        Files.createDirectory(bad);
        Files.writeString(bad.resolve("config.txt"),"bake=NaN\nrest=0\noven=180\n");
        expectInvalid(bad);
        var panel=new LasagneLab[1];
        var window=new JFrame[1];
        try {
            SwingUtilities.invokeAndWait(()->{
                var p=new LasagneLab(solver);panel[0]=p;
                check(p.open.isEnabled() && p.configure.isEnabled()==solver.ready() && !p.replay.isEnabled(),
                    "Initial controls");
                p.bind(study,"Recording");
                check(p.replay.isEnabled()==(solver.ready() && study.checked()),"Replay guard");
                if (live) window[0]=p.window();
                else {p.setSize(1320,840);layout(p);}
            });
            if (live) Thread.sleep(1200);
            SwingUtilities.invokeAndWait(()->{
                if(live) check(window[0].isShowing(),"Window hidden");
                try {controls(panel[0],capture);}
                catch (IOException e) {throw new AssertionError(e);}
            });
        } finally {
            SwingUtilities.invokeAndWait(()->{
                if (panel[0]!=null) panel[0].pause();
                if (window[0]!=null) window[0].dispatchEvent(new WindowEvent(window[0],WindowEvent.WINDOW_CLOSING));
            });
        }
        if (live) check(!window[0].isDisplayable(),"Window failed to dispose");
        System.out.println(live?"Live window opened and closed.":"Off-screen panel check only.");
    }
}
