"""Independent numerical reconstruction. Run python3 -IB newton.py path/to/bath.csv.

Rebuild the four reference bath histories with Newton iteration, tracking total
and liquid grams per band. Only the comparison reads the CSV. The additional
space/time sweeps belong to audit.py. This verifies the same backward Euler
equations by a second implementation and offers no physical validation.
"""
import csv
import json
import math
import sys

N = 64
DT = 0.25  # s
CP = 2.0   # J/(g K)
G = 1.0    # W/K
MELT = 0.010  # 1/(s K)
# Freeze rate in 1/(s K), lag in K. These are sensitivity settings.
CASES = {"history": (0.002, 2), "suppressed": (0, 2),
         "no_lag": (0.002, 0), "fast": (0.008, 2)}
FIELDS = ("C", "remaining_g", "liquidA_g", "liquidB_g",
          "excess_J", "net_in_J", "exported_J", "exportedA_g")


def initialise():
    """Independent transcription of AMF and AMF41 in Lipids VIII phase/material.csv.

    See Gerlei et al. (2024), DOI 10.3390/foods13203305, Tables 3 and 4,
    CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Values converted
    to fractions. The assigned transition bands are a numerical assumption.
    """
    # Origin, input grams, apparent solid fractions, DSC fractions, H (J/g).
    samples = [
        ("A", 14, [.424, .1389, .0271, .0023], [.4907, .1487, .011, .0001], 61.96),
        ("B", 6, [.6799, .4436, .2329, .134], [.7806, .6937, .4432, .2616], 76.14),
    ]
    bands = []
    for origin, mass, solid, dsc, heat in samples:
        base = mass * (1 - solid[0])
        # Origin, remaining g, liquid g, threshold C, transition J/g.
        bands.append([origin, base, base, None, 0])
        bands.append([origin, mass * solid[-1], 0, None, 0])
        for i, (left, right) in enumerate([(10, 20), (20, 30), (30, 35)]):
            share = solid[i] - solid[i + 1]
            latent = heat * (dsc[i] - dsc[i + 1]) / share
            for j in range(N):
                threshold = left + (j + .5) * (right - left) / N
                bands.append([origin, mass * share / N, 0, threshold, latent])
    return bands


def advance(bands, start, bath, freeze, lag):
    """Solve the discrete joule balance at fixed total masses before withdrawal."""
    temperature = start
    capacity = CP * math.fsum(q[1] for q in bands)
    for count in range(1, 31):
        residual = capacity * (temperature - start) - G * DT * (bath - temperature)
        slope = capacity + G * DT
        proposed = []
        for _, mass, liquid, threshold, latent in bands:
            new = liquid
            if threshold is not None and (temperature > threshold or temperature < threshold - lag):
                hot = temperature > threshold
                rate = MELT if hot else freeze
                driving = temperature - threshold if hot else threshold - lag - temperature
                factor = 1 / (1 + DT * rate * driving)
                new = mass - (mass - liquid) * factor if hot else liquid * factor
                residual += (new - liquid) * latent
                slope += (mass - liquid if hot else liquid) * factor**2 * DT * rate * latent
            if not 0 <= new <= mass:
                raise ArithmeticError("invalid phase reconstruction")
            proposed.append(new)
        if abs(residual) < 1e-11:
            if not 10 <= temperature <= 35:
                raise ArithmeticError("temperature outside test range")
            for band, liquid in zip(bands, proposed):
                band[2] = liquid
            return temperature, count
        temperature -= residual / slope
    raise ArithmeticError("Newton iteration did not converge")


def history(freeze, lag):
    """Heat, withdraw 3 g proportionally, then withdraw 1 g from B on reheating."""
    bands = initialise()
    temperature = 10
    supplied = exported = moved_a = 0.0
    iterations = 0
    for step in range(1921):
        if step:
            bath = 35 if (step - 1) // 480 % 2 == 0 else 10
            temperature, count = advance(bands, temperature, bath, freeze, lag)
            supplied += G * DT * (bath - temperature)
            iterations = max(count, iterations)
        if step in (360, 1320):
            target = 3 if step == 360 else 1
            pool = [q for q in bands if step == 360 or q[0] == "B"]
            ratio = target / math.fsum(q[2] for q in pool)
            if not 0 < ratio <= 1:
                raise ArithmeticError("insufficient liquid")
            for q in pool:
                removed = ratio * q[2]
                q[1] -= removed
                q[2] *= 1 - ratio
                exported += removed * (CP * (temperature - 10) + q[4])
                if q[0] == "A":
                    moved_a += removed
        if step % 8 == 0:
            total = math.fsum(q[1] for q in bands)
            excess = math.fsum(q[2] * q[4] for q in bands)
            liquids = [math.fsum(q[2] for q in bands if q[0] == tag) for tag in ("A", "B")]
            if abs(total * CP * (temperature - 10) + excess + exported - supplied) > 2e-8:
                raise ArithmeticError("independent energy check failed")
            yield step // 4, iterations, (temperature, total, *liquids, excess, supplied, exported, moved_a)


def check(path):
    """Compare eight recorded quantities at 964 checkpoints, rejecting malformed cases."""
    observations = {}
    with open(path, encoding="utf-8", newline="") as source:
        reader = csv.DictReader(source)
        if reader.fieldnames != ["case", "n", "steps_per_s", "s", *FIELDS, "worst_step_J", "balance_J"]:
            raise ValueError("unexpected bath.csv header")
        for row in reader:
            name = row["case"]
            if name in ("space", "time"):
                continue
            key = (name, int(row["s"]))
            if (name not in CASES or None in row or key in observations
                    or int(row["n"]) != N or int(row["steps_per_s"]) != 4):
                raise ValueError(f"unexpected or duplicate row {key}")
            values = tuple(float(row[k]) for k in FIELDS)
            worst, closure = float(row["worst_step_J"]), float(row["balance_J"])
            if not (all(map(math.isfinite, values)) and 0 <= worst < 2e-8 and abs(closure) < 2e-8):
                raise ValueError(f"invalid diagnostic or nonfinite field {key}")
            observations[key] = values
    if set(observations) != {(case, t) for case in CASES for t in range(0, 481, 2)}:
        raise ValueError("incomplete bath time grid")
    maxima = dict.fromkeys(FIELDS, 0.0)
    steps = 0
    for name, rates in CASES.items():
        for second, attempts, predicted in history(*rates):
            steps = max(steps, attempts)
            for field, x, y in zip(FIELDS, predicted, observations[name, second]):
                error = abs(x - y)
                if not error <= (2e-8 if field.endswith("_J") else 1e-10):
                    raise ArithmeticError(f"disagreement at {name} {second}s {field}: {x} vs {y}")
                maxima[field] = max(maxima[field], error)
    return dict(observations=len(observations), max_iterations=steps, max_abs_difference=maxima)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("Usage: python3 -IB newton.py path/to/bath.csv")
    print(json.dumps(check(sys.argv[1]), indent=2, allow_nan=False))
