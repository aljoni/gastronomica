#!/usr/bin/env python3
"""Export a standalone paired oven inspector from numeric research recordings."""
import argparse
import csv
import hashlib
import io
import json
import math
from pathlib import Path

HEADER = ("seconds,bakeS,door,heater,airC,wallC,rackC,tinC,vaporPa,meanC,centreC,topC,"
          "massG,waterG,depthMm,electricJ,ventJ,residualJ,residualKg").split(",")


def load(folder, opened):
    path = folder / ("opened.csv" if opened else "closed.csv")
    with path.open("rb") as stream:
        data = stream.read(2_000_001)
    if len(data) > 2_000_000:
        raise ValueError(f"{path.name} exceeds 2 MB")
    rows = csv.reader(io.StringIO(data.decode("ascii")), strict=True)
    if next(rows, None) != HEADER:
        raise ValueError(f"{path.name} has an unexpected header")
    result = []
    for t, row in enumerate(rows):
        problem = f"{path.name} at bake second {t}"
        try:
            x = list(map(float, row))
        except ValueError:
            raise ValueError(f"Expected numeric data in {problem}") from None
        if len(x) != len(HEADER) or any(not math.isfinite(v) or abs(v) > 1e15 for v in x):
            raise ValueError(f"Malformed or out-of-range data in {problem}")
        if (t > 1200 or x[1] != t or x[0] < 0 or (t and abs(x[0] - result[0][0] - t) > 1e-6)
                or x[2] != int(opened and 480 <= t < 500) or x[3] not in (0, 1)):
            raise ValueError(f"Unexpected time or control in {problem}")
        if (min(x[4:8] + x[9:12]) <= -273.15 or x[8] < 0 or x[12] <= 0
                or not 0 <= x[13] <= x[12] or x[14] <= 0 or x[15] < 0
                or (t and x[15] < result[-1][15])):
            raise ValueError(f"Inconsistent physical quantity in {problem}")
        result.append(x)
    if len(result) != 1201:
        raise ValueError(f"Incomplete recording in {path.name}")
    return result, hashlib.sha256(data).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    try:
        a, ha = load(args.folder, False)
        b, hb = load(args.folder, True)
        if any(x[0] != y[0] for x, y in zip(a, b)) or a[:480] != b[:480]:
            raise ValueError("Recordings disagree on kitchen times or pre-intervention history")
        payload = json.dumps([a, b], separators=(",", ":"), allow_nan=False)
        text = PAGE.replace("@DATA@", payload).replace("@A@", ha).replace("@B@", hb)
        with args.output.open("x", encoding="utf-8", newline="\n") as output:
            output.write(text)
    except (ValueError, OSError, csv.Error) as error:
        parser.error(str(error))


