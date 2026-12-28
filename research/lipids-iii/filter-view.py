"""Offline Lipids III companion. python3 -IB filter-view.py OUT NEW.html"""
import hashlib
import math
import re
import sys
from pathlib import Path

HEADER = ('id t_s plate_C center_C mean_C solid_g trapped_g mobile_g water_g fixed_g oil_g drip_g '
          'cup_oil_J cup_water_J specimen_J external_J dissipated_J residual_J residual_oil_kg '
          'residual_water_kg residual_gravity_J').replace(' ', ',')
VARIANTS = ['refined', 'short', 'equal', 'peak']
FILTERS = ['1.0-nominal', '0.25-nominal', '0.0625-nominal'] + ['0.25-' + v for v in VARIANTS]
PAIR = ['base', 'cap']


def records(directory, name, expected):
    raw = (directory / (name + '.csv')).read_bytes()
    data = raw.decode('ascii')
    head, *lines = data.splitlines()
    if head != HEADER or '\r' in data:
        raise ValueError('Expected study header and LF line endings in ' + name)
    seen = set()
    for line in lines:
        tag, *nums = line.split(',')
        if not re.fullmatch(r'[a-zA-Z0-9.-]+', tag) or len(nums) != HEADER.count(','):
            raise ValueError('Unknown identifier or row shape')
        if not all(re.fullmatch(r'[0-9.eE+-]+', x) and math.isfinite(float(x)) for x in nums):
            raise ValueError('Bad numeric field')
        t = float(nums[0])
        if t < 0 or t > 10800 or (tag, t) in seen or any(float(x) < 0 for x in nums[4:11]):
            raise ValueError('Invalid sample at ' + tag + ' ' + nums[0])
        seen.add((tag, t))
    if not expected <= seen:
        raise ValueError('Missing paired samples in ' + name)
    # Validated ASCII and LF allow byte-exact source CSV downloads from script text.
    return (f'<script id="{name}" type="text/plain">{data}</script>'
            f'<p><button data-name="{name}">{name}.csv ↓</button> '
            f'<code>{hashlib.sha256(raw).hexdigest()}</code></p>')


def build(path):
    times = range(600, 10801, 600)
    sources = records(path, 'histories', {(tag, t) for tag in PAIR for t in times})
    sources += records(path, 'filter', {(tag+'-'+v, t) for tag in PAIR for v in FILTERS for t in times})
    sources += records(path, 'controls', {(tag+'-'+v, t) for tag in PAIR
                                          for v in ('equal', 'peak', 'refined') for t in (3600, 10800)})
    return PAGE.replace('SOURCE_DATA', sources)


