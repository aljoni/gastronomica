#!/usr/bin/env python3
"""Export a local inspector. Run python3 labs/kitchen/egg.py EGG_RECORDINGS NEW.html."""
import argparse
import csv
import hashlib
import io
import json
import math
from pathlib import Path

ARMS = ['dry', 'thin', 'deep', 'bacon', 'ratio']
MODELS = ['contact', 'pinned', 'open']
ZONES = ['thin', 'thick', 'support', 'interface', 'yolk']


def require(ok, message):
    if not ok:
        raise ValueError(message)


def schedule(step):
    for t in range(0, 261, step):
        yield t, 'pan' if t <= 200 else 'rack'
        if t == 200:
            yield t, 'lift'


def number(row, key):
    x = float(row[key])
    require(math.isfinite(x), 'Invalid ' + key)
    return x


def load(folder):
    hashes = {}

    def read(name):
        with (folder / (name+'.csv')).open('rb') as stream:
            raw = stream.read(16_000_001)
        require(len(raw) <= 16_000_000, name+' exceeds 16 MB')
        hashes[name] = hashlib.sha256(raw).hexdigest()
        rows = csv.DictReader(io.StringIO(raw.decode('ascii')), strict=True)
        require(rows.fieldnames and len(set(rows.fieldnames)) == len(rows.fieldnames),
                'Invalid header in '+name)
        for row in rows:
            require(None not in row and None not in row.values(), 'Invalid row in '+name)
            yield row

    arms, fingerprints = {}, set()
    for row in read('admission'):
        a = row['arm']
        require(a in ARMS and a not in arms and int(row['cells']) == 40 and
                number(row, 'plate_s') == 720 and number(row, 'plate_C') == 184, 'Unexpected admission')
        fingerprints.add(bytes.fromhex(row['egg_sha256']))
        g = 1000*(number(row,'charge_kg') + number(row,'receiver_lipid_kg'))
        require(g >= 0 and number(row,'receiver_water_kg') == 0, 'Unexpected donor')
        arms[a] = dict(donor=g, controls=[[] for _ in MODELS], zones=[])
    require(set(arms) in (set(ARMS), set(ARMS[:-1])) and len(fingerprints) == 1 and
            len(next(iter(fingerprints))) == 32, 'Expected matched specimens across four primary histories')

    clock = list(schedule(1))
    for row in read('balance'):
        arm, model = arms[row['arm']], MODELS.index(row['variant'])
        series = arm['controls'][model]
        t, phase = int(row['elapsed_s']), row['phase']
        require(len(series) < len(clock) and clock[len(series)] == (t,phase) and
                number(row,'kitchen_s') == t+720, 'Unexpected oil clock')
        g = [1000*number(row,k+'_kg') for k in ['pan','surface','pore']]
        require(min(g) >= 0 and abs(sum(g)-arm['donor']) < 1e-9 and
                (g[1] == 0 or (phase != 'pan' and model != 0)) and (model == 2 or g[2] == 0),
                'Oil ownership mismatch')
        require(abs(number(row,'residual_kg')) < 1e-11 and abs(number(row,'residual_J')) < 1e-5
                and abs(number(row,'oil_error_kg')) < 1e-12, 'Excessive recorded residual')
        series.append(g)
    require(all(len(c) == len(clock) for a in arms.values() for c in a['controls']), 'Incomplete oil history')

    # Preserve the two different states at 200 s. Profiles are only recorded for the open variant.
    samples = list(schedule(10))
    accum = {(a,t,p): {} for a in arms for t,p in samples}
    for row in read('profiles'):
        block = accum[row['arm'], int(row['elapsed_s']), row['phase']]
        col, i = row['column'], int(row['cell'])
        require(col in ('thin','thick','dome') and 0 <= i < 40 and (col,i) not in block,
                'Duplicate or unknown cell')
        zone = col if col != 'dome' else ('support' if i < 5 else 'interface' if i == 5 else 'yolk')
        require(row['origin'] == ('white' if col != 'dome' else zone), 'Unexpected cell origin')
        temp, m, w, protein, den, gel, products = [number(row,k) for k in
            ('temp_C','mass_kg','water_kg','coagulable_kg','denatured','set','maillard_kg')]
        require(0 <= temp <= 280 and 0 <= w <= m and 0 < protein <= m and
                0 <= gel <= den <= 1 and 0 <= products <= m, 'Unexpected cell state')
        block[col,i] = (zone,(m,temp*m,protein,den*protein,gel*protein,w,products))
    for (a,t,phase), block in accum.items():
        require(len(block)==120, 'Incomplete profile')
        zones = []
        for z in ZONES:
            m,h,p,d,s,w,b = map(math.fsum,zip(*(v for k,v in block.values() if k==z)))
            zones.append([h/m,100*d/p,100*s/p,1000*w,1e9*b])
        arms[a]['zones'].append(zones)
    return json.dumps([arms,hashes],allow_nan=False,separators=(',',':'))


