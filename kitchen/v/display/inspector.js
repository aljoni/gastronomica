// Decode one block at a time, keeping all numeric probes in binary64.
const field = key => experiment.quantities.indexOf(key);
const low=field('low_m'), high=field('high_m'), inner=field('inner_m'), outer=field('outer_m');
const gapBase=field('gap_low_m'), gapTop=field('gap_high_m');
const contact=field('contact_m2'), detached=field('detached'), broken=field('broken');
function stream(index, length) {
  const raw=atob(experiment.streams[index]), buf=new Uint8Array(raw.length);
  for(let i=0;i<raw.length;i++)buf[i]=raw.charCodeAt(i);
  const view=new DataView(buf.buffer);
  let pos=0;
  return ()=>Array.from({length},()=>view.getFloat64(8*pos++,true));
}
for (const r of Object.values(experiment.runs)) {
  const trace=stream(r.t,experiment.channels.length);
  const read=stream(r.f,experiment.quantities.length);
  r.trace={};r.sections={};
  for(const s of r.times)r.trace[s]=trace();
  for(const s of r.snapshots){
    r.sections[s]=Array.from({length:+r.settings.cells*r.settings.rings},(_,j)=>{
      const a=read(), base=s===0?a:r.sections[0][j];
      const area=Math.PI*(a[outer]-a[inner])*(a[outer]+a[inner]);
      a.push(a[field('gas_m3')]/(area*(a[high]-a[low])),
             a[outer]-base[outer],a[high]-base[high],a[gapTop]-a[gapBase],a[high]-a[low]);
      return a;
    });
  }
}
experiment.quantities.push('void','radial_m','vertical_m','gap_m','thickness_m');
delete experiment.streams;
const el = id => document.getElementById(id);
const put = (id, message) => el(id).textContent = message;
const labels = {
  closed: 'Reference · uninterrupted', opened: 'Door open for 20 s', repeat: 'Identical repeat',
  column:'One column · uninterrupted', column_door:'One column · door open for 20 s',
  wet_contact:'Immediate liquid reconnection', permanent:'Permanent liquid barrier',
  exposed:'Exposed slit vent · uninterrupted', exposed_door:'Exposed slit vent · door open for 20 s',
  no_drag:'No aperture damping', fixed_area:'Fixed annular areas', no_radial:'No radial exchange',
  low_gas: 'Initial gas · 1%', high_gas: 'Initial gas · 5%', wetter: 'Greater hydration',
  colder: 'Colder batter · 10 °C', cooler: 'Cooler oven · 180 °C', stiffer: 'Higher stiffness', softer: 'Lower stiffness',
  cool_tin: 'Cold tin · 20 °C', weak_wall: 'Weaker adhesion', strong_wall: 'Stronger adhesion',
  strong_matrix: 'Higher separation work',
  low_flow: 'Lower permeability', high_flow: 'Higher permeability', higher_diffusion: 'Higher diffusivity',
  popover_240: 'Popover comparison · 240 °C',
  plain_150: 'Plain comparison · 150 °C', plain_200: 'Plain comparison · 200 °C',
  plain_240: 'Plain comparison · 240 °C'
};
const ambient = 101325;
const pressure = 'Gauge pressure relative to 101.325 kPa. The source records absolute pressure.';
const gapNote = 'Volume of the computed openings. This does not establish connection across rings.';
const sideNote = 'Direct contact with the tin wall. The fixed base is excluded.';
const damageNote = 'A separated band remains marked when its gap closes.';
const through = 'Cumulative absolute exchange across internal faces. The same mass can cross more than one face.';
const structure = 'This is a setting proxy. Strength and failure require separate measurements.';
const heating = 'The prescribed air and wall histories switch to room conditions at removal.';
const vapor = 'Vapour inside the specimen. Use the outlet and inlet histories to examine exchange.';

