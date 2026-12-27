#!/usr/bin/env python3
"""Cross-check exported Integrated runs without invoking Core. Python 3.9+, no dependencies.

Run python3 -B kitchen/ii/check_world.py WORLD_DIR PHASE1_RESULTS
Times below are whole seconds since oven admission. Each record follows all commands at that time.
This is a protocol-specific auditor. It does not read hidden solver states or infer physical validity.
"""
import argparse
import csv
import math
import struct
import zlib
from pathlib import Path

SOAK, END = 10800, 1500
ZONE = "door heater air_C wall_C rack_C tin_C centre_C batter_kg batter_water_kg batter_J vapour_kg air_J"
PLATE = ("pan_C pan_water_kg pan_fat_kg receiver_J strip_kg strip_water_kg strip_J attached lifted "
         "film_kg pore_kg oil_system_kg oil_system_J")
BATH = ("bath_kg bath_water_kg bath_C bath_J bath_acid_kg bath_salt_kg bath_native_kg seeds_kg seeds_J "
        "seed_C centre_X radius_m bath_flux_J immersion_error_kg immersion_error_J")
METERS = "in_kg in_J stored_kg stored_J power_J boundary_J conversion_J out_kg out_J"
TOTAL = METERS + " residual_kg residual_J"
HEAD = (f"arm t_s kitchen_s tick pending {ZONE} {PLATE} {BATH} sauce_C sauce_kg ice_kg water_C pair_J "
        f"heated_C insulated_C blend_C denatured bulk_kg bulk_J {TOTAL}")
OWNER = ("t_s seq operation side id location age_s mass_kg temp_C water_kg fat_kg salt_kg protein_kg "
         "denatured gelatinized evaporated_kg sensible_J")
TEXT = set("arm operation side id location phase variant egg_sha256".split())
# Initial recipes from Integrated.java and ingredients.tsv. Heat capacities in J/K, masses in kg.
DRY = .0215 / 1.1032
BATH_J = 24 * (DRY * (.99*1700 + .01*1240 + .1032*4180) + .100*4180)
TOMATO_CP = .060 * (.938*4180 + .009*2030 + .003*2010 + .035*1590 + .011*1880 + .004*1130) + .0005*865
WHITE_CP = .048 * (.878*4180 + .105*2030 + .011*1590 + .006*1130)
FUSION = 333600
PAIR_J = .2*4180*70 - .04*(2060*12 + FUSION)


def need(ok, *info):
    if not ok:
        raise ValueError(" ".join(map(str, info)))


def near(got, expected, where, tol=1e-12):
    need(abs(got-expected) < tol, where, got, "expected", expected, "absolute tolerance", tol)


def load(path, header=None, optional=()):
    with path.open("r", encoding="ascii", newline="") as f:
        lines = csv.reader(f, strict=True)
        names = next(lines)
        need(len(names) == len(set(names)), path.name, "duplicate columns")
        if header:
            need(names in [s.split() for s in header.split("|")], path.name, "columns")
        rows = []
        for n, cells in enumerate(lines, 2):
            need(len(cells) == len(names), path.name, n, "row width")
            row = dict(zip(names, cells))
            for k, v in row.items():
                if k in TEXT:
                    continue
                if not v and k in optional:
                    row[k] = None
                else:
                    row[k] = float(v)
                    need(math.isfinite(row[k]), path.name, n, k)
            rows.append(row)
        return rows


