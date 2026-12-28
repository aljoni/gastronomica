"""Package the validated Lipids V view record as an offline HTML workspace."""
import argparse
import base64
import hashlib
import json
import math
from pathlib import Path
import zlib


CASES = {'fast', 'slow', 'oilsealed', 'cap', 'blocked', 'watersealed'}
FIELDS = 'T alpha pressure Wr Wm Lr Lm Wtag Ltag Wout Lout'.split()
SUMMARY = ('centre plate air water lipid Wtag Ltag Wwest Lwest Weast Least '
           'Wwtag Lwtag Wetag Letag pWest pEast wellWest wellEast').split()
SHAPE = [12, 8, 8]
SECONDS = range(0, 10801, 300)


def require(condition, context):
    if not condition:
        raise ValueError('Invalid Lipids V record at ' + context)


def finite(values):
    return all(type(v) in (int, float) and math.isfinite(v) for v in values)


def validate(study):
    require(study['shape'] == SHAPE and study['pitch_mm'] == 10, 'grid geometry')
    require(study['fields'] == FIELDS, 'field order')
    cases = study['cases']
    require(len(cases) == len(CASES) and {c['id'] for c in cases} == CASES, 'cases')
    for case in cases:
        name = case['id']
        require(isinstance(case['title'], str) and case['title'].strip(), name + ' title')
        require([f['s'] for f in case['frames']] == list(SECONDS), name + ' times')
        previous = None
        for frame in case['frames']:
            where = name + ' at ' + str(frame['s']) + ' s'
            s, grid = frame['summary'], frame['grid']
            require(set(s) == set(SUMMARY) and finite(s.values()), where + ' summary')
            require(min(s[k] for k in SUMMARY[3:] if not k.startswith('p')) >= 0,
                    where + ' inventory')
            for phase, fluid in [('W', 'water'), ('L', 'lipid')]:
                west, east = s[phase + 'west'], s[phase + 'east']
                wt, et = s[phase + 'wtag'], s[phase + 'etag']
                require(abs(west + east - s[fluid]) <= 1e-4 and
                        abs(wt + et - s[phase + 'tag']) <= 1e-4 and
                        wt <= west + 1e-4 and et <= east + 1e-4, where + ' ' + fluid)
            require(len(grid) == math.prod(SHAPE), where + ' cell count')
            for i, row in enumerate(grid):
                require(len(row) == len(FIELDS) and finite(row) and
                        0 <= row[1] <= 1 and min(row[3:9]) >= 0 and
                        (previous is None or previous['grid'][i][1] <= row[1]) and
                        row[7] <= row[3] + row[4] + 1e-4 and
                        row[8] <= row[5] + row[6] + 1e-4 and
                        (frame['s'] or row[-2:] == [0, 0]), where + ' cell ' + str(i))
            centre = math.fsum(grid[x + 12 * (y + 8 * z)][0] for z in (3, 4)
                               for y in (3, 4) for x in (5, 6)) / 8
            require(abs(centre - s['centre']) <= 1e-4, where + ' centre temperature')
            mass = (math.fsum(sum(row[3:7]) for row in grid) / 1000 +
                    s['wellWest'] + s['wellEast'] + s['water'] + s['lipid'])
            if previous is None:
                initial_mass = mass
            require(abs(mass - initial_mass) <= 1e-4, where + ' combined liquid mass')
            previous = frame


def build(study, target):
    raw = (study / 'view.json').read_bytes()
    validate(json.loads(raw))
    page = PAGE.replace('@@SHA256@@', hashlib.sha256(raw).hexdigest())
    payload = base64.b64encode(zlib.compress(raw, level=6)).decode('ascii')
    with target.open('x', encoding='utf-8') as stream:
        stream.write(page.replace('@@RECORD@@', payload))


