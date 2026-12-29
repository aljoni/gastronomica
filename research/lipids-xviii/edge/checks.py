"""Offline tests. No internet, random sampling, fixture update or plotted-data inference."""
import csv
import math
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import records as r
from capillary import shape, fixed_volume, root, change_gap
from hydrostatic import bridge
from first import ridge, reach, coarsen, front, primed


class Meniscus(unittest.TestCase):
    def test_exact(self):
        for a, h in [(.005, .0008), (.008, .0002)]:
            s = shape(a, h, 90., r.G)
            self.assertAlmostEqual(s.volume, math.pi*a*a*h, delta=1e-20)
            self.assertAlmostEqual(s.pressure, r.G/a, delta=1e-10)
            self.assertAlmostEqual(s.force, -math.pi*r.G*a, delta=1e-13)
            self.assertLess(abs(s.slope_residual), 2e-14)
            radius = math.hypot(a, h/2)
            theta = 90. + math.degrees(math.atan(h/(2*a)))
            s = shape(a, h, theta, r.G, 128)
            self.assertAlmostEqual(s.volume, math.pi*h*(a*a + h*h/6), delta=1e-19)
            self.assertAlmostEqual(s.free_area, 2*math.pi*h*radius, delta=1e-16)
            self.assertAlmostEqual(s.pressure, 2*r.G/radius, delta=1e-10)
            self.assertLess(abs(s.force), 1e-13)

    def test_local_work(self):
        d = 1e-10
        for theta in (60., 90., 120.):
            s = fixed_volume(r.V, r.H, theta, r.G, 64)

            def pinned(h):
                t = root(lambda t: shape(s.a, h, t, r.G, 64).volume/r.V-1,
                         theta-2, theta+2)
                return shape(s.a, h, t, r.G, 64).energy(90)

            def slipping(h):
                return fixed_volume(r.V, h, theta, r.G, 64).energy(theta)
            for energy in (pinned, slipping):
                self.assertAlmostEqual((energy(r.H-d)-energy(r.H+d))/(2*d),
                                       s.force, delta=2e-10)

    def test_volume_and_history(self):
        history = list(r.history())
        self.assertTrue(all(abs(s['volume_m3']/r.V - 1.) < 1e-12 for s in history))
        self.assertEqual([s["mode"] for s in history],
                         "start pin advance pin recede recede pin advance advance".split())
        self.assertLess(history[4]["force_N"], 0.)
        self.assertGreater(history[7]["pressure_N"], .005)
        self.assertLess(history[7]["force_N"], .005)
        self.assertGreater(history[7]["force_N"], 0.)
        initial = fixed_volume(r.V, r.H, 90., r.G)
        for gap in (150e-6, 250e-6):
            once, _, d = change_gap(initial, gap, r.V, *r.ANGLES)
            halfway, _, d0 = change_gap(initial, (gap+r.H)/2, r.V, *r.ANGLES)
            end, _, d1 = change_gap(halfway, gap, r.V, *r.ANGLES)
            self.assertEqual(end, once)
            self.assertAlmostEqual(d, d0 + d1, delta=1e-19)
        reversible, _, loss = change_gap(initial, 150e-6, r.V, 90., 90., 90.)
        back, _, gain = change_gap(reversible, r.H, r.V, 90., 90., 90.)
        self.assertEqual(loss + gain, 0.)
        self.assertEqual(back, initial)

    def test_refinement(self):
        mesh = list(r.refinements())
        for a, b in zip(mesh, mesh[1:]):
            for field, factor in [('rk_axial_error_N', 12), ('implicit_vs_rk_N', 3.9),
                                  ('weighted_balance_error_N', 3.8)]:
                self.assertLess(b[field]*factor, a[field])
        self.assertLess(mesh[-1]['implicit_vs_rk_N'], 1.3e-8)
        self.assertLess(mesh[-1]['weighted_balance_error_N'], 2e-11)

    def test_body_force(self):
        s = bridge(r.V, r.H, 90.8, r.G, r.BODY)
        rev = bridge(r.V, r.H, 90.8, r.G, -r.BODY)
        self.assertLess(s.top_force, 0.)
        self.assertGreater(fixed_volume(r.V, r.H, 90.8, r.G).force, 0.)
        self.assertAlmostEqual(s.top_force, rev.bottom_reaction, delta=1e-12)
        self.assertAlmostEqual(s.bottom_radius, rev.top_radius, delta=1e-14)
        self.assertAlmostEqual(s.volume, r.V, delta=1e-19)

    def test_invalid(self):
        for args in [(.005, .0002, 0, 1), (.005, .01, 90, .03), (.005, 0, 90, .03),
                     (.005, .0002, 90, -1), (1, .01, float('nan'), 1)]:
            self.assertRaises(ValueError, shape, *args)
        self.assertRaises(ValueError, bridge, r.V, r.H, 90., r.G, 1.e9)
        self.assertRaises(ValueError, root, lambda x: x*x+1, -1., 1.)
        s = fixed_volume(r.V, r.H, 90., r.G)
        self.assertRaises(ValueError, change_gap, s, r.H, 2*r.V, *r.ANGLES)
        self.assertRaises(ValueError, change_gap, s, r.H, r.V, 100., 80., 55.)


