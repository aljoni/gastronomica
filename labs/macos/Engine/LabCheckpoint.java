import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Base64;
import java.util.zip.CRC32;
import org.gastronomica.PorousFood;

/** Bounded application envelope over one public GMST body per region. */
final class LabCheckpoint {
    private LabCheckpoint() {}
    private static final int MAGIC = 0x474c4142; // GLAB
    private static final int VERSION = 2;

    private static int crc(byte[] data, int n) {
        var crc = new CRC32();
        crc.update(data, 0, n);
        return (int) crc.getValue();
    }

    static String save(Experiment x, boolean legacy) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            var s = x.sample();
            var e = x.exposure();
            out.writeInt(MAGIC);
            if (legacy && x.independent()) throw new IllegalArgumentException("Independent plate requires GLAB v4");
            if (legacy && x.strip()!=null) throw new IllegalArgumentException("Strip requires GLAB v3");
            out.writeInt(x.independent() ? 4 : x.strip()!=null ? 3 : legacy ? 1 : VERSION);
            out.writeUTF(s.food());
            out.writeInt((int) s.seed());
            out.writeDouble(s.thicknessMm());
            out.writeDouble(s.initialC());
            out.writeInt(s.cells());
            if (!legacy) { out.writeBoolean(s.moving()); out.writeBoolean(s.rim()); }
            out.writeDouble(e.panC());
            out.writeDouble(e.ambientC());
            out.writeDouble(e.h());
            out.writeBoolean(e.onPan());
            out.writeBoolean(e.turned());
            out.writeDouble(x.evaporationGPS());
            out.writeDouble(x.dripGPS());
            if (x.independent()) {
                out.writeBoolean(x.empty());
                out.writeBoolean(x.strip()!=null);
            }
            if (x.strip()!=null) {
                out.writeUTF(x.strip().mode());
                byte[] body = x.strip().body().save();
                out.writeInt(body.length); out.write(body);
                for (var c : x.columns()) {
                    out.writeDouble(c.vaporRate); out.writeDouble(c.dripRate);
                }
                out.writeInt(crc(bytes.toByteArray(),bytes.size()));
                return Base64.getEncoder().encodeToString(bytes.toByteArray());
            }
            for (var column : x.columns()) {
                byte[] body = legacy ? column.legacy() : column.save();
                if (!legacy) {
                    out.writeDouble(column.vaporRate);
                    out.writeDouble(column.dripRate);
                }
                out.writeInt(body.length);
                out.write(body);
            }
            if (!legacy) {
                byte[] bath = x.independent() ? x.pan().save() : x.medium() == null ? new byte[0] : x.medium().save();
                out.writeInt(bath.length);
                out.write(bath);
            } else if (x.medium() != null) {
                throw new IllegalArgumentException("No legacy frame for a cooking medium");
            }
            out.writeInt(crc(bytes.toByteArray(), bytes.size()));
        } catch (IOException ex) {
            throw new IllegalStateException("Could not write checkpoint", ex);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    private static boolean flag(DataInputStream in) throws IOException {
        int n = in.readUnsignedByte();
        if (n > 1) throw new IllegalArgumentException("Invalid checkpoint flag");
        return n == 1;
    }

    static Experiment load(String encoded) {
        if (encoded.length() > 3_500_000) throw new IllegalArgumentException("Oversized GLAB frame");
        byte[] data = Base64.getDecoder().decode(encoded);
        int end = data.length - 4;
        if (end < 12 || crc(data, end) != ByteBuffer.wrap(data).getInt(end))
            throw new IllegalArgumentException("Checkpoint checksum failed");
        try (var in = new DataInputStream(new ByteArrayInputStream(data, 0, end))) {
            if (in.readInt() != MAGIC) throw new IllegalArgumentException("Expected GLAB");
            int version = in.readInt();
            if (version != 1 && version != VERSION && version != 3 && version != 4) throw new IllegalArgumentException("Unknown GLAB version");
            String food = in.readUTF();
            long seed = in.readInt() & 0xffff_ffffL;
            double mm = in.readDouble();
            var sample = new Experiment.Sample(food, seed, mm, in.readDouble(), in.readInt(), version >= 2 && flag(in), version >= 2 && flag(in));
            if (mm != sample.thicknessMm()) throw new IllegalArgumentException("Inconsistent thickness");
            var exposure = new Experiment.Exposure(in.readDouble(), in.readDouble(), in.readDouble(), flag(in), flag(in));
            double evaporation = in.readDouble(), drip = in.readDouble();
            boolean empty = version == 4 && flag(in);
            boolean strip = version == 3 || version == 4 && flag(in);
            if (strip && empty) throw new IllegalArgumentException("Empty plate with strip");
            if (strip) return StripTrial.read(sample,exposure,in,evaporation,drip,version == 4);
            var columns = new ArrayList<Experiment.Column>();
            if (!empty) for (var expected : sample.project()) {
                double localVapor = version == 1 ? 0 : in.readDouble();
                double localDrip = version == 1 ? 0 : in.readDouble();
                int n = in.readInt();
                if (n < 12 || n > 80_000 || n > in.available())
                    throw new IllegalArgumentException("Invalid GMST length");
                var state = PorousFood.restore(in.readNBytes(n));
                var c = new Experiment.Column(expected.name, state, null, localVapor, localDrip);
                var p = c.profile;
                if (!expected.reference().equals(state.referenceGeometry())
                        || !sample.motion().equals(state.deformation())
                        || !expected.profile.transport().equals(p.transport())
                        || !state.parameters().equals(org.gastronomica.Parameters.defaults())
                        || p.balance().initialKg() != expected.profile.balance().initialKg()
                        || p.balance().initialJ() != expected.profile.balance().initialJ()
                        || p.seconds() != Math.rint(p.seconds())
                        || p.cells().stream().anyMatch(cell ->
                            !cell.material().equals(expected.profile.cells().getFirst().material())))
                    throw new IllegalArgumentException("Region differs from declared sample");
                columns.add(c);
            }
            int size = version >= 2 ? in.readInt() : 0;
            if (size < 0 || size > 4096 || size != in.available())
                throw new IllegalArgumentException("Invalid cooking medium length");
            if (version == 4) {
                var pan = org.gastronomica.PanPool.restore(in.readNBytes(size));
                return new Experiment(sample,exposure,columns,evaporation,drip,pan.medium(),null,pan);
            }
            var medium = size == 0 ? null : org.gastronomica.CookingMedium.restore(in.readNBytes(size));
            if (in.available() != 0) throw new IllegalArgumentException("Trailing GLAB bytes");
            return new Experiment(sample, exposure, columns, evaporation, drip, medium);
        } catch (IOException ex) {
            throw new IllegalArgumentException("Truncated GLAB checkpoint", ex);
        }
    }
}
