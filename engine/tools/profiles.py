#!/usr/bin/env python3
"""Build an offline profile explorer from installed CLI observations.

Run ./gradlew :cli:installDist first. Then use python3 tools/profiles.py
[OUTPUT.html] [--json-dir DIRECTORY]. A supplied directory must hold one
JSON Lines file per example, named bread.jsonl, thin.jsonl, and so on.
"""
import argparse
import json
import math
import os
from pathlib import Path
import subprocess


ROOT = Path(__file__).resolve().parents[1]
EXAMPLES = ROOT / "examples" / "spatial"
RUNNER = ROOT / "cli/build/install/gastronomica/bin" / ("gastronomica.bat" if os.name == "nt" else "gastronomica")
# Presentation metadata only. The runner supplies every plotted value.
BEEF = {
    "sear": ("Sear", "Beef seared on both faces",
             "Turning changes the boundary conditions. Face A stays at the left of the profile, face B at the right."),
    "unturned": ("Unturned", "Beef heated without turning",
                 "Compare the two outer cells with Sear. Face A is at zero depth and face B at the far edge."),
    "slow": ("Slow", "Beef heated gently",
             "Follow the central cell and both outer layers. Compare with Sear at the same elapsed time where available."),
    "prolonged": ("Prolonged", "Beef under prolonged heating",
                  "Inspect the final profile alongside Sear. The two outside cells follow their original material faces."),
    "joint": ("Joint", "Slow heating of a cylindrical beef joint",
              "The curved outer surface exchanges heat and water. The model ignores both ends of the cylinder."),
}
SCENARIOS = {
    **BEEF,
    "bread": ("Bread", "Proofed dough in a hot oven",
              "The clock starts after proofing. Both broad faces exchange heat and water with the oven."),
    "thin": ("Thin", "Thin potato slab",
             "Both faces contact the same warm surface. Compare with Thick at the same elapsed time."),
    "thick": ("Thick", "Thick potato slab",
              "The thicker slab has the same density, contact area and cell spacing as Thin."),
    "one-sided": ("One-sided", "Potato heated from one face",
                  "Heat enters at the low coordinate. The high face is insulated throughout."),
    "insulated": ("Insulated", "Heat redistributing in a potato slab",
                  "Heating stops at 5 min. Both faces are then insulated. Compare with One-sided."),
    "sphere": ("Sphere", "Spherical potato in a water bath",
               "The radius runs from the centre to the outside. Concentric cells have unequal volumes."),
    "drying": ("Drying", "Carrot slice in warm air",
               "Both faces exchange water and heat. Local structural and chemical transformations are switched off."),
}


