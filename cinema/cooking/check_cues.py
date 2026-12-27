#!/usr/bin/env python3
"""Set LAB to the released labs/macos directory. Run after generating the full cinematic states with --frames."""
import csv, hashlib, json, os, re, subprocess, tempfile
from collections import Counter
from pathlib import Path as P

os.chdir(P(__file__).resolve().parent)
lab=P(os.environ['LAB'])
titles=P('Titles.swift').read_text()
camera=P('Camera.swift').read_text()
frames=list(csv.DictReader(open('edit.csv')))
obs={(r['trial'],int(r['tick_s']),r['event']=='before'):r for r in csv.DictReader(open('states/observations.csv'))}
def digest(file): return hashlib.sha256(P(file).read_bytes()).hexdigest()
def check(ok,detail):
    if not ok: raise ValueError(detail)

# Execute the production Swift reader and caption switch verbatim. Exclude rasterisation.
def swift():
    body=titles[titles.index('func f(_ v:'):titles.index('g.translateBy(x:0,y:-18*off)')]
    history=titles[titles.index('static let history:'):titles.index('func line(')]
    src=camera[:camera.index('struct Lens')] + """
struct LabError:Error{init(_ s:String){}}
@main struct Proof {
""" + history + """
    static func main() throws {
        let reader=Reads()
        let lines=try String(contentsOfFile:"edit.csv",encoding:.utf8).split(separator:"\\n").dropFirst()
        for line in lines {
            let c=Cue(line)
            let s=try reader.get(c)
            func rise(_ cue:Cue) {
                let h=history.prefix(while:{$0.0<=cue.index})
                precondition(h.count==cue.index-59 && h.last!.0==cue.index && h.last!.1==s.currentDepthMm)
            }
""" + body + """
            print([String(c.id),String(Int(s.seconds)),small,large,detail].joined(separator:"\\t"))
        }
    }
}
"""
    with tempfile.TemporaryDirectory() as tmp:
        p=P(tmp)
        (p/'Proof.swift').write_text(src)
        subprocess.run(['xcrun','swiftc','-O','-swift-version','5','-module-cache-path',p/'cache',
                        lab/'Sources/LabBridge.swift',lab/'Sources/StripView.swift',p/'Proof.swift','-o',p/'proof'],check=True)
        return subprocess.check_output([p/'proof'],text=True).splitlines()

def clock(t): return f'{t//60:02}:{t%60:02}'
def expected(k,t,r):
    def f(col):return float(r[col])
    if k in ('egg','bacon','medium','oven','dry'):return [f"{f('pan_or_oven_C'):.0f}"]
    if k=='gel':return [f"{100*f('cell_20_denatured'):.0f}"]
    if k=='eggHeat':return [f'{dome[t]:.1f}']
    if k=='lift':return [f"{f('lift_mm'):.1f}"]
    if k=='contact':return [f"{100*f('support'):.0f}"]
    if k=='lipid':return [f"{f('released_lipid_g'):.2f}"]
    if k=='butter':return butter
    if k in ('steakHeat','rest','breadHeat'):return [f"{f('mid_C'):.1f}"]
    if k=='dough':return dough
    if k=='rise':return [clock(t-60),f"{f('depth_mm'):.1f}"]
    if k=='drying':return [clock(t-60),f"{100*f('cell_B_water'):.1f}"]
    if k=='loaf':return [str(int(f('food_s')/60)),f"{f('body_volume_ratio'):.2f}"]
    if k=='water':return [f'{crumb:.0f}',f"{100*f('cell_B_water'):.0f}"]
    if k=='cool':return [clock(t-2160),f"{f('mid_C'):.1f}"]
    check(k in ('none','open','credits','set'),k)
    return []

def action(name,prefix):
    return next(a['command'].split() for a in json.loads(P(f'states/replays/{name}.json').read_text())['actions']
                if a['command'].startswith(prefix))
