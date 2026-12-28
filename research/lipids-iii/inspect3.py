"""Build a self-contained, offline record inspector. Usage: inspect3.py RESULTS NEW.html."""
import argparse
import base64
import hashlib
import json
import math
import re
import zlib
from pathlib import Path

CELL = 'T_C solid_g trapped_g mobile_g oil_g water_g drip_g oil_J drip_J'
MASS = 'solid_g trapped_g mobile_g oil_g water_g drip_g'.split()
SHAPE = (12, 8, 8)
CLOCK = tuple(range(0, 10801, 600))
SCHEMA = {
    'cases': ('id layout pitch_m plate_J_K access_per_s delay_s bleed_per_s initial_air_C end_C K_m2 '
              'mu_Pa_s base_W_m2K latent_J_kg cup_W_kgK k_scale'),
    'fields': 'id t_s x y z region ' + CELL,
    'histories': ('id t_s plate_C center_C mean_C solid_g trapped_g mobile_g water_g fixed_g '
                  'oil_g drip_g cup_oil_J cup_water_J specimen_J external_J dissipated_J '
                  'residual_J residual_oil_kg residual_water_kg residual_gravity_J'),
    'butter-drain': ('id n dt_s t_s load_Pa valve_Pa modulus_Pa kNear_m2 kFar_m2 thickness_mm mean_strain '
                     'mobile_g collected_g retained_g work_J stored_J viscous_J valve_J carried_J '
                     'mass_residual_kg work_residual_J heat_residual_J'),
    'butter-profile': 'id t_s i x0_mm x_mm p_Pa strain mobile_g',
    'butter-heat': 'n h1 h2 t_s T1_C T2_C mean_C solid_g liquid_g plate_J sensible_J transition_J residual1_J residual2_J'
}


def rows(data, name):
    keys = SCHEMA[name].split()
    header, *lines = data.decode('ascii').splitlines()
    if header.split(',') != keys or not lines:
        raise ValueError('Unexpected schema in ' + name)
    for i, line in enumerate(lines, 2):
        fields = line.split(',')
        if len(fields) != len(keys):
            raise ValueError(f'{name}:{i} wrong column count')
        r = {}
        for key, value in zip(keys, fields):
            if key in ('region', 'id', 'layout'):
                if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9 ._+()/-]*', value):
                    raise ValueError(f'{name}:{i} invalid label')
                r[key] = value
            else:
                if not (re.fullmatch(r'[-+.0-9Ee]+', value) and math.isfinite(float(value))):
                    raise ValueError(f'{name}:{i} invalid number')
                r[key] = float(value)
                if key.endswith('_g') and r[key] < 0:
                    raise ValueError(f'{name}:{i} negative mass')
        yield r


def index(raw, name, primary):
    result = {}
    for r in rows(raw[name], name):
        key = tuple(r[k] for k in primary)
        if key in result:
            raise ValueError(f'{name}: duplicate {key}')
        result[key] = r
    return result


def validate(raw):
    hist = index(raw, 'histories', ('id', 't_s'))
    specs = index(raw, 'cases', ('id',))
    cases = {c for c, in specs}
    if any(r['pitch_m'] != .01 for r in specs.values()):
        raise ValueError('Unexpected cell pitch')
    if set(hist) != {(c, t) for c in cases for t in range(0,10801,60)}:
        raise ValueError('Unexpected specimen sampling')
    seen = {k: set() for k in hist if k[1] in CLOCK}
    totals = {k: {v: 0. for v in MASS} for k in hist}
    origins = {}
    for r in rows(raw['fields'], 'fields'):
        key = r['id'], r['t_s']
        c = r['x'], r['y'], r['z']
        if key not in seen or any(x not in range(n) for x,n in zip(c, SHAPE)) or c in seen[key]:
            raise ValueError(f'Invalid or repeated cell at {key}, {c}')
        seen[key].add(c)
        lipid = math.fsum(r[v] for v in MASS[:4])
        water = r['water_g'] + r['drip_g']
        tag, f0, w0 = origins.setdefault((r['id'], c), (r['region'], lipid, water))
        if tag not in ('lean','deposit','seam') or tag != r['region'] or abs(f0-lipid)>1e-10 or abs(w0-water)>1e-10:
            raise ValueError(f'Origin changed at {key}, {c}')
        for v in MASS:
            totals[key][v] += r[v]
    for k, counts in seen.items():
        if len(counts) != math.prod(SHAPE):
            raise ValueError(f'Incomplete grid at {k}')
        if any(abs(totals[k][v]-hist[k][v])>1e-8 for v in MASS):
            raise ValueError(f'Cell masses do not match global records {k}')
    if 'butter-profile' in raw:
        drain = index(raw, 'butter-drain', ('id', 't_s'))
        profile = index(raw, 'butter-profile', ('id', 't_s', 'i'))
        pads = {k[0] for k in profile}
        if set(profile) != {(c,t,i) for c in pads for t in range(0,301,15) for i in range(32)}:
            raise ValueError('Incomplete pressure profiles')
        for c in pads:
            for t in range(0,301,15):
                d = drain[c,t]
                length = sum(10/32*(1-profile[c,t,i]['strain']) for i in range(32))
                if d['n'] != 32 or abs(length-d['thickness_mm'])>1e-10:
                    raise ValueError('Pad geometry mismatch')
        patches = index(raw, 'butter-heat', ('n','h1','h2','t_s'))
        if set(patches) != {(n,h,400-h,t) for n in (32,64,128) for h in range(0,201,50)
                            for t in range(0,301,5)}:
            raise ValueError('Unexpected split-contact study')


