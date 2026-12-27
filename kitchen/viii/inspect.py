"""Build an offline Phase VIII comparison from one complete audit directory."""
import argparse
import csv
import hashlib
import json
import math
from pathlib import Path

# Column order is also the order of the measures in the browser.
FIELDS = [
    ("mean_m", 1000, "Mean top", "mm"),
    ("broken", 1, "Failed bonds", "count"),
    ("escaped_kg", 1e6, "Gas out", "mg"),
    ("intake_kg", 1e6, "Dry air in", "mg"),
    ("work_J", 1000, "Gauge work", "mJ"),
    ("kinetic_J", 1000, "Kinetic energy", "mJ"),
    ("gauge_max_Pa", .001, "Peak positive gauge", "kPa"),
    ("coldest_C", 1, "Coldest gas", "°C"),
    ("base_m", 1000, "Mean base lift", "mm"),
    ("gap_change_m", 1000, "Mean gap change", "mm"),
]


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def read_study(root):
    hashes = {}
    manifest = root / "SHA256SUMS"
    expected = {}
    if manifest.exists():
        for line in manifest.read_text(encoding="utf8").splitlines():
            checksum, name = line.split(None, 1)
            expected[name] = checksum

    def rows(name):
        path = root / name
        hashes[name] = hashlib.sha256(path.read_bytes()).hexdigest()
        require(not expected or expected.get(name) == hashes[name], "Changed input " + name)
        with path.open(encoding="utf8", newline="") as source:
            yield from csv.DictReader(source)

    events = {}
    for r in rows("controls.csv"):
        key = r["variant"]
        require(key.isidentifier() and key.isascii() and key not in events, "Invalid control")
        events[key] = [float(r[c]) * 1000 for c in ("first_break_s", "first_loss_s")]
    require(len(events) == 17 and {"coupled", "exposure"} <= events.keys(), "Expected removal controls")
    traces = {v: [[] for _ in FIELDS] for v in events}
    for r in rows("trace.csv"):
        series = traces[r["variant"]]
        step = len(series[0])
        require(step == int(r["step"]) and abs(float(r["time_s"]) - step / 100000) < 1e-12,
                "Expected a common 10 µs time grid")
        for values, (key, factor, _, _) in zip(series, FIELDS):
            values.append(round(float(r[key]) * factor, 6))
    require(all(len(t[0]) == 1001 for t in traces.values()), "Incomplete release trace")

    pocket = {}
    for r in rows("pockets.csv"):
        if r["id"] == "6" and r["ms"] == "1":
            require((r["lower"], r["upper"]) == ("8", "9"), "Different pocket topology")
            pocket[r["variant"]] = [(float(r["pressure_Pa"]) - 101325) / 1000, float(r["gas_C"]),
                                    float(r["gate"]), float(r["exposed"])]
    require(pocket.keys() == events.keys(), "Missing 1 ms pocket snapshot")

    pairs = {}
    seen = set()
    for r in rows("pairs.csv"):
        age = float(r["s"])
        grid = tuple(int(r[c]) for c in ("rings", "cells", "hz"))
        require((age, grid) not in seen, "Duplicate pair")
        seen.add((age, grid))
        a, b, delta = [float(r[c]) for c in ("mean_A_mm", "mean_B_mm", "B_minus_A_mm")]
        require(math.isclose(b - a, delta, abs_tol=2e-9), "Inconsistent B minus A")
        pairs.setdefault(f"{age:g}", []).append([*grid, a, b, delta, int(r["broken_A"]), int(r["broken_B"])])
    require(len(seen) == 41 and len(pairs.get("1200", [])) == 7, "Expected 41 matched door pairs")

    order = {}
    for r in rows("order.csv"):
        dt = float(r["dt_us"])
        sequence = r["order"]
        require(set(sequence) <= set("0123456789+>"), "Invalid failure sequence")
        order.setdefault(dt, {})[r["variant"]] = [int(r["broken"]), sequence, float(r["mean_mm"])]
    require(len(order) == 11 and all(set(v) == {"coupled", "vii_nominal"} for v in order.values()),
            "Unmatched refinement")
    return dict(traces=traces, events=events, pocket=pocket, pairs=pairs, fields=FIELDS, hashes=hashes,
                order=[[k, v["vii_nominal"], v["coupled"]] for k, v in sorted(order.items(), reverse=True)])


