"""Read back the actual binary exports using Python 3.9+, independent of the Java writer."""
from pathlib import Path
from math import fsum, isfinite, sqrt
import csv, hashlib, json, struct, sys

N = 36*24*24
FINE = "aa6144d0e20e45a2ac689a982496321d4bba3bdbdbff94c92ce150c2da21216d"
maxima = {}


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def check(a, b, unit, tolerance):
    error = abs(a - b)
    require(error <= tolerance, (a, b, unit))
    maxima[unit] = max(maxima.get(unit, 0.), error)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def edges():
    for i in range(N):
        if i % 36 < 35:
            yield i, i+1
        if i//36 % 24 < 23:
            yield i, i+36
        if i < N-864:
            yield i, i+864
    for i in range(864):
        yield i, N + (i % 36 >= 18)
    yield N, N+1
    yield N, -1
    yield N+1, -1


def frame(out, stem, r):
    h = json.loads((out/(stem+'.json')).read_text())
    body = (out/(stem+'.bin')).read_bytes()
    links = (out/(stem+'.flux')).read_bytes()
    require(h['sha256'] == sha(body) and h['flux_sha256'] == sha(links), stem)
    require(h['shape'] == [24, 24, 36, 12] and len(body) == N*96, 'mesh')
    require(h['edges'] == 60771 and len(links) == h['edges']*32, 'topology')
    for (i, j, w, l), pair in zip(struct.iter_unpack('<4d', links), edges()):
        require((i, j) == pair and isfinite(w+l) and w*l >= 0 and (j != -1 or min(w,l) >= 0), pair)
    for key in ('J','kp','t_s','dt_s','plate_C','case'):
        require(h[key] == r[key], key)
    require(h['centre_C'] == r['central_C'], 'centre')
    for w, target in zip(h['pitch_mm'], [sqrt(h['J'])*10/3]*2+[10/3]):
        check(w, target, 'mm', 1e-12)
    t = h['t_s']
    air = 55+35*min(1,t/4500) if stem.startswith('ramp') else 90
    check(h['air_C'], air if t < 9000 else 55, 'C', 1e-10)
    grid = list(struct.iter_unpack('<12d', body))
    centre, patch = [], []
    for i, row in enumerate(grid):
        x, y, z = i%36, i//36%24, i//864
        temp, p, alpha, wr, wm, wt, lr, lm, lt, mask, vap, tag = row
        require(all(map(isfinite, row)) and min(row) >= 0, (stem, i))
        require(55 <= temp <= 90 and alpha <= 1 and wt <= wr+wm+1e-10
                and lt <= lr+lm+1e-10 and tag <= vap+1e-10, (stem, i))
        require(mask == ((x//3+3*(y//3)+5*(z//3))%8 == 0), 'mask')
        require(z == 23 or (vap == tag == 0), 'inactive face')
        if 15 <= x < 21 and 9 <= y < 15 and 9 <= z < 15:
            centre.append(temp)
        if x//3 == 5 and y//3 == 3 and z == 23:
            patch.append((vap,tag))
        # Reconstruct retention and final gauge pressure in mg, mm³ and Pa.
        v = (10/3)**3
        w0, l0 = (0.199, 0.724) if mask else (0.7023, 0.0784)
        w0, l0 = w0*v*.9, l0*v*.9
        check(wr, w0*(1-.24*alpha), 'mg', 1e-9)
        check(lr, l0*(1-.60*alpha), 'mg', 1e-9)
        v0 = w0 + l0/.9
        neutral = v0*(1-.12*alpha) + (h['J']-1)*v
        volume = wr+wm+(lr+lm)/.9
        check(p, 12000*max(0., volume-neutral)/v0, 'Pa', 1e-8)
    require(len(centre) == 216 and len(patch) == 9, 'aperture')
    check(fsum(centre)/216, h['centre_C'], 'C', 1e-10)
    check(fsum(x[2] for x in grid)/N, r['alpha'], 'fraction', 1e-12)
    for j, name in enumerate(('vapour', 'marked')):
        check(fsum(x[10+j] for x in grid)*1e-6, r[name+'_kg'], 'kg', 1e-11)
        check(h[name+'_g']*.001, r[name+'_kg'], 'kg', 1e-11)
        key = ('patch_kg', 'patch_marked_kg')[j]
        check(fsum(x[j] for x in patch)*1e-6, r[key], 'kg', 1e-11)
    for j, name in enumerate(('W_', 'L_')):
        held, mobile, marks = [fsum(x[k] for x in grid)*1e-6 for k in range(3+j*3, 6+j*3)]
        dev = h[name+'apparatus_g']
        wells, mw, cups, mc = [fsum(x[k] for x in dev)*.001 for k in range(4)]
        for k, val in zip(('retained','mobile','wells','cups','mark_now'),
                          (held,mobile,wells,cups,marks+mw+mc)):
            check(val, r[name+k], 'kg', 1e-11)
        check(cups, h[name+'cups_g']*.001, 'kg', 1e-11)
        check(held+mobile+wells+cups+(0 if j else r['vapour_kg']), r[name+'initial'], 'kg', 1e-11)
        check(marks+mw+mc+(0 if j else r['marked_kg']), r[name+'mark_initial'], 'kg', 1e-11)


def main(fine, out):
    require(sha((fine/'history.csv').read_bytes()) == FINE, 'unknown fine history')
    table = (fine/'history.csv').read_text().splitlines()
    files = Path(__file__).with_name('reference.sha256').read_text().splitlines()
    require(len(files) == 48, 'reference manifest')
    for line in files:
        digest, name = line.split()
        require(digest == sha((out/name).read_bytes()), name)
    for case, key in [('step','moving_3_0.5_open'), ('ramp','ramp_3_0.5_open'),
                      ('half','moving_3_0.5_lessRate')]:
        path = out/(case+'.csv')
        if case != 'half':
            expected = [table[0]]+[x for x in table if x.startswith(key+',')]
            require(path.read_text().splitlines() == expected, key)
        rows = list(csv.DictReader(path.read_text().splitlines()))
        require(len(rows) == 182 and all(x['case']==key for x in rows), key)
        names = []
        for line in rows:
            r = {k: (v if k == 'case' else float(v)) for k,v in line.items()}
            if r['hit70'] or r['t_s'] in (1800,2700,3600,9000):
                names.append('hit' if r['hit70'] else str(int(r['t_s'])))
                frame(out, case+'_'+names[-1], r)
        require(sorted(names) == ['1800','2700','3600','9000','hit'], names)
    print(json.dumps(dict(frames=15, matching_original_rows=364, new_rows=182,
                          max_readback_error=maxima), sort_keys=True))


if __name__ == '__main__':
    main(Path(sys.argv[1]), Path(sys.argv[2]))
