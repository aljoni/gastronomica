'use strict';
const assert=require('node:assert/strict');
const fs=require('node:fs');
const url=require('node:url');

async function test(page){
  const text=id=>page.textContent(id);
  async function csv(id){
    const [file]=await Promise.all([page.waitForEvent('download'),page.click(id)]);
    const rows=fs.readFileSync(await file.path(),'utf8').trim().split(/\r?\n/).map(r=>r.split(','));
    assert.ok(rows.every(row=>row.length===rows[0].length));
    return rows;
  }
  async function fits(){
    assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
    assert.doesNotMatch(await page.innerText('main'),/NaN|undefined|Infinity/);
  }
  assert.match(await text('#an'),/2,778\.00 mg/);
  assert.match(await text('#bn'),/8,872\.00 mg/);
  assert.match(await text('#ae'),/423\.806 J/);
  assert.match(await text('#be'),/132\.331 J/);
  assert.equal(await page.locator('#raw tr').count(),8);
  const rows=await csv('#export');
  assert.equal(rows.length,503);
  assert.equal(rows.filter(r=>r[6]==='source_temperature').length,8);
  for(const row of rows.slice(1)){
    assert.equal(row[3],'10');assert.equal(row[4],'35');
    const [name,m,t,n,d,h,solid,excess]=[row[1],+row[2],+row[5],+row[7],+row[8],+row[9],+row[10],+row[11]];
    assert.ok(Math.abs(solid-10*m*n)<1e-9);
    assert.ok(Math.abs(excess-m*h*((name==='AMF'?49.07:78.06)-d)/100)<1e-9);
    assert.match(row[13],/10\.3390\/foods13203305/);
    if(t===15&&name==='AMF')assert.ok(Math.abs(n-28.145)<1e-10);
  }
  await page.fill('#mass','10');
  await page.fill('#start','15');await page.fill('#end','30');
  await page.click('#from');
  assert.match(await text('#status'),/Interpolated/);
  assert.match(await text('#an'),/2,814\.50 mg/);
  assert.match(await text('#ae'),/0\.000 J from start/);
  await page.focus('#temp');await page.keyboard.press('End');
  assert.equal(await text('#current'),'30.0 °C');
  await page.selectOption('#b','AMF');
  assert.match(await text('#diffEnergy'),/0\.000 J/);
  const prev=await text('#an');
  await page.fill('#end','11');
  assert.ok(await page.isDisabled('#export'));
  assert.equal(await text('#an'),prev);assert.match(await text('#message'),/cooling/);
  await page.fill('#end','15');assert.ok(await page.isDisabled('#temp'));
  assert.equal((await csv('#export')).length,3);
  await page.fill('#mass','0');assert.ok(await page.isDisabled('#export'));
  await page.click('#reset');
  await page.click('#solid',{position:{x:56,y:70}});
  assert.equal(await text('#current'),'10.0 °C');
  await page.click('#to');assert.match(await text('#an'),/46\.00 mg/);
  const old=page.viewportSize();
  await page.setViewportSize({width:375,height:820});await fits();
  await page.click('#animal');assert.ok(await page.isHidden('#dairy'));
  assert.match(await text('#observations'),/28\.73 ± 6\.65/);
  assert.equal(await page.locator('#animalRows tr').count(),9);
  for(const t of [0,10,20,25,30,35,40,45,50]){
    await page.selectOption('#bath',String(t));
    await fits();
  }
  assert.match(await text('#observations'),/0\.02 ± 0\.04/);
  assert.equal(await page.locator('#observations .bar').count(),1);
  const extract=await csv('#extractCSV');
  assert.equal(extract.length,24);
  assert.ok(extract.slice(1).every(row=>row[5].includes('10.1016/j.fochx.2025.102583')));
  await page.click('#milk');
  assert.equal(await text('#current'),'35.0 °C');
  await page.click('#reset');
  if(old)await page.setViewportSize(old);
  console.log('PASS both milk-fat assays, 502 sweep rows, cooling refusal, equal endpoint, 23 TD-NMR observations, two CSVs, keyboard and mobile');
}
module.exports={test};
if(require.main===module)(async()=>{
  const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM_EXE});
  try{
    const page=await browser.newPage({offline:true,viewport:{width:1200,height:1000}});
    const errors=[];
    page.on('pageerror',e=>errors.push(e.message));
    page.on('request',r=>{if(/^https?:/i.test(r.url()))errors.push(r.url())});
    await page.goto(url.pathToFileURL(process.argv[2]).href);
    await test(page);assert.deepEqual(errors,[]);
  }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