def read_scenario(name, directory):
    if directory is None:
        if not RUNNER.is_file():
            raise SystemExit("Run ./gradlew :cli:installDist or supply --json-dir.")
        raw = subprocess.check_output([str(RUNNER), "--json", str(EXAMPLES / (name + ".gastro"))],
                                      cwd=ROOT, encoding="utf-8")
    else:
        raw = (directory / (name + ".jsonl")).read_text(encoding="utf-8")
    snapshots = []
    geometry, transport, centers = None, None, None
    for line in raw.splitlines():
        if not line.strip():
            continue
        record = json.loads(line)
        if "geometry" not in record:
            continue  # A bulk reading before projection does not have a spatial coordinate.
        cells = record["cells"]
        coords = [c["centerM"] * 1000 for c in cells]
        if not snapshots:
            geometry, transport, centers = record["geometry"], record["transport"], coords
            if (len(coords) != geometry["cells"] or len(coords) < 2
                    or any(a >= b for a, b in zip(coords, coords[1:]))):
                raise ValueError(f"{name} has an invalid spatial grid")
        if (geometry, transport, centers) != (record["geometry"], record["transport"], coords):
            raise ValueError(f"{name} changed its grid or material parameters between samples")
        foods = [c["food"] for c in cells]
        snap = {
            "s": record["seconds"],
            "label": record["label"],
            "temp": [o["temperatureC"] for o in foods],
            "water": [100 * o["moisture"] for o in foods],
            "brown": [o["sensory"]["browning"] for o in foods],
            "denatured": [100 * o["texture"]["denatured"] for o in foods],
            "coagulated": [100 * o["texture"]["coagulated"] for o in foods],
            "mass": record["massKg"], "waterKg": record["waterKg"],
            "balance": record["balance"], "low": record["low"], "high": record["high"],
        }
        if (any(not math.isfinite(v) for key in ("temp", "water", "brown") for v in snap[key])
                or (snapshots and snap["s"] <= snapshots[-1]["s"])):
            raise ValueError(f"{name} has invalid values or inspection times")
        snapshots.append(snap)
    if len(snapshots) < 2 or snapshots[0]["s"] != 0:
        raise ValueError(f"{name} requires a spatial reading at zero and a later inspection")
    script = (EXAMPLES / (name + ".gastro")).read_text(encoding="utf-8")
    beef = any(line.split()[:2] == ["add", "beef"] for line in script.splitlines())
    default = name.replace("-", " ").replace("_", " ").title()
    title = "Beef · " + default if beef else default
    note = "Compare the outer and inner cells at each recorded time."
    if geometry["kind"] == "CYLINDER":
        note = "Radial transport through the curved outer surface. The model omits the end caps."
    label, title, note = SCENARIOS.get(name, (default, title, note))
    return dict(label=label, title=title, note=note, beef=beef, geometry=geometry, transport=transport,
                x=centers, rows=snapshots)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, nargs="?", default=ROOT / "build/profiles.html")
    parser.add_argument("--json-dir", type=Path, help="Read existing per-example JSONL files")
    args = parser.parse_args()
    files = {p.stem for p in EXAMPLES.glob("*.gastro")}
    keys = [name for name in SCENARIOS if name in files] + sorted(files.difference(SCENARIOS))
    if not keys:
        raise SystemExit("No spatial scenarios found.")
    data = {name: read_scenario(name, args.json_dir) for name in keys}
    payload = json.dumps(data, allow_nan=False, separators=(",", ":")).replace("<", "\\u003c")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(HTML.replace("__DATA__", payload), encoding="utf-8")
    print(f"{args.output} · {len(data)} scenarios · {sum(len(d['rows']) for d in data.values())} profiles")


