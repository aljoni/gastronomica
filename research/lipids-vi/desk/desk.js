'use strict';
const $ = id => document.getElementById(id);
const letters = 'XYZ', arms = ['A','B'], hues = ['#00695c','#ac461b'];
const ink = '#102f2b', muted = '#526963';
const settings = {
  moving:'Calculated horizontal stretch · Dispersed deposits · Step heating.',
  fixed:'Constrained reference shape · Dispersed deposits · Step heating.',
  ramp:'Calculated stretch · Dispersed deposits · 55 to 90 °C over 75 min.',
  cap:'Calculated stretch · Enriched upper layer · Step heating.',
  base:'Calculated stretch · Enriched lower layer · Step heating.',
  restricted:'Calculated stretch · West outlet at 2% from 60 to 120 min.'
};
const titles = {
  moving:'Moving · step heat', fixed:'Fixed · step heat', ramp:'Moving · gradual heat',
  cap:'Moving · upper layer', base:'Moving · lower layer', restricted:'Moving · West restriction'
};
const localFields = [
  ['T','Temperature','°C','Temperature at this cell. The centre reading above averages the eight central cells.'],
  ['alpha','Change α','1','Hypothetical irreversible transformation between zero and one. The imposed history alters storage.'],
  ['pressure','Gauge pressure','Pa','Shared local pressure relative to the reference pressure.'],
  ['Wr','Retained water','mg','Water held at this site.'],
  ['Wm','Mobile water','mg','Water in the mobile inventory at this site.'],
  ['Lr','Retained lipid','mg','Liquid lipid held at this site.'],
  ['Lm','Mobile lipid','mg','Liquid lipid in the mobile inventory at this site.'],
  ['Wtag','Enriched origin · water','mg','Water here that originated in enriched cells, including both retained and mobile water.'],
  ['Ltag','Enriched origin · lipid','mg','Lipid here that originated in enriched cells, including both retained and mobile lipid.'],
  ['Wout','Net water outflow','mg/s','Water summed across all faces in the last solver step. Negative means net inflow. No step precedes the initial zeros.'],
  ['Lout','Net lipid outflow','mg/s','Liquid lipid summed across all faces in the last solver step. Negative means net inflow. No step precedes the initial zeros.'],
  ['U','Displacement','mm','Distance from reference centre to current centre of this element. This is motion of the grid. Liquid may also move through the grid.'],
  ['Ux','X displacement','mm','Signed horizontal motion relative to the reference cell centre. Positive is along +X.'],
  ['Uy','Y displacement','mm','Signed horizontal motion relative to the reference cell centre. Positive is along +Y.']
];
const systemFields = [
  ['water','Water in cups','g'],['lipid','Lipid in cups','g'],['centre','Centre temperature','°C'],
  ['plate','Plate temperature','°C'],['air','Air temperature','°C'],
  ['Wtag','Enriched water in cups','g'],['Ltag','Enriched lipid in cups','g'],
  ['Wwest','Water · West cup','g'],['Lwest','Lipid · West cup','g'],['Weast','Water · East cup','g'],['Least','Lipid · East cup','g'],
  ['Wwtag','Enriched water · West cup','g'],['Lwtag','Enriched lipid · West cup','g'],
  ['Wetag','Enriched water · East cup','g'],['Letag','Enriched lipid · East cup','g'],
  ['pWest','West well pressure','Pa'],['pEast','East well pressure','Pa'],
  ['wellWest','West well storage','g'],['wellEast','East well storage','g'],
  ['J','Volume ratio J','ratio'],['area_cm2','Footprint','cm²'],
  ['density','Bulk density','kg/m³'],['void_min','Minimum void fraction','1'],
  ['work_J','Actuator work','J'],['elastic_J','Stored energy','J'],['loss_J','Dissipated energy','J']
];
const unit = f => ['1','ratio'].includes(f[2]) ? '' : ' '+f[2];
const name = f => f[1]+(f[2]==='1'?' (0–1)':f[2]==='ratio'?'':' ('+f[2]+')');
const fmt = (v,n=3) => v!==0 && (Math.abs(v)<10**(-n) || Math.abs(v)>=1e6) ? v.toExponential(2) : v.toFixed(n);
const signed = v => (v>0?'+':'')+fmt(v);
const cap = (x,lo,hi) => Math.max(lo,Math.min(hi,x));
const xyz = [5,3,3], axes = [[1,2],[0,2],[0,1]];
const index = c => c[0]+shape[0]*(c[1]+shape[1]*c[2]);
const pos = i => [i%shape[0],Math.floor(i/shape[0])%shape[1],Math.floor(i/(shape[0]*shape[1]))];
const mm = c => c.map(i=>(i+.5)*study.pitch_mm);
let study, shape, runs, times, pair, range, field, normal, sample=18;
const centreMm=[60,40,0];
function stretch(f){ const b=Math.sqrt(f.summary.J); return [b,b,1] }
function current(c,f){
  const factors=stretch(f);
  return mm(c).map((v,k)=>centreMm[k]+(v-centreMm[k])*factors[k]);
}
function geometry(f){
  return $('geometry').value==='current' ? stretch(f) : [1,1,1];
}
// Keep both projection scales tied to the same model extent, even if J increases.
function boundsFactor(){
  return $('geometry').value==='reference' ? 1 : Math.max(1,...pair.flatMap(r=>r.frames.map(f=>Math.sqrt(f.summary.J))));
}
function project(run){
  // Preserve the source rows exactly. The last three displayed fields are derived.
  const frames=run.frames.map(f=>{
    const d=Math.sqrt(f.summary.J)-1;
    const grid=f.grid.map((row,i)=>{
      const [x,y]=mm(pos(i)), u=(x-centreMm[0])*d, v=(y-centreMm[1])*d;
      return row.concat(Math.hypot(u,v),u,v);
    });
    return {...f,grid,bounds:limits(grid)};
  });
  return {...run,frames,bounds:limits(frames.flatMap(f=>f.grid))};
}
let yaw=.55, tilt=.44;
const select = id => +$(id).value;
const frame = arm => pair[arm].frames[sample];
const here = arm => frame(arm).grid[index(xyz)];
const colors = [[39,73,108],[30,133,137],[140,187,155],[245,218,135],[219,108,55],[147,41,51]];
const flux = [[24,89,126],[95,171,183],[237,238,222],[232,159,95],[156,54,25]];
const css = rgb => 'rgb('+rgb.join(',')+')';
const isFlow = () => localFields[field][0].endsWith('out') || field>=12;
function colour(value){
  const ramp = isFlow()? flux : colors;
  const t = (range[0]===range[1] ? .5 : cap((value-range[0])/(range[1]-range[0]),0,1))*(ramp.length-1);
  const j = Math.min(ramp.length-2,Math.floor(t));
  return css(ramp[j].map((v,k)=>Math.round(v+(t-j)*(ramp[j+1][k]-v))));
}
function limits(rows){
  const bounds = localFields.map(()=>[Infinity,-Infinity]);
  for(const row of rows)for(let i=0;i<row.length;i++){
    bounds[i][0]=Math.min(bounds[i][0],row[i]);
    bounds[i][1]=Math.max(bounds[i][1],row[i]);
  }
  return bounds;
}
function legend(){
  const b = pair.map((r,i)=>$('limits').value==='now' ? frame(i).bounds[field] : r.bounds[field]);
  range = [Math.min(b[0][0],b[1][0]),Math.max(b[0][1],b[1][1])];
  if(isFlow()){
    const bound=Math.max(...range.map(Math.abs));
    range=[-bound,bound];
  }
  const scale=(isFlow()?flux:colors).map(css).join(',');
  $('ramp').style.background = range[0]===range[1] ? colour(range[0]) : 'linear-gradient(90deg,'+scale+')';
  $('lo').textContent=fmt(range[0]);
  $('hi').textContent=fmt(range[1])+unit(localFields[field]);
  $('provenance').hidden=![7,8].includes(field) && ![7,8].includes(select('local'));
  $('meaning').textContent=localFields[field][3]+' Both runs share the colour scale. Drag to rotate. Select a face or section square to move both probes.';
}
function surface(id,height){
  const canvas=$(id), w=canvas.getBoundingClientRect().width, h=Math.round(height(w));
  const dpr=Math.min(3,window.devicePixelRatio||1);
  canvas.width=Math.round(w*dpr); canvas.height=Math.round(h*dpr);
  canvas.style.height=h+'px';
  const g=canvas.getContext('2d');
  g.scale(canvas.width/w,canvas.height/h);
  g.font='12px -apple-system,Arial,sans-serif'; g.textAlign='center'; g.fillStyle=muted;
  return [g,w,h];
}
function stroke(g,colour,width){
  g.strokeStyle=colour; g.lineWidth=width; g.stroke();
}
function mark(g){
  stroke(g,ink,4);
  stroke(g,'white',2);
}
function cell(g,value){
  g.fillStyle=colour(value); g.fill();
  stroke(g,g.fillStyle,.8);
  if($('mesh').checked)stroke(g,'rgba(255,255,255,.65)',.65);
}
function section(arm){
  const id=arms[arm], rows=frame(arm).grid, [u,v]=axes[normal];
  const [g,w,h]=surface('slice'+id,w=>cap(.95*w,168,266));
  const countU=shape[u], countV=shape[v];
  const factor=boundsFactor(), f=geometry(frame(arm)), boundary=[factor,factor,1];
  const s=Math.min((w-26)/(countU*boundary[u]),(h-30)/(countV*boundary[v]));
  const su=s*f[u], sv=s*f[v];
  const left=(w-countU*su)/2+7, bottom=(h+countV*sv)/2-7;
  function box(i,j){
    g.beginPath();
    g.rect(left+i*su,bottom-(j+1)*sv,su,sv);
  }
  const c=xyz.slice();
  for(let i=0;i<countU;i++)for(let j=0;j<countV;j++){
    c[u]=i; c[v]=j;
    box(i,j); cell(g,rows[index(c)][field]);
  }
  if($('outline').checked){
    const refW=countU*s,refH=countV*s;
    g.beginPath();g.rect((w-refW)/2+7,(h-refH)/2-7,refW,refH);
    g.setLineDash([3,3]);stroke(g,'#42564e',1);g.setLineDash([]);
  }
  box(xyz[u],xyz[v]); mark(g);
  g.fillStyle=muted;
  for(const i of [0,countU-1])g.fillText(i,left+(i+.5)*su,bottom+15);
  for(const j of [0,countV-1])g.fillText(j,left-10,bottom-(j+.5)*sv+4);
  g.fillText(letters[u],left+su*countU/2,bottom+15);
  g.fillText(letters[v],left-10,bottom-sv*countV/2+4);
  const z=(mm(xyz)[normal]-centreMm[normal])*f[normal]+centreMm[normal];
  $('plane'+id).textContent=letters[u]+letters[v]+' · '+letters[normal]+' = '+xyz[normal]+' · '+z.toFixed(3)+' mm';
  g.canvas.onclick=e=>{
    const i=Math.floor((e.offsetX-left)/su), j=Math.floor((bottom-e.offsetY)/sv);
    if(i>=0 && i<countU && j>=0 && j<countV){
      xyz[u]=i; xyz[v]=j; draw();
    }
  };
}

