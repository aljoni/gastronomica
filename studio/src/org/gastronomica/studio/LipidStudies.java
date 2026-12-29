package org.gastronomica.studio;

import java.awt.*;
import javax.swing.*;
import static org.gastronomica.studio.Look.*;
import static org.gastronomica.studio.LipidProject.*;

/** Different questions for the same qualified apparatus and history law. */
enum LipidStudies {
    ORIGINAL("01   /   What leaves with the liquid?",example(),36,LipidView.Field.PEAK,
            "A stays intact. B loses 45% of its liquid at 180 s.",
            "Compare the current temperature with each cell’s peak."),
    TIMING("02   /   Does the timing matter?",pair(example().b(),new Programme(34,11,34,260,45)),26,LipidView.Field.REMOVED,
            "Draw 45% of the liquid at 180 s in A and 260 s in B.",
            "Compare the grams withdrawn, then move B’s diamond."),
    MEMORY("03   /   How much did the sample cool?",pair(example().a(),new Programme(34,20,34,180,0)),36,LipidView.Field.GAP,
            "After heating, use an 11 °C bath in A and 20 °C in B.",
            "Explore Peak − now, then switch to remaining solid.");

    final String name;
    final LipidProject project;
    final int record;
    final LipidView.Field field;
    final String intervention,question;
    LipidStudies(String name,LipidProject project,int record,LipidView.Field field,String intervention,String question){
        this.name=name;this.project=project;this.record=record;this.field=field;
        this.intervention=intervention;this.question=question;
    }
    private static LipidProject pair(Programme a,Programme b){return new LipidProject(example().fixture(),a,b);}
    @Override public String toString(){return name;}

    /** Literal reported apparent solid-fat content, not a curve for cooled or depleted cells. */
    static JPanel reference() {
        var chart=new Column();
        chart.setPreferredSize(new Dimension(330,406));
        chart.put(label("EVIDENCE    /    INTACT SAMPLE",12,COOL,true),24,10);
        var heading=label("Solid fat content",22,INK,false);heading.setFont(display(26));
        chart.put(heading,36,8);
        chart.put(label("Indirect pNMR   ·   reported % ± spread",13,SUB,false),20,16);
        var rows=EVIDENCE.lines().skip(2).map(x->x.split(",")).toList();
        for(var row:rows) {
            var line=line(label(row[0]+" °C",13,INK,true),label(row[1]+" ± "+row[2]+" %",13,INK,true));
            var bar=new JPanel(){
                @Override protected void paintComponent(Graphics gr){
                    var g=quality(gr);int w=getWidth();
                    g.setColor(GRID);g.fillRect(0,0,w,6);
                    g.setColor(WARM);g.fill(new java.awt.geom.Rectangle2D.Double(0,0,w*Double.parseDouble(row[1])/100,6));
                    g.dispose();
                }
            };
            chart.put(line,19,4);chart.put(bar,6,13);
        }
        chart.put(tag("COMMON BAR SCALE     0–100 %"),19,12);
        chart.rule();
        chart.put(label("Gerlei et al. (2024)  ·  CC BY 4.0",12,SUB,false),19,0);
        chart.put(label("Foods 13, 3305  ·  adapted for this study",12,SUB,false),19,0);
        return chart;
    }
}
