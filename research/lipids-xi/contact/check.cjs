// Optional offline browser checks. Usage: node check.cjs Contact.html [new-screenshot-dir]
const assert=require("node:assert/strict");
const fs=require("node:fs");
const path=require("node:path");
const {pathToFileURL}=require("node:url");
async function test(page,folder) {
  async function fit() {
    const test=await page.evaluate(()=>({
      width:document.documentElement.scrollWidth,
      limit:innerWidth,
      rejected:/NaN|undefined|Infinity/.test(document.querySelector('main').innerHTML)
    }));
    assert.ok(test.width<=test.limit,JSON.stringify(test));
    assert.ok(!test.rejected);
  }
  async function screenshot(name) {
    await fit();
    if (folder) {
      const dest=path.join(folder,name+".png");
      fs.writeFileSync(dest,await page.screenshot({fullPage:true}),{flag:"wx"});
    }
  }
  async function download() {
    const [file]=await Promise.all([page.waitForEvent("download"),page.click("#save")]);
    const s=fs.readFileSync(await file.path(),"utf8");
    assert.ok(!/\b(NaN|undefined|Infinity)\b/.test(s));
    return s.trimEnd().split("\n").map(row=>row.split(","));
  }
  await page.waitForSelector("#dA dd");
  assert.match(await page.innerText("#clock"),/1020 s/);
  assert.match(await page.innerText("#dA"),/302\.996 K/);
  assert.match(await page.innerText("#dB"),/298\.924 K/);
  assert.match(await page.innerText("#read"),/9\.425/);
  await screenshot("Main");
  await page.focus("#seek");await page.keyboard.press("End");
  const steady=await download();
  assert.equal(steady.length,363);
  assert.equal(steady[0][0],"protocol");
  assert.ok(Math.abs(Number(steady[181][4])-304.15330571)<1e-8);
  assert.ok(Math.abs(Number(steady[362][4])-301.65027132)<1e-8);
  for(let i=0;i<13;i++) {
    await page.selectOption("#field",String(i));
    await fit();
  }
  await page.selectOption("#event","1");
  assert.match(await page.innerText("#clock"),/1800 s/);
  await page.selectOption("#A","1");
  await page.selectOption("#B","2");
  const cycle=await download();
  assert.equal(cycle.length,369);
  assert.equal(cycle[46][3],"450");
  assert.equal(cycle[47][3],"450");
  assert.equal(cycle[47][10],"0");
  await page.focus("#seek");await page.keyboard.press("Home");
  for(let i=0;i<45;i++) await page.keyboard.press("ArrowRight");
  assert.match(await page.innerText("#clock"),/450 s · before/);
  await page.keyboard.press("ArrowRight");
  assert.match(await page.innerText("#clock"),/450 s · after/);
  assert.match(await page.innerText("#pA"),/zero pressure/);
  await page.selectOption("#event","0");
  assert.match(await page.innerText("#clock"),/450 s/);
  await page.selectOption("#event","1");
  await page.focus("#seek");await page.keyboard.press("End");
  await page.focus("#probe");await page.keyboard.press("End");
  assert.match(await page.innerText("#pA"),/zero pressure/);
  await page.focus("#probe");await page.keyboard.press("Home");
  assert.match(await page.innerText("#offset"),/-8\.00 mm/);
  for (let i=0;i<13;i++) {
    await page.selectOption("#field",String(i));
    await fit();
  }
  await page.click("#begin");
  await page.selectOption("#rate","240×");
  await page.click("#play");
  await page.waitForFunction(()=>Number(document.getElementById("seek").value)>=2);
  await page.click("#play");
  assert.equal(await page.innerText("#play"),"Play");
  await page.setViewportSize({width:390,height:850});
  await page.selectOption("#field","0");
  await screenshot("Phone");
  await page.click("#showData");
  await page.waitForSelector("#observed td");
  await screenshot("Data");
  assert.match(await page.innerText("#scores"),/1\.155 N/);
  for(const assay of ["S","H"]) {
    for(const condition of ["20","30m"]) {
      await page.selectOption("#assay",assay);
      await page.selectOption("#condition",condition);
      assert.equal(await page.locator("#scores tbody tr").count(),assay==="H"?3:4);
      await fit();
    }
  }
  await page.click("#showModel");
  await page.setViewportSize({width:1280,height:1050});
  await fit();
}
module.exports.test=test;
if (require.main===module) {
  (async()=>{
    const {chromium}=require(process.env.PLAYWRIGHT_MODULE||"playwright");
    const browser=await chromium.launch({executablePath:process.env.CHROMIUM_EXE});
    try {
      if (process.argv[3]) fs.mkdirSync(process.argv[3]);
      const page=await browser.newPage({offline:true,viewport:{width:1280,height:1050}});
      const errors=[];
      page.on("pageerror",e=>errors.push(e.message));
      page.on("request",r=>{if(/^https?:/i.test(r.url()))errors.push(r.url())});
      await page.goto(pathToFileURL(path.resolve(process.argv[2])).href);
      await test(page,process.argv[3]);
      assert.deepEqual(errors,[]);
      console.log("PASS offline contact, activation sides, 13 diagnostics, probe, 4 assay views, narrow display, CSV");
    } finally {
      await browser.close();
    }
  })().catch(e=>{console.error(e);process.exitCode=1});
}
