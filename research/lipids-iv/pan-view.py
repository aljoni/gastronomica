"""Pack the completed receiving trial into an offline inspection page."""
from pathlib import Path
import base64
import csv
import gzip
import hashlib
import json
import sys

source, target = map(Path, sys.argv[1:])
data = {}
for name, rows in (('film',17376),('film-ledger',181),('film-baste',8),('receipts',720),('film-cases',42)):
    p = source/(name+'.csv')
    content=p.read_bytes()
    with p.open() as f:
        if sum(1 for r in csv.reader(f))!=rows+1:
            raise ValueError(name)
    data[name]=[base64.b64encode(gzip.compress(content,mtime=0)).decode('ascii'),hashlib.sha256(content).hexdigest()]

html=r'''<!doctype html>
<html lang="en">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>The receiving surface · Lipids IV</title>
<style>
*{box-sizing:border-box}body{margin:0 auto;padding:28px 26px 52px;max-width:1180px;background:#f3f1e8;color:#122f2e;font:15px/1.43 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;font-variant-numeric:tabular-nums}
h1,h2,h3,p{margin:0}h1,h2{font:normal clamp(34px,5.4vw,67px)/1.06 Georgia,serif;letter-spacing:-.04em}h1{margin:17px 0 10px}
h2{font-size:clamp(29px,4vw,43px)}h3{font-size:16px}header,section,article{min-width:0}
small,.muted{color:#45605b;font-size:13px}b{font-weight:650}.kicker{letter-spacing:.16em;color:#006c61;font-size:11px;font-weight:750}
.row{display:flex;gap:10px;align-items:center;flex-wrap:wrap}.spaced{justify-content:space-between}
.panel{background:#fffef8;border:1px solid #d8dbd1;padding:18px;border-radius:13px;margin-top:14px}
button,select{font:inherit;font-size:14px;color:inherit;background:#fffef8;border:1px solid #a9bdb3;padding:8px 12px;border-radius:7px;cursor:pointer;font-weight:580}
button:focus-visible,select:focus-visible,input:focus-visible{outline:3px solid #e8823b;outline-offset:3px}button:hover{background:#e2ede3}
button.active,button[aria-pressed=true]{background:#006c61;color:white;border-color:#006c61}
#controls{background:#113c39;color:white;padding:13px 16px}.main{background:#ffd688;border:0;color:#123a36;width:72px;font-weight:720}
#controls select{background:#113c39;color:white}#controls small{color:#d1eae0}input{width:100%;margin:3px 0;accent-color:#ffd688;cursor:pointer}
#stamp{font-size:20px;min-width:90px}.split{display:grid;grid-template-columns:minmax(0,1.2fr) minmax(0,1fr);gap:14px}
.stats{display:grid;grid-template-columns:repeat(4,1fr);gap:10px;padding:8px 0 0;margin-top:8px}
.metric{border-top:1px solid #bfcac3;padding:8px 0}.metric strong{font-size:clamp(18px,2.1vw,25px);font-weight:570;display:block;line-height:1.17;margin:5px 0}
.map{display:grid;grid-template-columns:repeat(12,1fr);aspect-ratio:12/8;margin:10px 0 12px;outline:1px solid #9ab1a7;direction:ltr}
.map button{padding:0;border:0;border-radius:0;position:relative;isolation:isolate;box-shadow:inset 0 0 0 .5px #ffffff4d}
.map button:hover{outline:2px solid white;outline-offset:-2px;z-index:1}
.map button.deposit::before{content:"";display:block;width:14%;height:14%;border-radius:50%;background:#fff;box-shadow:0 0 0 1px #183733;position:absolute;left:43%;top:43%}
.map button.sel{outline:3px solid #fff;outline-offset:-5px;box-shadow:inset 0 0 0 2px #172e30;z-index:2}
.band{height:11px;flex:1;border-radius:10px;min-width:75px;background:linear-gradient(90deg,#21506a,#228886,#eee4a6,#e39055,#923b23)}
#ramp{margin-top:6px}.table{display:grid;grid-template-columns:minmax(90px,1fr) auto auto;column-gap:10px;font-size:14px}
.table>*{padding:6px 0;border-bottom:1px solid #e5e7dd;text-align:right}
.table>*:nth-child(3n+1){text-align:left}.swatch{display:inline-block;vertical-align:middle;width:10px;height:10px;border-radius:3px;margin-right:6px}
.bar{height:14px;display:flex;overflow:hidden;border-radius:5px;background:#e4e4d8;margin:10px 0}.bar div{height:100%}
p+p{margin-top:9px}canvas{display:block;width:100%;height:165px;cursor:pointer}.chart{margin:18px 0 6px}
.rust{color:#af481c}.green{color:#006c61}details{overflow-wrap:anywhere}summary{cursor:pointer;font-weight:650}
#baste .stats{grid-template-columns:repeat(2,1fr)}#stages{gap:7px;margin-top:12px}
#baste{border-top:3px solid #af481c;margin-top:19px}
#pulse{margin:8px 0 1px 0;color:#f2e4bf}.legend{font-size:12px;color:#45605b}
a{color:#006c61}#downloads{display:grid;gap:9px;margin:15px 0}#downloads code{font-size:11px;display:block}
@media(max-width:820px){body{padding:20px 14px}.split{grid-template-columns:minmax(0,1fr);gap:0}.stats{grid-template-columns:1fr 1fr}.panel{padding:14px}}
@media(max-width:430px){body{padding:16px 10px}.panel{padding:12px}.table{font-size:12px;column-gap:6px}.row{gap:7px}.map button.sel{outline-width:2px;outline-offset:-3px;box-shadow:inset 0 0 0 1px #172e30}button,select{padding:7px 9px}#controls{padding:11px}.kicker{font-size:10px}}
</style>
<header>
<div class="row spaced kicker"><span>GASTRONOMICA &nbsp;/&nbsp; LIPIDS IV &nbsp;·&nbsp; RECEIVER</span><span class="rust">CONDITIONAL PREDICTIONS</span></div>
<h1>Which oil reached this patch?</h1>
<p>Follow two outlets from the marbled specimen into one prewetted tray. Select a cell to inspect its contents and history.</p>
</header>
<p id="wait">Opening the offline record…</p>
<main hidden>
<section class="stats" id="totals"></section>
<section class="panel" id="controls">
<div class="row spaced"><div class="row"><button class="main" id="play">Play</button><button class="main" id="rew">Start</button><b id="stamp"></b><select id="speed" aria-label="Playback speed"><option value="1">1×</option><option value="12">12×</option><option value="60">60×</option><option value="120">120×</option><option selected value="600">600×</option></select></div>
<small>Recorded playback · one sample per minute</small></div>
<input type="range" id="time" min="0" max="180" step="1" value="180" aria-label="Recorded minute">
<div class="row spaced"><small>0 min</small><small id="pulse"></small><small>180 min</small></div>
</section>
<div class="split">
<section class="panel">
<div class="row spaced"><h3>Receiving tray</h3><select id="field" aria-label="Spatial field"><option>Oil depth</option><option>Oil temperature</option><option>Plate temperature</option><option selected>Starter oil</option><option>West delivery</option><option>East delivery</option><option>Enriched origin</option></select></div>
<div class="row spaced muted" style="margin:10px 0 4px"><span>West · x = 0</span><span>240 × 160 mm</span><span>East · x = 11</span></div>
<div class="map" id="tiles" aria-label="Spatial oil grid, y increases upwards"></div>
<div id="ramp" class="row muted"><span id="lo"></span><span class="band"></span><span id="hi"></span><label><input type="checkbox" id="local" style="width:auto;accent-color:#006c61"> Per frame</label></div>
<p class="muted" id="probe" style="margin:12px 0 6px"></p>
<p class="muted">Dots mark the two delivery patches. Cells are 20 mm squares. Per-frame colour uses the displayed range and is uniform below a spread of 0.001 in the selected unit. Each 60 s packet lands at the end of its interval. The film is depth-averaged and cannot feed pressure back to the specimen.</p>
</section>
<section class="panel">
<div class="row spaced"><h3 id="point"></h3><span class="muted" id="position"></span></div>
<div id="mix"></div>
<div class="chart"><div class="row spaced"><b>Selected cell</b><small id="trace"></small></div><canvas id="curve" aria-label="History of selected field"></canvas></div>
<small>Click the trace to seek. Lines join recorded observations. Starter is the original tray oil. West and east label the exits. Background and enriched label the initial tissue regions. Fractions describe mixtures, without tracing droplet paths.</small>
</section>
</div>
<section class="panel" id="baste">
<p class="kicker rust">SEPARATE BRANCH &nbsp;/&nbsp; AFTER THREE HOURS</p>
<h2 style="margin:8px 0">Lift oil to a second surface</h2>
<p>Each draw transfers half the oil from four marked cells to a 40 × 40 mm prewetted patch 60 mm higher. This tests a future basting operation. The target is an idealised plate with no absorption or food response.</p>
<div class="row" id="stages"><button>Before</button><button>1 · West draw</button><button>2 · East draw</button><button>3 · After 30 s</button></div>
<div class="split"><article><div class="stats" id="lift"></div><p class="muted" id="energy"></p></article>
<article><h3 style="margin-top:12px">Oil now on the raised patch</h3><div id="lid"></div></article></div>
</section>
<details class="panel"><summary>Calculation boundaries and numerical sensitivity</summary>
<p style="margin-top:12px">Gravity redistributes a single liquid in two horizontal dimensions. A finite plate conducts heat between cells. The starting tray contains 5.184 g of oil at 70 °C and a level 0.15 mm film. The bath is at 80 °C. Viscosity is fixed at 0.020 Pa s. The model excludes dry areas, surface tension, phase change, water, evaporation and interfacial slip. No independent physical validation.</p>
<p id="sensitivity"></p>
<p>Packet timing matters. The six-pulse experiment splits each minute’s oil into six equal additions, so it changes the assumed delivery schedule. It cannot establish when the oil actually arrived.</p>
<p>The raised patch starts with 216 mg oil and a plate, both at 60 °C. The calculation preserves all five label masses, transfers sensible energy measured relative to liquid at 0 °C, and charges gravitational work separately. Work is ideal and leaves tool loss, flight time and splashing unresolved. Viscous dissipation in the film is assigned to an external sink.</p>
</details>
<details class="panel"><summary>Original data and SHA-256 checksums</summary>
<div id="downloads"></div></details>
</main>
<script type="application/json" id="archive">@@DATA@@</script>
<script>
'use strict';
const $=x=>document.getElementById(x), f=(v,n=3)=>v.toFixed(n);
const colors=['#938e74','#0c6059','#46a498','#ad4823','#ef994f'];
const labels=['Starter','West · background','West · enriched','East · background','East · enriched'];
const stops=[[33,80,106],[34,136,134],[238,228,166],[227,144,85],[146,59,35]];
const color=t=>{let u=4*t,i=Math.min(3,Math.floor(u));return 'rgb('+stops[i].map((v,c)=>Math.round(v+(u-i)*(stops[i+1][c]-v))).join(',')+')'};
const measure=(k,v)=>'<div class="metric"><small>'+k+'</small><strong>'+v+'</strong></div>';
const amount=v=>v===0?'0':v<.001?'&lt;0.001':f(v);
function inventory(container,mg){
  const mass=mg.reduce((a,b)=>a+b,0);
  container.innerHTML='<div class="bar">'+mg.map((q,i)=>'<div style="flex:'+q+';background:'+colors[i]+'"></div>').join('')+'</div><div class="table">'+
    '<small>Origin</small><small>mg</small><small>Share</small>'+mg.map((q,i)=>'<span><i class="swatch" style="background:'+colors[i]+'"></i>'+labels[i]+'</span><b>'+amount(q)+'</b><span>'+f(100*q/mass,2)+'%</span>').join('')+
    '<b>Total</b><b>'+f(mass)+'</b><span>100%</span></div>';
}
async function openRecord(){
  const files={};
  for(const [name,[str,hash]] of Object.entries(JSON.parse($('archive').textContent))){
    const packed=Uint8Array.from(atob(str),s=>s.charCodeAt(0)),unpack=new DecompressionStream('gzip');
    const bytes=await new Response(new Blob([packed]).stream().pipeThrough(unpack)).arrayBuffer();
    if(crypto.subtle){
      const actual=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',bytes)),x=>x.toString(16).padStart(2,'0')).join('');
      if(actual!==hash)throw Error('Checksum mismatch in '+name);
    }
    const raw=new TextDecoder().decode(bytes);
    files[name]=raw.trim().split('\n').slice(1).map(row=>row.split(',').map((s,i)=>name==='film-cases'&&i===0?s:Number(s)));
    const a=document.createElement('a');
    a.href=URL.createObjectURL(new Blob([bytes],{type:'text/csv'}));a.download=name+'.csv';
    a.innerHTML=a.download+'<code>'+hash+'</code>';$('downloads').appendChild(a);
  }
  const film=files.film,log=files['film-ledger'],b=files['film-baste'],cases=files['film-cases'];
  const ct=id=>cases.find(r=>r[0]===id&&r[1]===10800);
  $('sensitivity').textContent='At 3 h, '+f(1000*ct('main')[13],4)+' mg of oil lies on the opposite tray half from its outlet. At 10 mm pitch that drops to '+f(1000*ct('fine')[13],4)+' mg. These very small traces are sensitive to numerical mixing. Peak depth changes from '+f(ct('main')[15],3)+' mm to '+f(ct('six-pulses')[15],3)+' mm with six pulses per minute.';
  let minute=180,cell=53,op=3,clock=null;
  const reads=[r=>r[3],r=>r[4],r=>r[5],r=>1000*r[6],r=>1000*(r[7]+r[8]),r=>1000*(r[9]+r[10]),r=>1000*(r[8]+r[10])];
  const scales=reads.map(read=>{let v=film.map(read);return [Math.min(...v),Math.max(...v)]});
  const unit=()=>['mm','°C','°C','mg','mg','mg','mg'][op];
  const tile=[],at=i=>film[minute*96+i],read=r=>reads[op](r);
  for(let y=7;y>=0;y--)for(let x=0;x<12;x++){
    let i=y*12+x,bt=document.createElement('button');
    if([3,4].includes(y)&&[2,3,8,9].includes(x))bt.classList.add('deposit');
    bt.onclick=()=>{cell=i;paint()};tile[i]=bt;$('tiles').appendChild(bt);
  }
  const chart=$('curve'),x0=62;
  function graph(){
    const w=chart.clientWidth,h=chart.clientHeight,sz=window.devicePixelRatio||1;
    chart.width=Math.round(w*sz);chart.height=Math.round(h*sz);
    const ctx=chart.getContext('2d');ctx.scale(sz,sz);
    const x=t=>x0+(w-x0-8)*t/180;
    const series=log.map((_,i)=>read(film[96*i+cell]));
    let [l,u]=scales[op],y=v=>h-24-(h-39)*(v-l)/(u-l);
    ctx.font='12px system-ui';ctx.fillStyle='#44605c';ctx.strokeStyle='#d8dbd1';
    for(let v of [l,(l+u)*.5,u]){
      ctx.fillText(f(v,op===0?3:2),0,y(v)+4);ctx.beginPath();ctx.moveTo(x0,y(v));ctx.lineTo(x(180),y(v));ctx.stroke();
    }
    for(let t of [0,60,120,180])ctx.fillText(t===180?'180 min':t,x(t)-(t===180?39:4),h-4);
    ctx.beginPath();series.forEach((v,t)=>ctx.lineTo(x(t),y(v)));
    ctx.lineWidth=2.3;ctx.strokeStyle='#006c61';ctx.stroke();
    ctx.lineWidth=1.4;ctx.strokeStyle='#af481c';ctx.beginPath();ctx.moveTo(x(minute),12);ctx.lineTo(x(minute),h-20);ctx.stroke();
    ctx.fillStyle='#af481c';ctx.beginPath();ctx.arc(x(minute),y(series[minute]),4,0,Math.PI*2);ctx.fill();
  }
  function paint(){
    $('time').value=minute;$('stamp').textContent=String(Math.floor(minute/60)).padStart(2,'0')+':'+String(minute%60).padStart(2,'0')+':00';
    let a=log[minute],row=at(cell),v=tile.map((_,i)=>read(at(i)));
    let [l,u]=$('local').checked?[Math.min(...v),Math.max(...v)]:scales[op];
    $('lo').textContent=f(l);$('hi').textContent=f(u)+' '+unit();
    $('pulse').textContent='Sample every '+f(60/Number($('speed').value),1)+' s';
    $('totals').innerHTML=measure('Oil received',f(a[7]*1000)+' g')+measure('With starter',f(a[2]*1000)+' g')+
        measure('Mean oil temperature',f(a[3]/(a[2]*2010),2)+' °C')+measure('Plate → oil, net',f(a[11],2)+' J');
    tile.forEach((btn,i)=>{
      btn.style.backgroundColor=color(u-l>=.001?(v[i]-l)/(u-l):.5);
      btn.title='Cell '+(i%12)+', '+Math.floor(i/12)+'  ·  '+f(v[i],5)+' '+unit();
      btn.setAttribute('aria-label',btn.title);btn.setAttribute('aria-pressed',i===cell);
      btn.classList.toggle('sel',i===cell);
    });
    $('point').textContent='Cell ('+row[1]+', '+row[2]+')';
    $('position').textContent='Centre ('+(row[1]*20+10)+', '+(row[2]*20+10)+') mm';
    $('probe').textContent=f(row[3])+' mm   ·   Oil '+f(row[4])+' °C   ·   Plate '+f(row[5])+' °C';
    $('trace').textContent=$('field').selectedOptions[0].text+'   '+f(v[cell])+' '+unit();
    inventory($('mix'),row.slice(6).map(q=>1000*q));graph();
  }
  function branch(stage){
    const pan=b[2*stage],target=b[2*stage+1];
    $('lift').innerHTML=measure('Cumulative transfer',f(target[8]*1000,4)+' g')+measure('Sensible energy',f(target[9])+' J')+
      measure('Lifting work',f(pan[2]*1e6,2)+' µJ')+measure('Tray remaining',f(pan[3]*1000,4)+' g');
    $('energy').textContent='Patch oil '+f(target[4]/(target[3]*2010))+' °C   ·   Pre-existing patch starter 216 mg.'+
      (stage===3?' The patch transferred '+f(-target[12])+' J from oil to plate during the dwell.':'');
    inventory($('lid'),target.slice(13).map(q=>1000*q));
    Array.from($('stages').children).forEach((bt,i)=>bt.setAttribute('aria-pressed',stage===i));
  }
  function stop(){if(clock!==null)clearInterval(clock);clock=null;$('play').textContent='Play'}
  function play(){
    if(minute===180){minute=0;paint()}
    $('play').textContent='Pause';
    const tick=performance.now(),start=minute;
    clock=setInterval(()=>{
      const m=Math.min(180,start+Math.floor((performance.now()-tick)*Number($('speed').value)/60000));
      if(m!==minute){minute=m;paint()}
      if(m===180)stop();
    },32);
  }
  $('play').onclick=()=>clock===null?play():stop();
  $('rew').onclick=()=>{stop();minute=0;paint()};
  $('time').oninput=()=>{stop();minute=Number($('time').value);paint()};
  $('field').onchange=()=>{op=$('field').selectedIndex;paint()};
  $('local').onchange=paint;
  $('speed').onchange=()=>{let active=clock!==null;stop();paint();if(active)play()};
  chart.onclick=e=>{stop();minute=Math.min(180,Math.max(0,Math.round((e.offsetX-x0)/(chart.clientWidth-x0-8)*180)));paint()};
  Array.from($('stages').children).forEach((btn,i)=>btn.onclick=()=>branch(i));
  document.querySelector('main').hidden=false;$('wait').hidden=true;
  window.addEventListener('resize',graph);branch(2);paint();
}
openRecord().catch(e=>{$('wait').hidden=false;$('wait').textContent='Unable to inspect these data. Use a browser supporting DecompressionStream. '+e.message;console.error(e)});
</script></html>'''
with target.open('x',encoding='utf-8') as w:
    w.write(html.replace('@@DATA@@',json.dumps(data,separators=(',',':'))))
