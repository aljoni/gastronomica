"""Run and independently verify the manufactured closed pulse. Python 3.9+, POSIX."""
import csv
import hashlib
import json
import math
import os
from pathlib import Path
import subprocess
import sys
import time

OUT = Path(sys.argv[1])
EXE = OUT / "Pulse"
M, K = 512, 1/8192
A, B = (5/8, 23/32), (7/8, 1)
EAST, OUTER = (.75, 1), (.875, 1)
SUM = math.fsum
FINE = (512, 1024, 2048, 4096, 8192)
TIMES = (16, 32, 64, 128, 256, 512, 1024)


def require(ok, msg):
    if not ok:
        raise ValueError(msg)


def spectral(band, window, tau, n=None, k=None, scheme="delta"):
    # Continuum, uniform semi-discrete, or fully discrete cell averages.
    a, b = band
    l, r = window

    def term(m):
        z = math.pi*m
        p = 2*n*math.sin(z/(2*n)) if n else z
        rate = K*p*p
        if k:
            x = rate/k
            be = tau*k if scheme == "be" else 0 if scheme == "raw" else 2
            g = math.exp(-be*math.log1p(x))
            if tau*k > be:
                # Use log1p for slow modes when k is large.
                cn = (1-x/2)/(1+x/2)
                g *= (math.exp((tau*k-be)*math.log1p(-x/(1+x/2))) if x < 1
                      else cn**(tau*k-be))
        else:
            g = math.exp(-rate*tau)
        return 2*g*(math.sin(z*b)-math.sin(z*a))*(math.sin(z*r)-math.sin(z*l))/p**2

    return M*((b-a)*(r-l) + SUM(map(term, range(1, n or 257))))


def reflected(band, window, tau):
    a, b = band
    lo, hi = window
    sigma = math.sqrt(2*K*tau)

    def prim(z):
        return z*.5*math.erfc(-z/(sigma*math.sqrt(2))) + sigma/math.sqrt(2*math.pi)*math.exp(-.5*(z/sigma)**2)

    def interval(l, h):
        return prim(hi-l)-prim(hi-h)-prim(lo-l)+prim(lo-h)

    return M*SUM(interval(2*i+a, 2*i+b)+interval(2*i-b, 2*i-a) for i in (-1, 0, 1))


def crossing(phase):
    lo, hi = phase, phase+1
    for _ in range(55):
        t = (lo+hi)*.5
        tube = (1-min(t, 2-t)*.25, 1)
        if (reflected(A, tube, t) >= .01) == (phase == 0):
            hi = t
        else:
            lo = t
    return 128*hi


