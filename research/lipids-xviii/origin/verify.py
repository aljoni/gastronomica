"""Offline checks. Use python3 -IB verify.py to avoid user packages and local imports."""
import csv
import io
import json
import math
import runpy
from pathlib import Path

ROOT = Path(__file__).resolve().parent
lib = runpy.run_path(str(ROOT/"compare.py"))
initial, observe, step, condition = [lib[k] for k in ("initial", "observe", "step", "condition")]
cfg = lib["read"]("bundle.json")
start = initial(cfg)
p, mu, dt = cfg["probe_Pa"], cfg["mu_Pa_s"], cfg["probe_s"]
a, b = (condition(cfg, x)[1] for x in cfg["prepare_Pa"])


def close(x, y):
    if not math.isclose(x, y, rel_tol=1e-12, abs_tol=1e-24):
        raise AssertionError((x, y))


def check(expr):
    if not expr:
        raise AssertionError("Failed benchmark condition")


def reject(fn, *args):
    try:
        fn(*args)
    except ValueError:
        return
    raise AssertionError("Accepted invalid input")


def independent(segments, n):
    # Forward Euler directly on the remaining *volume per duct*,
    # with no access to the analytical update or its geometry helpers.
    # Default case only. Integrate strictly before breakthrough.
    radii = (25e-6, 50e-6, 100e-6)
    areas = [math.pi*r**2 for r in radii]
    volumes = [x*0.02 for x in areas]
    for pressure, duration in segments:
        for _ in range(n):
            for i, r in enumerate(radii):
                net = pressure - 0.03/r
                resistance = 8*0.1*(volumes[i]/areas[i] + 0.01)/(math.pi*r**4)
                if net > 0:
                    volumes[i] -= duration/n*net/resistance
                    check(volumes[i] > 0)
    return tuple(v/area for v, area in zip(volumes, areas)) + (0.02,)


def verify():
    evidence = lib["read"]("register.json")
    studies = evidence["studies"]
    check(len({row["material"] for row in evidence["profiles"]}) == 10)
    for row in evidence["profiles"]:
        check(row["evidence"] and row["missing"] and set(row["evidence"]) <= studies.keys())
    for ref in studies.values():
        check(ref["url"].startswith("https://doi.org/10."))
        check(all(ref.get(field) for field in ("source","rights","material","conditions",
                                                "pairing","measured","uncertainty")))
    report = lib["render"](cfg)
    printed = list(csv.reader(io.StringIO(report)))
    expected = list(csv.reader(io.StringIO((ROOT/"Reference.csv").read_text(encoding="utf-8"))))
    check(len(printed) == len(expected) and printed[0] == expected[0])
    for aa, bb in zip(printed[1:], expected[1:]):
        check(aa[:3] == bb[:3] and len(aa) == len(bb) == 6)
        for observed, ref in zip(aa[3:], bb[3:]):
            if ref:
                check(abs(float(observed) - float(ref)) <= 1e-8)
            else:
                check(not observed)
    check(lib["render"](dict(cfg, label="Unnamed")) == report)
    # Independent generated two-rate conditioning fit.
    def known(t, hours):
        rate = 1e4*math.exp(-4000/(t+273.15))
        return {"C":t,"hours":hours,"binding_pct":100*math.exp(-hours*rate)}
    close(lib["shortening_predict"](known(15,5), known(28,6), known(41,3)),
          known(41,3)["binding_pct"])
    reject(lib["shortening_predict"], known(15,5), known(15,5), known(41,3))

    family = math.pi * (1e-4)**2 * 0.02
    total, connected, accessible = observe(cfg, start, p)
    close(total, 4*family)
    close(connected, 3*family)
    close(accessible, family)
    for threshold, count in [(300,0),(600,1),(1200,2)]:
        close(observe(cfg, start, threshold)[2], count*family)
        close(observe(cfg, start, threshold+1)[2], (count+1)*family)
    for load, interval in ((0,10),(300,1e6),(2e3,0)):
        x, out, work = step(cfg, start, load, interval, mu)
        check(x == start and out == 0 and work == (0,0,0))
    closed = dict(cfg, families=[dict(f, connected=False) for f in cfg["families"]])
    check(step(closed, start, 2000, 1000, mu)[0] == start)
    depleted, out, _ = step(cfg, start, 2000, 1e6, mu)
    close(out, connected)
    check(depleted == (0,0,0,0.02))
    check(step(cfg, depleted, 2000, 1e6, mu)[1] == 0)
    close(observe(cfg, a, p)[0], observe(cfg, b, p)[0])
    close(observe(cfg, a, p)[1], observe(cfg, b, p)[1])
    check(observe(cfg, a, p)[2] < observe(cfg, b, p)[2])
    out = lambda x, t: step(cfg, x, p, t, mu)[1]
    check(out(a, 10) > out(b, 10) and out(a, 80) < out(b, 80))
    # Analytical crossover after A has exhausted the low-pressure family.
    ell = a[2]
    crossover = ell*(2*(b[2] + 0.01)-ell)*4*mu/((p-300)*1e-8)
    close(out(a, crossover), out(b, crossover))
    print("Probe rank reversal at %.8f s" % crossover)
    # Thermal null control. At fixed pressure exposure is proportional to
    # time / viscosity. Interchanging complete pulse pairs also commutes.
    for x in (a,b):
        close(step(cfg, x, p, 10, mu)[1], step(cfg, x, p, 5, mu/2)[1])
        high = step(cfg, x, p, 10, mu)
        y, partial, work = step(cfg, x, p, 3, mu)
        restored = json.loads(json.dumps(y, allow_nan=False))
        z, remaining, later = step(cfg, restored, p, 7, mu)
        for w1,w2 in zip(z, high[0]):
            close(w1,w2)
        close(partial+remaining,high[1])
        for w1,w2,w3 in zip(work,later,high[2]):
            close(w1+w2,w3)
    pulses = ((450,10,mu), (1500,10,mu/2))
    def final(schedule):
        x = start
        for pulse in schedule:
            x = step(cfg, x, *pulse)[0]
        return x
    for u,v in zip(final(pulses), final(reversed(pulses))):
        close(u,v)
    check(final(pulses) != final(((450,10,mu/2),(1500,10,mu))))
    # First-order independent numerical verification on each moving family.
    for pressure in cfg["prepare_Pa"]:
        tprep, state = condition(cfg, pressure)
        exact = step(cfg, state, p, 10, mu)[0]
        errors = []
        for n in (32,128,512,2048,8192):
            approx = independent([(pressure,tprep),(p,10)],n)
            errors.append(max(abs(x-y) for x,y in zip(approx,exact))*1e6)
        print("%g Pa preparation, max absolute error (um)" % pressure, *(round(x,6) for x in errors))
        check(errors[-1] < 2 and all(3.5 < x/y < 4.2 for x,y in zip(errors,errors[1:])))
    reject(initial, dict(cfg, status="measured"))
    reject(initial, dict(cfg, mu_Pa_s=0))
    reject(initial, dict(cfg, receiver_equivalent_m=0))
    reject(initial, dict(cfg, cos_receding=math.nan))
    reject(initial, dict(cfg, families=[dict(cfg["families"][0], count=-1)]))
    reject(condition, cfg, 299)
    reject(step, cfg, (0.03,)*4,p,1,mu)
    reject(step, cfg, start[1:],p,1,mu)
    reject(step, cfg, start,-300,1,mu)
    reject(step, cfg, start,p,-1,mu)
    reject(step, cfg, start,p,math.nan,mu)
    print("PASS structured fat comparisons and synthetic access")


if __name__ == "__main__":
    verify()
