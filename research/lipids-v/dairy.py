"""Lipids V. Reconstruct laboratory summaries, never interpolate ingredients."""

import csv
import itertools
import json
import math
from pathlib import Path
import sys


def check(ok, message):
    if not ok:
        raise ValueError(message)


def evidence():
    """Retain printed units and half of the last reported digit for rounding tests."""
    data, rounding, rates = {}, {}, []
    units = {"stress": "Pa", "creep": "s", "unloaded": "s", "peak_strain": "1",
             "recovery": "%", "tau1": "s", "tau2": "s", "eta1": "1e6 Pa s",
             "eta2": "1e5 Pa s", "d00": "um", "d33": "um"}
    with Path(__file__).with_name("DairyEvidence.csv").open(encoding="utf-8", newline="") as f:
        for row in csv.DictReader(f):
            assay = row["id"]
            work = float(row["work_kJ_kg"] or 0)
            temp = float(row["temperature_C"])
            name, unit, raw = row["quantity"], row["unit"], row["value"]
            x = float(raw)
            check(math.isfinite(x) and x > 0, "invalid observation")
            if name == "k":
                lo, hi = float(row["lower95"]), float(row["upper95"])
                check(assay == "B" and unit == "1/(um h)" and 0 < lo <= x <= hi, "rate")
                rates.append((temp, x, lo, hi))
                continue
            check(temp == {"B": 28, "M20": 20, "M70": 70}[assay], "temperature")
            if name in ("J0", "J1", "J2"):
                expected = "1e-5/Pa" if assay == "M20" else "1/Pa"
            elif name == "eta0":
                expected = "1e6 Pa s" if assay == "M20" else "Pa s"
            else:
                expected = units[name]
            check(unit == expected and (name != "recovery" or x < 100), "units or recovery")
            scale = {"1e-5/Pa": 1e-5, "1e6 Pa s": 1e6, "1e5 Pa s": 1e5}.get(unit, 1.)
            pair = (assay, work)
            record = data.setdefault(pair, {})
            check(name not in record, "duplicate datum")
            record[name] = scale * x
            digits = len(raw.partition(".")[2])
            rounding.setdefault(pair, {})[name] = scale * 0.5 * 10**(-digits)
    check(sorted(t for t, *_ in rates) == [28, 30, 32, 32.5, 34], "butter temperatures")
    check(len(data) == 9, "missing assay")
    return data, rounding, sorted(rates)


def modes(p):
    return [(p["J" + i], p["tau" + i]) for i in ("1", "2") if "J" + i in p]


def compliance(p, seconds):
    return p["J0"] + seconds / p["eta0"] + sum(
        j * (1 - math.exp(-seconds / tau)) for j, tau in modes(p))


def pulse(p, load_s, free_s):
    """Unit step stress. All returns use Pa^-1 except the percentage."""
    check(load_s > 0 and free_s >= 0 and math.isfinite(load_s + free_s), "pulse")
    check(p["J0"] > 0 and p["eta0"] > 0 and
          all(j > 0 and tau > 0 for j, tau in modes(p)), "non-passive element")
    flow = load_s / p["eta0"]
    peak, residual = flow + p["J0"], flow
    for j, tau in modes(p):
        delayed = -j * math.expm1(-load_s / tau)
        peak += delayed
        residual += delayed * math.exp(-free_s / tau)
    # Independent step superposition, including the unloading jump at free_s = 0.
    check(math.isclose(peak, compliance(p, load_s), rel_tol=1e-12), "creep")
    diff = compliance(p, load_s + free_s) - compliance(p, free_s)
    check(math.isclose(diff, residual, rel_tol=1e-11, abs_tol=1e-16), "recovery")
    check(0 < flow <= residual <= peak, "passivity")
    return peak, residual, 100 * (1 - residual / peak)


def cold(p, half, protocol):
    stress = protocol["stress"]
    t, r = protocol["creep"], protocol["unloaded"]
    peak, residual, recovery = pulse(p, t, r)
    # Round-off study. Vary each coefficient by half its last printed unit.
    keys = ("J0", "J1", "J2", "tau1", "tau2", "eta0")
    values = [pulse(dict(p, **dict(zip(keys, corner))), t, r)[2]
              for corner in itertools.product(*[(p[k] - half[k], p[k] + half[k]) for k in keys])]
    # At *any* later observation the viscous strain is a lower bound.
    # Compare to the observed peak, independently of fitted retarded elements.
    min_viscous = stress * t / (p["eta0"] + half["eta0"])
    max_observed = (p["peak_strain"] + half["peak_strain"]) * (
        1 - (p["recovery"] - half["recovery"]) / 100)
    # The product of means bounds the geometric mean of paired products.
    # It need not equal the mean residual strain.
    ratios = [p["J" + i] * p["eta" + i] / p["tau" + i] for i in ("1", "2")]
    return {
        "peak_strain": peak * stress,
        "peak_error_percent": 100 * (stress * peak / p["peak_strain"] - 1),
        "residual_strain": residual * stress,
        "recovery_percent": recovery,
        "recovery_error_pp": recovery - p["recovery"],
        "recovery_corner_range_percent": [min(values), max(values)],
        "viscous_floor_over_peak_times_unrecovered_fraction_with_rounding": min_viscous / max_observed,
        "printed_J_times_eta_over_tau": ratios,
    }