def phase_one(root):
    out = {}
    for name in ("closed", "opened"):
        rows = load(root / "oven" / (name + ".csv"))
        books = load(root / "oven" / (name + "-budget.csv"))
        need(len(rows) == len(books) == 1201, name, "oven length")
        for t, (r, b) in enumerate(zip(rows, books)):
            need(r["bakeS"] == b["bakeS"] == t and r["seconds"] == 1810+t, name, t)
            r.update(b)
        out[name] = rows
    oil = [r for r in load(root / "egg/balance.csv", optional=("liquid_C",))
           if r["arm"] == "bacon" and r["variant"] == "open" and (r["elapsed_s"], r["phase"]) != (200, "pan")]
    strip = [r for r in load(root / "egg/earlier.csv") if r["arm"] == "bacon"]
    need(len(oil) == len(strip) == 261, "egg coverage")
    for t, (r, s) in enumerate(zip(oil, strip)):
        want = "pan" if t < 200 else "lift" if t == 200 else "rack"
        need(r["phase"] == want and r["elapsed_s"] == s["elapsed_s"] == t and r["kitchen_s"] == 720+t,
             "egg sample", t)
        r["strip_kg"] = s["bacon_kg"]
    out["strip_J"] = strip[0]["base_input_J"] - 22*700
    out["oil"] = oil
    return out


def agenda(arm):
    # Independent list in submission order. Holding cancels the original pour.
    jobs = [(-SOAK, "Zone")]*4 + [(-SOAK, "Bath"), (0, "Oven"), (0, "Plate"), (0, "Drive"),
            (0, "Import"), (180, "Mount"), (300, "Turn"), (420, "Turn"), (540, "Turn"),
            (660, "Unload"), (660, "Target"), (720, "Coating"), (920, "Lift"),
            (250, "Import"), (250, "Import"), (250, "Contact"), (300, "Import"),
            (300, "Divide"), (300, "Move"), (480, "Blend"), (600, "Pour"),
            (1200, "Target"), (1200, "Place"), (1200, "Drive")]
    if arm == "open":
        jobs += [(480, "Door"), (500, "Door")]
    if arm == "held":
        jobs += [(600, "Move"), (900, "Pour")]
    return {seq: x for seq, x in enumerate(jobs) if not (arm == "held" and seq == 24)}


