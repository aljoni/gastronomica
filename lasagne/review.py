#!/usr/bin/env python3
"""Build a self-contained recorded-section viewer from a verified paired reference.

python3 -B lasagne/review.py RUN_ROOT/reference Explore.html --refined RUN_ROOT/variants/grid4
"""
import argparse
import hashlib
import itertools
import json
import math
from pathlib import Path

import audit


def checked(path):
    settings = audit.config(path)
    audit.require(audit.verify_manifest(path) == 19, 'Expected the complete study recording')
    plan, count = audit.assembly(path, settings)
    audit.require(count == 8, 'Expected all source checkpoints')
    digest = hashlib.sha256((path/'SHA256SUMS').read_bytes()).hexdigest()
    return settings, plan, digest


def series(folder, p, plan, cooler):
    report, probes = audit.audit(folder, p, plan, cooler)
    balances = audit.rows(folder/('cool-balance.csv' if cooler else 'balance.csv'))
    cells = audit.rows(folder/('cool.csv' if cooler else 'cells.csv'))
    frames = []
    for time, rows in itertools.groupby(cells, key=lambda c: c['t']):
        b = next(balances)
        block = list(rows)
        audit.require(time == b['t'] and 0 <= time <= 2700, 'Sample time mismatch')
        # Each cell starts at the preceding upper face. Store doubles without display rounding.
        profile = [[c['hiMm'], c['tempC'], c['water']*100] for c in block]
        audit.require(all(0 < h <= 30 and 0 <= t <= 110 and 0 <= w <= 80 for h,t,w in profile),
                      'Revisit depth and field limits before building this viewer')
        layers = []
        for i, group in itertools.groupby(block, key=lambda c: int(c['layer'])):
            part = list(group)
            p0 = probes[time][i]
            water_g = 1000*math.fsum(c['kg']*c['water'] for c in part)
            gel = 100*p0['gel'] if plan[i]['starchKg'] else None
            layers.append([p0['tempC'], p0['water']*100, water_g, p0['thicknessMm'], gel,
                           part[0]['loMm'], part[-1]['hiMm']])
        audit.check(math.fsum(l[2] for l in layers), b['waterKg']*1000, 1e-8, 'Summed water')
        frames.append(dict(t=int(time), cells=profile, layers=layers, mean=b['meanC'], dish=b['dishC'],
                           grams=b['kg']*1000, water=b['waterKg']*1000, loss=b['netEvapKg']*1000))
    return dict(frames=frames, residuals=report['maxAbsResidual'], oven=160 if cooler else p['oven']), probes


def package(folder, refined):
    p, plan, digest = checked(folder)
    audit.require((p['oven'],p['grid'],p['bake'],p['rest'],p['dt'],p['collapse']) == (180,1,1800,900,.5,1),
                  'Expected 180/160 °C paired reference with 62 moving cells')
    hot, probes = series(folder,p,plan,False)
    cool, _ = series(folder,p,plan,True)
    audit.require(hot['frames'][0] == cool['frames'][0], 'Mismatched starting cells')
    sensitivity = None
    if refined:
        settings, layers, digest2 = checked(refined)
        audit.require(settings == dict(p,grid=4,dt=.25), 'Expected grid=4 dt=.25')
        _, more = audit.audit(refined,settings,layers,False)
        error = audit.compare(probes,more)['layerDifferences']['tempC']
        sensitivity = dict(top=error,source=digest2)
    return dict(runs=[hot,cool], counts=[int(row['cells']) for row in plan],
                source=digest, sensitivity=sensitivity)


