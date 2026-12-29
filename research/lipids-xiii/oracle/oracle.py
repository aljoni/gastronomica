"""Independent closed-port reconstruction and material point checks.

Python 3.9+ with NumPy. Derived from the Lipids XII solid oracle in this
repository. See README.md for frozen inputs, snapshot layout and error limits.
"""
from math import atan, ceil, exp, log, sqrt
from pathlib import Path
import sys

import numpy as np

ETA = 30000.
SCALE = np.array([-.5, -.5, 1.])
FIELDS = ("xyz", "temperature", "f", "volume", "compression", "reaction", "p",
          "plastic_J", "heating_J", "drag_J")
LIMITS = (1e-11, 1e-9, 1e-10, 1e-15, 1e-6, 1e-10, 1e-10, 1e-11, 1e-8, 1e-11)


def require(test, message):
    if not test:
        raise ValueError(message)


def fixed_point(a, b, mu, resistance, t):
    """Exact separated-flow time at fixed geometry, inverted by bisection."""
    initial = mu*(a-b)
    if abs(initial) <= resistance:
        return 0.
    c = np.sign(initial)*resistance/(mu*b)
    # y = exp(p). The attracting positive root lies between 0 and
    # the larger of 1 and the no-yield compression limit for these cases.
    lo, hi = 0., max(1., (a/b)**(1./3.))
    for _ in range(64):
        y = (lo+hi)/2
        if y**3+c*y < a/b:
            lo = y
        else:
            hi = y
    r = (lo+hi)/2
    disc = sqrt(3*r*r+4*c)

    def primitive(y):
        q = y*y+r*y+r*r+c
        return (-log(abs(y-r)) + .5*log(q) +
                3*r/disc*atan((2*y+r)/disc))/(3*r*r+c)

    start = primitive(1.)
    near, far = 1., r
    for _ in range(60):
        y = (near+far)/2
        if (primitive(y)-start)*ETA/(mu*b) < t:
            near = y
        else:
            far = y
    return log((near+far)/2)


def mechanical(F, p):
    """Elastic energy divided by modulus, its gradient and negative d/dp."""
    inverse = np.exp(p[:, None, None, None]*SCALE)
    elastic = F*inverse
    j = np.linalg.det(elastic)
    require((j > 0).all(), "Inverted element")
    ell = np.log(j)
    co = np.linalg.inv(elastic).transpose(0, 1, 3, 2)
    deriv = elastic + (3*ell-1)[:, :, None, None]*co
    psi = (.5*((elastic**2).sum((2, 3))-3) - ell + 1.5*ell**2).mean(1)
    drive = -(deriv*elastic*SCALE).sum((2, 3)).mean(1)
    return psi, deriv*inverse, drive