def receipts(folder, arm, hz, base):
    jobs = agenda(arm)
    events = load(folder / (arm+"-events.csv"), "t_s tick seq operation admit_kg admit_J remove_kg remove_J")
    wanted = sorted((t, n, name) for n, (t, name) in jobs.items())
    need([(e["t_s"], e["seq"], e["operation"]) for e in events] == wanted, arm, "event order")
    owners = load(folder / (arm+"-owners.csv"), OWNER+"|"+OWNER+" ice_kg enthalpy_J")
    entries = {}
    # Keys are operation number, before/after, owner. Only bulk transfers have owner rows.
    for r in owners:
        key = (r["seq"], r["side"], r["id"])
        need(key not in entries and jobs[r["seq"]] == (r["t_s"], r["operation"]), arm, key)
        ice = .04 if r["id"] == "ice" else 0.
        h = r["sensible_J"] - FUSION*ice
        near(r.get("ice_kg", ice), ice, key)
        near(r.get("enthalpy_J", h), h, key, 1e-8)
        r.update(ice_kg=ice, enthalpy_J=h)
        entries[key] = r

    def take(n, side, who, location, age):
        r = entries.pop((n, side, who))
        need(r["age_s"] == age and r["location"] == location, arm, who, n, "age/location")
        return r

    def same(a, b, fraction=1):
        for k in a:
            if k.endswith(("_kg", "_J")):
                near(a[k], fraction*b[k], (arm, a["seq"], k), 1e-8 if k.endswith("_J") else 1e-13)
            elif k in ("temp_C", "denatured", "gelatinized", "age_s"):
                near(a[k], b[k], (arm, a["seq"], k))

    source = base["closed"][0]
    admissions = {4: (.1215, BATH_J), 6: (0, 22*700), 9: (.036018, base["strip_J"]),
                  15: (.048568, base["oil"][0]["initial_J"] - 700*184
                  - 2010*base["oil"][0]["pan_kg"]*base["oil"][0]["liquid_C"])}

    admissions[5] = (source["massG"]/1000 + source["vaporKg"],
                     sum(source[k] for k in ("foodJ", "wallJ", "rackJ", "tinJ", "airJ")))
    raw = {}
    for seq, name, kg, temp, cp in [(8, "sauce", .0605, 22, TOMATO_CP),
                                    (17, "water", .2, 70, 4180*.2), (18, "ice", .04, -12, 2060*.04),
                                    (20, "parent", .048, 12, WHITE_CP)]:
        x = raw[name] = take(seq, "after", name, "pot" if seq == 8 else "insulated", 0)
        near(x["temp_C"], temp, name)
        near(x["mass_kg"], kg, name)
        near(x["sensible_J"], cp*temp, name, 1e-8)
        admissions[seq] = kg, x["enthalpy_J"]
    for e in events:
        need(e["tick"] == hz*(SOAK+e["t_s"]) and e["remove_kg"] == e["remove_J"] == 0,
             arm, e["seq"], "clock or boundary")
        kg, j = admissions.get(e["seq"], (0, 0))
        near(e["admit_kg"], kg, (arm, e["seq"], "mass"))
        near(e["admit_J"], j, (arm, e["seq"], "energy"), 1e-7)

    for name in ("ice", "water"):
        same(take(19, "before", name, "insulated", 0), raw[name])
    parent = take(21, "before", "parent", "insulated", 0)
    same(parent, raw["parent"])
    left = take(21, "after", "parent", "insulated", 0)
    warm = take(21, "after", "warm", "insulated", 0)
    same(left, parent, .75)
    same(warm, parent, .25)
    same(take(22, "before", "warm", "insulated", 0), warm)
    same(take(22, "after", "warm", "heater", 0), warm)
    a = take(23, "before", "parent", "insulated", 180)
    b = take(23, "before", "warm", "heater", 180)
    c = take(23, "after", "joint", "bench", 180)
    same(a, dict(left, age_s=180))
    near(b["mass_kg"]+b["evaporated_kg"], warm["mass_kg"], "heated portion")
    near(b["water_kg"]+b["evaporated_kg"], warm["water_kg"], "heated water")
    near(b["protein_kg"], warm["protein_kg"], "heated protein")
    need(b["temp_C"] > a["temp_C"] and 0 <= a["denatured"] < b["denatured"] <= 1, arm, "heat histories")
    for k in c:
        if k.endswith(("_kg", "_J")):
            near(c[k], a[k]+b[k], ("blend", k), 1e-8 if k.endswith("_J") else 1e-13)
    near(c["denatured"]*c["protein_kg"], sum(r["denatured"]*r["protein_kg"] for r in (a,b)), "protein")
    near(c["temp_C"]*(WHITE_CP - c["evaporated_kg"]*4180), c["enthalpy_J"], "blend", 1e-8)
    near(raw["sauce"]["water_kg"], .060*.938, "initial sauce water")
    near(raw["sauce"]["salt_kg"], .0005, "initial sauce salt")
    if arm == "held":
        same(take(28, "before", "sauce", "pot", 600), take(28, "after", "sauce", "bench", 600))
        sauce = take(29, "before", "sauce", "bench", 900)
    else:
        sauce = take(24, "before", "sauce", "pot", 600)
    for k in ("mass_kg", "water_kg", "salt_kg", "fat_kg", "protein_kg"):
        loss = sauce["evaporated_kg"] if k in ("mass_kg", "water_kg") else 0
        near(sauce[k]+loss, raw["sauce"][k], (arm, k))
    near(sauce["enthalpy_J"], sauce["temp_C"]*(TOMATO_CP-4180*sauce["evaporated_kg"]), "pour", 1e-8)
    need(not entries, arm, "unexpected owners", list(entries))
    return events, owners, sauce, c


