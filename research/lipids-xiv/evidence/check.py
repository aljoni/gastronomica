"""Self-contained synthetic checks and a published film comparison."""
import io
import math
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parent))
import compare
import contrasts
import film


def fixture():
    rows = ['series,T_C,mean,sd']
    for oil in ('canola', 'olive', 'soy', 'peanut', 'corn'):
        for protocol, start in [('air', 23), ('steam', 110), ('mu', 22),
                                ('kruss', 23), ('rame', 23)]:
            if protocol in ('air', 'steam') and oil not in ('canola', 'olive'):
                continue
            for t in [start]+list(range(120 if start == 110 else 40,
                                         200 if oil == 'olive' else 201, 20)):
                if protocol == 'mu':
                    value = math.exp(1300/(t+273.15))
                elif protocol in ('air', 'steam'):
                    value = 50 - t/10 + 3*(oil == 'olive')
                else:
                    value = 30 - t/30 + (protocol == 'rame')
                rows.append(f'{protocol}/{oil},{t},{value},0.1')
    return '\n'.join(rows)


class Checks(unittest.TestCase):
    def test_read(self):
        a = fixture()
        for s in (a.rsplit('\n', 1)[0], a+'\n'+a.split('\n')[1],
                  a.replace(',0.1', ',nan', 1), a.replace('mu/', 'extra/', 1)):
            with self.assertRaises(ValueError):
                compare.read(io.StringIO(s))

    def test_temperature(self):
        data = compare.read(io.StringIO(fixture()))
        p = compare.properties(data)
        a = compare.contact(data)
        self.assertEqual(a['steam/olive']['base_C'], 120)
        self.assertEqual(a['steam/olive']['test_C'], [140,160,180])
        self.assertAlmostEqual(a['air/olive']['change']['rms'], 0)
        self.assertAlmostEqual(a['air/olive']['direct']['bias'], -3)
        self.assertEqual(p['mu']['inverse_K']['all']['n'], 39)
        self.assertAlmostEqual(p['mu']['inverse_K']['all']['largest_factor'], 1)
        self.assertAlmostEqual(p['rame']['linear']['all']['rms'], 0)
        self.assertEqual(p['rame_minus_kruss']['n'], 49)
        self.assertAlmostEqual(p['rame_minus_kruss']['bias'], 1)
        self.assertAlmostEqual(p['rame_minus_kruss']['rms_outer'][0], .8)
        # A single interior observation can change only its own score.
        data['mu/corn'][60] = (data['mu/corn'][60][0]*2, .1)
        scores = compare.properties(data)['mu']['inverse_K']['all']
        self.assertAlmostEqual(scores['largest_factor'], 2)
        self.assertAlmostEqual(scores['rms'], math.log10(2)/math.sqrt(39))

    def test_hardness(self):
        rows = ['group,hardness,J0,Jsum,eta,err_J0,err_Jsum,err_eta',
                'rapid,30,6,12,30,1,1,1', 'slow,15,12,24,15,1,1,1',
                'alnarp,10,18,36,10,1,1,1']
        r = contrasts.creep(io.StringIO('\n'.join(rows)))
        for name in ('J0', 'Jsum', 'eta'):
            self.assertAlmostEqual(r[name]['scale']['rounding']['rms'], 0)
        self.assertEqual(r['Jsum']['keep']['rounding']['signed'][0], -.5)
        with self.assertRaises(ValueError):
            contrasts.creep(io.StringIO('\n'.join(rows[:-1])))

    def test_digitisation(self):
        b = bytearray(827*311*3)
        for i, x in enumerate([124, 218, 312, 405, 499, 593, 686, 780]):
            for y in range(180 - 8*i, 209):
                for j in range(x-12, x+13):
                    b[3*(y*827+j)+2] = 255
        result = contrasts.jar(b)['matched']
        self.assertAlmostEqual(result['rms'], 25*32/204)
        self.assertAlmostEqual(result['sensitivity'][0], 25*30/204)
        with self.assertRaises(ValueError):
            contrasts.jar(bytes(len(b)))

    def test_stress(self):
        ratio, lo, hi = contrasts.unit_check()['ratio']
        self.assertTrue(80 < lo < ratio < hi < 95)

    def test_film(self):
        v = film.rim_speed
        self.assertEqual(v(1, 1, 1, 0), 0.)
        self.assertAlmostEqual(v(.2, 1000, .002, 90), math.sqrt(.1))
        self.assertAlmostEqual(v(.2, 1000, .008, 90), v(.2, 1000, .002, 90)/2)
        self.assertEqual(round(film.case()['model_mm_s']), 53)
        with self.assertRaises(ValueError):
            v(.2, 1000, 0, 90)
        with self.assertRaises(ValueError):
            v(.2, 1000, .001, float('nan'))


if __name__ == '__main__':
    unittest.main()
