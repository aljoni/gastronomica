"""Reconstruct level sets inside the convex hull of the cell centres."""
import hashlib
import json
import sys
from pathlib import Path

import numpy as np
from scipy.ndimage import map_coordinates
from skimage.measure import marching_cubes

def field(path):
    desc = json.loads(path.with_suffix('.json').read_text())
    src = path.with_suffix('.bin').read_bytes()
    assert hashlib.sha256(src).hexdigest() == desc['sha256']
    return np.frombuffer(src, '<f8').reshape(desc['shape']), desc

def thermal(directory):
    f, d = field(directory / "step_1800")
    t = f[..., 0]
    assert min(t.take(k, axis=j).min() for j in range(3) for k in (0, -1)) > 68
    z, y, x = [np.linspace(0, n-1, (n-1)*4+1) for n in t.shape]
    g = map_coordinates(t, np.meshgrid(z, y, x, indexing='ij'), order=1)
    data = {}
    for k, level in enumerate([58, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68]):
        v, faces, _, _ = marching_cubes(g, level, allow_degenerate=False)
        coords = v.astype(float).T / 4
        err = abs(map_coordinates(t, coords, order=1)-level).max()
        assert err < 1e-4
        xyz = (coords.T[:, ::-1] - (np.array(t.shape[::-1])-1)/2) * np.array(d['pitch_mm'])/10
        data[f'v{k}'], data[f'f{k}'] = xyz, faces
        print(level, len(v), 'vertices. max residual, deg C', err)
    np.savez(directory/'thermal.npz', **data)

if __name__ == '__main__':
    thermal(Path(sys.argv[1]))
