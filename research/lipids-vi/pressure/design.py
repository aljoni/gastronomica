"""Conditional local precision and ambiguity checks. All sensor errors are design assumptions."""

from math import exp, fsum, isfinite, sqrt
from stores import BASE, R_ADD, Parameters, record, require


# Known injections. V is cumulative catch. P and Q are calibrated primary
# and receiver pressure. Y is independently weighed receiver hold-up.
DESIGNS = {
    "cup": (("open", "V"),),
    "cup_receiver_pressure": (("open", "VQ"),),
    "cup_primary_pressure": (("open", "VP"),),
    "cup_storage": (("open", "VY"),),
    "cup_hold": (("open", "V"), ("hold", "V")),
    "cup_relative": (("open", "V"), ("relative", "V")),
    "cup_series": (("open", "V"), ("series", "V")),
    "cup_hold_receiver_pressure": (("open", "VQ"), ("hold", "VQ")),
    "cup_series_weak": (("open", "V"), ("series", "V")),
    "cup_series_floating": (("open", "V"), ("series", "V")),
    "cup_series_calibrated": (("open", "V"), ("series", "V")),
    "cup_both": (("open", "VPQ"),),
}
TARGET_RANK = [2, 3, 4, 3, 3, 3, 4, 4, 4, 4, 5, 4]
# σ(volume), σ(pressure), and random offset SD as fraction of pointwise SD
ERRORS = {"fine": (1e-8, 10, 0), "coarse": (5e-8, 30, 1)}


def design_signal(name, log_delta, sample, errors):
    # Use fractional perturbations around the design, no empirical measurements.
    p = Parameters(*(v * exp(dx) for v, dx in zip(BASE, log_delta)))
    resistance = R_ADD * (.01 if name.endswith("_weak") else 1)
    if len(log_delta) == 5:
        resistance *= exp(log_delta[-1])
    sv, sp, ratio = ERRORS[errors]
    signal = []
    for boundary, channels in DESIGNS[name]:
        obs = tuple(record(p, boundary, sample, resistance))
        for ch in channels:
            series = [dict(V=y.caught_m3/sv, Y=y.receiver_m3/sv,
                           P=y.primary_Pa/sp, Q=y.receiver_Pa/sp)[ch] for y in obs]
            # Inverse square root of I + ratio^2 11^T scales just the mean.
            mean = fsum(series) / len(series)
            remove = mean * (1 - 1 / sqrt(1 + len(series) * ratio ** 2))
            signal.extend(v - remove for v in series)
    if name.endswith("_calibrated"):
        signal.append(log_delta[-1] / .05)  # independent log-R observation
    return signal


def dot(x, y):
    return fsum(a * b for a, b in zip(x, y))


def norm(v):
    return sqrt(dot(v, v))


def rank_precision(cols):
    """Pivoted, twice-orthogonalised QR, max four fixture variables and one nuisance."""
    m = len(cols)
    order = list(range(m))
    r = [[0.] * m for _ in range(m)]
    cols = list(cols)
    for i in range(m):
        j = max(range(i, m), key=lambda j: norm(cols[j]))
        order[i], order[j] = order[j], order[i]
        cols[i], cols[j] = cols[j], cols[i]
        for k in range(i):
            r[k][i], r[k][j] = r[k][j], r[k][i]
        r[i][i] = norm(cols[i])
        if r[i][i] <= 1e-7 * r[0][0]:
            return i, []
        qi = [v/r[i][i] for v in cols[i]]
        for j in range(i + 1, m):
            for _ in range(2):
                proj = dot(qi, cols[j])
                r[i][j] += proj
                cols[j] = [x - proj * q for x, q in zip(cols[j], qi)]

    std = [0.] * m
    for i in range(m):
        # Diagonal of (R^T R)^-1 by solving R^T u=e_i.
        row = []
        for k in range(m):
            row.append(((k == i) - fsum(r[j][k] * row[j] for j in range(k))) / r[k][k])
        std[order[i]] = norm(row)
    return m, std


def infer(name, sample, errors, eps):
    m = 5 if name.endswith(("_calibrated", "_floating")) else 4
    cols = []
    for i in range(m):
        pert = [(k == i) * eps for k in range(m)]
        plus = design_signal(name, pert, sample, errors)
        minus = design_signal(name, [-x for x in pert], sample, errors)
        cols.append([(a - b) / (2 * eps) for a, b in zip(plus, minus)])
    rank, std = rank_precision(cols)
    return rank, std, m, len(cols[0])


def sensitivity():
    report = []
    for name, expected in zip(DESIGNS, TARGET_RANK):
        for stride in [2, 30]:
            for errors in ERRORS:
                rank, std, m, n = infer(name, stride, errors, 1e-5)
                rank2, std2, _, _ = infer(name, stride, errors, 5e-5)
                diff = max((abs(x/y - 1) for x, y in zip(std, std2)), default=0.)
                require(rank == rank2 == expected and diff < 5e-5,
                        (name, stride, errors, rank, rank2, expected, diff))
                require(all(isfinite(v) and v > 0 for v in std), std)
                report.append((name, stride, errors, n, rank, m, diff if std else "",
                               *(std + [""] * (5 - len(std)))))
    return report
