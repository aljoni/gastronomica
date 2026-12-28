package org.gastronomica.studio;

import javax.swing.*;
import javax.swing.event.DocumentListener;
import javax.swing.event.DocumentEvent;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.gastronomica.studio.Look.*;

/** Arrangement export owns an isolated camera buffer and a verified score.
 * Keep the document and quit guard until the worker's staging area is closed. */
final class RenderDialog extends JDialog {
    private static final AtomicBoolean active=new AtomicBoolean();
    static boolean busy(){return active.get();}
    static void show(JFrame owner,ShowClock clock,ScoreRun run,int rangeStart,int rangeEnd,boolean clean){
        if(busy())return;
        new RenderDialog(owner,clock,run,rangeStart,rangeEnd,clean).setVisible(true);
    }
    private final ShowClock clock;
    private final ScoreRun run;
    private final double in,out;
    private final boolean video=CineExport.available();
    private final AtomicBoolean cancel=new AtomicBoolean();
    private volatile Thread worker;
    private boolean writing;
    final JComboBox<String> format=choice(video?List.of("MP4   ·   H.264","PNG   ·   sequence"):List.of("PNG   ·   sequence"));
    final JComboBox<String> size=choice(List.of("1920 × 1080   ·   HD","3840 × 2160   ·   UHD","1280 × 720   ·   draft"));
    final JComboBox<String> fps=choice(List.of("24","25","30","50","60"));
    final JComboBox<String> tier=choice(NativeView.READY?
            List.of("Metal   ·   Light","Metal   ·   Standard","Metal   ·   Fine","Software   ·   CPU"):List.of("Software   ·   CPU"));
    final JComboBox<String> overlays=choice(List.of("Follow camera keys","Clean   ·   no overlays"));
    final JTextField from=input("","First presentation second, included"),to=input("","End presentation second, excluded");
    final Btn start=new Btn("Export…","Choose a new MP4 or folder. Existing paths are never replaced.").primary();
    final Btn close=new Btn("Close","Close or cancel the current render");
    final Btn selection=new Btn("Selection","Use the selected experiment range mapped to presentation time");
    final Btn whole=new Btn("Entire score","Use the full presentation");
    private final JLabel frames=label("",14,INK,true),note=label("",12,SUB,false);
    private final JProgressBar bar=new JProgressBar();
    private final JComponent[] controls={format,size,fps,tier,overlays,from,to,selection,whole,start};
    private record Job(int w,int h,int fps,double from,double to,boolean movie,int tier,boolean clean,int count){}
    RenderDialog(JFrame owner,ShowClock clock,ScoreRun run,int rangeStart,int rangeEnd,boolean clean){
        super(owner,"Render arrangement",true);
        this.clock=clock;this.run=run;
        in=clock.show(rangeStart);
        out=rangeEnd==clock.duration?clock.length:clock.show(rangeEnd);
        fps.setSelectedItem("60");tier.setSelectedIndex(NativeView.READY?1:0);overlays.setSelectedIndex(clean?1:0);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){dismiss();}});
        getRootPane().registerKeyboardAction(e->dismiss(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        var body=new Column();
        body.put(tag("ARRANGEMENT     /     A     /     OFFLINE RENDER"),19,8);
        var title=label("Render camera track",24,INK,true);title.setFont(display(26));body.put(title,36,2);
        body.put(label("The camera track renders A. Manual view changes require a camera key.",12,SUB,false),18,16);
        body.put(pair(tag("FORMAT"),tag("FRAME SIZE   /   16∶9")),17,4);
        body.put(pair(format,size),32,11);
        body.put(pair(tag("FRAMES PER SECOND"),tag("RENDER QUALITY")),17,4);
        body.put(pair(fps,tier),32,11);
        body.put(pair(tag("OVERLAYS"),tag("PRESENTATION RANGE")),17,4);
        body.put(pair(overlays,pair(selection,whole)),32,14);
        body.put(pair(tag("IN   /   SECONDS"),tag("OUT   /   EXCLUSIVE")),17,4);
        body.put(pair(from,to),32,8);
        body.put(frames,22,2);
        body.put(label(video?"Silent output. New destinations only. MP4 uses local FFmpeg.":"PNG output only. MP4 needs a local FFmpeg with libx264.",12,SUB,false),18,9);
        bar.setBorderPainted(false);bar.setBackground(GRID);bar.setForeground(COOL);bar.setValue(0);
        body.put(bar,8,8);body.put(note,22,11);
        body.put(pair(close,start),36,0);
        setContentPane(body);body.setPreferredSize(new Dimension(556,525));
        pack();setResizable(false);setLocationRelativeTo(owner);
        start.addActionListener(e->choose());
        close.addActionListener(e->dismiss());
        whole.addActionListener(e->range(0,clock.length));
        selection.addActionListener(e->range(in,out));
        var listener=new DocumentListener(){
            public void changedUpdate(DocumentEvent e){summary();}
            public void insertUpdate(DocumentEvent e){summary();}
            public void removeUpdate(DocumentEvent e){summary();}
        };
        from.getDocument().addDocumentListener(listener);to.getDocument().addDocumentListener(listener);
        for(var menu:List.of(format,size,fps,tier,overlays))menu.addActionListener(e->summary());
        selection.setEnabled(out>in);
        if(out>in)range(in,out);else range(0,clock.length);
    }
    private void range(double a,double b){
        from.setText(Double.toString(a));to.setText(Double.toString(b));summary();
    }
    private Job job(){
        int width=switch(size.getSelectedIndex()){case 0->1920;case 1->3840;default->1280;};
        int rate=Integer.parseInt((String)fps.getSelectedItem());
        double a=Double.parseDouble(from.getText()),b=Double.parseDouble(to.getText());
        if(!(a>=0&&a<b&&b<=clock.length))
            throw new IllegalArgumentException("Enter an increasing range inside the presentation.");
        return new Job(width,width*9/16,rate,a,b,video&&format.getSelectedIndex()==0,
                CineView.tier(tier.getSelectedIndex()),overlays.getSelectedIndex()==1,CineExport.frames(a,b,rate));
    }
    private void message(String text,Color color){
        note.setToolTipText(text);note.setForeground(color);
        note.setText(fitLabel(text));
    }
    private String fitLabel(String text){
        var fm=note.getFontMetrics(note.getFont());
        if(fm.stringWidth(text)<=505)return text;
        while(text.length()>0&&fm.stringWidth(text)>490)text=text.substring(0,text.length()-1);
        return text+"…";
    }
    private void summary(){
        if(writing)return;
        start.setEnabled(false);bar.setValue(0);
        try{
            var p=job();
            frames.setText(fmt("%,d frames    ·    %.3f s output    ·    %.3f s presentation",p.count,p.count/(double)p.fps,clock.length));
            start.setEnabled(true);
            message(p.movie?"Ready to write a new .mp4 file.":"Choose a new folder name. The sequence starts at frame 0.",SUB);
        }catch(IllegalArgumentException bad){
            frames.setText(fmt("Enter a range within 0–%.6f presentation seconds.",clock.length));
            message("Check both times. Use a decimal point for sub-second trims.",WARN);
        }
    }
    private void dismiss(){
        if(!writing){dispose();return;}
        cancel.set(true);
        close.setEnabled(false);
        message("Cancelling and removing incomplete output…",WARM);
        var thread=worker;
        if(thread!=null)thread.interrupt();
    }
    private void choose(){
        if(writing||!start.isEnabled())return;
        boolean movie=job().movie;
        var d=new FileDialog(this,movie?"New MP4 file":"Name a new folder for PNG frames",FileDialog.SAVE);
        d.setFile(movie?"Arrangement.mp4":"Arrangement frames");
        d.setVisible(true);
        String name=d.getFile(),dir=d.getDirectory();d.dispose();
        if(name==null||dir==null)return;
        if(movie&&!name.toLowerCase(java.util.Locale.ROOT).endsWith(".mp4"))name+=".mp4";
        render(Path.of(dir,name));
    }
    void render(Path target){
        if(writing)return;
        if(Files.exists(target,LinkOption.NOFOLLOW_LINKS)){message("That destination exists. Choose a new name.",WARN);return;}
        var p=job();
        if(!active.compareAndSet(false,true)){message("A render is already running.",WARN);return;}
        writing=true;cancel.set(false);
        for(var item:controls)item.setEnabled(false);
        close.setText("Cancel render");bar.setMaximum(p.count);bar.setValue(0);
        message("Preparing frame 1…",WARM);
        new SwingWorker<Void,Integer>(){
            @Override protected Void doInBackground()throws Exception{
                worker=Thread.currentThread();
                try{
                    var render=new Director.Frames(clock,run,p.w,p.h,p.tier,p.clean);
                    CineExport.write(target,p.w,p.h,p.fps,p.from,p.to,p.movie,render,this::publish,cancel::get);
                }finally{worker=null;}
                return null;
            }
            @Override protected void process(List<Integer> values){
                if(!writing||cancel.get())return;
                int n=values.getLast();bar.setValue(n);
                message(n==p.count?"Closing output…":fmt("Rendering frame %,d of %,d",n,p.count),WARM);
            }
            @Override protected void done(){
                writing=false;active.set(false);
                for(var item:controls)item.setEnabled(true);
                close.setEnabled(true);close.setText("Close");selection.setEnabled(out>in);
                try{
                    get();bar.setValue(p.count);
                    message("Saved "+target,COOL);
                }catch(Exception problem){
                    bar.setValue(0);
                    Throwable e=problem instanceof ExecutionException?problem.getCause():problem;
                    if(cancel.get()&&(e instanceof CancellationException||e instanceof InterruptedException))
                        message("Cancelled. No completed output was written.",SUB);
                    else message("Export stopped. "+(e.getMessage()==null?e.toString():e.getMessage()),WARN);
                }
            }
        }.execute();
    }
}