const cumulative = 'Accumulated since the start of the experiment.';
const geometry = 'The ring heights include their internal gas spaces.';
const signals = [
  ['depth_m','Mean depth','mm',1e3,'Total volume divided by the footprint. '+geometry],
  ['axis_m','Depth at axis','mm',1e3,'Depth of the innermost ring.'],
  ['rim_m','Depth at wall','mm',1e3,'Depth of the outermost ring.'],
  ['max_move_m','Radial displacement','mm',1e3,'Largest radial displacement reported by the solver.'],
  ['wall_load_Pa','Wall load','kPa',1e-3,'Signed normal constraint relative to ambient pressure.'],
  ['shape_J','Shape energy','mJ',1e3,'Mechanical energy associated with the radial geometry.'],
  ['radial_heat_J','Radial heat exchange','J',1,through],
  ['radial_liquid_kg','Radial liquid exchange','g',1e3,through],
  ['radial_air_kg','Radial dry air exchange','mg',1e6,through],
  ['radial_vapor_kg','Radial vapour exchange','mg',1e6,through],
  ['gap_m3','Planar gap volume','mL',1e6,gapNote],
  ['largest_gap_m','Largest planar opening','mm',1e3,'Widest aperture in a single band at each trace sample.'],
  ['broken','Separated bands','',1,damageNote],
  ['detached','Bands released from wall','',1,'Irreversible loss of adhesion in the model. No radial gap width is calculated.'],
  ['contact_m2','Side contact area','cm²',1e4,sideNote],
  ['free_m2','Exposed area','cm²',1e4,'Surface facing the external air. A gap inside a layer is excluded.'],
  ['peak_dispersed','Peak dispersed fraction','%',100,'Largest local fraction after subtracting the planar gap.'],
  ['gas_m3','Gas volume','mL',1e6,'All gas spaces including open planes.'],
  ['peak_Pa','Highest cell pressure','kPa',1e-3,pressure+' The highest cell can change with time.',ambient],
  ['mean_C','Mean temperature','°C',1,'Weighted by dry material and liquid water mass in each layer.'],
  ['support','Structural support','%',100,structure],
  ['mass_kg','Total mass','g',1e3,'Material mass in the specimen, excluding the tin.'],
  ['liquid_kg','Liquid water','g',1e3,'Water retained in the condensed material.'],
  ['vapor_kg','Retained vapour','mg',1e6,vapor],
  ['air_kg','Retained dry air','mg',1e6,'Current pore inventory includes any dry air drawn in from the room or oven.'],
  ['out_air_kg','Escaped dry air','mg',1e6,cumulative],
  ['out_vapor_kg','Escaped vapour','mg',1e6,cumulative+' Includes surface losses.'],
  ['in_air_kg','Admitted dry air','mg',1e6,cumulative],
  ['in_vapor_kg','Admitted vapour','mg',1e6,cumulative+' Includes surface gains.'],
  ['evap_kg','Evaporation','g',1e3,cumulative+' Water can also condense.'],
  ['condensed_kg','Condensation','g',1e3,cumulative],
  ['dissipation_J','Viscous dissipation','mJ',1e3,'Dissipated energy stays inside the model.'],
  ['defect_J','Work quadrature defect','mJ',1e3,'The endpoint pressure and integrated spring work use different quadratures.'],
  ['shape_loss_J','Shape dissipation','mJ',1e3,'Cumulative viscous contribution to the radial solve.'],
  ['max_correction_K','Peak energy correction','K',1,'Largest absolute temperature correction from shape storage so far.'],
  ['air_C','Surrounding air','°C',1,heating],
  ['tin_C','Tin temperature','°C',1,'The tin stays with the specimen during rest.'],
  ['heat_J','Boundary heat','J',1,cumulative],
  ['out_J','Energy leaving in gas','J',1,cumulative],
  ['in_J','Energy entering in gas','J',1,cumulative],
  ['work_J','Atmospheric work','J',1,cumulative+' This term counts the atmospheric load on changing gas volume.'],
  ['interface_J','Interface energy','mJ',1e3,'Energy assigned to the interfaces in the model.'],
  ['storage_J','Stored energy','J',1,'Combined thermal and mechanical storage includes the tin.'],
  ['residual_J','Energy residual','nJ',1e9,'A small residual checks accounting. It cannot establish predictive accuracy.'],
  ['residual_kg','Mass residual','pg',1e15,'A small residual checks accounting. It cannot establish predictive accuracy.']
];
const views = [
  ['temp_C','Temperature','°C',1],
  ['radial_m','Radial displacement','mm',1e3,'Outer boundary of the probed ring relative to its own starting position. Positive is outward.'],
  ['vertical_m','Vertical displacement','mm',1e3,'Upper face of the probed layer relative to its own initial height.'],
  ['gap_m','Local aperture','mm',1e3,'Gap within this cell. The probe separately reports the aperture across the band.'],
  ['thickness_m','Cell thickness','mm',1e3,'Current thickness including any gap.'],
  ['void','Gas fraction','%',100,'Each layer includes both dispersed pores and any planar gap.'],
  ['dispersed','Dispersed gas fraction','%',100,'Pore gas divided by layer volume after removing the planar gap from both volumes.'],
  ['contact_m2','Side contact per cell','cm²',1e4,sideNote],
  ['free_m2','Exposed area per cell','cm²',1e4],
  ['broken','Separation flag','',1,damageNote+' One indicates separation.'],
  ['detached','Wall release flag','',1,'One indicates a detached layer.'],
  ['moisture','Liquid mass fraction','%',100,'Liquid water divided by condensed mass.'],
  ['support','Structural support','%',100,structure],
  ['pressure_Pa','Pore pressure','kPa',1e-3,pressure,ambient],
  ['gas_m3','Gas volume per cell','mL',1e6],
  ['vapor_kg','Vapour per cell','mg',1e6],
  ['dry_kg','Dry mass per cell','mg',1e6],
  ['air_kg','Dry air per cell','mg',1e6],
  ['liquid_kg','Liquid water per cell','g',1e3],
  ['gelatinized','Gelatinised starch','%',100],
  ['coagulated','Coagulated protein','%',100],
  ['stress_Pa','Elastic stress','kPa',1e-3,'Stress follows the provisional constitutive model.'],
  ['conductivity_WmK','Thermal conductivity','W/(m·K)',1]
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

const count=(i,id)=>+pair[i].settings[id];
const indexOf=(control,n)=>Math.round(+el(control).value/Math.max(1,+el(control).max)*(n-1));
const ringIndex=i=>indexOf('ring',count(i,'rings'));
const layerIndex=i=>indexOf('probe',count(i,'cells'));
const probeIndex=i=>ringIndex(i)*count(i,'cells')+layerIndex(i);
function setIndex(control,n,j) {
  el(control).value=Math.round(j*el(control).max/Math.max(1,n-1));
}
const verticalSlice=(i,t)=>{
  const n=count(i,'cells'), r=ringIndex(i);
  return pair[i].sections[t].slice(r*n,(r+1)*n);
};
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
  const door=pair.some(r=>value(r,480,'door'));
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
// The radial section is mirrored once. A single length scale maps both axes.
// Round shared material edges to a common pixel to avoid false dark seams.
function drawSection(){
  for(const [i,key] of ['A','B'].entries()){
    const id='section'+key, run=pair[i], rows=cells(i);
    const n=+run.settings.cells, rings=+run.settings.rings, m=n/run.settings.bands;
    const R=rows.at(-1)[outer], radius=R*1e3;
    const top=12, left=32, right=18;
    const scale=(el(id).clientWidth-left-right)/(2*R), bottom=top+yMax*scale, cx=left+R*scale;
    el(id).style.height=Math.ceil(bottom+35)+'px';
    const {ctx,w}=surface(id), ratio=ctx.getTransform().a;
    const pixel=v=>Math.round(v*ratio)/ratio;
    const Y=z=>pixel(bottom-z*scale), X=r=>pixel(cx+r*scale);
    const tickCount=yMax*scale<110?2:4;
    grid(ctx,w,top,bottom,tickCount,f=>yMax*f*1e3,left);
    const indices=w<360?[-1,0,1]:[-1,-.5,0,.5,1];
    ctx.textAlign='center';ctx.fillStyle='#bed0cb';
    for(const x of indices){
      stroke(ctx,X(x*R),bottom,X(x*R),bottom+4,'#7c8e84');
      ctx.fillText(tick(Math.abs(x*radius)),X(x*R),bottom+18);
    }
    ctx.fillText('radius · mm',cx,bottom+33);
    const wallHeight=Math.min(.030,yMax);
    stroke(ctx,X(-R)-4,Y(0),X(R)+4,Y(0),'#879692',3);
    for(const sign of [-1,1]){
      stroke(ctx,X(sign*R)+sign*2,Y(0),X(sign*R)+sign*2,Y(wallHeight),'#62716d',3);
      for(const [j,c] of rows.entries()){
        const x=X(sign*c[inner]), x2=X(sign*c[outer]);
        const l=Math.min(x,x2), width=Math.abs(x-x2);
        const y=Y(c[high]), height=Y(c[low])-y;
        stratum(ctx,c,l,width,Y);
        if(c[field('dispersed')]>=.74){
          ctx.save();ctx.beginPath();
          for(const [lo,hi] of [[c[low],c[gapBase]],[c[gapTop],c[high]]])
            if(Y(lo)>Y(hi))ctx.rect(l,Y(hi),width,Y(lo)-Y(hi));
          ctx.clip();
          for(let x=l-height;x<l+width;x+=7)stroke(ctx,x,y+height,x+height,y,'#0a121383',1.25);
          ctx.restore();
        }
        if(height>4)stroke(ctx,l,y,l+width,y,'#13201f50');
        if(j%n===n-1)stroke(ctx,x2,y,x2,Y(0),'#13201f72');
        if(j>=rows.length-n){
          // Side markers lie outside the section. The aperture occupies no wall area.
          const wallX=x2+sign*3;
          for(const [lo,hi] of [[c[low],c[gapBase]],[c[gapTop],c[high]]]){
            if(lo<.03 && hi>lo && (c[detached] || c[contact]>0))
              stroke(ctx,wallX,Y(lo),wallX,Y(Math.min(.03,hi)),c[detached]?'#ff8469':'#f3dda8',3);
          }
        }
      }
    }
    for(const sign of [-1,1]){
      ctx.setLineDash([4,3]);ctx.lineWidth=1.4;ctx.strokeStyle='#fb765c';
      for(let j=0;j<rows.length;j+=m){
        const c=rows[j];
        if(!c[broken])continue;
        const left=X(sign*c[inner]), right=X(sign*c[outer]);
        const upper=Y(rows[j+m-1][high]);
        ctx.strokeRect(left,upper,right-left,Y(c[low])-upper);
      }
      ctx.setLineDash([]);
      const c=rows[probeIndex(i)], x=X(sign*c[inner]), x2=X(sign*c[outer]);
      for(const [width,col] of [[2.5,'#0c191a'],[1.2,'#fff6e8']]){
        ctx.strokeStyle=col;ctx.lineWidth=width;
        ctx.strokeRect(x,Y(c[high]),x2-x,Y(c[low])-Y(c[high]));
      }
    }
    ctx.setLineDash([3,4]);stroke(ctx,cx,top,cx,bottom,'#e8eee594');ctx.setLineDash([]);
    put('caption'+key,key+' · '+el('arm'+key).selectedOptions[0].text);
    put('summary'+key,'Axis '+fmt(rows[n-1][high]*1e3,2)+'  /  wall '+label(rows.at(-1)[high]*1e3,'mm',2));
    const j=probeIndex(i), c=rows[j], band=j-j%m;
    const delta=rows.slice(band,band+m).reduce((sum,v)=>sum+(v[gapTop]-v[gapBase]),0);
    const status=c[broken]?(delta>0?'Band gap '+label(delta*1e3,'mm'):'Band gap closed'):'Band intact';
    const attached=j<rows.length-n?'interior':c[detached]?'wall released':c[contact]>0?'wall contact':'above rim';
    put('probe'+key,key+'  '+label(local.at(c),local.unit));
    put('range'+key,'Ring '+(ringIndex(i)+1)+'/'+rings+' · layer '+(layerIndex(i)+1)+'/'+n+'   ·   '+status+' · '+attached);
    const bounds=(a,b)=>fmt(a*1e3,2)+'–'+label(b*1e3,'mm',2);
    put('state'+key,'r '+bounds(c[inner],c[outer])+'    ·    z '+bounds(c[low],c[high]));
    el(id).onclick=e=>{
      const r=Math.abs(e.offsetX-cx)/scale,z=(bottom-e.offsetY)/scale;
      const j=rows.findIndex(v=>v[inner]<=r&&r<=v[outer]&&v[low]<=z&&z<=v[high]);
      if(j<0)return;
      setIndex('ring',rings,Math.floor(j/n));setIndex('probe',n,j%n);
      stop();drawSection();drawMap();
    };
  }
}
function drawMap() {
  const {ctx,w,h}=surface('heatmap'), height=(h-73)/2;
  const radial=el('orientation').selectedIndex===1;
  const ymax=radial?Math.max(...pair.map(r=>r.sections[0].at(-1)[outer])):yMax;
  const names=(radial?layerIndex:ringIndex);
  const selected=(radial?'Layer ':'Ring ')+(1+names(0))+' / '+(1+names(1));
  put('mapNote',local.title+' · '+selected+' in A / B');
  const extensive=local.title.endsWith('per cell');
  const method=radial?'Intervals show current radii of the same material layer, from centre to wall. Heights can differ.':
    'Each strip holds the selected ring until the next sample. Black intervals mark gaps.';
  put('method',(local.note||'')+(extensive?' Per-cell quantities depend on the mesh. ':' ')+method+
    ' Horizontal distance is elapsed time.');
  for (const i of [0,1]) {
    const top=19+i*(height+22),bottom=top+height;
    // Snap shared edges to the same display pixel to avoid false dark seams.
    const ratio=ctx.getTransform().a;
    const pixel=v=>Math.round(v*ratio)/ratio;
    const Y=m=>pixel(bottom-height*m/ymax);
    ctx.fillStyle=colours[i];ctx.textAlign='right';ctx.fillText((i?'B':'A')+' · mm',57,top-7);
    grid(ctx,w,top,bottom,2,f=>ymax*f*1e3,64);
    snapshots.forEach((t,k)=>{
      const x0=pixel(X(t,w)), x1=k+1<snapshots.length?pixel(X(snapshots[k+1],w)):x0+1;
      if(radial){
        const rows=pair[i].sections[t], n=count(i,'cells');
        for(let j=layerIndex(i);j<rows.length;j+=n){
          const cell=rows[j];
          ctx.fillStyle=colour(cell);
          ctx.fillRect(x0,Y(cell[outer]),x1-x0,Y(cell[inner])-Y(cell[outer]));
          stroke(ctx,x0,Y(cell[outer]),x1,Y(cell[outer]),'#1119128c',1);
        }
      }else for (const v of verticalSlice(i,t)) stratum(ctx,v,x0,x1-x0,Y);
    });
    if(el('track').checked){
      const index=probeIndex(i);
      for(const face of (radial?[inner,outer]:[low,high])) {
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
function jumpButton(t,title,focus) {
  const b=document.createElement('button');
  b.textContent=title;b.title=clock(t);b.onclick=()=>{
    stop();
    if(focus)focus(t);
    seek(closest(times,t));
  };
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
  jumpButton(highest[0],highest[0]===highest[1]?'Peak depth':'Peak A');
  if(highest[0]!==highest[1])jumpButton(highest[1],'Peak B');
  if(pair.some(r=>value(r,480,'door'))) {
    jumpButton(480,'Door opens');jumpButton(500,'Door shuts');
  }
  const gap=i=>Math.abs(series[1][i]-series[0][i]);
  const peak=times.reduce((best,_,i)=>gap(i)>gap(best)?i:best,0);
  if(gap(peak)>0)jumpButton(times[peak],'Largest difference');
  for (const [name,title] of [['broken','Separation seen'],['detached','Wall release seen']]) {
    const k=experiment.channels.indexOf(name);
    const t=snapshots.find(t=>pair.some(r=>r.trace[t][k]>0));
    if (t!==undefined) jumpButton(t,title);
  }
  const widest=pair.map(r=>snapshots.reduce((a,b)=>value(r,b,'largest_gap_m')>value(r,a,'largest_gap_m')?b:a));
  const widestOfPair=widest.reduce((t,k)=>maxGap(k)>maxGap(t)?k:t);
  function maxGap(t){return Math.max(...pair.map(r=>value(r,t,'largest_gap_m')))}
  if(maxGap(widestOfPair)>0)jumpButton(widestOfPair,'Widest gap',t=>{
    const i=value(pair[0],t,'largest_gap_m')>=value(pair[1],t,'largest_gap_m')?0:1;
    const rows=pair[i].sections[t], gap=c=>c[gapTop]-c[gapBase];
    const j=rows.reduce((best,v,k)=>gap(v)>gap(rows[best])?k:best,0);
    setIndex('probe',count(i,'cells'),j%count(i,'cells'));
    setIndex('ring',count(i,'rings'),Math.floor(j/count(i,'cells')));
  });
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
  if(['radial_m','vertical_m','stress_Pa','pressure_Pa'].includes(el('view').value)) {
    const size=Math.max(Math.abs(min),Math.abs(max),1e-6);
    min=-size;max=size;
  }
  limits=[min,max];
  put('lo',label(min,local.unit,2));put('hi',label(max,local.unit,2));

}
const setupFields=[
  ['rings','Radial rings'],['cells','Axial layers per ring'],['hz','Material steps per second'],
  ['oven_C','Oven target','°C'],['initial_C','Initial material','°C'],
  ['flour_kg','Flour','g',1e3],['egg_kg','Egg','g',1e3],['fluid','Liquid'],['fluid_kg','Added liquid','g',1e3],
  ['tin_C','Initial metal temperature','°C'],['gas_fraction','Initial gas loading','%',100],
  ['area_m2','Total footprint','cm²',1e4],['shear_Pa','Radial shear parameter','Pa'],
  ['viscosity_Pas','Radial viscosity parameter','Pa·s'],['bridge_m','Liquid bridge scale','µm',1e6],
  ['exposed','Vent exposed slit edges'],['instant_rewet','Reconnect liquid immediately'],
  ['radial_scale','Radial transport scale'],['damping_s','Damping time','s'],
  ['set_Pa','Added setting stiffness','kPa',1e-3],['permeability_m2','Permeability','m²'],
  ['diffusivity_m2_s','Gas diffusivity','m²/s'],['separation_Jm2','Separation work','J/m²'],
  ['adhesion_Jm2','Adhesion work','J/m²'],['open_sinv','Edge leak coefficient','1/s'],['bands','Bands'],
];
function showInputs() {
  const table=el('settings');table.replaceChildren();
  for(const [key,title,unit='',factor=1] of setupFields) {
    if(!pair.every(r=>key in r.settings))continue;
    const row=table.insertRow();
    const header=document.createElement('th');header.textContent=title;header.scope='row';row.append(header);
    for(const run of pair) {
      const raw=run.settings[key];
      row.insertCell().textContent=['instant_rewet','exposed'].includes(key)?(Number(raw)?'Yes':'No'):key==='fluid'?raw:Number((Number(raw)*factor).toPrecision(6))+' '+unit;
    }
  }
}
const value=(run,t,key)=>run.trace[t][experiment.channels.indexOf(key)];
const change=(run,t,key)=>(value(run,t,key)-value(run,0,key))*1e6;
function budget(run,t) {
  const total=change(run,t,'depth_m')*run.settings.area_m2, gas=change(run,t,'gas_m3'), gap=change(run,t,'gap_m3');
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
    return p.initial_C.replace(/\.0$/,'')+' °C start · '+p.oven_C+' °C oven · '+
      +(100*p.gas_fraction).toFixed(3)+'% gas · '+p.rings+' × '+p.cells+' cells · '+p.hz+' Hz';
  };
  put('conditionsA',describe(pair[0]));put('conditionsB',describe(pair[1]));
  const ventLabels=pair.map(r=>Number(r.settings.exposed)?'a proportional vent':'no additional vent');
  put('vents','At a slit exposed to air, A uses '+ventLabels[0]+' and B uses '+ventLabels[1]+'. Only solid ledges exchange convective heat at the step.');
  el('scrub').max=times.length-1;

  for(const [ctl,k] of [['ring','rings'],['probe','cells']]){
    const last=Math.max(count(0,k),count(1,k))-1;
    el(ctl).max=last;el(ctl).disabled=!last;
    el(ctl).value=Math.floor(last/2);
  }
  yMax=0;
  for(const r of pair)for(const section of Object.values(r.sections))
    for(const cell of section)yMax=Math.max(yMax,cell[high]);
  yMax=Math.ceil(yMax*250)*.004;
  const peaks=pair.map(r=>times.reduce((a,b)=>value(r,b,'peak_dispersed')>value(r,a,'peak_dispersed')?b:a,0));
  el('warning').hidden=pair.every((r,i)=>value(r,peaks[i],'peak_dispersed')<.74);
  put('extreme','Peak dispersed gas in traces · '+pair.map((r,i)=>(i?'B':'A')+' '+
    label(value(r,peaks[i],'peak_dispersed')*100,'%',2)+' at '+clock(peaks[i])).join('  /  '));
  const target=el('pores');
  target.replaceChildren('Inspect peak in field samples  ');
  pair.forEach((run,i)=>{
    let peak=-Infinity,t=0,j=0;
    for(const s of snapshots)run.sections[s].forEach((cell,n)=>{
      if(cell[field('dispersed')]>peak){peak=cell[field('dispersed')];t=s;j=n}
    });
    const b=document.createElement('button');
    b.textContent=(i?'B':'A')+' · '+label(peak*100,'%',2)+' at '+clock(t)+' ↗';
    b.title='Inspect ring '+(1+Math.floor(j/run.settings.cells))+' at '+t+' s';
    b.onclick=()=>{
      stop();
      setIndex('probe',+run.settings.cells,j%run.settings.cells);
      setIndex('ring',+run.settings.rings,Math.floor(j/run.settings.cells));
      el('view').value='dispersed';
      setField();seek(closest(times,t));
    };
    target.append(b);
  });
  setSignal();setField();showInputs();setupBudget();
  if(t===undefined) {
    // Use a section near the reference removal. Keep both arms equally selected.
    t=1200;
  }
  seek(closest(times,t));
}
function seek(index) {
  at=bound(index,0,times.length-1);snap=earlier(snapshots,time());
  el('scrub').value=at;
  put('time',clock(time()));
  el('scrub').setAttribute('aria-valuetext',time()+' seconds');
  const door=pair.some(r=>value(r,time(),'door'));
  put('stage',time()+' s · '+(time()>=1200?'Resting':door?'Door intervention':'Heating'));
  put('sectionTime',(snapshots[snap]===time()?'Section · ':'Last section · ')+clock(snapshots[snap]));
  put('va',label(series[0][at],channel.unit));put('vb',label(series[1][at],channel.unit));
  const delta=series[1][at]-series[0][at];
  put('diff',(delta>0?'+':'')+label(delta,channel.deltaUnit,4));
  const bandCounts=k=>pair.map(r=>value(r,time(),k)).join(' / ');
  put('interfaces','A / B   ·   separated bands '+bandCounts('broken')+'   ·   wall releases '+bandCounts('detached'));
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

for(const id of ['probe','ring'])el(id).oninput=()=>{drawSection();drawMap()};
el('track').onchange=drawMap;
el('orientation').onchange=drawMap;
for(const id of ['history','heatmap']) {
  el(id).onclick=e=>{
    const w=el(id).clientWidth;
    const samples=id==='history'?times:snapshots;
    const t=end*(e.offsetX-64)/(w-81);
    stop();seek(closest(times,samples[id==='history'?closest(samples,t):earlier(samples,t)]));
  };
}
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
