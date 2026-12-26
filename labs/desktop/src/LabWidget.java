import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.Path2D;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleConsumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicSliderUI;

/** Desktop presentation primitives. All sizes are device-independent Swing units. */
abstract class LabWidget extends JPanel {
    static final Color INK = new Color(0x17181a), CHROME = new Color(0x202124),
        ASH = new Color(0xadb0b5), PAPER = new Color(0xf5f2ed), LINE = new Color(0x353639),
        EMBER = new Color(0xff994d), MINT = new Color(0x71d6c2), SKY = new Color(0x86bafb),
        ACTIVE = new Color(0x414246), SOFT = new Color(0x292a2d), RED = new Color(0xff9789);
    static final Color[] PLOT = { EMBER, MINT, SKY };

    static Font font(int size, boolean bold) {
        return new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, size);
    }
    static Font caps() {
        return font(10, true).deriveFont(Map.of(TextAttribute.TRACKING, .11f));
    }
    static String fmt(String pattern, Object... args) { return String.format(Locale.ROOT, pattern, args); }
    static String clock(double seconds) {
        long t = (long)seconds;
        return (t < 3600 ? "" : (t / 3600) + ":") + fmt("%02d:%02d", (t / 60) % 60, t % 60);
    }
    static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    static JLabel label(String text, Color color, int size, boolean bold) {
        JLabel l = new JLabel(text);
        l.setFont(font(size, bold));
        l.setForeground(color);
        return l;
    }
    static JLabel title(String text) {
        JLabel l = label(text.toUpperCase(Locale.ROOT), ASH, 10, true);
        l.setFont(caps());
        return l;
    }
    static JPanel panel(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }
    static JPanel split(Component left, Component right) {
        JPanel row = panel(new BorderLayout(6,0));
        row.add(left, BorderLayout.WEST);
        row.add(right, BorderLayout.EAST);
        return row;
    }
    static JPanel row(int gap, Component... cs) {
        JPanel p = panel(new GridLayout(1,0,gap,0));
        for (Component c : cs) p.add(c);
        return p;
    }
    static JPanel pill(Color fill, int gap, Component... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.CENTER, gap, 3)) {
            protected void paintComponent(Graphics gg) {
                Graphics2D g = (Graphics2D) gg.create();
                aa(g);
                g.setColor(fill);
                g.fillRoundRect(0,0,getWidth(),getHeight(),18,18);
                g.dispose();
            }
        };
        p.setOpaque(false);
        for (Component c : cs) p.add(c);
        return p;
    }

    static class Button extends JButton {
        boolean accent, flat;
        String mark = "";
        Button(String text, Runnable clicked) {
            super(text);
            setName(text);
            getAccessibleContext().setAccessibleName(text);
            setFont(font(12, true));
            setFocusable(true);
            // Reserve Space for global play/pause, Enter activates a focused control.
            getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "none");
            getInputMap().put(KeyStroke.getKeyStroke("released SPACE"), "none");
            getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "press");
            getActionMap().put("press", new AbstractAction() {
                public void actionPerformed(java.awt.event.ActionEvent e) { doClick(0); }
            });
            setFocusPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setBorder(new EmptyBorder(4, 9, 4, 9));
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addActionListener(e -> clicked.run());
        }
        Button mark(String name) {mark=name; return this;}
        Button flat() {flat=true; return this;}
        Button accent() {accent=true; return this;}
        Button tip(String tip) {setToolTipText(tip); return this;}
        Button size(int w,int h) {
            setPreferredSize(new Dimension(w,h));
            return this;
        }
        Button symbol(String name) {
            setToolTipText(getText());
            setText("");
            return mark(name);
        }
        protected void paintComponent(Graphics gg) {
            Graphics2D g = (Graphics2D)gg.create();
            aa(g);
            if (!isEnabled()) g.setComposite(AlphaComposite.SrcOver.derive(.42f));
            int w=getWidth(), h=getHeight();
            boolean hover=getModel().isRollover(), push=getModel().isPressed(), sel=isSelected();
            int radius=mark.equals("play")||mark.equals("pause")?h:13;
            Color bg = accent ? EMBER : sel ? ACTIVE : hover ? LINE : flat ? null : SOFT;
            if (bg!=null) {
                g.setColor(push?bg.darker():hover?bg.brighter():bg);
                g.fillRoundRect(0,0,w,h,radius,radius);
            }
            if (isFocusOwner()) {
                g.setColor(accent?PAPER:EMBER);
                g.drawRoundRect(1,1,w-3,h-3,radius,radius);
            }
            int sw=mark.isEmpty()?0:19;
            int gap=getText().isEmpty()||sw==0?0:5;
            g.setFont(getFont());
            int tw=g.getFontMetrics().stringWidth(getText());
            if (tw+sw+gap>w-6 && sw>0 && tw>0) { sw=0;gap=0; }
            if (tw>w-5) {
                g.setFont(getFont().deriveFont(Math.max(9f,getFont().getSize2D()*(w-5)/tw)));
                tw=g.getFontMetrics().stringWidth(getText());
            }
            int x=(w-tw-sw-gap)/2;
            if (sw>0) icon(g,mark,x,(h-18)/2,accent?INK:sel?EMBER:PAPER);
            g.setColor(accent?INK:PAPER);
            FontMetrics fm=g.getFontMetrics();
            g.drawString(getText(),x+sw+gap,(h+fm.getAscent()-fm.getDescent())/2);
            g.dispose();
        }
    }

    /** Outline symbols match the native 24 by 20 drawing grid, independent of emoji fonts. */
    static void icon(Graphics2D gg, String name, int x, int y, Color color) {
        Graphics2D g=(Graphics2D)gg.create();
        aa(g);
        g.translate(x,y);
        g.scale(.82,.87);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.75f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D p=new Path2D.Float();
        switch (name) {
            case "flame" -> {
                p.moveTo(8,0); p.curveTo(25,3,23,20,12,20);
                p.curveTo(5,20,2,13,7,8); p.lineTo(9,11);
                p.curveTo(11,9,12,4,8,0);g.fill(p);
                g.setColor(CHROME); g.fillOval(9,12,6,7);
            }
            case "pan" -> {
                g.drawOval(1,8,16,5); g.drawArc(1,6,16,11,180,180);
                g.drawLine(16,9,22,3); g.drawLine(17,11,23,5);
            }
            case "oven" -> {
                g.drawRoundRect(2,2,20,16,3,3);g.drawLine(3,7,21,7);g.drawRect(6,10,12,5);
                g.fillOval(6,4,2,2);g.fillOval(10,4,2,2);
            }
            case "egg" -> {
                p.moveTo(12,2);p.curveTo(19,3,26,12,20,15);p.curveTo(11,23,-3,17,3,8);
                p.quadTo(6,2,12,2);g.draw(p);g.drawOval(8,6,7,7);
            }
            case "bacon" -> {
                for (int i=6;i<=16;i+=5) {p.moveTo(2,i);p.curveTo(11,i-8,14,i+3,22,i-3);}
                g.draw(p);
            }
            case "steak" -> {g.drawRoundRect(1,3,22,14,14,14);g.drawOval(5,7,6,6);g.drawLine(13,14,18,8);}
            case "play", "step" -> {
                g.fillPolygon(new int[]{6,6,19},new int[]{2,18,10},3);
                if (name.equals("step")) g.fillRoundRect(19,3,3,14,2,2);
            }
            case "pause" -> {g.fillRoundRect(6,3,4,14,2,2); g.fillRoundRect(14,3,4,14,2,2);}
            case "speaker", "mute" -> {
                g.drawPolygon(new int[]{2,6,12,12,6,2},new int[]{7,7,2,18,13,13},6);
                if (name.equals("mute")) {g.drawLine(16,7,22,13);g.drawLine(22,7,16,13);}
                else {g.drawArc(10,5,8,10,-52,104); g.drawArc(9,2,13,16,-55,110);}
            }
            case "inspect" -> g.drawPolyline(new int[]{1,6,9,13,16,19,23},new int[]{11,11,2,18,6,11,11},7);
            case "overhead" -> {g.drawRect(4,2,16,16);g.drawOval(8,6,8,8);}
            case "station" -> {
                g.drawLine(4,2,20,18); g.drawLine(4,2,11,2);g.drawLine(4,2,4,9);
                g.drawLine(20,18,13,18);g.drawLine(20,18,20,11);
            }
            case "home" -> {
                for (int a=0;a<4;a++) {g.drawLine(4,2,4,7);g.drawLine(4,2,9,2);g.rotate(Math.PI/2,12,10);}
            }
            case "turn", "reset" -> {
                g.drawArc(4,2,16,16,-25,270);g.drawLine(4,5,4,10);g.drawLine(4,10,9,10);
                if(name.equals("turn")) {g.drawLine(20,15,20,10);g.drawLine(20,10,15,10);}
            }
            case "section" -> {g.drawRoundRect(3,3,18,14,4,4);g.drawLine(12,4,12,16);}
            case "natural" -> {g.drawOval(4,2,16,16);g.fillArc(4,2,16,16,90,180);}
            case "temperature" -> {g.drawRoundRect(10,1,4,12,4,4);g.drawOval(8,11,8,8);g.drawLine(16,4,19,4);g.drawLine(16,8,18,8);}
            case "moisture" -> {
                p.moveTo(12,1);p.curveTo(9,6,6,9,6,12);p.curveTo(6,21,18,21,18,12);p.curveTo(18,9,15,6,12,1);g.draw(p);
            }
            case "material" -> {
                g.drawPolygon(new int[]{3,12,21,12},new int[]{6,1,6,11},4);
                for (int i=10;i<18;i+=4)g.drawPolyline(new int[]{3,12,21},new int[]{i,i+5,i},3);
            }
        }
        g.dispose();
    }

    static JSlider slider(String name, double low, double high, double by, double value, DoubleConsumer set) {
        int n=(int)Math.round((high-low)/by);
        JSlider s = new JSlider(0,n,Math.clamp((int)Math.round((value-low)/by),0,n));
        s.setName(name);
        s.getAccessibleContext().setAccessibleName(name);
        s.setFocusable(true);
        s.setOpaque(false);
        s.setPreferredSize(new Dimension(150,22));
        s.setUI(new BasicSliderUI(s) {
            protected Dimension getThumbSize() {return new Dimension(17,15);}
            public void paintTrack(Graphics gg) {
                Graphics2D g=(Graphics2D)gg.create();aa(g);
                int y=trackRect.y+trackRect.height/2-2;
                g.setColor(ACTIVE);g.fillRoundRect(1,y,s.getWidth()-2,4,4,4);
                g.setColor(s.isFocusOwner()?EMBER:ASH);
                g.fillRoundRect(1,y,thumbRect.x+thumbRect.width/2,4,4,4);
                g.dispose();
            }
            public void paintThumb(Graphics gg) {
                Graphics2D g=(Graphics2D)gg.create();aa(g);
                g.setColor(s.isFocusOwner()?EMBER:Color.WHITE);
                g.fillRoundRect(thumbRect.x,thumbRect.y,thumbRect.width,thumbRect.height,14,14);
                g.dispose();
            }
            public void paintFocus(Graphics g) {}
            protected TrackListener createTrackListener(JSlider c) {
                return new TrackListener(){
                    public void mousePressed(MouseEvent e) {
                        if (!s.isEnabled() || !SwingUtilities.isLeftMouseButton(e)) return;
                        s.requestFocusInWindow();
                        s.setValueIsAdjusting(true);
                        s.setValue(valueForXPosition(e.getX()));
                    }
                    public void mouseDragged(MouseEvent e) {
                        if (s.getValueIsAdjusting()) s.setValue(valueForXPosition(e.getX()));
                    }
                    public void mouseReleased(MouseEvent e) {s.setValueIsAdjusting(false);}
                };
            }
        });
        s.addChangeListener(e -> set.accept(low+s.getValue()*by));
        return s;
    }
}

