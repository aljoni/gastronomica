"""DERIVED research checks only. No tissue-specific rates or empirical qualification."""

import json
import math
from decimal import Decimal, localcontext


def check(condition, message):
    if not condition:
        raise AssertionError(message)


def exact(a, b, t):
    """Analytical fractions for initially trapped liquid. High precision for cancellation."""
    with localcontext() as ctx:
        ctx.prec = 70
        x, y = Decimal(a) * Decimal(t), Decimal(b) * Decimal(t)
        trapped = (-x).exp()
        mobile = x * trapped if x == y else x * (trapped - (-y).exp()) / (y - x)
        received = 1 - trapped - mobile if x and y else 0
        return tuple(map(float, (trapped, mobile, received)))


def step(state, a, b, dt):
    """Conservative explicit trapezoidal step on kg and J, with no external flux."""
    if not all(math.isfinite(v) and v >= 0 for v in (a, b, dt)) or max(a, b)*dt > 1:
        raise ValueError("Requires finite nonnegative inputs and max(a,b) dt <= 1")

    def advance(pools):
        trapped, mobile, received = pools
        opened, drained = (a * dt) * trapped, (b * dt) * mobile
        return trapped - opened, (mobile - drained) + opened, received + drained

    # The same fraction of donor mass and donor enthalpy travels in each stage.
    return tuple(tuple((x + y) / 2 for x, y in zip(row, advance(advance(row))))
                 for row in state)


def run(a, b, count, specific_h=1000.0):
    mass = 0.125
    initial = (mass, mass * specific_h)
    dt = 1.0 / count
    state = tuple((v, 0.0, 0.0) for v in initial)
    residual = [0.0, 0.0]
    receiver = []
    for n in range(count):
        previous = state[0][2]
        state = step(state, a, b, dt)
        if n == count // 2:
            resumed = json.loads(json.dumps(state, allow_nan=False))
        elif n > count // 2:
            resumed = step(resumed, a, b, dt)
            check(state == resumed, "state restoration changed trajectory")
        kg, joules = state
        check(min(kg) >= 0 and kg[2] >= previous, "negative mass or backflow")
        receiver.append(kg[2] / mass)
        for j, row in enumerate(state):
            error = abs(math.fsum((*row, -initial[j])))
            check(error < 1e-13 * max(abs(initial[j]), 1.0), "inventory drift")
            residual[j] = max(residual[j], error)
        for m, h in zip(kg, joules):
            check(abs(h - m * specific_h) < 1e-13 * max(abs(initial[1]), 1.0),
                  "wrong donor enthalpy")
    fractions = tuple(m / mass for m in kg)
    err = max(abs(x-y) for x, y in zip(fractions, exact(a, b, 1)))
    return receiver, dict(steps=count, max_fraction_error_at_1s=err,
                          peak_abs_ledger_residual_kg_J=residual, received_J=joules[2])


def shear_check():
    # C3. Fractional shear law. Evaluate independently with complex exponentiation.
    v, alpha = 351.5, 0.73
    w = 2 * math.pi
    g = v * (1j * w) ** alpha
    for modulus, factor in ((g.real, math.cos), (g.imag, math.sin)):
        check(modulus > 0 and math.isclose(modulus, v*w**alpha * factor(alpha*math.pi/2),
                                          rel_tol=1e-13), "shear formula mismatch")
    check((round(g.real), round(g.imag)) == (553, 1225), "C3 reference")
    return dict(storage_Pa=round(g.real, 6), loss_Pa=round(g.imag, 6),
                creep_compliance_at_1s_per_Pa=round(1/(v * math.gamma(1+alpha)), 12))


def main():
    rows = []
    for count in (32, 64, 128, 256, 512, 1024):
        first, row = run(1, 2, count)
        second, _ = run(2, 1, count)
        diff = max(abs(x-y) for x, y in zip(first, second))
        check(diff < 1e-13, "swapped receiver histories disagree")
        row["peak_abs_swap_difference_fraction"] = diff
        if rows:
            factor = rows[-1]["max_fraction_error_at_1s"] / row["max_fraction_error_at_1s"]
            check(3.8 < factor < 4.3, "lost second order")
        rows.append(row)
    for a, b in ((0, 0), (0, 2), (2, 0), (1, 1), (1, 1+1e-8), (2, 1)):
        history, row = run(a, b, 1024)
        check(row["max_fraction_error_at_1s"] < 3e-7, "reference mismatch")
        if not a or not b:
            check(max(history) == 0.0, "blocked transfer")
    check(run(1, 2, 1024, -250.0)[0] == first, "enthalpy datum affected mass")
    check(math.isclose(exact(1, 1, 1)[2], 1-2/math.e, rel_tol=1e-14), "equal rates")
    check(math.isclose(exact(1, 2, 1e-12)[2], 1e-24, rel_tol=2e-12), "early time")
    for rate in (-1, math.nan, math.inf, 2):
        try:
            step((), rate, 0, 1)
        except ValueError:
            continue
        raise AssertionError("unsafe rate accepted")
    result = dict(category="DERIVED", benchmark="isothermal liquid transfer v1",
                  mass_kg=0.125, specific_h_J_per_kg=1000, duration_s=1, rates_per_s=[1, 2],
                  exact_B_M_P_fractions=exact(1, 2, 1), swapped_B_M_P_fractions=exact(2, 1, 1),
                  refinement=rows, C3_55C_1Hz=shear_check(), checks="PASS")
    print(json.dumps(result, allow_nan=False, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
