"""A read-only edit of a complete numerical run. No movie assets or simulator calls."""
import csv, os, sys, struct, bisect, math, hashlib, argparse
from pathlib import Path
from collections import defaultdict
from math import pi, cos, sin, sqrt, isfinite

ap=argparse.ArgumentParser(description=__doc__)
ap.add_argument("out",type=Path)
ap.add_argument("--drive",type=float,default=.36,help="Illustrative rad per displayed second at full stir")
ap.add_argument("--components",action="store_true",help="board review only, no layers")
opt=ap.parse_args()
assert 0<=opt.drive<=1
source=Path(os.environ["STATES"])
if not __debug__:raise RuntimeError("Editorial checks require Python assertions")
config=dict(line.split('=') for line in (source/'config.txt').read_text().splitlines())
reference=dict(bake=1800,rest=900,collapse=1,contact=0,doses=5,dt=.5,eggG=150,flourG=50,
    gapMm=1.1,grid=1,halfLife=1.5,knead=.8,mobility=1e-10,oven=180,prepStep=1,
    stir=.7,wait=0,watts=265)
assert all(float(config[k])==x for k,x in reference.items()),"Recheck titles and cuts for changed recipe"
# The chapter text is specific to this study. Require the original bytes before any production edit.
if not opt.components:
    for line in (Path(__file__).resolve().parents[1]/'reference.sha256').read_text().splitlines():
        required,name=line.split('  ')
        if hashlib.sha256((source/name).read_bytes()).hexdigest()!=required:
            raise ValueError('Revisit the edit for changed input '+name)
out=opt.out
out.mkdir(parents=True,exist_ok=True)
def csv_rows(n):
    with (source/(n+'.csv')).open(encoding='utf-8') as f:
        for row in csv.DictReader(f):
            rec={}
            for key,val in row.items():
                try:v=float(val)
                except ValueError:v=val
                if isinstance(v,float) and not isfinite(v):raise ValueError((n,key,val))
                rec[key]=v
            yield rec
def read(n):return list(csv_rows(n))
def clip(x):return max(0.,min(1.,x))
def ease(x):return .5-.5*cos(pi*clip(x))
def f(x,n=1):return f"{x:.{n}f}".replace('-','−')
def clock(t):
    t=math.floor(t+1e-6)
    return f'{t//60:02d}:{t%60:02d}'
def fraction(x):return f(x*100)+'%'
def temp(x):return f(x)+' °C'
def grams(x):return f(x*1000)+' g'
def mm(x):return f(x,2)+' mm'
def unit(x):return f(x,2)
def graph(name,xlabel,label1,label2,rows,yfloor=0,ydigits=0,xdigits=0):
    rows=list(rows)
    assert all(a[0]<b[0] for a,b in zip(rows,rows[1:])) and len(rows)>1
    ymax=max(max(a,b) for _,a,b in rows)
    ymin=min(yfloor,min(min(a,b) for _,a,b in rows))
    height=math.ceil((ymax-ymin)*10**ydigits/4)*4*10**-ydigits
    with (out/(name+'.csv')).open('w') as file:
        writer=csv.writer(file,lineterminator='\n')
        writer.writerow([xlabel,label1,label2,ymin,ymin+height,ydigits,xdigits])
        writer.writerows(rows)
def lerp(a,b,t):return a+(b-a)*t
def load(n):
    data=read(n)
    for i,r in enumerate(data):
        if r['t']!=i:raise ValueError(f'Expected 1 s clock in {n} at {i}')
        j=min(len(data)-1,i+1)
        r['lossRate']=max(0,data[j]['evapG']-r['evapG'])
        if i==len(data)-1:r['lossRate']=data[i-1]['lossRate']
        r['spin']=(data[i-1]['spin']+data[i-1]['stirring']) if i else 0
    return data
trials={n:load(n) for n in ('ragu','white','pasta')}
cuts=read('cuts')
assert len(cuts)==6 and abs(sum(r['kg'] for r in cuts)-trials['pasta'][-1]['kg'])<1e-9
def sample(name,t):
    rows=trials[name]
    assert 0<=t<=rows[-1]['t'],(name,t)
    i=int(t);a=rows[i];b=rows[min(i+1,len(rows)-1)]
    # Do not anticipate ingredients, cuts or changes in imposed controls.
    rolling=name=='pasta' and a['stage'] in ('roll','pause') and b['stage'] in ('roll','pause')
    if t==i or a['inputKg']!=b['inputKg'] or (not rolling and a['stage']!=b['stage']):return a
    row={k:(v if isinstance(v,str) or k in ('stirring','work','powerW') else lerp(v,b[k],t-i)) for k,v in a.items()}
    if rolling:
        # The material deformation remains continuous when its velocity changes.
        # Interpolate recorded log strain. This keeps the packed volume constant
        # at subsecond times and ends every pass exactly at the recorded gap.
        assert a['widthMm']==b['widthMm'] and a['thicknessMm']>0.
        stretch=math.exp(row['strain']-a['strain'])
        row['lengthMm']=a['lengthMm']*stretch
        row['thicknessMm']=a['thicknessMm']/stretch
    return row
