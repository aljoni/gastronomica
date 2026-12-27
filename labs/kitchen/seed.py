#!/usr/bin/env python3
"""Build an offline paired haricot inspector from Haricot and Entry recording directories."""
import argparse
import csv
import hashlib
import io
import json
import math
from pathlib import Path

# These paired programmes have the same batch mass and numerical resolution.
CASES = dict(delayed="Sauce at 60 min", early="Sauce at 0 min", unsoaked="No soak",
             warm="55 °C soak", small="200 smaller seeds", large="50 larger seeds",
             water="Water only", earlyBlank="Inert control at 0 min", lateBlank="Inert control at 60 min")
TIMES = [15, 30, 60, 90, 120, 180]
TRIALS = ['uniform_fit', 'shell_fit', 'uncalibrated_moving', 'nominal_shell']


def check(value, msg):
    if not value:
        raise ValueError(msg)


def x(row, name):
    n = float(row[name])
    check(math.isfinite(n), name+' must be finite')
    return n


def compact(values):
    return [float('%.9g' % n) for n in values]


def load(root, entry):
    hashes = {}

    def read(folder, name):
        with (folder / (name+'.csv')).open('rb') as f:
            raw = f.read(20_000_001)
        check(len(raw) <= 20_000_000, name+' too large')
        hashes[name] = hashlib.sha256(raw).hexdigest()
        rows = csv.DictReader(io.StringIO(raw.decode('ascii')), strict=True)
        check(rows.fieldnames and len(set(rows.fieldnames)) == len(rows.fieldnames), 'Bad '+name+' header')
        for r in rows:
            check(None not in r and None not in r.values(), 'Bad '+name+' record')
            yield r

    # Profiles and trace are coincident every ten minutes. Preserve both sides of the addition.
    ids = [p+n for p in ('effective_', '') for n in CASES]
    schedule = {}
    series = {k:{} for k in ids}
    for r in read(root, 'protocols'):
        key = r['case']
        if key not in series:
            continue
        name = key.removeprefix('effective_')
        fixed = key != name
        soak = 0 if name == 'unsoaked' else 10800
        add = -1 if name == 'water' else 0 if name.startswith('early') else 3600
        check(key not in schedule and int(r['soak_s']) == soak and int(r['add_s']) == add and
              x(r,'soak_C') == (55 if name=='warm' else 24) and int(r['interior_cells']) == 24 and
              int(r['particles']) == {'large':50,'small':200}.get(name,100) and
              r['reference_metric'] == str(fixed).lower() and
              x(r,'coat_m') == (0 if fixed else 59e-6) and int(r['coat_cells']) == int(not fixed) and
              x(r,'coat_ratio') == .01 and abs(x(r,'max_energy_error_J')) < 1e-4 and
              abs(x(r,'max_species_error_kg')) < 1e-10, 'Unexpected protocol '+key)
        schedule[key] = (soak,add)
    check(len(schedule)==len(ids), 'Missing treatment')

    for r in read(root, 'trace'):
        k,t,p = r['case'],int(r['stage_s']),r['phase']
        if k not in series or t%600:
            continue
        soak,add = schedule[k]
        age = t+{'soak':0, 'before':soak, 'hot':soak, 'rest':soak+7200}[p]
        check(age==x(r,'age_s') and (p,t) not in series[k] and
              abs(x(r,'residual_kg'))<1e-10 and abs(x(r,'residual_J'))<1e-4 and
              abs(x(r,'species_error_kg'))<1e-10, 'Bad trace '+k)
        values = [x(r,c) for c in ('water_per_ref','centre_X','outer_X','centre_C','outer_C','liquid_C')]
        values += [1000*x(r,c) for c in ('net_gain_kg','water_kg','liquid_water_kg','radius_m')]
        values += [x(r,'volume_ratio')]+[1e6*x(r,c) for c in ('leached_kg','inside_salt_kg','inside_acid_kg')]
        series[k][p,t] = (values,[])
    for r in read(root, 'shells'):
        k = r['case']
        if k not in series:
            continue
        s = series[k][r['phase'],int(r['stage_s'])][1]
        radius,dry,w,c,salt,acid = [x(r,f) for f in ('outer_m','dry_ref_kg','water_kg','temp_C','salt_kg','acid_kg')]
        check(int(r['index'])==len(s) and (not s or s[-1][0]<radius*1000) and dry>0 and
              min(w,c,salt,acid)>=0 and r['coat']==str(len(s)==24).lower(), 'Invalid shell '+k)
        s.append([radius*1000,w/dry,c,1000*salt/dry,1000*acid/dry])

    # Common timeline aligned on the start of heating. No history invented for unsoaked seeds.
    timeline = [(m,pre) for m in range(-180,151,10) for pre in ([True,False] if m in (0,60) else [False])]
    histories = {}
    for k in ids:
        soak,add = schedule[k]
        histories[k] = []
        for m,pre in timeline:
            t = m*60
            if t < -soak:
                histories[k].append(None)
                continue
            if t<0 or (t==0 and pre and add!=0):
                step = ('soak', t+soak)
            elif t>7200:
                step = ('rest', t-7200)
            else:
                step = ('before' if t==add and pre else 'hot', t)
            v,s = series[k][step]
            check(len(s)==24+int(not k.startswith('effective_')) and abs(s[-1][0]-v[9])<1e-9 and
                  abs(s[0][1]-v[1])<1e-9 and abs(s[-1][1]-v[2])<1e-9, 'Trace and shells disagree')
            histories[k].append([compact(v),list(map(compact,s))])

    external = {}
    for r in read(root,'challenge'):
        if r['case']=='sphere':
            key = (int(r['C']),int(r['t_min']))
            check(key not in external, 'Duplicate external sample')
            external[key] = [x(r,'graph_estimate'),x(r,'predicted_gain_per100_initial_dry')]+[None]*len(TRIALS)
    for r in read(entry,'predictions'):
        c,t,trial = int(r['temp_C']),int(r['minutes']),r['trial']
        if c in (24,55) and t in TIMES:
            check(abs(x(r,'error_J'))<1e-4 and abs(x(r,'max_species_error_kg'))<1e-10,
                  'Entry ledger error')
            point = external[c,t]
            col = TRIALS.index(trial)+2
            check(point[col] is None, 'Duplicate prediction')
            point[col] = x(r,'gain_g_per100dry')
    check(all(None not in r for r in external.values()), 'Missing challenge')
    bars = [[compact([t]+external[c,t]) for t in TIMES] for c in (24,55)]
    train = list(read(entry,'training'))
    stats = []
    for tag,count in [('false',13),('true',221)]:
        scores = [x(r,'rmse') for r in train if r['coated']==tag]
        check(len(scores)==count and min(scores)>=0, 'Training grid mismatch')
        stats.append(min(scores))
    return json.dumps([CASES,timeline,histories,bars,stats,hashes],allow_nan=False,separators=(',',':'))


