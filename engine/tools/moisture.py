#!/usr/bin/env python3
"""Build an offline explorer of porous transport observations.

Run ./gradlew :cli:installDist then python3 tools/moisture.py [OUTPUT.html].
Alternatively add --json-dir DIRECTORY to read one CLI --json .jsonl file
per scenario. Only the standard library is used. No web server is needed.
"""
import argparse
import json
import math
import os
from pathlib import Path
import subprocess


ROOT = Path(__file__).resolve().parents[1]
EXAMPLES = ROOT / "examples/moisture"
RUNNER = ROOT / "cli/build/install/gastronomica/bin" / ("gastronomica.bat" if os.name == "nt" else "gastronomica")
BALANCE = ("evaporatedKg", "condensedKg", "internalVaporKg", "internalLiquidKg", "dripKg",
           "steamKg", "ventedCo2Kg", "residualKg", "residualJ")
CELL = ("centerM", "volumeM3", "conductivityWPerMK", "activity", "pressurePa",
        "associatedKg", "mobileKg", "excessKg", "vaporDiffusivityM2PerS",
        "liquidDiffusivityM2PerS", "porosity", "peakC")


def numbers(record, keys):
    for key in keys:
        value = record[key]
        if type(value) not in (float, int) or not math.isfinite(value):
            raise ValueError(f"Expected a finite number for {key}")


def sample(cell):
    """Keep only plotted/exported values. Derive wet fractions using the current cell mass."""
    numbers(cell, CELL)
    food = cell["food"]
    texture, sensory = food["texture"], food["sensory"]
    numbers(food, ("temperatureC", "moisture", "massKg", "heatCapacityJPerK"))
    numbers(texture, ("gelatinized", "denatured", "coagulated"))
    numbers(sensory, ("browning", "degradation"))
    mass = food["massKg"]
    if mass <= 0 or cell["volumeM3"] <= 0:
        raise ValueError("Expected positive mass and volume for each cell")
    if not math.isclose(cell["associatedKg"] + cell["mobileKg"], mass * food["moisture"],
                        rel_tol=1e-8, abs_tol=1e-14):
        raise ValueError("Inconsistent water partition")
    return {
        "temperature": food["temperatureC"], "peak": cell["peakC"], "water": food["moisture"] * 100,
        "associated": 100 * cell["associatedKg"] / mass, "mobile": 100 * cell["mobileKg"] / mass,
        "heldG": 1000 * cell["associatedKg"], "mobileG": 1000 * cell["mobileKg"],
        "excess": 100 * cell["excessKg"] / mass, "activity": cell["activity"],
        "pressure": cell["pressurePa"] / 1000, "gel": texture["gelatinized"],
        "denatured": texture["denatured"], "coagulated": texture["coagulated"],
        "brown": sensory["browning"], "damage": sensory["degradation"],
        "conductivity": cell["conductivityWPerMK"], "diffusivity": cell["vaporDiffusivityM2PerS"],
        "liquidD": cell["liquidDiffusivityM2PerS"], "porosity": cell["porosity"],
        "density": mass / cell["volumeM3"], "capacity": food["heatCapacityJPerK"] / mass,
        "cellMass": 1000 * mass,
    }


