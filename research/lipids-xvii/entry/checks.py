"""Qualification tests. Closed-form, independent numerical, falsification and replay."""
import csv
import math
from dataclasses import asdict, replace
import json
from pathlib import Path
import sys
import unittest

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from records import BARRIER, LABELS, S, Slit, Surface, advance, records


def vented_time(s, p, start, end):
    """Separate variables and integrate the advancing ODE on a single finish."""
    k = s.stiffness*s.width*s.gap
    drive = (p+s.stiffness*(s.total_m3-s.width*s.gap*start)
             +2*s.gamma*math.cos(math.radians(s.top.advance))/s.gap)
    q = 12*s.mu/s.gap**2
    return (-(end-start)*q/k -
            (q*(start+drive/k)+2*s.line_drag/s.gap)/k
            * math.log1p(-k*(end-start)/drive))


def sealed_rk4(steps):
    """Separate RK4 implementation in mm, Pa and seconds for closed reference."""
    # At x=1 mm, the sealed ambient head space is 14 µL and charge left is 5 µL.
    def speed(x):
        return (100 + 50*(6-x) + 600*math.cos(math.radians(85))
                - 101325*(x-1)/(15-x))/(120*x+40)
    x, dt = 1., .1/steps
    for _ in range(steps):
        a = speed(x)
        b = speed(x+dt*a/2)
        c = speed(x+dt*b/2)
        d = speed(x+dt*c)
        x += dt*(a+2*b+2*c+d)/6
    return x/1000


