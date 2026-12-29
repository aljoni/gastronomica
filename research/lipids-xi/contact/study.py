"""Verify the isolated changing-contact benchmark and export numerical histories."""
from argparse import ArgumentParser
from csv import DictWriter
from dataclasses import asdict, replace
from itertools import chain
import json
from math import exp, fsum, log, pi, sqrt, isclose
from pathlib import Path

from bed import BASE, Bed, protocol, require


def check(value, limit, name):
    if not abs(value) <= limit:
        raise ArithmeticError(f"{name} {value} exceeds {limit}")


def must_reject(function, reason):
    try:
        function()
    except ValueError as exc:
        if str(exc) == reason:
            return reason
        raise
    raise ArithmeticError("missed rejection " + reason)


def invert_clock(b, x, T, n):
    """Independent reference time, constant BASE and initially 286 K, 310 K.
    No timestepper or state inversion. Integrate dB/dx divided by instantaneous heat rate.
    """
    require(n > 1 and n % 2 == 0 and 0 <= x <= 1, "Simpson mesh")
    d0 = sqrt(BASE / (pi*b.radius*b.K0))

    def ref(u):
        z = 1-b.gamma*u
        d = d0/sqrt(z)
        area = 2*pi*b.radius*d
        G = b.h*area*(BASE/(b.pressure_ref*area))**b.m
        a = 1/b.Ts-u*b.D
        tm = (1-BASE*b.gamma*d/(3*b.L*z))/a
        plate = 310-(b.C*(tm-286)+b.L*u-2*BASE*(d-d0)/3)/b.Cp
        slope = (tm*b.D - BASE*d*b.gamma**2/(2*b.L*z*z))/a
        dBdx = b.C*slope+b.L*a*tm
        require(dBdx > 0 and plate > tm, "reference outside heating branch")
        return dBdx/((plate-tm)*G), tm, plate, G

    _, start, pc, gc = ref(0)
    rate = 1/b.C+1/b.Cp
    if x == 0:
        return log(24/(24-rate*b.C*(T-286)))/(rate*gc)
    time = log(24/(pc-start))/(rate*gc)
    time += x/(3*n)*fsum(ref(i*x/n)[0]*(1 if i in (0,n) else 2+(i%2)*2) for i in range(n+1))
    if x == 1:
        _, end, ph, gh = ref(1)
        time += log((ph-end)/(ph-end-rate*b.C*(T-end)))/(rate*gh)
    return time


def radial(b, s, n, fitted):
    """Reconstruct contact via concentric annuli and local laws."""
    dr = (sqrt(2*b.radius*s.d) if fitted else b.bed_radius)/n
    area = force = conductance = spring = 0.
    for j in range(n):
        r = (j+.5)*dr
        compression = s.d-r*r/(2*b.radius)
        if compression <= 0:
            continue
        da = 2*pi*r*dr
        p = s.K*compression
        area += da
        force += p*da
        spring += p*da*compression/2
        conductance += b.h*(b.m+1)*(p/(2*b.pressure_ref))**b.m*da
    return {"cells": n, "area": area/s.area-1, "load": force/s.force-1,
            "elastic": spring/(s.force*s.d/3)-1, "conductance": conductance/s.conductance-1}


def adiabatic(b, n):
    """Check the work of reversible adiabatic loading with an independent force quadrature."""
    start = prev = b.solve(0.,295.,'T')
    w = 0.
    for j in range(1, n+1):
        s = b.solve(BASE*(j/n)**2,start.S,'S')
        w += .5*(s.force+prev.force)*(s.d-prev.d)
        check(s.S-start.S, 2e-14, "entropy")
        prev = s
    return {"segments": n, "work_J": w, "work_minus_dE_J": w-(s.E-start.E),
            "dT_K": s.T-start.T, "delta_melt": s.melt-start.melt}


