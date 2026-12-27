#!/usr/bin/env python3
"""Build the offline Fire and Ice field viewer with Python 3.10+ and no packages."""
from pathlib import Path
import argparse
import base64
import csv
import json
import math
import struct


# Retain all scalar histories at 1 Hz. Field views sample SIX second intervals,
# with explicit extra frames around interventions and scalar extrema.
KEYS = ("midC faceAC faceBC iceG iceShare latentJ linkJ heatJ HJ "
        "evapG condG dripG lipidG massG waterG depthMm denatured brownA brownB maillardMg").split()
CELL = struct.Struct("<20f")
PACK = struct.Struct("<hBBBBH")
NX, NZ, END = 32, 40, 780


def load(path):
    with path.open(newline="") as file:
        rows = [{k: float(v) for k, v in row.items()} for row in csv.DictReader(file)]
    assert len(rows) == END + 1
    for t, r in enumerate(rows):
        assert all(map(math.isfinite, r.values()))
        assert (r['t'],r['on'],r['turned']) == (t, int(t < 480), int(t >= 240))
        assert (r['panC'],r['xCells'],r['zCells'],r['lateral']) == (220,NX,NZ,1)
    return rows


def framepack(path, fields, times, uniform):
    names = fields.read_text().strip().split(',')
    assert len(names) == 20
    idx = {s:names.index(s) for s in ['temperatureC','iceShare','moisture','denatured','browning','endFraction','depthMm']}
    step = CELL.size * NZ
    assert path.stat().st_size == (END + 1) * NX * step
    data = bytearray()
    with path.open('rb') as file:
        for t in times:
            file.seek(t * NX * step)
            frame = file.read(NX * step)
            if uniform:
                assert frame == frame[:step] * NX
                frame = frame[:step]
            for s in CELL.iter_unpack(frame):
                z = s[idx['endFraction']] * s[idx['depthMm']]
                v = [s[idx[k]] for k in ('iceShare','moisture','denatured','browning')]
                assert 0 < z < 29 and all(0 <= u <= 1 for u in v) and v[3] <= .05
                assert -20 <= s[idx['temperatureC']] <= 160
                data.extend(PACK.pack(round(s[idx['temperatureC']] * 10),
                                      *(round(x * 255) for x in v[:3]),
                                      round(v[3]*5100),round(z*1000)))
    assert len(data) == (1 if uniform else NX) * NZ * len(times) * PACK.size
    return base64.b64encode(data).decode('ascii')


def build(folder, dest):
    cold, warm = (load(folder / (run+'.csv')) for run in ('split','control'))
    for i, row in enumerate(warm):
        for k in KEYS:
            assert abs(row['L_'+k]-row['R_'+k]) < 1e-8
    assert [warm[0]['R_midC'],cold[0]['L_midC'],cold[0]['R_midC']] == [4,4,-18]
    def series(r,p,key):
        return [float(format(row[p+key],'.8g')) for row in r]
    data = {k:[series(warm,'L_',k),series(cold,'L_',k),series(cold,'R_',k)] for k in KEYS}
    side_peak, transient = max((r['L_iceG'], t) for t, r in enumerate(cold))
    gaps = [max((abs(r['L_'+k]-r['R_'+k]),t) for t,r in enumerate(cold)
                 if r['L_iceG']+r['R_iceG'] >= 1) for k in ('brownA','brownB')]
    assert side_peak > 0 and cold[-1]['R_iceG'] > 1 and cold[-1]['R_midC'] > 0 and max(gaps)[0] < .10
    times = sorted(set(range(0, END+1, 6)) | {239,241,479,481,transient,gaps[0][1],gaps[1][1]})
    frames = [framepack(folder/(run+'.f32'),folder/'fields.txt',times,run=='control')
              for run in ('control','split')]
    script_data = json.dumps(dict(t=times,values=data,frames=frames,gaps=gaps,peak=transient),
                             allow_nan=False,separators=(',',':'))
    doc = TEMPLATE.replace('__DATA__',script_data)
    dest.parent.mkdir(parents=True,exist_ok=True)
    dest.write_text(doc,encoding='utf-8')
    print(dest,len(doc.encode()),'bytes,',len(times),'time cuts,',len(KEYS),'readouts × 3 ×',len(cold),'seconds including t=0')


