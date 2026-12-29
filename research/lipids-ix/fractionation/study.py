"""Published observation checks, no figure/table redistribution. Requires Pillow for Fig 1."""
from pathlib import Path
from math import sqrt,fsum
from statistics import median
from xml.etree import ElementTree as ET
import hashlib, io, sys, csv, json, re, zipfile

digests={'Li.xml':'fdae04f3266ccd2378588456fee009d428e1e53a9c63c070e130d52d7edf3951',
         'Li-gr1.jpg':'264825c019473dca4dfe38676f8590d10ff1d914ab5dc5762795ee1e0a228265',
         'Li-mmc1.docx':'4d2419cde774549f28a5b174e1e5198cb8fde068883e90a6ce993ba30a0ca5f7'}
def checked(src,name):
    data=(src/name).read_bytes()
    if hashlib.sha256(data).hexdigest()!=digests[name]:
        raise ValueError("Input changed. Review version and extraction before proceeding: "+name)
    return data

def assay(text):
    match=re.fullmatch(r'(\d+(?:\.\d+)?)\s*±\s*(\d+(?:\.\d+)?)[a-z]*',text.strip())
    if not match: raise ValueError(text)
    return tuple(map(float,match.groups()))

def extract(src):
    from PIL import Image
    xml=ET.fromstring(checked(src,'Li.xml'))
    tab=[]
    for t,count in zip(xml.findall('.//table-wrap'),(18,6)):
        rows=[[''.join(x.itertext()) for x in r] for r in t.findall('.//tbody/tr')[:count]]
        assert len(rows)==count and all(len(r)==13 for r in rows)
        tab.append([[assay(s) for s in r[1:]] for r in rows])
    with zipfile.ZipFile(io.BytesIO(checked(src,'Li-mmc1.docx'))) as z:
        root=ET.fromstring(z.read('word/document.xml'))
    ns='{http://schemas.openxmlformats.org/wordprocessingml/2006/main}'
    thermal=[]
    for row in root.find('.//'+ns+'tbl').findall(ns+'tr')[2:]:
        vals=[''.join(x.text or '' for x in v.iter(ns+'t')) for v in row.findall(ns+'tc')]
        assert vals[1]=='ABCD'[len(thermal)%4]
        if len(thermal)%4==0:assert vals[0]==['L25','AMF','S25'][len(thermal)//4]
        thermal.append([assay(v) for v in [vals[2],vals[-1]]])
    assert len(thermal)==12
    image=Image.open(io.BytesIO(checked(src,'Li-gr1.jpg'))).convert('RGB')
    assert image.size==(790,526)
    def first(x):
        # Below the legend, check a contiguous colour run.
        def blue(y):
            r,g,b=image.getpixel((x,y))
            return b>150 and b-r>100
        return next(y for y in range(310,470) if all(blue(v) for v in range(y,y+8)))
    for j,(name,cx) in enumerate(zip('ABCD',(479,562,644,727))):
        edges=[first(x) for x in range(cx-6,cx+7)]
        assert max(edges)-min(edges)<=3
        f=(500-median(edges))*.8/219
        yield name,f,[[(r[j],r[j+4],r[j+8]) for r in table] for table in tab],thermal[j::4]

def feasible(rows,mult,low=0.,high=1.):
    # Two linear inequalities per measurement after choosing interval endpoints.
    for (l,dl),(a,da),(s,ds) in rows:
        for sign in [-1,1]:
            A=sign*(s-a)-mult*(ds+da)-.01
            B=sign*(l-s)-mult*(dl-ds)
            if B>0: high=min(high,-A/B)
            elif B<0: low=max(low,-A/B)
            elif A>0: return None
    return None if low>high else [low,high]

def rms(x):
    return sqrt(fsum(v*v for v in x)/len(x))

def score(rows,y):
    def errors(z):
        return [z*l+(1-z)*s-a for (l,_),(a,_),(s,_) in rows]
    aa=[a-s for _,(a,_),(s,_) in rows]
    ll=[l-s for (l,_),_,(s,_) in rows]
    den=fsum(u*u for u in ll)
    if den==0:raise ValueError("No contrast")
    opt=fsum(u*v for u,v in zip(aa,ll))/den
    lo=[max(0.,1-(a+da+.005)/(l-dl-.005)) for (l,dl),(a,da),_ in rows if l>dl+.005]
    def spread(mult):
        return sum(abs(d)>mult*(y*dl+da+(1-y)*ds)+.01 for d,((_,dl),(_,da),(_,ds)) in zip(errors(y),rows))
    return dict(rows=len(rows),min_sum_pct=min(map(sum,zip(*[[l,a,s] for (l,_),(a,_),(s,_) in rows]))),
        max_sum_pct=max(map(sum,zip(*[[l,a,s] for (l,_),(a,_),(s,_) in rows]))),
        bulk_rms_pp=rms([l-a for (l,_),(a,_),_ in rows]),
        bulk_separated=sum(abs(l-a)>dl+da+.01 for (l,dl),(a,da),_ in rows),
        rq_rms_pp=rms(errors(y)),best_y=opt,best_rms_pp=rms(errors(opt)),
        failures_1=spread(1),failures_2=spread(2),
        possible_1=feasible(rows,1),possible_2=feasible(rows,2),
        min_nonuniform=max([0]+[1-a/l for (l,_),(a,_),_ in rows if l>0]),
        min_nonuniform_1=max([0]+lo))

def run(src):
    answer={}
    for name,y,(fa,tag),(l,a,s) in extract(src):
        results={k:score(table,y) for k,table in [('FA',fa),('TAG',tag)]}
        results['TAG_at_FA_rms_pp']=score(tag,results['FA']['best_y'])['rq_rms_pp']
        results['yield_read']=y
        results['joint']={str(k):dict(
            unrestricted=feasible(fa+tag,k),
            pixel=feasible(fa+tag,k,y-.8/219,y+.8/219),
            wide=feasible(fa+tag,k,y-.06,y+.06)) for k in (0,1,2)}
        results['heat']={key:dict(
            liquid_minus_feed_K=l[i][0]-a[i][0],
            cake_minus_feed_K=s[i][0]-a[i][0],
            separation_floor_K=s[i][0]-l[i][0]-s[i][1]-l[i][1]-.01)
            for i,key in enumerate(('cool_onset','melt_end'))}
        answer[name]=results
    return answer

if __name__=='__main__':
    if not __debug__:raise RuntimeError('Checks required')
    print(json.dumps(run(Path(sys.argv[1])),sort_keys=True,indent=2))
