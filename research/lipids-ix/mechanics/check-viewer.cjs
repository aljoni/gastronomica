'use strict';
const assert = require('node:assert/strict');
const {pathToFileURL}=require('node:url');
const fs=require('node:fs');
const path=require('node:path');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
(async()=>{
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM_EXE});
  try {
    const page=await browser.newPage({offline:true,viewport:{width:1216,height:1030}});
    const errors=[];
    page.on('pageerror',e=>errors.push(e.message));
    page.on('request',r=>{if(!r.url().startsWith('file:'))errors.push(r.url())});
    await page.goto(pathToFileURL(process.argv[2]||path.join(__dirname,'conditioning.html')).href);
    if(process.argv[3])await page.screenshot({path:process.argv[3]});
    assert.equal(await page.locator('.group.held').count(),2);
    assert.match(await page.textContent('#m2'),/174.18 Pa/);
    await page.selectOption('#right','combined');
    assert.match(await page.textContent('#m2'),/212.33 Pa/);
    await page.selectOption('#group','0p6');
    await page.selectOption('#contrast','32');
    assert.match(await page.textContent('#note'),/gap/);
    assert.match(await page.textContent('#m2'),/Unavailable/);
    const [d]=await Promise.all([page.waitForEvent('download'),page.click('#export')]);
    const rows=fs.readFileSync(await d.path(),'utf-8').split(/\r?\n/);
    assert.equal(rows.length,6);
    assert.match(rows[5],/,,,,10.5281\/zenodo.18171138,CC BY 4.0/);
    await page.selectOption('#contrast','1');
    await page.selectOption('#field','compression_hold');
    await page.selectOption('#rate','native');
    await page.setViewportSize({width:375,height:820});
    if(process.argv[4])await page.screenshot({path:process.argv[4],fullPage:true});
    const count=await page.evaluate(()=>{
      let count=0;
      function permutations(ids) {
        if(!ids.length){
          document.querySelector('form').dispatchEvent(new Event('change'));
          if(document.documentElement.scrollWidth>innerWidth||
             /NaN|undefined|Infinity/.test(document.body.innerText)||
             document.querySelectorAll('.group').length!==5||
             [...document.querySelectorAll('svg [x]')].some(el=>/NaN/.test(el.getAttribute('x'))))
            throw Error('Incorrect output '+count);
          ++count;
          return;
        }
        const select=document.getElementById(ids[0]);
        for(const option of select.options){select.value=option.value;permutations(ids.slice(1))}
      }
      permutations(['left','right']);
      permutations(['group','contrast','field','rate']);
      return count;
    });
    assert.equal(count,249);
    assert.deepEqual(errors,[]);
    console.log('PASS offline conditioning, export and gaps, 49 model pairs and 200 group/contrast/diagnostic/cadence combinations.');
  }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