TEMPLATE = r'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Fire and Ice · Gastronomica</title>
<style>
:root{color-scheme:dark;--bg:#0d1217;--wash:#151e26;--sub:#a5b4c2;--white:#f6f0e5;--line:#33404a;--ice:#7cd8f2;--ember:#ffad79;--content:1200px}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--white);font:15px/1.55 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;font-variant-numeric:tabular-nums}
main,footer,header{max-width:var(--content);padding:0 32px;margin:auto}
header{padding-top:29px}
h1,h2,p{margin:0}
h1,h2,.huge{font-family:Georgia,"Times New Roman",serif;font-weight:400;line-height:1.08}
h1{font-size:clamp(50px,7vw,90px);letter-spacing:-.06em}
h1 em{font-size:.72em;letter-spacing:-.03em;font-weight:400}
h2{font-size:clamp(26px,3.5vw,34px);letter-spacing:-.025em}
.mono,.cap,.tick,.clock{font-family:"SFMono-Regular",Consolas,"Liberation Mono",monospace}
.cap{letter-spacing:.13em;text-transform:uppercase;font-size:11px;font-weight:600}
.edge{border-top:1px solid var(--line)}
.bar,.between,.row{display:flex;justify-content:space-between;align-items:center;gap:14px;flex-wrap:wrap}
.bar{padding:0 0 21px;border-bottom:1px solid var(--line)}
.warm{color:var(--ember)}.cold{color:var(--ice)}
small,.sub,footer,.cap{color:var(--sub)}
.intro{display:grid;grid-template-columns:1fr 1.14fr;gap:30px;align-items:center;padding:34px 0 32px}
.intro p{font-size:clamp(16px,1.7vw,19px);line-height:1.5;max-width:50ch;color:#d7e1e8}
.deck{border-top:1px solid var(--line);border-bottom:1px solid var(--line);padding:14px 0;color:#becbd5;font-size:14px;margin-bottom:28px}
.deck b{font-weight:600;color:var(--white)}
figure{margin:0;min-width:0}
section{margin:24px 0 40px}
button,select{font:inherit;color:inherit;border-radius:6px;border:1px solid #42515e;background:#19242d;padding:8px 13px;cursor:pointer;font-size:14px}
button:hover,select:hover{background:#2a3944}
button[aria-pressed=true]{background:#e1f7ff;color:#10181b;border-color:#e1f7ff}
button:focus-visible,canvas:focus-visible,select:focus-visible,input:focus-visible,summary:focus-visible,svg:focus-visible{outline:3px solid #ffc483;outline-offset:3px}
.toolbar{background:var(--wash);padding:15px 20px 14px;border-radius:10px;border:1px solid var(--line)}
.clock{font-size:23px;font-weight:600}
.playback,.actions{display:flex;align-items:center;gap:9px;flex-wrap:wrap}
#play{background:var(--white);color:var(--bg);min-width:76px}
#time{display:block;width:100%;height:21px;margin:9px 0 1px;accent-color:var(--ice);cursor:pointer}
#phase{font-size:14px}
#events{position:relative;height:20px;color:var(--sub);font-size:11px}
#events span{position:absolute;transform:translateX(-50%)}
#events span:first-child{left:0;transform:none}#events span:last-child{right:0;transform:none}
#events span:nth-child(2){left:30.77%}#events span:nth-child(3){left:61.54%}
.section-title{padding:3px 0 20px}
.section-title .cap{display:block;margin-bottom:7px;color:var(--ice)}
.pair{display:grid;grid-template-columns:1fr 1fr;gap:25px}
figcaption{font-size:16px;margin:0 0 7px}
figcaption span{font-size:13px}
canvas{display:block;width:100%;aspect-ratio:130 / 30;background:#090f14;cursor:crosshair}
.panel{position:relative;box-shadow:0 0 0 1px var(--line)}
.pan{box-shadow:0 2px 0 var(--ember),0 0 0 1px var(--line)}
.over{display:flex;justify-content:space-between;color:var(--sub);font-size:12px;padding:8px 0}
.scale{width:min(100%,590px);margin:15px auto 12px}
#gradient{height:9px;border-radius:2px}
#ticks{display:flex;justify-content:space-between;position:relative;height:21px;font-size:12px;color:#dce7ef}
#ticks span{position:absolute;bottom:0;transform:translateX(-50%)}
#ticks span:first-child{transform:none}#ticks span:last-child{transform:translateX(-100%)}
#scaleTitle{text-align:center;color:#cedbe4;font-size:13px;padding-bottom:6px}
.probe{margin-top:17px;display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:7px 15px;border:1px solid var(--line);border-radius:8px;padding:12px 15px;background:#121920}
.probe .mono{font-size:13px} .probe span{color:var(--sub);font-size:13px}
.probe strong{font-weight:500}
.hint{font-size:13px;color:var(--sub);margin:10px 0 0;max-width:114ch}
.axis{height:306px;width:100%;display:block;cursor:crosshair;touch-action:pan-y;overflow:visible}
.axis text{font-size:12px;fill:#b5c1cb}
.plotvalues{display:grid;grid-template-columns:repeat(3,1fr);gap:12px;padding:14px 0 18px}
.item{border-left:1px solid var(--line);padding-left:18px}
.item:first-child{border:0;padding-left:0}
.item label{display:block;color:#c2cfd9;font-size:14px}
.v{font-size:clamp(19px,2.5vw,31px);margin-top:3px;line-height:1.2}
.v small{font-size:.62em;color:inherit}
.legend{display:inline-block;margin-right:8px;vertical-align:middle;width:27px;border-top:2px solid var(--white)}
.legend.control{border-top-style:dashed}.legend.left{border-color:var(--ember)}.legend.right{border-top:3px dotted var(--ice)}
#measure{font-size:16px;background-color:#20303b;max-width:100%}
#meaning{margin:11px 0;color:#becdd9;max-width:95ch;font-size:14px}
.links{display:flex;gap:7px;flex-wrap:wrap}
.links button{font-size:13px;padding:7px 11px}
#head{padding-top:26px}
.cards{display:grid;grid-template-columns:1fr 1fr 1fr;margin:18px 0;gap:30px}
.cards article{border-top:1px solid var(--line);padding:17px 0 0}
.cards p{font-size:14px;color:#c4ced6;line-height:1.6}
.huge{font-size:37px;margin:0 0 9px;letter-spacing:-.04em}
.cards button{margin-top:13px}
details{margin:18px 0 26px}
summary{font-size:16px;padding:12px 0;cursor:pointer}
.tablewrap{overflow:auto}
table{width:100%;border-collapse:collapse;font-size:14px}
th,td{border-bottom:1px solid var(--line);text-align:right;padding:9px 8px;white-space:nowrap;font-weight:400}
thead th{color:var(--sub)} th:first-child{text-align:left}
footer{padding-bottom:40px;font-size:13px}
footer p{margin-top:12px}footer strong{color:var(--white)}
@media(max-width:810px){
  main,header,footer{padding-left:20px;padding-right:20px}
  .intro{grid-template-columns:1fr;gap:12px;padding:22px 0}.intro p{max-width:65ch}
  .deck{font-size:13px;gap:7px 16px;justify-content:flex-start}
  .toolbar{padding:12px}.actions{gap:6px}.actions button{font-size:12px;padding:7px 10px}
  .probe{justify-content:flex-start}.item label{font-size:12px}.item{padding-left:10px}
  .cards{grid-template-columns:1fr;gap:19px}
  .huge{font-size:31px}
}
@media(max-width:670px){
  .pair{grid-template-columns:1fr;gap:14px}
  .bar{padding-bottom:12px}.bar .cap{font-size:10px}
  .legend{display:block;margin-bottom:6px}
  .clock{font-size:20px}#phase{font-size:12px}
  .section-title{gap:11px}.section-title .cap{font-size:10px}
  .plotvalues{gap:6px}
  .v{font-size:18px}
  .axis{height:250px}
  .axis text{font-size:11px}
  .cap{letter-spacing:.085em}
  #events{font-size:10px}
}
@media(max-width:400px){main,header,footer{padding-left:13px;padding-right:13px}.v{font-size:16px}.deck{gap:5px 12px}#phase{flex-basis:100%}}
@media print{html{print-color-adjust:exact;-webkit-print-color-adjust:exact}body{background:#10161c}.toolbar button,.links,.cards button{display:none}section,article,.toolbar,.plotvalues{break-inside:avoid}}
</style>
</head>
<body>
<header>
<div class="bar"><div class="cap"><span class="warm">GASTRONOMICA</span> &nbsp; / &nbsp; Research</div><div class="cap">Virtual experiment &nbsp;·&nbsp; 01</div></div>
<div class="intro"><h1><span class="warm">Fire</span> <em>and</em> <span class="cold">Ice</span></h1>
<p>Same steak, same pan, two starting conditions. After five minutes of rest the colder half’s mean mid-depth temperature rose above zero. Pockets of ice remained.</p></div>
<div class="deck between"><span><b>296.8 g</b> per specimen</span><span><b>28 mm</b> initial thickness</span><span><b>220 °C</b> prescribed pan</span><span><b>4 min</b> per face</span><span><b>5 min</b> off heat</span></div>
</header>
<main>
<noscript>This offline viewer requires JavaScript. The original histories are also available as CSV.</noscript>
<div class="toolbar">
<div class="between">
<div class="playback"><button id="play" aria-label="Play or pause the recorded sections">Play</button><output id="clock" class="clock"></output><span id="phase"></span></div>
<div class="actions"><button data-time="0">Start</button><button data-time="239">Before turn</button><button data-time="240">Turn</button><button data-time="480">Lift</button><button data-time="780">End</button></div>
</div>
<input type="range" min="0" max="780" step="1" value="240" id="time" aria-label="Recorded section time">
<div id="events" class="mono"><span>00:00</span><span>04:00</span><span>08:00</span><span>13:00</span></div>
</div>
<section aria-label="Field comparison">
<div class="section-title between"><div><span class="cap">01 / Recorded fields</span><h2>Through the centre</h2></div>
<select id="field" aria-label="Section property"><option>Temperature</option><option>Frozen water</option><option>Moisture</option><option>Protein denaturation</option><option>Browning index</option></select></div>
<div class="pair">
<figure><figcaption class="between"><b>Control</b><span>Both halves at 4 °C initially</span></figcaption>
<div class="panel"><canvas id="m0" tabindex="0" aria-label="Control field. Use arrow keys to move matched cell probe."></canvas></div>
<div class="over"><span>0 mm</span><span class="down"></span><span>130 mm</span></div></figure>
<figure><figcaption class="between"><b>Split start</b><span><span class="warm">4 °C left</span> &nbsp; / &nbsp; <span class="cold">−18 °C right</span></span></figcaption>
<div class="panel"><canvas id="m1" tabindex="0" aria-label="Split field. Use arrow keys to move matched cell probe."></canvas></div>
<div class="over"><span>0 mm</span><span class="down"></span><span>130 mm</span></div></figure>
</div>
<div class="scale"><div id="scaleTitle"></div><div id="gradient"></div><div id="ticks" class="mono"></div></div>
<div class="probe"><div><span>Material cell</span> <b class="mono" id="position"></b></div><div><span>Control</span> <strong id="read0"></strong></div><div><span>Split</span> <strong id="read1" class="cold"></strong></div></div>
<p class="hint">Point at either section, tap a cell or use the arrow keys. The probe follows the same column and layer counted from face A. Depth is measured from the current lower face. Sections preserve the simulated 130 mm width and changing thickness. The amber line marks prescribed contact.</p>
</section>
<section class="edge" aria-label="Time histories">
<div class="section-title between" id="head"><div><span class="cap">02 / One-second histories</span><h2>Half by half</h2></div><select id="measure" aria-label="Comparison quantity"></select></div>
<div class="links"><button data-key="midC">Mid-depth</button><button data-key="iceG">Ice</button><button data-key="linkJ">Lateral heat</button><button data-key="latentJ">Thaw energy</button><button data-key="brownA">Browning A</button><button data-key="brownB">Browning B</button></div>
<div class="plotvalues">
<div class="item"><label><span class="legend control"></span>Control half</label><div class="v" id="v0"></div></div>
<div class="item"><label><span class="legend left"></span>Split · left</label><div class="v warm" id="v1"></div></div>
<div class="item"><label><span class="legend right"></span>Split · right</label><div class="v cold" id="v2"></div></div>
</div>
<svg xmlns="http://www.w3.org/2000/svg" class="axis" tabindex="0" id="plot" aria-label="History. Drag a trace or press left and right arrow keys to change section time."></svg>
<p id="meaning"></p>
<p class="hint">Drag along the plot to move both sections. The crosshair snaps to recorded sections every six seconds and additional instants around turning and removal. Lines retain every second. The horizontal axis is simulated time in minutes and seconds. Each trace describes one half. The control halves coincide.</p>
</section>
<section>
<span class="cap">03 / Findings</span><h2 style="margin-top:7px">What changed?</h2>
<div class="cards">
<article><div class="huge cold" id="freezes"></div><p>Ice formed even on the initially chilled side, next to the dividing plane. This is its peak ice mass. Heat flowed towards the frozen side.</p><button id="seeFreeze">Inspect the ice</button></article>
<article><div class="huge warm" id="gap"></div><p id="contrast"></p><button id="seeGap">Inspect browning</button></article>
<article><div class="huge cold" id="final"></div><p id="remainder"></p><button id="seeFinal">Inspect the endpoint</button></article>
</div>
<details open>
<summary>Endpoints by half at <span id="stamp"></span></summary>
<div class="tablewrap"><table><thead><tr><th>Readout</th><th>Control half</th><th>Split · left</th><th>Split · right</th></tr></thead><tbody id="numbers"></tbody></table></div>
</details>
</section>
<footer class="edge" style="padding-left:0;padding-right:0">
<p><strong>Research model · no food safety assessment.</strong> The temperature step is an idealised input. No liquid nitrogen exposure was simulated. The model omits crystal damage, bending and changes in contact area. It resolves lateral heat conduction, through-depth transport and local thickness changes at a fixed footprint. Rendering and numerical checks cannot establish predictive accuracy.</p>
<p><strong>Reading the data.</strong> Each time records the end of the preceding interval, with orientation for the next interval. At 04:00 face B has just moved to the pan. At 08:00 both faces have just left it. The pan coefficient is 310 W/(m² K). Air is 25 °C above the pan and 22 °C during rest. The surface readouts are means of the outermost layer cells. Mid-depth readings interpolate through each column, then average across that half.</p>
<p><strong>Data provenance.</strong> Gastronomica Core 0.7.0 with an isolated experimental freezing and lateral transport extension. The histories derive from the control and split CSV recordings. Colour maps sample the binary fields directly on a 32 × 40 mesh. For compact display, cell temperatures are rounded to 0.1 °C, fractions to 1/255, browning to 1/5100 and depths to 0.001 mm. The black and white ring marks the probe. The viewer reads embedded data offline.</p>
<p>Conceived and directed by Alex Nicholson. Research, software and production with substantial AI assistance from OpenAI Codex and ChatGPT.</p>
</footer>
</main>
<script>
const D=__DATA__;
"use strict";
const $=id=>document.getElementById(id), all=s=>Array.from(document.querySelectorAll(s));
const T=D.t, END=T[T.length-1], d=D.values, fmtTime=t=>[Math.floor(t/60),t%60].map(n=>String(n).padStart(2,'0')).join(':');
const mapped=D.frames.map(b=>new DataView(Uint8Array.from(atob(b),s=>s.charCodeAt(0)).buffer));
const metadata={
midC:['Mid-depth temperature','°C',1,2,'Mean across the half at half of each column’s current thickness. A positive mean can coexist with frozen cells.'],
faceAC:['Face A temperature','°C',1,1,'Temperature of the first layer of cells on material face A. This face starts on the pan and faces up from 04:00.'],
faceBC:['Face B temperature','°C',1,1,'Temperature of the outermost cells on material face B. This face touches the pan only during the second four minutes.'],
iceG:['Ice mass','g',1,2,'Remaining ice included in the total water. A small amount forms on the left near the cold interface.'],
iceShare:['Frozen share of water','%',100,2,'Total ice divided by the total water still in that half, including ice.'],
latentJ:['Net fusion term','kJ',.001,3,'Initial ice minus present ice, multiplied by 333.6 kJ/kg. A negative value indicates net freezing. This term is already included in enthalpy.'],
linkJ:['Lateral heat received','kJ',.001,3,'Cumulative energy received from the opposite half. Heat leaving one half enters the other. These transfers sum to zero.'],
heatJ:['Boundary heat','kJ',.001,2,'Cumulative sensible heat entering through both horizontal faces, excluding energy carried by moving mass. The two halves see the same prescribed pan with different heat fluxes.'],
HJ:['Stored enthalpy','kJ',.001,2,'Total sensible and latent energy relative to unfrozen constituents at 0 °C. External losses carry their own enthalpy.'],
evapG:['Water evaporated','g',1,3,'Cumulative mass of vapour leaving each half, including vented steam. Condensation is tracked separately.'],
condG:['Water condensed','mg',1000,2,'Cumulative water entering from air. The model closes this path below 0 °C at the start of a substep.'],
dripG:['Liquid water drained','g',1,3,'Cumulative aqueous outlet mass. Drainage can continue during rest.'],
lipidG:['Lipid drained','mg',1000,2,'Cumulative lipid that leaves the tissue. Melted fat inside the sample is excluded.'],
massG:['Remaining mass','g',1,2,'Remaining mass per half. Both halves initially weigh 148.4 g.'],
waterG:['Total water remaining','g',1,2,'Combined mass of frozen and unfrozen water per half.'],
depthMm:['Thickness','mm',1,2,'Mean column thickness. Water-volume changes enter the thickness law with a factor of 0.5. The footprint stays fixed.'],
denatured:['Protein denatured','%',100,2,'Protein-mass-weighted denatured fraction relative to all protein. The model assigns 90% of this beef protein to the susceptible pool.'],
brownA:['Face A browning','index',1,4,'Outer cell mean for the face heated first. This concentration-dependent proxy can fall during redistribution. The scale is dimensionless and does not measure colour or taste.'],
brownB:['Face B browning','index',1,4,'Outer cell mean for the face heated second. The proxy uses converted sugar masses relative to current local mass. It is not a measured optical response.'],
maillardMg:['Maillard conversion','mg',1,3,'Sugar-equivalent mass assigned to the Maillard pool throughout each half. This differs from the concentration-based outer-layer index.']
};
for (const [k,v] of Object.entries(metadata)) $('measure').add(new Option(v[0]+' · '+v[1],k));
const palettes=[
 ['Temperature · °C',[-20,-1.7,20,60,100,160],['#314796','#64cbdc','#d5f2df','#ffd27f','#ec763b','#ae2540'],[-20,0,20,60,100,160]],
 ['Ice · % of water',[0,.10,.35,.6,.8,1],['#212832','#28507b','#448bcc','#6ed5ee','#d2ffff','#ffffff'],[0,.25,.5,.75,1]],
 ['Water · % of wet mass',[0,.3,.55,.65,.8,1],['#362e46','#615074','#437da8','#6bc3c8','#c4f2e3','#fffadc'],[0,.25,.5,.75,1]],
 ['Denatured · % of protein',[0,.25,.5,.75,1],['#212937','#80395a','#bd5954','#fca65c','#fff2bd'],[0,.25,.5,.75,1]],
 ['Browning index · detail from 0 to 0.05',[0,.01,.02,.03,.04,.05],['#252c36','#6e3452','#af4e55','#f08451','#ffc16b','#fff2b1'],[0,.01,.02,.03,.04,.05]]
];
const C=['#f6f0e5','#ffad79','#7cd8f2'];
let key='midC', ix=T.indexOf(240), field=0, probeX=20, probeZ=19, timer, chart;
const stamp=()=>T[ix], near=t=>T.reduce((i,s,j)=>Math.abs(t-s)<Math.abs(t-T[i])?j:i,0);
function fmt(n,m){return (Math.abs(n)<0.5*Math.pow(10,-m)?0:n).toFixed(m).replace('-','−')}
function val(k,i,t){const m=metadata[k];return fmt(d[k][i][t]*m[2],m[3])}
const rgb=s=>s.slice(1).match(/../g).map(v=>parseInt(v,16));
function colour(raw){
 const [,ticks,colors]=palettes[field];
 let j=1;while(j<ticks.length-1 && ticks[j]<raw)j++;
 const u=Math.max(0,Math.min(1,(raw-ticks[j-1])/(ticks[j]-ticks[j-1])));
 const a=rgb(colors[j-1]),b=rgb(colors[j]);
 return 'rgb('+a.map((v,i)=>Math.round(v+(b[i]-v)*u)).join(',')+')'
}
function scale(){
 const [label,a,c,ticks]=palettes[field], pos=v=>100*(v-a[0])/(a[a.length-1]-a[0])+'%';
 $('scaleTitle').textContent=label;
 $('gradient').style.background='linear-gradient(90deg,'+a.map((v,i)=>c[i]+' '+pos(v)).join(',')+')';
 $('ticks').innerHTML=ticks.map(v=>'<span style="left:'+pos(v)+'">'+(field===0?fmt(v,0):field===4?fmt(v,2):fmt(100*v,0))+'</span>').join('')
}
function cell(b,x,z){
 const a=mapped[b], o=((ix*(b?32:1)+(b?x:0))*40+z)*8;
 let n=field===0?a.getInt16(o,true)/10:a.getUint8(o+field+1)/(field===4?5100:255);
 return [n,z===0?0:a.getUint16(o-2,true)/1000,a.getUint16(o+6,true)/1000];
}
function probeVal(v){
 return field===0?fmt(v,1)+' °C':field===4?fmt(v,4):fmt(100*v,1)+'%';
}
function map(b){
 let el=$('m'+b),w=el.clientWidth,h=el.clientHeight,ratio=Math.max(1,window.devicePixelRatio||1);
 if(!w||!h)return;
 el.width=Math.round(w*ratio);el.height=Math.round(h*ratio);
 const c=el.getContext('2d'), Y=z=>el.height-Math.round(el.height*z/30), X=x=>Math.round(el.width*x/32);
 const t=stamp(),turn=t>=240; let cx,cy;
 for(let x=0;x<32;x++){
  let thick=cell(b,x,39)[2];
  for(let z=0;z<40;z++){
   const [v,start,end]=cell(b,x,z);
   const base=turn?thick-end:start,top=turn?thick-start:end;
   c.fillStyle=colour(v);c.fillRect(X(x),Y(top),X(x+1)-X(x),Y(base)-Y(top));
   if(x===probeX&&z===probeZ){
    cx=X(x+.5);cy=Y((base+top)/2);
    $('read'+b).textContent=probeVal(v)+' · '+fmt((base+top)/2,2)+' mm';
   }
  }
 }
 c.save();c.scale(ratio,ratio);c.setLineDash([3,4]);c.strokeStyle='#101920a8';c.lineWidth=1;c.beginPath();c.moveTo(w/2,0);c.lineTo(w/2,h);c.stroke();c.restore();
 c.beginPath();c.arc(cx,cy,5*ratio,0,7);c.lineWidth=4*ratio;c.strokeStyle='#091117';c.stroke();
 c.lineWidth=2*ratio;c.strokeStyle='#ffffff';c.stroke();
 el.parentElement.classList.toggle('pan',t<480);
}
function sections(){
 map(0);map(1);
 $('position').textContent=(probeX+1)+' / '+(probeZ+1);
 all('.down').forEach(e=>e.textContent=stamp()<240?'A on pan':stamp()<480?'B on pan':'B down · off heat')
}
for(let b=0;b<2;b++){
 const el=$('m'+b);
 function probe(e){
   const box=el.getBoundingClientRect(), x=Math.floor((e.clientX-box.left)/box.width*32);
   const depth=(box.bottom-e.clientY)/box.height*30;
   if(x<0||x>=32||depth<0||depth>cell(b,x,39)[2])return;
   const z0=stamp()>=240?cell(b,x,39)[2]-depth:depth;
   let z=0;while(z<39&&cell(b,x,z)[2]<z0)z++;
   if(probeX!==x||probeZ!==z){probeX=x;probeZ=z;sections()}
 }
 el.addEventListener('pointermove',probe);el.addEventListener('pointerdown',probe);
 el.onkeydown=e=>{
   const move={ArrowLeft:[-1,0],ArrowRight:[1,0],ArrowUp:[0,1],ArrowDown:[0,-1]}[e.key];
   if(move){e.preventDefault();probeX=Math.min(31,Math.max(0,probeX+move[0]));probeZ=Math.min(39,Math.max(0,probeZ+move[1]*(stamp()<240?1:-1)));sections()}
 }
}
function makePlot(){
 const svg=$('plot'),w=svg.clientWidth,h=svg.clientHeight;
 let rows=d[key].map(r=>r.map(v=>v*metadata[key][2]));
 let lo=Math.min(...rows.flat()),hi=Math.max(...rows.flat());
 if(key!=='depthMm')lo=Math.min(0,lo);
 const raw=(hi-lo)/5||1,mag=10**Math.floor(Math.log10(raw));
 const dy=mag*[1,2,2.5,5,10].find(j=>j*mag>=raw);
 lo=Math.floor(lo/dy)*dy;hi=Math.ceil(hi/dy)*dy;
 if(hi<=lo)hi=lo+dy;
 const a=50,b=w-14,g=32,f=h-30;
 const X=t=>a+(b-a)*t/END,Y=v=>f-(f-g)*(v-lo)/(hi-lo);
 chart={X,Y,w,a,b,rows};
 svg.setAttribute('viewBox','0 0 '+w+' '+h);
 const txt=(x,y,s,anchor='middle')=>'<text x="'+x+'" y="'+y+'" text-anchor="'+anchor+'">'+s+'</text>';
 const line=(x,y,x1,y1,c,dash='')=>'<line x1="'+x+'" y1="'+y+'" x2="'+x1+'" y2="'+y1+'" stroke="'+c+'" stroke-dasharray="'+dash+'"/>';
 let html='<rect x="'+X(480)+'" y="'+g+'" width="'+(X(780)-X(480))+'" height="'+(f-g)+'" fill="#15232e"/>';
 for(let j=0;j<=Math.round((hi-lo)/dy);j++){
  let v=lo+dy*j,places=[0,1,2,3,4,5].find(p=>Math.abs(dy*10**p-Math.round(dy*10**p))<1e-7);
  html+=line(a,Y(v),b,Y(v),Math.abs(v)<1e-8?'#627888':'#35424c')+txt(a-8,Y(v)+4,fmt(v,places),'end')
 }
 [[120,'Face A'],[360,'Face B'],[630,'Rest']].forEach(([t,s])=>{html+=txt(X(t),18,w>430&&t!==630?s+' down':s)});
 for(const t of (w<500?[0,240,480,780]:[0,120,240,360,480,600,780])){
  html+=txt(X(t),h-7,fmtTime(t),t===780?'end':t===0?'start':'middle');
  if(t===240||t===480)html+=line(X(t),g,X(t),f,'#8ba0ae','4 4')
 }
 for(let i of [1,2,0]){
  let path=rows[i].map((v,t)=>(t?'L':'M')+X(t).toFixed(2)+','+Y(v).toFixed(2)).join('');
  html+='<path d="'+path+'" fill="none" stroke="'+C[i]+'" stroke-linecap="round" stroke-width="'+[1.7,2.5,2.4][i]+'" stroke-dasharray="'+['6 6','none','1 4'][i]+'"/>'
 }
 svg.innerHTML=html+'<g id="cursor"></g>';
 $('meaning').textContent=metadata[key][4];
 all('[data-key]').forEach(e=>e.setAttribute('aria-pressed',String(e.dataset.key===key)))
}
function draw(){
 let t=stamp(),x=chart.X(t);
 $('time').value=t;$('time').setAttribute('aria-valuetext',fmtTime(t));
 $('clock').textContent=fmtTime(t);$('stamp').textContent=fmtTime(t);
 $('phase').textContent=t<240?'Face A down':t<480?'Face B down':'Rest · off heat';
 all('[data-time]').forEach(e=>e.setAttribute('aria-pressed',String(+e.dataset.time===t)));
 let cursor='<line x1="'+x+'" x2="'+x+'" y1="27" y2="'+($('plot').clientHeight-27)+'" stroke="#f8ecdb" stroke-opacity=".64"/>';
 for(let i of [1,2,0]){
  $('v'+i).innerHTML=val(key,i,t)+' <small>'+metadata[key][1]+'</small>';
  cursor+='<circle cx="'+x+'" cy="'+chart.Y(chart.rows[i][t])+'" r="4.4" stroke="#101921" stroke-width="1.5" fill="'+C[i]+'"/>'
 }
 $('cursor').innerHTML=cursor;
 $('numbers').innerHTML=Object.keys(metadata).map(k=>'<tr><th scope="row">'+metadata[k][0]+' · '+metadata[k][1]+'</th>'+[0,1,2].map(i=>'<td>'+val(k,i,t)+'</td>').join('')+'</tr>').join('');
 sections();
}
function stop(){clearInterval(timer);timer=null;$('play').textContent='Play'}
function moveTo(t){stop();ix=near(t);draw()}
function change(k){key=k;$('measure').value=k;makePlot();draw()}
function inspect(t,k,f,x,z){
 field=f;probeX=x;probeZ=z;$('field').selectedIndex=f;
 scale();moveTo(t);change(k);
 document.querySelector('.toolbar').scrollIntoView({block:'start'})
}
$('play').onclick=()=>{
 if(timer){stop();return}
 if(ix===T.length-1){ix=0;draw()}
 $('play').textContent='Pause';timer=setInterval(()=>{ix++;draw();if(ix===T.length-1)stop()},150)
};
$('field').onchange=e=>{field=e.target.selectedIndex;scale();sections()};
$('measure').onchange=e=>change(e.target.value);
all('[data-time]').forEach(b=>b.onclick=()=>moveTo(+b.dataset.time));
all('[data-key]').forEach(b=>b.onclick=()=>change(b.dataset.key));
$('time').oninput=e=>moveTo(+e.target.value);
function advance(e){
 if(e.key!=='ArrowRight'&&e.key!=='ArrowLeft')return;
 e.preventDefault();moveTo(T[Math.min(T.length-1,Math.max(0,ix+(e.key==='ArrowRight'?1:-1)))])
}
$('time').onkeydown=advance;$('plot').onkeydown=advance;
function seek(e){
 let f=(e.clientX-$('plot').getBoundingClientRect().left-chart.a)/(chart.b-chart.a);
 moveTo(Math.round(END*Math.min(1,Math.max(0,f))))
}
$('plot').onpointerdown=e=>{$('plot').setPointerCapture(e.pointerId);seek(e)};
$('plot').onpointermove=e=>{if($('plot').hasPointerCapture(e.pointerId))seek(e)};
window.addEventListener('resize',()=>{makePlot();draw()});
$('freezes').textContent=fmt(d.iceG[1][D.peak],2)+' g';
const face=D.gaps[0][0]>=D.gaps[1][0]?'A':'B',diff=D.gaps[face==='A'?0:1];
$('gap').textContent=fmt(diff[0],4);
$('contrast').textContent='Largest absolute left–right browning gap on either face while at least 1 g of ice remained. Face '+face+' at '+fmtTime(diff[1])+' stayed below the prespecified 0.10 index threshold.';
$('final').textContent=fmt(d.iceG[2][END],2)+' g';
$('remainder').textContent='Ice remained in the right half at '+fmtTime(END)+', even though its mean mid-depth temperature had reached '+fmt(d.midC[2][END],2)+' °C. A mean can hide cold regions.';
$('seeFreeze').onclick=()=>inspect(D.peak,'iceG',1,15,29);
$('seeGap').onclick=()=>inspect(diff[1],'brown'+face,4,22,face==='A'?0:39);
$('seeFinal').onclick=()=>inspect(END,'midC',1,29,19);
scale();makePlot();draw();
</script>
</body></html>'''

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output",type=Path)
    parser.add_argument("--states",type=Path,default=Path(__file__).resolve().parent/'film/states')
    args=parser.parse_args()
    build(args.states,args.output)
