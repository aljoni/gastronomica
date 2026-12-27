#!/usr/bin/env python3
"""Build the standalone small-shear viewer from recorded comparisons and holds.

Usage: python3 -B lasagne/shear_view.py sweep shear Shear.html
Requires Python 3.9+. No rheology code, curve fitting or network access.
"""
import argparse
import csv
import json
import math
from pathlib import Path

NAMES = {
    'original': 'Single time · 1.5 s half-life',
    'five': 'Five relaxation times',
    'nine': 'Nine relaxation times',
    'freeSingle': 'Single time · fitted half-life',
    'solid': 'Standard linear solid',
    'criticalGel': 'Critical gel',
    'three': 'Three relaxation times',
    'plateau': 'Four times plus a spring',
}
HISTORY = ('original', 'five', 'nine')


def read(root, name):
    with (root / (name+'.csv')).open(encoding='utf-8', newline='') as f:
        return list(csv.DictReader(f))


def require(ok, why):
    if not ok:
        raise ValueError(why)


def group(rows, name, key):
    return sorted((r for r in rows if r['model'] == name), key=lambda r: float(r[key]))


def moduli(row, a='storagePa', b='lossPa'):
    p, q = float(row[a])/1000, float(row[b])/1000
    require(min(p, q) > 0, 'Non-positive modulus')
    return [p, q, p/q]


def compare(model, points, ref, record):
    """Cross-check the recorded pooled score. Calculate display-only signed errors."""
    differences = [[100*(m/r-1) for m, r in zip(p, q)] for p, q in zip(points, ref)]
    total = math.sqrt(math.fsum(v*v for values in differences for v in values[:2])/42)
    score, = [r for r in record if r['model'] == model]
    require(math.isclose(total, float(score['bothRMSpercent']), rel_tol=1e-10),
            f'Inconsistent RMS for {model}')
    return {'errors': differences, 'rms': total}


