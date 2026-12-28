"""One-way two-liquid receiving experiment using RunV's cumulative cup history."""

import csv
import hashlib
import io
import json
import math
from dataclasses import dataclass
from pathlib import Path
import sys


CASES = ("fast", "slow", "oilsealed", "watersealed", "cap", "blocked")
PHASES = ("water", "lipid")
ORIGINS = ("background", "enriched", "resident")
CP = (4180., 2010.)  # J/(kg K), same datum and capacities as Coupled
END = 10800
FIELDS = ("water_g", "lipid_g", "tag_water_g", "tag_lipid_g", "exit_J")
ZERO = (0.,) * len(FIELDS)
MASS_TOL, ENERGY_TOL = 1.e-13, 1.e-8

# Hypothetical, isolated supports. Heat capacity J/K, conductance W/K, start K.
SUPPORTS = {"receiver": (120., .08, 343.15), "tool": (24., .20, 328.15),
            "patch": (32., .04, 333.15)}
RESIDENT = (.0005, .0002)  # kg of water and lipid on patch at t = 0
DRAWS = (4800, 7200, 9000)
ROUTE = ((0, "draw", "receiver", "tool", .20),
         (12, "deposit", "tool", "patch", .90),
         (48, "runoff", "patch", "receiver", .25))


def check(ok, message):
    if not ok:
        raise ValueError(message)


@dataclass
class Liquid:
    # Keys are (phase index, origin, number of completed depositions).
    mass: dict
    joules: float

    def __post_init__(self):
        check(all(math.isfinite(m) and m >= 0 for m in self.mass.values()), "mass")
        c = self.capacity()
        if c:
            check(55 - 1.e-7 <= self.joules / c <= 90 + 1.e-7, "temperature")
        else:
            check(self.joules == 0., "energy without liquid")

    def capacity(self):
        return math.fsum(CP[p] * m for (p, _, _), m in self.mass.items())

    def add(self, other):
        combined = self.mass.copy()
        for key, m in other.mass.items():
            combined[key] = combined.get(key, 0.) + m
        return Liquid(combined, self.joules + other.joules)

    def fraction(self, f, deposit=False):
        check(0 <= f <= 1, "fraction")
        return Liquid({(p, origin, n + int(deposit)): m * f
                       for (p, origin, n), m in self.mass.items()}, self.joules * f)

    def fields(self):
        result = {"liquid_J": self.joules,
                  "liquid_C": self.joules / self.capacity() if self.capacity() else None}
        for phase, name in enumerate(PHASES):
            parts = [(o, n, m) for (p, o, n), m in self.mass.items() if p == phase]
            amounts = {
                "": math.fsum(m for o, n, m in parts),
                "tag_": math.fsum(m for o, n, m in parts if o == "enriched"),
                "resident_": math.fsum(m for o, n, m in parts if o == "resident"),
                "resident_returned_": math.fsum(m for o, n, m in parts if o == "resident" and n),
                "applied_cup_": math.fsum(m for o, n, m in parts if o != "resident" and n),
                "repeat_cup_": math.fsum(m for o, n, m in parts if o != "resident" and n >= 2),
            }
            result.update({key + name + "_kg": m for key, m in amounts.items()})
        return result


def increment(before, after):
    """Difference the two cup totals, their subsets and one combined enthalpy."""
    delta = [b - a for a, b in zip(before, after)]
    mass = {}
    for p in range(2):
        total, tagged = delta[p], delta[p + 2]
        check(0 <= tagged <= total, "decreasing catch or invalid incremental tag")
        mass[p, "background", 0] = (total - tagged) / 1000
        mass[p, "enriched", 0] = tagged / 1000
    return Liquid(mass, delta[4])


