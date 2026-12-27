"""Single-file offline diagnostic from already audited recordings."""
from collections import defaultdict
import csv
import hashlib
import json


def render(dest):
    data = defaultdict(list)
    hashes = {}
    for file in ('columns','chambers'):
        path = dest / (file+'.csv')
        hashes[path.name] = hashlib.sha256(path.read_bytes()).hexdigest()
        with path.open(encoding='utf8') as f:
            for r in csv.DictReader(f):
                if file=='columns':
                    k = '/'.join(r[c] for c in ['response','cells','hz','arm'])
                    fields = ['s','centre_C','top_C','mean_C','mass_kg','depth_m','condensed_m3',
                              'mean_support','gelatinized_kg','coagulated_kg','steam_kg']
                else:
                    k = '/'.join(r[c] for c in ['mode','hz'])
                    fields = ['s','pressure_Pa','gas_m3','temp_C','vapor_kg','out_vapor_kg','heat_J','work_J','spring_J']
                data[k].append([float(r[x]) for x in fields])
    payload=json.dumps([data,hashes],allow_nan=False,separators=(',',':')).replace('<',r'\u003c')
    with (dest/'Batter.html').open('x',encoding='utf8',newline='\n') as f:
        f.write(PAGE.replace('@@PAYLOAD@@',payload))