def read_scenario(path):
    if path.suffix == ".jsonl":
        raw = path.read_text(encoding="utf-8")
    else:
        if not RUNNER.is_file():
            raise SystemExit("Run ./gradlew :cli:installDist first or supply --json-dir.")
        raw = subprocess.check_output([str(RUNNER), "--json", str(path)], cwd=ROOT, encoding="utf-8")
    rows = []
    for line_no, line in enumerate(raw.splitlines(), 1):
        if not line.strip():
            continue
        try:
            p = json.loads(line)
            if "geometry" not in p:  # Bulk inspections can precede projection onto the grid.
                continue
            cells = p["cells"]
            if not cells or "associatedKg" not in cells[0]:
                raise ValueError("Expected porous grid observations. Use profiles.py for 0.3 spatial data.")
            numbers(p, ("seconds", "massKg", "waterKg", "meanC"))
            numbers(p["balance"], BALANCE)
            samples = [sample(c) for c in cells]
            current = [c["centerM"] * 1000 for c in cells]
            if not rows:
                geometry, x = p["geometry"], current
                numbers(geometry, ("cells", "lengthM"))
                if (geometry["kind"] not in ("SLAB", "CYLINDER", "SPHERE")
                        or len(x) != geometry["cells"] or len(x) < 2
                        or not 0 <= x[0] < x[-1] <= geometry["lengthM"] * 1000
                        or any(a >= b for a, b in zip(x, x[1:]))):
                    raise ValueError("Invalid geometry or cell centres")
                materials = [c["material"] for c in cells]
            if x != current or geometry != p["geometry"] or materials != [c["material"] for c in cells]:
                raise ValueError("Grid or material definition changed across inspections")
            if p["seconds"] < 0 or (rows and rows[-1]["seconds"] > p["seconds"]):
                raise ValueError("Invalid or decreasing inspection time")
            row = {k: p.get(k) for k in ("seconds", "label", "massKg", "waterKg", "meanC",
                                         "low", "high", "drainLow", "drainHigh", "balance")}
            # Columns allow inexpensive profiles and avoid repeating key names for every cell.
            row["v"] = {k: [s[k] for s in samples] for k in samples[0]}
            rows.append(row)
        except (KeyError, TypeError, ValueError) as exc:
            raise ValueError(f"{path.name}, line {line_no} — {exc}") from exc
    if not rows:
        raise ValueError(f"{path.name} has no spatial observations")
    return dict(name=path.stem, geometry=geometry, x=x, materials=materials, rows=rows)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, nargs="?", default=ROOT / "build/moisture.html")
    parser.add_argument("--json-dir", type=Path, help="Use existing .jsonl observations instead of the CLI")
    args = parser.parse_args()
    paths = sorted(args.json_dir.glob("*.jsonl") if args.json_dir else EXAMPLES.glob("*.gastro"))
    if not paths:
        raise SystemExit(f"No inputs found in {args.json_dir or EXAMPLES}.")
    if args.output.resolve() in (p.resolve() for p in paths):
        raise SystemExit("Output would overwrite a scenario.")
    try:
        data = [read_scenario(path) for path in paths]
        encoded = json.dumps(data, allow_nan=False, separators=(",", ":")).replace("<", "\\u003c")
    except (ValueError, OSError, subprocess.CalledProcessError) as exc:
        raise SystemExit(str(exc)) from exc
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(HTML.replace("__DATA__", encoded), encoding="utf-8")
    print(f"{args.output} · {len(data)} scenarios · {sum(len(r['rows']) for r in data)} profiles")


