"""Two algebraic counterexamples. Run with python3 -IB limits.py."""
from fractions import Fraction as F


def check(ok, message):
    if not ok:
        raise AssertionError(message)


def rejected(function, *args):
    try:
        function(*args)
    except ValueError:
        return
    raise AssertionError("Unexpectedly feasible " + function.__name__)


def fmt(x, digits=6):
    return f"{float(x):.{digits}f}"


def same_capacity(capacity, contents):
    if capacity <= 0 or capacity != contents:
        raise ValueError("A closed, saturated cell must fill its capacity exactly")


def gas_pressure(p0, void, expansion):
    if p0 <= 0 or void <= 0 or void - expansion <= 0:
        raise ValueError("Positive absolute pressure and gas volumes required")
    return p0 * void / (void - expansion)


def volume_checks():
    # mm², mm, mL, g, kg/m³ and Pa. 1 mL = 1000 mm³.
    area, height = 400, 6
    initial = F(area * height, 1000)
    frame, oil, a, b = [initial * part / 100 for part in (35, 20, 20, 25)]
    same_capacity(initial, frame + oil + a + b)
    mass = 900 * a / 1000
    check(mass == F("0.432"), "initial A mass")
    p0, gas = 101325, initial / 20
    check(0 < gas < oil, "gas replaces part of the carrier")
    same_capacity(initial, frame + (oil - gas) + a + b + gas)
    print("Closed column | 2.4 mL, 400 mm^2, 6 mm, A = 0.432 g")
    print("rho_kg_m3  delta_mL   free_h_mm  area_at_6mm_mm2  apparent_exit_g  rigid_saturated")
    changes = {}
    for rho in (900, 810, 990):
        after = mass * 1000 / rho
        change = changes[rho] = after - a
        filled = frame + oil + after + b
        h1 = 1000 * filled / area
        area1 = 1000 * filled / height
        false_mass = 900 * area * (height - h1) / 1_000_000
        check(false_mass == -change * 900 / 1000, "height sign and unit conversion")
        same_capacity(area * h1 / 1000, filled)
        same_capacity(area1 * height / 1000, filled)
        if rho == 900:
            same_capacity(initial, filled)
        else:
            rejected(same_capacity, initial, filled)
        print(f"{rho:9d}  {fmt(change):>9}  {fmt(h1):>9}  {fmt(area1):>15}  "
              f"{fmt(false_mass):>15}  {'fits' if not change else 'infeasible'}")
    check(changes == {900: 0, 810: F(4, 75), 990: -F(12, 275)}, "signed changes")
    print("Rigid chamber with 0.120 mL of isothermal ideal gas replacing carrier")
    for rho, change in changes.items():
        p = gas_pressure(p0, gas, change)
        same_capacity(initial, frame + (oil - gas) + (a + change) + b + (gas - change))
        check(p * (gas - change) == p0 * gas, "gas amount")
        print(f"  {rho} kg/m^3    gas {fmt(gas - change)} mL    "
              f"{fmt(p, 0)} Pa absolute    {fmt(p - p0, 0)} Pa gauge")
    expansion = changes[810]
    rejected(gas_pressure, p0, expansion, expansion)
    rejected(gas_pressure, p0, initial / 50, expansion)
    ceiling = 4000
    accommodation = gas * ceiling / (p0 + ceiling)
    required = expansion * (p0 + ceiling) / ceiling
    check(accommodation < expansion and required > oil, "gas capacity limit")
    check(gas_pressure(p0, required, expansion) == p0 + ceiling, "inverse gas check")
    print(f"  +4 kPa gas-pressure ceiling    accommodates {fmt(accommodation)} mL")
    print(f"  for the 810 case would require {fmt(required)} mL gas, exceeding carrier")
    print("  zero final gas volume and 2% initial gas both rejected for 810")

    # Same density law in two isolated halves. Only the lower half melts A.
    required_volumes = (initial / 2 + expansion / 2, initial / 2)
    observed = (sum(required_volumes) / 2,) * 2
    same_capacity(sum(observed), sum(required_volumes))
    errors = [cap - full for cap, full in zip(observed, required_volumes)]
    for cap, full in zip(observed, required_volumes):
        rejected(same_capacity, cap, full)
    check(errors[0] == -errors[1] == -F(1, 75), "local mismatch")
    print("One half melts at 810, both halves assigned equal new thickness")
    print(f"  total capacity error {fmt(sum(errors))} mL    bottom {fmt(errors[0])} mL"
          f"    top +{fmt(errors[1])} mL    both local checks reject")


