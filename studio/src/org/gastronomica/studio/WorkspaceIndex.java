package org.gastronomica.studio;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import org.gastronomica.research.*;
import static org.gastronomica.studio.Look.*;

/** One entry point for the existing scientific documents. No cross-model state conversion. */
final class WorkspaceIndex {
    private WorkspaceIndex(){}
    private record Item(String title,String scope,Runnable run){}
    private static Item pan(String title,String note,String preset) {
        return new Item(title,note,()->PanStudio.trial(preset));
    }
    static void show(Component source){
        Window owner=source instanceof Window w?w:SwingUtilities.getWindowAncestor(source);
        var window=new JDialog(owner,"Explore Gastronomica",Dialog.ModalityType.DOCUMENT_MODAL);
        var root=panel(new BorderLayout(12,14),BG,18,22);
        var header=panel(new BorderLayout(),BG,0,0);
        var title=label("What would you like to explore?",26,INK,false);
        title.setFont(display(30));header.add(title);
        header.add(label("GASTRONOMICA   /   0.3.0   ALPHA",11,COOL,true),BorderLayout.EAST);
        root.add(header,BorderLayout.NORTH);
        var notebook=new JTabbedPane();
        notebook.setFont(font(14,true));
        notebook.getAccessibleContext().setAccessibleName("Experiment families");
        Runnable home=Studio::returnToKitchen;
        Runnable back=()->{if(owner.isShowing())owner.toFront();else home.run();};
        add(window,notebook,"Start here",
            pan("Into the frying pan","Heat a synthetic cube directly on the metal. Inspect its changing shape and the liquid outside it.","Direct"),
            pan("Turn the pan","Follow a liquid film on a slope. Reverse the tilt after 30 seconds. Viscosity follows floor temperature.","Reverse"),
            new Item("Eggs & cream","Compare two cream timings in Arrangement. Edit the intervention and inspect the temperature field.",Arrangement::demo),
            new Item("Kitchen","Work at the original five stations. Start an egg experiment or open a saved kitchen.",home),
            new Item("Direct a film","Enter the frying pan. Choose Director to frame shots, set camera keys and export recorded observations.",()->PanStudio.open(home)));
        add(window,notebook,"Heat & release",
            pan("Empty metal","Heat the outer ring. Inspect the centre during heating and after power is removed.","Ring"),
            pan("A cold disk","Measure the transfer to a fixed disk. Refined oil property inputs and a trial heating curve.","Column"),
            pan("Stored heat","What can a warm pan do with the power off? Compare heating of a cooler disk.","Residual"),
            pan("Sealed control","Keep the liquid inside the deforming body. Compare against Direct using Pair.","Closed"),
            pan("Instrumented insert","Compare the extra thermal layer with direct contact. The insert has its own capacity and resistance.","Release"),
            new Item("Milk fat","Heat and withdraw from a fixed sample. Compare two histories. No recrystallisation or whole butter.",()->LipidDesk.open(null)));
        add(window,notebook,"Materials",
            new Item("Compare fats","Inspect distinct thermal property descriptions on fixed grids.",FatLab::open),
            new Item("Pre-wetted film","Transport on a strip. The film starts wet and is independent of the other experiments.",FlowDesk::open),
            new Item("Porous volume","Heat and tilt a vented synthetic material.",VolumeLab::open),
            new Item("Material Lab","Inspect a deforming volume and an independent free-liquid control.",MaterialLab::open),
            new Item("Structural memory","Compare reversible and irreversible changes in shape.",()->MemoryLab.open(back)));
        add(window,notebook,"Apparatus",
            new Item("Guided outlet","Release through one defined route on a shared support.",()->PanLab.open(back)),
            new Item("Distributed release","Explore four margins and a moving footprint.",()->IslandLab.open(back)),
            new Item("Controlled clearance","Inspect the slit and compare underbody transport assumptions.",()->GapLab.open(back)),
            new Item("Liquid bridge","Inspect pressure and delivery in a finite bridge.",()->DoseLab.open(back)),
            new Item("Breaking contact","Examine support, separation and the limits of first entry.",()->LiftLab.open(back)));
        root.add(notebook);
        var foot=panel(new BorderLayout(8,0),BG,0,0);
        foot.add(label("Each study keeps its own physics and history. No food safety assessment.",13,SUB,false));
        var done=new Btn("Close","Return without changing experiments");
        done.addActionListener(e->window.dispose());foot.add(done,BorderLayout.EAST);
        root.add(foot,BorderLayout.SOUTH);
        window.setContentPane(root);
        window.getRootPane().registerKeyboardAction(e->window.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        window.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        var bounds=owner.getGraphicsConfiguration().getBounds();
        window.setSize(Math.min(bounds.width-30,803),Math.min(bounds.height-70,597));
        window.setLocationRelativeTo(owner);window.setVisible(true);
    }
    private static void add(JDialog window,JTabbedPane tabs,String category,Item... items){
        var rows=panel(new GridLayout(0,1,0,2),BG,4,0);
        for(Item entry:items){
            var row=panel(new BorderLayout(18,0),PANEL,6,9);
            var b=new Btn(entry.title,entry.scope);
            b.setPreferredSize(new Dimension(185,34));
            if(entry.title.equals("Into the frying pan"))b.primary();
            b.getAccessibleContext().setAccessibleDescription(entry.scope);
            b.addActionListener(e->{
                window.dispose();
                try{entry.run.run();}catch(RuntimeException ex){
                    JOptionPane.showMessageDialog(window.getOwner(),ex.getMessage(),"Unable to open",JOptionPane.WARNING_MESSAGE);
                }
            });
            row.add(b,BorderLayout.WEST);
            var copy=new JTextArea(entry.scope,2,30);
            copy.setLineWrap(true);copy.setWrapStyleWord(true);copy.setEditable(false);copy.setFocusable(false);
            copy.setFont(font(14,false));copy.setForeground(INK);copy.setOpaque(false);copy.setBorder(new EmptyBorder(3,0,2,4));
            row.add(copy);rows.add(row);
        }
        var scroll=new JScrollPane(rows);
        scroll.getVerticalScrollBar().setUnitIncrement(22);
        scroll.setBorder(null);scroll.getViewport().setBackground(BG);tabs.addTab(category,scroll);
    }
}