PAGE = r'''<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>The outlet experiment · Gastronomica</title>
<style>
:root{--green:#076b61;--rust:#b4461d;--ink:#143931;--grey:#50685e;--rule:#d2d9cf;--paper:#fffef9}
*{box-sizing:border-box}
body{background:#f2f1ea;color:var(--ink);margin:0;font:14px/1.42 system-ui,sans-serif;font-variant-numeric:tabular-nums}
main{max-width:1160px;padding:20px clamp(12px,3vw,38px) 40px;margin:auto}
header,nav,.line,.bar,.values{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
header,.line,.values{justify-content:space-between}
header{font-weight:700;font-size:11px;letter-spacing:.14em;color:var(--green)}
h1{font:normal clamp(30px,4vw,46px)/1.1 Georgia,serif;letter-spacing:-.04em;margin:12px 0 5px}
h2{font-size:16px;margin:0 0 5px}p{margin:5px 0 9px}small,.tip,code{color:var(--grey);font-size:12px}
code{overflow-wrap:anywhere}a,.base{color:var(--green)}.cap{color:var(--rust)}
button,select,input,summary{font:inherit;color:inherit;cursor:pointer}
button,select{border:1px solid #b6c7bc;background:var(--paper);border-radius:6px;padding:6px 9px;font-size:13px;font-weight:560}
button:hover,select:hover{border-color:var(--green)}button:focus-visible,select:focus-visible,input:focus-visible,summary:focus-visible{outline:2px solid var(--rust);outline-offset:2px}
.bar{background:#103931;color:white;border-radius:9px;padding:10px 14px;margin-top:12px;gap:10px}
.bar button{background:#19483e;border-color:#5e8075}
#time{accent-color:#f9d28b;flex:1;min-width:112px}
#clock{font:600 17px ui-monospace,monospace;min-width:72px}
#play{background:#f9d28b;color:#103931;min-width:62px}
.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;margin:12px 0}
article,section,details{padding:13px 16px;border:1px solid var(--rule);background:var(--paper);border-radius:10px;min-width:0}
article{border-top:3px solid var(--ink)}article label{display:flex;align-items:center;gap:12px;font-weight:bold}
select{flex:1;min-width:0;font-size:14px}
.values{gap:4px;margin:8px 0}.values span{font:normal clamp(19px,2.5vw,28px)/1.25 Georgia,serif}
.values b{display:block;font:600 12px system-ui,sans-serif}
.legend{font-size:13px;margin:11px 0 0}
canvas{display:block;width:100%;height:152px;cursor:crosshair}
.result{background:#f2f1ea;padding:8px;border-radius:5px;font-size:13px}
.result button{padding:3px 6px}
table{width:100%;border-collapse:collapse;font-size:13px}
td,th{padding:5px;text-align:right;border-bottom:1px solid var(--rule)}th:first-child,td:first-child{text-align:left}
tr:last-child td{border:0}section p{font-size:13px}summary{font-weight:600}
@media(max-width:780px){.grid{grid-template-columns:1fr}article,section{padding:11px}button,select{padding:6px}th,td{padding:4px 2px;font-size:12px}nav{gap:5px}}
</style>
<main>
<header><span>GASTRONOMICA &nbsp; / &nbsp; LIPIDS III &nbsp; · &nbsp; OUTLETS</span><span>MODEL PREDICTIONS</span></header>
<h1>Does the layer position change the yield?</h1>
<p>Compare total oil collected with the same fat-rich layer placed at the bottom or at the top. A restriction at the outlet can reverse which orientation leads, even during one run.</p>
<nav aria-label="Compare outlet conditions">
<strong>Compare</strong>
<button data-pair="0,2">Add a filter</button><button data-pair="1,3">Coverage</button>
<button data-pair="2,4">Grid spacing</button><button data-pair="2,5">Time step</button>
<button data-pair="2,6">Donor rates</button><button data-pair="2,7">Melting curve</button>
</nav>
<div class="bar">
<button id="play">Play</button><button id="prev" aria-label="Previous sample">−</button>
<input id="time" type="range" min="1" max="18" value="6" aria-label="Sample, ten minutes per step">
<button id="next" aria-label="Next sample">+</button><output id="clock"></output>
<button id="last">3 hours</button></div>
<div class="line legend"><span><strong class="base">━ Bottom layer</strong> &nbsp; <strong class="cap">┅ Top layer</strong> &nbsp; Cumulative oil in the receiver, g</span>
<span>10 min samples · Δ uses unrounded values · Click a chart to seek</span></div>
<div class="grid" id="panels"></div>
<div class="grid">
<section>
<h2>Does the final ranking survive refinement?</h2>
<p>Bottom minus top after 180 minutes, in grams. A negative value means the top layer delivered more. These variants test one change at a time.</p>
<table><thead><tr><th>Control</th><th>Ideal outlet</th><th>¼ filter</th></tr></thead><tbody id="tests"></tbody></table>
<p class="tip">A dash means no paired output in this dataset. The alternative heat curve is a discrepancy test with melting at zero transition energy over part of its range.</p>
</section>
<section>
<h2>Where the geometry fails</h2>
<p>The 120 × 80 × 80 mm fixture has a 96 cm² footprint. In the independent origin audit the bottom-layer run needs an equivalent donor area of <strong>157.13%</strong> of that footprint at 6,264 s with the ideal outlet. Separate straight channels would not fit. The top-layer peak of 74.27% does not prove accessibility either.</p>
<p>The additional filter covers at most the full base. It leaves the unresolved donor paths in place. A short path favours the bottom layer at low resistance. Greater hydrostatic head can favour the top under restriction.</p>
<p class="tip">Both orientations have the same initial charges. Moving the deposit changes heating as well as drainage. The study cannot establish which orientation wins in real tissue.</p>
</section>
</div>
<details><summary>Apparatus, sampling and source data</summary>
<p>Initial specimen 10 °C · air 90 °C · plate initially 90 °C · plate capacity 1,200 J/K. Three-dimensional conduction in a fixed solid with local phases and separate discharge paths. Each filter splits its area among all sources. Filter length 2 mm, permeability 10⁻¹² m². No filling delay or filter storage. At 25% void fraction a full filter could hold 4.32 g of oil. Calibrate flow against head and measure retained oil before inferring tissue properties.</p>
<p>Sampled curves connect recorded times only. No interpolated crossing time is claimed. Grid and timestep checks are separate refinements. Equal donor rate sets permeability proportional to head, keeping the unfiltered rate constant. Resistance with the filter still depends on head. Donor area peaks come from the separate 2 s origin audit, outside the downloadable histories.</p>
<p>Three input CSV files with SHA-256. Plots use the shared ten-minute samples from histories and filter. The ideal variant checks use only the 180-minute controls, excluding threshold crossings.</p>
SOURCE_DATA
</details>
</main>
<script>
'use strict';
const $=id=>document.getElementById(id), source=n=>$(n).textContent;
const data=new Map;
for(const name of ['histories','filter','controls']){
 const [header,...rows]=source(name).trim().split('\n'),index=header.split(',').indexOf('oil_g');
 for(const row of rows){const r=row.split(',');data.set(name+'/'+r[0]+'/'+Number(r[1]),Number(r[index]))}
}
const choices=[
 ['Ideal outlet',''],['Full filter','1.0-nominal'],['¼ filter','0.25-nominal'],['1/16 filter','0.0625-nominal'],
 ['¼ filter · 5 mm grid','0.25-refined'],['¼ filter · 1 s step','0.25-short'],
 ['¼ filter · Equal donor rate','0.25-equal'],['¼ filter · Split peaks','0.25-peak']
];
const curves=choices.map(([,tag])=>['base','cap'].map(id=>Array.from({length:18},(_,k)=>
 data.get((tag?'filter/'+id+'-'+tag:'histories/'+id)+'/'+(600*(k+1))))));
const fmt=v=>(v<0?'−':v>0?'+':'')+Math.abs(v).toFixed(3);
const diff=([a,b])=>a.map((v,i)=>v-b[i]);
const panels=['A','B'].map((label,j)=>{
 const card=document.createElement('article');
 card.innerHTML=`<label>${label}<select aria-label="Apparatus ${label}">${choices.map(([name],i)=>'<option value="'+i+'">'+name+'</option>').join('')}</select></label>
 <p class="tip"></p><div class="values"></div><canvas aria-label="Collected oil versus minutes"></canvas>
 <div class="line"><b>Bottom − top, g</b><small>Local vertical scale</small></div><canvas aria-label="Oil difference versus minutes"></canvas>
 <div class="result"></div>`;
 $('panels').append(card);
 const select=card.querySelector('select');select.value=j*2;select.onchange=draw;
 return {card,select}
});
function plot(c,series,lo,hi,t,delta){
 const w=c.clientWidth,h=c.clientHeight,ratio=window.devicePixelRatio||1;
 c.width=Math.round(w*ratio);c.height=Math.round(h*ratio);
 const g=c.getContext('2d');g.scale(ratio,ratio);
 const left=delta?54:43,right=w-15,X=i=>left+i*(right-left)/17,Y=v=>12+(hi-v)*(h-40)/(hi-lo);
 g.font='11px system-ui';g.fillStyle='#50685e';g.textAlign='right';
 const ticks=delta?[lo,hi,...(lo<0&&hi>0?[0]:[])]:[0,hi/2,hi];
 for(const v of ticks){
   const y=Y(v);g.strokeStyle=v===0?'#899d92':'#dee3dc';g.beginPath();g.moveTo(left,y);g.lineTo(right,y);g.stroke();
   if(v===0||!ticks.some(a=>a===0&&Math.abs(Y(a)-y)<12))g.fillText((+v.toFixed(2)).toString(),left-(delta?15:6),y+4);
 }
 g.textAlign='center';
 for(const i of [0,5,11,17])g.fillText((i+1)*10,X(i),h-10);
 g.fillText('min',(X(5)+X(11))/2,h-10);
 g.strokeStyle='#9db2a7';g.beginPath();g.moveTo(X(t),8);g.lineTo(X(t),h-24);g.stroke();
 if(delta){
   series[0].forEach((v,i)=>{
     const y=Y(v),b=Math.min(18,(right-left)/26);
     g.fillStyle=v<0?'#b4461d':'#076b61';g.fillRect(X(i)-b/2,Y(0),b,y-Y(0));
     if(i===t){g.lineWidth=1.5;g.strokeStyle='#143931';g.strokeRect(X(i)-b/2-2,Math.min(Y(0),y)-2,b+4,Math.abs(y-Y(0))+4)}
   });
 }else series.forEach((s,j)=>{
   g.lineWidth=2.5;g.strokeStyle=g.fillStyle=j?'#b4461d':'#076b61';g.setLineDash(j?[6,3]:[]);
   g.beginPath();s.forEach((v,i)=>g.lineTo(X(i),Y(v)));g.stroke();
   g.beginPath();g.arc(X(t),Y(s[t]),4,0,Math.PI*2);g.fill()
 });
 c.onclick=e=>seek(1+Math.round((e.offsetX-left)*17/(right-left)));
}
function draw(){
 const t=+$('time').value-1,ids=panels.map(p=>+p.select.value);
 $('clock').textContent=10*(t+1)+' min';
 const hi=5*Math.ceil(Math.max(...ids.flatMap(i=>curves[i].flat()))/5);
 panels.forEach(({card},j)=>{
   const i=ids[j],s=curves[i],d=diff(s),[a,b]=s;
   const tag=choices[i][1],coverage=+tag.split('-')[0];
   card.querySelector('.tip').textContent=(i===4?5:10)+' mm cells · '+(i===5?1:2)+' s steps · '+(i?96*coverage+' cm² filter':'No additional filter');
   card.querySelector('.values').innerHTML=`<span class="base"><b>Bottom · g</b>${a[t].toFixed(3)}</span><span class="cap"><b>Top · g</b>${b[t].toFixed(3)}</span><span><b>Δ · g</b>${fmt(d[t])}</span>`;
   const plots=card.querySelectorAll('canvas');
   plot(plots[0],s,0,hi,t,false);
   plot(plots[1],[d],Math.min(...d,0),Math.max(...d,0),t,true);
   const k=d.findIndex((u,i)=>i&&d[i-1]*u<0),result=card.querySelector('.result');
   if(k<0)result.textContent=(d[0]>0?'Bottom':'Top')+' leads at every recorded ten-minute sample.';
   else{
     result.textContent='Lead changes between ';
     for(const n of [k,k+1]){
       const btn=document.createElement('button');btn.textContent=10*n+' min ('+fmt(d[n-1])+' g)';btn.onclick=()=>seek(n);
       if(n===k+1)result.append(' and ');result.append(btn)
     }
   }
 });
}
function seek(i){pause();$('time').value=i;draw()}
let timer;
function pause(){clearInterval(timer);timer=null;$('play').textContent='Play'}
$('play').onclick=()=>{
 if(timer){pause();return}
 if(+$('time').value===18)seek(1);
 $('play').textContent='Pause';
 timer=setInterval(()=>{$('time').stepUp();draw();if(+$('time').value===18)pause()},520)
};
$('time').oninput=()=>seek($('time').value);
$('prev').onclick=()=>seek(+$('time').value-1);$('next').onclick=()=>seek(+$('time').value+1);$('last').onclick=()=>seek(18);
for(const btn of document.querySelectorAll('[data-pair]'))btn.onclick=()=>{
 pause();btn.dataset.pair.split(',').forEach((v,j)=>panels[j].select.value=v);draw()
};
for(const [id,label,suffix] of [[2,'10 mm · 2 s',''],[4,'5 mm · 2 s','refined'],[5,'10 mm · 1 s',null],[6,'Equal donor rate','equal'],[7,'Split peaks','peak']]){
 const ideal=suffix===null?'—':fmt(suffix?data.get('controls/base-'+suffix+'/10800')-data.get('controls/cap-'+suffix+'/10800'):diff(curves[0])[17]);
 $('tests').insertAdjacentHTML('beforeend',`<tr><td>${label}</td><td>${ideal}</td><td>${fmt(diff(curves[id])[17])}</td></tr>`)
}
for(const btn of document.querySelectorAll('[data-name]'))btn.onclick=()=>{
 const a=document.createElement('a');a.download=btn.dataset.name+'.csv';a.href=URL.createObjectURL(new Blob([source(btn.dataset.name)],{type:'text/csv'}));
 a.click();setTimeout(()=>URL.revokeObjectURL(a.href),30000)
};
window.addEventListener('resize',draw);draw();
</script></html>'''


if __name__ == '__main__':
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    page = build(Path(sys.argv[1]))
    with Path(sys.argv[2]).open('x', encoding='utf-8') as out:
        out.write(page)