def contrast(cool, hot):
    """Compare only inside the two creep windows. Vary pulse length as a diagnostic."""
    contrasts = []
    for t in (1, 10, 30, 60):
        a = compliance(cool, t)
        b = compliance(hot, t)
        contrasts.append({"seconds": t, "J20_per_Pa": a, "J70_per_Pa": b,
                          "J70_over_J20": b / a,
                          "hot_strain": b * hot["stress"],
                          "hot_max_recovery_percent": 100 * (1 - t / (hot["eta0"] * b))})

    def upper(t):
        return 100 * (1 - t / (hot["eta0"] * compliance(hot, t)))

    lo, hi = 1., 60.
    target = hot["recovery"]
    check(upper(lo) > target > upper(hi), "unbracketed duration")
    for _ in range(60):
        mid = (lo + hi) / 2
        if upper(mid) > target:
            lo = mid
        else:
            hi = mid
    check(abs(upper(hi) - target) < 1e-10, "hot recovery ceiling")
    return {"creep": contrasts, "hot_pulse_duration_ceiling_s": hi}


def monotone_bound(intervals):
    """Least symmetric multiplicative expansion admitting an ordered selection."""
    worst = max([1.] + [a / d for i, (a, _) in enumerate(intervals)
                        for _, d in intervals[i + 1:]])
    factor = math.sqrt(worst)
    # Independent feasibility check by a left-to-right greedy construction.
    def feasible(f):
        value = 0.
        for left, right in intervals:
            value = max(value, left / f)
            if value > right * f * (1 + 1e-14):
                return False
        return True

    check(feasible(factor) and not feasible(factor * (1 - 1e-9)), "monotone bound")
    return factor


def butter(p, rates):
    mean, weighted = p["d00"], p["d33"]
    variance = math.log(weighted / mean) / 3
    check(variance >= 0, "inconsistent lognormal moments")
    area = 6e6 * math.exp(-2.5 * variance) / mean
    # Numerical integration over the standard normal variable in log diameter.
    errors = []
    for limit in (4, 6, 8, 10):
        h = 0.01
        terms = [(math.exp(-z*z/2), mean * math.exp(z * math.sqrt(variance)))
                 for z in ((i + .5) * h for i in range(-100 * limit, 100 * limit))]
        m2, m3 = (math.fsum(w * d**k for w, d in terms) for k in (2, 3))
        errors.append(abs(6e6 * m2 / m3 / area - 1))
    check(errors[-1] < 1e-12 and errors[0] > errors[1] > errors[2], "moment quadrature")
    return {
        "log_diameter_variance": variance, "geometric_standard_deviation": math.exp(math.sqrt(variance)),
        "interface_m2_per_m3_dispersed_water": area,
        "monodisperse_d33_relative_error": 6e6 / (weighted * area) - 1,
        "relative_area_error_at_4_6_8_10_sd": errors,
        "minimum_monotone_factor_centres": monotone_bound([(x, x) for _, x, _, _ in rates]),
        "minimum_monotone_factor_intervals": monotone_bound([(a, b) for _, _, a, b in rates]),
    }


def calculate():
    data, half, rates = evidence()
    cool, hot = data["M20", 8.8], data["M70", 8.8]
    cases = []
    for w in (3.3, 4.3, 8.8, 26.3, 58.2, 73.7):
        cases.append(dict(work_kJ_kg=w, **cold(data["M20", w], half["M20", w], data["M20", 0])))
    # Independent limiting cases and explicit invalid-domain tests under -O as well.
    check(pulse({"J0": 1., "eta0": 2.}, 2, 10) == (2., 1., 50.), "Maxwell limit")
    check(pulse(cool, 10, 0)[1] > pulse(cool, 10, 10)[1], "recoil")
    for p, t, r in ((cool, 0, 10), (cool, 5, -1), (dict(cool, tau1=-1), 5, 1)):
        try:
            pulse(p, t, r)
        except ValueError:
            continue
        raise ValueError("invalid input accepted")
    return {"kind": "DERIVED laboratory contrasts only", "M20": cases,
            "M20_M70_at_8.8_kJ_kg": contrast(cool, hot), "B": butter(data["B", 0], rates)}


if __name__ == "__main__":
    if len(sys.argv) != 2 or not Path(sys.argv[1]).is_absolute() or not Path(sys.argv[1]).is_dir():
        raise SystemExit("Provide one existing absolute output directory")
    result = json.dumps(calculate(), indent=2, sort_keys=True, allow_nan=False) + "\n"
    with (Path(sys.argv[1]) / "dairy.json").open("x", encoding="utf-8") as f:f.write(result)
