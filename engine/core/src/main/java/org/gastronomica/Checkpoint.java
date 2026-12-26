package org.gastronomica;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.zip.CRC32;

import static org.gastronomica.Checks.range;
import static org.gastronomica.Component.*;

/** The order of the fields and component ordinals is part of format version 1. */
final class Checkpoint {
    private static final int MAGIC = 0x47415354; // GAST
    private static final int VERSION = 1;

    private Checkpoint() {}

    record Saved(Parameters parameters, Batch batch) {}

    static byte[] save(Parameters p, List<ProcessModel> extensions, Batch b) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeDouble(p.maxStepSeconds());
            out.writeDouble(p.fermentationScale());
            out.writeDouble(p.browningScale());
            out.writeDouble(p.dryingScale());
            out.writeInt(extensions.size());
            for (int i = 0; i < extensions.size(); i++) {
                out.writeUTF(extensions.get(i).key());
                out.writeDouble(b.memory[i]);
            }
            for (Component c : Component.values()) out.writeDouble(b.kg(c));
            out.writeDouble(b.seconds);
            out.writeDouble(b.temperatureC);
            out.writeDouble(b.surfaceC);
            out.writeDouble(b.iceKg);
            out.writeDouble(b.glutenKg);
            out.writeDouble(b.coagulableKg);
            out.writeDouble(b.yeastKg);
            out.writeDouble(b.emulsifierKg);
            out.writeDouble(b.susceptibleKg);
            out.writeDouble(b.buffer);
            out.writeDouble(b.ph);
            out.writeDouble(b.particleSizeM);
            out.writeDouble(b.specificVolume);
            out.writeDouble(b.umamiKg);
            out.writeDouble(b.fatMeltC);
            out.writeDouble(b.denaturationC);
            out.writeDouble(b.uniformity);
            out.writeDouble(b.hydration);
            out.writeDouble(b.gluten);
            out.writeDouble(b.gelatinized);
            out.writeDouble(b.denatured);
            out.writeDouble(b.coagulated);
            out.writeDouble(b.dispersed);
            out.writeDouble(b.skin);
            out.writeDouble(b.degradation);
            out.writeDouble(b.inputKg);
            out.writeDouble(b.evaporatedKg);
            out.writeDouble(b.ventedKg);
            out.writeDouble(b.drainedKg);
            out.writeDouble(b.skimmedKg);
            out.writeDouble(b.generatedCo2Kg);
            out.writeDouble(b.heatJ);
            out.writeDouble(b.vaporEnthalpyJ);
            out.writeInt(crc(bytes.toByteArray(), bytes.size()));
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not encode mixture", e);
        }
    }

    static Saved read(byte[] data, List<ProcessModel> extensions) {
        if (data == null || data.length < 12 || data.length > 8192) {
            throw new IllegalArgumentException("Bad checkpoint length");
        }
        int end = data.length - 4;
        if (crc(data, end) != ByteBuffer.wrap(data).getInt(end)) {
            throw new IllegalArgumentException("Checkpoint CRC mismatch");
        }
        try (var in = new DataInputStream(new ByteArrayInputStream(data, 0, end))) {
            if (in.readInt() != MAGIC) throw new IllegalArgumentException("Expected GAST checkpoint");
            int version = in.readInt();
            if (version != VERSION) throw new IllegalArgumentException("Unsupported state version " + version);
            var parameters = new Parameters(in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble());
            if (in.readInt() != extensions.size() || extensions.size() > 64) {
                throw new IllegalArgumentException("Wrong number of process models");
            }
            var b = new Batch();
            b.memory = new double[extensions.size()];
            for (int i = 0; i < extensions.size(); i++) {
                String key = in.readUTF();
                if (!key.equals(extensions.get(i).key())) {
                    throw new IllegalArgumentException("Expected model " + key + " at index " + i);
                }
                b.memory[i] = in.readDouble();
            }
            for (Component c : Component.values()) b.setKg(c, in.readDouble());
            b.seconds = in.readDouble();
            b.temperatureC = in.readDouble();
            b.surfaceC = in.readDouble();
            b.iceKg = in.readDouble();
            b.glutenKg = in.readDouble();
            b.coagulableKg = in.readDouble();
            b.yeastKg = in.readDouble();
            b.emulsifierKg = in.readDouble();
            b.susceptibleKg = in.readDouble();
            b.buffer = in.readDouble();
            b.ph = in.readDouble();
            b.particleSizeM = in.readDouble();
            b.specificVolume = in.readDouble();
            b.umamiKg = in.readDouble();
            b.fatMeltC = in.readDouble();
            b.denaturationC = in.readDouble();
            b.uniformity = in.readDouble();
            b.hydration = in.readDouble();
            b.gluten = in.readDouble();
            b.gelatinized = in.readDouble();
            b.denatured = in.readDouble();
            b.coagulated = in.readDouble();
            b.dispersed = in.readDouble();
            b.skin = in.readDouble();
            b.degradation = in.readDouble();
            b.inputKg = in.readDouble();
            b.evaporatedKg = in.readDouble();
            b.ventedKg = in.readDouble();
            b.drainedKg = in.readDouble();
            b.skimmedKg = in.readDouble();
            b.generatedCo2Kg = in.readDouble();
            b.heatJ = in.readDouble();
            b.vaporEnthalpyJ = in.readDouble();
            if (in.available() != 0) throw new IllegalArgumentException("Unexpected trailing state");
            validate(b);
            return new Saved(parameters, b);
        } catch (IOException e) {
            throw new IllegalArgumentException("Truncated or invalid checkpoint", e);
        }
    }

    private static int crc(byte[] bytes, int end) {
        var crc = new CRC32();
        crc.update(bytes, 0, end);
        return (int) crc.getValue();
    }

    // Checked at API transaction boundaries as well as during decoding.
    static void validate(Batch b) {
        range("inputKg", b.inputKg, 0, 1e6);
        double epsilon = Math.max(1e-18, b.inputKg * 1e-10);
        double budget = b.inputKg + epsilon;
        for (Component c : Component.values()) range(c.name(), b.kg(c), 0, budget);
        for (double value : b.memory) range("memory", value, -1e12, 1e12);
        range("seconds", b.seconds, 0, 1e12);
        range("temperatureC", b.temperatureC, -60.000001, 350.000001);
        range("surfaceC", b.surfaceC, -60.000001, 350.000001);
        range("iceKg", b.iceKg, 0, b.kg(WATER));
        if ((b.temperatureC < -1e-8 && b.liquidWaterKg() > epsilon)
                || (b.temperatureC > 1e-8 && b.iceKg > epsilon)
                || (b.temperatureC > 100.000001 && b.kg(WATER) > epsilon)) {
            throw new IllegalArgumentException("Inconsistent water phase and temperature");
        }
        range("glutenKg", b.glutenKg, 0, b.kg(PROTEIN) + epsilon);
        range("coagulableKg", b.coagulableKg, 0, b.kg(PROTEIN) + epsilon);
        range("emulsifierKg", b.emulsifierKg, 0, b.kg(PROTEIN) + b.kg(FAT) + epsilon);
        range("susceptibleKg", b.susceptibleKg, 0, b.kg(STARCH) + epsilon);
        range("yeastKg", b.yeastKg, 0, budget);
        range("umamiKg", b.umamiKg, 0, budget);
        range("buffer", b.buffer, 0, 10 * budget);
        range("ph", b.ph, 0, 14);
        range("particleSizeM", b.particleSizeM, 1e-9, 1);
        range("specificVolume", b.specificVolume, 1.0 / 5000, 1);
        range("fatMeltC", b.fatMeltC, -100, 100);
        range("denaturationC", b.denaturationC, 20, 150);
        range("uniformity", b.uniformity, 0, 1);
        range("hydration", b.hydration, 0, 1);
        range("gluten", b.gluten, 0, 1);
        range("gelatinized", b.gelatinized, 0, 1);
        range("denatured", b.denatured, 0, 1);
        range("coagulated", b.coagulated, 0, 1);
        range("dispersed", b.dispersed, 0, 1);
        range("skin", b.skin, 0, 1);
        range("degradation", b.degradation, 0, 1);
        if (b.coagulated > b.denatured + 1e-12 ||
                b.denatured * b.kg(PROTEIN) > b.coagulableKg + epsilon) {
            throw new IllegalArgumentException("Inconsistent protein fractions");
        }
        range("evaporatedKg", b.evaporatedKg, 0, budget);
        range("ventedKg", b.ventedKg, 0, budget);
        range("drainedKg", b.drainedKg, 0, budget);
        range("skimmedKg", b.skimmedKg, 0, budget);
        range("generatedCo2Kg", b.generatedCo2Kg, 0, budget);
        range("heatJ", b.heatJ, -1e24, 1e24);
        range("vaporEnthalpyJ", b.vaporEnthalpyJ, 0, 3e6 * budget);
        if (Math.abs(b.ledger().residualKg(b.massKg())) > epsilon ||
                Math.abs(b.generatedCo2Kg - b.ventedKg - b.kg(CO2)) > epsilon) {
            throw new IllegalArgumentException("Mass or gas ledger does not balance");
        }
    }
}
