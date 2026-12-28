"""Build a standalone comparison of recorded confined layers. No solver or packages required."""
import argparse
import csv
import hashlib
import json
import math
from pathlib import Path


def load(directory):
    hashes = {}

    def rows(name):
        source = directory / (name + ".csv")
        hashes[source.name] = hashlib.sha256(source.read_bytes()).hexdigest()
        with source.open(encoding="utf-8-sig", newline="") as stream:
            for row in csv.DictReader(stream):
                yield row.pop("id"), row

    def number(value):
        x = float(value)
        if not math.isfinite(x):
            raise ValueError("Nonfinite profile data")
        return x

    cases = {}
    for name, row in rows("cases"):
        if not name or name in cases:
            raise ValueError(f"Invalid or repeated case {name!r}")
        cases[name] = row
    cells = {}
    for name, row in rows("profiles"):
        step, i = int(row["step"]), int(row["i"])
        n = int(cases[name]["n"])
        group = cells.setdefault((name, step), {})
        t, s, h = (number(row[k]) for k in ("T_C", "sfc", "h_J_kg"))
        if i in group or not 0 <= i < n or not 10 <= t <= 35 or not 0 <= s <= 1 or h < 0:
            raise ValueError(f"Invalid cell {name} step {step} cell {i}")
        group[i] = [t, 100 * s, h / 1000]
    runs, seen = {}, set()
    for name, row in rows("history"):
        step = int(row["step"])
        if (name, step) in seen:
            raise ValueError(f"Duplicate history {name} step {step}")
        seen.add((name, step))
        group = cells.pop((name, step), None)
        if group is None:
            continue
        if name not in runs:
            meta = {k: (x if k == "path" else number(x)) for k, x in cases[name].items()}
            runs[name] = dict(id=name, meta=meta, frames=[])
        run = runs[name]
        if len(group) != run["meta"]["n"]:
            raise ValueError(f"Incomplete slice {name} step {step}")
        run["frames"].append(dict(**{k: number(x) for k, x in row.items()},
                                  cells=[group[i] for i in range(len(group))]))
    if cells or not runs:
        raise ValueError("Every profile needs a matching history sample")
    common = None
    for run in runs.values():
        frames = run["frames"]
        frames.sort(key=lambda f: f["time_s"])
        times = [f["time_s"] for f in frames]
        if len(times) < 2 or len(set(times)) != len(times):
            raise ValueError("Each case needs at least two distinct profile times")
        common = set(times) if common is None else common.intersection(times)
    if len(common) < 2:
        raise ValueError("Need at least two common recorded profile times")
    return dict(runs=list(runs.values()), hashes=hashes)