HTML = r"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Gastronomica · Heat and moisture profiles</title>
<style>
:root {
  --ink:#1d3636; --muted:#4f6866; --subtle:#e0e7e3; --bg:#f4f5ef; --focus:#bc4c21;
  --hot:#b84423; --cool:#05746c; --far:#7257a2; --paper:#fffefa; --line:#d1dcd6;
  font:16px/1.45 system-ui,-apple-system,sans-serif;color:var(--ink);background:var(--bg);
}
*{box-sizing:border-box}
body{margin:0 auto;max-width:1260px;padding:22px 34px 38px;font-variant-numeric:tabular-nums}
header,.bar,.spread,.controls,.legend,nav,.axislabel{display:flex;align-items:center;flex-wrap:wrap}
header,.bar,.spread,.axislabel{justify-content:space-between;gap:12px}
header{padding:0 0 15px;border-bottom:1px solid var(--line)}
.brand,.tag{font-weight:bold;letter-spacing:1.6px;text-transform:uppercase;font-size:.73rem}
.brand{display:flex;align-items:center;gap:10px;letter-spacing:2px}
h1,h2,p{margin:0}h1{font:normal clamp(2rem,4vw,3.35rem)/1.1 Georgia,serif;letter-spacing:-.032em;margin:20px 0 9px}
h2{font-size:1.12rem;line-height:1.3}
p,.tag,.tip{color:var(--muted)}
button,input{font:inherit;cursor:pointer;accent-color:var(--cool)}
button{color:inherit;background:transparent;border:1px solid var(--line);padding:7px 13px;border-radius:7px;font-weight:580;font-size:.89rem;white-space:nowrap}
button:hover{border-color:var(--cool);background:#ecf6ef}
button:focus-visible,input:focus-visible,summary:focus-visible{outline:3px solid var(--focus);outline-offset:3px}
button[aria-pressed=true]{background:var(--ink);border-color:var(--ink);color:#fff}
nav{gap:7px;margin:22px 0 16px}
#save{font-size:.81rem;border-color:#95aca4}
.summary{padding:20px 22px;border:1px solid var(--line);border-radius:13px 13px 0 0;background:#e9efea}
.summary p{font-size:.9rem;margin:5px 0 12px}
#geometry{font-size:.83rem;font-weight:600}
.controls{gap:6px}
.controls button{background:var(--paper);border-color:#bdcfc7;font-size:.87rem;padding:5px 12px}
.controls button[aria-pressed=true]{background:var(--cool);border-color:var(--cool)}
.controls .tag{margin-right:6px}
.probe{display:grid;grid-template-columns:1.55fr 1fr 1fr 1fr;align-items:center;gap:20px;padding:16px 22px 18px;background:var(--paper);border:1px solid var(--line);border-top:0;border-radius:0 0 13px 13px}
.probe strong{display:block;font-size:clamp(1.2rem,2vw,1.65rem);letter-spacing:-.03em;font-weight:580;line-height:1.3}
.probe label,.probe .measure{font-size:.81rem;color:var(--muted);display:block}
#where{font-weight:650;color:var(--ink);font-size:.92rem}
#probe{display:block;margin:6px 0;width:100%}
.axislabel{font-size:.71rem;color:var(--muted)}
.charts{display:grid;grid-template-columns:1fr 1fr;gap:14px;margin-top:16px}
.chart{background:var(--paper);border-radius:12px;border:1px solid var(--line);padding:15px 17px;min-width:0}
.chart h2{font-size:1rem}
.chart .unit{font-size:.8rem;color:var(--muted)}
.chart svg{display:block;width:100%;height:auto;overflow:visible;cursor:crosshair;touch-action:pan-y}
.chart text{font-size:12px;fill:var(--muted)}
.chart .axis{font-size:12.5px;fill:var(--ink);font-weight:500}
.legend{gap:7px 14px;font-size:.78rem;color:#304749;margin:9px 0 2px;min-height:20px}
.legend span{display:inline-flex;align-items:center;gap:6px}
i{width:17px;height:3px;display:inline-block;border-radius:5px}
.tip{font-size:.84rem;margin:14px 0 0}
details,footer{margin-top:18px;line-height:1.55;font-size:.88rem}
summary{cursor:pointer;color:var(--ink);font-weight:630;padding:6px 0}
details p,footer p{margin:6px 0}
.scroller{overflow:auto;max-height:340px}
table{border-collapse:collapse;width:100%;text-align:right;background:var(--paper);font-size:.84rem}
th,td{border-bottom:1px solid var(--line);padding:8px 13px;white-space:nowrap}
th{position:sticky;top:0;background:#e2ebe5}
tr.chosen{background:#fbe9cf}
footer{border-top:1px solid var(--line);padding-top:12px;color:var(--muted)}
@media(max-width:820px){
  body{padding:15px}.charts{grid-template-columns:1fr}.probe{grid-template-columns:repeat(3,1fr);gap:12px}
  .picker{grid-column:1/-1}.summary,.probe,.chart{padding:14px}.probe .measure{font-size:.74rem}
  .chart text,.chart .axis{font-size:14px}.probe strong{font-size:1.2rem}
}
@media(max-width:430px){
  .chart{padding:12px}.chart text,.chart .axis{font-size:16px}.legend{font-size:.73rem}
  .controls button,nav button{padding:6px 9px}.tag{font-size:.66rem}.probe strong{font-size:1.06rem}
  .probe .measure{min-height:34px}.probe{gap:8px}.probe .measure{display:flex;align-items:end}
  .brand{letter-spacing:1.5px}
}
@media print{
  body{padding:0}.chart{break-inside:avoid}.charts{grid-template-columns:1fr 1fr}
  nav,button:not([aria-pressed=true]),.tip,#probe,details{display:none}
  *{print-color-adjust:exact}
}
</style>
</head>
<body>
<header>
  <div class="brand"><svg aria-hidden="true" width="30" height="30" viewBox="0 0 30 30">
    <circle cx="15" cy="15" r="14" fill="#184945"/><path d="M4 15h5l3-6 6 12 3-6h5" stroke="#d3eacf" stroke-width="2" fill="none" stroke-linejoin="round"/>
  </svg>Gastronomica</div>
  <button id="save">Download CSV ↓</button>
</header>
<main>
  <h1>Heat and moisture profiles</h1>
  <p>Explore simulated changes across a food and through time. Each point comes from an exported cell reading.</p>
  <nav id="cases" aria-label="Preparation"></nav>
  <section class="summary">
    <div class="spread"><h2 id="scenario"></h2><span id="geometry"></span></div>
    <p id="description"></p>
    <div id="times" class="controls" role="group" aria-label="Observation time"></div>
  </section>
  <section class="probe" aria-label="Cell reading">
    <div class="picker">
      <label for="probe">Inspect a cell · <span id="where"></span></label>
      <input type="range" min="0" step="1" id="probe">
      <div class="axislabel"><span id="origin"></span><span id="end"></span></div>
    </div>
    <div><span class="measure">Temperature</span><strong id="temp"></strong></div>
    <div><span class="measure">Water · wet basis</span><strong id="water"></strong></div>
    <div><span class="measure">Browning · 0–1</span><strong id="brown"></strong></div>
  </section>
  <div class="spread">
    <p class="tip" id="meat">Protein at this cell · <b id="denatured"></b> denatured · <b id="coagulated"></b> coagulated</p>
    <b id="phase" class="tip"></b>
  </div>
  <p class="tip">Select a position on a depth plot or a time on a history plot. The slider and time buttons provide keyboard control.</p>
  <section id="charts" class="charts" aria-label="Cell profiles and time histories"></section>
  <details open><summary>Conditions and material balance</summary><div id="conditions"></div></details>
  <details><summary id="values"></summary><div class="scroller"><table>
    <thead><tr><th>Position (mm)</th><th>Temperature (°C)</th><th>Water (% wet basis)</th><th>Browning (0–1)</th><th>Denatured (%)</th><th>Coagulated (%)</th></tr></thead>
    <tbody id="rows"></tbody>
  </table></div></details>
</main>
<footer>
  <p><b>Reading the plots.</b> Points represent cell averages at cell centres. The outside cells sit half a cell inside each boundary. A slab uses its full thickness. Radial profiles run from the axis or centre to the outer edge. Lines connect simulated readings for visual reference. The grey curves show other recorded times. Each plot keeps the same vertical scale as time changes within a scenario.</p>
  <p><b>Material coordinates.</b> For beef slabs, face A is at zero depth and B at full thickness. Turning switches the surroundings without reversing the order of cells. The central trace uses the lower of the two middle cells for an even slab grid. Boundary settings are those at inspection, so an initial reading can precede the start of heating.</p>
  <p><b>Model limits.</b> Fixed dimensions omit expansion and shrinkage. A fully dry cell has exhausted its modelled water pool. The model does not distinguish bound water in the remaining matrix. Browning is a reaction index, without colour calibration. Protein fractions describe generic unfolding and aggregation. The model does not resolve individual muscle proteins or liquid expelled during contraction. These experiments cannot indicate doneness, microbial risk or safe consumption.</p>
  <p id="source"></p>
</footer>
<noscript>This offline explorer requires JavaScript to draw the embedded simulation results.</noscript>
<script type="application/json" id="model">__DATA__</script>
<script>
"use strict";
const $ = id => document.getElementById(id);
const data = JSON.parse($("model").textContent);
const baseMetrics = [
  {key:"temp", label:"Temperature", unit:"°C", digits:1, suffix:" °C"},
  {key:"water", label:"Water", unit:"% wet basis", digits:1, suffix:"%"},
  {key:"brown", label:"Browning", unit:"index 0–1", digits:3, suffix:""}
];
const proteinMetrics = [
  {key:"denatured", label:"Denaturation", unit:"% of protein", digits:1, suffix:"%"},
  {key:"coagulated", label:"Coagulation", unit:"% of protein", digits:1, suffix:"%"}
];
const colors={ink:"#1d3636", low:"#b84423", core:"#05746c", high:"#7257a2", other:"#ccd7d2"};
let name, run, time, probe, radius, extent, locations, metrics, divisor, timeUnit;
const W=532, H=193, left=54, right=510, topY=15, bottom=146;
const f=(n,k=1)=>String(+n.toFixed(k));
const timeLabel=r=>f(r.s/divisor,3)+" "+timeUnit;
const display=(v,m)=>m.key==="brown" && v>0 && v<.001?v.toExponential(2):v.toFixed(m.digits)+m.suffix;
const key=(color,label)=>`<span><i style="background:${color}"></i>${label}</span>`;
const svgLine=(x,y,u,v,stroke,width=1,pattern="")=>
  `<line x1="${x}" y1="${y}" x2="${u}" y2="${v}" stroke="${stroke}" stroke-width="${width}" stroke-dasharray="${pattern}"/>`;
const text=(x,y,label,anchor="middle",css="")=>
  `<text x="${x}" y="${y}" text-anchor="${anchor}" class="${css}">${label}</text>`;
function button(label,active,fn){
  const b=document.createElement("button");
  b.textContent=label;
  b.setAttribute("aria-pressed",active);
  b.addEventListener("click",fn);
  return b;
}
function choose(id){
  const oldTime=run && run.rows[time].s;
  name=id; run=data[id]; radius=run.geometry.kind!=="SLAB";
  extent=run.geometry.lengthM*1000;
  metrics=run.beef?baseMetrics.concat(proteinMetrics):baseMetrics;
  divisor=run.rows.every(r=>r.s%60===0)?60:1;
  timeUnit=divisor===60?"min":"s";
  const matching=run.rows.findIndex(row=>row.s===oldTime);
  const firstRest=run.rows.findIndex(row=>row.label.includes("min rest"));
  time=matching>=0?matching:(firstRest>0?firstRest-1:run.rows.length-1);
  const last=run.x.length-1;
  const core=radius?0:Math.floor(last/2);
  probe=radius || run.beef?last:0;
  const symmetric=!radius && run.rows.every(row=>metrics.every(m=>
    row[m.key].every((v,i)=>Math.abs(v-row[m.key][last-i])<1e-7)));
  locations=radius?[["low",last,"Outside"],["core",0,"Centre"]]:
    run.beef?[["low",0,"Face A"],["core",core,"Middle"],["high",last,"Face B"]]:
    symmetric?[["low",0,"Both outside cells"],["core",core,"Central cell"]]:
    [["low",0,"Low side"],["core",core,"Middle"],["high",last,"High side"]];
  $("cases").querySelectorAll("button").forEach((b,i)=>b.setAttribute("aria-pressed",Object.keys(data)[i]===id));
  $("scenario").textContent=run.title;
  $("description").textContent=run.note;
  $("geometry").textContent=run.geometry.kind.toLowerCase()+" · "+f(extent,3)+" mm "+(radius?"radius":"thickness")+" · "+run.x.length+" cells";
  $("origin").textContent=radius?"Centre":run.beef?"Face A":"Low face";
  $("end").textContent=radius?"Outside":run.beef?"Face B":"High face";
  $("probe").max=last;
  $("times").innerHTML='<span class="tag">Elapsed</span>';
  run.rows.forEach((row,i)=>$("times").append(button(timeLabel(row),i===time,()=>{time=i;render()})));
  $("source").textContent=`Simulation source · examples/spatial/${name}.gastro · ${run.rows.length} observations. The CSV contains all recorded times for this scenario.`;
  render();
}

function ySteps(m){
  const peak=Math.max(...run.rows.flatMap(row=>row[m.key]));
  if(m.key==="brown"){
    if(peak===0)return .25;
    return [.000125,.00025,.0005,.001,.002,.0025,.005,.01,.025,.05,.1,.15,.2,.25].find(v=>4*v>=peak)||.25;
  }
  if(m.key==="denatured" || m.key==="coagulated")return 25;
  const choices=[1,2,5,10,12.5,15,20,25,30,40,50,60,80,100];
  return choices.find(t=>t*4>=peak-1e-8)||Math.ceil(peak/4);
}
function chart(m,history){
  const keyName=m.key, t=run.rows[time], yStep=ySteps(m);
  const scale=m.key==="brown" && yStep<.01?1000:1;
  const unit=scale===1?m.unit:"index × 10⁻³";
  const limit=history?run.rows.at(-1).s/divisor:extent;
  const x=val=>left+(right-left)*val/limit;
  const y=val=>bottom-(bottom-topY)*val/(4*yStep);
  const title=m.label+" "+(history?"over time":radius?"by radius":"by depth");
  const xtitle=history?"Elapsed time ("+timeUnit+")":radius?"Radius from centre (mm)":
    run.beef?"Depth from face A (mm)":"Depth from low face (mm)";
  let svg="",legend="";
  for(let i=0;i<=4;i++){
    const v=i*yStep;
    svg+=svgLine(left,y(v),right,y(v),i===0?"#829892":"#dae3df");
    svg+=text(left-9,y(v)+4,f(scale*v,3),"end");
  }
  const n=history && limit%3===0 ? 3 :4;
  for(let i=0;i<=n;i++){
    const v=i*limit/n;
    svg+=text(x(v),bottom+19,f(v,2));
  }
  svg+=text((right+left)/2,H-4,xtitle,"middle","axis");
  const cursor=x(history?t.s/divisor:run.x[probe]);
  function trace(xs,ys,color,width,points){
    const pts=ys.map((v,i)=>[x(xs[i]),y(v)]);
    const coords=pts.map(p=>p.map(c=>c.toFixed(2)).join(",")).join(" ");
    svg+=`<polyline points="${coords}" fill="none" stroke="${color}" stroke-linejoin="round" stroke-width="${width}"/>`;
    if(points)pts.forEach(([u,v],i)=>{
      const selected=history?time===i:probe===i;
      const info=f(xs[i],3)+(history?" "+timeUnit:" mm")+" · "+display(ys[i],m);
      svg+=`<circle cx="${u}" cy="${v}" r="${selected?5.3:history?3.6:2.1}" fill="${color}" stroke="${selected||history?'#fffefa':color}" stroke-width="${selected?1.8:1}"><title>${info}</title></circle>`;
    });
  }
  if(history){
    svg+=svgLine(cursor,topY,cursor,bottom,"#778e87",1.4,"4 3");
    const plotted=[];
    for(const [color,index,label] of locations){
      const series=run.rows.map(row=>row[keyName][index]);
      const same=plotted.find(line=>line.ys.every((v,i)=>Math.abs(v-series[i])<1e-9));
      if(same) same.label+=" + "+label.toLowerCase();
      else plotted.push({color:colors[color],ys:series,label});
    }
    for(const line of plotted){
      legend+=key(line.color,line.label);
      trace(run.rows.map(row=>row.s/divisor),line.ys,line.color,2.6,true);
    }
  } else {
    run.rows.forEach((row,i)=>{if(i!==time)trace(run.x,row[keyName],colors.other,1.3,false)});
    svg+=svgLine(cursor,topY,cursor,bottom,"#778e87",1.4,"4 3");
    trace(run.x,t[keyName],colors.ink,2.3,true);
    legend=key(colors.ink,timeLabel(t))+key(colors.other,"Other times");
  }
  const el=document.createElement("article");
  el.className="chart";
  el.innerHTML=`<div class="spread"><h2>${title}</h2><span class="unit">${unit}</span></div>
    <div class="legend">${legend}</div>
    <svg viewBox="0 0 ${W} ${H}" role="img" aria-label="${title}, ${unit}. Values in the table below.">${svg}</svg>`;
  const drawing=el.querySelector("svg");
  drawing.addEventListener("click",e=>{
    const rect=drawing.getBoundingClientRect();
    const target=((e.clientX-rect.left)/rect.width*W-left)*limit/(right-left);
    const xs=history?run.rows.map(row=>row.s/divisor):run.x;
    const i=xs.reduce((best,v,j)=>Math.abs(v-target)<Math.abs(xs[best]-target)?j:best,0);
    if(history) time=i; else probe=i;
    render();
  });
  return el;
}

function boundary(b){
  if(!b.convectionWPerM2K && !b.emissivity && !b.transferMPerS && !b.fluxWPerM2)return "Insulated";
  const parts=[b.airC+" °C",b.convectionWPerM2K+" W/(m² K)"];
  if(b.emissivity)parts.push("radiant enclosure "+b.radiantC+" °C at emissivity "+b.emissivity);
  if(b.transferMPerS)parts.push("mass transfer "+b.transferMPerS+" m/s", "vapour "+b.vaporPa+" Pa");
  else parts.push("impermeable");
  if(b.fluxWPerM2)parts.push("heat flux "+b.fluxWPerM2+" W/m²");
  return parts.join(" · ");
}
function conditions(t){
  const b=t.balance, low=boundary(t.low), high=boundary(t.high);
  const label=radius?`<p><b>Outside</b> · ${high}</p>`:low===high?`<p><b>Both faces</b> · ${low}</p>`:
    `<p><b>Low face</b> · ${low}</p><p><b>High face</b> · ${high}</p>`;
  const lost=b.lowEvaporationKg+b.highEvaporationKg+b.boilingKg;
  const g=kg=>(kg*1000).toFixed(2)+" g";
  $("conditions").innerHTML=label.replace("Low face",run.beef?"Face A":"Low face")
    .replace("High face",run.beef?"Face B":"High face")+
    `<p>At ${timeLabel(t)} the sample weighs ${g(t.mass)}, including ${g(t.waterKg)} of water. It has lost ${g(lost)} of water and ${g(b.ventedCo2Kg)} of CO₂ since projection.</p>
    <p>Net boundary heat ${((b.lowHeatJ+b.highHeatJ)/1000).toFixed(2)} kJ · Vapour enthalpy ${(b.vaporJ/1000).toFixed(2)} kJ · Balance residuals ${b.residualKg.toExponential(1)} kg and ${b.residualJ.toExponential(1)} J.</p>`;
}
function render(){
  const t=run.rows[time];
  $("times").querySelectorAll("button").forEach((b,i)=>b.setAttribute("aria-pressed",i===time));
  $("probe").value=probe;
  $("where").textContent=f(run.x[probe],4)+" mm"+(radius?" from centre":"");
  $("probe").setAttribute("aria-valuetext",$("where").textContent);
  const charts=[];
  for(const m of metrics){
    $(m.key).textContent=display(t[m.key][probe],m);
    charts.push(chart(m,false),chart(m,true));
  }
  $("charts").replaceChildren(...charts);
  conditions(t);
  $("values").textContent="Cell readings at "+timeLabel(t);
  $("meat").hidden=!run.beef;
  const phase=t.label==="final"?"Final inspection":t.label;
  const contact=t.low.convectionWPerM2K>0 && t.low.transferMPerS===0?"A":
    t.high.convectionWPerM2K>0 && t.high.transferMPerS===0?"B":null;
  $("phase").textContent=run.beef && !radius && contact?
    "Face "+contact+" in contact at "+(contact==="A"?t.low:t.high).airC+" °C":phase;
  $("rows").innerHTML=run.x.map((d,i)=>`<tr class="${probe===i?'chosen':''}"><td>${f(d,4)}</td><td>${t.temp[i].toFixed(2)}</td><td>${t.water[i].toFixed(2)}</td><td>${t.brown[i].toFixed(4)}</td><td>${t.denatured[i].toFixed(2)}</td><td>${t.coagulated[i].toFixed(2)}</td></tr>`).join("");
}
$("save").addEventListener("click",()=>{
  const lines=["seconds,position_mm,temperature_C,water_pct_wet_basis,browning_index,denatured_pct_protein,coagulated_pct_protein"];
  for(const row of run.rows)run.x.forEach((x,i)=>lines.push([row.s,x,row.temp[i],row.water[i],row.brown[i],row.denatured[i],row.coagulated[i]].join(",")));
  const a=document.createElement("a");
  a.href=URL.createObjectURL(new Blob([lines.join("\r\n")+"\r\n"],{type:"text/csv;charset=utf-8"}));
  a.download="gastronomica-"+name+".csv";
  a.click();
  setTimeout(()=>URL.revokeObjectURL(a.href),5000);
});
$("probe").addEventListener("input",e=>{probe=Number(e.target.value);render()});
for(const [id,s] of Object.entries(data))$("cases").append(button(s.label,false,()=>choose(id)));
choose(data.sear?"sear":Object.keys(data)[0]);
</script>
</body>
</html>"""


if __name__ == "__main__":
    main()
