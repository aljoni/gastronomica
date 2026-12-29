package org.gastronomica.studio;

import java.awt.*;
import java.util.List;
import javax.swing.*;
import static org.gastronomica.studio.Look.*;
import static org.gastronomica.studio.LipidProject.*;

/** Extra space shows whole-specimen offsets. The same numbers remain in Inspect at compact sizes. */
final class LipidDelta extends JPanel {
    private static final String TITLE="WHOLE SPECIMEN    /    B − A";
    private record Row(String label,String value) {}
    private List<Row> rows=List.of();
    LipidDelta(){
        setBackground(PANEL);setAlignmentX(LEFT_ALIGNMENT);
        setMinimumSize(new Dimension(0,0));setPreferredSize(new Dimension(1,0));setMaximumSize(new Dimension(10000,200));
        getAccessibleContext().setAccessibleName("Whole specimen comparison, B minus A");
    }
    void update(Pair data,int record) {
        var a=data.a().frame(record).ledger();var b=data.b().frame(record).ledger();
        rows=List.of(new Row("Collected",fmt("%+.4f g",1000*(b.removedKg()-a.removedKg()))),
                new Row("Solid remaining",fmt("%+.4f g",1000*(b.solidKg()-a.solidKg()))),
                new Row("Liquid remaining",fmt("%+.4f g",1000*(b.liquidKg()-a.liquidKg()))),
                new Row("Mean across cells",fmt("%+.4f K",b.meanC()-a.meanC())),
                new Row("Net bath heat",fmt("%+.4f J",b.bathJ()-a.bathJ())));
        getAccessibleContext().setAccessibleDescription(report());
    }
    String report(){
        var report=new StringBuilder(TITLE);
        for(var row:rows)report.append('\n').append(row.label).append("   ").append(row.value);
        return report.toString();
    }
    @Override protected void paintComponent(Graphics source){
        super.paintComponent(source);
        if(rows.isEmpty()||getHeight()<80)return;
        var g=quality(source);
        g.setColor(GRID);g.drawLine(0,12,getWidth(),12);
        g.setFont(font(11,true));g.setColor(COOL);g.drawString(TITLE,0,33);
        int y=54;
        for(var row:rows){
            if(y>getHeight()-4)break;
            g.setColor(SUB);g.setFont(font(12,false));g.drawString(row.label,0,y);
            g.setColor(INK);g.setFont(font(12,true));LipidView.right(g,row.value,getWidth(),y);
            y+=19;
        }
        g.dispose();
    }
}
