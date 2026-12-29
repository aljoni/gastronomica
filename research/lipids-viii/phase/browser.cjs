// Optional offline desktop and narrow-screen checks. Provide a generated Phase.html.
const assert=require('node:assert/strict'),fs=require('node:fs'),url=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM_EXE});
 try{
  const p=await browser.newPage({offline:true,viewport:{width:1260,height:940}});
  const errors=[];
  p.on('pageerror',e=>errors.push(e.message));p.on('request',r=>{if(r.url().startsWith('http'))errors.push(r.url())});
  await p.goto(url.pathToFileURL(process.argv[2]).href);
  if(process.argv[3])await p.screenshot({path:process.argv[3],fullPage:true});
  assert.match(await p.innerText('#vb'),/16\.180 g/);
  await p.click('#rew');await p.selectOption('#speed',{index:3});await p.click('#play');
  await p.waitForFunction(()=>document.getElementById('clock').textContent==='10 s');
  await p.click('#play');
  for(const i of [0,1,2]){
   await p.selectOption('#view',{index:i});
   await p.click('#a');
   await p.focus('#layer');await p.keyboard.press('ArrowRight');
   for(let j=0;j<6;j++)await p.selectOption('#field',{index:j});
  }
  await p.click('#go');await p.waitForFunction(()=>!document.getElementById('go').disabled);
  assert.match(await p.innerText('#desc'),/Recalculated.*22/);
  assert.match(await p.innerText('#status'),/67\.83 J/);
  await p.fill('#time','290');await p.fill('#cut','60');await p.fill('#last','35');await p.click('#go');
  await p.waitForFunction(()=>!document.getElementById('go').disabled);
  assert.match(await p.innerText('#desc'),/60% at 290/);
  const [download]=await Promise.all([p.waitForEvent('download'),p.click('#csv')]);
  const csv=fs.readFileSync(await download.path(),'utf8').trim().split('\n');
  assert.equal(csv.length,123);assert(csv[122].startsWith('B,JS-local64,290,0.6,35,600,'));
  await p.click('#reset');assert.match(await p.innerText('#desc'),/Recorded/);
  for(const width of [1280,390,320]){
   await p.setViewportSize({width,height:860});
   assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth),'overflow '+width);
  }
  assert.deepEqual(errors,[]);
  console.log('Offline interactions, two live forks, reset, 122-row export and widths passed',browser.version());
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
