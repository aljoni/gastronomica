"""Analytical and independently reconstructed controls. No empirical material claims."""
from pathlib import Path
from math import fsum
import runpy
import unittest

amr = runpy.run_path(str(Path(__file__).with_name('column_amr.py')))
Settings = amr['Settings']
adapt = amr['adapt']
evolve = amr['evolve']
solve = amr['solve']


class ColumnChecks(unittest.TestCase):
    def test_gravity_transient_against_closed_form(self):
        # R=1 per second. The top saturation equals the lower void fraction.
        p = Settings(height_m=1/32, void=.5, density_kg_m3=1024,
                     viscosity_Pa_s=1/32, permeability_m2=1/262144,
                     storage_Pa=0, downward_m_s2=1/16)
        previous = None
        for c in (.25, .125, .0625, .03125):
            mesh = [1, 1], [0., .375], [0., .625]
            steps, lost = evolve(mesh, 2, p, -1/16, 2, c)
            self.assertEqual(steps, 4/c)
            s = mesh[1][1]+mesh[2][1]
            error = 1/3 - s
            self.assertGreater(error, 0)
            if previous:
                self.assertTrue(.48 < error/previous < .51)
            previous = error
            for k, share in enumerate((.375, .625), 1):
                self.assertAlmostEqual(mesh[k][0], (1-s)*share, delta=1e-15)
                self.assertAlmostEqual(mesh[k][1], s*share, delta=1e-15)
            kg = p.area_m2 * p.void * p.density_kg_m3 * p.height_m/2
            self.assertAlmostEqual(lost, kg*(1-s)*(1/16)*(1/64), delta=1e-20)

    def test_hydrostatic_nonuniform_exact(self):
        # K dS/dz = rho*g on a stepped grid. Flux must use centre distance.
        p = Settings(height_m=1/8, density_kg_m3=1024, storage_Pa=1024)
        h = [2, 1, 1, 2, 2]
        z = [(sum(h[:i])+.5*w)/64 for i, w in enumerate(h)]
        a = [.5-2*r for r in z]
        b = [.25]*len(h)
        mesh = h, a[:], b[:]
        self.assertEqual(evolve(mesh, 8, p, -2., 1, .8)[1], 0.)
        self.assertEqual(mesh, (h, a, b))

    def test_subdivision_changes_neither_constant_fields_nor_moments(self):
        coarse = amr['initial'](128, 16)
        fine, stats = adapt(coarse, 128, 16, .04, True)
        self.assertGreater(stats[0], 0)
        self.assertEqual(stats[1:], (0, 0, 0, 0, 0, 0))
        self.assertEqual(amr['expanded'](coarse, 128), amr['expanded'](fine, 128))
        self.assertTrue(all(max(x, y) <= 2*min(x, y) for x, y in zip(fine[0], fine[0][1:])))

    def test_merge_pressure_loss_and_both_signed_moments(self):
        # Directly integrate pre/post piecewise constants, length in finest ticks.
        before = [1]*64, [.3, .31]*32, [.1, .095]*32
        after, changes = adapt(before, 64, 16, .3, True)
        _, merged, storage, da, db, abs_da, abs_db = changes
        self.assertEqual(merged, 32)
        self.assertGreater(storage, 0)
        def independent(mesh):
            a, b = amr['expanded'](mesh, 64)
            return (fsum(a), fsum(b),
                    fsum(.5*(x+y)**2 for x, y in zip(a, b)),
                    fsum((i+.5)*x for i, x in enumerate(a)),
                    fsum((i+.5)*y for i, y in enumerate(b)))
        old, now = independent(before), independent(after)
        for i in (0, 1):
            self.assertAlmostEqual(old[i], now[i], delta=1e-14)
        self.assertAlmostEqual(storage, old[2]-now[2], delta=1e-14)
        self.assertAlmostEqual(da, now[3]-old[3], delta=1e-13)
        self.assertAlmostEqual(db, now[4]-old[4], delta=1e-13)
        self.assertEqual(abs_da, -da)
        self.assertEqual(abs_db, db)

    def test_dynamic_conservation_and_replay(self):
        stats, history = solve(64, 16, .08, True, .75)
        self.assertEqual(solve(64, 16, .08, True, .75)[1], history)
        self.assertGreater(stats['merges'], 0)
        self.assertGreater(stats['splits'], 0)
        self.assertGreater(stats['storage_remap_loss_J'], 0)
        self.assertLess(stats['max_mechanical_residual_J'], 1e-16)
        self.assertLess(stats['max_a_error_kg'], 1e-17)
        self.assertLess(stats['max_b_error_kg'], 1e-19)
        for mesh in history:
            self.assertEqual(sum(mesh[0]), 64)
            self.assertTrue(all(max(x, y) <= 2*min(x, y) for x, y in zip(mesh[0], mesh[0][1:])))
            for x, y in zip(mesh[1], mesh[2]):
                self.assertTrue(x >= 0 and y >= 0 and x+y <= 1)

    def test_ordered_diagnostic_uses_cumulative_inventory(self):
        # Transfer half a cell of liquid from the top to the bottom. No passing
        # implies that a full pulse must move from cell eight to cell seven.
        h = [1]*16
        x, y = [.5]*16, [0.]*16
        x[8], y[8] = .375, .125
        a, b = [.5]*16, [0.]*16
        a[0], a[-1] = 1., 0.
        a[7], b[7] = .375, .125
        good = amr['ordered_diagnostic']([(h, x, y), (h, a, b)])
        self.assertEqual(good['peak_relative_L1_B'], 0.)
        self.assertEqual(good['terminal_lower_B_ordered'], 1.)
        a[7], b[7], a[8], b[8] = .5, 0., .375, .125
        bad = amr['ordered_diagnostic']([(h, x, y), (h, a, b)])
        self.assertEqual(bad['terminal_relative_L1_B'], 2.)
        self.assertEqual(bad['terminal_lower_B_mixed'], 0.)

    def test_malformed_inputs_rejected(self):
        for mesh in (([1, 1], [-.2, 0], [.3, 0]), ([1, 1], [.9, 0], [.2, 0]),
                     ([1, 1], [float('nan'), 0], [.2, 0]), ([1, 1], [0], [0])):
            with self.assertRaises(ValueError):
                evolve(mesh, 2, Settings(), 1., 1., .5)
        with self.assertRaises(ValueError):
            solve(48, 16, .04, True, .75)
        with self.assertRaises(ValueError):
            evolve(([1, 1], [0, 0], [1, 1]), 2, Settings(), 1., 1., 1.01)


if __name__ == '__main__':
    unittest.main(verbosity=2)
