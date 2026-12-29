"""Isothermal, confined, saturated pressure expression. SI units. See README."""
from dataclasses import dataclass, asdict, replace
import json
import math


def check(condition, reason):
    if not condition:
        raise ValueError(reason)


@dataclass(frozen=True)
class Column:
    # Manufactured test case. These are NOT measured culinary parameters.
    area_m2: float = 1e-3
    thickness_m: float = 0.01
    pore_fraction: float = 0.4
    solid_density_kg_m3: float = 950.
    fluid_density_kg_m3: float = 900.
    solid_enthalpy_J_kg: float = 20_000.
    fluid_enthalpy_J_kg: float = 90_000.
    modulus_Pa: float = 100_000.
    viscosity_Pa_s: float = 0.04
    permeability_m2: float = 1e-12
    outlet_Pa_s_m3: float = 1e11
    strain_limit: float = 0.12
    mode: str = 'porosity'

    def __post_init__(self):
        check(self.mode in ('constant', 'porosity'), 'unknown resistance law')
        for name, value in asdict(self).items():
            if name == 'mode':
                continue
            check(type(value) in (float, int) and math.isfinite(value), name)
            if 'enthalpy' not in name:
                check(value >= 0 if name == 'outlet_Pa_s_m3' else value > 0, name)
        check(self.strain_limit < self.pore_fraction < 1, 'initial solid or remaining connected pores')
        check(0 < self.volume < math.inf and 0 < self.resistance(0) < math.inf, 'invalid scale')

    @property
    def volume(self):
        return self.thickness_m * self.area_m2

    def resistance(self, strain):
        check(0 <= strain <= self.strain_limit, 'strain out of range')
        ref = self.viscosity_Pa_s * self.thickness_m / (self.area_m2 * self.permeability_m2)
        return ref if self.mode == 'constant' else ref * (1 - strain)**2 / (1 - strain / self.pore_fraction)**3


def state(c, strain):
    check(0 <= strain <= c.strain_limit, 'unsupported strain')
    solid = c.volume * (1 - c.pore_fraction) * c.solid_density_kg_m3
    fluid = c.volume * (c.pore_fraction - strain) * c.fluid_density_kg_m3
    collected = c.volume * strain * c.fluid_density_kg_m3
    retained = solid * c.solid_enthalpy_J_kg + fluid * c.fluid_enthalpy_J_kg
    volume = c.area_m2 * c.thickness_m * (1 - strain)
    return dict(strain=strain, thickness_m=c.thickness_m*(1-strain),
                pore_fraction=(c.pore_fraction-strain)/(1-strain),
                specimen_solid_kg=solid, specimen_liquid_kg=fluid, collector_liquid_kg=collected,
                specimen_H_J=retained, collector_H_J=collected*c.fluid_enthalpy_J_kg,
                stored_J=c.modulus_Pa*c.volume*strain**2/2,
                volume_error_m3=volume-solid/c.solid_density_kg_m3-fluid/c.fluid_density_kg_m3)


def validate(c, strain, load, dt):
    check(math.isfinite(dt) and dt > 0, 'positive finite step needed')
    check(0 <= strain <= c.strain_limit and math.isfinite(load), 'invalid state or load')
    drive = load - c.modulus_Pa * strain
    check(drive >= 0, 'requires backflow or tension, both unsupported')
    return drive


def step(c, strain, load, dt, sealed=False):
    """Implicit midpoint pressure balance. Return compression and work/heat terms."""
    drive = validate(c, strain, load, dt)
    check(type(sealed) is bool, 'outlet must be sealed or open')
    if sealed or drive == 0:
        return strain, 0., 0., 0.
    v, k, r = c.volume, c.modulus_Pa, c.outlet_Pa_s_m3
    lo, hi = 0., min(drive / k, c.strain_limit - strain)

    def residual(delta):
        return (v*(c.resistance(strain+delta/2)+r)/dt + k/2)*delta - drive

    check(residual(hi) >= 0, 'step reaches equilibrium too fast or exceeds strain domain')
    for _ in range(64):
        mid = (lo+hi)/2
        if residual(mid) < 0:
            lo = mid
        else:
            hi = mid
    d = (lo+hi)/2
    check(math.isclose(residual(d), 0, abs_tol=2e-13*drive), 'pressure balance')
    end = strain+d
    check(strain < end <= c.strain_limit and k*end <= load, 'invalid or unresolvable step')
    volume = d*v
    return end, load*volume, c.resistance(strain+d/2)*volume**2/dt, r*volume**2/dt


def exact(c, strain, load, dt):
    """Closed form for constant total resistance, including heat by dissipation."""
    drive = validate(c, strain, load, dt)
    check(c.mode == 'constant', 'constant law required')
    k, rs, ro = c.modulus_Pa, c.resistance(0), c.outlet_Pa_s_m3
    x = dt*k/(c.volume*(rs+ro))
    d = -drive*math.expm1(-x)/k
    check(strain+d <= c.strain_limit, 'reference outside strain domain')
    heat = -c.volume*drive**2*math.expm1(-2*x)/(2*k)
    return strain+d, load*c.volume*d, heat*rs/(rs+ro), heat*ro/(rs+ro)


