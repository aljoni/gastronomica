package org.gastronomica.research.desktop;

import java.awt.*;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Local Swing primitives, independent of recipe logic, solvers and installed applications. */
final class Theme {
    private Theme() {}
    static final Color BG=c(0x101518), PANEL=c(0x192024), LIFT=c(0x242e33), GRID=c(0x354044),
            INK=c(0xf5f0e5), SUB=c(0xaebcbb), WARM=c(0xffb269), COOL=c(0x82d5c0);
    static Color c(int rgb){ return new Color(rgb); }
    static Font font(int pt,boolean bold){ return new Font(Font.SANS_SERIF,bold?Font.BOLD:Font.PLAIN,pt); }
    static String fmt(String s,Object... args){ return String.format(Locale.ROOT,s,args); }
    static String clock(double seconds){
        long t=(long)seconds;
        return fmt("%02d:%02d:%02d",t/3600,t/60%60,t%60);
    }
    static Graphics2D quality(Graphics gr){
        var g=(Graphics2D)gr.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }
    static JPanel panel(LayoutManager layout,Color color,int y,int x){
        var panel=new JPanel(layout);
        panel.setBackground(color);
        panel.setBorder(new EmptyBorder(y,x,y,x));
        return panel;
    }
    static JLabel label(String text,int pt,Color color,boolean bold){
        var label=new JLabel(text);
        label.setFont(font(pt,bold));
        label.setForeground(color);
        return label;
    }
    static JComboBox<String> choice(List<String> values){
        var box=new JComboBox<>(values.toArray(String[]::new));
        box.setFont(font(14,false));
        box.setForeground(INK);
        box.setBackground(LIFT);
        box.setMaximumRowCount(14);
        return box;
    }
    @SuppressWarnings("serial")
    static final class Btn extends JButton {
        Btn(String text,String hint){
            super(text);
            setToolTipText(hint);
            setFont(font(13,true));
            setBorder(new EmptyBorder(7,12,7,12));
            setBackground(LIFT);
            setForeground(INK);
        }
        Btn primary(){ setBackground(WARM);setForeground(BG);return this; }
    }
}
