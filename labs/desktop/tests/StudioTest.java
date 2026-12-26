import com.google.gson.JsonObject;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.*;

/**
 * Drive Swing bindings on the EDT against the actual experiment worker.
 * No graphics context is created. RenderCheck separately covers JOGL and live windows.
 */
public final class StudioTest implements Controls {
    private final Session session = new Session();
    private final View view = new View();
    private Studio studio;
    private boolean running;
    private double speed = 4;
    private int sent;
    private String requested;

    private static void require(boolean ok, String operation) {
        if (!ok) throw new AssertionError(operation);
    }

    @Override public void send(String command) {
        sent++;
        JsonObject next = session.send(command);
        studio.accept(next, command.startsWith("new ") || command.startsWith("empty ") || command.startsWith("oven "));
    }
    @Override public void toggle() {
        running = !running;
        studio.playback(running, speed, .48, false);
    }
    @Override public void pause() { if (running) toggle(); }
    @Override public void step() { send("step 1"); }
    @Override public void speed(double value) {
        speed = value;
        studio.playback(running, speed, .48, false);
    }
    @Override public void document(String task) { requested = task; }
    @Override public void redraw() {}
    @Override public void volume(double level) {}

    private Component find(Container parent, String name) {
        for (Component child : parent.getComponents()) {
            if (name.equals(child.getName())) return child;
            if (child instanceof Container nested) {
                Component found = find(nested, name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private Component find(String name) {
        Component item = find(studio, name);
        if (item == null) item = find(studio.menu(), name);
        require(item != null, "Missing control " + name);
        return item;
    }

    private void click(String name) { ((AbstractButton)find(name)).doClick(0); }
    private void key(String stroke) {
        var action = studio.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(stroke));
        studio.getActionMap().get(action).actionPerformed(null);
    }
    private void slider(String name, int tick) { ((JSlider)find(name)).setValue(tick); }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container nested) layout(nested);
        }
    }

    private void checkLayout() {
        JPanel holder = new JPanel(new BorderLayout());
        holder.add(studio.menu(), BorderLayout.NORTH);
        holder.add(studio);
        holder.setSize(974, 620);
        for (int pass=0; pass<3; pass++) layout(holder);
        var image = new BufferedImage(holder.getWidth(), holder.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try { holder.printAll(g); } finally { g.dispose(); }
        require((image.getRGB(2,2) & 0xffffff) == (LabWidget.CHROME.getRGB() & 0xffffff), "Header contrast");
        for (String key : new String[]{"Pan","Oven","Egg","Bacon","Steak","Inspect","Play or pause","Reset"}) {
            Component control = find(key);
            Rectangle box = SwingUtilities.convertRectangle(control.getParent(),control.getBounds(),holder);
            require(box.width>0 && box.height>0 && holder.getBounds().contains(box), "Layout " + key);
        }
    }

    private void run() {
        studio = new Studio(this,new JPanel(),view,session.send(Session.INITIAL));
        checkLayout();
        require(studio.s.sample.equals("egg") && view.region==1 && view.cell==19, "Initial probe");
        key("SPACE");
        key("PERIOD");
        require(running && sent==0, "Paused single stepping only");
        key("SPACE"); key("PERIOD");
        require(!running && Session.tick(session.current)==1, "One second");
        click("12×");
        require(speed==12, "Speed selection");
        key("control S"); require("save".equals(requested), "Save shortcut");
        key("control O"); require("resume".equals(requested), "Resume shortcut");
        int before = sent;
        click("Underside"); require(view.contact, "Underside");
        key("C"); require(!view.contact && view.cut, "Section excludes underside");
        click("Material"); require(view.field==3, "Material view");
        key("I"); slider("Cell",35); click("Highlight cell on field maps");
        require(view.cell==35 && view.highlight && sent==before, "Probe is read-only");
        checkLayout();

        click("Bacon"); click("220°"); key("PERIOD");
        require(studio.s.strip!=null && session.current.get("panC").getAsDouble()==220, "Apply heat before stepping");
        key("T"); require(studio.s.turned, "Turn");
        require(studio.history.size()==3 && !studio.history.get(1).turned() && studio.history.get(2).turned(),
            "Both sides of the instantaneous turn");
        click("Support map"); key("I"); slider("Material station",9);
        require(view.contactMap && view.station==9, "Station selection");
        checkLayout();
        studio.field(2);
        require(view.field==2 && !view.contactMap, "Leave support map");
        key("R"); require(!studio.s.onPan, "Rest");
        key("R"); require(studio.s.onPan, "Return");

        click("Pan"); key("PERIOD"); click("Add butter"); key("PERIOD");
        require(studio.s.empty && studio.s.medium!=null, "Butter in an empty pan");
        click("Insert steak");
        require(studio.s.medium!=null && studio.s.vessel!=null && Session.tick(session.current)==2,
            "Inserting a specimen preserves the pan and clock");
        key("I"); checkLayout();

        click("Oven"); key("PERIOD");
        slider("Water / flour",25);
        click("Insert dough"); key("PERIOD");
        require(studio.s.oven.get("hydration").getAsDouble()==.70 && Session.tick(session.current)==2,
            "Prepared dough and independent oven");
        click("Remove to cool");
        require(!studio.s.onPan, "Transfer to cooling rack");
        key("I"); key("C"); studio.field(1); checkLayout();
        require(find("CO₂ vented since loading")!=null, "Oven inspection");

        click("Steak"); click("New sample");
        slider("Thickness",40);
        JTextField seed=(JTextField)find("Seed");
        seed.setText("4294967296");
        before=sent;
        click("Start fresh sample");
        require(sent==before,"Invalid seed rejected");
        seed.setText("4294967295");
        click("Start fresh sample");
        require(studio.s.data.get("seed").getAsLong()==4294967295L &&
            studio.s.data.get("thicknessMm").getAsDouble()==32, "Sample configuration");
        System.out.println("PASS desktop bindings, private view state, heat ordering, independent lifecycles, probes and layout");
    }

    public static void main(String[] args) throws Exception {
        String affected="OpenGL ES 3.1 Mesa 24.2.8-1~bpo12+rpt4";
        Scene.checkLinuxRenderer("llvmpipe (LLVM 19.1.7, 256 bits)",affected,true);
        Scene.checkLinuxRenderer("softpipe",affected,true);
        Scene.checkLinuxRenderer("GPU",affected,false);
        for (boolean software : new boolean[]{false,true}) {
            try {
                Scene.checkLinuxRenderer("V3D 7.1.7.0",affected,software);
                throw new AssertionError("Accepted a renderer which crashed during qualification");
            } catch (com.jogamp.opengl.GLException expected) {
                require(expected.getMessage().contains("V3D"),"Report rejected driver");
            }
        }
        try {
            Scene.checkLinuxRenderer("unknown hardware","4.5",true);
            throw new AssertionError("Accepted hardware with software-only requested");
        } catch (com.jogamp.opengl.GLException expected) {
            require(expected.getMessage().contains("Software"),"Reject unexpected renderer");
        }
        System.out.println("PASS Linux context guard with synthetic device strings");
        SwingUtilities.invokeAndWait(() -> new StudioTest().run());
    }
}