def travel_time(c, end, load, panels=512):
    """Independent quadrature in the strain coordinate from rest."""
    check(validate(c, end, load, 1.) > 0, 'asymptotic limit')
    check(type(panels) is int and panels >= 2 and panels % 2 == 0, 'positive even panel count')
    h = end/panels
    def f(e):
        # Reconstruct from actual geometry and k, independently of resistance().
        p = (c.pore_fraction-e)/(1-e)
        k = c.permeability_m2*(p/c.pore_fraction)**3*((1-c.pore_fraction)/(1-p))**2
        rs = c.viscosity_Pa_s * c.thickness_m*(1-e)/(k*c.area_m2)
        if c.mode == 'constant':
            rs = c.viscosity_Pa_s * c.thickness_m/(c.permeability_m2*c.area_m2)
        return c.volume*(rs+c.outlet_Pa_s_m3)/(load-c.modulus_Pa*e)
    return (f(0.) + f(end) + math.fsum((2 if i % 2 == 0 else 4)*f(i*h)
                                        for i in range(1, panels))) * h/3


def reference(c, load, duration, panels=512):
    check(0 < load <= c.strain_limit*c.modulus_Pa, 'reference needs accessible equilibrium')
    check(0 < duration < math.inf, 'invalid duration')
    lo, hi = 0., load/c.modulus_Pa
    for _ in range(54):
        mid = (lo+hi)/2
        if mid in (lo, hi):
            break
        if travel_time(c, mid, load, panels) < duration:
            lo = mid
        else:
            hi = mid
    result = (lo+hi)/2
    check(math.isclose(travel_time(c,result,load,panels),duration, rel_tol=1e-10),
          'reference too near equilibrium')
    return result


def run(c, program):
    """Successive (load Pa, duration s, step count, blocked) intervals."""
    work, bed, outlet = [], [], []
    initial = state(c, 0.)
    e = 0.
    t = 0.
    rows = []
    for load, duration, n, blocked in program:
        check(type(n) is int and n > 0, 'positive step count')
        for _ in range(n):
            e, w, b, o = step(c, e, load, duration/n, blocked)
            work.append(w)
            bed.append(b)
            outlet.append(o)
        t += duration
        s = state(c, e)
        q = 0. if blocked else (load-c.modulus_Pa*e)/(c.resistance(e)+c.outlet_Pa_s_m3)
        W, B, O = map(math.fsum, (work, bed, outlet))
        s.update(time_s=t, load_Pa=load, sealed=blocked, flow_m3_s=q,
                 specimen_inlet_Pa=load-c.modulus_Pa*e,
                 outlet_upstream_Pa=None if blocked else q*c.outlet_Pa_s_m3,
                 work_J=W, bed_heat_J=B, outlet_heat_J=O,
                 liquid_error_kg=s['specimen_liquid_kg']+s['collector_liquid_kg']-initial['specimen_liquid_kg'],
                 enthalpy_error_J=s['specimen_H_J']+s['collector_H_J']-initial['specimen_H_J'],
                 mechanical_error_J=W-B-O-s['stored_J'])
        for key, limit in [('liquid_error_kg',1e-14),('enthalpy_error_J',1e-9),
                           ('volume_error_m3',1e-17),('mechanical_error_J',1e-12)]:
            check(abs(s[key]) <= limit, key)
        rows.append(s)
    return rows


def bench():
    base = Column()
    program = [(5000., 25., 50, False), (10000., 25., 50, True), (10000., 100., 200, False)]
    report = dict(configuration=asdict(base), pressure_cycle=run(base,program))
    for mode in ('constant','porosity'):
        c = replace(base, mode=mode)
        ref = reference(c, 10000., 100., 2048)
        delta = ref-reference(c, 10000., 100., 4096)
        check(abs(delta)<1e-12,'quadrature convergence')
        if mode == 'constant':
            check(abs(exact(c, 0.,10000.,100.)[0]-ref)<1e-12,'independent constant-law reference')
        samples = {}
        for n in (4,8,16,32,64,128,256):
            s = run(c, [(10000.,100.,n,False)])[0]
            samples[n] = s['strain']-ref
        report[mode] = dict(strain_reference=ref, quadrature_change=delta, signed_strain_errors=samples,
                            specimen=run(c,[(10000.,100.,256,False)])[0])
    # Same total resistance, interchanged bed and apparatus.
    a = replace(base, mode='constant')
    b = replace(a, permeability_m2=4*a.permeability_m2, outlet_Pa_s_m3=4*a.outlet_Pa_s_m3)
    report['apparatus_pair'] = [run(c,[(10000.,100.,256,False)])[0] for c in (a,b)]
    return report


if __name__ == '__main__':
    print(json.dumps(bench(), indent=2, allow_nan=False))
