"""Second calculation from material records and terminal CSV, independent of Java solver."""
from pathlib import Path
import sys,json,csv,math,hashlib,subprocess,shutil,tempfile
sys.path.insert(0,str(Path(__file__).resolve().parent))
from matrix import cases
def need(x,k):
    if not x:raise ValueError(k)
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def csvdata(p):
    with p.open() as f:return list(csv.DictReader(f))
def record(r):
    return {k:float(x) if k not in ('design','id') else x for k,x in r.items()}

def audit(root):
    grid=root/'Grid'
    err={}
    def agree(k,x,y,limit):
        gap=abs(x-y)
        need(gap<=limit,(k,x,y,gap))
        err[k]=max(err.get(k,0),gap)
    results=[]
    maxima={}
    for design,r,dt in cases():
        trace=list(map(record,csvdata(grid/f'{design}-{r}-{dt}.csv')))
        end=trace[-1]
        need(end['time_s']==10800 and end['design']==design,'wrong run')
        for row in trace:
            need(all(math.isfinite(x) for x in row.values() if type(x)==float),'nonfinite')
            J=row['J']
            need(0<J<=1 and row['min_void_current']>=0,'physical domain')
            agree('mechanical_J',row['elastic_J']+row['loss_J'],row['applied_J'],1e-9)
            agree('force_Pa',row['max_force_residual_Pa'],0,1e-8)
            kg=row['dry_g']
            for part in ['water','lipid']:
                q=row['ret_'+part+'_g']+row['mob_'+part+'_g']
                kg+=q
                agree('phase_g',row['initial_'+part+'_g'],q+row['well_'+part+'_g']+row[part+'_g'],1e-8)
            agree('geometry_g',kg,.768*J*row['density_kgm3'],1e-8)
            for k,tol in [('max_mass_error_kg',1e-11),('max_tag_error_kg',1e-11),('max_heat_error_J',1e-6),('max_work_error_J',1e-9)]:
                need(0<=row[k]<tol,k);maxima[k]=max(maxima.get(k,0),row[k])
        match=next((z for z in trace if z['centre_C']>=70),None)
        if match:need(match['time_s']==end['match_s'],'threshold')
        results.append([design,r,dt,*[match[k] if match else '' for k in ('time_s','centre_C','water_g','lipid_g','J')],
                        *[end[k] for k in ('J','area_cm2','centre_C','water_g','lipid_g','peak_Pa','applied_J','loss_J','min_void_current')]])
    with (root/'contrast.csv').open('x',newline='') as f:
        out=csv.writer(f,lineterminator='\n')
        out.writerow('design r dt_s match_s match_C match_water_g match_lipid_g match_J final_J area_cm2 final_C water_g lipid_g peak_Pa work_J loss_J min_void'.split());out.writerows(results)
    need('unavailable compressed volume' in (grid/'rejected.log').read_text(),'missing rejection')
    for r in (1,2,3):
        a,b=[next(v for v in results if v[:3]==[name,r,.5]) for name in ['moving','ramp']]
        need(a[3]<b[3] and a[5]>b[5] and a[6]>b[6],'matched sign')
    frames=json.loads((root/'Main/view.json').read_bytes())['cases']
    for case in frames:
        history={float(v['time_s']):record(v) for v in csvdata(grid/(case['id']+'-1-4.csv'))}
        need(len(case['frames'])==37,'samples')
        for index,frame in enumerate(case['frames']):
            need(index*300==frame['s'],'clock')
            state=frame['summary'];row=history[frame['s']]; J=state['J']
            agree('J_grid',J,row['J'],0)
            u=[];energy=[];heat=[1200*state['plate'],row['exit_J']];total0=1200
            for i,(t,x,p,rw,mw,rl,ml,tw,tl,fw,fl) in enumerate(frame['grid']):
                rich={'cap':i//96==7,'base':i//96==0}.get(case['id'],(i%12+3*(i//12%8)+5*(i//96))%8==0)
                w,l=(.199,.724) if rich else (.7023,.0784)
                vol0=.0009*(w/1000+l/900)
                dry=.0009*(1-w-l)
                actual=(rw+mw)*1e-9+(rl+ml)/900e6
                need(actual+dry/1350<=1e-6*J+1e-19,'volume')
                p0=(actual-vol0*(1-.12*x))*12000/vol0
                u.append((p0,.012/vol0))
                agree('pressure_Pa',max(0,p0-(J-1)*.012/vol0),p,1e-8)
                energy.append(p*p*vol0/24000)
                heat.append(t*(dry*2030+1e-6*((rw+mw)*4180+(rl+ml)*2010)))
                total0+=dry*2030+.0009*(w*4180+l*2010)
            if case['id']!='fixed':
                lo,hi=row['free_strain'],0.
                for _ in range(44):
                    e=(lo+hi)/2
                    force=1e5*(e-row['free_strain'])-math.fsum(max(0,a-b*e) for a,b in u)/len(u)
                    if force>0:hi=e
                    else:lo=e
                agree('bisection_J',J,1+(lo+hi)/2,2e-12)
            for west in ['pWest','pEast']:
                energy.append(state[west]**2*12e-6/4000)
            agree('stored_J',math.fsum(energy)+38.4*(J-1-row['free_strain'])**2,state['elastic_J'],1e-10)
            # The two well temperatures are not in the JSON. At nonempty times their
            # heat must lie between 55 and 90 C. Full balances use the binaries below.
            remain=55*total0+row['air_J']-math.fsum(heat)
            cw=(4180*row['well_water_g']+2010*row['well_lipid_g'])/1000
            need(55*cw-1e-6<=remain<=90*cw+1e-6,'unseen well enthalpy')
    surface=csvdata(root/'surface.csv')
    need(len(surface)==160,'surface')
    for rec in surface:
        a=record(rec)
        agree('surface_kg',sum(a[k] for k in ['internal_water_kg','film_water_kg','film_oil_kg','vap_native_kg','vap_applied_kg','cup_kg','tool_kg']),.0242,1e-12)
        agree('surface_energy_J',a['max_J'],0,1e-7)
    return dict(runs=len(results),frames=sum(len(q['frames']) for q in frames),surface=len(surface),independent=err,reported=maxima)

def forks(root,work):
    cmd=['java','-Xmx192m','-XX:-UsePerfData','-cp',str(root/'Classes'),'ForkVI']
    def trial(args,fail=None):
        p=subprocess.run(cmd+list(map(str,args)),stdout=subprocess.PIPE,stderr=subprocess.PIPE,timeout=90)
        if fail:
            need(p.returncode and fail in p.stderr,p.stderr);return
        need(not p.returncode,p.stderr)
        return json.loads(p.stdout)
    orig=json.loads((root/'Main/view.json').read_bytes())['cases'][0]['frames']
    parent=root/'Parent';original={str(p.relative_to(parent)):sha(p) for p in parent.glob('*/*')}
    need(len(original)==74,'generations')
    answers={}
    def compare(a,b):
        for key in ['carrier.bin','affine.vi']:need(sha(a/key)==sha(b/key),key)
    for sec in (0,5400,8700):
        out=work/str(sec)
        data=trial(['resume',parent/str(sec),0,0,10800,out])
        need(data==orig[sec//300:],'resumed fields')
        compare(out,parent/'10800')
    for pct in (0,10,50,100):
        seq=trial(['fork',parent/'5400',5400,pct,10800,work/('alt'+str(pct))])
        need(seq[0]==orig[18] and (seq==orig[18:])==(pct==100),'identity or intervention')
        answers[pct]=[f['summary']['pWest'] for f in (seq[1],seq[-1])]
    half=trial(['fork',parent/'5400',5400,10,7200,work/'partial'])
    end=trial(['resume',work/'partial',0,0,10800,work/'end'])
    compare(work/'end',work/'alt10')
    need(half[-1]==end[0],'resume point')
    for s,p in ((9000,10),(300,15),(450,0)):
        trial(['fork',parent/str(s//300*300),s,p,10800],b'unsupported intervention')
    trial(['resume',parent/'300',0,0,120],b'invalid endpoint')
    for k in ['carrier.bin','affine.vi']:
        b=work/('bad'+k);shutil.copytree(parent/'300',b)
        f=b/k;f.write_bytes(f.read_bytes()[:-1])
        trial(['resume',b,0,0,600],b'integrity' if k.endswith('vi') else b'digest')
    need(original=={str(p.relative_to(parent)):sha(p) for p in parent.glob('*/*')},'parent changed')
    return dict(pressure95_180=answers,unchanged_parent_files=len(original),refusals=6,restarts=[0,5400,8700],alternate_resume_s=7200)

if __name__=='__main__':
    root=Path(sys.argv[1]).resolve()
    metrics=audit(root)
    with tempfile.TemporaryDirectory(dir=root) as d:metrics['forks']=forks(root,Path(d))
    with (root/'checks.json').open('x') as f:json.dump(metrics,f,sort_keys=True,indent=1)
    print(metrics)
