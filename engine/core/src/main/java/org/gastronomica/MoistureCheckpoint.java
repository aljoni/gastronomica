package org.gastronomica;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

final class MoistureCheckpoint {
    private static final int MAGIC = 0x474d5354; // GMST
    private MoistureCheckpoint() {}

    private static int crc(byte[] data, int size) {
        var c = new CRC32();
        c.update(data, 0, size);
        return (int) c.getValue();
    }

    static byte[] save(PorousFood state, boolean legacy) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(MAGIC);
            int version = legacy ? 1 : state.aerated() ? 4 : state.totals.lipid > 0 ? 3 : 2;
            if (!state.referenceGrid.facePositionsM().isEmpty()) {
                if (legacy || state.aerated())
                    throw new IllegalStateException("Nonuniform slab requires GMST 5 without aeration");
                version = 5;
            }
            out.writeInt(version);
            out.writeUTF(state.referenceGrid.kind().name());
            out.writeDouble(state.referenceGrid.lengthM());
            out.writeDouble(state.referenceGrid.scale());
            out.writeInt(state.referenceGrid.cells());
            if (version == 5) for (double face : state.referenceGrid.facePositionsM()) out.writeDouble(face);
            if (!legacy) {
                out.writeDouble(state.deformation.collapse());
                out.writeDouble(state.deformation.areaExponent());
                out.writeBoolean(state.completeDose);
            }
            out.writeDouble(state.transport.diffusivity60M2PerS());
            out.writeDouble(state.transport.activationJPerMol());
            out.writeDouble(state.transport.conductivityWPerMK());
            out.writeByte(state.transport.transformations() ? 1 : 0);
            out.writeDouble(state.totals.seconds);
            out.writeDouble(state.totals.initialKg);
            out.writeDouble(state.totals.initialJ);
            out.writeDouble(state.totals.lowHeat);
            out.writeDouble(state.totals.highHeat);
            out.writeDouble(state.totals.evaporated);
            out.writeDouble(state.totals.condensed);
            out.writeDouble(state.totals.steam);
            out.writeDouble(state.totals.vaporJ);
            out.writeDouble(state.totals.drip);
            out.writeDouble(state.totals.dripJ);
            out.writeDouble(state.totals.internalVapor);
            out.writeDouble(state.totals.internalLiquid);
            out.writeDouble(state.totals.gasKg);
            out.writeDouble(state.totals.gasJ);
            out.writeDouble(state.totals.conversion);
            if (!legacy) {
                var t = state.totals;
                out.writeDouble(t.link);
                out.writeDouble(t.edge);
                out.writeDouble(t.lowAreaTime);
                out.writeDouble(t.highAreaTime);
                out.writeDouble(t.lowDrip);
                out.writeDouble(t.highDrip);
                out.writeDouble(t.lowDripJ);
                out.writeDouble(t.highDripJ);
                if (version >= 3) {
                    out.writeDouble(t.lipid);
                    out.writeDouble(t.lipidJ);
                }
            }
            for (int i = 0; i < state.cells.length; i++) {
                var m = state.materials.get(i);
                out.writeDouble(m.proteinSites());
                out.writeDouble(m.fibreSites());
                out.writeDouble(m.starchSites());
                out.writeDouble(m.gelSites());
                out.writeDouble(m.affinity());
                out.writeDouble(m.matrixSolubility());
                out.writeDouble(m.gasConnectivity());
                out.writeDouble(m.permeabilityM2());
                out.writeDouble(m.modulusPa());
                out.writeDouble(m.wetCapacity());
                out.writeDouble(m.capacityDrop());
                out.writeDouble(m.midpointC());
                out.writeDouble(m.slopePerK());
                var cell = state.cells[i];
                out.writeDouble(cell.temperatureC);
                out.writeDouble(state.peaks[i]);
                if (!legacy) {
                    out.writeDouble(state.initialWater[i]);
                    out.writeDouble(state.decomposition[i]);
                }
                var data = Checkpoint.save(state.parameters, List.of(), PorousFood.reference(cell));
                out.writeInt(data.length);
                out.write(data);
            }
            if (version == 4) {
                for (int i = 0; i < state.cells.length; i++) {
                    out.writeDouble(state.aeration.volume[i]);
                    out.writeDouble(state.aeration.set[i]);
                }
            }
            out.writeInt(crc(bytes.toByteArray(), bytes.size()));
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static PorousFood read(byte[] data) {
        if (data == null || data.length < 12 || data.length > 400000)
            throw new IllegalArgumentException("Bad GMST length");
        int end = data.length - 4;
        if (crc(data, end) != ByteBuffer.wrap(data).getInt(end))
            throw new IllegalArgumentException("GMST CRC mismatch");
        try (var in = new DataInputStream(new ByteArrayInputStream(data, 0, end))) {
            if (in.readInt() != MAGIC) throw new IllegalArgumentException("Expected GMST");
            int version = in.readInt();
            if (version < 1 || version > 5) throw new IllegalArgumentException("Unknown GMST version");
            var kind = Geometry.Kind.valueOf(in.readUTF());
            double length = in.readDouble(), scale = in.readDouble();
            int size = in.readInt();
            List<Double> faces = List.of();
            if (version == 5) {
                if (kind != Geometry.Kind.SLAB || size < 2 || size > 512)
                    throw new IllegalArgumentException("GMST 5 requires a slab with 2–512 cells");
                faces = new ArrayList<>(size + 1);
                for (int i = 0; i <= size; i++) faces.add(in.readDouble());
            }
            var grid = new Geometry(kind, length, scale, size, faces);
            var motion = version >= 2 ? new Deformation(in.readDouble(), in.readDouble()) : Deformation.fixed();
            int complete = version >= 2 ? in.readUnsignedByte() : 0;
            if (complete > 1) throw new IllegalArgumentException("Bad exposure history flag");
            double d = in.readDouble(), e = in.readDouble(), k = in.readDouble();
            int flag = in.readUnsignedByte();
            if (flag > 1) throw new IllegalArgumentException("Invalid transformation flag");
            var transport = new Transport(d, e, k, flag == 1);
            var a = new PorousFood.Totals();
            a.seconds = in.readDouble();
            a.initialKg = in.readDouble();
            a.initialJ = in.readDouble();
            a.lowHeat = in.readDouble();
            a.highHeat = in.readDouble();
            a.evaporated = in.readDouble();
            a.condensed = in.readDouble();
            a.steam = in.readDouble();
            a.vaporJ = in.readDouble();
            a.drip = in.readDouble();
            a.dripJ = in.readDouble();
            a.internalVapor = in.readDouble();
            a.internalLiquid = in.readDouble();
            a.gasKg = in.readDouble();
            a.gasJ = in.readDouble();
            a.conversion = in.readDouble();
            if (version >= 2) {
                a.link = in.readDouble();
                a.edge = in.readDouble();
                a.lowAreaTime = in.readDouble();
                a.highAreaTime = in.readDouble();
                a.lowDrip = in.readDouble();
                a.highDrip = in.readDouble();
                a.lowDripJ = in.readDouble();
                a.highDripJ = in.readDouble();
                if (version >= 3) {
                    a.lipid = in.readDouble();
                    a.lipidJ = in.readDouble();
                    if (version == 3 && !(a.lipid > 0)) throw new IllegalArgumentException("Missing lipid loss in GMST 3");
                }
            }
            var cells = new Batch[grid.cells()];
            var peaks = new double[cells.length];
            var water = new double[cells.length];
            var dose = new double[cells.length];
            var materials = new ArrayList<MoistureMaterial>();
            Parameters parameters = null;
            for (int i = 0; i < cells.length; i++) {
                materials.add(new MoistureMaterial(in.readDouble(), in.readDouble(), in.readDouble(),
                        in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble(),
                        in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble()));
                double t = in.readDouble();
                peaks[i] = in.readDouble();
                if (version >= 2) {
                    water[i] = Checks.range("reference water kg", in.readDouble(), 0, 3000.000001 * grid.volumeM3(i));
                    dose[i] = Checks.range("exposure", in.readDouble(), 0, 1);
                }
                int n = in.readInt();
                if (n < 12 || n > 8192) throw new IllegalArgumentException("Bad GMST cell size");
                var frame = Checkpoint.read(in.readNBytes(n), List.of());
                Batch b = frame.batch();
                if (b.temperatureC != 0 || b.surfaceC != 0 || (parameters != null && !parameters.equals(frame.parameters())))
                    throw new IllegalArgumentException("Inconsistent GMST cell frame");
                parameters = frame.parameters();
                b.temperatureC = b.surfaceC = t;
                cells[i] = b;
            }
            var state = new PorousFood(grid, parameters, transport, materials, cells, peaks, a);
            state.deformation = motion;
            state.completeDose = complete == 1 || version == 1 && a.seconds == 0;
            // An older fixed grid has no initial water inventory. Never infer it
            // from the current mass after redistribution and drying.
            if (version >= 2 || a.seconds > 0) state.initialWater = water;
            state.decomposition = dose;
            state.grid = motion.update(grid, state.initialWater, cells);
            if (version == 4) {
                if (!motion.equals(Deformation.fixed())) throw new IllegalArgumentException("Mixed deformation laws");
                var expansion = new Aeration(grid, cells);
                for (int i = 0; i < cells.length; i++) {
                    expansion.volume[i] = Checks.range("cell volume", in.readDouble(), Double.MIN_NORMAL, 200);
                    double current = expansion.set[i];
                    expansion.set[i] = Checks.range("thermal setting", in.readDouble(), current, a.seconds == 0 ? current : 1);
                    if (a.seconds == 0 && expansion.volume[i] != grid.volumeM3(i))
                        throw new IllegalArgumentException("Initial volume mismatch");
                }
                state.aeration = expansion;
                if (a.seconds > 0) state.grid = expansion.geometry(grid);
            }
            if (in.available() != 0) throw new IllegalArgumentException("Unexpected trailing GMST data");
            state.validate();
            return state;
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid GMST checkpoint", e);
        }
    }
}
