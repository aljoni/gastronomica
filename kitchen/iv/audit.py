"""Independent audit of Phase IV CSVs, extending the Phase III balance checks.

Python 3.9+ with no Java, Core or viewer imports. Reconstructs geometry from
material and gap intervals, and energy from constituent masses and temperatures.
"""
import csv
import math
import sys
from collections import defaultdict
from math import fsum
from pathlib import Path

ARMS = ("closed opened repeat low_gas high_gas wetter colder cooler cool_tin stiffer softer "
        "weak_wall strong_wall weak_matrix strong_matrix no_separation locked_wall edge_sealed "
        "plane_only high_flow low_flow higher_diffusion two_zones eight_zones fine_time fine_space "
        "coarse_time coarse_space plain_150 plain_200 plain_240 popover_240").split()
CUMULATIVE = ("vent_air_kg vent_vapor_kg in_air_kg in_vapor_kg evap_kg condensed_kg "
              "surface_out_kg surface_in_kg out_J in_J dissipation_J endpoint_defect_J "
              "broken_bands detached_bands interface_J through_air_kg through_vapor_kg").split()
AREA, ATM, CP, CUP = math.pi * .032**2, 101325., 4180., 21.
PERIMETER, RIM = math.pi * .064, .030
worst = defaultdict(float)
place = ""


def require(ok, message):
    if not ok:
        raise ValueError(f"{place} {message}")


def close(name, a, b, limit):
    error = abs(a - b)
    require(error <= limit, f"{name} discrepancy {error} exceeds {limit}")
    worst[name] = max(worst[name], error)


def rows(root, name, arms):
    with (root / (name + ".csv")).open(encoding="utf-8", newline="") as source:
        reader = csv.DictReader(source, strict=True)
        require(reader.fieldnames and len(reader.fieldnames) == len(set(reader.fieldnames)), name)
        for arm in arms:
            row = next(reader, {})
            require(row.get("arm") == arm and None not in row, f"{name}:{reader.line_num} expected {arm}")
            for k, v in row.items():
                if k not in ("arm", "fluid"):
                    row[k] = float(v)
                    require(math.isfinite(row[k]), f"nonfinite {name}:{reader.line_num} {k}")
            yield row
        require(next(reader, None) is None, "extra rows in " + name)


def saturation(kelvin):
    # IAPWS saturation relation in fractional powers, independent of Java's
    # rearranged polynomial and derivative. 273.16 K <= T <= 647.096 K.
    require(273.16 <= kelvin <= 647.096, "saturation range")
    x = 1 - kelvin / 647.096
    series = (-7.85951783*x + 1.84408259*x**1.5 - 11.7866497*x**3
              + 22.6807411*x**3.5 - 15.9618719*x**4 + 1.80122502*x**7.5)
    return 22064000 * math.exp(647.096 / kelvin * series)


