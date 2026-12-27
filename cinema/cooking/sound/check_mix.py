"""Check timeline synchronisation against a complete, separately decoded performance.

Usage: python3 check_mix.py supplied.ogg bed.wav mix.wav
Needs Python 3, NumPy and FFmpeg. No external network or temporary audio.
"""

import subprocess
import sys
import numpy as np

def decode(path, filters=()):
    return subprocess.Popen(
        ["ffmpeg", "-nostdin", "-v", "error", "-i", path, "-map", "0:a:0",
         *filters, "-c:a", "pcm_f32le", "-f", "f32le", "-"],
        stdout=subprocess.PIPE,
    )

def stereo(proc, n):
    return np.frombuffer(proc.stdout.read(n * 8), dtype="<f4").reshape(-1,2)

def main(ogg, stem, wav):
    n = 12288 * 800
    piano = decode(ogg, ["-af", "aresample=48000:filter_size=64:cutoff=0.97:osf=fltp"])
    bed = decode(stem)
    mix = decode(wav)
    source_samples = 0
    maxerr = 0
    programme_max = 0
    for offset in range(0,n,48000):
        count = min(48000, n-offset)
        a, b, m = [stereo(p, count) for p in (piano, bed, mix)]
        assert len(m) == count == len(b)
        assert all(np.isfinite(arr).all() for arr in (a,b,m))
        source_samples += len(a)
        if len(a) < count:
            assert offset+count == n
            a = np.pad(a, [(0,count-len(a)),(0,0)])
        expected = (a+b)*np.float32(10**(-1.5/20))
        maxerr = max(maxerr, np.max(np.abs(expected-m)))
        programme_max = max(programme_max, np.max(np.abs(m)))
    for p in (piano, bed, mix):
        assert p.stdout.read() == b"" and p.wait() == 0
    assert abs(source_samples - 4515830 * 48000 / 22050) < 1
    assert maxerr < 2e-7 and programme_max < 1
    print(f"Matched {2*n:,} channel samples. Absolute peak residual {maxerr:.3g}.")
    print(f"Resampling supplied {source_samples:,} stereo frames. Last {n-source_samples} are padding.")

if __name__ == "__main__":
    main(*sys.argv[1:])
