"""Reconstruct reflecting diffusion on fixed observation windows. No solver imports."""
import csv
import json
import math
from pathlib import Path
import sys

DEST = Path(sys.argv[1])
K = 1/8192
M = 512
A = (5/8, 23/32)
B = (7/8, 1)
GRID = 64
REGIONS = (A, B)
TESTS = ("uniform", "focus", "shifted")
SIZES = (128, 256, 512, 1024, 2048)


def check(condition, detail):
    if not condition:
        raise ValueError(detail)


def spectrum(interval, window, tau, n=None, k=None, stages=2):
    """Neumann cosine series in the continuum or cell-centred uniform discrete basis."""
    a, b = interval
    lo, hi = window

    def term(m):
        z = m * math.pi
        p = z if n is None else 2*n*math.sin(z/(2*n))
        rate = K*p*p
        if k is None:
            decay = math.exp(-tau*rate)
        else:
            x = rate/k
            decay = (1 - x + (x*x/2 if stages == 2 else 0))**(tau*k)
        return 2*decay*(math.sin(z*b)-math.sin(z*a))*(math.sin(z*hi)-math.sin(z*lo))/(p*p)

    limit = n or 257
    return M*((b-a)*(hi-lo) + math.fsum(map(term, range(1, limit))))


def reflected(interval, window, tau):
    """Check the continuum integrals independently by reflected Gaussian images."""
    a, b = interval
    lo, hi = window
    std = math.sqrt(2*K*tau)

    def primitive(z):
        return z*.5*math.erfc(-z/(std*math.sqrt(2))) + std/math.sqrt(2*math.pi)*math.exp(-.5*(z/std)**2)

    def block(l, h):
        return primitive(hi-l)-primitive(hi-h)-primitive(lo-l)+primitive(lo-h)

    return M*math.fsum(block(2*i+a, 2*i+b)+block(2*i-b, 2*i-a) for i in (-1, 0, 1))


def read(name):
    with (DEST / name).open(encoding="utf-8") as f:
        return list(csv.DictReader(f))


def expectations():
    expected = set()
    expected.add("uniform_128_128_1")
    for mesh in TESTS:
        expected.update(f"{mesh}_{n}_8192_2" for n in SIZES)
        expected.update(f"{mesh}_256_{2**i}_2" for i in range(7, 13))
        expected.add(f"{mesh}_2048_16384_2")
    for n in SIZES:
        expected.update((f"focus_{n}_{3*n*n//2048}_2", f"uniform_{3*n//2}_{n*n//1024}_2"))
    return expected


def total(y):
    return math.fsum(y)


def l1(a,b):
    return total(abs(x-y) for x,y in zip(a,b))