def trace(u, r, start, prev):
    sec = r["s"]
    require(r["door"] == (u["pulse"] and 480 <= sec < 500), "door schedule")
    if sec >= 1200:
        require((r["air_C"], r["wall_C"], r["vapor_Pa"]) == (20, 20, 1200), "rest")
    for k in ("air_C", "wall_C", "rack_C", "tin_C", "mean_C", "centre_C", "top_C"):
        require(0 <= r[k] <= 275, "temperature " + k)
    require(0 <= r["vapor_Pa"] <= ATM, "ambient vapour")
    for k in CUMULATIVE:
        require(r[k] >= prev[k] >= 0 and (sec or r[k] == 0), "counter " + k)
    for k in ("broken_bands", "detached_bands"):
        require(r[k].is_integer() and r[k] <= u["bands"], k)
    require(0 <= r["gap_m3"] < r["gas_m3"] and 0 < r["peak_void"] < 1, "gas geometry")
    require(0 <= r["contact_m2"] <= PERIMETER * RIM + 1e-15 and r["free_m2"] >= AREA - 1e-15,
            "external areas")
    require(0 <= AREA * r["largest_gap_m"] <= r["gap_m3"] + 1e-16 and
            r["gap_m3"] <= r["broken_bands"] * AREA * r["largest_gap_m"] + 1e-16,
            "gap and damage")
    price = u["separation_Jm2"] * AREA
    low = price * r["broken_bands"]
    high = low + r["detached_bands"] * u["adhesion_Jm2"] * PERIMETER * RIM
    require(low - 1e-12 <= r["interface_J"] <= high + 1e-12, "interface price")
    require((r["interface_J"] > prev["interface_J"]) ==
            (r["broken_bands"] > prev["broken_bands"] or r["detached_bands"] > prev["detached_bands"]),
            "interface count and work changes")
    if u["permeability_m2"] == u["diffusivity_m2_s"] == 0:
        require(r["through_air_kg"] == r["through_vapor_kg"] == 0, "sealed intercell paths")
    for k in ("in", "out"):
        path = ("in" if k == "in" else "vent") + "_vapor_kg"
        require(r[path] - prev[path] + 1e-14 >= r[f"surface_{k}_kg"] - prev[f"surface_{k}_kg"],
                "film exceeds gross vapour exchange")
    for k in ("liquid_kg", "vapor_kg", "air_kg", "gas_m3", "pressure_Pa"):
        require(r[k] > 0, k)
    for k in ("gelatinized", "coagulated", "support"):
        require(0 <= prev[k] <= r[k] <= 1, k)
    water = u["initial_water_kg"]
    close("water_kg", r["liquid_kg"] + r["vapor_kg"] + r["vent_vapor_kg"],
          water + r["in_vapor_kg"], 1e-10)
    close("liquid_kg", r["liquid_kg"] + r["evap_kg"] - r["condensed_kg"],
          water - start["vapor_kg"], 1e-10)
    close("air_kg", r["air_kg"] + r["vent_air_kg"], start["air_kg"] + r["in_air_kg"], 1e-10)
    close("inventory_kg", r["mass_kg"], u["batch_kg"] - water + r["liquid_kg"]
          + r["vapor_kg"] + r["air_kg"], 1e-13)
    dm = fsum([u["batch_kg"], start["air_kg"], r["in_air_kg"], r["in_vapor_kg"],
               -r["vent_air_kg"], -r["vent_vapor_kg"], -r["mass_kg"]])
    close("mass_kg", dm, 0, 1e-10)
    close("mass_meter_kg", dm, r["residual_kg"], 1e-14)
    close("volume_m3", r["total_m3"], AREA * r["depth_m"], 1e-16)
    close("constituents_m3", r["total_m3"], u["condensed_m3"] +
          (r["liquid_kg"] - water) / 997 + r["gas_m3"], 1e-16)
    # The liquid is stored as enthalpy. Only the gas volume enters atmospheric work.
    work = ATM * (r["gas_m3"] - start["gas_m3"])
    close("atmosphere_J", r["work_J"], work, 1e-9)
    close("tin_J", r["heat_J"] - r["free_heat_J"] - r["tin_to_food_J"],
          CUP * (r["tin_C"] - u["tin_C"]), 1e-6)
    de = fsum([start["storage_J"], r["heat_J"], r["in_J"], -r["out_J"], -work, -r["storage_J"]])
    close("energy_J", de, 0, 1e-5)
    close("energy_meter_J", de, r["residual_J"], 1e-9)