PAGE = r"""<!doctype html>
<html lang="en-GB"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'">
<title>Gastronomica · What leaves the pan?</title>
<style>
*{box-sizing:border-box}
:root{color-scheme:dark;--hot:#ffb26b;--muted:#adb9c0;--rule:#333b41}
body{margin:auto;padding:clamp(12px,2.6vw,34px);max-width:1320px;background:#111518;color:#f7f3ea;font:14px/1.45 system-ui,sans-serif;font-variant-numeric:tabular-nums}
header,.row,nav{display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap}
header{padding-bottom:12px;border-bottom:1px solid var(--rule)}
strong{letter-spacing:.11em;font-size:11px;text-transform:uppercase;color:var(--hot)}
h1{letter-spacing:-.03em;font:normal clamp(31px,4vw,46px)/1.12 Georgia,serif;margin:18px 0 6px}
h2{font-size:16px;font-weight:570;margin:0}
small,details,footer,p{color:var(--muted);font-size:13px}
p{margin:7px 0 0}
nav{margin:14px 0 10px;background:#111518f7;position:sticky;top:0;z-index:2;padding:9px 0}
output{width:155px;color:var(--hot);font-weight:650}
input{flex:1;min-width:100px;accent-color:var(--hot)}
button,select{background:#292f34;border:1px solid #465058;color:inherit;font:inherit;cursor:pointer;border-radius:6px;padding:5px 9px}
button:hover,select:hover{border-color:var(--hot)}
:focus-visible{outline:2px solid var(--hot);outline-offset:2px}
section{background:#191e22;border:1px solid var(--rule);border-radius:11px;padding:16px;margin-bottom:12px}
.grid{display:grid;grid-template-columns:minmax(0,1.2fr) minmax(448px,1fr);align-items:center;gap:20px}
.key{display:flex;flex-wrap:wrap;gap:6px 14px;font-size:12px;margin:7px 0}
.key span:before{content:"";display:inline-block;vertical-align:middle;width:16px;border-top:2px solid;margin-right:5px}
svg{display:block;width:100%;height:176px;cursor:crosshair;touch-action:pan-y}
table{width:100%;border-collapse:collapse;font-size:13px}
th,td{padding:6px 3px;text-align:right;border-bottom:1px solid #2a3236}
th:first-child{text-align:left;font-weight:500}
thead th{font-size:12px;color:var(--muted);font-weight:450}
th button{font-size:inherit;background:none;border:none;padding:0;text-align:left}
th button:hover{text-decoration:underline}
tr.active{background:#302a24;color:var(--hot)}
#arms tr:last-child.challenge{border-top:2px solid #52606a}
#methods,footer{margin-top:13px} summary{cursor:pointer}code{overflow-wrap:anywhere}
@media(max-width:940px){.grid{display:block}table{margin-top:7px}}
@media(max-width:550px){body{padding:8px}section{padding:10px}th,td,thead th{font-size:11px;padding:6px 2px}
nav{font-size:12px;gap:5px}nav button{padding:4px 6px}output{width:134px}input{min-width:35%}svg{height:155px}
.key{font-size:11px;gap:4px 9px}h2{font-size:15px}select{font-size:12px}.row{gap:5px}}
</style>
<header><strong>Gastronomica &nbsp; / &nbsp; The British Kitchen</strong><small>Egg study &nbsp; · &nbsp; Offline inspector</small></header>
<h1>What leaves the pan?</h1>
<p>One egg preparation, four plate histories. Follow the added or rendered lipid separately from native egg fat.
Open pores are an experimental sensitivity case. Physical uptake remains unverified.</p>
<nav aria-label="Shared experiment cursor">
<output id="moment" for="cursor"></output>
<input id="cursor" aria-label="Profile sample" type="range" min="0" max="27">
<button data-i="0">Start</button><button data-i="20">Before lift</button><button data-i="21">After lift</button><button data-i="27">Rack end</button>
</nav>
<section>
<div class="row"><h2 id="oilTitle"></h2><select id="model" aria-label="Oil pathway"></select></div>
<div class="grid"><div><div class="key" id="oilKey"></div><svg id="oil" aria-label="Oil inventories in grams over time"></svg></div>
<div><table aria-label="Plate histories in grams"><thead><tr><th>History</th><th>Donor g</th><th>Pan g</th><th>Surface g</th><th>Pore g</th></tr></thead><tbody id="arms"></tbody></table>
<p>Choose a history to link all panels. At lift, the pan transfers a surface coat to the egg. Shrinking pores can return oil to this coat. The ratio trial adds a fifth case.</p></div></div>
</section>
<section>
<div class="row"><h2 id="pairTitle"></h2><small>Surface + pore oil &nbsp;·&nbsp; g</small></div>
<div class="grid"><div><div class="key" id="pairsKey"></div><svg id="pairs" aria-label="Attached oil by pathway in grams"></svg></div>
<div><table aria-label="Matched pathways in grams"><thead><tr><th>Pathway</th><th>Surface g</th><th>Pore g</th><th>Total g</th></tr></thead><tbody id="controls"></tbody></table>
<p>Thermal only exchanges heat. Pinned adds retention in surface recesses at lift. Open pores also admit oil into connected space left by water loss during heating and rest. Coincident curves can overlap.</p></div></div>
</section>
<section>
<div class="row"><h2 id="zonesTitle"></h2><select id="field" aria-label="Cell field"></select></div>
<div class="grid"><div><div class="key" id="cellsKey"></div><svg id="cells" aria-label="Open pathway tissue measurements over time"></svg></div>
<div><table aria-label="Open pathway regions"><thead><tr><th>Region</th><th>°C</th><th>Den. %</th><th>Set %</th><th>Water g</th><th>Proxy µg</th></tr></thead><tbody id="regions"></tbody></table>
<p>The dome contains supporting white, a mixed interface and yolk. Temperatures use mass weights. Denaturation and coagulation (set) use coagulable protein weights. The Maillard product proxy cannot establish colour, flavour or safety.</p></div></div>
</section>
<details id="methods"><summary>Reading the experiment &amp; source checksums</summary>
<p>All arms begin with the same projected egg at 12 °C and a plate at 184 °C. Donor is the initial external lipid. The three current stores sum to it, excluding the egg’s own fat. Bacon residue comes from the previous cooking run. The separate ratio challenge starts with added oil at one tenth of initial egg mass.</p>
<p>Oil traces join one-second recordings. Click a plot or use the slider to select a ten-second cell sample. The two records at 200 s straddle instantaneous separation. The shaded interval covers 60 s on the rack. Colour keys identify series in table order. Only the open pathway has cell profiles. Explore these numerical scenarios independently of physical validation.</p>
<div id="hashes"></div></details>
<footer>Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Experimental software. No food safety or suitability for consumption assessment.</footer>
<script>
'use strict';
const [data,hashes]=@DATA@;
const el=id=>document.getElementById(id), models=['Thermal only','Pinned','Open pores'],
 fields=['Temperature · °C','Denaturation · %','Coagulation · %','Water · g','Maillard proxy · µg'],
 arms={dry:'Dry',thin:'Thin oil',deep:'Deep oil',bacon:'Bacon residue',ratio:'Ratio trial'},
 names=Object.keys(arms).filter(a=>a in data), zones=['Thin white','Thick white','Support','Interface','Yolk'],
 colors=['#85d9cc','#ffa872','#a4b8ff','#e59fd2','#ffe18b'];
let a='bacon',v=2,i=21,f=0;
const labels=(id,items)=>{el(id).innerHTML=items.map((x,j)=>'<option value="'+j+'">'+x+'</option>').join('')};
labels('model',models); labels('field',fields);
for(const name in hashes)el('hashes').innerHTML+='<p>'+name+'.csv &nbsp; <code>'+hashes[name]+'</code></p>';
const sec=(idx,step)=>idx*step-(idx*step>200?step:0);
const fmt=(x,d=4)=>x!=0&&Math.abs(x)<.5*10**(-d)?x.toPrecision(2):x.toFixed(d);
const key=(id,labels)=>{el(id+'Key').innerHTML=labels.map((x,j)=>'<span style="color:'+colors[j]+'">'+x+'</span>').join('')};
key('oil',['Pan','Surface','Pore']);key('pairs',models);key('cells',zones);
function graph(id,values,step){
 const chart=el(id),w=chart.clientWidth,h=chart.clientHeight,L=53,R=w-15,B=h-27,
 X=s=>L+(R-L)*s/260, peak=Math.max(...values.flat()),limit=id==='cells'&&(f===1||f===2)?100:(peak>0?peak*1.06:1),
 Y=n=>B-(B-9)*n/limit, now=X(sec(i,10)), lines=[];
 chart.setAttribute('viewBox','0 0 '+w+' '+h);
 const line=(x,y,u,z,c)=>'<path stroke="'+c+'" d="M'+x+' '+y+' L'+u+' '+z+'"/>';
 const text=(x,y,m,align='middle')=>'<text x="'+x+'" y="'+y+'" fill="#b7c1c6" font-size="11" text-anchor="'+align+'">'+m+'</text>';
 lines.push('<rect x="'+X(200)+'" y="3" width="'+(R-X(200))+'" height="'+(B-3)+'" fill="#28343c"/>');
 for(let j=0;j<=4;j++){
  const u=limit*j/4;
  lines.push(line(L,Y(u),R,Y(u),'#3a4247'),text(L-6,Y(u)+3,Number(u.toPrecision(3)),'end'));
 }
 for(const t of [0,50,100,150,200,260])lines.push(text(X(t),B+18,t+'s'));
 lines.push(line(now,2,now,B,'#f0ede7'));
 values.forEach((arr,k)=>{
  const pts=arr.map((n,j)=>X(sec(j,step)).toFixed(2)+','+Y(n).toFixed(3)).join(' ');
  lines.push('<polyline fill="none" stroke-width="2" stroke="'+colors[k]+'" points="'+pts+'"/>');
 });
 values.forEach((arr,k)=>lines.push('<circle cx="'+now+'" cy="'+Y(arr[step===10?i:sec(i,10)+(i>20?1:0)])+'" r="3.6" fill="'+colors[k]+'" stroke="#111518"/>'));
 chart.innerHTML=lines.join('');
 chart.onclick=e=>{const s=(e.clientX-chart.getBoundingClientRect().left-L)*260/(R-L);
  i=Math.min(27,Math.max(0,Math.round(s/10)+(s>=200?1:0)));render()};
}
const cell=(n,d)=>'<td>'+fmt(n,d)+'</td>';
const tr=(name,active,tag)=>'<tr class="'+(active?'active ':'')+(tag==='ratio'?'challenge':'')+'"><th><button aria-pressed="'+active+'" data-key="'+tag+'">'+name+'</button></th>';
function render(){
 const t=sec(i,10),idx=t+(i>20?1:0),item=data[a], series=item.controls;
 el('cursor').value=i;el('model').value=v;el('field').value=f;
 el('moment').textContent=t+' s · '+(i<20?'On pan':i===20?'Before lift':i===21?'After lift':'On rack');
 el('cursor').setAttribute('aria-valuetext',el('moment').textContent);
 el('oilTitle').textContent=arms[a]+'  ·  oil inventory (g)';
 el('pairTitle').textContent=arms[a]+'  ·  matched controls';
 el('zonesTitle').textContent=arms[a]+'  ·  open pores only';
 el('arms').innerHTML=names.map(b=>tr(arms[b],a===b,b)+cell(data[b].donor)+data[b].controls[v][idx].map(n=>cell(n)).join('')+'</tr>').join('');
 el('controls').innerHTML=models.map((m,j)=>{const [,s,p]=series[j][idx];return tr(m,j===v,j)+cell(s)+cell(p)+cell(s+p)+'</tr>'}).join('');
 el('regions').innerHTML=zones.map((z,j)=>'<tr><th>'+z+'</th>'+item.zones[i][j].map((x,k)=>cell(x,[1,1,1,3,3][k])).join('')+'</tr>').join('');
 graph('oil',[0,1,2].map(j=>series[v].map(x=>x[j])),1);
 graph('pairs',series.map(s=>s.map(x=>x[1]+x[2])),1);
 graph('cells',zones.map((_,j)=>item.zones.map(row=>row[j][f])),10);
}
el('arms').onclick=e=>{if(e.target.tagName==='BUTTON'){a=e.target.dataset.key;render();el('arms').querySelector('[aria-pressed=true]').focus({preventScroll:true})}};
el('controls').onclick=e=>{if(e.target.tagName==='BUTTON'){v=+e.target.dataset.key;render();el('controls').querySelector('[aria-pressed=true]').focus({preventScroll:true})}};
el('cursor').oninput=e=>{i=+e.target.value;render()};
el('model').onchange=e=>{v=+e.target.value;render()};
el('field').onchange=e=>{f=+e.target.value;render()};
for(const b of document.querySelectorAll('[data-i]'))b.onclick=()=>{i=+b.dataset.i;render()};
window.addEventListener('resize',render);render();
</script></html>
"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("recordings",type=Path)
    parser.add_argument("output",type=Path)
    args = parser.parse_args()
    try:
        page = PAGE.replace('@DATA@',load(args.recordings))
        with args.output.open('x',encoding='utf-8',newline='\n') as out:
            out.write(page)
    except (OSError, ValueError, KeyError, TypeError, csv.Error) as e:
        parser.error(str(e))


if __name__ == '__main__':
    main()