butter=action('steak','butter')[1:]
b=action('bread','bake')
dough=[str(int(float(b[5]))),str(round(float(b[6])*100)),str(round(float(b[7])/60))]
dome=[json.loads(row)['regions'][2]['midC'] for row in open('states/egg.jsonl')]
end=json.loads(P('states/bread-before-2160.json').read_bytes())
crumb=100*end['regions'][0]['cells'][20]['moisture']
check(end['onPan'] and end['foodSeconds']==2100 and end['seconds']==2160,'oven endpoint')
check(len(frames)==12288 and len(obs)==5004,'inventory')
check('T/220:water' in (lab/'Shaders/Kitchen.metal').read_text() and '"100%" : "220 °C"' in titles,'legend units')
check(all(45<=float(obs['bread',t,False]['depth_mm'])<=60 for t in range(60,961)),'height graph')
check(all(s in titles for s in ('CGFloat(n-60)/900','(q-45)/15','"60 mm"','"15 min"')),'plot axes')
lines=swift()
check(len(lines)==len(frames),'missing records')
modes={'eggHeat':11,'steakHeat':11,'breadHeat':11,'water':12,'set':13,'contact':4}
sources={'egg':'egg gel eggHeat','bacon':'bacon lift contact lipid','steak':'butter medium',
         'dry':'dry steakHeat rest','bread':'oven dough rise drying loaf breadHeat water set cool'}
count=Counter()
soft=Counter()
out=[]
prior={}
for i,(v,line) in enumerate(zip(frames,lines)):
    n,tick,a,b,c=line.split('\t')
    src=v['source']; t=int(tick); idx=int(v['index']); k=v['card']; alpha=float(v['alpha'])
    pre=9589<=i<10965
    check(i==int(n)==int(v['frame']) and v['observation']==('bread-before-2160' if pre else 'row'),i)
    check((src=='bread' and t==2160 and idx==2159) if pre else t==idx,i)
    check(t>=prior.get(src,0),i)
    prior[src]=t
    r=obs[src,t,pre]
    if 6813<=i<=9589:check(v['name']=='Oven spring' and r['exposure']=='oven',i)
    if k in ('none','open','credits') or alpha==0:continue
    check(k in sources[src].split(),i)
    if k=='lift':check(('AFTER' in a)==(r['turned']=='1'),i)
    if k in ('rest','cool'):check(r['exposure']=='ambient',i)
    if k=='rise':check(t<=960,i)
    found=re.findall(r'\d+(?:[.:]\d+)?',' '.join((a,b,c)))
    want=expected(k,t,r)
    check(found==want,(i,found,want))
    count[k]+=1
    weight=''
    if k in modes:
        w=float(v['blend'])
        weight=(1-w)*(int(v['modeA'])==modes[k])+w*(int(v['modeB'])==modes[k])
        if alpha>=.5 and weight<.5:soft[k]+=1
        weight=round(weight,7)
    out.append((i,src,idx,t,r['event'],k,v['alpha'],weight,a,b,c))
check(set(count)==set(" ".join(sources.values()).split()) and count['rise']>900,count)
with open('readouts.csv','w',newline='') as f:
    writer=csv.writer(f,lineterminator='\n')
    writer.writerow('frame,trial,audio_index,visual_tick_s,event,card,opacity,field_weight,kicker,heading,detail'.split(','))
    writer.writerows(out)
result=f"""PASS · Source-level audit of 12,288 timeline frames and {len(out):,} frames with scientific captions.
The production Swift reader and caption switch ran against the unmodified Lab observations.
All displayed numbers and clocks in those captions agree with the CSV, replay inputs or independent cell readings.
Checked {len(count)} caption types, {count['rise']} graph endpoints, graph bounds, field units, action order and trial identities.
Oven spring occupies frames 6813–9589 inclusive. Frames 9589–10964 use the 2160 s before-removal state (2100 s baking).
Their audio index remains 2159. Frame 10965 uses the post-removal state at the same device time.
readouts.csv uses zero-based 60 fps frames. Blank field weights mean no diagnostic field is required.
Field weight denotes the contribution of the named view during crossfades. Titles can dissolve independently.
Frames with at least 50% title opacity and under 50% corresponding field weight: {dict(soft) or 'none'}.
This check concerns source data and formatted text. It does not inspect video pixels or validate food predictions.
"""
for name in ('Camera.swift','Titles.swift','edit.csv','states/observations.csv','readouts.csv'):
    result+=digest(name)+'  '+name+'\n'
P('cue-audit.txt').write_text(result)
print(result)