def reconstruct(n, k, schedule, recorded):
    # Independent linear solve in concentration with general Thomas recurrence.
    # Replay recorded pitches, with explicit restriction from a common microgrid.
    worst = 0.
    for s, (start, end) in enumerate((A, B)):
        c = [float(start <= (i+.5)/n < end) for i in range(n)]
        cells = [(i, 1) for i in range(n)]
        for j in range(2*k):
            if j in schedule:
                micro = [z for z, (_, p) in zip(c, cells) for _ in range(p)]
                cells = [(i, p) for b, p in enumerate(schedule[j])
                         for i in range(b*n//64, (b+1)*n//64, p)]
                c = [SUM(micro[i:i+p])/p for i, p in cells]
                h = [p/n for _, p in cells]
                face = [0.] + [2*K/k/(a+b) for a, b in zip(h, h[1:])] + [0.]
            t = 1 if j < 2 else .5
            d, u, v = [0.]*len(h), [0.]*len(h), [0.]*len(h)
            for i, m in enumerate(h):
                a, b = face[i], face[i+1]
                rhs = m*c[i]+(1-t)*(a*(c[i-1]-c[i])+b*(c[(i+1) % len(h)]-c[i]))
                d[i] = m+t*(a+b)+t*a*u[i-1]
                u[i] = -t*b/d[i]
                v[i] = (rhs+t*a*v[i-1])/d[i]
            c[-1] = v[-1]
            for i in reversed(range(len(c)-1)):
                c[i] = v[i]-u[i]*c[i+1]
            if (j+1) % k == 0:
                bins = [0.]*64
                for x, (i, p) in zip(c, cells):
                    bins[64*i//n] += M*x*p/n
                worst = max(worst, max(abs(x-y[s]) for x, y in zip(bins, recorded[(j+1)//k])))
    require(worst < 5e-10, "replayed mesh disagrees")
    return worst


def launch(name, args):
    start = time.perf_counter()
    with (OUT / (name+".csv")).open("xb") as out, (OUT / (name+".log")).open("xb") as err:
        proc = subprocess.Popen([str(EXE)] + list(map(str, args)), stdout=out, stderr=err)
        _, status, usage = os.wait4(proc.pid, 0)
        proc.returncode = os.waitstatus_to_exitcode(status)
    return dict(id=name, exit=proc.returncode, wall_s=time.perf_counter()-start,
                max_rss=usage.ru_maxrss, rss_unit="bytes" if sys.platform == "darwin" else "native wait4")


def cases():
    def add(n, mode="uniform", k=1024, scheme="delta", r=16, passes=0):
        plan.append((mode, n, k, r, passes, scheme))
    plan = []
    for n in (128, 256)+FINE:
        add(n)
    for k in TIMES:
        add(256, k=k)
        add(256, k=k, scheme="be")
        add(2048, "all", k)
    for mode in ("one", "all", "tight"):
        for n in FINE:
            add(n, mode)
    for n in (2752, 3648, 2304):  # Round the n=8192 adaptive cell-step budgets upwards
        add(n)
    for r in (1, 4, 64):
        add(8192, "all", r=r)
    for p in (1, 4):
        add(1024, passes=p)
    for scheme in ("raw", "delta"):
        add(4096, k=64, scheme=scheme)
    for mode in ("uniform", "all"):
        for n in (16384, 32768, 65536, 131072):
            add(n, mode)
    add(65536, "all", 2048)
    add(131072, "all", 4096)
    return dict.fromkeys(plan)


def write(file, rows):
    with (OUT / file).open("x", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=rows[0], lineterminator="\n")
        w.writeheader()
        w.writerows(rows)


def read(name, spec):
    mode, n, k, r, passes, scheme = spec
    bins = {1: [], 2: []}
    mesh = {}
    end = None
    with (OUT / (name+".csv")).open() as f:
        for key, *x in csv.reader(f):
            require(end is None, "trailing records")
            if key == "mesh":
                j, *g = map(int, x)
                require(j not in mesh and len(g) == 64 and all(p in (1, 2, 4, 8) and n % (p*64) == 0 for p in g), "bad mesh")
                mesh[j] = g
            elif key == "bin":
                slot = bins[int(x[0])]
                values = list(map(float, x[2:]))
                require(int(x[1]) == len(slot) and len(values) == 3 and all(v >= 0 for v in values)
                        and abs(SUM(values)-8) < 1e-10, "bin partition")
                slot.append(values)
            elif key == "end":
                end = list(map(float, x))
            else:
                raise ValueError(key)
    require(end and all(map(math.isfinite, end)), "missing or invalid summary")
    (updates, low, high, drift, part, resid, local, splits, merges, visits, remap_a,
     remap_b, t1, t2, peak, back) = end
    require(drift <= 512e-12 and part <= 1e-11 and resid <= 1e-11 and local <= 1e-10, "ledger")
    stride = 2*k if mode == "uniform" else k//r
    require(list(mesh) == list(range(0, 2*k, stride)), "grid sequence")
    sizes = [sum(n//(64*p) for p in g) for g in mesh.values()]
    require((min(sizes), max(sizes), sum(sizes)*stride) == (low, high, updates), "work mismatch")
    require(0 < t1 <= 128 < t2 <= 256, "crossings")
    for batch in bins.values():
        require(len(batch)==64 and all(abs(SUM(x)-y) <= 512e-12 for x, y in
                zip(zip(*batch), (48, 64, 400))), "tag balance")
    a = [v[0] for v in bins[1]]
    b = [v[1] for v in bins[2]]
    aq, bo = SUM(a[48:]), SUM(b[56:])
    require(abs(peak-aq) < 1e-10, "peak readout")
    row = dict(id=name, mode=mode, n=n, k=k, refresh=r, passes=passes, scheme=scheme,
               min_n=int(low), max_n=int(high), updates=int(updates), A_peak_mg=aq,
               B_return_mg=bo, A_peak_abs_mg=abs(aq-REF_A), B_return_abs_mg=abs(bo-REF_B),
               A_peak_L1_mg=SUM(abs(x-y) for x, y in zip(a, BIN_A)),
               B_return_L1_mg=SUM(abs(x-y) for x, y in zip(b, BIN_B)),
               A_cross_in_s=t1, A_cross_out_s=t2, A_remap_mg=remap_a, B_remap_mg=remap_b,
               splits=int(splits), merges=int(merges), remap_visits=int(visits), drift_mg=drift,
               partition=part, residual=resid, bin_drift_mg=local, B_first_inversion=back)
    return row, bins, mesh


def verify_reference(rows):
    reference = Path(__file__).with_name("summary.csv")
    with reference.open() as f:
        expected = list(csv.DictReader(f))
    require(len(rows) == len(expected), "reference count")
    for row, ref in zip(rows, expected):
        for key, value in row.items():
            if isinstance(value, float):
                tolerance = 5e-10 if key.endswith("_mg") else 1e-11
                require(abs(float(ref[key])-value) < tolerance, (key, row["id"]))
            else:
                require(ref[key] == str(value), (key, row["id"]))
    return True

def main():
    rows, perf, comparisons, snapshots = [], [], [], {}
    max_spec, max_graded = 0., 0.
    selftest = subprocess.check_output([str(EXE), "--test"], text=True)
    require(selftest == "ok\n", "self test")
    for args in ("bad 64 16 16 0 delta", "all 256 16 16 0 delta",
                 "uniform 64 31 16 0 delta", "tight 1024 64 16 1 delta",
                 "uniform 64 16 16 0 invalid"):
        result = subprocess.run([str(EXE)] + args.split(), capture_output=True)
        require(result.returncode == 2, "accepted invalid inputs")
    image = max(abs(spectral(s, w, tau)-reflected(s, w, tau)) for s in (A, B)
                for tau in (1, 2) for w in WINDOWS)
    require(image < 2e-13, "continuum check")
    for spec in cases():
        mode, n, k, r, passes, scheme = spec
        name = "_".join(map(str, spec))
        job = launch(name, spec)
        require(job["exit"] == 0, (name, "solver failed, see log"))
        perf.append(job)
        row, bins, mesh = read(name, spec)
        rows.append(row)
        snapshots[name] = dict(a=[item[0] for item in bins[1]], b=[item[1] for item in bins[2]],
                               mesh=list(mesh.values()))
        if mode == "uniform" and not passes:
            for band, window, tau, field in ((A, EAST, 1, "A_peak_mg"), (B, OUTER, 2, "B_return_mg")):
                semi = spectral(band, window, tau, n)
                discrete = spectral(band, window, tau, n, k, scheme)
                residual = abs(row[field]-discrete)
                max_spec = max(max_spec, residual)
                require(residual < 5e-10, "discrete spectrum disagrees")
                comparisons.append(dict(id=name, sensor=field, spatial_mg=semi-spectral(band, window, tau),
                                        temporal_mg=discrete-semi, residual_mg=residual))
        if n == 512 and mode != "uniform":
            max_graded = max(max_graded, reconstruct(n, k, mesh, bins))
    by = {x["id"]: x for x in rows}
    def get(m, n, k=1024, r=16, p=0, s="delta"):
        return by[f"{m}_{n}_{k}_{r}_{p}_{s}"]
    a = get("uniform", 1024, p=1)
    b = get("uniform", 1024, p=4)
    require(all(a[key] == b[key] for key in ("A_peak_mg", "B_return_mg", "A_remap_mg",
            "B_remap_mg", "A_cross_out_s")) and a["A_remap_mg"] > .5, "projection")
    require(a["A_cross_out_s"] > get("uniform", 1024)["A_cross_out_s"], "lost delay")
    require(get("uniform", 4096, 64, s="raw")["B_first_inversion"] > .7 and
            get("uniform", 4096, 64)["B_first_inversion"] < 1e-12, "startup")
    for m, n in zip(("one", "all", "tight"), (2752, 3648, 2304)):
        f, u = get(m, 8192), get("uniform", n)
        require(0 <= u["updates"]-f["updates"] < 64*2048, "rounded uniform work")
        require(f["A_peak_L1_mg"] < u["A_peak_L1_mg"] and
                ((f["B_return_L1_mg"] < u["B_return_L1_mg"]) == (m != "one")), "trade-off")
    require(get("tight", 8192)["merges"] > 0, "no coarsening")
    # Re-run one case in a fresh process and compare every byte.
    chosen = ("tight", 4096, 1024, 16, 0, "delta")
    again = launch("repeat", chosen)
    path = OUT / ("_".join(map(str, chosen))+".csv")
    repeat = hashlib.sha256(path.read_bytes()).hexdigest()
    require(again["exit"] == 0 and repeat == hashlib.sha256((OUT/"repeat.csv").read_bytes()).hexdigest(), "repeat")
    write("timing.csv", perf)
    write("summary.csv", rows)
    write("spectrum.csv", comparisons)
    for name, data in [("profiles.json", dict(a=BIN_A, b=BIN_B, profiles=snapshots)),
                       ("audit.json", dict(runs=len(rows), A_peak_mg=REF_A, B_return_mg=REF_B,
                        A_cross_in_s=crossing(0), A_cross_out_s=crossing(1),
                        continuum_gap_mg=image, discrete_gap_mg=max_spec, graded_gap_mg=max_graded,
                        repeat_sha256=repeat, reference_checked=verify_reference(rows),
                        tag_drift_mg=max(x["drift_mg"] for x in rows),
                        partition=max(x["partition"] for x in rows),
                        local_balance=max(x["residual"] for x in rows),
                        remap_bin_mg=max(x["bin_drift_mg"] for x in rows)))]:
        with (OUT/name).open("x") as f:
            json.dump(data, f, allow_nan=False)
            f.write("\n")
    print((OUT/"audit.json").read_text())


WINDOWS = [(i/64,(i+1)/64) for i in range(64)]
BIN_A = [spectral(A,w,1) for w in WINDOWS]
BIN_B = [spectral(B,w,2) for w in WINDOWS]
REF_A, REF_B = SUM(BIN_A[48:]), SUM(BIN_B[56:])
main()
