"""Offline regression checks. No download and no scientific solver dependencies."""
import importlib.util
import json
import math
from pathlib import Path
import unittest


def load(name):
    spec = importlib.util.spec_from_file_location(name, Path(__file__).with_name(name+'.py'))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


c, p = load('compare'), load('pva')
REGISTER = json.loads(Path(__file__).with_name('register.json').read_text(encoding='utf-8'))


class Evidence(unittest.TestCase):
    def test_step_identity_and_disagreement(self):
        rows = c.audit(REGISTER)['silk_creep']['steps']
        self.assertEqual([r['constant_head_k_cv_within_one_descriptive_sd'] for r in rows],
                         [True, False, False])
        for row in rows:
            self.assertLess(abs(row['derived_k_relative_to_table_fraction_error']), .002)
        self.assertAlmostEqual(rows[2]['constant_head_k_to_fitted_cv_ratio'], 8.142817, places=6)

    def test_primary_series(self):
        self.assertAlmostEqual(c.primary_time_factor(.5), .19673074, places=8)
        # One-mode inversion is an independent late-time limiting result.
        self.assertAlmostEqual(c.primary_time_factor(.9),
                               4/math.pi**2 * math.log(80/math.pi**2), places=8)

    def test_volume_domain(self):
        fit = REGISTER['silk']['equilibrium_fit']
        with self.assertRaises(ValueError):
            c.mobility(1-fit['initial_water_volume_fraction'], fit)
        with self.assertRaises(ValueError):
            c.stretch(-1, fit)
        self.assertEqual(c.stretch(0, fit), 1)
        self.assertEqual(c.modulus(1, fit), fit['alpha_Pa'])

    def test_independent_steady_primitive(self):
        # Synthetic n=0 case. Integrate E(J) / J analytically for k_ref.
        f = dict(REGISTER['silk']['equilibrium_fit'], mobility_exponent=0)
        b = f['beta']
        k0 = f['unloaded_mobility_m4_Ns']
        a, d = .85, .95
        delta = c.stress(a, f) - c.stress(d, f)

        def anti(J):
            return f['alpha_Pa']/b * (J**-2/2 - (b+1)/(b+2)*J**(-b-2))

        for var in ('stress', 'stretch'):
            kc, kr = c.steady_test(c.stress(d, f), delta, f, 256, var)
            self.assertAlmostEqual(kc/k0, 1, places=9)
            self.assertAlmostEqual(kr/k0, (anti(d)-anti(a))/delta, places=9)

    def test_pressure_quadrature_refinement(self):
        for row in c.apparatus(REGISTER['silk'])['hypothetical_steady_cases']:
            e1 = row['relative_relaxed_height_k_change_64_to_128']
            e2 = row['relative_relaxed_height_k_change_128_to_256']
            self.assertTrue(14 < e1/e2 < 18)
            self.assertLess(row['max_fraction_difference_stress_vs_J_256'], 3e-8)

    def test_distinguish_moduli(self):
        self.assertAlmostEqual(c.PAAm(REGISTER['polyacrylamide'])[
            'hypothetical_confined_to_bulk_modulus_ratio'], 1.5)

    def test_reject_wrong_workbook(self):
        for raw in (b'', b'0' * p.SIZE):
            with self.assertRaises(ValueError):
                list(p.workbook(raw))

    def test_fit_and_transfer_split(self):
        # Synthetic, nonuniform times, exact grid mode and deliberately shifted tests.
        law = (2, .5, 4)
        times = [6.1, 6.15, 6.35, 7.5, 8, 12.75, 17, 20, 21, 22, 28, 36]
        data = [(t, 3, p.model(t, law)) for t in times]
        altered = [(t, x, 9*y) for t, x, y in data]
        part = [v if v[0] <= 21 else u for v, u in zip(data, altered)]
        split = p.analyse(1, 16, 11, [part, altered, altered])
        for key, value in zip(('one_mode_asymptote_N', 'amplitude_N', 'tau_s'), law):
            self.assertAlmostEqual(split['fit'][key], value)
        self.assertLess(split['cycle_1_train']['one_mode_rmse_N'], 1e-12)
        self.assertGreater(split['cycle_1_late_test']['one_mode_rmse_N'], 10)
        self.assertGreater(split['cycle_2_test']['one_mode_rmse_N'], 10)
        self.assertLess(split['cycle_2_test']['rescaled_one_mode_rmse_N'], 1e-12)

    def test_plateau_guard(self):
        increasing = [(7, 3, 1), (9, 3, 2), (11, 3, 3)]
        _, fit = p.fit(increasing)
        self.assertEqual(fit[1], 0)
        self.assertAlmostEqual(fit[0], 2)

    def test_held_out_statistics(self):
        doc = json.loads(Path(__file__).with_name('pva-derived.json').read_text(encoding='utf-8'))
        self.assertEqual(doc['source_sha256'], p.SHA256)
        self.assertEqual(len(doc['specimens']), 3)
        for sample in doc['specimens']:
            first = sample['cycle_1_late_test']
            self.assertLessEqual(sample['cycle_1_train']['last_s'], p.SPLIT_S)
            self.assertGreater(first['first_s'], p.SPLIT_S)
            self.assertLess(first['one_mode_rmse_N'], first['plateau_rmse_N'])
            for row in (sample['cycle_2_test'], sample['cycle_3_test']):
                self.assertLess(row['plateau_rmse_N'], row['one_mode_rmse_N'])


if __name__ == '__main__':
    unittest.main()
