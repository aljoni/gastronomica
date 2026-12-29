"""Test transfer of a fracture observable. Use local readings of Fig. 3 as documented."""
import csv
import json
import math
import statistics
import sys

# Left and right calibration ticks at 25 and 55 percent SFC.
# Final three values per panel give the bottom and top calibration ticks and top value.
AXES = {"stress": (232, 1319, 1023, 136, 300), "strain": (212, 1280, 1029, 73, 0.20)}


def assess(x_train, y_train, x_test, y_test):
    xc, yc = statistics.mean(x_train), statistics.mean(y_train)
    variance = sum((x-xc)**2 for x in x_train)
    if variance == 0:
        raise ValueError("SFC does not vary")
    slope = sum((x-xc)*(y-yc) for x, y in zip(x_train, y_train)) / variance
    fit = [yc+slope*(x-xc) for x in x_test]

    def score(pred):
        e = [p-t for p, t in zip(pred, y_test)]
        return {"signed_errors": e, "rmse": math.sqrt(statistics.mean(v*v for v in e)),
                "negative": sum(p < 0 for p in pred)}

    return {"unchanged": score(y_train), "linear": score(fit),
            "outside": sum(x < min(x_train) or x > max(x_train) for x in x_test)}


def compare(panel, source):
    left, right, zero, top, ymax = AXES[panel]
    dy = ymax/(zero-top)
    fast, slow, oil = [], [], []
    reader = csv.reader(source)
    if next(reader, None) != "oil_pct,x_fast,y_fast,x_slow,y_slow,se_fast_px,se_slow_px".split(","):
        raise ValueError("check header")
    error_span = None
    for ro, xf, yf, xs, ys, ef, es in reader:
        ro = int(ro)
        if ro not in (0, 10, 20, 30, 40) or (oil and ro <= oil[-1]):
            raise ValueError("expected paired observations in increasing oil order")
        oil.append(ro)
        for group, x, y in ((fast, float(xf), float(yf)), (slow, float(xs), float(ys))):
            if not (left <= x <= right and 0 <= y <= zero):
                raise ValueError("invalid plot position")
            group.append((25+30*(x-left)/(right-left), (zero-y)*dy))
        if ro == 0:
            se = [float(ef), float(es)]
            if any(not math.isfinite(x) or x < 0 for x in se):
                raise ValueError("bad SE")
            error_span = sum(se)*dy
        elif ef or es:
            raise ValueError("enter SE lengths only on the pure fat row")
    if len(oil) < 3:
        raise ValueError("too few pairs")
    xf, yf = zip(*fast)
    xs, ys = zip(*slow)
    delta = [a-b for a, b in zip(yf, ys)]
    outputs = {"oil_pct": oil, "fast_minus_slow": delta, "SFC_difference_pp": [x-y for x, y in zip(xf, xs)],
               "slow_to_fast": assess(xs, ys, xf, yf), "fast_to_slow": assess(xf, yf, xs, ys)}
    if error_span is not None:
        outputs["AMF_difference"] = {name: [delta[0]-width, delta[0]+width] for name, width in
                                     (("one_SE", error_span), ("one_px", 2*dy), ("both", error_span+2*dy))}
    return outputs


if __name__ == "__main__":
    if len(sys.argv) != 2 or sys.argv[1] not in AXES:
        raise SystemExit("specify stress or strain")
    print(json.dumps(compare(sys.argv[1], sys.stdin), indent=2, allow_nan=False))
