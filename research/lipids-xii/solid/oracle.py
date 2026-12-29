"""Independent matrix assembly, phase inversion and continuum heat reference.

Run against the two plain-text exports produced by BodyCheck snapshot and robin.
Python 3.9+, NumPy 1.26+. No application classes or network access.
"""

from math import exp, pi, sin, tan
from pathlib import Path
import sys

import numpy as np


def robin(lines):
    # At zero load the bar stays straight and this experiment stays single-phase.
    # k T_z(0)=h (T(0)-Tb), T_z(L)=0. k=2, h=100, L=0.02, Bi=1.
    # Integrate the exact series over each reference layer.
    for row in lines:
        n, *observed = map(float, row.split())
        n = int(n)
        layers = np.linspace(1, 0, n + 1)
        exact = np.full(n, 19.)
        for mode in range(100):
            left, right = mode*pi, (mode+.5)*pi
            for _ in range(60):
                a = .5*(left+right)
                if a*tan(a) > 1:
                    right = a
                else:
                    left = a
            term = 4*sin(a)/(2*a+sin(2*a)) * exp(-a*a/180)
            exact += 4*term*n*np.diff(np.sin(a*layers))/a
        err = np.array(observed)-exact
        print(f"Robin {n}  L∞ {np.abs(err).max():.7g} K  RMS {np.sqrt(np.mean(err**2)):.7g} K")
        if n >= 8 and np.abs(err).max() >= .05:
            raise ValueError("Reassess resolution for the diffusion reference")


def dynamic(lines):
    # Direct coordinate calculation rather than displacement formulation.
    # Local and global node indexing use x-fastest order.
    steps = int(lines[0])
    if steps != 3096:
        raise ValueError("check the nominal explicit timestep")
    n, d, dt = 2, .01, 130/steps
    xyz = d*np.indices((3, 3, 3))[::-1].reshape(3,-1).T
    cube = np.indices((2,2,2))[::-1].reshape(3,-1).T
    root = cube @ np.array([1,3,9])
    vert = root[:,None] + root[None,:]
    weights = np.bincount(vert.ravel()) * d**3/8
    body = np.zeros_like(xyz)
    body[:,2] -= weights*900*9.81
    body[-9:,2] -= weights[-9:]*2/d*20

    # Shape-gradient tensor, q/v/index. Coordinates on [0,d]^3.
    gauss = d*(.5+(cube-.5)/np.sqrt(3))
    basis = np.empty((8,8,3))
    for i, x in enumerate(gauss):
        for j, c in enumerate(cube):
            value = np.where(c, x/d, 1-x/d)
            basis[i,j] = np.prod(value) / value * (2*c-1)/d

    temp = np.full(8,15.)
    liquid = np.zeros(8)
    # Local total internal energy including elasticity in reference volume.
    def mechanical_state():
        grad = np.einsum("qva,evi->eqia",basis,xyz[vert])
        volume = np.linalg.det(grad)
        psi = np.mean(.5*((grad**2).sum((2,3))-3) - np.log(volume)
                      + 1.5*np.log(volume)**2, axis=1)
        return grad, volume, psi

    for step in range(steps+1):
        F, J, shape = mechanical_state()
        modulus = 1600*(1-liquid)+50*liquid
        pk = modulus[:,None,None,None]*(F + (3*np.log(J)-1)[:,:,None,None] *
                                        np.linalg.inv(F).transpose(0,1,3,2))
        forces = body.copy()
        local = -np.einsum("eqij,qvj->evi",pk,basis)*d**3/8
        np.add.at(forces,vert,local)
        if step == steps:
            break
        forces[:9,2] = 0.
        xyz += forces/weights[:,None]*dt/1.6e7

        # Graph Laplacian through the material network.
        flux = np.zeros_like(temp)
        for axis in (1,2,4):
            flux += (temp[np.arange(8)^axis]-temp)*2/d**2
        ring = xyz[vert[:4,:][:,[0,1,3,2]],:2]
        area = .5*np.sum(ring[:,:,0]*np.roll(ring[:,:,1],-1,axis=1)
                        -ring[:,:,1]*np.roll(ring[:,:,0],-1,axis=1),axis=1)
        conductance = (100*area)*(4*d)/(100*area+4*d)
        flux[:4] += (55-temp[:4])*conductance/d**3
        _, _, new_shape = mechanical_state()
        energy = 9e5*(temp-15)+13.5e6*liquid+modulus*new_shape+dt*flux
        # Find the equilibrium by comparing the end states then secant
        # interpolating U at the phase bounds, using an absolute reference.
        def equilibrium_energy(f):
            k = (293.15+10*f)*(1-1550*new_shape/13.5e6)
            return 9e5*(k-288.15)+13.5e6*f+(1600-1550*f)*new_shape
        solid, fluid = equilibrium_energy(0), equilibrium_energy(1)
        liquid = np.where(energy<=solid,0,np.where(energy>=fluid,1,(energy-solid)/(fluid-solid)))
        temp = 15+(energy-13.5e6*liquid-(1600-1550*liquid)*new_shape)/9e5

    sigma = pk @ F.transpose(0,1,3,2)
    ref = [xyz.ravel(),temp,liquid,J.mean(1)*d**3,-sigma[:,:,2,2].sum(1)/J.sum(1),-forces[:9,2]]
    if len(lines) != len(ref)+1:
        raise ValueError("Missing field")
    for values, obs, name, scale in zip(ref,lines[1:],("xyz","T","f","V","stress","reaction"),
                                         (1e-11,1e-9,1e-10,1e-15,1e-6,1e-10)):
        error = np.abs(np.fromstring(obs,sep=" ")-values).max()
        print(f"Dynamic {name} max absolute SI error {error:.7g}")
        if not error < scale:
            raise ValueError("Inspect discrepancy")


if __name__ == "__main__":
    dynamic(Path(sys.argv[1]).read_text().splitlines())
    if len(sys.argv)>2:
        robin(Path(sys.argv[2]).read_text().splitlines())
