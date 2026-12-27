#!/usr/bin/env python3
"""Reconcile an EggStudy export, independently of Java. Run python3 -B kitchen/check_eggs.py FOLDER."""
import argparse
import csv
import math
import re
from pathlib import Path
from types import SimpleNamespace

CHARGE = dict(dry=0, thin=.001, deep=.008, bacon=0, ratio=.0048568)
TRACES = ("open", "contact", "pinned")
VARIANTS = TRACES + ("fine", "finer", "coarseGrid", "fineGrid")
WET = ("slow", "highK", "pressure", "cool", "nonwet", "rough", "shallow", "viscous")
ENDPOINTS = ((200, "pan"), (200, "lift"), (260, "rack"))
SAMPLES = [(t, "pan") for t in range(201)] + [(200, "lift")] + [(t, "rack") for t in range(201, 261)]
MAXIMA = {"max_mass_error_kg": 1e-11, "max_energy_error_J": 1e-5, "max_oil_error_kg": 1e-12}
ZONE = {"thin": (.0045, .002), "thick": (.004, .005), "dome": (.0012, .015)}
TEXT = {"arm", "variant", "phase", "column", "origin", "egg_sha256"}
HEADERS = {
    "admission": "arm cells egg_sha256 plate_s plate_C target_C capacity_J_K power_W loss_W_K "
                 "preheat_J loss_J charge_kg receiver_lipid_kg receiver_water_kg liquid_C bacon_kg residual_kg residual_J",
    "earlier": "arm elapsed_s bacon_kg base_input_kg base_stored_kg base_export_kg base_input_J "
               "base_stored_J base_export_J base_net_J",
    "balance": "arm variant elapsed_s phase kitchen_s plate_C liquid_C wet_or_at_lift pan_kg surface_kg "
               "pore_kg electric_J room_J stored_J initial_J vapour_J gas_J conversion_J initial_kg "
               "stored_kg export_kg residual_J residual_kg oil_error_kg",
    "columns": "arm variant elapsed_s phase column mass_kg water_kg net_evap_kg native_fat_kg mean_C "
               "bottom_C top_C set denatured maillard_kg low_J high_J link_J surface_kg pore_kg available_m3 "
               "in_kg expressed_kg",
    "profiles": "arm elapsed_s phase column cell origin centre_m volume_m3 temp_C peak_C mass_kg water_kg "
                "lipid_kg coagulable_kg set denatured maillard_kg porosity",
    "summary": "arm variant cells dt_s elapsed_s phase plate_C matrix_kg mean_C set denatured maillard_kg "
               "water_kg net_evap_kg pan_kg surface_kg pore_kg oil_attached_kg " + " ".join(MAXIMA),
}


def need(ok, *details):
    if not ok:
        raise ValueError(" ".join(map(str, details)))


def equal(value, expected, where, tol=1e-13):
    need(abs(value - expected) < tol, where, value, "!=", expected)