def study(sweep, shear):
    markers = sorted(read(sweep, 'markers'), key=lambda r: float(r['omegaRadS']))
    w = [float(r['omegaRadS']) for r in markers]
    require(len(w) == 21 and all(math.isclose(x, 10**(i/10-1)) for i, x in enumerate(w)),
            'Expected 21 frequencies on the original log grid')
    fig = [moduli(r) for r in markers]
    for p, r in zip(fig, markers):
        for i, k in enumerate(('storageY', 'lossY')):
            require(math.isclose(p[i], 100*10**((1390.5-float(r[k]))/419.5)),
                    'Incorrect figure calibration')
    freq, predictions = read(sweep, 'frequencies'), read(sweep, 'predictions')
    scores, pooled = read(sweep, 'figure'), read(sweep, 'markerPooled')
    bands = [min(j//4, 4) for j in range(21)]
    models = {}
    for name, label in NAMES.items():
        f = group(freq, name, 'omegaRadS')
        h = group(predictions, name, 'omega')
        require(len(f) == 81 and len(h) == 21, f'Incomplete sweep for {name}')
        require(all(math.isclose(10**(i/40-1), float(r['omegaRadS'])) for i, r in enumerate(f)),
                'Incorrect sweep grid')
        for j, r in enumerate(h):
            require(int(r['block']) == bands[j] and math.isclose(float(r['omega']), w[j])
                    and moduli(r, 'actualStoragePa', 'actualLossPa') == fig[j],
                    f'Wrong held-out band or reference in {name}')
        table = [moduli(r) for r in f]
        withheld = [moduli(r, 'predictedStoragePa', 'predictedLossPa') for r in h]
        require(all(.8 < p[0] < 90 and .8 < p[1] < 45 and .1 < p[2] < 45
                    for p in table+withheld+fig), 'Response outside viewer axes')
        score, = [r for r in scores if r['model'] == name]
        models[name] = {
            'name': label,
            'table': dict(points=table, **compare(name, table[::4], fig, scores)),
            'held': dict(points=withheld, **compare(name, withheld, fig, pooled)),
            'bounds': [float(score[k]) for k in ('bestReadingRMSpercent', 'worstReadingRMSpercent')],
        }
    chrono = read(shear, 'schedule')
    stress, retention = [], []
    shear_pct = None
    for name in HISTORY:
        rows = group(chrono, name, 'elapsedS')
        require([float(r['elapsedS']) for r in rows] == list(range(107)),
                'Expected all 107 one-second samples')
        value = [100*float(r['shear']) for r in rows]
        ramp = [j for j in range(1, 107) if value[j] > value[j-1]]
        require(ramp == [12*i+k for i in range(8) for k in range(1, 5)]
                and value == sorted(value) and math.isclose(value[-1], .02)
                and value[0] == 0 and (shear_pct is None or value == shear_pct),
                'Unexpected rescaled strain history')
        shear_pct = value
        pa = [float(r['stressPa']) for r in rows]
        require(all(0 <= v <= 2 for v in pa) and max(pa) == pa[88] > 0,
                'Unexpected stress history')
        stress.append(pa)
        retention.append([100*x/pa[88] for x in pa])
    return dict(omega=w, fig=fig, bands=bands, models=models, stress=stress,
                shear=shear_pct, retention=retention)


PAGE = r'''<!doctype html>
<html lang="en"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; base-uri 'none'; form-action 'none'">
<title>What dough remembers · Gastronomica</title>
<style>
:root{--paper:#f9f8f4;--ink:#162f37;--quiet:#486069;--green:#00695e;--rust:#a34119;--blue:#425693;--line:#cdd9d6;--wash:#e6efeb}
*{box-sizing:border-box}
body{margin:0;background:var(--paper);color:var(--ink);font:16px/1.52 -apple-system,BlinkMacSystemFont,"Segoe UI",Arial,sans-serif;font-variant-numeric:tabular-nums}
main{max-width:1250px;margin:auto;padding:24px 38px}
header,.row,nav,.controls,.scrub,.legend,.pill,.stats,.readings,.clocks{display:flex;align-items:center;gap:14px}
header{justify-content:space-between;padding-bottom:18px;border-bottom:1px solid var(--ink);color:var(--green)}
.brand,.kicker,legend,label.name{font-size:12px;font-weight:700;letter-spacing:.1em;text-transform:uppercase}
header span{color:var(--quiet)}
h1,h2,h3{font-family:Georgia,"Times New Roman",serif;font-weight:400;letter-spacing:-.025em;line-height:1.12;margin:0}
h1{font-size:clamp(35px,4.5vw,58px);margin:30px 0 10px}
h2{font-size:clamp(28px,3.4vw,41px);margin:10px 0}
h3{font-size:24px}
p{margin:.48em 0}
.lead{max-width:83ch;font-size:18px;margin-bottom:22px}
small,.note,footer,.axis{font-size:14px;color:var(--quiet)}
.note{margin:10px 0}
strong,b{font-weight:650}
.controls{display:grid;grid-template-columns:1fr 1fr auto;gap:20px;margin:24px 0 12px;border-block:1px solid var(--line);padding:18px 0}
label.name,legend,.kicker{display:block;color:var(--green);margin:0 0 7px}
button,select,summary{cursor:pointer;color:var(--ink);font:inherit}
button,select,.pill{border:1px solid #a4b8b4;background:#fff;border-radius:6px;min-height:44px}
select{width:100%;padding:7px 10px}
button{padding:6px 12px}
button:hover,select:hover{border-color:var(--green);background:var(--wash)}
button[aria-pressed=true]{background:var(--green);color:white}
.pill{gap:0;padding:3px;position:relative}
fieldset{border:0;margin:0;padding:0;min-width:0}
legend{padding:0}
.pill label{position:relative;flex:1;min-width:0}
.pill span{display:block;text-align:center;cursor:pointer;line-height:36px;border-radius:4px;font-weight:600;font-size:15px}
.pill input{position:absolute;opacity:0;inset:0;width:100%;height:100%;margin:0;cursor:pointer}
.pill input:checked+span{background:var(--green);color:white}
:focus-visible,.pill input:focus-visible+span{outline:3px solid #bc591f;outline-offset:3px}
.score{min-width:180px;border-left:1px solid var(--line);padding-left:20px}
#rms{font:34px/1.18 Georgia,serif}
#context{min-height:1.6em}
.legend{font-size:14px;color:var(--quiet);flex-wrap:wrap;gap:10px 24px}
.key::before{content:"";display:inline-block;margin:0 9px 3px 0;width:24px;border-top:3px solid var(--green)}
.key.mark::before{width:7px;height:7px;border:none;background:var(--ink);margin-bottom:1px}
.key.select::before{border-top:2px dotted var(--rust)}
.key.one::before{border-top:3px dashed var(--blue)}
.key.five::before{border-top-color:var(--rust)}
.scrub{gap:18px;margin:15px 0}
.scrub label{width:205px;flex-shrink:0}
output{display:block;font-size:21px;line-height:1.4}
input[type=range]{width:100%;min-width:0;accent-color:var(--green);cursor:pointer;min-height:36px;margin:0}
.scrub button{font-size:22px;width:44px;flex-shrink:0}
.scrub button:disabled{opacity:.38;cursor:default}
.plots{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:16px}
.panel{min-width:0;background:#fff;border:1px solid var(--line);border-radius:8px;padding:16px 14px 12px}
.row,.stats,.readings{justify-content:space-between}
svg{display:block;width:100%;overflow:visible;cursor:crosshair;touch-action:pan-y}
svg text{font-family:Arial,sans-serif;fill:var(--quiet)}
.axis{text-align:center;font-size:13px}
.stats{border-top:1px solid var(--line);margin-top:12px;padding-top:9px;gap:5px}
.stats small{display:block;font-size:12px}
.stats b{font-size:18px}
.stats div:last-child{text-align:right}
.em{color:var(--green)}
details{border-top:1px solid var(--line);padding:12px 0}
summary{font-weight:650;min-height:30px;color:var(--green)}
table{border-collapse:collapse;width:100%;font-size:15px}
td,th{text-align:right;padding:9px 3px;border-bottom:1px solid var(--line)}
td:first-child,th:first-child{text-align:left}
th{font-size:14px;color:var(--quiet);font-weight:600}
#comparison tr[data-on=true]{background:var(--wash)}
#comparison td:first-child{padding-left:6px}
#time{border-top:1px solid var(--ink);margin-top:12px;padding:34px 0 20px}
.history{display:grid;grid-template-columns:minmax(0,1.75fr) minmax(285px,1fr);gap:25px;align-items:center;margin:19px 0}
#unit{max-width:400px}
#phase{font-weight:600}
#time .clocks{flex-wrap:wrap;gap:6px}
#times td:last-child{color:var(--green);font-weight:650}
#times td:first-child{white-space:nowrap}
.callout{background:var(--wash);padding:14px 19px;border-left:3px solid var(--green);margin:16px 0}
footer{border-top:1px solid var(--ink);padding:20px 0;overflow-wrap:anywhere}
@media(max-width:970px){main{padding:20px}.controls{grid-template-columns:1fr 1fr}.score{grid-column:1/-1;border:none;display:flex;align-items:baseline;gap:10px;padding:0}.score .kicker{margin:0}#rms{font-size:24px}.plots{gap:8px}.panel{padding:12px 8px}.stats b{font-size:15px}h3{font-size:20px}.history{grid-template-columns:minmax(0,1.4fr) 1fr;gap:12px}table{font-size:14px}}
@media(max-width:790px){main{max-width:620px;padding:15px}.plots,.history,.controls{grid-template-columns:1fr}.plots{gap:14px}.panel{padding:16px}.stats b{font-size:18px}.scrub{gap:8px;flex-wrap:wrap}.scrub label{width:100%;display:flex;align-items:center;justify-content:space-between}.scrub input{flex:1}.scrub output{font-size:18px}.controls{gap:12px}.lead{font-size:16px}.brand{font-size:10px}header span{font-size:12px}.row{flex-wrap:wrap;gap:7px}.history{gap:18px}.history .panel{padding:13px 9px}.legend{gap:5px 14px}th,td{font-size:13px}.clocks button{font-size:14px}h3{font-size:23px}}
@media(max-width:385px){.panel{padding:10px}.stats b{font-size:16px}.pill span{font-size:14px}th,td{font-size:12px}#times td:first-child{white-space:normal}}
@media print{.scrub button,.clocks{display:none}section,.panel{break-inside:avoid}main{max-width:none;padding:0}}
</style>
</head><body><main>
<header><div class="brand">Gastronomica &nbsp; / &nbsp; The Art of Lasagne</div><span>Whole-egg dough &nbsp; · &nbsp; Small shear</span></header>
<noscript>This local viewer needs JavaScript enabled. No network connection is required.</noscript>
<section aria-labelledby="heading">
<h1 id="heading">What dough remembers</h1>
<p class="lead">In a published shear test, the ratio of storage to loss rose from about 1.37 to 2.34 across a hundredfold increase in frequency. A single relaxation time forces a hundredfold rise in that ratio. Explore where the models disagree.</p>
<div class="controls">
<div><label for="model" class="name">Constitutive model</label><select id="model"></select></div>
<fieldset><legend>Which fit?</legend><div class="pill">
<label><input id="table" type="radio" name="fit" value="table" checked><span>Table 1 fit</span></label>
<label><input id="held" type="radio" name="fit" value="held"><span>Held-out bands</span></label>
</div></fieldset>
<div class="score"><span class="kicker">Joint RMS error</span><strong id="rms"></strong></div>
</div>
<p id="context"></p>
<div class="scrub">
<label for="omega"><small>Angular frequency ω</small><output id="now" for="omega"></output></label>
<button type="button" id="prev" aria-label="Previous frequency">‹</button>
<input type="range" id="omega" min="0" max="20" step="1" value="0" aria-label="Figure 1b frequency" aria-describedby="help">
<button type="button" id="next" aria-label="Next frequency">›</button>
</div>
<div class="plots" id="plots"></div>
<p class="legend"><span class="key mark">Fig. 1b reading</span><span class="key" id="curveKey">Model</span><span class="key select">Selected ω</span><span>Both axes logarithmic</span></p>
<p class="note" id="help">Select a plotted frequency or use the slider and arrow keys. Each signed error is 100 × (model / reading − 1). Joint RMS combines both moduli over all 21 frequencies with equal weight. The ratio is excluded.</p>
<details><summary>Compare all eight models</summary>
<table id="comparison"><thead><tr><th scope="col">Model</th><th scope="col">Table 1 fit</th><th scope="col">Held-out bands</th></tr></thead><tbody id="scores"></tbody></table>
<p class="note">Each percentage compares with the 42 digitised moduli. The single-time control keeps a 1.5 s half-life with a fitted scale. The nine-time fit to Table 1 has eight positive weights. The fitted times form a numerical basis. They do not identify molecular processes.</p>
</details>
<details><summary>Measurement, fitting and reading uncertainty</summary>
<p>At 25 °C and 0.02% shear strain, Berk and colleagues swept 0.1 to 10 rad/s. The square markers in Fig. 1b were read from the publication. Individual replicate exports were unavailable.</p>
<p>For <strong>Table 1 fit</strong>, both power laws were sampled at 81 logarithmically spaced frequencies and fitted together. Each resulting model was frozen and compared with the 21 plotted pairs.</p>
<p>For <strong>Held-out bands</strong>, a new fit used the plotted markers alone. Five successive tests omitted 4, 4, 4, 4 and 5 frequencies, removing both moduli together. Each disconnected line represents predictions by one refit. No omitted point enters its own fit.</p>
<p id="sensitivity"></p>
<p>The fitted curves and plotted readings describe one experiment. Model selection used these checks. Independent physical validation of this formulation is still needed.</p>
</details>
</section>
<section id="time" aria-labelledby="memory">
<div class="kicker">Recorded shear history &nbsp; / &nbsp; Separate numerical check</div>
<h2 id="memory">What remains during a pause?</h2>
<p class="lead">Eight four-second ramps follow the timing of the pasta passes. The entire history is scaled to 0.02% simple shear. The last ramp ends at 88 s. Hold the strain fixed and compare how quickly stress decays.</p>
<div class="row">
<fieldset id="unit"><legend>Vertical axis</legend>
<div class="pill"><label><input type="radio" name="mode" id="pa" checked><span>Stress (Pa)</span></label>
<label><input type="radio" name="mode" id="pct"><span>% of last peak</span></label></div></fieldset>
<div class="clocks"><button type="button" data-t="88">Last peak</button><button type="button" data-t="96">8 s hold</button><button type="button" data-t="106">18 s hold</button></div>
</div>
<div class="history">
<div class="panel">
<div class="legend"><span class="key one">Single</span><span class="key five">Five times</span><span class="key">Nine times</span></div>
<svg id="memoryChart" role="img" aria-label="Stress by elapsed time for three fixed Table 1 fits"></svg>
<div class="axis">Elapsed time (s) &nbsp; · &nbsp; Shading marks the last hold</div>
</div>
<div>
<div class="kicker" id="phase"></div>
<h3 id="strain"></h3>
<table id="times"><thead><tr><th scope="col">Model</th><th scope="col">Stress (Pa)</th><th scope="col">Last peak (%)</th></tr></thead><tbody id="values"></tbody></table>
<p class="note">Each percentage uses that model’s own stress at 88 s. All three traces use the fixed Table 1 fits, independent of the frequency controls above.</p>
</div>
</div>
<div class="scrub"><label for="cursor"><small>Elapsed time</small><output id="second" for="cursor"></output></label>
<input type="range" id="cursor" min="0" max="106" step="1" value="96" aria-label="Recorded elapsed seconds"></div>
<p class="note">The plot joins one-second samples from the recorded small-shear test. The schedule includes frequencies outside the measured range. Actual rolling involves much larger compression and a different thermal and preparation history.</p>
<p class="callout"><strong>Why this matters.</strong> A good match to the frequency sweep can still leave the stress at longer times uncertain. These traces do not predict roller load, recovery after release or final pasta thickness.</p>
</section>
<footer>
<p><strong>Data and credit</strong> &nbsp; © 2026 Berkay Berk, Şelale Öncü Glaue and Sevcan Ünlütürk. <i>Impact of Egg Components on Model Pasta Dough Rheology, Microstructure, and Mechanical Dough Rolling Energy.</i> Food Technology and Biotechnology 64(2), 174–185. doi.org/10.17113/ftb.64.02.26.9220</p>
<p>CC BY 4.0 &nbsp; · &nbsp; creativecommons.org/licenses/by/4.0/ &nbsp; · &nbsp; Fig. 1b digitised, Table 1 fits sampled, units converted and model comparisons added.</p>
<p>Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Experimental research software. Do not use these simulations to assess food safety or suitability for consumption.</p>
</footer>
</main>
<script id="dataset" type="application/json">__DATA__</script>
<script>
"use strict";
const el=id=>document.getElementById(id);
const d=JSON.parse(el("dataset").textContent);
const titles=["Storage  G′","Loss  G″","Ratio  G′ / G″"];
const units=["kPa","kPa","unitless"];
const ink="#162f37",green="#00695e",rust="#a34119",grid="#d7e0de",blue="#425693";
const axes=[[.8,90,[1,2,5,10,20,50]],[.8,45,[1,2,5,10,20,40]],[.1,45,[.1,.3,1,3,10,30]]];
const format=v=>Number(v.toPrecision(4)).toString();
const difference=v=>(v>0?"+":"")+v.toFixed(2)+"%";
const text=(x,y,label,anchor="middle",size=13)=>
  '<text x="'+x+'" y="'+y+'" font-size="'+size+'" text-anchor="'+anchor+'">'+label+'</text>';
const line=(x,y,a,b,color=grid,width=1,dash="")=>
  '<line x1="'+x+'" y1="'+y+'" x2="'+a+'" y2="'+b+'" stroke="'+color+'" stroke-width="'+width+'" stroke-dasharray="'+(dash||"none")+'"/>';
const point=(x,y,r,color)=>
  '<circle cx="'+x+'" cy="'+y+'" r="'+r+'" fill="white" stroke="'+color+'" stroke-width="2.5"/>';
const trace=(coords,color,dash="")=>
  '<polyline fill="none" stroke="'+color+'" stroke-linecap="round" stroke-linejoin="round" stroke-width="2.9" stroke-dasharray="'+(dash||"none")+'" points="'+coords.map(p=>p.join(",")).join(" ")+'"/>';
const row=(key,vals,extra="")=>'<tr '+extra+'><th scope="row">'+key+'</th>'+vals.map(v=>'<td>'+v+'</td>').join("")+'</tr>';
const fslider=el("omega"),tslider=el("cursor");
const steps=[0,4,8,12,16,21];
const bounds=(value,max)=>Math.min(max,Math.max(0,value));

function panel(j){
  return '<article class="panel"><div class="row"><h3>'+titles[j]+'</h3><small>'+units[j]+'</small></div>'+
    '<svg role="img" id="plot'+j+'" viewBox="0 0 360 216"></svg><div class="axis">Angular frequency (rad/s)</div>'+
    '<div class="stats" id="stats'+j+'"></div></article>';
}

function sweepChart(j,i,fig,model,held){
  const [min,max,ticks]=axes[j], x=p=>35+310*p, y=v=>188-170*Math.log(v/min)/Math.log(max/min);
  const p=x(i/20), sample=fig[i][j], estimate=model.points[held?i:4*i][j];
  let html="";
  if(held){
    const b=d.bands[i], a=x(bounds((steps[b]-.5)/20,1)), w=x(bounds((steps[b+1]-.5)/20,1))-a;
    html+='<rect x="'+a+'" y="18" width="'+w+'" height="170" fill="#e6efeb"/>';
  }
  for(const t of [.1,.2,.5,1,2,5,10]){
    const u=x((1+Math.log10(t))/2);
    html+=line(u,18,u,188)+text(u,207,t);
  }
  for(const t of ticks) html+=line(35,y(t),345,y(t),j===2&&t===1?"#8b9e9b":grid)+text(28,y(t)+4,t,"end");
  const points=model.points.map((r,k)=>[x(k/(model.points.length-1)),y(r[j])]);
  if(held){
    for(let b=0;b<5;b++) html+=trace(points.slice(steps[b],steps[b+1]),green);
    for(const [u,v] of points) html+=point(u,v,2.2,green);
  } else html+=trace(points,green);
  html+=line(p,13,p,190,rust,1.7,"3 3")+point(p,y(estimate),6,green);
  for(let k=0;k<fig.length;k++){
    const size=k===i?8:5;
    html+='<rect fill="'+ink+'" stroke="white" stroke-width=".9" width="'+size+'" height="'+size+'" x="'+(x(k/20)-size/2)+'" y="'+(y(fig[k][j])-size/2)+'"/>';
  }
  const chart=el("plot"+j);
  chart.innerHTML=html;
  const number=v=>v.toFixed(j===2?3:2);
  const diff=difference(model.errors[i][j]);
  chart.setAttribute("aria-label",titles[j]+" in "+units[j]+". At "+format(d.omega[i])+" radians per second, reading "+number(sample)+", model "+number(estimate)+", relative error "+diff);
  el("stats"+j).innerHTML=["Fig. 1b","Model","Error"].map((k,n)=>
    '<div><small>'+k+'</small><b class="'+(n===1?"em":"")+'">'+[number(sample),number(estimate),diff][n]+'</b></div>').join("");
}

function updateFrequency(){
  const name=el("model").value, m=d.models[name], held=el("held").checked, fit=held?m.held:m.table;
  const i=Number(fslider.value), b=d.bands[i];
  const value=format(d.omega[i])+" rad/s";
  el("now").textContent=value;
  fslider.setAttribute("aria-valuetext",value+", reading "+(i+1)+" of 21");
  el("prev").disabled=i===0;
  el("next").disabled=i===20;
  el("rms").textContent=fit.rms.toFixed(2)+"%";
  el("curveKey").textContent=held?"Held-out predictions":"Model fitted to Table 1";
  const band=format(d.omega[steps[b]])+"–"+format(d.omega[steps[b+1]-1])+" rad/s";
  el("context").textContent=held?"Shaded band "+(b+1)+" of 5 · "+band+" omitted. Fit uses the other "+(21-steps[b+1]+steps[b])+" plotted pairs. Each line segment comes from a separate refit.":
    "The model was fitted to two published curves. The black squares are readings from the same study, taken directly from Figure 1b.";
  el("sensitivity").textContent="For the selected model with the Table 1 fit frozen, allowing each modulus reading to move by ±3 image pixels gives a joint RMS range of "+
    m.bounds[0].toFixed(2)+"–"+m.bounds[1].toFixed(2)+"%. This range describes image reading sensitivity only. It excludes biological variability and is not a confidence interval.";
  el("scores").innerHTML=Object.entries(d.models).map(([key,q])=>
    row(q.name,[q.table.rms.toFixed(2)+"%",q.held.rms.toFixed(2)+"%"],'data-on="'+(name===key)+'"')).join("");
  for(let j=0;j<3;j++) sweepChart(j,i,d.fig,fit,held);
}

function updateTime(){
  const t=Number(tslider.value), pct=el("pct").checked;
  const chart=el("memoryChart"), small=chart.getBoundingClientRect().width<460;
  const width=small?380:660, height=small?227:259, left=39,right=width-18,bottom=height-28;
  const x=s=>left+(right-left)*s/106,y=v=>bottom-(bottom-25)*v/(pct?105:2);
  const series=pct?d.retention:d.stress;
  const colors=[blue,rust,green];
  chart.setAttribute("viewBox","0 0 "+width+" "+height);
  chart.setAttribute("aria-label",(pct?"Percent of stress at 88 seconds":"Stress in pascals")+" versus seconds. Single, five and nine relaxation times. Values for the selected time are tabulated.");
  let html='<rect x="'+x(88)+'" y="25" width="'+(x(106)-x(88))+'" height="'+(bottom-25)+'" fill="#e6efeb"/>';
  for(const s of (small?[0,24,48,72,88,106]:[0,12,24,36,48,60,72,88,96,106])){
    html+=line(x(s),25,x(s),bottom)+text(x(s),bottom+20,s);
  }
  for(const k of (pct?[0,25,50,75,100]:[0,.5,1,1.5,2])){
    html+=line(x(0),y(k),x(106),y(k))+text(32,y(k)+4,k,"end");
  }
  html+=line(x(t),16,x(t),bottom,ink,1.6,"4 4");
  for(let i=0;i<series.length;i++) html+=trace(series[i].map((v,j)=>[x(j),y(v)]),colors[i],i===0?"6 4":"");
  for(let i=0;i<series.length;i++) html+=point(x(t),y(series[i][t]),4.5,colors[i]);
  chart.innerHTML=html;
  const short=["Single","Five times","Nine times"];
  el("values").innerHTML=short.map((name,j)=>row(name,[format(d.stress[j][t]),format(d.retention[j][t])+"%"])).join("");
  el("second").textContent=t+" s";
  tslider.setAttribute("aria-valuetext",t+" seconds");
  el("strain").textContent="Shear "+(d.shear[t].toFixed(6).replace(/0+$/,"").replace(/\.$/,""))+"%";
  const r=Math.max(0,Math.ceil(t/12)-1), h=t-12*r;
  el("phase").textContent=t===0?"Initial state":t===88?"End of the final ramp":t>88?"Final hold · "+(t-88)+" s":
    "Pass "+(r+1)+" · "+(h<=4?"ramp "+h+" s":"hold "+(h-4)+" s");
  for(const b of document.querySelectorAll("[data-t]")) b.setAttribute("aria-pressed",Number(b.dataset.t)===t?"true":"false");
}

function choose(input,i){
  input.value=String(bounds(i,Number(input.max)));
  if(input===fslider) updateFrequency();
  else updateTime();
}

function selectX(chart,input,left,margin){
  chart.addEventListener("click",event=>{
    const box=chart.getBoundingClientRect(), width=chart.viewBox.baseVal.width;
    const x=(event.clientX-box.left)*width/box.width;
    choose(input,Math.round((x-left)/(width-left-margin)*Number(input.max)));
  });
}

el("model").innerHTML=Object.entries(d.models).map(([key,m])=>'<option value="'+key+'">'+m.name+'</option>').join("");
el("plots").innerHTML=[0,1,2].map(panel).join("");
for(const id of ["model","table","held"]) el(id).addEventListener("change",updateFrequency);
fslider.addEventListener("input",updateFrequency);
el("prev").addEventListener("click",()=>choose(fslider,Number(fslider.value)-1));
el("next").addEventListener("click",()=>choose(fslider,Number(fslider.value)+1));
for(const id of ["pa","pct"]) el(id).addEventListener("change",updateTime);
tslider.addEventListener("input",updateTime);
for(const b of document.querySelectorAll("[data-t]")) b.addEventListener("click",()=>choose(tslider,Number(b.dataset.t)));
for(let j=0;j<3;j++) selectX(el("plot"+j),fslider,35,15);
selectX(el("memoryChart"),tslider,39,18);
window.addEventListener("resize",updateTime);
updateFrequency();
updateTime();
</script>
</body></html>
'''


def build(sweep, shear):
    data = json.dumps(study(sweep, shear), separators=(',', ':'), allow_nan=False)
    return PAGE.replace('__DATA__', data.replace('<', r'\u003c'))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('sweep', type=Path)
    parser.add_argument('shear', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    html = build(args.sweep, args.shear)
    with args.output.open('x', encoding='utf-8', newline='\n') as f:
        f.write(html)
