'use strict';
// Optional loopback calculation. Records remain immutable during replay and branching.
const live=location.protocol==='http:' && location.hostname==='127.0.0.1';
const branchLimit=6;
let busy=false,lastPair='';
const branchID=(s,p)=>'fork_'+s+'_'+p;
function announce(msg,err=false){
  const el=$('branchStatus');
  el.hidden=!msg;
  el.classList.toggle('error',err);
  el.textContent=msg;
}
function branchState(){
  const t=times[sample];
  const invalid=t>=9000;
  $('branchTime').textContent=t/60+' min';
  $('compute').disabled=invalid || busy;
  $('percent').disabled=invalid || busy;
  $('compute').textContent=busy?'Working…':invalid?'Seek before 150 min':'Calculate branch';
  $('importBtn').disabled=busy;
  if(!busy && lastPair && lastPair!==pair.map(r=>r.id).join('|'))announce('');
  lastPair=pair.map(r=>r.id).join('|');
  for(const [id,arm] of [['saveBranch',1],['saveA',0]]) {
    $(id).hidden=!pair[arm].origin;
  }
  $('branchHash').textContent=pair.map((r,k)=>r.origin ?
    arms[k]+' · '+r.origin+' · '+r.id+' · history SHA-256 '+r.digest:'').filter(Boolean).join('  ');
}
function ensure(cond,msg){
  if(!cond)throw Error(msg);
}
async function sha(record){
  ensure(window.crypto && crypto.subtle,'This browser cannot verify the saved branch.');
  const buffer=new TextEncoder().encode(JSON.stringify(record));
  const digest=await crypto.subtle.digest('SHA-256',buffer);
  return Array.from(new Uint8Array(digest),n=>n.toString(16).padStart(2,'0')).join('');
}
function exactKeys(obj,keys){
  return obj && typeof obj==='object' && !Array.isArray(obj) &&
    Object.keys(obj).length===keys.length && keys.every(k=>Object.prototype.hasOwnProperty.call(obj,k));
}
function validateBranch(run,s,p){
  ensure(times.includes(s) && s<9000 && [0,10,50,100].includes(p),'Invalid intervention.');
  ensure(exactKeys(run,['id','title','frames']) && typeof run.title==='string' && run.title.length<=128 &&
    run.id===branchID(s,p) && Array.isArray(run.frames) && run.frames.length===times.length,
    'Unexpected branch identity or recording length.');
  const moving=study.cases.find(r=>r.id==='moving');
  const keys=systemFields.map(f=>f[0]);
  for(const [k,f] of run.frames.entries()){
    const same=f.s<=s || p===100;
    const a=moving.frames[k], m=f.summary, g=f.grid, why=' at '+times[k]/60+' min.';
    ensure(exactKeys(f,['s','summary','grid']) && f.s===times[k] && m && Array.isArray(g) && g.length===a.grid.length &&
      Object.keys(m).length===keys.length && keys.every(key=>Number.isFinite(m[key])),'Invalid record'+why);
    if(same)ensure(keys.every(key=>m[key]===a.summary[key]),'Moving summary differs'+why);
    const close=(x,y)=>Math.abs(x-y)<=1e-4;
    ensure(m.J>0 && m.J<=1 && m.area_cm2>0 && m.air===a.summary.air &&
      m.plate>=55-1e-8 && m.plate<=90+1e-8 && Math.abs(m.J*96-m.area_cm2)<1e-8 &&
      m.void_min>=0 && m.void_min<=1 && m.density>0,'Invalid geometry'+why);
    for(const [l,q] of [['W','water'],['L','lipid']]){
      const w=m[l+'west'],e=m[l+'east'],u=m[l+'wtag'],v=m[l+'etag'];
      ensure(Math.min(w,e,u,v)>=0 && u<=w+1e-4 && v<=e+1e-4 && close(u+v,m[l+'tag']) &&
        close(w+e,m[q]) && (!k || run.frames[k-1].summary[q]<=m[q]),'Invalid collector'+why);
    }
    ensure(Math.abs(m.elastic_J+m.loss_J-m.work_J)<1e-9 && m.elastic_J>=0 &&
      m.loss_J>=0 && m.pWest>=0 && m.pEast>=0,'Invalid pressure or work'+why);
    let liquid=0,centre=0,minVoid=1;
    for(let i=0;i<g.length;i++){
      const row=g[i];
      ensure(Array.isArray(row) && row.length===study.fields.length && row.every(Number.isFinite) &&
        row[0]>=55-1e-8 && row[0]<=90+1e-8 && row[1]>=0 && row[1]<=1 &&
        (!k || run.frames[k-1].grid[i][1]<=row[1]) &&
        row.slice(2,9).every(x=>x>=0) &&
        row[7]<=row[3]+row[4]+1e-4 && row[8]<=row[5]+row[6]+1e-4,'Invalid cell'+why);
      if(same)ensure(row.every((v,j)=>v===a.grid[i][j]),'Moving volume differs'+why);
      const dry=900-moving.frames[0].grid[i].slice(3,7).reduce((a,b)=>a+b,0);
      const occupied=dry/1350+(row[3]+row[4])/1000+(row[5]+row[6])/900;
      minVoid=Math.min(minVoid,1-occupied/m.J);
      liquid+=(row[3]+row[4]+row[5]+row[6])/1000;
      const [x,y,z]=pos(i);
      if(x>=5&&x<=6&&y>=3&&y<=4&&z>=3&&z<=4)centre+=row[0]/8;
    }
    ensure(Math.abs(m.void_min-minVoid)<1e-10 && m.wellWest>=0 && m.wellEast>=0 && close(m.centre,centre) &&
      close(liquid+m.water+m.lipid+m.wellWest+m.wellEast,551.91456) &&
      close(liquid+139.28544,.768*m.J*m.density),'Volume, charge or central reading differs'+why);
  }
}
async function attach(data,origin){
  const {s,percent:p}=data.intervention;
  const run=data.branch;
  ensure(data.schema==='lipids-vi/branch-1' && data.study_sha256===$('hash').textContent,
    'This branch refers to a different study or format.');
  validateBranch(run,s,p);
  const digest=await sha(run);
  if(origin==='imported')ensure(data.branch_sha256===digest,'Saved history checksum mismatch.');
  const id=origin==='imported'?'imported_'+run.id:run.id;
  if(runs.has(id)){
    ensure(runs.get(id).digest===digest,'This intervention already has a different result. Open in a new tab to compare.');
  }else{
    ensure(runs.size<study.cases.length+branchLimit,'Six branches are open. Save your branches and open a new tab.');
    const name=(origin==='imported'?'Imported':'Branch')+' · West '+p+'% from '+s/60+' min';
    const comparison=project(run);
    const blob=new Blob([JSON.stringify({...pack(s,p,run),branch_sha256:digest})],{type:'application/json'});
    runs.set(id,{...comparison,id,origin,digest,blob,start:s,note:name+' · Moving parent.'});
    for(const side of arms)$('case'+side).add(new Option(name,id));
  }
  $('caseA').value='moving';$('caseB').value=id;
  $('system').value=String(systemFields.findIndex(f=>f[0]==='pWest'));
  seek(times.indexOf(s));
  announce((origin==='imported'?'Reopened local file. Its physical results remain unverified. ':
    'Calculation complete. ')+(p===100?'Control matches every original reading. ':
    'The histories agree through '+s/60+' min. Play or step forward. ')+
    'Save the branch before closing this tab.');
}
function pack(s,percent,branch){
  return {schema:'lipids-vi/branch-1',study_sha256:$('hash').textContent,
    intervention:{parent:'moving',s,percent},branch};
}
async function operation(job){
  if(busy)return;
  stop();busy=true;branchState();
  try{await job()}
  catch(err){announce('Branch unavailable. '+err.message,true)}
  finally{busy=false;branchState()}
}
function bindBranches(){
  $('live').hidden=!live;
  $('offline').hidden=live;
  if(live){
    $('compute').onclick=()=>operation(async()=>{
      const s=times[sample], percent=select('percent');
      ensure(s<9000,'Select a sample before 150 min.');
      announce('Recomputing from Moving at '+s/60+' min with the West outlet at '+percent+'%…');
      const response=await fetch('/branch',{method:'POST',mode:'same-origin',cache:'no-store',
        redirect:'error',headers:{'Content-Type':'application/json'},body:JSON.stringify({s,percent})});
      ensure(response.ok,'Local solver returned HTTP '+response.status+'. Check the launcher log.');
      await attach(pack(s,percent,await response.json()),'calculated');
    });
  }
  $('importBtn').onclick=()=>$('importBranch').click();
  $('importBranch').onchange=e=>{
    const file=e.target.files[0];
    e.target.value='';
    if(!file)return;
    operation(async()=>{
      announce('Checking saved history…');
      ensure(file.size<=12*1024*1024,'The file exceeds 12 MiB.');
      const data=JSON.parse(await file.text());
      ensure(exactKeys(data,['schema','study_sha256','intervention','branch','branch_sha256']) &&
        exactKeys(data.intervention,['parent','s','percent']) && data.intervention.parent==='moving','The record needs a Moving parent.');
      await attach(data,'imported');
    });
  };
  for(const [id,arm] of [['saveBranch',1],['saveA',0]]) {
    $(id).onclick=()=>save('Lipids-VI-'+pair[arm].id+'.json',pair[arm].blob);
  }
}
