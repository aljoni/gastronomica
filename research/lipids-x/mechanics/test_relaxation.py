"""Archive-free synthetic verification and reader regressions."""
from pathlib import Path
import json
import unittest

import numpy as np
from scipy.integrate import solve_ivp
import relaxation as m
import pva
import hold


class Laws(unittest.TestCase):
    def setUp(self):
        self.t = np.array([0.,.5,1.5,2.75,3.,3.5,4.])
        self.x = np.array([0.,.1,.1,-.2,.1,-.1,0.])
        self.dt = np.diff(self.t)

    def test_exact_ramp_and_hold(self):
        tau = .5
        a = .1*(1-np.exp(-1.))
        q,p,*_ = m.history(self.x,self.dt,tau)
        np.testing.assert_allclose(q[:3],[0.,a,a*np.exp(-2.)],atol=1.e-14)
        np.testing.assert_allclose(p[:3],self.x[:3]-q[:3],atol=1.e-14)
        _,u,w,d = m.branch(self.x,self.dt,tau,.24)
        self.assertEqual(w[1],0.)
        self.assertAlmostEqual(u[1]-u[2],d[1],13)

    def test_independent_ode(self):
        tau, scale = .4,.24
        q,p,*_ = m.history(self.x,self.dt,tau)
        s,u,w,d = m.branch(self.x,self.dt,tau,scale)
        def rhs(_,a):
            r = a[0]
            e = np.exp(-a[1]/scale)
            return [rate-r/tau,abs(r)/tau,e*r*rate,e*r*r/tau*(1+abs(r)/(2*scale))]
        z = np.zeros(4)
        for i,rate in enumerate(np.diff(self.x)/self.dt):
            res = solve_ivp(rhs, (0,self.dt[i]),z,method='DOP853',rtol=2.e-12,atol=1.e-15,
                            max_step=.003)
            self.assertTrue(res.success)
            z = res.y[:,-1]
            np.testing.assert_allclose(z,[q[i+1],p[i+1],w[:i+1].sum(),d[:i+1].sum()],
                                       rtol=1.e-9,atol=1.e-11)
        self.assertGreater(p[-1],sum(abs(np.diff(self.x)-np.diff(q))))
        self.assertAlmostEqual((w-d).sum(),u[-1],13)
        self.assertTrue((d>=0).all())

    def test_partition(self):
        t = np.sort(np.r_[self.t,(self.t[:-1]+self.t[1:])/2])
        for scale in [None,.48]:
            s,u,w,d = m.branch(self.x,self.dt,2.,scale)
            sp,up,wp,dp = m.branch(np.interp(t,self.t,self.x),np.diff(t),2.,scale)
            np.testing.assert_allclose(s,sp[::2],atol=1.e-13)
            np.testing.assert_allclose(u,up[::2],atol=1.e-13)
            self.assertAlmostEqual(w.sum(),wp.sum(),13)
            self.assertAlmostEqual(d.sum(),dp.sum(),13)

    def test_log_nominal_conjugacy(self):
        e = np.linspace(0.,.3,4001)
        x,j,_ = m.transform(e,'log')
        self.assertAlmostEqual(np.trapezoid(x*j,e),.5*x[-1]**2,8)

    def test_rejection(self):
        for t,s in [(0.,.2),(.01,.2),(1.,0.),(np.nan,1.),(1.,1.e-6)]:
            with self.assertRaises(ValueError):
                m.branch(self.x,self.dt,t,s)
        for e in ([0.,1.],[0.,np.nan]):
            with self.assertRaises(ValueError):
                m.Trial(np.arange(2),np.array(e),np.zeros(2),np.full(2,.5))
        with self.assertRaises(ValueError):
            pva.read(Path(__file__))

    def test_synthetic_recovery(self):
        t = np.linspace(0.,20.,301)
        x = .15*np.sin(2*t)
        y = 1.e3*x + 1.3e3*m.branch(x,np.diff(t),1.,.48)[0]
        r = m.Trial(t,x,y,np.full(len(t),1./len(t)))
        fits = m.calibrate([r],'eng')
        f = fits['soft'][0]
        self.assertEqual(f['tau_s'],[1.])
        self.assertEqual(f['scale'],.48)
        self.assertLess(f['fit_Pa'],1.e-10)
        np.testing.assert_allclose(f['K_Pa'],[1000.,1300.],atol=1.e-7)
        for alt in ['spring','one','two']:
            self.assertGreater(fits[alt][0]['fit_Pa'],1.)

    def test_time_mean(self):
        t = np.linspace(0.,36.,71)
        np.testing.assert_allclose(pva.changes(t,3.-4*t),[-20.,-80.],atol=1.e-10)

    def test_separate_training_objects(self):
        r = m.Trial(self.t/2,self.x,self.x*5,np.full(len(self.x),1./len(self.x)))
        y = np.sin(self.t)
        test = m.Trial(self.t/2,self.x,y,r.w)
        f = m.calibrate([r],'split')['spring'][0]
        before,_ = m.predict(test,f)
        y[:] += 1000
        after,_ = m.predict(test,f)
        np.testing.assert_array_equal(before,after)

    def test_shape(self):
        t = np.arange(60)*.5
        a = np.array([.67+.25*np.exp(-t)+.08*np.exp(-t/16)])
        f = hold.fit(a,2)
        np.testing.assert_allclose(f['tau_s'],[1.,16.])
        np.testing.assert_allclose(f['amplitude'],[.25,.08])
        self.assertLess(f['fit'],1.e-13)
        with self.assertRaises(ValueError):
            hold.fit(-a,1)
        h = json.loads((pva.HERE/'hold.json').read_text())['records']
        for k in ('S3.2','S3.3'):
            self.assertGreater(h[k]['two']['RMSE_Pa'],h[k]['constant']['RMSE_Pa'])

    def test_archived_diagnostics(self):
        a = json.loads((pva.HERE/'pva.json').read_text())
        self.assertEqual(a['train'],['S1.1','S2.1'])
        b = a['series']['S3.1']
        self.assertAlmostEqual(b['measured']['change_Pa'][0],-1226.4,1)
        self.assertTrue(a['models']['eng_soft']['envelope']['unconditioned'])
        self.assertLess(b['eng_soft']['RMSE_Pa'],b['eng_spring']['RMSE_Pa'])
        f = json.loads((pva.HERE/'faber.json').read_text())
        for cadence in ('primary','native'):
            g = f[cadence]
            self.assertIsNone(g['0p6']['scores']['soft']['loop2'])
            for k in ('0p3','0p6','1p2'):
                s = g[k]['scores']
                self.assertGreater(s['soft']['loop1']['mae'],s['slip']['loop1']['mae'])
                self.assertGreater(s['soft']['c2']['mae'],s['one']['c2']['mae'])


if __name__=='__main__':
    unittest.main()