def check_bath(r, sauce, where):
    arrived = r["t_s"] >= sauce["t_s"]
    mass = sauce["mass_kg"] if arrived else 0
    energy = sauce["enthalpy_J"] if arrived else 0
    marker, salt = (.00036, .0005) if arrived else (0, 0)
    fixed = mass-sauce["water_kg"]-marker-salt if arrived else 0
    fixed_cp = TOMATO_CP-4180*.060*.938-1590*marker-865*salt if arrived else 0
    w, n, s, a = (r["bath_"+k+"_kg"] for k in ("water", "native", "salt", "acid"))
    need(0 <= a <= marker and 0 <= s <= salt and 0 <= n <= DRY*.01, where, "species")
    if r["t_s"] == sauce["t_s"]:
        near(a, marker, where)
        near(s, salt, where)
    near(r["bath_kg"], fixed+w+n+s+a, where)
    near(r["bath_J"], r["bath_C"]*(fixed_cp+4180*w+1240*n+865*s+1590*a), where, 1e-7)
    dm = .1215+mass-r["bath_kg"]-r["seeds_kg"]
    de = BATH_J+energy+r["bath_flux_J"]-r["bath_J"]-r["seeds_J"]
    near(dm, 0, where, 1e-10)
    near(de, 0, where, 1e-4)
    near(dm, r["immersion_error_kg"], where)
    near(de, r["immersion_error_J"], where, 1e-7)
    need(0 <= r["seed_C"] <= 100 and 0 <= r["bath_C"] <= 100
         and r["centre_X"] > 0 and r["radius_m"] > 0, where, "bath domain")


def check_bulk(r, blend, where):
    t = r["t_s"]
    sauce = r["sauce_kg"] or 0
    white = r["bulk_kg"]-sauce
    j = 0
    if sauce:
        need(.0605 >= sauce > .0605-.060*.938, where, "sauce mass")
        j += r["sauce_C"]*(TOMATO_CP-(.0605-sauce)*4180)
    if t < 300:
        near(white, 0, where)
    elif t < 480:
        near(r["insulated_C"], 12, where)
        need(.036 < white <= .048+1e-14, where, "portion")
        j += 12*.75*WHITE_CP + r["heated_C"]*(.25*WHITE_CP-(.048-white)*4180)
    else:
        need(0 < white <= blend["mass_kg"]+1e-14 and 0 <= r["denatured"] <= 1, where, "joint")
        j += r["blend_C"]*(WHITE_CP-(.048-white)*4180)
        if t == 480:
            near(white, blend["mass_kg"], where)
            near(r["blend_C"], blend["temp_C"], where)
            near(r["denatured"], blend["denatured"], where)
    near(r["bulk_J"], j, where, 1e-7)
    near(r["pair_J"], PAIR_J if t >= 250 else 0, where, 1e-8)
    if t >= 250:
        ice = r["ice_kg"]
        need(0 <= ice <= .04 and 0 < r["water_C"] <= 70, where, "pair")
        if ice < .04:  # During melting and after it, the remaining solid is at 0 C.
            near((.24-ice)*4180*r["water_C"]-FUSION*ice, PAIR_J, where, 1e-7)


