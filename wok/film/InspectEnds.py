"""Report actual decoded samples at the tail. Keep the strict hash diagnostic separate."""
import json
import subprocess
import sys
from pathlib import Path
import numpy as np


def inspect(movie):
    # Seek into the last GOP, decode to EOF without scaling or colour conversion.
    ten = movie.suffix == '.mov'
    fmt = 'yuv422p10le' if ten else 'yuv420p'
    cmd = ['ffmpeg', '-nostdin', '-v', 'error', '-xerror', '-sseof', '-0.3',
           '-i', str(movie), '-map', '0:v:0', '-pix_fmt', '+' + fmt, '-f', 'rawvideo', '-']
    luma = 3840 * 2160
    samples = 2 * luma if ten else luma * 3 // 2
    frame_bytes = samples * (2 if ten else 1)
    with subprocess.Popen(cmd, stdout=subprocess.PIPE) as proc:
        last = None
        while True:
            frame = proc.stdout.read(frame_bytes)
            if not frame:
                break
            if len(frame) != frame_bytes:
                raise ValueError('Truncated raw frame')
            last = frame
        if proc.wait() or last is None:
            raise ValueError('Could not decode tail')
    data = np.frombuffer(last, dtype='<u2' if ten else 'u1')
    stats = {}
    for name, plane, ref in zip(('Y', 'Cb', 'Cr'), (data[:luma], *np.split(data[luma:], 2)),
                                (64, 512, 512) if ten else (16, 128, 128)):
        stats[name] = {'samples': int(plane.size), 'reference': ref, 'min': int(plane.min()),
                       'max': int(plane.max()), 'different': int(np.count_nonzero(plane != ref))}
    return stats


def main(root):
    for ext in ('mov', 'mp4'):
        rows = []
        for kind in ('Original', 'Musical'):
            folder = root / 'verification' / kind
            path, = folder.glob('*.' + ext + '.framehash')
            hashes = [line.split(',')[-1].strip() for line in path.read_text().splitlines()
                      if not line.startswith('#')]
            meta = json.loads(path.with_suffix('.json').read_text())
            if len(hashes) != 6600 or meta['frames']['decoded'] != 6600 or meta['sound']['maxLagSamples'] != 0:
                raise ValueError('Incomplete decode or audio alignment')
            rows.append(hashes)
            movie = root / 'deliverables' / kind / path.stem
            stats = inspect(movie)
            print(movie.name, json.dumps(stats))
            if ext == 'mov' and any(x['different'] for x in stats.values()):
                raise ValueError('Master is not reference black')
        a, b = rows
        diff = [i for i, pair in enumerate(zip(a, b)) if pair[0] != pair[1]]
        if not diff or min(diff) < 6060 or a[6330] == b[6330]:
            raise ValueError('Edit comparison failed')
        print(ext, 'first difference', diff[0], 'last', diff[-1], 'total', len(diff),
              'exact decoded final-frame match', a[-1] == b[-1])


if __name__ == '__main__':
    main(Path(sys.argv[1]))