if not opt.components:
    layers={}
    info={}
    for name in ('cells','cool'):
        series=defaultdict(list)
        for entry in csv_rows(name):series[entry['t']].append(entry)
        stamps=sorted(series)
        assert stamps[0]==0 and stamps[-1]==2700 and 1800 in stamps
        states=[]
        for t in stamps:
            stack=sorted(series[t],key=lambda r:r['cell'])
            assert all(e['cell']==i and e['hiMm']>e['loMm'] for i,e in enumerate(stack))
            assert stack[0]['layer']==0 and stack[-1]['layer']==20
            assert all(abs(a['hiMm']-b['loMm'])<1e-6 for a,b in zip(stack,stack[1:]))
            assert not states or [(r['layer'],r['kind']) for r in states[0]]==[(r['layer'],r['kind']) for r in stack]
            states.append(stack)
        layers[name]=(stamps,states)
    def layer_at(name,t):
        stamps,states=layers[name]
        j=bisect.bisect_left(stamps,t)
        if t==stamps[j]:return states[j]
        u=(t-stamps[j-1])/(stamps[j]-stamps[j-1])
        return [{k:(x if isinstance(x,str) or k in ('cell','kind','layer') else lerp(x,b[k],u)) for k,x in a.items()} for a,b in zip(states[j-1],states[j])]
    def aggregate(col):
        kg=sum(r['kg'] for r in col)
        def avg(k,rows):return sum(r['kg']*r[k] for r in rows)/sum(r['kg'] for r in rows)
        pasta=[r for r in col if r['kind']=='pasta']
        cheese=[r for r in col if r['kind']=='cheese']
        h=col[-1]['hiMm']
        mid=next(r for r in col if r['hiMm']>h*.5)
        return dict(kg=kg,tempC=avg('tempC',col),water=avg('water',col),fat=avg('fat',col),gel=avg('gel',pasta),
          hydration=avg('hydration',pasta),denatured=avg('denatured',col),brown=col[-1]['brown'],
          melt=avg('melt',cheese),thicknessMm=h,top=col[-1]['tempC'],mid=mid['tempC'],base=col[0]['tempC'],
          topWater=col[-1]['water'],sheetWater=avg('water',pasta),sheetKg=sum(r["kg"]*r["water"] for r in pasta),evapG=col[0]['evapG'],dishC=col[0]['dishC'])
    for name in layers:
        info[name]={t:aggregate(col) for t,col in zip(*layers[name])}
    def loss(name,t):
        times=layers[name][0]
        j=max(1,min(len(times)-1,bisect.bisect_left(times,t)))
        lo,hi=times[j-1],times[j]
        return max(0,(info[name][hi]['evapG']-info[name][lo]['evapG'])/(hi-lo))
    assert list(info['cells'])==list(info['cool'])
    graph('uptake','Minutes from oven entry','180 °C oven','160 °C oven',((t/60,r['sheetKg']*1000,info['cool'][t]['sheetKg']*1000) for t,r in info['cells'].items()),xdigits=2)
    graph('section','Minutes from oven entry','Top cell','Cell at half depth',((t/60,r['top'],r['mid']) for t,r in info['cells'].items()),xdigits=2)
    graph('transfer','Minutes from oven entry','Pasta average','Top cell',((t/60,r['sheetWater']*100,r['topWater']*100) for t,r in info['cells'].items()),xdigits=2)
    graph('control','Minutes from oven entry','180 °C oven','160 °C oven',((t/60,r['mid'],info['cool'][t]['mid']) for t,r in info['cells'].items()),xdigits=2)
    graph('cooling','Minutes after removal','Bottom cell','Cell at half depth',(((t-1800)/60,r['base'],r['mid']) for t,r in info['cells'].items() if t>=1800),xdigits=2)
graph('onion','Simulation    ·    s','Vessel','Mixture',((r['t'],r['panC'],r['tempC']) for r in trials['ragu'][:691]),xdigits=1)
graph('reduce','Simulation    ·    min','Mixture remaining','Total evaporated',((r['t']/60,r['kg']*1000,r['evapG']) for r in trials['ragu'][690::5]),xdigits=2)
graph('dose','Simulation    ·    s','Vessel','Mixture',((r['t'],r['panC'],r['tempC']) for r in trials['white'][120:481]))
graph('network','Simulation    ·    s','Hydration index','Gelatinisation',((r['t'],r['hydration']*100,r['gel']*100) for r in trials['white'][90:]),xdigits=1)
graph('knead','Simulation    ·    s','Hydration index','Gluten index',((r['t'],r['hydration']*100,r['gluten']*100) for r in trials['pasta'][15:556]))
graph('roll','Seconds from first pass','Log strain','Stress divided by modulus',((r['t']-2355,r['strain'],r['stress'])for r in trials['pasta'][2355:2452]),ydigits=1)

