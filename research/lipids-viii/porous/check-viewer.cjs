'use strict';
const assert = require('node:assert/strict');
const path = require('node:path');
const {pathToFileURL} = require('node:url');
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
(async () => {
  const browser = await chromium.launch({executablePath:process.env.CHROMIUM_EXE});
  try {
    const page = await browser.newPage({viewport:{width:1216,height:980},offline:true});
    const errors = [];
    page.on('pageerror', err => errors.push(String(err)));
    await page.goto(pathToFileURL(process.argv[2] || path.join(__dirname, 'cycles.html')).href);
    const spec = page.locator('#spec');
    assert.equal(await page.locator('#spec option').count(), 15);
    for (let i=0; i<15; i++) {
      await spec.selectOption(String(i));
      for (const key of ['linear','split','slider','maxwell']) {
        await page.selectOption('#model',key);
        for (let j=0;j<3;j++) {
          await page.selectOption('#cycle',String(j));
          assert.ok(await page.evaluate(() => {
            const paths=[...document.querySelectorAll('svg path')];
            return paths.length===4 && paths.every(p=>p.getTotalLength()>0 && !/NaN/.test(p.getAttribute('d')))
              && document.getElementById('rmse').textContent.endsWith(' Pa');
          }));
        }
      }
    }
    await spec.selectOption('8');
    assert.match(await page.textContent('#qual'),/Missing/);
    await page.click('#reset');
    const clock = await page.textContent('#clock');
    await page.click('#play');
    await page.waitForFunction(prev=>document.getElementById('clock').textContent!==prev,clock);
    await page.click('#play');
    await page.focus('#seek');
    await page.keyboard.press('End');
    assert.equal(await page.inputValue('#seek'), await page.getAttribute('#seek','max'));
    const [download] = await Promise.all([page.waitForEvent('download'),page.click('#export')]);
    const csv=require('node:fs').readFileSync(await download.path(),'utf8');
    assert.match(csv, /,1,10.5281\/zenodo/);
    assert.ok(!csv.includes('NaN'));
    await page.setViewportSize({width:375,height:815});
    assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth),375);
    assert.deepEqual(errors,[]);
    console.log('PASS offline 180 combinations, missing span, playback, pause, rewind, seek, CSV and page width.');
  } finally {
    await browser.close();
  }
})().catch(error=>{console.error(error);process.exitCode=1});
