package org.gastronomica.research;

import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.LinkedHashMap;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import static org.gastronomica.research.FilmProject.*;
import javax.swing.*;
import static org.gastronomica.research.HobView.*;

/** Entry points shared by the installed editor and the offline exporter. */
public final class PanDirector {
    private PanDirector() {}
    private static final java.util.concurrent.atomic.AtomicInteger running=new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.Set<DirectorEditor> editors=new java.util.LinkedHashSet<>();
    public static boolean busy(){return running.get()>0;}
    /** Call on the event thread before closing the owning workspace or quitting Studio. */
    public static boolean canClose(){
        if(busy())return false;
        for(var editor:List.copyOf(editors))if(!editor.discard())return false;
        return true;
    }
    /** SwingWorker.cancel(true) can call done() before I/O actually stops. Hold the
     * close guard until the operation returns and its completion has reached the EDT. */
    abstract static class Operation<T> extends SwingWorker<T,String>{
        private volatile boolean stopping;
        private Thread worker;
        final void start(){
            Hob.need(running.compareAndSet(0,1),"Finish or cancel the other Director operation first.");
            try{execute();}catch(RuntimeException failure){running.decrementAndGet();throw failure;}
        }
        final synchronized void stopWork(){
            if(!isDone()){
                stopping=true;
                if(worker!=null)worker.interrupt();
            }
        }
        @Override protected final T doInBackground()throws IOException{
            synchronized(this){
                if(stopping)throw new java.util.concurrent.CancellationException();
                worker=Thread.currentThread();
            }
            try{return calculate();}
            finally{synchronized(this){worker=null;}}
        }
        abstract T calculate()throws IOException;
        abstract void finished(boolean stopped);
        @Override protected final void done(){
            running.decrementAndGet();
            finished(stopping);
        }
    }
    public static void main(String[] args)throws IOException{DirectorFrame.cli(args);}
    public static void open(Component owner,Hob.Record current,Hob.Record previous,int tick,
                            Camera camera,Field field,Look look){
        open(owner,current,previous,tick,camera,field,look,
            factory!=null&&HobView.warning(camera).isEmpty()?Environment.Kitchen:Environment.Detail,1);
    }
    public static void open(Component owner,Hob.Record current,Hob.Record previous,int tick,
                            Camera camera,Field field,Look look,Environment room,double lens){
        Hob.need(current!=null,"Calculate or open a complete observation first.");
        Hob.need(room==Environment.Kitchen||room==Environment.Detail,"Select the environment visible at capture.");
        var inputs=new LinkedHashMap<String,Hob.Record>();
        inputs.put("A",current);if(previous!=null)inputs.put("B",previous);
        var shot=new Shot("A",room,field,look,Overlay.Full,Motion.Ease,camera.section(),
            "Into the Frying Pan","",List.of(Key.at(0,tick,camera,lens),Key.at(239,current.last(),camera,lens)));
        show(owner,new FilmProject(inputs,List.of(shot)),null);
    }
    private static Window parent(Component owner){
        if(owner instanceof Window w)return w;
        return owner==null?null:SwingUtilities.getWindowAncestor(owner);
    }
    /** Reopen in a separate editor without replacing either experiment in the pan workspace. */
    public static void openFile(Component owner,Path path){
        Hob.need(!busy(),"Finish or cancel the other Director operation first.");
        var loading=new JDialog(parent(owner),"Director   •   Verify film",Dialog.ModalityType.MODELESS);
        var label=new JLabel("Reading film and checking its scientific observations…");
        var cancel=new JButton("Cancel");
        var content=new JPanel(new BorderLayout(12,10));
        content.setBorder(BorderFactory.createEmptyBorder(12,16,12,16));
        content.add(label,BorderLayout.CENTER);content.add(cancel,BorderLayout.EAST);
        loading.setContentPane(content);
        var operation=new Operation<FilmProject>(){
            @Override FilmProject calculate()throws IOException{return FilmProject.open(path,s->publish(s));}
            @Override protected void process(List<String> events){label.setText(events.getLast());label.setToolTipText(label.getText());}
            @Override void finished(boolean stopped){
                if(!loading.isDisplayable())return;
                loading.dispose();
                if(stopped)return;
                try{show(owner,get(),path);}
                catch(Exception ex){
                    String text=(ex.getCause()==null?ex:ex.getCause()).getMessage();
                    JOptionPane.showMessageDialog(owner,"Cannot open film. "+text,"Director",JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        cancel.addActionListener(e->operation.stopWork());
        loading.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        loading.addWindowListener(new WindowAdapter(){
            @Override public void windowClosed(WindowEvent e){operation.stopWork();}
        });
        loading.pack();
        loading.setLocationRelativeTo(owner);loading.setVisible(true);operation.start();
    }
    private static void show(Component owner,FilmProject film,Path path){
        var dialog=new JDialog(parent(owner),"Gastronomica Studio • Director",Dialog.ModalityType.MODELESS);
        var editor=new DirectorEditor(dialog,film,path);
        dialog.setContentPane(editor);
        var bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        dialog.setMinimumSize(new Dimension(Math.min(980,bounds.width),Math.min(640,bounds.height)));
        dialog.setSize(Math.min(1410,bounds.width),Math.min(874,bounds.height-4));
        dialog.setLocationRelativeTo(owner);
        dialog.addWindowListener(new WindowAdapter(){
            @Override public void windowClosed(WindowEvent e){editors.remove(editor);}
        });
        dialog.setVisible(true);
        editors.add(editor);
    }
}
