"""Independent accounting from raw samples and binary terminal checkpoints, Python 3.9+."""
import csv,struct,hashlib,math,sys,json,subprocess
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
from sweep import matrix,check
def need(x,key):
    if not x:raise ValueError(key)
def rows(file):
    with file.open() as f:
        return [{k:(x if k in ('id','setting') else float(x)) for k,x in row.items()} for row in csv.DictReader(f)]
def decode(path):
    raw=path.read_bytes();check(raw)
    at=0
    def take(form):
        nonlocal at
        vals=struct.unpack_from('>'+form,raw,at);at+=struct.calcsize('>'+form)
        return vals if len(vals)>1 else vals[0]
    def text():return take(str(take('H'))+'s').decode()
    version,build,key=text(),text(),text()
    r,dt,tick=take('idq')
    n=(16 if key=='wide' else 12)*8*(4 if key=='thin' else 8)*r**3
    need(version=='constrained-v/1' and len(build)==64 and dt*tick==10800,path)
    metrics=take('15d')
    out=[take(str(n+2)+'d') for _ in range(11)]+[take('2d') for _ in range(4)]
    need(at==len(raw)-32,'length')
    return (key,r,dt),build,metrics,out
def rich(name,r,i):
    nx=(16 if name=='wide' else 12)*r
    x,y,z=(i%nx)//r,(i//nx//r)%8,i//nx//8//r//r
    return {'base':z==0,'cap':z==7,'seam':y==3}.get(name,(x+3*y+5*z)%8==0)
def initial(name,r,i):
    return (.199,.724) if rich(name,r,i) else (.7023,.0784)