def check_sample(r, events, sauce, blend, base, arm, t, hz):
    where = (arm, t)
    due = [e for e in events if e["t_s"] <= t]
    need(r["arm"] == arm and r["t_s"] == t and r["kitchen_s"] == SOAK+t
         and r["tick"] == hz*(SOAK+t) and r["pending"] == len(events)-len(due), where, "clock")
    need(r["door"] == (arm == "open" and 480 <= t < 500) and r["heater"] in (0,1)
         and r["attached"] == (180 <= t < 660) and r["lifted"] == (t >= 920), where, "controls")
    for k, v in r.items():
        if k.endswith("_kg") and v is not None and k not in ("immersion_error_kg", "residual_kg"):
            need(v >= 0, where, k)
    for keys, live in (("sauce_kg sauce_C", t < sauce["t_s"]), ("ice_kg water_C", t >= 250),
                       ("blend_C denatured", t >= 480), ("heated_C insulated_C", 300 <= t < 480),
                       ("oil_system_J oil_system_kg film_kg pore_kg", t >= 720)):
        for k in keys.split():
            need((r[k] is not None) == live, where, k, "missing or stale")
    check_bath(r, sauce, where)
    check_bulk(r, blend, where)
    near(r["air_J"], .052*1006*r["air_C"] + r["vapour_kg"]*(2674400+1735*(r["air_C"]-100)), where, 1e-7)
    if t <= 1200:
        original = base["opened" if arm == "open" else "closed"][t]
        for key, ref in zip(ZONE.split(), "door heater airC wallC rackC tinC centreC massG waterG foodJ vaporKg airJ".split()):
            scale = 1000 if ref in ("massG","waterG") else 1
            near(r[key], original[ref]/scale, (where, key))
    if 720 <= t <= 980 and arm != "fine":
        old = base["oil"][t-720]
        for key, ref in zip("pan_C pan_fat_kg film_kg pore_kg strip_kg oil_system_kg oil_system_J".split(),
                            "plate_C pan_kg surface_kg pore_kg strip_kg stored_kg stored_J".split()):
            near(r[key], old[ref], (where, key), 1e-7 if key.endswith("_J") else 1e-13)
        near(r["receiver_J"], old["pan_kg"]*2010*old["liquid_C"], where, 1e-8)

    # Disjoint physical inventories. Metal contributes energy only. Dry oven air is constant.
    # From coating onwards the oil system includes egg, remaining oil AND plate.
    mass = [r[k] for k in "bath_kg seeds_kg bulk_kg strip_kg batter_kg vapour_kg".split()]
    enthalpy = [r[k] for k in "bath_J seeds_J bulk_J strip_J batter_J air_J pair_J".split()]
    enthalpy += [10500*r["wall_C"], 480*r["rack_C"], 21*r["tin_C"]]
    if t >= 250:
        mass.append(.24)
    if t < 720:
        mass += [r["pan_water_kg"], r["pan_fat_kg"]]
        enthalpy += [700*r["pan_C"], r["receiver_J"]]
    else:
        need(r["pan_water_kg"] == 0, where, "oil handoff")
        mass.append(r["oil_system_kg"])
        enthalpy.append(r["oil_system_J"])
    dm = math.fsum(mass)-r["stored_kg"]
    de = math.fsum(enthalpy)-r["stored_J"]
    near(dm, 0, (where, "stock kg"))
    near(de, 0, (where, "stock J"), 1e-7)
    kg, j = (math.fsum(e["admit_"+unit] for e in due) for unit in ("kg","J"))
    near(kg, r["in_kg"], where)
    near(j, r["in_J"], where, 1e-7)
    em = math.fsum([kg,-r["out_kg"]] + [-v for v in mass])
    ej = math.fsum([j,r["power_J"],r["conversion_J"],r["boundary_J"],-r["out_J"]] + [-v for v in enthalpy])
    near(em, 0, (where, "mass kg"), 1e-9)
    near(ej, 0, (where, "energy J"), 1e-4)
    near(em, r["residual_kg"], where)
    near(ej, r["residual_J"], where, 1e-7)
    return em, ej, dm, de


def checkpoints(folder, name, rows, hz, seq):
    files = {name: END}
    if name == "closed":
        files.update({"at-400":400, "at-780":780, "at-980":980, "start":-SOAK})
    for stem, t in files.items():
        data = (folder / (stem+".gki")).read_bytes()
        magic, rate, tick, count, *meters = struct.unpack_from(">4siqq9d", data)
        need(zlib.crc32(data[:-4]) == int.from_bytes(data[-4:], "big"), stem, "CRC")
        need(magic == b"GKI1" and rate == hz and tick == hz*(SOAK+t) and count == seq, stem, "clock")
        if t >= 0:
            need(meters == [rows[t][k] for k in METERS.split()], stem, "meter snapshot")


