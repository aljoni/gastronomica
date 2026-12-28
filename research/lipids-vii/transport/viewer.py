"""Build a standalone, read-only viewer of the 128-bin closed-column benchmark."""
from argparse import ArgumentParser
import csv
import json
import math
from pathlib import Path

MODES = ('ordered', 'donor', 'mixed', 'manufactured', 'constant', 'relative')


def pack(root):
    # Embed only validated numeric values. Geometry is shared by all six modes.
    data = {mode: [[] for _ in range(33)] for mode in MODES}
    geom = [[] for _ in range(33)]
    with (root/'slices.csv').open(encoding='ascii',newline='') as f:
        rows = csv.reader(f)
        if next(rows) != 'mode t_s i x_left_mm x_right_mm liquid_mg A_mg B_mg C_mg'.split():
            raise ValueError('Unexpected slices header')
        for mode,t,index,*values in rows:
            j = int(float(t)/8)
            if not (0 <= j <= 32 and float(t)==8*j and int(index)==len(data[mode][j])):
                raise ValueError('Unexpected history ordering')
            x0,x1,m,a,b,c = map(float,values)
            if not (0<=x0<=x1<=16 and 0<=m<=128 and 0<=a<=m+1e-9 and
                    0<=b and 0<=c and abs(math.fsum([a,b,c])-m)<1e-9):
                raise ValueError('Invalid geometry or carrier inventory')
            if mode=='ordered':
                geom[j].append([x0,x1,m])
            if [x0,x1,m]!=geom[j][int(index)]:
                raise ValueError('Unmatched geometry')
            data[mode][j].append([a,b,c])
    for history in data.values():
        for frame in history:
            if len(frame)!=129 or frame[-1][0]>1.1 or any(abs(math.fsum(r)-v)>1e-9
                                      for r,v in zip(zip(*frame),(48,64,400))):
                raise ValueError('Missing origin or cell')
    return json.dumps([geom,data],separators=(',',':'),allow_nan=False)