def point_checks():
    duration, mu, tau = 120., 50., 20.
    for a, b in ((1.4, .5), (.5, 1.6), (1.1, 1.)):
        exact = fixed_point(a, b, mu, tau, duration)
        errors = []
        F = np.diag([sqrt(a), sqrt(a), sqrt(b)])[None, None, :, :]
        for steps in (32, 64, 128, 256):
            p = np.zeros(1)
            for _ in range(steps):
                psi, _, drive = mechanical(F, p)
                stress = mu*drive[0]
                dp = np.sign(stress)*max(0., abs(stress)-tau)*duration/(steps*ETA)
                p += dp
                drop = mu*(psi[0]-mechanical(F, p)[0][0])
                require(drop >= tau*abs(dp)-1e-12, "Point dissipation")
            errors.append(abs(p[0]-exact))
        if exact != 0:
            require(all(1.9 < x/y < 2.1 for x, y in zip(errors, errors[1:])),
                    "Expected first-order point convergence")
        else:
            require(max(errors) == 0, "Subyield creep")
        print(f"Point a={a:g} b={b:g} reference p={exact:.12g} errors",
              *(f"{v:.5g}" for v in errors))

    # Rotation and changed stress-free geometry. The axis is a material axis.
    p = np.array([.23])
    stress_free = np.diag(np.exp(-SCALE*p[0]))[None, None, :, :]
    psi, stress, drive = mechanical(stress_free, p)
    require(max(abs(psi[0]), abs(stress).max(), abs(drive[0])) < 1e-13,
            "Residual stress at Fp")
    F = np.array([[1.2, .15, .2], [.11, .8, -.07], [0., .2, 1.1]])[None, None, :, :]
    rot = np.array([[0., -.8, .6], [1., 0., 0.], [0., .6, .8]])
    psi, stress, drive = mechanical(F, p)
    other, rotated, y = mechanical(rot @ F, p)
    require(abs(psi-other).max() < 1e-13 and abs(drive-y).max() < 1e-13 and
            abs(rot @ stress-rotated).max() < 1e-13, "Rotation")
    for i in range(10):
        dF, dp = np.zeros_like(F), np.zeros_like(p)
        if i < 9:
            dF.flat[i] = 1
        else:
            dp[0] = 1
        eps = 1e-5
        plus = mechanical(F+eps*dF, p+eps*dp)[0]
        minus = mechanical(F-eps*dF, p-eps*dp)[0]
        require(abs((plus-minus)/(2*eps)-(stress*dF).sum()+drive*dp).max() < 2e-9,
                "Energy derivative")


