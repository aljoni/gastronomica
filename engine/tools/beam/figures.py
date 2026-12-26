"""Deterministic vector plots from the CSV data, no external packages."""
import csv
from pathlib import Path
from html import escape
from xml.etree.ElementTree import fromstring

ink, light, teal, rust, slate = '#193936', '#cad5d2', '#007971', '#bc4f28', '#6b748b'
def read(stem):
    with open(stem+'.csv') as source:
        return list(csv.DictReader(source))

def write(stem,body):
    content = '\n'.join(body+['</g></svg>'])+'\n'
    fromstring(content)
    Path(stem+'.svg').write_text(content)

def text(x,y,s,size=15,color=ink,anchor='start',weight=400):
    body.append(f'<text x="{x}" y="{y}" font-size="{size}" fill="{color}" text-anchor="{anchor}" font-weight="{weight}">{escape(str(s))}</text>')

def line(x,y,X,Y,c=light,w=1):
    body.append(f'<line x1="{x}" x2="{X}" y1="{y}" y2="{Y}" stroke="{c}" stroke-width="{w}"/>')

def start(title,desc):
    body.clear()
    body.append(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1040 510" role="img"><title>{title}</title><desc>{desc}</desc>')
    body.append('<rect width="1040" height="510" rx="12" fill="#f9f8f4"/><g font-family="Helvetica,Arial,sans-serif">')
    text(38,44,title,26,ink,'start',700)
    text(38,73,desc,16)

def legend(x,y,message,c):
    line(x,y-5,x+22,y-5,c,4)
    text(x+31,y,message,15,c,'start',600)

def plot(points,c,w=3):
    coords = ' '.join(f'{x:.2f},{y:.2f}' for x,y in points)
    body.append(f'<polyline points="{coords}" fill="none" stroke="{c}" stroke-linejoin="round" stroke-width="{w}"/>')

body=[]
start('Bending an unnamed laminate under symmetric heating',
      'Both faces heated by identical 90 °C reservoirs. Interchanging the contraction laws reverses the bend.')
rows = read('profiles')
for left,scale,step,sign in [(93,10,2,'free'),(602,.4,.1,'gravity')]:
    text(left,122,'Zero gravity' if left<200 else 'With gravity',19,ink,'start',600)
    text(left,148,'Underside lift (mm)',14)
    for j in range(round(scale/step)+1):
        y = 387-j*step/scale*213
        line(left,y,left+381,y)
        text(left-14,y+5,f'{j*step:g}',14,ink,'end')
    for i in range(-50,51,25):
        text(left+381*(i+50)/100,410,i,14,ink,'middle')
    text(left+190,435,'Horizontal distance from centre (mm)',14,ink,'middle')
    for case,color in [('sandwich',slate),('inverted',rust),('high',teal)]:
        key = case + ('_free' if sign=='free' else '')
        seq = [(float(x['x_mm']),float(x['lift_mm'])) for x in rows if x['seconds']=='300' and x['case']==key]
        mid=seq[-1][0]/2
        plot([(left+381*(x-mid+50)/100,387-213*y/scale) for x,y in seq],color)
legend(40,478,'Active half up',teal)
legend(236,478,'Active half down',rust)
legend(451,478,'Symmetric layers',slate)
text(998,478,'300 s   /   different vertical scales',14,ink,'end')
write('laminate',body)
