"""Package the Phase VI recorder's numerical streams for local inspection.

Use after audit.py. Build with the Python standard library. The page needs a
modern browser with DecompressionStream and runs from disk without a server.
"""
import argparse
import base64
import csv
import hashlib
import json
import math
from pathlib import Path
import struct
import zlib


def rows(path):
    with path.open(encoding='utf-8', newline='') as f:
        reader = csv.DictReader(f, strict=True)
        if not reader.fieldnames or len(set(reader.fieldnames)) != len(reader.fieldnames):
            raise ValueError(f'Invalid columns in {path.name}')
        for row in reader:
            if None in row or not all(row.values()):
                raise ValueError(f'Malformed row in {path.name} at {reader.line_num}')
            for k, v in row.items():
                if k not in ('arm', 'fluid', 'event'):
                    row[k] = float(v)
                    if not math.isfinite(row[k]):
                        raise ValueError(f'Nonfinite {k} in {path.name} at {reader.line_num}')
            yield row


def encode(root):
    config, events, layout = {}, {}, {}
    for row in rows(root/'inputs.csv'):
        arm = row.pop('arm')
        if arm in config or row['rings'] != 4 or row['cells'] != 16:
            raise ValueError('Expect distinct four-ring, sixteen-layer records')
        config[arm] = row
    for row in rows(root/'events.csv'):
        arm, key = row['arm'], row['event']
        if arm not in config or key in events.setdefault(arm, {}):
            raise ValueError('Unexpected event')
        events[arm][key] = row['s']
    if set(events) != {'closed', 'opened'}:
        raise ValueError('Missing paired event series')
    times = set(t for arm in events.values() for t in arm.values())
    if any(not 0<=s<=1500 or not (4*s).is_integer() for s in times):
        raise ValueError('Invalid event time')
    blocks = []
    for name, index in [('traces', ('s',)), ('fields', ('s','ring','cell'))]:
        # Keep every recorded value at full precision. Profiles from the
        # independent replay must agree wherever they duplicate regular rows.
        data = {arm:{} for arm in config}
        cols = None
        for prefix in ('', 'events-'):
            period = 5 if name=='traces' else 20
            expected = times if prefix else set(range(0,1501,period))
            run_set = events if prefix else config
            seen = set()
            for row in rows(root/(prefix+name+'.csv')):
                arm = row.pop('arm')
                key = tuple(row.pop(k) for k in index)
                if (arm not in run_set or key[0] not in expected or (arm,key) in seen or
                        len(key)==3 and (key[1] not in range(4) or key[2] not in range(16))):
                    raise ValueError(f'Unexpected {prefix}{name} row {arm} {key}')
                seen.add((arm,key))
                if cols is None:
                    cols = list(row)
                    layout[name] = cols
                    fmt = struct.Struct('<'+'d'*len(cols))
                if list(row) != cols:
                    raise ValueError('Incompatible replay header')
                values = fmt.pack(*row.values())
                if data[arm].setdefault(key,values) != values:
                    raise ValueError(f'Inconsistent event replay {arm} {key}')
            if len(seen) != len(run_set)*len(expected)*(64 if name=='fields' else 1):
                raise ValueError('Incomplete '+prefix+name)
        stream = bytearray()
        offsets = {}
        for arm, table in data.items():
            offsets[arm] = {}
            for key in sorted(table):
                offsets[arm].setdefault(key[0], len(stream)//8)
                stream.extend(table[key])
        layout[name+'Offsets'] = {a:{str(float(s)).removesuffix('.0'):p for s,p in times.items()}
                                  for a,times in offsets.items()}
        # Group equal-significance bytes of each variable for compression.
        # This is a reversible permutation, with no rounding or quantisation.
        stride = 8*len(cols)
        planes = b''.join(stream[i::stride] for i in range(stride))
        blocks.append(base64.b64encode(zlib.compress(planes,6)).decode('ascii'))
    hashes = {k+'.csv': hashlib.sha256((root/(k+'.csv')).read_bytes()).hexdigest()
              for k in ('inputs','traces','fields','events','events-traces','events-fields')}
    payload = dict(config=config, events=events, hashes=hashes, **layout)
    meta = json.dumps(payload, allow_nan=False, separators=(',', ':')).replace('<',r'\u003c')
    return meta,blocks


def render(root):
    meta, blocks = encode(root)
    with (root/'Inspector.html').open('x',encoding='utf-8',newline='\n') as out:
        out.write(PAGE)
        out.write('const D='+meta+';\n')
        out.write('const packed='+json.dumps(blocks)+';\n')
        out.write(PROGRAM)


PAGE = r'''<!doctype html>
<html lang="en"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'">
<title>Gastronomica · Cavity connections</title>
<style>
:root{color-scheme:dark;--bg:#111517;--card:#192022;--edge:#374245;--ink:#f1ecdf;--sub:#bac6c8;--a:#77dfca;--b:#ffb977}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--ink);font:15px/1.46 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;font-variant-numeric:tabular-nums}
main{max-width:1450px;margin:auto;padding:21px 3vw 35px}
h1,h2,h3,p,figure{margin:0}h1,h2{font-family:Georgia,serif;font-weight:normal;line-height:1.14}h1{font-size:clamp(1.9rem,3.1vw,3.15rem)}h2{font-size:1.6rem}
p{max-width:94ch;color:var(--sub)}small,.muted{color:var(--sub);font-size:13px}
.flex,.bar{display:flex;gap:10px;align-items:center;flex-wrap:wrap}.bar{justify-content:space-between}
.brand{font-size:12px;font-weight:650;letter-spacing:.14em;text-transform:uppercase}
.kicker{font-size:11px;letter-spacing:.115em;font-weight:700;text-transform:uppercase;color:var(--sub)}
header{border-bottom:1px solid var(--edge);padding-bottom:12px;margin-bottom:19px}header b{color:var(--b)}
.a{color:var(--a)}.b{color:var(--b)}.paper{color:var(--ink)}
button,select,input{font:inherit;max-width:100%;min-width:0}
button,select{background:#222b2e;color:var(--ink);border:1px solid #445256;border-radius:6px;padding:7px 10px;font-size:14px}
button,select,summary,input[type=range],canvas{cursor:pointer}button:hover,select:hover,summary:hover{background:#324044}
button:focus-visible,input:focus-visible,select:focus-visible,summary:focus-visible,canvas:focus-visible{outline:2px solid var(--b);outline-offset:3px}
button:disabled{opacity:.45;cursor:default}
#play{min-width:79px;background:var(--b);color:#1a1916;font-weight:bold;border-color:var(--b)}
#scrub{flex:1;min-width:145px;accent-color:var(--b);margin:0 4px;height:28px}
#time{font:21px/1.1 ui-monospace,monospace;font-variant-numeric:tabular-nums;text-align:right;min-width:8ch}
#phase{font-size:14px;color:var(--sub);margin-top:2px}
#toolbar{margin-top:18px;background:var(--card);border:1px solid var(--edge);padding:11px 14px;border-radius:9px}
.pair{display:grid;grid-template-columns:1fr 1fr;gap:16px}.pair>*{min-width:0}
.panel{background:var(--card);border-radius:9px;border:1px solid var(--edge);overflow:hidden}
.panel.a{border-top:2px solid var(--a)}.panel.b{border-top:2px solid var(--b)}
.panel select{background:var(--card);font-weight:650;color:inherit;flex:1;border-color:#3d4a4d}
.panel .flex{padding:10px 14px;gap:12px}.panel .flex>strong{font-size:18px}
canvas{width:100%;display:block;touch-action:manipulation}canvas.section{aspect-ratio:1.86;background:#13191b;cursor:crosshair}
.metrics{display:grid;grid-template-columns:repeat(4,1fr);gap:7px;padding:10px 14px}
.metrics b{display:block;font-weight:550;color:var(--ink);font-size:17px}.metrics small{font-size:12px}
.status{border-top:1px solid var(--edge);padding:9px 14px;color:var(--sub);font-size:13px}
#legend{font-size:13px;color:var(--sub);display:flex;align-items:center;flex-wrap:wrap;gap:9px}
#legend i{width:145px;height:10px;display:inline-block;border-radius:2px}
#legend b{font-weight:500}
.key{display:inline-block;width:11px;height:11px;vertical-align:-1px;margin-right:4px;border-radius:2px}
#views{margin:18px 0 10px}
.note{font-size:13px;color:var(--sub);margin-top:9px}
#transport .flex{gap:5px}
#transport button{font-size:13px}
.sectionTitle{margin:23px 0 11px}
.box{padding:15px 17px}
#events button{font-size:13px;display:flex;gap:8px;justify-content:space-between;text-align:left}
#events button span{color:var(--b)}
#events{margin-top:11px}
#events button.selected{outline:1px solid var(--b);background:#303235}
.probeBox{padding:12px 14px}
.readout{font-size:23px;color:var(--ink);font-family:Georgia,serif}
.links{font-size:13px;line-height:1.65}
#chart{height:195px;cursor:crosshair;margin-top:8px}
del{color:var(--sub)}
details{margin-top:15px;border:1px solid var(--edge);border-radius:8px;background:var(--card)}
summary{padding:12px 15px;font-weight:550}
table{border-spacing:0;width:100%;text-align:right;font-size:14px}
td,th{border-top:1px solid var(--edge);padding:6px 9px;overflow-wrap:anywhere}
th:first-child,td:first-child{text-align:left;color:var(--sub)}
th{font-weight:600}tr.diff{background:#26352f}
code{overflow-wrap:anywhere;color:var(--sub);font-size:12px}
footer{padding-top:18px;font-size:13px;color:var(--sub)}
#status{padding:45px 20px;font-size:18px;color:var(--b)}
@media(max-width:900px){.metrics{grid-template-columns:1fr 1fr}.pair{gap:10px}
.panel .flex{padding:9px;gap:4px}.panel .flex select{font-size:13px;max-width:85%}}
@media(max-width:710px){.pair{grid-template-columns:1fr}main{padding:12px}.metrics{grid-template-columns:repeat(4,1fr);padding:9px}
.metrics b{font-size:14px}.metrics small{font-size:11px}
#scrub{flex-basis:100%;order:3}#toolbar{gap:6px}
#toolbar button,#toolbar select{padding:6px}
#legend i{width:95px}#chart{height:165px}#signal{flex-basis:100%;max-width:100%}.box{padding:11px}
td,th{font-size:12px;padding:5px}.brand{letter-spacing:.055em}.bar{gap:7px}
}
</style>
</head>
<body>
<main>
<header class="bar"><div class="brand"><b>Gastronomica</b> &nbsp; / &nbsp; The British Kitchen</div><span class="kicker">Phase VI · Research inspector</span></header>
<div class="bar"><h1>When do cavities connect?</h1><div class="flex" id="transport"><span class="kicker">Compare</span><div class="flex"><button data-pair="closed opened">Oven door</button><button data-pair="blocked closed">Ports</button><button data-pair="narrow wide">Throat width</button><button data-pair="inherited closed">Phase V ↔ VI</button></div></div></div>
<div role="status" id="status">Reading the local recordings…</div>
<div id="workspace" hidden>
<div class="bar" id="toolbar">
<button id="play">▶ Play</button><button id="prev" title="Previous section" aria-label="Previous section">◀</button><button id="next" title="Next section" aria-label="Next section">▶</button>
<select id="speed" aria-label="Recorded sections per second"><option value="1">1 / s</option><option selected value="4">4 / s</option><option value="9">9 / s</option></select>
<input id="scrub" type="range" min="0" step="1" aria-label="Recorded section">
<div><div id="time"></div><div id="phase"></div></div>
</div>
<div class="bar" style="margin-top:7px"><small>One frame per recorded section, every 20 simulated seconds plus shared event times. No interpolated motion.</small>
<div class="flex"><button id="start">Start</button><button id="open">480 s</button><button id="close">500 s</button><button id="compare">600 s</button><button id="rest">Removal</button><button id="end">End</button></div></div>
<div class="bar" id="views">
<div class="flex"><label for="view" class="kicker">Section field</label><select id="view"></select><label><input type="checkbox" checked id="net"> Links</label><label><input type="checkbox" id="mesh"> Grid</label></div>
<div id="legend"></div>
</div>
<div class="pair" id="slots"></div>
<div class="flex note"><span><i class="key" style="background:#68e8c4"></i>Wall contact</span><span><i class="key" style="background:#fc9773"></i>Wall release</span><span><i class="key" style="background:#eee4cd"></i>Gas link</span><span><i class="key" style="background:#f3bf62"></i>Exterior port</span><span id="scale"></span></div>
<p class="note">Both halves mirror one radial solution. Blank or group-tinted intervals are computed gaps. White brackets mark the probe. Symbols mark routes allowed by the model. A shared group does not imply uniform pressure or prove that a physical film has ruptured.</p>
<div class="bar sectionTitle"><h2>Compare a material cell</h2><div class="flex"><label for="ring">Ring</label><select id="ring"></select><label for="probe">Layer</label><select id="probe"></select><button id="linked">Find a link</button></div></div>
<div class="pair" id="probes"></div>
<p class="note">Click a cell or use the selectors. Ring 1 starts at the centre. Layer 1 starts at the base. Group IDs use the smallest zero-based cell index in each connected set and may change as routes open or close.</p>
<details><summary>Cell inventories and mechanical state</summary><table id="cells"></table></details>
<div class="panel box" style="margin-top:18px">
<div class="bar"><h2>Recorded histories</h2><select id="signal" aria-label="History signal"></select></div>
<div class="flex" style="margin-top:9px"><strong id="signalA" class="a"></strong><strong id="signalB" class="b"></strong><span id="difference" class="muted"></span></div>
<canvas id="chart" aria-label="Recorded time histories. Click to select the nearest shared section."></canvas>
<p class="note">Solid A and dashed B join sampled readings at 5 s intervals and available event times. Click to select the nearest shared section. The gold band marks the nominal intervention window. The blue region marks cooling.</p>
</div>
<div class="bar sectionTitle"><h2>Inside the door comparison</h2><span class="kicker">Independent event replay</span></div>
<p>Choose an event to restore the closed and opened pair at that exact time. A broken band can remain closed. An open gap can stay isolated.</p>
<div class="flex" id="events"></div>
<p class="note" id="contrast"></p>
<details><summary>Current connections and pressure differences</summary><div class="pair box" id="networks"></div></details>
<details><summary>Compare starting conditions and model choices</summary><table id="settings"></table></details>
<details><summary>Methods, limitations and source digests</summary>
<div class="box">
<p>Cross-sections use the recorded radii, layer boundaries and centred openings at equal horizontal and vertical scales. Interior ledges are steps. No azimuthal shape, physical film thickness or hidden void is reconstructed. Thin features can fall below screen resolution. The tables retain subpixel values.</p>
<p class="note">Links cross adjacent rings when their openings overlap beyond the assumed seal and the hydraulic throat is enabled. Markers have fixed screen size and show eligibility, not flow magnitude. The additional external route needs an exposed edge and an enabled outlet. Wall detachment and ordinary porous transport are separate. Wall marks describe material touching or released from the wall below the rim. The base remains supported throughout.</p>
<p class="note">Pressure is relative to 101.325 kPa ambient. Support is a history-dependent model index. Broken and detached indicate irreversible band histories. Reaction is the model's normal contact reaction at an internal face. Zero can also mean no active face. No microscale gas path, real adhesion force or structural failure has been validated.</p>
<p class="note">These are completed main runs. Inspect the separate refinement and failed-case records before drawing conclusions. Field colour uses a common scale across both selected histories. Shape, event time and numerical differences can depend strongly on resolution and assumptions.</p>
<div id="hashes"></div></div></details>
<footer>Experimental research only. No assessment of food safety or suitability for consumption.<br>Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.</footer>
</div>
<noscript>Enable JavaScript in a local browser to inspect these recordings.</noscript>
</main>
<script>
'''
PROGRAM = r'''
"use strict";
const $=id=>document.getElementById(id), arms=Object.keys(D.config), S=['A','B'];
const labels={
 closed:"Uninterrupted",opened:"Door open 480–500 s",repeat:"Exact repeat",inherited:"Phase V baseline",
 blocked:"No slit ports",internal:"Internal ports only",legacy_ports:"Earlier mechanics · internal ports",legacy_vent:"Earlier mechanics · with outlets",
 no_weight:"No dead load",no_links:"No lateral spring",soft_face:"Softer faces",stiff_face:"Stiffer faces",
 narrow:"Narrow throat",wide:"Wide throat",no_seal:"No seal allowance",thick_seal:"Thicker seal",
 fixed_area:"Fixed ring areas",weaker_wall:"Weaker wall",stronger_wall:"Stronger wall",
 high_flow:"Higher permeability",low_flow:"Lower permeability",softer:"Softer matrix",stiffer:"Stiffer matrix"
};
const title=a=>labels[a]||a.replaceAll('_',' ');
const timeLabel=t=>t+' s';
const fmt=(v,d=3)=>v&&Math.abs(v)<10**(-d)?v.toExponential(2):String(+v.toFixed(d));
const safe=x=>String(x).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;');
const opt=(id,val,text)=>$(id).add(new Option(text,val));
const nth=(a,k)=>Object.fromEntries(a.map((v,i)=>[v,k[i]]));
const ink=['#77dfca','#ffb977'];
const pressure=['#39569b','#8ecadd','#f6efd6','#eea456','#c24541'];
const heat=['#244083','#5eaec6','#fbe29b','#ef8137','#c13f4c'];
const water=['#41322e','#9a6b4e','#efd39f','#4ebcc6','#2862a5'];
const greens=['#29354c','#3d7278','#4db5a6','#b4dda1','#ffe68c'];
const groups=['#83dcbc','#ffbc6c','#be97ff','#6ecdf3','#ef8e9e','#c6e177','#e59acb','#9cbbff','#ef9967','#70cdde','#bea384','#adb6bf','#efce7d','#b4acc9','#95d591','#dd997b'];
const fieldDefs={
 temp_C:['Temperature','°C',1,heat],pressure_Pa:['Gas pressure','kPa gauge',.001,pressure,101325],
 group:['Gas connections','',1],gap:['Gap width','mm',1e3,greens],
 moisture:['Liquid fraction of wet matrix','%',100,water],support:['Structural support','%',100,greens],
 damage:['Separation and wall damage','',1],reaction_Pa:['Face reaction','kPa',.001,greens],
 face_stress_Pa:['Face stress','kPa',.001,pressure],stress_Pa:['Matrix stress','kPa',.001,pressure],
 stiffness_Pa:['Matrix stiffness','kPa',.001,greens],coagulated:['Coagulation','%',100,greens],
 gelatinized:['Gelatinisation','%',100,greens],dispersed:['Dispersed gas fraction','%',100,greens],
 contact_m2:['Wall contact','mm²',1e6,greens],liquid_kg:['Liquid mass','mg',1e6,water],
 air_kg:['Dry air','µg',1e9,greens],vapor_kg:['Vapour','µg',1e9,water],gas_m3:['Total gas','µL',1e9,greens],
 face_J:['Face spring energy','mJ',1e3,greens],gravity_J:['Dead-load energy','µJ',1e6,greens],
 radial:['Outer radius change','mm',1e3,pressure],vertical:['Top boundary change','mm',1e3,pressure]
};
const historyDefs={
 depth_m:['Area-mean depth','mm',1e3],axis_m:['Inner depth','mm',1e3],rim_m:['Outer depth','mm',1e3],
 gap_m3:['Gap volume','mL',1e6],largest_gap_m:['Largest gap','mm',1e3],gas_m3:['Gas volume','mL',1e6],
 max_jump_Pa:['Largest linked pressure difference','kPa',.001],peak_Pa:['Peak gauge pressure','kPa',.001,101325],
 edges:['Internal links','',1],components:['Gas groups','',1],links_opened:['Links opened','',1],links_closed:['Links closed','',1],
 broken:['Broken bands','',1],detached:['Detached bands','',1],contact_m2:['Side contact area','cm²',1e4],free_m2:['Exposed area','cm²',1e4],
 support:['Mean support','%',100],mean_C:['Matrix temperature','°C',1],air_C:['Boundary air','°C',1],tin_C:['Cup temperature','°C',1],
 mass_kg:['Total mass','g',1e3],liquid_kg:['Liquid mass','g',1e3],air_kg:['Dry air','mg',1e6],vapor_kg:['Vapour','mg',1e6],
 moved_air_kg:['Internal air traffic','mg',1e6],moved_vapor_kg:['Internal vapour traffic','mg',1e6],moved_J:['Enthalpy traffic','J',1],
 face_J:['Face and coupling energy','mJ',1e3],coupling_J:['Lateral spring energy','mJ',1e3],gravity_J:['Dead-load energy','mJ',1e3],
 interface_J:['Cumulative interface work','mJ',1e3],shape_J:['Radial energy','mJ',1e3],heat_J:['Boundary heat','J',1],
 residual_J:['Energy residual','nJ',1e9],residual_kg:['Mass residual','pg',1e15]
};
const damageLabels=['Intact','Broken','Wall released','Both'],damageColors=['#445969','#e69c57','#7ad2c9','#da7881'];
const data={},state={time:600,id:0,sides:['closed','opened']};
let times=[],timer=null,height,limits,geometry={},chartScale;
async function unpack(i){
 const raw=atob(packed[i]),bytes=new Uint8Array(raw.length);
 for(let p=0;p<raw.length;p++)bytes[p]=raw.charCodeAt(p);
 const stream=new Blob([bytes]).stream().pipeThrough(new DecompressionStream('deflate'));
 const planes=new Uint8Array(await new Response(stream).arrayBuffer());
 const stride=8*(i?D.fields.length:D.traces.length);
 if(planes.length%stride)throw Error('Invalid local stream');
 const rawBytes=new Uint8Array(planes.length);
 for(let b=0,j=0;b<stride;b++)for(let k=b;k<planes.length;k+=stride)rawBytes[k]=planes[j++];
 const buffer=rawBytes.buffer;
 if(new Uint8Array(new Uint16Array([1]).buffer)[0]===1)return new Float64Array(buffer);
 const v=new DataView(buffer),out=new Float64Array(buffer.byteLength/8);
 for(let j=0;j<out.length;j++)out[j]=v.getFloat64(8*j,true);
 return out;
}
function read(name,a,t){
 const size=D[name].length,arr=data[name],offset=D[name+'Offsets'][a][t];
 if(!Number.isInteger(offset))throw Error('Unavailable record '+a+' '+t);
 if(name==='traces')return nth(D.traces,arr.subarray(offset,offset+size));
 return Array.from({length:64},(_,i)=>nth(D.fields,arr.subarray(offset+size*i,offset+size*(i+1))));
}
const trace=(a,t)=>read('traces',a,t);
const grid=(a,t)=>read('fields',a,t);
function measure(x,k,start){
 if(k==='damage')return x.broken+2*x.detached;
 if(k==='gap')return x.gap_high_m-x.gap_low_m;
 if(k==='radial')return x.outer_m-start.outer_m;
 if(k==='vertical')return x.high_m-start.high_m;
 return x[k];
}
function fieldValue(x,k,start){return (measure(x,k,start)-(fieldDefs[k][4]||0))*fieldDefs[k][2]}
function signal(x,k){return (x[k]-(historyDefs[k][3]||0))*historyDefs[k][2]}
const ordered=x=>Object.keys(x).map(Number).sort((a,b)=>a-b);
const nearest=t=>times.reduce((a,b)=>Math.abs(t-a)<=Math.abs(t-b)?a:b);
function setPair(a,b,t){
 stop();
 state.sides=[a,b];$('armA').value=a;$('armB').value=b;
 times=ordered(D.fieldsOffsets[a]).filter(t=>Object.hasOwn(D.fieldsOffsets[b],t));
 $('scrub').max=times.length-1;
 state.time=nearest(t);
 const inputs=state.sides.map(a=>D.config[a]);
 const header='<thead><tr><th>Input</th><th class="a">A</th><th class="b">B</th></tr></thead>';
 const rows=Object.keys(inputs[0]).map(k=>[k,...inputs.map(x=>x[k])]);
 rows.unshift(['door (s)',...state.sides.map(x=>x==='opened'?'480–500':'Closed')]);
 rows.sort((a,b)=>Number(a[1]===a[2])-Number(b[1]===b[2]));
 $('settings').innerHTML=header+'<tbody>'+rows.map(([key,x,y])=>'<tr class="'+(x!==y?'diff':'')+'"><td>'+safe(key)+'</td><td>'+safe(x)+'</td><td>'+safe(y)+'</td></tr>').join('')+'</tbody>';
 calibrate(); paint();
}
function calibrate(){
 const k=$('view').value, def=fieldDefs[k];
 let lo=Infinity,hi=-Infinity;
 height=.030;
 for(const arm of new Set(state.sides)){
  const initial=grid(arm,0);
  for(const t of times)grid(arm,t).forEach((x,i)=>{
   const val=fieldValue(x,k,initial[i]);
   lo=Math.min(lo,val);hi=Math.max(hi,val);height=Math.max(height,x.high_m);
  });
 }
 height=Math.ceil(height*200+0.4)/200;
 const legend=$('legend');
 if(k==='damage'){
   legend.innerHTML=damageLabels.map((v,i)=>'<b><i class="key" style="background:'+damageColors[i]+';width:11px"></i>'+v+'</b>').join('');
 }else if(k==='group'){
   legend.textContent='Tinted gaps share a graph ID within each section';
 }else{
   if(def[1]==='%'){lo=0;hi=100}
   if(def[3]===pressure){hi=Math.max(Math.abs(lo),Math.abs(hi),.001);lo=-hi}
   if(hi===lo)hi+=1;
   limits=[lo,hi];
   legend.innerHTML='<b>'+fmt(lo,2)+'</b><i style="background:linear-gradient(90deg,'+def[3].join(',')+')"></i><b>'+fmt(hi,2)+' '+def[1]+'</b>';
 }
 $('scale').textContent='64 mm bore · 30 mm rim · equal axes';
}
function color(v,gradient){
 const steps=gradient.length-1, position=Math.min(steps,Math.max(0,(v-limits[0])/(limits[1]-limits[0])*steps));
 const i=Math.min(steps-1,Math.floor(position)),t=position-i;
 const a=parseInt(gradient[i].slice(1),16),b=parseInt(gradient[i+1].slice(1),16);
 return 'rgb('+[16,8,0].map(s=>Math.round(((a>>s)&255)*(1-t)+((b>>s)&255)*t)).join(',')+')';
}
function panel(id){
 const canvas=$(id),dpr=window.devicePixelRatio||1,w=canvas.clientWidth,h=canvas.clientHeight;
 canvas.width=Math.round(w*dpr);canvas.height=Math.round(h*dpr);
 const ctx=canvas.getContext('2d');ctx.scale(dpr,dpr);ctx.font='11px system-ui';
 return {ctx,w,h,dpr};
}
function line(c,x,y,u,v,color,width=1){
 c.beginPath();c.moveTo(x,y);c.lineTo(u,v);c.strokeStyle=color;c.lineWidth=width;c.stroke();
}
function links(cells,arm){
 const u=D.config[arm],edges=[],vents=[];
 if(!u.throat_m)return {edges,vents};
 const gaps=cells.map((v,i)=>v.group>=0?i:-1).filter(i=>i>=0);
 for(const i of gaps){
  const x=cells[i],ring=i>>4;
  for(const j of gaps){
   if((j>>4)!==ring+1)continue;
   const y=cells[j],lo=Math.max(x.gap_low_m,y.gap_low_m),hi=Math.min(x.gap_high_m,y.gap_high_m);
   if(hi-lo>u.seal_m)edges.push({i,j,z:(lo+hi)/2,r:x.outer_m,dp:Math.abs(x.pressure_Pa-y.pressure_Pa)/1000});
  }
  if(u.vent)for(const k of [ring-1,ring+1]){
   if(k<0)continue;
   const lo=Math.max(x.gap_low_m,k===4?.030:cells[16*k+15].high_m);
   if(x.gap_high_m-lo>u.seal_m)vents.push({i,r:k<ring?x.inner_m:x.outer_m,z:(lo+x.gap_high_m)/2});
  }
 }
 return {edges,vents};
}
function section(side,arm,x,base,graph){
 const {ctx:c,w,h,dpr}=panel('canvas'+side),key=$('view').value;
 const center=w/2,bottom=h-22,scale=Math.min((w-70)/.064,(bottom-13)/height);
 // Snap shared edges once to the pixel grid. Two separately antialiased
 // fills otherwise leave a spurious hairline even at zero aperture.
 const snap=v=>Math.round(v*dpr)/dpr;
 const y=z=>snap(bottom-z*scale);
 geometry[side]={x,center,bottom,scale,graph};
 c.fillStyle='#91a2a6';c.textAlign='right';
 for(let i=0;i<height*1000;i+=10){
  const z=y(i/1e3);
  line(c,center-scale*.032,z,center+scale*.032,z,'#324043');
  c.fillText(i,center-.032*scale-10,z+4);
 }
 c.fillText('mm',center-.032*scale-10,13);
 c.textAlign='center';c.fillText('0',center,h-6);
 for(const sign of [-1,1]){
  const X=r=>snap(center+sign*scale*r),wall=X(.032);
  line(c,wall,y(.030),wall,bottom+2,'#798786',4);
  line(c,wall,y(.030),wall+sign*6,y(.030),'#798786',3);
  for(const r of [.008,.016,.024,.032])c.fillText(Math.round(r*1000),X(r),h-6);
  x.forEach((p,i)=>{
   const v=fieldValue(p,key,base[i]),l=X(p.inner_m),r=X(p.outer_m);
   const tint=key==='damage'?damageColors[v]:key==='group'?'#48565b':color(v,fieldDefs[key][3]);
   const fill=(a,b,col)=>{
    if(b<=a)return;
    c.fillStyle=col;c.fillRect(l,y(b),r-l,y(a)-y(b));
    if($('mesh').checked){
     c.strokeStyle='rgba(11,16,19,.48)';c.lineWidth=.55;
     c.strokeRect(l,y(b),r-l,y(a)-y(b));
    }
   };
   if(p.group<0)fill(p.low_m,p.high_m,tint);
   else{fill(p.low_m,p.gap_low_m,tint);fill(p.gap_high_m,p.high_m,tint)}
   if(p.group>=0&&key==='group'){
    const col=groups[5*(p.group>>2)%groups.length];
    fill(p.gap_low_m,p.gap_high_m,col);
    if((p.gap_high_m-p.gap_low_m)*scale>15 && Math.abs(r-l)>24){
     c.fillStyle='#101619';c.fillText('G'+p.group,(l+r)/2,y((p.gap_high_m+p.gap_low_m)/2)+3);
    }
   }
   if(i>=48&&(p.detached||p.contact_m2>0)){
    for(const [a,b] of [[p.low_m,p.gap_low_m],[p.gap_high_m,p.high_m]]){
     const high=Math.min(.030,b);
     if(high>a)line(c,wall,y(a),wall,y(high),p.detached?'#fc9773':'#68e8c4',3.5);
    }
   }
  });
  if($('net').checked){
   for(const p of graph.edges){
    const a=X(p.r),b=y(p.z);
    line(c,a-6,b,a+6,b,'#0d1719',4);line(c,a-5,b,a+5,b,'#f5eddb',2);
    c.beginPath();c.arc(a,b,2.6,0,2*Math.PI);c.fillStyle='#f5eddb';c.fill();
   }
   for(const p of graph.vents){
    const a=X(p.r),b=y(p.z);
    c.beginPath();c.moveTo(a,b-4);c.lineTo(a+4,b+3);c.lineTo(a-4,b+3);c.closePath();
    c.fillStyle='#f3bf62';c.fill();c.strokeStyle='#253235';c.lineWidth=1;c.stroke();
   }
  }
  const p=x[state.id];
  for(const z of [p.low_m,p.high_m]){
   const l=X(p.inner_m),r=X(p.outer_m),z1=y(z),z2=z1+(z===p.low_m?-1:1)*Math.min(4,(p.high_m-p.low_m)*scale/2);
   c.beginPath();c.moveTo(l,z2);c.lineTo(l,z1);c.lineTo(r,z1);c.lineTo(r,z2);
   c.strokeStyle='#101516';c.lineWidth=2.6;c.stroke();
   c.strokeStyle='#ffffff';c.lineWidth=1.2;c.stroke();
  }
 }
 line(c,center-.032*scale,bottom,center+.032*scale,bottom,'#849592',3);
}
function cellID(i){return 'R'+(1+(i>>4))+' · L'+(i%16+1)}
function drawSide(id,a){
 const side=S[id],t=state.time,obs=trace(a,t),x=grid(a,t),base=grid(a,0),graph=links(x,a);
 if(graph.edges.length!==obs.edges)throw Error('Inconsistent recorded edge count');
 section(side,a,x,base,graph);
 $('meters'+side).innerHTML=[
   ['Mean depth',fmt(obs.depth_m*1e3,2)+' mm'],['Gaps',fmt(obs.gap_m3*1e6,2)+' mL'],
   ['Groups',obs.components],['Links',obs.edges]
 ].map(([k,v])=>'<div><small>'+k+'</small><b>'+v+'</b></div>').join('');
 $('status'+side).textContent=(obs.door?'Door open':t>=1200?'Cooling':'Baking')+' · Cup '+fmt(obs.tin_C,1)+' °C · Wall '+fmt(obs.contact_m2*1e4,2)+' cm² · '+
 (obs.edges?'Max link Δp '+fmt(obs.max_jump_Pa/1e3,3)+' kPa':'No internal link');
 const k=$('view').value,p=x[state.id],v=fieldValue(p,k,base[state.id]);
 $('probe'+side).textContent=side+'  '+(k==='group'?(v>=0?'Group '+v:'No gap'):k==='damage'?damageLabels[v]:fmt(v,4)+' '+fieldDefs[k][1]);
 const direct=graph.edges.filter(e=>e.i===state.id||e.j===state.id);
 const pressure=fmt((p.pressure_Pa-101325)/1000,3);
 $('meta'+side).textContent=cellID(state.id)+'  ·  '+(p.group<0?'No gap':'G'+p.group+'  ·  '+direct.length+' direct link'+(direct.length===1?'':'s'))+'  ·  '+pressure+' kPa gauge';
 $('mechanical'+side).textContent=damageLabels[fieldValue(p,'damage')]+' band  ·  '+(D.config[a].faces?
  'Reaction '+fmt(p.reaction_Pa/1000,4)+' kPa':'Face model disabled');
 const network=$('links'+side);
 network.innerHTML='<b class="'+side.toLowerCase()+'">'+side+' · '+obs.links_opened+' opened · '+obs.links_closed+' closed since loading</b>';
 network.innerHTML+='<p class="links">'+(graph.edges.length?graph.edges.map(e=>'G'+x[e.i].group+' &nbsp; '+cellID(e.i)+' ↔ '+cellID(e.j)+' &nbsp; '+fmt(e.dp,4)+' kPa').join('<br>'):'No direct cross-ring link at this instant.')+'</p>';
 network.innerHTML+='<p class="links">'+(graph.vents.length?'Additional exterior routes at '+graph.vents.map(e=>cellID(e.i)).join(', '):'No additional exterior route at this instant.')+'</p>';
 return [p,base[state.id]];
}
function chart(){
 const {ctx:c,w,h}=panel('chart'),k=$('signal').value;
 const series=state.sides.map(arm=>ordered(D.tracesOffsets[arm]).map(t=>[t,signal(trace(arm,t),k)]));
 const all=series.flat().map(v=>v[1]);
 let low=Math.min(...all),high=Math.max(...all);
 const pad=(high-low)*.06||1;
 low-=pad;high+=pad;
 const left=62,right=w-17,bottom=h-23;
 const X=t=>left+t*(right-left)/1500,Y=z=>bottom-(z-low)/(high-low)*(bottom-10);
 chartScale=x=>1500*(x-left)/(right-left);
 c.fillStyle='#283741';c.fillRect(X(1200),10,X(1500)-X(1200),bottom-10);
 c.fillStyle='#60492e';c.fillRect(X(480),10,X(500)-X(480),bottom-10);
 c.textAlign='right';c.fillStyle='#acbfc2';
 for(let j=0;j<=4;j++){
  const f=low+(high-low)*j/4;
  line(c,left,Y(f),right,Y(f),'#3c494b');c.fillText(fmt(f,2),left-6,Y(f)+3,54);
 }
 c.textAlign='center';
 for(let t=0;t<=1500;t+=w>600?150:300)c.fillText(t+' s',X(t),h-5);
 line(c,X(state.time),9,X(state.time),bottom,'#e5ddcb');
 const v=state.sides.map(arm=>signal(trace(arm,state.time),k)),unit=historyDefs[k][1];
 series.forEach((pts,i)=>{
  c.setLineDash(i?[5,4]:[]);c.lineWidth=2;c.strokeStyle=ink[i];c.beginPath();
  for(const [t,z] of pts)c.lineTo(X(t),Y(z));
  c.stroke();c.setLineDash([]);
  c.beginPath();c.arc(X(state.time),Y(v[i]),i?3:5,0,Math.PI*2);c.fillStyle=ink[i];c.fill();
  $('signal'+S[i]).textContent=S[i]+'  '+fmt(v[i],5)+' '+unit;
 });
 $('difference').textContent='B − A   '+fmt(v[1]-v[0],5)+' '+unit;
}
function paint(){
 const t=state.time;
 $('scrub').value=times.indexOf(t);$('scrub').setAttribute('aria-valuetext',timeLabel(t));
 $('time').textContent=timeLabel(t);
 $('phase').textContent=t>=1200?'Rest in cup':t%20===0?'Baking':'Event replay';
 $('prev').disabled=t===times[0];$('next').disabled=t===times.at(-1);
 $('ring').value=state.id>>4;$('probe').value=state.id%16;
 const probes=state.sides.map((a,i)=>drawSide(i,a));
 const table=Object.entries(fieldDefs).map(([k,def])=>{
  const vals=probes.map(([x,start])=>{
   const v=fieldValue(x,k,start);
   if(k==='group')return v>=0?'G'+v:'No gap';
   if(k==='damage')return damageLabels[v];
   return fmt(v,6)+' '+def[1];
  });
  return '<tr><td>'+def[0]+'</td><td>'+vals[0]+'</td><td>'+vals[1]+'</td></tr>';
 });
 $('cells').innerHTML='<thead><tr><th>'+cellID(state.id)+'</th><th class="a">A</th><th class="b">B</th></tr></thead><tbody>'+table.join('')+'</tbody>';
 $('linked').disabled=!S.some(s=>geometry[s].graph.edges.length);
 for(const el of $('events').children)el.classList.toggle('selected',Number(el.dataset.time)===t&&state.sides.join(' ')==='closed opened');
 chart();
}
function stop(){clearInterval(timer);timer=null;$('play').textContent='▶ Play'}
function jump(t){stop();state.time=nearest(t);paint()}
function step(delta){
 const next=times[times.indexOf(state.time)+delta];
 if(next!==undefined){state.time=next;paint()}
 if(state.time===times.at(-1))stop();
}
function play(){
 if(timer){stop();return}
 if(state.time===times.at(-1))jump(0);
 $('play').textContent='Ⅱ Pause';
 timer=setInterval(()=>step(1),1000/Number($('speed').value));
}
function init(){
 for(const s of S){
  const cl=s.toLowerCase();
  $('slots').insertAdjacentHTML('beforeend','<section class="panel '+cl+'"><div class="flex"><strong>'+s+'</strong><select id="arm'+s+'" aria-label="Experiment '+s+'"></select></div><canvas id="canvas'+s+'" aria-label="Mirrored section '+s+' select a cell below" class="section"></canvas><div id="meters'+s+'" class="metrics"></div><div class="status" id="status'+s+'"></div></section>');
  $('probes').insertAdjacentHTML('beforeend','<div class="panel probeBox"><div class="readout '+cl+'" id="probe'+s+'"></div><div id="meta'+s+'"></div><div id="mechanical'+s+'" class="muted"></div></div>');
  $('networks').insertAdjacentHTML('beforeend','<div id="links'+s+'"></div>');
  for(const a of arms)opt('arm'+s,a,title(a));
  $('arm'+s).onchange=()=>setPair($('armA').value,$('armB').value,state.time);
  $('canvas'+s).onclick=e=>{
   const g=geometry[s],z=(g.bottom-e.offsetY)/g.scale,r=Math.abs(e.offsetX-g.center)/g.scale;
   const i=g.x.findIndex(x=>x.inner_m<=r&&x.outer_m>=r&&x.low_m<=z&&x.high_m>=z);
   if(i>=0){state.id=i;paint()}
  };
 }
 for(const [k,v] of Object.entries(fieldDefs))opt('view',k,v[0]);
 for(const [k,v] of Object.entries(historyDefs))opt('signal',k,v[0]);
 for(let i=0;i<4;i++)opt('ring',i,i+1);
 for(let i=0;i<16;i++)opt('probe',i,i+1);
 $('view').onchange=()=>{calibrate();paint()};
 $('signal').onchange=chart;
 $('ring').onchange=$('probe').onchange=()=>{state.id=16*Number($('ring').value)+Number($('probe').value);paint()};
 $('mesh').onchange=$('net').onchange=paint;
 $('chart').onclick=e=>jump(chartScale(e.offsetX));
 $('linked').onclick=()=>{
  const ends=[...new Set(S.flatMap(s=>geometry[s].graph.edges.flatMap(e=>[e.i,e.j])))];
  if(ends.length){state.id=ends[(ends.indexOf(state.id)+1)%ends.length];paint()}
 };
 $('scrub').oninput=e=>jump(times[Number(e.target.value)]);
 $('play').onclick=play;
 $('prev').onclick=()=>{stop();step(-1)};$('next').onclick=()=>{stop();step(1)};
 $('speed').onchange=()=>{if(timer){stop();play()}};
 for(const [k,t] of Object.entries({start:0,open:480,close:500,compare:600,rest:1200,end:1500}))$(k).onclick=()=>jump(t);
 for(const b of document.querySelectorAll('[data-pair]'))b.onclick=()=>setPair(...b.dataset.pair.split(' '),state.time);
 for(const [key,name] of Object.entries({first_break:'First fracture',first_gap:'First gap',first_link:'First link',peak:'Peak mean depth'})){
  const a=D.events.closed[key],b=D.events.opened[key];
  for(const [side,t] of a===b?[['Both',a]]:[['Closed',a],['Opened',b]]){
   const el=document.createElement('button');
   el.innerHTML=name+' · '+side+' <span>'+timeLabel(t)+'</span>';
   el.dataset.time=t;
   el.onclick=()=>{
    $('view').value=key==='first_break'?'damage':key==='peak'?'temp_C':'group';
    setPair('closed','opened',t);
    const g=geometry.A;
    if(key==='first_link')state.id=g.graph.edges[0].i;
    if(key==='first_gap')state.id=g.x.findIndex(x=>x.group>=0);
    if(key==='first_break')state.id=g.x.findIndex(x=>x.broken);
    paint();
   };
   $('events').append(el);
  }
 }
 const change=a=>1000*(trace(a,600).depth_m-trace(a,480).depth_m);
 $('contrast').textContent='At 600 s the opened arm’s depth change from 480 s differs from the closed arm by '+fmt(change('opened')-change('closed'),6)+' mm. This computed contrast is below the proposed household measurement precision.';
 for(const [path,digest] of Object.entries(D.hashes)){
  const row=document.createElement('p');
  row.className='note';row.innerHTML='SHA-256 · '+safe(path)+'<br><code>'+digest+'</code>';$('hashes').append(row);
 }
 $('status').hidden=true;$('workspace').hidden=false;
 setPair('closed','opened',600);
 window.addEventListener('resize',paint);
}
(async()=>{
 try{
  if(!window.DecompressionStream)throw Error('Please open this file in a modern browser supporting DecompressionStream.');
  [data.traces,data.fields]=await Promise.all([unpack(0),unpack(1)]);
  packed.length=0;init();
 }catch(e){
  $('status').hidden=false;$('status').textContent='Could not open the recordings. '+e.message;throw e;
 }
})();
</script></body></html>
'''

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('root', type=Path)
    render(parser.parse_args().root)
