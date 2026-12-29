// Optional headless tests. Node 18+, Playwright, Chromium. Supply the extracted directory.
const assert=require('node:assert/strict'),fs=require('node:fs'),{pathToFileURL}=require('node:url');
const {resolve}=require('node:path'),{execFileSync}=require('node:child_process');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
(async()=>{
  const kit=resolve(process.argv[2]);
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM_EXE});
  try{
    const errors=[],p=await browser.newPage({offline:true,viewport:{width:1250,height:980}});
    p.on('pageerror',e=>errors.push(e.message));p.on('request',r=>{if(r.url().startsWith('http'))errors.push(r.url())});
    for(const name of ['Receiver','Pulse','Cycles','Phase']){
      await p.goto(pathToFileURL(resolve(kit,'Start.html')).href);
      await p.click('a[href="'+name+'.html"]');
      await p.waitForURL('**/'+name+'.html');
      if(name==='Receiver'){
        await p.click('#reload');
        assert((await p.textContent('#bath'))<0);
        await p.click('#unload');
        assert.equal(await p.textContent('#piston'),'-0.0878');
        assert.equal(await p.textContent('#bath'),'+0.0587');
        await p.selectOption('#experiment',{index:1});
        await p.click('#first');await p.click('#play');
        await p.waitForFunction(()=>Number(document.getElementById('snap').value)>5);
        await p.click('#play');
      }
      if(name==='Pulse'){
        assert.equal(await p.locator('#left option').count(),61);
        for(const tag of ['a','b']){
          await p.selectOption('#tag',tag);
          await p.selectOption('#left',{index:60});
          await p.focus('#time');await p.keyboard.press('End');
          await p.focus('#bin');await p.keyboard.press('Home');
          assert.doesNotMatch(await p.innerText('#reading'),/NaN|undefined/);
        }
      }
      if(name==='Pulse'||name==='Receiver'){
        const [dl]=await Promise.all([p.waitForEvent('download'),p.click('#save')]);
        assert(fs.readFileSync(await dl.path(),'utf8').length>800);
      }
      await p.setViewportSize({width:375,height:860});
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth),name);
      await p.setViewportSize({width:1250,height:980});
      console.log(name,'opened offline');
    }
    assert.deepEqual(errors,[]);
  }finally{await browser.close()}
  execFileSync(process.execPath,[resolve(__dirname,'phase/browser.cjs'),resolve(kit,'Phase.html')],{stdio:'inherit'});
  execFileSync(process.execPath,[resolve(__dirname,'porous/check-viewer.cjs'),resolve(kit,'Cycles.html')],{stdio:'inherit'});
})().catch(e=>{console.error(e);process.exitCode=1});