def histories(raw):
    table = csv.DictReader(io.StringIO(raw.decode("utf-8")))
    check(table.fieldnames and len(table.fieldnames) == len(set(table.fieldnames)), "headers")
    histories = {case: {} for case in CASES}
    match = {}
    for row in table:
        case = row["id"]
        check(case in histories and float(row["r"]) == 1 and float(row["dt_s"]) == 4,
              "expected RunV view configuration")
        t = float(row["time_s"])
        records = histories[case]
        check(0 <= t <= END and t % 4 == 0 and
              (not records or t > next(reversed(records))), "history clock")
        totals = tuple(float(row[key]) for key in FIELDS)
        check(all(math.isfinite(x) for x in totals), "nonfinite catch")
        records[int(t)] = totals
        if case not in match and float(row["centre_C"]) >= 70:
            match[case] = int(t)
        check(float(row["match_s"]) == match.get(case, -1), "match time")
    minutes = set(range(0, END + 1, 60))
    for case, records in histories.items():
        check(case in match and set(records) == minutes | {match[case]}, "missing or extra record")
        check(records[0] == ZERO, "nonempty opening cup")
    return histories


@dataclass
class Vessel:
    capacity: float
    conductance: float
    initial_K: float
    liquid: Liquid
    to_liquid_J: float = 0.

    def support_C(self):
        return self.initial_K - 273.15 - self.to_liquid_J / self.capacity

    def dwell(self, seconds):
        """Exact exchange between two isolated, finite heat capacities."""
        check(seconds >= 0 and self.capacity > 0 and self.conductance >= 0, "dwell inputs")
        c = self.liquid.capacity()
        if c == 0:
            return
        inverse = 1 / c + 1 / self.capacity
        factor = -math.expm1(-self.conductance * inverse * seconds)
        q = (self.support_C() - self.liquid.joules / c) * factor / inverse
        self.liquid = Liquid(self.liquid.mass, self.liquid.joules + q)
        self.to_liquid_J += q
        check(55 - 1.e-7 <= self.support_C() <= 90 + 1.e-7, "support temperature")


def fixture():
    v = {k: Vessel(*params, Liquid({}, 0.)) for k, params in SUPPORTS.items()}
    starter = {(p, "resident", 0): m for p, m in enumerate(RESIDENT)}
    v["patch"].liquid = Liquid(starter, sum(m * c for m, c in zip(RESIDENT, CP))
                               * v["patch"].support_C())
    return v


def move(source, target, fraction, deposit):
    check(source is not target, "self-transfer")
    carried = source.liquid.fraction(fraction, deposit)
    source.liquid, target.liquid = source.liquid.fraction(1 - fraction), target.liquid.add(carried)
    return carried


def audit(v, totals, deposited, initial_J, maxima):
    """Independent balances against the original cumulative readings, after every operation."""
    parcels = [(*key, m) for vessel in v.values() for key, m in vessel.liquid.mass.items()]
    errors = []
    for phase in range(2):
        gross, tag = totals[phase] / 1000, totals[phase + 2] / 1000
        expected = (gross - tag, tag, RESIDENT[phase])
        for origin, goal in zip(ORIGINS, expected):
            values = [(n, m) for p, o, n, m in parcels if p == phase and o == origin]
            errors.append(abs(math.fsum(m for n, m in values) - goal))
            # Independent tally of all packets delivered, counting multiple visits.
            count = math.fsum(m for packet in deposited for (p, o, n), m in packet.mass.items()
                              if p == phase and o == origin)
            errors.append(abs(math.fsum(n * m for n, m in values) - count))
        errors.append(abs(math.fsum(m for p, o, n, m in parcels if p == phase)
                          - gross - RESIDENT[phase]))
    # Support storage change, referenced to each support's initial temperature.
    energy = math.fsum(x.liquid.joules + x.capacity * (x.support_C() - (x.initial_K - 273.15))
                       for x in v.values())
    energy_error = abs(energy - initial_J - totals[4])
    check(max(errors) <= MASS_TOL and energy_error <= ENERGY_TOL, "downstream closure")
    maxima["mass_or_visits_kg"] = max(maxima["mass_or_visits_kg"], max(errors))
    maxima["energy_J"] = max(maxima["energy_J"], energy_error)


