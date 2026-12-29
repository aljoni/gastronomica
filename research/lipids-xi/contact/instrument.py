"""Generate a self-contained offline instrument from checked calculations."""
import json
from pathlib import Path
import sys
from bed import Bed, protocol, require, BASE
from texture import data, assessment
from study import compare, quantize

HERE = Path(__file__).resolve().parent
LAWS = [0, 0.25, 1, 2]
KEYS = ("seconds T melt d area pressure_mean K conductance force plate_K Q_J work_J "
        "ext_J crystal_kg retained_kg combined_error_J").split()


def payload():
    expected = json.loads((HERE / "results.json").read_text(encoding="utf-8"))
    curves = []
    for cycling in (False, True):
        traces = []
        for m in LAWS:
            trace = []
            for r in protocol(Bed(m=m), dt=1., load=BASE, cycling=cycling):
                require(abs(r["combined_error_J"])<1e-9, "energy residual")
                if r["seconds"] % 10 == 0:
                    trace.append(r)
            preview = [r for r in trace if r["seconds"] in (0, 450, 570, 1020, 1800)]
            ref = expected["exponents"][str(m)]["interventions" if cycling else "constant_load"]
            compare([{k:r[k] for k in ref["states"][0]} for r in preview],ref["states"])
            require(len(trace)==181+3*int(cycling),"frame count")
            traces.append(quantize([[r[k] for k in KEYS] for r in trace]))
        curves.append(traces)
    forecast = assessment()
    compare(forecast,json.loads((HERE / "assessment.json").read_text(encoding="utf-8")))
    return dict(radius_mm=1000*Bed().radius, keys=KEYS, curves=curves, laws=LAWS,
                forecast=forecast, products=data()[5:])


def main():
    if len(sys.argv)!=2:
        raise SystemExit("Usage: python3 -B instrument.py new-file.html")
    out = Path(sys.argv[1])
    if out.exists():
        raise FileExistsError(out)
    template = (HERE / "instrument.in").read_text(encoding="utf-8")
    require(template.count("@@PAYLOAD@@")==1, "template")
    body = json.dumps(payload(),allow_nan=False,separators=(",",":"))
    require("<" not in body, "unexpected markup")
    with out.open("x",encoding="utf-8",newline="\n") as f:
        f.write(template.replace("@@PAYLOAD@@",body))


if __name__ == "__main__":
    main()