# A single raw frame index per row. Titles are composed explicitly, with
# numbers interpolated only between records with unchanged inventory/phase.
header='frame shot start end src tick send yaw pitch d x y z bias aperture alpha expose shade drift full top card scene mode amount cut spread index count graph label caption value left right'.split()
header+='tempC water fat melt gel hydration denatured brown kg particleMm viscosity dispersed level phase stirring panC widthMm lengthMm thicknessMm gluten operation vapour aux tool meat vegetables tomato milk'.split()
assert len(header)==63
manifest=(out/'edit.csv').open('w',encoding='utf-8',newline='')
ed=csv.writer(manifest,lineterminator='\n');ed.writerow(header)
binfile=(out/'cells.f32').open('wb')
binfile.write(bytes(48))
frames=0;board=[]
current='';chapter=0
color={'ragu':0,'white':1,'pasta':2,'cheese':3}
def line(s):return s.replace(',','|')
def fields(col):
    if not col:return 0,1
    offset=binfile.tell()//48
    vals=[]
    for r in col:
        vals.extend([r['loMm'],r['hiMm'],r['layer'],color[r['kind']],r['tempC'],r['water'],r['fat'],r['melt'],
                     r['gel'],r['hydration'],r['denatured'],r['brown']])
    binfile.write(struct.pack('<%df'%len(vals),*vals))
    return offset,len(col)