def simulate(case, records, baste):
    v = fixture()
    initial_J = v["patch"].liquid.joules
    actions = {t + lag: (index, action, src, dest, f) for index, t in enumerate(DRAWS, 1)
               for lag, action, src, dest, f in ROUTE}
    check(len(actions) == len(DRAWS) * len(ROUTE) and max(actions) <= END, "event schedule")
    events, deposited, states = [], [], []
    prior_t, totals = 0, ZERO
    maxima = {"mass_or_visits_kg": 0., "energy_J": 0.}
    for t in sorted(set(actions) | set(records)):
        for vessel in v.values():
            vessel.dwell(t - prior_t)
        prior_t = t
        audit(v, totals, deposited, initial_J, maxima)
        if t in records:
            packet = increment(totals, records[t])
            totals = records[t]
            v["receiver"].liquid = v["receiver"].liquid.add(packet)
            audit(v, totals, deposited, initial_J, maxima)
        if t in actions:
            index, action, src, dest, f = actions[t]
            if baste:
                carried = move(v[src], v[dest], f, action == "deposit")
                if action == "deposit":
                    deposited.append(carried)
                audit(v, totals, deposited, initial_J, maxima)
                events.append(dict(id=case, cycle=index, time_s=t, action=action, source=src,
                                   target=dest, fraction=f, **carried.fields()))
        if t in actions or t in (0, END):
            for name, vessel in v.items():
                states.append(dict(id=case, arm="baste" if baste else "unchanged", time_s=t,
                                   vessel=name, support_C=vessel.support_C(),
                                   support_to_liquid_J=vessel.to_liquid_J, **vessel.liquid.fields()))
    return events, states, maxima


def replay(records, events, states, maxima):
    """Audit the exported states by a separate whole-cycle map and vessel energy budgets."""
    by_time = {}
    for s in states:
        by_time.setdefault(s["time_s"], {})[s["vessel"]] = s
    moved = {e["time_s"]: e for e in events}
    previous, old = by_time[0], ZERO
    for t, vessels in by_time.items():
        current = records[max(s for s in records if s <= t)]
        event = moved.get(t)
        for name, s in vessels.items():
            last = previous[name]
            net = current[-1] - old[-1] if name == "receiver" else 0.
            if event:
                if name == event["source"]:
                    net -= event["liquid_J"]
                if name == event["target"]:
                    net += event["liquid_J"]
            residual = (s["liquid_J"] - last["liquid_J"]
                        + SUPPORTS[name][0] * (s["support_C"] - last["support_C"]) - net)
            check(abs(residual) <= ENERGY_TOL, "vessel heat budget")
            maxima["vessel_J"] = max(maxima.get("vessel_J", 0.), abs(residual))
        previous, old = vessels, current

    # Map the three pre-draw stocks directly to three post-runoff stocks.
    # Coefficients below are the prescribed experiment, independent of move().
    matrix = ((.845, .225, .25), (.02, .10, 0.), (.135, .675, .75))
    for p, name in enumerate(PHASES):
        for prefix, field, starter in (("", p, RESIDENT[p]), ("tag_", p + 2, 0.),
                                       ("resident_", None, RESIDENT[p])):
            key = prefix + name + "_kg"
            predicted = [0., 0., starter]
            last_kg = 0.
            for t in (*DRAWS, END):
                imported = records[t][field] * .001 if field is not None else 0.
                predicted[0] += imported - last_kg
                last_kg = imported
                if events and t != END:
                    predicted = [sum(c * x for c, x in zip(row, predicted)) for row in matrix]
                snapshot = by_time[t + 48 if t != END else t]
                for vessel, mass in zip(("receiver", "tool", "patch"), predicted):
                    error = abs(mass - snapshot[vessel][key])
                    check(error <= MASS_TOL, "whole-cycle map")
                    maxima["cycle_kg"] = max(maxima.get("cycle_kg", 0.), error)
        patch = by_time[END]["patch"]
        if events:
            # Untouched starter stays through all three runoffs. The second delivery
            # can only repeat material from the first runoff, via a new draw.
            virgin = patch["resident_" + name + "_kg"] - patch["resident_returned_" + name + "_kg"]
            check(abs(virgin - .75 ** 3 * RESIDENT[p]) < MASS_TOL, "starter history")
            repeated = .18 * .25 * .18 * records[DRAWS[0]][p] / 1000
            check(abs(events[4]["repeat_cup_" + name + "_kg"] - repeated) < MASS_TOL,
                  "second visit")
        else:
            check(patch["applied_cup_" + name + "_kg"] == 0 and
                  abs(patch["liquid_C"] - 60.) < 1.e-12, "unchanged target")


