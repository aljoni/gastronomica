"""Audit sampled GKI2 states independently of Core's balance and restore methods."""
import collections
import csv
import hashlib
import math
from pathlib import Path
import re
import sys
import zlib


ROOT = Path(__file__).resolve().parents[1]
NEW = ('main', 'moved')
BODIES = ('column', *NEW, 'rings')
OWNERS = ('kitchen', 'oven', *BODIES)
TAGS = dict(zip(OWNERS, ('GKI2', 'oven', 'GCS1', 'GRA2', 'GRA2', 'GRA1')))
AREA = math.pi*.032**2
PEAK = {}


def check(ok, context):
    if not ok:
        raise ValueError(context)


def match(label, x, y, limit):
    e = abs(x-y)
    check(e < limit, (label, x, y, e, limit))
    PEAK[label] = max(e, PEAK.get(label, 0))


def records(path, series, kind, owners):
    table = {}
    for prefix, times in series:
        with (path/(prefix+'-'+kind+'.csv')).open(encoding='utf-8') as stream:
            reader = csv.DictReader(stream)
            for row in reader:
                check(None not in row and None not in row.values(), 'row width')
                key = (int(row['s']), row['owner'])
                check(key[0] in times and key[1] in owners, (kind, key))
                for k, v in row.items():
                    if v and k not in ('owner','tag','exposure','sha256'):
                        row[k] = float(v)
                        check(math.isfinite(row[k]), 'nonfinite '+k)
                if kind in ('faces','ports'):
                    table.setdefault(key, []).append(row)
                else:
                    check(key not in table, 'duplicate '+kind)
                    table[key] = row
    if kind not in ('faces','ports'):
        check(list(table)==[(t,who) for _,times in series for t in times for who in owners], kind+' order')
    return table


