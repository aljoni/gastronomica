"""Summarize a run.sh CSV on stdin using only the standard library."""
import collections
import csv
import statistics
import sys

times = collections.defaultdict(list)
outcomes = {}
for row in csv.DictReader(sys.stdin):
    key = (row['core'], row['mode'], int(row['cells_per_column']))
    times[key].append(int(row['elapsed_ns']) / 1e6)
    result = row['final_mass_kg'], row['disk_mean_C']
    if outcomes.setdefault(key, result) != result:
        raise SystemExit(f"Changed outcome across repetitions of {key}")
    if int(row['simulated_s']) != 960:
        raise SystemExit("Unexpected experiment duration")
if not times or any(len(v) != 9 for v in times.values()):
    raise SystemExit("Expected nine timed runs per mode and resolution")
print("Core,mode,cells,median_ms,min_ms,max_ms,median_us_per_step,ratio_to_fixed05")
for (version, mode, n), series in sorted(times.items()):
    base = ("0.5.0", "FIXED", n)
    median = statistics.median(series)
    relative = median / statistics.median(times[base])
    print(f"{version},{mode},{n},{median:.3f},{min(series):.3f},{max(series):.3f},"
          f"{median * 1000 / 960:.3f},{relative:.3f}")
    if version == "0.4.0" and outcomes[version, mode, n] != outcomes[base]:
        print(f"Different final mass or disk temperature at {n} cells", file=sys.stderr)
