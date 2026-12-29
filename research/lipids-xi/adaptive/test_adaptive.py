"""Unit tests and optional regeneration of the full comparison receipts."""
from pathlib import Path
import json
import math
import sys
import unittest
import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0,str(HERE))
import restrict as r
import compare


class Adaptive(unittest.TestCase):
    def test_morton_and_contact(self):
        g = r.Mesh(8)
        self.assertEqual(sorted(g.index.tolist()),list(range(512)))
        values = np.zeros((512,3))
        values[:,2] = 32.
        values[:8,0] = .5
        tree = r.Tree(g,values)
        record = tree.pack(np.array([0]))
        cells,base,m,hidden = r.decode(g,record)
        obs = g.observable(m[0],0)
        self.assertAlmostEqual(obs['A_kg'],4*g.kg)
        self.assertAlmostEqual(obs['contact_m2'],2*g.h**2)
        self.assertAlmostEqual(obs['basal_W'],16*2*g.wall*g.h**2)
        self.assertAlmostEqual(hidden,m[0,3]*(1-8/512))
        self.assertAlmostEqual(base[0],.5*4/64)
        self.assertAlmostEqual(cells[0,0],.5*8/512)
        np.testing.assert_allclose(m[0,4:7],np.full(3,4*g.kg*g.h))
        self.assertEqual(len(tree.leaves('target')),1 + 2*7)

    def test_uniform_or_refined(self):
        g = r.Mesh(8)
        random = np.random.default_rng(8)
        v = random.random((512,3))*[.45,.45,16.]+[0.,0.,32.]
        tree = r.Tree(g,v)
        for mode in ('heat','joint','uniform'):
            nodes = tree.leaves(mode,512)
            reconstructed = r.decode(g,tree.pack(nodes))[0]
            np.testing.assert_allclose(reconstructed,v,atol=2e-14,rtol=0)
            q = tree.leaves(mode,64)
            data,errors = r.audit(g,v,tree,0,q,g.observable(tree.m[0],0),g.flux(v,0))
            self.assertGreater(data['restart_pressure_loss_J'],0.)
            self.assertLess(errors.max(),1e-10)
        uniform = r.Tree(g,np.full_like(v,[.25,.25,32.]))
        self.assertEqual(uniform.leaves('target').tolist(),[0])

    def test_same_moments_different_flux(self):
        # Adjacent nodes have the same total, first and quadratic moments
        # after a checkerboard rotation, but different actual face flux.
        g = r.Mesh(2)
        mesh = np.arange(8)
        def make(axis):
            donor = ((mesh>>axis)^mesh)&1
            return np.column_stack((.125+.375*donor,np.zeros(8),np.full(8,32.)))
        a,b = make(1),make(2)
        # Bottom pattern may differ but area and area-temperature are equal.
        sums = [r.Tree(g,x).m[0] for x in (a,b)]
        np.testing.assert_allclose(*sums,rtol=1e-14,atol=0)
        self.assertGreater(np.linalg.norm(g.flux(a,0)-g.flux(b,0)),1e-5)

    def test_flux_orientation(self):
        g = r.Mesh(2)
        v = np.tile([.125,.375,32.],(8,1))
        u = g.flux(v,15).reshape(3,4)
        mu = .041671*(.021416/.041671)**(.1*323.15/305.15)
        expected = .25*2e-9*r.RHO*r.gravity(15)/mu
        np.testing.assert_allclose(u,np.tile(expected[:,None],(1,4)),rtol=1e-14)
        np.testing.assert_allclose(u[:2],-g.flux(v,16).reshape(3,4)[:2])

    def test_rejections(self):
        self.assertRaises(ValueError,r.Mesh,24)
        g = r.Mesh(8)
        v = np.tile([.1,.1,35.],(512,1))
        self.assertRaises(ValueError,r.Tree,g,v,np.zeros(4))
        self.assertRaises(ValueError,r.Tree,g,v+[1,0,0])
        self.assertRaises(ValueError,r.Tree,g,v+[0,0,np.nan])
        t = r.Tree(g,v)
        self.assertRaises(ValueError,t.leaves,'heat',4)
        self.assertRaises(ValueError,r.decode,g,t.pack(np.array([0,0])))
        self.assertRaises(ValueError,r.decode,g,t.pack(np.array([1])))
        self.assertRaises(ValueError,r.decode,g,b'bad')
        row = np.frombuffer(t.pack(np.array([0])),r.RECORD).copy()
        for col,invalid in ((3,0.),(5,100.),(7,1.),(8,100.),(9,100.)):
            bad = row.copy()
            bad['moments'][0,col] = invalid
            self.assertRaises(ValueError,r.decode,g,bad.tobytes())


def verify(x,y):
    if isinstance(x,dict):
        if set(x)!=set(y):
            raise ValueError('reference metric mismatch')
        for k,v in x.items():
            verify(v,y[k])
    elif isinstance(x,list):
        if len(x)!=len(y):
            raise ValueError('reference dimensions')
        for v,w in zip(x,y):
            verify(v,w)
    elif type(x) is float:
        if not math.isclose(x,y,rel_tol=1e-8,abs_tol=1e-10):
            raise ValueError((x,y))
    elif x!=y:
        raise ValueError((x,y))


if __name__=='__main__':
    if sys.argv[1:2]==['--records']:
        low,high = map(Path,sys.argv[2:])
        for n,path in ((16,low),(32,high)):
            metrics,stats = r.experiment(path,n)
            verify(metrics,json.loads((HERE/f'result{n}.json').read_text()))
            print('Verified',n,stats)
        verify(compare.compare(low,high),json.loads((HERE/'paired.json').read_text()))
        print('Verified paired comparison')
    else:
        unittest.main()
