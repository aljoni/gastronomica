"""Make a separate test copy for an offline browser. Success is in the title."""
import sys
from pathlib import Path
test="""<script>
(()=>{
const el=id=>document.getElementById(id),change=(id,v,evt='change')=>{
 el(id).value=v;el(id).dispatchEvent(new Event(evt))};
function check(ok,k){if(!ok)throw Error(k)}
const old=[el('left').value,el('right').value];
check(el('left').options.length===16,'count');
for(const o of el('right').options){
 change('right',o.value);
 change('time',el('time').max,'input');
 check(!/NaN|undefined|Infinity/.test(document.body.innerText),'bad field');
}
change('left','Continuous');change('right','SameRateCold');
check(el('limit').innerText.includes('490'),'truncation');
change('left',old[0]);change('right',old[1]);
for(const id of ['metric','field','layer']){
 const value=el(id).value;
 for(const o of el(id).options)change(id,o.value);
 change(id,value);
}
el('swap').click();el('swap').click();
document.querySelector('[data-s="181"]').click();
check(el('seconds').innerText==='181 s','boundary');
el('prev').click();
check(el('seconds').innerText==='180 s','return');
check(el('bed').querySelectorAll('[data-i]').length>=32,'cells');
check(el('whole').innerText.includes('96.79'),'inventory');
change('right','NoPath');
change('field','liquid');
change('metric','in_liquid_g');
check(el('whole').innerText.includes('1100.25'),'retained liquid');
check(el('note2').innerText.includes('zero hydraulic mobility'),'no hydraulic path');
check(el('mass').innerText.includes('Liquid') && !document.body.innerText.toLowerCase().includes('mobile'),'phase labels');
check(el('readout').innerText.includes('1100.25'),'trajectory inventory');
document.title='PASS browser '+window.innerWidth+' width '+document.documentElement.scrollWidth;
})();
</script>"""
Path(sys.argv[2]).write_text(Path(sys.argv[1]).read_text().replace('</body>',test+'</body>'))
