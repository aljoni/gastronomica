"""Render the reference treatment from the two generated CSVs using Python 3."""
import csv
import sys
from pathlib import Path

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[2] / 'core/build/baking-study'
with (root / 'treatments.csv').open(encoding='utf-8') as f:
    points = [row for row in csv.DictReader(f) if row['case'] == 'reference']
with (root / 'profiles.csv').open(encoding='utf-8') as f:
    layers = list(csv.DictReader(f))

navy, sienna, teal, blue, violet = '#19334a', '#b24617', '#007563', '#165fa4', '#7b4b96'
art = [
    '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1120 750" width="1120" height="750" role="img">',
    '<title>From tray to rack · simulated 45 mm wheat dough slab</title>',
    '<desc>Forty moving cells rise and dry. At 35 minutes the sample leaves the 210 °C tray '
    'and the surface cools before the interior. Profiles show centre positions in physical millimetres.</desc>',
    '<rect width="1120" height="750" fill="#ffffff"/>',
    '<g font-family="Arial, Helvetica, sans-serif" fill="#19334a">',
]


def label(x, y, value, size=15, weight=400, color=navy, anchor='start'):
    art.append(f'<text x="{x:.2f}" y="{y:.2f}" font-size="{size}" font-weight="{weight}" '
               f'fill="{color}" text-anchor="{anchor}">{value}</text>')


def line(x, y, x2, y2, color='#dce5e9', width=1):
    art.append(f'<path d="M{x:.2f},{y:.2f} L{x2:.2f},{y2:.2f}" stroke="{color}" stroke-width="{width}" stroke-linecap="round"/>')


def graph(left, top, ymax, yticks, title, series, section):
    width, height = 445, 182
    xmax = 60 if section else 55

    def x(v):
        return left + width * v / xmax

    def y(v):
        return top + height * (1 - v / ymax)

    label(left, top - 18, title, 17, 600)
    if not section:
        art.append(f'<rect x="{x(35):.2f}" y="{top}" width="{x(55)-x(35):.2f}" height="{height}" fill="#e7f5f1"/>')
        line(x(35), y(0), x(35), y(ymax), '#7da098', 1.5)
    for tick in yticks:
        line(x(0), y(tick), x(xmax), y(tick))
        label(x(0) - 10, y(tick) + 5, str(tick), 14, anchor='end')
    ticks = range(0, 61, 10) if section else (0, 10, 20, 30, 35, 45, 55)
    for tick in ticks:
        label(x(tick), y(0) + 22, str(tick), 14, anchor='middle')
    for color, xy in series:
        for (a, b), (c, d) in zip(xy, xy[1:]):
            line(x(a), y(b), x(c), y(d), color, 2.6)
        if not section:
            for a, b in xy:
                art.append(f'<circle cx="{x(a):.2f}" cy="{y(b):.2f}" r="3.1" fill="{color}"/>')


def history(key, factor=1):
    return [(int(row['time_s']) / 60, float(row[key]) * factor) for row in points]


def profile(key, factor=1):
    return [(color, [((float(row['low_mm']) + float(row['high_mm'])) / 2, float(row[key]) * factor)
                     for row in layers if int(row['time_s']) == t * 60])
            for t, color in [(5, blue), (15, violet), (35, sienna), (55, teal)]]


label(38, 41, "A porous slab leaves the oven", 27, 700)
label(38, 70, "Core simulation    /    40 moving cells    /    210 °C oven for 35 min    /    22 °C rack for 20 min", 17)
line(38, 90, 1082, 90)
for pos, color, text in [(79, sienna, 'Upper cell'), (227, blue, 'Centre'), (617, blue, '5 min'),
                         (730, violet, '15 min'), (843, sienna, '35 min'), (956, teal, '55 min')]:
    line(pos, 118, pos + 25, 118, color, 3)
    label(pos + 34, 123, text, 15, 600)
label(356, 123, "Shading = rack", 15, color=teal)
temp = range(0, 201, 50)
moisture = range(0, 61, 15)
graph(79, 171, 200, temp, "Temperature (°C)",
      [(sienna, history('top_cell_C')), (blue, history('centre_C'))], False)
graph(617, 171, 200, temp, "Layer temperature (°C)", profile('cell_C'), True)
graph(79, 443, 60, moisture, "Water by wet mass (%)",
      [(sienna, history('top_water_fraction', 100)), (blue, history('centre_water_fraction', 100))], False)
graph(617, 443, 60, moisture, "Layer water by wet mass (%)", profile('water_fraction', 100), True)
label(301, 679, 'Elapsed time (min)', 16, 600, anchor='middle')
label(839, 679, 'Height above the lower face (mm)', 16, 600, anchor='middle')
label(38, 724, 'Lines connect samples. Centre temperature is interpolated. Centre moisture uses the nearest cell.', 15)
art.append('</g></svg>')
(root / 'profiles.svg').write_text('\n'.join(art) + '\n', encoding='utf-8')