PAGE = """<!doctype html>
<html lang="en-GB"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'">
<title>The British Kitchen · Oven door experiment</title>
<style>
*{box-sizing:border-box}
:root{color-scheme:dark;--ember:#ffae68;--sea:#76dec6;--pale:#acaead;--rule:#373c40}
body{background:#131619;color:#f3f0e9;font:15px/1.45 system-ui,sans-serif;font-variant-numeric:tabular-nums;margin:0 auto;padding:clamp(16px,3vw,38px);max-width:1370px}
small,footer,details{color:var(--pale);font-size:13px}
header{display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid var(--rule);padding-bottom:14px}
header strong,caption{color:var(--ember);font-size:12px;font-weight:650;text-transform:uppercase;letter-spacing:.12em}
h1{font:normal clamp(30px,4vw,46px)/1.12 Georgia,serif;letter-spacing:-.03em;margin:22px 0 8px}
p{margin:0 0 16px;color:#c3c7c8}
main{display:grid;grid-template-columns:minmax(0,1.65fr) minmax(425px,1fr);gap:20px}
section,aside{background:#1b1f23;border:1px solid var(--rule);border-radius:12px;padding:18px;min-width:0}
.controls,.legend{display:flex;align-items:center;gap:9px;flex-wrap:wrap}
.controls{justify-content:space-between}
button,select{font:inherit;background:#292e33;border:1px solid #484f54;border-radius:6px;color:inherit;padding:6px 9px;cursor:pointer}
button:hover,select:hover{border-color:var(--ember)}
:focus-visible{outline:2px solid var(--ember);outline-offset:2px}
.legend{margin:14px 0 4px;font-size:13px;gap:16px}
.a{color:var(--sea)} .b{color:var(--ember)} .delta{color:#eff0ff}
.legend span:before{content:"";display:inline-block;width:21px;border-top:2px solid;vertical-align:middle;margin-right:6px}
.legend .a:before{border-top-style:dashed}
.legend .band:before{border:0;background:#865739;height:12px;width:12px}
svg{width:100%;display:block;cursor:crosshair;touch-action:pan-y}
input{width:calc(100% - 73px);margin:12px 3px 12px 70px;accent-color:var(--ember)}
#moment{font-size:18px}
#peak{font-size:14px;margin-top:12px}
table{font-size:13px;width:100%;border-collapse:collapse;white-space:nowrap}
td,th{text-align:right;padding:5px 0;font-weight:450}
th:first-child{text-align:left}tr{border-bottom:1px solid #2c3237}
tr.selected{background:#31363b}caption{text-align:left;padding:0 0 6px}
th button{border:0;background:none;font-size:inherit;padding:0;text-align:left}
th button:hover{text-decoration:underline}
aside p{margin:14px 0 0;font-size:13px}
footer,details{margin-top:16px}summary{cursor:pointer}
code{overflow-wrap:anywhere}details p{margin:10px 0}
@media(max-width:990px){main{display:block}aside{margin-top:16px}}
@media(max-width:540px){section,aside{padding:11px}header{display:block}header small{display:block}table{font-size:11px}button,select{font-size:13px}.legend{gap:9px;font-size:12px}body{padding:10px}}
</style>
<header><strong>Gastronomica &nbsp; / &nbsp; The British Kitchen</strong><small>Research Lab &nbsp; · &nbsp; Numerical experiment</small></header>
<h1>Twenty seconds with the door open</h1>
<p>Both runs start with the same loaded tin. During baking, only the comparison door opens, from 480 s to 500 s.</p>
<noscript>Enable local JavaScript to inspect these embedded recordings.</noscript>
<main>
<section>
<div class="controls">
<select aria-label="Recorded quantity" id="field"></select>
<button id="zoom" aria-pressed="false">Detail · 450–570 s</button>
</div>
<div class="legend"><span class="a">Closed</span><span class="b">Opened</span><span class="band">Door open</span></div>
<svg id="plot" role="img" aria-label="Paired histories and their difference by bake second"></svg>
<div class="controls"><strong id="moment"></strong><small id="clock"></small></div>
<input type="range" min="0" max="1200" value="500" id="cursor" aria-label="Bake time in seconds">
<div class="controls"><button data-t="480">At opening · 480 s</button><button data-t="500">At closure · 500 s</button>
<small>Drag the plot or use ← → on the slider.</small></div>
<p id="peak"></p>
<small>Each marker is a recorded second. Lines join samples. Δ is the opened run minus the closed run. Each chart has its own scale.</small>
</section>
<aside>
<table id="table"><caption>At the cursor</caption>
<thead><tr><th scope="col">Field</th><th scope="col" class="a">Closed</th><th scope="col" class="b">Opened</th><th scope="col">Δ</th></tr></thead>
<tbody></tbody></table>
<p>Choose a quantity in the table to plot it. Door and heater states apply to the following interval. Residuals diagnose numerical balance.</p>
</aside>
</main>
<footer>
<p><b>Scope</b> &nbsp; Simulated temperatures and inventories. Depth reflects water shrinkage only. The starting fill exceeds its assigned volume by about 0.95%. The model clips the calculated gas space at zero. This test cannot predict steam lift or collapse. It has no matched physical validation. Never use it to assess food safety or suitability for consumption.</p>
<details><summary>Field definitions and source fingerprints</summary>
<p>Mean temperature uses heat capacity as weight. Centre is the half-depth probe. Top is the uppermost cell. Energy totals include preheating and loading. Vent energy is cumulative net enthalpy carried out by air exchange. Electric and vent readings convert joules to kilojoules. Differences use unrounded samples. SHA-256 identifies each original CSV input. A matching digest alone does not verify a replay.</p>
Closed · <code>@A@</code><br>Opened · <code>@B@</code></details>
<p style="margin-top:14px">Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.</p>
</footer>
<script>
"use strict";
const [a,b]=@DATA@;
const el=id=>document.getElementById(id);
const svg=el('plot'),field=el('field'),cursor=el('cursor'),zoom=el('zoom');
const labels=['Kitchen','Bake','Door','Heater','Air','Wall','Rack','Tin','Vapour','Mean','Centre','Top','Mass','Water','Depth','Electric','Vent','Residual','Residual'];
const units=['s','s','','','°C','°C','°C','°C','Pa','°C','°C','°C','g','g','mm','kJ','kJ','J','kg'];
const table=el('table').tBodies[0],rows=[];
for(let j=2;j<labels.length;j++){
  const tr=rows[j]=table.insertRow(),th=document.createElement('th');
  tr.append(th);th.scope='row';
  if(j<4) th.textContent=labels[j];
  else {
    const name=labels[j]+' · '+units[j],button=document.createElement('button');
    field.add(new Option(name,j));button.textContent=name;th.append(button);
    button.onclick=()=>{field.value=j;draw()};
  }
  for(let i=0;i<3;i++)tr.insertCell();
}
function val(d,t,j){return d[t][j]/(j===15||j===16?1000:1)}
function diff(t,j){return val(b,t,j)-val(a,t,j)}
function fmt(x,signed=false){
  const n=Math.abs(x);
  const str=n===0?'0':n<.001||n>=1e5?n.toExponential(2):n.toFixed(n<1?4:n<100?3:2);
  return (x<0?'−':signed&&x>0?'+':'')+str;
}
function shape(tag,attrs,text){
  const s=document.createElementNS('http://www.w3.org/2000/svg',tag);
  for(const [k,v] of Object.entries(attrs))s.setAttribute(k,v);
  if(text!==undefined)s.textContent=text;
  svg.append(s);return s;
}
const text=(x,y,v,anchor='start')=>shape('text',{x,y,fill:'#c5c8c9','font-size':12,'text-anchor':anchor},v);
const line=(x1,y1,x2,y2,stroke='#3b4047')=>shape('line',{x1,y1,x2,y2,stroke});
let x,locate,drawCursor;
function draw(){
  svg.replaceChildren();
  const w=svg.clientWidth,l=78,r=w-11,h=392,lo=+cursor.min,hi=+cursor.max,j=+field.value;
  svg.setAttribute('height',h);
  x=t=>l+(t-lo)*(r-l)/(hi-lo);
  locate=px=>Math.max(lo,Math.min(hi,Math.round(lo+(px-l)*(hi-lo)/(r-l))));
  const ts=Array.from({length:hi-lo+1},(_,i)=>lo+i);
  const A=ts.map(t=>val(a,t,j)),B=ts.map(t=>val(b,t,j)),D=ts.map(t=>diff(t,j));
  function axis(title,values,top,bottom){
    let mn=Math.min(...values),mx=Math.max(...values);
    if(mn===mx){mn-=1;mx+=1}
    const y=v=>bottom-(v-mn)*(bottom-top)/(mx-mn);
    const offset=mn>0&&(mx-mn)<.01?mn:0;
    text(1,top-16,offset?title+' above '+offset.toPrecision(10):title);
    shape('rect',{x:x(480),y:top,width:x(500)-x(480),height:bottom-top,fill:'#503927'});
    for(let k=0;k<=4;k++){
      const v=mn+(mx-mn)*k/4;
      line(l,y(v),r,y(v));text(l-7,y(v)+4,fmt(v-offset),'end');
    }
    if(mn<0&&mx>0)line(l,y(0),r,y(0),'#7c848c');
    return y;
  }
  const unit=units[j],upper=axis(labels[j]+' · '+unit,[...A,...B],38,199);
  const lower=axis('Δ · '+unit,[0,...D],247,350);
  const marks=[];
  function series(v,y,color,dash){
    const pts=v.map((z,i)=>x(ts[i])+','+y(z)).join(' ');
    shape('polyline',{points:pts,fill:'none',stroke:color,'stroke-width':2,'stroke-dasharray':dash});
    const dot=shape('circle',{r:4,fill:color,stroke:'#17191c'});
    marks.push(t=>{dot.setAttribute('cx',x(t));dot.setAttribute('cy',y(v[t-lo]))});
  }
  series(B,upper,'#ffae68','none');series(A,upper,'#76dec6','6 4');series(D,lower,'#eff0ff','none');
  const ticks=lo===0?(w<440?[0,480,840,1200]:[0,240,480,720,960,1200]):
    (w<440?[450,480,500,530,570]:[450,480,500,520,540,570]);
  for(const t of ticks)text(x(t),370,t,t===hi?'end':t===lo?'start':'middle');
  text((l+r)/2,389,'Bake time · s','middle');
  const cross=[line(0,38,0,199,'#fbfaf5'),line(0,247,0,350,'#fbfaf5')];
  drawCursor=t=>{
    for(const mark of marks)mark(t);
    for(const s of cross){s.setAttribute('x1',x(t));s.setAttribute('x2',x(t))}
  };
  const k=D.reduce((m,v,i)=>Math.abs(v)>Math.abs(D[m])?i:m,0);
  el('peak').textContent=D[k]===0?'No recorded difference in this interval.':
    'Largest absolute difference in view · Δ '+fmt(D[k],true)+' '+unit+' at '+ts[k]+' s';
  update();
}
function update(){
  const t=+cursor.value;
  drawCursor(t);
  el('moment').textContent='Bake · '+t+' s';
  el('clock').textContent='Kitchen · '+a[t][0]+' s';
  for(let j=2;j<labels.length;j++){
    const tr=rows[j];
    tr.classList.toggle('selected',j===+field.value);
    const print=v=>j===2?(v?'Open':'Shut'):j===3?(v?'On':'Off'):fmt(v);
    tr.cells[1].textContent=print(val(a,t,j));tr.cells[2].textContent=print(val(b,t,j));
    tr.cells[3].textContent=j<4?'—':fmt(diff(t,j),true);
  }
}
function seek(t){cursor.value=t;update()}
function point(e){seek(locate(e.clientX-svg.getBoundingClientRect().left))}
svg.onpointerdown=e=>{svg.setPointerCapture(e.pointerId);point(e)};
svg.onpointermove=e=>{if(svg.hasPointerCapture(e.pointerId))point(e)};
for(const btn of document.querySelectorAll('[data-t]'))btn.onclick=()=>seek(btn.dataset.t);
zoom.onclick=()=>{
  const focus=cursor.min==='0',t=+cursor.value;
  cursor.min=focus?450:0;cursor.max=focus?570:1200;
  cursor.value=focus&&(t<450||t>570)?500:t;
  zoom.setAttribute('aria-pressed',focus);zoom.textContent=focus?'Full · 0–1200 s':'Detail · 450–570 s';draw();
};
cursor.oninput=update;field.onchange=draw;window.addEventListener('resize',draw);draw();
</script></html>
"""

if __name__ == "__main__":
    main()
