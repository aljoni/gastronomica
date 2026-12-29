// Optional. node browser.cjs /absolute/path/to/extracted-folder [preview.png]
const assert=require('node:assert/strict'), fs=require('node:fs'), url=require('node:url'), path=require('node:path');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM_EXE});
 try{
  const p=await browser.newPage({offline:true,viewport:{width:1280,height:1050}});
  const errors=[];
  p.on('pageerror',e=>errors.push(e.message));
  p.on('request',r=>{if(/^https?:/i.test(r.url()))errors.push(r.url())});
  async function open(name){await p.goto(url.pathToFileURL(path.join(process.argv[2],name+'.html')).href)}
  async function narrow(){
    await p.setViewportSize({width:390,height:860});
    assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
    await p.setViewportSize({width:1280,height:1050});
  }
  async function download(id){
    const [file]=await Promise.all([p.waitForEvent('download'),p.click(id)]);
    const text=fs.readFileSync(await file.path(),'utf8');
    assert.ok(!/NaN|undefined|Infinity/.test(text));return text.trim().split('\n');
  }
  await open('Start');await narrow();
  for(const name of ['Flow','Return','Landmarks','relaxation'])
    assert.equal(await p.locator('[href="'+name+'.html"]').count(),1);
  await p.click('[href="Return.html"]');await p.waitForSelector('#seek');
  await narrow();
  assert.match(await p.innerText('#interpretation'),/1.158 g/);
  await p.selectOption('#law','noLag');const other=await p.innerText('#interpretation');
  await p.selectOption('#law','constant');
  assert.notEqual(other,await p.innerText('#interpretation'));
  await p.selectOption('#draw','half');
  assert.match(await p.innerText('#interpretation'),/suggest 1.500 g/);
  await p.click('#reset');await p.click('#play');
  await p.waitForFunction(()=>+document.querySelector('#seek').value>1);await p.click('#play');
  assert.equal((await download('#export')).length,601);
  await p.selectOption('#contact','1100');
  for(const id of ['#moment','#cell']){await p.focus(id);await p.keyboard.press('End')}
  assert.match(await p.innerText('#probe'),/900 s .*128/);
  await p.selectOption('#fraction','PO');assert.match(await p.innerText('#errors'),/0.82/);
  await open('Landmarks');await require('./lab/lab.cjs').test(p);
  await open('relaxation');await require('./mechanics/check.cjs').test(p);
  await open('Flow');await require('./flow/check.cjs').test(p);
  assert.deepEqual(errors,[]);
  console.log('PASS offline links, 4 instruments, playback, probes, heat challenge, mobile and CSV');
 }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
