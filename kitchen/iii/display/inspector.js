// Decoding applies no time interpolation. The source CSV files remain authoritative.
const blocks = experiment.streams.map(encoded =>
  new DataView(Uint8Array.from(atob(encoded), c => c.charCodeAt(0)).buffer));
for (const record of Object.values(experiment.runs)) {
  let j=0;
  record.trace={};record.sections={};
  for(const s of record.times){
    record.trace[s]=experiment.channels.map(()=>blocks[record.t].getFloat64(8*j++,true));
  }
  j=0;
  for(const s of record.snapshots){
    record.sections[s]=Array.from({length:+record.settings.cells},()=>
      experiment.quantities.map(()=>blocks[record.f].getFloat32(4*j++,true)));
  }
}
delete experiment.streams;
const el = id => document.getElementById(id);
const put = (id, message) => el(id).textContent = message;
const labels = {
  closed: 'Reference · uninterrupted', opened: 'Door open for 20 s', repeat: 'Identical repeat',
  low_gas: 'Initial gas · 1%', high_gas: 'Initial gas · 5%', wetter: 'Greater hydration',
  colder: 'Colder batter · 10 °C', cooler: 'Cooler oven · 180 °C', stiffer: 'Higher stiffness', softer: 'Lower stiffness',
  leaky: 'Faster venting', tight: 'Slower venting', fine_time: 'Shorter integration step',
  coarse_time: 'Longer integration step', fine_space: 'Finer mesh', coarse_space: 'Coarser mesh',
  popover_150: 'Popover comparison · 150 °C', popover_200: 'Popover comparison · 200 °C',
  popover_240: 'Popover comparison · 240 °C',
  plain_150: 'Plain comparison · 150 °C', plain_200: 'Plain comparison · 200 °C',
  plain_240: 'Plain comparison · 240 °C'
};
const ambient = 101325;
const pressure = 'Gauge pressure relative to 101.325 kPa. The source records absolute pressure.';
const structure = 'This is a setting proxy. Strength and failure require separate measurements.';
const heating = 'The prescribed air and wall histories switch to room conditions at removal.';
const vapor = 'Vapour inside the specimen. Use the outlet and inlet histories to examine exchange.';
const geometry = 'Thickness follows the moving material faces at fixed footprint. No 3D cavity shape is inferred.';
const cumulative = 'Accumulated since the start of this calculation.';
const signals = [
  ['depth_m','Thickness','mm',1e3,geometry],
  ['total_m3','Total volume','mL',1e6,geometry],
  ['gas_m3','Gas volume','mL',1e6,'Total volume of all gas spaces in the column.'],
  ['pressure_Pa','Mean gas pressure','kPa',1e-3,pressure+' The mean is weighted by gas volume.',ambient],
  ['peak_Pa','Highest cell pressure','kPa',1e-3,pressure+' The highest cell can change with time.',ambient],
  ['centre_C','Centre temperature','°C',1,'Temperature at the middle of the current depth.'],
  ['top_C','Top cell temperature','°C',1,'Temperature inside the outermost cell.'],
  ['mean_C','Mean temperature','°C',1,'Reported mean temperature of the specimen.'],
  ['support','Structural support','%',100,structure],
  ['gelatinized','Gelatinised starch','%',100,'Fraction transformed in the model.'],
  ['coagulated','Coagulated protein','%',100,'Fraction transformed in the model.'],
  ['mass_kg','Total mass','g',1e3,'Material mass in the specimen, excluding the tin.'],
  ['liquid_kg','Liquid water','g',1e3,'Water retained in the condensed material.'],
  ['vapor_kg','Retained vapour','mg',1e6,vapor],
  ['air_kg','Retained dry air','mg',1e6,'Current pore inventory includes any dry air drawn in from the room or oven.'],
  ['vent_air_kg','Escaped air','mg',1e6,cumulative],
  ['vent_vapor_kg','Escaped vapour','mg',1e6,cumulative+' Includes surface losses.'],
  ['in_air_kg','Admitted air','mg',1e6,cumulative],
  ['in_vapor_kg','Admitted vapour','mg',1e6,cumulative+' Includes surface gains.'],
  ['evap_kg','Evaporation','g',1e3,cumulative+' Water can also condense.'],
  ['condensed_kg','Condensation','g',1e3,cumulative],
  ['air_C','Surrounding air','°C',1,heating],
  ['wall_C','Radiative surroundings','°C',1,heating],
  ['tin_C','Tin temperature','°C',1,'The tin stays with the specimen during rest.'],
  ['heat_J','Boundary heat','J',1,cumulative],
  ['out_J','Energy leaving in gas','J',1,cumulative],
  ['in_J','Energy entering in gas','J',1,cumulative],
  ['work_J','Atmospheric work','J',1,cumulative+' This term counts the atmospheric load on changing gas volume.'],
  ['spring_J','Elastic storage','mJ',1e3,'Stored mechanical energy at this instant.'],
  ['dissipation_J','Viscous dissipation','mJ',1e3,cumulative+' Dissipated energy stays inside the model.'],
  ['storage_J','Stored energy','J',1,'Combined thermal and mechanical storage includes the tin.'],
  ['residual_J','Energy residual','nJ',1e9,'A small residual checks accounting. It cannot establish predictive accuracy.'],
  ['residual_kg','Mass residual','pg',1e15,'A small residual checks accounting. It cannot establish predictive accuracy.']
];
const views = [
  ['temp_C','Temperature','°C',1],
  ['moisture','Liquid mass fraction','%',100,'Liquid water divided by condensed mass.'],
  ['support','Structural support','%',100,structure],
  ['pressure_Pa','Pore pressure','kPa',1e-3,pressure],
  ['gas_m3','Gas volume per cell','mL',1e6],
  ['vapor_kg','Vapour per cell','mg',1e6],
  ['air_kg','Dry air per cell','mg',1e6],
  ['liquid_kg','Liquid water per cell','g',1e3],
  ['activity','Water activity','',1],
  ['gelatinized','Gelatinised starch','%',100],
  ['coagulated','Coagulated protein','%',100],
  ['denatured','Denatured protein','%',100],
  ['stress_Pa','Elastic stress','kPa',1e-3,'Stress follows the provisional constitutive model.'],
  ['conductivity_WmK','Thermal conductivity','W/(m·K)',1],
  ['stiffness_Pa','Model stiffness','kPa',1e-3,'Provisional structural law.'],
  ['viscosity_Pas','Model viscosity','Pa·s',1,'Provisional resistance to deformation.']
];
// A single conversion covers the plot, probes and legend. Gauge pressure is encoded directly in local sections.
function quantity(key, table, names) {
  const [id, title, unit, scale, note='', offset=0] = table.find(entry => entry[0] === key);
  const k = names.indexOf(id);
  if (k < 0) throw Error('Quantity absent from CSV ' + key);
  return {title, unit, note, at: row => (row[k] - offset) * scale};
}
function fmt(v, decimals=3) {
  if (v === 0) return '0';
  return (Math.abs(v)<Math.pow(10,-decimals+1) || Math.abs(v)>=1e5
    ? v.toExponential(2) : v.toFixed(decimals)).replace(/^-/, '−');
}
const label = (v,u,d) => fmt(v,d) + (u ? ' '+u : '');
const tick = v => +v.toPrecision(4)+'';
const clock = t => [Math.floor(t/60), t%60].map(x => String(x).padStart(2,'0')).join(':');
const bound = (v, low, high) => Math.max(low, Math.min(v, high));
const closest = (a,v) => a.reduce((k,x,i) => Math.abs(x-v) < Math.abs(a[k]-v) ? i : k, 0);
const earlier = (a,t) => a.reduce((k,x,i) => x <= t ? i : k, 0);
const low = experiment.quantities.indexOf('low_m');
const high = experiment.quantities.indexOf('high_m');
const colours = ['#79ded1','#ffc17b'];
const tones = ['#263e67','#345d94','#377fa6','#32a6a1','#82c597','#ded87d','#ffe3ac'];
const rgb = tones.map(s => s.slice(1).match(/../g).map(hex => parseInt(hex,16)));
const ramp = Array.from({length:256}, (_,n) => {
  const k=n*(rgb.length-1)/255, i=Math.min(rgb.length-2,Math.floor(k));
  return 'rgb('+rgb[i].map((v,j) => Math.round(v+(rgb[i+1][j]-v)*(k-i))).join(',')+')';
});
el('legend').style.background='linear-gradient(to right,'+tones.join(',')+')';
let pair, times, snapshots, limits, series, yMax, channel, local, at, snap;
let playFrame, anchorTime, anchorRecord;
const time = () => times[at];
const cells = i => pair[i].sections[snapshots[snap]];
const probeIndex = i => Math.round(+el('probe').value / +el('probe').max * (cells(i).length-1));
const colour = row => ramp[bound(Math.round((local.at(row)-limits[0])/(limits[1]-limits[0])*255),0,255)];
const end = 1500;
const stroke = (ctx, x, y, u, v, c, width=1) => {
  ctx.strokeStyle=c;ctx.lineWidth=width;ctx.beginPath();ctx.moveTo(x,y);ctx.lineTo(u,v);ctx.stroke();
};
function surface(id) {
  const canvas=el(id), w=canvas.clientWidth, h=canvas.clientHeight, ratio=window.devicePixelRatio || 1;
  canvas.width=Math.round(w*ratio);canvas.height=Math.round(h*ratio);
  const ctx=canvas.getContext('2d');
  ctx.scale(ratio,ratio);ctx.font='12px system-ui';ctx.textAlign='right';
  return {ctx,w,h};
}
const X = (t,w) => 64 + (w-81)*t/end;
function grid(ctx,w,y0,y1,levels,scale,width=60) {
  for (let j=0;j<=levels;j++) {
    const y=y1-(y1-y0)*j/levels;
    stroke(ctx,width,y,w-17,y,'#384844');
    ctx.fillStyle='#c0ccc8';ctx.textAlign='right';
    ctx.fillText(tick(scale(j/levels)),width-7,y+4);
  }
}
function xAxis(ctx,w,bottom) {
  ctx.fillStyle='#c0ccc8';ctx.textAlign='center';
  for (let t=0;t<=end;t+=300) ctx.fillText((t/60)+'′',X(t,w),bottom+19);
}
function drawHistory() {
  const {ctx,w,h}=surface('history'), top=29, bottom=h-26;
  const delta=el('format').selectedIndex===1;
  const curves=delta ? [series[1].map((v,k)=>v-series[0][k])] : series;
  let min=Math.min(...curves.flat()),max=Math.max(...curves.flat());
  if (delta) { min=Math.min(min,0);max=Math.max(max,0); }
  if (max-min<1e-12) { const d=Math.max(.0001,Math.abs(max)*.005);min-=d;max+=d; }
  const Y=v=>bottom-(bottom-top)*(v-min)/(max-min);
  const mark=(t1,t2,colour) => {
    ctx.fillStyle=colour;ctx.fillRect(X(t1,w),top,X(t2,w)-X(t1,w),bottom-top);
  };
  mark(1200,end,'#97d3fd0e');
  const door=pair.some(r=>r===experiment.runs.opened);
  if (door) mark(480,500,'#ffc17b42');
  ctx.fillStyle='#c0ccc8';ctx.textAlign='center';ctx.fillText('Rest',X(1350,w),16);
  if (door) ctx.fillText('Door',X(490,w),16);
  ctx.textAlign='right';ctx.fillText(delta ? channel.deltaUnit : channel.unit,57,16);
  grid(ctx,w,top,bottom,4,f=>min+f*(max-min),64);xAxis(ctx,w,bottom);
  if (min<0 && max>0) stroke(ctx,64,Y(0),w-17,Y(0),'#8d9d97');
  stroke(ctx,X(time(),w),top,X(time(),w),bottom,'#f8f0df');
  curves.forEach((values,i)=>{
    const c=delta?'#ffeaac':colours[i];
    ctx.strokeStyle=c;ctx.lineWidth=2;ctx.setLineDash(i?[5,4]:[]);ctx.beginPath();
    values.forEach((v,k)=>ctx.lineTo(X(times[k],w),Y(v)));
    ctx.stroke();ctx.setLineDash([]);
    ctx.beginPath();ctx.arc(X(time(),w),Y(values[at]),i?3:5,0,2*Math.PI);
    ctx.fillStyle=c;ctx.fill();
  });
}
function drawSection() {
  const {ctx,w,h}=surface('section'), top=28,bottom=h-14;
  const Y=m=>bottom-(bottom-top)*m/yMax;
  grid(ctx,w,top,bottom,4,f=>yMax*f*1e3);
  ctx.fillStyle='#c0ccc8';ctx.fillText('mm',53,16);
  for (const i of [0,1]) {
    const step=(w-77)/2, cx=60+step*(i+.5), dx=step*.29;
    const rows=cells(i), roof=rows[rows.length-1][high];
    ctx.fillStyle=colours[i];ctx.textAlign='center';
    ctx.fillText((i?'B':'A')+'  '+fmt(roof*1e3,2)+' mm',cx,16);
    for(const cell of rows) {
      const y=Y(cell[high]), height=Y(cell[low])-y;
      ctx.fillStyle=colour(cell);
      ctx.fillRect(cx-dx,y,dx*2,height);
      if (height>4) stroke(ctx,cx-dx,y,cx+dx,y,'#13201f70');
    }
    stroke(ctx,cx-dx-6,bottom,cx+dx+6,bottom,'#bdcbc6',3);
    const n=probeIndex(i), selected=rows[n], y=(Y(selected[low])+Y(selected[high]))/2;
    stroke(ctx,cx-dx-6,y,cx+dx+6,y,'#13201f',3);
    stroke(ctx,cx-dx-6,y,cx+dx+6,y,'#fffefa',1.25);
    const key=i?'B':'A';
    put('probe'+key,key+'  '+label(local.at(selected),local.unit));
    put('range'+key,'Cell '+(n+1)+'/'+rows.length+' · '+fmt(1e3*selected[low],2)+'–'+fmt(1e3*selected[high],2)+' mm');
  }
}
function drawMap() {
  const {ctx,w,h}=surface('heatmap'), height=(h-73)/2;
  for (const i of [0,1]) {
    const top=19+i*(height+22),bottom=top+height;
    // Snap shared edges to the same display pixel to avoid false dark seams.
    const ratio=ctx.getTransform().a;
    const pixel=v=>Math.round(v*ratio)/ratio;
    const Y=m=>pixel(bottom-height*m/yMax);
    ctx.fillStyle=colours[i];ctx.textAlign='right';ctx.fillText((i?'B':'A')+' · mm',57,top-7);
    grid(ctx,w,top,bottom,2,f=>yMax*f*1e3,64);
    snapshots.forEach((t,k)=>{
      const x0=pixel(X(t,w)), x1=k+1<snapshots.length?pixel(X(snapshots[k+1],w)):x0+1;
      for (const v of pair[i].sections[t]) {
        ctx.fillStyle=colour(v);
        ctx.fillRect(x0,Y(v[high]),x1-x0,Y(v[low])-Y(v[high]));
      }
    });
    stroke(ctx,X(time(),w),top,X(time(),w),bottom,'#0d1616',3);
    stroke(ctx,X(time(),w),top,X(time(),w),bottom,'#f8f0df');
    if(i===1)xAxis(ctx,w,bottom);
  }
}
function jumpButton(t,title) {
  const b=document.createElement('button');
  b.textContent=title;b.title=clock(t);b.onclick=()=>{stop();seek(closest(times,t))};
  el('jumps').append(b);
}
function setSignal() {
  channel=quantity(el('signal').value,signals,experiment.channels);
  channel.deltaUnit=channel.unit==='°C'?'K':channel.unit==='%'?'pp':channel.unit;
  series=pair.map(r=>times.map(t=>channel.at(r.trace[t])));
  el('jumps').replaceChildren();
  jumpButton(0,'Start');
  const depth=experiment.channels.indexOf('depth_m');
  const highest=pair.map(r=>times.reduce((z,t)=>r.trace[t][depth]>r.trace[z][depth]?t:z,0));
  jumpButton(highest[0],highest[0]===highest[1]?'Peak thickness':'Peak A');
  if(highest[0]!==highest[1])jumpButton(highest[1],'Peak B');
  if(pair.includes(experiment.runs.opened)) {
    jumpButton(480,'Door opens');jumpButton(500,'Door shuts');
  }
  const gap=i=>Math.abs(series[1][i]-series[0][i]);
  const peak=times.reduce((best,_,i)=>gap(i)>gap(best)?i:best,0);
  if(gap(peak)>0)jumpButton(times[peak],'Largest gap');
  jumpButton(1200,'Removal');jumpButton(1500,'End');
  const stage=document.createElement('span');stage.id='stage';el('jumps').append(stage);
  const summary=gap(peak)===0?'Identical recorded values.':
    'Largest gap '+label(gap(peak),channel.deltaUnit,4)+' at '+times[peak]+' s.';
  put('traceNote',summary+' '+channel.note);
}
function setField() {
  local=quantity(el('view').value,views,experiment.quantities);
  let min=Infinity,max=-Infinity;
  for(const r of pair) for(const t of snapshots) for(const row of r.sections[t]){
    const v=local.at(row);min=Math.min(min,v);max=Math.max(max,v);
  }
  if(local.unit==='%'){min=0;max=100}
  else if(max===min){const d=Math.max(1e-6,Math.abs(min)*.01);min-=d;max+=d}
  limits=[min,max];
  put('lo',label(min,local.unit,2));put('hi',label(max,local.unit,2));
  const extensive=local.title.endsWith('per cell');
  put('mapNote',local.title+' · one colour scale for both runs');
  put('method',(local.note || '')+(extensive?' Per-cell quantities depend on the mesh. ':' ')+
    'Each strip shows a recorded section up to the next sample. Vertical positions use the computed cell faces. Width is schematic.');
}
function choose(t) {
  pair=[el('armA'),el('armB')].map(s=>experiment.runs[s.value]);
  function common(key) {
    return Object.keys(pair[0][key]).filter(v=>v in pair[1][key]).map(Number).sort((a,b)=>a-b);
  }
  times=common('trace');snapshots=common('sections');
  const describe=r=>{
    const p=r.settings;
    return +(+p.batch_kg*1000).toFixed(3)+' g · '+p.initial_C.replace(/\.0$/,'')+' °C start · '+p.oven_C+' °C oven · '+
      +(100*p.gas_fraction).toFixed(3)+'% gas · '+p.cells+' cells · '+p.hz+' Hz';
  };
  put('conditionsA',describe(pair[0]));put('conditionsB',describe(pair[1]));
  el('scrub').max=times.length-1;
  const counts=pair.map(r=>r.sections[0].length);
  el('probe').max=Math.max(...counts)-1;
  el('probe').value=Math.floor(+el('probe').max/2);
  yMax=0;
  for(const r of pair)for(const s of snapshots) {
    const rows=r.sections[s];yMax=Math.max(yMax,rows[rows.length-1][high]);
  }
  yMax=Math.ceil(yMax*250)*.004;
  setSignal();setField();
  if (t===undefined) {
    const depth=experiment.channels.indexOf('depth_m');
    const gap=t=>Math.abs(pair[0].trace[t][depth]-pair[1].trace[t][depth]);
    t=snapshots.reduce((z,x)=>gap(x)>gap(z)?x:z,0);
  }
  seek(closest(times,t));
}
function seek(index) {
  at=bound(index,0,times.length-1);snap=earlier(snapshots,time());
  el('scrub').value=at;
  put('time',clock(time()));
  el('scrub').setAttribute('aria-valuetext',time()+' seconds');
  const door=pair.includes(experiment.runs.opened) && time()>=480 && time()<500;
  put('stage',time()+' s · '+(time()>=1200?'Resting':door?'Door intervention':'Heating'));
  put('fieldTime',(snapshots[snap]===time()?'':'Last sample · ')+clock(snapshots[snap]));
  put('va',label(series[0][at],channel.unit));put('vb',label(series[1][at],channel.unit));
  const delta=series[1][at]-series[0][at];
  put('diff',(delta>0?'+':'')+label(delta,channel.deltaUnit,4));
  drawHistory();drawSection();drawMap();
}
function stop() {
  cancelAnimationFrame(playFrame);put('play','Play');
}
function play(now) {
  const target=anchorRecord+(now-anchorTime)*parseInt(el('rate').value,10)/1000;
  const i=earlier(times,target);
  if(i!==at)seek(i);
  if(at===times.length-1)stop();
  else playFrame=requestAnimationFrame(play);
}
el('play').onclick=()=>{
  if(el('play').textContent==='Pause'){stop();return}
  if(at===times.length-1)seek(0);
  anchorTime=performance.now();anchorRecord=time();put('play','Pause');
  playFrame=requestAnimationFrame(play);
};
el('rate').onchange=()=>{anchorTime=performance.now();anchorRecord=time()};
el('scrub').oninput=e=>{stop();seek(+e.target.value)};
el('probe').oninput=drawSection;
for(const id of ['history','heatmap']) {
  el(id).onclick=e=>{
    const w=el(id).clientWidth;
    const samples=id==='history'?times:snapshots;
    const t=end*(e.offsetX-64)/(w-81);
    stop();seek(closest(times,samples[id==='history'?closest(samples,t):earlier(samples,t)]));
  };
}
el('section').onclick=e=>{
  const w=el('section').clientWidth,h=el('section').clientHeight;
  const i=e.offsetX<(w-77)/2+60?0:1;
  const z=yMax*(h-14-e.offsetY)/(h-42);
  const rows=cells(i), j=rows.findIndex(r=>r[low]<=z && z<=r[high]);
  if(j<0)return;
  el('probe').value=Math.round(j/(rows.length-1)*+el('probe').max);
  drawSection();
};
for(const id of ['armA','armB']){
  for(const run of Object.keys(experiment.runs)){
    el(id).add(new Option(labels[run] || run.replaceAll('_',' '),run));
  }
  el(id).onchange=()=>{stop();choose(time())};
}
el('armA').value='closed';el('armB').value='opened';
for(const [key,title] of signals)el('signal').add(new Option(title,key));
for(const [key,title] of views)el('view').add(new Option(title,key));
el('signal').onchange=()=>{setSignal();seek(at)};
el('format').onchange=drawHistory;
el('view').onchange=()=>{setField();drawMap();drawSection()};
for(const [name,digest] of Object.entries(experiment.hashes)) {
  const row=document.createElement('p'),hash=document.createElement('code');
  hash.textContent=digest;row.append(name+' · SHA-256 ',hash);el('sources').append(row);
}
window.addEventListener('resize',()=>seek(at));
choose();
