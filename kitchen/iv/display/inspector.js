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
      experiment.quantities.map(()=>blocks[record.f].getFloat64(8*j++,true)));
    // The raw CSV stores the full band cost once, at its first cell only.
    const rows=record.sections[s],width=rows.length/record.settings.bands;
    const index=experiment.quantities.indexOf('fracture_J');
    const col=k=>experiment.quantities.indexOf(k);
    for(let i=0;i<rows.length;i++){
      const v=rows[i],area=+record.settings.area_m2;
      v[index]=rows[i-i%width][index];
      const gap=area*(v[col('gap_high_m')]-v[col('gap_low_m')]);
      const total=area*(v[col('high_m')]-v[col('low_m')]);
      v.push((v[col('gas_m3')]-gap)/(total-gap));
    }
  }
}
experiment.quantities.push('dispersed');
delete experiment.streams;
const el = id => document.getElementById(id);
const put = (id, message) => el(id).textContent = message;
const labels = {
  closed: 'Reference · uninterrupted', opened: 'Door open for 20 s', repeat: 'Identical repeat',
  low_gas: 'Initial gas · 1%', high_gas: 'Initial gas · 5%', wetter: 'Greater hydration',
  colder: 'Colder batter · 10 °C', cooler: 'Cooler oven · 180 °C', stiffer: 'Higher stiffness', softer: 'Lower stiffness',
  cool_tin: 'Cold tin · 20 °C', weak_wall: 'Weaker adhesion', strong_wall: 'Stronger adhesion',
  weak_matrix: 'Lower separation work', strong_matrix: 'Higher separation work',
  no_separation: 'Separation suppressed', locked_wall: 'Wall release suppressed',
  edge_sealed: 'Sealed edge', plane_only: 'Edge vent at plane only',
  low_flow: 'Lower permeability', high_flow: 'Higher permeability', higher_diffusion: 'Higher diffusivity',
  two_zones: 'Two material bands', eight_zones: 'Eight material bands',
  fine_time: 'Shorter integration step',
  coarse_time: 'Longer integration step', fine_space: 'Finer mesh', coarse_space: 'Coarser mesh',
  popover_240: 'Popover comparison · 240 °C',
  plain_150: 'Plain comparison · 150 °C', plain_200: 'Plain comparison · 200 °C',
  plain_240: 'Plain comparison · 240 °C'
};
const ambient = 101325;
const pressure = 'Gauge pressure relative to 101.325 kPa. The source records absolute pressure.';
const gapNote = 'Sum of the planar gas volumes in separated layers. It cannot show the shape of a cavity.';
const sideNote = 'Direct contact with the tin wall. The fixed base is excluded.';
const damageNote = 'A separated band remains marked when its gap closes.';
const through = 'Cumulative absolute exchange across internal faces. The same mass can cross more than one face.';
const structure = 'This is a setting proxy. Strength and failure require separate measurements.';
const heating = 'The prescribed air and wall histories switch to room conditions at removal.';
const vapor = 'Vapour inside the specimen. Use the outlet and inlet histories to examine exchange.';
const geometry = 'The moving section includes the gas spaces. The footprint stays fixed.';
const cumulative = 'Accumulated since the start of this calculation.';
const signals = [
  ['depth_m','Thickness','mm',1e3,geometry],
  ['gap_m3','Planar gap volume','mL',1e6,gapNote],
  ['largest_gap_m','Largest planar opening','mm',1e3,'Widest aperture in a single band at each trace sample.'],
  ['broken_bands','Separated bands','',1,damageNote],
  ['detached_bands','Bands released from wall','',1,'Irreversible loss of adhesion in the model. No radial gap width is calculated.'],
  ['contact_m2','Side contact area','cm²',1e4,sideNote],
  ['free_m2','Exposed area','cm²',1e4,'Surface facing the external air. A gap inside a layer is excluded.'],
  ['peak_void','Largest gas fraction','%',100,'Combined dispersed and gap fractions in the most gas-rich layer.'],
  ['total_m3','Total volume','mL',1e6,geometry],
  ['gas_m3','Gas volume','mL',1e6,'Total volume of all gas spaces in the column.'],
  ['pressure_Pa','Mean gas pressure','kPa',1e-3,pressure+' The mean is weighted by gas volume.',ambient],
  ['peak_Pa','Highest cell pressure','kPa',1e-3,pressure+' The highest cell can change with time.',ambient],
  ['centre_C','Centre temperature','°C',1,'Temperature at the middle of the current depth.'],
  ['top_C','Top cell temperature','°C',1,'Temperature inside the outermost cell.'],
  ['mean_C','Mean temperature','°C',1,'Weighted by dry material and liquid water mass in each layer.'],
  ['support','Structural support','%',100,structure],
  ['gelatinized','Gelatinised starch','%',100,'Fraction transformed in the model.'],
  ['coagulated','Coagulated protein','%',100,'Fraction transformed in the model.'],
  ['mass_kg','Total mass','g',1e3,'Material mass in the specimen, excluding the tin.'],
  ['liquid_kg','Liquid water','g',1e3,'Water retained in the condensed material.'],
  ['vapor_kg','Retained vapour','mg',1e6,vapor],
  ['air_kg','Retained dry air','mg',1e6,'Current pore inventory includes any dry air drawn in from the room or oven.'],
  ['through_air_kg','Air between layers','mg',1e6,through],
  ['through_vapor_kg','Vapour between layers','mg',1e6,through],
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
  ['interface_J','Interface energy','mJ',1e3,'Energy assigned to the interfaces in the model.'],
  ['storage_J','Stored energy','J',1,'Combined thermal and mechanical storage includes the tin.'],
  ['residual_J','Energy residual','nJ',1e9,'A small residual checks accounting. It cannot establish predictive accuracy.'],
  ['residual_kg','Mass residual','pg',1e15,'A small residual checks accounting. It cannot establish predictive accuracy.']
];
const views = [
  ['temp_C','Temperature','°C',1],
  ['void','Gas fraction','%',100,'Each layer includes both dispersed pores and any planar gap.'],
  ['dispersed','Dispersed gas fraction','%',100,'Pore gas divided by layer volume after removing the planar gap from both volumes.'],
  ['contact_m2','Side contact per cell','cm²',1e4,sideNote],
  ['free_m2','Exposed area per cell','cm²',1e4],
  ['broken','Separation flag','',1,damageNote+' One indicates separation.'],
  ['detached','Wall release flag','',1,'One indicates a detached layer.'],
  ['fracture_J','Interface energy per band','mJ',1e3,'Every constituent cell shows the same band total. Sum once per band.'],
  ['moisture','Liquid mass fraction','%',100,'Liquid water divided by condensed mass.'],
  ['support','Structural support','%',100,structure],
  ['pressure_Pa','Pore pressure','kPa',1e-3,pressure,ambient],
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
// A single conversion covers the plot, probes and legend.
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
const field = key => experiment.quantities.indexOf(key);
const gapBase=field('gap_low_m'), gapTop=field('gap_high_m');
const contact=field('contact_m2'), detached=field('detached'), broken=field('broken');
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
// Use the computed cell bounds. Only the centre interval is a planar void.
// Never widen subpixel apertures. Outer markers report interface status separately.
function stratum(ctx,row,x,width,Y) {
  ctx.fillStyle=colour(row);
  ctx.fillRect(x,Y(row[high]),width,Y(row[low])-Y(row[high]));
  if (row[gapTop]>row[gapBase]) {
    ctx.fillStyle='#070c0c';
    ctx.fillRect(x,Y(row[gapTop]),width,Y(row[gapBase])-Y(row[gapTop]));
  }
}
function drawSection() {
  const {ctx,w,h}=surface('section'), top=28,bottom=h-14;
  const px=ctx.getTransform().a;
  const Y=m=>Math.round(px*(bottom-(bottom-top)*m/yMax))/px;
  grid(ctx,w,top,bottom,4,f=>yMax*f*1e3);
  ctx.fillStyle='#c0ccc8';ctx.fillText('mm',53,16);
  for (const i of [0,1]) {
    const step=(w-77)/2, cx=60+step*(i+.5), dx=step*.29;
    const rows=cells(i), roof=rows[rows.length-1][high];
    ctx.fillStyle=colours[i];ctx.textAlign='center';
    ctx.fillText((i?'B':'A')+'  '+fmt(roof*1e3,2)+' mm',cx,16);
    const p=pair[i].settings, span=rows.length/p.bands;
    const perimeter=+(p.perimeter_m || 2*Math.sqrt(Math.PI*p.area_m2));
    for(const cell of rows) {
      const y=Y(cell[high]), height=Y(cell[low])-y;
      stratum(ctx,cell,cx-dx,2*dx,Y);
      if(cell[field('dispersed')]>=.74){
        ctx.save();ctx.beginPath();
        for(const [lo,hi] of [[cell[low],cell[gapBase]],[cell[gapTop],cell[high]]]){
          if(Y(lo)>Y(hi))ctx.rect(cx-dx,Y(hi),dx*2,Y(lo)-Y(hi));
        }
        ctx.clip();
        for(let x=cx-dx-height;x<cx+dx;x+=8) stroke(ctx,x,y+height,x+height,y,'#0a121353',1.25);
        ctx.restore();
      }
      if (height>4) stroke(ctx,cx-dx,y,cx+dx,y,'#13201f70');
      // Wall contact occupies the material below the rim, excluding the gap.
      let length=cell[contact]/perimeter;
      for(const [lo,hi] of [[cell[low],cell[gapBase]],[cell[gapTop],cell[high]]]){
        const end=Math.min(hi,lo+length);
        if(end>lo) {
          for(const x of [cx-dx-3,cx+dx+3])stroke(ctx,x,Y(lo),x,Y(end),'#f3dda8',2.5);
          length-=end-lo;
        }
      }
    }
    // Each separated material band has at most one gap, even on a fine mesh.
    for(let j=0;j<rows.length;j+=span) {
      if(!rows[j][broken])continue;
      const mid=(Y(rows[j][low])+Y(rows[j+span-1][high]))/2,x=cx+dx+6;
      ctx.fillStyle='#fa9276';
      ctx.beginPath();ctx.moveTo(x,mid);ctx.lineTo(x+7,mid-4);ctx.lineTo(x+7,mid+4);ctx.fill();
    }
    stroke(ctx,cx-dx-6,bottom,cx+dx+6,bottom,'#bdcbc6',3);
    const n=probeIndex(i), selected=rows[n], y=(Y(selected[low])+Y(selected[high]))/2;
    for(const x of [cx-dx-6,cx+dx-6]){
      stroke(ctx,x,y,x+12,y,'#13201f',3);
      stroke(ctx,x,y,x+12,y,'#fffefa',1.25);
    }
    const key=i?'B':'A';
    put('probe'+key,key+'  '+label(local.at(selected),local.unit));
    const first=n-n%span;
    const band=rows.slice(first,first+span);
    const open=band.reduce((u,v)=>u+v[gapTop]-v[gapBase],0);
    const seam=selected[broken]?(open>0?'Band gap '+label(open*1e3,'mm'):'Band gap closed'):'Band intact';
    const bond=selected[detached]?'detached':selected[contact]>0?'wall contact':'no contact';
    put('state'+key,seam+' · '+bond);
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
        stratum(ctx,v,x0,x1-x0,Y);
      }
    });
    if(el('track').checked){
      const index=probeIndex(i);
      for(const face of [low,high]) {
        for(const [width,ink] of [[2.5,'#101615c0'],[1,'#f8f0df']]) {
          ctx.lineWidth=width;ctx.strokeStyle=ink;ctx.beginPath();
          snapshots.forEach((t,k)=>{
            const y=Y(pair[i].sections[t][index][face]);
            ctx.lineTo(X(t,w),y);ctx.lineTo(X(snapshots[k+1]??t,w),y);
          });
          ctx.stroke();
        }
      }
    }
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
  if(gap(peak)>0)jumpButton(times[peak],'Largest difference');
  for (const [name,title] of [['broken_bands','Separation seen'],['detached_bands','Wall release seen']]) {
    const k=experiment.channels.indexOf(name);
    const t=snapshots.find(t=>pair.some(r=>r.trace[t][k]>0));
    if (t!==undefined) jumpButton(t,title);
  }
  jumpButton(1200,'Removal');jumpButton(1500,'End');
  const stage=document.createElement('span');stage.id='stage';el('jumps').append(stage);
  const summary=gap(peak)===0?'Identical recorded values.':
    'Largest difference '+label(gap(peak),channel.deltaUnit,4)+' at '+times[peak]+' s.';
  put('traceNote',summary+' '+channel.note);
}
function setField() {
  local=quantity(el('view').value,views,experiment.quantities);
  let min=Infinity,max=-Infinity;
  for(const r of pair) for(const t of snapshots) for(const row of r.sections[t]){
    const v=local.at(row);min=Math.min(min,v);max=Math.max(max,v);
  }
  if(local.unit==='%'){min=0;max=100}
  else if(['broken','detached'].includes(el('view').value)){min=0;max=1}
  else if(max===min){const d=Math.max(1e-6,Math.abs(min)*.01);min-=d;max+=d}
  limits=[min,max];
  put('lo',label(min,local.unit,2));put('hi',label(max,local.unit,2));
  const extensive=local.title.endsWith('per cell');
  put('mapNote',local.title+' · one colour scale for both runs');
  put('method',(local.note || '')+(extensive?' Per-cell quantities depend on the mesh. ':' ')+
    'Each strip holds one recorded section until the next sample. Black intervals show the computed planar gaps. Width is schematic.');
}
const setupFields=[
  ['flour_kg','Flour','g',1e3],['egg_kg','Egg','g',1e3],['fluid','Liquid'],['fluid_kg','Added liquid','g',1e3],
  ['tin_C','Initial metal temperature','°C'],['gas_fraction','Initial gas loading','%',100],
  ['native_Pa','Initial stiffness','Pa'],['set_Pas','Added setting viscosity','Pa·s'],
  ['set_Pa','Added setting stiffness','kPa',1e-3],['permeability_m2','Permeability','m²'],
  ['diffusivity_m2_s','Gas diffusivity','m²/s'],['separation_Jm2','Separation work','J/m²'],
  ['adhesion_Jm2','Adhesion work','J/m²'],['open_sinv','Edge leak coefficient','1/s'],['bands','Bands'],
  ['plane_only','Edge vent at plane only'],['fixed_channels','Fixed transport channels'],['instant_rewet','Reconnect liquid at zero gap']
];
function showInputs() {
  const table=el('settings');table.replaceChildren();
  for(const [key,title,unit='',factor=1] of setupFields) {
    if(!pair.every(r=>key in r.settings))continue;
    const row=table.insertRow();
    const header=document.createElement('th');header.textContent=title;header.scope='row';row.append(header);
    for(const run of pair) {
      const raw=run.settings[key];
      const flag=key==='plane_only'||key==='fixed_channels'||key==='instant_rewet';
      row.insertCell().textContent=flag?(Number(raw)?'Yes':'No'):
        key==='fluid'?raw:Number((Number(raw)*factor).toPrecision(6))+' '+unit;
    }
  }
}
const value=(run,t,key)=>run.trace[t][experiment.channels.indexOf(key)];
const change=(run,t,key)=>(value(run,t,key)-value(run,0,key))*1e6;
function budget(run,t) {
  const total=change(run,t,'total_m3'), gas=change(run,t,'gas_m3'), gap=change(run,t,'gap_m3');
  return [total-gas,gas-gap,gap,total];
}
let budgetRange;
function setupBudget() {
  budgetRange=0;
  for(const [i,key] of ['A','B'].entries()){
    for(const t of times)for(const v of budget(pair[i],t))budgetRange=Math.max(budgetRange,Math.abs(v));
    const panel=el('balance'+key);
    const title=document.createElement('h3');
    title.textContent=key+'  ·  '+el('arm'+key).selectedOptions[0].textContent;
    panel.replaceChildren(title);
    for(const name of ['Condensed','Pore gas','Planar gaps','Total']){
      const tag=document.createElement('span'),bar=document.createElement('div');
      tag.textContent=name;bar.append(document.createElement('i'));bar.setAttribute('aria-hidden','true');
      panel.append(tag,bar,document.createElement('output'));
    }
  }
  put('balanceLabel','The centre line marks no change from the starting volume. Bars extend to the left for contraction and to the right for growth. Each half spans '+label(budgetRange,'mL',2)+'. Pore gas excludes planar gaps.');
}
function showBudget() {
  put('balanceNote','Change from start · '+clock(time()));
  for(const [i,key] of ['A','B'].entries()) {
    const row=el('balance'+key);
    const amounts=row.querySelectorAll('output'),bars=row.querySelectorAll('i');
    budget(pair[i],time()).forEach((v,k)=>{
      const span=budgetRange===0?0:50*v/budgetRange;
      bars[k].style.left=(50+Math.min(span,0))+'%';
      bars[k].style.width=Math.abs(span)+'%';
      amounts[k].textContent=(v>0?'+':'')+label(v,'mL',2);
    });
  }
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
  const peaks=pair.map(r=>times.reduce((a,b)=>value(r,b,'peak_void')>value(r,a,'peak_void')?b:a,0));
  el('warning').hidden=pair.every((r,i)=>value(r,peaks[i],'peak_void')<.74);
  put('extreme','Peak including planar gaps · '+pair.map((r,i)=>(i?'B':'A')+' '+
    label(value(r,peaks[i],'peak_void')*100,'%',2)+' at '+clock(peaks[i])).join('  /  '));
  const target=el('pores');
  target.replaceChildren('Peak dispersed fraction  ');
  pair.forEach((run,i)=>{
    let peak=-Infinity,t=0,j=0;
    for(const s of snapshots)run.sections[s].forEach((cell,n)=>{
      if(cell[field('dispersed')]>peak){peak=cell[field('dispersed')];t=s;j=n}
    });
    const b=document.createElement('button');
    b.textContent=(i?'B':'A')+' · '+label(peak*100,'%',2)+' at '+clock(t)+' ↗';
    b.title='Inspect cell '+(j+1)+' at '+t+' s';
    b.onclick=()=>{
      stop();
      el('probe').value=Math.round(j*el('probe').max/(run.sections[t].length-1));
      el('view').value='dispersed';
      setField();seek(closest(times,t));
    };
    target.append(b);
  });
  setSignal();setField();showInputs();setupBudget();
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
  const count=k=>pair.map(r=>value(r,time(),k)).join(' / ');
  put('interfaces','A / B   ·   separated bands '+count('broken_bands')+'   ·   wall releases '+count('detached_bands'));
  el('previous').disabled=time()<=0;
  el('next').disabled=time()>=end;
  showBudget();drawHistory();drawSection();drawMap();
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
el('previous').onclick=()=>{stop();seek(closest(times,snapshots[snap-(time()===snapshots[snap]?1:0)]))};
el('next').onclick=()=>{stop();seek(closest(times,snapshots[snap+1]))};
el('play').onclick=()=>{
  if(el('play').textContent==='Pause'){stop();return}
  if(at===times.length-1)seek(0);
  anchorTime=performance.now();anchorRecord=time();put('play','Pause');
  playFrame=requestAnimationFrame(play);
};
el('rate').onchange=()=>{anchorTime=performance.now();anchorRecord=time()};
el('scrub').oninput=e=>{stop();seek(+e.target.value)};
el('probe').oninput=()=>{drawSection();if(el('track').checked)drawMap()};
el('track').onchange=drawMap;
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
  drawSection();if(el('track').checked)drawMap();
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
