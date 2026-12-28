"""Independent reconstruction of the strip, joint conductances and short-step ledgers."""
import csv
from collections import defaultdict
import math
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent


def require(cond, label):
    if not cond:
        raise ValueError(label)


def near(a,b,tol=1e-10):
    require(math.isclose(a,b,abs_tol=tol,rel_tol=2e-11),(a,b))


def load(path):
    with path.open(encoding='utf8',newline='') as stream:
        for r in csv.DictReader(stream):
            for k,v in r.items():
                if k not in ('case','law','regime','region'):
                    r[k]=float(v) if v else None
                    require(r[k] is None or math.isfinite(r[k]),(k,v))
            yield r


def split(row):
    # Explicit polynomial in position relative to the edge of the central flat region.
    r=row['length_mm']/2000
    p=row['load_Pa']/row['bending_Nm']
    k=row['natural_inv_m']
    a=r*(1-row['flat'])
    form=row['regime']
    if form in ('HELD','FLAT'):
        near(a,0)
        return (lambda u: 0.)
    if form=='EDGES':
        near(a,min(r,math.sqrt(2*k/p)))
        return lambda u: k*(a*u)**2/2 - p*(a*u)**2*(6*a*a-4*a*a*u+(a*u)**2)/24
    if form=='SHOULDERS':
        near(a,2*math.sqrt(-k/p))
        return lambda u:p*a**4*u**3*(1-u)/24
    near(a,r)
    if form=='THREE_LINES':
        return lambda u:r*r*u*u*(1-u)*(-k/4+p*r*r*(u/24-1/16))
    if form=='ARCH':
        return lambda u:r*r*(1-u*u)*(-k/2+p*r*r*(u*u-5)/24)
    raise ValueError(form)


def check_paths(row,law):
    q=row['flat']
    y=split(row)
    # Integrate areas rather than relying on the Java projected conductance totals.
    u=[y((j+.5)/512) for j in range(512)]
    area=row['area_cm2']/10000
    solid=law['closed_share']*q
    wet=law['wet_share']
    clearance=law['clearance_um']/1e6
    near((1-q)*math.fsum(u)*1e6/512,row['mean_um'],1e-8)
    near(solid*area*law['solid_H'],law['s_WK'])
    for share,jump,conductivity,kw,vol in (
       (wet,0.,law['liquid_k'],'l_WK','liquid_uL'),
       (1-wet,law['jump_um']/1e6,law['gas_k'],'g_WK','gas_uL')):
        r=1/law['series_H']+(clearance+jump)/conductivity
        avg=math.fsum(1/(r+h/conductivity) for h in u)/512
        near(share*area*((q-solid)/r+(1-q)*avg),law[kw])
        near(share*area*1e9*((1-solid)*clearance+row['mean_um']/1e6),law[vol],1e-8)
    near((law['s_WK']+law['g_WK']+law['l_WK'])/area,law['H'])
    near(1/law['H'],law['R'])
    if law['law'] in ('air','rough','wet','direct'):
        near(row[law['law']+'_H'],law['H'])


