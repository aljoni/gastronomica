"""Render the recorded Lipids VII confined-column comparisons as one offline HTML file."""
from argparse import ArgumentParser
import json
from math import fsum, isfinite
from pathlib import Path

CASES = ('base','restricted','sealed','drained','fixed','constant','layered','scaled',
         'calibrated','stiff','flat','lessPore','narrow')
SCALARS = 't load u liquid pw stored bath out G work elastic drag loss errV errW'.split()
FIELDS = dict(e=32,p=32,q=33,r=32)


def records(root):
    """Accept the fixed demonstration protocol only. Exclude paths and unrelated metadata."""
    results = {}
    for case in CASES:
        path = root / case
        audit = json.loads((path/'audit.json').read_text(encoding='utf-8'))
        if (audit['model'],audit['case'],audit['n'],audit['dt'],audit['switch_s'],audit['percent']) != (
                'VII.column.1',case,32,.25,60,10 if case=='restricted' else 100):
            raise ValueError('Unexpected protocol in '+case)
        if not (0 <= audit['maxVolumeError'] < 1e-15 and 0 <= audit['maxWorkError'] < 1e-11):
            raise ValueError('Column ledger failure in '+case)
        phi = 0.75 if case=='lessPore' else .941
        series = []
        with (path/'frames.jsonl').open(encoding='utf-8') as f:
            for j,line in enumerate(f):
                row = json.loads(line)
                data = {key:float(row[key]) for key in SCALARS}
                if data['t']!=j*5 or not all(map(isfinite,data.values())):
                    raise ValueError('Missing or invalid scalar in '+case)
                for key,n in FIELDS.items():
                    vals = list(map(float,row[key]))
                    if len(vals)!=n or not all(map(isfinite,vals)):
                        raise ValueError('Invalid field in '+case)
                    data[key] = vals
                if not (min(data['e'])>=0 and max(data['e'])<phi and min(data['r'])>0 and
                        abs(data['u']-fsum(data['e'])*.004/32)<1e-14 and
                        abs(data['liquid']-fsum(phi-e for e in data['e'])*4e-7/32)<1e-15 and
                        abs(data['errV'])<1e-15 and abs(data['errW'])<1e-11):
                    raise ValueError('Inconsistent geometry or ledger in '+case)
                series.append(data)
        if len(series)!=73:
            raise ValueError('Incomplete history in '+case)
        results[case] = series
    return json.dumps(results,separators=(',',':'),allow_nan=False)