def dynamic(before_plastic_heat=False):
    n, d = 3, .02/3
    volume = d**3
    cells = n**3
    layer = n*n
    base = (n+1)**2
    dt_limit = min(.21*1.6e7*d**2/8000, .8*9e5*d**2/14)
    count = ceil(1/dt_limit)
    dt = 1/count
    steps = 120*count
    require(steps == 6480, "Check nominal timestep")

    def grid(m):
        return np.indices((m, m, m))[::-1].reshape(3, -1).T

    xyz = d*grid(n+1)
    cube = grid(2)
    stride = np.array([1, n+1, base])
    vert = (grid(n) @ stride)[:, None] + (cube @ stride)[None, :]
    weights = np.bincount(vert.ravel())*volume/8
    body = np.zeros_like(xyz)
    body[:, 2] = -weights*900*9.81
    z0 = xyz[:, 2].copy()

    gauss = d*(.5+(cube-.5)/sqrt(3))
    basis = np.empty((8, 8, 3))
    for i, x in enumerate(gauss):
        for j, corner in enumerate(cube):
            value = np.where(corner, x/d, 1-x/d)
            basis[i, j] = np.prod(value)/value*(2*corner-1)/d

    # Dense material-coordinate Laplacian with insulated external faces.
    points = grid(n)
    adjacent = np.abs(points[:, None]-points[None, :]).sum(2) == 1
    heat = (adjacent-np.diag(adjacent.sum(1)))*2/d**2

    temp, liquid, p = np.full(cells, 15.), np.zeros(cells), np.zeros(cells)
    heating = drag = irreversible = 0.
    F = np.einsum("qva,evi->eqia", basis, xyz[vert])
    shape, pk, _ = mechanical(F, p)
    mu = np.full(cells, 1600.)
    for step in range(steps+1):
        P = mu[:, None, None, None]*pk
        forces = body.copy()
        np.add.at(forces, vert, -np.einsum("eqij,qvj->evi", P, basis)*volume/8)
        if step == steps:
            break
        forces[:base, 2] = 0.
        dx = forces/weights[:, None]*dt/1.6e7
        xyz += dx
        F = np.einsum("qva,evi->eqia", basis, xyz[vert])
        moved, _, drive = mechanical(F, p)
        exported = np.sum(body*dx) + volume*mu.dot(shape-moved)
        require(exported >= -1e-14, "Mechanical ascent")
        drag += exported

        # Euler update of signed reference strain at moved geometry.
        stress = mu*drive
        resistance = 200*(1-liquid)+20*liquid
        dp = np.sign(stress)*np.maximum(0., abs(stress)-resistance)*dt/ETA
        p += dp
        shape, pk, _ = mechanical(F, p)
        drop = mu*(moved-shape)
        require((drop >= resistance*abs(dp)-1e-10).all(), "Plastic ascent")
        irreversible += volume*drop.sum()

        # Shoelace area of each supported polygon, in current coordinates.
        ring = xyz[vert[:layer][:, [0, 1, 3, 2]], :2]
        area = .5*np.sum(ring[:, :, 0]*np.roll(ring[:, :, 1], -1, axis=1)
                         -ring[:, :, 1]*np.roll(ring[:, :, 0], -1, axis=1), axis=1)
        require((area > 0).all(), "Basal orientation")
        conductance = 100*area*4*d/(100*area+4*d)
        # Flux uses the post-plastic sensible temperature with f frozen.
        # The earlier trial deliberately retained the previous temperature.
        thermal = temp if before_plastic_heat else temp + drop/9e5
        q = (55-thermal[:layer])*conductance
        heating += dt*q.sum()
        flux = heat @ thermal
        flux[:layer] += q/volume
        # Use the total energy before relaxation. The loss of elastic storage
        # heats each cell automatically as the equilibrium phase is recovered.
        energy = 9e5*(temp-15)+13.5e6*liquid+mu*moved+dt*flux

        def equilibrium(f):
            k = (293.15+10*f)*(1-1550*shape/13.5e6)
            return 9e5*(k-288.15)+13.5e6*f+(1600-1550*f)*shape

        solid, fluid = equilibrium(0), equilibrium(1)
        require((fluid > solid).all(), "Unordered phase bounds")
        liquid = np.where(energy <= solid, 0,
                          np.where(energy >= fluid, 1, (energy-solid)/(fluid-solid)))
        mu = 1600*(1-liquid)+50*liquid
        temp = 15+(energy-13.5e6*liquid-mu*shape)/9e5

    potential = -body[:, 2].dot(xyz[:, 2]-z0)
    stored = volume*(9e5*(temp-15)+13.5e6*liquid+mu*shape).sum()
    residual = stored+potential+drag-heating
    require(abs(residual) < 1e-8, "Independent energy ledger")
    require(p.max() > 0 and irreversible > 0, "Plastic branch untested")
    print(f"{steps} substeps, maximum p {p.max():.12g}, peak height {1e3*xyz[:,2].max():.9f} mm,"
          f" dissipation {irreversible:.10g} J, residual {residual:.6g} J")
    j = np.linalg.det(F)
    sigma = P @ F.transpose(0, 1, 3, 2)
    return [xyz.ravel(), temp, liquid, j.mean(1)*volume, -sigma[:, :, 2, 2].sum(1)/j.sum(1),
            -forces[:base, 2], p, np.array([irreversible, heating, drag])]


def compare(lines, expected):
    require(len(lines) == 9 and int(lines[0]) == 6480, "Snapshot header or row count")
    errors = []
    for row, ref in zip(lines[1:], expected):
        observed = np.array([float(v) for v in row.split()])
        require(observed.shape == ref.shape, "Wrong field length")
        require(np.isfinite(observed).all(), "Nonfinite Java snapshot")
        delta = abs(observed-ref)
        errors.extend(delta if ref.size == 3 else [delta.max()])
    require(len(errors) == len(FIELDS), "Incomplete comparison")
    for name, error in zip(FIELDS, errors):
        print(f"{name} maximum absolute discrepancy {error:.9g}")
    require(all(x <= bound for x, bound in zip(errors, LIMITS)), "Investigate disagreement")


if __name__ == "__main__":
    args = sys.argv[1:]
    original = args[:1] == ["--preheat-flux"]
    if original:
        args = args[1:]
        print("Original thermal split. A mismatch against Java is expected.")
    require(len(args) <= 1, "Usage: python3 -IB oracle.py [--preheat-flux] [snapshot.txt]")
    point_checks()
    expected = dynamic(original)
    if args:
        compare(Path(args[0]).read_text(encoding="utf-8").splitlines(), expected)
