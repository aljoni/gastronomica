#!/usr/bin/env python3
"""Build a self-contained browser comparison from the six matched Study recordings."""
import argparse
import base64
import csv
import hashlib
import json
import math
from pathlib import Path
import struct

# name, label, display unit, source multiplier, decimals, interpretation
METRICS = {
    "Temperature": [
        ("meanC", "Mean temperature", "°C", 1, 1, "Mean across all thermal cells, weighted by current food mass."),
        ("sdC", "Temperature spread", "°C", 1, 1, "Mass-weighted population standard deviation across all cells, including through depth."),
        ("minC", "Coldest cell", "°C", 1, 1, "Lowest cell average in the food. The location can change."),
        ("maxC", "Hottest cell", "°C", 1, 1, "Highest cell average in the food. The plate itself is excluded."),
        ("contactC", "Lower face", "°C", 1, 1, "Current downward cell means, weighted by parcel mass. Includes lifted pieces."),
        ("topC", "Upper face", "°C", 1, 1, "Current upward cell means, weighted by parcel mass. Orientation changes on turnover."),
    ],
    "Structure": [
        ("coagulated", "Aggregated protein", "%", 100, 1, "Share of total protein in the aggregated state. Wet curd mass cannot be inferred from this number."),
        ("denatured", "Denatured protein", "%", 100, 1, "Share of total protein that has unfolded, including subsequent aggregates."),
        ("freeProtein", "Unaggregated protein", "%", 100, 1, "Native and unfolded protein outside aggregates. This differs from a liquid volume fraction."),
        ("gel", "Network index", "%", 100, 1, "Mass-weighted Core thermal network proxy shown on a 0–100 scale. No calibrated modulus."),
        ("largestG", "Largest group", "g", 1, 2, "Mass of the largest connected component. An isolated parcel counts as a group of one."),
        ("groups", "Groups", "groups", 1, 0, "Connected components including isolated parcels. Counts depend on the model resolution."),
        ("attachedG", "Mass in linked groups", "g", 1, 2, "Food in groups of at least two parcels. A link can join partly liquid material."),
        ("singleG", "Isolated mass", "g", 1, 2, "Food in isolated parcels. A parcel may still touch and exchange heat with its neighbours."),
        ("linksMade", "Links created", "links", 1, 0, "Cumulative junctions formed during processing. Excludes initial bonds."),
        ("broken", "Links broken", "links", 1, 0, "Cumulative tensile link failures. This count depends on parcel size and the assumed strain limit."),
        ("maillardMg", "Maillard conversion", "µg", 1000, 4, "Reducing sugar equivalent reclassified by the model. Very small amounts do not establish visible browning."),
    ],
    "Contact and movement": [
        ("contactMm2", "Plate contact", "cm²", .01, 1, "Sum of footprints with zero gap at the heat update. The effective conductance also depends on the liquid receiver."),
        ("contactMeanMm2", "Time-averaged contact", "cm²", .01, 1, "Mean zero-gap area from the start of heating up to the chosen time."),
        ("exposedMm2", "Exposed area", "cm²", .01, 1, "Upper faces plus estimated free side area. The side transfer is represented at the upper boundary."),
        ("displacementMm", "Displacement", "mm", 1, 1, "Mass-weighted distance from each material parcel’s initial position in the pan."),
        ("pathMm", "Path length", "mm", 1, 1, "Mass-weighted distance travelled, including movements that cancel in the final displacement."),
        ("turns", "Parcel turnovers", "turns", 1, 0, "Cumulative face exchanges across all pieces. The blade can turn many parcels during one stroke."),
        ("speedMmS", "Planar speed", "mm/s", 1, 2, "Mass-weighted travel per unit time over the latest thermal interval."),
    ],
    "Mass and transfer": [
        ("massG", "Food remaining", "g", 1, 2, "Mass still in the food. Excludes all liquid that has left the pieces."),
        ("waterG", "Retained water", "g", 1, 2, "Water remaining in all food cells."),
        ("moisture", "Moisture", "%", 100, 2, "Current food water divided by current food mass."),
        ("fatG", "Retained lipid", "g", 1, 3, "Total solid and molten lipid still in the food."),
        ("moltenG", "Molten lipid", "g", 1, 3, "Liquid lipid inside the food. It need not drain into the pan."),
        ("poolFatG", "Lipid in pan", "g", 1, 3, "Released lipid in the common receiver. The whole-egg fixture closes the lipid drain."),
        ("poolWaterG", "Water in pan", "g", 1, 4, "Water currently in the receiver after its own evaporation."),
        ("dripG", "Water discharged", "g", 1, 3, "Cumulative water discharged by food, including outflow outside the receiver."),
        ("evapG", "Food evaporation", "g", 1, 2, "Cumulative water evaporated directly from the food. Excludes evaporation from the pan liquid."),
        ("poolEvapG", "Pool evaporation", "g", 1, 3, "Cumulative water evaporated from the shared pan liquid."),
    ],
    "Energy and accounting": [
        ("plateJ", "Plate input", "kJ", .001, 2, "Net heat supplied by the prescribed reservoir, including heat delivered to the pan liquid."),
        ("vaporJ", "Vapour enthalpy", "kJ", .001, 2, "Cumulative net enthalpy exported by vapour from the food and receiver."),
        ("airJ", "Heat from air and surroundings", "kJ", .001, 3, "Net non-plate boundary heating of food and receiver. Negative denotes cooling."),
        ("exchangedJ", "Interparcel exchange", "kJ", .001, 3, "Sum of absolute internal heat transfers counted once per pair. Net internal exchange cancels."),
        ("residualJ", "Thermal residual", "µJ", 1e6, 5, "Signed error in thermal energy accounting for food and pan liquid. No shear work is modelled."),
        ("residualG", "Mass residual", "ng", 1e9, 5, "Signed combined mass imbalance, expressed in nanograms to reveal numerical roundoff."),
    ],
}
NAMES = [spec[0] for group in METRICS.values() for spec in group]
CELL = struct.Struct("<24f")
DOT = struct.Struct("<hhHHH8B")
TREATMENTS = ("still", "pulse", "often")