PAGE = r"""<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'">
<title>Butter in section · Gastronomica</title>
<style>
:root{--ink:#173831;--quiet:#536863;--line:#d4dbd5;--a:#066e63;--b:#a24521;--paper:#fafaf6}
*{box-sizing:border-box}body{margin:0;color:var(--ink);background:#eef0ea;font:14px/1.4 system-ui,sans-serif;font-variant-numeric:tabular-nums}
main{max-width:1160px;margin:auto;padding:22px clamp(12px,3vw,38px)}h1,h2,p,dl,dd{margin:0}
header,.bar,.row,.time,summary,.head{display:flex;align-items:center;gap:12px;flex-wrap:wrap}
header,.bar,.head{justify-content:space-between}header{padding-bottom:16px}
h1{font:normal clamp(30px,4vw,44px)/1.15 Georgia,serif;letter-spacing:-.03em}
.kicker{font-size:11px;letter-spacing:.16em;text-transform:uppercase;font-weight:700;color:var(--a)}
.muted,dt,.note{color:var(--quiet);font-size:12px}.note{max-width:40ch}
select,button{font:inherit;font-weight:550;color:inherit;border:1px solid #b7c7bf;background:white;border-radius:5px;padding:6px 8px;cursor:pointer;min-height:34px}
select{max-width:100%}button:hover,button:focus{background:#e4f0e8}input{accent-color:var(--a);cursor:pointer}
:focus-visible{outline:3px solid #ebad3b;outline-offset:3px}
.time{background:var(--ink);color:white;padding:10px 14px;border-radius:8px}
.time button{background:transparent;border-color:#77938a;padding:4px 10px}.time button:hover{background:#2e5b50}
.time output{font:600 21px/1.1 ui-monospace,monospace;min-width:68px}
.time small{color:#c3d8cd}.time input{flex:1 1 150px;min-height:22px;accent-color:#ffce78}
.bar{padding:11px 0;font-size:13px}.bar label{display:flex;align-items:center;gap:9px}
.ramp{height:10px;width:clamp(105px,17vw,230px);border-radius:3px}
.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}
article,section,details{background:var(--paper);border:1px solid var(--line);border-radius:8px;padding:14px;min-width:0}
article{--series:var(--a);border-top:3px solid var(--series)}article+article{--series:var(--b)}
.badge{display:inline-block;background:var(--series);color:white;font-weight:700;line-height:28px;text-align:center;width:28px;border-radius:50%}
.head select{flex:1;min-width:0}.params{color:var(--quiet);font-size:12px;margin:7px 0;overflow-wrap:anywhere}
.stats{display:grid;grid-template-columns:repeat(3,1fr);gap:6px;border-top:1px solid var(--line);padding-top:8px}
dd{font-size:clamp(15px,2vw,22px);font-weight:600}dd small{font-weight:400;color:var(--quiet);font-size:13px}
svg{display:block;width:100%;font:12px system-ui,sans-serif;fill:var(--ink)}.slice{cursor:crosshair}
.probe{border-top:1px solid var(--line);padding-top:7px}.probe input{width:100px;max-width:30%;accent-color:var(--series)}
.probe b{color:var(--series)}.reading{margin-top:3px;font-size:13px}.budget{font-size:12px;color:var(--quiet);margin-top:8px}
section{margin-top:12px}h2{font-size:15px;font-weight:650}
.legend{font-size:13px;font-weight:600}.a{color:var(--a)}.b{color:var(--b)}
.trace{cursor:ew-resize}.delta{font-size:13px;padding:6px 0}
details{margin:12px 0;color:var(--quiet);font-size:13px}summary{font-weight:600;color:var(--ink);cursor:pointer}
summary:before{content:"+"}details[open] summary:before{content:"−"}details p{margin-top:8px}
pre{white-space:pre-wrap;overflow-wrap:anywhere;font-size:11px}
@media(max-width:780px){.grid{grid-template-columns:1fr}.note{max-width:none}.time{gap:8px}.time input{order:1;flex-basis:100%}
.time small{margin-left:auto}.bar{gap:6px}.bar .row{gap:7px}article,section{padding:10px}}
@media(max-width:470px){svg{font-size:14px}.time small{display:none}.probe{font-size:12px}}
</style></head><body><main>
<header><div><div class="kicker">Gastronomica &nbsp; / &nbsp; Lipids I</div><h1>Butter in section</h1></div>
<p class="note"><b>Model predictions · Heating only</b><br>One-dimensional sealed layers, 10–35 °C. All liquid fat stays in the specimen.</p></header>
<div class="time"><button id="play" title="Four recorded samples per second">Play</button><button id="prev" aria-label="Previous sample">−</button>
<output id="clock" for="time"></output><button id="next" aria-label="Next sample">+</button>
<input type="range" id="time" min="0" step="1" aria-label="Simulated time">
<small id="duration"></small></div>
<div class="bar"><label>Cell field <select id="field"><option>Temperature</option><option>Solid fraction of fat</option><option>Specific enthalpy</option></select></label>
<div class="row"><span id="lo"></span><div class="ramp"></div><span id="hi"></span></div>
<span class="muted">Shared depth scale · select a strip to inspect</span></div>
<div class="grid" id="cards"></div>
<template id="card"><article>
<div class="head"><span class="badge"></span><select></select><span class="depth"></span></div>
<p class="params"></p><dl class="stats"></dl>
<svg class="slice" viewBox="0 0 440 162" role="img"></svg>
<div class="probe"><div class="head"><b></b><input type="range" min="0" step="1"><span class="z"></span></div>
<p class="reading"></p></div><p class="budget"></p>
</article></template>
<section><div class="head"><h2>Predicted histories</h2><div class="legend row"><span class="a">A ━━━</span><span class="b">B ┄┄┄</span></div></div>
<p class="delta"></p><div class="grid"><svg id="mean" class="trace" viewBox="0 0 480 150" aria-label="Mean temperature profiles" role="img"></svg>
<svg id="fat" class="trace" viewBox="0 0 480 150" aria-label="Liquid fat mass profiles" role="img"></svg></div>
<p class="muted">Select a plot to seek. Lines connect recorded samples for comparison. The cursor visits shared sample times only. Play advances by one sample every 0.25 s, nominally 20× here.</p></section>
<details><summary>Read the model, energy balance and input provenance</summary>
<p>Each coloured strip is one finite-volume cell. Its value is uniform in the graphic. The pointer locates a cell, indexed from zero at the plate. Depth z measures the cell centre from the plate. Width is schematic. Thickness and contact area stay fixed within each case. The open space above a layer is outside the model.</p>
<p>Plate and top reservoirs exchange heat through prescribed conductances and half a cell. Face temperatures are reconstructed boundary values. Cell means carry the material state. The mass-weighted mean covers the whole sample. Sidewalls are insulated. No flow, recrystallisation, droplet loss, evaporation or work is resolved.</p>
<p>Solid fraction is a proxy based on the milk-fat data of Gerlei et al. (2024), Tables 3–4, doi 10.3390/foods13203305. The heat path uses a separate DSC proxy (dsc), a higher energy scale (alt), the solid fraction proxy itself (nmr) or sensible heat alone (zero). These are transfer assumptions for catalogue butter. No implied rigidity, oil release or physical validation. See Design.md and Butter-evidence.md for path assumptions and limits.</p>
<p>Cell enthalpy uses a 10 °C datum and a whole-food mass basis. Energy terms are cumulative changes since admission. Residual equals sensible plus transition energy minus signed heat inputs from plate and top. The displayed B − A differences are derived from unrounded predictions.</p>
<div id="configs"></div><pre id="hashes"></pre></details>
<noscript>Enable local JavaScript for this offline inspector.</noscript></main>
<script type="application/json" id="data">__PAYLOAD__</script>
<script>
"use strict";
const $=id=>document.getElementById(id),{runs,hashes}=JSON.parse($("data").textContent);
const clock=$("time"),field=$("field"),card=[],svgNS="http://www.w3.org/2000/svg";
const cm=["#234e76","#4e99ad","#b6d8c1","#f4db8a","#ea9148","#a23525"];
const colours=["#066e63","#a24521"],sign=x=>(x>0?"+":"")+x.toFixed(2);
const span=(n,u)=>n.toFixed(2)+" "+u;
function svg(parent,tag,attrs,text){
  const e=document.createElementNS(svgNS,tag);
  for(const [k,v] of Object.entries(attrs))e.setAttribute(k,v);
  if(text!==undefined)e.textContent=text;
  parent.append(e);
}
const line=(el,x1,y1,x2,y2,stroke="#cbd5d0",w=1)=>svg(el,"line",{x1,y1,x2,y2,stroke,"stroke-width":w});
const label=(el,x,y,t,anchor="start")=>svg(el,"text",{x,y,"text-anchor":anchor},t);
function colour(value,low,high){
  const f=(value-low)/(high-low)*(cm.length-1), j=Math.min(cm.length-2,Math.floor(f));
  const ch=(i,k)=>parseInt(cm[i].slice(k,k+2),16);
  return "rgb("+[1,3,5].map(k=>Math.round(ch(j,k)*(1-f+j)+ch(j+1,k)*(f-j))).join(",")+")";
}
const upperH=10*Math.ceil(Math.max(1,...runs.map(r=>Math.max(...r.frames.map(f=>Math.max(...f.cells.map(c=>c[2]))))))/10);
const scales=[[10,35,"°C"],[0,100,"%"],[0,upperH,"kJ/kg"]];
const D=Math.max(...runs.map(r=>r.meta.depth_mm));
let pair,times,frames,playback=null;
function byTime(r){return new Map(r.frames.map(f=>[f.time_s,f]));}
function pause(){clearInterval(playback);playback=null;$("play").textContent="Play";}
function go(i){clock.value=i;draw();}
function setup(){
  pause();
  const old=times?.[+clock.value];
  pair=card.map(c=>runs[c.querySelector("select").selectedIndex]);
  const [a,b]=pair.map(byTime);
  times=Array.from(a.keys()).filter(t=>b.has(t));
  if(times.length<2)throw Error("Two common profile times required");
  frames=[a,b].map(m=>times.map(t=>m.get(t)));
  clock.max=times.length-1;
  $("duration").textContent="of "+times.at(-1)+" s · "+times.length+" samples";
  $("configs").replaceChildren();
  pair.forEach(({meta:m},i)=>{
    const c=card[i], slider=c.querySelector("input");
    slider.max=m.n-1;slider.value=0;slider.disabled=m.n===1;
    c.querySelector(".depth").textContent=m.depth_mm+" mm";
    c.querySelector(".params").textContent=m.mass_g+" g · Start "+m.initial_C+" °C · Plate "+m.plate_C+" °C · "+m.n+" cells · Δt "+m.dt_s+" s · h "+m.h_plate+" W/(m² K)";
    const info=document.createElement("p");
    info.textContent="AB"[i]+" · "+m.path+" · Plate "+m.plate_C+" °C, h "+m.h_plate+" W/(m² K) · Top "+m.top_C+" °C, h "+m.h_top+" W/(m² K) · k "+m.k_W_mK+" W/(m K)";
    $("configs").append(info);
  });
  go(old===undefined?Math.floor(times.length/2):nearest(old));
}
function nearest(t){return times.reduce((j,v,k)=>Math.abs(v-t)<Math.abs(times[j]-t)?k:j,0);}
function section(i){
  const c=card[i], s=c.querySelector("svg"), m=pair[i].meta, f=frames[i][+clock.value];
  const j=+c.querySelector("input").value, p=f.cells[j], k=field.selectedIndex;
  const [low,high,unit]=scales[k], H=118*m.depth_mm/D, dy=H/m.n, bottom=137;
  s.replaceChildren();
  s.setAttribute("aria-label",field.value+" by depth, selected cell "+j+" at "+span(p[k],unit));
  const group=document.createElementNS(svgNS,"g");
  group.setAttribute("shape-rendering","crispEdges");s.append(group);
  f.cells.forEach((v,r)=>svg(group,"rect",{x:48,y:bottom-(r+1)*dy,width:215,height:dy,fill:colour(v[k],low,high)}));
  line(s,48,bottom+3,263,bottom+3,"#596660",5);
  for(let d=0;d<=D;d+=D/3){
    const y=bottom-d/D*118;
    line(s,39,y,46,y,"#739087");label(s,34,y+4,+d.toFixed(1),"end");
  }
  label(s,34,159,"mm","end");
  label(s,155,159,"Plate","middle");
  line(s,264,bottom-H,279,bottom-H,"#70847d");
  label(s,286,bottom-H+4,"Top face  "+span(f.top_face_C,"°C"));
  line(s,264,bottom,279,bottom,"#70847d");
  label(s,286,bottom+4,"Base face  "+span(f.plate_face_C,"°C"));
  const py=bottom-(j+.5)*dy;
  svg(s,"rect",{x:48,y:bottom-(j+1)*dy,width:215,height:dy,fill:"none",stroke:"#fff","stroke-width":1.5});
  svg(s,"path",{d:"M 48 "+py+" l 10 -5 v 10 z",fill:colours[i],stroke:"white"});
  c.querySelector(".probe b").textContent=m.n===1?"Single cell":"Cell "+j+" / "+(m.n-1);
  c.querySelector(".z").textContent="z "+((j+.5)*m.depth_mm/m.n).toFixed(3)+" mm";
  c.querySelector(".reading").textContent=span(p[0],"°C")+" · "+span(p[1],"% solid fat")+" · "+span(p[2],"kJ/kg");
  c.querySelector(".stats").innerHTML=[["Mean",f.mean_C,"°C"],["Solid fat",f.solid_g,"g"],["Liquid fat",f.liquid_g,"g"]]
    .map(([name,n,u])=>"<div><dt>"+name+"</dt><dd>"+n.toFixed(3)+" <small>"+u+"</small></dd></div>").join("");
  c.querySelector(".budget").textContent="Heat in (J) · plate "+sign(f.plate_J)+" · top "+sign(f.top_J)
    +" | Sensible "+f.sensible_J.toFixed(2)+" · transition "+f.transition_J.toFixed(2)+" · residual "+f.residual_J.toExponential(2)+" J";
}
function trace(id,key,title){
  const s=$(id), val=frames.flatMap(group=>group.map(f=>f[key]));
  const low=Math.floor(Math.min(...val)),high=Math.max(low+1,Math.ceil(Math.max(...val)));
  const x=t=>42+420*(t-times[0])/(times.at(-1)-times[0]),y=v=>119-88*(v-low)/(high-low);
  s.replaceChildren();label(s,42,16,title);
  for(let j=0;j<=2;j++){
    const v=low+(high-low)*j/2;
    line(s,42,y(v),462,y(v));label(s,35,y(v)+4,v,"end");
  }
  for(let j=0;j<=4;j++){
    const t=times[0]+(times.at(-1)-times[0])*j/4;
    label(s,x(t),140,+t.toFixed(2)+" s","middle");
  }
  const now=+clock.value;
  line(s,x(times[now]),24,x(times[now]),122,"#879b93");
  frames.forEach((list,i)=>{
    const points=list.map(f=>x(f.time_s)+","+y(f[key])).join(" ");
    svg(s,"polyline",{points,fill:"none",stroke:colours[i],"stroke-width":2.4,"stroke-dasharray":i?"6 4":"none"});
    svg(s,"circle",{cx:x(times[now]),cy:y(list[now][key]),r:i?3:5,fill:colours[i],stroke:"white"});
  });
}
function draw(){
  const t=+clock.value;
  $("clock").textContent=times[t]+" s";clock.setAttribute("aria-valuetext",times[t]+" seconds");
  const [a,b]=frames.map(f=>f[t]);
  document.querySelector(".delta").textContent="B − A at "+times[t]+" s · Mean "+sign(b.mean_C-a.mean_C)+" K · Liquid fat "+sign(b.liquid_g-a.liquid_g)+" g";
  const [lo,hi,u]=scales[field.selectedIndex];
  $("lo").textContent=lo+" "+u;$("hi").textContent=hi+" "+u;
  section(0);section(1);trace("mean","mean_C","Mean temperature (°C)");trace("fat","liquid_g","Retained liquid fat (g)");
}
function position(s,e){return new DOMPoint(e.clientX,e.clientY).matrixTransform(s.getScreenCTM().inverse());}
["reference","thin"].forEach((key,i)=>{
  const c=$("card").content.firstElementChild.cloneNode(true),s=c.querySelector("svg"),pick=c.querySelector("select"),slider=c.querySelector("input");
  card.push(c);$("cards").append(c);c.querySelector(".badge").textContent="AB"[i];
  pick.setAttribute("aria-label","Case "+"AB"[i]);slider.setAttribute("aria-label","Cell in "+"AB"[i]);
  runs.forEach(r=>pick.add(new Option(r.id,r.id)));
  pick.selectedIndex=Math.min(i,runs.length-1);if(runs.some(r=>r.id===key))pick.value=key;
  pick.onchange=setup;slider.oninput=()=>section(i);
  s.onpointerdown=e=>{
    const p=position(s,e),m=pair[i].meta,j=Math.floor((137-p.y)*D*m.n/(118*m.depth_mm));
    if(p.x>=48&&p.x<=263&&j>=0&&j<m.n){slider.value=j;section(i);}
  };
});
document.querySelectorAll(".trace").forEach(s=>s.onpointerdown=e=>{
  pause();go(nearest(times[0]+(position(s,e).x-42)/420*(times.at(-1)-times[0])));
});
document.querySelector(".ramp").style.background="linear-gradient(90deg,"+cm.join(",")+")";
$("hashes").textContent="SHA-256\n"+Object.entries(hashes).map(([name,h])=>name+"  "+h).join("\n");
$("play").onclick=()=>{
  if(playback){pause();return;}
  if(+clock.value===times.length-1)go(0);
  $("play").textContent="Pause";
  playback=setInterval(()=>{go(+clock.value+1);if(+clock.value===times.length-1)pause();},250);
};
clock.oninput=()=>{pause();draw();};field.onchange=draw;
$("prev").onclick=()=>{pause();go(+clock.value-1);};
$("next").onclick=()=>{pause();go(+clock.value+1);};
setup();
</script></body></html>
"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("results", type=Path)
    parser.add_argument("html", type=Path)
    args = parser.parse_args()
    payload = json.dumps(load(args.results), separators=(",", ":"), allow_nan=False)
    payload = payload.replace("<", "\\u003c").replace(">", "\\u003e").replace("&", "\\u0026")
    with args.html.open("x", encoding="utf-8") as stream:
        stream.write(PAGE.replace("__PAYLOAD__", payload))


if __name__ == "__main__":
    main()
