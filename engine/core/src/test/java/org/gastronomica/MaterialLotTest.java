package org.gastronomica;

import java.util.List;
import java.util.Map;
import org.gastronomica.Immersion.*;
import org.junit.jupiter.api.Test;

import static org.gastronomica.Immersion.Projection.*;
import static org.junit.jupiter.api.Assertions.*;

class MaterialLotTest {
    private static final Ingredients C = Ingredients.builtIn();

    private static Mixture batch(String id, double kg, double t) {
        return new Mixture().add(C.get(id), kg, t);
    }

    private static Mixture prepared() {
        return batch("tomato", .060, 22).add(C.get("salt"), .0005, 22)
                .advance(300, new Environment(95, 2, .000015, .25), Action.STIR, .5);
    }

    private static Immersion vessel() {
        return new Immersion(new Solid(100, .02, .1, .01, 1450, 1700, .05, 16),
                new Law(8, 0, 1, 16, 1e-10, 0, 1.1, .1, .4, 250, false),
                new Liquid(.04, 0, 0, 0, 0, 0, 22));
    }

    @Test void removalMovesTheWholeHistoryAndLeavesOnlyTheClock() {
        var donor = prepared();
        var initial = donor.observe();
        assertTrue(initial.ledger().evaporatedKg() > 0 && initial.ledger().heatJ() > 0);
        var parcel = donor.remove();
        assertEquals(initial, parcel.observe());
        assertEquals(initial, parcel.history().snapshot());
        assertTrue(parcel.history().parents().isEmpty());
        assertEquals(0, donor.observe().massKg());
        assertEquals(initial.seconds(), donor.observe().seconds());
        assertEquals(new Mixture().observe().ledger(), donor.observe().ledger());
        assertThrows(IllegalStateException.class, donor::remove);
        var refill = donor.add(C.get("water"), .1, 10).rest(1).observe();
        assertEquals(initial.seconds() + 1, refill.seconds());
        assertEquals(.1, refill.ledger().inputKg());
        assertEquals(initial, parcel.observe());
    }

    @Test void resumeOnceRestoresCheckpointBytesAndSubsequentEvolution() {
        var donor = prepared();
        var before = donor.save();
        var baseline = Mixture.restore(before);
        var lot = donor.remove();
        var restored = lot.resume();
        assertTrue(lot.consumed());
        assertThrows(IllegalStateException.class, lot::resume);
        assertArrayEquals(before, restored.save());
        var air = new Environment(22, .9, .000005, .3);
        baseline.advance(37.25, air);
        restored.advance(37.25, air);
        assertArrayEquals(baseline.save(), restored.save());
        assertEquals(300, lot.history().snapshot().seconds());
        assertEquals(0, donor.observe().massKg());
    }

    @Test void portionsOwnProportionalLedgersAndBothAncestorsSurviveBlending() {
        var rest = prepared().remove();
        var root = rest.history();
        var full = rest.observe();
        var part = rest.split(.25);
        var quarter = part.observe();
        assertEquals(full.massKg() / 4, quarter.massKg(), 1e-14);
        assertEquals(full.unfrozenEnthalpyJ() / 4, quarter.unfrozenEnthalpyJ(), 1e-9);
        assertEquals(full.seconds(), quarter.seconds());
        assertEquals(full.ledger().evaporatedKg() / 4, quarter.ledger().evaporatedKg());
        assertEquals(full.ledger().heatJ() / 4, quarter.ledger().heatJ());
        assertEquals(List.of(root), part.history().parents());
        assertEquals(List.of(root), rest.history().parents());
        assertEquals(MaterialLot.Operation.PORTION, part.history().operation());
        assertEquals(MaterialLot.Operation.REMAINDER, rest.history().operation());
        assertEquals(full, root.snapshot());
        var parents = List.of(rest.history(), part.history());
        var combined = rest.combine(part);
        assertEquals(parents, combined.history().parents());
        assertThrows(UnsupportedOperationException.class, () -> combined.history().parents().clear());
        assertEquals(full.unfrozenEnthalpyJ(), combined.observe().unfrozenEnthalpyJ(), 1e-8);
        assertEquals(full.massKg(), combined.observe().massKg(), 1e-14);
        assertEquals(0, combined.observe().ledger().residualKg(full.massKg()), 1e-14);
        assertEquals(quarter, part.history().snapshot());
        assertTrue(rest.consumed() && part.consumed());
        assertThrows(IllegalStateException.class, part::observe);
        assertThrows(IllegalStateException.class, () -> rest.split(.5));
        assertThrows(IllegalStateException.class, () -> combined.combine(part));
        assertFalse(combined.consumed());
    }

