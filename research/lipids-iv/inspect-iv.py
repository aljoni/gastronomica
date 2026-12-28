"""Build the offline shared-route inspector. python3 -IB inspect-iv.py STUDY NEW.html"""
import argparse
import base64
import gzip
import hashlib
import json
import math
from pathlib import Path
import zlib

HEAD = {
    'network': 'id,time_s,x,y,z,region,T_C,retained_mg,mobile_mg,p_Pa,fx_mg_s,fy_mg_s,fz_mg_s,west_mg,east_mg',
    'network-totals': 'id,time_s,mean_C,plate_C,retained_g,mobile_g,storedW_g,storedE_g,west_g,east_g,pressureW_Pa,pressureE_Pa,residual_J'
}
CASES = ('marbled','blocked','cap','base')


def load(directory):
    archive={}
    books={}
    for name in ('network-totals','network'):
        grid = name=='network'
        count = 768 if grid else 1
        raw = directory/(name+'.csv')
        compressed = directory/(name+'.csv.gz')
        if raw.exists()==compressed.exists():
            raise ValueError('Supply one input for '+name)
        identity=hashlib.sha256()
        parts=[]
        rows=0
        with (raw.open('rb') if raw.exists() else gzip.open(compressed,'rb')) as stream:
            header=stream.readline()
            if header.decode('ascii').rstrip() != HEAD[name]:
                raise ValueError('Unexpected header '+name)
            parts.append(header)
            identity.update(header)
            for b in stream:
                identity.update(b)
                data=b.decode('ascii').rstrip().split(',')
                cid,rem=divmod(rows,count*181)
                minute,i=divmod(rem,count)
                if cid>=len(CASES) or data[0]!=CASES[cid] or int(data[1])!=minute*60:
                    raise ValueError('Unexpected order or time at '+name+' row '+str(rows))
                values=[float(v) for v in data[2:]]
                if len(values)!=(13 if grid else 11) or not all(map(math.isfinite,values)):
                    raise ValueError('Invalid fields')
                if not grid:
                    books[cid,minute]=[values[j]*1000 for j in (2,3,6,7)]
                else:
                    if values[0:3]!=[i%12,i//12%8,i//96] or data[5] not in ('0','1'):
                        raise ValueError('Unexpected coordinates or region')
                    if i==0:
                        sums=[0.]*4
                    for k,j in enumerate((5,6,11,12)):
                        if values[j]<0:
                            raise ValueError('Negative mass')
                        sums[k]+=values[j]
                    if i==767 and max(abs(a-z) for a,z in zip(sums,books[cid,minute]))>1e-4:
                        raise ValueError('Stocks or discharge disagree')
                if not grid or minute%10==0:
                    parts.append(b)
                rows+=1
        if rows!=count*len(CASES)*181:
            raise ValueError('Incomplete study')
        data=b''.join(parts)
        archive['network-slices' if grid else name]=dict(hash=hashlib.sha256(data).hexdigest(),
            original=identity.hexdigest(),payload=base64.b64encode(zlib.compress(data,6)).decode('ascii'))
    return archive


PAGE = r'''<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Lipids IV · Gastronomica</title><style>
:root{--page:#f3f1e8;--card:#fffef9;--ink:#122f2e;--dim:#50685e;--rule:#d2d9cf;--a:#006c61;--b:#af481c;--gold:#f9d28b}
*{box-sizing:border-box}
body{margin:0;color:var(--ink);background:var(--page);font:14px/1.4 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;font-variant-numeric:tabular-nums}
main{max-width:1340px;margin:auto;padding:20px clamp(12px,3vw,44px) 48px}
header,.row,.bar,.controls,.pick,nav,.brand,.probe,.stats,.key,.pair,.row label,.cap{display:flex;align-items:center;gap:9px}
header,.row,.controls,.probe,.cap{justify-content:space-between;flex-wrap:wrap}
.brand,.kicker{font-size:11px;letter-spacing:.17em;font-weight:730;color:var(--a);text-transform:uppercase}
.kicker{color:var(--b);margin:0 0 3px}
h1{font:bold clamp(30px,3.8vw,48px)/1.12 Georgia,serif;letter-spacing:-.043em;margin:4px 0}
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
a{color:var(--a);font-weight:650}#method{margin:10px 0;color:var(--dim)}
.controls .key{flex-wrap:wrap}#modes{gap:7px}details{overflow-wrap:anywhere}
.ratio{background:#e6eae4;border-radius:3px;overflow:hidden;margin:6px 0 3px;height:6px}.ratio div{height:100%;background:var(--hue)}
@media(max-width:540px){.stats{display:grid;grid-template-columns:1fr 1fr}.pick b{display:none}.controls .key{margin:5px 0}.reading{line-height:1.8}.pair{gap:14px}#sample{display:none}.bar{gap:5px}}
</style></head><body><main>
<header><div><div class="brand"><svg width="26" height="22" viewBox="0 0 26 22" aria-hidden="true"><path fill="#006c61" d="M0 6l13-5 13 5-13 5z"/><path stroke="#af481c" stroke-width="2" fill="none" d="M1 10l12 5 12-5M1 15l12 5 12-5"/></svg> Gastronomica　/　Lipids IV</div>
<h1>Where does the <i>oil</i> go?</h1></div>
<aside><div class="kicker">Conditional predictions</div>Pressure, storage and release in a supported 3D block. No physical validation. <a href="Receiver.html">Follow the oil onto the tray ↗</a></aside></header>
<p id="loading">Unpacking local numerical records…</p>
<div id="app" hidden>
<div class="controls"><nav id="modes"><button id="pressure">Pressure</button><button id="west">Origins · West</button><button id="east">Origins · East</button><button id="compare">Cap vs base</button></nav><div class="key"><button id="swap">Swap A/B</button><button id="csv">↓ Export A/B</button><button id="point">↓ Probe CSV</button></div></div>
<p id="scope" class="fine"></p>
<div class="bar"><button id="play">Play</button><button id="prev" aria-label="Previous sample">−</button><button id="next" aria-label="Next sample">+</button><span id="clock"></span>
<input id="time" type="range" min="0" value="0" aria-label="Recorded time"><span id="sample"></span></div>
<div class="row" id="choices"><label>Field <select id="field"></select></label><label id="plane">Cut plane <select id="axis"><option value="1">XZ</option><option value="0">YZ</option><option value="2">XY</option></select></label>
<label id="mesh"><input type="checkbox" id="grid" checked>Grid</label><div id="legend" class="key"></div></div>
<div id="probe"></div>
<div class="grid" id="panels"></div>
<section><div class="row"><h2>Predicted histories</h2><div class="key"><b>━ A</b><b>┄ B</b></div></div>
<div class="grid track" style="margin:8px 0" id="traces"></div>
<div class="fine">Select a trace to seek to the nearest ten-minute sample. Steps hold recorded values. System records every minute, cell records every ten minutes. Playback advances two field samples per second.</div></section>
<details id="account"><summary>Source shares, well storage and specimen totals</summary><div id="ledger"></div></details>
<details><summary>Methods, interpretation and source files</summary><div id="method"></div><div id="files"></div></details>
</div></main>
<script>
'use strict';
const payload=__DATA__;
const $=id=>document.getElementById(id);
const raw={},sizes=[12,8,8],letters='XYZ',cursor=[5,3,3];
const defaultPalette=['#23486b','#27878c','#98b99a','#f4d37c','#da7339','#982937'],signedPalette=['#006c91','#83c4d4','#e8eae4','#e8b581','#af481c'];
let palette=defaultPalette;
const ink='#122f2e',muted='#546c63',hues=['#006c61','#af481c'],regions={'0':'#547f75','1':'#f4c666'},label=r=>r.region==='0'?'Background':'Deposit';
const fmt=(n,d=3)=>n!==0 && Math.abs(n)<10**(1-d)?n.toExponential(2):n.toFixed(d);
const tLabel=t=>[Math.floor(t/3600),Math.floor(t/60)%60,t%60].map(x=>String(x).padStart(2,'0')).join(':');
const ids=['A','B'],cases=()=>ids.map(a=>$('pick'+a).value),choice=(v,t)=>'<option value="'+v+'">'+t+'</option>';
const q=(k,label,unit)=>({k,label,unit}),phase=q('region','Initial layout','');
const mode={fields:[
 q('p_Pa','Gauge pressure','Pa'),q('T_C','Temperature','°C'),phase,q('retained_mg','Retained oil','mg'),q('mobile_mg','Mobile oil','mg'),
 q('west_mg','Source → West','mg'),q('east_mg','Source → East','mg'),q('fx_mg_s','Flow · +X','mg/s'),q('fy_mg_s','Flow · +Y','mg/s'),q('fz_mg_s','Flow · +Z','mg/s')],
 traces:[q('west_g','West delivered','g'),q('pressureW_Pa','West pressure','Pa'),q('east_g','East delivered','g'),q('pressureE_Pa','East pressure','Pa'),q('storedW_g','West storage','g'),q('storedE_g','East storage','g'),q('mean_C','Mean temperature','°C'),q('plate_C','Plate temperature','°C'),q('retained_g','Retained','g'),q('mobile_g','Mobile','g'),q('residual_J','Energy residual','J')],
 times:Array.from({length:19},(_,i)=>600*i),rows:{},profiles:{},ranges:{}};
const params={marbled:'Dispersed deposits · Reference outlets',blocked:'Dispersed deposits · West conductance at 2% from 60 to 120 min',base:'Deposit layer on bottom · Reference outlets',cap:'Deposit layer on top · Reference outlets'};
let timer=null,t;
const idx=()=>cursor[0]+12*(cursor[1]+8*cursor[2]);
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
 const times=m.profiles[r.id]??={};(times[r.time_s]??=[])[index]=r;
 for(const {k} of m.fields)if(k!=='region'){
  const v=r[k],b=m.ranges[k]??=[Infinity,-Infinity];b[0]=Math.min(b[0],v);b[1]=Math.max(b[1],v);
 }
}
const addHistory=(m,r)=>{(m.rows[r.id]??=[]).push(r)};
function save(name,blob){const a=document.createElement('a');a.href=URL.createObjectURL(blob);a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(a.href),30000)}
function exportRows(probe){
 const rows=[];cases().forEach((id,j)=>{
 const values=probe?mode.times.map(s=>mode.profiles[id][s][idx()]):mode.rows[id];
 for(const r of values)rows.push({arm:ids[j],...r})});
 save('Lipids-IV-'+(probe?'probe':'histories')+'.csv',new Blob([[Object.keys(rows[0]),...rows.map(r=>Object.values(r))].map(r=>r.join(',')).join('\n')+'\n'],{type:'text/csv'}));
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
 $('legend').innerHTML=f===phase?Object.entries(regions).map(([k,v])=>'<i class="swatch" style="background:'+v+'"></i>'+(k==='0'?'Background':'Deposit')).join(' '):
 fmt(mode.ranges[f.k][0],3)+' <i style="width:112px;height:10px;border-radius:3px;background:linear-gradient(90deg,'+palette+')"></i> '+fmt(mode.ranges[f.k][1],f.unit==='°C'||f.unit==='Pa'?1:3)+' '+f.unit+' · shared';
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
function panel(id,c){
 const r=mode.rows[c].find(v=>v.time_s===t),rows=mode.profiles[c][t],p=rows[idx()];
 $('params'+id).textContent=params[c];
 $('stats'+id).innerHTML=stats([['Mean',r.mean_C,'°C',2],['Mobile',r.mobile_g,'g'],['Out · West',r.west_g,'g'],['Out · East',r.east_g,'g']]);
 slice(id,rows);block(id,rows);
 const fk=field().k,caught=fk==='west_mg'||fk==='east_mg',end=fk==='east_mg'?'East':'West';
 const total=end==='West'?r.west_g:r.east_g,share=total>0?p[fk]/total/10:null;
 let note='<b>'+label(p)+' · cell '+idx()+'</b>　'+fmt(p.T_C,2)+' °C　·　'+fmt(p.p_Pa,2)+' Pa gauge<br>Retained '+fmt(p.retained_mg)+' mg　·　Mobile '+fmt(p.mobile_mg)+' mg<br>';
 note+='From this source　<b>West '+fmt(p.west_mg)+' mg　·　East '+fmt(p.east_mg)+' mg</b>';
 if(caught) note+='<br>Share of the '+end+' outlet　'+(share===null?'No collection yet':fmt(share)+'%');
 if(fk.endsWith('_mg_s'))note+='<br>Last solver step at this cell　'+field().label+'　<b>'+fmt(p[fk],5)+' mg/s</b>';
 $('reading'+id).innerHTML=note.replace(/ (mg|°C|Pa|g)(?=[^a-zA-Z]|$)/g,'&nbsp;$1');
}
const traces=mode.traces.concat(mode.fields.filter(f=>f!==phase).map(f=>({...f,local:true,label:'Cell · '+f.label})));
function trace(i){
 const f=traces[$('trace'+i).selectedIndex],arrays=cases().map(id=>f.local?mode.times.map(s=>mode.profiles[id][s][idx()]):mode.rows[id]);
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
  g.beginPath();let last;for(const r of a){if(last!==undefined)g.lineTo(x(r.time_s),last);last=y(r[f.k]);g.lineTo(x(r.time_s),last)}g.stroke();
  const v=a.find(r=>r.time_s===t)[f.k];g.setLineDash([]);g.fillStyle=hues[j];g.beginPath();
  g.arc(x(t),y(v),j?3.5:6,0,2*Math.PI);g.fill();return v
 });
 const delta=now[1]-now[0];
 $('numbers'+i).textContent='A '+fmt(now[0])+'　B '+fmt(now[1])+'　B − A '+(delta>0?'+':'')+fmt(delta)+' '+f.unit;
 g.canvas.onclick=e=>{seek(Math.round((e.offsetX-69)/(w-82)*(mode.times.length-1)))};
}
const table=(head,rows)=>'<div class="scroll"><table><tr>'+head.map(h=>'<th>'+h+'</th>').join('')+'</tr>'+rows.map(v=>'<tr>'+v.map(x=>'<td>'+x+'</td>').join('')+'</tr>').join('')+'</table></div>';
function ledger(){
 if(!$('account').open)return;
 const cs=cases(),rs=cs.map(c=>mode.rows[c].find(r=>r.time_s===t));
 const rows=[];
 for(const [j,c] of cs.entries())for(const region of ['0','1']){
  const group=mode.profiles[c][t].filter(r=>r.region===region);
  const west=group.reduce((s,r)=>s+r.west_mg,0),east=group.reduce((s,r)=>s+r.east_mg,0);
  const pct=(sum,total)=>total>0?fmt(sum/total/10)+'%':'—';
  rows.push([ids[j]+' · '+c+' / '+label(group[0]),group.length,fmt(west/1000,5),pct(west,rs[j].west_g),fmt(east/1000,5),pct(east,rs[j].east_g)]);
 }
 $('ledger').innerHTML=table(['Origin','Cells','West g','West share','East g','East share'],rows)
  +'<p class="fine">Shares refer to the cumulative outlet totals. A dash indicates zero collection. Oil still held by a well is outside the delivered total.</p>'
  +table(['System at '+t+' s','A','B'],Object.keys(rs[0]).map(k=>[k,...rs.map(r=>r[k])]));
}
function draw(){
 t=mode.times[+$('time').value];$('clock').textContent=tLabel(t);$('sample').textContent='Sample '+(1+Number($('time').value))+' / '+mode.times.length;
 for(const el of $('probe').querySelectorAll('input')){const j=+el.dataset.index;
  el.value=cursor[j];
  el.nextElementSibling.textContent=el.value;
 }
 palette=field().k.endsWith('_mg_s')?signedPalette:defaultPalette;
 for(const [btn,k] of [['west','west_mg'],['east','east_mg'],['pressure','p_Pa']])$(btn).setAttribute('aria-pressed',String(field().k===k));
 legend();cases().forEach((c,j)=>panel(ids[j],c));trace(0);trace(1);ledger()
}
function stop(){clearInterval(timer);timer=null;$('play').textContent='Play'}
function seek(i){stop();$('time').value=i;draw()}
function setup(){
 $('method').textContent='A 120 × 80 × 80 mm supported numerical specimen at 55 °C starts with all oil conditionally molten. It is heated in a 90 °C environment with a finite plate. The 768 cells exchange heat and mobile liquid along shared faces. The well network and access law are hypotheses. Pressure is gauge. Positive flow means transfer toward the positive-axis neighbour. Values are from the last solver step at each sample and exclude wall discharge. Zero at the initial instant means no preceding step. Origin fields estimate how much of the collected oil came from each initial voxel, with numerical mixing. They do not identify trajectories or the source of every drop still in the mobile inventory. The separate tray study resolves source classes only. No tissue deformation, aqueous transport, food safety or empirical accuracy is established. Cell indices start at zero, Z increases upwards, pitch 10 mm. Cut blocks retain cells up to and including the selected plane. Shared field scales cover the four histories. Select West or East to inspect all contributing sources, or probe a single original cell and read its contributions to both outlets. The source CSV below contains all four grids at 10-minute intervals selected verbatim from the full network.csv records. SHA-256 values refer to the decoded CSV files.';
 $('scope').textContent='Fixed 3D specimen   ·   10 mm cells   ·   recorded every 10 min. Select a cell on either section to follow its contribution to both outlets.';
 $('field').innerHTML=mode.fields.map((f,i)=>choice(i,f.label)).join('');
 $('probe').innerHTML=letters.split('').map((l,j)=>'<label>'+l+'<input aria-label="Probe '+l+'" type="range" min="0" data-index="'+j+'" max="'+(sizes[j]-1)+'"><b></b></label>').join('')+'<span class="fine">Two linked probes</span>';
 for(const el of $('probe').querySelectorAll('input'))el.oninput=()=>{cursor[el.dataset.index]=+el.value;draw()};
 for(const [j,l] of ids.entries()){
  const sel=$('pick'+l);sel.innerHTML=Object.keys(mode.rows).map(c=>choice(c,c)).join('');
  sel.value=j?'blocked':'marbled';sel.onchange=draw;
  const pick=$('trace'+j);pick.innerHTML=traces.map(({label,unit},i)=>choice(i,label+' ('+unit+')')).join('');
  pick.selectedIndex=j;pick.onchange=()=>trace(j);
 }
 const activate=(k,left,right)=>{$('field').selectedIndex=mode.fields.findIndex(f=>f.k===k);
  $('trace0').selectedIndex=traces.findIndex(f=>f.k===left);$('trace1').selectedIndex=traces.findIndex(f=>f.k===right);draw()};
 $('west').onclick=()=>activate('west_mg','west_g','west_mg');
 $('east').onclick=()=>activate('east_mg','east_g','east_mg');
 $('pressure').onclick=()=>activate('p_Pa','west_g','pressureW_Pa');
 $('compare').onclick=()=>{$('pickA').value='cap';$('pickB').value='base';activate('west_mg','west_g','east_g')};
 $('time').max=18;seek(9);
}
async function boot(){
 if(!window.DecompressionStream)throw Error('Open in a browser with DecompressionStream support.');
 await read('network-totals',r=>addHistory(mode,r));
 await read('network-slices',r=>addFrame(mode,r,r.x+12*(r.y+8*r.z)));
 for(const {k} of mode.fields)if(k.endsWith('_mg_s')){
  const span=Math.max(...mode.ranges[k].map(Math.abs));mode.ranges[k]=[-span,span];
 }
 $('files').insertAdjacentHTML('beforeend','<p><b>Full network.csv, 60 s cadence, decompress study/network.csv.gz</b><br><code>'+payload['network-slices'].original+'</code></p>');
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
 setup();window.addEventListener('resize',draw)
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
