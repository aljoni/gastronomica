"""Lipids II offline viewer. Usage: python3 -IB view.py RESULTS NEW.html"""
import argparse
import csv
import hashlib
import json
import math
import re
from pathlib import Path


def load(directory):
    tables = {}
    hashes = {}
    optional = [n for n in ('ledger','extraction-inputs') if (directory / (n+'.csv')).exists()]
    for name in ['thermal', 'cells', 'extraction', 'creep'] + optional:
        p = directory / (name + '.csv')
        hashes[p.name] = hashlib.sha256(p.read_bytes()).hexdigest()
        with p.open(encoding='utf-8-sig', newline='') as f:
            header, *rows = csv.reader(f)
        if not rows or len(set(header)) != len(header) or any(
                not re.fullmatch('[a-zA-Z][a-zA-Z_0-9]*', k) for k in header):
            raise ValueError('Invalid table ' + name)
        for row in rows:
            if len(row) != len(header):
                raise ValueError('Column mismatch in ' + name)
            for key, v in zip(header, row):
                if key in ('id', 'path', 'fit', 'protocol', 'stage'):
                    if not re.fullmatch('[A-Za-z0-9][A-Za-z0-9._/ +()-]*', v):
                        raise ValueError('Invalid label ' + v)
                elif key == 'pool_C' and not v:
                    continue
                elif not math.isfinite(float(v)):
                    raise ValueError('Nonfinite ' + key)
        # Retain exact tokens for export. Validated inputs contain no commas or line breaks.
        tables[name] = [header, rows]

    def records(name):
        keys, rows = tables[name]
        return (dict(zip(keys, r)) for r in rows)

    profiles = {}
    for r in records('cells'):
        i = int(r['i'])
        indices = profiles.setdefault((r['id'], float(r['time_s'])), set())
        if i in indices or not 0 <= float(r['sfc']) <= 1:
            raise ValueError('Repeated cell or invalid lipid fraction')
        indices.add(i)
    for name in ('thermal', 'extraction', 'creep'):
        grids = {}
        for r in records(name):
            t = float(r['time_s'])
            if name == 'thermal':
                if profiles.pop((r['id'], t), None) != set(range(int(r['n']))):
                    raise ValueError('Missing thermal cells')
            if name == 'extraction':
                if (float(r['collected_g']) == 0) != (not r['pool_C']):
                    raise ValueError('Receiver temperature availability mismatch')
            trial = (r['id'], r.get('fit'))
            grid = grids.setdefault(r.get('protocol'), {}).setdefault(trial, [])
            stamp = t, r.get('stage')
            if stamp in grid or (grid and t < grid[-1][0]):
                raise ValueError('Repeated or out-of-order sample')
            grid.append(stamp)
        for group in grids.values():
            first = next(iter(group.values()))
            if len(first) < 2 or first[-1][0] == first[0][0] or any(g != first for g in group.values()):
                raise ValueError('Case clocks do not match in ' + name)
    if profiles:
        raise ValueError('Extra cells')
    if 'ledger' in tables:
        stamps = lambda name: [(r['id'], float(r['time_s'])) for r in records(name)]
        if stamps('ledger') != stamps('extraction'):
            raise ValueError('Ledger and extraction records must align')
    if 'extraction-inputs' in tables:
        cfg = {r['id']: r for r in records('extraction-inputs')}
        if len(cfg) != len(tables['extraction-inputs'][1]):
            raise ValueError('Repeated extraction case')
        for r in records('extraction'):
            spec = cfg[r['id']]
            if any(float(r[k]) != float(spec[k]) for k in set(spec).intersection(r) - {'id'}):
                raise ValueError('Extraction input mismatch')
    return dict(tables=tables, hashes=hashes)


