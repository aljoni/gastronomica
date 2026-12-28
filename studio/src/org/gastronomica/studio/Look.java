package org.gastronomica.studio;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import java.awt.*;
import java.awt.geom.*;
import java.util.Locale;
import java.util.List;
import org.gastronomica.Observation;

/** Studio presentation only. No physical steps or interpolated cooking state. */
final class Look {
    private Look() {}
    static final Color BG=c(0x101518), PANEL=c(0x192024), LIFT=c(0x242e33), GRID=c(0x354044),
        INK=c(0xf5f0e5), SUB=c(0xaebcbb), WARM=c(0xffb269), COOL=c(0x82d5c0), WARN=c(0xff9681);
    static Color c(int rgb){return new Color(rgb);}
    static Font font(int n,boolean bold){return new Font("SansSerif",bold?Font.BOLD:Font.PLAIN,n);}
    static Font display(int n){return new Font("Serif",Font.PLAIN,n);}
    static String fmt(String f,Object...x){return String.format(Locale.ROOT,f,x);}
    static String deg(double x){return fmt("%.1f °C",x);}
    static String grams(double x){return fmt("%.2f g",x*1000);}
    static String clock(double s){return fmt("%02d:%02d:%02d",(long)s/3600,(long)s/60%60,(long)s%60);}
    static String fit(Graphics2D g,String text,int width){
        if(g.getFontMetrics().stringWidth(text)<=width)return text;
        while(!text.isEmpty() && g.getFontMetrics().stringWidth(text+"…")>width)text=text.substring(0,text.length()-1);
        return text+"…";
    }
    static Graphics2D quality(Graphics gr){
        var g=(Graphics2D)gr.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }
    static JPanel panel(LayoutManager layout,Color bg,int y,int x){
        var p=new JPanel(layout);p.setBackground(bg);p.setBorder(new EmptyBorder(y,x,y,x));return p;
    }
    static JLabel label(String s,int size,Color color,boolean bold){
        var l=new JLabel(s);l.setFont(font(size,bold));l.setForeground(color);return l;
    }
    static JLabel tag(String s){return label(s,11,SUB,true);}
    static JPanel line(JComponent a,JComponent b){
        var p=panel(new BorderLayout(8,0),PANEL,0,0);p.add(a);p.add(b,BorderLayout.EAST);return p;
    }
    static JPanel pair(JComponent a,JComponent b){
        var p=panel(new GridLayout(1,2,8,0),PANEL,0,0);p.add(a);p.add(b);return p;
    }
    static final class Column extends JPanel {
        Column(){setLayout(new BoxLayout(this,BoxLayout.Y_AXIS));setBackground(PANEL);setBorder(new EmptyBorder(17,16,15,16));}
        void put(JComponent item,int height,int space){
            item.setAlignmentX(LEFT_ALIGNMENT);
            item.setMinimumSize(new Dimension(0,height));
            item.setMaximumSize(new Dimension(10000,height));item.setPreferredSize(new Dimension(1,height));
            add(item);if(space>0)add(Box.createVerticalStrut(space));
        }
        void rule(){var p=new JPanel();p.setBackground(GRID);put(p,1,12);}
    }
    static class Btn extends JButton {
        Color fill=LIFT;
        Btn(String title,String help){
            super(title);setFocusPainted(false);setRolloverEnabled(true);setContentAreaFilled(false);
            setBorder(new EmptyBorder(6,12,6,12));setFont(font(13,true));setForeground(INK);setToolTipText(help);
        }
        Btn primary(){fill=WARM;setForeground(BG);return this;}
        @Override protected void paintComponent(Graphics gr){
            var g=quality(gr);
            Color b=isEnabled()?fill:c(0x20282c);
            if(isEnabled() && getModel().isRollover()) b=b.brighter();
            if(getModel().isPressed()) b=b.darker();
            g.setColor(b);g.fillRoundRect(0,0,getWidth(),getHeight(),11,11);
            if(hasFocus()){g.setColor(COOL);g.setStroke(new BasicStroke(2));g.drawRoundRect(1,1,getWidth()-3,getHeight()-3,11,11);}
            g.setFont(getFont());g.setColor(isEnabled()?getForeground():c(0x879495));
            var t=fit(g,getText(),getWidth()-9);var fm=g.getFontMetrics();
            g.drawString(t,(getWidth()-fm.stringWidth(t))/2,(getHeight()+fm.getAscent()-fm.getDescent())/2);
            g.dispose();
        }
    }
    static JComboBox<String> choice(List<String> names){
        var m=new JComboBox<>(names.toArray(String[]::new));m.setFont(font(14,false));m.setBackground(LIFT);m.setForeground(INK);
        m.setUI(new BasicComboBoxUI(){
            @Override protected JButton createArrowButton(){
                var b=new JButton("▾");b.setFocusable(false);b.setForeground(WARM);b.setBackground(LIFT);
                b.setBorder(BorderFactory.createEmptyBorder());b.setContentAreaFilled(false);return b;
            }
            @Override public void paintCurrentValue(Graphics g,Rectangle b,boolean focus){
                if(comboBox.isEnabled()){super.paintCurrentValue(g,b,focus);return;}
                g.setColor(LIFT);g.fillRect(b.x,b.y,b.width,b.height);g.setColor(COOL);
                g.setFont(font(13,true));
                g.drawString("Locked  ·  "+comboBox.getSelectedItem(),b.x+8,b.y+b.height/2+5);
            }
            @Override public void paintCurrentValueBackground(Graphics g,Rectangle r,boolean f){}
        });
        m.setRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> l,Object v,int i,boolean s,boolean f){
                var a=super.getListCellRendererComponent(l,v,i,s,f);a.setForeground(s?BG:INK);
                a.setBackground(s?COOL:LIFT);setBorder(new EmptyBorder(5,9,5,6));return a;
            }});
        m.setBorder(BorderFactory.createLineBorder(GRID));m.setMaximumRowCount(14);return m;
    }
    static JTextField input(String data,String title){
        var f=new JTextField(data);f.setFont(font(15,false));f.setBackground(BG);f.setForeground(INK);f.setCaretColor(WARM);
        f.setToolTipText(title);f.getAccessibleContext().setAccessibleName(title);
        f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GRID),new EmptyBorder(4,10,4,8)));return f;
    }
    static final class Gauge extends JComponent {
        String title,reading="—";double value;Color ink;
        Gauge(String title,Color ink){this.title=title;this.ink=ink;}
        void change(double v,boolean show){value=show?v:0;reading=show?fmt("%.1f%%",100*v):"—";repaint();}
        @Override protected void paintComponent(Graphics gr){
            var g=quality(gr);int w=getWidth();g.setColor(SUB);g.setFont(font(12,false));g.drawString(title,0,13);
            g.setColor(INK);g.drawString(reading,w-g.getFontMetrics().stringWidth(reading),13);
            g.setColor(GRID);g.fillRoundRect(0,20,w,4,4,4);g.setColor(ink);g.fillRoundRect(0,20,(int)Math.round(w*value),4,4,4);g.dispose();
        }
    }
    static final class Station extends JButton {
        final int index;
        boolean chosen,mix;
        int target;
        String item="";
        Observation obs;
        Station(int i){
            super(Session.SLOTS.get(i));index=i;setContentAreaFilled(false);setBorderPainted(false);setRolloverEnabled(true);
            setToolTipText("Inspect "+getText()+" and direct operations here");
        }
        void update(Observation o,String what,boolean active,boolean selected,int heat){
            obs=o;item=what;mix=active;chosen=selected;target=heat;repaint();
        }
        @Override protected void paintComponent(Graphics gr){
            var g=quality(gr);int w=getWidth(),h=getHeight();
            g.setColor(chosen?c(0x282a28):getModel().isRollover()?LIFT:c(0x1a2226));g.fillRoundRect(1,1,w-2,h-2,17,17);
            g.setColor(hasFocus()?COOL:chosen?WARM:GRID);g.setStroke(new BasicStroke(chosen||hasFocus()?2:1));g.drawRoundRect(1,1,w-3,h-3,17,17);
            g.setFont(font(14,true));g.setColor(chosen?WARM:INK);g.drawString(getText(),13,23);
            String right=index>2?target+" °C":"";
            g.setFont(font(11,true));g.setColor(mix?COOL:SUB);
            g.drawString(right,w-13-g.getFontMetrics().stringWidth(right),23);
            var v=(Graphics2D)g.create();v.translate(w/2.,(h-19)/2.);
            double scale=Math.min((w-18.)/178.,(h-84.)/105.);
            if(scale>0){v.scale(scale,scale);vessel(v);} v.dispose();
            g.setColor(obs==null?SUB:INK);g.setFont(font(13,true));
            g.drawString(fit(g,obs==null?"Empty":item,w-25),13,h-28);
            String note=obs==null?(index>2?"Boundary ready":"Room · 20 °C"):obs.massKg()==0?"Depleted":fmt("%.1f g   %.1f °C",obs.massKg()*1000,obs.temperatureC());
            g.setColor(obs==null?SUB:COOL);g.setFont(font(12,false));g.drawString(note,13,h-11);g.dispose();
        }
        void vessel(Graphics2D g){
            // Plan symbols identify locations. The inset is a fixed sample glyph.
            g.setStroke(new BasicStroke(1.6f));
            g.setColor(new Color(0,0,0,80));g.fillOval(-61,27,122,19);
            if(index==0||index==1){
                g.setPaint(new GradientPaint(-40,-35,index==0?c(0x455055):c(0xb68459),20,43,index==0?c(0x2e373a):c(0x815637)));
                g.fillRoundRect(-67,-37,134,76,13,13);
                g.setColor(index==1?c(0xd4a678):c(0x707d81));g.drawRoundRect(-62,-32,124,65,9,9);
                if(index==1){g.setColor(c(0x392b1e));g.fillRoundRect(46,-12,6,23,5,5);}
                else{g.setColor(c(0x536066));for(int x=-48;x<=48;x+=16)for(int y=-24;y<=24;y+=16)g.fillOval(x-1,y-1,2,2);}
            } else if(index==4){
                g.setColor(c(0x788487));g.fillRoundRect(-69,-39,138,80,10,10);
                g.setColor(BG);g.fillRoundRect(-64,-34,128,70,7,7);
                g.setColor(c(0x596267));for(int y=-18;y<28;y+=9)g.drawLine(-56,y,56,y);
                g.setColor(target>20?WARM:SUB);g.setStroke(new BasicStroke(3));g.drawLine(-51,-27,51,-27);
                g.setColor(c(0xe4e0d7));g.fillRoundRect(-40,33,80,4,3,3);
            } else {
                if(index==3){
                    g.translate(-14,0);g.setColor(target>20?WARM:c(0x59666b));g.drawOval(-48,-48,96,96);
                    g.setPaint(new GradientPaint(38,-5,c(0xb0babb),40,8,c(0x4e5657)));g.fillRoundRect(28,-7,70,14,10,10);
                }
                g.setPaint(new GradientPaint(-29,-30,c(0xd5dad8),26,37,c(0x657176)));g.fillOval(-43,-43,86,86);
                g.setPaint(new RadialGradientPaint(-7,-9,51,new float[]{0,1},
                    index==2?new Color[]{c(0x6d898c),c(0x304347)}:new Color[]{c(0x354044),BG}));
                g.fillOval(-39,-39,78,78);
                g.setColor(new Color(255,255,255,60));g.drawArc(-36,-36,72,72,75,110);
            }
            if(obs==null){if(mix){g.setColor(COOL);g.setFont(font(12,true));g.drawString("STIR ON",-22,5);}return;}
            g.setColor(BG);g.fillOval(-27,-27,54,54);g.setStroke(new BasicStroke(5));
            g.setColor(WARM);g.drawOval(-23,-23,46,46);g.setColor(COOL);
            g.draw(new Arc2D.Double(-23,-23,46,46,90,360*obs.moisture(),Arc2D.OPEN));
            String q=fmt("%.0f°",obs.temperatureC());g.setFont(font(14,true));g.setColor(INK);
            g.drawString(q,-g.getFontMetrics().stringWidth(q)/2,5);
            if(mix){g.setColor(COOL);g.setFont(font(11,true));g.drawString("STIR",-13,38);}
        }
    }
}