TEMPS = (21, 23, 26, 29)
FULL = (F("0.1"),) * 4
CP, L, REF = 2, 75, 15  # J/(g K), J/g and degrees Celsius


def weights(t):
    if t in TEMPS:
        raise ValueError("At a transition, temperature alone leaves phase undetermined")
    return tuple(F(CP * (t - REF) + L * (t > onset)) for onset in TEMPS)


def dot(x, y):
    return sum(a * b for a, b in zip(x, y))


def heat(masses, t):
    return dot(masses, weights(t))


def rank(rows):
    matrix = [list(map(F, row)) for row in rows]
    pivot = 0
    for column in range(len(TEMPS)):
        for i in range(pivot, len(matrix)):
            if matrix[i][column]:
                matrix[pivot], matrix[i] = matrix[i], matrix[pivot]
                break
        else:
            continue
        scale = matrix[pivot][column]
        row = [x / scale for x in matrix[pivot]]
        for i in range(pivot + 1, len(matrix)):
            factor = matrix[i][column]
            matrix[i] = [a - factor * b for a, b in zip(matrix[i], row)]
        pivot += 1
    return pivot


def recover(mass, enthalpies):
    if len(enthalpies) != 3:
        raise ValueError("Supply H22, H24 and H27 in that order")
    cuts = [F(0)]
    for t, h in zip((22, 24, 27), enthalpies):
        cuts.append((h - CP * mass * (t - REF)) / L)
    cuts.append(mass)
    inferred = tuple(y - x for x, y in zip(cuts, cuts[1:]))
    if any(x < 0 or x > cap for x, cap in zip(inferred, FULL)):
        raise ValueError("Inferred cohort violates the original inventory")
    return inferred


def history_checks():
    print()
    print("Four independent thresholds | 21, 23, 26, 29 C | 0.1 g each")
    initial = heat(FULL, 35)
    retained = F("0.2")
    histories = {"X": (FULL[0], 0, FULL[2], 0), "Y": (0, FULL[1], 0, FULL[3]),
                 "mixed": tuple(x / 2 for x in FULL)}
    check(initial == 46 and heat(FULL, REF) == 0, "preheat")
    rejected(weights, 21)
    print("35 C    0.400 g preheated by 46 J    0.200 g removed with 23 J")
    print("retained      H15_J    H22_J    H24_J    H27_J    H35_J    recovered_g")
    for label, masses in histories.items():
        expelled = tuple(a - r for a, r in zip(FULL, masses))
        check(sum(masses) == sum(expelled) == retained, "bulk masses")
        check(heat(masses, 35) == heat(expelled, 35) == initial / 2, "extraction heat")
        profile = [heat(masses, t) for t in (15, 22, 24, 27, 35)]
        check(profile[::2] == [0, F("11.1"), 23], "common observations")
        recovered = recover(retained, profile[1:4])
        check(recovered == masses, "inverse reconstruction")
        print(f"  {label:<9}" + "".join(f"{fmt(x, 2):>9}" for x in profile) +
              "    " + " ".join(fmt(x, 2) for x in recovered))
    rows = [(1,) * 4, weights(15), weights(35), weights(24)]
    ranks = [rank(rows), rank(rows + [weights(22)]), rank(rows + [weights(27)]),
             rank(rows + [weights(22), weights(27)])]
    check(ranks == [2, 3, 3, 4], "observation ranks")
    for null in [(1, -1, 0, 0), (0, 0, 1, -1)]:
        check(all(dot(null, row) == 0 for row in rows), "null direction")
    for t in (22, 27):
        check(heat(histories["X"], t) - heat(histories["Y"], t) == F("7.5"), "probe contrast")
    # Feed impossible, yet individually nonnegative liquid masses to the inverse.
    for values in (("0.09", "0.08", "0.15"), ("0", "0.15", "0.15")):
        bad = [CP * retained * (t - REF) + L * F(x) for t, x in zip((22, 24, 27), values)]
        rejected(recover, retained, bad)
    print("  ranks    mass + H15,H35,H24 = 2    add either H22 or H27 = 3    add both = 4")
    print("  decreasing cumulative liquid and excessive cohort mass both rejected")


if __name__ == "__main__":
    volume_checks()
    history_checks()
    print("All exact checks passed. Display values are rounded.")
