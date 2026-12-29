"""Small published comparisons and a separate moving-meniscus verification case."""
import argparse
import csv
import io
import json
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parent


def require(ok, message):
    if not ok:
        raise ValueError(message)


def positive(value):
    return type(value) in (int, float) and math.isfinite(value) and value > 0


def read(name):
    return json.loads((ROOT / name).read_text(encoding="utf-8"))


def shortening_predict(a, b, c):
    # Fit on two conditioning means. Extrapolate only as a falsification test.
    for record in (a, b, c):
        require(positive(record["hours"]) and positive(record["C"] + 273.15),
                "Invalid duration or absolute temperature")
    require(0 < b["binding_pct"] < a["binding_pct"] < 100 and a["C"] < b["C"] < c["C"],
            "Need two decreasing binding fractions and ordered temperatures")
    k1, k2 = [-math.log(x["binding_pct"]/100)/x["hours"] for x in (a, b)]
    i, j, k = [1/(x["C"] + 273.15) for x in (a, b, c)]
    return 100 * math.exp(-c["hours"] * k1 * (k2/k1)**((i-k)/(i-j)))


def compare(studies):
    def obs(key):
        return studies[key]["measured"]
    for d in obs("B25"):
        delta = d["NMR_pct"] - d["Xray_pct"]
        width = d["NMR_pm"] + d["Xray_pm"]
        yield ("B25", d["arm"], "NMR_minus_Xray_pp", delta, delta-width, delta+width)
    native, treated = obs("B25")
    for key, spread in (("heat_J_g", "heat_pm"), ("NMR_pct", "NMR_pm")):
        def ratio(sign):
            return (treated[key] + sign*treated[spread])/(native[key] - sign*native[spread])
        yield ("B25", "treated_over_native", key+"_ratio", ratio(0), ratio(-1), ratio(1))
    for d in obs("C02")["cuts"]:
        parent = obs("C02")["parent_C18_2_pct"]
        s, o = d["stearin_C18_2_pct"], d["olein_C18_2_pct"]
        y = d["stearin_yield_pct"]/100
        residual = parent - (y*s + (1-y)*o)
        # All possible nonnegative normalized weights, including rounding each
        # of the three published percentages by half its last printed unit.
        gap = parent - max(s, o)
        yield ("C02", d["C"], "yield_weighted_deficit_pp", residual)
        yield ("C02", d["C"], "best_possible_deficit_pp", gap, gap-0.1, gap+0.1)
    low, high = obs("D21")
    for prop in ("aw", "dry"):
        key = "aw" if prop == "aw" else "dry_pct"
        change = high[key] - low[key]
        width = sum(r[prop+"_pm"] for r in (low, high))
        yield ("D21", "hotter_minus_cooler", key, change, change-width, change+width)
    d = obs("G18")
    yield ("G18", d["test_C"], "constant_minimax_factor",
           math.sqrt(d["sweep_high_Pa_s"]/d["sweep_low_Pa_s"]))
    solid, liquid = obs("K19")["solid"], obs("K19")["liquid"]
    for key in ("k", "cp", "cp_over_k"):
        def ratio(sign):
            k = (liquid["k"] + sign*liquid["k_pm"])/(solid["k"] - sign*solid["k_pm"])
            cp = (liquid["cp"] - sign*liquid["cp_pm"])/(solid["cp"] + sign*solid["cp_pm"])
            return {"k": k, "cp": cp, "cp_over_k": cp/k}[key]
        yield ("K19", "liquid_over_solid", key, ratio(0),
               min(ratio(-1), ratio(1)), max(ratio(-1), ratio(1)))
    a, b, c = obs("P13")
    pred = shortening_predict(a, b, c)
    bounds = [shortening_predict(dict(a, binding_pct=a["binding_pct"]+z),
                                 dict(b, binding_pct=b["binding_pct"]-z), c)
              for z in (-0.5, 0.5)]
    yield ("P13", c["C"], "extrapolated_binding_pct", pred, min(bounds), max(bounds))
    yield ("P13", c["C"], "reported_minus_prediction_pp", c["binding_pct"]-pred,
           c["binding_pct"]-0.5-max(bounds), c["binding_pct"]+0.5-min(bounds))


def initial(cfg):
    require(cfg["status"] == "synthetic", "This benchmark accepts only synthetic parameters")
    for key in ("length_m", "receiver_equivalent_m", "surface_N_per_m", "rho_kg_per_m3",
                "mu_Pa_s", "probe_Pa", "probe_s", "alternative_mu_Pa_s"):
        require(positive(cfg[key]), "Invalid " + key)
    require(0 < cfg["prepare_target_fraction"] < 1, "Invalid target")
    require(0 < cfg["cos_receding"] <= 1, "Wetting cosine outside supported range")
    require(len(cfg["prepare_Pa"]) == 2 and all(map(positive, cfg["prepare_Pa"])),
            "Two positive preparation pressures required")
    require(cfg["families"], "Missing channel family")
    for f in cfg["families"]:
        require(positive(f["radius_um"]) and type(f["count"]) is int and f["count"] > 0
                and type(f["connected"]) is bool, "Invalid family")
    return (cfg["length_m"],)*len(cfg["families"])


def ducts(cfg, state):
    require(len(state) == len(cfg["families"]), "Missing or extra history")
    for f, x in zip(cfg["families"], state):
        require(0 <= x <= cfg["length_m"], "Invalid liquid length")
        r = f["radius_um"]/1e6
        pc = 2*cfg["surface_N_per_m"]*cfg["cos_receding"]*1e6/f["radius_um"]
        area = math.pi*r*r*f["count"]
        require(positive(area) and positive(pc), "Unrepresentable geometry")
        yield x, r, area, pc, f["connected"], f["count"]


