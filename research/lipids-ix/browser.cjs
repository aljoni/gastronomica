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
  await open('Start'); await narrow(); await p.click('[href="Cycles.html"]');
  await p.waitForSelector('article');
  assert.match(await p.innerText('#reports'),/12.107 °C/);
  if(process.argv[3])await p.screenshot({path:process.argv[3],fullPage:true});
  await narrow();
  for(let [val,s] of [['REVERSIBLE','222.98'],['ONE_WAY','0.00'],['KINETIC','89.40']]){
    await p.selectOption('#law',val);assert.ok((await p.innerText('#contrast')).includes(s+' J'));
  }
  await p.selectOption('#other','fast');await p.selectOption('#quantity','liquidA_g');
  await p.click('#reset');await p.click('#start');
  await p.waitForFunction(()=>+document.querySelector('#slider').value>0);
  await p.click('#start');await p.focus('#slider');await p.keyboard.press('End');
  assert.match(await p.innerText('#reports'),/9.029 g/);
  const data=await download('#download');assert.equal(data.length,483);assert.match(data.at(-1),/^fast,64,4,480,/);
  await open('Conveyor');await narrow();await p.click('#turn');assert.equal(await p.inputValue('#pos'),'32');
  await p.click('#play');await p.waitForFunction(()=>+document.querySelector('#pos').value>32);
  await p.click('#play');await p.focus('#bin');await p.keyboard.press('Home');assert.equal(await p.inputValue('#bin'),'1');
  assert.ok((await download('#csv')).length>=65);
  await open('conditioning');await narrow();assert.deepEqual(errors,[]);
  console.log('PASS offline links, playback, comparison, numerical contrast, probe, rewind, CSV and 390px checks');
 }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