PAGE = r"""<!doctype html>
<html lang="en-GB"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'">
<title>Gastronomica · Inside a haricot</title>
<style>
*{box-sizing:border-box}
:root{color-scheme:dark;--warm:#ffb16c;--sea:#82dec8;--dim:#bac3c9;--line:#364047}
body{background:#111518;color:#faf6ed;font:14px/1.45 system-ui,sans-serif;font-variant-numeric:tabular-nums;max-width:1330px;margin:auto;padding:clamp(12px,2.6vw,34px)}
header,.row,nav,.key{display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap}
header{border-bottom:1px solid var(--line);padding-bottom:12px}
strong{font-size:11px;letter-spacing:.12em;color:var(--warm);text-transform:uppercase}
h1{font:normal clamp(32px,4vw,46px)/1.12 Georgia,serif;letter-spacing:-.03em;margin:19px 0 6px}
h2{font-size:16px;font-weight:550;margin:0}
p,summary,small,footer{font-size:13px;color:var(--dim);margin:7px 0 0}
select,button{font:inherit;background:#272e33;border:1px solid #455059;color:inherit;cursor:pointer;border-radius:6px;padding:5px 9px;max-width:100%}
select:hover,button:hover{border-color:var(--warm)}
:focus-visible{outline:2px solid var(--warm)}
section{margin:14px 0;padding:17px;background:#191e22;border:1px solid var(--line);border-radius:11px}
.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:22px}
nav{position:sticky;top:0;z-index:1;background:#111518fa;padding:10px 0}
output{font-weight:600;color:var(--warm);min-width:160px}
input{flex:1;min-width:125px;accent-color:var(--warm)}
label{display:flex;gap:12px;align-items:center}
label select{flex:1;min-width:0;color:#faf6ed}
label:first-child,.one{color:var(--sea)}
label:last-child,.two{color:var(--warm)}
.key{justify-content:flex-start;gap:14px;font-size:12px;margin:10px 0}
.key span:before{content:"";display:inline-block;vertical-align:middle;width:16px;border-top:2px solid;margin-right:5px}
.key span.two:before{border-top-style:dashed}
.key span.dot:before{border:0;background:currentColor;height:7px;width:7px;border-radius:50%}
svg{width:100%;display:block;height:179px}
#history{cursor:crosshair}
table{width:100%;border-collapse:collapse;font-size:13px;white-space:nowrap}
th,td{text-align:right;font-weight:400;border-bottom:1px solid #323a40;padding:4px 2px}
th:first-child{text-align:left;white-space:normal}
th button{border:none;padding:0;font-size:inherit;background:transparent}
th button:hover{text-decoration:underline}
thead th{font-weight:550}
tr.selected{background:#2c353a}
summary{cursor:pointer}
footer{margin-top:16px}
a{color:var(--sea)}
code{overflow-wrap:anywhere}
@media(max-width:900px){.grid{grid-template-columns:1fr;gap:12px}nav button,select{font-size:12px}}
@media(max-width:510px){body{padding:9px}section{padding:11px}table{font-size:12px}nav{gap:6px}nav button{padding:5px 6px}svg{height:164px}.key{gap:6px 10px}}
</style>
<header><strong>Gastronomica &nbsp; / &nbsp; The British Kitchen</strong><small>Haricot study &nbsp; · &nbsp; Offline inspector</small></header>
<h1>Inside a haricot</h1>
<p>How much does water entry depend on the way we model the seed coat? Compare the same preparation under two assumptions, then test the models against a different batch.</p>
<section>
<div class="grid"><label>A<select id="a" aria-label="Treatment A"></select></label><label>B<select id="b" aria-label="Treatment B"></select></label></div>
<div class="key"><button data-pair="0">Transport</button><button data-pair="1">Soak vs none</button><button data-pair="2">Seed size</button><button data-pair="3">Sauce timing</button><button data-pair="4">Marker vs inert</button><button data-pair="5">Bath temperature</button></div>
<p>Whole seed uses fixed reference distances and an apparent diffusivity fitted to whole beans. Slow coat adds a 59 µm layer with 1% of the interior diffusivity and uses changing distances. This sensitivity case may count entry resistance twice.</p>
</section>
<nav aria-label="Shared sample cursor"><output id="time" for="slider"></output>
<input type="range" id="slider" aria-label="Paired profile time" min="0" max="35">
<button data-i="18">End soak</button><button data-i="25">Before 60</button><button data-i="26">After 60</button><button data-i="35">End rest</button></nav>
<section>
<div class="grid">
<div><div class="row"><h2>Batch history</h2><select id="metric" aria-label="History measurement"></select></div>
<svg id="history" aria-label="Batch measurement across soaking, heating and rest"></svg>
<p>Minutes relative to heating. Blue shading marks soaking, amber marks rest. The bath starts with 100 g water. Its heating environment is 95 °C for 120 min, then 22 °C for 30 min.</p></div>
<div><div class="row"><h2>Radial profile</h2><select id="probe" aria-label="Shell measurement"></select></div>
<svg id="radius" aria-label="Shell averages from the centre to the current radius"></svg>
<p>Distance from centre in mm. Each step is a recorded shell average. X is water mass per initial dry mass in kg/kg. The centre and edge are finite cells.</p></div></div>
<div class="key"><span class="one" id="keyA"></span><span class="two" id="keyB"></span></div>
<div class="grid"><table id="left"></table><table id="right"></table></div>
<p>Select a quantity in either table to plot its history. Blank values indicate no recorded soak. The effect of acidity on softening remains unknown here. The acid marker tracks transport only. Compression kinetics from other beans and baths cannot establish texture here.</p>
</section>
<section>
<div class="row"><h2>Do the fits predict a second batch?</h2><select id="trial" aria-label="Comparison model"></select></div>
<p id="train"></p>
<div class="key"><span class="dot">Ramaswamy · Fig. 6.2</span><span class="one">Whole seed</span><span id="other" class="two"></span></div>
<div class="grid">
<div><h2>24 °C bath</h2><svg id="cold" aria-label="Independent 24 degree comparison"></svg><p id="score0"></p></div>
<div><h2>55 °C bath</h2><svg id="warm" aria-label="Independent 55 degree comparison"></svg><p id="score1"></p></div></div>
<p>Net gain in g per 100 g initial dry matter versus time in minutes. Each point is a drained mass estimate read from the graph, with about ±2 units of reading uncertainty. Bars show this reading range alone. Lines join predictions at the same six times. Solute loss also affects net gain.</p>
<p>The Ohio comparison used 20 g as received with 40 g distilled water. Its marker values were excluded from fitting. Neither calculation validates a sauce experiment or predicts food safety.</p>
</section>
<details><summary>Protocol, provenance and checksums</summary>
<p>The simulation uses 21.5 g initially, with 100 equal seeds except in the size trials. The default soak is 180 min at 24 °C. Unsoaked seeds start at heating. Unless labelled otherwise, prepared tomato and salt enter at heating minute 60. The inert controls replace the acid marker with an immobile solid of matched mass and heat capacity. Profiles are sampled every ten minutes. The cursor distinguishes both sides of zero-time additions. When no addition is scheduled the two readings coincide. The viewer keeps nine significant digits and treats values smaller than 10⁻⁸ in displayed units as zero. Leached mass denotes a native soluble tracer.</p>
<p>For the upper experiment, the two transport families use the same rescaled interior D at 16 °C. The separate transfer test compares the whole-seed calculation against either fits to the 16 °C normalised Weibull curve or unfitted alternatives. Original data and methods appear in <a href="https://doi.org/10.1016/j.ultsonch.2013.05.016">Ghafoor et al. (2014)</a> and <a href="https://etd.ohiolink.edu/acprod/odb_etd/ws/send_file/send?accession=osu1190122901&amp;disposition=inline#page=136">Ramaswamy (2007), Fig. 6.2</a>. See kitchen/seed-evidence.md for the dry-mass interpretation and limits. The second lot assumes an initial X of 0.136 and 93 equal seeds at bath temperature.</p>
<div id="hashes"></div></details>
<footer>Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Experimental software. No food safety or suitability for consumption assessment.</footer>
<script>
'use strict';
const [titles,clock,cases,tests,scores,hashes]=@DATA@;
const id=k=>document.getElementById(k),C=['#82dec8','#ffb16c'],models=['Uniform fit','Coat fit','Moving distances','Slow coat'];
const options=['Mean X · kg/kg','Centre X · kg/kg','Edge X · kg/kg','Centre · °C','Edge · °C','Bath · °C','Net gain · g','Seed water · g','Bath water · g','Radius · mm','Volume · V/V₀','Leached · mg','Salt inside · mg','Acid marker inside · mg'];
const probes=['Water X · kg/kg','Temperature · °C','Salt · mg/g initial dry','Acid marker · mg/g initial dry'];
const pairs=[['effective_delayed','delayed'],['effective_delayed','effective_unsoaked'],['effective_small','effective_large'],['effective_early','effective_delayed'],['effective_early','effective_earlyBlank'],['effective_delayed','effective_warm']];
const option=(k,t)=>'<option value="'+k+'">'+t+'</option>';
const label=k=>(k.startsWith('effective_')?'Whole seed':'Slow coat')+' · '+titles[k.replace('effective_','')];
for(const k of ['a','b'])id(k).innerHTML=Object.keys(cases).map(q=>option(q,label(q))).join('');
for(const [k,items] of [['metric',options],['probe',probes],['trial',models]])id(k).innerHTML=items.map((n,i)=>option(i,n)).join('');
for(const k in hashes)id('hashes').innerHTML+='<p>'+k+'.csv &nbsp; <code>'+hashes[k]+'</code></p>';
const coeff=x=>Math.abs(x)<1e-8?0:x;
function plot(name,paths,low,high,xticks,max,cursor=null,observed=[]){
 const box=id(name),w=box.clientWidth,h=box.clientHeight,l=45,r=w-17,b=h-25;
 const X=x=>l+(r-l)*(x-low)/(high-low),Y=y=>b-(b-10)*y/max,items=[];
 box.setAttribute('viewBox','0 0 '+w+' '+h);
 const line=(x,y,u,z,c)=>'<path stroke="'+c+'" d="M'+x+' '+y+' L'+u+' '+z+'"/>';
 const text=(x,y,s,anchor='middle')=>'<text x="'+x+'" y="'+y+'" fill="#b9c4c8" font-size="11" text-anchor="'+anchor+'">'+s+'</text>';
 if(name==='history'){
  for(const [a,z,c] of [[-180,0,'#1e303b'],[120,150,'#372c24']])
    items.push('<rect x="'+X(a)+'" y="4" width="'+(X(z)-X(a))+'" height="'+(b-4)+'" fill="'+c+'"/>');
  box.onclick=e=>{
    const t=low+(high-low)*(e.clientX-box.getBoundingClientRect().left-l)/(r-l);
    let j=0;clock.forEach(([m,pre],k)=>{if(Math.abs(m-t)<Math.abs(clock[j][0]-t)||(clock[j][0]===m && !pre && t>=m))j=k});
    id('slider').value=j;render();
  };
 }
 for(let j=0;j<=4;j++){
  const v=j*max/4;
  items.push(line(l,Y(v),r,Y(v),'#364148'),text(l-6,Y(v)+3,Number(v.toPrecision(3)),'end'));
 }
 for(const t of xticks)items.push(text(X(t),b+18,t));
 if(cursor!==null)items.push(line(X(cursor),4,X(cursor),b,'#f0f0ec'));
 paths.forEach((path,k)=>{
  if(path.length)items.push('<polyline fill="none" stroke-width="2.2" stroke="'+C[k]+'" stroke-dasharray="'+(k?'6 4':'none')+'" points="'+path.map(([x,y])=>X(x).toFixed(2)+','+Y(y).toFixed(3)).join(' ')+'"/>');
 });
 const dot=(x,y,c)=>'<circle cx="'+X(x)+'" cy="'+Y(y)+'" r="3.3" stroke="#17191a" fill="'+c+'"/>';
 for(const [t,v] of observed){
  items.push(line(X(t),Y(v-2),X(t),Y(v+2),'white'),dot(t,v,'white'));
  for(const sign of [-1,1])items.push(line(X(t)-4,Y(v+2*sign),X(t)+4,Y(v+2*sign),'white'));
 }
 if(cursor!==null)current.forEach((p,j)=>{if(p) items.push(dot(cursor,p[0][+id('metric').value],C[j]))});
 box.innerHTML=items.join('');
}
let current=[];
function render(){
 const i=+id('slider').value,[t,pre]=clock[i],m=+id('metric').value,p=+id('probe').value+1;
 const names=[id('a').value,id('b').value],runs=names.map(k=>cases[k]);
 current=runs.map(r=>r[i]);
 const at60=names.some(k=>!['early','earlyBlank','water'].includes(k.replace('effective_','')));
 const time=t<0?'Soak · '+(-t)+' min left':t===0?(pre?'Before heating':'Heating starts'):t===60&&at60?(pre?'Before 60 min addition':'After 60 min addition'):t>120?'Rest · '+(t-120)+' min':'Heat · '+t+' min';
 id('time').textContent=time;id('slider').setAttribute('aria-valuetext',time);
 names.forEach((n,k)=>{id(k?'keyB':'keyA').textContent=(k?'B':'A')+' · '+label(n)+(current[k]?'':' · no soak')});
 const hist=runs.map(r=>r.flatMap((d,j)=>d?[[clock[j][0],coeff(d[0][m])]]:[]));
 const radial=current.map(d=>{let x=0;if(!d)return [];return d[1].flatMap(s=>{const old=x;x=s[0];return [[old,s[p]],[x,s[p]]]})});
 const high=paths=>Math.max(...paths.flat().map(v=>v[1]),0)*1.06||1;
 plot('history',hist,-180,150,[-180,-120,-60,0,60,120,150],high(hist),t);
 const maxR=Math.ceil(Math.max(...radial.flat().map(x=>x[0]),1));
 plot('radius',radial,0,maxR,Array.from({length:maxR+1},(_,j)=>j),high(radial));
 const show=x=>Math.abs(x)<1e-8?'0':Math.abs(x)<.001?x.toPrecision(2):x.toFixed(3);
 ['left','right'].forEach((name,index)=>{
  let rows='<thead><tr><th>Measurement</th><th class="one">A</th><th class="two">B</th><th>B − A</th></tr></thead><tbody>';
  for(let j=7*index;j<7*index+7;j++){
    const [x,y]=current.map(z=>z?z[0][j]:null);
    rows+='<tr class="'+(j===m?'selected':'')+'"><th><button data-m="'+j+'">'+options[j]+'</button></th>'+[x,y,x===null||y===null?null:y-x].map(x=>'<td>'+(x===null?'—':show(x))+'</td>').join('')+'</tr>';
  }
  id(name).innerHTML=rows+'</tbody>';
 });
}
function transfer(){
 const j=+id('trial').value;
 id('other').textContent=models[j];
 id('train').textContent='The 16 °C UK curve gives normalised fit errors of '+scores[0].toFixed(4)+' (uniform) and '+scores[1].toFixed(4)+' (coat), measured as root mean square error. '+(j<2?'The orange curve uses the selected UK fit.':'The orange sensitivity curve uses unfitted transport settings.');
 tests.forEach((rows,k)=>{
   const keys=[2,3+j];
   plot(k?'warm':'cold',keys.map(col=>rows.map(r=>[r[0],r[col]])),0,180,[0,30,60,90,120,150,180],120,null,rows);
   const mae=keys.map(col=>(rows.reduce((s,r)=>s+Math.abs(r[col]-r[1]),0)/rows.length).toFixed(2));
   id('score'+k).textContent='Mean absolute error · whole seed '+mae[0]+' · '+models[j].toLowerCase()+' '+mae[1]+' g/100 g';
 });
}
function pair(j){id('a').value=pairs[j][0];id('b').value=pairs[j][1];render()}
for(const k of ['a','b','metric','probe'])id(k).onchange=render;
id('slider').oninput=render;id('trial').onchange=transfer;
for(const b of document.querySelectorAll('[data-pair]'))b.onclick=()=>pair(+b.dataset.pair);
for(const b of document.querySelectorAll('[data-i]'))b.onclick=()=>{id('slider').value=+b.dataset.i;render()};
for(const name of ['left','right'])id(name).onclick=e=>{const j=e.target.dataset.m;if(j!==undefined){id('metric').value=j;render();id(name).querySelector('[data-m="'+j+'"]').focus({preventScroll:true})}};
window.addEventListener('resize',()=>{render();transfer()});
id('slider').value=18;id('trial').value=1;pair(0);transfer();
</script></html>
"""


def main():
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument('haricot', type=Path)
    args.add_argument('entry', type=Path)
    args.add_argument('output', type=Path)
    a = args.parse_args()
    try:
        page = PAGE.replace('@DATA@',load(a.haricot,a.entry))
        with a.output.open('x',encoding='utf-8',newline='\n') as dest:
            dest.write(page)
    except (ValueError, TypeError, OSError, KeyError, csv.Error) as err:
        args.error(str(err))


if __name__=='__main__':
    main()
