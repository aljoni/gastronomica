"""Reader for an unresolved assessment. Scores require independently verified source inputs."""
import csv
import json
import math
import statistics
import sys


def assess(source):
    rows = csv.reader(source)
    if next(rows, []) != ["id", "original", "worked"]:
        raise ValueError("use header id,original,worked")
    ordered = {}
    for code, orig, worked in rows:
        if not code.strip() or code in ordered:
            raise ValueError("require a distinct first response per identifier")
        a, b = float(orig), float(worked)
        if not (math.isfinite(a) and math.isfinite(b) and a > 0 and b > 0):
            raise ValueError("positive finite values required")
        ordered[code] = math.log10(b)-math.log10(a)
    if len(ordered) < 4:
        raise ValueError("require four complete pairs")
    n = len(ordered)//2
    shift = list(ordered.values())
    fitted = statistics.mean(shift[:n])

    def error(offset):
        err = [offset-d for d in shift[n:]]
        return {"log10_errors": err, "RMSE_decades": math.sqrt(statistics.mean(e*e for e in err)),
                "worst_factor": 10**max(map(abs, err))}

    return {"training": n, "scored": len(ordered)-n, "increase": sum(s > 0 for s in shift),
            "decrease": sum(s < 0 for s in shift), "multiplier": 10**fitted,
            "unchanged": error(0), "scaled": error(fitted)}


if __name__ == "__main__":
    print(json.dumps(assess(sys.stdin), indent=2, allow_nan=False))