def graph(v, faces, ports, m, initial, mass, law):
    check(len(faces)==m['broken'], 'failed planes')
    labels = {}
    graph = {}
    # Four initial, equal-width rings. Four axial reference bands per ring.
    volume = [initial['gas_m3']*(1-.035)/.035*(2*i+1)/16/4 for i in range(4)]
    strain = [[0.0]*4 for _ in range(4)]
    gravity = jump = 0.0
    edge_map = {}
    keys = set()
    for f in faces:
        i,j = f['ring'],f['cell']
        check(i.is_integer() and j.is_integer() and 0<=i<4 and 0<=j<16 and (i,j) not in keys, 'site')
        keys.add((i,j))
        gap = f['upper_m']-f['lower_m']
        check(gap>=0 and f['lower_m']>=0 and f['area_m2']>0, 'aperture')
        check(f['gas_m3']>0 and f['air_kg']>0 and f['vapor_kg']>=0, 'face gas inventory')
        check(gap*f['area_m2']<=f['gas_m3']+1e-16, 'face exceeds gas')
        pv = f['pressure_Pa']*f['gas_m3']
        nrt = (287.05*f['air_kg']+461.5*f['vapor_kg'])*(273.15+f['temp_C'])
        match('pv_relative',pv/nrt,1,1e-10)
        i,j = int(i),int(j)
        dv = gap*f['area_m2']
        gravity += law['gravity_m_s2']*mass/AREA*(16-j-.5)/16*dv
        strain[i][j//4]=dv/volume[i]
        if gap>0:
            labels[16*i+j] = f
            graph[16*i+j] = set()
        else:
            check(f['group']==-1, 'closed face')
    for idx,left in labels.items():
        i = int(left['ring'])
        if law['vent']:
            for other,code in ((i-1,-1),(i+1,-2)):
                if other<0:
                    continue
                top = .030 if other==4 else v[f'h{other}_m']
                width = left['upper_m']-max(left['lower_m'],top)-law['seal_m']
                if width>0:
                    edge_map[idx,code] = min(width,law['throat_m'])
        for neighbor,right in labels.items():
            if right['ring']!=left['ring']+1:
                continue
            height = min(left['upper_m'],right['upper_m'])-max(left['lower_m'],right['lower_m'])
            if height>law['seal_m'] and law['throat_m']>0:
                graph[idx].add(neighbor)
                graph[neighbor].add(idx)
                edge_map[idx,neighbor] = min(height-law['seal_m'],law['throat_m'])
                jump=max(jump,abs(left['pressure_Pa']-right['pressure_Pa']))
    seen=set()
    components=0
    for idx in sorted(labels):
        if idx in seen:
            continue
        components+=1
        todo = [idx]
        while todo:
            at = todo.pop()
            if at not in seen:
                check(labels[at]['group']==idx, 'component membership')
                seen.add(at)
                todo.extend(graph[at])
    edges = sum(target>=0 for _,target in edge_map)
    check(len(edge_map)==len(ports), 'port count')
    for port in ports:
        ref = edge_map.pop((port['left'],port['right']))
        match('aperture_m',ref,port['aperture_m'],1e-15)
    check(components==v['components'] and edges==v['edges']==v['opened']-v['closed'], 'graph or counters')
    check(jump==v['max_jump_Pa'] and m['peak_Pa']<=v['peak_Pa'], 'graph or pressure history')
    lateral = math.fsum(law['lateral_Pa']/(1/volume[i]+1/volume[i-1])*(strain[i][j]-strain[i-1][j])**2
                        for i in range(1,4) for j in range(4))
    match('coupling_J',v['coupling_J'],lateral,1e-12)
    match('face_J',v['face_J'],lateral+math.fsum(q['energy_J'] for q in faces),1e-12)
    match('gravity_J',v['gravity_J'],gravity,1e-12)
    match('slit_m3',math.fsum((f['upper_m']-f['lower_m'])*f['area_m2'] for f in faces),m['gap_m3'],1e-16)
    return keys


def world(a, t, opened):
    w = a[t,'kitchen']
    o = a[t,'oven']
    check(o['exposure']==('open' if opened and t==480 else 'closed'), 'door')
    check(w['seconds']==t and o['seconds']==t+1810, 'oven clock')
    used = 5+sum(t>=k for k in (660,820,960,1200,1200,1200))
    if opened:
        used+=1+(t>=500)
    check(w['events']==used and w['events']+w['pending']==(13 if opened else 11), 'agenda')
    for name in OWNERS:
        r = a[t,name]
        check(r['tag']==TAGS[name], 'version')
        if name!='oven':
            check(re.fullmatch('[0-9a-f]{64}',r['sha256']), 'digest')
    def total(s, k):
        return math.fsum(a[s,who][k] for who in OWNERS[1:])
    def change(k):
        return total(t,k)-total(0,k)
    for suffix,limit in (('kg',1e-11), ('J',1e-6)):
        for term in ('stored_', 'in_', 'out_'):
            field = term+suffix
            expected = total(t,field) if term=='stored_' else change(field)
            if term=='in_':
                expected+=total(0,'stored_'+suffix)
            match(field,w[field],expected,limit)
    for key in ('electric_J','conversion_J','heat_J'):
        match(key,w[key],change(key)-(change('work_J') if key=='heat_J' else 0),1e-6)
    match('kitchen_mass_kg',w['stored_kg'],w['in_kg']-w['out_kg'],1e-9)
    match('kitchen_energy_J',w['stored_J'],w['in_J']+w['electric_J']+w['conversion_J']+
          w['heat_J']-w['out_J'],1e-4)


def body(a,b,c,f,p,who,t,law):
    key = (t,who)
    r,m = a[key],b[key]
    zero = b[0,who]
    rack = (660<=t<820 or t>=960) if who=='moved' else t>=1200
    check(r['seconds']==t and r['exposure']==('room' if rack else 'oven'), 'body clock or room')
    check(m['depth_m']>0 and 0<=m['gap_m3']<=m['gas_m3']+1e-16 and m['peak_Pa']>0, 'body domain')
    check(0<=m['contact_m2']<=2*math.pi*.032*.03+1e-15, 'wall contact')
    match('dry_kg',m['dry_kg'],zero['dry_kg'],1e-15)
    match('composition_kg',r['stored_kg'],math.fsum(m[k+'_kg'] for k in ('dry','air','liquid','vapor')),1e-13)
    for sign in ('in','out'):
        match('species_kg',r[sign+'_kg'],m[sign+'_air_kg']+m[sign+'_vapor_kg'],1e-15)
    match('air_kg',m['air_kg'],zero['air_kg']+m['in_air_kg']-m['out_air_kg'],1e-12)
    match('water_kg',m['liquid_kg']+m['vapor_kg'],zero['liquid_kg']+zero['vapor_kg']+
          m['in_vapor_kg']-m['out_vapor_kg'],1e-12)
    match('liquid_kg',m['liquid_kg'],zero['liquid_kg']+m['condensed_kg']-m['evap_kg'],1e-12)
    dv = m['gas_m3']-zero['gas_m3']
    match('geometry_m3',(m['depth_m']-zero['depth_m'])*AREA,dv+(m['liquid_kg']-zero['liquid_kg'])/997,1e-16)
    match('work_J',r['work_J'],101325*dv,1e-9)
    match('balance_J',r['stored_J'],a[0,who]['stored_J']+r['in_J']-r['out_J']+r['heat_J']-101325*dv,1e-5)
    energy = m['material_J']+21*m['tin_C']+m['interface_J']+m['shape_J']
    counters = ('broken','detached','interface_J','evap_kg','condensed_kg',
                'in_air_kg','in_vapor_kg','out_air_kg','out_vapor_kg')
    check(all(m[k]>=b[max(t-20,0),who][k]>=0 for k in counters), 'damage or cumulative transfer')
    if who in NEW:
        v = c[key]
        energy += v['face_J']+v['gravity_J']
        current = graph(v,f.get(key,()),p.get(key,()),m,zero,a[0,who]['stored_kg'],law)
        old = {(q['ring'],q['cell']) for q in f.get((t-20,who),())}
        check(old<=current, 'lost failed material label')
        monotone = ('opened','closed','moved_air_kg','moved_vapor_kg','moved_J','peak_Pa')
        check(all(v[k]>=c[max(t-20,0),who][k]>=0 for k in monotone), 'communication history')
    match('storage_J',r['stored_J'],energy,1e-8)


def legacy(arm, a, b):
    for who,phase,depth in [('column','iv','depth_600_mm'), ('rings','v','at600_mm')]:
        with (ROOT/phase/'reference/summary.csv').open(encoding='utf-8') as stream:
            record = next(r for r in csv.DictReader(stream) if r['arm']==arm)
        for field,x in [(depth,b[600,who]['depth_m']),('bake_mm',b[1200,who]['depth_m']),
                        ('rest_mm',b[1500,who]['depth_m']),('bake_g',a[1200,who]['stored_kg'])]:
            check(format(x*1000,'.12g')==record[field], (arm,who,field))


def standalone(data, path):
    expected = {(arm,t) for arm,first in [('closed',0),('opened',480)] for t in range(first,1501,20)}
    with path.open(encoding='utf-8') as stream:
        for row in csv.DictReader(stream):
            arm,t = row['arm'],int(row['s'])
            if arm not in data or t%20 or (arm=='opened' and t<480):
                continue
            check((arm,t) in expected, 'duplicate comparison')
            expected.remove((arm,t))
            a,b,c,f,p = data[arm]
            key = (t,'main')
            for field,source in [('stored_kg','mass_kg'), ('stored_J','storage_J'),
                                 ('in_J','in_J'), ('out_J','out_J'), ('heat_J','heat_J'), ('work_J','work_J')]:
                check(a[key][field]==float(row[source]), (arm,t,field))
            for field in ('tin_C','broken','detached','shape_J','peak_Pa','evap_kg','condensed_kg',
                          'in_air_kg','in_vapor_kg','out_air_kg','out_vapor_kg'):
                check(b[key][field]==float(row[field]),(arm,t,field))
            for field,source in [('opened','links_opened'), ('closed','links_closed'),
                                 ('peak_Pa','history_peak_Pa'),('h0_m','axis_m'),('h3_m','rim_m')]:
                check(c[key][field]==float(row[source]),(arm,t,source))
            for field in ('edges','components','moved_air_kg','moved_vapor_kg','moved_J',
                          'max_jump_Pa','face_J','gravity_J','coupling_J'):
                check(c[key][field]==float(row[field]),(arm,t,field))
            for field,limit in [('liquid_kg',1e-15),('vapor_kg',1e-15),('air_kg',1e-15),
                                ('gas_m3',1e-18),('gap_m3',1e-18),('contact_m2',1e-15),
                                ('depth_m',1e-15),('interface_J',1e-15),('support',1e-14)]:
                match('standalone_'+field,b[key][field],float(row[field]),limit)
    check(not expected, 'missing standalone comparisons')


def audit(dest,traces=None):
    check((dest/'continuation.txt').is_file(), 'resume process required')
    with (dest/'law.csv').open(encoding='utf-8') as stream:
        [raw] = csv.DictReader(stream)
        law = {k:float(v) for k,v in raw.items()}
    check(law['faces']==1 and law['throat_m']>0, 'connected face case required')
    data = {}
    lines = ['Kitchen continuation checks for two connected preparations and two earlier models.']
    for arm in ('closed','opened'):
        series = [('prior',range(0,480,20)), (arm,range(480,1501,20))]
        a,b,c,f,p = data[arm] = (records(dest,series,'accounts',OWNERS), records(dest,series,'bodies',BODIES),
                                records(dest,series,'channels',NEW), records(dest,series,'faces',NEW),
                                records(dest,series,'ports',NEW))
        for t in range(0,1501,20):
            world(a,t,arm=='opened' and t>=480)
            for who in BODIES:
                body(a,b,c,f,p,who,t,law)
            check((a[t,'main']['sha256']==a[t,'moved']['sha256'])==(t<=660), 'owner independence')
        legacy(arm,a,b)
        lines.append(f"{arm} at 1500 s. Main preparation, {c[1500,'main']['opened']:.0f} link openings, "
                     f"{c[1500,'main']['closed']:.0f} closures, {c[1500,'main']['moved_vapor_kg']:.8g} kg cumulative vapour traffic.")
    for who in BODIES:
        check(data['closed'][0][480,who]==data['opened'][0][480,who], 'branch changed body')
    check(data['closed'][0][1500,'main']['sha256']!=data['opened'][0][1500,'main']['sha256'], 'no branch effect')
    for name,arm,t in [('mid','closed',480),('pulse','opened',480),('rest','closed',700),
                       ('closed','closed',1500),('opened','opened',1500)]:
        raw = (dest/(name+'.gki')).read_bytes()
        check(raw[:4]==b'GKI2' and zlib.crc32(raw[:-4])==int.from_bytes(raw[-4:],'big'), 'kitchen CRC')
        check(hashlib.sha256(raw).hexdigest()==data[arm][0][t,'kitchen']['sha256'], name+' identity')
    lines.append('Five GKI2 identities and CRCs, 128 sampled times and 16 earlier numerical values checked.')
    if traces is not None:
        standalone(data,traces)
        lines.append('Standalone comparisons passed at 76 control and 52 intervention times.')
    lines.extend(['One-way prescribed forcing. No independent physical validation.',
                  'Maximum absolute discrepancies']+[f'{k} {v:.7e}' for k,v in sorted(PEAK.items())])
    with (dest/'audit.txt').open('xb') as output:
        output.write(('\n'.join(lines)+'\n').encode('ascii'))
    print('Matched kitchen checks, including spatial inventories and damage.')


if __name__=='__main__':
    if len(sys.argv) not in (2,3):
        raise SystemExit('restart_check.py STUDY [STANDALONE_TRACES.csv]')
    audit(*map(Path,sys.argv[1:]))
