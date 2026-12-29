"""Rebuild a static SVG plate from frozen or newly computed CSVs."""
from csv import DictReader
from pathlib import Path
import sys

source = Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name("reference")
def read(key):
    with (source/(key+'.csv')).open(encoding='utf-8') as f:
        return list(DictReader(f))

def rect(x,y,w,h,c):
    print(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{c}"/>')

def word(x,y,s,size=20,c="#edf1ef",align="start"):
    print(f'<text x="{x}" y="{y}" text-anchor="{align}" font-size="{size}" fill="{c}">{s}</text>')

ink, faint, mint, orange, grid = "#101e2b","#b5cbdb","#64dfc3","#ffb978","#365063"
print('<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="620" viewBox="0 0 1200 620" font-family="sans-serif">')
rect(0,0,1200,620,ink)
word(44,46,"GASTRONOMICA   /   XVIII      •      SYNTHETIC CONTROLS      /      ZERO GRAVITY",16,mint)
word(44,106,"Can a pressurised bridge pull the lid down?",43)
word(45,145,"39 µL   ·   200 µm gap   ·   30 mN/m   ·   force on upper plate in mN   ·   positive upward",22,faint)
data={float(s['theta_deg']):s for s in read("Angles") if s['case']=="static"}
for x,label in [(45,"Contact angle"),(265,"Pressure"),(490,"Contact line"),(712,"Total")]:
    word(x,206,label,19,faint)
for i,t in enumerate((85,90,95)):
    y=258+58*i
    rect(45,y-35,1110,1,grid)
    word(45,y,f"{t}°",28)
    for x,k in [(265,"pressure_N"),(490,"line_N"),(712,"force_N")]:
        v=float(data[t][k])*1e3
        col=mint if v>0 else orange
        word(x,y,f"{v:+.3f}",26,col)
    rect(990+min(0,v)*23,y-18,abs(v)*23,18,col)
rect(989,228,2,158,faint)
rect(45,404,1110,1,grid)
word(45,448,"A 90° cylinder has positive internal pressure. Its contact line pulls twice as hard.",24)
word(45,490,"At 95°, the pressure contribution alone would appear to beat a 5 mN load.",22,faint)
word(45,525,"Including the contact line leaves only 4.357 mN. The 5 mN load still wins.",22,faint)
word(45,586,"PRESCRIBED GAP   /   STATIC MENISCUS   /   EQUAL WALL ANGLES   /   NO FOOD VALIDATION",16,mint)
print('</svg>')
