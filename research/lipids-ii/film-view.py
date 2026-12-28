"""Self-contained gravity current inspector. python3 -IB film-view.py RESULTS NEW.html"""
import argparse
import csv
import hashlib
import json
import math
from pathlib import Path


def load(directory):
    data, digests, tables = {}, {}, {}
    for name in ('film-profile', 'trough', 'similarity'):
        p = directory / (name + '.csv')
        raw = p.read_bytes()
        data[name] = raw.decode('utf-8')
        digests[name] = hashlib.sha256(raw).hexdigest()
        rows = []
        for r in csv.DictReader(data[name].splitlines()):
            values = {k: float(v) if v != '' else None for k, v in r.items()}
            if any((v is None and k != 'T_C') or (v is not None and not math.isfinite(v))
                   for k, v in values.items()):
                raise ValueError('Invalid entry ' + name)
            rows.append(values)
        if not rows:
            raise ValueError('Empty ' + name)
        tables[name] = rows

    field = tables['film-profile']
    if len(field) != 1760:
        raise ValueError('Expected eleven complete profiles')
    for j, r in enumerate(field):
        t, i = divmod(j, 160)
        if (r['t_s'] != t or r['i'] != i or abs(r['x_mm'] - (2*i - 159)) > 1e-8
                or not 0 <= r['height_mm'] <= 1.5
                or (r['height_mm'] == 0) != (r['T_C'] is None)
                or (r['T_C'] is not None and not 83 <= r['T_C'] <= 90.0000001)):
            raise ValueError('Incompatible profile row ' + str(j))

    series = {}
    for r in tables['trough']:
        if r['n'] == 160:
            series.setdefault(r['mu_Pa_s'], []).append(r)
    if sorted(series) != [.01, .02, .04] or any(
            [r['t_s'] for r in group] != list(range(11)) for group in series.values()):
        raise ValueError('Incompatible viscosity sweep')
    for t, r in enumerate(series[.02]):
        cells = field[t*160:(t+1)*160]
        h = math.fsum(c['height_mm'] for c in cells)
        mean = math.fsum(c['T_C']*c['height_mm'] for c in cells if c['T_C'] is not None)/h
        rms = math.sqrt(math.fsum((c['x_mm']**2 + 4/12)*c['height_mm'] for c in cells)/h)
        if (abs(h*.001*.002*.1*900-r['mass_kg']) > 1e-12 or abs(mean-r['mean_C']) > 1e-8
                or abs(rms*.001-r['rms_m']) > 1e-10):
            raise ValueError('Inconsistent film and integral records at ' + str(t))
    return json.dumps(dict(raw=data, sha=digests), allow_nan=False).replace('<', r'\u003c')