def run(root, name, base):
    folder = root / ("reference" if name == "closed" else name)
    hz = 2 if name == "fine" else 1
    events, owners, sauce, blend = receipts(folder, name, hz, base)
    start = 400 if name in ("held", "open") else 0
    optional = "sauce_kg sauce_C ice_kg water_C blend_C denatured heated_C insulated_C oil_system_J oil_system_kg film_kg pore_kg"
    data = load(folder / (name+".csv"), HEAD, optional.split())
    need(len(data) == END+1-start, name, "coverage")
    rows = dict(enumerate(data, start))
    residuals = {}
    for t, r in rows.items():
        residuals[t] = check_sample(r, events, sauce, blend, base, name, t, hz)
        if t >= 720:
            near(r["pan_fat_kg"]+r["film_kg"]+r["pore_kg"], rows[719]["pan_fat_kg"], (name,t,"oil"), 1e-11)
        if t > start:
            prev = rows[t-1]
            plate = r["power_J"]-prev["power_J"]-2400*prev["heater"]
            need(-1e-7 < plate < (900 if t <= 920 else 0)+1e-7, name, t, "heater work")
            if t >= 1200:
                need(not r["heater"], name, t, "oven off")
            if t >= 251:
                need(r["ice_kg"] <= prev["ice_kg"] and r["water_C"] <= prev["water_C"], name, t, "isolated pair")
    need(rows[END]["centre_C"] < rows[1200]["centre_C"] and rows[END]["bath_C"] < rows[1200]["bath_C"]
         and rows[END]["pan_C"] < rows[920]["pan_C"] and rows[END]["ice_kg"] == 0, name, "rest/end state")
    checkpoints(folder, name, rows, hz, 30 if start else 28)
    print(f"{name}  {len(data)} samples  {len(events)} events  {len(owners)} owner rows")
    print("  maximum absolute", "  ".join(f"{key}={max(abs(x[i]) for x in residuals.values()):.6g}"
                                          for i,key in enumerate(("balance_kg","balance_J","stock_kg","stock_J"))))
    print(f"  sauce at {sauce['t_s']:g} s  {sauce['mass_kg']*1000:.8f} g  {sauce['temp_C']:.6f} C  {sauce['enthalpy_J']:.6f} J")
    print(f"  blend at 480 s  {blend['mass_kg']*1000:.8f} g  {blend['temp_C']:.6f} C  denatured fraction {blend['denatured']:.8f}")
    return rows, owners


def contrast(label, compared, control, fields):
    print(label)
    print("  field                    signed peak    at_s        at_1200         final   largest |60 s change|   end_s")
    for k in fields.split():
        delta = {t: row[k]-control[t][k] for t, row in compared.items()
                 if row[k] is not None and control[t][k] is not None}
        peak = max(delta, key=lambda t: abs(delta[t]))
        win = {t: abs(v-delta[t-60]) for t,v in delta.items() if t-60 in delta}
        end = max(win, key=win.get)
        def display(t):
            return f"{delta[t]:+14.7g}" if t in delta else "             -"
        print(f"  {k:20s} {display(peak)} {peak:6d} {display(1200)} {display(END)} {win[end]:20.7g} {end:8d}")


