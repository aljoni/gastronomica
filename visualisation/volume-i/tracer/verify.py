"""Independent decoded-image checks for the clean 4K tracer print."""
import argparse
import hashlib
from pathlib import Path
import numpy as np
from PIL import Image

CLEAN = 'e741673a561a69c107aee71e461b54b76d5687b9312245dad3e267b946a5742b'
MEAN = np.array([
    [[11,22,34], [19,29,40], [39,60,68], [43,40,41]],
    [[23,24,31], [70,61,59], [102,80,68], [51,36,32]],
    [[16,17,22], [31,25,25], [29,24,24], [7,11,16]]])


def check(ok, what):
    if not ok:
        raise ValueError(what)


def verify(data, png):
    with png.open('rb') as f:
        header = f.read(26)
    check(header[24:26] == bytes([16, 2]), 'Require 16-bit RGB')
    with Image.open(png) as im:
        check(im.size == (3840, 2160) and im.info['srgb'] == 0, 'Dimensions or colour space')
        im.verify()
    with Image.open(png) as im:
        diff = np.max(np.abs(np.asarray(im.resize((4, 3), Image.Resampling.BOX))-MEAN))
        check(diff <= 2, 'Large change in block means')
        rgb = np.asarray(im)
    check((rgb.min(2) == 255).mean() < .001, 'Excess white clipping')
    for j in range(6):
        n = 640 * 2**j
        rows = np.fromfile(data / str(n) / f'{n}.bin', '>f8').reshape(81, -1)
        c = rows[-1, -2] / rows[-1, -1]
        # Independent terminal projection at X = 4 - 2/N mm. Check all four quadrants.
        x = (.635 - .477*(2/n)/.44 + .061*j)*3840
        y = (.816 - .045*(2/n)/.44 - .076*j - .227*c)*2160
        for sx in (-1, 1):
            for sy in (-1, 1):
                a, b = int(x + sx * 4.58), int(y + sy * 4.58)
                check(rgb[b-1:b+2, a-1:a+2].min(2).max() >= 244, f'Missing {n} marker')
    exact = hashlib.sha256(png.read_bytes()).hexdigest() == CLEAN
    print(f'4K sRGB16, six terminal markers, maximum block mean error {diff}/255. '
          f'Exact PNG match {exact}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('data', type=Path)
    parser.add_argument('png', type=Path)
    args = parser.parse_args()
    verify(args.data, args.png)