    @Test void invalidSplitSelfBlendAndIncompatibleParametersLeaveBothOwnersUsable() {
        var a = batch("water", .01, 30).remove();
        var b = new Mixture(new Parameters(2, 1, 1, .06)).add(C.get("water"), .04, 20).remove();
        var x = a.history();
        var y = b.history();
        assertThrows(IllegalArgumentException.class, () -> a.split(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> a.split(1));
        assertThrows(IllegalArgumentException.class, () -> a.combine(a));
        assertThrows(IllegalArgumentException.class, () -> a.combine(b));
        assertEquals(x, a.history());
        assertEquals(y, b.history());
        assertEquals(x.snapshot(), a.observe());
        assertEquals(y.snapshot(), b.observe());
    }

    @Test void mixedTemperatureBrineBalancesOnceAndCannotEnterASecondBath() {
        var warm = batch("water", .03, 80).rest(2).remove();
        var cool = batch("water", .01, 20).rest(9).remove();
        var blend = warm.combine(cool);
        assertEquals(65, blend.observe().temperatureC(), 1e-12);
        assertEquals(9, blend.observe().seconds());
        var salt = batch("salt", .001, 22).remove();
        var brine = blend.combine(salt);
        var donor = brine.observe();
        var p = vessel();
        p.advance(1.25, 90, 2);
        var before = p.read();
        p.receive(brine, 0, BRINE);
        var after = p.read();
        assertTrue(brine.consumed());
        assertEquals(before.shells(), after.shells());
        assertEquals(before.seconds(), after.seconds());
        assertEquals(before.storedKg() + .041, after.storedKg(), 1e-14);
        assertEquals(before.storedJ() + donor.unfrozenEnthalpyJ(), after.storedJ(), 1e-9);
        assertEquals(0, after.maxSpeciesErrorKg(), 1e-14);
        assertEquals(.001, after.bath().saltKg(), 1e-14);
        var other = vessel();
        var original = other.read();
        assertThrows(IllegalStateException.class, () -> other.receive(brine, 0, BRINE));
        assertEquals(original, other.read());
        assertTrue(other.admissions().isEmpty());
    }

    private static void reject(Immersion p, MaterialLot parcel, double acid, Projection policy) {
        var before = p.read();
        var admissions = List.copyOf(p.admissions());
        var prior = parcel.history();
        assertThrows(IllegalArgumentException.class, () -> p.receive(parcel, acid, policy));
        assertEquals(before, p.read());
        assertEquals(admissions, p.admissions());
        assertFalse(parcel.consumed());
        assertEquals(prior, parcel.history());
        assertEquals(prior.snapshot(), parcel.observe());
    }

    @Test void explicitProjectionCarriesPreparedHistoryAndBooksCurrentEnergyOnly() {
        var p = vessel();
        p.advance(3.5, 90, 2);
        var lot = prepared().remove();
        var b = lot.observe();
        reject(p, lot, 0, BRINE);
        reject(p, lot, b.kg(Component.OTHER) * 2, SUSPENSION);
        double acid = .00036;
        var before = p.read();
        p.receive(lot, acid, SUSPENSION);
        var admitted = p.admissions();
        assertEquals(1, admitted.size());
        var entry = admitted.getFirst();
        assertEquals(3.5, entry.seconds());
        assertEquals(SUSPENSION, entry.projection());
        assertEquals(b, entry.history().snapshot());
        assertEquals(b.massKg(), entry.liquid().kg(), 1e-14);
        assertEquals(b.unfrozenEnthalpyJ(), entry.liquid().joules(), 1e-9);
        assertEquals(acid, entry.liquid().acidKg());
        assertEquals(before.inputJ() + b.unfrozenEnthalpyJ(), p.read().inputJ(), 1e-9);
        assertEquals(before.storedKg() + b.massKg(), p.read().storedKg(), 1e-14);
        assertThrows(UnsupportedOperationException.class, admitted::clear);
        assertThrows(UnsupportedOperationException.class, () -> entry.history().snapshot().compositionKg().clear());
        assertTrue(lot.consumed());
        p.advance(20, 90, 2);
        p.receive(batch("water", .01, 18).remove(), 0, BRINE);
        assertEquals(1, admitted.size());
        assertEquals(2, p.admissions().size());
        assertEquals(entry, p.admissions().getFirst());
        assertEquals(0, p.read().energyErrorJ(), 1e-7);
        reject(p, batch("water", 100, 22).remove(), 0, BRINE);
    }

    @Test void unsupportedPhasesFermentationAndExtensionMemoryNeverDisappearInProjection() {
        var p = vessel();
        var slurry = batch("water", .05, 30).add(C.get("yeast"), .001, 30);
        var ferment = slurry.copy().add(C.get("glucose"), .002, 30).rest(120);
        assertTrue(ferment.observe().kg(Component.ETHANOL) > 0);
        var memory = new ProcessModel() {
            public String key() { return "exposure"; }
            public Change apply(Observation ignored, Step step, double old) {
                return new Change(Map.of(), 0, old + step.seconds());
            }
        };
        var tracked = new Mixture(Parameters.defaults(), memory).add(C.get("water"), .03, 20).rest(2);
        var lots = List.of(batch("water", .01, -5), batch("butter", .01, 5), batch("butter", .01, 65),
                batch("milk", .05, 4), batch("oil", .01, 80), slurry, ferment, tracked);
        for (var donor : lots) {
            var bytes = donor.save();
            var lot = donor.remove();
            reject(p, lot, 0, BRINE);
            reject(p, lot, 0, SUSPENSION);
            assertArrayEquals(bytes, lot.resume().save());
        }
    }

    @Test void unsupportedSaltLoadingRejectsAdmissionAndConcentrationWithoutPartialState() {
        var heavy = batch("water", .01, 22).add(C.get("salt"), .004, 22).remove();
        var p = vessel();
        reject(p, heavy, 0, BRINE);
        reject(p, heavy, 0, SUSPENSION);
        var edge = new Immersion(new Solid(100, .02, .1, .01, 1450, 1700, .05, 16),
                new Law(8, 0, 1, 16, 1e-10, 0, 1.1, 0, .4, 250, false),
                new Liquid(.04, 0, .014, 0, 0, 0, 22));
        var before = edge.read();
        var failure = assertThrows(IllegalStateException.class, () -> edge.advance(5, 90, 2));
        assertTrue(failure.getMessage().contains("dissolved-only"));
        assertEquals(before, edge.read());
        edge.receive(batch("water", .02, 22).remove(), 0, BRINE);
        edge.advance(5, 90, 2);
        assertEquals(.014, edge.read().bath().saltKg(), 1e-14);
        assertEquals(0, edge.read().energyErrorJ(), 1e-7);
    }

    @Test void dividedPopulationsCanEvolveBeforeReunitingAtOneInstant() {
        var cool = batch("egg_white", .048, 12).remove();
        var hot = cool.split(.25);
        var branched = hot.history();
        var heat = new Environment(96, 2, .00001, .4);
        assertThrows(IllegalArgumentException.class, () -> hot.advance(90, heat, Action.REST, .5));
        assertSame(branched, hot.history());
        hot.advance(180, heat, Action.STIR, .4);
        cool.advance(180, Environment.insulated(), Action.REST, 0);
        assertEquals(new MaterialLot.Exposure(180, heat, Action.STIR, .4), hot.history().exposure().orElseThrow());
        assertSame(branched, hot.history().parents().getFirst());
        var a = hot.observe();
        var b = cool.observe();
        assertTrue(a.texture().denatured() > b.texture().denatured());
        assertTrue(a.ledger().evaporatedKg() > 0);
        var joint = cool.combine(hot);
        var j = joint.observe();
        assertEquals(List.of(cool.history(), hot.history()), joint.history().parents());
        assertEquals(180, j.seconds());
        assertEquals(.048, j.massKg() + j.ledger().evaporatedKg(), 1e-12);
        assertEquals(a.unfrozenEnthalpyJ() + b.unfrozenEnthalpyJ(), j.unfrozenEnthalpyJ(), 1e-8);
        assertEquals(a.kg(Component.PROTEIN) * a.texture().denatured()
                + b.kg(Component.PROTEIN) * b.texture().denatured(),
                j.kg(Component.PROTEIN) * j.texture().denatured(), 1e-14);
        assertEquals(b, joint.history().parents().getFirst().snapshot());
        assertEquals(a, joint.history().parents().getLast().snapshot());
    }

    @Test void acceptedImportsAtSpecificCapacityLimitRemainReadable() {
        var p = vessel();
        p.add(new Liquid(.04, 0, 0, 0, .001, 5, 22));
        p.add(new Liquid(.04, 0, 0, 0, .009, 45, 22));
        assertEquals(50, p.read().bath().fixedJK());
        assertEquals(0, p.read().energyErrorJ(), 1e-8);
        assertThrows(IllegalArgumentException.class, () -> new Liquid(.04, 0, 0, 0, .009, 45.01, 22));
        assertThrows(IllegalArgumentException.class, () -> new Liquid(.04, 0, 0, 0, 0, Double.MIN_VALUE, 22));
    }
}
