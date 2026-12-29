"""Equilibrium contact of a loaded paraboloid and a synthetic compliant foundation.
Python standard library. SI, kelvin, compression and work on the system positive.
See README.md before modifying this example. This is not a free liquid or food model.
"""
from dataclasses import dataclass, fields
from math import exp, pi, sqrt, log, isfinite
from typing import NamedTuple


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


class State(NamedTuple):
    T: float
    force: float
    melt: float
    d: float
    area: float
    pressure_mean: float
    K: float
    conductance: float
    E: float
    S: float
    crystal_kg: float
    retained_kg: float


@dataclass(frozen=True)
class Bed:
    radius: float = 0.030
    bed_radius: float = 0.010
    depth: float = 0.005
    K0: float = 1e8
    gamma: float = 0.75
    m: float = 0.25
    h: float = 250.0
    pressure_ref: float = 5000.
    density: float = 900.
    cp: float = 2000.
    charge: float = 0.10
    latent: float = 1e5
    Ts: float = 290.
    Tl: float = 300.
    capacity_ratio: float = 4.

    def __post_init__(self):
        for f in fields(self):
            v = getattr(self, f.name)
            require(isfinite(v) and (v >= 0 if f.name in ("m", "h", "gamma") else v > 0), f.name)
        require(270 < self.Ts < self.Tl < 330 and self.charge < 1 and self.gamma < 1, "phase limits")
        require(self.m <= 2, "outside sensitivity study")
        require(all(0 < x < float('inf') for x in (self.mass, self.C, self.Cp, self.L, self.D)),
                "bad scale")

    @property
    def mass(self): return self.density*pi*self.bed_radius**2*self.depth

    @property
    def C(self): return self.cp*self.mass

    @property
    def Cp(self): return self.C*self.capacity_ratio

    @property
    def L(self): return self.charge*self.mass*self.latent

    @property
    def D(self): return 1/self.Ts-1/self.Tl

    def penetration(self, force, x):
        return sqrt(force/(pi*self.radius*self.K0*(1-self.gamma*x)))

    def admissible(self, force):
        require(isfinite(force) and force >= 0, "force")
        d = self.penetration(force, 1.)
        require(d <= .1*self.depth and 2*self.radius*d <= self.bed_radius**2, "outside bed")
        # Bound the negative curvature of the force-relaxed potential for ALL x.
        bound = force*d*self.gamma**2/(2*(1-self.gamma)**2)
        require(bound < 270*self.D*self.L, "loss of convexity")
        require(270 < self.melting(force, 0.) < self.melting(force, 1.) < 330, "phase domain")

    def melting(self, force, x):
        d = self.penetration(force, x)
        return (1-self.gamma*pi*self.radius*self.K0*d**3/(3*self.L))/(1/self.Ts-self.D*x)

    def build(self, T, force, x):
        require(270 <= T <= 330 and 0 <= x <= 1, "state outside operating window")
        require(isfinite(force) and force >= 0, "force")
        d = self.penetration(force, x)
        area = 2*pi*self.radius*d
        p = force/area if area else 0.
        G = self.h*area*(p/self.pressure_ref)**self.m if area else 0.
        require(force == 0 or (p > 0 and (G > 0 or self.h == 0)), "underflow")
        energy = self.C*(T-self.Ts)+self.L*x+force*d/3
        entropy = self.C*log(T/self.Ts)+self.L*(x/self.Ts-self.D*x*x/2)
        a = self.mass*self.charge
        s = State(T, force, x, d, area, p, self.K0*(1-self.gamma*x), G, energy, entropy,
                  a*(1-x), a*x)
        require(all(map(isfinite, s)), "nonfinite state")
        return s

    def solve(self, force, value, mode):
        """Monotone state inversion. mode T temperature, S entropy or B = E - F d."""
        self.admissible(force)
        require(isfinite(value) and mode in ('T','S','B'), "bad state coordinate")

        def at(x):
            if mode == 'T': return value
            if mode == 'B':
                return self.Ts+(value-self.L*x+2*force*self.penetration(force,x)/3)/self.C
            return self.Ts*exp((value-self.L*(x/self.Ts-self.D*x*x/2))/self.C)

        # Endpoint inequalities are active-set conditions for minimisation, never repairs.
        if at(0.) <= self.melting(force, 0.): x = 0.
        elif at(1.) >= self.melting(force, 1.): x = 1.
        else:
            lo, hi = 0., 1.
            for _ in range(56):
                x = (lo+hi)/2
                if at(x) < self.melting(force, x): hi = x
                else: lo = x
            x = (lo+hi)/2
        return self.build(at(x), force, x)

    def step(self, s, plate, dt):
        """Second-order midpoint heat step under a dead load. The same Q cools the plate."""
        require(isfinite(dt) and dt > 0 and 270 <= plate <= 330, "inadmissible step")
        require(s == self.build(s.T, s.force, s.melt), "inconsistent state")
        self.admissible(s.force)
        limit = self.melting(s.force, s.melt)
        require((s.melt == 0 and s.T <= limit) or (s.melt == 1 and s.T >= limit)
                or abs(s.T-limit) < 2e-11, "off equilibrium")
        gmax = max(self.build(s.T,s.force,j).conductance for j in (0.,1.))
        require(dt*gmax*(1/self.C+1/self.Cp) <= .5, "reduce timestep")
        if s.T == plate or s.conductance == 0:
            return s, plate, 0., 0.
        b = s.E-s.force*s.d
        mid_q = dt*s.conductance*(plate-s.T)/2
        mid = self.solve(s.force, b+mid_q, 'B')
        q = dt*mid.conductance*(plate-mid_q/self.Cp-mid.T)
        t = self.solve(s.force, b+q, 'B')
        p = plate-q/self.Cp
        require(min(plate,s.T)-1e-11 <= min(p,t.T) <= max(p,t.T) <= max(plate,s.T)+1e-11,
                "temperature envelope")
        require((plate-s.T)*(p-t.T) >= 0, "crossed equilibrium")
        require(t.S-s.S + self.Cp*log(p/plate) >= -1e-12, "negative entropy production")
        return t, p, q, s.force*(t.d-s.d)


BASE = pi*.030*1e8*.0001**2


def protocol(bed, dt=1., load=BASE, cycling=False):
    """Every state includes cumulative interface heat, total work and external plate heat."""
    require(isfinite(dt) and dt > 0, "step")
    s = start = bed.solve(load, 286., 'T')
    t, p, heat, work, external = 0., 310., 0., 0., 0.

    def row():
        return dict(seconds=t, **s._asdict(), plate_K=p, Q_J=heat, work_J=work, ext_J=external,
                    specimen_error_J=s.E-start.E-heat-work,
                    combined_error_J=s.E-start.E + bed.Cp*(p-310)-work-external)

    yield row()
    for boundary in ((450.,570.,1020.,1800.) if cycling else (1800.,)):
        # Index from the event to keep accumulated clock error out of subsequent stages.
        anchor, index = t, 1
        while t < boundary:
            target = min(anchor+index*dt, boundary)
            require(target>t, "no clock progress")
            s,p,q,w = bed.step(s,p,target-t)
            t = target
            index += 1
            heat += q
            work += w
            yield row()
        if cycling and t in (450.,570.):
            dest = bed.solve(0. if t==450 else 2.25*load, s.S, 'S')
            work += dest.E-s.E
            s = dest
            yield row()
        if cycling and t==1020.:
            external += bed.Cp*(285.-p)
            p = 285.
            yield row()
