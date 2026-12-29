"""Offline tests. All assay inputs here are manufactured unit tests."""
import io
import json
import math
from pathlib import Path
import sys
import unittest

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import assays
import expression as e


class Mechanics(unittest.TestCase):
    def test_reference_and_orders(self):
        actual = e.bench()
        archive = json.loads((HERE/'reference.json').read_text())
        def compare(a, b):
            if isinstance(a, dict):
                self.assertEqual(set(a),set(b))
                for k in a:
                    compare(a[k],b[k])
            elif isinstance(a,list):
                self.assertEqual(len(a),len(b))
                for x,y in zip(a,b):
                    compare(x,y)
            elif type(a) is float:
                self.assertTrue(math.isclose(a,b,rel_tol=2e-10,abs_tol=1e-13),(a,b))
            else:
                self.assertEqual(a,b)
        compare(json.loads(json.dumps(actual)),archive)
        for name in ('constant','porosity'):
            errors = actual[name]['signed_strain_errors']
            for n in (8,16,32,64,128,256):
                ratio = abs(errors[n//2]/errors[n])
                self.assertTrue(3.99 < ratio < 4.1)
            self.assertLess(abs(errors[256]),1.4e-7)
        a,b = actual['apparatus_pair']
        self.assertAlmostEqual(a['collector_liquid_kg'], b['collector_liquid_kg'], places=14)
        self.assertAlmostEqual(4*a['outlet_upstream_Pa'], b['outlet_upstream_Pa'])
        p,q,r = actual['pressure_cycle']
        self.assertEqual(p['strain'],q['strain'])
        self.assertEqual(q['flow_m3_s'],0.)
        self.assertGreater(r['strain'],q['strain'])

    def test_pressure_state_and_dissipation(self):
        c = e.Column(mode='constant')
        for start in (0.,0.05):
            end, w, b, o = e.exact(c,start,10000.,100.)
            self.assertAlmostEqual(end,0.1+(start-0.1)*math.exp(-2))
            self.assertAlmostEqual(w, c.modulus_Pa*c.volume*(end**2-start**2)/2+b+o)
            self.assertGreater(b,0)
            self.assertAlmostEqual(b,4*o)
            d,work,bed,hyd = e.step(c,start,10000.,2.)
            self.assertAlmostEqual(work,c.modulus_Pa*c.volume*(d**2-start**2)/2+bed+hyd)
            self.assertAlmostEqual(c.volume*(d-start)/2*(c.resistance(start)+c.outlet_Pa_s_m3),
                                   10000-c.modulus_Pa*(start+d)/2,places=9)
        self.assertEqual(e.step(c,0.05,5000.,1.),(0.05,0.,0.,0.))
        self.assertEqual(e.step(c,0.,9000.,1.,True),(0.,0.,0.,0.))
        self.assertEqual(e.step(e.Column(outlet_Pa_s_m3=0.),0.,100.,.1)[3],0.)

    def test_geometry_derivation(self):
        c = e.Column()
        d = 0.08
        p = (c.pore_fraction-d)/(1-d)
        k = c.permeability_m2*(p/c.pore_fraction)**3*((1-c.pore_fraction)/(1-p))**2
        derived = c.viscosity_Pa_s*c.thickness_m*(1-d)/(c.area_m2*k)
        self.assertAlmostEqual(c.resistance(d)/derived,1.)
        failed = c.resistance(0)/(1-d/c.pore_fraction)**3
        self.assertGreater(failed/derived,1.18)
        for s in (0., d, c.strain_limit):
            fields = e.state(c,s)
            self.assertLess(abs(fields['volume_error_m3']),1e-19)
            self.assertGreater(fields['specimen_liquid_kg'],0.)
            self.assertGreaterEqual(fields['collector_liquid_kg'],0.)

    def test_invalid(self):
        for kw in [dict(area_m2=0.),dict(mode='puddle'),dict(modulus_Pa=math.nan),
                   dict(pore_fraction=.12),dict(outlet_Pa_s_m3=-1),
                   dict(permeability_m2=0),dict(solid_density_kg_m3=math.inf)]:
            self.assertRaises(ValueError,e.Column,**kw)
        c = e.Column(mode='constant')
        for args in [(0.,-1.,1.),(.05,0.,10.),(0.,900.,0.),(.121,20000.,1.),
                     (0.,10000.,101.),(0.,60000.,25.),(0.,math.nan,1.)]:
            self.assertRaises(ValueError,e.step,c,*args)
        self.assertRaises(ValueError,e.run,c,[(0.,1.,0,True)])
        self.assertRaises(ValueError,e.exact,e.Column(),0.,1000.,1.)


class Assays(unittest.TestCase):
    def test_pixel_split(self):
        self.assertEqual(assays.decode(205,952),(.1,2.))
        self.assertEqual(assays.decode(1113,66),(.4,5.))
        # Straight in log-log coordinates, disjoint marker sets.
        source = 'material,x,y\n' + ''.join(
            f'{g},{260+100*i},{130+50*i}\n' for g in 'MAB' for i in range(4 if g=='M' else 3))
        result = assays.permeability(io.StringIO(source))
        self.assertLess(result['power']['rmse'],1e-14)
        self.assertGreater(result['constant']['rmse'],.1)
        self.assertRaises(ValueError,assays.permeability,io.StringIO(source.replace('A,360','A,260')))

    def test_network_split(self):
        source = 'material,s,network\n' + ''.join(f'{g},{i/10},{int(i>2)}\n'
                                                  for g in 'MAB' for i in range(1,5))
        self.assertEqual(assays.network(io.StringIO(source))['min_errors_universal'],0)
        self.assertRaises(ValueError,assays.network,io.StringIO(source.split('B')[0]))

    def test_loss_holdout(self):
        source = 'wall_C,shear_s-1,loss_pct,nmr\n' + ''.join(
            f'{w},{s},{i},{i*i}\n' for w in (-10,0,20) for i,s in enumerate((0,30,240),1))
        result = assays.loss(io.StringIO(source))
        self.assertEqual(result['conditional']['rmse'],0.)
        self.assertEqual(result['shear']['rmse'],0.)
        self.assertEqual(result['pooled']['signed'],[1.,0.,-1.])
        changed = assays.loss(io.StringIO(source.replace('20,240,3,9','20,240,9,9')))
        self.assertEqual(changed['conditional']['signed'],[0.,0.,-6.])
        self.assertRaises(ValueError,assays.loss,io.StringIO(source.split('20,0,1,1')[0]))


if __name__ == '__main__':
    unittest.main()