def audit(out):
    rows={}
    series=defaultdict(list)
    outside=0
    for row in load(out/'trace.csv'):
        key=(row['case'],row['s'])
        require(key not in rows,key)
        rows[key]=row
        points=series[key[0]]
        require(row['s']==len(points)*(120 if row['pan_C']==53 else 10),key)
        points.append(row)
        near(row['mean_um']/1e6*row['area_cm2']/1e4*1e9 +
             (1-.1*row['flat'])*20e-6*row['area_cm2']/1e4*1e9,row['wet_required_uL'],1e-8)
        near(row['binary_H'],row['flat']*250)
        near(row['average_gap_H'],1/(.004+row['mean_um']/26000))
        require(row['binary_H']-1e-9<=row['air_H']<=250+1e-9,key)
        require(row['average_gap_H']-1e-9<=row['air_H'],key)
        require(row['rough_H']-1e-9<=row['air_H'],key)
        require(row['rough_H']-1e-9<=row['wet_H']<=250+1e-9,key)
        require(0<=row['above50']<=row['above2']<=1+1e-10,key)
        require(-1e-10<=row['mean_um']<=row['peak_um']+1e-8,key)
        for name in ('air','rough','wet'):
            near(1/row[name+'_R'],row[name+'_H'])
        for name in ('air','binary'):
            near(row['area_cm2']*row[name+'_H']/10000,row[name+'_WK'])
        near(row['load_Pa'],98.0665*row['mass_g']/row['area_cm2'])
        require(row['outside']==int(row['max_mismatch']>.1 or row['max_slope']>.2 or row['h_over_L']>.1),key)
        outside+=int(row['outside'])
        near(0,row['source_error_J'],1e-6)
        near(0,row['source_error_kg'],1e-12)
    require(len(rows)==1032 and len(series)==12,'trace counts')
    # Confirm all overlapping fields at all endpoints against the previous compact reference.
    parent={r['case']:r for r in load(HERE.parent/'contraction/reference/summary.csv')}
    summary=list(load(out/'summary.csv'))
    require(len(summary)==len(series)==len({r['case'] for r in summary}),'endpoints')
    for end in summary:
        case=end['case']
        require(series[case][-1]==end,case)
        old=parent[case]
        for k in old.keys() & end.keys():require(old[k]==end[k],(case,k,old[k],end[k]))
        require(old['contact_fraction']==end['flat'],case)
        require(old['modulus_Pa']==end['stiffness_Pa'],case)
        near(old['peak_mm']*1000,end['peak_um'])
    profiles=0
    for r in load(out/'profile.csv'):
        key=(r['case'],r['s'])
        s=rows[key]
        u=r['half_index']/64
        near(u*s['length_mm']*.5,r['x_mm'])
        t=max(0,(u-s['flat'])/(1-s['flat'])) if s['flat']<1 else 0
        v=split(s)(t)
        near(v*1e6,r['lift_um'],1e-7)
        near(1/(.004+v/.026),r['air_H'],1e-8)
        f=.1 if 0<s['flat'] and u<=s['flat'] else 0
        for k,a in [(.026,'rough_H'),(.6,'wet_H')]:
            near(250*f+(1-f)/(.004+(v+20e-6)/k),r[a],1e-8)
        profiles+=1
    require(profiles==37505,'profile count')
    laws=defaultdict(dict)
    for law in load(out/'paths.csv'):
        key=(law['case'],law['s'])
        require(law['outside']==rows[key]['outside'],key)
        check_paths(rows[key],law)
        laws[key][law['law']]=law['H']
    require(len(laws)==48,'probe count')
    for key,vals in laws.items():
        require(len(vals)==13,key)
        near(vals['equal'],vals['air'])
        near(vals['half'],.5*(vals['wet']+vals['rough']))
        require(vals['more']<=vals['rough']<=vals['less'],key)
        require(vals['jump']<=vals['rough'],key)
        require(vals['waterB']>=vals['waterA']-1e-9,key)
    pulses=defaultdict(dict)
    heat=mass=0
    for r in load(out/'pulse.csv'):
        name,t,law=(r['case'],r['s'],r['law'])
        s=rows[name,t]
        require(not s['outside'],name)
        near(r['H'],250 if law=='parent' else s[law+'_H'])
        e=r['base_J']+r['other_J']+r['conversion_J']-r['vapor_J']-r['stored_change_J']
        m=r['loss_g']-r['evap_net_g']
        near(m/1000,r['error_kg'],1e-14)
        near(0,m/1000,1e-12)
        near(r['water_drop_g'],r['loss_g'],1e-11)
        near(e,r['error_J'],1e-8)
        near(e,0,1e-6)
        heat=max(heat,abs(e));mass=max(mass,abs(m/1000))
        pulses[(name,t,law)][r['steps']]=r
    require(len(pulses)==72 and all(set(v)=={1,2,4,8} for v in pulses.values()),'pulse count')
    wedge=list(load(out/'wedge.csv'))
    require(len(wedge)==9,'wedge count')
    for r in wedge:near(r['analytic_H'],26*math.log1p(250/26))
    require(abs(wedge[-1]['integrated_H']-wedge[-1]['analytic_H'])<1e-4,'wedge convergence')
    grid=defaultdict(dict)
    for r in load(out/'grid.csv'):
        key=(r['case'],r['s'])
        grid[key][r['n']]=r
        if r['n']==512:
            for k in ('mean_um','air_H','wet_H','rough_H','above2','above50'):near(r[k],rows[key][k])
    require(set(grid)==set(laws) and all(set(v)=={8,32,128,512,2048} for v in grid.values()),'mesh count')
    with (out/'refinement.csv').open('x',encoding='utf8',newline='') as f:
        w=csv.writer(f,lineterminator='\n')
        w.writerow(['factor','comparison','field','max_abs_delta','case','s','outside','max_abs_delta_on_shared_screen'])
        def differences(factor,label,fields,pairs):
            for field in fields:
                d=[(abs(a[field]-b[field]),i,t,max(rows[i,t]['outside'],rows[b['case'],t]['outside']))
                   for i,t,a,b in pairs]
                err,key,s,screen=max(d)
                w.writerow([factor,label,field,err,key,s,int(screen),max((a for a,_,_,v in d if not v),default='')])
        for n in (8,32,128,512):
            differences('arm',str(n)+'-2048',['mean_um','air_H','rough_H','wet_H','above2','above50'],
                        [(k,t,v[n],v[2048]) for (k,t),v in grid.items()])
        for n in (1,2,4):
            for law in ('parent','binary','air','rough','wet','direct'):
                differences('pulse',law+'-'+str(n)+'-8',['base_J','low_C','mean_C'],
                            [(k,t,v[n],v[8]) for (k,t,l),v in pulses.items() if l==law])
        names=['thin_53_free_'+a for a in ('20_1','20_2','40_2','80_1','80_2')]
        for name in names:
            differences('transport',name+'-40_1',['flat','peak_um','air_H','rough_H','wet_H','binary_H','air_WK'],
                        [(name,r['s'],r,rows['thin_53_free',r['s']]) for r in series[name]])
    with (out/'audit.txt').open('x',encoding='utf8',newline='\n') as f:
        print('Inherited contraction endpoints matched',len(summary),file=f)
        print('Recorded snapshots',len(rows),'outside provisional screen',outside,file=f)
        print('Recomputed half-profile points',profiles,file=f)
        print('Interface law probes',len(laws)*13,'grid probes',len(grid)*5,file=f)
        print('One-second probes',len(pulses)*4,file=f)
        print('Maximum absolute heat residual J',format(heat,'.6g'),file=f)
        print('Maximum absolute mass residual kg',format(mass,'.6g'),file=f)
        print('PASS computational audit. No independent physical validation.',file=f)


if __name__=='__main__':
    audit(Path(sys.argv[1]))
