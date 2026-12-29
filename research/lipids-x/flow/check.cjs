'use strict';
const assert=require('node:assert/strict');
const fs=require('node:fs');
const crypto=require('node:crypto');
const url=require('node:url');

async function test(page){
  const ready=()=>page.waitForSelector('#work[aria-busy=false]',{timeout:15000});
  const text=id=>page.innerText(id);
  async function pair(name){
    await page.selectOption('#preset',name);
    await ready();
  }
  async function save(side,key,n){
    const [file]=await Promise.all([page.waitForEvent('download'),page.click('#export'+side)]);
    assert.equal(file.suggestedFilename(),key+'.csv');
    const data=fs.readFileSync(await file.path());
    const sha=crypto.createHash('sha256').update(data).digest('hex');
    assert.ok((await page.textContent('#references')).includes(key+'.csv · SHA-256 '+sha));
    const lines=data.toString('ascii').trim().split(/\r?\n/);
    assert.equal(lines.length,1+121*n);
    assert.match(lines[0],/^s,cell,angle_deg,h_mm,T_C,left_mg,right_mg,flux_mg_s/);
    return lines;
  }
  await ready();
  await page.click('#turn');
  assert.equal(await text('#timeOut'),'45 s');
  const readings=await page.locator('.probe b').allTextContents();
  assert.equal(readings[0],readings[4]);
  assert.ok(parseFloat(readings[3])<0&&parseFloat(readings[7])>0);
  const turn=await save('B','turn',48);
  const row=turn[1+45*48+23].split(',');
  assert.equal(+row[2],-.4);
  assert.ok(Math.abs(+row[7]-parseFloat(readings[7]))<=.0005);
  await page.click('#start');
  await page.selectOption('#speed','12');
  await page.click('#play');
  await page.waitForFunction(()=>+document.querySelector('#time').value>=2);
  await page.click('#play');
  assert.equal(await text('#play'),'Play');
  await page.focus('#time');await page.keyboard.press('End');
  assert.equal(await text('#timeOut'),'120 s');
  assert.match(await text('#va'),/1.99461 g/);assert.match(await text('#vb'),/1.31000 g/);
  await pair('law');
  assert.match(await text('#va'),/1.31501 g/);assert.match(await text('#vb'),/1.30431 g/);
  await page.selectOption('#field','heat');assert.equal(await text('#hi'),'50 °C');
  await page.selectOption('#field','depth');assert.equal(await text('#hi'),'2 mm');
  const old=page.viewportSize();
  await page.setViewportSize({width:375,height:840});
  await pair('mesh');
  assert.match(await text('#finding'),/139.954 mg.*37.033 mg/);
  await page.focus('#probe');await page.keyboard.press('End');
  const indices=await page.locator('.pos').allTextContents();
  assert.match(indices[0],/Index 23 · 24 cells/);
  assert.match(indices[1],/Index 383 · 384 cells/);
  await page.locator('article canvas').first().click({position:{x:50,y:60}});
  assert.ok(+(await page.inputValue('#probe'))<100);
  for(const key of ['turn','n96','n192','level','t1']){
    await page.selectOption('#runA',key);await ready();
    assert.equal(await page.inputValue('#preset'),'custom');
    assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
    assert.doesNotMatch(await text('main'),/NaN|undefined|Infinity/);
  }
  await pair('base');await page.click('#history',{position:{x:59,y:90}});
  assert.ok(+(await page.inputValue('#time'))<3);
  if(old)await page.setViewportSize(old);
  console.log('PASS offline flow, all ten runs, reversal flux, playback, five meshes, ordered reference, source CSV, keyboard and phone layout');
}
module.exports={test};
if(require.main===module)(async()=>{
  const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM_EXE});
  try{
    const page=await browser.newPage({offline:true,viewport:{width:1250,height:1040}});
    const errors=[];
    page.on('pageerror',e=>errors.push(e.message));
    page.on('request',r=>{if(/^https?:/i.test(r.url()))errors.push(r.url())});
    await page.goto(url.pathToFileURL(process.argv[2]).href);
    await test(page);
    assert.deepEqual(errors,[]);
  }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
