"""Conditional onset benchmark and reference generator, all controls synthetic."""
import csv
from dataclasses import astuple, fields, replace
import math
from pathlib import Path
import sys
import unittest

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from source import Cell, State, analytic, continuum_ratio, discrete, hold

HEADER = ["case", "beta", "C_m_per_Pa_s", "S_m3_per_Pa", "initial_Pa",
          "rings", "time_s", "max_pressure_error_per_source", "max_local_m3_per_Pa_s",
          "volume_error_m3", "work_error_J"] + [f.name for f in fields(State)]


def setup(beta):
    c = Cell()
    return replace(c, conductance=c.K*beta**2/c.radius**2)


def indistinguishable():
    """Same source volume and discharge time constant, different pressure laws."""
    a, b = replace(setup(3),pressure=70.), setup(10)
    ratio = analytic(b).discharge/analytic(a).discharge
    return a, replace(b, pressure=a.pressure/ratio, compliance=a.compliance*ratio)


def row(name, c, t, rings=0):
    local, p_error = 0., 0.
    if rings:
        ps, u, local = discrete(c,rings)
        p_error = max(abs(z-continuum_ratio(c,(i+.5)*c.radius/rings))
                      for i,z in enumerate(ps))
    else:
        u = analytic(c)
    s = hold(c,u,t)
    mass = (s.out_m3+s.source_m3+c.volume)-(c.pressure*c.compliance+c.volume)
    work = (s.stored_J+s.wall_J+s.film_J)-.5*c.compliance*c.pressure**2
    return [name, math.sqrt(c.beta2), c.conductance, c.compliance, c.pressure, rings,
            t, p_error, local, mass, work, *astuple(s)]


def records():
    for beta in (0.,.1,1.,3.,10.):
        for p in (0.,10.,100.,200.):
            for t in (0.,5.,30.):
                yield row("pressure",replace(setup(beta),pressure=p),t)
        for n in (8,16,32,64,128,256,512,1024,2048):
            yield row("grid",setup(beta),5.,n)
    for n in (0,8,16,32,64,128,256,512,1024,2048):
        yield row("threshold",replace(setup(3),pressure=34.5),0.,n)
    for c in indistinguishable():
        for t in (0.,1.,5.,15.,30.):
            yield row("pair",c,t)


def backward(c, u, duration, steps):
    """Independent time approximation for transient work and flux tests."""
    p, dt = c.pressure, duration/steps
    outlet = loss = damping = 0.
    for _ in range(steps):
        old = p
        p = c.compliance*p/(c.compliance+dt*u.discharge)
        outlet += u.discharge*p*dt
        loss += (u.film_loss+u.wall_loss)*p*p*dt
        damping += c.compliance*(old-p)**2/2
    return p, outlet, loss, damping


