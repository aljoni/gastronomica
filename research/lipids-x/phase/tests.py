"""Supplementary tests with only the Python standard library."""
import unittest
import math
import json
from pathlib import Path
import sys

here=Path(__file__).resolve().parent
sys.path.insert(0,str(here))
import separation, kinetics, audit, cold


class Checks(unittest.TestCase):
    def test_contacts(self):
        for args in ((90,100),(3,10),(10,-1),(10,math.nan)):
            with self.assertRaises(ValueError): cold.problem(*args)
        for h,wall in ((0,10),(1100,4)):
            for s,vec,q,t,e in cold.slab(4,.25,1,h,wall):
                self.assertEqual((vec,q,t,e),((4,)*4,0,4,0))
        for s,vec,q,t,e in cold.slab(16,1.,900,110):
            self.assertEqual(tuple(sorted(vec)),vec)
        self.assertLess(abs(t-cold.exact(900,110,1)),.001)
        self.assertLess(abs(q-cold.M*cold.MODEL[1]*(cold.exact(900,110,None)-4)),.5)
        self.assertAlmostEqual(cold.crossing(50)/cold.crossing(100),4)

    def test_separation(self):
        for a,b,c in [(50,30,70),(30,15,75),(10,25,5)]:
            y=separation.infer(a,b,c)
            self.assertAlmostEqual(b*y+c*(1-y),a)
            self.assertAlmostEqual(separation.infer(a,c,b),1-y)
        self.assertEqual(separation.envelope(10,100,30,3),17)
        for invalid in [(10,30,100),(50,50,50),(math.nan,0,100)]:
            with self.assertRaises(ValueError): separation.infer(*invalid)

    def test_fixed_mixture_concavity(self):
        for s,t,u in [(4,12,20),(6,18,30)]:
            for n in range(2,100):
                x=[sum((1-math.exp(-p*j/n))/n for j in range(n)) for p in (s,t,u)]
                self.assertLessEqual(x[0]-2*x[1]+x[2],0.)

    def test_holdout(self):
        answers=json.loads((here/"kinetics.json").read_text())
        for k,series in kinetics.read(here/"palm.csv").items():
            obs=kinetics.challenge(k,series)
            self.assertEqual(answers[k],kinetics.rounded(obs))
            self.assertGreater(obs["min_second_difference_after_2px_each_pp"],0)
            self.assertGreater(obs["t2min_minus_published_upper_incl_spreads_pp"],0)
            self.assertLess(obs["age"]["rmse_test_pp"],obs["constant"]["rmse_test_pp"])
            self.assertTrue(obs["constant"]["amplitude_constrained"])
            # An adversarial change to every test label cannot influence either fit.
            alt=kinetics.challenge(k,[(t,y if t<=obs["fit_through_min"] else 0) for t,y in series])
            for law in ("age","constant"):
                for field in ("n","tau_min","asymptote_pp","rmse_fit_pp"):
                    self.assertEqual(obs[law][field],alt[law][field])

    def test_estimator(self):
        for bad in [(-1,0),(0,-1),(0,0,-1),(math.nan,1)]:
            with self.assertRaises(ValueError):audit.estimate(*bad)
        self.assertIsNone(audit.estimate(1,1,1))
        self.assertTrue(audit.estimate(10,11)[0]<0)
        for d in (0,.1,1.5,3.,5.7):
            for law in ("constant","delayed","noLag","reversible"):
                for t in (5.,20.,50.,100.):
                    a=audit.exact_g(t,0,law)*audit.L
                    b=audit.exact_g(t,d,law)*audit.L
                    m,l,h=audit.estimate(a,b)
                    self.assertAlmostEqual(m,d)

    def test_thermal_blindness(self):
        for t in (0.,1.,10.,100.,1e6):
            self.assertEqual(audit.exact_g(t,0,high=2),0)
        self.assertGreater(audit.exact_g(100,0,mode="noLag",high=2),0)


if __name__=="__main__":
    unittest.main()
