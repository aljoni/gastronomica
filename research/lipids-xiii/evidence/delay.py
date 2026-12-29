"""Post-hoc finite recovery diagnostic on the Harnett table. See Recovery.md."""
import csv
from itertools import product
import json
import math
import sys


def max_delay(load_h, wait_h):
    """Largest residual fraction of any single passive delayed mode."""
    if not (math.isfinite(load_h) and load_h > 0 and math.isfinite(wait_h) and wait_h >= 0):
        raise ValueError("load_h > 0, wait_h >= 0 required")
    if wait_h == 0:
        return 1.0
    q = wait_h/load_h
    # max over 0 <= x = exp(-load_h/tau) <= 1 of (1-x) x**q
    return math.exp(-q*math.log1p(1/q))/(1+q)


def diagnose(source, wait_h):
    rows = csv.reader(source)
    if next(rows, []) != "duration_h,creep,se_creep,unload,se_unload,Jd,se_Jd".split(","):
        raise ValueError("unexpected CSV header")
    output = []
    for data in rows:
        load, c, ec, u, eu, j, ej = map(float, data)
        if (not all(map(math.isfinite, (c, ec, u, eu, j, ej)))
                or min(ec, eu, ej) < 0 or min(c-ec, u-eu, j-ej) <= 0):
            raise ValueError("require positive measurement and perturbed values")
        limit = max_delay(load, wait_h)

        def ratio(a, b, d):
            # hours, 10^10 Pa s, 10^-8 Pa^-1
            return 36*load*(1/b - 1/a)/d

        value = ratio(c, u, j)
        corners = [ratio(c+dc, u+du, j+dj) for dc, du, dj in product((-ec, ec), (-eu, eu), (-ej, ej))]
        output.append({"load_h": load, "required_fraction": value, "upper_bound": limit,
                       "required_range_at_SE_corners": (min(corners), max(corners)),
                       "above_upper": value > limit, "below_zero": value < 0,
                       "all_above": min(corners) > limit, "all_below": max(corners) < 0})
    if [r["load_h"] for r in output] != [8, 15, 25, 5, 8, 19]:
        raise ValueError("enter the six durations in table order")
    return output


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("specify wait time in hours")
    print(json.dumps(diagnose(sys.stdin, float(sys.argv[1])), allow_nan=False, indent=2))
