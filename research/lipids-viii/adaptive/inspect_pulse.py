"""Build a network-free inspector from the accepted numerical controls."""
import csv
import json
from pathlib import Path
import sys

root = Path(sys.argv[1])
profiles = json.loads((root/"profiles.json").read_text())
with (root/"summary.csv").open() as f:
    rows = list(csv.DictReader(f))
profiles["audit"] = json.loads((root/"audit.json").read_text())
profiles["rows"] = {r["id"]: {key: value if key in ["mode", "scheme", "id"] else float(value)
                              for key, value in r.items()} for r in rows}
payload = json.dumps(profiles, separators=(",", ":"), allow_nan=False).replace("<", "\\u003c")
page = r"""<!doctype html>
<html lang="en"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'">
<title>Closed pulse · Lipids VIII</title>
<style>
:root{color-scheme:dark;--fg:#f9efdc;--bg:#081625;--mid:#b8c7d8;--rule:#314960;--a:#60e0cd;--b:#ffb475}
*{box-sizing:border-box}
body{max-width:1120px;margin:auto;padding:clamp(12px,3vw,34px);background:var(--bg);font:16px/1.45 system-ui,sans-serif;color:var(--fg)}
h1{font:500 clamp(29px,5vw,56px)/1.12 Georgia,serif;margin:.35em 0 .25em}
h2{font-size:18px;margin:0}
p{color:var(--mid);max-width:84ch;margin:5px 0 14px}
.k{letter-spacing:.17em;font-weight:700;color:var(--a);font-size:12px;text-transform:uppercase}
button,select{font:inherit;font-size:14px;color:var(--fg);border:1px solid #476179;background:#13283c;border-radius:5px;padding:8px}
button{cursor:pointer}
button:hover,button:focus-visible{border-color:var(--a);background:#203f50}
select{width:100%;margin:3px 0 8px}
nav,.row{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
.row{justify-content:space-between}
.choices{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(360px,100%),1fr));gap:6px 18px;margin:14px 0 4px}
label,small,.hint{font-size:14px;color:var(--mid)}
strong{color:var(--fg)}
.a{color:var(--a)}
.b{color:var(--b)}
.panel{padding:16px clamp(10px,2vw,22px);margin:10px 0;background:#0d2033;border:1px solid var(--rule);border-radius:8px}
canvas{width:100%;height:250px;display:block}
#mesh{height:57px}
input[type=range]{width:100%;accent-color:var(--a);margin:6px 0}
table{width:100%;font-variant-numeric:tabular-nums;font-size:14px;border-collapse:collapse}
td,th{padding:4px 0;text-align:right;border-bottom:1px solid var(--rule)}
td:first-child,th:first-child{text-align:left}
code{overflow-wrap:anywhere}
details{margin:18px 0}
summary{cursor:pointer}
#description{min-height:2em;font-size:15px;color:var(--fg);margin:11px 0}
@media(max-width:440px){table{font-size:12px}.panel{padding-left:6px;padding-right:6px}}
</style></head><body>
<div class="k">Gastronomica · Lipids VIII / Synthetic test</div>
<h1>Who gets the finer grid?</h1>
<p>Three labels share 512 mg of liquid. A prescribed tube window grows until 128 s and closes by 256 s. Compare the computed quantities with a known mathematical solution. These are unvalidated numerical controls in one dimension.</p>
<nav id="stories" aria-label="Guided comparisons"></nav>
<div id="description"></div>
<div class="choices">
<label class="a">Run 1 · solid<select id="left"></select></label>
<label class="b">Run 2 · dashed<select id="right"></select></label>
</div>
<div class="hint">N is the fine-equivalent cell count. k counts steps in 128 s. r counts grid decisions per 128 s on adaptive runs.</div>
<section class="panel">
<div class="choices" style="margin-top:0">
<label>Observation<select id="tag"><option value="a">A · peak tube at 128 s</option><option value="b">B · outer eighth at 256 s</option></select></label>
<label>Profile over the entire column<select id="quantity"><option value="error">Signed error per bin / mg</option><option value="amount">Integrated mass per bin / mg</option></select></label>
</div>
<div class="hint" id="scope"></div>
<canvas id="plot" aria-label="Cell integrals in 64 fixed liquid-coordinate bins. Use the slider and table for numbers."></canvas>
<label>Inspect a bin <strong id="binLabel"></strong><input type="range" min="0" max="63" value="56" id="bin"></label>
<div id="reading" aria-live="polite"></div>
</section>
<section class="panel">
<div class="row"><h2>Mesh history</h2><div class="hint">Brightness tracks cells per bin</div></div>
<p class="hint">Discrete grid decisions only. The profiles above remain fixed at their labelled times. Instantaneous projection controls leave the working mesh unchanged.</p>
<canvas id="mesh" aria-label="Working cell density of each run at the selected time"></canvas>
<label>Time <strong id="clock"></strong><input type="range" id="time" min="0" max="255" value="120"></label>
<div id="count" class="hint"></div>
</section>
<div class="row"><div class="hint">Recorded calculations · no state interpolation</div><button id="save">Export comparison CSV</button></div>
<details><summary>Reading the experiment</summary>
<p>y is cumulative liquid volume from the sealed end, divided by the initial volume. A starts in [5/8, 23/32) and B in [7/8, 1]. C fills the remainder. Each bin spans 1/64 of the liquid. At peak the tube is y ≥ 3/4. On return the outer eighth belongs to the specimen. The model has reflecting ends and a prescribed dimensionless dispersion coefficient of 1/8192.</p>
<p>All tracks changes in A, B and C. One monitors A alone. Tight uses more aggressive coarsening. Uniform keeps the same cells. Delta uses two implicit Euler startup steps then Crank–Nicolson, raw omits the startup, be uses implicit Euler throughout. A projection pass coarsens by 8 and restores the grid at the peak with no time advance.</p>
<p>Cell updates exclude mesh management overhead. The guide on the plot marks the selected window. The step profiles use cell integrals. The error axis rescales for each pair. L1 sums absolute errors in all 64 bins. First crossings are sampled on the numerical clock. These fractions cannot recover molecular paths. Refining this surrogate cannot validate food material properties.</p>
</details>
<script>
'use strict';
const D=__RECORDS__, $=x=>document.getElementById(x), runs=D.rows;
const teal='#60e0cd', amber='#ffb475', white='#f9efdc', grey='#b8c7d8';
const num=x=>x===0?'0':Math.abs(x)<.0001?x.toExponential(3):+x.toPrecision(7);
const whole=x=>x.toLocaleString('en-US');
const guides=[
 ['One label','one_8192_1024_16_0_delta','uniform_2752_1024_16_0_delta','b','Refining around A improves its profile while B pays a price. Switch between the two tags.'],
 ['All labels','all_8192_1024_16_0_delta','uniform_3648_1024_16_0_delta','b','Tracking all three labels reduces both profile errors at slightly fewer cell updates here.'],
 ['One projection','uniform_1024_1024_16_1_delta','uniform_1024_1024_16_0_delta','b','A single coarsen-and-restore at 128 s preserves every fixed bin. Watch what happens to B later.'],
 ['Same work','all_131072_1024_16_0_delta','all_65536_2048_16_0_delta','a','Twice the fine resolution or twice the steps? With equal cell updates the answer depends on which tag you observe.'],
 ['Rare regridding','all_8192_1024_1_0_delta','uniform_2752_1024_16_0_delta','a','Only reconsidering the grid at peak loses on both tags at equal cell updates.']
];
for(const key of ['left','right']){
  for(const run of Object.values(runs)){
    const text=[run.mode,'N '+whole(run.n),'k '+run.k,run.mode==='uniform'?'':'r '+run.refresh,run.scheme,run.passes?run.passes+' projection(s)':''].filter(Boolean).join(' · ');
    $(key).add(new Option(text,run.id));
  }
  $(key).onchange=()=>{$('description').textContent='Custom comparison. Check each resolution, timestep and grid schedule.';draw()};
}
function guide([name,a,b,t,desc]){
  $('left').value=a;$('right').value=b;$('tag').value=t;$('quantity').value='error';$('bin').value=t==='a'?48:56;
  $('description').textContent=desc;draw();
}
for(const g of guides){const btn=document.createElement('button');btn.textContent=g[0];btn.onclick=()=>guide(g);$('stories').append(btn)}
function ctx(id){
  const canvas=$(id), w=canvas.clientWidth,h=canvas.clientHeight,scale=window.devicePixelRatio||1;
  canvas.width=Math.round(w*scale);canvas.height=Math.round(h*scale);
  const c=canvas.getContext('2d');c.scale(scale,scale);c.lineWidth=1.8;c.font='12px system-ui';return [c,w,h];
}
const ids=()=>[$('left').value,$('right').value];
function draw(){
  const pair=ids(), t=$('tag').value, a=t==='a', bin=+$('bin').value, time=+$('time').value;
  const labels=pair.map(id=>runs[id]), ref=D[t], main=pair.map(id=>D.profiles[id][t]);
  const amount=$('quantity').value==='amount', data=amount?[...main,ref]:main.map(m=>m.map((y,i)=>y-ref[i]));
  const [c,w,h]=ctx('plot'), top=18, base=h-28, left=69, width=w-left-8;
  const scale=amount?8:Math.max(...data.flat().map(Math.abs),1e-14), lo=amount?0:-scale;
  const X=i=>left+i*width/64,Y=v=>base-(v-lo)*(base-top)/(scale-lo);
  const windowStart=a?48:56;
  c.fillStyle='#b9d5e416';c.fillRect(X(windowStart),top,X(64)-X(windowStart),base-top);
  c.fillStyle='#ffcf7e44';c.fillRect(X(bin),top,width/64,base-top);
  c.textAlign='right';
  for(const v of [lo,(lo+scale)/2,scale]){
    c.fillStyle=grey;c.fillText(v===0||amount?v:v.toExponential(1),left-6,Y(v)+4);
    c.fillStyle='#68839766';c.fillRect(left,Y(v),width,1);
  }
  for(const v of [0,.25,.5,.75,1]){c.fillStyle=grey;c.textAlign='center';c.fillText(v,X(64*v),h-7)}
  for(let i=data.length-1;i>=0;i--){
    c.strokeStyle=[teal,amber,white][i];c.setLineDash([[],[6,5],[1,4]][i]);c.beginPath();
    data[i].forEach((v,j)=>{c.lineTo(X(j),Y(v));c.lineTo(X(j+1),Y(v))});c.stroke();
  }
  $('scope').textContent='Liquid coordinate y · shaded window from '+windowStart/64+' to 1'+(amount?' · dotted analytical solution':' · rescaled vertical axis');
  $('binLabel').textContent=(bin+1)+' of 64   /   y = '+bin+'/64 to '+(bin+1)+'/64';
  const metrics=[
    ['Selected bin / mg',...main.map(m=>num(m[bin])),num(ref[bin])],
    ['Bin error / mg',...main.map(m=>num(m[bin]-ref[bin])), '0'],
    ['Window / mg',...labels.map(r=>(a?r.A_peak_mg:r.B_return_mg).toFixed(8)), (a?D.audit.A_peak_mg:D.audit.B_return_mg).toFixed(8)],
    ['Abs. error / mg',...labels.map(r=>num(a?r.A_peak_abs_mg:r.B_return_abs_mg)),'0'],
    ['Profile L1 / mg',...labels.map(r=>num(a?r.A_peak_L1_mg:r.B_return_L1_mg)),'0'],
    ['Cell updates',...labels.map(r=>whole(r.updates)),'—'],
    ['Remap ½L1 / mg',...labels.map(r=>num(a?r.A_remap_mg:r.B_remap_mg)),'—'],
    ['A ≥ 0.01 mg (time in s)',...labels.map(r=>r.A_cross_in_s),D.audit.A_cross_in_s.toFixed(5)],
    ['A < 0.01 mg again (s)',...labels.map(r=>r.A_cross_out_s),D.audit.A_cross_out_s.toFixed(5)]
  ];
  $('reading').innerHTML='<div style="overflow:auto"><table><thead><tr><th>Reading</th><th class="a">Run 1</th><th class="b">Run 2</th><th>Exact¹</th></tr></thead><tbody>'+metrics.map(r=>'<tr>'+r.map(x=>'<td>'+x+'</td>').join('')+'</tr>').join('')+'</tbody></table></div><small>¹ Continuum solution, rounded. A crossings refer to the moving tube in both views.</small>';
  const [m,mw]=ctx('mesh');
  const schedules=pair.map((id,i)=>{
    const plans=D.profiles[id].mesh;
    return plans[Math.floor(time/256*plans.length)].map(p=>labels[i].n/64/p);
  });
  const max=Math.max(...labels.map(r=>r.n/64));
  schedules.forEach((schedule,j)=>schedule.forEach((v,i)=>{
    m.fillStyle=[teal,amber][j];m.globalAlpha=.08+.92*v/max;m.fillRect(i*mw/64,30*j,mw/64-.6,23);
    if(i===bin){m.globalAlpha=1;m.strokeStyle=white;m.strokeRect(i*mw/64+1,30*j+1,mw/64-2,21)}
  }));
  $('clock').textContent=time+' s · '+whole(max)+' cells per bin at full brightness';
  $('count').textContent=schedules.map((s,i)=>'Run '+(i+1)+' · '+s[bin]+' in selected bin, '+whole(s.reduce((a,b)=>a+b))+' total').join('   /   ');
}
$('plot').onclick=e=>{$('bin').value=Math.floor((e.offsetX-69)*64/($('plot').clientWidth-77));draw()};
for(const id of ['tag','quantity','bin','time'])$(id).oninput=draw;
window.addEventListener('resize',draw);
$('save').onclick=()=>{
 const lines=['run,time_s,tag,bin_index_0,mass_mg,analytical_mg'];
 for(const id of ids())for(const t of ['a','b'])D.profiles[id][t].forEach((v,i)=>lines.push([id,t==='a'?128:256,t.toUpperCase(),i,v,D[t][i]].join(',')));
 const link=document.createElement('a');link.href=URL.createObjectURL(new Blob([lines.join('\n')+'\n'],{type:'text/csv'}));
 link.download='pulse-pair.csv';link.click();setTimeout(()=>URL.revokeObjectURL(link.href),5000);
};
guide(guides[1]);
</script></body></html>"""
with (root/"pulse.html").open("x", encoding="utf-8") as out:
    out.write(page.replace("__RECORDS__",payload))
