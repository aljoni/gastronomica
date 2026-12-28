"""Prepare the 3D camera orbit from the audited contact experiment."""
import argparse
import contextlib
from pathlib import Path
import subprocess
import sys

import numpy as np
from scipy.ndimage import gaussian_filter1d
from scipy.interpolate import CubicSpline

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from atlas import COUNT, MAGNIFICATION, Shoulder, audit

FPS = 24
FRAMES = 19 * FPS
WIDTH = 3840
HEIGHT = 2160
LENGTH = 21
EXTENT = 42


def camera(model):
    # Fit an orbit around the fixed specimen coordinates and parameter axis.
    pad = 72
    time = np.arange(-pad, FRAMES + pad) / (FRAMES - 1)
    phase = time
    theta = np.radians(72 - 64 * phase)
    phi = np.radians(77 - 53 * phase)
    st, ct, sp, cp = np.sin(theta), np.cos(theta), np.sin(phi), np.cos(phi)
    x = np.linspace(0, LENGTH, 160)
    y = EXTENT * np.linspace(0, 1, COUNT)[:, None]
    z = np.stack([model.lift(200000 - 1200*i, LENGTH-x) for i in range(COUNT)])
    z *= MAGNIFICATION / 1000
    ymin = np.array([((x*s - y*c)*v - z*w).min() for s,c,v,w in zip(sp,cp,st,ct)])
    ymax = LENGTH * sp * st
    xmax = LENGTH * cp + EXTENT * sp
    fit = np.minimum(WIDTH * .875 / xmax, HEIGHT * .70 / (ymax - ymin))
    # Smooth fit changes between elevation-limited and width-limited shots.
    scale = gaussian_filter1d(fit, 19.)
    ox = .5 * (WIDTH - scale*xmax)
    oy = .474*HEIGHT - .5*scale*gaussian_filter1d(ymin+ymax, 15.)
    if min(ox.min(), (oy + scale*ymin).min(), (HEIGHT - oy - scale*ymax).min()) < 50:
        raise ValueError("Insufficient camera clearance")
    # Retiming a camera move by its screen-space distance reduces shimmer as the
    # picture turns edge-on. Use a smooth mixture of arc length and rotation.
    path = np.column_stack((theta, phi, scale, ox, oy))
    def project(row):
        a, b, s, u, v = row
        xp = u + s * (x * np.cos(b) + y * np.sin(b))
        yp = v + s * ((x * np.sin(b) - y * np.cos(b)) * np.sin(a) - z * np.cos(a))
        return np.stack((xp, yp))
    speed = []
    last = project(path[0])
    for pose in path[1:]:
        new = project(pose)
        speed.append(np.hypot(*(new - last)).max())
        last = new
    weights = gaussian_filter1d(np.array(speed), 9.)
    distance = np.cumsum(np.r_[0., weights + .22 * np.mean(weights)])
    distance -= distance[pad]
    distance /= distance[-pad - 1]
    frame_time = time[pad-1:-pad+1]
    ease = frame_time - .32 * np.sin(2 * np.pi * frame_time) / (2 * np.pi)
    a, b, s, u, v = CubicSpline(distance, path)(ease).T
    return np.column_stack((np.sin(a), np.cos(a), np.sin(b), np.cos(b), s, u, v))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("binary", type=Path)
    parser.add_argument("--start", type=int, default=0)
    parser.add_argument("--stop", type=int, default=FRAMES)
    parser.add_argument("--stride", type=int, default=1)
    cfg = parser.parse_args()
    if not (0 <= cfg.start < cfg.stop <= FRAMES and cfg.stride > 0):
        parser.error("choose a valid interval")
    model = Shoulder(HERE.parent / "reference")
    with contextlib.redirect_stdout(sys.stderr):
        audit(model, None)
    rows = [f"{cfg.start} {cfg.stop} {cfg.stride} {COUNT} {LENGTH} {EXTENT} {MAGNIFICATION}"]
    for i in range(COUNT):
        arm, pressure_ratio = model.arm(200000-1200*i)
        rows.append(f"{arm:.17g} {pressure_ratio:.17g}")
    for pose in camera(model):
        rows.append(" ".join(f"{v:.17g}" for v in pose))
    subprocess.run([str(cfg.binary.resolve())], input=("\n".join(rows)+"\n").encode("ascii"), check=True)


if __name__ == "__main__":
    main()