def geometry(u, r, layers, last, last_trace, sites, onsets):
    """Recover the damaged site by its reduced modulus, even after closure."""
    span = len(layers) // int(u["bands"])
    broken = detached = 0
    gaps = []
    scales = [1] * len(layers)
    for start in range(0, len(layers), span):
        b = layers[start]
        old = last[start]
        for k in ("broken", "detached"):
            require(b[k] in (0, 1) and b[k] >= old[k] and
                    all(a[k] == b[k] for a in layers[start:start+span]), "zone " + k)
        broken += b["broken"]
        detached += b["detached"]
        # A full cleavage plane has a fixed area. The cumulative inferred
        # peel work must stay fixed after the initial detachment event.
        cleavage = AREA * u["separation_Jm2"]
        peel = b["fracture_J"] - b["broken"] * cleavage
        require(b["fracture_J"] >= old["fracture_J"] and (not b["detached"] or
                0 < peel <= u["adhesion_Jm2"] * PERIMETER * RIM + 1e-13), "wall work")
        if not b["detached"] or old["detached"]:
            close("peel_J", peel, old["fracture_J"] - old["broken"] * cleavage if old["detached"] else 0, 1e-13)
        if b["broken"]:
            if start not in sites:
                if span == 1:
                    sites[start] = start
                else:
                    # Failure needs nonzero support. The support cannot fall later.
                    candidates = [i for i in range(start, start+span) if layers[i]["support"] > 0]
                    require(candidates, "missing load-bearing site")
                    def deficit(i):
                        a = layers[i]
                        return u["native_Pa"] + u["set_Pa"] * a["support"] - a["stiffness_Pa"]
                    sites[start] = max(candidates, key=deficit)
            site = sites[start]
            scales[site] = span
            require(layers[site]["support"] > 0, "damage without set support")
        for i in range(start, start+span):
            a = layers[i]
            require(i == start or a["fracture_J"] == 0, "duplicate interface work")
            lo, hi = a["low_m"], a["high_m"]
            p, q = a["gap_low_m"], a["gap_high_m"]
            require(lo <= p <= q <= hi and hi > lo, "gap bounds")
            close("centred_gap_m", p-lo, hi-q, 1e-15)
            gap = q-p
            gaps.append(gap)
            g = a["gas_m3"]
            require(AREA * gap < g < AREA * (hi-lo), "gas space")
            close("void", a["void"], g / (AREA * (hi-lo)), 1e-12)
            if gap > 0:
                require(sites.get(start) == i, "opening outside damage site")
                onsets.setdefault(i, g - AREA * gap)
            if i in onsets:
                close("opening_m3", AREA * gap, max(0, g - onsets[i]), 1e-16)
            # Integrate the two pieces of material separately. A detached
            # sub-rim area is shielded from the exterior in this experiment.
            wall = max(0, min(p, RIM)-lo) + max(0, min(hi, RIM)-q)
            free = max(0, p-max(lo, RIM)) + max(0, hi-max(q, RIM))
            close("side_m2", a["contact_m2"], 0 if a["detached"] else PERIMETER * wall, 1e-15)
            close("free_m2", a["free_m2"], PERIMETER * free + (AREA if i == len(layers)-1 else 0), 1e-15)
    require((broken, detached) == (r["broken_bands"], r["detached_bands"]), "damage counts")
    close("interface_J", r["interface_J"], fsum(a["fracture_J"] for a in layers), 1e-12)
    for k in ("contact_m2", "free_m2"):
        close("total_" + k, r[k], fsum(a[k] for a in layers), 1e-15)
    close("peak_void", r["peak_void"], max(a["void"] for a in layers), 1e-12)
    close("largest_gap_m", r["largest_gap_m"], max(gaps), 1e-15)
    close("gap_m3", r["gap_m3"], AREA * fsum(gaps), 1e-16)
    # A prefix without an open lateral vent can exchange dry air only
    # through its upper face. Sum the lower bounds over all internal faces.
    prefix = minimum = 0.
    for a, old in zip(layers[:-1], last):
        if a["detached"] and u["open_sinv"]:
            break
        prefix += a["air_kg"] - old["air_kg"]
        minimum += abs(prefix)
    require(r["through_air_kg"] - last_trace["through_air_kg"] + 1e-12 >= minimum,
            "insufficient dry air through internal faces")
    return scales


