#!/usr/bin/env python3
"""Audit Haricot CSV accounts and reference comparisons. Usage: python3 -B kitchen/check_seeds.py PATH"""
import argparse
import csv
from math import exp, fsum, isfinite, pi, sqrt
from pathlib import Path
from types import SimpleNamespace

X0, XE = .1032, 1.1437
DRY = .0215 / (1 + X0)
V0 = DRY * (.99/1450 + .01/1550 + X0/997) / .95
TOMATO_CP = .06 * (.009*2030 + .003*2010 + .035*1590 + .011*1880 + .004*1130)
TEXT = "case phase metric series variant reference_metric coat".split()
COMMON = "delayed early unsoaked warm small large water earlyBlank lateBlank lowE highE n12 n48 dt1 dt10".split()
CASES = COMMON + ["effective_" + s for s in COMMON] + "permeable barrier wholeFit constant fixed sealedSolute mobileSolute skin4 skin16".split()


def need(ok, *context):
    if not ok:
        raise ValueError(" ".join(map(str, context)))


def close(x, y, where, tol=1e-12):
    need(abs(x-y) < tol, where, x, "!=", y)


def records(root, name, keys, count):
    result = {}
    with (root / (name+".csv")).open(encoding="ascii", newline="") as stream:
        reader = csv.DictReader(stream, strict=True)
        need(reader.fieldnames and len(set(reader.fieldnames)) == len(reader.fieldnames), name, "header")
        for i, row in enumerate(reader, 2):
            need(None not in row and None not in row.values(), name, i, "width")
            for k, v in row.items():
                if k in TEXT:
                    continue
                row[k] = x = float(v)
                need(isfinite(x), name, i, k)
                if k.endswith("_kg") and k not in ("net_gain_kg", "residual_kg"):
                    need(x >= 0, name, i, k)
            key = tuple(row[k] for k in keys.split())
            need(key not in result, name, "duplicate", key)
            result[key] = SimpleNamespace(**row)
    need(len(result) == count, name, "count", len(result))
    return result


def compare(root):
    refs = records(root, "reference", "variant s", 132)
    peak = 0.
    for variant in ("sphere", "moving", "shell", "barrier"):
        last = 0.
        for t in range(0, 28801, 900):
            r = refs[variant, t]
            u = pi**2 * 1.36e-10 * t / .0030095**2
            full = 0 if not t else 1 - 6/pi**2 * fsum(exp(-u*i*i)/i**2 for i in range(1, 101))
            close(r.Fick_full, full, r)
            close(r.Fick_one, 1-6/pi**2*exp(-u), r)
            close(r.published_Weibull, 1-exp(-(t/12719.87)**1.13), r)
            close(r.simulated_fraction, (r.X-X0)/(XE-X0), r)
            need(last-1e-12 <= r.simulated_fraction <= 1+1e-12 and r.volume_ratio >= 1-1e-12, r)
            last = r.simulated_fraction
            if variant == "sphere":
                peak = max(peak, abs(r.simulated_fraction-full))
    need(peak <= .001, "Fixed sphere departs from full series", peak)
    print(f"16 °C sphere, maximum absolute full-series discrepancy {peak:.9g}")
    # Independent transcriptions and limitations in texture-evidence.md and seed-evidence.md.
    texture = records(root, "texture", "series minutes", 175)
    fits = dict(excess=(.034,.137), limited=(.028,.405), demineralised=(.039,.108),
                HCl=(.039,.100), citrate=(.050,.025), NaCl=(.041,.095), CaCl2=(.061,.493))
    for name, (k, plateau) in fits.items():
        for t in range(0, 121, 5):
            r = texture[name, t]
            need((r.k_per_min, r.plateau) == (k, plateau), r)
            close(r.relative_force_95C, plateau + (1-plateau)*exp(-k*t), r)
    print("175 compression values reproduce seven 95 °C zero-lag fits. No physical validation implied.")
    graph = {24: [31,57,73,83,88,97], 55: [67,86,92,95,95,95]}
    challenge = records(root, "challenge", "case C t_min", 72)
    print("Fig. 6.2 approximate markers, six per bath. Model minus graph in g per 100 g")
    print("case       °C   dry bias   dry RMSE   as-is bias  as-is RMSE")
    for name in "sphere moving shell barrier lowE highE".split():
        for c, markers in graph.items():
            dry, received = [], []
            for t, value in zip((15,30,60,90,120,180), markers):
                r = challenge[name, c, t]
                gain_g = (r.model_water_per_dry-.136)*20/1.136 - r.leached_g
                close(r.predicted_gain_per100_initial_dry, 5*gain_g*1.136, r, 1e-9)
                close(r.predicted_gain_per100_as_is, 5*gain_g, r, 1e-9)
                need(r.graph_estimate == value and 0 <= r.leached_g <= .2/1.136, r)
                dry.append(5*gain_g*1.136 - value)
                received.append(5*gain_g - value)
            def score(d):
                return f"{fsum(d)/6:9.3f} {sqrt(fsum(x*x for x in d)/6):10.3f}"
            print(f"{name:8s} {c:4d}  {score(dry)}   {score(received)}")


