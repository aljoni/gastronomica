"""Assess predeclared cold-to-warm assay forecasts. See PLAN.md and Evidence.md."""
import csv
from hashlib import sha256
import json
from math import exp, isfinite, log, sqrt
from pathlib import Path
from statistics import mean

ROOT = Path(__file__).resolve().parent


def data():
    for name, expected in (('PLAN.md', '9e46362418d33f09216d4100155cb3c58caf0d6fb6adfaf63a98ce117c5e7d47'),
                           ('texture.csv', '53d5404639a94e920f4cb1cfed409d5aea809a60ae4b293d2f66d658de032927')):
        if sha256((ROOT / name).read_bytes().replace(b'\r\n', b'\n')).hexdigest() != expected:
            raise ValueError("changed " + name)
    with (ROOT / "texture.csv").open(encoding='utf-8') as f:
        rows = list(csv.DictReader(f))
    if [r["code"] for r in rows] != "LMK LaME LoME MEG MEH MMP PME PrME".split():
        raise ValueError("unexpected partition")
    for r in rows:
        for k, v in r.items():
            if k != "code":
                r[k] = float(v)
                if not isfinite(r[k]) or r[k] <= 0:
                    raise ValueError(k)
    return rows


def assessment():
    rows = data()
    fit, held = rows[:5], rows[5:]
    result = {"fit": [r["code"] for r in fit], "held": [r["code"] for r in held]}
    for protocol in ("20", "30m"):
        for mode, unit in (("H", "N"), ("S", "Ns")):
            x, y = mode + "4_" + unit, mode + protocol + "_" + unit

            def multiplier(train, cold=x, warm=y):
                return exp(mean(log(r[warm] / r[cold]) for r in train))

            def score(predict):
                errors = [predict(r) - r[y] for r in held]
                return dict(pred_minus_obs=[round(e, 6) for e in errors],
                            RMSE=round(sqrt(mean(e**2 for e in errors)), 6),
                            max_abs_ln=round(max(abs(log(predict(r)/r[y])) for r in held), 6))

            k = multiplier(fit)
            base = mean(r[y] for r in fit)
            out = {"factor": round(k, 6), "training_mean": round(base, 6),
                   "identity": score(lambda r: r[x]), "mean": score(lambda r: base),
                   "scale": score(lambda r: k*r[x])}
            if mode == "S":
                h = multiplier(fit, "H4_N", "H" + protocol + "_N")
                out["force_scale"] = score(lambda r: h*r[x])
            sensitivity = []
            for i in range(len(fit)):
                t = multiplier(fit[:i]+fit[i+1:])
                sensitivity.append(dict(omit=fit[i]["code"], factor=round(t, 6),
                                        **score(lambda r: t*r[x])))
            out["sensitivity"] = sensitivity
            result[y] = out
    return result


if __name__ == "__main__":
    print(json.dumps(assessment(), indent=2, allow_nan=False))