def conductivity(a, dry, ref, admitted_water):
    """Recover lipid mass from the initial condensed volume, independently
    of the ingredient table. In this protocol only water and gas move."""
    protein = a["protein_kg"]
    fat = (ref - admitted_water/997 - protein/1330 - (dry-protein)/1550) / (1/925 - 1/1550)
    require(0 <= fat <= dry-protein, "lipid reconstruction")
    water = a["liquid_kg"]/997
    other = (dry-protein-fat)/1550
    t = min(150., a["temp_C"])
    kw = .57109 + .0017625*t - 6.7036e-6*t*t
    kl = .18071 - .00027604*t - 1.7749e-7*t*t
    kp = .17881 + .0011958*t - 2.7178e-6*t*t
    ko = .20141 + .0013874*t - 4.3312e-6*t*t
    km = (kw*water + kl*fat/925 + kp*protein/1330 + ko*other) / (water + fat/925 + protein/1330 + other)
    # The plane is a series gas layer. Only the gas remaining in the
    # matrix contributes to its Maxwell conductivity correction.
    gap = a["gap_high_m"] - a["gap_low_m"]
    width = a["high_m"] - a["low_m"]
    phi = (a["gas_m3"]/AREA - gap) / (width-gap)
    ratio = phi * (.026-km) / (.026+2*km)
    porous = km * (1+2*ratio) / (1-ratio)
    close("conductivity_WmK", a["conductivity_WmK"], width / ((width-gap)/porous + gap/.026), 1e-11)


