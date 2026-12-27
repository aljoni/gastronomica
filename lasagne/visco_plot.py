#!/usr/bin/env python3
"""Draw an offline SVG from spectrum.py output with Python 3.9+ and no dependencies.

python3 visco_plot.py INPUTFOLDER OUTPUT.svg
The two required inputs are frequencies.csv and markers.csv. When available,
predictions.csv supplies a separate pooled, blocked-frequency check.
"""
import argparse
import csv
from math import fsum, isclose, isfinite, log10, sqrt
from pathlib import Path
from xml.sax.saxutils import escape


PAPER, INK, SUBTLE, GRID = '#fbfaf6', '#152f37', '#496069', '#d7dfdd'
COLORS = dict(original='#726065', table='#435caa', five='#bf4d1a', nine='#00776d')
DASH = dict(original='3 6', table='12 6', five='', nine='')
NAMES = dict(original='Single time', table='Table 1 fits', five='Five times', nine='Nine times')
MODELS = ('original', 'five', 'nine')
PANELS = ('Storage modulus  G′', 'Loss modulus  G″', 'Ratio  G′ / G″')
YAXES = ((1.6, 85, (2, 5, 10, 20, 40, 80)),
         (1.6, 32, (2, 3, 5, 10, 20, 30)),
         (.16, 28, (.2, .5, 1, 2, 5, 10, 20)))
XTICKS = (.1, .2, .5, 1, 2, 5, 10)
WIDTH, HEIGHT = 1880, 1596
X0, PITCH, W = 108, 600, 520


def read(path):
    with path.open(encoding='utf-8', newline='') as fh:
        return list(csv.DictReader(fh))


def pair(row, a, b, q=None):
    p, v = float(row[a]), float(row[b])
    if not all(isfinite(x) and x > 0 for x in (p, v)):
        raise ValueError('Moduli must be finite and positive')
    if q and not isclose(float(row[q]), p/v, rel_tol=1e-9):
        raise ValueError('Inconsistent modulus ratio')
    return p/1000, v/1000, p/v


def rms(errors):
    return 100*sqrt(fsum(x*x for x in errors)/len(errors))


