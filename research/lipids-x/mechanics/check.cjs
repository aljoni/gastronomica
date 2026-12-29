'use strict';
const assert=require('node:assert/strict');
async function test(page){
  assert.match(await page.textContent('#err'),/1.419 kPa/);
  await page.selectOption('#cycle','2');
  assert.match(await page.textContent('#err'),/1.976/);
  await page.selectOption('#law','constant');
  assert.match(await page.textContent('#err'),/1.692/);
  await page.selectOption('#kind','full');
  await page.selectOption('#cycle','1');
  assert.match(await page.textContent('#err'),/3.982/);
  await page.focus('#cursor');await page.keyboard.press('Home');
  assert.equal(await page.textContent('#obs'),'0.000 kPa');
  const [csv]=await Promise.all([page.waitForEvent('download'),page.click('#export')]);
  const rows=require('node:fs').readFileSync(await csv.path(),'utf-8').split(/\r?\n/);
  assert.equal(rows.length,146);
  assert.match(rows[145],/S3.1,eng_soft,36,.*10.5281\/zenodo.21333840,CC BY 4.0/);
  await page.selectOption('#group','0p6');
  await page.selectOption('#metric','loop2');
  assert.match(await page.textContent('#diagnosis'),/Unavailable/);
  const old=page.viewportSize();
  await page.setViewportSize({width:375,height:850});
  const count=await page.evaluate(()=>{
    let n=0;
    function visit(ids){
      if(!ids.length){
        if(document.documentElement.scrollWidth>innerWidth ||
          /NaN|undefined|Infinity/.test(document.body.innerText+document.querySelector('svg').innerHTML))
          throw Error('Nonfinite output or overflow '+n);
        n++;return;
      }
      const s=document.getElementById(ids[0]);
      for(const o of s.options){s.value=o.value;s.dispatchEvent(new Event('change'));visit(ids.slice(1));}
    }
    visit(['kind','sample','cycle','law']);visit(['group','metric','cadence']);return n;
  });
  assert.equal(count,140);if(old)await page.setViewportSize(old);
  console.log('PASS 108 PVA selections, 32 Faber selections, gap, CSV, keyboard and mobile width');
}
module.exports={test};
if(require.main===module)(async()=>{
 const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM_EXE});
 try{
  const page=await browser.newPage({offline:true,viewport:{width:1160,height:1024}});
  const errors=[];
  page.on('pageerror',e=>errors.push(e.message));
  page.on('request',r=>{if(!r.url().startsWith('file:'))errors.push(r.url())});
  await page.goto(require('node:url').pathToFileURL(process.argv[2]).href);
  if(process.argv[3])await page.screenshot({path:process.argv[3],fullPage:true});
  await test(page);assert.deepEqual(errors,[]);
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