PAGE = r'''<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Oil in motion · Gastronomica</title>
<style>
:root{--bg:#f1f1eb;--ink:#173c34;--dim:#526960;--a:#046e64;--b:#ad4824;--line:#ced6cd;--card:#fffef9}
*{box-sizing:border-box}
body{margin:0;color:var(--ink);background:var(--bg);font:14px/1.45 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;font-variant-numeric:tabular-nums}
main{max-width:1220px;padding:26px 3%;margin:auto}
.flex,.grid{display:flex;align-items:center;gap:12px;flex-wrap:wrap;justify-content:space-between}
.grid{display:grid;align-items:stretch;grid-template-columns:1fr 1fr;margin:12px 0}
header,b.k{font-size:11px;font-weight:750;letter-spacing:.14em;text-transform:uppercase;color:var(--a)}
b.k{text-transform:none}header{border-bottom:1px solid var(--line);padding-bottom:13px}
h1,h2{font:normal 42px/1.1 Georgia,serif;margin:20px 0 6px}
em{color:var(--a)}h2{font-size:25px;margin:0 0 5px}
p{color:var(--dim);margin:6px 0 12px}p:last-child{margin-bottom:0}
article,details,nav{border:1px solid var(--line);padding:18px;background:var(--card);border-radius:10px;margin-top:12px;min-width:0}
.grid article{margin:0}
nav{background:#103931;color:white;padding:12px 17px}
button,summary{cursor:pointer;font-weight:650}button{background:var(--bg);color:var(--ink);border:1px solid var(--line);border-radius:6px;padding:8px 12px}
nav button{background:transparent;border-color:#57756f;color:white}
#play{background:#f5d386;color:var(--ink);width:85px}
input{min-width:90px;flex:1;accent-color:var(--a)}#time{accent-color:#f5d386}
output{font-weight:650}#clock{min-width:72px;font-size:20px}
#metrics div{flex:1;min-width:120px;color:var(--dim)}#metrics strong{display:block;font:24px Georgia;color:var(--ink)}
svg{width:100%;display:block;font:14px -apple-system,sans-serif;fill:var(--dim)}
#section{cursor:crosshair}
i{display:inline-block;width:85px;height:9px;border-radius:4px;background:linear-gradient(90deg,#0a706c,#e1a43c,#b34524)}
aside{padding:12px;border-radius:6px;background:var(--bg)}
table{border-collapse:collapse;text-align:right;width:100%;font-size:13px}
td,th{white-space:nowrap;padding:6px;border-bottom:1px solid var(--line)}
.scroll{overflow-x:auto}code{overflow-wrap:anywhere;font-size:12px}
@media(max-width:760px){.grid{grid-template-columns:1fr}article,details{padding:12px}#time{flex-basis:100%}h1{font-size:34px}#section{font-size:23px}#section .odd{display:none}.legend span{display:inline-block}.legend{font-size:13px}.scroll:has(table)::before{content:'Scroll table horizontally for all columns';color:var(--dim);font-size:12px}}
@media(max-width:470px){#section{font-size:27px}.legend span{display:block;margin-top:3px}}
</style></head>
<body><main>
<header class="flex"><span>Gastronomica　/　Lipids II</span><span>Gravity current　·　Numerical study</span></header>
<h1>After collection, <em>oil in motion</em></h1>
<p>At 300 s, the open extraction case transfers its collected liquid to a separate level trough. The new clock starts at gate release. The initial 80 mm × 100 mm footprint is prescribed. This study does not predict how a free pat drains or wets cookware.</p>
<nav class="flex" aria-label="Recorded time"><button id="play">Play</button><button id="prev" aria-label="Previous sample">−1 s</button><button id="next" aria-label="Next sample">+1 s</button><output id="clock"></output><input id="time" aria-label="Seconds after gate release" type="range" min="0" max="10" value="5"><span>11 recorded states</span></nav>
<article>
<div class="flex"><div><b class="k">REFERENCE　/　20 mPa·s</b><h2>Longitudinal section</h2></div><div class="legend">Depth-mean temperature　<span>83 °C <i></i> 90 °C</span></div></div>
<div class="scroll"><svg id="section" viewBox="-15 -15 950 283" role="img" aria-label="Oil depth and temperature in a level channel"></svg></div>
<aside class="flex"><label for="cell">Probe cell</label><input id="cell" type="range" min="0" max="159" value="80"><output id="probe"></output></aside>
<p>Click a cell or move the probe. Vertical scale exaggerated 48×. Dashed outline shows the initial gate fill. Each 2 mm cell has one temperature through its depth. Dry sites have no temperature. Near-dry numerical tails cannot resolve a physical wetting front.</p>
<div class="flex" id="metrics"></div>
</article>
<article>
<div class="flex"><h2>Varying the viscosity</h2><div id="key"></div></div>
<div class="grid"><div><b>RMS distance from centre · mm</b><svg id="spread" viewBox="0 0 480 192"></svg></div><div><b>Mass-mean temperature · °C</b><svg id="heat" viewBox="0 0 480 192"></svg></div></div>
<div class="scroll"><table><thead><tr><th>Viscosity · mPa·s</th><th>RMS · mm</th><th>Mean · °C</th><th>Heat in · J</th><th>Dissipated · µJ</th></tr></thead><tbody id="runs"></tbody></table></div>
<p>Independent constant-viscosity hypotheses, 160 cells each. Lines join one-second samples for readability. The cursor marks the selected state. RMS measures the distribution of mass about the channel centre, not a front position.</p>
</article>
<details><summary>Assumptions and reference balances</summary>
<p>One-dimensional Newtonian liquid under gravity, sealed ends, no slip. Density 900 kg/m³, specific heat 2010 J/(kg·K), 90 °C plate, effective exchange 10 W/(m²·K). Passive heat transport. Gravity losses go to the bath. No capillarity, inertia, phase change or evaporation. Horizontal position spans 320 mm. Integration step 0.5 ms.</p>
<div id="ledger"></div><p>Thermal balance compares sensible energy change against supplied heat. Mechanical balance combines gravitational potential change and dissipation. Numerical repeatability provides no independent physical validation.</p></details>
<details><summary>Independent similarity benchmark · grid and step sensitivity</summary>
<p>Separate unheated test using a smooth-centred, compact profile in place of the gate. The relative L¹ error compares final depths with cell averages of the analytical solution by quadrature. Keep steps fixed at 16,000 to compare grids or cells fixed at 160 to compare steps. Reducing the step alone need not reduce the combined error.</p>
<div class="scroll"><table><thead><tr><th>Cells</th><th>Steps</th><th>Δt · ms</th><th>Relative L¹</th><th>RMS · mm</th><th>Exact RMS · mm</th></tr></thead><tbody id="refine"></tbody></table></div></details>
<details><summary>Source tables · download CSV and inspect SHA-256</summary><div id="files"></div></details>
</main>
<script>
'use strict';
const data=__DATA__, $=id=>document.getElementById(id);
function rows(name){
 const [head,...lines]=data.raw[name].trim().split(/\r?\n/),keys=head.split(',');
 return lines.map(line=>Object.fromEntries(line.split(',').map((x,i)=>[keys[i],x===''?null:Number(x)])));
}
const cells=rows('film-profile'), trough=rows('trough'), colors=['#a54922','#046e64','#615796'];
const curves=[.01,.02,.04].map(mu=>trough.filter(r=>r.n===160&&r.mu_Pa_s===mu));
const label=(x,y,s,a='middle')=>`<text x="${x}" y="${y}" text-anchor="${a}">${s}</text>`;
const line=(x,y,X,Y,c='#d6ddd6',w=1)=>`<line x1="${x}" y1="${y}" x2="${X}" y2="${Y}" stroke="${c}" stroke-width="${w}"/>`;
const tr=a=>'<tr>'+a.map(s=>'<td>'+s+'</td>').join('')+'</tr>';
const rgb=t=>{
 const k=Math.min(2,Math.max(0,(t-83)/3.5)),j=Math.min(1,Math.floor(k)),f=k-j;
 const colors=[[10,112,108],[225,164,60],[179,69,36]];
 return 'rgb('+colors[j].map((x,i)=>Math.round(x*(1-f)+colors[j+1][i]*f)).join(',')+')';
};
function profile(t){
 const i=+$('cell').value,r=cells[160*t+i];
 let s=label(60,16,'Depth · mm','start');
 for(let h of [0,.5,1,1.5])s+=label(48,204-120*h,h,'end')+line(60,200-120*h,860,200-120*h);
 for(let x=-160;x<=160;x+=40)s+=(x%80?'<g class="odd">':'<g>')+label(460+x*2.5,226,x)+'</g>';
 for(const p of cells.slice(t*160,t*160+160)){
  const h=p.height_mm*120;
  if(h>0)s+=`<rect x="${60+p.i*5}" y="${200-h}" width="5" height="${h}" fill="${rgb(p.T_C)}"/>`;
 }
 const d=cells[80].height_mm*120;
 $('section').innerHTML=s+`<rect x="360" y="${200-d}" width="200" height="${d}" fill="none" stroke="#304f47" stroke-dasharray="5 4"/>`+line(62.5+i*5,19,62.5+i*5,200,'#173c34',1.6)+label(460,254,'Position along trough · mm');
 const h=r.height_mm;
 $('probe').textContent='#'+i+'　'+r.x_mm.toFixed(0)+' mm　·　'+(h>0?(h<.0001?h.toExponential(3):h.toFixed(5))+' mm deep　·　'+r.T_C.toFixed(4)+' °C':'Dry　·　no temperature');
}
function graph(t,id,key,scale,low,step){
 const X=j=>56+40*j,Y=y=>154-34*(y-low)/step;
 let s=label(256,190,'Time · s');
 for(let j=0;j<=10;j+=2)s+=label(X(j),173,j);
 for(let j=0;j<=4;j++)s+=label(48,158-34*j,(low+j*step).toFixed(scale===1?2:0),'end')+line(56,154-34*j,456,154-34*j);
 s+=line(X(t),18,X(t),154,'#91a49d');
 curves.forEach((a,i)=>{
   const path=a.map(r=>X(r.t_s)+','+Y(scale*r[key])).join(' ');
   s+=`<polyline points="${path}" fill="none" stroke="${colors[i]}" stroke-width="2.5"/><circle cx="${X(t)}" cy="${Y(scale*a[t][key])}" r="4" fill="${colors[i]}"/>`;
 });
 $(id).innerHTML=s;
}
function draw(){
 const t=+$('time').value,r=curves[1][t];
 $('clock').textContent=t+' s';
 profile(t);graph(t,'spread','rms_m',1000,20,6);graph(t,'heat','mean_C',1,83,0.15);
 $('metrics').innerHTML=[['Liquid mass',(r.mass_kg*1000).toFixed(5)+' g'],['Mean temperature',r.mean_C.toFixed(3)+' °C'],['RMS distance',(1000*r.rms_m).toFixed(3)+' mm'],['Heat supplied',r.heat_J.toFixed(3)+' J']].map(([k,v])=>'<div>'+k+'<strong>'+v+'</strong></div>').join('');
 $('runs').innerHTML=curves.map((a,i)=>{const p=a[t];return tr(['<b style="color:'+colors[i]+'">'+(p.mu_Pa_s*1000)+'</b>',(p.rms_m*1000).toFixed(4),p.mean_C.toFixed(5),p.heat_J.toFixed(5),(1e6*p.dissipated_J).toFixed(5)])}).join('');
 $('ledger').textContent='At '+t+' s　·　Mass residual '+r.residual_kg.toExponential(3)+' kg　·　Thermal residual '+r.residual_J.toExponential(3)+' J　·　Mechanical residual '+r.gravity_residual_J.toExponential(3)+' J';
}
$('key').innerHTML=curves.map((a,i)=>'<b style="color:'+colors[i]+'">● '+a[0].mu_Pa_s*1000+' mPa·s</b>').join('　　 ');
$('refine').innerHTML=rows('similarity').map(r=>tr([r.n,r.steps,(1000*r.dt_s).toFixed(5),r.relative_L1.toExponential(4),(1000*r.rms_m).toFixed(5),(1000*r.exact_rms_m).toFixed(5)])).join('');
for(const [name,raw] of Object.entries(data.raw)){
 const a=document.createElement('a'),p=document.createElement('p'),hash=document.createElement('code');
 a.href=URL.createObjectURL(new Blob([raw],{type:'text/csv'}));a.download=a.textContent=name+'.csv';hash.textContent='　'+data.sha[name];p.append(a,hash);$('files').append(p);
}
let timer=null;
function stop(){clearInterval(timer);timer=null;$('play').textContent='Play'}
function step(d){$('time').value=Math.max(0,Math.min(10,+$('time').value+d));draw();if(+$('time').value===10)stop()}
$('play').onclick=()=>{if(timer!==null)return stop();if(+$('time').value===10)step(-10);$('play').textContent='Pause';timer=setInterval(()=>step(1),1000)};
$('prev').onclick=()=>{stop();step(-1)};$('next').onclick=()=>{stop();step(1)};
$('time').oninput=()=>{stop();draw()};$('cell').oninput=draw;
$('section').onclick=e=>{
 const b=$('section').getBoundingClientRect(),i=Math.floor(((e.clientX-b.left)*950/b.width-75)/5);
 if(i>=0&&i<160){$('cell').value=i;draw()}
};
draw();
</script></body></html>'''


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('results', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    page = PAGE.replace('__DATA__', load(args.results))
    with args.output.open('x', encoding='utf-8') as stream:
        stream.write(page)
