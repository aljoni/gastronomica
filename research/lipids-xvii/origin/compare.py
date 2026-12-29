"""Small retrospective comparisons on selected published summaries, see README.md."""
import argparse
import csv
import io
import json
import math
from pathlib import Path
import statistics

BASE = Path(__file__).resolve().parent


def span(values):
    return max(values) - min(values)


def retention(loss2, loss24):
    """Retrospective curves on 2–24 h. Inputs are percentage points of nominal fat.

    Only use increasing observations that require an apparent capacity below
    100 percent in the one-rate model. A zero is uninformative about rate.
    """
    if not 0 < loss2 < loss24 < 100:
        raise ValueError("require 0 < loss at 2 h < loss at 24 h < 100%")
    hazard = -math.log1p(-loss2 / 100.0)
    full24 = -100 * math.expm1(-12 * hazard)
    if loss24 >= full24:
        raise ValueError("loss pair does not imply a sub-100% exponential capacity")

    # x = exp(-2k). Then loss(24) / loss(2) = 1 + x + ... + x^11.
    # Strictly increasing. The full-capacity solution sets the upper bound.
    lo, hi = 0.0, 1 - loss2 / 100.0
    for _ in range(60):
        mid = (lo + hi) / 2
        if math.fsum(mid ** i for i in range(12)) < loss24 / loss2:
            lo = mid
        else:
            hi = mid
    x = (lo + hi) / 2
    capacity = loss2 / (1 - x)
    rate = -math.log(x) / 2
    exponent = math.log(-math.log1p(-loss24 / 100) / hazard) / math.log(12)

    # A third alternative treats prior uptake as unknown at the start of the clock.
    post_rate = math.log((100 - loss2) / (100 - loss24)) / 22
    previous = 100 - (100 - loss2) * math.exp(2 * post_rate)

    def preloaded(t):
        return 100 - (100 - previous) * math.exp(-post_rate * t)

    def capped(t):
        return -capacity * math.expm1(-rate * t)

    def stretched(t):
        return -100 * math.expm1(-hazard * (t / 2) ** exponent)

    for value, time in ((loss2, 2), (loss24, 24)):
        for law in (capped, stretched, preloaded):
            if not math.isclose(value, law(time), rel_tol=1e-12):
                raise ArithmeticError("endpoint residual too large")
    return (full24, capacity, rate, exponent, capped(8), stretched(8),
            previous, post_rate, preloaded(8))


