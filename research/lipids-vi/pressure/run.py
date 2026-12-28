"""Run the Lipids VI hydraulic pressure design study. Python 3.9+, stdlib, new folder."""
import csv
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from stores import (BASE, R_ADD, drive_partition, Parameters, Reading, coefficients, interval, Balance,
                    outlet, record, recover, require, twins)
from design import sensitivity
from liquids import verify


def differences(first, second, field):
    return max(abs(getattr(x, field)-getattr(y, field)) for x, y in zip(first, second))


def test_fixture():
    trials, differences_table, convergence = [], [], []
    params = twins(BASE)
    fields = ["caught_m3", "primary_Pa", "receiver_Pa", "receiver_m3"]
    inverse_error = 0.
    for p in params.values():
        inv = recover(coefficients(p, p.h), coefficients(p, outlet(p, "series", 0)), R_ADD)
        inverse_error = max(inverse_error, *(abs(x/y-1) for x, y in zip(inv, p)))
    require(inverse_error < 1e-12, "coefficient inversion")

    for boundary in ("open", "hold", "relative", "series", "sealed"):
        ref = list(record(BASE, boundary))
        trials.extend((boundary, *r) for r in ref)
        for key in ("scale", "shape"):
            alt = list(record(params[key], boundary))
            gap = [differences(ref, alt, field) for field in fields]
            differences_table.append((boundary, key, *gap))
            if key == "scale" and boundary != "series":
                require(gap[0] < 1e-18 and gap[3] < 1e-18, "scale invariance")
                require(all(abs(2*r.primary_Pa-s.primary_Pa) < 1e-9 for r,s in zip(ref, alt)),
                        "pressure scale")
            if boundary == "open" and key == "shape":
                require(gap[0] < 1e-18 and gap[2] < 1e-9 and gap[1] > 1 and gap[3] > 1e-8,
                        "fixed outlet shape ambiguity")
            if boundary == "series" or (boundary in ("hold","relative") and key == "shape"):
                require(gap[0] > 1e-8, "broken symmetry")
        if boundary == "hold":
            require(ref[15].caught_m3 == ref[30].caught_m3, "gate hold")
        if boundary == "sealed":
            require(all(v.caught_m3 == 0 for v in ref), "sealed boundary")
            p0, q0 = ref[0].primary_Pa, ref[0].receiver_Pa
            a,c,_ = BASE.rates(0)
            from math import exp
            for v in ref[:30]:
                require(abs(v.primary_Pa-v.receiver_Pa - (p0-q0)*exp(-(a+c)*v.time_s)) < 1e-9,
                        "sealed analytic mode")
        last = None
        for dt in (1, .5, .25, .125):
            seq = list(record(BASE, boundary, step=dt))
            diff = max(differences(ref, seq, field) for field in ("primary_Pa","receiver_Pa"))
            if last is not None:
                require(14 < last/diff < 21, "RK4 convergence")
            convergence.append((boundary,dt,diff,differences(ref,seq,"caught_m3"),
                                max(abs(x.residual_J) for x in seq)))
            last = diff
    r = interval(BASE, Balance(0, 3e-6), 0, 10)
    require(r.x > 0 and r.y < 3e-6 and r.z == 0, "return from receiver")
    require(interval(BASE, Balance(), BASE.h, 1) == Balance(), "dry")
    for case in [lambda: outlet(BASE,"series",0,-1), lambda: list(record(BASE,"open",7)),
                 lambda: list(record(Parameters(0,1,1,1),"open")),
                 lambda: interval(BASE,Balance(-1,0),1,1), lambda: recover((1,1),(1,1),0)]:
        try:
            case()
        except ValueError:
            continue
        raise AssertionError("unsupported input accepted")
    return trials, differences_table, convergence, inverse_error


def main(dest):
    dest.mkdir()
    trials, contrasts, convergence, inverse = test_fixture()
    designs = sensitivity()
    phase, errors = verify()

    def save(name, header, rows):
        with (dest/(name+".csv")).open("x", newline="", encoding="utf-8") as f:
            writer = csv.writer(f, lineterminator="\n")
            writer.writerow(header.split())
            writer.writerows(rows)

    save("pulses", "outlet " + " ".join(Reading._fields), trials)
    save("drive", "t_s fraction_input supplied_m3 primary_inventory_m3 relaxed_m3 "
         "primary_Pa caught_m3 receiver_m3 fluid_work_J actuator_work_J", drive_partition())
    save("ambiguity", "outlet variant max_abs_catch_m3 max_abs_primary_Pa "
         "max_abs_receiver_Pa max_abs_receiver_m3", contrasts)
    save("refinement", "outlet dt_s max_abs_pressure_Pa max_abs_catch_m3 max_abs_work_error_J",
         convergence)
    save("precision", "protocol sample_s noise observations rank parameters max_relative_SD_change "
         "sd_log_Cs sd_log_Cr sd_log_G sd_log_H sd_log_R", designs)
    save("two-liquids", "arm dt_s t_s mobile_W_m3 mobile_L_m3 fixed_W_m3 fixed_L_m3 "
         "caught_W_m3 caught_L_m3 pressure_Pa rate_W_m3_per_s rate_L_m3_per_s "
         "stored_J dissipated_J max_volume_error_m3 max_work_error_J max_abs_invariant", phase)
    audit = dict(status="computational checks only", design_rows=len(designs),
                 fixture={k:p._asdict() for k,p in twins(BASE).items()},
                 inverse_relative_error=inverse, V_equal_time_water_errors_m3=errors,
                 max_abs_pulse_volume_error_m3=max(abs(r[-2]) for r in trials),
                 max_abs_pulse_energy_error_J=max(abs(r[-1]) for r in trials),
                 invalid_parameters_rejected=5)
    with (dest/"audit.json").open("x", encoding="utf-8") as f:
        json.dump(audit, f, indent=2, sort_keys=True, allow_nan=False)
        f.write("\n")
    print("PASS pressure", len(trials), "samples", len(designs), "precision tests",
          len(phase), "nonlinear samples")


if __name__ == "__main__":
    if len(sys.argv) != 2 or not Path(sys.argv[1]).is_absolute():
        raise SystemExit("Use python3 -IB pressure/run.py NEW_ABSOLUTE_DIRECTORY")
    main(Path(sys.argv[1]))