PAGE=r'''<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Gastronomica · Batter and pressure</title>
<style>
:root{color-scheme:dark;--ice:#6edbc7;--heat:#ffae67;--soft:#b8c3c5}
*{box-sizing:border-box}body{margin:0;background:#131517;color:#f2efe9;font:15px/1.55 system-ui,sans-serif;font-variant-numeric:tabular-nums}
main{max-width:1020px;margin:auto;padding:30px 4vw}header,.pair,nav,.small,.controls,.legend{display:flex;flex-wrap:wrap;align-items:center;gap:12px}
header,.small{justify-content:space-between;color:var(--soft)}
header{border-bottom:1px solid #383c40;padding-bottom:12px;font-size:13px}
strong{font-size:19px;color:#fff}b,label,summary{color:var(--heat)}
h1{font:clamp(30px,5vw,44px)/1.15 Georgia,serif;margin:25px 0 10px}
p{max-width:78ch;margin:8px 0 18px;color:var(--soft)}
label{display:grid;font-size:12px;letter-spacing:.03em;gap:4px;flex:auto}
button,select{border:1px solid #45484d;border-radius:6px;padding:9px 12px;font:14px system-ui;background:#212428;color:#f3f3f3;cursor:pointer}
button[aria-pressed=true]{background:var(--heat);color:#191719;border-color:var(--heat)}
section{background:#1b1f22;border-radius:9px;margin:16px 0;padding:16px}
.pair{margin-top:15px;gap:8px}.pair div{flex:auto;line-height:1.35;font-size:13px;color:var(--soft)}
output{display:block;font-size:clamp(18px,3vw,26px);color:white}
#first,.legend span:first-child{color:var(--ice)}#last,.legend span:last-child{color:var(--heat)}
canvas{display:block;width:100%;height:260px;touch-action:pan-y}
input{width:100%;accent-color:var(--heat);margin:0 0 15px}
code{overflow-wrap:anywhere}footer,small{color:var(--soft);font-size:13px}
details{margin:18px 0}summary{cursor:pointer}
@media(max-width:520px){main{padding:15px}section{padding:12px}canvas{height:215px}label{width:100%}button{font-size:13px;padding:8px}}
</style>
</head><body><main>
<header><strong>Gastronomica <b>Lab</b></strong><span>THE BRITISH KITCHEN &nbsp; / &nbsp; II</span></header>
<h1 id="title"></h1><p id="intro"></p>
<nav><button id="oven">Open column</button><button id="gas">Pressure chamber</button></nav>
<section>
<div class="controls"><label>Model and resolution<select id="model"></select></label><label>Recorded quantity<select id="field"></select></label><label id="diffLabel">Plot<select id="plot"><option>Both histories</option><option>Opened − closed</option></select></label></div>
<div class="pair"><div><span id="left"></span><output id="first"></output></div><div><span id="right"></span><output id="last"></output></div><div><span id="third"></span><output id="dif"></output></div></div>
<canvas id="curve" role="img" aria-label="Recorded values over elapsed seconds"></canvas>
<div class="small"><strong id="now"></strong><span id="stage"></span></div>
<input id="scrub" type="range" min="0" aria-label="Recorded sample">
<nav id="steps"></nav>
</section>
<p id="scope"></p>
<details><summary>Source checksums and conventions</summary>
<p>Each time point comes from a CSV row. Lines join samples. Values are rounded for display. The geometry closes over condensed matter and open space. Support is the cell mean of the chosen resistance proxy. Steam counts only the vented steam component of the water loss.</p>
<p>The separate chamber has one millilitre of initial gas. Its ideal dry air shares a finite water inventory with the liquid supply. Absolute pressure includes both dry air and vapour. The compliant and rigid chambers start at the same ambient pressure.</p>
<div id="source"></div></details>
<footer>Experimental model · No assessment of food safety or suitability for consumption.<br>Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.</footer>
</main><script>
"use strict";
const [data,hashes]=@@PAYLOAD@@;
const el=id=>document.getElementById(id), put=(id,v)=>el(id).textContent=v;
const fields=[
 [["Centre","°C",1],["Top cell","°C",1],["Mean temperature","°C",1],["Total mass","g",1e3],["Depth","mm",1e3],["Condensed volume","mL",1e6],["Support proxy","%",100],["Gelatinised starch","g",1e3],["Coagulated protein","g",1e3],["Vented steam","g",1e3]],
 [["Pressure","kPa",.001],["Gas volume","mL",1e6],["Temperature","°C",1],["Water vapour","mg",1e6],["Vapour discharged","mg",1e6],["Net heat","J",1],["Atmospheric work","mJ",1e3],["Elastic storage","mJ",1e3]]
];
const models={HEAT_SET:"Heat-set proxy",LOCKED:"Held volume",RELAXED:"Relaxed",dry:"Dry piston",wet:"Wet piston",limited:"Finite droplet",elastic:"Spring piston",rigid:"Rigid, sealed",release:"Rigid, vent once"};
const fmt=x=>Math.abs(x)<5e-12?"0":Math.abs(x)<.001?x.toExponential(3):x.toFixed(4);
let mode=0,a,b,unit,idx,scale;
const s=el("scrub"), canvas=el("curve"), sel=el("model");
for(const [key,value] of Object.entries(hashes)){
 const p=document.createElement("p"),code=document.createElement("code");
 p.textContent=key+" · SHA-256 ";code.textContent=value;p.append(code);el("source").append(p)
}
function setMode(m){
 mode=m;
 put("title",m?"Where does the pressure go?":"How far does the door disturbance travel?");
 put("intro",m?"An isolated gas chamber approaches an 80 °C reservoir, then cools towards 20 °C. Compare constraints on the same initial gas volume.":"Two slabs share the same recorded boundary history until the second door opening. The shaded interval marks the extra 20 seconds of ventilation.");
 put("scope",m?"This is a component test. A rigid chamber can sustain a pressure difference that a real wall might relieve. No failure or collapse law is assigned to the batter.":"The oven traces drive each slab in one direction. Geometry changes the next transport step. Open pores store no pressurised gas. The results cannot predict rise or collapse.");
 el("oven").setAttribute("aria-pressed",!m);el("gas").setAttribute("aria-pressed",!!m);
 el("diffLabel").style.display=m?"none":"grid";
 sel.replaceChildren(); el("field").replaceChildren();
 for(const k of Object.keys(data)){
   const [v,n,h,t]=k.split("/");
   if(m?h!==undefined:t!=="closed")continue;
   sel.add(new Option(models[v]+" · "+(m?n:h)+" Hz"+(m?"":" · "+n+" cells"),m?k:[v,n,h].join("/")))
 }
 sel.value=m?"release/4":"HEAT_SET/16/4";
 for(const [name] of fields[m])el("field").add(new Option(name));
 el("plot").selectedIndex=m?0:1;
 choose(m?180:543);
}
function choose(time){
 const key=sel.value;
 a=data[key+(mode?"":"/closed")];b=mode?null:data[key+"/opened"];
 s.max=a.length-1;s.value=a.findIndex(r=>r[0]===time);
 el("steps").replaceChildren();
 const jump=mode?[[0,"Start"],[180,"Heated"],[360,"Cooled"]]:[[0,"Start"],[480,"Door opens"],[500,"Door closes"],[1200,"End"]];
 if(key.startsWith("release/"))jump.splice(2,0,[181,"After vent"]);
 if(!mode){
  const ix=a.reduce((z,r,i)=>b[i][1]-r[1]<b[z][1]-a[z][1]?i:z,0);
  jump.splice(3,0,[a[ix][0],"Largest centre deficit"]);
 }
 for(const [q,name] of jump){
  const btn=document.createElement("button");btn.textContent=name;btn.onclick=()=>{s.value=mode&&q===181?181:a.findIndex(r=>r[0]===q);draw()};el("steps").append(btn)
 }
 draw()
}
function draw(){
 idx=el("field").selectedIndex+1;
 [,unit,scale]=fields[mode][idx-1];
 const j=+s.value,t=a[j][0], av=a[j][idx]*scale, bv=mode?0:b[j][idx]*scale, diff=!mode&&el("plot").selectedIndex===1;
 const deltaUnit=unit==="°C"?"K":unit==="%"?"pp":unit;
 put("left",mode?"Chamber":"Closed");put("first",fmt(av)+" "+unit);
 put("right",mode?"Initial":"Opened");put("last",fmt(mode?a[0][idx]*scale:bv)+" "+unit);
 put("third",mode?"From initial":"Opened − closed");put("dif",fmt(mode?av-a[0][idx]*scale:bv-av)+" "+deltaUnit);
 put("now",t+" s");
 put("stage",mode?(j===181&&t===180?"After vent":t<=180?"Heating":"Cooling"):t<480?"Common history":t<500?"Door open":"After closure");
 const ctx=canvas.getContext("2d"),w=canvas.clientWidth,h=canvas.clientHeight,d=devicePixelRatio||1;
 canvas.width=w*d;canvas.height=h*d;ctx.scale(d,d);
 const x0=78,x1=w-18,y0=30,y1=h-27;
 const curves=diff?[a.map((r,i)=>(b[i][idx]-r[idx])*scale)]:[a.map(r=>r[idx]*scale)];
 if(!mode&&!diff)curves.push(b.map(r=>r[idx]*scale));
 const yy=curves.flat();let lo=Math.min(...yy),hi=Math.max(...yy);
 if(hi-lo<1e-9){lo-=.5;hi+=.5}
 const total=a[a.length-1][0],X=v=>x0+(x1-x0)*v/total,Y=v=>y1-(y1-y0)*(v-lo)/(hi-lo);
 ctx.font="12px system-ui";ctx.textAlign="right";ctx.fillStyle="#d5dee0";ctx.fillText(diff?deltaUnit:unit,x0-10,17);
 const line=(x,y,u,v,c)=>{ctx.beginPath();ctx.strokeStyle=c;ctx.moveTo(x,y);ctx.lineTo(u,v);ctx.stroke()};
 for(let i=0;i<=4;i++){
   const val=lo+i*(hi-lo)/4,y=Y(val);
   line(x0,y,x1,y,"#404649");ctx.fillText(Math.abs(val)<1e-12?"0":Number(val.toPrecision(4)).toString(),x0-10,y+4);
   ctx.textAlign="center";ctx.fillText(String(i*total/4),X(i*total/4),y1+18);ctx.textAlign="right"
 }
 ctx.fillStyle="#ffae6727";ctx.fillRect(mode?x0:X(480),y0,mode?X(180)-x0:X(500)-X(480),y1-y0);
 if(lo<0&&hi>0)line(x0,Y(0),x1,Y(0),"#84888c");
 line(X(t),y0,X(t),y1,"#eee");
 curves.forEach((arr,i)=>{
  const c=diff?"#dddde5":i?"#ffae67":"#6edbc7";
  ctx.strokeStyle=c;ctx.lineWidth=2;ctx.beginPath();if(i)ctx.setLineDash([5,4]);
  arr.forEach((q,k)=>ctx.lineTo(X(a[k][0]),Y(q)));ctx.stroke();ctx.setLineDash([]);
  ctx.beginPath();ctx.arc(X(t),Y(arr[j]),4,0,2*Math.PI);ctx.fillStyle=c;ctx.fill();
 });
}
canvas.onclick=e=>{
 const target=(e.offsetX-78)/(canvas.clientWidth-96)*a[a.length-1][0];
 s.value=a.reduce((z,r,i)=>Math.abs(r[0]-target)<Math.abs(a[z][0]-target)?i:z,0);
 draw();
};
el("oven").onclick=()=>setMode(0);el("gas").onclick=()=>setMode(1);
sel.onchange=()=>choose(a[+s.value][0]);s.oninput=draw;el("field").onchange=draw;el("plot").onchange=draw;
window.addEventListener("resize",draw);setMode(0)
</script></body></html>
'''