def probe(r,t):return "Half depth   "+temp(r["mid"])+"    ·    Top   "+temp(r["top"])
def measure(t):return ease((t-.14)/.34)
def reveal(t):return ease((t-.14)/.76)
def shot(key,seconds,src,times,scene,a,b,tags=(),card='text',mode=0,amount=1.,cut=0.,spread=0.,send=.52,ap=1.75,tool=False,graph='',shade=None):
    global frames
    start=frames;n=round(seconds*60);end=start+n
    assert len(a)==len(b)==6 and key not in [x[0] for x in board]
    board.append((key,start,end,src,*times,seconds,scene,card,mode,graph))
    for i in range(n):
        u=i/(n-1);v=.24*u+.76*ease(u);tick=round(lerp(*times,u),7)
        alpha=ease(i/44)*ease((n-i-1)/39)
        exposure=1.
        if card=='open':
            exposure=ease(i/91);alpha=ease((i-29)/74)*ease((n-i-1)/81)
        if card=='credits':
            exposure=ease((n-i-1)/120);alpha=ease(i/68)*ease((n-i-1)/144)
        if card=='clean':alpha=0
        full=card in ('open','credits','chapter','thought','graph')
        dim={'open':.57,'credits':.875,'chapter':.62,'thought':.82,'graph':.86,'clean':0.}.get(card,.76) if shade==None else shade
        def val(x):return x(u) if callable(x) else x
        cam=[round(lerp(x,y,v),6) for x,y in zip(a,b)]
        col=None
        if src in trials:
            row=sample(src,tick)
            p=row.get
            white=src=='white';ragu=src=='ragu';pasta=src=='pasta'
            mobile=clip(p('liquidFatKg')/max(1e-10,p('fat')*p('kg')))
            # Volume-equivalent display height at 1 g/cm³. No velocity field
            # is exported by the kettle. Drive an illustrative angular glyph
            # from the recorded stirring action, never from simulated particle IDs.
            h=p('kg')*1e6/(pi*(90 if white else 120)**2)
            if white and tick<90:h*=mobile
            op=(int(tick>=90) if white else int(p('stage')=='cut') if pasta else 0)
            phase=0.
            if pasta:
                if scene==4 and p('thicknessMm')<=0:raise ValueError((key,tick))
                tpass=max(0,tick-2355)
                travel=(clip((tpass%12)/4)-.5)*p('lengthMm')
                aux=travel if int(tpass//12)%2==0 else -travel
            else:
                aux=p('softening')
                # Avoid time-compression aliasing. Only a slow view of a
                # continuous stirring interval shows the implement.
                if tool:phase=(p('spin')-trials[src][int(times[0])]['spin'])*min(1.44,opt.drive*seconds/max(.1,times[1]-times[0]))
            strength=clip(p('lossRate')*4.2)*clip((p('tempC')-44)/46)
            flags=[int(ragu and tick>=390),int(ragu and tick>=90),int(ragu and tick>=690),clip((p('inputKg')-.10)/.5) if white else 0]
        else:
            col=layer_at(src,tick)
            row=aggregate(col);p=row.get
            mobile=p('melt');h=p('thicknessMm');aux=op=phase=0
            strength=clip(loss(src,tick)*5.)*clip((p('top')-32)/53)
            flags=[0]*4
        idx,size=fields(col)
        artist=[p('tempC'),p('water'),p('fat'),mobile,p('gel'),p('hydration'),p('denatured'),p('brown'),
                p('kg'),p('particleMm',0),p('viscosity',0),p('dispersed',0),h,phase,p('stirring',0) if tool else 0,p('panC',p('dishC',0)),
                p('widthMm',0),p('lengthMm',0),p('thicknessMm'),p('gluten',0),op,strength,aux,int(tool),*flags]
        stamp=clock(tick)
        strings=[line(s(row,tick) if callable(s) else s.replace('@',stamp)) for s in tags]
        strings+=['']*(5-len(strings))
        assert len(strings)==5 and all('"' not in t and '\n' not in t for t in strings)
        top=.405 if not full and strings[3] else 0.
        record=[frames,key,start,end,src,tick,send,*cam,0,ap,alpha,exposure,dim,u,int(full),top,card,scene,mode,val(amount) if mode else 0,val(cut),val(spread),idx,size,graph,*strings,*artist]
        assert len(record)==len(header)
        if key=='last' and i==n-1:
            thumb=list(record)
            thumb[:7]=[0,'thumbnail',0,1,src,tick,0]
            thumb[7:22]=[-.255,.188,156,-4,13,-3,0,1.46,1,1,.815,.5,0,.79,'thumb']
            with (out/'thumbnail.csv').open('w',encoding='utf-8') as fp:
                csv.writer(fp,lineterminator='\n').writerows((header,thumb))
        ed.writerow(record)
        frames+=1

def metric(k,fmt):return lambda r,t:fmt(r[k])
def label(t,main,value='',left='',right=''):return (t,main,value,left,right)
def title(key,seconds,src,t,scene,a,b,chapter,main,sub):
    shot(key,seconds,src,(t,t),scene,a,b,(chapter,main,sub),'chapter',send=.19)
def chart(key,seconds,src,t,scene,a,b,head,main,axis,note,**opt):
    shot(key,seconds,src,(t,t),scene,a,b,(head,main,axis,note),'graph',graph=key,send=.24,**opt)
def end_at(sec):
    if frames!=sec*60:raise ValueError(f'{frames/60} intended {sec}')
def finish():
    manifest.close();binfile.close()
    with (out/'shots.csv').open('w',encoding='utf-8') as fp:
        w=csv.writer(fp,lineterminator='\n')
        w.writerow('shot firstFrame endExclusive src t0 t1 seconds scene card mode graph'.split());w.writerows(board)
    inputs=list(trials)+['cuts']+([] if opt.components else ['cells','cool'])
    with (out/'inputs.sha256').open('w') as fp:
        for n in ['config.txt']+[i+'.csv' for i in inputs]:print(hashlib.sha256((source/n).read_bytes()).hexdigest()+'  '+n,file=fp)
    print(frames,'frames,',len(board),'shots,',frames/60,'s')

# Film seconds on the left are edit boundaries, never solver time.
def take(stop,key,src,t0,t1,scene,a,b,strings,**options):
    assert stop>frames/60
    shot(key,stop-frames/60,src,(t0,t1),scene,a,b,strings,**options)
def plot(stop,key,src,t,scene,a,b,*words,**kw):
    chart(key,stop-frames/60,src,t,scene,a,b,*words,**kw)
def chapter(stop,key,src,t,scene,a,b,*words):
    title(key,stop-frames/60,src,t,scene,a,b,*words)
def point(stop,key,src,t,scene,a,b,*words,**options):
    take(stop,key,src,t,t,scene,a,b,words,card='thought',send=.15,**options)
def rag(stop,key,t0,t1,a,b,*words,**kw):
    take(stop,key,'ragu',t0,t1,1,a,b,words,**kw)
def milk(stop,key,t0,t1,a,b,*words,**kw):
    take(stop,key,'white',t0,t1,2,a,b,words,**kw)
def dough(stop,key,t0,t1,a,b,*words,**kw):
    take(stop,key,'pasta',t0,t1,4 if t0>=2355 else 3,a,b,words,**kw)
def see(stop,key,t0,t1,a,b,*words,scene=7,src='cells',**kw):
    take(stop,key,src,t0,t1,scene,a,b,words,**kw)
w1=(-.33,.73,430,-90,32,-17)
w2=(.20,1.35,708,0,32,3)
m1=(-.46,.57,196,-163,43,-73)
m2=(.17,.83,236,-139,42,-68)
p1=(.31,1.14,399,0,13,0)
p2=(-.28,1.46,455,0,42,1)
p3=(-.12,1.19,266,4,16,0)
p4=(.21,.96,183,9,12,12)
p5=(.14,.79,127,17,14,21)
p6=(-.25,1.04,160,-8,14,5)
j1=(.06,1.45,370,0,24,0)
j2=(-.22,1.12,251,0,17,4)
j3=(.14,.93,172,3,14,12)
j4=(.21,1.02,138,0,18,15)

take(12,'opening','ragu',0,0,0,(-.28,.66,564,0,31,-5),w2,(),card='open',send=.1)
take(23,'table','ragu',0,0,0,w2,(.04,1.54,666,0,29,5),label('BOLOGNA    /    A VIRTUAL KITCHEN','Four materials will become one stack','Three preparations and cheese'),send=.13)
take(34,'individual','ragu',0,0,0,m1,m2,label('MATERIALS    /    BEFORE HEATING','Each ingredient brings its own water','Prescribed portions and cuts'),send=.15)
take(43,'question','pasta',15,15,8,(-.38,.59,247,0,20,0),(.18,.36,173,0,18,0),label('THE QUESTION','Where does the water go?',''),send=.22)
chapter(53,'ragu','ragu',0,1,p2,p1,'I    /    RAGÙ','Heat and concentration','A finite steel vessel and a changing mixture')
rag(65,'oil',0,89,p1,p3,'SIMULATION    /    @    /    OIL','Twenty grams on the steel','', 'VESSEL AND BULK TEMPERATURE','Illustrative liquid surface',mode=1,amount=measure,send=.39)
rag(75,'vegetables',90,99.9,p3,p4,'SIMULATION    /    @    /    SOFFRITTO','Onion, carrot and celery',metric('tempC',temp),'50 g OF EACH','Stirring paths are illustrative',tool=True,send=.83)
rag(86,'soft',100,389,p5,p6,'SIMULATION    /    @    /    PLANT TISSUE','A softening proxy',metric('softening',fraction),'DICED VEGETABLES','Single bulk temperature',send=.64)
rag(97,'mince',390,398,(.08,1.46,281,0,22,0),(-.07,1.06,176,-9,12,6),'SIMULATION    /    @    /    MINCED BEEF','Cold meat enters the mixture',metric('kg',grams),'300 g ADDED','Temperature after mixing',tool=True,send=.87)
rag(109,'press',398,450,p6,p5,'SIMULATION    /    @    /    PRESS AND STIR','Representative particle size',metric('particleMm',mm),'FRAGMENTATION PROXY','Piece locations are procedural',tool=True,send=.96)
rag(120,'protein',450,689,p4,p3,'SIMULATION    /    @    /    PROTEIN','The denaturation estimate',metric('denatured',fraction),'BULK MODEL','Colour is illustrative',send=.71)
plot(135,'onion','ragu',689,1,p3,p1,'THE FIRST ELEVEN AND A HALF MINUTES','Cold additions interrupt the rise','Temperature    ·    °C','The pan and its contents do not share a single temperature.')
rag(147,'tomato',690,699.75,p2,p3,'SIMULATION    /    @    /    TOMATO AND WATER','A new liquid phase',metric('tempC',temp),'400 g TOMATO    /    150 g WATER','The batch keeps its energy history',tool=True,send=.76)
rag(160,'recover',700,990,p6,p4,'SIMULATION    /    @    /    REHEATING','The liquid warms again',metric('tempC',temp),'HEAT TRANSFER','A prescribed burner schedule',send=.60)
rag(171,'simmer',990,2940,p5,p6,'SIMULATION    /    @    /    SIMMER','Vapour carries heat away',lambda r,t:f(r['evapG'])+' g lost','WATER LOSS','Vapour appearance is procedural',send=.65)
rag(183,'solids',2940,6210,p3,p4,'SIMULATION    /    @    /    REDUCTION','Non-water mass fraction',lambda r,t:fraction(1-r['water']),'CONCENTRATION','Fat and suspended solids included',send=.62)
plot(198,'reduce','ragu',6210,1,p2,p1,'FROM TOMATO ADDITION TO TRANSFER','The inventory changes','Mass    ·    g','The two curves include evaporation before the tomato was added.')
rag(208,'sauce',6210,6390,p6,p5,'SIMULATION    /    @    /    RAGÙ','Remaining mass',metric('kg',grams),'HOT TRANSFER','No prescribed end weight',send=.44)
red=trials['ragu'][-1]
point(218,'redEnd','ragu',6390,1,p3,p2,'RAGÙ    /    END OF PREPARATION','What passes to the next stage?',grams(red['kg'])+' of sauce at '+temp(red['tempC']),fraction(red['water'])+' water by mass','The material keeps its history.')
end_at(218)

chapter(230,'white','white',0,9,(-.28,.87,440,0,31,3),(.17,1.34,488,0,36,3),'II    /    BÉCHAMEL','What makes a sauce thicken?','Butter, flour and five measured additions of milk')
milk(242,'butter',0,23,(-.26,1.21,236,-19,12,0),(.14,1.07,174,-18,14,4),'SIMULATION    /    @    /    BUTTER','Fifty grams of butter',metric('tempC',temp),'FINITE STEEL VESSEL','Block shape is illustrative',send=.36)
milk(254,'melt',23,89,(.14,1.07,174,-18,14,4),j1,'SIMULATION    /    @    /    MOBILE FAT','The liquid fat inventory',metric('liquidFatKg',grams),'PHASE ESTIMATE','Bulk state projected over the pan',send=.54)
milk(266,'flour',90,100,j1,j2,'SIMULATION    /    @    /    FLOUR','A roux begins with dry particles',metric('kg',grams),'50 g OF FLOUR','Whisk motion illustrates the stirring input',tool=True,send=.8)
milk(279,'roux',100,174,j3,j4,'SIMULATION    /    @    /    STIRRING','Dispersion is a separate process',metric('dispersed',fraction),'MODEL INDEX','No resolved fluid trajectories',tool=True,send=.76)
milk(291,'thin',174,209,j4,j2,'SIMULATION    /    @    /    LIMITED WATER','Only some starch can hydrate',metric('hydration',fraction),'HYDRATION INDEX','Before the milk arrives',tool=True,send=.63)
milk(303,'doseOne',210,239,j2,j3,'SIMULATION    /    @    /    FIRST ADDITION','Milk cools the roux',metric('tempC',temp),'100 g ADDED','Mixture temperature',tool=True,send=.81)
milk(316,'doses',240,359,j1,j2,'SIMULATION    /    @    /    FOUR MORE ADDITIONS','The liquid fraction changes',metric('water',fraction),'WATER BY MASS','Each addition enters at its recorded time',tool=True,send=.87)
plot(332,'dose','white',480,2,j3,j4,'THE MILK SCHEDULE','Five additions, five disturbances','Temperature    ·    °C','Each new dose brings both mass and energy.')
milk(344,'milkHeat',360,499,j2,j1,'SIMULATION    /    @    /    STARCH','Heat enters the suspension','','VESSEL AND BULK TEMPERATURE','The two fields are spatially uniform',mode=1,amount=measure,tool=True,send=.61)
milk(357,'gel',499,710,j4,j3,'SIMULATION    /    @    /    TRANSFORMATION','Starch gelatinisation',metric('gel',fraction),'MODEL FRACTION','The mixture remains wet',tool=True,send=.71)
milk(370,'viscosity',710,900,j2,j4,'SIMULATION    /    @    /    RELATIVE VISCOSITY','A changing resistance to flow',metric('viscosity',unit),'DIMENSIONLESS INDEX','No calibration in pascal seconds',tool=True,send=.68)
plot(387,'network','white',900,2,j3,j1,'FLOUR AND WATER','Hydration and gelatinisation follow different paths','Model indices    ·    %','The estimate is a mean over the batch.')
cream=trials['white'][-1]
point(404,'creamEnd','white',900,2,j1,j2,'BÉCHAMEL    /    END OF PREPARATION','A sauce with a memory',grams(cream['kg'])+' of sauce at '+temp(cream['tempC']),fraction(cream['gel'])+' of the starch has gelatinised in the model.','The whisk and surface flow are illustrations.')
end_at(404)

d1=(-.24,.54,252,0,19,0);d2=(.35,.67,231,0,26,2)
d3=(.09,1.35,333,0,17,1);d4=(.04,.42,161,0,19,0)
l1=(.21,.67,336,0,8,0);l2=(-.17,1.34,413,0,7,0)
chapter(416,'pasta','pasta',15,8,d3,d1,'III    /    FRESH PASTA','A structure under load','Three hundred grams of flour and one hundred and fifty grams of egg')
take(429,'eggWell','pasta',15,15,8,d1,d4,('SIMULATION    /    @    /    FLOUR AND EGG','Before the first stroke',metric('kg',grams),'INGREDIENT STUDY','Prescribed flour well and egg geometry'),send=.18)
dough(441,'mix',15,75,d1,d2,'SIMULATION    /    @    /    INCORPORATION','Water enters with the egg',metric('water',fraction),'WATER BY MASS','The dough surface is illustrative',send=.54)
dough(453,'kneading',75,308,d2,d3,'SIMULATION    /    @    /    KNEADING','A network develops',metric('gluten',fraction),'GLUTEN INDEX','Prescribed mechanical work',send=.81)
dough(466,'hydration',308,555,d3,d4,'SIMULATION    /    @    /    KNEADING','The hydration index',metric('hydration',fraction),'LIMITED WATER','A single composition throughout',send=.67)
plot(481,'knead','pasta',555,3,d1,d3,'MIXING AND KNEADING','The two indices evolve at different rates','Model indices    ·    %','Neither curve measures a material strength in pascals.')
dough(491,'rest',555,2354,d3,d2,'SIMULATION    /    @    /    COVERED REST','Half an hour without work',metric('tempC',temp),'ISOLATED BATCH','No room heat transfer in this step',send=.13)
dough(503,'rollFirst',2355,2359,l1,l2,'SIMULATION    /    @    /    FIRST PASS','An imposed roller gap',metric('thicknessMm',mm),'SHEET THICKNESS','Roller position illustrates the loading',tool=True,send=.78)
dough(514,'stretch',2359,2391,l2,(-.14,1.45,500,0,10,0),'SIMULATION    /    @    /    COMPRESSION','The sheet lengthens',metric('lengthMm',mm),'FIXED WIDTH','Volume conservation under rolling',send=.71)
dough(526,'passes',2391,2450,(-.14,1.45,500,0,10,0),(.08,1.35,1550,0,10,0),'SIMULATION    /    @    /    EIGHT PASSES','Logarithmic strain',metric('strain',unit),'DEFORMATION','Changing thickness and length',send=.75)
plot(541,'roll','pasta',2450,4,l2,l1,'RELAXATION BETWEEN PASSES','The load subsides during a pause','Dimensionless measures','The elastic response is approximate. The gaps are prescribed.')
dough(552,'cut',2451,2461,(.21,.64,559,-445,7,14),(.09,1.32,923,239,5,5),'SIMULATION    /    @    /    CUTTING','Five sheets and one offcut',metric('thicknessMm',mm),'PRESCRIBED SEPARATION',grams(cuts[-1]['kg'])+' retained as trim',send=.55)
if opt.components:
    finish();sys.exit(0)
a1=(-.21,.64,453,0,50,34);a2=(.13,.26,409,0,58,34)
a3=(-.10,.16,227,0,45,5);a4=(.19,.21,281,0,26,3)
s1=(-.19,.25,284,0,14,0);s2=(.07,.13,187,0,14,0)
s3=(.22,.09,99,14,13,-5);s4=(-.34,.27,167,-13,16,-6)
b1=(.12,.41,483,0,26,2);b2=(-.19,.53,337,0,22,11)
b3=(.04,.83,221,0,28,13);b4=(.19,.37,177,2,26,14)
r1=(-.09,1.22,446,0,21,0);r2=(.16,.86,291,0,18,6)
initial=info['cells'][0];baked=info['cells'][1800];rested=info['cells'][2700];cool=info['cool'][2700]
assert all(r['brown']==0 for r in info['cells'].values()),'Inspect changed top-cell browning before editing the film'
assert rested['sheetKg']>baked['sheetKg']>initial['sheetKg']
assert cool['sheetKg']>rested['sheetKg']
assert all(r['sheetWater']<=1 and r['tempC']>0 for r in info['cells'].values())

point(564,'transfer','cells',0,5,a1,a2,'IV    /    TRANSFER','Three batches, one dish',grams(red['kg'])+' ragù    ·    '+grams(cream['kg'])+' béchamel',
      grams(sum(r['kg'] for r in cuts[:-1]))+' pasta    ·    80 g cheese','Each portion retains its composition and heat.',spread=3.,cut=1.)
see(577,'explode',0,0,a2,a3,'ASSEMBLY    /    EXPLODED SECTION','A repeating sequence','Five sheets','PRESCRIBED PLACEMENT','Pasta, ragù, béchamel and cheese',scene=5,spread=3.,cut=1.,send=.26)
see(589,'join',0,0,a3,a4,'ASSEMBLY    /    CLOSE THE GAPS','The interfaces meet',metric('kg',grams),'ILLUSTRATIVE ASSEMBLY','No simulated time elapses',scene=5,spread=lambda t:3.*(1.-reveal(t)),cut=1.,send=.33)
see(601,'profile',0,0,a4,s3,'ASSEMBLY    /    @','The temperature history survives','','SECTION    /    TEMPERATURE','A separate value for each cell',scene=5,cut=1.,mode=2,amount=measure,send=.19)
see(612,'sheets',0,0,s3,s4,'ASSEMBLY    /    @','How much water is in the pasta?',metric('sheetKg',grams),'ALL FIVE SHEETS','Water inventory at oven entry',scene=5,cut=1.,send=.15)
see(624,'assembled',0,0,s4,r1,'ASSEMBLY    /    @','The measured depth of the stack',metric('thicknessMm',mm),'300 × 200 mm','A one-dimensional model across the dish',scene=5,cut=lambda t:1.-reveal(t),send=.21)
end_at(624)

chapter(636,'oven','cells',0,6,b1,b2,'V    /    IN THE OVEN','Two sides of an interface','The surrounding air and walls are held at 180 °C.')
see(647,'radiation',0,95,b2,b3,'OVEN    /    @','The steel base takes up heat',metric('dishC',temp),'1 mm STEEL','Dish temperature',scene=6,send=.36)
see(660,'drying',95,300,b3,b4,'OVEN    /    @','The top cell dries first',metric('topWater',fraction),'WATER BY MASS','The surface texture is illustrative',scene=6,send=.49)
see(672,'sliceHot',300,530,s1,s2,'OVEN    /    @','Heat moves from both boundaries','','TEMPERATURE    /    CUTAWAY',probe,scene=6,cut=1.,mode=5,amount=measure,send=.5)
see(686,'pastaGain',530,810,s2,s3,'OVEN    /    @','Water crosses into the sheets','','WATER BY MASS    /    CUTAWAY','A mobility law links adjacent cells',scene=6,cut=1.,mode=3,send=.41)
see(698,'sheetSet',810,1080,s3,s4,'OVEN    /    @','Starch continues to transform','','GELATINISATION    /    CUTAWAY','Read only the starch-bearing layers',scene=6,cut=1.,mode=4,send=.42)
see(710,'cheese',1080,1290,b3,b4,'OVEN    /    @    /    CHEESE','Mobile fat is only part of melting',metric('melt',fraction),'MOBILE FAT FRACTION','No model of cheese flow or pull',scene=6,send=.53)
see(723,'colour',1290,1510,b4,b2,'OVEN    /    @    /    CHEESE','No predicted browning here','', 'THE TOP CELL','The cheese model has no reducing sugar',scene=6,send=.45)
see(736,'netEvap',1510,1800,b2,b1,'OVEN    /    @    /    EVAPORATION','Water leaves the exposed surface',lambda r,t:f(r['evapG'])+' g net loss','THIRTY MINUTES OF BAKING','A prescribed oven boundary',scene=6,send=.44)
see(748,'hotBalance',1800,1800,s2,s3,'OVEN    /    @    /    BEFORE REMOVAL','Water held in the pasta',metric('sheetKg',grams),'ALL FIVE SHEETS','The same material after thirty minutes',scene=6,cut=1.,send=.32)
see(762,'coolTrial',0,1800,s1,s2,'COMPARISON    /    @','What if the oven is cooler?','','160 °C    /    TEMPERATURE',probe,src='cool',scene=6,cut=1.,mode=5,send=.38)
# Draw to the point of removal only here. Keep later observations for the rest chapter.
graph('bakeControl','Minutes from oven entry','180 °C oven','160 °C oven',
      ((t/60,r['mid'],info['cool'][t]['mid']) for t,r in info['cells'].items() if t<=1800),xdigits=1)
plot(778,'bakeControl','cells',1800,6,b2,b1,'SAME DISH    /    TWO OVENS','The cell at half depth','Temperature    ·    °C',
      'The probe tracks the cell containing half the changing stack height.')
end_at(778)
chapter(790,'resting','cells',1800,7,r1,r2,'VI    /    OFF THE HEAT','The experiment continues','Fifteen minutes in air at 22 °C')
see(802,'reveal',1800,2060,r2,s1,'REST    /    @    FROM OVEN ENTRY','A section through the dish',metric('thicknessMm',mm),'DIAGNOSTIC CUTAWAY','No blade or fracture calculation',cut=reveal,send=.36)
see(814,'inner',2060,2350,s1,s2,'REST    /    @    FROM OVEN ENTRY','The surface cools before the centre','','TEMPERATURE    /    CUTAWAY',probe,cut=1.,mode=5,amount=measure,send=.31)
see(826,'migration',2350,2580,s2,s3,'REST    /    @    FROM OVEN ENTRY','Water is still moving','','WATER BY MASS    /    CUTAWAY','The colour follows each cell',cut=1.,mode=3,send=.27)
see(838,'last',2580,2700,s3,s4,'REST    /    @    FROM OVEN ENTRY','Water in all five sheets',metric('sheetKg',grams),'PASTA WATER INVENTORY','After oven removal',cut=1.,send=.21)
plot(853,'uptake','cells',2700,7,s4,s1,'PASTA    /    OVEN AND REST','Water held by the five sheets','Water inventory    ·    g','Both dishes leave the oven at minute 30.',cut=1.)
point(865,'outcome','cells',2700,7,s1,s2,'IN THIS EXPERIMENT','The transfer outlasts the heat',
      'Pasta water rose from '+grams(initial['sheetKg'])+' to '+grams(baked['sheetKg'])+' during baking.',
      'The sheets took up another '+grams(rested['sheetKg']-baked['sheetKg'])+' during the rest.',
      'At 160 °C they finished with '+grams(cool['sheetKg'])+' of water.',cut=1.)
point(880,'limits','cells',2700,7,s2,s4,'INTERPRETATION','One column through a whole dish',
      'The simulation resolves depth. It cannot show the edges.',
      'Moisture mobility, texture and contact remain approximate.',
      'These are numerical results for one preparation.',cut=1.)
take(900,'credits','cells',2700,2700,7,s4,s1,(),card='credits',cut=1.,send=.10)
end_at(900)
finish()
