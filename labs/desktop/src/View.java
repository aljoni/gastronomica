/** Presentation state only. Own on the drawing thread, like the macOS viewport. */
public final class View {
    public int field, region, cell, station = -1, quality = 1;
    public boolean cut, contact, highlight, contactMap, wide;
    public float phase;
    public float yaw, pitch = .99f, distance = 342, offsetX, offsetZ;

    /** Match the Lab presets in world millimetres, with yaw and pitch in radians. */
    public void camera(String preset) {
        wide = preset.equals("wide");
        switch (preset) {
            case "oven" -> set(.025, .235, 470, 0, -12);
            case "loaf" -> set(-.13, .52, 289, 0, 0);
            case "crumb" -> set(.045, .196, 239, 0, -7);
            case "overhead" -> set(0, 1.565, 329, 0, 0);
            case "stripTip" -> set(-.02, .14, 80, -41, 21);
            case "section" -> set(.08, .36, 242, 0, 0);
            case "wide" -> set(-.09, 1.11, 699, 118, 0);
            default -> set(0, .99, 342, 0, 0);
        }
    }

    public void set(double yaw, double pitch, double distance, double dx, double dz) {
        this.yaw = (float) yaw;
        this.pitch = (float) pitch;
        this.distance = (float) distance;
        offsetX = (float) dx;
        offsetZ = (float) dz;
    }

    public void drag(double dx, double dy) {
        yaw -= dx * .008;
        pitch = (float) Math.clamp(pitch + dy * .007, .14, 1.565);
    }

    public void zoom(double amount) {
        distance = (float) Math.clamp(distance * Math.exp(-amount), 72, 950);
    }
}
