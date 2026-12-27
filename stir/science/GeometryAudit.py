"""Read six full trajectories and recompute contact, exposure and group diagnostics.

From the source root, supply the directory of complete 10 Hz .f32 and CSV files
as the sole argument. Write CSV to stdout. No simulation state is modified.
"""
import csv
import math
from pathlib import Path
import sys

import numpy as np


def require(valid, message):
    if not valid:
        raise ValueError(message)


def rows(path):
    return np.genfromtxt(path, delimiter=",", names=True)


def inspect(root, food, mode):
    stem = food + "-" + mode
    data = rows(root / (stem + ".csv"))
    tool = rows(root / (stem + "-tool.csv"))
    groups = rows(root / (stem + "-groups.csv"))
    frames = len(data)
    n = int(data["count"][0])
    require(n == 187 and frames == (2401 if food == "egg" else 3181), "Fixture")
    require(np.all(data["dt"] == .1) and np.all(data["toolStep"] == .02), "Time step")
    require(np.array_equal(data["t"], np.arange(frames)/10), "Frame timestamps")
    require(np.array_equal(tool["t"], np.arange((frames-1)*5+1)/50), "Tool timestamps")
    # Count full forward strokes by intervals, without relying on summary flags.
    active = (tool["yM"][1:] == 0) & (tool["yM"][:-1] == 0)
    direction = np.diff(active.astype(int), prepend=0, append=0)
    begin, end = np.flatnonzero(direction == 1), np.flatnonzero(direction == -1)
    period = {"pulse": 24, "often": 4}.get(mode)
    expected = np.arange(4, data["t"][-1]-2, period) if period else np.array([])
    require(np.array_equal(tool["t"][begin], expected), "Stroke starts")
    require(np.all(end - begin == 100), "Stroke duration")
    dist = np.diff(tool["xM"]) * tool["ux"][1:] + np.diff(tool["zM"]) * tool["uz"][1:]
    require(np.all(dist[active] > 0), "Blade direction")
    require(abs(dist[active].sum() - .120 * len(begin)) < 1e-8, "Travel")
    group_t = groups["t"].astype(int)
    require(np.array_equal(np.bincount(group_t), data["groups"][::10]), "Group counts")
    dm = np.max(abs(np.bincount(group_t, weights=groups["massG"]) - data["massG"][::10]))
    require(dm < 1e-7, "Group ledger")

    a = np.memmap(root / (stem + ".f32"), mode="r", dtype="<f4").reshape(frames, n, 24)
    support = a[:, :, 22]
    require(np.array_equal(support, a[:, :, 4] == 0), "Support vs gap")
    mass = a[:, :, 23].astype(float)
    def lower(w):
        return (w*a[:, :, 20]).sum(1)/w.sum(1)
    require(np.max(abs(lower(mass)-data["contactC"])) < 1e-5, "Lower cell")
    shift = np.max(abs(lower(mass)-lower(mass*support)))
    area = math.pi * a[:, :, 2].astype(float)**2
    pitch = np.sqrt(area*2/math.sqrt(3))
    # Areas used for the boundary update precede the resulting shrinkage.
    projected = np.vstack((area[:1], area[:-1]))
    contact = (projected*support).sum(1)
    dc = np.max(abs(contact-data["contactMm2"]))
    post = np.max(abs((area*support).sum(1)-data["contactMm2"]))
    require(dc < .01, "Contact")
    require(np.max(abs(np.cumsum(contact[1:])/np.arange(1, frames)
                       - data["contactMeanMm2"][1:])) < .01, "Contact average")
    # Check all unordered pairs, independently of the simulator's neighbour cache.
    i, j = np.triu_indices(n, k=1)
    supported_min, any_min, crowded, de = math.inf, math.inf, 0, 0
    for start in range(0, frames, 32):
        sl = slice(start, start + 32)
        idx = np.maximum(0, np.arange(start, min(frames, start+32))-1)
        x = a[sl].astype(float)
        h = a[idx, :, 3].astype(float)
        old = pitch[idx]
        distance = np.hypot(x[:, i, 0]-x[:, j, 0], x[:, i, 1]-x[:, j, 1])
        here = pitch[sl]
        ratio = 2*distance/(here[:, i]+here[:, j])
        supported = (x[:, i, 22] == 1) & (x[:, j, 22] == 1)
        any_min = min(any_min, ratio.min())
        supported_min = min(supported_min, ratio[supported].min())
        crowded += np.count_nonzero(np.any((ratio < .95) & supported, axis=1))
        old_ratio = 2*distance/(old[:, i]+old[:, j])
        k, edge = np.where(old_ratio < 1.1)
        u, v = i[edge], j[edge]
        y, z = x[k, u, 4], x[k, v, 4]
        overlap = np.maximum(0, np.minimum(y+h[k, u], z+h[k, v])-np.maximum(y, z))
        face = overlap*np.minimum(old[k, u], old[k, v])/math.sqrt(3)
        face *= np.clip((1.1-old_ratio[k, edge])/.1, 0, 1)
        side = 2*math.sqrt(3)*old*h
        blocked = np.zeros_like(side)
        np.add.at(blocked, (k, u), face)
        np.add.at(blocked, (k, v), face)
        scale = np.maximum(1, blocked/side)
        shared = face/np.maximum(scale[k, u], scale[k, v])
        exposed = (side+projected[sl]).sum(1)-2*np.bincount(k, weights=shared, minlength=len(x))
        de = max(de, np.max(abs(exposed-data["exposedMm2"][sl])))
    require(de < .1, "Exposed area")
    return [stem, frames, len(begin), dist[active].sum(), any_min, supported_min,
            crowded, 100*crowded/frames, dc, post, de, shift, dm]


if __name__ == "__main__":
    out = csv.writer(sys.stdout, lineterminator="\n")
    out.writerow("trial frames strokes forwardM minPitchRatio minSupportedRatio "
                 "framesUnder95 pctUnder95 contactErrorMm2 postShrinkDeltaMm2 "
                 "exposedErrorMm2 supportedLowerDeltaC groupErrorG".split())
    for sample in ("mince", "egg"):
        for treatment in ("still", "pulse", "often"):
            values = inspect(Path(sys.argv[1]), sample, treatment)
            out.writerow([f"{x:.8g}" if isinstance(x, (float, np.floating)) else x for x in values])
