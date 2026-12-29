"""No archive is needed for these analytical and reference tests."""
import json
from pathlib import Path
import unittest

import numpy as np

import cycles
import sensitivity


class BranchTests(unittest.TestCase):
    def test_maxwell_ramp_hold_and_unload(self):
        e = np.array([0., .1, .1, 0.])
        tau = 3.
        q, w, d = cycles.history(e, np.array([2., 9., 2.]), 'maxwell', tau)
        peak = .05 * tau * (1 - np.exp(-2 / tau))
        self.assertAlmostEqual(q[1], peak)
        self.assertAlmostEqual(q[2], peak * np.exp(-3))
        self.assertAlmostEqual(q[-1], q[2] * np.exp(-2 / tau) - peak)
        self.assertAlmostEqual(w[0], .05**2 * tau * (2 - tau * (1 - np.exp(-2 / tau))))
        self.assertAlmostEqual(w[1], 0.)
        self.assertTrue(np.all(d > 0))
        self.assertAlmostEqual(sum(w), sum(d) + .5 * q[-1]**2)

    def test_slider_closed_cycle(self):
        a, y = .1, .02
        q, w, d = cycles.history(np.array([0., a, -a, a]), np.ones(3), 'slider', y)
        np.testing.assert_allclose(q, [0., y, -y, y])
        self.assertAlmostEqual(sum(d[1:]), 4 * y * (a-y))
        self.assertAlmostEqual(sum(w[1:]), sum(d[1:]))

    def test_no_slide_without_yield(self):
        e = np.array([0., .1, -.1, 0.])
        q, w, d = cycles.history(e, np.ones(3), 'slider', .2)
        np.testing.assert_allclose(q, e)
        self.assertAlmostEqual(sum(d), 0.)
        self.assertAlmostEqual(sum(w), 0.)

    def test_partition_invariance(self):
        t = np.array([0., 6., 13., 13.2])
        e = np.array([0., .15, -.12, .01])
        fine = np.unique(np.r_[np.linspace(0., 13.2, 500), t])
        for model, p in [('slider', .02), ('maxwell', 3.)]:
            q, w, d = cycles.history(e, np.diff(t), model, p)
            a, b, c = cycles.history(np.interp(fine, t, e), np.diff(fine), model, p)
            np.testing.assert_allclose(q, a[np.searchsorted(fine, t)], atol=1e-12)
            self.assertAlmostEqual(sum(w), sum(b))
            self.assertAlmostEqual(sum(d), sum(c))

    def trace(self):
        t = np.arange(0., 60., .05)
        e = .15 * np.sin(np.pi * t / 10)
        return cycles.Trace('control', t, e, np.zeros_like(t),
                            np.array([0, 400, 800, 1199]), np.array([], dtype=int), {})

    def test_synthetic_recovery_and_no_future_calibration(self):
        r = self.trace()
        for model, p in [('maxwell', 2.), ('slider', .04)]:
            k = [700., 2400., 900.]
            r.y = cycles.design(r, model, p) @ k
            r.y[401:] = 1.e10
            best, _ = cycles.fit([r], model)
            self.assertEqual(best['parameter'], p)
            np.testing.assert_allclose(best['stiffness_Pa'], k, atol=1e-9)

    def test_constant_tare_and_missing_spans(self):
        r = self.trace()
        y = np.cos(np.pi * r.t / 10)
        a = sensitivity.chord_areas(r, y)
        np.testing.assert_allclose(a, sensitivity.chord_areas(r, y + 3.))
        self.assertAlmostEqual(a[0], np.pi * .15, places=4)
        r.gaps = np.array([600])
        self.assertIsNone(sensitivity.chord_areas(r, y)[1])
        self.assertAlmostEqual(r.weights(1).sum(), 1.)
        self.assertAlmostEqual(r.weights(1)[600] * 2, r.weights(1)[599])

    def test_preserve_negative_findings(self):
        folder = Path(__file__).parent
        aux = json.loads((folder / 'sensitivity.json').read_text())
        ref = json.loads((folder / 'cycles.json').read_text())
        self.assertEqual(aux['SHA256'], ref['SHA256'])
        for group in cycles.GROUPS:
            m = ref['groups'][group]['models']
            self.assertEqual(min(m, key=lambda k:m[k]['fit']['fit_RMSE_Pa']), 'maxwell')
            self.assertEqual(min(m, key=lambda k:m[k]['scores']['withheld']['mse_RMSE_Pa']), 'slider')
            areas = aux['groups'][group]['native_chord_area_J_m3']
            self.assertEqual(len(areas), 5)
            for rows in areas.values():
                self.assertGreater(rows['observed'][0], rows['observed'][1])
                for key in ('maxwell','slider'):
                    self.assertLess(rows[key][0], rows[key][1])


if __name__ == '__main__':
    unittest.main()