def load(directory):
    raw = {n: (directory/(n+'.csv')).read_bytes() for n in SCHEMA
           if not n.startswith('butter') or (directory/'butter-profile.csv').exists()}
    validate(raw)
    return {n: dict(hash=hashlib.sha256(b).hexdigest(),
                    payload=base64.b64encode(zlib.compress(b, 6)).decode('ascii')) for n,b in raw.items()}


PAGE = r'''<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Lipids III · Gastronomica</title><style>
:root{--page:#f2f1ea;--card:#fffef9;--ink:#143931;--dim:#50685e;--rule:#d2d9cf;--a:#076b61;--b:#b4461d;--gold:#f9d28b}
*{box-sizing:border-box}
body{margin:0;color:var(--ink);background:var(--page);font:14px/1.4 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;font-variant-numeric:tabular-nums}
main{max-width:1340px;margin:auto;padding:20px clamp(12px,3vw,44px) 48px}
header,.row,.bar,.controls,.pick,nav,.brand,.probe,.stats,.key,.pair,.row label,.cap{display:flex;align-items:center;gap:9px}
header,.row,.controls,.probe,.cap{justify-content:space-between;flex-wrap:wrap}
.brand,.kicker{font-size:11px;letter-spacing:.17em;font-weight:730;color:var(--a);text-transform:uppercase}
.kicker{color:var(--b);margin:0 0 3px}
h1{font:normal clamp(30px,3.8vw,48px)/1.12 Georgia,serif;letter-spacing:-.043em;margin:4px 0}
aside{color:var(--dim);font-size:13px;max-width:326px}
h2{font-size:16px;margin:0}p{margin:6px 0 10px} small,.fine,.key,.row label,td,th{font-size:12.5px}
.cap,.fine,.row label,.key,small{color:var(--dim)}
button,select,input{font:inherit;color:inherit;cursor:pointer;min-width:0;accent-color:var(--a)}
button,select{padding:6px 10px;background:var(--card);border:1px solid #b6c7bc;border-radius:6px;min-height:33px;font-size:13px;max-width:100%}
button{font-weight:600}
button:hover,select:hover{border-color:var(--a);color:var(--a)}
button:focus-visible,input:focus-visible,select:focus-visible,summary:focus-visible{outline:2px solid #c24b21;outline-offset:2px}
.controls{border-top:1px solid var(--rule);padding-top:11px;margin-top:12px}
nav{gap:4px;flex-wrap:wrap}nav button{background:none;border-color:transparent}
nav button[aria-pressed=true]{background:#daebe0;color:#0b675c;border-color:#b2c9be}
nav button span{font-size:10px;letter-spacing:.08em;opacity:.72;margin-right:6px}
.bar{background:#103931;color:white;border-radius:9px;padding:10px 14px;gap:12px;flex-wrap:wrap}
.bar button{color:white;background:#19483e;border-color:#5e8075;min-width:32px}
#play{color:#17392e;background:var(--gold);border-color:var(--gold);width:70px}
#time{flex:1;min-width:110px;accent-color:var(--gold)}
#clock{font:bold 19px ui-monospace,monospace}#sample{font-size:12px;color:#d3e2db}
#choices{margin:11px 0 7px;gap:14px;justify-content:flex-start}
#choices label{flex-wrap:wrap;gap:6px}
#legend{gap:6px;flex-wrap:wrap;font-size:12px}
.swatch{display:inline-block;width:11px;height:11px;border-radius:2px;vertical-align:middle}
#probe{display:flex;gap:16px;align-items:center;margin:0 0 9px;flex-wrap:wrap}
#probe label{display:flex;gap:5px;align-items:center;flex:1;min-width:116px;font-size:12px;color:var(--dim)}
input[type=range]{margin:0;flex:1;width:48px}
.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}
article,section,details{background:var(--card);border:1px solid var(--rule);border-radius:10px;padding:13px 15px;min-width:0}
article{border-top:3px solid var(--hue)}#A{--hue:var(--a)}#B{--hue:var(--b)}
.pick select{flex:1;font-size:14px;font-weight:640}.pick b{color:var(--hue);font-size:13px}
.badge{width:27px;height:27px;border-radius:50%;display:grid;place-items:center;background:var(--hue);color:white;font-weight:660}
.stats{margin:8px 0 6px;align-items:flex-start;border-top:1px solid var(--rule);padding-top:6px}
.stats div{flex:1;min-width:0} .stats strong{font:normal clamp(17px,2vw,26px)/1.24 Georgia,serif;letter-spacing:-.025em} .stats small{display:block}
.stats em{font-size:12px;font-style:normal}
figcaption{font-size:12px;color:var(--dim);text-align:center}
.pair figure{flex:1;min-width:0;margin:0}.pair figure:first-child{flex:1.25}
canvas{display:block;width:100%}.slice,.trace{cursor:crosshair}
.reading{margin-top:8px;padding-top:7px;border-top:1px solid var(--rule);font-size:13px;line-height:1.55}
.reading b{color:var(--hue)}
section,details{margin-top:12px}.key b:first-child{color:var(--a)}.key b:last-child{color:var(--b)}
.track>div{min-width:0} .track select{font-weight:600}
summary{cursor:pointer;color:var(--a);font-weight:630}
table{border-collapse:collapse;width:100%;white-space:nowrap;margin-top:8px}
td,th{border-bottom:1px solid var(--rule);text-align:right;padding:4px}th:first-child,td:first-child{text-align:left}
.scroll{overflow:auto}#files code{overflow-wrap:anywhere;white-space:normal;font-size:12px}
#files button{min-width:158px;text-align:left}
[hidden]{display:none!important}
@media(max-width:980px){.pair{gap:1px}.stats{gap:4px}.pick b{display:none}.bar{gap:8px}.fine,.key,small{font-size:12px}}
@media(max-width:810px){.grid{grid-template-columns:1fr}aside{max-width:none}.kicker{display:inline;margin-right:8px}#sample{display:none}#choices{gap:7px}.row label{flex-wrap:wrap}article,section{padding:11px}#clock{font-size:16px}.bar{padding:9px}#probe{gap:8px}}
@media(max-width:480px){.pair figure{flex:1}.pair figure:first-child{flex:1.4}.bar{gap:6px}.bar button{min-width:22px;padding:4px 8px}.stats strong{font-size:18px}#play{width:54px}.stats small,figcaption{font-size:11px}.reading{font-size:12px}.brand{font-size:10px}#probe label{min-width:81px}.controls{gap:3px}nav{gap:0}nav button{padding:5px}h1{font-size:30px}.pick select{font-size:13px}.key{gap:4px}}
</style></head><body><main>
<header><div><div class="brand"><svg width="26" height="22" viewBox="0 0 26 22" aria-hidden="true"><path fill="#076b61" d="M0 6l13-5 13 5-13 5z"/><path stroke="#b4461d" stroke-width="2" fill="none" d="M1 10l12 5 12-5M1 15l12 5 12-5"/></svg> Gastronomica　/　Lipids III</div>
<h1>Where does the <i>oil</i> come from?</h1></div>
<aside><div class="kicker">Computational research</div>Conditional predictions from independent fixtures. No physical validation or kitchen behaviour is implied.</aside></header>
<p id="loading">Unpacking local numerical records…</p>
<div id="app" hidden>
<div class="controls"><nav id="modes"></nav><div class="key"><button id="swap">Swap A/B</button><button id="csv">↓ Export A/B</button><button id="point">↓ Probe CSV</button></div></div>
<p id="scope" class="fine"></p>
<div class="bar"><button id="play">Play</button><button id="prev" aria-label="Previous sample">−</button><button id="next" aria-label="Next sample">+</button><span id="clock"></span>
<input id="time" type="range" min="0" value="0" aria-label="Recorded time"><span id="sample"></span></div>
<div class="row" id="choices"><label>Field <select id="field"></select></label><label id="plane">Cut plane <select id="axis"><option value="1">XZ</option><option value="0">YZ</option><option value="2">XY</option></select></label>
<label id="mesh"><input type="checkbox" id="grid" checked>Grid</label><div id="legend" class="key"></div></div>
<div id="probe"></div>
<div class="grid" id="panels"></div>
<section><div class="row"><h2>Predicted histories</h2><div class="key"><b>━ A</b><b>┄ B</b></div></div>
<div class="grid track" style="margin:8px 0" id="traces"></div>
<div class="fine">Select a trace to seek. Lines join recorded samples. Playback advances two samples per second. The probe follows one material cell where recorded.</div></section>
<details id="account"><summary id="accountLabel"></summary><div id="ledger"></div></details>
<details><summary>Methods, interpretation and source files</summary><div id="method"></div><div id="files"></div></details>
</div></main>
<script>
'use strict';
const payload=__DATA__;
const $=id=>document.getElementById(id);
const raw={},data={},configs={},sizes=[12,8,8],letters='XYZ',cursor=[5,3,3],palette=['#23486b','#27878c','#98b99a','#f4d37c','#da7339','#982937'];
const ink='#153a32',muted='#546c63',hues=['#076b61','#b4461d'],regions={lean:'#547f75',deposit:'#f4c666',seam:'#bd6741'};
const fmt=(n,d=3)=>n!==0 && Math.abs(n)<10**(-d)?n.toExponential(2):n.toFixed(d);
const tLabel=t=>[Math.floor(t/3600),Math.floor(t/60)%60,t%60].map(x=>String(x).padStart(2,'0')).join(':');
const ids=['A','B'],cases=()=>ids.map(a=>$('pick'+a).value),choice=(v,t)=>'<option value="'+v+'">'+t+'</option>';
const q=(k,label,unit)=>({k,label,unit}),temp=q('T_C','Cell temperature','°C'),crystal=q('solid_g','Crystalline lipid','g'),trap=q('trapped_g','Trapped oil','g'),mobile=q('mobile_g','Mobile oil','g'),oil=q('oil_g','Oil collected','g'),water=q('water_g','Water remaining','g'),drip=q('drip_g','Water collected','g'),phase=q('region','Initial layout','');
const specimen={name:'Beef · 3D',scope:'Fixed 120 × 80 × 80 mm specimen · Three-dimensional conduction, local phase change and separate drainage paths. No resolved flow between cells.',options:{},
 fields:[temp,phase,crystal,trap,mobile,oil,water,drip,q('oil_J','Oil enthalpy delivered','J'),q('drip_J','Water enthalpy delivered','J')],
 traces:[q('center_C','Centre','°C'),oil,q('mean_C','Mean','°C'),q('plate_C','Plate','°C'),trap,mobile,crystal,water,drip,q('cup_oil_J','Oil cup energy','J'),q('cup_water_J','Water cup energy','J'),q('dissipated_J','Gravity dissipation','J'),q('external_J','Net external heat','J'),q('residual_J','Heat residual','J')],
 init:['marbled','cap'],times:[],rows:{},profiles:{},ranges:{},
 method:'Prescribed composition classes, 768 cubic cells, 10 mm pitch, 2 s computation. Cell snapshots every 10 min. Traces show whole-fixture records every minute. Clicking a trace selects the closest available field sample. The block shows cells up to and including the selected plane. The section and block share one fixed scale across all cases and times. Cell indices begin at zero. Z rises from the base. Air is 90 °C after the first hour. All 19 snapshots per case are drawn as computed, without physical interpolation. Centre uses the central cells and mean uses retained mass. Oil and water delivered are cumulative amounts credited to the selected source cell. The source energy columns refer to enthalpy at exit, before subsequent heating of the two receivers. No measured release law, recirculation, evaporation or deformation. Nominal phase and access curves are conditional. Geometry is prescribed, including the pattern called marbled.'};
const pad={name:'Butter · Press',scope:'Hypothetical 20 g filter press · Fixed 20 °C, 1 kPa loading. A one-dimensional pad with mobile oil already present. Independent of the heating experiment.',
 fields:[q('p_Pa','Pore pressure','Pa'),q('strain','Compressive strain','1'),mobile],
 traces:[q('collected_g','Oil collected','g'),q('thickness_mm','Pad length','mm'),q('mean_strain','Mean strain','1'),mobile,q('work_J','Work','J'),q('stored_J','Stored energy','J'),q('viscous_J','Dissipation','J'),q('valve_J','Valve work','J')],
 init:['standard','degenerate'],times:[],rows:{},profiles:{},ranges:{},
 method:'32 material cells through a 10 mm pad. Outlet on the left. Cell widths use computed compressive strain. No free surface. Compare standard and degenerate to see the same total collection with different pore pressures. The specified modulus, permeability and accessible liquid represent fixture hypotheses. No collapse temperature or hot butter release law is inferred.'};
const heat={name:'Butter · Heating',scope:'20 g at 30 °C · Fixed 90 °C reservoir. Two insulated-sided 10 g columns, no lateral exchange or drainage. Conditional phase law above 35 °C.',
 fields:[q('temperature','Column means','°C')],traces:[q('mean_C','Both columns','°C'),crystal,q('T1_C','Column 1','°C'),q('T2_C','Column 2','°C'),q('liquid_g','Liquid lipid','g'),q('plate_J','Heat supplied','J'),q('transition_J','Transition heat','J')],
 init:['128-200','128-0'],times:[],rows:{},profiles:{},ranges:{temperature:[30,90]},
 method:'The mean contact conductance per area is fixed at 200 W/(m² K). Each equal-area column carries half the mass. The coloured bars show column means, with no depth profile inferred from them. n is the number of cells per column. No pressure or drainage is modelled here. The inherited 35 °C evidence stop for the original assay occurs near 83 ms and cannot be resolved by five-second summaries.'};
let mode,activeModes=[specimen],timer=null,t,padI=0;
const idx=()=>mode===pad?padI:cursor[0]+12*(cursor[1]+8*cursor[2]);
async function read(name,fn){
 const file=payload[name];
 const compressed=Uint8Array.from(atob(file.payload),c=>c.charCodeAt(0));
 delete file.payload;
 const resp=new Response(new Blob([compressed]).stream().pipeThrough(new DecompressionStream('deflate')));
 const blob=await resp.blob();raw[name]=blob;
 const lines=(await blob.text()).trimEnd().split(/\r?\n/),keys=lines.shift().split(',');
 for(const line of lines){
  const values=line.split(','),obj={};
  keys.forEach((key,i)=>{obj[key]=['id','layout','region'].includes(key)?values[i]:Number(values[i])});
  fn(obj);
 }
 $('files').insertAdjacentHTML('beforeend','<p><button id="file-'+name+'">↓ '+name+'.csv</button> <code>'+file.hash+'</code></p>');
 $('file-'+name).onclick=()=>save(name+'.csv',blob);
}
function addFrame(m,r,index){
 const times=m.profiles[r.id]??={};(times[r.t_s]??=[])[index]=r;
 for(const {k} of m.fields)if(k!=='region'){
  const v=r[k],b=m.ranges[k]??=[0,0];b[0]=Math.min(b[0],v);b[1]=Math.max(b[1],v);
 }
}
const addHistory=(m,r)=>{(m.rows[r.id]??=[]).push(r)};
function save(name,blob){const a=document.createElement('a');a.href=URL.createObjectURL(blob);a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(a.href),30000)}
function exportRows(probe){
 const rows=[];cases().forEach((id,j)=>{
 const values=probe?mode.times.map(s=>mode.profiles[id][s][idx()]):mode.rows[id];
 for(const r of values)rows.push({arm:ids[j],...r})});
 save('Lipids-III-'+(probe?'probe':'histories')+'.csv',new Blob([[Object.keys(rows[0]),...rows.map(r=>Object.values(r))].map(r=>r.join(',')).join('\n')+'\n'],{type:'text/csv'}));
}
const field=()=>mode.fields[$('field').selectedIndex],axis=()=>+$('axis').value;
function color(v){
 if(typeof v==='string')return regions[v];
 const [lo,hi]=mode.ranges[field().k];
 const z=(v-lo)/(hi-lo||1)*(palette.length-1),i=Math.min(palette.length-2,Math.max(0,Math.floor(z)));
 const part=(c,j)=>parseInt(c.slice(2*j+1,2*j+3),16);
 return 'rgb('+[0,1,2].map(j=>Math.round((1-z+i)*part(palette[i],j)+(z-i)*part(palette[i+1],j))).join(',')+')';
}
function legend(){
 const f=field();
 $('legend').innerHTML=f===phase?Object.entries(regions).map(([k,v])=>'<i class="swatch" style="background:'+v+'"></i>'+k).join(' '):
 fmt(mode.ranges[f.k][0],1)+' <i style="width:112px;height:10px;border-radius:3px;background:linear-gradient(90deg,'+palette+')"></i> '+fmt(mode.ranges[f.k][1],f.unit==='°C'||f.unit==='Pa'?1:3)+' '+f.unit+' · shared';
}
function canvas(id,height){
 const c=$(id),w=c.getBoundingClientRect().width,h=Math.round(height(w)),scale=Math.max(2,devicePixelRatio);
 c.width=Math.round(w*scale);c.height=Math.round(h*scale);c.style.height=h+'px';
 const g=c.getContext('2d');g.scale(c.width/w,c.height/h);g.lineWidth=1;g.textAlign='center';g.fillStyle=muted;g.font='12px -apple-system,Arial,sans-serif';
 return [g,w,h];
}
function rect(g,x,y,w,h,col,mark){
 g.fillStyle=col;g.fillRect(x,y,w+.12,h+.12);
 if($('grid').checked){g.strokeStyle='#ffffff7a';g.lineWidth=.65;g.strokeRect(x,y,w,h)}
 if(mark){g.strokeStyle='#142f29';g.lineWidth=4;g.strokeRect(x,y,w,h);g.strokeStyle='#fff';g.lineWidth=2;g.strokeRect(x,y,w,h)}
}
const key=c=>c[0]+12*(c[1]+8*c[2]),axes=()=>[[1,2],[0,2],[0,1]][axis()];
function slice(id,rows){
 const [g,w,h]=canvas('slice'+id,x=>Math.max(142,Math.min(242,x*.77))),[u,v]=axes(),a=axis();
 const nx=sizes[u],ny=sizes[v],s=Math.min((w-25)/nx,(h-24)/ny),left=(w-nx*s)/2+7,bottom=(h+ny*s)/2-6;
 for(let i=0;i<nx;i++)for(let j=0;j<ny;j++){
  const c=[...cursor];c[u]=i;c[v]=j;
  rect(g,left+i*s,bottom-(j+1)*s,s,s,color(rows[key(c)][field().k]),key(c)===idx());
 }
 g.fillStyle=muted;
 for(const i of [0,nx-1])g.fillText(i,left+(i+.5)*s,bottom+14);
 for(const j of [0,ny-1])g.fillText(j,left-8,bottom-(j+.5)*s+4);
 g.fillText(letters[u],left+nx*s/2,bottom+14);g.fillText(letters[v],left-8,bottom-ny*s/2+4);
 g.canvas.onclick=e=>{const x=Math.floor((e.offsetX-left)/s),y=Math.floor((bottom-e.offsetY)/s);
 if(x>=0&&x<nx&&y>=0&&y<ny){cursor[u]=x;cursor[v]=y;draw()}};
 $('caption'+id).textContent='Section · '+letters[a]+' = '+cursor[a]+' ('+(10*cursor[a]+5)+' mm)';
}
function block(id,rows){
 const [g,w,h]=canvas('iso'+id,x=>Math.max(142,Math.min(242,x*.96)));
 const end=[...sizes];end[axis()]=cursor[axis()]+1;
 const scale=Math.min((w-8)/17.32,(h-16)/18);
 const place=([x,y,z])=>[w/2+(x-y-2)*.8660254*scale,h/2+(.5*(x+y)-z-1)*scale];
 function face(c,a,fill,mark){
  const [u,v]=[[1,2],[0,2],[0,1]][a];g.beginPath();
  [[0,0],[1,0],[1,1],[0,1]].forEach(([i,j])=>{const b=[...c];b[a]++;b[u]+=i;b[v]+=j;g.lineTo(...place(b))});
  g.closePath();g.fillStyle=fill;g.fill();g.lineWidth=1;g.strokeStyle=fill;g.stroke();
  if($('grid').checked){g.lineWidth=.5;g.strokeStyle='#ffffff77';g.stroke()}
  if(mark){g.lineWidth=3;g.strokeStyle=ink;g.stroke();g.lineWidth=1.5;g.strokeStyle='white';g.stroke()}
 }
 g.strokeStyle='#5d746656';g.lineWidth=1;g.setLineDash([3,3]);
 for(const x of [0,12])for(const y of [0,8])for(const z of [0,8]){
  const b=[x,y,z];for(let a=0;a<3;a++)if(b[a]===0){
   g.beginPath();g.moveTo(...place(b));const c=[...b];c[a]=sizes[a];g.lineTo(...place(c));g.stroke();
  }
 }
 g.setLineDash([]);
 for(const a of [0,1,2]){
  const [u,v]=[[1,2],[0,2],[0,1]][a];
  for(let i=0;i<end[u];i++)for(let j=0;j<end[v];j++){
   const c=[0,0,0];c[a]=end[a]-1;c[u]=i;c[v]=j;
   face(c,a,color(rows[key(c)][field().k]),false);
  }
 }
 face(cursor,axis(),color(rows[idx()][field().k]),true);
 $('isoCaption'+id).textContent='Cut block · '+letters[axis()]+' ≤ '+cursor[axis()];
}
const stats=(entries)=>entries.map(([name,v,unit,dp=3])=>'<div><small>'+name+'</small><strong>'+fmt(v,dp)+'</strong> <em>'+unit+'</em></div>').join('');
function bar(id,rows){
 const [g,w]=canvas('slice'+id,()=>98),start=9,s=(w-18)/10;
 g.fillStyle='#e4e6df';g.fillRect(start,12,w-18,51);
 rows.forEach(r=>{const width=10/32*(1-r.strain);
 rect(g,start+s*(r.x_mm-.5*width),12,s*width,51,color(r[field().k]),padI===r.i)});
 g.fillStyle=muted;g.textAlign='left';g.fillText('Outlet · 0',start,84);
 g.textAlign='right';g.fillText('10 mm',w-start,84);g.textAlign='center';g.fillText('5',w/2,84);
 g.canvas.onclick=e=>{const x=(e.offsetX-start)/s;
 const c=rows.find(r=>Math.abs(r.x_mm-x)<=5/32*(1-r.strain));if(c){padI=c.i;draw()}};
 $('caption'+id).textContent='Axial position · loaded from the right';
}
function patches(id,r){
 const [g,w]=canvas('slice'+id,()=>98);
 for(const i of [0,1]){
  const v=i?r.T2_C:r.T1_C;
  g.fillStyle=color(v);g.fillRect(5+w/2*i,10,w/2-10,48);
  g.fillStyle=ink;g.fillText('h'+(i+1)+' = '+(i?r.h2:r.h1)+' · '+fmt(v,1)+' °C',w/4+w/2*i,80);
 }
 g.canvas.onclick=null;
 $('caption'+id).textContent='Equal areas · h in W/(m² K)';
}
function panel(id,c){
 const r=mode.rows[c].find(v=>v.t_s===t),rows=mode.profiles[c]?.[t],p=rows?.[idx()];
 $('pair'+id).querySelector('figure:last-child').hidden=mode!==specimen;
 let params,summary,note;
 if(mode===specimen){
  const d=configs[c];
  params=(d.plate_J_K?d.plate_J_K+' J/K plate':'Prescribed plate')+' · '+d.initial_air_C+' °C air first hour · '+(d.access_per_s===0?'Closed access':d.delay_s?'Opens after '+d.delay_s/60+' min':'Access '+d.access_per_s+' /s')+(d.bleed_per_s?' · Water bleed':'');
  summary=[['Centre',r.center_C,'°C',2],['Plate',r.plate_C,'°C',2],['Oil collected',r.oil_g,'g'],['Water out',r.drip_g,'g']];
  slice(id,rows);block(id,rows);
  note='<b>'+p.region+' · '+cursor.join(', ')+'</b>　'+fmt(p.T_C,2)+' °C　·　'+fmt(1000*p.solid_g,2)+' mg crystals<br>Trapped '+fmt(p.trapped_g*1000,2)+' mg　·　Mobile '+fmt(p.mobile_g*1000,2)+' mg　·　Water '+fmt(p.water_g*1000,2)+' mg<br>From this cell　<b>'+fmt(p.oil_g*1000,3)+' mg oil</b>　·　'+fmt(p.drip_g*1000,3)+' mg water';
 }else if(mode===pad){
  params='Modulus '+r.modulus_Pa/1000+' kPa · Valve '+r.valve_Pa+' Pa · K near / far '+r.kNear_m2+' / '+r.kFar_m2+' m²';
  summary=[['Thickness',r.thickness_mm,'mm',4],['Mean strain',r.mean_strain*100,'%',4],['Oil collected',1000*r.collected_g,'mg']];
  bar(id,rows);
  note='<b>Cell '+p.i+'</b>　'+fmt(p.x0_mm,4)+' → '+fmt(p.x_mm,4)+' mm　·　Pore pressure <b>'+fmt(p.p_Pa,2)+' Pa</b><br>Strain '+fmt(100*p.strain,4)+'%　·　Mobile oil '+fmt(p.mobile_g*1000,3)+' mg';
 }else{
  params='n = '+r.n+' per column · 10 mm depth · 5 s samples';
  summary=[['Mean',r.mean_C,'°C',2],['Crystalline',r.solid_g,'g'],['Liquid',r.liquid_g,'g']];
  patches(id,r);
  note='Heat supplied <b>'+fmt(r.plate_J,2)+' J</b>　·　Transition '+fmt(r.transition_J,2)+' J<br>Sensible heat '+fmt(r.sensible_J,2)+' J';
 }
 $('params'+id).textContent=params;$('stats'+id).innerHTML=stats(summary);$('reading'+id).innerHTML=note.replace(/ (mg|°C|mm|Pa|J|g)(?=[^a-zA-Z]|$)/g,'&nbsp;$1');
}
function trace(i){
 const f=mode.traces[$('trace'+i).selectedIndex],arrays=cases().map(id=>mode.rows[id]);
 const [g,w]=canvas('chart'+i,x=>x<400?141:153),values=arrays.flat().map(r=>r[f.k]);
 const hi=Math.max(...values),lo=Math.min(...values),span=hi-lo;
 const min=span===0?lo-.5:lo,max=span===0?hi+.5:hi;
 const end=mode.times.at(-1),unit=end>600?'min':'s',scale=end>600?60:1;
 const y=v=>12+(max-v)/(max-min)*91,x=s=>69+(w-82)*s/end;
 g.font='11px -apple-system,Arial,sans-serif';g.textAlign='right';
 for(const v of [min,.5*(max+min),max]){
  g.fillStyle=muted;g.fillText(fmt(v,Math.abs(v)>1000?0:Math.abs(v)>=9.99?2:4),62,y(v)+4);
  g.strokeStyle='#d2d9cf';g.beginPath();g.moveTo(69,y(v));g.lineTo(w-13,y(v));g.stroke();
 }
 g.textAlign='center';for(let j=0;j<=4;j++){const s=j*end/4;g.fillText(s/scale,x(s),121)}
 g.fillText('Time ('+unit+')',w/2+25,137);
 g.strokeStyle='#6a8277';g.beginPath();g.moveTo(x(t),10);g.lineTo(x(t),105);g.stroke();
 const now=arrays.map((a,j)=>{
  g.lineWidth=2;g.strokeStyle=hues[j];g.setLineDash(j?[5,4]:[]);
  g.beginPath();for(const r of a)g.lineTo(x(r.t_s),y(r[f.k]));g.stroke();
  const v=a.find(r=>r.t_s===t)[f.k];g.setLineDash([]);g.fillStyle=hues[j];g.beginPath();
  g.arc(x(t),y(v),j?3.5:6,0,2*Math.PI);g.fill();return v
 });
 const delta=now[1]-now[0];
 $('numbers'+i).textContent='A '+fmt(now[0])+'　B '+fmt(now[1])+'　Δ '+(delta>0?'+':'')+fmt(delta)+' '+f.unit;
 g.canvas.onclick=e=>{seek(Math.round((e.offsetX-69)/(w-82)*(mode.times.length-1)))};
}
const table=(head,rows)=>'<div class="scroll"><table><tr>'+head.map(h=>'<th>'+h+'</th>').join('')+'</tr>'+rows.map(v=>'<tr>'+v.map(x=>'<td>'+x+'</td>').join('')+'</tr>').join('')+'</table></div>';
function ledger(){
 if(!$('account').open)return;
 const cs=cases(),rs=cs.map(c=>mode.rows[c].find(r=>r.t_s===t));
 let html='';
 if(mode===specimen){
  const groups=[];
  for(const [j,c] of cs.entries()){
   const byRegion={};
   for(const r of mode.profiles[c][t]){
    const v=byRegion[r.region]??=[0,0,0,0,0,0,0];
    v[0]++;v[1]+=r.solid_g;v[2]+=r.trapped_g;v[3]+=r.mobile_g;v[4]+=r.oil_g;v[5]+=r.drip_g;v[6]+=r.oil_J
   }
   for(const [region,[n,...values]] of Object.entries(byRegion))groups.push([ids[j]+' · '+c+' / '+region,n,...values.map(v=>fmt(v,5))]);
  }
  html+=table(['Origin','Cells','Solid g','Trapped g','Mobile g','Oil out g','Water out g','Oil at exit J'],groups);
  html+='<p class="fine">Classes identify assigned composition. Export the probe history to follow one source coordinate. Total receiver energies include later heat exchange. Scroll wide tables horizontally.</p>';
  html+=table(['Fixture parameter','A','B'],Object.keys(configs[cs[0]]).map(k=>[k,...cs.map(c=>configs[c][k])]));
 }
 html+=table(['Sample at '+t+' s','A','B'],Object.keys(rs[0]).map(k=>[k,...rs.map(r=>r[k])]));
 $('ledger').innerHTML=html;
}
function draw(){
 t=mode.times[+$('time').value];$('clock').textContent=tLabel(t);$('sample').textContent='Sample '+(1+Number($('time').value))+' / '+mode.times.length;
 for(const el of $('probe').querySelectorAll('input')){const j=+el.dataset.index;
  el.value=mode===specimen?cursor[j]:padI;
  el.nextElementSibling.textContent=el.value;
 }
 legend();cases().forEach((c,j)=>panel(ids[j],c));trace(0);trace(1);ledger()
}
function stop(){clearInterval(timer);timer=null;$('play').textContent='Play'}
function seek(i){stop();$('time').value=i;draw()}
function switchTab(m){
 stop();mode=m;
 document.querySelectorAll('nav button').forEach((el,i)=>el.setAttribute('aria-pressed',String(m===activeModes[i])));
 $('method').textContent=m.method;$('scope').textContent=m.scope;
 $('grid').checked=true;$('axis').value=1;
 $('accountLabel').textContent=m===specimen?'Where the oil started · region totals, inputs and full ledgers':'Recorded parameters and balance checks';
 $('plane').hidden=m!==specimen;$('probe').hidden=$('point').hidden=$('mesh').hidden=m===heat;
 $('field').innerHTML=m.fields.map((f,i)=>choice(i,f.label)).join('');$('field').disabled=m===heat;
 $('probe').innerHTML=(m===specimen?letters.split(''):['Cell']).map((l,j)=>'<label>'+l+'<input aria-label="Probe '+l+'" type="range" min="0" data-index="'+j+'" max="'+(m===specimen?sizes[j]-1:31)+'"><b></b></label>').join('')+'<span class="fine">Select a cell to probe both cases</span>';
 for(const el of $('probe').querySelectorAll('input'))el.oninput=()=>{if(m===specimen)cursor[el.dataset.index]=+el.value;else padI=+el.value;draw()};
 const names=Object.keys(m.rows);
 ids.forEach((l,j)=>{
  const sel=$('pick'+l);sel.innerHTML=names.map(c=>choice(c,m.options?.[c]||c)).join('');
  sel.value=names.includes(m.init[j])?m.init[j]:names[j%names.length];sel.onchange=draw;
  const pick=$('trace'+j);pick.innerHTML=m.traces.map(({label,unit},i)=>choice(i,label+' ('+unit+')')).join('');
  pick.selectedIndex=j;pick.onchange=()=>trace(j)
 });
 $('time').max=m.times.length-1;seek(Math.floor(m.times.length/2));
}
async function boot(){
 if(!window.DecompressionStream)throw Error('Open in a browser with DecompressionStream support.');
 await read('cases',r=>configs[r.id]=r);
 await read('histories',r=>addHistory(specimen,r));
 await read('fields',r=>addFrame(specimen,r,r.x+12*(r.y+8*r.z)));
 if(payload['butter-profile']){
  await read('butter-profile',r=>addFrame(pad,r,r.i));
  await read('butter-drain',r=>{if(pad.profiles[r.id])addHistory(pad,r)});
  heat.options={};
  await read('butter-heat',r=>{const id=r.n+'-'+r.h1;heat.options[id]='n '+r.n+' · h '+r.h1+' / '+r.h2;addHistory(heat,{id,...r})});
  activeModes.push(pad,heat)
 }
 for(const [i,m] of activeModes.entries()){
  for(const rs of Object.values(m.rows))rs.sort((a,b)=>a.t_s-b.t_s);
  m.times=m===heat?Object.values(m.rows)[0].map(r=>r.t_s):Object.keys(Object.values(m.profiles)[0]).map(Number).sort((a,b)=>a-b);
  const btn=document.createElement('button');btn.innerHTML='<span>0'+(i+1)+'</span>'+m.name;
  btn.onclick=()=>switchTab(m);$('modes').appendChild(btn)
 }
 $('panels').innerHTML=ids.map(l=>'<article id="'+l+'"><div class="pick"><span class="badge">'+l+'</span><select id="pick'+l+'" aria-label="Case '+l+'"></select></div><div id="params'+l+'" class="fine" style="margin-top:7px"></div><div class="stats" id="stats'+l+'"></div><div class="pair" id="pair'+l+'"><figure><canvas aria-label="Section '+l+'" class="slice" id="slice'+l+'"></canvas><figcaption id="caption'+l+'"></figcaption></figure><figure><canvas id="iso'+l+'" aria-label="Cut block '+l+'"></canvas><figcaption id="isoCaption'+l+'"></figcaption></figure></div><div class="reading" id="reading'+l+'"></div></article>').join('');
 $('traces').innerHTML=[0,1].map(j=>'<div><select id="trace'+j+'" aria-label="History '+(j+1)+'"></select><canvas class="trace" id="chart'+j+'"></canvas><div class="fine" id="numbers'+j+'"></div></div>').join('');
 $('csv').onclick=()=>exportRows(false);$('point').onclick=()=>exportRows(true);
 $('swap').onclick=()=>{const [a,b]=cases();$('pickA').value=b;$('pickB').value=a;draw()};
 $('prev').onclick=()=>seek(+$('time').value-1);$('next').onclick=()=>seek(+$('time').value+1);
 $('time').oninput=()=>seek($('time').value);
 $('play').onclick=()=>{
  if(timer){stop();return}
  const slider=$('time');if(+slider.value===+slider.max)seek(0);$('play').textContent='Pause';
  timer=setInterval(()=>{slider.value=+slider.value+1;draw();if(+slider.value===+slider.max)stop()},500)
 };
 for(const id of ['axis','field','grid'])$(id).onchange=draw;
 $('account').ontoggle=ledger;$('loading').hidden=true;$('app').hidden=false;
 switchTab(specimen);window.addEventListener('resize',draw)
}
boot().catch(e=>{$('loading').hidden=false;$('loading').textContent='Unable to read this study. '+e.message;throw e});
</script></body></html>'''


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('results', type=Path)
    parser.add_argument('html', type=Path)
    args = parser.parse_args()
    page = PAGE.replace('__DATA__',json.dumps(load(args.results), separators=(',',':')))
    with args.html.open('x',encoding='utf-8') as output:
        output.write(page)