def snapshot(u, r, layers, initial, last, last_trace, sites, onsets):
    n = len(layers)
    ref = u["condensed_m3"] / n
    dry = (u["batch_kg"] - u["initial_water_kg"]) / n
    # Uniform pre-projection dry heat capacity is invariant for this protocol.
    dry_cap = (u["initial_H_J"] / u["initial_C"] - CP * u["initial_water_kg"]) / n
    scales = geometry(u, r, layers, last, last_trace, sites, onsets)
    storage = [CUP * r["tin_C"], fsum(a["fracture_J"] for a in layers)]
    high = 0
    min_dissipation = min_defect = 0.
    for i, a in enumerate(layers):
        require((a["s"], a["cell"], a["low_m"]) == (r["s"], i, high), "mesh continuity")
        high = a["high_m"]
        c, w, g = a["temp_C"], a["liquid_kg"], a["gas_m3"]
        v, air, p = a["vapor_kg"], a["air_kg"], a["pressure_Pa"]
        require(.01 <= c <= 275 and min(w, g, v, air, p, a["conductivity_WmK"]) > 0, "cell domain")
        require(0 <= a["activity"] <= 1 and 0 <= a["coagulated"] <= a["denatured"] <= 1, "state")
        for k in ("gelatinized", "denatured", "coagulated", "support"):
            require(0 <= last[i][k] <= a[k] <= 1, "irreversibility " + k)
        for k in ("protein_kg", "starch_kg"):
            require(0 < a[k] == initial[i][k], "material identity " + k)
        close("dry_kg", a["dry_kg"], dry, 1e-15)
        close("wet_fraction", a["moisture"], w / (w + dry), 1e-13)
        close("cell_m3", AREA * (high - a["low_m"]), ref + (w - u["initial_water_kg"]/n)/997 + g, 1e-17)
        conductivity(a, dry, ref, u["initial_water_kg"]/n)
        close("ideal_gas_Pa", p, (287.05 * air + 461.5 * v) * (c + 273.15) / g, 1e-6)
        # Reported activity is evaluated before the split structure update.
        close("vapor_equilibrium_Pa", v * 461.5 * (c + 273.15) / g,
              a["activity"] * saturation(c + 273.15), 1e-6)
        links = (a["protein_kg"] * a["coagulated"] / .075
                 + a["starch_kg"] * a["gelatinized"] / .015) / (w + dry)
        # Support retains the largest connected fraction to date. A fresh
        # estimate is therefore a lower bound, including after water ingress.
        if links > 1:
            support = a["support"]
            require(support > 0 and support + 1e-10 >= -math.expm1(-links * support),
                    "support below current connected fraction")
        h = (dry_cap + CP * w) * c
        close("matrix_J", a["enthalpy_J"], h, 1e-9)
        # U_gas = H_gas - pV. The vapour datum is 2,674,400 J/kg at 100 C.
        storage.extend((h, 1006 * c * air, (2500900 + 1735 * c) * v, -p * g, a["elastic_J"]))
        mod, stress = a["stiffness_Pa"], a["stress_Pa"]
        close("modulus_Pa", mod, u["native_Pa"] + u["set_Pa"] * a["support"] / scales[i], 1e-8)
        visc = u["liquid_Pas"] * math.exp(-u["slope_Kinv"] * (max(10, min(50, c)) - 20))
        close("viscosity_Pas", a["viscosity_Pas"], visc + u["set_Pas"] * a["support"] / scales[i], 1e-9)
        # Existing springs keep their rest strain. New stress-free branches have
        # nonnegative energy. Cauchy gives E >= sigma^2 * Vref / (2K).
        require(a["elastic_J"] + 1e-11 >= ref * stress**2 / (2 * mod), "elastic lower bound")
        old = last[i]
        dv = g - old["gas_m3"]
        # Cauchy over 20 s of substeps. The latest compliance factor and
        # earliest support give a lower bound even across damage.
        lower = old["support"] / scales[i]
        eta_min = u["liquid_Pas"] * math.exp(-30 * u["slope_Kinv"]) + u["set_Pas"] * lower
        min_dissipation += eta_min * dv**2 / (20 * ref)
        min_defect += .5 * (u["native_Pa"] + u["set_Pa"] * lower) * dv**2 / (20 * u["hz"] * ref)
        # All eligible springs in the band may unload at a paid event.
        # Only test additive branch identities over event-free intervals.
        if a["broken"] != old["broken"] or a["detached"] != old["detached"]:
            continue
        extra = (a["elastic_J"] - old["elastic_J"] - old["stress_Pa"] * dv
                 - .5 * old["stiffness_Pa"] * dv**2 / ref)
        require(extra >= -1e-11, "energy of added springs")
        added = mod - old["stiffness_Pa"]
        newborn = stress - old["stress_Pa"] - old["stiffness_Pa"] * dv / ref
        require(ref * newborn**2 <= 2 * added * (extra + 1e-11) + 1e-18,
                "added spring stress exceeds available elastic energy")
        if mod == old["stiffness_Pa"]:
            close("fixed_spring_J", extra, 0, 1e-11)
            close("fixed_stress_Pa", stress - old["stress_Pa"], mod * dv / ref, 1e-6)
    require(r["dissipation_J"] - last_trace["dissipation_J"] + 1e-12 >= min_dissipation,
            "dissipation below minimum for observed displacement")
    require(r["endpoint_defect_J"] - last_trace["endpoint_defect_J"] + 1e-12 >= min_defect,
            "endpoint defect below minimum for observed displacement")
    close("storage_J", fsum(storage), r["storage_J"], 1e-8)
    close("spring_J", fsum(a["elastic_J"] for a in layers), r["spring_J"], 1e-11)
    close("height_m", high, r["depth_m"], 1e-14)
    for k in ("liquid_kg", "vapor_kg", "air_kg", "gas_m3"):
        close("sum_" + k, fsum(a[k] for a in layers), r[k], 1e-14)
    for k, w in (("gelatinized", "starch_kg"), ("coagulated", "protein_kg"),
                 ("pressure_Pa", "gas_m3"), ("support", None), ("mean_C", "wet")):
        weights = [(dry + a["liquid_kg"] if w == "wet" else a[w] if w else 1) for a in layers]
        field = "temp_C" if k == "mean_C" else k
        close("aggregate_" + k, fsum(a[field] * b for a, b in zip(layers, weights))/fsum(weights),
              r[k], 1e-8 if k == "pressure_Pa" else 1e-11)
    close("peak_Pa", max(a["pressure_Pa"] for a in layers), r["peak_Pa"], 1e-8)
    close("top_C", layers[-1]["temp_C"], r["top_C"], 1e-11)
    centres = [a["low_m"] + a["high_m"] for a in layers]
    j = next(i for i, x in enumerate(centres) if x >= high)
    t = layers[j]["temp_C"]
    if j:
        t += (layers[j-1]["temp_C"] - t) * (centres[j] - high)/(centres[j] - centres[j-1])
    close("centre_C", t, r["centre_C"], 1e-10)


