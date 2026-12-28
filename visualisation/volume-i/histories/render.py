"""Render registered isothermal reliefs from the two audited Lipids VII crossings."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
import numpy as np
from scipy.ndimage import gaussian_filter
from PIL import Image, PngImagePlugin


def sections(directory):
    manifest = Path(__file__).resolve().parents[1] / 'fields' / 'reference.sha256'
    checks = dict(line.split()[::-1] for line in manifest.read_text().splitlines())

    def read(name):
        data = (directory / name).read_bytes()
        if hashlib.sha256(data).hexdigest() != checks[name]:
            raise ValueError('Unexpected frame digest for ' + name)
        return data

    result = []
    for key, t in [('step_hit', 4399.5), ('ramp_hit', 6781.5)]:
        h = json.loads(read(key + '.json'))
        g = np.frombuffer(read(key + '.bin'), dtype='<f8').reshape(24, 24, 36, 12)
        centre = g[9:15, 9:15, 15:21, 0].mean()
        if h['t_s'] != t or centre < 70 or abs(centre - h['centre_C']) > 1e-10:
            raise ValueError('Wrong material aperture')
        # Plate coordinates increase across x and toward the base (-z).
        section = g[::-1, 12, :, 0]
        if not (69 <= section.min() and section.max() < 86):
            raise ValueError('Selected section exceeds common palette')
        print(key, 'centre, section min, section max (C)', centre, section.min(), section.max())
        result.append(section)
    diff = result[1] - result[0]
    print('Ramp minus step (C)', diff.min(), diff.mean(), diff.max())
    return np.stack(result)


def grain(width, height):
    rng = np.random.default_rng(142006)

    def noise(sigma):
        x = rng.standard_normal((height, width), dtype=np.float32)
        return gaussian_filter(x, sigma) * max(1, sigma*3.53) if sigma else x
    s = width / 1600
    return .50*noise(0) + .55*noise(.5*s) + .42*noise(1.45*s) + .10*noise(6*s)


def render(directory, target, width, samples):
    if target.exists() or target.is_symlink() or target.suffix.lower() != '.png':
        raise ValueError('Supply an unused output PNG path')
    height = width*9//16
    values = sections(directory)
    source = Path(__file__).resolve().with_name('carve.cpp')
    with TemporaryDirectory(dir=target.resolve().parent) as tmp:
        folder = Path(tmp)
        exe, data = folder/'carve', folder/'raster.rgb'
        env = dict(os.environ, TMPDIR=tmp)
        subprocess.run([env.get('CXX', 'c++'), '-O3', '-ffp-contract=off',
                        '-std=c++17', '-pthread', str(source), '-o', str(exe)],
                       check=True, env=env)
        grid = '\n'.join(map(str, values.ravel())).encode('ascii')
        with data.open('xb') as raster:
            subprocess.run([str(exe), str(width), str(samples), '4'], input=grid,
                           stdout=raster, check=True, env=env)
        rgb = np.fromfile(data, dtype=np.float32).reshape(height, width, 3)
        if not np.isfinite(rgb).all():
            raise ValueError('Invalid output raster')
        rgb += grain(width, height)[..., None] * 2.1
        image = Image.fromarray(np.clip(np.rint(rgb), 0, 255).astype(np.uint8))
        info = PngImagePlugin.PngInfo()
        info.add(b'sRGB', b'\x00')
        temp = folder/'result.png'
        image.save(temp, pnginfo=info)
        with Image.open(temp) as f:
            if f.size != (width, height) or f.mode != 'RGB' or f.info.get('srgb') != 0:
                raise ValueError('Wrong PNG format')
            f.verify()
        # Link only a verified complete file. Never replace a previous rendering.
        os.link(temp, target)
        print(target.name, hashlib.sha256(target.read_bytes()).hexdigest())


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('fields', type=Path)
    parser.add_argument('png', type=Path)
    parser.add_argument('--preview', action='store_true')
    args = parser.parse_args()
    render(args.fields, args.png, 1600 if args.preview else 3840, 2 if args.preview else 4)
