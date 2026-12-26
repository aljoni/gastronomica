import java.io.*;
import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.zip.CRC32;
import org.gastronomica.*;

/** App command adapter. The device and specimen clocks have distinct origins. */
record OvenBench(Oven oven, double room, Load load, PorousFood food, boolean inside, double vapor) {
    record Load(long seed, double mm, double initialC, int cells, double grams, double hydration, double proof) {
        Load {
            Experiment.check("seed", seed, 0, 0xffffffffL);
            Experiment.check("height mm", mm, 10, 120);
            Experiment.check("temperature", initialC, 5, 35);
            Experiment.check("cell count", cells, 8, 96);
            Experiment.check("dough g", grams, 50, 1500);
            Experiment.check("water/flour", hydration, .45, .95);
            Experiment.check("proof seconds", proof, 0, 14400);
        }
    }

    OvenBench {
        Experiment.check("room", room, 5, 50);
        Experiment.check("elapsed", oven.seconds(), 0, 1e12);
        Experiment.check("rate", vapor, 0, 1500);
        // Fixture limit of the Lab stone. General Core slabs have no such restriction.
        if (food != null && food.referenceGeometry().areaM2(0) > .045)
            throw new IllegalArgumentException("This batch is wider than the Lab tray. Reduce mass or increase height.");
        if (food == null && (!inside || vapor != 0)) throw new IllegalArgumentException("Empty oven state");
    }

    static OvenBench start(String[] a) {
        LabEngine.expect(a, 6);
        var defaults = new Load(2743, 45, 26, 40, 300, .65, 3600);
        return new OvenBench(Oven.at(210), 22, defaults, null, true, 0).adjust(a);
    }

    private static Oven prescribed(double time, double t, double h, double pa, double convection) {
        Experiment.check("oven", t, 5, 260);
        Experiment.check("tray contact", h, 0, 500);
        Experiment.check("vapour Pa", pa, 0, 20000);
        Experiment.check("convection", convection, 0, 60);
        return new Oven(time, t, t, t, convection, .90, .012, pa, h);
    }

    private OvenBench adjust(String[] a) {
        LabEngine.expect(a, 6);
        return new OvenBench(prescribed(oven.seconds(), Double.parseDouble(a[1]), Double.parseDouble(a[3]),
                Double.parseDouble(a[4]), Double.parseDouble(a[5])), Double.parseDouble(a[2]), load, food, inside, vapor);
    }

    OvenBench next(String[] args) {
        switch (args[0]) {
            case "climate": return adjust(args);
            case "bake": {
                LabEngine.expect(args, 8);
                if (food != null) throw new IllegalArgumentException("One specimen per experiment");
                var sample = new Load(Long.parseLong(args[1]), Double.parseDouble(args[2]),
                        Double.parseDouble(args[3]), Integer.parseInt(args[4]), Double.parseDouble(args[5]),
                        Double.parseDouble(args[6]), Double.parseDouble(args[7]));
                var batch = WheatDough.proofed(sample.grams / 1000, sample.hydration, sample.initialC, sample.proof);
                var column = WheatDough.slab(batch, sample.mm / 1000, sample.cells);
                return new OvenBench(oven, room, sample, column, true, 0);
            }
            case "pan": case "rest":
                LabEngine.expect(args, 1);
                if (food == null) throw new IllegalArgumentException("Insert a specimen first");
                return new OvenBench(oven, room, load, food, args[0].equals("pan"), vapor);
            case "step": {
                LabEngine.expect(args, 2);
                int n = Integer.parseInt(args[1]);
                Experiment.check("step", n, 1, 60);
                if (food == null) return new OvenBench(oven.advance(n), room, load, null, true, 0);
                var next = food.copy();
                var device = oven;
                double prior = 0;
                for (int i = 0; i < n; i++) {
                    if (i == n - 1) prior = next.observe().balance().evaporatedKg();
                    if (inside) device = device.advance(1, next);
                    else {
                        device = device.advance(1);
                        Oven.cool(room, 1, next);
                    }
                }
                return new OvenBench(device, room, load, next, inside,
                        (next.observe().balance().evaporatedKg() - prior) * 1000);
            }
            default: throw new IllegalArgumentException("Unknown oven action");
        }
    }

    private static final int MAGIC = 0x474f5601; // GOV v1
    static boolean matches(String encoded) { return encoded.startsWith("R09W"); }

    String save() {
        var buf = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(buf)) {
            out.writeInt(MAGIC);
            out.writeDouble(oven.seconds());
            out.writeDouble(oven.airC());
            out.writeDouble(oven.trayWPerM2K());
            out.writeDouble(oven.vaporPa());
            out.writeDouble(oven.convectionWPerM2K());
            out.writeDouble(room);
            out.writeLong(load.seed);
            out.writeDouble(load.mm);
            out.writeDouble(load.initialC);
            out.writeInt(load.cells);
            out.writeDouble(load.grams);
            out.writeDouble(load.hydration);
            out.writeDouble(load.proof);
            out.writeBoolean(inside);
            out.writeDouble(vapor);
            if (food != null) out.write(food.save());
            var crc = new CRC32();
            crc.update(buf.toByteArray());
            out.writeInt((int)crc.getValue());
            return Base64.getEncoder().encodeToString(buf.toByteArray());
        } catch (IOException ex) { throw new UncheckedIOException(ex); }
    }

    static OvenBench restore(String encoded) {
        var b = ByteBuffer.wrap(Base64.getDecoder().decode(encoded));
        if (b.remaining() < 117) throw new IllegalArgumentException("Short oven checkpoint");
        var crc = new CRC32();
        crc.update(b.array(), 0, b.limit()-4);
        b.limit(b.limit()-4);
        if (b.getInt()!=MAGIC || (int)crc.getValue()!=ByteBuffer.wrap(b.array()).getInt(b.limit()))
            throw new IllegalArgumentException("Invalid oven frame");
        var oven = prescribed(b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble());
        double room = b.getDouble();
        var load = new Load(b.getLong(), b.getDouble(), b.getDouble(), b.getInt(), b.getDouble(), b.getDouble(), b.getDouble());
        int flag = b.get();
        double rate = b.getDouble();
        if (flag!=0 && flag!=1) throw new IllegalArgumentException("Invalid shelf location");
        PorousFood food = null;
        if (b.hasRemaining()) {
            var state = new byte[b.remaining()];
            b.get(state);
            food = PorousFood.restore(state);
            var p = food.observe();
            if (!food.aerated() || p.cells().size()!=load.cells || p.seconds()>oven.seconds()+1e-6
                    || Math.abs(food.referenceGeometry().lengthM()*1000-load.mm)>1e-8)
                throw new IllegalArgumentException("Specimen and oven metadata disagree");
        }
        return new OvenBench(oven, room, load, food, flag==1, rate);
    }
}
