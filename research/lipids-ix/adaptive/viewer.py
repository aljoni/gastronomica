"""Build a self-contained offline inspector from the case files and the analytical solution."""
import json
from pathlib import Path
import runpy
import sys

D=Path(sys.argv[1]).resolve()
audit=runpy.run_path(str(Path(__file__).with_name('audit.py')))
cases=[
    ('Re-equilibrate · 512','uniform_linear_512_320_32_0_384_equilibrate'),
    ('Carry · 512','uniform_linear_512_320_32_0_384_carry'),
    ('Nested · 512','uniform_linear_512_320_32_0_384_nested'),
    ('Nested · 1,024','uniform_linear_1024_320_32_0_384_nested'),
    ('Uniform · 1,920','uniform_linear_1920_320_32_0_384_carry'),
    ('Only A · 4,096','one_linear_4096_320_32_0_384_carry'),
    ('Only enthalpy · 4,096','heat_linear_4096_320_32_0_384_carry'),
    ('All origins · 4,096','tags_linear_4096_320_32_0_384_carry'),
    ('Joint · 4,096','joint_linear_4096_320_32_0_384_carry'),
    ('Joint nested · 4,096','joint_linear_4096_320_32_0_384_nested'),
    ('Joint · 393,216','joint_linear_393216_640_32_0_384_carry'),
    ('Constant · aligned','uniform_pc_1024_128_32_0_384_carry'),
    ('Constant · offset','uniform_pc_1024_256_32_0_384_carry'),
]
ids={}
def pack(bins):
    return [ids.setdefault(tuple(x),len(ids)) for x in bins]

results=[['Analytical','material coordinates',[[None,None,None,pack(audit['geometry'](i,32,384))] for i in range(65)]]]
for label,filename in cases:
    rows,_,_=audit['read'](D/(filename+'.csv'))
    assert len(rows)==65
    results.append([label,filename,[[n,s,p,pack(bins)] for _,n,s,p,bins in rows]])