class Micrometre(unittest.TestCase):
    def test_geometry(self):
        for n in (1, 2, 4, 8):
            g = ridge(refinement=n)
            for i, port, volume, through in [(g, None, .4, False),
                    (list(zip(*g)), None, .9, True), (g, (7*n, 7*n), .5, True),
                    (g, (7*n, 4*n), 0, False)]:
                cell = reach(i, 1.e-4/n, port)
                self.assertEqual(cell.outlet, through)
                self.assertAlmostEqual(cell.volume, .9e-12, delta=1.e-26)
                self.assertAlmostEqual(cell.accessible, volume*1e-12, delta=1.e-26)
        self.assertFalse(reach([[1,0],[0,1]], 1).outlet)
        false_path = reach(coarsen(ridge()), 2e-4)
        self.assertTrue(false_path.outlet)
        self.assertAlmostEqual(false_path.volume, .9e-12, delta=1e-26)
        self.assertEqual(reach([[0]], 1).accessible, 0.)
        self.assertRaises(ValueError, reach, [[-1]], 1.)
        self.assertRaises(ValueError, reach, [[float('nan')]], 1.)

    def test_pressure(self):
        def calc(t=85., p=100., v=.1e-12, seed=0., h=1e-6, sealed=True):
            return front(h, .5e-3, 1e-3, v, p, t, r.G, sealed, seed=seed)
        self.assertEqual(calc(p=0, t=90., sealed=False).travel, 0.)
        self.assertEqual(calc(t=91.).stop, 'no-advance')
        self.assertEqual(calc(v=0.).stop, 'no-dose')
        self.assertEqual(calc(v=1.e-10, sealed=False).stop, 'outlet')
        self.assertEqual(calc(sealed=False).stop, 'dose')
        self.assertRaises(ValueError, calc, h=0.)
        self.assertRaises(ValueError, calc, p=-101325.)
        for x0 in (0., 1e-4):
            s = calc(seed=x0)
            self.assertEqual(s.stop, 'gas')
            self.assertLessEqual(s.admitted, .1e-12)
            self.assertAlmostEqual((101325.+s.drive)*(1.e-3-x0-s.travel),
                                   101325.*(1.e-3-x0), delta=1.e-12)
            self.assertAlmostEqual(s.gas_pressure, s.drive, delta=1.e-10)
        self.assertAlmostEqual(calc(seed=1e-4).travel/calc().travel, .9)
        self.assertLess(calc(t=90.).travel, 1.e-6)

    def test_primed(self):
        def k(h, b=0.):
            return primed(h, .5e-3, 1e-3, .1, b)
        self.assertEqual(k(0.), 0.)
        self.assertAlmostEqual(k(1e-6)/k(1.e-7), 1000.)
        self.assertAlmostEqual(k(1e-6, 2e-8)/k(1e-6), 1.12)
        self.assertAlmostEqual(k(1e-7, 2e-8)/k(1e-7), 2.2)
        self.assertRaises(ValueError, k, -1.)


class Reference(unittest.TestCase):
    def test_records(self):
        for name, function in r.SERIES.items():
            with (Path(__file__).resolve().parent/'reference'/(name+'.csv')).open(
                    encoding='utf-8', newline='') as handle:
                expected = list(csv.DictReader(handle))
            actual = r.strings(function())
            self.assertEqual(len(actual), len(expected))
            for row, target in zip(actual, expected):
                self.assertEqual(row.keys(), target.keys())
                for key, value in row.items():
                    if value == target[key]:
                        continue
                    atol = 1.e-15 if key.endswith('_N') else 1.e-20
                    if key in ('residual_J', 'imbalance_N'):
                        atol = 1.e-17 if key.endswith('_J') else 1.e-14
                    self.assertTrue(math.isclose(float(value), float(target[key]),
                                                 rel_tol=1.e-8, abs_tol=atol),
                                    (name, key, value, target[key]))
            if name == "Work":
                self.assertLess(abs(float(actual[-1]['residual_J'])), 7e-14)


if __name__ == "__main__":
    unittest.main(verbosity=2)
