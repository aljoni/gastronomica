"""The Invisible Error. Oblique projection of six calculated pulse histories."""
import argparse
from pathlib import Path
import json
import shutil
import struct
import tempfile
import zlib

import numpy as np
from scipy.ndimage import gaussian_filter, zoom

import hashlib


def digest(p):
    return hashlib.sha256(p.read_bytes()).hexdigest()


def require(condition, msg):
    if not condition:
        raise ValueError(msg)


GRIDS = [640 * 2**j for j in range(6)]
PEARL = np.array([.95, .90, .77])
COPPER = np.array([1, .235, .015])
ICE = np.array([.035, .68, .88])
TEAL = np.array([.015, .27, .3])
SILVER = PEARL + .06 * ICE
TOP = .227  # plot height at unit tag fraction, in frame heights


def read_data(directory):
    manifest = Path(__file__).with_name('reference.sha256')
    hashes = {name: sha for sha, name in (line.split() for line in manifest.read_text().splitlines())}
    fields = []
    for n in GRIDS:
        name = f'{n}/{n}.bin'
        path = directory / name
        require(digest(path) == hashes[name], 'Unrecognised VII tracer field ' + name)
        record = json.loads(path.with_name('manifest.json').read_text())['reference']
        rows = np.fromfile(path, '>f8').reshape((81, 3 + n//2))
        require(np.array_equal(rows[:, 0], np.arange(0, 161, 2)), 'Frame times')
        require(np.all(rows[:, 1] == 0) and float(record['expelled_uL']) < 37.64, 'Ordered crossing')
        require(np.all(np.diff(rows[:, 2]) >= 0) and
                rows[-1, 2] * 1e9 == float(record['donor_piston_uL']), 'Mixed crossing')
        q, v = rows[:, 3::2], rows[:, 4::2]
        require(np.isfinite(rows).all() and (q >= 0).all() and (v > 0).all(), 'Inventories')
        residual = np.max(np.abs(q.sum(axis=1) + rows[:, 2] - 18.82e-9))
        require(residual < 1e-18, 'Label missing from recorded window')
        x = 3 + (np.arange(n//4) + .5) / (n//4)
        c = q/v
        require(np.array_equal(c[0], (x > 3.4) & (x < 3.6)), 'Initial pulse')
        require(c.max() < 1 + 1e-13, 'Overfull layer')
        print(f'{n:5} layers    last cell {c[-1, -1]:.10f}    '
              f'crossed {rows[-1, 2]*1e9:.10f} uL    tag residual {residual:.3e} m3    '
              f'peak excess {c.max()-1.:.3e}')
        keep = x >= 3.56
        fields.append((x[keep], c[40:, keep].clip(0, 1)))  # display-only roundoff
    require(all(fields[i][1][-1,-1] > fields[i+1][1][-1,-1] for i in range(5)), 'Unexpected order')
    return fields


def project(j, x_mm, t_s, c):
    """Parallel oblique plot on a unit frame. Positive image y points down."""
    d, t = (x_mm - 3.56) / .44, (t_s - 80) / 80
    return .063 + .477*d + .061*j + .095*t, .682 + .045*d - .076*j + .089*t - TOP*c


def light(c, frame):
    """Linear-light radiance. Emphasise mixed cells, decadal times and terminal trace."""
    f = 4*c*(1-c)
    rgb = (.52*f**1.65*COPPER + (.008+.098*c**7)*(1-f)*ICE) * (.39+2.3*(frame/40)**6)
    rgb += c**6*.05*TEAL + f**65*.31*PEARL
    if frame % 5 == 0:
        rgb += .96*f*(COPPER+.24*PEARL) + .21*c**5*ICE
    if frame == 40:
        rgb += (.08+.92*c**.12)*(1.98*COPPER+.6*PEARL)
    return rgb


def trace(canvas, x, y, values, frame=None):
    """Equal-arc quadrature and tent splatting. No temporal resampling."""
    h, w = canvas.shape[:2]
    xy = np.stack((np.asarray(x)*w-.5, np.asarray(y)*h-.5), axis=1)
    d = np.linalg.norm(np.diff(xy, axis=0), axis=1)
    dist = np.r_[0, d.cumsum()]
    count = max(2, int(np.ceil(dist[-1]*4)))
    s = (np.arange(count)+.5) * (dist[-1]/count)
    xx = np.interp(s, dist, xy[:, 0])
    yy = np.interp(s, dist, xy[:, 1])
    values = np.interp(s, dist, values)[:, None]
    rgb = values*SILVER if frame is None else light(values, frame)
    rgb *= dist[-1]/count * (w/1360)
    ix, iy = np.floor(xx).astype('i'), np.floor(yy).astype('i')
    require(ix.min() > 0 and iy.min() > 0 and ix.max() < w-1 and iy.max() < h-1, 'Line clipped')
    dx, dy = xx-ix, yy-iy
    for ox, wx in [(0, 1-dx), (1, dx)]:
        for oy, wy in [(0, 1-dy), (1, dy)]:
            np.add.at(canvas, (iy+oy, ix+ox), rgb*(wx*wy)[:, None])


def rulers(canvas, j, x, c):
    xc, yc = project(j, x[-1], 160, c[-1])
    y0 = yc + TOP*c[-1]
    trace(canvas, [xc, xc], [yc, y0], [.50, .05])
    for k in range(11 if j == 5 else 1 + int(10*c[-1])):
        x0, y = xc+.005, y0-k*TOP*.1
        trace(canvas, [x0, x0+(.0025 if k%5 else .005)], [y, y], [.29, .04])
    theta = np.linspace(0, 2*np.pi, 81)
    trace(canvas, xc + .003*9/16*np.cos(theta), yc+.003*np.sin(theta), np.full(81, 2.8))
    if j == 0:
        px, py = project(0, x, 160, 0)
        trace(canvas, px, py, np.full(px.size, .12))
        for k in range(41):
            # Time marks outside near edge, parallel to position axis
            a, b = project(0, 3.56, 80+2*k, 0)
            a -= .009
            b -= .009*.045/.477
            length = .003 if k%5 else .009
            trace(canvas, [a-length, a], [b-length*.045/.477, b], [.04, .15])
            # Position marks outside front edge, parallel to time axis
            a, b = project(0, 3.60+.01*k, 160, 0)
            length = .004 if k%5 else .010
            off = np.array([.006, .006+length])
            trace(canvas, a + off*.095/.089, b + off, [.23, .09])


def blur(a, sigma):
    """Multiscale light filtering on the image plane. Preserve subpixel data geometry."""
    h, w = a.shape[:2]
    k = max(1, int(sigma/4))
    while w%k or h%k:
        k -= 1
    if k == 1:
        return gaussian_filter(a, (sigma, sigma, 0))
    small = a.reshape(h//k, k, w//k, k, -1).mean((1, 3))
    small = gaussian_filter(small, (sigma/k, sigma/k, 0))
    return zoom(small, (k, k, 1), order=1, mode='nearest', grid_mode=True)


def render(fields, w):
    h = w*9//16
    scale = w/1360
    image = np.zeros((h, w, 3), np.float32)
    layer = np.empty_like(image)
    for j in reversed(range(len(fields))):
        x_mm, curves = fields[j]
        layer.fill(0)
        skyline = np.ones(w)
        ground = np.zeros(w)
        for k, c in enumerate(curves):
            x, y = project(j, x_mm, 80+2*k, c)
            trace(layer, x, y, c, k)
            cols = np.arange(np.ceil(x[0]*w-.5), np.floor(x[-1]*w-.5)+1, dtype=int)
            centers = (cols+.5)/w
            skyline[cols] = np.minimum(skyline[cols], np.interp(centers, x, y))
            ground[cols] = np.maximum(ground[cols], np.interp(centers, x, y+c*TOP))
        rulers(layer, j, x_mm, curves[-1])
        ypix = (np.arange(h)[:, None]+.5)/h
        cut = ((ypix>skyline) & (ypix<ground)).astype('f')
        mask = blur(cut[:, :, None], 1.85*scale) * 7.3
        mask += blur(layer.mean(axis=2, keepdims=True), 5*scale) * 42
        image *= np.exp(-mask)
        image += layer
    del layer, mask
    core = blur(image, max(.23, .246*scale))
    for radius, weight in [(2, .23), (18, .148), (74, .14)]:
        core += weight * blur(image, radius*scale)
    del image
    u = ((np.arange(w)+.5)/w-.21)*1.8
    for iy in range(h):
        v = ((iy+.5)/h-.13)*2
        bg = [.0019, .003, .005] + np.exp(-u*u-v*v)[:, None]*[.0015, .0053, .0125]
        linear = (bg + (1-np.exp(-1.4*core[iy]))).clip(0, 1)
        core[iy] = np.where(linear <= .0031308, linear*12.92, 1.055*linear**(1/2.4)-.055)
    require(np.isfinite(core).all(), 'Invalid radiance')
    return core


def save_png(image, path):
    """16-bit sRGB PNG with no time, path or personal metadata."""
    h, w = image.shape[:2]
    def chunk(f, tag, content):
        f.write(struct.pack('>I', len(content)) + tag + content +
                struct.pack('>I', zlib.crc32(tag+content)))
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as f:
        f.write(b'\x89PNG\r\n\x1a\n')
        chunk(f, b'IHDR', struct.pack('>2I5B', w, h, 16, 2, 0, 0, 0))
        chunk(f, b'sRGB', b'\0')
        chunk(f, b'gAMA', struct.pack('>I', 45455))
        codec = zlib.compressobj(6)
        for row in image:
            line = np.rint(row*65535).astype('>u2').view('u1')
            line[1:] = line[1:] - line[:-1]
            payload = codec.compress(b'\1'+line.tobytes())
            if payload:
                chunk(f, b'IDAT', payload)
        chunk(f, b'IDAT', codec.flush())
        chunk(f, b'IEND', b'')
    Path(f.name).replace(path)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('data', type=Path)
    parser.add_argument('png', nargs='?', type=Path, help='omit for numerical checks only')
    parser.add_argument('--width', type=int, default=3840)
    args = parser.parse_args()
    fields = read_data(args.data)
    if args.png:
        w = args.width
        require(w >= 640 and w%16 == 0, 'Expected width multiple of 16, at least 640')
        require(args.png.suffix.lower() == '.png' and not args.png.exists(), 'Use a new PNG output')
        args.png.parent.mkdir(parents=True, exist_ok=True)
        require(shutil.disk_usage(args.png.parent).free > w*(w*9//16)*8+32*1024**2, 'Low disk space')
        print('Allow approximately', 80*w*(w*9//16)//1024**2+64, 'MiB of memory', flush=True)
        save_png(render(fields, w), args.png)
        print('PNG', digest(args.png))


if __name__ == '__main__':
    main()