class Checks(unittest.TestCase):
    def test_reference(self):
        with (HERE/"Reference.csv").open(newline="") as f:
            reader = csv.reader(f)
            self.assertEqual(next(reader),HEADER)
            expected = list(reader)
        actual = list(records())
        self.assertEqual(len(expected),len(actual))
        for got, stored in zip(actual,expected):
            self.assertEqual(len(stored),len(HEADER))
            self.assertEqual(len(got),len(HEADER))
            self.assertEqual(got[0],stored[0])
            for key, a, b in zip(HEADER[1:],got[1:],stored[1:]):
                bounds = {"volume_error_m3": 3e-23, "work_error_J": 5e-17,
                          "max_local_m3_per_Pa_s": 1e-22}
                if key in bounds:
                    self.assertLess(abs(a),bounds[key])
                else:
                    self.assertTrue(math.isclose(a,float(b),rel_tol=1e-7,abs_tol=1e-19),
                                    (key, a, b))
        print(len(actual),"rows. Max absolute volume, work and local flow errors",
              *(max(abs(r[i]) for r in actual) for i in (9,10,8)))

    def test_grid(self):
        for beta in (.1,1.,3.,10.):
            c = setup(beta)
            a = analytic(c)
            prev = None
            for n in (64,128,256,512,1024,2048):
                ps,u,e = discrete(c,n)
                err = [max(abs(z-continuum_ratio(c,(i+.5)*c.radius/n))
                           for i,z in enumerate(ps))]
                err.extend(abs(x/y - 1.) for x,y in zip(astuple(u),astuple(a)))
                if prev is not None:
                    for small, large in zip(err,prev):
                        self.assertLess(3.5*small,large)
                self.assertLess(e/u.discharge,2e-12)
                self.assertLess(abs((u.wall_loss+u.film_loss)/u.discharge-1),1e-10)
                inflow = math.fsum(c.conductance*c.area*(2*i+1)*(1-p)/n**2
                                    for i,p in enumerate(ps))
                self.assertLess(abs(inflow/u.discharge-1),1e-10)
                prev = err
            self.assertLess(max(prev),2e-5)
        print("finest at beta 10. pressure, force, flow, wall and film errors",prev)

    def test_weight_and_threshold_failure(self):
        c = replace(setup(3),pressure=34.5)
        self.assertLess(hold(c,analytic(c),0).force_N,c.load)
        for n in (8,16,32,64,128,256,512,1024,2048):
            s = hold(c,discrete(c,n)[1],0)
            self.assertEqual(s.force_N>c.load,n<32)
        c = setup(3)
        u = analytic(c)
        limit = hold(c,u,0).onset_window_s
        self.assertAlmostEqual(hold(c,u,limit).force_N,c.load,delta=1e-16)

    def test_temporal(self):
        c = setup(3)
        u = analytic(c)
        exact = hold(c,u,5)
        errors = []
        for n in (10,20,40,80,160,320,640,1280):
            p,q,d,b = backward(c,u,5,n)
            self.assertAlmostEqual(p*c.compliance+q,c.pressure*c.compliance,delta=3e-21)
            self.assertAlmostEqual(d+b+c.compliance*p*p/2,c.compliance*c.pressure**2/2,
                                   delta=3e-19)
            errors.append((abs(p-exact.pressure_Pa),b))
        for a,b in zip(errors,errors[1:]):
            self.assertTrue(all(x > 1.8*y > 0 for x,y in zip(a,b)))
        print("coarse to fine 5 s pressure error Pa and numerical damping J",
              errors[0],errors[-1])

    def test_low_and_zero(self):
        c = setup(0)
        self.assertEqual(analytic(c),discrete(c,5)[1])
        self.assertEqual(hold(c,analytic(c),20).pressure_Pa,c.pressure)
        for beta in (.1,1.,3.,10.):
            c = replace(setup(beta),pressure=0.)
            self.assertEqual(sum(astuple(hold(c,analytic(c),5))),0.)
            c = replace(c,pressure=10.)
            self.assertLessEqual(hold(c,analytic(c),0).force_N,10*c.area)
            self.assertLess(10*c.area,c.load)
        c = setup(1e-4)
        self.assertAlmostEqual(analytic(c).effective_area/c.area/(c.beta2/8),1.,
                               delta=2e-9)

    def test_pressure_ambiguity(self):
        a,b = indistinguishable()
        for t in (0.,1.,5.,15.,30.):
            x,y = (hold(c,analytic(c),t) for c in (a,b))
            self.assertAlmostEqual(x.flow_m3_s,y.flow_m3_s,delta=1e-23)
            self.assertAlmostEqual(x.out_m3,y.out_m3,delta=1e-23)
            self.assertGreater(x.onset_window_s,0)
            self.assertEqual(y.onset_window_s,0)

    def test_semigroup(self):
        c = setup(3)
        u = analytic(c)
        a = hold(c,u,1.25)
        b = hold(replace(c,pressure=a.pressure_Pa),u,3.75)
        s = hold(c,u,5)
        self.assertAlmostEqual(b.pressure_Pa,s.pressure_Pa)
        self.assertAlmostEqual(a.out_m3+b.out_m3,s.out_m3,delta=1e-23)
        self.assertAlmostEqual(a.wall_J+b.wall_J,s.wall_J,delta=1e-20)
        self.assertAlmostEqual(a.film_J+b.film_J,s.film_J,delta=1e-20)

    def test_refusals(self):
        for bad in (dict(radius=0),dict(gap=0),dict(mu=-.1),dict(pressure=-1),
                    dict(compliance=0),dict(conductance=float("inf"))):
            with self.assertRaises(ValueError):
                Cell(**bad)
        with self.assertRaises(ValueError):
            discrete(Cell(),0)
        with self.assertRaises(ValueError):
            hold(Cell(),analytic(Cell()),-1)


if __name__ == "__main__":
    if sys.argv[1:] == ["--print"]:
        writer = csv.writer(sys.stdout,lineterminator="\n")
        writer.writerow(HEADER)
        for rec in records():
            writer.writerow([format(v,".13g") if isinstance(v,float) else v for v in rec])
    else:
        unittest.main()