def sweep(b, dt, cycling=False):
    err = mass = err_s = 0.
    spec_entropy = None
    rows = []
    for r in protocol(b,dt,cycling=cycling):
        err = max(err, abs(r["combined_error_J"]), abs(r["specimen_error_J"]))
        mass = max(mass, abs(r['crystal_kg']+r['retained_kg']-b.mass*b.charge))
        require(min(r['crystal_kg'],r['retained_kg']) >= 0, "negative inventory")
        entropy = r["S"] + b.Cp * log(r["plate_K"]/310)
        key = r["ext_J"]
        if spec_entropy is not None and key == old:
            err_s = max(err_s, spec_entropy-entropy)
        spec_entropy, old = entropy, key
        if r['seconds'] in (0,450,570,1020,1800):
            rows.append({k:v for k,v in r.items() if k not in (
                'S','E','K','crystal_kg','retained_kg','combined_error_J','specimen_error_J')})
    check(err, 1e-9, "first law")
    check(mass, 1e-18, "mass")
    check(err_s, 1e-12, "second law")
    if cycling:
        require(len(rows)==8 and rows[2]['T']==rows[3]['T'] and rows[2]['Q_J']==rows[3]['Q_J']
                and rows[2]['conductance']==0 and rows[-1]['melt'] < rows[-2]['melt'],
                "cycle")
    return {"max_abs_energy_error_J":err, "max_abs_mass_error_kg":mass,
            "max_entropy_drop_closed_J_K":err_s, "states":rows}


def verify():
    b = Bed(m=.25)
    g = b.solve(BASE, 295.,'T')
    det = b.solve(0,295.,'T')
    require(b.step(g,g.T,1)==(g,g.T,0.,0.), "equilibrium")
    require(b.step(det,320,1)==(det,320,0.,0.), "detachment")
    insulated = replace(b,h=0)
    s0 = insulated.solve(BASE, 290.,'T')
    require(insulated.step(s0,320,1)==(s0,320,0.,0.), "insulated")
    rejects = [
        must_reject(lambda: replace(b,gamma=1),"phase limits"),
        must_reject(lambda: replace(b,charge=0),"charge"),
        must_reject(lambda: replace(b,m=2.5),"outside sensitivity study"),
        must_reject(lambda: replace(b,latent=.1).admissible(BASE),"loss of convexity"),
        must_reject(lambda: b.solve(-BASE,295.,'T'),"force"),
        must_reject(lambda: b.solve(10*BASE,295.,'T'),"outside bed"),
        must_reject(lambda: b.solve(BASE,220.,'T'),"state outside operating window"),
        must_reject(lambda: b.step(g,300.,1000.),"reduce timestep"),
        must_reject(lambda: b.step(b.build(290.,BASE,.8),300.,1.),"off equilibrium"),
        must_reject(lambda: b.step(g._replace(E=0.),310.,1.),"inconsistent state")]
    cold = b.solve(BASE,286.,'T')
    s, p, q, w = b.step(cold,295.,1.)
    exact = 286+9*(1-exp(-cold.conductance*(1/b.C+1/b.Cp)))/(1+b.C/b.Cp)
    check(s.T-exact, 2e-8, "fixed phase analytic exponential")
    check(w,0,"cold work")
    radial_error = {}
    for fit in (True,False):
        vals = [radial(b,g,n,fit) for n in (16,32,64,128,256,512,1024,2048)]
        for fld in ("area","load","elastic","conductance"):
            check(vals[-1][fld], 5e-5 if fit else 2e-3, "radial "+fld)
        radial_error["contact_fitted" if fit else "whole_bed"] = vals
    work = [adiabatic(b,n) for n in (16,64,256,1024)]
    check(work[-1]['work_minus_dE_J'],5e-12,"load work")
    convergence = []
    for dt in (8,4,2,1,.5,.25):
        a = sweep(b, dt)
        end = a['states'][-1]
        clocks = [invert_clock(b,end['melt'],end['T'],n) for n in (128,256)]
        check(clocks[0]-clocks[1], 1e-5,"reference stability")
        convergence.append({"step_s":dt, "end_T_K":end["T"], "clock_error_s":clocks[1]-1800,
                            "Simpson_change_s":clocks[1]-clocks[0],
                            "max_abs_energy_error_J":a["max_abs_energy_error_J"]})
    check(convergence[-1]["clock_error_s"],.001,"time refinement")
    cases = {}
    for m in (0,.25,1,2):
        c = replace(b,m=m)
        a = sweep(c,1.)
        end = a["states"][-1]
        clock = invert_clock(c, end["melt"],end["T"],256)
        check(clock-1800,.02,"warm clock")
        ratio = end["conductance"]/a["states"][0]["conductance"]
        check(ratio-2**(1-m),1e-13,"pressure sensitivity")
        cases[str(m)] = dict(G_ratio=ratio,clock_error_s=clock-1800,
                             constant_load=a,interventions=sweep(c,1.,True))
    rigid_law = sweep(replace(b,gamma=0.),1.)
    check(rigid_law["states"][-1]["work_J"],0.,"unchanged stiffness")
    return dict(version=1, units="SI projected area, kelvin, synthetic", default_parameters=asdict(b),
                load_N=BASE, rejections=rejects, cold_difference_K=s.T-exact,
                annular_relative_error=radial_error, adiabatic=work, time_refinement=convergence,
                no_softening=rigid_law, exponents=cases)