PAGE = r'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'">
<title>The Art of Lasagne · Explore the recorded layers</title>
<style>
:root{color-scheme:dark;--paper:#fff2de;--pale:#c3c7c1;--line:#42484a;--ink:#131719;--panel:#1b2022;--gold:#ffbd65;--mint:#78d5bf}
*{box-sizing:border-box}
body{margin:0;background:var(--ink);color:var(--paper);font:16px/1.5 "Helvetica Neue",Arial,sans-serif;font-variant-numeric:tabular-nums}
main{max-width:1470px;margin:auto;padding:20px clamp(16px,4vw,68px) 48px}
h1,h2,h3,p{margin:0}
h1,h2,h3{font:normal clamp(26px,2.2vw,33px)/1.15 Georgia,serif;letter-spacing:-.015em}
h1{font-size:clamp(38px,4.1vw,63px);margin:.16em 0 .18em}
h1 i{font-weight:400}
p{max-width:82ch;color:var(--pale)}
.brand,.row,.meta,.controls,.switch,.timing,.pick,.setting,.pairs,.name,.probehead{display:flex;align-items:center;gap:12px}
.brand,.row,.timing,.name,.setting,.probehead{justify-content:space-between}
.brand,.kicker,th,.unit{color:var(--pale);font-weight:600;font-size:12px;letter-spacing:.12em;text-transform:uppercase}
.brand{padding:5px 0 14px;border-bottom:1px solid var(--line);flex-wrap:wrap}
.brand b{letter-spacing:.26em;color:var(--gold)}
.intro{display:flex;align-items:center;justify-content:space-between;gap:20px;padding:18px 0 22px}
.intro p{font-size:16px}.seal{max-width:215px;text-align:right;font-size:13px;color:var(--pale)}
section{border-top:1px solid var(--line);padding:23px 0}
button,select,input{font:inherit;accent-color:var(--gold)}
button,select{padding:8px 13px;color:var(--paper);border:1px solid var(--line);background:transparent;cursor:pointer;border-radius:6px;line-height:1.25}
button:hover,select:hover{border-color:var(--pale);background:#2a3235}
option{background:var(--panel)}
:focus-visible{outline:2px solid var(--gold);outline-offset:3px}
button[aria-pressed=true],#play{background:var(--gold);color:#241805;border-color:var(--gold);font-weight:600}
#play{min-width:88px}button:disabled{opacity:.45;cursor:default}
.timebox{padding:16px 20px 18px;background:var(--panel);border-radius:10px;border:1px solid var(--line);margin-bottom:24px}
#clock{font-size:28px;line-height:1.2;letter-spacing:.02em}
#phase{font-size:15px;color:var(--gold)}
.meta{gap:20px;line-height:1.2}
.controls{gap:7px;flex-wrap:wrap}
.controls button,.pick button,.switch button{font-size:14px}
#position{display:block;width:100%;margin:13px 0 2px;cursor:ew-resize}
.scale{position:relative;font-size:13px;color:var(--pale);height:20px}
.scale span{position:absolute;top:0}.scale span:nth-child(2){left:66.67%;transform:translateX(-50%)}.scale span:last-child{right:0}
.row{flex-wrap:wrap;margin-bottom:14px}
.switch{gap:4px}
.stage{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1fr) minmax(315px,1.08fr);gap:16px}
.graph,.probe{background:var(--panel);border:1px solid var(--line);border-radius:9px;padding:16px;min-width:0}
.hot{color:var(--gold)}.cool{color:var(--mint)}
.setting .kicker{letter-spacing:.06em;font-size:11px}
.setting b{font:normal 28px Georgia,serif}
.setting{margin-bottom:8px}
.kpis{display:grid;grid-template-columns:repeat(3,1fr);gap:4px}
.kpis strong{font-size:17px;display:block;font-weight:500}
.kpis span{font-size:12px;color:var(--pale)}
svg{display:block;width:100%;height:auto;overflow:visible;font:14px "Helvetica Neue",Arial,sans-serif;fill:var(--pale)}
svg text{pointer-events:none}
svg[data-section] rect[data-layer]{cursor:crosshair}
svg[data-section] rect[data-layer]:hover{stroke:white;stroke-width:1.4px}
#history{cursor:ew-resize}
.pick{gap:6px;margin-top:10px}
.pick select{flex:1;min-width:0;font-size:15px}
.hint{font-size:13px;line-height:1.45}
.probehead .kicker{color:var(--gold)}
#reading{font-size:14px;margin:10px 0 8px}
#reading td{padding:5px 0}
#reading th{padding:5px 0;font-size:12px;letter-spacing:.05em}
#reading td:first-child{font-size:13px;color:var(--pale)}
.keynote{font-size:14px;margin:14px 0}
.unit{font-size:11px;letter-spacing:.06em}
table{border-collapse:collapse;width:100%;text-align:right;line-height:1.4}
th,td{padding:10px 0 10px 8px;border-bottom:1px solid var(--line)}
th:first-child,td:first-child{text-align:left;padding-left:0}
th{font-size:12px;letter-spacing:.06em}
tbody tr:last-child td{border-bottom:0}
td:nth-child(2),td:nth-child(3){color:var(--gold)}
td:nth-child(4),td:nth-child(5){color:var(--mint)}
#reading td:nth-child(3){color:var(--mint)}
.pairs{display:grid;grid-template-columns:1.04fr 1fr;align-items:start;gap:clamp(24px,4vw,76px);margin-top:20px}
.account button{font-size:14px;padding:4px 10px;border:none}
.account span{font-size:13px}
.account tr.active{background:#293435}
.account tr.total{font-weight:600;border-top:2px solid var(--line)}
.account td{font-size:15px}
.callout{font:normal 24px/1.35 Georgia,serif;color:var(--paper);margin:10px 0 20px}
.note{border-left:2px solid var(--mint);padding-left:20px}.note p+p{margin-top:14px}
details{padding:18px 0}
summary{cursor:pointer;font-size:19px;color:var(--paper);font-weight:500}
details p{margin:12px 0;max-width:100ch}
footer{font-size:14px;color:var(--pale);border-top:1px solid var(--line);padding-top:18px}
code{overflow-wrap:anywhere;font-size:13px}
@media(max-width:1100px){
 .stage{grid-template-columns:1fr 1fr}.probe{grid-column:1/-1;display:grid;grid-template-columns:1fr 1fr;gap:22px}
 .pairs{grid-template-columns:1fr}.timing,.meta{flex-wrap:wrap}
 .graph svg{max-width:430px;margin:auto}.seal{display:none}
}
@media(max-width:700px){
 .intro{padding:12px 0 18px}.stage,.probe{grid-template-columns:1fr}
 .meta{gap:8px}.timebox{padding:12px}.controls{gap:5px}.controls button{padding:7px 8px;font-size:13px}
 #play{min-width:66px}.scale{font-size:11px}.brand{font-size:10px}.graph,.probe{padding:13px}
 .row{gap:8px}#reading td,td,th{font-size:13px}th{font-size:10px;letter-spacing:.01em}
 .account td,.account button{font-size:13px}.account button{padding:5px 4px}th,td{padding-left:3px}
 .account span{font-size:11px}.probe{gap:12px}.kpis strong{font-size:16px}
}
</style>
</head>
<body>
<main>
<header class="brand"><b>Gastronomica</b><span>Recorded experiment &nbsp; / &nbsp; 01 &nbsp;–&nbsp; 21 layers</span></header>
<div class="intro"><div>
<h1><i>The Art of Lasagne</i></h1>
<p>One starting stack, two ovens. Follow the same layer as it gains water, heats and cools.</p>
</div><div class="seal">Offline numerical viewer<br>Experimental model<br>No food safety assessment</div></div>
<noscript>Enable local JavaScript to inspect the embedded numerical recording.</noscript>
<div class="timebox">
<div class="timing">
<div class="meta"><output id="clock" for="position">30:00</output><span id="phase"></span></div>
<div class="controls">
<button type="button" id="play" title="Eight recorded samples per second">Play</button>
<button type="button" id="back" aria-label="Back 10 simulated seconds">−10 s</button>
<button type="button" id="step" aria-label="Forward 10 simulated seconds">+10 s</button>
<button type="button" id="start">Assembly</button>
<button type="button" id="exit">Oven exit</button>
<button type="button" id="end">After rest</button>
</div></div>
<input type="range" id="position" aria-label="Simulated time" min="0" max="270" step="1" value="180">
<div class="scale"><span>0 min</span><span>30 min · removal</span><span>45 min</span></div>
</div>
<div class="row"><h2>A moving section</h2>
<div class="switch" role="group" aria-label="Displayed field">
<button id="thermal" aria-pressed="true">Temperature</button>
<button id="water" aria-pressed="false">Water fraction</button>
</div></div>
<div class="stage">
<div class="graph">
<div class="setting"><b class="hot">180 °C</b><span class="kicker">Oven setting</span></div>
<div class="kpis" id="stats0"></div>
<svg id="slice0" data-section="0" viewBox="0 0 370 345" role="img" aria-label="180 degree oven recorded section"></svg>
</div>
<div class="graph">
<div class="setting"><b class="cool">160 °C</b><span class="kicker">Oven setting</span></div>
<div class="kpis" id="stats1"></div>
<svg id="slice1" data-section="1" viewBox="0 0 370 345" role="img" aria-label="160 degree oven recorded section"></svg>
</div>
<div class="probe">
<div><div class="probehead"><span class="kicker">Material probe</span><span class="hint">Bottom → top</span></div>
<div class="pick">
<button id="lower" aria-label="Select lower layer">↓</button>
<select id="layer" aria-label="Material layer"></select>
<button id="higher" aria-label="Select higher layer">↑</button>
</div>
<table id="reading" aria-label="Selected layer measurements"></table></div>
<div><div class="name"><span class="unit" id="traceTitle"></span><span class="hint">Minutes</span></div>
<svg id="history" viewBox="0 0 360 172" role="img" aria-label="Layer history in both ovens"></svg>
<p class="hint"><span class="hot">━━ 180 °C</span> &nbsp; <span class="cool">┄┄ 160 °C</span> &nbsp; · &nbsp; Select a time on the trace.</p></div>
</div></div>
<p class="keynote">Choose a layer on either section or in the probe. The coloured strip and stepped line show each cell’s value at its actual height. White edges bracket the selected layer. The grey divisions follow material boundaries.</p>
<section>
<h2>Where did the water go?</h2>
<div class="pairs">
<div><table class="account" aria-label="Water in each sheet in grams">
<thead><tr><th>Water · g</th><th colspan="2" class="hot">180 °C</th><th colspan="2" class="cool">160 °C</th></tr>
<tr><th>From base</th><th>Now</th><th>Change</th><th>Now</th><th>Change</th></tr></thead>
<tbody id="sheets"></tbody></table>
<p class="hint">Change is measured from assembly. Positive values mean a net water gain. Select a sheet to see its full history.</p></div>
<div class="note"><div class="kicker">At the selected time</div>
<p id="finding" class="callout"></p>
<div id="transfer"></div>
<p class="hint">Vapour can leave the column while water moves between its layers. Net changes cannot identify which molecules crossed a particular interface.</p></div>
</div>
</section>
<details>
<summary>How to read the evidence and its limits</summary>
<p>Each setting has 271 samples at 10 s intervals. Play advances eight recorded samples per second of viewing time. The trace joins samples with straight lines. The probe and diagrams always use an actual sample. The 30 × 20 cm footprint stays fixed. The 1 mm stainless base remains attached during the 15-minute rest at 22 °C.</p>
<p>The 62 cells follow a one-dimensional column. Temperature means use local heat capacity. Sheet moisture is water divided by current wet mass. Gel is the starch-weighted estimated fraction of starch gelatinised. An em dash indicates no starch inventory. Sheets count from the bottom above a thin base of ragù.</p>
<p>Water gain and loss change cell thickness. The assumed interfacial mobility has no matched measurement for these materials. The model can vent steam directly from deep cells. Estimated condensed volume slightly exceeds geometric volume in some cells, where the model sets gas porosity to zero. The column omits edges, lateral flow and knife mechanics.</p>
<p id="uncertainty"></p>
<p id="balance"></p>
<p>This viewer reads embedded data only. It does not advance the simulation. The research checkout includes the equations and independent checks in <code>lasagne/Layers.md</code> and <code>lasagne/audit.py</code>.</p>
<p id="hash"></p>
</details>
<footer>Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.<br>Experimental research software. These results cannot establish food safety or suitability for consumption.</footer>
</main>
<script id="recording" type="application/json">__DATA__</script>
<script>
'use strict';
const D=JSON.parse(document.getElementById('recording').textContent);
const $=id=>document.getElementById(id);
const runs=D.runs, keys=['hot','cool'], accent=['#ffbd65','#78d5bf'];
const paths=[['353e70','536c99','ce936b','ffca6b','d45933'],['3b284b','464574','327587','40a48e','abedc3']];
const names=['Ragù · base'], sheets=[], cellLayer=[];
for(let j=1;j<=5;j++){
  sheets.push(names.length);
  names.push('Sheet '+j,'Ragù '+j,'Béchamel '+j,'Grated curd '+j);
}
D.counts.forEach((n,i)=>{for(let j=0;j<n;j++)cellLayer.push(i);});
const unit=f=>f?'%':'°C', cap=f=>f?80:110;
const fmt=(x,k=1)=>x.toFixed(k).replace('-','−');
const sign=x=>Math.abs(x)<.005?'0.00':(x>0?'+':'')+fmt(x,2);
const stamp=s=>[Math.floor(s/60),s%60].map(x=>String(x).padStart(2,'0')).join(':');
let index=180, layer=1, field=0, timer=null;
const frame=(run,i=index)=>runs[run].frames[i];
const text=(x,y,s,anchor='middle',extra='')=>'<text x="'+x+'" y="'+y+'" text-anchor="'+anchor+'" '+extra+'>'+s+'</text>';
const line=(x,y,x2,y2,col='#485053',width=1,extra='')=>'<line x1="'+x+'" y1="'+y+'" x2="'+x2+'" y2="'+y2+'" stroke="'+col+'" stroke-width="'+width+'" '+extra+'/>';
function fill(f,v){
  const p=4*v/cap(f), i=Math.min(3,Math.floor(p));
  return 'rgb('+[0,2,4].map(j=>{
    const a=parseInt(paths[f][i].slice(j,j+2),16), b=parseInt(paths[f][i+1].slice(j,j+2),16);
    return Math.round(a+(b-a)*(p-i));
  }).join(',')+')';
}
function drawSection(r){
  const f=frame(r), h=f.cells[f.cells.length-1][0], L=f.layers[layer];
  $('stats'+r).innerHTML=[[fmt(f.mean)+' °C','Mean'],[fmt(h,2)+' mm','Depth'],[fmt(f.loss)+' g','Water lost']]
    .map(([v,k])=>'<div><strong>'+v+'</strong><span>'+k+'</span></div>').join('');
  const X=v=>121+231*v/cap(field), Y=z=>289-8.4*z;
  let s=text(32,23,'mm','end')+text(352,23,field?'Water by mass · %':'Temperature · °C','end');
  for(let d=0;d<=30;d+=5)s+=line(42,Y(d),352,Y(d))+text(32,Y(d)+5,d,'end');
  for(let v=0;v<=cap(field);v+=cap(field)/4){
    s+=line(X(v),Y(30),X(v),Y(0))+text(X(v),311,v);
  }
  let points=[], lo=0, hits='';
  f.cells.forEach((c,i)=>{
    const j=cellLayer[i], hi=c[0], v=c[1+field], top=Y(hi), bottom=Y(lo);
    s+='<rect x="43" width="65" y="'+top+'" height="'+(bottom-top+.12)+'" fill="'+fill(field,v)+'"/>';
    points.push(X(v)+','+bottom,X(v)+','+top);
    if(i===f.cells.length-1 || cellLayer[i+1]!==j){
      s+=line(43,top,352,top,'#80847f',.7,'opacity=".66"');
    }
    lo=hi;
  });
  s+='<polyline points="'+points.join(' ')+'" stroke="'+accent[r]+'" fill="none" stroke-width="2.6" stroke-linejoin="round"/>';
  s+='<rect x="41" y="'+Y(L[6])+'" width="313" height="'+(Y(L[5])-Y(L[6]))+'" stroke="#fff2de" stroke-width="1.4" fill="#fff2de" fill-opacity=".08"/>';
  f.layers.forEach((l,j)=>{
    hits+='<rect x="42" width="312" y="'+Y(l[6])+'" height="'+(Y(l[5])-Y(l[6]))+'" fill="transparent" data-layer="'+j+'"><title>'+names[j]+' · '+fmt(l[field],2)+' '+unit(field)+'</title></rect>';
  });
  s+=text(42,335,'Dish · '+fmt(f.dish)+' °C','start')+text(352,335,'Height from base','end');
  $('slice'+r).innerHTML=s+hits;
}
function trace(){
  const X=t=>38+309*t/2700, Y=v=>136-116*v/cap(field);
  const t=frame(0).t;
  let s='<rect x="'+X(1800)+'" width="103" y="20" height="116" fill="#263937"/>';
  for(let v of [0,cap(field)/2,cap(field)])s+=line(38,Y(v),347,Y(v))+text(31,Y(v)+5,v,'end');
  for(let minute of [0,10,20,30,40,45])s+=text(X(minute*60),158,minute);
  s+=text(X(2250),13,'Rest');
  runs.forEach((run,r)=>{
    const xy=run.frames.map(d=>X(d.t)+','+Y(d.layers[layer][field])).join(' ');
    s+='<polyline points="'+xy+'" stroke="'+accent[r]+'" stroke-width="2.8" fill="none" stroke-linejoin="round" '+(r?'stroke-dasharray="6 4"':'')+'/>';
  });
  s+=line(X(t),20,X(t),136,'#fff2de',1.3);
  for(let r=0;r<2;r++)s+='<circle cx="'+X(t)+'" cy="'+Y(frame(r).layers[layer][field])+'" r="'+(5-r*2)+'" fill="'+accent[r]+'" stroke="#16191a"/>';
  $('history').innerHTML=s;
  $('traceTitle').textContent=(field?'Water':'Temperature')+' · '+unit(field);
}
function readout(){
  const rows=[['Height · mm',l=>fmt(l[5],2)+'–'+fmt(l[6],2)],['Thickness · mm',l=>fmt(l[3],3)],
    ['Mean · °C',l=>fmt(l[0],2)],['Water · %',l=>fmt(l[1],2)],['Water · g',l=>fmt(l[2],2)],
    ['Gel · %',l=>l[4]===null?'—':fmt(l[4],1)]];
  $('reading').innerHTML='<thead><tr><th>Layer '+(layer+1)+'</th><th class="hot">180 °C</th><th class="cool">160 °C</th></tr></thead><tbody>'+
    rows.map(([label,get])=>'<tr><td>'+label+'</td>'+runs.map((_,r)=>'<td>'+get(frame(r).layers[layer])+'</td>').join('')+'</tr>').join('')+'</tbody>';
}
function pasta(f){return sheets.reduce((x,j)=>x+f.layers[j][2],0);}
function account(){
  let s='';
  for(let j of [...sheets,-1,-2]){
    const name=j<0?(j===-1?'All sheets':'Whole dish'):'<button data-sheet="'+j+'">'+names[j]+'</button>';
    const g=f=>j>=0?f.layers[j][2]:j===-1?pasta(f):f.water;
    s+='<tr class="'+(j<0?'total':layer===j?'active':'')+'"><td>'+name+'</td>';
    for(let r=0;r<2;r++){
      const here=g(frame(r));
      s+='<td>'+fmt(here,2)+'</td><td>'+sign(here-g(frame(r,0)))+'</td>';
    }
    s+='</tr>';
  }
  $('sheets').innerHTML=s;
  const difference=frame(0).loss-frame(1).loss;
  $('finding').textContent=index===0?'The two stacks start with identical water inventories.':
    Math.abs(difference)<.005?'Net water losses agree within 0.005 g.':
    'The '+(difference>0?'180':'160')+' °C run has lost '+fmt(Math.abs(difference),2)+' g more water.';
  const start=index>180?180:0;
  $('transfer').innerHTML=runs.map((run,r)=>{
    const inc=pasta(frame(r))-pasta(frame(r,start));
    const loss=frame(r,start).water-frame(r).water;
    return '<p><b class="'+keys[r]+'">'+run.oven+' °C</b> &nbsp; Since '+(start?'removal':'assembly')+
      ', all sheets '+sign(inc)+' g, whole dish '+sign(-loss)+' g.</p>';
  }).join('');
}
function render(){
  const t=frame(0).t;
  $('clock').textContent=stamp(t);
  $('phase').textContent=t===0?'Assembly':t===1800?'Oven exit':t===2700?'After rest':t<1800?'Baking':'Resting at 22 °C';
  $('position').value=index;
  $('position').setAttribute('aria-valuetext',stamp(t)+' · '+$('phase').textContent);
  $('layer').value=layer;
  $('lower').disabled=layer===0;
  $('higher').disabled=layer===20;
  $('back').disabled=!index;
  $('step').disabled=index===270;
  $('water').setAttribute('aria-pressed',String(field===1));
  $('thermal').setAttribute('aria-pressed',String(field===0));
  drawSection(0);drawSection(1);trace();readout();account();
}
function stop(){
  if(timer!==null)clearInterval(timer);
  timer=null;$('play').textContent='Play';
}
function seek(i){
  stop();index=Math.min(270,Math.max(0,Math.round(i)));render();
}
function probe(i){
  layer=Math.min(20,Math.max(0,i));render();
}
function jump(e){
  const target=e.target.closest('[data-layer]');
  if(target)probe(Number(target.dataset.layer));
}
$('slice0').addEventListener('click',jump);
$('slice1').addEventListener('click',jump);
$('history').addEventListener('click',e=>{
  const chart=$('history'), pt=chart.createSVGPoint();
  pt.x=e.clientX;pt.y=e.clientY;
  seek((pt.matrixTransform(chart.getScreenCTM().inverse()).x-38)*270/309);
});
$('sheets').addEventListener('click',e=>{
  const target=e.target.closest('[data-sheet]');
  if(target){probe(Number(target.dataset.sheet));$('layer').focus();}
});
$('layer').innerHTML=names.map((n,i)=>'<option value="'+i+'">'+String(i+1).padStart(2,'0')+' · '+n+'</option>').join('');
$('layer').addEventListener('change',()=>probe(Number($('layer').value)));
$('position').addEventListener('input',()=>seek(Number($('position').value)));
for(const [k,i] of [['start',0],['exit',180],['end',270]])$(k).addEventListener('click',()=>seek(i));
$('lower').addEventListener('click',()=>probe(layer-1));
$('higher').addEventListener('click',()=>probe(layer+1));
$('back').addEventListener('click',()=>seek(index-1));
$('step').addEventListener('click',()=>seek(index+1));
$('thermal').addEventListener('click',()=>{field=0;render();});
$('water').addEventListener('click',()=>{field=1;render();});
$('play').addEventListener('click',()=>{
  if(timer!==null){stop();return;}
  if(index===270)seek(0);
  $('play').textContent='Pause';
  timer=setInterval(()=>{index++;render();if(index===270)stop();},125);
});
document.addEventListener('visibilitychange',()=>{if(document.hidden)stop();});
if(D.sensitivity){
  const q=D.sensitivity.top;
  $('uncertainty').textContent='Spatial sensitivity matters. Moving from 62 cells at 0.5 s to 248 cells at 0.25 s changed the 180 °C run’s '+names[q.layer]+
    ' mean by '+sign(q.largestSignedDifference)+' °C at '+stamp(q.second)+', the largest layer-mean shift in that comparison. Surface histories remain uncertain.';
}else $('uncertainty').textContent='Temperature and water histories in the outermost layers remain sensitive to cell resolution.';
$('balance').textContent='Across both sampled runs, the largest recomputed residuals were '+
  Math.max(...runs.map(d=>d.residuals.massKg)).toExponential(2)+' kg in mass and '+
  Math.max(...runs.map(d=>d.residuals.combinedJ)).toExponential(2)+' J in food plus base energy. Numerical balance alone cannot establish physical accuracy.';
$('hash').innerHTML='Reference manifest SHA-256<br><code>'+D.source+'</code>'+
  (D.sensitivity?'<br>Refined manifest SHA-256<br><code>'+D.sensitivity.source+'</code>':'');
render();
</script>
</body>
</html>
'''


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('reference',type=Path)
    parser.add_argument('output',type=Path)
    parser.add_argument('--refined',type=Path)
    args = parser.parse_args()
    data = package(args.reference,args.refined)
    payload = json.dumps(data,ensure_ascii=True,allow_nan=False,separators=(',',':'))
    audit.require('<' not in payload, 'Only numerical recording data expected')
    with args.output.open('xb') as dest:
        dest.write(PAGE.replace('__DATA__',payload).encode('utf-8'))


if __name__ == '__main__':
    main()
