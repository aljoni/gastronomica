"""Synthetic qualification, split checks and archive-free regression tests."""
import json
import unittest
import numpy as np
from scipy.integrate import quad

import conditioning as c
import slip
import run
import coupled
import dwell


def arm_at_path(e, y, scale):
    q = c.cycles.history(e, np.ones(len(e)-1), 'slider', y)[0]
    return slip.branch(e,q,y,scale)


def protocol():
    e = np.interp(np.arange(301), [0,25,75,100,125,175,200,225,275,300],
                  [0,.15,-.15,0,.15,-.15,0,.15,-.15,0])
    return c.cycles.Trace('mock', np.linspace(0.,3.,len(e)),e,np.zeros_like(e),
                          np.arange(0,301,100),np.array([],dtype=int),{})


class Check(unittest.TestCase):
    def test_peak_and_reversible_quadrature(self):
        e = np.array([0.,.08,.05,-.12,.15,0.,.15,.1,-.15,0.])
        a = .04
        for mode in ['spring','peak']:
            sigma, u, loss = c.arm(e,a,mode)
            for i, (left, right) in enumerate(zip(e,e[1:])):
                p = max(abs(e[:i+1])) if mode=='peak' else 0.
                def f(x):
                    return x / np.sqrt(1 + (max(p,abs(x))/a)**2)
                integral = quad(f,left,right,points=[-p,p])[0]
                self.assertAlmostEqual(integral, u[i+1]-u[i]+loss[i], places=12)
            self.assertTrue(np.all(loss>=0))
            self.assertEqual(sigma[4],sigma[6])
            self.assertEqual(sum(loss[4:]),0.)
            self.assertEqual(u[-1],0.)
            self.assertEqual(sum(loss)>0.,mode=='peak')

    def test_virgin_and_reload(self):
        e=np.array([0.,.04,.05,.04,0.])
        p = c.arm(e,.03,'peak')[0]
        s = c.arm(e,.03,'spring')[0]
        np.testing.assert_array_equal(p[:3],s[:3])
        self.assertLess(p[3],s[3])
        self.assertEqual(s[1],s[3])

    def test_slip_quadrature(self):
        e = np.array([0.,.01,-.05,-.12,.15,.13,0.,-.15,.15,0.])
        limit, scale = .02, .48
        stress,w,d,u=arm_at_path(e,limit,scale)
        # Independent scalar calculation in distance along each monotonically loaded segment.
        q, p = 0.,0.
        for i, dx in enumerate(np.diff(e)):
            direction = np.sign(dx)
            until_yield = limit-direction*q
            def f(x):
                if x <= until_yield:
                    return (direction*q+x)*np.exp(-p/scale)
                return limit*np.exp(-(p+x-until_yield)/scale)
            work = quad(f,0.,abs(dx),points=[until_yield])[0]
            self.assertAlmostEqual(work,w[i],places=13)
            q += direction*min(abs(dx),until_yield)
            p += max(0.,abs(dx)-until_yield)
            self.assertAlmostEqual(stress[i+1],q*np.exp(-p/scale),places=12)
            self.assertAlmostEqual(work - (u[i+1]-u[i]),d[i],places=12)
        self.assertTrue(np.all(d>=0))
        self.assertEqual(d[0],0.)

    def test_slip_partition(self):
        e=np.array([0.,.148,.148,-.16,.14,0.,-.02,0.])
        fine=np.interp(np.arange(17*(len(e)-1)+1)/17,np.arange(len(e)),e)
        a=arm_at_path(e,.02,.12)
        b=arm_at_path(fine,.02,.12)
        for i in [0,3]:
            np.testing.assert_allclose(a[i],b[i][::17],atol=1e-14)
        for i in [1,2]:
            np.testing.assert_allclose(a[i],b[i].reshape(-1,17).sum(axis=1),atol=1e-14)

    def test_invalid(self):
        z=np.zeros(2)
        for a in [0.,-1.,np.nan,np.inf]:
            self.assertRaises(ValueError, c.arm,z,a,'peak')
            self.assertRaises(ValueError, slip.branch,z,z,.01,a)
        self.assertRaises(ValueError,c.arm,z,.1,'unsupported')
        self.assertRaises(ValueError,slip.branch,z,np.array([.1,.1]),.1,.1)
        self.assertRaises(ValueError,slip.branch,z,np.array([0.,.1]),.1,.1)
        self.assertRaises(ValueError,c.analysis,[protocol()]*3)

    def test_recovery_and_holdout(self):
        data=[protocol() for _ in range(5)]
        for i, r in enumerate(data):
            r.specimen='T'+str(i)
        for name in ['slider-peak','slip']:
            k = [3000.,2100.,4000.,6700.]
            for r in data:
                if name=='slip':
                    r.y=slip.predict(r,dict(limit=.04,scale=.24,stiffness_Pa=k))[0]
                else:
                    r.y=c.predict(r,name,dict(parameter=.04,a=.08,stiffness_Pa=k))[0]
            # Spoil repeat and held-specimen responses only.
            for i, r in enumerate(data):
                r.y[101 if i<3 else 0:]+=1.e4
            result=c.analysis(data)
            self.assertEqual(result['held'],['T3','T4'])
            if name=='slip':
                fit=slip.extend(data,result)['fit']
                self.assertEqual((fit['limit'],fit['scale']),(.04,.24))
            else:
                fit=result['fits'][name]
                self.assertEqual((fit['parameter'],fit['a']),(.04,.08))
            self.assertLess(fit['fit_Pa'],1e-9)
            np.testing.assert_allclose(k,fit['stiffness_Pa'],atol=1e-7)

    def test_interval_exclusion(self):
        r=protocol()
        r.gaps=np.array([215])
        z=run.compact(r)
        self.assertEqual(np.count_nonzero(z.t==r.t[216]),1)
        self.assertEqual(z.t[z.gaps[0]],r.t[215])
        self.assertEqual(c.sample(z,z.y)['area'],[0.,0.,None])
        self.assertAlmostEqual(sum(z.weights(2)),1.)

    def test_dwell(self):
        r=protocol()
        self.assertIsNone(dwell.window(r,0,1,.0002))
        r.e[10:41]=.15
        r.t*=10
        i,j=dwell.window(r,0,1,.0002)
        self.assertEqual((i,j),(10,40))
        self.assertAlmostEqual(dwell.meaning(r,i,j,2*r.t),5.5)
        r.gaps=np.array([15])
        self.assertIsNone(dwell.window(r,0,1,.0002))

    def test_two_branches(self):
        r=protocol()
        k=[100.,200.,300.,400.,500.]
        f=dict(limit=.02,scale=.24,tau_s=.5,stiffness_Pa=k)
        r.y=coupled.predict(r,f)[0]
        r.y[101:]+=2.e4
        v=coupled.fit([r])['combined']
        self.assertLess(v['fit_Pa'],1e-9)
        self.assertEqual((v['limit'],v['scale'],v['tau_s']),(.02,.24,.5))
        np.testing.assert_allclose(k,v['stiffness_Pa'],atol=1e-7)
        f['tau_s']=None
        self.assertRaises(ValueError,coupled.predict,r,f)

    def test_reference_consistency(self):
        data=json.loads((c.HERE/'slip.json').read_text())
        for mode in ['primary','native']:
            ref=json.loads((c.HERE/(mode+'.json')).read_text())
            self.assertEqual(len(ref['exclusions']),16)
            for g,v in ref['groups'].items():
                f=data[mode][g]
                self.assertEqual(v['held'],list(v['per_unit'])[-2:])
                self.assertEqual(f['scores']['area32_support'],0 if g=='0p6' else 2)
                for unit,x in f['per_unit'].items():
                    self.assertEqual(x['observed'],v['per_unit'][unit]['observed'])
                    self.assertLess(abs(x['slip']['balance_J_m3']),1e-7)
                    if g!='OHA':
                        self.assertLess(x['observed']['area'][1],x['observed']['area'][0])
                        self.assertLess(x['slip']['area'][1],x['slip']['area'][0])
                held=v['held']
                for model in c.OPTIONS:
                    s=c.score(v['per_unit'],model,held)
                    c.compare(s,{k:r for k,r in v['scores'][model].items() if k!='repeat_RMSE_Pa'})
                self.assertEqual(f['fit']['scale'] is None,g=='OHA')


if __name__=='__main__':
    unittest.main()