PAGE = """<!doctype html>
<html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Confined column · Gastronomica Lipids VII</title>
<style>
:root{font:15px/1.45 system-ui,sans-serif;color:#f4f4ed;background:#0c191f;color-scheme:dark;
--a:#64e1c4;--b:#ffc478;--muted:#b7cbd4;--line:#34505d;--panel:#152933}
*{box-sizing:border-box}
body{max-width:1470px;margin:auto;padding:1.5rem 3vw 2.5rem;font-variant-numeric:tabular-nums}
header,section,footer,main,aside,details{margin-top:.8rem}header{margin-top:0}
header,.row,nav,.wide{display:flex;gap:.6rem;align-items:center;flex-wrap:wrap}
header,.wide{justify-content:space-between}
h1{font:normal clamp(31px,3.2vw,46px)/1.16 Georgia,serif;margin:6px 0}
h2{font:500 1.1rem/1.3 system-ui;margin:0}
b.kicker,.tag{font-weight:650;font-size:.77rem;letter-spacing:.14em;text-transform:uppercase;color:var(--a)}
p{margin:.45rem 0;color:var(--muted)}small,.minor,summary{font-size:.87rem;color:var(--muted)}
nav{margin-top:12px}#branch:empty{display:none}
#branch:not(:empty){border:1px solid var(--line);border-radius:.7rem;padding:.8rem;margin-top:.7rem}
main,.pair{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:.85rem}
article,section,details{border:1px solid var(--line);border-radius:14px;background:var(--panel);
padding:1rem 1.12rem;min-width:0}
button,select,input[type=number]{font:inherit;background:#213d49;color:inherit;
border:1px solid #496771;padding:.37rem .55rem;border-radius:7px;max-width:100%;min-width:0}
button,select,summary,input{cursor:pointer}button:hover,select:hover{background:#32576a}
:focus-visible{outline:2px solid var(--a);outline-offset:2px}
label{color:var(--muted);font-size:.92rem}
#clock{font-size:1.25rem;min-width:58px;text-align:right}input[type=range]{accent-color:var(--a);flex:auto;min-width:100px}
section .wide+.row{margin-top:.4rem}
#play{color:#0b2526;background:var(--a);font-weight:650;min-width:72px}
.pair article{padding:.7rem 1rem}.pair select{flex:1;font-size:1rem}
.pair p{font-size:.9rem;margin-bottom:0}
.a{color:var(--a)}.b{color:var(--b)}
canvas{width:100%;display:block;cursor:crosshair}
#strips{height:161px}#plot{height:222px}
#measure{max-width:100%}
table{border-collapse:collapse;width:100%;font-size:.92rem}
td,th{text-align:right;padding:.38rem 0;border-bottom:1px solid var(--line);white-space:nowrap}
th{color:var(--muted);font-weight:500}td:first-child,th:first-child{text-align:left}
td:nth-child(2),th:nth-child(2){color:var(--a)}
td:nth-child(3),th:nth-child(3){color:var(--b)}
td button{padding:1px 6px;border:1px solid transparent;background:transparent;text-align:left;border-radius:4px}
tr.active{background:#264652}tr.active td button{font-weight:620}
.scroll{overflow-x:auto}td:not(:first-child){padding-left:.5rem}
.legend{display:flex;align-items:center;gap:.45rem;font-size:.85rem;color:var(--muted);min-height:1.7rem}
#ramp{height:9px;flex:1;border-radius:5px}
#numbers{padding:.4rem 0;font-size:1.01rem}
#numbers b{font-weight:590}
#tip{min-height:2.7rem}
details p{max-width:105ch}
@media(max-width:1000px){main{grid-template-columns:minmax(0,1fr)}#tip{min-height:auto}}
@media(max-width:680px){body{padding:1rem .75rem}.pair{grid-template-columns:minmax(0,1fr)}
article,section,.pair article{padding:.8rem}
button,select{font-size:.91rem}table{font-size:.83rem}h2{font-size:1rem}
#numbers{font-size:.92rem}#plot{height:185px}
table,thead,tbody{display:block}tr{display:grid;grid-template-columns:repeat(3,minmax(0,1fr))}
th:first-child{display:none}th,td{padding:.3rem .1rem;white-space:normal}
td:first-child{grid-column:1/-1;border-bottom:0;padding-bottom:0}
td button{padding:0}tr td:nth-child(2),tr th:nth-child(2){text-align:left}
td:not(:first-child){padding-left:0}}
</style>
<header><div><b class="kicker">Gastronomica · Lipids VII / Confined column</b>
<h1>Can the outlet mimic the material?</h1>
<p>One liquid in a fully saturated specimen. Compare predictions at the same simulated time.</p></div>
<button id="download">Export comparison · CSV</button></header>
<nav><small>Try a comparison</small><button id="valve">Throttle the outlet</button>
<button id="pressure">Hidden pressure</button><button id="inventory">Hidden inventory</button>
<button id="unload">Flow reversal</button></nav>
<aside class="pair">
<article><div class="row"><b class="a">A</b><select id="left" aria-label="Experiment A"></select></div><p id="descA"></p></article>
<article><div class="row"><b class="b">B</b><select id="right" aria-label="Experiment B"></select></div><p id="descB"></p></article>
</aside>
<div id="branch"></div>
<section><div class="wide"><div class="row">
<button id="play">Play</button><button id="start">Rewind</button>
<select id="rate" aria-label="Playback speed"><option value="1">1×</option><option value="4">4×</option>
<option value="12" selected>12×</option><option value="24">24×</option><option value="60">60×</option></select>
<strong id="clock"></strong><span id="stage"></span></div>
<small id="status">Recorded playback · 5 s sampling · 0.25 s solver step</small></div>
<div class="row"><button id="prev">−5 s</button>
<input id="time" type="range" min="0" max="360" step="5" value="120" aria-label="Time in simulated seconds">
<button id="next">+5 s</button></div></section>
<main><article>
<div class="wide"><h2>Axial fields</h2><select id="field" aria-label="Displayed axial field"></select></div>
<canvas id="strips" aria-label="Two axial fields with shared position scale and selected material cell"></canvas>
<div class="legend"><span id="low"></span><span id="ramp"></span><span id="high"></span></div>
<div class="wide">
<select id="axis" aria-label="Geometry"><option value="x">Current x · mm</option><option value="X">Reference X · mm</option></select>
<label>Cell <input id="cell" type="number" min="0" max="31" step="1" value="28"></label>
</div>
<p id="position" class="minor"></p><small>Pick the same material cell on either strip. Shared scale across both histories. Faces and displacements are indexed by cell. End gaps show shortening in x.</small>
</article><article>
<div class="wide"><h2>History</h2><select id="measure" aria-label="Comparison history"></select></div>
<canvas id="plot" aria-label="Recorded values versus simulated seconds"></canvas>
<div id="numbers" class="wide"></div><p id="tip" class="minor"></p>
</article>
<article><div class="wide"><h2 id="localTitle">Probe</h2><span class="minor">Choose a row to plot</span></div>
<div class="scroll"><table id="local"></table></div></article>
<article><div class="wide"><h2>Boundary and vessel</h2><span class="minor">B − A at the same time</span></div>
<div class="scroll"><table id="whole"></table></div></article>
</main>
<section><div class="wide"><h2>Work and residuals</h2><small>Cumulative mechanical accounts · Isothermal solver</small></div>
<div class="scroll"><table id="ledger"></table></div></section>
<details><summary>What is calculated? What is uncertain?</summary>
<p>The specimen starts at 4 mm long with 100 mm² area. The wall at X = 0 is sealed. The piston at X = 4 mm exchanges liquid with a chamber or an ideal drain. Compression and shortening are positive. Flow is positive towards the piston and onward to the bath. Negative values indicate return. A negative gauge pressure is relative to the bath.</p>
<p>The nonlinear confined law and strain-dependent hydraulic mobility use research parameters. Apparatus and load variations are controlled assumptions. Scaled and calibrated cases change the load itself. Comparisons are sensitivity tests. No measurement errors, confidence bounds, independently validated tissue properties, thermal effects, lipid phases or unrestricted 3D deformation are supplied here.</p>
<p>Pressure, strain, load, volumetric flow rates and cumulative accounts come from the recorded solver. Stress, cell volumes, porosity, locations and displacement are derived from those values. Face rates refer to the solver step ending at the displayed time. Five-second samples can miss short transients. Points are recorded states with no interpolation. An empty strip beyond the piston represents the change in length only.</p>
<p>In the baseline apparatus there are 30 µL in the chamber before loading. Stored volume denotes a change from this stock. Bath exchange is signed and cumulative. A prescribed zero-pressure drain bypasses the chamber. Integration loss records the discrete work balance term separately from hydraulic dissipation. See the research notebook for the parameter sources, alternative assumptions and verification.</p>
</details>
<footer><small>Experimental research · Computation and derived diagnostics · No independent physical validation</small></footer>
<script>
(()=>{
'use strict';
const histories=__RECORDS__;
const cases={
 base:['Reference apparatus','Compliant chamber. The piston ramps to 7.5 kPa, holds, then unloads to 2.9 kPa.'],
 restricted:['Throttled outlet','Outlet conductance drops to 10% after 60 s. The loading and material remain unchanged.'],
 sealed:['Closed outlet','Liquid can enter the chamber. The bath connection stays closed.'],
 drained:['Ideal drain','The piston drains directly to zero gauge pressure. No chamber.'],
 fixed:['Fixed hydraulic length','Flow resistance uses the reference length. The material and pore volumes still change.'],
 constant:['Low constant mobility','Constant hydraulic mobility of 1.84 × 10⁻¹² m²/(Pa s).'],
 layered:['Stiffer outer quarter','The last eight cells have 1.5× the stiffness and half the initial mobility.'],
 scaled:['Scaled pressures','Load, stiffness and resistances doubled. Chamber compliance halved. Volumes can coincide.'],
 calibrated:['Scaled · outlet reset','Scaled case with reference outlet conductance restored after 60 s.'],
 stiff:['Stiffer chamber','Chamber compliance halved at reference loading.'],
 flat:['High constant mobility','Initial porosity 94.1%. Constant hydraulic mobility of 9.78 × 10⁻¹² m²/(Pa s).'],
 lessPore:['Less pore space','Initial porosity 75%. Same constant mobility as the high constant case.'],
 narrow:['Narrow inlet','Chamber inlet resistance increased fourfold.']
};
const $=id=>document.getElementById(id),els=[$('left'),$('right')];
const keys=()=>els.map(e=>e.value),frame=()=>+$('time').value/5;
let cell=28,timer;
const stats={
 p:['Pore pressure','kPa','Gauge pressure at the cell, relative to the bath.'],
 stress:['Effective stress','kPa','Applied compressive stress minus local pore pressure.'],
 strain:['Compression','%','Shortening of this interval relative to its initial length.'],
 disp:['Displacement','µm','Right face x − X. The negative sign indicates motion towards the sealed wall.'],
 void:['Local porosity','%','Current pore fraction from the local shortening and initial porosity.'],
 water:['Cell liquid','µL','Mobile liquid in this material interval. No separate lipid or trapped phase.'],
 flow:['Right face flow','µL/s','Signed liquid volume rate through the cell’s right face. The final face leads to the chamber or drain.'],
 intake:['Left face flow','µL/s','Signed rate at the cell’s left face. The sealed end has zero flux.'],
 res:['Half resistance','Pa s/m³','Half-cell hydraulic resistance from the previous solver state.'],
 load:['Applied stress','kPa','Prescribed compressive load per unit area.'],
 u:['Shortening','µm','Inward piston displacement. The sealed wall stays fixed.'],
 liquid:['Specimen liquid','µL','Full specimen liquid volume. Initial inventory changes in the lower porosity case.'],
 pw:['Chamber pressure','kPa','Relative to bath pressure. An ideal drain imposes zero.'],
 stored:['Chamber ΔV','µL','Change from the initial chamber stock. A negative value means some initial stock has left.'],
 bath:['Bath exchange','µL','Net signed volume delivered to the external bath. Re-entry reduces this total.'],
 out:['Bath rate','µL/s','The bath can return liquid during unloading. A sealed outlet prevents bath exchange.'],
 G:['Outlet conductance','µL/(s kPa)','Prescribed conductance to the bath. The ideal drain bypasses this element.'],
 work:['External work','µJ','Net signed work supplied by the piston.'],
 elastic:['Stored energy','µJ','Recoverable skeleton and chamber energy.'],
 drag:['Hydraulic loss','µJ','Dissipation in the specimen and connecting apparatus.'],
 loss:['Integration loss','µJ','Discrete integration term. Excluded from hydraulic dissipation.'],
 errV:['Volume residual','m³','Signed balance residual at the recorded state.'],
 errW:['Work residual','J','Piston work less recoverable energy and both loss terms.']
};
const groups={local:Object.keys(stats).slice(0,9),whole:Object.keys(stats).slice(9,17),ledger:Object.keys(stats).slice(17)};
const local=key=>groups.local.includes(key);
const network={load:1e-3,u:1e6,liquid:1e9,pw:1e-3,stored:1e9,bath:1e9,out:1e9,G:1e12,work:1e6,elastic:1e6,drag:1e6,loss:1e6,errV:1,errW:1};
const position=(r,i)=>.125*(i-r.e.slice(0,i).reduce((a,b)=>a+b,0));
function value(k,r,key,i){
 const h=k==='lessPore'?.75:.941,e=r.e[i];
 switch(key){
 case 'p':return .001*r.p[i];
 case 'stress':return .001*(r.load-r.p[i]);
 case 'strain':return 100*e;
 case 'disp':return -125*r.e.slice(0,i+1).reduce((a,b)=>a+b,0);
 case 'void':return 100*(h-e)/(1-e);
 case 'water':return 12.5*(h-e);
 case 'flow':return 1e9*r.q[i+1];
 case 'intake':return 1e9*r.q[i];
 case 'res':return r.r[i];
 default:return r[key]*network[key];
 }
}
function fmt(x){const a=Math.abs(x);return x===0?'0':a<.001||a>=10000?x.toExponential(3):String(+x.toPrecision(5))}
const quantity=key=>stats[key][0]+' · '+stats[key][1];
for(const [k,[label]] of Object.entries(cases))for(const e of els)e.add(new Option(label,k));
for(const key of Object.keys(stats)){
 $('measure').add(new Option(quantity(key),key));
 if(local(key))$('field').add(new Option(quantity(key),key));
}
for(const [id,names] of Object.entries(groups)){
 const tab=$(id),head=tab.createTHead().insertRow();
 for(const label of ['Quantity','A','B','B − A']){
  const th=document.createElement('th');th.textContent=label;head.append(th);
 }
 const body=tab.createTBody();
 for(const key of names){
  const row=body.insertRow();row.id='row-'+key;
  const btn=document.createElement('button');btn.textContent=quantity(key);btn.title=stats[key][2];
  btn.onclick=()=>{$('measure').value=key;if(local(key))$('field').value=key;render()};
  row.insertCell().append(btn);
  for(let i=0;i<3;i++)row.insertCell();
 }
}
function canvas(id){
 const e=$(id),{width:w,height:h}=e.getBoundingClientRect(),d=window.devicePixelRatio||1;
 e.width=Math.ceil(w*d);e.height=Math.ceil(h*d);
 const c=e.getContext('2d');c.scale(d,d);c.font='12px system-ui';return [c,w,h];
}
function label(c,s,x,y,align='left',color='#b7cbd4'){
 c.fillStyle=color;c.textAlign=align;c.fillText(s,x,y)
}
const ink=['#64e1c4','#ffc478'];
const margin=26;
function strips(pair,j){
 const [c,w]=canvas('strips'),scale=(w-2*margin)/4,ref=$('axis').value==='X',key=$('field').value;
 const at=(r,i)=>ref?.125*i:position(r,i);
 const values=[];
 for(const k of pair)for(const r of histories[k])for(let i=0;i<32;i++)values.push(value(k,r,key,i));
 const lo=Math.min(...values,0),hi=Math.max(...values,0),range=hi-lo||1;
 const tone=v=>{
  const blend=(a,b,f)=>'rgb('+a.map((x,i)=>Math.round(x+(b[i]-x)*f)).join(',')+')';
  const zero=[41,66,81];
  return v<0?blend(zero,[103,188,253],v/lo):blend(zero,[255,196,106],hi===0?0:v/hi)
 };
 label(c,'Sealed',margin,16);label(c,ref?'Reference X · mm':'Current x · mm',w/2,16,'center');
 label(c,'Piston',w-margin,16,'right');
 for(let p=0;p<2;p++){
  const k=pair[p],r=histories[k][j],y=28+p*52;
  label(c,'AB'[p],6,y+24,'left',ink[p]);
  c.fillStyle='#0d1d25';c.fillRect(margin,y,4*scale,39);
  for(let i=0;i<32;i++){
   const a=margin+scale*at(r,i),b=margin+scale*at(r,i+1);
   c.fillStyle=tone(value(k,r,key,i));c.fillRect(a,y,b-a,39)
  }
  c.strokeStyle='#ffffff';c.lineWidth=1.5;
  c.strokeRect(margin+scale*at(r,cell),y-3,scale*(at(r,cell+1)-at(r,cell)),45);
  c.fillStyle=ink[p];c.fillRect(margin+scale*at(r,32),y-2,2,43);
 }
 for(let i=0;i<=4;i++)label(c,String(i),margin+scale*i,144,'center');
 $('ramp').style.background='linear-gradient(to right,'+tone(lo)+','+tone(0)+' '+(-lo*100/range)+'%,'+tone(hi)+')';
 $('low').textContent=fmt(lo);$('high').textContent=fmt(hi)+' '+stats[key][1];
 const interval=(r,i)=>position(r,i).toFixed(4)+'–'+position(r,i+1).toFixed(4);
 $('position').textContent='Cell '+cell+' · X '+(.125*cell).toFixed(3)+'–'+(.125*(cell+1)).toFixed(3)+' mm · '+
  pair.map((k,p)=>'AB'[p]+' x '+interval(histories[k][j],cell)+' mm').join(' · ');
}
function history(pair,j){
 const [c,w,h]=canvas('plot'),key=$('measure').value;
 const vals=pair.map(k=>histories[k].map(r=>value(k,r,key,cell)));
 const low=Math.min(...vals.flat()),high=Math.max(...vals.flat());
 const pad=high===low?Math.abs(high)*.05||1:(high-low)*.08;
 const lo=low-pad,hi=high+pad;
 const x=i=>86+(w-100)*i/72,y=v=>20+(hi-v)/(hi-lo)*(h-49);
 for(let i=0;i<=4;i++){
  const v=lo+(hi-lo)*i/4;
  c.fillStyle='#34505d';c.fillRect(x(0),y(v),x(72)-x(0),1);
  label(c,fmt(v),80,y(v)+4,'right')
 }
 for(let i=0;i<=72;i+=18)label(c,String(i*5)+' s',x(i),h-6,i===72?'right':'center');
 c.fillStyle='#d4ebef';c.fillRect(x(j)-.7,12,1.4,h-36);
 for(const p of [1,0])vals[p].forEach((v,i)=>{
  c.strokeStyle=ink[p];c.fillStyle=ink[p];c.lineWidth=1.3;
  c.beginPath();c.arc(x(i),y(v),(i===j?2:0)+(p===0?1.7:3.3),0,2*Math.PI);p?c.stroke():c.fill()
 });
 const a=vals[0][j],b=vals[1][j];
 const numbers=$('numbers');numbers.replaceChildren();
 for(const [i,v] of [a,b,b-a].entries()){
  const t=document.createElement('b');t.className=['a','b',''][i];
  t.textContent=['● A ','○ B ','Δ '][i]+fmt(v)+' '+stats[key][1];t.title=String(v);numbers.append(t)
 }
 $('tip').textContent=(local(key)?'Cell '+cell+' · ':'')+stats[key][2]+' Select a time on the plot to seek.';
}
function render(){
 const pair=keys(),j=frame();
 $('clock').textContent=j*5+' s';
 $('stage').textContent=j===0?'Initial':j<=4?'Loading':j<=32?'Hold':j<=36?'Unloading':'Recovery under load';
 $('status').textContent=(pair.includes('branch')?'Recalculated branch playback':'Recorded playback')+' · 5 s sampling · 0.25 s solver step';
 pair.forEach((k,p)=>$('desc'+'AB'[p]).textContent=cases[k][1]);
 $('localTitle').textContent='Probe · cell '+cell;
 strips(pair,j);history(pair,j);
 for(const key of Object.keys(stats)){
  const row=$('row-'+key),[a,b]=pair.map(k=>value(k,histories[k][j],key,cell));
  row.classList.toggle('active',key===$('measure').value);
  [a,b,b-a].forEach((v,i)=>{row.cells[i+1].textContent=fmt(v);row.cells[i+1].title=String(v)})
 }
}
function stop(){clearInterval(timer);timer=null;$('play').textContent='Play'}
function setFrame(seconds){stop();$('time').value=seconds;render()}
window.setFrame=setFrame;
function play(){
 if(timer){stop();return}
 if(frame()===72)setFrame(0);
 $('play').textContent='Pause';
 timer=setInterval(()=>{$('time').value=frame()*5+5;render();if(frame()===72)stop()},5000/+$('rate').value)
}
$('play').onclick=play;$('rate').onchange=()=>{if(timer){stop();play()}};
$('time').oninput=()=>setFrame(+$('time').value);$('start').onclick=()=>setFrame(0);
$('prev').onclick=()=>setFrame(frame()*5-5);$('next').onclick=()=>setFrame(frame()*5+5);
$('axis').onchange=render;$('field').onchange=()=>{$('measure').value=$('field').value;render()};
$('measure').onchange=()=>{if(local($('measure').value))$('field').value=$('measure').value;render()};
$('cell').onchange=()=>{const e=$('cell');if(e.value&&e.checkValidity())cell=+e.value;e.value=cell;render()};
for(const e of els)e.onchange=render;
$('strips').onclick=e=>{
 const rect=e.target.getBoundingClientRect(),y=e.clientY-rect.top;
 if(y<28||y>119||(y>67&&y<80))return;
 const x=(e.clientX-rect.left-margin)*4/(rect.width-2*margin);
 if(x<0)return;
 const r=histories[keys()[y<80?0:1]][frame()];
 for(let i=0;i<32;i++)if(x<($('axis').value==='X'?(i+1)*.125:position(r,i+1))){
  cell=i;$('cell').value=i;render();return
 }
};
$('plot').onclick=e=>{
 const rect=e.target.getBoundingClientRect();
 setFrame(5*Math.round(72*(e.clientX-rect.left-86)/(rect.width-100)))
};
function setup(a,b,key,f,t){
 els[0].value=a;els[1].value=b;$('measure').value=key;$('field').value=f;setFrame(t);
}
$('valve').onclick=()=>setup('base','restricted','bath','p',120);
$('pressure').onclick=()=>setup('base','scaled','pw','p',20);
$('inventory').onclick=()=>setup('flat','lessPore','liquid','water',160);
$('unload').onclick=()=>setup('base','restricted','out','flow',180);
$('download').onclick=()=>{
 const fields=Object.keys(stats);
 const lines=[['panel','case','time_s','cell','X_left_mm','X_right_mm','x_left_mm','x_right_mm',...fields.map(k=>k+'_'+stats[k][1])].join(',')];
 keys().forEach((k,p)=>histories[k].forEach(r=>{
  for(let i=0;i<32;i++)lines.push(['AB'[p],k,r.t,i,i*.125,(i+1)*.125,position(r,i),position(r,i+1),...fields.map(key=>value(k,r,key,i))].join(','))
 }));
 const link=document.createElement('a');link.href=URL.createObjectURL(new Blob([lines.join('\\n')+'\\n'],{type:'text/csv;charset=utf-8'}));
 link.download='column-comparison.csv';link.click();setTimeout(()=>URL.revokeObjectURL(link.href),5000)
};
window.installBranch=(frames,label)=>{
 if(!Array.isArray(frames)||frames.length!==73||typeof label!=='string'||!label.trim())throw Error('Expected a complete recalculated branch');
 const copy=[];
 for(let i=0;i<73;i++){
  const src=frames[i],r={};
  for(const key of Object.keys(histories.base[0])){
   const x=src[key],sample=histories.base[0][key];
   if(Array.isArray(sample)){
    if(!Array.isArray(x)||x.length!==sample.length||!Array.from(x).every(Number.isFinite))throw Error('Invalid field '+key);
    r[key]=x.slice()
   }else{if(!Number.isFinite(x))throw Error('Invalid scalar '+key);r[key]=x}
  }
  if(r.t!==i*5||r.load!==histories.base[i].load||r.e.some(e=>e<0||e>=.941)||r.r.some(x=>x<=0)||
     Math.abs(r.errV)>=1e-15||Math.abs(r.errW)>=1e-11||Math.abs(4-position(r,32)-r.u*1000)>1e-10||
     Math.abs(r.liquid*1e9+100*r.u*1000-376.4)>1e-6)throw Error('Invalid branch record '+i);
  copy.push(r)
 }
 const name=label.trim().slice(0,150);
 if(!histories.branch)els[1].add(new Option('Recalculated branch','branch'));
 histories.branch=copy;cases.branch=['Recalculated branch','Recalculated from reference · '+name];
 els[0].value='base';els[1].value='branch';setFrame(frame()*5)
};
window.addEventListener('resize',render);
setup('base','restricted','bath','p',120)
})();
</script></html>
"""


if __name__=='__main__':
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('columns',type=Path)
    parser.add_argument('output',type=Path)
    args=parser.parse_args()
    page=PAGE.replace('__RECORDS__',records(args.columns))
    with args.output.open('x',encoding='utf-8',newline='\n') as f:
        f.write(page)