def limits():
    packet = increment(ZERO, (1., 2., .2, 1., 80 * (4.18 + 4.02)))
    isolated = Vessel(10., 0., 333.15, packet)
    isolated.dwell(100)
    check(isolated.liquid == packet and isolated.to_liquid_J == 0, "insulated")
    dry = fixture()["tool"]
    dry.dwell(100)
    check(dry.to_liquid_J == 0 and dry.liquid.fields()["liquid_C"] is None, "dry")
    # Analytic liquid temperature via the conserved mean and decaying gap.
    hot = Vessel(10., .4, 333.15, packet)
    hot.dwell(9)
    hot.dwell(11)
    mean = (8.2 * 80 + 10 * 60) / 18.2
    exact = mean + 10 / 18.2 * 20 * math.exp(-.4 * (1 / 8.2 + .1) * 20)
    check(abs(hot.liquid.joules / 8.2 - exact) < 1.e-12, "finite exchange")
    move(isolated, dry, 0., True)
    check(isolated.liquid == packet and dry.liquid.capacity() == 0, "zero delivery")
    move(isolated, dry, 1., True)
    move(dry, isolated, 1., False)
    move(isolated, dry, 1., True)
    fields = dry.liquid.fields()
    check(isolated.liquid.capacity() == 0 and dry.liquid.joules == packet.joules and
          fields["repeat_cup_water_kg"] == .001 and fields["repeat_cup_lipid_kg"] == .002
          and fields["tag_lipid_kg"] == .001, "complete recirculation")
    for invalid in (lambda: packet.fraction(1.1), lambda: packet.fraction(-.01),
                    lambda: increment(ZERO, (1., 0., 2., 0., 300.)),
                    lambda: increment(ZERO, (0., 0., 0., 0., 1.)),
                    lambda: increment(ZERO, (1., 0., 0., 0., float("nan"))),
                    lambda: move(dry, dry, 1., False)):
        try:
            invalid()
        except ValueError:
            continue
        raise ValueError("invalid fixture input accepted")


def run(history, out):
    check(history.is_absolute() and out.is_absolute(), "provide absolute paths")
    check(not out.resolve().is_relative_to(history.resolve().parent), "output inside input tree")
    check(not out.exists() and not out.is_symlink(), "output must be new")
    limits()
    raw = history.read_bytes()
    summary = {"kind": "hypothetical one-way receiving fixture",
               "history_sha256": hashlib.sha256(raw).hexdigest(),
               "supports_J_K_W_K_K": SUPPORTS, "starter_water_lipid_kg": RESIDENT,
               "draw_s": DRAWS, "route_after_draw_s_action_from_to_fraction": ROUTE,
               "checks": "limits, cumulative stocks, visit counts, whole cycles, energy per vessel",
               "arms": []}
    transactions, snapshots = [], []
    for case, records in histories(raw).items():
        for baste in (False, True):
            events, states, maxima = simulate(case, records, baste)
            replay(records, events, states, maxima)
            transactions.extend(events)
            snapshots.extend(states)
            patch = next(s for s in states if s["time_s"] == END and s["vessel"] == "patch")
            summary["arms"].append(dict(id=case, arm=patch["arm"], increments=len(records) - 1,
                                        patch_C=patch["liquid_C"], max_residuals=maxima))
    out.mkdir()
    for name, rows in (("transactions.csv", transactions), ("states.csv", snapshots)):
        with (out / name).open("x", encoding="utf-8", newline="") as f:
            writer = csv.DictWriter(f, fieldnames=list(rows[0]), lineterminator="\n")
            writer.writeheader()
            writer.writerows(rows)
    (out / "summary.json").write_text(json.dumps(summary, sort_keys=True, allow_nan=False, indent=2)
                                      + "\n", encoding="utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: python3 -IB receiving.py /absolute/history.csv /absolute/new-directory")
    run(Path(sys.argv[1]), Path(sys.argv[2]))