HTML = r"""<!doctype html>
<html lang="en"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Gastronomica · Water in motion</title>
<style>
:root{--bg:#f4f5ef;--paper:#fffefa;--ink:#193936;--muted:#506962;--line:#d0dcd4;--green:#00695d;
 --rust:#b74722;--blue:#286897;--purple:#76539b;--gold:#ab6816;
 font:16px/1.45 system-ui,-apple-system,sans-serif;color:var(--ink);background:var(--bg)}
*{box-sizing:border-box}
body{max-width:1260px;margin:auto;padding:20px 32px;font-variant-numeric:tabular-nums}
header,.bar,nav,.pair,.tag,.legend,.ledger{display:flex;align-items:center;flex-wrap:wrap;gap:8px}
header,.bar,.pair{justify-content:space-between}
header{padding-bottom:15px;border-bottom:1px solid var(--line)}
.tag{font-weight:700;text-transform:uppercase;letter-spacing:.15em;font-size:.74rem}
h1{font:normal clamp(2.2rem,4vw,3.2rem)/1.08 Georgia,serif;letter-spacing:-.035em;margin:23px 0 8px}
h2,h3,p{margin:0}h2{font-size:1.14rem}h3{font-size:1rem}
p,small,.unit,.pair,footer,.legend{color:var(--muted)}
small,.unit,.pair,.legend{font-size:.81rem}
button,input{font:inherit;cursor:pointer;accent-color:var(--green)}
button{border:1px solid #baccc3;background:var(--paper);color:var(--ink);font-size:.88rem;font-weight:580;border-radius:8px;padding:7px 12px}
button:hover{border-color:var(--green)}button[aria-pressed=true]{background:var(--ink);color:white;border-color:var(--ink)}
button:focus-visible,input:focus-visible,summary:focus-visible{outline:3px solid var(--rust);outline-offset:3px}
nav{margin:19px 0 14px}
.panel,article,details{background:var(--paper);border:1px solid var(--line);border-radius:12px}
.head{background:#e7eee8;padding:13px 20px;border-radius:12px 12px 0 0}
.selectors,.plots,.totals,.settings{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px}
.selectors{gap:28px;padding:14px 20px 6px}
label{display:block;font-size:.87rem;font-weight:550}
label b{color:var(--green);float:right}input{width:100%;margin:10px 0 0}
.totals{grid-template-columns:1fr 1fr 1fr 1fr;gap:10px;padding:9px 20px 14px}
.totals b{display:block;font-size:clamp(1.2rem,2vw,1.56rem);font-weight:590;letter-spacing:-.025em}
.totals small{display:block}
#views{margin-bottom:8px}#views button[aria-pressed=true]{background:var(--green);border-color:var(--green)}
#note,#hint,.settings p{font-size:.86rem}
#note{margin-bottom:12px}
article,details{min-width:0;padding:14px 16px}
.legend{gap:5px 15px;min-height:20px;margin:8px 0 4px}
.legend span{display:inline-flex;align-items:center;gap:6px}
.legend i{width:15px;height:3px;border-radius:5px}
article svg{display:block;width:100%;cursor:crosshair;overflow:visible}
article text{font-size:12px;fill:var(--muted)}
#hint{margin:12px 0}
details{margin:12px 0;font-size:.89rem}
summary{cursor:pointer;font-weight:640}
.ledger{align-items:stretch;margin:12px 0;gap:8px}
.ledger div{flex:1 1 125px;background:#edf2ee;border-radius:6px;padding:9px}
.ledger b{display:block;font-size:1.08rem}
.settings{margin:10px 0}
pre{max-width:100%;overflow:auto;font-size:.8rem}
.scroller{overflow:auto;max-height:350px;margin-top:12px}
table{border-collapse:collapse;width:100%;text-align:right;font-size:.82rem}
th,td{padding:7px 10px;border-bottom:1px solid var(--line);white-space:nowrap}
th{background:#e7eee8;position:sticky;top:0}
td:first-child{position:sticky;left:0;background:var(--paper)}
tr.chosen td{background:#fbebcb}
footer{font-size:.86rem;margin:20px 0 5px;padding-top:10px;border-top:1px solid var(--line)}
footer p{margin:7px 0}
@media(max-width:820px){
 body{padding:15px}.plots,.settings{grid-template-columns:1fr}
 .totals{grid-template-columns:1fr 1fr}.selectors{grid-template-columns:1fr;gap:12px}
 .head,.selectors,.totals,article,details{padding:12px 14px}
 article text{font-size:14px}
}
@media(max-width:425px){button{padding:6px 8px}.tag{letter-spacing:.07em}article text{font-size:16px}.legend{font-size:.77rem}}
@media print{body{padding:0}nav,button,input,#hint{display:none}article,details{break-inside:avoid}*{print-color-adjust:exact}}
</style></head>
<body>
<header><div class="tag"><svg aria-hidden="true" width="30" height="30" viewBox="0 0 30 30">
<circle cx="15" cy="15" r="14" fill="#184945"/><path d="M4 15h5l3-6 6 12 3-6h5" stroke="#d3eacf" stroke-width="2" fill="none" stroke-linejoin="round"/>
</svg>Gastronomica</div><button id="csv">Download cell CSV ↓</button></header>
<main>
<h1>Water in motion</h1>
<p>Follow heat, liquid water and vapour exchange through a simulated sample.</p>
<nav id="cases" aria-label="Preparation"></nav>
<section class="panel" aria-label="Selected cell and time">
<div class="bar head"><h2 id="title"></h2><small id="geometry"></small></div>
<div class="selectors">
<div><label for="clock">Elapsed time <b id="time"></b></label><input type="range" id="clock" min="0" step="1">
<div class="pair"><span id="start"></span><span id="end"></span></div></div>
<div><label for="probe">Cell centre <b id="position"></b></label><input type="range" id="probe" min="0" step="1">
<div class="pair"><span id="origin"></span><span id="outside"></span></div></div>
</div>
<div class="totals">
<div><small>Temperature</small><b id="t"></b></div><div><small>Water · wet basis</small><b id="wet"></b></div>
<div><small>Matrix-associated</small><b id="held"></b></div><div><small>Mobile liquid</small><b id="mobile"></b></div>
</div>
</section>
<nav id="views" aria-label="Plotted quantities"></nav>
<p id="note"></p>
<section class="plots" id="plots" aria-label="Space and time profiles"></section>
<p id="hint">Select a position or time on a plot, or use the sliders with the arrow keys. Curves overlap where values coincide.</p>
<details open><summary id="balanceTitle">Sample balance</summary>
<div class="ledger" id="ledger"></div>
<p id="internal"></p><p id="energy"></p><p id="residual"></p>
</details>
<details open><summary>Conditions at this inspection</summary>
<div class="settings"><p id="low"></p><p id="high"></p></div>
<p id="material"></p>
<details><summary>Material inputs in this cell</summary><pre id="parameters"></pre></details>
</details>
<details><summary id="tableTitle">Cell readings</summary><div class="scroller"><table>
<thead id="fields"></thead><tbody id="rows"></tbody></table></div></details>
</main>
<footer>
<p><b>Reading the curves.</b> Markers show simulated cell averages at the centres of fixed volumes. Lines connect observations for reference. The first and last cells are inside the boundary. A slab runs from the low to the high face. Radial grids run from the axis or centre to the outer edge. Boundary settings apply at inspection and may change between observations.</p>
<p><b>Water accounting.</b> Matrix-associated and mobile water partition the same liquid pool. Excess liquid is a subset of mobile water where a mechanical capacity is specified. It may remain inside the sample. Vapour moves between cells with negligible storage. The cumulative internal transfer may count the same water at several interfaces.</p>
<p><b>Interpretation.</b> Modelled water activity, transformation indices and moisture states are estimates. Fixed dimensions omit deformation. These simulations cannot determine food safety, microbial risk or suitability for consumption.</p>
<p id="source"></p>
</footer>
<noscript>Enable JavaScript to inspect the observations embedded in this offline report.</noscript>
<script type="application/json" id="data">__DATA__</script>
<script>
"use strict";
const $ = id => document.getElementById(id);
const runs = JSON.parse($("data").textContent);
const names = {
 temperature:["Temperature","°C","temperature_C"], peak:["Peak","°C","peak_C"], water:["Total water","% wet basis","water_pct_wet"],
 associated:["Matrix-associated","% wet basis","associated_pct_wet"], mobile:["Mobile","% wet basis","mobile_pct_wet"],
 heldG:["Matrix-associated","g","associated_g"], mobileG:["Mobile","g","mobile_g"],
 excess:["Excess","% wet basis","excess_pct_wet"], activity:["Water activity","0–1","water_activity"],
 pressure:["Equilibrium vapour pressure","kPa","equilibrium_water_kPa"], gel:["Gelatinisation","index 0–1","gelatinized"],
 denatured:["Denaturation","index 0–1","denatured"], coagulated:["Coagulation","index 0–1","coagulated"],
 brown:["Browning","index 0–1","browning"], damage:["Degradation","index 0–1","degradation"],
 conductivity:["Conductivity","W/(m·K)","conductivity_W_per_m_K"], diffusivity:["Vapour diffusivity","m²/s","vapour_diffusivity_m2_s"],
 liquidD:["Liquid diffusivity","m²/s","liquid_diffusivity_m2_s"], porosity:["Porosity","0–1","porosity"],
 density:["Bulk density","kg/m³","bulk_density_kg_m3"], capacity:["Specific heat","J/(kg·K)","specific_heat_J_kg_K"],
 cellMass:["Cell mass","g","cell_mass_g"]
};
const views = [
 ["Heat & water","Each water percentage uses current wet cell mass. The two liquid fractions add to the total water percentage.",
  [["Temperature",["peak","temperature"]],["Water distribution",["water","associated","mobile"]]]],
 ["Availability","The vapour pressure is the equilibrium water partial pressure in the cell. Excess is mobile liquid above the optional mechanical capacity.",
  [["Water activity",["activity"]],["Equilibrium vapour pressure",["pressure"]],["Liquid availability",["mobile","excess"]]]],
 ["Transformations","The indices describe local model states. Zero can mean the substrate is absent or reactions were switched off.",
  [["Protein response",["denatured","coagulated"]],["Starch response",["gel"]],["Thermal changes",["brown","damage"]]]],
 ["Transport","Density uses the fixed cell volume. Specific heat uses the current heat capacity divided by cell mass.",
  [["Porosity",["porosity"]],["Vapour diffusivity",["diffusivity"]],["Liquid diffusivity",["liquidD"]],
   ["Thermal conductivity",["conductivity"]],["Bulk density",["density"]],["Specific heat",["capacity"]]]]
];
const colors={temperature:"#b74722",water:"#183a38",associated:"#286897",mobile:"#008364",excess:"#ab6816",
 activity:"#00695d",pressure:"#76539b",denatured:"#b74722",coagulated:"#76539b",gel:"#286897",brown:"#ab6816",damage:"#80354d",
 conductivity:"#b74722",diffusivity:"#76539b",density:"#286897",capacity:"#00695d",
 peak:"#76539b",porosity:"#00695d",liquidD:"#286897"};
let run, index, probe, view=0, radial, length, unit, divisor;
const pretty = v=>v===0?"0":Math.abs(v)<.001||Math.abs(v)>=1e5?v.toExponential(2):String(+v.toPrecision(4));
const grams = kg=>pretty(1000*kg)+" g";
const elapsed = r=>pretty(r.seconds/divisor)+" "+unit;
const mm = v=>pretty(v)+" mm";
const nameOf = r=>r.name.replace(/[-_]+/g," ").replace(/^./,c=>c.toUpperCase());
function controls(id,labels,select){
 labels.forEach((label,i)=>{
   const button=document.createElement("button");
   button.textContent=label;
   button.addEventListener("click",()=>select(i));
   $(id).append(button);
 });
}
function active(id,i){
 Array.from($(id).children).forEach((b,j)=>b.setAttribute("aria-pressed",i===j));
}
function choose(i){
 const old=run?.rows[index].seconds;
 const fraction=run?probe/(run.x.length-1):1;
 run=runs[i];
 radial=run.geometry.kind!=="SLAB";
 length=run.geometry.lengthM*1000;
 const n=run.x.length;
 index=run.rows.findIndex(r=>r.seconds===old);
 if(index<0)index=run.rows.length-1;
 probe=Math.round(fraction*(n-1));
 unit=run.rows.at(-1).seconds>=180?"min":"s";
 divisor=unit==="min"?60:1;
 active("cases",i);
 $("geometry").textContent=run.geometry.kind.toLowerCase()+" · "+mm(length)+(radial?" radius":" thickness")+" · "+n+" cells";
 $("clock").max=run.rows.length-1;
 $("clock").disabled=run.rows.length===1;
 $("probe").max=n-1;
 $("start").textContent=elapsed(run.rows[0]);
 $("end").textContent=elapsed(run.rows.at(-1));
 $("origin").textContent=radial?"Centre":"Low face";
 $("outside").textContent=radial?"Outside":"High face";
 $("source").textContent=run.name+" · "+run.rows.length+" profiles · The CSV includes every cell at every inspection for this preparation.";
 draw();
}
// Use one domain over every cell and time for each pair of charts.
function domain(keys){
 let lo=Infinity, hi=-Infinity;
 for(const r of run.rows)for(const k of keys)for(const v of r.v[k]){
   lo=Math.min(lo,v); hi=Math.max(hi,v);
 }
 if(keys.length>1||keys[0]==="gel"||keys[0]==="temperature")lo=Math.min(0,lo);
 if(hi-lo<1e-3*Math.abs(hi)||hi===lo){
   lo=Math.min(0,lo);hi=Math.max(0,hi);
   if(hi===lo)hi=1;
 }
 const scale=Math.pow(10,Math.floor(Math.log10((hi-lo)/4)));
 const step=[1,2,2.5,5,10].map(x=>x*scale).find(x=>4*x>=(hi-lo))||10*scale;
 return [Math.floor(lo/step)*step,Math.ceil(hi/step)*step,step];
}
function chart(label,keys,limits,history){
 const s=run.rows[index], values=s.v;
 const X=history?run.rows.map(r=>r.seconds/divisor):run.x;
 const first=history?X[0]:0,last=history?X.at(-1):length, chosen=history?index:probe;
 const [minimum,maximum,step]=limits;
 const width=535,left=77,right=509,top=14,bottom=168;
 const x=v=>first===last?(left+right)/2:left+(right-left)*(v-first)/(last-first);
 const y=v=>bottom-(bottom-top)*(v-minimum)/(maximum-minimum);
 const axis=history?"Elapsed time ("+unit+")":radial?"Radius (mm)":"Depth from low face (mm)";
 const ticks=first===last?0:4;
 const line=(a,b,c,d,color,stroke=1,dash="")=>
   `<line x1="${a}" y1="${b}" x2="${c}" y2="${d}" stroke="${color}" stroke-width="${stroke}" stroke-dasharray="${dash}"/>`;
 const text=(a,b,label,anchor="middle")=>`<text x="${a}" y="${b}" text-anchor="${anchor}">${label}</text>`;
 let svg="",legend="";
 for(let j=0;j<=Math.round((maximum-minimum)/step);j++){
   const v=minimum+j*step;
   svg+=line(left,y(v),right,y(v),"#d9e3de")+text(left-8,y(v)+4,pretty(Math.abs(v)<1e-12*step?0:v),"end");
 }
 for(let j=0;j<=ticks;j++){
   const v=first+(last-first)*j/(ticks||1);
   svg+=text(x(v),bottom+19,pretty(v));
 }
 svg+=text((left+right)/2,bottom+43,axis);
 const cursor=x(X[chosen]);
 svg+=line(cursor,top,cursor,bottom,"#637e78",1.3,"4 3");
 for(const k of keys){
   const color=colors[k], ys=history?run.rows.map(r=>r.v[k][probe]):values[k];
   legend+=`<span><i style="background:${color}"></i>${names[k][0]} · ${pretty(ys[chosen])}</span>`;
   const coords=ys.map((v,i)=>x(X[i]).toFixed(2)+","+y(v).toFixed(2)).join(" ");
   svg+=`<polyline points="${coords}" stroke="${color}" fill="none" stroke-width="2.4" stroke-linejoin="round"/>`;
   ys.forEach((v,i)=>{
     const title=(history?elapsed(run.rows[i]):mm(X[i]))+" · "+names[k][0]+" · "+pretty(v)+" "+names[k][1];
     svg+=`<circle cx="${x(X[i])}" cy="${y(v)}" r="${i===chosen?5:Math.min(3,110/X.length)}" fill="${color}" stroke="${i===chosen?'#fffefa':color}" stroke-width="1.4"><title>${title}</title></circle>`;
   });
 }
 const box=document.createElement("article");
 const title=label+" · "+(history?mm(run.x[probe]):elapsed(s)), units=names[keys[0]][1];
 // Only static labels and finite numbers enter this markup. User text goes to textContent.
 box.innerHTML=`<div class="bar"><h3>${title}</h3><span class="unit">${units}</span></div>
 <div class="legend">${legend}</div>
 <svg role="img" aria-label="${title}, ${units}, ${axis}. Readings are available below." viewBox="0 0 ${width} 219">${svg}</svg>`;
 const drawing=box.querySelector("svg");
 drawing.addEventListener("click",e=>{
   const rect=drawing.getBoundingClientRect();
   const value=first+(last-first)*((e.clientX-rect.left)/rect.width*width-left)/(right-left);
   const nearest=X.reduce((i,v,j)=>Math.abs(v-value)<Math.abs(X[i]-value)?j:i,0);
   if(history)index=nearest;else probe=nearest;
   draw();
 });
 return box;
}
function boundary(b,drain){
 if(!b)return "No boundary data";
 const parts=[];
 if(b.convectionWPerM2K)parts.push(b.airC+" °C at "+b.convectionWPerM2K+" W/(m²·K)");
 if(b.emissivity)parts.push("radiation at "+b.radiantC+" °C, emissivity "+b.emissivity);
 if(b.fluxWPerM2)parts.push("heat flux "+b.fluxWPerM2+" W/m²");
 if(!parts.length)parts.push("no imposed heat transfer");
 if(b.transferMPerS)parts.push("vapour "+b.vaporPa+" Pa at "+b.transferMPerS+" m/s");
 else parts.push("sealed to vapour");
 if(drain)parts.push("liquid drain enabled");
 return parts.join(" · ");
}
function balance(r){
 const b=r.balance;
 $("balanceTitle").textContent="Whole sample · "+elapsed(r)+" · mean "+pretty(r.meanC)+" °C";
 const metrics=[["Sample mass",r.massKg],["Water present",r.waterKg],["Evaporated out",b.evaporatedKg],
                ["Condensed in",b.condensedKg],["Drip out",b.dripKg]];
 $("ledger").innerHTML=metrics.map(([k,v])=>`<div><small>${k}</small><b>${grams(v)}</b></div>`).join("");
 $("internal").textContent="Since projection, internal transfers total "+grams(b.internalVaporKg)+" as vapour and "+
    grams(b.internalLiquidKg)+" as liquid. Vented steam ("+grams(b.steamKg)+") is included in evaporation. CO₂ lost "+grams(b.ventedCo2Kg)+".";
 const terms=[];
 for(const [key,label] of [["lowHeatJ","Low face heat"],["highHeatJ","High face heat"],["vaporJ","Vapour enthalpy"],
                           ["dripJ","Drip enthalpy"],["storedJ","Stored energy"]]){
   if(radial && key==="lowHeatJ")continue;
   if(Number.isFinite(b[key]))terms.push((radial && key==="highHeatJ"?"Outside heat":label)+" "+pretty(b[key])+" J");
 }
 $("energy").textContent=terms.join(" · ");
 $("residual").textContent="Balance residuals · "+b.residualKg.toExponential(2)+" kg · "+b.residualJ.toExponential(2)+" J";
 $("low").hidden=radial;
 $("low").textContent="Low face · "+boundary(r.low,r.drainLow);
 $("high").textContent=(radial?"Outside":"High face")+" · "+boundary(r.high,r.drainHigh);
 const material=run.materials[probe];
 $("material").textContent="Material at "+mm(run.x[probe])+" · "+
    (material.permeabilityM2?"permeability "+pretty(material.permeabilityM2)+" m²":"mechanical drainage disabled");
 const units={proteinSites:"kg/kg",fibreSites:"kg/kg",starchSites:"kg/kg",gelSites:"kg/kg",permeabilityM2:"m²",
              modulusPa:"Pa",midpointC:"°C",slopePerK:"K⁻¹"};
 $("parameters").textContent=Object.entries(material).map(([k,v])=>k.padEnd(21)+" "+v+" "+(units[k]||"")).join("\n");
}
function draw(){
 const row=run.rows[index], v=row.v;
 active("views",view);
 $("clock").value=index;
 $("probe").value=probe;
 $("title").textContent=nameOf(run)+(row.label?" · "+row.label:"");
 $("time").textContent=elapsed(row);
 $("position").textContent=mm(run.x[probe])+" · "+(probe+1)+"/"+run.x.length;
 $("clock").setAttribute("aria-valuetext",$("time").textContent);
 $("probe").setAttribute("aria-valuetext",$("position").textContent);
 $("t").textContent=pretty(v.temperature[probe])+" °C";
 $("wet").textContent=pretty(v.water[probe])+"%";
 $("held").textContent=pretty(v.heldG[probe])+" g";
 $("mobile").textContent=pretty(v.mobileG[probe])+" g";
 $("note").textContent=views[view][1];
 const plots=[];
 for(const [label,keys] of views[view][2]){
   const limits=domain(keys);
   plots.push(chart(label,keys,limits,false),chart(label,keys,limits,true));
 }
 $("plots").replaceChildren(...plots);
 balance(row);
 $("tableTitle").textContent="All cells at "+elapsed(row);
 $("rows").innerHTML=run.x.map((d,i)=>`<tr class="${probe===i?'chosen':''}"><td>${pretty(d)}</td>`+
    Object.keys(names).map(k=>`<td>${pretty(v[k][i])}</td>`).join("")+"</tr>").join("");
}
$("csv").addEventListener("click",()=>{
 const columns=Object.keys(names);
 const lines=["seconds,position_mm,"+columns.map(k=>names[k][2]).join(",")];
 for(const r of run.rows)run.x.forEach((d,i)=>lines.push([r.seconds,d,...columns.map(k=>r.v[k][i])].join(",")));
 const a=document.createElement("a");
 a.href=URL.createObjectURL(new Blob([lines.join("\r\n")+"\r\n"],{type:"text/csv;charset=utf-8"}));
 a.download="gastronomica-"+run.name+".csv";
 a.click();
 setTimeout(()=>URL.revokeObjectURL(a.href),5000);
});
$("fields").innerHTML="<tr><th>Centre (mm)</th>"+Object.values(names).map(([label,unit])=>`<th>${label} (${unit})</th>`).join("")+"</tr>";
$("clock").addEventListener("input",e=>{index=Number(e.target.value);draw()});
$("probe").addEventListener("input",e=>{probe=Number(e.target.value);draw()});
controls("cases",runs.map(nameOf),choose);
controls("views",views.map(v=>v[0]),i=>{view=i;draw()});
choose(0);
</script></body></html>"""


if __name__ == "__main__":
    main()
