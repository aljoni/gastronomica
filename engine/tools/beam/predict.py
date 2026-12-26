"""Generate the predeclared 0.6 homogeneous limits, independent of experimental outcomes."""
import csv

def forecast(t, loss, density=1000):
    x = min(1, max(0, (t - 60) / 25))
    contraction = .15 * x * x * (3 - 2*x)
    scale = (1 - .5 * loss / 100 * density / 1000) ** (1 / 3)
    return 0, 100 * (1 - scale), 100 * (1 - scale * (1 - contraction))

if __name__ == "__main__":
    with open("predictions.csv", "w", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(("temperature_C", "lost_pct_initial", "fixed_pct", "isotropic_pct", "directed_pct"))
        for t in range(40, 101):
            for loss in range(0, 61):
                w.writerow([t, loss, *[f"{x:.5f}" for x in forecast(t, loss)]])