class Checks(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rows = list(records())

    def test_csv(self):
        with (HERE / "Reference.csv").open(newline="") as f:
            it = csv.reader(f)
            self.assertEqual(next(it), LABELS)
            expected = list(it)
        self.assertEqual(len(self.rows), len(expected))
        for actual, stored in zip(self.rows, expected):
            self.assertEqual(len(actual), len(LABELS))
            self.assertEqual(len(stored), len(LABELS))
            for k, a, b in zip(LABELS, actual, stored):
                # Time until the next step is below machine resolution depends
                # on libm rounding. The plateau position must still agree.
                if k in ("sub_ulp_s", "moving_s") and actual[0] == "closed":
                    continue
                if k == "state" and actual[0] == "closed" and actual[1] >= 2:
                    self.assertIn(a, ("advance", "pinned", "sub_ulp"))
                    continue
                if isinstance(a, str):
                    self.assertEqual(a, b)
                elif k == "residual_J":
                    self.assertLess(abs(a), 2e-18)
                elif k == "max_volume_error_m3":
                    self.assertLess(abs(a), 1e-21)
                else:
                    self.assertTrue(math.isclose(a, float(b), rel_tol=1e-8,
                                                 abs_tol=1e-22), (a,b,k))

    def test_refinements(self):
        exact = vented_time(S, 100, S.seed, S.limit)
        ref = sealed_rk4(4096)
        self.assertLess(abs(ref-sealed_rk4(2048)), 1e-15)
        for label, i, target, margin in (
                ("refine", 11, exact, .0016),
                ("refine_closed", 4, ref, 1.3e-8)):
            group = [r for r in self.rows if r[0] == label]
            deviations = [abs(r[i]-target) for r in group]
            damping = [r[-2] for r in group]
            self.assertEqual(len(group), 6)
            for seq in deviations, damping:
                for a, b in zip(seq, seq[1:]):
                    self.assertGreater(a, 1.7*b)
                    self.assertGreater(b, 0)
            self.assertLess(deviations[-1], margin)
        print("vented reference s", exact, "sealed reference m at 0.1 s", ref)

    def test_work_functionals(self):
        s = replace(S, closed=True)
        for p, x in ((100, s.seed), (-500, .00103)):
            r = advance(s, x, p, .002)
            self.assertTrue((r.x-x)*p > 0)
            volume = lambda z: s.width*s.gap*(s.length-z)
            spring = lambda z: s.stiffness*(s.total_m3-s.area*z)**2/2
            v0 = volume(s.seed)
            q = s.atmosphere*(v0*math.log(volume(x)/volume(r.x))
                              +volume(r.x)-volume(x))
            self.assertAlmostEqual(r.gas_J, q, delta=1e-18)
            self.assertAlmostEqual(r.spring_J, spring(r.x)-spring(x), delta=1e-19)
            self.assertLess(abs(r.residual_J), 1e-19)
            self.assertGreater(r.drag_J, 0)
            self.assertGreater(r.hysteresis_J, 0)
            self.assertGreater(r.numerical_J, 0)

    def test_closed_equilibrium(self):
        s = replace(S, stiffness=0., closed=True)
        drive = 100 + 600*math.cos(math.radians(85))
        equilibrium = s.seed + (s.length-s.seed)*drive/(s.atmosphere+drive)
        x = s.seed
        for _ in range(250):
            y = advance(s,x,100,.01).x
            self.assertTrue(x <= y <= equilibrium+1e-17)
            x = y
        self.assertAlmostEqual(x, equilibrium, delta=1e-16)

    def test_starvation_return_and_rewet(self):
        state = S.seed
        sequence = [(100,15), (-175,5), (-450,20), (100,15)]
        for i, (p, duration) in enumerate(sequence):
            row = next(r for r in self.rows if r[0] == "sequence_"+str(i))
            state = row[4]
            if i in (0, 1, 3):
                self.assertEqual(state, S.limit)
            else:
                self.assertTrue(S.seed < state < S.limit)
        exhausted = replace(S,seed=1e-9/S.area,total_m3=1e-9)
        self.assertEqual(advance(exhausted,exhausted.seed,100,100).mode,"starved")
        self.assertEqual(advance(S,S.limit,100,100).x, S.limit)
        self.assertEqual(advance(S,S.limit,-175,100).mode, "pinned")
        self.assertIsNone(S.pressure(S.limit,100))
        self.assertEqual(advance(S,S.seed,-1000,5).x,0.)
        self.assertGreater(advance(S,0.,100,.01).x,0.)

    def test_passive_entry(self):
        s = replace(S, line_drag=0, stiffness=0)
        x = advance(s, s.seed, 0., 1.).x
        exact = math.sqrt(s.seed**2+s.gap*s.gamma*math.cos(math.radians(85))/(3*s.mu))
        self.assertAlmostEqual(x, exact, delta=1e-17)
        self.assertLess(s.pressure(x,0.)[2], 0.)
        p, pf, force = S.pressure(S.seed,100)
        self.assertAlmostEqual(p,350)
        self.assertAlmostEqual(pf,350-120*(350+600*math.cos(math.radians(85)))/160)
        self.assertAlmostEqual(force, (p+pf)*.5e-5)
        s = replace(S, top=BARRIER, bottom=BARRIER)
        self.assertEqual(advance(s,s.seed,0,15).mode, "pinned")
        self.assertGreater(advance(s,s.seed,10,15).x,s.seed)
        neutral = Surface(90.,90.,90.)
        s = replace(S,top=neutral,bottom=neutral,stiffness=0.)
        self.assertEqual(advance(s,s.seed,0.,1.).mode,"pinned")
        self.assertEqual(advance(replace(S,top=BARRIER),S.seed,10.,.1),
                         advance(replace(S,bottom=BARRIER),S.seed,10.,.1))

    def test_restart_and_branch(self):
        s = replace(S,closed=True,dead_m3=1e-6,top=BARRIER)
        x = s.seed
        for _ in range(25):
            x = advance(s,x,100.,.005).x
        t, y = json.loads(json.dumps([asdict(s),x]))
        for key in ("top","bottom"):
            t[key] = Surface(**t[key])
        loaded = Slit(**t)
        self.assertEqual(advance(loaded,y,100.,.005),advance(s,x,100.,.005))
        self.assertLess(advance(loaded,y,-500.,.005).x,x)
        self.assertGreater(advance(s,x,100.,.005).x,x)

    def test_refusals(self):
        for bad in (dict(seed=-1), dict(mu=0), dict(stiffness=-1),
                    dict(total_m3=16e-9), dict(total_m3=15e-9), dict(total_m3=1e-10), dict(seed=0,line_drag=0),
                    dict(width=float("nan")), dict(gamma=-1), dict(gap=0.),
                    dict(dead_m3=1e-7),dict(closed="yes")):
            with self.assertRaises(ValueError):
                replace(S,**bad)
        for args in ((0,0,0),(-1,0,.01), (S.limit*2,100,.1),
                     (.001,-120000,.01),(.001,float("inf"),.01)):
            with self.assertRaises(ValueError):
                advance(S,*args)
        with self.assertRaises(ValueError):
            Surface(95,80,115)


if __name__ == "__main__":
    unittest.main()