PAGE = """<!doctype html>
<html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'">
<title>Does a trace prove a path? · Gastronomica</title>
<style>
*{box-sizing:border-box}
:root{font:15px/1.5 system-ui,sans-serif;color:#f5f4ed;background:#0e1a1f;color-scheme:dark;
--a:#ffc777;--b:#58dcca;--c:#536d82;--dim:#b3c7cf;--line:#35505b}
body{max-width:1400px;margin:auto;padding:2.2rem 4vw;font-variant-numeric:tabular-nums}
h1{font:normal clamp(32px,4.2vw,58px)/1.15 Georgia,serif;margin:7px 0}
p{margin:.4rem 0;color:var(--dim)}header{margin-bottom:1.2rem}
header b,.label{color:var(--b);font-size:.77rem;text-transform:uppercase;letter-spacing:.15em}
section,article{background:#162932;border:1px solid var(--line);border-radius:16px;padding:1.1rem 1.25rem}
aside,nav,.wide,.keys,.controls{display:flex;align-items:center;flex-wrap:wrap;gap:.6rem}
.wide{justify-content:space-between}
button,select,input[type=number]{padding:.48rem .6rem;border:1px solid #496771;background:#213d49;
color:inherit;font:inherit;border-radius:7px;max-width:100%}
button:hover,select:hover{background:#2c505e}button,select,input{cursor:pointer}
button.primary{background:var(--b);color:#0b2027;font-weight:bold;min-width:80px}
input{accent-color:var(--b)}input[type=range]{flex:auto;min-width:100px}
#clock{font:1.35rem ui-monospace,monospace}#phase{color:var(--dim)}
nav{margin-top:.6rem}aside{margin:1rem 0;justify-content:space-between}
.keys b{color:var(--a)}.keys b+b{margin-left:.55rem;color:var(--b)}.keys b+b+b{color:#b8cede}
main{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:1rem}
article{min-width:0}article select{font-size:1.1rem}article p{min-height:3rem;margin:.55rem 0}
canvas{display:block;width:100%;height:136px;cursor:crosshair}
.trace{height:95px;margin-top:.5rem}small{color:var(--dim);font-size:.87rem}
table{table-layout:fixed;width:100%;border-collapse:collapse;font-size:.93rem;margin:.3rem 0 .8rem}
td,th{text-align:right;border-bottom:1px solid var(--line);padding:6px 0}
th{font-weight:500;color:var(--dim)}td,th{width:23%}td:first-child,th:first-child{width:31%;text-align:left}
td:nth-child(2){color:var(--a)}td:nth-child(3){color:var(--b)}
footer{margin:.9rem 0}details{background:#13242b;padding:.75rem 1rem;border-radius:10px}
summary{cursor:pointer}#probeText{margin-bottom:.8rem}
@media(max-width:880px){main{grid-template-columns:minmax(0,1fr)}article p{min-height:auto}}
@media(max-width:540px){body{padding:1.1rem .75rem}section,article{padding:.8rem}
button,select{font-size:.9rem}table{font-size:.78rem}.label{font-size:.7rem}}
</style>
<header><b>Gastronomica · Lipids VII / Tracer laboratory</b>
<h1>Does a trace prove a path?</h1>
<p>Compress a saturated column and let the liquid return. The amber pulse should miss the tube by a narrow gap if liquid stays in order. Compare how different models change its apparent arrival.</p>
</header>
<section>
<div class="wide"><div class="controls"><button id="play" class="primary">Play</button>
<button id="reset">Start</button><button id="peak">Peak</button><button id="end">Return</button>
<select id="rate" aria-label="Playback speed"><option value="4">4×</option><option value="12" selected>12×</option><option value="32">32×</option></select>
</div><div class="controls"><strong id="clock"></strong><span id="phase"></span></div></div>
<nav><button id="prev" aria-label="Previous record">−8 s</button>
<input id="seek" type="range" min="0" max="32" step="1" value="16" aria-label="Recorded time in steps of eight seconds">
<button id="next" aria-label="Next record">+8 s</button></nav>
<small>Recorded states every 8 s · 1 s integration step · 128 material cells · 512 mg of liquid · No interpolation</small>
</section>
<aside><div class="keys"><b>A · pulse</b><b>B · outer</b><b>C · remainder</b></div>
<div class="controls">
<select id="axis" aria-label="Specimen axis"><option value="x">Current position x</option><option value="X">Reference position X</option></select>
<label>Cell <input id="probe" type="number" min="0" max="127" value="120" step="1"></label>
</div></aside>
<p id="probeText"></p>
<main id="panels"></main>
<footer><div class="wide"><p>Calculated fractional origin by liquid mass. Each column spans 0–100%. The outlined tube shows its aggregate only.</p>
<button id="save">Export linked histories · CSV</button></div></footer>
<details><summary>How to read these comparisons</summary>
<p>Choose a cell on either specimen or enter its index. Widths on the current axis follow the prescribed geometry. The reference axis omits the clear tube, which has no solid material coordinate. Vertical stacking encodes fractions, without resolving layers or molecular paths.</p>
<p>To test memory, select ordered storage and peak mixing. At 128 s the tube has the same totals in both. At 256 s compare B in the outer eighth of the specimen. The tube has emptied, so a second observation is essential.</p>
<p>Diffusion and dispersion are synthetic controls. The geometry is prescribed. This one-dimensional calculation tests numerical attribution and competing assumptions. It provides no measured material properties, tissue prediction or physical validation. See the accompanying transport notes for equations, limits and refinement data.</p></details>
<script>
'use strict';
const [geometry,data]=__DATA__;
const modes={
 ordered:['Ordered storage','Zero dispersion. The liquid order survives both compression and return.'],
 donor:['Donor cells','No explicit diffusion. Passing cell averages onward spreads the tag numerically. The tube mixes on return.'],
 mixed:['Peak mixing','Ordered storage with one imposed mixing of the tube at maximum load.'],
 manufactured:['Analytical control','Diffusivity chosen for a known solution in liquid coordinates. The calculated profile has discretisation error.'],
 constant:['Constant diffusion','Assumed constant diffusivity in physical space. Tube and specimen exchange tracer.'],
 relative:['Speed-dependent dispersion','An assumed dispersion term depends on liquid speed relative to the specimen.']
};
const el=id=>document.getElementById(id);
const panels=['ordered','donor'].map((choice,k)=>{
 const box=document.createElement('article');
 box.innerHTML='<div class="wide"><span class="label">Model '+(k+1)+'</span><select aria-label="Model '+(k+1)+'"></select></div><p></p><canvas aria-label="Origin fractions by position"></canvas><table><thead><tr><th>Mass · mg</th><th>A</th><th>B</th><th>C</th></tr></thead><tbody></tbody></table><div class="wide"><strong>Pulse A in tube · mg</strong><small>0–256 s</small></div><canvas class="trace" aria-label="Pulse mass in tube over time"></canvas>';
 el('panels').append(box);
 const [map,trace]=box.querySelectorAll('canvas');
 const menu=box.querySelector('select');
 for(const [value,[title]] of Object.entries(modes))menu.add(new Option(title,value));
 menu.value=choice;menu.onchange=render;
 map.onclick=e=>{
  const x=pos(e,map)*16;
  const i=geometry[frame()].findIndex(([lo,hi],j)=>x<(reference()?(j+1)/8:hi));
  if(i>=0 && i<128){el('probe').value=i;render()}
 };
 trace.onclick=e=>seek(Math.round((e.clientX-trace.getBoundingClientRect().left-24)/(trace.getBoundingClientRect().width-32)*32));
 return {menu,map,trace,note:box.querySelector('p'),table:box.querySelector('tbody')};
});
function pos(e,c){const r=c.getBoundingClientRect();return (e.clientX-r.left)/r.width}
function frame(){return +el('seek').value}
function reference(){return el('axis').value==='X'}
function surface(canvas){
 const {width:w,height:h}=canvas.getBoundingClientRect(),scale=devicePixelRatio||1;
 canvas.width=Math.round(w*scale);canvas.height=Math.round(h*scale);
 const ctx=canvas.getContext('2d');ctx.scale(scale,scale);
 ctx.font='12px system-ui';ctx.fillStyle='#b3c7cf';
 return [ctx,w,h];
}
function section(canvas,records,geom,i){
 const [c,w]=surface(canvas),m=w/16;
 const ref=reference(),right=geom[128][0]*m;
 c.fillText(ref?'Reference specimen · mm':'Current column · mm',0,13);
 if(!ref&&right<w){c.textAlign='right';c.fillText('Tube',w,13)}
 for(let j=0;j<(ref?128:129);j++){
  const [lo,hi,mass]=geom[j];if(!mass)continue;
  const a=m*(ref?j/8:lo),b=m*(ref?(j+1)/8:hi);
  let y=107;
  for(let t=0;t<3;t++){
   c.fillStyle=['#ffc777','#58dcca','#536d82'][t];
   const h=84*records[j][t]/mass;
   c.fillRect(a,y-h,b-a,h);y-=h;
  }
 }
 if(!ref&&right<w){c.strokeStyle='#d8e3e9';c.setLineDash([4,3]);c.strokeRect(right,22,w-right-1,86);c.setLineDash([])}
 const pointer=m*(ref?(i+.5)/8:(geom[i][0]+geom[i][1])/2);
 c.fillStyle='#fff';c.fillRect(pointer-.75,16,1.5,95);
 c.fillStyle='#b3c7cf';
 for(let x=0;x<=16;x+=4){
  c.textAlign=x===0?'left':x===16?'right':'center';c.fillText(String(x),x*m,127);
 }
}
function trace(canvas,history,z){
 const [c,w,h]=surface(canvas);
 const width=w-32;
 c.fillText('1.1',0,12);c.fillText('0',0,h-18);
 c.fillText('0 s',23,h-2);c.textAlign='center';c.fillText('128 s',24+width/2,h-2);
 c.textAlign='right';c.fillText('256 s',w,h-2);
 c.fillRect(24+width*z/32-.75,0,1.5,h-15);
 c.fillStyle='#ffc777';
 history.forEach((r,j)=>{
  const x=24+width*j/32,y=h-22-r[128][0]*(h-30)/1.1;
  c.beginPath();c.arc(x,y,j===z?4:2,0,Math.PI*2);c.fill()
 });
}
function fmt(x){return x===0?'0':x<.0001?x.toExponential(1):x.toFixed(4)}
function band(frame){return frame.slice(112,128).reduce((a,r)=>a.map((v,i)=>v+r[i]),[0,0,0])}
function render(){
 const z=frame(),g=geometry[z],i=Number(el('probe').value);
 if(!Number.isInteger(i)||i<0||i>127)return;
 el('clock').textContent=8*z+' s';
 el('phase').textContent=['Initial','Compression','Peak compression','Unloading','End of return'][z===0?0:z<16?1:z===16?2:z<32?3:4];
 el('probeText').textContent='Cell '+i+' · X '+(i/8).toFixed(3)+'–'+((i+1)/8).toFixed(3)+' mm · x '+g[i][0].toFixed(3)+'–'+g[i][1].toFixed(3)+' mm · Specimen '+g[128][0].toFixed(3)+' mm';
 for(const p of panels){
  const name=p.menu.value,history=data[name],r=history[z];
  p.note.textContent=modes[name][1];
  section(p.map,r,g,i);trace(p.trace,history,z);
  p.table.replaceChildren();
  for(const [label,vals] of [['Cell '+i,r[i]],['Tube',r[128]],['Outer ⅛ · X',band(r)]]){
   const row=p.table.insertRow();row.insertCell().textContent=label;
   for(const v of vals){const cell=row.insertCell();cell.textContent=fmt(v);cell.title=String(v)}
  }
 }
}
let timer;
function stop(){clearInterval(timer);timer=null;el('play').textContent='Play'}
function seek(z){stop();el('seek').value=z;render()}
function play(){
 if(timer){stop();return}
 if(frame()===32)seek(0);
 el('play').textContent='Pause';
 timer=setInterval(()=>{el('seek').value=frame()+1;render();if(frame()===32)stop()},8000/+el('rate').value);
}
el('play').onclick=play;el('rate').onchange=()=>{if(timer){stop();play()}};
el('seek').oninput=()=>seek(frame());el('reset').onclick=()=>seek(0);el('peak').onclick=()=>seek(16);
el('end').onclick=()=>seek(32);el('prev').onclick=()=>seek(frame()-1);el('next').onclick=()=>seek(frame()+1);
el('axis').onchange=render;
el('probe').onchange=()=>{if(!el('probe').value||!el('probe').checkValidity())el('probe').value=120;render()};
window.addEventListener('resize',render);
el('save').onclick=()=>{
 const lines=['panel,mode,t_s,cell,x_left_mm,x_right_mm,liquid_mg,A_mg,B_mg,C_mg'];
 panels.forEach((p,j)=>data[p.menu.value].forEach((r,z)=>r.forEach((m,i)=>
   lines.push([j+1,p.menu.value,8*z,i,...geometry[z][i],...m].join(',')))));
 const a=document.createElement('a');
 a.href=URL.createObjectURL(new Blob([lines.join('\\n')+'\\n'],{type:'text/csv'}));
 a.download='linked-origins.csv';a.click();setTimeout(()=>URL.revokeObjectURL(a.href),5000);
};
render();
</script></html>
"""


if __name__=='__main__':
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('input',type=Path)
    parser.add_argument('output',type=Path)
    args=parser.parse_args()
    page=PAGE.replace('__DATA__',pack(args.input))
    with args.output.open('x',encoding='utf8',newline='\n') as f:
        f.write(page)