html=r'''<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Return passage · Gastronomica</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#07121d;color:#f5ebd7;font:15px/1.42 system-ui,sans-serif;font-variant-numeric:tabular-nums}
main{width:min(1120px,96%);margin:26px auto}header,.controls,.stats,.row{display:flex;align-items:center;gap:14px;flex-wrap:wrap}
h1{font:42px/1 Georgia,serif;letter-spacing:-1px;margin:8px 0 12px}p{margin:6px 0;color:#b4c7ce}strong,.teal{color:#7be3d3}.gold{color:#ffba82}
small{color:#91b4be;letter-spacing:1.4px;font-size:11px;font-weight:650}aside{max-width:47%;margin-left:auto}label{display:flex;gap:.5em;align-items:center}
select,button,input{font:inherit;accent-color:#7be3d3}select,button{border:1px solid #355062;border-radius:6px;padding:7px 10px;background:#101f2d;color:inherit;cursor:pointer}
button:hover{background:#193344}#play{min-width:76px;background:#80e0d1;color:#04242c;font-weight:700}#pos{flex:1;min-width:130px}
section{border:1px solid #294050;border-radius:12px;margin:12px 0;padding:14px 18px;background:#0b1926}section .row{justify-content:space-between}
.stats{align-items:start;justify-content:space-between}article{width:32%;min-width:230px;padding:8px 12px;border-left:2px solid #6d7d85}
article:nth-child(2){border-color:#7be3d3}article:last-child{border-color:#ffba82}article b{font-weight:500;font-size:26px}article p{font-size:13px}
svg{display:block;width:100%;touch-action:pan-y}#plot{cursor:crosshair}svg text{fill:#b5c8ce;font:12px system-ui}#clock{width:66px;text-align:right}
summary{cursor:pointer;color:#f5ebd7}.controls{margin:18px 0 12px}footer{font-size:14px;color:#b6cbd2}#phase{letter-spacing:0;font-size:13px}
@media(max-width:850px){aside,article{max-width:none;width:100%}section{padding:12px}h1{font-size:36px}.controls{gap:8px}svg text{font-size:18px}}
</style>
<main>
<header><div><small>GASTRONOMICA &nbsp; / &nbsp; LIPIDS IX &nbsp; · &nbsp; SYNTHETIC STUDY</small>
<h1>Return passage</h1></div><aside>A heated strip reverses direction at 128 seconds. No more heat enters. Can we return the material to its starting position without changing which liquid came from where?</aside></header>
<div class="controls">
<button id="play">Play</button><button id="start">Rewind</button><button id="turn">Reverse point</button>
<select id="speed" aria-label="Playback speed"><option>1</option><option>4</option><option selected>12</option><option>24</option><option>48</option></select>×
<input aria-label="Recorded time" id="pos" type="range" min="0" max="64" value="64"><b id="clock"></b><button id="csv">Export CSV</button></div>
<section>
<div class="row"><label class="teal">● <select aria-label="First calculation" id="l"></select></label><label class="gold">◆ <select aria-label="Second calculation" id="r"></select></label><label>Field <select id="what"></select></label><small id="phase"></small></div>
<svg id="plot" viewBox="0 0 1064 255" role="img" aria-label="Spatial comparison in 64 bins on a fixed periodic axis"></svg>
<div class="row"><span>Dashed white &nbsp;·&nbsp; analytical solution</span><span id="lab">Laboratory position &nbsp;·&nbsp; 64 equal bins</span>
<label>Inspect bin <input type="range" min="1" max="64" value="21" id="bin"><b id="which"></b></label></div>
</section>
<div id="stats" class="stats"></div>
<section>
<div class="row"><small id="history"></small><label><input type="checkbox" id="delta" checked>Change since reversal</label><span id="unit"></span></div>
<svg id="time" viewBox="0 0 1064 136" role="img" aria-label="Recorded totals versus time, in steps of four seconds"></svg>
<div class="row"><span id="leftTime"></span><span id="midTime"></span><span>256 s &nbsp;·&nbsp; end</span></div>
</section>
<footer>
<p><strong>Try this</strong> &nbsp; Watch liquid from A on the return. Re-equilibrating a numerically mixed cell changes this mass. Carry and Nested preserve each origin’s liquid, yet neither removes all spatial error.</p>
<details><summary>Assumptions and guide to reading the profiles</summary>
<p>This is a synthetic 512 mg ring with three origins. Its assigned transition curve does not represent a measured culinary fat. The heater spans 0.5–0.625 on the outbound path. White marks the analytical bin mean or inventory, calculated in material coordinates. All fields use recorded states every 4 s. Temporal steps show holds for inspection, with no intermediate predictions.</p>
<p>Change since reversal subtracts each global value at 128 s from its own subsequent history. Clear the checkbox to show the entire cycle.</p><p>Teal fill and a solid orange outline compare two runs. The selected bin is shaded. Values below the chart are global sums, except mean temperature, followed by the inspected bin, the summed absolute bin error (mean for temperature), and the false A signal in a moving sensor. The exact sensor reading is always zero. Rounding is for display only. The history axis uses a shared scale across the three series, with a minimum 0.02-unit span.</p>
<p>After reversal, Carry limits all six origin–phase slopes together. Nested limits the origin slopes first. Re-equilibrate derives each phase from cell-mean enthalpy instead. Other runs default to Carry. The numbers in the menus are finest-equivalent resolutions. Adaptive runs use fewer cells. Constant compares aligned and offset displacement steps at 1,024 cells. The CSV contains the selected field for every recorded bin and time. See the accompanying methods for full numerical settings.</p>
</details></footer>
</main>
<script>
"use strict";
const [db,samples]=__REPLACE__;
const $=id=>document.getElementById(id),color=["#fcf4dc","#78dfd2","#ffb578"];
const fields=["Origin A","Origin B","Origin C","Enthalpy","Liquid","Liquid from A","Liquid from B","Liquid from C","Temperature"];
const options=list=>list.map((s,i)=>'<option value="'+i+'">'+s+'</option>').join("");
$("what").innerHTML=options(fields);$("what").value=5;
for(let id of ["l","r"]){$(id).innerHTML=options(db.map(v=>v[0]));$(id).remove(0)}
$("l").value=1;$("r").value=3;
const graph=(d,col,w,extras="")=>'<path d="'+d+'" stroke="'+col+'" stroke-width="'+w+'" vector-effect="non-scaling-stroke" '+extras+'/>';
const label=(x,y,s)=>'<text text-anchor="end" x="'+x+'" y="'+y+'">'+s+'</text>';
const rect=(x,y,w,h,fill)=>'<rect x="'+x+'" y="'+y+'" width="'+w+'" height="'+h+'" fill="'+fill+'"/>';
const value=x=>x===0?'0':(Math.abs(x)<.0001?x.toExponential(3):+x.toPrecision(7));
function profile(i,t,j){return db[i][2][t][3].map(k=>samples[k][j])}
const selected=()=>[0,+$("l").value,+$("r").value];
function draw(){
 const j=+$("what").value,t=+$("pos").value,b=+$("bin").value-1,a=selected(),u=j===8?"°C":j===3?"J":"mg",div=j===8?64:1;
 const total=v=>v.reduce((x,y)=>x+y)/div;
 const ymax=j===8?30:j===3?.46:8,base=j===8?12:0;
 $("lab").textContent="64 fixed bins · "+fields[j]+" ("+u+")";
 $("clock").textContent=(t*4)+" s";$("which").textContent=b+1;$("phase").textContent=t<32?"→ HEATING":t===32?"TURN":"← RETURN";
 const Y=v=>216-(v-base)*191/(ymax-base),x=k=>76+15*k;
 const profiles=a.map(i=>profile(i,t,j));
 let s=rect(x(b),18,15,198,"#273f51");
 if(t<32)s+=rect(x(32),6,120,5,"#ffb578");
 for(let i=0;i<=4;i++){let v=base+(ymax-base)*i/4;s+=graph('M76 '+Y(v)+'h960',"#2b4554",1)+label(68,Y(v)+4,+v.toPrecision(3))}
 for(let i=0;i<=4;i++)s+=label(x(16*i)+8,242,(i/4).toString());
 for(let l of [1,2,0]){
   let d="M76 "+Y(profiles[l][0]);
   for(let v of profiles[l])d+=" V"+Y(v)+"h15";
   s+=graph(d+(l===1?" V216 H76 Z":""),color[l],l===0?1.5:2,l===1?'fill="#1b585b"':'fill="none"'+(l===0?' stroke-dasharray="4 5"':''));
 }
 $("plot").innerHTML=s;
 $("stats").innerHTML=a.map((i,l)=>{
   let z=profiles[l],state=db[i][2][t],e=total(z.map((v,m)=>Math.abs(v-profiles[0][m])));
   return '<article><small style="color:'+color[l]+'">'+db[i][0]+'</small><br><b>'+value(total(z))+' '+u+'</b>'+
   '<p>Bin '+(b+1)+' &nbsp; '+value(z[b])+' '+u+'<br>'+(l===0?'Moving sensor &nbsp; 0 mg A<br>Exact bin integrals':'Profile error &nbsp; '+value(e)+' '+(j===8?"K":u)+'<br>Sensor A &nbsp; '+value(state[1])+' mg &nbsp; · &nbsp; '+state[0]+' cells')+'</p></article>'
 }).join("");
 $("history").textContent=fields[j].toUpperCase()+(j===8?"   ·   SPATIAL MEAN":"   ·   TOTAL");
 const delta=$("delta").checked;
 $("unit").textContent=(delta&&j===8?"K":u)+" vs time (s)";
 $("leftTime").textContent=delta?"128 s   ·   reversal":"0 s   ·   heating";
 $("midTime").textContent=delta?"192 s   ·   return":"128 s   ·   reversal";
 const histories=a.map(i=>{let h=db[i][2].map((_,k)=>total(profile(i,k,j)));return delta?h.slice(32).map(v=>v-h[32]):h});
 const vs=histories.flat(),lo=Math.min(...vs),hi=Math.max(lo+.02,Math.max(...vs)),y=v=>117-(v-lo)*99/(hi-lo);
 s=(delta?"":rect(76,13,480,110,"#132334"))+label(68,121,+lo.toPrecision(6))+label(68,22,+hi.toPrecision(6));
 for(let l of [1,2,0]){
   let h=histories[l],d="M76 "+y(h[0]);for(let v of h.slice(1))d+=(delta?"h30 V":"h15 V")+y(v);
   s+=graph(d,color[l],l===0?1.5:2,l===0?'stroke-dasharray="4 5" fill="none"':'fill="none"');
 }
 $("time").innerHTML=s+(delta&&t<32?"":graph('M'+x(delta?2*(t-32):t)+' 8v120','#e2e2e2',1));
}
let timer;
function stop(){clearInterval(timer);timer=null;$("play").textContent="Play"}
function goto(t){stop();$("pos").value=t;draw()}
function play(){
 if(timer){stop();return}
 if(+$("pos").value===64)goto(0);
 $("play").textContent="Pause";
 timer=setInterval(()=>{$("pos").stepUp();draw();if(+$("pos").value===64)stop()},4000/+$("speed").value);
}
$("play").onclick=play;$("start").onclick=()=>goto(0);$("turn").onclick=()=>goto(32);
$("speed").onchange=()=>{if(timer){stop();play()}};
for(let id of ["what","l","r","bin","delta"])$(id).oninput=draw;
$("pos").oninput=()=>goto(+$("pos").value);
function index(el,e){let z=el.getBoundingClientRect();return ((e.clientX-z.left)/z.width*1064-76)/15}
$("plot").onclick=e=>{$("bin").value=1+Math.floor(index($("plot"),e));draw()};
$("time").onclick=e=>goto(Math.round($("delta").checked?32+.5*index($("time"),e):index($("time"),e)));
$("csv").onclick=()=>{
 let j=+$("what").value,rows=["method,time_s,bin_1based,field,unit,value"];
 for(let i of selected())for(let t=0;t<=64;t++)profile(i,t,j).forEach((x,k)=>rows.push([db[i][1],t*4,k+1,fields[j],j===8?'degC':j===3?'J':'mg',x].join(',')));
 let a=document.createElement("a"); a.href=URL.createObjectURL(new Blob([rows.join("\n")+"\n"],{type:"text/csv"}));
 a.download="return-passage.csv";a.click();setTimeout(()=>URL.revokeObjectURL(a.href),2000);
};
draw();
</script>
</html>'''
with (D/'Conveyor.html').open('x',encoding='utf-8') as fp:
    fp.write(html.replace('__REPLACE__',json.dumps([results,list(ids)],separators=(',',':'),allow_nan=False)))