def require(condition, msg):
    if not condition:
        raise ValueError(msg)


def encoded(data):
    return base64.b64encode(data).decode("ascii")


def dots(file, rows, n):
    """Collect one-second material snapshots and reconcile their aggregate values."""
    stride = CELL.size * n
    require(file.stat().st_size == stride * len(rows), f"Unexpected size of {file}")
    packed = bytearray()
    groups = []
    tools = []
    with file.open("rb") as src:
        for frame in range(0, len(rows), 10):
            row = rows[frame]
            src.seek(frame * stride)
            points = list(CELL.iter_unpack(src.read(stride)))
            mass = sum(p[23] for p in points)
            check = f"{file.stem} t={row['t']}"
            require(abs(mass - row["massG"]) < 1e-4, "Food mass mismatch " + check)
            require(abs(sum(p[14]*p[23] for p in points)/mass - row["meanC"]) < 1e-4,
                    "Mean temperature mismatch " + check)
            membership = {}
            for p in points:
                require(all(map(math.isfinite, p)) and p[23] > 0 and p[22] in (0, 1)
                        and (p[4] == 0) == (p[22] == 1) and 0 <= p[16] < n
                        and 1 <= p[17] <= n, "Parcel mismatch " + check)
                membership.setdefault(p[16], []).append(p)
                packed.extend(DOT.pack(
                    round(p[0]*100), round(p[1]*100),
                    round(p[14]*100), round(p[6]*100), round(p[20]*100),
                    round(p[2]*20), 0 if p[22] else max(1, round(p[4]*20)),
                    round(p[7]*255), round(p[12]*255), round(p[8]*255), round(p[15]*255),
                    int(p[16]), int(p[17])))
            bins = [0., 0., 0., 0., 0.]
            require(len(membership) == row["groups"], "Group count mismatch " + check)
            for members in membership.values():
                size = len(members)
                require(all(p[17] == size for p in members), "Group size mismatch " + check)
                index = 0 if size == 1 else 1 if size <= 4 else 2 if size <= 16 else 3 if size <= 64 else 4
                bins[index] += sum(p[23] for p in members)
            require(abs(bins[0]-row["singleG"]) < 1e-4, "Singleton mass mismatch " + check)
            groups.append([round(100*b/mass, 5) for b in bins])
            tools.append([round(row[k], 6) for k in ("bx","bz","ux","uz")]
                         if row["blade"] and not row["by"] else None)
    return encoded(packed), groups, tools