def quantize(item):
    if isinstance(item,dict):
        return {k:quantize(v) for k,v in item.items()}
    if isinstance(item,list):
        return [quantize(t) for t in item]
    if isinstance(item,float):
        return float("%.12g" % item)
    return item


def compare(a, b):
    if isinstance(a, dict):
        require(isinstance(b, dict) and a.keys() == b.keys(), "output keys")
        for k in a:
            compare(a[k],b[k])
    elif isinstance(a, list):
        require(isinstance(b, list) and len(a) == len(b), "output length")
        for x,y in zip(a,b):
            compare(x,y)
    elif isinstance(a, float):
        require(isclose(a,b,abs_tol=1e-8,rel_tol=1e-9),"reference result")
    else:
        require(a == b,"reference value")


def main():
    p = ArgumentParser(description=__doc__)
    p.add_argument('--csv',help='new path for a synthetic contact history')
    p.add_argument('--exponent', type=float)
    p.add_argument('--step', type=float)
    p.add_argument('--load', type=float, help='multiple of reference load')
    p.add_argument('--cycle', action='store_true')
    p.add_argument('--check', action='store_true', help='check both local references')
    args = p.parse_args()
    if args.csv is None:
        if args.cycle or any(v is not None for v in (args.exponent,args.step,args.load)):
            p.error('experiment settings require --csv')
        result = quantize(verify())
        if args.check:
            from texture import assessment
            for filename, generated in (("results.json", result), ("assessment.json", assessment())):
                compare(generated, json.loads(Path(__file__).with_name(filename).read_text(encoding="utf-8")))
            print("PASS synthetic contact controls, convergence, ledgers and withheld product comparisons")
        else:
            print(json.dumps(result, indent=2, allow_nan=False))
    else:
        if args.check:
            p.error('--csv and --check are separate commands')
        b = Bed(m=.25 if args.exponent is None else args.exponent)
        load = BASE if args.load is None else BASE*args.load
        dt = 1. if args.step is None else args.step
        rows = protocol(b,dt,load,args.cycle)
        b.admissible(load*(2.25 if args.cycle else 1.))
        first, second = next(rows), next(rows)
        with open(args.csv, 'x', newline='', encoding='utf-8') as f:
            w = DictWriter(f,fieldnames=list(first))
            w.writeheader()
            w.writerows(chain((first, second), rows))


if __name__ == '__main__':
    main()
