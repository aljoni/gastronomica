"""One-dimensional evolving finite-volume benchmark for a closed, vented scaffold.

Synthetic fields. No thermal solver, measured transport coefficients or material surface.
Run with Python 3.9+ using only the standard library. See COLUMN.md.
"""
from dataclasses import dataclass, asdict
from math import ceil, fsum, isfinite
import argparse
import json
import subprocess
import sys
import time


@dataclass(frozen=True)
class Settings:
    height_m: float = .032
    area_m2: float = 1e-4
    void: float = .6
    density_kg_m3: float = 916.4
    permeability_m2: float = 2e-9
    viscosity_Pa_s: float = .03
    storage_Pa: float = 120.
    downward_m_s2: float = 9.80665
    event_s: float = .25
    intervals: int = 32

    def __post_init__(self):
        if (not all(isfinite(v) and v > 0 for key, v in asdict(self).items()
                    if key not in ('storage_Pa', 'permeability_m2', 'downward_m_s2'))
                or not all(isfinite(v) and v >= 0 for v in
                           (self.storage_Pa, self.permeability_m2, self.downward_m_s2))
                or self.void > 1 or not isinstance(self.intervals, int) or self.intervals % 2):
            raise ValueError('Invalid column parameters')


def validate(width, a, b, fine):
    if len(width) != len(a) or len(a) != len(b) or sum(width) != fine:
        raise ValueError('Incomplete column')
    pos = 0
    for w, x, y in zip(width, a, b):
        if not (w >= 1 and w & (w - 1) == 0 and pos % w == 0):
            raise ValueError('Misaligned dyadic cell')
        if not (x >= 0 and y >= 0 and x+y <= 1):
            raise ValueError('Invalid saturation')
        pos += w


