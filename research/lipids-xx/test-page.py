"""Write a separate local smoke fixture. Look for PASS in the rendered document."""
from pathlib import Path
import sys
src=Path(sys.argv[1])
Path(sys.argv[2]).write_text(src.read_text().replace('</html>', '''<script>
function need(v){if(!v)throw new Error("Inspector regression")}
need(document.querySelectorAll("#b option").length===14)
for(const option of el("b").options){
 el("b").value=option.value;el("b").dispatchEvent(new Event("change"));
 for(const step of document.querySelectorAll("#time button")){
  step.click();el("layer").value=32;el("layer").dispatchEvent(new Event("input"));
  need(el("bb").querySelector(".probe").textContent.startsWith("Layer 32"));
  need(el("bb").querySelectorAll("rect").length===97);
  need(!/NaN|undefined/.test(el("bb").innerHTML));
 }
}
el("b").value="standard";el("layer").value=1;
document.querySelector('[data-t="540"]').click();
need(el("bb").textContent.includes("0.425 g") && el("bb").textContent.includes("0.000 g"));
document.querySelector('[data-t="180"]').click();
need(el("bb").textContent.includes("0.670 g") && document.documentElement.scrollWidth<=innerWidth);
need(el("bb").textContent.includes("Net bath heat 150.510 J"));
need(el("bb").textContent.includes("Exported enthalpy 20.626 J"));
document.title="PASS 98 selections"
</script></html>'''))
