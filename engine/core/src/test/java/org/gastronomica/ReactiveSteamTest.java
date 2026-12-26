package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ReactiveSteamTest {
    @Test void reactiveRemovalOfSoluteDoesNotLeaveAnOverpressureAfterHeating() {
        for (int step : new int[]{1, 10}) {
            var ingredients = Ingredients.builtIn();
            var m = new Mixture(new Parameters(step, 1, 1, .06))
                    .add(ingredients.get("sugar"), .025, 20).add(ingredients.get("water"), .005, 20);
            var food = PorousFood.uniform(m, Geometry.slab(.004, .01, 4),
                    Transport.defaults(), MoistureMaterial.defaults());
            var hot = Boundary.air(245, 150, .9, .00001, 0);
            for (int i = 0; i < 250; i += step) {
                var profile = food.advance(step, hot, hot).observe();
                for (var cell : profile.cells()) assertTrue(cell.pressurePa() <= 101325.001);
                assertEquals(0, profile.balance().residualKg(), 1e-10);
                assertEquals(0, profile.balance().residualJ(), 1e-5);
            }
            assertTrue(food.observe().balance().steamKg() > 0);
        }
    }
}