def audit(root):
    peaks = {}

    def bound(name, value, where, limit):
        equal(value, 0, (where, name), limit)
        peaks[name] = max(peaks.get(name, 0), abs(value))

    def read(name, keys):
        fields = HEADERS[name].split()
        data = {}
        with (root / (name + ".csv")).open(encoding="ascii", newline="") as stream:
            rows = csv.reader(stream, strict=True)
            need(next(rows, None) == fields, name, "header")
            for i, values in enumerate(rows, 2):
                need(len(values) == len(fields), name, i, "width")
                row = dict(zip(fields, values))
                for k, v in row.items():
                    if k in TEXT:
                        continue
                    if k == "liquid_C" and v == "" and row["arm"] == "dry":
                        row[k] = 0.
                        continue
                    row[k] = x = float(v)
                    need(math.isfinite(x), name, i, k)
                    if k in ("porosity", "denatured", "set", "wet_or_at_lift"):
                        need(0 <= x <= 1, name, i, k)
                    if k.endswith("_kg") and "error" not in k and k not in ("residual_kg", "net_evap_kg"):
                        need(x >= 0, name, i, k)
                key = tuple(row[k] for k in keys.split())
                need(key not in data, name, "duplicate", key)
                data[key] = SimpleNamespace(**row)
        return data

    admission = read("admission", "arm")
    earlier = read("earlier", "arm elapsed_s")
    balances = read("balance", "arm variant elapsed_s phase")
    columns = read("columns", "arm variant elapsed_s phase column")
    profiles = read("profiles", "arm elapsed_s phase column cell")
    summary = read("summary", "arm variant elapsed_s phase")
    tables = (admission, earlier, balances, columns, profiles, summary)
    counts = tuple(map(len, tables))
    need(counts == (5, 1305, 3930, 11790, 16800, 201), "Unexpected record counts", counts)
    hashes = {r.egg_sha256 for r in admission.values()}
    need(len(hashes) == 1 and re.fullmatch("[0-9a-f]{64}", next(iter(hashes))), "Egg fingerprint mismatch")
    print("Record counts", dict(zip(HEADERS, counts)))
    print("Shared admission fingerprint", next(iter(hashes)))

    # Reconstruct from ingredient fractions, geometry and component heat capacities.
    # Native glucose and its reaction products have the same heat capacity. Wet mass changes via water.
    def recipe(name, i=0, n=1):
        area, depth = ZONE[name]
        volume = area * depth / n
        white = volume * min(1, max(0, n * .002 / depth - i) if name == "dome" else 1)
        w, y = 1040 * white, 1020 * (volume - white)
        dry_cp = (w * (.105*2030 + .006*1130 + .011*1590)
                  + y * (.168*2030 + .309*2010 + .018*1130 + .017*1590))
        return SimpleNamespace(mass=w+y, water=.878*w+.488*y, fat=.309*y, protein=.105*w+.168*y,
                               dry_cp=dry_cp, volume=volume)

    zones = {z: recipe(z) for z in ZONE}
    initial = sum(q.mass for q in zones.values())
    water = sum(q.water for q in zones.values())
    egg_j = 12 * sum(q.dry_cp + 4180*q.water for q in zones.values())
    equal(initial, .048568, "initial mass")
    equal(water, .036437024, "initial water")

    def check_cells(key, col):
        arm, _, t, phase, z = key
        cells = [profiles[arm, t, phase, z, i] for i in range(40)]
        capacity = heat = length = 0.
        need(cells[0].centre_m > 0, key, "invalid geometry")
        area = cells[0].volume_m3 / (2*cells[0].centre_m)
        if not t:
            equal(area, ZONE[z][0], key)
        for i, r in enumerate(cells):
            tag = key + (i,)
            q = recipe(z, i, 40)
            origin = "white" if z != "dome" else "support" if i < 5 else "interface" if i == 5 else "yolk"
            need(r.origin == origin and r.volume_m3 > 0 and r.temp_C <= r.peak_C + 1e-10, tag, "cell")
            equal(r.coagulable_kg, q.protein, tag)
            equal(r.lipid_kg, q.fat, tag)
            equal(r.mass_kg - r.water_kg, q.mass - q.water, tag)
            if not t:
                equal(r.volume_m3, q.volume, tag, 1e-17)
                equal(r.water_kg, q.water, tag)
                equal(r.temp_C, 12, tag, 1e-10)
                equal(r.peak_C, 12, tag, 1e-10)
                equal(r.set + r.denatured + r.maillard_kg, 0, tag)
            width = r.volume_m3 / area
            equal(r.centre_m, length + width/2, tag, 1e-11)
            length += width
            cp = q.dry_cp + 4180*r.water_kg
            capacity += cp
            heat += r.temp_C*cp
        for k in ("mass_kg", "water_kg", "maillard_kg"):
            equal(sum(getattr(r, k) for r in cells), getattr(col, k), (key, k))
        for k in ("set", "denatured"):
            value = sum(r.coagulable_kg * getattr(r, k) for r in cells) / zones[z].protein
            equal(value, getattr(col, k), (key, k), 1e-11)
        equal(heat / capacity, col.mean_C, key, 1e-9)
        equal(cells[0].temp_C, col.bottom_C, key, 1e-10)
        equal(cells[-1].temp_C, col.top_C, key, 1e-10)

    for arm, charge in CHARGE.items():
        a = admission[arm,]
        need((a.cells, a.plate_s, a.plate_C, a.target_C, a.capacity_J_K, a.power_W, a.loss_W_K)
             == (40, 720, 184, 184, 700, 900, 2.5), arm, "admission settings")
        need(a.charge_kg == charge and a.receiver_water_kg == 0, arm, "charge")
        need((a.receiver_lipid_kg > 0) == (a.bacon_kg > 0) == (arm == "bacon"), arm, "prior material")
        oil = charge + a.receiver_lipid_kg
        start_j = 700*a.plate_C + 2010*oil*a.liquid_C
        for t in range(261):
            e = earlier[arm, t]
            equal(e.base_input_kg, .036018 if arm == "bacon" else charge, (arm, t))
            equal(e.base_stored_kg, e.bacon_kg + oil, (arm, t))
            mass = e.base_input_kg - e.base_stored_kg - e.base_export_kg
            energy = e.base_input_J + e.base_net_J - e.base_stored_J - e.base_export_J
            bound("earlier_kg", mass, (arm, t), 1e-11)
            bound("earlier_J", energy, (arm, t), 1e-5)
            if not t:
                equal(e.bacon_kg, a.bacon_kg, arm)
                equal(mass, a.residual_kg, arm)
                equal(energy, a.residual_J, arm, 1e-8)
            if arm != "bacon":
                equal(e.base_stored_J, start_j, arm, 1e-8)
                equal(e.base_input_J, (700 + 2010*charge)*22, arm, 1e-8)
                if not charge:
                    equal(e.base_net_J, a.preheat_J-a.loss_J, arm, 1e-8)
        for v in VARIANTS + (WET if oil else ()):
            reported = dict.fromkeys(MAXIMA, 0.)
            sampled = dict.fromkeys(MAXIMA, 0.)
            for t, phase in SAMPLES if v in TRACES else ENDPOINTS:
                key = arm, v, t, phase
                if v in TRACES:
                    b = balances[key]
                    e = earlier[arm, t]
                    need(b.kitchen_s == 720+t, key, "clock")
                    if not t:
                        equal(b.plate_C, a.plate_C, key)
                        equal(b.liquid_C, a.liquid_C, key)
                        equal(b.electric_J, 0, key)
                    else:
                        previous = ((t, "pan") if phase == "lift" else (200, "lift") if t == 201
                                    else (t-1, "pan" if t <= 200 else "rack"))
                        prev = balances[(arm, v) + previous]
                        need(0 <= b.electric_J - prev.electric_J <= a.power_W + 1e-8, key, "heater work")
                    rows = {z: columns[key + (z,)] for z in ZONE}
                    stored = b.pan_kg
                    stored_j = 700*b.plate_C + 2010*b.pan_kg*b.liquid_C
                    cp = heat = protein = 0.
                    for z, r in rows.items():
                        q = zones[z]
                        label = key + (z,)
                        equal(r.native_fat_kg, q.fat, label)
                        equal(r.mass_kg + r.net_evap_kg, q.mass, label)
                        equal(r.water_kg + r.net_evap_kg, q.water, label)
                        equal(r.pore_kg, r.in_kg - r.expressed_kg, label)
                        need(0 <= r.pore_kg <= 829.1*r.available_m3 + 1e-14, label, "capacity")
                        if v in ("contact", "pinned"):
                            equal(r.in_kg, 0, label)
                        if phase == "pan" or v == "contact":
                            equal(r.surface_kg, 0, label)
                        if t:
                            prev_row = columns[(arm, v) + previous + (z,)]
                            need(r.in_kg >= prev_row.in_kg and r.expressed_kg >= prev_row.expressed_kg,
                                 label, "cumulative traffic")
                        if not t:
                            for val in (r.bottom_C, r.top_C, r.mean_C):
                                equal(val, 12, label, 1e-10)
                            equal(r.set+r.denatured+r.maillard_kg+r.surface_kg+r.in_kg+abs(r.net_evap_kg), 0, label)
                        if v == "open" and t % 10 == 0:
                            check_cells(label, r)
                        c = q.dry_cp + 4180*r.water_kg
                        cp += c
                        heat += c*r.mean_C
                        protein += q.protein
                        stored += r.mass_kg + r.surface_kg + r.pore_kg
                        stored_j += c*r.mean_C + 2010*(r.surface_kg+r.pore_kg)*r.bottom_C
                    for k in ("surface_kg", "pore_kg"):
                        equal(sum(getattr(r, k) for r in rows.values()), getattr(b, k), (key, k))
                    exported = sum(r.net_evap_kg for r in rows.values())
                    equal(b.export_kg, exported, key)
                    equal(b.initial_kg, initial + oil, key)
                    equal(b.initial_J, egg_j + start_j, key, 1e-8)
                    equal(b.stored_kg, stored, key)
                    equal(b.stored_J, stored_j, key, 1e-8)
                    net = b.electric_J - b.room_J + b.conversion_J - b.vapour_J - b.gas_J
                    heat_in = sum(r.low_J + r.high_J + r.link_J for r in rows.values())
                    bound("matrix_J", egg_j + heat_in + b.conversion_J - b.vapour_J - b.gas_J - heat, key, 1e-5)
                    m = initial + oil - exported - stored
                    j = egg_j + start_j + net - stored_j
                    o = oil - b.pan_kg - b.surface_kg - b.pore_kg
                    for name, err, claimed in zip(MAXIMA, (m, j, o), (b.residual_kg, b.residual_J, b.oil_error_kg)):
                        bound(name, err, key, MAXIMA[name])
                        equal(err, claimed, key, 1e-8 if name.endswith("_J") else 1e-13)
                        sampled[name] = max(sampled[name], abs(claimed))
                    # Earlier ledger keeps the original pan frozen and the bacon cooling.
                    # Replace the former exactly once by the live plate and egg inventory.
                    bound("combined_kg", e.base_input_kg+initial-e.base_export_kg-e.bacon_kg-exported-stored, key, 1e-11)
                    bound("combined_J", math.fsum((e.base_input_J, egg_j, e.base_net_J, net, -e.base_export_J,
                                                   -(e.base_stored_J-start_j), -stored_j)), key, 1e-5)
                    if t <= 200 and phase == "pan":
                        equal(b.wet_or_at_lift, min(1, b.pan_kg / (829.1*.0001*.04)), key)
                    else:
                        before = balances[arm, v, 200, "pan"]
                        equal(b.electric_J, before.electric_J, key, 1e-8)
                        equal(b.wet_or_at_lift, before.wet_or_at_lift, key)
                        equal(b.pan_kg, balances[arm, v, 200, "lift"].pan_kg, key)
                if (t, phase) not in ENDPOINTS:
                    continue
                s = summary[key]
                need(s.cells == {"coarseGrid":20, "fineGrid":80}.get(v, 40)
                     and s.dt_s == {"fine":1/16, "finer":1/32}.get(v, 1/8), key, "grid/step")
                for name, limit in MAXIMA.items():
                    value = getattr(s, name)
                    need(max(sampled[name], reported[name]) <= value < limit, key, name, value)
                    reported[name] = value
                equal(s.matrix_kg + s.net_evap_kg, initial, key)
                equal(s.water_kg + s.net_evap_kg, water, key)
                equal(s.oil_attached_kg, s.surface_kg + s.pore_kg, key)
                equal(s.oil_attached_kg + s.pan_kg, oil, key)
                if phase == "pan" or v == "contact":
                    equal(s.surface_kg, 0, key)
                if v in ("contact", "pinned", "nonwet") or (v in ("cool", "pressure") and t == 200):
                    equal(s.pore_kg, 0, key)
                if phase == "pan" and v in ("pinned", "pressure", "cool", "nonwet", "rough"):
                    ref = summary[arm, "open" if v == "rough" else "contact", t, phase]
                    for k in ("mean_C", "matrix_kg", "water_kg", "set", "denatured", "maillard_kg", "pore_kg"):
                        equal(getattr(s, k), getattr(ref, k), (key, k))
                if phase != "pan":
                    pre = summary[arm, v, 200, "pan"]
                    equal(s.pan_kg, summary[arm, v, 200, "lift"].pan_kg, key)
                    if phase == "lift":
                        equal(s.matrix_kg, pre.matrix_kg, key)
                        equal(s.pore_kg, pre.pore_kg, key)
                        equal(s.surface_kg, pre.pan_kg - s.pan_kg, key)
                if v in TRACES:
                    for k in ("plate_C", "pan_kg", "surface_kg", "pore_kg"):
                        equal(getattr(s, k), getattr(b, k), (key, k))
                    for k in ("water_kg", "maillard_kg", "net_evap_kg"):
                        equal(getattr(s, k), sum(getattr(r, k) for r in rows.values()), (key, k))
                    equal(s.mean_C, heat/cp, key, 1e-9)
                    for k in ("set", "denatured"):
                        equal(getattr(s, k), sum(getattr(r, k)*zones[z].protein
                                                  for z, r in rows.items())/protein, (key, k), 1e-10)
        r = summary[arm, "open", 260, "rack"]
        print(f"{arm:6s} donor={1000*oil:.6f} g  at 260 s  pan={1000*r.pan_kg:.6f} g  "
              f"surface={1000*r.surface_kg:.6f} g  pore={1000*r.pore_kg:.6f} g")
    print("Maximum absolute reconstructed discrepancies", " ".join(f"{k}={v:.6g}" for k,v in peaks.items()))
    print("Reported maxima over all runs", " ".join(f"{k}={max(getattr(r,k) for r in summary.values()):.6g}"
                                                      for k in MAXIMA))
    print("PASS. Every 1 s balance and lift checked for open, contact and pinned. Cell profiles available only for open at 10 s and lift.")
    print("Other variants have endpoint summaries only. Substep maxima bounded and checked against exported samples where available.")
    print("The fingerprint comparison covers exported admission hashes. No binary states or physical validation are implied.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    try:
        audit(parser.parse_args().folder)
    except (KeyError, ValueError, ArithmeticError, OSError, csv.Error) as error:
        parser.error(str(error))