def compare(studies, mass_g):
    if not math.isfinite(mass_g) or mass_g <= 0:
        raise ValueError("require finite positive mass of isolated lipid")
    out = io.StringIO()
    rows = csv.writer(out, lineterminator="\n")
    rows.writerow(("source", "case", "derived_quantity", "unit", "value"))

    def add(case, quantity, unit, number):
        if not math.isfinite(number):
            raise ArithmeticError("non-finite output")
        rows.writerow((study, case, quantity, unit, format(number, ".8f")))

    def records():
        return studies[study]["records"]

    study = "paired"
    contrasts = [oil - base for _, base, _, oil, _ in records()]
    add("all", "base_span", "pp", span([row[1] for row in records()]))
    add("all", "oil_span", "pp", span([row[3] for row in records()]))
    add("all", "mean_gain", "pp", statistics.mean(contrasts))
    add("all", "median_gain", "pp", statistics.median(contrasts))
    add("all", "min_gain", "pp", min(contrasts))
    add("all", "max_gain", "pp", max(contrasts))
    add("all", "min_gain_adverse_one_sd", "pp",
        min(o - so - b - sb for _, b, sb, o, so in records()))
    for pair, base, _, oil, _ in records():
        add(pair, "max_output_if_no_added_fat", "g_per_100g_input", 100 * base / oil)

    study = "animal"
    for c, label in ((1, "saturated_FA"), (2, "tri_unsaturated_TAG")):
        pair = [r[c] for r in records()[:2]]
        other = records()[2][c]
        add("pair", label + "_within", "pp", span(pair))
        add("pair_to_third", label + "_nearest", "pp", min(abs(t - other) for t in pair))

    study = "market"
    groups = {g: [peak for _, label, peak, _ in records() if label == g] for g in "BSH"}
    for g, values in groups.items():
        add(g, "within_span", "K", span(values))
    for a, b in ("BS", "BH", "SH"):
        distances = [abs(x - y) for x in groups[a] for y in groups[b]]
        add(a+b, "closest_pair", "K", min(distances))
        add(a+b, "mean_absolute_pair_distance", "K", statistics.mean(distances))
    add("BH_without_10", "closest_pair", "K",
        min(abs(x - y) for x in groups["B"] for i, group, y, _ in records()
            if group == "H" and i != 10))

    study = "survey"
    for temp, low, high in records():
        add(temp, "input_lipid", "g", mass_g)
        add(temp, "min_liquid_proxy", "g", mass_g * (1 - high / 100))
        add(temp, "max_liquid_proxy", "g", mass_g * (1 - low / 100))

    study = "history"
    for temp, a, da, b, db, ta, dta, tb, dtb in records():
        add(temp, "tempered_minus_non_tempered", "J/g", b - a)
        add(temp, "memoryless_error_floor", "J/g", abs(b - a) / 2)
        add(temp, "memoryless_error_floor_one_spread", "J/g",
            max(0, abs(b - a) - da - db) / 2)
        add(temp, "tempered_minus_non_tempered_offset", "K", tb - ta)
        add(temp, "offset_error_floor_one_spread", "K",
            max(0, abs(tb - ta) - dta - dtb) / 2)

    study = "loss"
    for gel, b2, s2, b24, s24 in records():
        q2, q24 = 100 - b2, 100 - b24
        add(gel, "reported_loss_change", "pp", q24 - q2)
        if q2 == q24 == 0:
            continue
        full, cap, rate, shape, c8, s8, prior, post, p8 = retention(q2, q24)
        add(gel, "full_24h", "%", full)
        add(gel, "full_minus_observed_24h", "pp", full - q24)
        add(gel, "capacity_fit", "%", cap)
        add(gel, "rate_fit", "1/h", rate)
        add(gel, "shape_fit", "1", shape)
        add(gel, "capped_8h", "%", c8)
        add(gel, "stretched_8h", "%", s8)
        add(gel, "prior_uptake_fit", "%", prior)
        add(gel, "post_rate_fit", "1/h", post)
        add(gel, "preloaded_8h", "%", p8)
        # Separate the printed precision (+/- 0.05 pp on means) from spread.
        worst = retention(q2 - s2 - 0.05, q24 + s24 + 0.05)[0]
        add(gel, "min_full_residual_one_sd_and_rounding", "pp",
            worst - (q24 + s24 + 0.05))
        corners = [(q2 + u*s2, q24 + v*s24) for u in (-1, 1) for v in (-1, 1)]
        fits = [retention(a, b) for a, b in corners]
        add(gel, "smallest_full_residual_one_sd", "pp",
            min(f[0] - b for f, (_, b) in zip(fits, corners)))
        add(gel, "smallest_capped_minus_stretched_8h_at_corners", "pp",
            min(f[4] - f[5] for f in fits))
    return out.getvalue()


def check(studies, actual):
    for entry in studies.values():
        for field in ("url", "location", "credit", "method", "limits", "uncertainty",
                      "rights", "status"):
            if not entry[field]:
                raise ValueError(field)
        for row in entry.get("records", []):
            if len(row) != len(entry["columns"]):
                raise ValueError("unexpected data width")
    # Recover a known parameter pair with no observations from the paper.
    trial = retention(4, 8 * (1 - 0.5 ** 12))
    if not math.isclose(trial[1], 8) or not math.isclose(trial[2], math.log(2) / 2):
        raise ArithmeticError("known exponential limit")
    for pair in ((0, 0), (1, 0), (1, 20), (-1, 8), (1, math.nan)):
        try:
            retention(*pair)
        except ValueError:
            continue
        raise ArithmeticError("accepted invalid or unidentifiable pair")
    if actual != (BASE / "Reference.csv").read_text(encoding="utf-8"):
        raise ArithmeticError("results differ from reference")
    print("PASS: register, exponential recovery, rejection and reference comparisons")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    choice = parser.add_mutually_exclusive_group()
    choice.add_argument("--check", action="store_true")
    choice.add_argument("--lipid-g", type=float, default=20, help="survey proxy only")
    args = parser.parse_args()
    data = json.loads((BASE / "register.json").read_text(encoding="utf-8"))
    result = compare(data["studies"], args.lipid_g)
    if args.check:
        check(data["studies"], result)
    else:
        print(result, end="")
