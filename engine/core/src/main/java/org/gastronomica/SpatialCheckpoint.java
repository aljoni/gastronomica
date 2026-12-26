package org.gastronomica;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.zip.CRC32;

/** Spatial version 1 wraps unchanged GAST cell frames with a bounded, checksummed header. */
final class SpatialCheckpoint {
    private static final int MAGIC = 0x47535054; // GSPT
    private SpatialCheckpoint() {}

    private static int crc(byte[] bytes, int size) {
        var crc = new CRC32();
        crc.update(bytes, 0, size);
        return (int) crc.getValue();
    }

    static byte[] save(SpatialFood f) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(MAGIC);
            out.writeInt(1);
            out.writeUTF(f.geometry.kind().name());
            out.writeDouble(f.geometry.lengthM());
            out.writeDouble(f.geometry.scale());
            out.writeInt(f.cells.length);
            out.writeDouble(f.transport.diffusivity60M2PerS());
            out.writeDouble(f.transport.activationJPerMol());
            out.writeDouble(f.transport.conductivityWPerMK());
            out.writeBoolean(f.transport.transformations());
            var a = f.totals;
            for (double x : new double[]{a.seconds, a.initialKg, a.initialJ, a.lowHeat, a.highHeat,
                    a.lowEvap, a.highEvap, a.boiled, a.vaporJ, a.gasKg, a.gasJ, a.conversion}) out.writeDouble(x);
            for (var cell : f.cells) {
                byte[] frame = Checkpoint.save(f.parameters, List.of(), cell);
                out.writeInt(frame.length);
                out.write(frame);
            }
            out.writeInt(crc(bytes.toByteArray(), bytes.size()));
            return bytes.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot save spatial profile", ex);
        }
    }

    static SpatialFood read(byte[] bytes) {
        if (bytes == null || bytes.length < 12 || bytes.length > 250000) {
            throw new IllegalArgumentException("Bad spatial checkpoint length");
        }
        int end = bytes.length - 4;
        if (crc(bytes, end) != ByteBuffer.wrap(bytes).getInt(end)) {
            throw new IllegalArgumentException("Spatial CRC mismatch");
        }
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes, 0, end))) {
            if (in.readInt() != MAGIC || in.readInt() != 1) throw new IllegalArgumentException("Expected GSPT v1");
            var geometry = new Geometry(Geometry.Kind.valueOf(in.readUTF()), in.readDouble(), in.readDouble(), in.readInt());
            var transport = new Transport(in.readDouble(), in.readDouble(), in.readDouble(), in.readBoolean());
            var a = new SpatialFood.Totals();
            a.seconds = in.readDouble();
            a.initialKg = in.readDouble();
            a.initialJ = in.readDouble();
            a.lowHeat = in.readDouble();
            a.highHeat = in.readDouble();
            a.lowEvap = in.readDouble();
            a.highEvap = in.readDouble();
            a.boiled = in.readDouble();
            a.vaporJ = in.readDouble();
            a.gasKg = in.readDouble();
            a.gasJ = in.readDouble();
            a.conversion = in.readDouble();
            Batch[] cells = new Batch[geometry.cells()];
            Parameters parameters = null;
            for (int i = 0; i < cells.length; i++) {
                int size = in.readInt();
                if (size != 432) throw new IllegalArgumentException("Expected GAST v1 without extensions");
                var record = Checkpoint.read(in.readNBytes(size), List.of());
                if (i > 0 && !record.parameters().equals(parameters)) throw new IllegalArgumentException("Inconsistent cells");
                parameters = record.parameters();
                cells[i] = record.batch();
            }
            if (in.available() != 0) throw new IllegalArgumentException("Trailing spatial state");
            var food = new SpatialFood(geometry, transport, parameters, cells, a);
            food.validate();
            return food;
        } catch (IOException e) {
            throw new IllegalArgumentException("Truncated spatial checkpoint", e);
        }
    }
}