// The visible faces of a convex cuboid have disjoint interiors in orthographic projection.
// Each face carries its own inverse map from screen pixels to two lattice coordinates.
function block(arm){
  const id=arms[arm], rows=frame(arm).grid;
  const [g,w,h]=surface('block'+id,w=>cap(.85*w,168,266));
  const a=Math.cos(yaw), b=Math.sin(yaw), c=Math.cos(tilt), d=Math.sin(tilt);
  const eye=[b*c,-a*c,d], right=[a,b,0], down=[b*d,-a*d,-c];
  const factor=boundsFactor(),f=geometry(frame(arm));
  const width=dir=>dir.reduce((sum,q,k)=>sum+Math.abs(q)*shape[k]*(k===2?1:factor),0);
  const s=Math.min((w-14)/width(right),(h-18)/width(down));
  const vector=k=>[s*f[k]*right[k],s*f[k]*down[k]];
  function place(p,scale=f){
    const project=dir=>s*dir.reduce((sum,q,k)=>sum+q*scale[k]*(p[k]-shape[k]/2),0);
    return [w/2+project(right),h/2+project(down)];
  }
  const low=[0,0,0], high=shape.slice(), cut=$('cut').checked;
  if(cut){
    if(eye[normal]>=0)high[normal]=xyz[normal]+1;
    else low[normal]=xyz[normal];
  }
  if($('outline').checked){
    g.beginPath(); g.setLineDash([3,4]);
    for(let k=0;k<3;k++){
      const [u,v]=axes[k];
      for(const i of [0,shape[u]])for(const j of [0,shape[v]]){
        const p=[0,0,0]; p[u]=i; p[v]=j;
        g.moveTo(...place(p,[1,1,1])); p[k]=shape[k]; g.lineTo(...place(p,[1,1,1]));
      }
    }
    stroke(g,'#476b5ec4',1); g.setLineDash([]);
  }
  const hits=[], marked=[];
  for(let k=0;k<3;k++){
    if(Math.abs(eye[k])<1e-6)continue;
    const [u,v]=axes[k], corner=low.slice();
    corner[k]=eye[k]>0 ? high[k] : low[k];
    const [ox,oy]=place(corner), [ux,uy]=vector(u), [vx,vy]=vector(v);
    const det=ux*vy-uy*vx, nu=high[u]-low[u], nv=high[v]-low[v];
    const point=(i,j)=>[ox+ux*i+vx*j,oy+uy*i+vy*j];
    const coords=(i,j)=>{
      const q=low.slice();
      q[k]=eye[k]>0 ? high[k]-1 : low[k];
      q[u]+=i; q[v]+=j;
      return q;
    };
    const path=(i,j,du,dv)=>{
      g.beginPath(); g.moveTo(...point(i,j)); g.lineTo(...point(i+du,j));
      g.lineTo(...point(i+du,j+dv)); g.lineTo(...point(i,j+dv)); g.closePath();
    };
    for(let i=0;i<nu;i++)for(let j=0;j<nv;j++){
      const idx=index(coords(i,j));
      path(i,j,1,1); cell(g,rows[idx][field]);
      if(idx===index(xyz))marked.push(()=>path(i,j,1,1));
    }
    path(0,0,nu,nv); stroke(g,'#14352fcc',1);
    hits.push((x,y)=>{
      const i=Math.floor(((x-ox)*vy-(y-oy)*vx)/det);
      const j=Math.floor(((y-oy)*ux-(x-ox)*uy)/det);
      return i>=0 && i<nu && j>=0 && j<nv ? coords(i,j) : null;
    });
  }
  for(const path of marked){ path(); mark(g) }
  g.canvas.pick=(x,y)=>{
    for(const hit of hits){
      const q=hit(x,y);
      if(q){xyz.splice(0,3,...q); draw(); break}
    }
  };
  const side=cut?letters[normal]+(eye[normal]>=0?' ≤ ':' ≥ ')+xyz[normal]:'Full grid';
  const visible=eye.map((v,k)=>Math.abs(v)<1e-6?'':(v>0?'+':'−')+letters[k]).join(' ');
  $('faces'+id).textContent=side+' · '+visible;
}
function rotate(azimuth,elevation){
  yaw=azimuth; tilt=cap(elevation,-Math.PI/2,Math.PI/2);
  block(0); block(1);
}
function orbit(canvas){
  let drag=null;
  canvas.onpointerdown=e=>{
    if(e.button!==0 || drag)return;
    canvas.setPointerCapture(e.pointerId);
    drag={id:e.pointerId,x:e.clientX,y:e.clientY,yaw,tilt,moved:false};
  };
  canvas.onpointermove=e=>{
    if(!drag || drag.id!==e.pointerId)return;
    const dx=e.clientX-drag.x, dy=e.clientY-drag.y;
    if(!drag.moved && Math.hypot(dx,dy)<4)return;
    drag.moved=true; canvas.classList.add('drag');
    rotate(drag.yaw-dx*.012,drag.tilt+dy*.012);
  };
  canvas.onpointerup=e=>{
    if(!drag || drag.id!==e.pointerId)return;
    if(!drag.moved)canvas.pick(e.offsetX,e.offsetY);
    drag=null; canvas.classList.remove('drag');
  };
  canvas.onlostpointercapture=canvas.onpointercancel=()=>{drag=null; canvas.classList.remove('drag')};
  canvas.onkeydown=e=>{
    const step=Math.PI/24;
    const move={ArrowLeft:[step,0],ArrowRight:[-step,0],ArrowUp:[0,-step],ArrowDown:[0,step]}[e.key];
    if(move){e.preventDefault(); rotate(yaw+move[0],tilt+move[1])}
  };
}
function panel(arm){
  const id=arms[arm], s=frame(arm).summary, row=here(arm), f=localFields[field];
  $('caseNote'+id).textContent=pair[arm].note || settings[pair[arm].id];
  const stats=[['Centre',s.centre,'°C',2],['Water in cups',s.water,'g',3],['Lipid in cups',s.lipid,'g',3],['Footprint',s.area_cm2,'cm²',2]];
  $('stats'+id).innerHTML=stats.map(([label,v,u,d])=>
    '<div><small>'+label+'</small><strong>'+fmt(v,d)+'</strong> <span>'+u+'</span></div>').join('');
  block(arm); section(arm);
  const scale=Math.sqrt(s.J);
  $('geo'+id).innerHTML='<b>J '+s.J.toFixed(5)+'</b> · '+(120*scale).toFixed(2)+' × '+(80*scale).toFixed(2)+' × 80 mm · '+(times[sample]<9000?'On plate':'Disconnected');
  $('location'+id).textContent='Current probe ('+current(xyz,frame(arm)).map(x=>x.toFixed(3)).join(', ')+') mm · Δ '+fmt(row[11])+' mm';
  $('reading'+id).innerHTML='<b>'+f[1]+' · cell '+index(xyz)+'</b><div><strong>'+fmt(row[field])+'</strong><span>'+unit(f)+'</span></div>';
  const inventory=(phase,r,m,t)=>'<b>'+phase+'</b>　<span>'+fmt(row[r])+' retained</span> · <span>'+fmt(row[m])+' mobile</span> · <span>'+fmt(row[t])+' from enriched cells</span>';
  $('info'+id).innerHTML=inventory('Water (mg)',3,4,7)+'<br>'+inventory('Lipid (mg)',5,6,8);
}
function table(head,rows){
  return '<table><thead><tr>'+head.map(h=>'<th scope="col">'+h+'</th>').join('')+'</tr></thead><tbody>'+
    rows.map(([cls,...cells])=>'<tr class="'+cls+'">'+cells.map(x=>'<td>'+x+'</td>').join('')+'</tr>').join('')+'</tbody></table>';
}
function cups(){
  const rows=[];
  const pct=(m,total)=>total>0?fmt(100*m/total,2)+'%':'—';
  for(let a=0;a<2;a++){
    const s=frame(a).summary;
    for(const [label,w,l,wt,lt,p,well] of [
      ['West','Wwest','Lwest','Wwtag','Lwtag','pWest','wellWest'],
      ['East','Weast','Least','Wetag','Letag','pEast','wellEast'],
      ['Both','water','lipid','Wtag','Ltag']
    ]){
      rows.push([well?'':'subtotal','<span class="'+arms[a].toLowerCase()+'">'+arms[a]+'</span> · '+label,
        fmt(s[w]),fmt(s[wt]),pct(s[wt],s[w]),fmt(s[l]),fmt(s[lt]),pct(s[lt],s[l]),
        p?fmt(s[p],2):'—',well?fmt(s[well]):fmt(s.wellWest+s.wellEast)]);
    }
  }
  $('cupTime').textContent='Recorded at '+times[sample]/60+' min';
  $('cups').innerHTML=table(['Cup','Water (g)','Enriched (g)','Water share','Lipid (g)','Enriched (g)','Lipid share','Well (Pa)','Stored (g)'],rows);
}
function tables(){
  if(!$('values').open)return;
  $('tables').innerHTML=[localFields,systemFields].map((fields,j)=>{
    const rows=fields.map((f,i)=>{
      const [a,b]=pair.map((_,k)=>j?frame(k).summary[f[0]]:here(k)[i]);
      return ['',name(f),fmt(a,5),fmt(b,5),signed(b-a)];
    });
    return '<div class="scroll">'+table([j?'System':'Cell '+index(xyz),'A','B','B − A'],rows)+'</div>';
  }).join('');
}
function historyPlot(local){
  const key=local?'cell':'system';
  const i=local?select('local'):select('system'), f=(local?localFields:systemFields)[i];
  const data=pair.map(r=>r.frames.map(frame=>local?frame.grid[index(xyz)][i]:frame.summary[f[0]]));
  const values=data.flat();
  let lo=Math.min(...values), hi=Math.max(...values);
  // Keep nearly constant records from filling the plot with round-off fluctuations.
  if(hi>lo && hi-lo<1e-9*Math.max(Math.abs(lo),Math.abs(hi))){
    lo=Math.min(0,lo); hi=Math.max(0,hi);
  }
  const [g,w]=surface(key+'Plot',()=>158);
  const left=80, right=w-19, top=14, bottom=118, end=times[times.length-1];
  const X=t=>left+t*(right-left)/end;
  const Y=v=>lo===hi?(top+bottom)/2:bottom-(bottom-top)*(v-lo)/(hi-lo);
  g.font='11px -apple-system,Arial,sans-serif';
  function line(x1,y1,x2,y2,col){
    g.beginPath(); g.moveTo(x1,y1); g.lineTo(x2,y2); stroke(g,col,1);
  }
  g.textAlign='right';
  for(const v of lo===hi?[lo]:[lo,(lo+hi)/2,hi]){
    const text=hi-lo>0 && hi-lo<.005 ? v.toPrecision(6) : fmt(v);
    g.fillText(text,left-8,Y(v)+4,left-9);
    line(left,Y(v),right,Y(v),'#d4ddd3');
  }
  g.textAlign='center';
  for(let t=0;t<=end;t+=w<460?3600:1800)g.fillText(t/60,X(t),134);
  g.fillText('Time (min)',(left+right)/2,152);
  g.setLineDash([3,3]); line(X(9000),top,X(9000),bottom,'#93745a');
  for(const [i,r] of pair.entries())if(r.origin){
    g.setLineDash([2,3]);line(X(r.start),top,X(r.start),bottom,hues[i]);
  }
  g.setLineDash([]); line(X(times[sample]),top-4,X(times[sample]),bottom+4,muted);
  for(let a=0;a<2;a++){
    const ys=data[a].map(Y);
    g.setLineDash(a?[5,4]:[]);
    g.beginPath(); g.moveTo(left,ys[0]);
    for(let j=1;j<times.length;j++){
      g.lineTo(X(times[j]),ys[j-1]); g.lineTo(X(times[j]),ys[j]);
    }
    stroke(g,hues[a],a?2:2.5);
    g.setLineDash([]); g.beginPath();
    g.arc(X(times[sample]),ys[sample],a?3.5:5.5,0,Math.PI*2);
    g.fillStyle=hues[a]; g.fill();
  }
  const [a,b]=data.map(row=>row[sample]);
  $(key+'Now').innerHTML='<b class="a">A '+fmt(a)+unit(f)+'</b><b class="b">B '+fmt(b)+unit(f)+'</b><span>B − A　'+signed(b-a)+unit(f)+'</span>';
  g.canvas.onclick=e=>seek(Math.round((e.offsetX-left)/(right-left)*(times.length-1)));
}
function draw(){
  pair=arms.map(id=>runs.get($('case'+id).value));
  field=select('field'); normal=select('axis');
  $('time').value=sample;
  $('time').setAttribute('aria-valuetext',times[sample]/60+' minutes');
  $('stamp').textContent=times[sample]/60+' min · '+(sample+1)+' / '+times.length;
  $('prev').disabled=sample===0;
  $('rewind').disabled=clock===0 && !playing;
  $('next').disabled=$('end').disabled=sample===times.length-1;
  xyz.forEach((n,k)=>{
    const slider=$(letters[k].toLowerCase());
    slider.value=n;
    slider.nextElementSibling.textContent=n;
    slider.parentElement.classList.toggle('active',k===normal);
  });
  $('coord').textContent='Reference · ('+mm(xyz).join(', ')+') mm';
  branchState();
  legend(); panel(0); panel(1); historyPlot(true); historyPlot(false); cups(); tables();
}