def verify(root):
    q=root/'Qualified';history=rows(root/'Six/history.csv')
    cases=json.loads((root/'Six/view.json').read_bytes())['cases']
    data=rows(q/'terminal.csv')
    results={(x['id'],x['r'],x['dt_s']):x for x in data}
    need(list(results)==matrix() and len(data)==len(results),'matrix')
    errors={}
    def compare(a,b,eps,key):
        e=abs(a-b);need(e<=eps,(a,b,key));errors[key]=max(errors.get(key,0),e)
    builds=set()
    for name,r,dt in matrix():
        path=q/f'states/{name}-{r}-{dt}.bin'
        cr,build,values,fields=decode(path)
        builds.add(build);need(cr==(name,r,dt),'identity')
        a,t,relaxed,rw,rl,mw,ml,tw,tl,fw,fl,cw,cl,tcw,tcl=fields
        plate,ambient,sink,drive,loss=values[:5];n=len(t)-2
        n0=.0009/r**3
        heat=[];mech=[];capacities=[];orig=[[],[]];end=[[],[]];cond=[[],[]];tagged=[[],[]]
        for i in range(n+2):
            need(min(rw[i],rl[i],mw[i],ml[i],tw[i],tl[i])>=0 and 55-1e-8<=t[i]<=90+1e-8 and 0<=a[i]<=1,'domain')
            if i<n:
                w,l=initial(name,r,i)
                W,L=w*n0,l*n0
                v0=W/1000+L/900
                solid=n0-W-L
                mark=(i%(12*r)//r==5 and i//(12*r)//r%8==3 and i//(96*r*r)//r==2) if name=='tracer' else rich(name,r,i)
                k=24000 if name in ('stiffer','scaledpair') else 12000
                shrink={'nochange':0,'halfdrive':.06}.get(name,.12)
                compare(relaxed[i],v0*(1-shrink*a[i]),1e-19,'neutral_m3')
                capacities.append(W*4180+L*2010+solid*2030)
            else:
                W=L=solid=0.;mark=False
                k=4000 if name=='scaledpair' else 2000
                v0=24e-6 if name=='doublehold' else 12e-6
                need(relaxed[i]==0,'well')
            volume=rw[i]+rl[i]+mw[i]+ml[i]
            need(volume+solid/1350<=(1e-6/r**3 if i<n else v0)+1e-19,'closure')
            mech.append(k*max(0,volume-relaxed[i])**2/(2*v0))
            heat.append(t[i]*(solid*2030+(rw[i]+mw[i])*4180000+(rl[i]+ml[i])*1809000))
            for j,(m,ret,mob,tag,rho) in enumerate(((W,rw[i],mw[i],tw[i],1000),(L,rl[i],ml[i],tl[i],900))):
                orig[j].append(m);end[j].append((ret+mob)*rho)
                cond[j].append(m if mark else 0)
                tagged[j].append((tag+(ret if mark else 0))*rho)
        compare(math.fsum(heat)+plate*1200+sink,55*(1200+math.fsum(capacities))+ambient,1e-6,'enthalpy_J')
        compare(math.fsum(mech)+loss,drive,1e-9,'mechanical_J')
        for j,(rho,cup,tagcup) in enumerate(((1000,cw,tcw),(900,cl,tcl))):
            compare(math.fsum(orig[j]),math.fsum(end[j])+rho*sum(cup),1e-11,'mass_kg')
            compare(math.fsum(cond[j]),math.fsum(tagged[j])+rho*sum(tagcup),1e-11,'label_kg')
            compare(1000*rho*sum(cup),results[cr][('water_g','lipid_g')[j]],1e-11,'cup_g')
        if r==1 and dt==4 and name in {z['id'] for z in cases}:
            need(path.read_bytes()==(root/'Six'/(name+'.bin')).read_bytes(),'terminal != history')
    need(len(builds)==1,'inconsistent builds')
    frames=0
    for case in cases:
        name=case['id']
        history0={x['time_s']:x for x in history if x['id']==name}
        for f in case['frames']:
            frames+=1;z=history0[f['s']];s=f['summary']
            W=L=WT=LT=0.
            for i,row in enumerate(f['grid']):
                T,a,p,wr,wm,lr,lm,wt,lt,_,_=row
                w,l=initial(name,1,i)
                W+=wr+wm;L+=lr+lm;WT+=wt;LT+=lt
                compare(wr,900*w*(1-.24*a),1e-8,'retained_mg')
                compare(lr,900*l*(1-.60*a),1e-8,'retained_mg')
                v=(wr+wm)/1000+(lr+lm)/900
                p2=12000*max(0,v/(.9*w+l)-1+.12*a)
                compare(p,p2,1e-7,'p_Pa')
            # Solve for both well phases from total well mass and its volume (from pressure).
            for side in ['West','East']:
                mass=s['well'+side];ml=12*s['p'+side]/2000
                wg=(mass-.9*ml)/.1
                W+=1000*wg;L+=1000*(mass-wg)
            compare(W/1000+s['water'],z['initial_water_g'],1e-8,'frame_W_g')
            compare(L/1000+s['lipid'],z['initial_lipid_g'],1e-8,'frame_L_g')
            compare(sum(f['grid'][x+12*y+96*z][0] for x in [5,6] for y in [3,4] for z in [3,4])/8,s['centre'],1e-10,'centre_C')
    fixture=rows(root/'fixture.csv');ref={}
    for row in fixture:
        case=row['setting'];x=row['water_m3'];y=row['lipid_m3']
        b=0 if case=='dry' else 2e-6
        compare(x+row['water_cup_m3'],6e-6,1e-18,'fixture_m3')
        compare(y+row['lipid_cup_m3'],b,1e-18,'fixture_m3')
        compare(row['work_error_J'],0,1e-14,'fixture_J')
        if case=='unequal':error=abs(x/6e-6-(y/b)**4)
        else:
            start=6e-6+b
            exact=start/(1+180*2000*5e-10*start/(12e-6)**2*{'sealed':0,'resist':.2}.get(case,1))
            error=abs(x+y-exact)/start
        ref.setdefault(case,[]).append(error)
    for key,errorset in ref.items():
        if key!='sealed':need(all(x>y for x,y in zip(errorset,errorset[1:])),key)
    def get(case):return results[case,1,4]
    for field in ('water_g','lipid_g','tag_water_g','tag_lipid_g','centre_C','alpha','local_lipid_mg'):
        need(get('scaledpair')[field]==get('fast')[field],field)
    need(get('fast')['peak_Pa']*2==get('scaledpair')['peak_Pa'],'scale')
    need(get('locked')['lipid_g']==get('noaccess')['water_g']==get('sealed')['water_g']==0,'null')
    need(get('watersealed')['water_g']==get('oilsealed')['lipid_g']==0,'sealed')
    for r in (1,2,3):
        for field in ('water_g','lipid_g','centre_C','alpha','peak_Pa','local_water_mg','local_lipid_mg'):
            need(results['fast',r,.5][field]==results['tracer',r,.5][field],('passivity',r,field))
    contrasts={}
    for key,oc,wc in [('fast','oilsealed','watersealed'),('linear','linearOilClosed','linearWaterClosed'),('resist','resistOilClosed','resistWaterClosed')]:
        contrasts[key]=dict(water_extra_g=get(oc)['water_g']-get(key)['water_g'],lipid_extra_g=get(wc)['lipid_g']-get(key)['lipid_g'])
    matched=[x for x in history if x['time_s']==x['match_s']]
    need(len(matched)==6 and all(70<=x['centre_C']<70.1 for x in matched),'crossing')
    return dict(maxima=errors,frames=frames,cases=len(data),build=next(iter(builds)),controls=contrasts,
                reference_errors=ref,matched=matched,
                reported_maxima={k:max(z[k] for z in data) for k in data[0] if k.startswith('max_')})
if __name__=='__main__':
    root=Path(sys.argv[1])
    result=verify(root)
    with (root/'verification.json').open('x') as f:json.dump(result,f,sort_keys=True,indent=1,allow_nan=False)
    print('PASS',result['cases'],'jobs',result['frames'],'frames',result['maxima'],result['controls'])
