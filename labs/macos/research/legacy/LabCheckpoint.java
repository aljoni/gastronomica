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
    private static final int VERSION = 1;

    private static int crc(byte[] data, int n) {
        var crc = new CRC32();
        crc.update(data, 0, n);
        return (int) crc.getValue();
    }

    static String save(Experiment x) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            var s = x.sample();
            var e = x.exposure();
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeUTF(s.food());
            out.writeInt((int) s.seed());
            out.writeDouble(s.thicknessMm());
            out.writeDouble(s.initialC());
            out.writeInt(s.cells());
            out.writeDouble(e.panC());
            out.writeDouble(e.ambientC());
            out.writeDouble(e.h());
            out.writeBoolean(e.onPan());
            out.writeBoolean(e.turned());
            out.writeDouble(x.evaporationGPS());
            out.writeDouble(x.dripGPS());
            for (var column : x.columns()) {
                byte[] body = column.save();
                out.writeInt(body.length);
                out.write(body);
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
        if (encoded.length() > 320_000) throw new IllegalArgumentException("Oversized GLAB frame");
        byte[] data = Base64.getDecoder().decode(encoded);
        int end = data.length - 4;
        if (end < 12 || crc(data, end) != ByteBuffer.wrap(data).getInt(end))
            throw new IllegalArgumentException("Checkpoint checksum failed");
        try (var in = new DataInputStream(new ByteArrayInputStream(data, 0, end))) {
            if (in.readInt() != MAGIC || in.readInt() != VERSION)
                throw new IllegalArgumentException("Expected GLAB v1");
            String food = in.readUTF();
            long seed = in.readInt() & 0xffff_ffffL;
            double mm = in.readDouble();
            var sample = new Experiment.Sample(food, seed, mm, in.readDouble(), in.readInt());
            if (mm != sample.thicknessMm()) throw new IllegalArgumentException("Inconsistent thickness");
            var exposure = new Experiment.Exposure(in.readDouble(), in.readDouble(), in.readDouble(), flag(in), flag(in));
            double evaporation = in.readDouble(), drip = in.readDouble();
            var columns = new ArrayList<Experiment.Column>();
            for (var expected : sample.project()) {
                int n = in.readInt();
                if (n < 12 || n > 80_000 || n > in.available())
                    throw new IllegalArgumentException("Invalid GMST length");
                var state = PorousFood.restore(in.readNBytes(n));
                var c = new Experiment.Column(expected.name, state);
                var p = c.profile;
                if (!expected.profile.geometry().equals(p.geometry())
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
            if (in.available() != 0) throw new IllegalArgumentException("Trailing GLAB bytes");
            return new Experiment(sample, exposure, columns, evaporation, drip);
        } catch (IOException ex) {
            throw new IllegalArgumentException("Truncated GLAB checkpoint", ex);
        }
    }
}
