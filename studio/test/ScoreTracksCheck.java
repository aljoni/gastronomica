package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import static java.awt.event.MouseEvent.*;

/** Headless interaction checks on the same Swing component installed in Arrangement. */
public final class ScoreTracksCheck implements ScoreTracks.Listener {
    private final ScoreTracks tracks=new ScoreTracks(this);
    private JComponent surface;
    private String last="";
    private final Path out;
    private Score score;
    private ScoreRun a,b;
    private ScoreTracksCheck(Path dest, Score s,ScoreRun a,ScoreRun b){
        out=dest;score=s;this.a=a;this.b=b;
    }
    public void seek(double second){last="seek "+second;tracks.position(second);}
    public void select(int id){last="select "+id;tracks.update(score,a,b,id);}
    public void move(int id,int second){last="move "+id+" "+second;}
    public void action(String name,int id,int second){last=name+" "+id+" "+second;}
    public void range(int start,int end,boolean enabled){
        last="range "+start+" "+end+" "+enabled;tracks.range(start,end,enabled);
    }
    private void check(String expected){
        if(!expected.equals(last))throw new AssertionError(expected+" != "+last);
        System.out.println("OK "+last);last="";
    }
    private void layout(Container c){
        c.doLayout();
        for(Component child:c.getComponents())if(child instanceof Container v){
            if(child instanceof JComponent j&&j.getAccessibleContext()!=null
                &&"Arrangement tracks in simulated seconds".equals(j.getAccessibleContext().getAccessibleName()))surface=j;
            layout(v);
        }
    }
    private void image(String name,int width,int height)throws Exception{
        tracks.setSize(width,height);layout(tracks);
        var buf=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
        var g=buf.createGraphics();tracks.printAll(g);g.dispose();
        ImageIO.write(buf,"png",out.resolve(name+".png").toFile());
    }
    private void mouse(int event,int x,int y,int mask){
        surface.dispatchEvent(new MouseEvent(surface,event,1,mask,x,y,1,false,event==MOUSE_DRAGGED?NOBUTTON:BUTTON1));
    }
    private void press(int x,int y){
        mouse(MOUSE_PRESSED,x,y,BUTTON1_DOWN_MASK);mouse(MOUSE_RELEASED,x,y,0);
    }
    private void gesture(int x,int end,int y,int mod){
        mouse(MOUSE_PRESSED,x,y,mod|BUTTON1_DOWN_MASK);
        mouse(MOUSE_DRAGGED,end,y,mod|BUTTON1_DOWN_MASK);
        mouse(MOUSE_RELEASED,end,y,mod);
    }
    private void key(String name){
        var binding=surface.getInputMap().get(KeyStroke.getKeyStroke(name));
        if(!name.equals(binding))throw new AssertionError("Missing keyboard binding "+name);
        var a=surface.getActionMap().get(name);
        if(a==null)throw new AssertionError("Missing keyboard control "+name);
        a.actionPerformed(new ActionEvent(surface,0,name));
    }
    private void run()throws Exception{
        tracks.update(score,a,b,-1);
        tracks.range(0,100,false);
        tracks.position(51.6);
        image("Wide",1280,525);image("Laptop",950,344);
        int p=215;
        double u=(surface.getWidth()-2*16-199)/100.;
        press(p+(int)Math.round(u*51),16);check("seek 51.0");
        var cream=score.lane("pour").getFirst();
        int x=p+(int)Math.round(u*cream.second());
        press(x,45);check("select "+cream.id());
        gesture(x,p+(int)Math.round(u*54),45,0);check("move "+cream.id()+" 54");
        mouse(MOUSE_PRESSED,x,45,BUTTON1_DOWN_MASK);
        mouse(MOUSE_RELEASED,p+(int)Math.round(u*51),45,0);
        check("move "+cream.id()+" 51");
        key("shift LEFT");check("move "+cream.id()+" "+(cream.second()-1));
        gesture(p+(int)Math.round(u*48),p+(int)Math.round(u*66),14,SHIFT_DOWN_MASK);check("range 48 66 true");
        if(!score.lane("pour").getFirst().equals(cream))throw new AssertionError("Preview mutated the score");
        key("EQUALS");key("EQUALS");image("Zoom",950,405);key("0");
        press(180,44);check("add -1 51");

        // Independent commands with one timestamp remain individually selectable.
        int first=score.lane("add").getFirst().id();
        int second=score.nextId();
        score=score.put(new Score.Cue(second,0,"add",List.of("Pan","water","10","20"),false,false));
        tracks.update(score,a,b,-1);press(p,45);check("select "+first);
        press(p,45);check("select "+second);image("Coincident",950,394);
        score=score.remove(second);
        int baseId=score.nextId();
        score=score.put(new Score.Cue(baseId,11,"view",List.of("Temperature","0","0","0","1","2","Flow","-","0","0","true"),true,false));
        score=score.put(new Score.Cue(baseId+1,11,"view",List.of("Moisture","1","0","0","1","2","Flow","-","0","0","true"),true,false));
        tracks.update(score,a,b,-1);image("View",950,420);
        int viewX=p+(int)Math.round(u*11);
        press(viewX,169);check("select "+baseId);press(viewX,169);check("select "+(baseId+1));
        image("Shifted",950,420);
        var event=new MouseEvent(surface,MOUSE_MOVED,1,0,p+(int)Math.round(u*51),207,0,false,NOBUTTON);
        String tip=surface.getToolTipText(event);
        if(!tip.contains("51 s")||!tip.contains("Computed samples")||!tip.contains("Δ"))throw new AssertionError(tip);
        tracks.update(score,null,b,-1);image("Pending",950,394);
        if(surface.getToolTipText(event).contains("Computed samples"))throw new AssertionError("Stale plot");
        score=new Score(0,false,List.of());tracks.update(score,null,null,-1);
        image("Instant",710,213);
        score=new Score(86400,false,List.of());tracks.update(score,null,null,-1);
        image("Long",712,260);
        System.out.println("PASS clock seek, selection, drag, nudge, loop, zoom, duplicate timestamp access and nonmutation");
    }
    public static void main(String[] args)throws Exception{
        var out=Files.createDirectory(Path.of(args[0]));
        var project=DcwDemo.build(Session.replay(Path.of("studio/examples/Cream.tsv")));
        var b=ScoreRun.compute(project.b(),null);
        var demo=project.a();
        var base=new Score(demo.duration(),demo.fine(),demo.cues().stream().filter(c->!c.op().equals("view")).toList());
        var a=ScoreRun.compute(base,b);
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeAndWait(()->{
            try{new ScoreTracksCheck(out,base,a,b).run();}
            catch(Exception e){throw new IllegalStateException(e);}
        });
    }
}