def schedule(soak, add):
    for phase, duration, offset in (("soak",soak,0), ("hot",7200,soak), ("rest",1800,soak+7200)):
        for t in range(0,duration+1,60):
            for stage in (("before","hot") if phase == "hot" and t == add else (phase,)):
                yield stage, t, offset+t


def audit(root):
    peaks = {}

    def check(label, err, key, limit=1e-10):
        close(err, 0, (key, label), limit)
        peaks[label] = max(peaks.get(label, 0.), abs(err))

    sauce = records(root, "sauce", "s", 21)
    for t in range(0, 601, 30):
        s = sauce[t,]
        close(s.salt_kg, .0005, t)
        close(s.acid_marker_kg, .00036, t)
        close(s.water_kg + s.evaporated_kg, .05628, t)
        close(s.mass_kg + s.evaporated_kg, .0605, t)
        close(s.residual_kg, 0, t)
        close(s.stored_J, s.C*(4180*s.water_kg + 865*s.salt_kg + TOMATO_CP), t, 1e-7)
        check("sauce_J", s.stored_J+s.vapour_J-s.heat_J-sauce[0,].stored_J, t, 1e-4)
    close(sauce[0,].C, 22, 0)
    s = sauce[600,]
    protocols = records(root, "protocols", "case", 39)
    trace = records(root, "trace", "case phase stage_s", 12664)
    profiles = records(root, "shells", "case phase stage_s index", 36106)
    for case in CASES:
        p = protocols[case,]
        name = case.split("_")[-1]
        soak = 0 if name == "unsoaked" else 10800
        add = 0 if name.startswith("early") else -1 if name == "water" else 3600
        blank = name.endswith("Blank")
        effective = case.startswith("effective_")
        n = {"n12":12, "n48":48}.get(name, 24)
        coat = 0 if effective or name == "wholeFit" else {"skin4":4,"skin16":16}.get(name, 1)
        dt = {"dt1":1, "dt10":10}.get(name, 5)
        need((p.soak_s, p.add_s, p.dt_s, p.interior_cells, p.coat_cells) == (soak, add, dt, n, coat), case)
        need((p.particles, p.soak_C, p.coat_m) == ({"small":200,"large":50}.get(name,100),
             55 if name=="warm" else 24, .000059 if coat else 0), case)
        need(p.reference_metric == str(effective or name == "fixed").lower(), case)
        need(p.metric == ("effective" if effective else "sensitivity"), case)
        need(p.coat_ratio == {"permeable":1,"barrier":.001}.get(name,.01), case)
        need(p.Ea_J_mol == {"lowE":18410,"highE":50180,"constant":0}.get(name,25000), case)
        need(p.solute_ratio == {"sealedSolute":0,"mobileSolute":1}.get(name,.1), case)
        close(p.X0, X0, case)
        close(p.dry_kg, DRY, case)
        close(p.initial_radius_m**3*4*pi*p.particles/3, V0, case, 1e-16)
        close(p.D16_m2_s, 1.36e-10 * (3*V0/(400*pi))**(2/3) / .0030095**2, case, 1e-22)
        initial_j = DRY*(.99*1700 + .01*1240 + X0*4180)*24 + .1*4180*p.soak_C
        previous, hot = None, [False]
        for stage, t, age in schedule(soak, add):
            key = case, stage, t
            r = trace[key]
            need(r.age_s == age and 22-1e-8 <= min(r.centre_C,r.outer_C,r.liquid_C)
                 and max(r.centre_C,r.outer_C,r.liquid_C) <= 95+1e-8, key)
            if t and stage != "before":
                hot.append(r.centre_C >= 90)
            imported = add >= 0 and (stage == "rest" or (stage == "hot" and t >= add))
            acid = s.acid_marker_kg if imported and not blank else 0
            fixed = imported*(s.mass_kg-s.water_kg-s.salt_kg)-acid
            close(r.input_kg, .1215 + imported*s.mass_kg, key)
            close(r.input_J, initial_j + imported*s.stored_J, key, 1e-7)
            close(r.liquid_kg, fixed+r.liquid_water_kg+r.leached_kg+r.liquid_salt_kg+r.liquid_acid_kg, key)
            close(r.net_gain_kg, r.solid_kg-.0215, key)
            close(r.water_per_ref, r.water_kg/DRY, key)
            close(r.volume_ratio, (r.radius_m/p.initial_radius_m)**3, key)
            native = r.solid_kg-.99*DRY-r.water_kg-r.inside_salt_kg-r.inside_acid_kg
            need(native >= -1e-12, key)
            if name == "sealedSolute":
                close(r.leached_kg+r.inside_salt_kg+r.inside_acid_kg, 0, key)
            check("native_kg", native+r.leached_kg-.01*DRY, key)
            check("water_kg", r.water_kg+r.liquid_water_kg-X0*DRY-.1-imported*s.water_kg, key)
            check("salt_kg", r.inside_salt_kg+r.liquid_salt_kg-imported*s.salt_kg, key)
            check("acid_kg", r.inside_acid_kg+r.liquid_acid_kg-acid, key)
            check("mass_kg", r.solid_kg+r.liquid_kg-r.input_kg, key)
            check("heat_J", r.stored_J-r.input_J-r.external_J, key, 1e-4)
            close(r.stored_kg, r.solid_kg+r.liquid_kg, key)
            close(r.residual_kg, r.stored_kg-r.input_kg, key)
            close(r.residual_J, r.stored_J-r.input_J-r.external_J, key, 1e-7)
            need(abs(r.residual_J) <= p.max_energy_error_J < 1e-4 and
                 abs(r.residual_kg) <= p.max_mass_error_kg < 1e-10 and
                 r.species_error_kg <= p.max_species_error_kg < 1e-10, key, "reported maxima")
            if previous and r.age_s == previous.age_s:
                injection = previous.phase == "before"
                close(r.liquid_kg-previous.liquid_kg, injection*s.mass_kg, key)
                close(r.stored_J-previous.stored_J, injection*s.stored_J, key, 1e-7)
                for k in "solid_kg water_kg centre_C outer_C external_J leached_kg".split():
                    close(getattr(r,k), getattr(previous,k), (key,k))
            previous = r
            if not age and stage == "soak":
                close(r.external_J, 0, key)
                close(r.liquid_C, p.soak_C, key)
                close(r.water_per_ref, X0, key)
            if t % 600:
                continue
            cells = [profiles[key+(i,)] for i in range(n+coat)]
            v = heat = dry = 0.
            for i, z in enumerate(cells):
                need(z.coat == str(i >= n).lower() and 22-1e-8 <= z.temp_C <= 95+1e-8, key, i)
                need(z.dry_ref_kg > 0 and 0 <= z.void_fraction <= 1, key, i)
                if not age:
                    close(z.temp_C, 24, key)
                    close(z.water_kg, X0*z.dry_ref_kg, key)
                    close(z.soluble_kg, .01*z.dry_ref_kg, key)
                dry += z.dry_ref_kg
                outer = ((p.initial_radius_m-p.coat_m)*(i+1)/n if i < n else
                         p.initial_radius_m-p.coat_m*(n+coat-i-1)/coat)
                close(dry, DRY*(outer/p.initial_radius_m)**3, key)
                condensed = (.99*z.dry_ref_kg/1450 + z.water_kg/997 +
                             (z.soluble_kg+z.acid_kg)/1550 + z.salt_kg/2160)
                start_v = V0*z.dry_ref_kg/DRY
                v += max(start_v,condensed)
                close(z.void_fraction, max(0,1-condensed/start_v), key)
                close(4*pi*p.particles*z.outer_m**3/3, v, key, 1e-16)
                capacity = (.99*z.dry_ref_kg*1700 + z.water_kg*4180 +
                            z.soluble_kg*1240 + z.salt_kg*865 + z.acid_kg*1590)
                close(z.sensible_J, capacity*z.temp_C, key, 1e-8)
                heat += capacity*z.temp_C
            close(cells[-1].outer_m, r.radius_m, key)
            for z, temp, x in ((cells[0],r.centre_C,r.centre_X), (cells[-1],r.outer_C,r.outer_X)):
                close(z.temp_C, temp, key)
                close(z.water_kg/z.dry_ref_kg, x, key)
            for k, expected in (("water_kg",r.water_kg), ("soluble_kg",native),
                                ("salt_kg",r.inside_salt_kg), ("acid_kg",r.inside_acid_kg)):
                check("shell_"+k, fsum(getattr(z,k) for z in cells)-expected, key)
            bath_cp = (r.liquid_water_kg*4180 + r.leached_kg*1240 + r.liquid_salt_kg*865 +
                       imported*TOMATO_CP - r.inside_acid_kg*1590)
            if imported:
                check("from_raw_J", heat+bath_cp*r.liquid_C+s.vapour_J-initial_j-sauce[0,].stored_J
                      -s.heat_J-r.external_J, key, 1e-4)
            check("radial_J", heat+bath_cp*r.liquid_C-r.input_J-r.external_J, key, 1e-4)
        # One upward and one downward crossing. If both are single crossings,
        # 60 s endpoint samples can shift duration by at most one interval less one step.
        need(sum(a != b for a,b in zip(hot,hot[1:])) == 2 and not hot[-1], case, "crossings")
        need(p.hot_centre_s_ge90 % dt == 0 and abs(p.hot_centre_s_ge90-60*sum(hot)) <= 60-dt,
             case, "sampled duration")
    print("Maximum absolute discrepancies", " ".join(f"{k}={v:.5g}" for k,v in peaks.items()))
    print("Reported substep maxima", " ".join(f"{k}={max(getattr(p,k) for p in protocols.values()):.5g}"
          for k in ("max_mass_error_kg", "max_species_error_kg", "max_energy_error_J")))
    print("PASS. 39 protocols, 12664 trace records, 36106 shells. Energy reconstructed from shells at 600 s spacing.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    args = parser.parse_args()
    try:
        compare(args.folder)
        audit(args.folder)
    except (ValueError, TypeError, OSError, ArithmeticError, KeyError, AttributeError, csv.Error) as error:
        parser.error(str(error))