def initial(fine, base):
    if base < 16 or fine % base or base % 16:
        raise ValueError('Need a base multiple of 16 and dyadic refinement')
    width = [fine//base] * base
    a, b = [], []
    for i in range(base):
        j = 16*i//base
        s = .625 if 4 <= j < 12 else .0625
        y = .0625 if j == 8 else 0.
        a.append(s-y)
        b.append(y)
    validate(width, a, b, fine)
    return width, a, b


def integrals(mesh, fine, cfg):
    """Label masses, label first moments about z=0, storage potential."""
    width, a, b = mesh
    mass_a, mass_b, moment_a, moment_b, storage = [], [], [], [], []
    pos = 0
    for w, x, y in zip(width, a, b):
        z = cfg.height_m * (pos + .5*w)/fine
        pore = cfg.area_m2 * cfg.void * cfg.height_m * w/fine
        kg = cfg.density_kg_m3 * pore
        mass_a.append(x*kg)
        mass_b.append(y*kg)
        moment_a.append(x*kg*z)
        moment_b.append(y*kg*z)
        storage.append(.5*cfg.storage_Pa*pore*(x+y)**2)
        pos += w
    return tuple(map(fsum, (mass_a, mass_b, moment_a, moment_b, storage)))


def indicators(a, b, labels):
    s = [x+y for x, y in zip(a, b)]
    jump = [abs(s[i]-s[i+1]) for i in range(len(s)-1)]
    if labels:
        for i, diff in enumerate(jump):
            jump[i] = max(diff, abs(a[i]-a[i+1]), 10*abs(b[i]-b[i+1]))
    return [0.] + jump + [0.]


def adapt(mesh, fine, base, tol, labels):
    """One pass of sibling merging, then split steep interfaces and balance 2:1."""
    if not (0 < tol < 1):
        raise ValueError('Tolerance must be in (0,1)')
    validate(*mesh, fine)
    width, a, b = mesh
    change = indicators(a, b, labels)
    nxt = [], [], []
    i = pos = merges = splits = 0
    storage_loss = moment_a = moment_b = 0.
    abs_moment_a = abs_moment_b = 0.
    while i < len(width):
        w = width[i]
        x, y = a[i], b[i]
        if (w*2 <= fine//base and pos % (2*w) == 0 and i+1 < len(width)
                and width[i+1] == w and max(change[i:i+3]) < tol/4):
            # Exact local changes before unit conversion. Uniform splitting adds neither.
            da, db = a[i+1]-x, b[i+1]-y
            storage_loss += .25*(da+db)**2*w
            moment_a -= .5*w*w*da
            moment_b -= .5*w*w*db
            abs_moment_a += .5*w*w*abs(da)
            abs_moment_b += .5*w*w*abs(db)
            x, y = .5*(x+a[i+1]), .5*(y+b[i+1])
            w *= 2
            merges += 1
            i += 1
        nxt[0].append(w)
        nxt[1].append(x)
        nxt[2].append(y)
        pos += w
        i += 1
    while True:
        width, a, b = nxt
        change = indicators(a, b, labels)
        split = [w > 1 and (max(change[i], change[i+1]) > tol
                             or (i > 0 and w > 2*width[i-1])
                             or (i+1 < len(width) and w > 2*width[i+1]))
                 for i, w in enumerate(width)]
        if not any(split):
            break
        nxt = [], [], []
        for i, w in enumerate(width):
            count = 2 if split[i] else 1
            splits += count-1
            nxt[0].extend([w//count]*count)
            nxt[1].extend([a[i]]*count)
            nxt[2].extend([b[i]]*count)
    validate(*nxt, fine)
    return nxt, (splits, merges, storage_loss, moment_a, moment_b, abs_moment_a, abs_moment_b)


def evolve(mesh, fine, cfg, gravity, duration, safety):
    """One interval on the current mesh. Face fluxes come from one old state."""
    if not (0 < safety < 1 and 0 < duration < float('inf') and isfinite(gravity)):
        raise ValueError('Invalid integration limits')
    validate(*mesh, fine)
    width, a, b = mesh
    h = [cfg.height_m*w/fine for w in width]
    n = len(width)
    mobility = cfg.permeability_m2/(cfg.void*cfg.viscosity_Pa_s)
    k = cfg.storage_Pa
    rho_g = gravity*cfg.density_kg_m3
    bound = 2*mobility*(k + abs(rho_g)*max(h))/min(h)**2
    steps = max(1, ceil(duration*bound/safety))
    dt = duration/steps
    ratio = [dt/r for r in h]
    gap = [.5*(h[i-1]+h[i]) for i in range(1, n)]
    coeff = [mobility/r for r in gap]
    drive = [rho_g*r for r in gap]
    fa = [0.]*n
    fb = [0.]*n
    dissipated = 0.
    # fa[i], fb[i] are oriented fluxes on the upper face. Last entry is the
    # zero boundary at both ends, so fa[i-1] at i==0 uses the same zero.
    for _ in range(steps):
        power = 0.
        for i in range(n-1):
            left = a[i]+b[i]
            right = a[i+1]+b[i+1]
            dp = k*(left-right) + drive[i]
            if dp > 0:
                f = coeff[i]*dp*(1-right)
                fa[i], fb[i] = f*a[i], f*b[i]
            else:
                f = coeff[i]*dp*(1-left)
                fa[i], fb[i] = f*a[i+1], f*b[i+1]
            power += dp*(fa[i]+fb[i])
        correction = 0.
        for i in range(n):
            da = ratio[i]*(fa[i-1]-fa[i])
            db = ratio[i]*(fb[i-1]-fb[i])
            x, y = a[i]+da, b[i]+db
            if not (x >= 0 and y >= 0 and x+y <= 1):
                raise ArithmeticError('Positivity or capacity violation')
            correction += h[i]*(da+db)*(da+db)
            a[i], b[i] = x, y
        q = dt*power - .5*k*correction
        if not q >= 0:
            raise ArithmeticError('Negative mechanical loss')
        dissipated += q
    return steps, cfg.area_m2*cfg.void*dissipated


def solve(fine, base, tol, labels, safety, cfg=Settings()):
    start_ns = time.perf_counter_ns()
    mesh = initial(fine, base)
    m0, n0, x0, y0, u0 = integrals(mesh, fine, cfg)
    g = -cfg.downward_m_s2
    initial_J = u0-g*(x0+y0)
    step_count = cells = splits = merges = 0
    diss = work = storage_loss = grav_map = abs_grav_map = 0.
    remap_a = remap_b = abs_remap_a = abs_remap_b = 0.
    max_err_a = max_err_b = max_err_mech = max_s = 0.
    min_s = 1.
    mass_per_tick = cfg.void*cfg.area_m2*cfg.height_m*cfg.density_kg_m3/fine
    dz_moment = mass_per_tick*cfg.height_m/fine
    history = []
    for j in range(cfg.intervals+1):
        if j == cfg.intervals//2:
            _, _, x, y, _ = integrals(mesh, fine, cfg)
            work += 2*g*(x+y)
            g = -g
        if fine != base and j < cfg.intervals:
            mesh, actions = adapt(mesh, fine, base, tol, labels)
            ns, nm, loss, da, db, abs_da, abs_db = actions
            splits += ns
            merges += nm
            storage_loss += loss*mass_per_tick*cfg.storage_Pa/cfg.density_kg_m3
            remap_a += da*dz_moment
            remap_b += db*dz_moment
            abs_remap_a += abs_da*dz_moment
            abs_remap_b += abs_db*dz_moment
            grav_map -= g*(da+db)*dz_moment
            abs_grav_map += abs(g)*(abs_da+abs_db)*dz_moment
        m, n, x, y, u = integrals(mesh, fine, cfg)
        max_err_a = max(max_err_a, abs(m-m0))
        max_err_b = max(max_err_b, abs(n-n0))
        mech_error = u-g*(x+y)-initial_J-work+diss+storage_loss-grav_map
        max_err_mech = max(max_err_mech, abs(mech_error))
        sat = [a+b for a, b in zip(mesh[1], mesh[2])]
        min_s, max_s = min(min_s, min(sat)), max(max_s, max(sat))
        if max_err_a > 1e-11*m0 or max_err_b > 1e-11*n0 or max_err_mech > 1e-14:
            raise ArithmeticError('Mass or mechanical accounting failed')
        history.append([v[:] for v in mesh])
        if j == cfg.intervals:
            break
        steps, q = evolve(mesh, fine, cfg, g, cfg.event_s, safety)
        diss += q
        step_count += steps
        cells += steps*len(mesh[0])
    stats = dict(fine=fine, base=base, tol=tol, both=labels, safety=safety,
                 steps=step_count, cell_updates=cells, splits=splits, merges=merges,
                 cells_by_interval=[len(row[0]) for row in history[:-1]],
                 initial_a_kg=m0, initial_b_kg=n0, max_a_error_kg=max_err_a,
                 max_b_error_kg=max_err_b, min_S=min_s, max_S=max_s,
                 hydraulic_loss_J=diss, turn_work_J=work, storage_remap_loss_J=storage_loss,
                 gravity_remap_J=grav_map, gravity_remap_abs_bound_J=abs_grav_map,
                 a_moment_remap_kg_m=remap_a, b_moment_remap_kg_m=remap_b,
                 abs_a_moment_remap_kg_m=abs_remap_a, abs_b_moment_remap_kg_m=abs_remap_b,
                 max_mechanical_residual_J=max_err_mech,
                 wall_s=(time.perf_counter_ns()-start_ns)/1e9)
    return stats, history


def expanded(mesh, target):
    width, a, b = mesh
    if target % sum(width):
        raise ValueError('Need nested grids')
    factor = target//sum(width)
    return tuple([v for w, v in zip(width, field) for _ in range(w*factor)] for field in (a, b))


def compare(history, ref, cfg):
    """Piecewise-constant overlap norms on the finest common lattice."""
    if len(history) != len(ref):
        raise ValueError('Unequal history lengths')
    n = sum(ref[0][0])
    rows = []
    for row, fine in zip(history, ref):
        a, b = expanded(row, n)
        x, y = expanded(fine, n)
        err_a = fsum(abs(u-v) for u, v in zip(a, x))/fsum(x)
        err_b = fsum(abs(u-v) for u, v in zip(b, y))/fsum(y)
        err_s = fsum(abs(p+q-(r+s)) for p, q, r, s in zip(a, b, x, y))/(fsum(x)+fsum(y))
        err_half = abs(fsum(b[:n//2])/fsum(b) - fsum(y[:n//2])/fsum(y))
        err_z = abs(fsum((i+.5)*(p-q) for i, (p, q) in enumerate(zip(b, y))))*cfg.height_m/n/fsum(y)
        rows.append((err_s, err_a, err_b, err_half, err_z))
    names = ('relative_L1_S', 'relative_L1_A', 'relative_L1_B', 'B_lower_share', 'B_centroid_m')
    return {k: dict(peak=max(col), terminal=col[-1]) for k, col in zip(names, zip(*rows))}


def ordered_diagnostic(history):
    """No passing or dispersion. Evaluate ordered material ranks on each current mesh."""
    width, a0, b0 = history[0]
    fine = sum(width)
    tagged = [i for i, y in enumerate(b0) if y > 0]
    start, end = tagged[0], tagged[-1]+1
    share = b0[start]/(a0[start]+b0[start])
    if any(b0[i] <= 0 or b0[i]/(a0[i]+b0[i]) != share for i in range(start, end)):
        raise ValueError('This diagnostic needs one uniform concentration pulse')
    cumulative = [w*(x+y) for w, x, y in zip(width, a0, b0)]
    left, right = fsum(cumulative[:start]), fsum(cumulative[:end])
    b_amount = share*(right-left)
    peak = 0.
    for w, a, b in history:
        occupied = 0.
        below = 0.
        mixed_mass = []
        ordered_mass = []
        pos = 0
        for h, x, y in zip(w, a, b):
            after = occupied+h*(x+y)
            ordered_mass.append(share*max(0., min(right, after)-max(left, occupied)))
            mixed_mass.append(h*y)
            if pos < fine//2:
                below += h*y
            pos += h
            if pos == fine//2:
                ordered_below = share*max(0., min(right, after)-left)
            occupied = after
        if abs(fsum(ordered_mass)-b_amount) > 1e-12*b_amount:
            raise ArithmeticError('Ordered diagnostic lost tracer')
        err = fsum(abs(u-v) for u, v in zip(ordered_mass, mixed_mass))/b_amount
        peak = max(peak, err)
    return dict(peak_relative_L1_B=peak, terminal_relative_L1_B=err,
                terminal_lower_B_ordered=ordered_below/b_amount,
                terminal_lower_B_mixed=below/b_amount)


def run_case(fine, base, tol, labels, safety, cfg=Settings()):
    stats, history = solve(fine, base, tol, labels, safety, cfg)
    try:
        import resource
        rss = resource.getrusage(resource.RUSAGE_SELF).ru_maxrss
        if sys.platform == 'darwin':
            stats['process_peak_bytes'] = rss
        elif sys.platform.startswith('linux'):
            stats['process_peak_bytes'] = 1024*rss
    except ImportError:
        pass
    stats['ordered'] = ordered_diagnostic(history)
    return dict(settings=asdict(cfg), stats=stats, history=history)


def worker(n, base, tol, both, safety):
    args = [sys.executable, '-IB', __file__, '--run', str(n), str(base),
            str(tol), str(int(both)), str(safety)]
    return json.loads(subprocess.check_output(args))


def sweep(quick):
    n = 32 if quick else 128
    cfg = Settings()
    ref = worker(4*n, 4*n, 0, False, .75)
    results = {'reference': ref['stats']}
    cases = [(f'U{m}', m, m, 0, False, .75) for m in (n//2, n, 2*n)]
    cases += [('time_half', n, n, 0, False, .375), ('time_quarter', n, n, 0, False, .1875)]
    cases += [(('labels_' if mode else 'saturation_')+str(tol), n, 16, tol, mode, .75)
              for tol in (.08, .04, .02) for mode in (False, True)]
    previous = None
    for name, fine, base, tol, mode, safety in cases:
        case = worker(fine, base, tol, mode, safety)
        case['stats']['error_vs_reference'] = compare(case['history'], ref['history'], cfg)
        if name == 'U'+str(n):
            previous = case
        elif name.startswith('time_'):
            case['stats']['error_vs_prior_time'] = compare(case['history'], previous['history'], cfg)
            previous = case
        results[name] = case['stats']
    return dict(settings=asdict(cfg), runs=results)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    action = parser.add_mutually_exclusive_group()
    action.add_argument('--run', nargs=5, metavar=('FINE', 'BASE', 'TOL', 'BOTH', 'SAFETY'))
    action.add_argument('--quick', action='store_true', help='small structural check with 128 reference')
    args = parser.parse_args()
    if args.run:
        fine, base, tol, labels, safety = args.run
        if labels not in ('0', '1'):
            parser.error('BOTH must be 0 or 1')
        output = run_case(int(fine), int(base), float(tol), labels == '1', float(safety))
    else:
        output = sweep(args.quick)
    print(json.dumps(output, separators=(',', ':'), allow_nan=False))
