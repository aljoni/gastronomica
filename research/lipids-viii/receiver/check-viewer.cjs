// Optional headless logic smoke test. Node 18+, no packages. Use generated HTML.
const fs = require("node:fs");
const vm = require("node:vm");
const assert = require("node:assert/strict");
const html = fs.readFileSync(process.argv[2],"utf8");
const dom = Object.fromEntries([...html.matchAll(/\bid="([^"]+)"/g)].map(m=>[m[1],{}]));
dom.speed.value=24;
const doc={getElementById:id=>dom[id]};
let tick=null, ms=null;
let exported=null;
const run=vm.createContext({document:doc,atob,Blob,URL:{createObjectURL:(x)=>{exported=x;return "ok"}},
    setInterval:(func,delay)=>{tick=func;ms=delay;return 3},clearInterval:(id)=>{assert.equal(id,3);tick=null}});
vm.runInContext(html.split("<script>")[1].split("</script>")[0],run,{timeout:2000});
assert.equal(dom.piston.textContent,"-0.0878");
assert.equal(dom.bath.textContent,"+0.0587");
assert.match(dom.sign.textContent,/takes liquid back/);
dom.reload.onclick();
assert.match(dom.sign.textContent,/expels liquid/);
dom.first.onclick();
assert.equal(Number(dom.snap.value),5);
dom.play.onclick(); tick();
assert.equal(Number(dom.snap.value),10);
dom.speed.value=60; dom.speed.onchange();
assert.equal(ms,5000/60);
dom.play.onclick();assert.equal(tick,null);
const options=[...html.matchAll(/<option value="(\w+)"/g)].map(m=>m[1]);
assert.equal(options.length,8);
for (const id of options){
  dom.experiment.value=id;dom.experiment.onchange();
  for(let t=5;t<=720;t+=5){
    dom.snap.value=t;dom.snap.oninput();
    assert.equal(dom.when.textContent,t+" s / 720 s");
    for (const key of ["flows","pressures","split","comparison","drift"]) {
      assert.doesNotMatch(dom[key].innerHTML,/undefined|NaN|Infinity/);
    }
    if (id==="sealed")assert.equal(dom.bath.textContent,"0.0000");
    if (id==="immediate")assert.equal(dom.piston.textContent,dom.bath.textContent);
  }
}
dom.play.onclick();assert.equal(Number(dom.snap.value),5);
for(let i=1;i<=143;i++)tick();
assert.equal(tick,null);assert.equal(Number(dom.snap.value),720);
exported.text().then(s=>{
  assert.equal(s,fs.readFileSync(process.argv[3],"utf8"));
  console.log("Verified 1152 inspector samples, playback controls and CSV payload with a minimal DOM.");
});