def audit(world, phase1):
    base = phase_one(phase1)
    soak = load(world / "reference/soak.csv", "time_s centre_C centre_X bath_kg stored_kg external_J error_J")
    need([r["time_s"] for r in soak] == list(range(0, SOAK, 300)), "soak time")
    for r in soak:
        near(r["centre_C"], 24, "soak")
        near(r["stored_kg"], .1215, "soak")
        near(r["external_J"], 0, "soak", 1e-7)
        near(r["error_J"], 0, "soak", 1e-4)
        need(0 < r["bath_kg"] <= .1 and r["centre_X"] > 0, "soak inventory")
    near(soak[0]["centre_X"], .1032, "initial hydration")
    near(soak[0]["bath_kg"], .1, "initial liquid")
    need((world / "resume/resumed.gki").read_bytes() == (world / "reference/closed.gki").read_bytes(),
         "restart did not reproduce the final checkpoint")
    log = (world / "resume.log").read_text(encoding="utf-8").splitlines()
    need(len(log) == 6 and all(log[i].startswith("Rejected "+name+"_test with byte-identical rollback")
                               for i,name in enumerate(("ice", "solid", "liquid")))
         and log[3:] == [f"Restored state equals uninterrupted run at {t} s" for t in (780,980,END)], "restart log")
    print("GKI1 checks cover CRC, clock, sequence and exported meters. Final restart bytes match.")
    print("Intermediate restart and rollback checks use the Java run log.")
    reference, original = run(world, "closed", base)
    opened, double = run(world, "open", base)
    held, delayed = run(world, "held", base)
    fine, _ = run(world, "fine", base)
    need(original == double and original[:-1] == delayed[:-3], "branch receipt history")
    for k in original[-1]:
        if k not in ("operation", "seq"):
            need(original[-1][k] == delayed[-3][k], "held donor diverged before hold", k)
    for name, rows, effect, exempt in (
            ("door", opened, 480, ZONE+" "+TOTAL),
            ("hold", held, 600, BATH+" sauce_C sauce_kg bulk_kg bulk_J stored_kg stored_J boundary_J "
                                "out_kg out_J residual_kg residual_J")):
        for t, row in rows.items():
            for k, v in row.items():
                if k in ("arm", "pending") or (t >= effect and k in exempt.split()):
                    continue
                need(v == reference[t][k], name, t, k, "unexpected branch difference")
    for t, row in fine.items():
        for k in (ZONE+" ice_kg water_C pair_J").split():
            need(row[k] == reference[t][k], "unrefined owner changed", k, t)
    for arm in (reference, opened, held, fine):
        melt = next(t for t, r in arm.items() if r["ice_kg"] == 0)
        r = arm[END]
        print(f"{r['arm']}  first zero ice {melt} s  rest 1200 to 1500 s  "
              f"centre {arm[1200]['centre_C']:.6f} to {r['centre_C']:.6f} C  "
              f"seed {arm[1200]['seed_C']:.6f} to {r['seed_C']:.6f} C")
    r = reference
    print("Samples match Phase I oven fields through 1200 s and baseline bacon/egg fields at 720–980 s.")
    print("The latter excludes the refined run. The 920 s sample follows lift.")
    print("Reference lipid inventory in grams")
    for t in (720, 920, 980, END):
        print(f"  {t:4d} s", "  ".join(f"{k[:-3]}={1000*r[t][k]:.8f}" for k in ("pan_fat_kg","film_kg","pore_kg")))
    print("Differences below use common samples only. A dash means the owner is absent.")
    print("The 60 s column reports the maximum absolute change in the difference over a moving 60 s interval.")
    contrast("Open minus closed", opened, r, "air_C centre_C batter_kg power_J")
    contrast("Held minus closed", held, r, "bath_C seed_C seeds_kg centre_X bath_acid_kg")
    contrast("Refined minus baseline. Kitchen/bath 1 to 2 Hz, plate 8 to 16 Hz, oven fixed at 4 Hz.", fine, r,
             "sauce_C heated_C blend_C bath_C seed_C centre_X seeds_kg pan_C strip_kg pan_fat_kg film_kg "
             "pore_kg power_J out_kg")
    print("Integrated export checks passed. These comparisons do not establish convergence or physical validation.")


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("WORLD_DIR", type=Path)
    p.add_argument("PHASE1_RESULTS", type=Path)
    args = p.parse_args()
    try:
        audit(args.WORLD_DIR, args.PHASE1_RESULTS)
    except (OSError, ValueError, ArithmeticError, KeyError, TypeError, StopIteration, csv.Error, struct.error) as exc:
        p.error(f"integrated audit failed ({type(exc).__name__}) {exc}")
