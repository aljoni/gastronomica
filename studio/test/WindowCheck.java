package org.gastronomica.studio;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.nio.file.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;

/** Launch the actual frame on a graphical desktop. Everything goes in a fresh directory. */
public final class WindowCheck {
    private static Studio app;
    private static Path out;
    private static void require(boolean valid,String description) {
        if(!valid)throw new AssertionError(description);
    }
    private static void capture(String title) throws Exception {
        var p=app.frame.getRootPane();
        var b=new BufferedImage(p.getWidth(),p.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=b.createGraphics();p.printAll(g);g.dispose();
        ImageIO.write(b,"png",out.resolve(title+".png").toFile());
    }
    private static void start(){
        app=new Studio();app.show();click(app.lens.grid);
        require(app.frame.isShowing(),"visible");
    }
    private static void click(AbstractButton b){
        require(b.isShowing()&&b.isEnabled()&&b.getHeight()>8,"unavailable "+b.getText());b.doClick(0);
    }
    private static void run(String mode) throws Exception {
        start();
        if(mode.equals("resume")){
            app.open(out.resolve("test.gstudio"));
            require(app.session.seconds()==50 && !app.running,"restored clock");
            click(app.lens.grid);click(app.stations[3]);app.destination.setSelectedIndex(0);click(app.move);
            require(app.session.at(3)==null,"pan unloaded");
            double t=app.session.at(0).temperatureC();click(app.step10);
            require(app.session.at(0).temperatureC()<t,"cooling");
            app.save(out.resolve("rest.gstudio"));app.verify();capture("Resumed");
            require(Session.load(out.resolve("test.gstudio")).seconds()==50,"branch preserved");
            System.out.println("PASS fresh launch, restore, transfer, rest, branch and replay");return;
        }
        require(app.session.seconds()==0&&app.session.account().storedKg()==0,"empty");
        capture("Empty");
        click(app.add);click(app.move);require(app.session.at(3)!=null,"arrival");
        app.pan.setText("160");click(app.panApply);click(app.stir);
        click(app.stations[2]);app.ingredients.setSelectedIndex(Session.INGREDIENTS.indexOf("water"));click(app.add);
        app.ingredients.setSelectedIndex(Session.INGREDIENTS.indexOf("flour"));app.grams.setText("25");click(app.add);
        app.destination.setSelectedIndex(4);click(app.split);
        app.oven.setText("180");click(app.ovenApply);click(app.stations[2]);click(app.stir);
        for(int i=0;i<5;i++)click(app.step10);
        click(app.stations[3]);var s=app.session;
        require(s.seconds()==50&&s.at(2).temperatureC()<s.at(4).temperatureC()&&s.at(3).temperatureC()>45,"concurrent physics");
        require(s.stirring(2)&&!s.stirring(4)&&s.at(4).massKg()<0.0625,"independent controls");
        app.verify();app.save(out.resolve("test.gstudio"));s.export(out.resolve("test.tsv"));
        capture("Active");
        app.ingredients.setSelectedIndex(Session.INGREDIENTS.indexOf("oil"));click(app.add);
        require(app.alert.getForeground().equals(Look.WARN),"rejected lipid blend");
        s.save(out.resolve("after.gstudio"));require(Files.mismatch(out.resolve("test.gstudio"),out.resolve("after.gstudio"))==-1,"transaction");
        app.open(out.resolve("test.tsv"));app.verify();
        require(app.session.seconds()==50 && app.saved==null,"export replay");
        System.out.println("PASS empty, admission, combination, transfer, stir, division, concurrent heat, pause, inspect, save, refusal and TSV replay");
        app.frame.setSize(1100,780);app.frame.validate();capture("Compact");
        app.speedPicker.setSelectedIndex(2);click(app.play);require(app.running,"run");
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=2)throw new IllegalArgumentException("create or resume, then path");
        out=Path.of(args[1]);if(args[0].equals("create"))Files.createDirectory(out);
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        try{
            SwingUtilities.invokeAndWait(()->{try{run(args[0]);}catch(Exception e){throw new IllegalStateException(e);}});
            if(args[0].equals("create")){
                Thread.sleep(550);
                SwingUtilities.invokeAndWait(()->{
                    click(app.play);require(!app.running&&app.session.seconds()>50,"autonomous clock");
                    app.verify();System.out.println("PASS clock 12x, pause, tick "+app.session.seconds());
                });
            }
        }finally{SwingUtilities.invokeAndWait(()->{if(app!=null)app.shutdown();});}
    }
}