def main(root):
    global place
    worst.clear()
    report_file = root / "audit.txt"
    require(not report_file.is_symlink(), "audit target must be a regular file")
    if report_file.exists():
        report_file.write_bytes(b"INCOMPLETE  Audit has not passed.\n")
    configs = list(rows(root, "inputs", ARMS))
    for u in configs[1:3]:
        require(all(u[k] == configs[0][k] for k in u if k not in ("arm", "pulse")),
                "unmatched study inputs")
    traces = iter(rows(root, "traces", (arm for arm in ARMS for _ in range(301))))
    fields = iter(rows(root, "fields", (u["arm"] for u in configs for _ in range(76 * int(u["cells"])))))
    baseline = {}
    count = 0
    for u in configs:
        arm = u["arm"]
        place = arm
        sites, onsets = {}, {}
        require(u["cells"].is_integer() and u["bands"].is_integer() and
                1 <= u["bands"] <= u["cells"] and not u["cells"] % u["bands"], "grid")
        require(u["hz"].is_integer() and u["hz"] > 0, "time step")
        require(u["pulse"] == (arm == "opened"), "pulse")
        require(u["fluid"] == ("water" if arm.startswith("plain_") else "milk"), "fluid")
        require(min(u["native_Pa"], u["set_Pa"], u["liquid_Pas"], u["set_Pas"], u["separation_Jm2"],
                    u["adhesion_Jm2"], u["catalogue_m3"], u["oven_C"]) > 0 and
                u["relief_sinv"] == u["exchange_sinv"] == 0 and
                u["plane_only"] == (arm == "plane_only") and u["fixed_channels"] == u["instant_rewet"] == 0 and
                min(u["slope_Kinv"], u["open_sinv"], u["permeability_m2"], u["diffusivity_m2_s"]) >= 0,
                "protocol domain")
        close("area_m2", u["area_m2"], AREA, 1e-17)
        close("mixture_kg", u["batch_kg"], u["flour_kg"] + u["egg_kg"] + u["fluid_kg"], 1e-14)
        for sec in range(0, 1501, 5):
            place = f"{arm} {sec}s"
            r = next(traces)
            require(r["s"] == sec, "time")
            if sec == 0:
                start = prev = r
                close("initial_gas_m3", r["gas_m3"], u["condensed_m3"] * u["gas_fraction"] /
                      (1-u["gas_fraction"]), 1e-16)
                close("initial_Pa", r["pressure_Pa"], ATM, 1e-8)
                close("initial_C", r["mean_C"], u["initial_C"], 1e-10)
            trace(u, r, start, prev)
            prev = r
            layers = []
            if sec % 20 == 0:
                layers = [next(fields) for _ in range(int(u["cells"]))]
                count += len(layers)
                if sec == 0:
                    initial = last = layers
                    last_trace = r
                    require(all(a["stress_Pa"] == a["elastic_J"] == 0 for a in layers), "initial spring")
                snapshot(u, r, layers, initial, last, last_trace, sites, onsets)
                last, last_trace = layers, r
            if arm == "closed":
                baseline[sec] = r, layers
            if arm == "repeat" or (arm == "opened" and sec <= 480):
                expected, cells = baseline[sec]
                require(all(r[k] == expected[k] for k in r if k not in ("arm", "door")),
                        "fork state")
                require(all(all(a[k] == b[k] for k in a if k != "arm") for a, b in zip(layers, cells)),
                        "fork fields")
    require(next(traces, None) is None and next(fields, None) is None, "unfinished inputs")
    report = [
        "PASS  Independent snapshot and balance audit",
        f"{len(configs)} arms, {301 * len(configs)} traces, {count} cell observations",
        "Exact repeated observations. Closed and opened states identical through 480 s.",
        "Mass and energy budgets include tin, specimen and interfaces. Oven forcing is external.",
        "Gap, wall and free areas reconstructed. Wall work bounded between recorded states.",
        "Dissipation and endpoint defect are internal. Spring bounds use sampled states.",
        "Additive spring identities apply only in intervals without a damage or peel event.",
        "These checks do not resolve the physics between samples or validate the model.",
        "Maximum absolute discrepancies"
    ]
    report.extend(f"{key} {value:.5e}" for key, value in sorted(worst.items()))
    report_file.write_bytes(("\n".join(report) + "\n").encode("ascii"))


if __name__ == "__main__":
    main(Path(sys.argv[1]))