PAGE = r'''<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Lipids II · Gastronomica</title>
<style>
:root{--bg:#f1f1eb;--ink:#173c34;--dim:#526960;--a:#046e64;--b:#ad4824;--line:#ced6cd;--card:#fffef9}
*{box-sizing:border-box}
body{margin:0;color:var(--ink);background:var(--bg);font:14px/1.42 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;font-variant-numeric:tabular-nums}
main{max-width:1220px;margin:auto;padding:22px clamp(12px,3vw,46px) 45px}
header,nav,.row,.controls,.tools,.title,.stats,.deck,.transport,.probes,.tracehead{display:flex;align-items:center;gap:10px}
header,.controls,.row,.tracehead,.probes{justify-content:space-between}
header{margin-bottom:16px}
.brand,.mini,.badge,.ver{letter-spacing:.17em;text-transform:uppercase;font-size:11px;font-weight:720}
.brand{display:flex;align-items:center;color:var(--a);gap:10px}
h1{font:normal clamp(28px,4vw,45px)/1 Georgia,serif;margin:7px 0 0;letter-spacing:-.04em}
h1 i{font-weight:normal}
h2{font-size:15px;margin:0}
.ver{color:var(--b);margin-bottom:4px}
aside{font-size:13px;color:var(--dim);max-width:300px}
button,select,input{font:inherit;color:inherit;cursor:pointer}
button,select{background:var(--card);border:1px solid #b7c7bd;border-radius:6px;padding:6px 10px;min-height:33px;max-width:100%;font-size:13px}
button{font-weight:620}
button:hover{border-color:var(--a);color:var(--a)}
button:disabled{opacity:.45;cursor:default}
input[type=range]{margin:0;accent-color:var(--a);min-width:0}
button:focus-visible,input:focus-visible,select:focus-visible,summary:focus-visible{outline:2px solid #cb6a25;outline-offset:2px}
.controls{border-top:1px solid var(--line);padding:10px 0 0;flex-wrap:wrap}
nav{gap:4px;flex-wrap:wrap}
nav button{padding:6px 12px;border:1px solid transparent;background:none}
nav button[aria-pressed=true]{background:#d8e8df;color:#075c53;border-color:#a7c9bd}
nav span{font-size:10px;letter-spacing:.08em;opacity:.68;margin-right:6px}
.tools{gap:6px}
#note{font-size:13px;color:var(--dim);margin:9px 0 12px}
.transport{background:#103931;border-radius:9px;padding:11px 14px;color:white;gap:12px;flex-wrap:wrap}
.transport button{color:white;background:#19483e;border-color:#5e8075;min-width:34px}
#play{background:#f5d386;color:#143b33;border-color:#f5d386;width:74px}
#time{flex:1;accent-color:#f5d386;min-width:120px}
#clock{font:bold 19px ui-monospace,monospace;min-width:62px;text-align:center}
#stage{font-size:13px;color:#fbdd98}
#sample{font-size:12px;color:#d3e2db}
.deck{margin:11px 0;justify-content:space-between;flex-wrap:wrap;color:var(--dim);font-size:13px}
.ramp{width:clamp(92px,14vw,190px);height:9px;border-radius:2px}
.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px}
article,section,details{background:var(--card);border:1px solid var(--line);border-radius:10px;padding:14px 16px;min-width:0}
article{border-top:3px solid var(--hue)}
article:first-child{--hue:var(--a)}
article:last-child{--hue:var(--b)}
.title select{flex:1;min-width:0;font-weight:635;font-size:14px}
.title strong{color:var(--hue);font-size:14px}
.badge{width:28px;height:28px;border-radius:50%;background:var(--hue);color:white;display:grid;place-items:center;letter-spacing:0;font-size:14px}
.params,.meta,.ledger,.legend,.caption,.hint{color:var(--dim);font-size:12.5px}
.params{margin:8px 0}
.stats{padding:9px 0 7px;border-top:1px solid var(--line);align-items:flex-start;gap:6px}
.stat{flex:1;min-width:0}
.stat b{display:block;font-size:clamp(19px,2vw,24px);line-height:1.3;letter-spacing:-.025em}
.stat small{font-size:12px;font-weight:500;letter-spacing:0}
svg{width:100%;display:block;overflow:visible}
svg text{font:13px -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;fill:var(--ink)}
svg.slice,svg.trace{cursor:crosshair}
.probes input{flex:1;max-width:180px;accent-color:var(--hue)}
.probes b{color:var(--hue)}
.probe{font-size:13px;margin-top:2px}
.ledger{border-top:1px solid var(--line);padding-top:8px;margin-top:9px;line-height:1.55}
.warn{color:#934114;font-weight:600}
.stack{display:flex;height:20px;border-radius:4px;overflow:hidden;background:#ebece5;margin:9px 0 6px}
.parts{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:5px 16px}
.part{display:flex;align-items:center;gap:6px;font-size:13px}
.part b{margin-left:auto}
.dot{width:10px;height:10px;border-radius:2px;display:inline-block;flex:none}
.summary{margin:8px 0 0;font-size:13px}
section,details{margin-top:13px}
.tracehead,.row,.tools{flex-wrap:wrap}
.summary b{color:var(--a)}
.legend b{color:var(--a)}
.legend span{color:var(--b)}
.legend{font-weight:630;word-spacing:2px}
.plots{margin:8px 0 0;gap:26px}
.plots select{font-size:13px;font-weight:620;padding:2px 6px;min-height:27px}
.trace{margin-top:3px}
.hint{margin-top:6px}
details{font-size:13px}
summary{font-weight:620;cursor:pointer}
pre{white-space:pre-wrap;overflow-wrap:anywhere;font-size:11px}
p{margin:8px 0 0}
[hidden]{display:none!important}
@media(max-width:790px){.grid{grid-template-columns:1fr;gap:10px}header{flex-direction:column;align-items:start}aside{max-width:none}
.transport{gap:8px}#time{order:3;flex-basis:100%}#sample{margin-left:auto}.tools{margin:0}.deck{gap:7px}article,section,details{padding:12px}}
@media(max-width:510px){nav{gap:3px}nav button{font-size:12px;padding:5px 7px}nav span{display:none}.stats{font-size:12px}.parts{column-gap:8px}.part,.part b{font-size:12px}.probes{font-size:12px}svg text{font-size:15px}.deck{font-size:12px}#sample{width:100%;order:4}.title strong{font-size:12px}#stage{font-size:12px}}
</style></head><body><main>
<header><div><div class="brand"><svg style="width:26px" viewBox="0 0 32 25" aria-hidden="true"><path d="M1 7L16 1 31 7 16 13Z" fill="#09675b"/><path d="M1 12L16 18 31 12M1 17L16 23 31 17" fill="none" stroke="#b55731" stroke-width="2.3"/></svg>
Gastronomica &nbsp; / &nbsp; Lipids II</div>
<h1>From melting to <i>movement</i></h1></div>
<aside><div class="ver">Computational study</div>Three independent butter experiments. Conditional predictions only. No new physical measurements.</aside></header>
<div class="controls"><nav aria-label="Experiment">
<button data-tab="thermal"><span>01</span>Heating</button><button data-tab="extraction"><span>02</span>Extraction</button><button data-tab="creep"><span>03</span>Creep &amp; recovery</button></nav>
<div class="tools"><button id="swap">Swap A/B</button><button id="csv">↓ Export A/B CSV</button><button id="cells">↓ Cells CSV</button><button id="ledger" hidden>↓ Ledger CSV</button></div></div>
<p id="note"></p>
<div class="transport">
<button id="play">Play</button><button id="prev" aria-label="Previous sample">−</button><output id="clock" for="time"></output><button id="next" aria-label="Next sample">+</button>
<b id="stage"></b><input id="time" type="range" min="0" step="1" aria-label="Recorded sample"><span id="sample"></span></div>
<div class="deck">
<div id="fields" class="row"><label>Layer field &nbsp;<select id="field"><option>Temperature</option><option>Solid fraction of fat</option><option>Specific enthalpy</option></select></label>
<div class="row"><span id="low"></span><div id="ramp" class="ramp"></div><span id="high"></span></div></div>
<div id="protocols" hidden><label>Stress pulse &nbsp;<select id="pulse"></select></label></div>
<span id="explain"></span></div>
<div class="grid" id="cards"></div>
<template id="card"><article>
<div class="title"><div class="badge"></div><select></select><strong></strong></div>
<div class="params"></div><div class="stats"></div><div class="visual"></div>
<div class="probearea"><div class="probes"><b></b><input type="range" min="0" step="1"><span></span></div><div class="probe"></div></div>
<div class="ledger"></div></article></template>
<section><div class="tracehead"><h2>Predicted histories</h2><span class="legend"><b>A ━━━</b> &nbsp; <span>B ┄┄┄</span></span></div>
<div class="grid plots" id="plots"></div>
<div class="hint">Select a trace to seek. Lines join saved samples. The scrubber visits recorded states only. Playback advances four samples per second.</div>
</section>
<details><summary>Assumptions, units and source checksums</summary>
<div id="method"></div>
<p>The two traces use independent vertical scales. Each trace shares its scale between A and B. Differences use B minus A before display rounding. CSV exports include all times of the selected runs, once per distinct case. Original decimal tokens and SI field names are retained.</p>
<pre id="hashes"></pre></details>
<noscript>Enable JavaScript to inspect this local file. No network connection is needed.</noscript>
</main><script type="application/json" id="data">__DATA__</script><script>
"use strict";
const $=id=>document.getElementById(id),{tables,hashes}=JSON.parse($("data").textContent);
function rows(name){
 const [keys,records]=tables[name];
 return records.map(r=>Object.fromEntries(keys.map((k,i)=>[k,["id","path","fit","stage","protocol"].includes(k)?r[i]:r[i]===""?null:+r[i]])));
}
const map=new Map(),key=(id,t)=>id+"@"+t;
for(const r of rows("cells")){
 const k=key(r.id,r.time_s);
 if(!map.has(k))map.set(k,[]);
 map.get(k)[r.i]=[r.T_C,r.sfc*100,r.h_J_kg/1000];
}
const max=(data,proj)=>data.reduce((v,d)=>Math.max(v,proj(d)),-Infinity);
const thermal=rows("thermal"),extraction=rows("extraction"),creep=rows("creep");
if(tables.ledger)rows("ledger").forEach((d,i)=>Object.assign(extraction[i],d));
const rigs=new Map((tables["extraction-inputs"]?rows("extraction-inputs"):[]).map(d=>[d.id,d]));
const maxD=max(thermal,d=>d.depth_mm),profiles=[...map.values()];
const fields=[[0,10,"°C"],[0,100,"%"],[0,10,"kJ/kg"]];
for(const j of [0,2]){
 const floor=Math.min(0,...profiles.map(a=>Math.min(...a.map(v=>v[j]))));
 fields[j][0]=j===0?Math.floor(Math.min(...profiles.map(a=>Math.min(...a.map(v=>v[j]))))/5)*5:10*Math.floor(floor/10);
 fields[j][1]=Math.max(fields[j][0]+10,10*Math.ceil(max(profiles,a=>max(a,v=>v[j]))/10));
}
const colours=["#086d64","#ad4824"],ramp=["#203f62","#347f9d","#84bfae","#eddf97","#e58738","#9f3022"];
$("ramp").style.background="linear-gradient(to right,"+ramp.join(",")+")";
$("hashes").textContent=Object.entries(hashes).map(([n,h])=>n+"  SHA-256  "+h).join("\n");
for(const p of new Set(creep.map(r=>r.protocol)))$("pulse").add(new Option(p.replace("pulse-","")+" s + 300 s recovery",p));
const notes={
 thermal:["Closed 1D layer · All fat remains inside. Heating above the original 35 °C boundary uses a conditional continuation.",
 "Select a cell to probe its centre.",
 "One equal-mass cell per strip. Depth z starts at the plate. The horizontal width is schematic. Face values follow the heat balance at the boundaries. The mass above 35 °C counts whole cells by their centre temperatures. SFC is the solid mass share of lipid, enthalpy is per kilogram of food. No release, evaporation, changing contact or moving surface. Alternative heat paths are hypotheses."],
 extraction:["Uniform supported extraction cell · Pathway opening and hydraulic drainage are prescribed hypotheses. No free-pat collapse or spreading.",
 "Bars show fractions of initial fat. All amounts in g.",
 "The supported cell is spatially uniform. Only liquid fat can pass to the heated receiver. Water and other solids remain. Pressure work leaves through the external hydraulic circuit. Carried enthalpy is internal transfer. Receiver energy includes carried heat and direct tray heating. No receiver temperature is defined before collection. The two effective rates need independent calibration."],
 creep:["Isothermal butter under shear · Linear creep fits and a calculated unloading test. No heating, yield criterion or drainage.",
 "Bar width uses one strain scale for both runs.",
 "The two fit families represent separate published parameter sets. Loading and unloading each retain the before and after state at the same simulated time. Work, stored energy and loss are per unit volume. Strain is γ in the CSV and 100γ (%) in this view. The permanently accumulated viscous component differs from delayed recovery. No connection to the two thermal studies is inferred."]
};
const options={
 thermal:[["mean_C","Mean temperature","°C"],["liquid_g","Retained liquid fat","g"],["solid_g","Crystalline fat","g"],["plate_face_C","Plate face","°C"],["top_face_C","Top face","°C"],["hotPath_g","Above 35 °C","g"],["heat_J","Heat input","J"]],
 extraction:[["mobile_g","Mobile fat","g"],["collected_g","Collected fat","g"],["solid_g","Crystalline fat","g"],["trapped_g","Trapped liquid","g"],["T_C","Cell temperature","°C"],["plate_J","Specimen heat","J"],["carried_J","Transferred heat","J"],["tray_J","Tray heat","J"],["receiver_J","Receiver energy","J"],["pump_J","Pump work","J"]],
 creep:[["strain","Total shear strain","%"],["delayed","Delayed strain","%"],["instantaneous","Elastic jump","%"],["permanent","Permanent strain","%"],["stress_Pa","Applied stress","Pa"],["work_J_m3","External work","J/m³"],["stored_J_m3","Stored energy","J/m³"],["dissipated_J_m3","Dissipation","J/m³"]]};
const time=$("time"),field=$("field"),cards=[],plots=[];
const stage={start:"Before load",hold:"Load applied",recover:"Unloaded"};
const fmt=(n,k=3)=>n===null?"—":n.toFixed(k),sci=x=>x.toExponential(2);
const num=x=>Math.abs(x)>0&&Math.abs(x)<.0001?x.toExponential(1):String(+x.toPrecision(4));
const signed=x=>(x>0?"+":"")+num(x);
if(tables.ledger)options.extraction.push(["active_m2","Active area","cm²"],["donor_delta_J","Specimen Δ energy","J"],["resistor_J","Resistor loss","J"]);
function svg(s,tag,attrs={},str){
 const node=document.createElementNS("http://www.w3.org/2000/svg",tag);
 for(const [k,v] of Object.entries(attrs))node.setAttribute(k,v);
 if(str!==undefined)node.textContent=str;s.append(node);return node;
}
const line=(s,x1,y1,x2,y2,stroke="#c9d3ca",w=1)=>svg(s,"line",{x1,y1,x2,y2,stroke,"stroke-width":w});
const text=(s,x,y,t,anchor="start")=>svg(s,"text",{x,y,"text-anchor":anchor},t);
function colour(x,lo,hi){
 const p=(ramp.length-1)*(x-lo)/(hi-lo),i=Math.min(ramp.length-2,Math.floor(p));
 const channel=(i,k)=>parseInt(ramp[i].slice(k,k+2),16);
 return "rgb("+[1,3,5].map(k=>Math.round((1-p+i)*channel(i,k)+(p-i)*channel(i+1,k))).join(",")+")";
}
function point(e,s){
 const p=s.createSVGPoint();p.x=e.clientX;p.y=e.clientY;
 return p.matrixTransform(s.getScreenCTM().inverse());
}
let mode,runs,pair,playing,peak;
function pause(){clearInterval(playing);playing=null;$("play").textContent="Play"}
function go(i){time.value=i;draw()}
function update(reset){
 pause();
 pair=cards.map(c=>runs[c.querySelector("select").selectedIndex]);
 const mismatch=mode==="thermal"&&pair.map(a=>a[0].path==="scan43")[0]!== (pair[1][0].path==="scan43");
 field.options[2].disabled=mismatch;
 if(mismatch&&field.selectedIndex===2)field.selectedIndex=0;
 $("explain").textContent=mismatch?"Different enthalpy datums · field disabled":notes[mode][1];
 time.max=pair[0].length-1;
 peak=mode==="creep"?max(pair,a=>max(a,x=>x.strain)):1;
 cards.forEach((c,i)=>{
   const r=pair[i][0],slider=c.querySelector("input");
   c.querySelector(".probearea").hidden=mode!=="thermal";
   slider.max=(r.n||1)-1;slider.value=0;
   let suffix,params;
   if(mode==="thermal"){
     suffix=r.depth_mm+" mm";
     params=r.mass_g+" g · Start "+r.initial_C+" °C · Plate "+r.plate_C+" °C · h "+r.h_plate+" W/(m² K) · k "+r.k_W_mK+" W/(m K)";
   }else if(mode==="extraction"){
     suffix=r.pressure_Pa+" Pa";
     params=r.mass_g+" g · Start "+r.start_C+" °C · Plate "+r.plate_C+" °C · hA "+num(r.hA_W_K)+" W/K · Δt "+r.dt_s+" s";
     const inlet=rigs.get(r.id);
     if(inlet&&inlet.permeability_m2!==undefined)params+=" · Permeability "+inlet.permeability_m2.toExponential(1)+" m² · Tray "+inlet.receiver_W_kg_K+" W/(kg K)";
   }else{
     suffix=r.temperature_C+" °C";
     params="250 Pa pulse · "+r.protocol.split("-")[1]+" s loaded · 300 s recovery · "+r.fit;
   }
   c.querySelector("strong").textContent=suffix;
   c.querySelector(".params").textContent=params;
 });
 go(reset?Math.round((+time.max)*.5):+time.value);
}
function setup(kind){
 pause();mode=kind;
 for(const button of document.querySelectorAll("nav button"))button.setAttribute("aria-pressed",button.dataset.tab===kind);
 $("fields").hidden=$("cells").hidden=mode!=="thermal";$("protocols").hidden=mode!=="creep";$("stage").hidden=mode!=="creep";
 $("ledger").hidden=kind!=="extraction"||!tables.ledger;
 $("note").textContent=notes[kind][0];$("method").textContent=notes[kind][2];
 if(mode==="thermal")$("method").textContent+=" The tail40 and tail43 paths assume zero crystals at 40 or 43 °C. transfer40 applies the 40 °C closure to a second composition. scan43 has an alternate energy curve to 43 °C with zero solid at 40 °C. Its enthalpy datum is 30 °C. The other paths use 10 °C. Compare heat increments when datums differ.";
 const groups=new Map();
 for(const r of ({thermal,extraction,creep})[kind]){
    if(r.protocol&&r.protocol!==$("pulse").value)continue;
    const name=r.fit?r.id+" · "+r.fit:r.id;
    if(!groups.has(name))groups.set(name,[]);
    groups.get(name).push(r);
 }
 runs=[...groups.values()];
 const defaults={thermal:["reference","thin"],extraction:["blocked","open"],creep:["pams-20 · table-2011","pams-20 · table-2009"]};
 cards.forEach((c,i)=>{
    const select=c.querySelector("select");select.replaceChildren();
    for(const name of groups.keys())select.add(new Option(name,name));
    if(groups.has(defaults[kind][i]))select.value=defaults[kind][i];
    else select.selectedIndex=Math.min(i,groups.size-1);
 });
 plots.forEach((p,j)=>{
    const pick=p.querySelector("select");pick.replaceChildren();
    for(const [k,label,u] of options[kind])pick.add(new Option(label+" ("+u+")",k));
    pick.selectedIndex=j;
 });
 update(true);
}
function stats(c,items){
 c.querySelector(".stats").innerHTML=items.map(([label,value,u])=>'<div class="stat"><span class="meta">'+label+'</span><b>'+value+' <small>'+u+'</small></b></div>').join("");
}
function layer(c,r){
 stats(c,[["Mean",fmt(r.mean_C),"°C"],["Crystalline",fmt(r.solid_g),"g"],["Retained liquid",fmt(r.liquid_g),"g"]]);
 const plot=c.querySelector(".visual"),slider=c.querySelector("input"),j=+slider.value;
 plot.replaceChildren();
 const s=svg(plot,"svg",{viewBox:"0 0 454 151",class:"slice",role:"img","aria-label":r.id+" "+field.value+" by depth from plate"});
 const samples=map.get(key(r.id,r.time_s)),fieldIndex=field.selectedIndex,[lo,hi,u]=fields[fieldIndex];
 const h=104*r.depth_mm/maxD,dy=h/r.n,base=126;
 const g=svg(s,"g",{"shape-rendering":"crispEdges"});
 samples.forEach((v,i)=>svg(g,"rect",{x:52,y:base-(i+1)*dy,width:201,height:dy,fill:colour(v[fieldIndex],lo,hi)}));
 for(let i=0;i<=3;i++){
   const y=base-104*i/3;
   line(s,40,y,48,y,"#779386");text(s,36,y+4,num(maxD*i/3),"end");
 }
 line(s,52,base+3,253,base+3,"#4f635d",5);
 text(s,36,147,"mm","end");text(s,151,147,"Plate","middle");
 line(s,254,base-h,270,base-h,"#739287");text(s,277,base-h+4,"Top face  "+fmt(r.top_face_C,2)+" °C");
 line(s,254,base,270,base,"#739287");text(s,277,base+4,"Base face  "+fmt(r.plate_face_C,2)+" °C");
 svg(s,"rect",{x:52,y:base-(j+1)*dy,width:201,height:dy,fill:"none",stroke:"white","stroke-width":1.5});
 const y=base-(j+.5)*dy;
 svg(s,"path",{d:"M52 "+y+"l11 -6v12z",fill:getComputedStyle(c).getPropertyValue("--hue").trim(),stroke:"white"});
 s.onclick=e=>{
   const p=point(e,s);
   if(p.x<52||p.x>253||p.y<base-h||p.y>base)return;
   slider.value=Math.floor((base-p.y)/dy);layer(c,r);
 };
 c.querySelector(".probes b").textContent="Cell "+j+" / "+(r.n-1);
 c.querySelector(".probes span").textContent="z "+fmt((j+.5)*r.depth_mm/r.n)+" mm";
 const v=samples[j];
 c.querySelector(".probe").textContent=fmt(v[0])+" °C · "+fmt(v[1])+"% of fat solid · "+fmt(v[2])+" kJ/kg at "+(r.path==="scan43"?"30":"10")+" °C datum";
 c.querySelector(".ledger").innerHTML="<span class='warn'>"+fmt(r.hotPath_g,2)+" g above 35 °C</span> · "+r.path+" · Δt "+r.dt_s+" s<br>Heat input "+fmt(r.heat_J,2)+" J · Residual "+sci(r.residual_J)+" J";
}
function bar(c,items,total,u){
 const v=c.querySelector(".visual");
 v.innerHTML='<div class="stack" aria-hidden="true">'+items.map(([name,x,col])=>'<div style="width:'+100*x/total+'%;background:'+col+'"></div>').join("")+'</div><div class="parts">'+items.map(([name,x,col])=>'<div class="part"><span class="dot" style="background:'+col+'"></span>'+name+'<b>'+fmt(x,u==="%"?4:3)+' '+u+'</b></div>').join("")+'</div>';
}
function extractionCard(c,r){
 stats(c,[["Specimen",fmt(r.T_C,2),"°C"],["Receiver",r.pool_C===null?"Empty":fmt(r.pool_C,2),r.pool_C===null?"":"°C"],["Collected",fmt(r.collected_g),"g"]]);
 bar(c,[["Crystal",r.solid_g,"#476279"],["Trapped",r.trapped_g,"#087969"],["Mobile",r.mobile_g,"#e4b54a"],["Collected",r.collected_g,"#ae4925"]],r.fat_g,"g");
 c.querySelector(".ledger").innerHTML="Access "+num(r.access_s_inv)+" s⁻¹ · Outlet "+num(r.rate_s_inv)+" s⁻¹ · Initial fat "+num(r.fat_g)+" g<br>Plate → cell "+fmt(r.plate_J,2)+" J · Carried "+fmt(r.carried_J,2)+" J<br>Tray → pool "+fmt(r.tray_J,2)+" J · Receiver "+fmt(r.receiver_J,2)+" J<br>Pump "+num(r.pump_J*1000)+" mJ · Residuals "+sci(r.residual_J)+" J / "+sci(r.residual_kg)+" kg";
 if(tables.ledger)c.querySelector(".ledger").innerHTML+="<br>Active area "+num(r.active_m2*1e4)+" cm² · Resistor "+num(r.resistor_J*1000)+" mJ · Valve "+num(r.valve_J*1000)+" mJ<br>Work residual "+sci(r.work_residual_J)+" J";
}
function creepCard(c,r){
 stats(c,[["Shear strain",fmt(r.strain*100,4),"%"],["Applied stress",r.stress_Pa,"Pa"],["Work",num(r.work_J_m3),"J/m³"]]);
 bar(c,[["Elastic",r.instantaneous*100,"#476279"],["Delayed",r.delayed*100,"#087969"],["Permanent",r.permanent*100,"#ae4925"]],peak*100,"%");
 c.querySelector(".ledger").innerHTML="Full bar "+fmt(peak*100,4)+"% strain · Stored "+num(r.stored_J_m3)+" J/m³<br>Dissipated "+num(r.dissipated_J_m3)+" J/m³ · Residual "+sci(r.residual_J_m3)+" J/m³";
}
function trace(p){
 const [k,label,u]=options[mode][p.querySelector("select").selectedIndex],factor=u==="%"?100:u==="cm²"?1e4:1;
 const s=p.querySelector("svg"),index=+time.value;
 const v=f=>f[k]*factor,all=pair.flatMap(b=>b.map(v)),maxVal=Math.max(...all),minVal=Math.min(...all);
 const hi=maxVal===minVal?maxVal+1:maxVal,lo=minVal;
 const end=pair[0].at(-1).time_s;
 const x=t=>70+394*t/end,y=q=>117-98*(q-lo)/(hi-lo);
 s.replaceChildren();s.setAttribute("aria-label",label+" versus time in seconds");
 for(let i=0;i<3;i++){
   const q=lo+(hi-lo)*i/2;
   line(s,70,y(q),464,y(q));text(s,63,y(q)+4,num(q),"end");
 }
 for(let i=0;i<=4;i++){
   const t=end*i/4;
   text(s,x(t),139,num(t)+" s",i===4?"end":i===0?"start":"middle");
 }
 const now=pair[0][index].time_s;
 line(s,x(now),9,x(now),120,"#849387");
 const sampled=[];
 pair.forEach((a,i)=>{
   const points=a.map(f=>x(f.time_s)+","+y(v(f))).join(" ");
   svg(s,"polyline",{points,fill:"none",stroke:colours[i],"stroke-width":2.5,"stroke-dasharray":i?"6 4":"none"});
   const q=v(a[index]);sampled.push(q);
   svg(s,"circle",{cx:x(now),cy:y(q),r:i?3.5:5,fill:colours[i],stroke:"white"});
 });
 p.querySelector(".summary").textContent="A "+num(sampled[0])+" · B "+num(sampled[1])+" · Δ "+signed(sampled[1]-sampled[0])+" "+u;
 s.onclick=e=>{
   pause();const target=(point(e,s).x-70)*end/394;
   const best=pair[0].reduce((j,f,i)=>Math.abs(f.time_s-target)<=Math.abs(pair[0][j].time_s-target)?i:j,0);
   go(best);
 };
}
function draw(){
 const j=+time.value,a=pair[0],r=a[j];
 $("clock").textContent=r.time_s+" s";
 $("stage").textContent=stage[r.stage]||"";
 $("sample").textContent="Sample "+(j+1)+" / "+a.length+" · "+a.at(-1).time_s+" s";
 time.setAttribute("aria-valuetext",r.time_s+" s "+(stage[r.stage]||""));
 $("prev").disabled=!j;$("next").disabled=j===a.length-1;
 if(mode==="thermal"){
   const [lo,hi,u]=fields[field.selectedIndex];$("low").textContent=lo+" "+u;$("high").textContent=hi+" "+u;
 }
 cards.forEach((c,i)=>({thermal:layer,extraction:extractionCard,creep:creepCard})[mode](c,pair[i][j]));
 plots.forEach(trace);
}
function download(name){
 const [h,rows]=tables[name],selected=rows.filter(r=>pair.some(([p])=>p.id===r[h.indexOf("id")]&&(name!=="creep"||(p.fit===r[h.indexOf("fit")]&&p.protocol===r[h.indexOf("protocol")]))));
 const file=[h,...selected].map(r=>r.join(",")+"\r\n");
 const anchor=document.createElement("a");
 const url=URL.createObjectURL(new Blob(file,{type:"text/csv;charset=utf-8"}));
 anchor.href=url;anchor.download="Lipids-II-"+name+"-AB.csv";anchor.click();
 setTimeout(()=>URL.revokeObjectURL(url),30000);
}
for(let i=0;i<2;i++){
 const c=$("card").content.firstElementChild.cloneNode(true);
 c.querySelector(".badge").textContent="AB"[i];
 c.querySelector("select").setAttribute("aria-label","Case "+"AB"[i]);
 c.querySelector("select").onchange=()=>update(false);
 c.querySelector("input").setAttribute("aria-label","Probe cell "+"AB"[i]);
 c.querySelector("input").oninput=()=>layer(c,pair[i][+time.value]);
 $("cards").append(c);cards.push(c);
 const p=document.createElement("div");
 p.innerHTML='<select aria-label="History quantity '+(i+1)+'"></select><svg class="trace" role="img" viewBox="0 0 480 146"></svg><div class="summary"></div>';
 p.querySelector("select").onchange=()=>trace(p);
 $("plots").append(p);plots.push(p);
}
for(const btn of document.querySelectorAll("nav button"))btn.onclick=()=>setup(btn.dataset.tab);
$("play").onclick=()=>{
 if(playing!==null){pause();return}
 if(+time.value===+time.max)go(0);
 $("play").textContent="Pause";
 playing=setInterval(()=>{go(+time.value+1);if(+time.value===+time.max)pause()},250);
};
$("prev").onclick=()=>{pause();go(+time.value-1)};
$("next").onclick=()=>{pause();go(+time.value+1)};
$("swap").onclick=()=>{
 const [a,b]=cards.map(c=>c.querySelector("select"));
 [a.selectedIndex,b.selectedIndex]=[b.selectedIndex,a.selectedIndex];update(false);
};
$("csv").onclick=()=>download(mode);
$("cells").onclick=()=>download("cells");
$("ledger").onclick=()=>download("ledger");
$("pulse").onchange=()=>setup("creep");
time.oninput=()=>{pause();draw()};
field.onchange=draw;
setup("thermal");
</script></body></html>'''


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('results', type=Path)
    parser.add_argument('html', type=Path)
    args = parser.parse_args()
    data = json.dumps(load(args.results), allow_nan=False, separators=(',', ':'))
    data = data.replace('<', '\\u003c').replace('>', '\\u003e').replace('&', '\\u0026')
    with args.html.open('x', encoding='utf-8') as f:
        f.write(PAGE.replace('__DATA__', data))


if __name__ == '__main__':
    main()