PAGE = r'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'none'">
<title>Water &amp; lipid · Gastronomica / Lipids V</title>
<style>
:root {
  --ink:#102f2b; --muted:#526963; --teal:#00695c; --rust:#ac461b;
  --paper:#f4f2e9; --panel:#fffef8; --line:#d1d9ce; --mint:#e3eee5; --gold:#f9d28b;
}
* { box-sizing:border-box }
body {
  margin:0; color:var(--ink); background:var(--paper);
  font:14px/1.4 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;
  font-variant-numeric:tabular-nums;
}
main,header,#loading,noscript { width:min(1376px,96%); margin:auto }
header { padding:22px 0 15px }
main { padding-bottom:44px }
h1,h2,p,figure { margin:0 }
h1 { font:bold clamp(30px,3.35vw,48px)/1.1 Georgia,serif; letter-spacing:-.04em; margin-top:5px }
h2 { font:normal 24px/1.2 Georgia,serif; letter-spacing:-.02em }
aside { max-width:350px; padding:5px 0 }
.kicker { letter-spacing:.16em; text-transform:uppercase; color:var(--teal); font-size:11px; font-weight:750 }
aside .kicker { color:var(--rust); margin-bottom:3px }
small,aside,.note,figcaption,label { font-size:13px; color:var(--muted) }
.row,.spread,.controls,label { display:flex; align-items:center; gap:9px; flex-wrap:wrap }
.spread { justify-content:space-between }
.controls { gap:6px }
button,select,input { cursor:pointer; max-width:100%; min-width:0; font:inherit; accent-color:var(--teal) }
button,select {
  border-radius:6px; border:1px solid #afc0b6; color:var(--ink); padding:6px 10px;
  background:var(--panel); min-height:34px; font-size:13px; font-weight:590;
}
button:hover,select:hover { border-color:var(--teal); background:var(--mint) }
button:disabled { cursor:default; opacity:.52 }
:focus-visible { outline:3px solid #d17738; outline-offset:2px }
label { gap:6px; flex-wrap:nowrap }
input[type=range] { margin:0; width:85px; flex:auto }
input[type=checkbox] { margin:0; width:15px; height:15px }
.transport {
  border-radius:10px; padding:11px 14px; background:#103932; color:white; gap:14px;
  display:grid; grid-template-columns:auto auto 1fr auto; align-items:center;
}
.transport button,.transport select { background:#19473f; color:white; border-color:#63857b; padding:6px 9px }
.transport button { display:grid; place-items:center }
.transport button:hover,.transport select:hover { background:#22645a }
.transport svg { width:15px; height:15px; fill:currentColor }
#play { color:var(--ink); background:var(--gold); border-color:var(--gold); width:66px }
#clock { font:600 20px ui-monospace,monospace; display:block; color:var(--gold) }
#time { width:100%; accent-color:var(--gold) }
.transport small { color:#d4e2da; font-size:12px; display:block }
.scale { display:flex; justify-content:space-between; color:#d4e2da; font-size:11.5px; position:relative }
.scale span { position:absolute; left:83.333%; transform:translateX(-50%) }
#sample { min-width:126px }
#sample b { font-weight:600 }
.options { padding:12px 0 9px; gap:10px 18px }
#field { font-size:14px }
#ramp { width:96px; height:10px; border-radius:2px; display:inline-block }
#legend { font-size:12px }
#legend span { font-weight:600 }
.axes { gap:16px; margin-bottom:10px }
.axes label { flex:1; min-width:104px }
.axes label b { width:18px; color:var(--ink); font-size:14px }
.axes label.active { color:var(--teal); font-weight:750 }
#coord { font:12.5px ui-monospace,monospace; color:var(--muted) }
.two { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:14px }
article,section,details { background:var(--panel); border:1px solid var(--line); border-radius:10px; padding:14px 16px; min-width:0 }
article { border-top:3px solid var(--hue) }
#A { --hue:var(--teal) }
#B { --hue:var(--rust) }
section,details { margin-top:14px }
.case { flex-wrap:nowrap }
.badge { flex:none; width:29px; height:29px; background:var(--hue); color:white; font-weight:720; border-radius:50%; display:grid; place-items:center }
.case select { flex:auto; min-width:0; font-size:14px }
.caseNote { display:block; margin:7px 0 0 }
.stats { display:grid; grid-template-columns:repeat(3,1fr); margin-top:10px; gap:12px }
.stats div { border-top:1px solid var(--line); padding-top:7px }
.stats small { display:block }
.stats strong,.reading strong { font:normal clamp(19px,1.8vw,26px)/1.24 Georgia,serif; letter-spacing:-.02em }
.stats span,.reading span { font-size:13px }
.views { display:grid; grid-template-columns:1.12fr 1fr; gap:9px; margin:6px 0 10px }
figure { min-width:0 }
canvas { display:block; width:100% }
.view { cursor:grab; touch-action:none }
.view.drag { cursor:grabbing }
.slice,.trace { cursor:crosshair }
figcaption { text-align:center; font-size:12px }
.reading { border-top:1px solid var(--line); padding-top:7px; color:var(--hue); gap:4px }
.reading b { font-size:14px }
.info { line-height:1.6; font-size:13px; margin-top:3px }
.info span { white-space:nowrap }
#meaning { margin:9px 4px 0; font-size:13px; color:var(--muted) }
.charts { margin:12px 0 8px }
.charts>div { min-width:0 }
.charts .row { column-gap:16px; row-gap:4px; font-size:13px }
.trace { margin:6px 0 }
.a { color:var(--teal) }
.b { color:var(--rust) }
.scroll { overflow:auto }
table { border-collapse:collapse; width:100%; font-size:13px; margin:10px 0 8px; white-space:nowrap }
td,th { text-align:right; padding:6px 8px; border-bottom:1px solid var(--line) }
td:first-child,th:first-child { text-align:left }
th { color:var(--muted); font-weight:600 }
td:first-child { font-weight:600 }
.subtotal { background:#edf2e9 }
summary { cursor:pointer; color:var(--teal); font-weight:650 }
details p { margin:10px 0; max-width:95ch }
#hash { overflow-wrap:anywhere; font-size:12px }
[hidden] { display:none!important }
@media(max-width:1050px){
  .transport { gap:10px; padding:10px }
  .transport button { padding:6px }
  article,section,details { padding:12px }
  .two,.stats { gap:9px }
  .views { grid-template-columns:1fr 1fr; gap:4px }
  #coord { display:none }
  .stats small,.info { font-size:12px }
}
@media(max-width:860px){
  .transport { grid-template-columns:auto 1fr auto }
  .scrub { grid-column:1/-1; grid-row:2 }
  #clock { text-align:center }
  .two { grid-template-columns:1fr }
  header { padding-top:16px }
  aside { max-width:none; padding:0 }
  aside .kicker { display:inline; margin-right:7px }
  .views { grid-template-columns:1.12fr 1fr }
  .axes { gap:9px }
  .stats small,.info { font-size:13px }
}
@media(max-width:590px){
  main,header { width:94% }
  .transport { grid-template-columns:auto auto; justify-content:space-between }
  .transport .controls { grid-column:1/-1; justify-content:space-between }
  #sample { text-align:right }
  #sample small,#sample b { display:inline }
  .scale span { left:auto; right:17%; transform:none }
  .axes label { min-width:76px }
  .views { grid-template-columns:1fr 1fr }
  .stats small,figcaption { font-size:11.5px }
  .stats strong,.reading strong { font-size:18px }
  .stats span,.reading span { font-size:12px }
  .info { font-size:12px }
  .options { gap:8px }
  label { max-width:100% }
  #ramp { width:74px }
  .controls { gap:4px }
  .case select { font-size:13px }
}
</style>
</head>
<body>
<header class="spread">
  <div>
    <div class="kicker row"><svg width="25" height="22" viewBox="0 0 26 22" aria-hidden="true"><path fill="#00695c" d="M0 6l13-5 13 5-13 5z"/><path stroke="#ac461b" stroke-width="2" fill="none" d="M1 10l12 5 12-5M1 15l12 5 12-5"/></svg> Gastronomica　/　Lipids V</div>
    <h1>Where do <i>water</i> and <i>lipid</i> go?</h1>
  </div>
  <aside><div class="kicker">Private numerical study</div>Compare two recorded histories on the same fixed grid. These conditional predictions lack physical validation.</aside>
</header>
<noscript>This offline workspace needs JavaScript.</noscript>
<p id="loading" role="status">Reading the embedded study…</p>
<main hidden id="app">
  <div class="transport">
    <div class="controls">
      <button id="rewind" title="Rewind to start" aria-label="Rewind to start"><svg viewBox="0 0 16 16"><path d="M1 2h2v12H1zM15 2L5 8l10 6z"/></svg></button>
      <button id="prev" title="Previous sample" aria-label="Previous sample"><svg viewBox="0 0 16 16"><path d="M0 8l7-6v12zm8 0l7-6v12z"/></svg></button>
      <button id="play">Play</button>
      <button id="next" title="Next sample" aria-label="Next sample"><svg viewBox="0 0 16 16"><path d="M16 8L9 2v12zM8 8L1 2v12z"/></svg></button>
      <button id="end" title="Last sample" aria-label="Last sample"><svg viewBox="0 0 16 16"><path d="M13 2h2v12h-2zM1 2l10 6-10 6z"/></svg></button>
      <select id="speed" aria-label="Playback speed">
        <option value="1">1×</option><option value="12">12×</option><option value="60">60×</option>
        <option value="300" selected>300×</option><option value="600">600×</option><option value="1200">1200×</option>
      </select>
    </div>
    <output id="clock" aria-label="Playback clock"></output>
    <div class="scrub">
      <input id="time" type="range" min="0" step="1" max="36" aria-label="Displayed sample">
      <div class="scale">0 min<span>150 · hold</span><div>180 min</div></div>
    </div>
    <div id="sample"><small>Displayed sample</small> <b id="stamp"></b></div>
  </div>
  <div class="spread options">
    <label>Field <select id="field"></select></label>
    <div class="row" id="legend"><span id="lo"></span><i id="ramp"></i><span id="hi"></span>
      <select aria-label="Shared colour scale" id="limits"><option value="pair">All times</option><option value="now">This sample</option></select>
    </div>
    <div class="row">
      <label>Plane <select id="axis"><option value="0">X · YZ</option><option value="1" selected>Y · XZ</option><option value="2">Z · XY</option></select></label>
      <label><input type="checkbox" checked id="cut">Cut</label>
      <label><input type="checkbox" checked id="mesh">Grid</label>
      <button id="reset">Reset view</button>
      <button id="swap">Swap A/B</button>
    </div>
  </div>
  <div class="row axes" id="probe">
    <label>X <input id="x" type="range" min="0" max="11" aria-label="Cell X"><b></b></label>
    <label>Y <input id="y" type="range" min="0" max="7" aria-label="Cell Y"><b></b></label>
    <label>Z <input id="z" type="range" min="0" max="7" aria-label="Cell Z"><b></b></label>
    <span id="coord"></span>
  </div>
  <div class="two" id="cards"></div>
  <p id="meaning"></p>
  <section>
    <div class="spread"><h2>Linked histories</h2>
      <div class="row"><b class="a">━ A</b><b class="b">┄ B</b><button id="point">Cell CSV</button><button id="totals">System CSV</button></div>
    </div>
    <div class="two charts">
      <div><label>Cell <select id="local"></select></label><canvas id="cellPlot" class="trace" aria-label="Selected cell histories"></canvas><div class="row" id="cellNow"></div></div>
      <div><label>System <select id="system"></select></label><canvas id="systemPlot" class="trace" aria-label="System histories"></canvas><div class="row" id="systemNow"></div></div>
    </div>
    <p class="note">Click a history to seek. Steps hold the latest five-minute sample. At 150 min the specimen loses plate contact and rests in 55 °C air.</p>
  </section>
  <section>
    <div class="spread"><h2>What reached the cups?</h2><small id="cupTime"></small></div>
    <div class="scroll" id="cups"></div>
    <p class="note">Each share uses the cumulative mass of that liquid in the indicated cup. A dash means zero collection. Wells hold both liquids upstream of the cups. All pressures are gauge.</p>
  </section>
  <details id="values">
    <summary>All cell and system readings at this sample</summary>
    <div id="tables" class="two"></div>
  </details>
  <details>
    <summary>Reading the model and exporting the record</summary>
    <p>Each grid spans 120 × 80 × 80 mm in reference coordinates. Indices start at zero. Z increases upwards. Drag a block to rotate both views, or focus it and use the arrow keys. Pick any exposed face or square on a section to move both probes. Signed axis labels identify the visible sides of each block. The highlighted slider moves the section along its normal. A cut hides cells between the viewer and the selected layer. The retained side flips as the camera passes the layer. With Cut off, an interior probe can be hidden in the block. The section always shows it.</p>
    <p>Both runs share a colour scale for the chosen field. All times uses every grid in the pair. This sample rescales both grids together at each step. Net flows use symmetric limits. A constant field uses the middle colour. The centre reading averages the eight central cells. The change variable α describes a hypothetical irreversible transformation on a scale from 0 to 1.</p>
    <p>Enriched origin identifies the initial material class. Within the specimen it sums retained and mobile mass at the current site. In the cups it counts cumulative delivery from that class. These pooled labels cannot identify the original cell or a path. Flows are net outward transfers over the final solver step, summed across all faces. Negative values mean net inflow. The initial zeros have no preceding step.</p>
    <p>Historical replay only. No state interpolation, new intervention, tissue law, moving surface or evaporation is represented here. At the start of the hold the plate can still supply heat to stored liquid. Speeds describe simulated seconds per real second during replay. The displayed sample changes only on a recorded boundary. Seeking pauses playback.</p>
    <p>Cell CSV contains the selected coordinate at all samples. System CSV contains the corresponding whole-system records. Grid CSV contains both complete volumes at the displayed sample, with X varying fastest. Exports use unrounded numeric values from the decoded record. Times are seconds, indices are dimensionless and cell centres are in mm.</p>
    <div class="row"><button id="volume">Grid CSV</button><button id="source">Original view.json</button></div>
    <p class="note">SHA-256 of view.json　<code id="hash">@@SHA256@@</code></p>
  </details>
</main>
<script id="record" type="application/octet-stream">@@RECORD@@</script>
<script>
'use strict';
const $ = id => document.getElementById(id);
const letters = 'XYZ', arms = ['A','B'], hues = ['#00695c','#ac461b'];
const ink = '#102f2b', muted = '#526963';
const settings = {
  fast:'Dispersed deposits · Air steps to 90 °C at the start.',
  slow:'Dispersed deposits · Air rises from 55 to 90 °C over 75 min.',
  oilsealed:'Step heating · Lipid can mobilise locally but cannot cross faces.',
  watersealed:'Step heating · Water can mobilise locally but cannot cross faces.',
  cap:'Step heating · The uppermost layer contains all enriched cells.',
  blocked:'Step heating · West outlet conductance is 2% from 60 to 120 min.'
};
const localFields = [
  ['T','Temperature','°C','Temperature at this cell. The centre reading above averages the eight central cells.'],
  ['alpha','Change α','1','Hypothetical irreversible transformation between zero and one. The grid geometry stays fixed.'],
  ['pressure','Gauge pressure','Pa','Shared local pressure relative to the reference pressure.'],
  ['Wr','Retained water','mg','Water held at this site.'],
  ['Wm','Mobile water','mg','Water in the mobile inventory at this site.'],
  ['Lr','Retained lipid','mg','Liquid lipid held at this site.'],
  ['Lm','Mobile lipid','mg','Liquid lipid in the mobile inventory at this site.'],
  ['Wtag','Enriched origin · water','mg','Water here that originated in enriched cells, including both retained and mobile water.'],
  ['Ltag','Enriched origin · lipid','mg','Lipid here that originated in enriched cells, including both retained and mobile lipid.'],
  ['Wout','Net water outflow','mg/s','Water summed across all faces in the last solver step. Negative means net inflow. No step precedes the initial zeros.'],
  ['Lout','Net lipid outflow','mg/s','Liquid lipid summed across all faces in the last solver step. Negative means net inflow. No step precedes the initial zeros.']
];
const systemFields = [
  ['water','Water in cups','g'],['lipid','Lipid in cups','g'],['centre','Centre temperature','°C'],
  ['plate','Plate temperature','°C'],['air','Air temperature','°C'],
  ['Wtag','Enriched water in cups','g'],['Ltag','Enriched lipid in cups','g'],
  ['Wwest','Water · West cup','g'],['Lwest','Lipid · West cup','g'],['Weast','Water · East cup','g'],['Least','Lipid · East cup','g'],
  ['Wwtag','Enriched water · West cup','g'],['Lwtag','Enriched lipid · West cup','g'],
  ['Wetag','Enriched water · East cup','g'],['Letag','Enriched lipid · East cup','g'],
  ['pWest','West well pressure','Pa'],['pEast','East well pressure','Pa'],
  ['wellWest','West well storage','g'],['wellEast','East well storage','g']
];
const unit = f => f[2]==='1' ? '' : ' '+f[2];
const name = f => f[1]+(f[2]==='1'?' (0–1)':' ('+f[2]+')');
const fmt = (v,n=3) => v!==0 && (Math.abs(v)<10**(-n) || Math.abs(v)>=1e6) ? v.toExponential(2) : v.toFixed(n);
const signed = v => (v>0?'+':'')+fmt(v);
const cap = (x,lo,hi) => Math.max(lo,Math.min(hi,x));
const xyz = [5,3,3], axes = [[1,2],[0,2],[0,1]];
const index = c => c[0]+shape[0]*(c[1]+shape[1]*c[2]);
const pos = i => [i%shape[0],Math.floor(i/shape[0])%shape[1],Math.floor(i/(shape[0]*shape[1]))];
const mm = c => c.map(i=>(i+.5)*study.pitch_mm);
let study, shape, runs, times, pair, range, field, normal, sample=18;
let yaw=.55, tilt=.44;
const select = id => +$(id).value;
const frame = arm => pair[arm].frames[sample];
const here = arm => frame(arm).grid[index(xyz)];
const colors = [[39,73,108],[30,133,137],[140,187,155],[245,218,135],[219,108,55],[147,41,51]];
const flux = [[24,89,126],[95,171,183],[237,238,222],[232,159,95],[156,54,25]];
const css = rgb => 'rgb('+rgb.join(',')+')';
const isFlow = () => localFields[field][0].endsWith('out');
function colour(value){
  const ramp = isFlow()? flux : colors;
  const t = (range[0]===range[1] ? .5 : cap((value-range[0])/(range[1]-range[0]),0,1))*(ramp.length-1);
  const j = Math.min(ramp.length-2,Math.floor(t));
  return css(ramp[j].map((v,k)=>Math.round(v+(t-j)*(ramp[j+1][k]-v))));
}
function limits(rows){
  const bounds = localFields.map(()=>[Infinity,-Infinity]);
  for(const row of rows)for(let i=0;i<row.length;i++){
    bounds[i][0]=Math.min(bounds[i][0],row[i]);
    bounds[i][1]=Math.max(bounds[i][1],row[i]);
  }
  return bounds;
}
function legend(){
  const b = pair.map((r,i)=>$('limits').value==='now' ? frame(i).bounds[field] : r.bounds[field]);
  range = [Math.min(b[0][0],b[1][0]),Math.max(b[0][1],b[1][1])];
  if(isFlow()){
    const bound=Math.max(...range.map(Math.abs));
    range=[-bound,bound];
  }
  const scale=(isFlow()?flux:colors).map(css).join(',');
  $('ramp').style.background = range[0]===range[1] ? colour(range[0]) : 'linear-gradient(90deg,'+scale+')';
  $('lo').textContent=fmt(range[0]);
  $('hi').textContent=fmt(range[1])+unit(localFields[field]);
  $('meaning').textContent=localFields[field][3]+' Both runs share the colour scale. Drag to rotate. Select a face or section square to move both probes.';
}
function surface(id,height){
  const canvas=$(id), w=canvas.getBoundingClientRect().width, h=Math.round(height(w));
  const dpr=Math.min(3,window.devicePixelRatio||1);
  canvas.width=Math.round(w*dpr); canvas.height=Math.round(h*dpr);
  canvas.style.height=h+'px';
  const g=canvas.getContext('2d');
  g.scale(canvas.width/w,canvas.height/h);
  g.font='12px -apple-system,Arial,sans-serif'; g.textAlign='center'; g.fillStyle=muted;
  return [g,w,h];
}
function stroke(g,colour,width){
  g.strokeStyle=colour; g.lineWidth=width; g.stroke();
}
function mark(g){
  stroke(g,ink,4);
  stroke(g,'white',2);
}
function cell(g,value){
  g.fillStyle=colour(value); g.fill();
  stroke(g,g.fillStyle,.8);
  if($('mesh').checked)stroke(g,'rgba(255,255,255,.65)',.65);
}
function section(arm){
  const id=arms[arm], rows=frame(arm).grid, [u,v]=axes[normal];
  const [g,w,h]=surface('slice'+id,w=>cap(.95*w,168,266));
  const countU=shape[u], countV=shape[v];
  const s=Math.min((w-25)/countU,(h-30)/countV);
  const left=(w-countU*s)/2+7, bottom=(h+countV*s)/2-7;
  function box(i,j){
    g.beginPath();
    g.rect(left+i*s,bottom-(j+1)*s,s,s);
  }
  const c=xyz.slice();
  for(let i=0;i<countU;i++)for(let j=0;j<countV;j++){
    c[u]=i; c[v]=j;
    box(i,j); cell(g,rows[index(c)][field]);
  }
  box(xyz[u],xyz[v]); mark(g);
  g.fillStyle=muted;
  for(const i of [0,countU-1])g.fillText(i,left+(i+.5)*s,bottom+15);
  for(const j of [0,countV-1])g.fillText(j,left-10,bottom-(j+.5)*s+4);
  g.fillText(letters[u],left+s*countU/2,bottom+15);
  g.fillText(letters[v],left-10,bottom-s*countV/2+4);
  $('plane'+id).textContent=letters[u]+letters[v]+' · '+letters[normal]+' = '+xyz[normal]+' · '+mm(xyz)[normal]+' mm';
  g.canvas.onclick=e=>{
    const i=Math.floor((e.offsetX-left)/s), j=Math.floor((bottom-e.offsetY)/s);
    if(i>=0 && i<countU && j>=0 && j<countV){
      xyz[u]=i; xyz[v]=j; draw();
    }
  };
}

// The visible faces of a convex cuboid have disjoint interiors in orthographic projection.
// Each face carries its own inverse map from screen pixels to two lattice coordinates.
function block(arm){
  const id=arms[arm], rows=frame(arm).grid;
  const [g,w,h]=surface('block'+id,w=>cap(.85*w,168,266));
  const a=Math.cos(yaw), b=Math.sin(yaw), c=Math.cos(tilt), d=Math.sin(tilt);
  const eye=[b*c,-a*c,d], right=[a,b,0], down=[b*d,-a*d,-c];
  const width=dir=>dir.reduce((sum,q,k)=>sum+Math.abs(q)*shape[k],0);
  const s=Math.min((w-14)/width(right),(h-18)/width(down));
  const vector=k=>[s*right[k],s*down[k]];
  function place(p){
    const project=dir=>s*dir.reduce((sum,q,k)=>sum+q*(p[k]-shape[k]/2),0);
    return [w/2+project(right),h/2+project(down)];
  }
  const low=[0,0,0], high=shape.slice(), cut=$('cut').checked;
  if(cut){
    if(eye[normal]>=0)high[normal]=xyz[normal]+1;
    else low[normal]=xyz[normal];
    g.beginPath(); g.setLineDash([3,4]);
    for(let k=0;k<3;k++){
      const [u,v]=axes[k];
      for(const i of [0,shape[u]])for(const j of [0,shape[v]]){
        const p=[0,0,0]; p[u]=i; p[v]=j;
        g.moveTo(...place(p)); p[k]=shape[k]; g.lineTo(...place(p));
      }
    }
    stroke(g,'#74948a88',1); g.setLineDash([]);
  }
  const hits=[], marked=[];
  for(let k=0;k<3;k++){
    if(Math.abs(eye[k])<1e-6)continue;
    const [u,v]=axes[k], corner=low.slice();
    corner[k]=eye[k]>0 ? high[k] : low[k];
    const [ox,oy]=place(corner), [ux,uy]=vector(u), [vx,vy]=vector(v);
    const det=ux*vy-uy*vx, nu=high[u]-low[u], nv=high[v]-low[v];
    const point=(i,j)=>[ox+ux*i+vx*j,oy+uy*i+vy*j];
    const coords=(i,j)=>{
      const q=low.slice();
      q[k]=eye[k]>0 ? high[k]-1 : low[k];
      q[u]+=i; q[v]+=j;
      return q;
    };
    const path=(i,j,du,dv)=>{
      g.beginPath(); g.moveTo(...point(i,j)); g.lineTo(...point(i+du,j));
      g.lineTo(...point(i+du,j+dv)); g.lineTo(...point(i,j+dv)); g.closePath();
    };
    for(let i=0;i<nu;i++)for(let j=0;j<nv;j++){
      const idx=index(coords(i,j));
      path(i,j,1,1); cell(g,rows[idx][field]);
      if(idx===index(xyz))marked.push(()=>path(i,j,1,1));
    }
    path(0,0,nu,nv); stroke(g,'#14352fcc',1);
    hits.push((x,y)=>{
      const i=Math.floor(((x-ox)*vy-(y-oy)*vx)/det);
      const j=Math.floor(((y-oy)*ux-(x-ox)*uy)/det);
      return i>=0 && i<nu && j>=0 && j<nv ? coords(i,j) : null;
    });
  }
  for(const path of marked){ path(); mark(g) }
  g.canvas.pick=(x,y)=>{
    for(const hit of hits){
      const q=hit(x,y);
      if(q){xyz.splice(0,3,...q); draw(); break}
    }
  };
  const side=cut?letters[normal]+(eye[normal]>=0?' ≤ ':' ≥ ')+xyz[normal]:'Full grid';
  const visible=eye.map((v,k)=>Math.abs(v)<1e-6?'':(v>0?'+':'−')+letters[k]).join(' ');
  $('faces'+id).textContent=side+' · '+visible;
}
function rotate(azimuth,elevation){
  yaw=azimuth; tilt=cap(elevation,-Math.PI/2,Math.PI/2);
  block(0); block(1);
}
function orbit(canvas){
  let drag=null;
  canvas.onpointerdown=e=>{
    if(e.button!==0 || drag)return;
    canvas.setPointerCapture(e.pointerId);
    drag={id:e.pointerId,x:e.clientX,y:e.clientY,yaw,tilt,moved:false};
  };
  canvas.onpointermove=e=>{
    if(!drag || drag.id!==e.pointerId)return;
    const dx=e.clientX-drag.x, dy=e.clientY-drag.y;
    if(!drag.moved && Math.hypot(dx,dy)<4)return;
    drag.moved=true; canvas.classList.add('drag');
    rotate(drag.yaw-dx*.012,drag.tilt+dy*.012);
  };
  canvas.onpointerup=e=>{
    if(!drag || drag.id!==e.pointerId)return;
    if(!drag.moved)canvas.pick(e.offsetX,e.offsetY);
    drag=null; canvas.classList.remove('drag');
  };
  canvas.onlostpointercapture=canvas.onpointercancel=()=>{drag=null; canvas.classList.remove('drag')};
  canvas.onkeydown=e=>{
    const step=Math.PI/24;
    const move={ArrowLeft:[step,0],ArrowRight:[-step,0],ArrowUp:[0,-step],ArrowDown:[0,step]}[e.key];
    if(move){e.preventDefault(); rotate(yaw+move[0],tilt+move[1])}
  };
}
function panel(arm){
  const id=arms[arm], s=frame(arm).summary, row=here(arm), f=localFields[field];
  $('caseNote'+id).textContent=settings[pair[arm].id];
  const stats=[['Centre',s.centre,'°C',2],['Water in cups',s.water,'g',3],['Lipid in cups',s.lipid,'g',3]];
  $('stats'+id).innerHTML=stats.map(([label,v,u,d])=>
    '<div><small>'+label+'</small><strong>'+fmt(v,d)+'</strong> <span>'+u+'</span></div>').join('');
  block(arm); section(arm);
  $('reading'+id).innerHTML='<b>'+f[1]+' · cell '+index(xyz)+'</b><div><strong>'+fmt(row[field])+'</strong><span>'+unit(f)+'</span></div>';
  const inventory=(phase,r,m,t)=>'<b>'+phase+'</b>　<span>'+fmt(row[r])+' retained</span> · <span>'+fmt(row[m])+' mobile</span> · <span>'+fmt(row[t])+' from enriched cells</span>';
  $('info'+id).innerHTML=inventory('Water (mg)',3,4,7)+'<br>'+inventory('Lipid (mg)',5,6,8);
}
function table(head,rows){
  return '<table><thead><tr>'+head.map(h=>'<th scope="col">'+h+'</th>').join('')+'</tr></thead><tbody>'+
    rows.map(([cls,...cells])=>'<tr class="'+cls+'">'+cells.map(x=>'<td>'+x+'</td>').join('')+'</tr>').join('')+'</tbody></table>';
}
function cups(){
  const rows=[];
  const pct=(m,total)=>total>0?fmt(100*m/total,2)+'%':'—';
  for(let a=0;a<2;a++){
    const s=frame(a).summary;
    for(const [label,w,l,wt,lt,p,well] of [
      ['West','Wwest','Lwest','Wwtag','Lwtag','pWest','wellWest'],
      ['East','Weast','Least','Wetag','Letag','pEast','wellEast'],
      ['Both','water','lipid','Wtag','Ltag']
    ]){
      rows.push([well?'':'subtotal','<span class="'+arms[a].toLowerCase()+'">'+arms[a]+'</span> · '+label,
        fmt(s[w]),fmt(s[wt]),pct(s[wt],s[w]),fmt(s[l]),fmt(s[lt]),pct(s[lt],s[l]),
        p?fmt(s[p],2):'—',well?fmt(s[well]):fmt(s.wellWest+s.wellEast)]);
    }
  }
  $('cupTime').textContent='Recorded at '+times[sample]/60+' min';
  $('cups').innerHTML=table(['Cup','Water (g)','Enriched (g)','Water share','Lipid (g)','Enriched (g)','Lipid share','Well (Pa)','Stored (g)'],rows);
}
function tables(){
  if(!$('values').open)return;
  $('tables').innerHTML=[localFields,systemFields].map((fields,j)=>{
    const rows=fields.map((f,i)=>{
      const [a,b]=pair.map((_,k)=>j?frame(k).summary[f[0]]:here(k)[i]);
      return ['',name(f),fmt(a,5),fmt(b,5),signed(b-a)];
    });
    return '<div class="scroll">'+table([j?'System':'Cell '+index(xyz),'A','B','B − A'],rows)+'</div>';
  }).join('');
}
function historyPlot(local){
  const key=local?'cell':'system';
  const i=local?select('local'):select('system'), f=(local?localFields:systemFields)[i];
  const data=pair.map(r=>r.frames.map(frame=>local?frame.grid[index(xyz)][i]:frame.summary[f[0]]));
  const values=data.flat();
  let lo=Math.min(...values), hi=Math.max(...values);
  // Keep nearly constant records from filling the plot with round-off fluctuations.
  if(hi>lo && hi-lo<1e-9*Math.max(Math.abs(lo),Math.abs(hi))){
    lo=Math.min(0,lo); hi=Math.max(0,hi);
  }
  const [g,w]=surface(key+'Plot',()=>158);
  const left=80, right=w-19, top=14, bottom=118, end=times[times.length-1];
  const X=t=>left+t*(right-left)/end;
  const Y=v=>lo===hi?(top+bottom)/2:bottom-(bottom-top)*(v-lo)/(hi-lo);
  g.font='11px -apple-system,Arial,sans-serif';
  function line(x1,y1,x2,y2,col){
    g.beginPath(); g.moveTo(x1,y1); g.lineTo(x2,y2); stroke(g,col,1);
  }
  g.textAlign='right';
  for(const v of lo===hi?[lo]:[lo,(lo+hi)/2,hi]){
    const text=hi-lo>0 && hi-lo<.005 ? v.toPrecision(6) : fmt(v);
    g.fillText(text,left-8,Y(v)+4,left-9);
    line(left,Y(v),right,Y(v),'#d4ddd3');
  }
  g.textAlign='center';
  for(let t=0;t<=end;t+=w<460?3600:1800)g.fillText(t/60,X(t),134);
  g.fillText('Time (min)',(left+right)/2,152);
  g.setLineDash([3,3]); line(X(9000),top,X(9000),bottom,'#93745a');
  g.setLineDash([]); line(X(times[sample]),top-4,X(times[sample]),bottom+4,muted);
  for(let a=0;a<2;a++){
    const ys=data[a].map(Y);
    g.setLineDash(a?[5,4]:[]);
    g.beginPath(); g.moveTo(left,ys[0]);
    for(let j=1;j<times.length;j++){
      g.lineTo(X(times[j]),ys[j-1]); g.lineTo(X(times[j]),ys[j]);
    }
    stroke(g,hues[a],a?2:2.5);
    g.setLineDash([]); g.beginPath();
    g.arc(X(times[sample]),ys[sample],a?3.5:5.5,0,Math.PI*2);
    g.fillStyle=hues[a]; g.fill();
  }
  const [a,b]=data.map(row=>row[sample]);
  $(key+'Now').innerHTML='<b class="a">A '+fmt(a)+unit(f)+'</b><b class="b">B '+fmt(b)+unit(f)+'</b><span>B − A　'+signed(b-a)+unit(f)+'</span>';
  g.canvas.onclick=e=>seek(Math.round((e.offsetX-left)/(right-left)*(times.length-1)));
}
function draw(){
  pair=arms.map(id=>runs.get($('case'+id).value));
  field=select('field'); normal=select('axis');
  $('time').value=sample;
  $('time').setAttribute('aria-valuetext',times[sample]/60+' minutes');
  $('stamp').textContent=times[sample]/60+' min · '+(sample+1)+' / '+times.length;
  $('prev').disabled=sample===0;
  $('rewind').disabled=clock===0 && !playing;
  $('next').disabled=$('end').disabled=sample===times.length-1;
  xyz.forEach((n,k)=>{
    const slider=$(letters[k].toLowerCase());
    slider.value=n;
    slider.nextElementSibling.textContent=n;
    slider.parentElement.classList.toggle('active',k===normal);
  });
  $('coord').textContent='Cell '+index(xyz)+' · ('+mm(xyz).join(', ')+') mm';
  legend(); panel(0); panel(1); historyPlot(true); historyPlot(false); cups(); tables();
}

let clock=0, playing=false, timer, lastTime, speed;
function showClock(){
  const t=Math.floor(clock);
  $('clock').textContent=[Math.floor(t/3600),Math.floor(t/60)%60,t%60].map(n=>String(n).padStart(2,'0')).join(':');
}
function stop(){
  playing=false; cancelAnimationFrame(timer); $('play').textContent='Play';
}
function seek(i){
  stop(); sample=cap(i,0,times.length-1); clock=times[sample]; showClock(); draw();
}
function advance(now){
  const end=times[times.length-1];
  clock=Math.min(end,clock+Math.max(0,now-lastTime)*speed/1000);
  lastTime=now;
  if(clock>=end){seek(times.length-1); return}
  showClock();
  const before=sample;
  while(sample+1<times.length && times[sample+1]<=clock)sample++;
  if(before!==sample)draw();
}
function tick(){
  if(!playing)return;
  advance(performance.now());
  if(playing)timer=requestAnimationFrame(tick);
}
function toggle(){
  if(playing){advance(performance.now()); stop(); return}
  if(sample===times.length-1)seek(0);
  playing=true; $('play').textContent='Pause'; $('rewind').disabled=false;
  speed=select('speed'); lastTime=performance.now();
  timer=requestAnimationFrame(tick);
}
function save(name,blob){
  const a=document.createElement('a');
  a.href=URL.createObjectURL(blob); a.download=name; a.click();
  setTimeout(()=>URL.revokeObjectURL(a.href),30000);
}
function exportCSV(kind){
  const system=kind==='system', volume=kind==='grid';
  const labels=(system?systemFields:localFields).map(([key,_,u])=>key+'_'+u.replace('°C','C').replace('/','_'));
  const header=['arm','case','time_s'];
  if(!system)header.push('x','y','z','x_mm','y_mm','z_mm');
  const lines=[header.concat(labels).join(',')];
  pair.forEach((run,a)=>{
    for(const frame of volume?[run.frames[sample]]:run.frames){
      const base=[arms[a],run.id,frame.s];
      if(system){
        lines.push(base.concat(systemFields.map(([key])=>frame.summary[key])).join(','));
      }else{
        const write=i=>{
          const p=pos(i);
          lines.push(base.concat(p,mm(p),frame.grid[i]).join(','));
        };
        if(volume)frame.grid.forEach((_,i)=>write(i));
        else write(index(xyz));
      }
    }
  });
  const suffix=system?'system':volume?'grid-'+times[sample]+'s':'cell-'+index(xyz);
  save('Lipids-V-'+suffix+'.csv',new Blob([lines.join('\r\n')+'\r\n'],{type:'text/csv;charset=utf-8'}));
}
function bind(){
  $('cards').innerHTML=arms.map(id=>
    '<article id="'+id+'"><div class="row case"><span class="badge">'+id+'</span>'+
    '<select id="case'+id+'" aria-label="History '+id+'"></select></div>'+
    '<small class="caseNote" id="caseNote'+id+'"></small>'+
    '<div id="stats'+id+'" class="stats"></div><div class="views">'+
    '<figure><canvas id="block'+id+'" class="view" tabindex="0" aria-label="Block '+id+', drag or use arrows to rotate and select a face to probe"></canvas>'+
    '<figcaption id="faces'+id+'"></figcaption></figure>'+
    '<figure><canvas id="slice'+id+'" class="slice" aria-label="Section '+id+', select a square to probe both runs"></canvas>'+
    '<figcaption id="plane'+id+'"></figcaption></figure></div>'+
    '<div class="spread reading" id="reading'+id+'"></div><div class="info" id="info'+id+'"></div></article>').join('');
  arms.forEach((id,a)=>{
    const select=$('case'+id);
    for(const r of study.cases)select.add(new Option(r.title,r.id));
    select.value=a?'slow':'fast';
    select.onchange=draw;
    orbit($('block'+id));
  });
  for(const [id,fields] of [['field',localFields],['local',localFields],['system',systemFields]]){
    fields.forEach((f,i)=>$(id).add(new Option(name(f),String(i))));
  }
  $('field').onchange=()=>{ $('local').value=$('field').value; draw() };
  $('local').onchange=()=>historyPlot(true);
  $('system').onchange=()=>historyPlot(false);
  for(const id of ['limits','axis','cut','mesh'])$(id).onchange=draw;
  xyz.forEach((_,k)=>{
    const el=$(letters[k].toLowerCase());
    el.oninput=()=>{xyz[k]=+el.value; draw()};
  });
  $('swap').onclick=()=>{ $('caseA').value=pair[1].id; $('caseB').value=pair[0].id; draw() };
  $('reset').onclick=()=>rotate(.55,.44);
  $('values').ontoggle=tables;
  $('rewind').onclick=()=>seek(0);
  $('prev').onclick=()=>seek(sample-1);
  $('next').onclick=()=>seek(sample+1);
  $('end').onclick=()=>seek(times.length-1);
  $('time').oninput=()=>seek(select('time'));
  $('play').onclick=toggle;
  $('speed').onchange=()=>{ if(playing)advance(performance.now()); speed=select('speed') };
  window.addEventListener('keydown',e=>{
    if(e.code==='Space' && !e.repeat && e.target===document.body){e.preventDefault(); toggle()}
  });
  document.addEventListener('visibilitychange',()=>{if(document.hidden && playing)toggle()});
  $('point').onclick=()=>exportCSV('cell');
  $('totals').onclick=()=>exportCSV('system');
  $('volume').onclick=()=>exportCSV('grid');
  window.addEventListener('resize',draw);
}
async function boot(){
  if(!window.DecompressionStream)throw Error('Use a browser with DecompressionStream support.');
  const compressed=Uint8Array.from(atob($('record').textContent),ch=>ch.charCodeAt(0));
  $('record').remove();
  const decoded=new Blob([compressed]).stream().pipeThrough(new DecompressionStream('deflate'));
  const raw=await new Response(decoded).blob();
  if(window.crypto && crypto.subtle){
    const digest=await crypto.subtle.digest('SHA-256',await raw.arrayBuffer());
    const hash=Array.from(new Uint8Array(digest),n=>n.toString(16).padStart(2,'0')).join('');
    if(hash!==$('hash').textContent)throw Error('The embedded study failed its checksum.');
  }
  study=JSON.parse(await raw.text()); shape=study.shape;
  runs=new Map(study.cases.map(r=>[r.id,r]));
  times=study.cases[0].frames.map(f=>f.s);
  for(const r of study.cases){
    for(const frame of r.frames)frame.bounds=limits(frame.grid);
    r.bounds=limits(r.frames.flatMap(f=>f.grid));
  }
  $('source').onclick=()=>save('view.json',raw);
  bind(); $('loading').hidden=true; $('app').hidden=false; seek(sample);
}
boot().catch(error=>{
  $('app').hidden=true; $('loading').hidden=false;
  $('loading').textContent='Could not open the record. '+error.message; throw error;
});
</script>
</body>
</html>
'''


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('study', type=Path)
    parser.add_argument('html', type=Path)
    args = parser.parse_args()
    build(args.study, args.html)