HTML = r"""<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Gas release and fracture · British Kitchen VIII</title>
<style>
*{box-sizing:border-box}body{--a:#076963;--b:#af461f;--ink:#172f32;--line:#d7dcd6;background:#f5f4ed;color:var(--ink);
font:15px/1.5 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;margin:auto;max-width:1190px;padding:28px 4% 48px}
h1,h2{font:normal 44px/1.12 Georgia,serif;letter-spacing:-.03em;margin:16px 0 7px}h2{font-size:30px;margin:4px 0 9px}
p{max-width:80ch;margin:5px 0 12px}header,.row,.controls{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}
header,.tag,summary{font-size:12px;font-weight:700;letter-spacing:.11em;text-transform:uppercase;color:var(--a)}
header{border-bottom:2px solid var(--ink);padding-bottom:10px}section{padding:21px 0;border-bottom:1px solid #909f99}
.controls{justify-content:flex-start;margin:12px 0 16px}label{font-size:14px;font-weight:600}
select,button{font:inherit;padding:7px 9px;border:1px solid #c2cdc8;border-radius:6px;background:#fff;color:var(--ink);cursor:pointer}
button:hover,button:focus-visible{background:#e4efe8}.a{color:var(--a)}.b{color:var(--b)}
.split{display:grid;grid-template-columns:1.5fr 1fr;gap:22px;align-items:start}.split>*{min-width:0}
.panel{background:#fffefa;border:1px solid var(--line);border-radius:12px;padding:13px 15px}
small,.note,footer{font-size:13px;color:#455c5e}svg{width:100%;display:block;cursor:crosshair;touch-action:pan-y}
svg text{font:12px system-ui;fill:#435759}svg path{fill:none;stroke-width:2.4;stroke-linejoin:round}
input[type=range]{accent-color:var(--a);width:100%;cursor:ew-resize;margin:7px 0 12px}
output,b,table,button{font-variant-numeric:tabular-nums}table{width:100%;border-collapse:collapse;font-size:14px;white-space:nowrap}
td,th{text-align:right;padding:7px 6px;border-bottom:1px solid var(--line)}th{font-weight:600}th:first-child,td:first-child{text-align:left}
tbody tr:last-child td{border:none}.pick{background:#e0efe9}#values tr{cursor:pointer}#values tr:hover{background:#eef3ed}
.scroll{overflow:auto}.scale{position:relative;min-width:135px;width:30%;background:linear-gradient(90deg,transparent 49.7%,#abb7b7 49.7% 50.3%,transparent 50.3%)}
.scale i{height:11px;position:absolute;top:calc(50% - 5.5px);border-radius:2px}summary{cursor:pointer;margin:12px 0}footer{margin-top:23px}
code{font:12px/1.65 monospace;overflow-wrap:anywhere}#order td:nth-child(3),#order td:nth-child(5){font-family:monospace}
@media(max-width:880px){.split{grid-template-columns:1fr}.controls{gap:9px}h1{font-size:36px}body{padding:19px 4%}}
@media(max-width:520px){.panel{padding:11px 8px}table{font-size:13px}td,th{padding:6px 4px}select,button{padding:6px}h1{font-size:32px}}
</style>
<header><span>The British Kitchen &nbsp; / &nbsp; VIII</span><span>Offline research inspector</span></header>
<h1>Gas release and fracture</h1>
<p>How does a failed bond change the route out for trapped gas? Compare two releases from the same simulated specimen at removal, after 1,200 s of uninterrupted heating.</p>
<noscript>This offline inspector needs JavaScript to show the recorded values.</noscript>
<section>
<div class="row"><span class="tag">01 &nbsp; Release clock · 0–10 ms</span><small>4 rings · 16 cells · 4 Hz thermal grid · 10 µs release step</small></div>
<div class="controls">
<label class="a">A ━ <select id="a"></select></label><label class="b">B ┄ <select id="b"></select></label>
<button id="reset">Restore comparison</button></div>
<div class="split">
<div class="panel">
<div class="row"><label>Plot &nbsp;<select id="field"></select></label><output id="clock" for="scrub"></output></div>
<svg id="plot" role="img" aria-label="Release histories"></svg>
<input aria-label="Release time, steps of 0.01 milliseconds" id="scrub" type="range" min="0" max="1000" value="100">
<div class="row" id="jumps"></div>
<p class="note" id="event"></p>
</div>
<div><div class="scroll"><table><thead><tr><th>At cursor</th><th class="a">A</th><th class="b">B</th><th>B − A</th></tr></thead><tbody id="values"></tbody></table></div>
<p class="note">Select a row to plot it. Mean top is area-weighted. The gauge maximum across pockets counts only positive excess pressure.</p></div>
</div>
<div class="split" style="margin-top:19px"><div><h2>Pocket 6 at 1 ms</h2>
<p id="local"></p><p class="note">Fixed snapshot between pieces 8 and 9. Gauge pressure is relative to 101.325 kPa. The gate is the conductance multiplier used by the last gas update. This release omits condensation. In the failed-flank case at 1 ms, isolated equilibrium changes this pocket from −1.91 to +4.05 kPa. Its force direction is uncertain.</p></div>
<div class="scroll"><table><thead><tr><th>Fixed snapshot</th><th class="a">A</th><th class="b">B</th></tr></thead><tbody id="pocket"></tbody></table></div></div>
</section>
<section>
<div class="row"><span class="tag">02 &nbsp; Thermal history · 41 matched pairs</span>
<label>Launch age &nbsp;<select id="age"></select> s</label></div>
<h2>Does opening the oven change the result?</h2>
<p>This comparison always uses the coupled release model. A keeps the oven closed. B opens the door from 480 to 500 s. Each row compares the mean top after an independent 10 ms release.</p>
<div class="panel"><div class="scroll"><table><thead><tr><th>Rings × cells · Hz</th><th>A mm</th><th>B mm</th><th>B − A mm</th><th style="text-align:center">Lower ← 0 → Higher</th><th>Breaks A / B</th></tr></thead><tbody id="pairs"></tbody></table></div>
<p class="note" id="contrast"></p></div>
<p class="note">The shaded row is the reference grid. Some ages have only that grid. Ring count can change the candidate bonds and gas inventory. A change of sign across grids leaves the direction unresolved.</p>
</section>
<section>
<div class="tag">03 &nbsp; Step refinement · closed oven at 1,200 s</div>
<h2>Which bonds fail first?</h2>
<p>Compare Phase VII’s sealed, isothermal model with Phase VIII’s coupled model. The two formulations differ in heat transfer as well as venting. A plus sign groups failures on the same step. An arrow marks a later step.</p>
<div class="controls"><label>Release step &nbsp;<select id="dt"></select> µs</label></div>
<div class="scroll"><table><thead><tr><th>Model</th><th>Breaks</th><th>Bond IDs in failure order</th><th>Mean top at 10 ms</th></tr></thead><tbody id="order"></tbody></table></div>
<p class="note" id="detail"></p></section>
<footer><b>Numerical study only.</b> The leak rule and geometry are model assumptions. No physical validation or food safety assessment. Plots show all 1,001 sampled release states per variant, rounded to six decimals in display units before plotting.
<details><summary>Source CSV fingerprints · SHA-256</summary><div id="files"></div></details></footer>
<script>
"use strict";
const D=__PAYLOAD__, el=id=>document.getElementById(id);
const names={coupled:"Exposure + failed flank",exposure:"Exposure only",sealed:"No external vent",vented:"Ungated vent",
 no_heat:"No wall heat",high_heat:"High wall heat",adiabatic:"No heat or gas exchange",slow_vent:"Slow vent",fast_vent:"Fast vent",
 no_ports:"No port exchange",wide_seal:"0.5 mm seal",zero_seal:"Zero seal",strong:"Strong bonds",weak:"Weak bonds",
 stiffer:"Stiffer bonds",partial:"Quarter projected area",zero:"Zero projected area"};
const colors=["#076963","#af461f"], val=id=>el(id).value, fmt=(x,n=3)=>x.toFixed(n).replace(/^-/,"−"),
 signed=(x,n=3)=>(x>0?"+":"")+fmt(x,n), row=(cells,cls="")=>'<tr class="'+cls+'"><td>'+cells.join("</td><td>")+"</td></tr>";
function options(id,entries,selected){
 for(const [key,label] of entries)el(id).add(new Option(label,key));
 el(id).value=selected;
}
const variants=Object.keys(D.traces).map(k=>[k,names[k]||k]);
options("a",variants,"exposure");options("b",variants,"coupled");
options("field",D.fields.map((f,i)=>[i,f[2]+" ("+f[3]+")"]),2);
options("age",Object.keys(D.pairs).sort((a,b)=>a-b).map(t=>[t,t]),1200);
options("dt",D.order.map((r,i)=>[i,r[0]]),2);
const plot=el("plot"), scrub=el("scrub");
let left,right,x,y,series,field;
function draw(){
 const width=Math.max(294,plot.clientWidth),height=255;
 field=+val("field");series=[D.traces[val("a")],D.traces[val("b")]];
 const curves=series.map(s=>s[field]);
 let low=Math.min(...curves.flat()),high=Math.max(...curves.flat());
 if(field!==7)low=Math.min(0,low);
 if(high===low)high=low+1;
 if(field===1)high=Math.ceil(high/4)*4;
 left=52;right=width-14;x=i=>left+(right-left)*i/1000;y=v=>215-(v-low)*195/(high-low);
 plot.setAttribute("viewBox","0 0 "+width+" "+height);
 plot.setAttribute("aria-label",D.fields[field][2]+" in "+D.fields[field][3]+" from 0 to 10 milliseconds");
 let svg="";
 for(let j=0;j<=4;j++){
  const v=low+j*(high-low)/4, h=y(v);
  const tick=field===1?fmt(v,0):Number(v.toPrecision(3));
  svg+='<line x1="'+left+'" x2="'+right+'" y1="'+h+'" y2="'+h+'" stroke="#dfe1d9"/><text x="'+(left-7)+'" y="'+(h+4)+'" text-anchor="end">'+tick+'</text>';
 }
 for(let i=0;i<=1000;i+=200)svg+='<text x="'+x(i)+'" y="235" text-anchor="middle">'+i/100+'</text>';
 svg+='<text x="'+((left+right)/2)+'" y="253" text-anchor="middle">Release time (ms)</text>';
 curves.forEach((s,k)=>{
  const path=s.map((v,i)=>i===0?"M"+x(0)+" "+y(v):field===1?"H"+x(i)+"V"+y(v):"L"+x(i).toFixed(2)+" "+y(v).toFixed(3)).join("");
  svg+='<path stroke="'+colors[k]+'" stroke-dasharray="'+(k?"6 4":"none")+'" d="'+path+'"/>';
 });
 plot.innerHTML=svg+'<g id="pointer"></g>';
 function event(id){
  return D.events[val(id)].map(t=>t<0?"none":fmt(t,2)+" ms").join(" / ");
 }
 el("event").textContent="First break / first gas loss    ·    A  "+event("a")+"    ·    B  "+event("b");
 const u=D.pocket[val("a")],v=D.pocket[val("b")];
 el("pocket").innerHTML=["Gauge (kPa)","Gas (°C)","Gate","Exposure"].map((label,i)=>row([label,fmt(u[i],i===2?5:3),fmt(v[i],i===2?5:3)])).join("");
 el("local").textContent=(u[0]*v[0]<0?"The frozen-species load reverses direction. ":"")+"The pressure difference B − A is "+signed(v[0]-u[0])+" kPa."
 +(u[3]===0&&v[3]===0?" Neither arm has direct geometric exposure here.":"");
 cursor();
}
function cursor(){
 const i=+scrub.value;
 el("clock").textContent=fmt(i/100,2)+" ms";
 el("pointer").innerHTML='<line x1="'+x(i)+'" x2="'+x(i)+'" y1="11" y2="218" stroke="#233535"/>'+
 series.map((s,k)=>'<circle cx="'+x(i)+'" cy="'+y(s[field][i])+'" r="'+(k?3:5)+'" fill="'+colors[k]+'" stroke="white"/>').join("");
 el("values").innerHTML=D.fields.map((f,j)=>{
  const a=series[0][j][i],b=series[1][j][i],n=j===1?0:3;
  return row([f[2]+(j===1?"":" <small>"+f[3]+"</small>"),fmt(a,n),fmt(b,n),signed(b-a,n)],field===j?"pick":"");
 }).join("");
}
function jump(i){scrub.value=i;cursor()}
for(const t of [0,.4,.41,1,5,10]){
 const b=document.createElement("button");b.textContent=t+" ms";b.onclick=()=>jump(t*100);el("jumps").append(b);
}
function follow(e){jump(Math.round((e.clientX-plot.getBoundingClientRect().left-left)/(right-left)*1000))}
plot.onpointerdown=follow;plot.onpointermove=e=>{if(e.buttons)follow(e)};
scrub.oninput=cursor;el("values").onclick=e=>{const r=e.target.closest("tr");if(r){el("field").value=r.sectionRowIndex;draw()}};
for(const id of ["a","b","field"])el(id).onchange=draw;
el("reset").onclick=()=>{el("a").value="exposure";el("b").value="coupled";el("field").value=2;scrub.value=100;draw()};
function door(){
 const p=D.pairs[val("age")],d=p.map(t=>t[5]),lo=Math.min(...d),hi=Math.max(...d);
 el("pairs").innerHTML=p.map(([r,c,h,a,b,v,f,g])=>{
  const width=Math.abs(v)*49/.55;
  return '<tr class="'+(r===4&&c===16&&h===4?"pick":"")+'"><td>'+r+" × "+c+" · "+h+'</td><td>'+fmt(a)+'</td><td>'+fmt(b)
  +'</td><td>'+signed(v,4)+'</td><td class="scale"><i style="left:'+(v<0?50-width:50)+'%;width:'+width+'%;background:'+colors[+(v>0)]+'"></i></td><td>'+f+" / "+g+"</td></tr>";
 }).join("");
 el("contrast").textContent="B − A "+(d.length===1?"is "+signed(lo,4):"ranges from "+signed(lo,4)+" to "+signed(hi,4))+" mm. "+
 (lo<0&&hi>0?"Both signs occur. ":"")+"The bar scale is fixed at ±0.55 mm.";
}
function order(){
 const [dt,a,b]=D.order[+val("dt")];
 el("order").innerHTML=[a,b].map(([n,s,m],i)=>row([i?"VIII coupled":"VII sealed",n,s.replaceAll(">"," → "),fmt(m,5)+" mm"])).join("");
 const counts=i=>[...new Set(D.order.map(r=>r[i][0]))].join(", ");
 el("detail").textContent="Counts across all eleven steps    ·    VII  "+counts(1)+"    ·    VIII  "+counts(2)+". A stable count can conceal changes in failure order.";
}
el("age").onchange=door;el("dt").onchange=order;window.addEventListener("resize",draw);
el("files").innerHTML=Object.entries(D.hashes).map(([n,h])=>"<p><b>"+n+"</b> <code>"+h+"</code></p>").join("");
draw();door();order();
</script></html>"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("dest", type=Path, help="Completed study recording directory")
    parser.add_argument("output", type=Path, help="New standalone HTML file")
    args = parser.parse_args()
    data = json.dumps(read_study(args.dest), allow_nan=False, separators=(",", ":"))
    with args.output.open("x", encoding="utf8", newline="\n") as output:
        output.write(HTML.replace("__PAYLOAD__", data.replace("<", r"\u003c")))


if __name__ == "__main__":
    main()