def observe(cfg, state, p):
    """Remaining, connected and pressure-accessible liquid in m^3."""
    require(positive(p) or p == 0, "Pressure reversal unsupported")
    v, connected, eligible = [], [], []
    for x, _, area, pc, linked, _ in ducts(cfg, state):
        v.append(area*x)
        if linked:
            connected.append(area*x)
            if p > pc:
                eligible.append(area*x)
    return tuple(map(math.fsum, (v, connected, eligible)))


def step(cfg, state, p, dt, mu):
    """Closed-form finite drainage update. SI units. External valve forbids backflow."""
    require(positive(mu) and (positive(dt) or dt == 0), "Invalid duration or viscosity")
    before = observe(cfg, state, p)
    d = cfg["receiver_equivalent_m"]
    new, delivered, losses, interface = [], [], [], []
    for x, r, area, pc, linked, count in ducts(cfg, state):
        y = x
        if linked and x > 0 and p > pc and dt > 0:
            a = r*r*(p-pc)/(4*mu)
            require(positive(a), "Unrepresentable rate")
            capacity = x*(x + 2*d)
            # Crossing the emptying time is a physical event. Rationalise the
            # square root near depletion to avoid cancellation.
            if dt >= capacity/a:
                y = 0.0
            else:
                remain = capacity - a*dt
                y = remain/(math.sqrt(d*d+remain) + d)
                require(0 < y < x, "Time step does not resolve meniscus displacement")
        new.append(y)
        dv = area*(x-y)
        delivered.append(dv)
        interface.append(2*math.pi*r*cfg["surface_N_per_m"]*cfg["cos_receding"] *
                         (x-y)*count)
        losses.append((p-pc)*dv)
    out = math.fsum(delivered)
    budget = (p*out, math.fsum(interface), math.fsum(losses))
    require(all(math.isfinite(x) and x >= 0 for x in budget), "Non-finite or negative work")
    require(abs(budget[0]-budget[1]-budget[2]) <= 1e-12*budget[0], "Pressure work residual")
    after = observe(cfg, new, p)
    require(abs(before[0]-after[0]-out) <= 1e-13*before[0] and out <= before[2],
            "Volume or accessible supply residual")
    return tuple(new), out, budget


def condition(cfg, p):
    mu = cfg["mu_Pa_s"]
    start = initial(cfg)
    volume, _, eligible = observe(cfg, start, p)
    target = cfg["prepare_target_fraction"] * volume
    require(target < eligible, "Preparation cannot reach target inside accessible volume")
    left, right = 0.0, 1.0
    while step(cfg, start, p, right, mu)[1] < target:
        right *= 2
    for _ in range(60):
        mid = (left + right)/2
        if step(cfg, start, p, mid, mu)[1] < target:
            left = mid
        else:
            right = mid
    state, out, _ = step(cfg, start, p, right, mu)
    require(abs(out-target) < 1e-13*volume, "Preparation mismatch")
    return right, state


def results(cfg):
    state = initial(cfg)
    p, dt, mu = cfg["probe_Pa"], cfg["probe_s"], cfg["mu_Pa_s"]
    total = observe(cfg, state, p)[0]
    yield ("synthetic", "full", "initial_mg", total*cfg["rho_kg_per_m3"]*1e6)
    for name, pressure in zip(("A", "B"), cfg["prepare_Pa"]):
        t, ready = condition(cfg, pressure)
        remaining, connected, active = observe(cfg, ready, p)
        yield ("synthetic", name, "conditioning_s", t)
        for key, v in zip(("remaining", "connected", "accessible"), (remaining, connected, active)):
            yield ("synthetic", name, key+"_uL", v*1e9)
        for i, x in enumerate(ready):
            yield ("synthetic", name, "length_mm_"+str(i), 1000*x)
        for stage, eta in (("probe", mu), ("changed_mu", cfg["alternative_mu_Pa_s"])):
            _, early, _ = step(cfg, ready, p, dt/8, eta)
            yield ("synthetic", name+"_"+stage, "early_uL", early*1e9)
            _, out, budget = step(cfg, ready, p, dt, eta)
            yield ("synthetic", name+"_"+stage, "delivered_uL", out*1e9)
            for key, energy in zip(("external", "capillary", "viscous"), budget):
                yield ("synthetic", name+"_"+stage, key+"_nJ", energy*1e9)
    # A pulse through a given geometry followed by another pulse is order
    # independent in the rigid model. Changing overlap of driving pressure
    # and low resistance instead can alter capacity and drainage.
    for i, viscosities in enumerate(((mu, cfg["alternative_mu_Pa_s"]),
                                     (cfg["alternative_mu_Pa_s"], mu))):
        x = state
        for drive, eta in zip(cfg["prepare_Pa"], viscosities):
            x = step(cfg, x, drive, dt/8, eta)[0]
        v, _, accessible = observe(cfg, x, p)
        yield ("synthetic", "timing_"+str(i), "drained_uL", (total-v)*1e9)
        yield ("synthetic", "timing_"+str(i), "accessible_uL", accessible*1e9)


def render(cfg):
    register = read("register.json")
    stream = io.StringIO()
    writer = csv.writer(stream, lineterminator="\n")
    writer.writerow(("source", "case", "quantity", "estimate", "low", "high"))
    for row in list(compare(register["studies"])) + list(results(cfg)):
        writer.writerow([*row[:3], *("%.8f" % value for value in row[3:]), *([""]*(6-len(row)))])
    return stream.getvalue()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--config", type=Path, default=ROOT/"bundle.json")
    args = parser.parse_args()
    print(render(read(args.config.resolve())), end="")