def build(folder, dest):
    data = {}
    for material, stop in (("mince", 318), ("egg", 240)):
        runs = []
        for treatment in TREATMENTS:
            base = folder / (material + "-" + treatment)
            with base.with_suffix(".csv").open(newline="") as src:
                rows = [{k: float(v) for k,v in line.items()} for line in csv.DictReader(src)]
            n = int(rows[0]["count"])
            require(len(rows) == stop * 10 + 1 and n <= 255, f"Unsupported grid or duration {base}")
            require(all(r["t"] == i/10 and r["count"] == n and all(map(math.isfinite, r.values()))
                        for i, r in enumerate(rows)), f"Invalid clock or readings {base}")
            series = {k: encoded(struct.pack(f"<{len(rows)}f", *(r[k] for r in rows))) for k in NAMES}
            points, groups, tools = dots(base.with_suffix(".f32"), rows, n)
            runs.append(dict(series=series, dots=points, groups=groups, tools=tools))
            if len(runs) > 1:
                require(points[:n*DOT.size*4//3] == runs[0]["dots"][:n*DOT.size*4//3],
                        f"Initial state differs {base}")
            else:
                first = rows[0]
        data[material] = dict(runs=runs, n=n, stop=stop, pan=first["panC"],
                              mass=round(first["massG"]), depth=first["levels"], seed=first["seed"])
    payload = json.dumps(dict(samples=data, metrics=METRICS), separators=(",",":"), allow_nan=False)
    document = PAGE.replace("__DATA__", payload).encode("utf-8")
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_bytes(document)
    print(f"{dest}  {len(document):,} bytes  {hashlib.sha256(document).hexdigest()}")
    print(f"Checked 6 histories, {len(NAMES)} channels, 10 Hz. Maps and mass histograms at 1 Hz.")


PAGE = r'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Mechanical transformation · Gastronomica</title>
<style>
:root{color-scheme:dark;--ink:#fbf3e4;--sub:#a9bac5;--air:#d8e1e4;--line:#31404b;--bk:#0d1319;--ink2:#171f27;--gold:#ffbb83;--cool:#74d7eb;--a:#d9cbf8;--b:#68d7d2;--c:#ffae72}
*{box-sizing:border-box}
body{margin:0;color:var(--ink);background:var(--bk);font:15px/1.5 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;font-variant-numeric:tabular-nums}
header,main,footer{max-width:1240px;margin:auto;padding:0 34px}
h1,h2,p,figure,dl,dd{margin:0}
h1,h2,.serif{font-family:Georgia,"Times New Roman",serif;font-weight:400;line-height:1.08;letter-spacing:-.038em}
h1{font-size:clamp(43px,5.5vw,78px)}
h1 em{font-weight:400;color:#ffd1a5}
h2{font-size:clamp(25px,2.65vw,36px)}
.sub,small,footer,dt,.note{color:var(--sub)}
.cap,.stamp,.mono{font-family:ui-monospace,"SFMono-Regular",Consolas,monospace}
.cap{letter-spacing:.12em;text-transform:uppercase;font-size:11px;font-weight:600;color:var(--sub)}
header,.between,.row,.pick,.nav{display:flex;align-items:center;gap:12px;flex-wrap:wrap}
header,.between{justify-content:space-between}
.logo{font:25px Georgia,serif;display:flex;align-items:center;gap:12px;letter-spacing:-.04em}
.logo svg{color:var(--gold);width:24px}
header{padding-top:21px;padding-bottom:18px}
button,input,select{font:inherit;accent-color:var(--gold)}
button,select{background:#1d2933;color:var(--air);border:1px solid #3c4d59;border-radius:7px;padding:8px 13px;cursor:pointer;font-weight:500;font-size:14px;max-width:100%}
button:hover,select:hover{border-color:#a2b6c5;color:#fff}
button:focus-visible,input:focus-visible,select:focus-visible,canvas:focus-visible,summary:focus-visible{outline:2px solid var(--cool);outline-offset:3px}
.nav{gap:4px;padding:4px;background:#080d11;border-radius:10px}
.nav button{border:none;background:none;font-size:14px;padding:7px 16px;color:var(--sub)}
.nav button[aria-pressed=true]{color:var(--ink);background:#2d3944;box-shadow:0 1px 5px #070c1288}
.hero{border-block:1px solid var(--line);padding:26px 0;display:grid;grid-template-columns:1.18fr 1fr;align-items:center;gap:32px}
.hero p{font-size:17px;line-height:1.48;color:var(--air)}
.tag{color:var(--gold);margin-bottom:10px}
#conditions{font-size:13px;color:var(--sub);margin-top:10px}
.controls{padding:18px 0 15px;display:grid;gap:14px;grid-template-columns:auto auto 1fr auto auto;align-items:center}
#play{width:44px;height:41px;display:grid;place-items:center;color:#141416;border:0;background:var(--gold);font-size:16px}
#slider{min-width:0;width:100%;cursor:pointer}
.stamp{font-size:21px;color:var(--ink)}
#end{font-size:13px;color:var(--sub)}
#phase{color:var(--cool);font-size:13px}
#marks{display:flex;gap:8px;flex-wrap:wrap}
#marks button,#clear{background:none;border:0;font-size:13px;padding:4px 7px;color:var(--sub)}
#marks button:hover,#clear:hover{color:var(--gold)}
.section{border-top:1px solid var(--line);margin-top:16px;padding-top:23px}
.pick{gap:10px}
select{max-width:100%;padding:9px}
#field{min-width:198px}
.legend{display:flex;align-items:center;gap:9px;color:var(--sub);font-size:12px}
#ramp{border-radius:3px;width:106px;height:8px}
.trio{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));margin-top:16px;gap:14px}
.pan{border-radius:12px;background:linear-gradient(180deg,#19242d,#111a22);border:1px solid #2d3b45;padding:14px}
.pan h3,.pan p{margin:0}
.pan h3{font-size:15px;font-weight:550}
.pan h3 i,.key i{display:inline-block;background:var(--t);margin-right:.55em;width:9px;height:9px;border-radius:50%}
.t0{--t:var(--a)}.t1{--t:var(--b)}.t2{--t:var(--c)}
.t1 i{border-radius:0!important}.t2 i{border-radius:1px!important;transform:rotate(45deg)}
.pan canvas{display:block;width:100%;max-width:292px;margin:7px auto;cursor:crosshair;touch-action:manipulation}
.pan .note{font-size:12px}
.pan dl{display:grid;grid-template-columns:1fr auto;gap:4px 8px;font-size:13px;border-top:1px solid var(--line);padding-top:10px}
.pan dd{text-align:right}
.probe{color:var(--t)}
#focus{font-weight:530}
.tiny{font-size:13px;line-height:1.5;color:var(--sub)}
#clear[disabled],#trace[disabled]{display:none}
#trace{font-size:13px;padding:4px 9px;color:var(--gold)}
#help{margin-top:10px}
#choose{margin-top:25px}
#metric{min-width:240px}
#description{margin:10px 0 16px;color:var(--sub)}
#readouts{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:14px}
.key{border-top:2px solid var(--t);padding:11px 4px 0;min-width:0}
.key span{color:var(--air);font-size:13px}
.key strong{display:block;font-size:clamp(18px,2.3vw,30px);font-weight:500;letter-spacing:-.035em;line-height:1.25;color:var(--t)}
.key small{font-size:14px;margin-left:5px;color:var(--sub);font-weight:400;letter-spacing:0}
#chart{display:block;cursor:crosshair;touch-action:pan-y;width:100%;height:282px;margin-top:8px}
#chartInfo{margin-top:4px}
#bins{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:14px;margin:18px 0}
#bins figure{border:1px solid #33434e;border-radius:9px;padding:14px;background:#141e27}
#bins figcaption{margin-bottom:11px;color:var(--t);font-size:14px}
.band{display:grid;grid-template-columns:3.45em 1fr 4em;gap:.55em;align-items:center;font-size:13px;margin:6px 0;color:var(--air)}
.band span:last-child{text-align:right}
.track{height:9px;border-radius:3px;background:#24333e}
.fill{height:100%;background:var(--t);border-radius:3px}
details{border-top:1px solid var(--line);margin-top:19px}
summary{font-weight:560;font-size:16px;cursor:pointer;padding:17px 0}
.grid{overflow:auto}
table{border-collapse:collapse;width:100%;font-size:14px;white-space:nowrap}
td,th{border-bottom:1px solid var(--line);padding:7px 11px;text-align:right}
th{font-weight:500;color:var(--sub)}
td:first-child,th:first-child{text-align:left}
td button{text-align:left;padding:1px 0;border:none;background:none;color:var(--air)}
td button:hover{color:var(--gold)}
td small{margin-left:6px}
.notes{display:grid;grid-template-columns:1fr 1fr;gap:16px 36px;color:var(--air);font-size:14px}
footer{font-size:13px;margin:25px auto;padding-bottom:28px}
@media(max-width:820px){
 header,main,footer{padding-inline:18px}
 .hero{display:block;padding:19px 0}.hero p{margin-top:14px;font-size:15px}
 .trio,#readouts,#bins{gap:7px}.pan{padding:9px}.pan h3{font-size:13px}
 .pan dl{grid-template-columns:1fr;gap:0}.pan dd{text-align:left;margin-bottom:3px}
 .pan .between{gap:0;display:block}
 .band{font-size:11px;gap:5px}
}
@media(max-width:600px){
 header,main,footer{padding-inline:14px}
 header{padding-top:16px;gap:16px}.nav{width:100%}.nav button{flex:1;padding:8px 4px}
 .controls{grid-template-columns:auto 1fr auto;gap:10px}.controls #slider{grid-column:1/-1;grid-row:2}
 .controls #end{display:none}#marks{gap:0}#marks button{padding:5px}
 .pick{width:100%;justify-content:space-between}#field,#metric{min-width:0}
 .trio{gap:5px;margin-inline:-7px}.pan{padding:7px 5px}.pan canvas{margin:8px 0}.pan h3{font-size:12px}
 .pan h3 i{display:none}.pan h3{color:var(--t)}.pan dl{font-size:11px}.pan .note{font-size:10px}
 #bins,.notes{grid-template-columns:1fr}#bins figure{padding:10px}
 .key{padding:8px 0 0}.key span{font-size:11px}.key small{display:block;font-size:12px;margin:0}
 #chart{height:217px}.key i{display:none}
 .stamp{font-size:19px}
}
</style>
</head>
<body>
<header>
 <div class="logo"><svg viewBox="0 0 28 36" fill="none" aria-hidden="true"><path d="M8 2C19 8 27 16 25 25S9 38 4 27C1 20 5 16 7 14C6 20 10 21 11 17C13 11 9 6 8 2Z" stroke="currentColor" stroke-width="2.2"/><path d="M13 31C7 26 15 22 15 17C21 23 20 29 13 31Z" fill="currentColor"/></svg>Gastronomica<span class="cap">Lab</span></div>
 <nav class="nav" aria-label="Choose experiment"><button id="mince" aria-pressed="true">Minced beef</button><button id="egg" aria-pressed="false">Whole egg</button></nav>
</header>
<main>
<section class="hero">
 <div><div id="tag" class="cap tag"></div><h1 id="heading"></h1></div>
 <div><p id="intro"></p><p id="conditions"></p></div>
</section>
<section aria-label="Playback">
 <div class="controls">
 <button id="play" aria-label="Play">▶</button><output class="stamp" id="clock" for="slider"></output>
 <input type="range" id="slider" min="0" step="1" aria-label="Simulated seconds">
 <span class="mono" id="end"></span>
 <select id="rate" aria-label="Playback speed"><option>1×</option><option>4×</option><option selected>8×</option><option>16×</option></select>
 </div>
 <div class="between"><div id="marks"></div><div id="phase"></div></div>
</section>
<section class="section">
 <div class="between"><h2>Across the pan</h2><div class="pick">
 <select id="field" aria-label="Parcel field"></select><div class="legend"><span id="lo"></span><i id="ramp"></i><span id="hi"></span></div>
 </div></div>
 <div class="trio" id="maps"></div>
 <div class="between" id="help"><div class="tiny" id="focus"></div><div class="row"><button id="trace" disabled>Plot this parcel</button><button id="clear" disabled>Clear parcel</button></div></div>
 <p class="tiny" id="mapnote"></p>
</section>
<section class="section" id="choose">
 <div class="between"><h2>Through time</h2><select id="metric" aria-label="Time series"></select></div>
 <p id="description"></p>
 <div id="readouts"></div>
 <canvas id="chart" role="img" aria-label="Three thermal histories" tabindex="0"></canvas>
 <div class="between tiny" id="chartInfo"><div id="hint"></div><span>Click or drag the graph to inspect a second.</span></div>
</section>
<section class="section">
 <div class="between"><h2>Where the mass sits</h2><span class="mono" id="binTime"></span></div>
 <p class="tiny" style="margin-top:10px">Each bar gives the percentage of retained food mass in connected groups of the indicated size, measured in parcels. The first row counts isolated parcels. A linked group can contain partly liquid material.</p>
 <div id="bins"></div>
</section>
<details><summary>All measurements at <span class="mono" id="tableTime"></span></summary>
 <p class="tiny">These readings describe the whole specimen and receiver. Select a measurement to plot it above. Source readings are available in the accompanying 10 Hz CSV recordings.</p>
 <div class="grid"><table><thead><tr><th>Measure</th><th>Still</th><th>Intermittent</th><th>Frequent</th></tr></thead><tbody id="table"></tbody></table></div>
</details>
<details open><summary>How to read this experiment</summary>
<div class="notes">
<p><b>Moving material.</b> Each parcel keeps its depth layers, constituent inventory and reaction history. A prescribed 64 × 38 mm blade lifts and redirects parcels, which can turn over. Thin outlines mark the blade footprint at zero tool height. The pan radius in the mechanical model is 106 mm.</p>
<p><b>Scale matters.</b> The model represents a single layer with breakable links. It does not resolve free-surface liquid flow, full stacking or adhesion. Group sizes depend on parcel spacing and assumed link strength. A partly set layer can connect neighbouring columns before the interior sets.</p>
<p><b>Reading the maps.</b> Dots show projected centres with area-equivalent radii. The gaps between dots are schematic. Positions and temperatures are rounded to 0.01 mm and 0.01 °C. Each local fraction is rounded to the nearest 1/255 for display. Numbers beside the maps describe the plotted time. The films add illustrative surface detail, steam and sound.</p>
<p><b>Scope.</b> Both treatments with motion use the same blade motion family. Heat comes from a prescribed reservoir. Mechanical work is outside the heat ledger. The simulations have no matched experimental validation and cannot assess food safety or suitability for consumption.</p>
</div>
</details>
<noscript>Open with JavaScript enabled to read the embedded recordings. No network access is necessary.</noscript>
</main>
<footer>Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex.<br>Experimental research · Local playback · One-second maps, 10 Hz traces · All test conditions are simulated.</footer>
<script>
"use strict";
const recordings=__DATA__;
const $=id=>document.getElementById(id);
const palette=["#d9cbf8","#68d7d2","#ffae72"];
const labels=["Still","Intermittent","Frequent"], schedules=["No strokes","Every 24 s","Every 4 s"];
const series=Object.values(recordings.metrics).flat(), byKey=Object.fromEntries(series.map(x=>[x[0],x]));
const thermal=["#514896","#3a8cb8","#64cdc1","#f8d783","#ef8658","#d44f48"];
const change=["#293858","#4b6a98","#4ba5bd","#72d8c3","#f8e3a6"];
const ramps={
 mean:["Parcel mean",0,110,"°C",thermal,"Mass-weighted temperature through each parcel."],
 upper:["Upper face",0,110,"°C",thermal,"Temperature of the upward outer layer."],
 lower:["Lower face",0,110,"°C",thermal,"Temperature of the downward outer layer, including any raised parcels."],
 water:["Moisture · top",0,100,"%",["#945137","#ffb975","#a1e0d9","#4eb8da","#3572b9"],"Water mass fraction of each upward outer layer."],
 fat:["Fat · top",0,100,"%",["#763752","#bc6265","#f4a279","#ffe8b4"],"Lipid mass fraction of each upward outer layer, including molten fat."],
 protein:["Denaturation · top",0,100,"%",change,"Denatured share of protein on the upper face."],
 set:["Aggregation",0,100,"%",change,"Protein-weighted aggregated share through each parcel. It does not measure wet curd mass."],
 movement:["Displacement",0,180,"mm",["#354868","#716fa5","#bca4d4","#fbce98"],"Straight-line distance from the initial position. Colours saturate at 180 mm."],
 gap:["Gap to pan",0,8,"mm",["#42516a","#6885c0","#6ed9db","#eae6bd"],"Vertical clearance of each parcel above the plate."],
 contact:["Contact",0,1,"",["#7385a1","#ffc088"],"Direct support means zero gap. Elevated parcels may still receive heat."],
 cluster:["Group size",1,187,"parcels",["#534277","#5f87b2","#61b7b1","#b6d486","#fdd383"],"Number of parcels sharing one connected component. Colours use a logarithmic scale."]
};
function binary(encoded){const chars=atob(encoded), u=new Uint8Array(chars.length);for(let i=0;i<chars.length;i++)u[i]=chars.charCodeAt(i);return new DataView(u.buffer)}
for(const sample of Object.values(recordings.samples))for(const run of sample.runs){
 run.dots=binary(run.dots);
 for(const name in run.series)run.series[name]=binary(run.series[name]);
}
let choice,sample,at=0,selected=-1,playing=null,extent,field,meas,plotData;
function bindParcel(){
 const spec=ramps[field],opt=$("parcelOption");
 opt.disabled=selected<0;
 $("trace").disabled=$("clear").disabled=selected<0;
 opt.textContent=selected<0?"Select a parcel on a map":"Parcel "+(selected+1)+" · "+spec[0];
 if(selected<0){
    if(meas==="parcel")$("metric").value=choice==="egg"?"coagulated":"largestG";
    return
 }
 byKey.parcel=["parcel",opt.textContent,field==="contact"?"0 / 1":spec[3],1,["contact","cluster"].includes(field)?0:1,
     "Parcel "+(selected+1)+" · "+spec[5]+(field==="contact"?" 1 denotes direct support.":"")+" Individual histories use one-second samples."];
}
function fmt(x,n){return (Math.abs(x)<.5*10**(-n)?0:x).toFixed(n).replace("-","−")}
function read(i,name,t){return name==="parcel"?dot(i,t/10,selected)[field]:sample.runs[i].series[name].getFloat32(t*4,true)*byKey[name][3]}
function mm(t){return String(Math.floor(t/60)).padStart(2,"0")+":"+String(t%60).padStart(2,"0")}
function dot(i,t,id){
 const b=sample.runs[i].dots, n=(t*sample.n+id)*18;
 const x=b.getInt16(n,true)/100,z=b.getInt16(n+2,true)/100;
 const u=j=>b.getUint8(n+j),raw=id*18;
 return {x,z,r:u(10)/20,mean:b.getUint16(n+4,true)/100,upper:b.getUint16(n+6,true)/100,lower:b.getUint16(n+8,true)/100,
   gap:u(11)/20,water:u(12)*100/255,fat:u(13)*100/255,protein:u(14)*100/255,set:u(15)*100/255,
   movement:Math.hypot(x-b.getInt16(raw,true)/100,z-b.getInt16(raw+2,true)/100),contact:u(11)===0?1:0,group:u(16),cluster:u(17)};
}
function canvas(el,w,h){
 const scale=Math.min(3,Math.max(1.5,window.devicePixelRatio||1));
 el.width=Math.round(w*scale);el.height=Math.round(h*scale);
 const ctx=el.getContext("2d");ctx.scale(el.width/w,el.height/h);return ctx;
}
function colour(f) {
 const v=ramps[field],clamped=Math.min(1,Math.max(0,field==="cluster"?Math.log(f)/Math.log(sample.n):(f-v[1])/(v[2]-v[1])));
 const c=v[4],p=clamped*(c.length-1),l=Math.floor(p),r=Math.min(c.length-1,l+1),a=p-l;
 const rgb=(i,j)=>parseInt(c[i].slice(2*j+1,2*j+3),16);
 return "rgb("+[0,1,2].map(j=>Math.round(rgb(l,j)*(1-a)+rgb(r,j)*a)).join(",")+")";
}
function circle(ctx,x,z,r){ctx.beginPath();ctx.arc(x,z,r,0,Math.PI*2)}
function pointValue(p){
 const v=p[field];if(field==="contact")return v?"Supported":"Lifted";
 return fmt(v,field==="cluster"?0:1)+" "+ramps[field][3]
}
function paint(i){
 const el=$("map"+i),g=canvas(el,Math.max(230,el.clientWidth),Math.max(230,el.clientWidth));
 g.translate(el.width/2/g.getTransform().a,el.height/2/g.getTransform().d);
 const k=Math.max(230,el.clientWidth)/226;
 g.scale(k,k);g.fillStyle="#0b1117";g.strokeStyle="#50616d";g.lineWidth=1.25;
 circle(g,0,0,106);g.fill();g.stroke();g.strokeStyle="#35434f";g.lineWidth=.65;
 for(let d of [35,70,101]){circle(g,0,0,d);g.stroke()}
 g.fillStyle="#6f828e";for(let j=0;j<36;j++){g.fillRect(-.35,107.5,.7,j%9?2:4);g.rotate(Math.PI/18)}
 const mark=selected<0?null:dot(i,at,selected);
 for(let id=0;id<sample.n;id++){
  const p=dot(i,at,id);
  circle(g,p.x,p.z,p.r*.98);g.fillStyle=colour(p[field]);g.fill();
  if(mark&&field==="cluster"&&mark.group===p.group){g.strokeStyle="#fff";g.lineWidth=.65;g.stroke()}
 }
 const tool=sample.runs[i].tools[at];
 if(tool){
  g.save();g.translate(tool[0],tool[1]);g.rotate(Math.atan2(tool[3],tool[2]));
  g.fillStyle="#fdf6d824";g.fillRect(-38,-32,38,64);
  g.strokeStyle="#17222c";g.lineWidth=2.4;g.strokeRect(-38,-32,38,64);
  g.strokeStyle="#fff9e6";g.lineWidth=1.3;g.strokeRect(-38,-32,38,64);
  g.beginPath();g.moveTo(-12,-4);g.lineTo(-7,0);g.lineTo(-12,4);g.stroke();g.restore();
 }
 if(mark){
  g.beginPath();for(let t=Math.max(0,at-24);t<=at;t++){
   const q=dot(i,t,selected);g.lineTo(q.x,q.z)
  }g.lineJoin="round";g.strokeStyle="#111c27";g.lineWidth=2.9;g.stroke();g.strokeStyle="#fff";g.lineWidth=1.3;g.stroke();
  circle(g,mark.x,mark.z,mark.r+1.2);g.lineWidth=2.8;g.strokeStyle="#111c27";g.stroke();g.lineWidth=1.3;g.strokeStyle="#fff";g.stroke()
 }
 $("label"+i).textContent=mark?"Parcel "+(selected+1):"Plate contact";
 $("probe"+i).textContent=mark?pointValue(mark):fmt(read(i,"contactMm2",at*10),1)+" cm²";
 $("agg"+i).textContent=fmt(read(i,choice==="egg"?"coagulated":"largestG",at*10),1)+(choice==="egg"?"%":" g");
 el.setAttribute("aria-label",labels[i]+" · "+ramps[field][0]+" at "+at+" seconds. Use arrow keys to track a parcel.");
}

function graph(){
 const metric=byKey[meas],el=$("chart"),w=el.clientWidth,h=el.clientHeight,g=canvas(el,w,h);
 g.font='12px -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif';
 const {lo,hi,step}=extent, digits=Math.max(0,-Math.floor(Math.log10(step)));
 const tick=x=>fmt(x,digits);
 const a=Math.max(g.measureText(tick(lo)).width,g.measureText(tick(hi)).width)+14,b=w-22,c=16,d=h-31;
 const x=t=>a+(b-a)*t/sample.stop,y=m=>d-(d-c)*(m-lo)/(hi-lo);
 const line=(x1,y1,x2,y2)=>{g.beginPath();g.moveTo(x1,y1);g.lineTo(x2,y2);g.stroke()};
 el.dataset.left=a;el.dataset.right=b;
 if(choice==="egg"){
  g.fillStyle="#ffb0730e";g.fillRect(x(120),c,b-x(120),d-c);
  g.fillStyle="#e4bc9b";g.textAlign="center";g.fillText(w>480?"Exploratory extension":"Extended",x(180),11);
  g.strokeStyle="#ad7c51";g.setLineDash([4,5]);line(x(120),c,x(120),d);g.setLineDash([])
 }
 g.strokeStyle="#31404d";g.fillStyle="#a9bac5";g.textAlign="right";
 for(let j=0;j<=Math.round((hi-lo)/step);j++){
  const v=lo+step*j;line(a,y(v),b,y(v));g.fillText(tick(v),a-10,y(v)+4)
 }
 g.textAlign="center";const spacing=w>560?60:120;
 for(let j=0;j<sample.stop-spacing*.45;j+=spacing){
  g.fillText(j+" s",x(j),h-8)
 }g.fillText(sample.stop+" s",b,h-8);
 for(let i=0;i<3;i++){
  g.beginPath();
  const values=plotData[i],stride=meas==="parcel"?1:10;
  for(let j=0;j<values.length;j++){
   if(meas==="parcel"&&j&&["contact","cluster"].includes(field))g.lineTo(x(j),y(values[j-1]));
   g.lineTo(x(j/stride),y(values[j]));
  }
  g.strokeStyle=palette[i];g.lineWidth=1.9;g.lineJoin="round";g.stroke();
 }
 g.strokeStyle="#e9eee9aa";g.lineWidth=1;line(x(at),c,x(at),d);
 for(let i=0;i<3;i++){
  const tx=x(at),ty=y(read(i,meas,at*10));
  g.save();g.translate(tx,ty);g.fillStyle=palette[i];g.lineWidth=1.4;g.strokeStyle="#0d1319";
  if(i===0)circle(g,0,0,5.4);else{if(i===2)g.rotate(Math.PI/4);g.beginPath();const s=i===1?8:5;g.rect(-s/2,-s/2,s,s)}
  g.fill();g.stroke();g.restore();
  $("reading"+i).textContent=fmt(read(i,meas,at*10),metric[4]);
  $("unit"+i).textContent=metric[2];
 }
 el.setAttribute("aria-label",metric[1]+" in "+metric[2]+" for three runs. Use arrow keys to change time.");
 $("hint").textContent=sample.n+" parcels · "+sample.depth+" layers each · "+(meas==="parcel"?"1 Hz":"10 Hz")+" trace";
}
function updateMeasure(){
 meas=$("metric").value;$("description").textContent=byKey[meas][5];
 let low=Infinity,high=-Infinity;
 plotData=[[],[],[]];
 for(let i=0;i<3;i++)for(let t=0;t<=sample.stop*10;t+=(meas==="parcel"?10:1)){
  const v=read(i,meas,t);plotData[i].push(v);
  low=Math.min(low,v);high=Math.max(high,v)
 }
 // A zero baseline for fractions and counts. Keep mass and small losses legible.
 if(["groups","broken","turns","linksMade","coagulated","denatured","freeProtein","gel"].includes(meas))low=0;
 if(meas==="parcel"&&field==="contact"){low=0;high=1}
 if(high-low<1e-6){low=Math.min(0,low);high=Math.max(1,high)}
 if(meas==="parcel"&&field==="cluster"&&high-low<4)high=low+4
 const raw=(high-low)/4.8,mag=10**Math.floor(Math.log10(raw)),step=[1,2,3,4,5,6,8,10].find(u=>u*mag>=raw)*mag;
 extent={lo:Math.floor(low/step)*step,hi:Math.ceil(high/step)*step,step};
 graph();
}
function updateField(){
 field=$("field").value;bindParcel();if(meas==="parcel")updateMeasure();
 const m=ramps[field];
 $("lo").textContent=field==="contact"?"Lifted":m[1];
 $("hi").textContent=field==="contact"?"Supported":m[2]+" "+m[3];
 $("ramp").style.background=field==="contact"?"linear-gradient(90deg,#7385a1 50%,#ffc088 50%)":"linear-gradient(90deg,"+m[4].join(",")+")";
 $("mapnote").textContent=m[5]+" Dots are schematic. The blade outline shows a stroke at plate level.";
 for(let i=0;i<3;i++)paint(i);
}
function refresh(){
 $("clock").textContent=mm(at);$("slider").value=at;$("slider").setAttribute("aria-valuetext",at+" seconds");
 $("tableTime").textContent=$("binTime").textContent=mm(at);
 $("phase").textContent=(choice==="egg"&&at>120?"Exploratory · ":at===0?"Initial · ":at<4?"Before sweep · ":at===(choice==="egg"?120:318)?"Primary endpoint · ":"") +at+" simulated s";
 $("focus").textContent=selected<0?"Select a parcel to follow the same material in all three runs.":"Tracking parcel "+(selected+1)+" of "+sample.n+" · white line shows up to 24 s of positions.";
 for(let i=0;i<3;i++){
   paint(i);
   sample.runs[i].groups[at].forEach((v,j)=>{
    $("bar"+i+j).style.width=v+"%";$("pc"+i+j).textContent=fmt(v,1)+"%"
   });
 }
 graph();
 if($("details").open)refreshTable()
}
function refreshTable(){
 for(const [key,_,unit,factor,dec] of series)for(let i=0;i<3;i++)
  $(key+i).textContent=fmt(read(i,key,at*10),dec);
}
function stop(){
 if(playing!==null)clearInterval(playing);playing=null;
 $("play").textContent="▶";$("play").setAttribute("aria-label","Play");
}
function seek(t,manual=true){
 if(manual)stop();
 at=Math.max(0,Math.min(Math.round(t),sample.stop));refresh()
}
function toggle(){
 if(playing!==null)return stop();
 if(at>=sample.stop)seek(0);
 $("play").textContent="Ⅱ";$("play").setAttribute("aria-label","Pause");
 playing=setInterval(()=>{seek(at+1,false);if(at===sample.stop)stop()},1000/parseInt($("rate").value))
}
function load(food){
 stop();selected=-1;choice=food;sample=recordings.samples[food];
 const egg=food==="egg";at=egg?120:53;
 $("slider").max=sample.stop;$("end").textContent=mm(sample.stop);
 $("mince").setAttribute("aria-pressed",!egg);$("egg").setAttribute("aria-pressed",egg);
 $("tag").textContent=egg?"02   /   Coagulation and shear":"01   /   Fragmentation and contact";
 $("heading").innerHTML=egg?"The art of <em>scrambling</em>":"Breaking <em>apart</em>";
 $("intro").textContent=egg?"Does frequent stirring change how the egg sets? Compare aggregation at the planned 120 s endpoint, then follow the exploratory extension to 240 s.":"What changes when a blade breaks the same starting mass into smaller groups? Select a parcel to compare its thermal history across three pans.";
 $("conditions").textContent=sample.mass+" g · 8 °C start · "+sample.pan+" °C plate · 22 °C ambient · Seed "+sample.seed;
 $("marks").innerHTML=[[0,"Start"],[5,"First sweep"],[53,"Mid-stroke"],[120,egg?"Primary · 120 s":"120 s"],[sample.stop,egg?"Extended · 240 s":"Final · 318 s"]].map(([time,label])=>'<button data-time="'+time+'">'+label+'</button>').join("");
 document.querySelectorAll("[data-time]").forEach(el=>el.onclick=()=>seek(Number(el.dataset.time)));
 for(let i=0;i<3;i++)$("cap"+i).textContent=egg?"Aggregated":"Largest group";
 ramps.cluster[2]=sample.n;
 $("field").value=egg?"set":"upper";$("metric").value=egg?"coagulated":"largestG";
 meas=$("metric").value;updateField();updateMeasure();refresh()
}
function picked(id){
 selected=id;bindParcel();
 if(meas==="parcel")updateMeasure();
 refresh()
}
function mapClick(i,e){
 const box=e.currentTarget.getBoundingClientRect(),x=((e.clientX-box.left)/box.width-.5)*226,z=((e.clientY-box.top)/box.height-.5)*226;
 let best=Infinity,hit=-1;
 for(let id=0;id<sample.n;id++){
  const p=dot(i,at,id),d=Math.hypot(p.x-x,p.z-z);
  if(d<best&&d<p.r+2){best=d;hit=id}
 }picked(hit)
}
function stepKeys(e,parcel){
 if(e.key==="Escape"){picked(-1);return}
 const delta={ArrowRight:1,ArrowDown:1,ArrowLeft:-1,ArrowUp:-1}[e.key];
 if(!delta)return;e.preventDefault();
 if(parcel){picked(selected<0?0:(selected+delta+sample.n)%sample.n)}
 else seek(at+delta)
}
function selectTime(e){
 const el=$("chart"), box=el.getBoundingClientRect();
 seek(sample.stop*(e.clientX-box.left-Number(el.dataset.left))/(Number(el.dataset.right)-Number(el.dataset.left)))
}
function init(){
 $("maps").innerHTML=labels.map((s,i)=>'<figure class="pan t'+i+'"><div class="between"><h3><i></i>'+s+'</h3><span class="note">'+schedules[i]+'</span></div><canvas role="img" tabindex="0" id="map'+i+'"></canvas><dl><dt id="cap'+i+'"></dt><dd id="agg'+i+'"></dd><dt id="label'+i+'"></dt><dd id="probe'+i+'" class="probe"></dd></dl></figure>').join("");
 $("readouts").innerHTML=labels.map((s,i)=>'<div class="key t'+i+'"><span><i></i>'+s+'</span><strong><b id="reading'+i+'"></b><small id="unit'+i+'"></small></strong></div>').join("");
 $("bins").innerHTML=labels.map((s,i)=>'<figure class="t'+i+'"><figcaption>'+s+'</figcaption>'+["1","2–4","5–16","17–64","65+"].map((bucket,j)=>'<div class="band"><span>'+bucket+'</span><div class="track"><div class="fill" id="bar'+i+j+'"></div></div><span id="pc'+i+j+'"></span></div>').join("")+'</figure>').join("");
 $("field").innerHTML=Object.entries(ramps).map(([k,v])=>'<option value="'+k+'">'+v[0]+'</option>').join("");
 $("metric").innerHTML='<option id="parcelOption" value="parcel" disabled>Select a parcel on a map</option>'+Object.entries(recordings.metrics).map(([section,entries])=>'<optgroup label="'+section+'">'+entries.map(([k,label])=>'<option value="'+k+'">'+label+'</option>').join("")+'</optgroup>').join("");
 $("table").innerHTML=series.map(([key,name,unit])=>'<tr><td><button data-measure="'+key+'">'+name+'</button><small>'+unit+'</small></td>'+labels.map((_,i)=>'<td id="'+key+i+'"></td>').join("")+'</tr>').join("");
 const details=$("table").closest("details");details.id="details";details.ontoggle=refreshTable;
 document.querySelectorAll("[data-measure]").forEach(b=>b.onclick=()=>{$("metric").value=b.dataset.measure;updateMeasure();$("choose").scrollIntoView()});
 for(let i=0;i<3;i++){
   $("map"+i).onclick=e=>mapClick(i,e);
   $("map"+i).onkeydown=e=>stepKeys(e,true);
 }
 $("mince").onclick=()=>load("mince");$("egg").onclick=()=>load("egg");
 $("field").onchange=updateField;$("metric").onchange=updateMeasure;
 $("slider").oninput=e=>seek(Number(e.target.value));
 $("play").onclick=toggle;
 $("rate").onchange=()=>{if(playing!==null){stop();toggle()}};
 $("clear").onclick=()=>picked(-1);
 $("trace").onclick=()=>{$("metric").value="parcel";updateMeasure();$("choose").scrollIntoView()};
 $("chart").onpointerdown=e=>{$("chart").setPointerCapture(e.pointerId);selectTime(e)};
 $("chart").onpointermove=e=>{if($("chart").hasPointerCapture(e.pointerId))selectTime(e)};
 $("chart").onkeydown=e=>stepKeys(e,false);
 document.addEventListener("visibilitychange",()=>{if(document.hidden)stop()});
 window.addEventListener("resize",refresh);
 load("mince");
}
init();
</script>
</body></html>
'''

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("states", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    build(args.states, args.output)