def main():
    entries = read("runs.csv")
    runs = {r["id"]: r for r in entries}
    check(len(entries) == len(runs) and runs.keys() == expectations(), "case list")
    bins = {(key,tau):[] for key in runs for tau in (1,2)}
    for row in read("bins.csv"):
        t = int(row["t_s"])
        check(t in (128,256), "unexpected time")
        group = bins[row["id"], t//128]
        check(int(row["bin"]) == len(group), "bin order")
        triple = tuple(float(row[x+"_mg"]) for x in "ABC")
        check(all(math.isfinite(v) and v>=0 for v in triple), "positivity")
        check(abs(total(triple)-M/GRID)<1e-10, "bin closure")
        group.append(triple)
    errors = {}
    exact = {}
    image_err = 0
    for tau in (1,2):
        for interval in REGIONS:
            windows = [(i/GRID, (i+1)/GRID) for i in range(GRID)]
            y = [spectrum(interval,w,tau) for w in windows]
            image_err = max(image_err, max(abs(v-reflected(interval,w,tau)) for v,w in zip(y,windows)))
            exact[interval,tau] = y
    check(image_err<2e-13, "analytical disagreement")
    discrete_err = 0
    for key,row in runs.items():
        n, k, stages = (int(row[f]) for f in ("n","k","stages"))
        check(key == f"{row['mesh']}_{n}_{k}_{stages}", "case metadata")
        check(int(row["tag_cell_stages"]) == 6*n*k*stages, "cost")
        debit = 2*K*(n if row["mesh"] == "uniform" else 2*n)**2/k
        check(debit <= 1 and abs(debit-float(row["max_outgoing"]))<1e-14, "exchange bound")
        check(float(row["max_source_error_mg"])<=M*1e-12
              and float(row["max_partition_error"])<=1e-11,"source ledger")
        for tau in (1,2):
            group = bins[key,tau]
            check(len(group) == GRID, "missing observations")
            a,b,c = zip(*group)
            for col,mass in zip((a,b,c),(48,64,400)):
                check(abs(total(col)-mass)<=M*1e-12,"mass")
            peak = total(a[48:])
            top = total(b[56:])
            metrics = dict(id=key,t_s=tau*128,A_quarter_mg=peak,
                           A_quarter_signed_error_mg=peak-total(exact[A,tau][48:]),
                           B_outer_eighth_mg=top,B_outer_eighth_signed_error_mg=top-total(exact[B,tau][56:]),
                           A_L1_mg=l1(a,exact[A,tau]),B_L1_mg=l1(b,exact[B,tau]),
                           A_spatial_mg="",A_temporal_mg="")
            if row["mesh"] == "uniform":
                semi = spectrum(A,(.75,1),tau,n)
                full = spectrum(A,(.75,1),tau,n,k,stages)
                outer = spectrum(B,(.875,1),tau,n,k,stages)
                discrete_err = max(discrete_err,abs(full-peak),abs(outer-top))
                metrics.update(A_spatial_mg=semi-total(exact[A,tau][48:]),A_temporal_mg=full-semi)
            errors[key,tau] = metrics
    check(discrete_err<5e-10,"fully discrete solution mismatch")

    def report(name, rows):
        with (DEST / name).open("x", newline="", encoding="utf-8") as f:
            writer = csv.DictWriter(f, fieldnames=list(rows[0]),lineterminator="\n")
            writer.writeheader()
            writer.writerows(rows)

    report("errors.csv",list(errors.values()))
    costs=[]
    for n in SIZES:
        uniform=f"uniform_{3*n//2}_{n*n//1024}_2"
        focus=f"focus_{n}_{3*n*n//2048}_2"
        check(runs[uniform]["tag_cell_stages"] == runs[focus]["tag_cell_stages"], "cost mismatch")
        for key in (uniform,focus):
            costs.append(dict(id=key,tag_cell_stages=runs[key]["tag_cell_stages"],
                              A_peak_abs_mg=abs(errors[key,1]["A_quarter_signed_error_mg"]),
                              A_peak_L1_mg=errors[key,1]["A_L1_mg"],
                              B_return_abs_mg=abs(errors[key,2]["B_outer_eighth_signed_error_mg"]),
                              B_return_L1_mg=errors[key,2]["B_L1_mg"]))
    report("cost.csv", costs)
    times=[]
    for mesh in TESTS:
        for k in (128,256,512,1024,2048):
            def level(m):
                return [row[0] for row in bins[f"{mesh}_256_{m}_2",1]]
            coarse=l1(level(k),level(2*k))
            fine=l1(level(2*k),level(4*k))
            times.append(dict(mesh=mesh,k=k,peak_L1_difference_mg=coarse,
                              observed_order=math.log2(coarse/fine)))
        # Verify decay of the time differences without assuming a uniform-grid eigenbasis.
        check(1.95 < times[-1]["observed_order"] < 2.05,"time refinement")
    report("temporal.csv",times)
    summary=dict(cases=len(runs),window_rows=len(runs)*2*GRID,
                 maximum_source_error_mg=max(float(r["max_source_error_mg"]) for r in entries),
                 maximum_partition_error=max(float(r["max_partition_error"]) for r in entries),
                 max_work_one_run=max(int(r["tag_cell_stages"]) for r in entries),
                 total_work=sum(int(r["tag_cell_stages"]) for r in entries),
                 continuum_difference_mg=image_err,discrete_difference_mg=discrete_err,
                 reference_A_peak_mg=total(exact[A,1][48:]),
                 reference_B_return_mg=total(exact[B,2][56:]))
    with (DEST/"audit.json").open("x", encoding="utf-8") as out:
        json.dump(summary,out,indent=2,sort_keys=True,allow_nan=False)
        out.write("\n")
    print(json.dumps(summary,sort_keys=True))


if __name__ == "__main__":
    main()