let clock=0, playing=false, timer, lastTime, speed;
function showClock(){
  const t=Math.floor(clock);
  $('clock').textContent=[Math.floor(t/3600),Math.floor(t/60)%60,t%60].map(n=>String(n).padStart(2,'0')).join(':');
}
function stop(){
  playing=false; cancelAnimationFrame(timer); $('play').textContent='Play';
}
function seek(i){
  stop(); sample=cap(i,0,times.length-1); clock=times[sample]; showClock(); draw();
}
function advance(now){
  const end=times[times.length-1];
  clock=Math.min(end,clock+Math.max(0,now-lastTime)*speed/1000);
  lastTime=now;
  if(clock>=end){seek(times.length-1); return}
  showClock();
  const before=sample;
  while(sample+1<times.length && times[sample+1]<=clock)sample++;
  if(before!==sample)draw();
}
function tick(){
  if(!playing)return;
  advance(performance.now());
  if(playing)timer=requestAnimationFrame(tick);
}
function toggle(){
  if(playing){advance(performance.now()); stop(); return}
  if(sample===times.length-1)seek(0);
  playing=true; $('play').textContent='Pause'; $('rewind').disabled=false;
  speed=select('speed'); lastTime=performance.now();
  timer=requestAnimationFrame(tick);
}
function save(name,blob){
  const a=document.createElement('a');
  a.href=URL.createObjectURL(blob); a.download=name; a.click();
  setTimeout(()=>URL.revokeObjectURL(a.href),30000);
}
function exportCSV(kind){
  const system=kind==='system', volume=kind==='grid';
  const labels=(system?systemFields:localFields).map(([key,_,u])=>key.endsWith('_'+u.replace('²','2')) ? key : key+'_'+u.replace('°C','C').replace('³','3').replace('²','2').replace('/','_'));
  const header=['arm','case','time_s','source'];
  if(!system)header.push('x','y','z','X0_mm','Y0_mm','Z0_mm','x_mm','y_mm','z_mm');
  const lines=[header.concat(labels).join(',')];
  pair.forEach((run,a)=>{
    for(const frame of volume?[run.frames[sample]]:run.frames){
      const base=[arms[a],run.id,frame.s,run.origin||'recorded'];
      if(system){
        lines.push(base.concat(systemFields.map(([key])=>frame.summary[key])).join(','));
      }else{
        const write=i=>{
          const p=pos(i);
          lines.push(base.concat(p,mm(p),current(p,frame),frame.grid[i]).join(','));
        };
        if(volume)frame.grid.forEach((_,i)=>write(i));
        else write(index(xyz));
      }
    }
  });
  const suffix=system?'system':volume?'grid-'+times[sample]+'s':'cell-'+index(xyz);
  save('Lipids-VI-'+suffix+'.csv',new Blob([lines.join('\r\n')+'\r\n'],{type:'text/csv;charset=utf-8'}));
}
function bind(){
  $('cards').innerHTML=arms.map(id=>
    '<article id="'+id+'"><div class="row case"><span class="badge">'+id+'</span>'+
    '<select id="case'+id+'" aria-label="History '+id+'"></select></div>'+
    '<small class="caseNote" id="caseNote'+id+'"></small>'+
    '<div id="stats'+id+'" class="stats"></div><div class="views">'+
    '<figure><canvas id="block'+id+'" class="view" tabindex="0" aria-label="Block '+id+', drag or use arrows to rotate and select a face to probe"></canvas>'+
    '<figcaption id="faces'+id+'"></figcaption></figure>'+
    '<figure><canvas id="slice'+id+'" class="slice" aria-label="Section '+id+', select a square to probe both runs"></canvas>'+
    '<figcaption id="plane'+id+'"></figcaption></figure></div>'+
    '<div class="spread geometry"><span id="geo'+id+'"></span><span id="location'+id+'"></span></div>'+
    '<div class="spread reading" id="reading'+id+'"></div><div class="info" id="info'+id+'"></div></article>').join('');
  arms.forEach((id,a)=>{
    const select=$('case'+id);
    for(const r of study.cases)select.add(new Option(titles[r.id],r.id));
    select.value=a?'fixed':'moving';
    select.onchange=draw;
    orbit($('block'+id));
  });
  for(const [id,fields] of [['field',localFields],['local',localFields],['system',systemFields]]){
    fields.forEach((f,i)=>$(id).add(new Option(name(f),String(i))));
  }
  $('field').onchange=()=>{ $('local').value=$('field').value; draw() };
  $('local').onchange=()=>{legend();historyPlot(true)};
  $('system').onchange=()=>historyPlot(false);
  $('system').value='19';
  for(const id of ['limits','axis','cut','mesh','geometry','outline'])$(id).onchange=draw;
  xyz.forEach((_,k)=>{
    const el=$(letters[k].toLowerCase());
    el.oninput=()=>{xyz[k]=+el.value; draw()};
  });
  $('swap').onclick=()=>{ $('caseA').value=pair[1].id; $('caseB').value=pair[0].id; draw() };
  $('reset').onclick=()=>rotate(.55,.44);
  $('values').ontoggle=tables;
  $('rewind').onclick=()=>seek(0);
  $('prev').onclick=()=>seek(sample-1);
  $('next').onclick=()=>seek(sample+1);
  $('end').onclick=()=>seek(times.length-1);
  $('time').oninput=()=>seek(select('time'));
  $('play').onclick=toggle;
  $('speed').onchange=()=>{ if(playing)advance(performance.now()); speed=select('speed') };
  window.addEventListener('keydown',e=>{
    if(e.code==='Space' && !e.repeat && e.target===document.body){e.preventDefault(); toggle()}
  });
  document.addEventListener('visibilitychange',()=>{if(document.hidden && playing)toggle()});
  $('point').onclick=()=>exportCSV('cell');
  $('totals').onclick=()=>exportCSV('system');
  $('volume').onclick=()=>exportCSV('grid');
  window.addEventListener('resize',draw);
  bindBranches();
}
async function boot(){
  if(!window.DecompressionStream)throw Error('Use a browser with DecompressionStream support.');
  const compressed=Uint8Array.from(atob($('record').textContent),ch=>ch.charCodeAt(0));
  $('record').remove();
  const decoded=new Blob([compressed]).stream().pipeThrough(new DecompressionStream('deflate'));
  const raw=await new Response(decoded).blob();
  if(window.crypto && crypto.subtle){
    const digest=await crypto.subtle.digest('SHA-256',await raw.arrayBuffer());
    const hash=Array.from(new Uint8Array(digest),n=>n.toString(16).padStart(2,'0')).join('');
    if(hash!==$('hash').textContent)throw Error('The embedded study failed its checksum.');
  }
  study=JSON.parse(await raw.text()); shape=study.shape;
  runs=new Map(study.cases.map(r=>[r.id,project(r)]));
  times=study.cases[0].frames.map(f=>f.s);
  $('source').onclick=()=>save('view.json',raw);
  bind(); $('loading').hidden=true; $('app').hidden=false; seek(sample);
}
boot().catch(error=>{
  $('app').hidden=true; $('loading').hidden=false;
  $('loading').textContent='Could not open the record. '+error.message; throw error;
});
