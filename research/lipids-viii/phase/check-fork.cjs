const fork=require('./fork.js'),fs=require('node:fs'),assert=require('node:assert/strict');
const root=process.argv[2],start=JSON.parse(fs.readFileSync(root+'/start.json'));
for(const [id,t,f,b] of [['parent',180,0,34],['draw',180,.45,34],['late',270,.45,34],['gentle',180,.45,22]]){
  const result=fork(...start,t,f,b), bytes=fs.readFileSync(root+'/'+id+'/field.f64');
  const max=[0,0,0,0,0];
  let offset=13*3072*40;
  for(const frame of result.frames)for(let i=0;i<frame.length;i++,offset+=8){
    max[i%5]=Math.max(max[i%5],Math.abs(frame[i]-bytes.readDoubleBE(offset)));
  }
  assert.equal(offset,bytes.length);
  assert(max.every((x,i)=>x<[1e-9,1e-9,1e-14,1e-14,1e-9][i]));
  console.log(id,max,result.maxJ,result.maxKg);
}
for (const t of [120,300,131,Infinity])assert.throws(()=>fork(...start,t,.2,25));
for (const f of [-.01,1,NaN])assert.throws(()=>fork(...start,180,f,25));