def study(root):
    lines = {name: {} for name in COLORS}
    markers = {}
    for r in read(root/'frequencies.csv'):
        name = r['model']
        if name not in MODELS:
            continue
        w = float(r['omegaRadS'])
        t = pair(r, 'fitStoragePa', 'fitLossPa', 'fitRatio')
        if w in lines[name] or t != lines['table'].setdefault(w, t):
            raise ValueError('Repeated or inconsistent frequency')
        lines[name][w] = pair(r, 'storagePa', 'lossPa', 'ratio')
    for r in read(root/'markers.csv'):
        w = float(r['omegaRadS'])
        p = pair(r, 'storagePa', 'lossPa')
        for channel, y in enumerate(('storageY', 'lossY')):
            if not isclose(p[channel], 100*10**((1390.5-float(r[y]))/419.5), rel_tol=1e-9):
                raise ValueError('Marker value disagrees with the digitised row')
        if w in markers:
            raise ValueError('Duplicate marker')
        markers[w] = p
    omega = sorted(lines['table'])
    if len(omega) != 81 or any(not isclose(w, 10**((i-40)/40))
                               for i, w in enumerate(omega)):
        raise ValueError('Expected the full 0.1 to 10 rad/s grid')
    if any(sorted(lines[m]) != omega for m in MODELS) or sorted(markers) != omega[::4]:
        raise ValueError('The sweep and marker grids must align')
    err = {name: {w: tuple(a/b-1 for a, b in zip(line[w], markers[w]))
                  for w in markers} for name, line in lines.items()}
    pooled = {}
    if (root/'predictions.csv').exists():
        trials = {name: {} for name in MODELS}
        for r in read(root/'predictions.csv'):
            name, w = r['model'], float(r['omega'])
            if name not in MODELS:
                continue
            observed = pair(r, 'actualStoragePa', 'actualLossPa')
            predicted = pair(r, 'predictedStoragePa', 'predictedLossPa')
            if (w in trials[name] or observed != markers[w] or
                    int(r['block']) != min(4, sorted(markers).index(w)//4)):
                raise ValueError('Inconsistent held-out reading')
            trials[name][w] = [a/b-1 for a, b in zip(predicted[:2], observed[:2])]
        for name, trial in trials.items():
            if trial.keys() != markers.keys():
                raise ValueError('Incomplete held-out predictions')
            pooled[name] = rms([v for values in trial.values() for v in values])
    return lines, markers, err, pooled


def draw(root):
    lines, markers, err, pooled = study(root)
    parts = [
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{WIDTH}" height="{HEIGHT}" '
        f'viewBox="0 0 {WIDTH} {HEIGHT}" role="img" aria-labelledby="title detail">',
        '<title id="title">Whole-egg dough under oscillatory shear</title>',
        '<desc id="detail">Storage, loss and their ratio versus angular frequency. '
        'Figure 1b readings, Table 1 fits and single and distributed Maxwell responses. '
        'Lower panels show relative differences at each marker. '
        'This measures agreement within one small-strain experiment.</desc>',
        f'<rect width="{WIDTH}" height="{HEIGHT}" fill="{PAPER}"/>']
    add = parts.append

    def label(x, y, s, size=21, color=INK, weight=400, anchor='start', serif=False):
        font = 'Georgia,serif' if serif else 'Arial,Helvetica,sans-serif'
        add(f'<text x="{x:g}" y="{y:g}" fill="{color}" font-size="{size}" '
            f'font-weight="{weight}" font-family="{font}" text-anchor="{anchor}">'
            f'{escape(str(s))}</text>')

    def rule(x1, y1, x2, y2, color=GRID, width=1.5):
        add(f'<path d="M{x1:g} {y1:g}L{x2:g} {y2:g}" stroke="{color}" '
            f'stroke-width="{width}" fill="none"/>')

    def curve(model, coords):
        pts = ' '.join(f'{u:.2f},{v:.2f}' for u, v in coords)
        dash = f' stroke-dasharray="{DASH[model]}"' if DASH[model] else ''
        add(f'<polyline points="{pts}" fill="none" stroke="{COLORS[model]}" '
            f'stroke-linecap="round" stroke-linejoin="round" stroke-width="3.6"{dash}/>')

    def point(x, y, tip):
        add(f'<rect x="{x-3.8:.2f}" y="{y-3.8:.2f}" width="7.6" height="7.6" '
            f'fill="{INK}" stroke="{PAPER}" stroke-width="1.1"><title>{tip}</title></rect>')

    def yscale(value, bottom, top, y, h, log=True):
        if not bottom <= value <= top:
            raise ValueError(f'Value outside plot range: {value:g}')
        frac = log10(top/value)/log10(top/bottom) if log else (top-value)/(top-bottom)
        return y+h*frac

    def xticks(x, y, height):
        for w in XTICKS:
            u = x + W*(1+log10(w))/2
            rule(u, y, u, y+height)
            label(u, y+height+28, f'{w:g}', 19, SUBTLE, anchor='middle')

    label(70, 53, 'GASTRONOMICA    /    THE ART OF LASAGNE    /    PASTA MECHANICS', 18, COLORS['nine'], 700)
    label(1810, 53, 'WHOLE EGG    ·    25 °C    ·    0.02% SHEAR STRAIN', 18, SUBTLE, 700, 'end')
    rule(70, 78, 1810, 78, SUBTLE)
    label(68, 145, 'What a single relaxation time misses', 59, serif=True)
    q0, q1 = markers[min(markers)][2], markers[max(markers)][2]
    label(70, 191, f'Across a 100-fold increase in frequency, the measured ratio rises from about {q0:.2f} to {q1:.2f}. '
          'One Maxwell time forces a 100-fold rise.', 25)
    point(76, 242, 'Digitised Figure 1b')
    label(97, 250, 'Fig. 1b readings', 22, weight=700)
    for pos, name, title in ((354,'table','Table 1 fits'), (613,'original','Single time, 1.5 s half-life'),
                             (1012,'five','Five relaxation times'), (1391,'nine','Nine times, eight active')):
        curve(name, ((pos, 242), (pos+50, 242)))
        label(pos+66, 250, title, 22, COLORS[name], 700)

    for i, (lo, hi, ticks) in enumerate(YAXES):
        x = X0 + PITCH*i
        unit = 'kPa' if i < 2 else 'unitless'
        label(x, 316, PANELS[i], 32, serif=True)
        label(x+W, 316, unit, 20, SUBTLE, anchor='end')
        xval = lambda w: x+W*(1+log10(w))/2
        yval = lambda v: yscale(v, lo, hi, 345, 337)
        xticks(x, 345, 337)
        for t in ticks:
            v = yval(t)
            rule(x, v, x+W, v, SUBTLE if i==2 and t==1 else GRID)
            label(x-14, v+6, f'{t:g}', 19, SUBTLE, anchor='end')
        for name in ('original', 'five', 'nine', 'table'):
            curve(name, [(xval(w), yval(row[i])) for w, row in sorted(lines[name].items())])
        for w, row in sorted(markers.items()):
            point(xval(w), yval(row[i]), f'{w:.4g} rad/s · {row[i]:.3g} {unit}')
    label(WIDTH/2, 754, 'Angular frequency ω  (rad/s)     ·     Logarithmic axes', 21, SUBTLE, anchor='middle')
    rule(70, 789, 1810, 789)
    label(68, 844, 'Differences at the 21 plotted frequencies', 36, serif=True)
    label(1810, 843, '100 × (curve / reading − 1)    ·    Single time omitted here for scale', 20, SUBTLE, anchor='end')
    for i in range(3):
        x = X0+PITCH*i
        xval = lambda w: x+W*(1+log10(w))/2
        yval = lambda e: yscale(100*e, -12, 26, 883, 210, False)
        offset = (6 if i==2 else 3)/419.5
        a, b = yval(10**offset-1), yval(10**(-offset)-1)
        add(f'<rect x="{x}" y="{a:g}" width="{W}" height="{b-a:g}" fill="#d2dfdc"/>')
        xticks(x, 883, 210)
        for t in (-10, 0, 10, 20):
            v = yval(t/100)
            rule(x, v, x+W, v, SUBTLE if not t else GRID)
            label(x-14, v+6, f'{t:+d}%' if t else '0%', 19, SUBTLE, anchor='end')
        for name in ('five', 'nine', 'table'):
            curve(name, [(xval(w), yval(row[i])) for w, row in sorted(err[name].items())])
    label(WIDTH/2, 1164, 'Angular frequency ω  (rad/s)     ·     Linear percentage scale', 21, SUBTLE, anchor='middle')
    add('<rect x="70" y="1193" width="38" height="16" fill="#d2dfdc"/>')
    label(123, 1208, 'Reading sensitivity at equality for ±3 image pixels per modulus, opposing shifts for the ratio. This excludes experimental variation.', 20)
    rule(70, 1242, 1810, 1242)
    label(70, 1290, 'Joint RMS relative error', 29, serif=True)
    for xpos, name in zip((740, 981, 1230), MODELS):
        label(xpos, 1290, NAMES[name], 21, COLORS[name], 700, 'end')
        error = rms([v for vals in err[name].values() for v in vals[:2]])
        label(xpos, 1336, f'{error:.2f}%', 25, INK, 700, 'end')
        if pooled:
            label(xpos, 1379, f'{pooled[name]:.2f}%', 25, INK, 700, 'end')
    label(70, 1336, 'Table-based model vs figure readings', 22)
    if pooled:
        label(70, 1379, 'Marker-only refits, five held-out bands', 22)
    label(1304, 1289, '42 terms per comparison', 22, weight=700)
    label(1304, 1334, 'G′ and G″ have equal weight.', 21)
    label(1304, 1376, 'The ratio is excluded from this score.', 21)
    label(70, 1426, 'The single time keeps its original half-life with the modulus scale fitted. All curves use Table 1. The held-out refits use only Fig. 1b.', 20, SUBTLE)
    label(70, 1458, 'The fits and markers come from the same experiment. These comparisons cannot establish performance on another dough or at rolling strains.', 20, SUBTLE)
    rule(70, 1494, 1810, 1494, SUBTLE)
    label(70, 1534, 'Berkay Berk, Şelale Öncü Glaue and Sevcan Ünlütürk (2026)    ·    Food Technology and Biotechnology 64(2), 174–185    ·    doi.org/10.17113/ftb.64.02.26.9220', 19)
    label(70, 1567, 'Adapted under CC BY 4.0    ·    creativecommons.org/licenses/by/4.0/    ·    Figure 1b digitised, units converted, ratios and model comparisons added.', 19, SUBTLE)
    return '\n'.join(parts + ['</svg>', ''])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('study', type=Path)
    parser.add_argument('svg', type=Path)
    args = parser.parse_args()
    chart = draw(args.study)
    with args.svg.open('x', encoding='utf-8', newline='\n') as handle:
        handle.write(chart)
