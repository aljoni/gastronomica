package org.gastronomica;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Map;
import java.util.zip.CRC32;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.MixtureTest.*;

class CheckpointTest {
    @Test
    void restorationResumesBitForBitWithNondefaultParameters() {
        var first = ScenarioTest.proof(0.5, 0.325, true, true).advance(822.5, ScenarioTest.OVEN);
        var restored = Mixture.restore(first.save());
        assertArrayEquals(first.save(), restored.save());
        assertEquals(first.observe(), restored.observe());
        for (var m : new Mixture[]{first, restored}) {
            m.advance(930, ScenarioTest.OVEN).add(CATALOGUE.get("butter"), .025, 5)
                    .advance(120, new Environment(-20, 4, .00001, .3), Action.STIR, .4);
        }
        assertArrayEquals(first.save(), restored.save());
        assertArrayEquals(new Mixture().save(), Mixture.restore(new Mixture().save()).save());
    }

    @Test
    void rejectsCorruptionTrailingDataUnknownVersionAndInvalidScalar() {
        byte[] state = new Mixture().add(CATALOGUE.get("sugar"), 0.1, 30).save();
        byte[] bad = state.clone();
        bad[23] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> Mixture.restore(bad));
        assertThrows(IllegalArgumentException.class, () -> Mixture.restore(Arrays.copyOf(state, 12)));
        assertThrows(IllegalArgumentException.class, () -> Mixture.restore(withChecksum(Arrays.copyOf(state, state.length + 1))));
        ByteBuffer.wrap(bad).putInt(4, 12345);
        assertThrows(IllegalArgumentException.class, () -> Mixture.restore(withChecksum(bad)));
        ByteBuffer.wrap(state).putDouble(44, Double.NaN);
        assertThrows(IllegalArgumentException.class, () -> Mixture.restore(withChecksum(state)));
    }

    private static byte[] withChecksum(byte[] bytes) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, bytes.length - 4);
        ByteBuffer.wrap(bytes).putInt(bytes.length - 4, (int) crc.getValue());
        return bytes;
    }

    // Simple test extension, a continuous heat input with a cumulative exposure clock.
    private record Heater(String key) implements ProcessModel {
        @Override public Change apply(Observation sample, Step step, double memory) {
            return new Change(Map.of(), 100 * step.seconds(), memory + step.seconds());
        }
    }

    @Test
    void extensionHeatAndMemoryAreEffectiveAndSurviveRestore() {
        var heater = new Heater("heater.100W.v1");
        var added = new Mixture(Parameters.defaults(), heater).add(CATALOGUE.get("water"), 1, 20).rest(10);
        var m = Mixture.restore(added.save(), heater).rest(10);
        assertEquals(20.0, m.observe().modelMemory().get(heater.key()));
        assertEquals(20 + 2000 / 4180., m.observe().temperatureC(), 1e-10);
        assertEquals(2000, m.observe().ledger().heatJ());
        assertThrows(IllegalArgumentException.class, () -> Mixture.restore(m.save()));
        assertThrows(IllegalArgumentException.class, () -> Mixture.restore(m.save(), new Heater("other")));
        assertThrows(IllegalArgumentException.class, () -> new Mixture(Parameters.defaults(), heater, heater));
        assertEquals(15.0, added.combinedWith(m).observe().modelMemory().get(heater.key()));
    }

    @Test
    void extensionCanConserveMassAndChangeSubsequentReactions() {
        ProcessModel model = new ProcessModel() {
            public String key() { return "invert.v1"; }
            public Change apply(Observation x, Step s, double memory) {
                double loss = Math.min(x.kg(SUCROSE), x.kg(WATER) * 19);
                return new Change(Map.of(SUCROSE, -loss, WATER, -loss / 19,
                        GLUCOSE, loss + loss / 19), 0, 0);
            }
        };
        var m = new Mixture(Parameters.defaults(), model).add(CATALOGUE.get("water"), .1, 20)
                .add(CATALOGUE.get("sugar"), .019, 20).rest(1);
        assertEquals(.020, m.observe().kg(GLUCOSE), 1e-14);
        assertEquals(.099, m.observe().kg(WATER), 1e-14);
        assertBalanced(m.observe());
    }

    @Test
    void badModelCannotCommitPartialSteps() {
        ProcessModel faulty = new ProcessModel() {
            public String key() { return "fault.v1"; }
            public Change apply(Observation x, Step s, double memory) {
                return new Change(x.seconds() >= 5 ? Map.of(WATER, .1) : Map.of(), 12, 0);
            }
        };
        var m = new Mixture(Parameters.defaults(), faulty).add(CATALOGUE.get("water"), 1, 20);
        byte[] old = m.save();
        assertThrows(IllegalArgumentException.class, () -> m.rest(10));
        assertArrayEquals(old, m.save());
    }
}
