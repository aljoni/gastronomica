"""Independently reconstruct kitchen stocks, signed traffic and checkpoint identities."""
import csv
import hashlib
import math
from pathlib import Path
import string
import sys
import zlib


OWNERS = ('kitchen','chamber','legacy','main','moved')
BASEDIR = Path(__file__).resolve().parents[1]
FLOW = ('in_kg','in_J','out_kg','out_J','electric_J','heat_J','conversion_J')
WORK = 'work_J'


def check(ok, detail):
    if not ok:
        raise ValueError(detail)


def read(path, start):
    result = {}
    with path.open(encoding='utf-8') as stream:
        reader = csv.DictReader(stream)
        for row in reader:
            check(None not in row and None not in row.values(), 'row shape')
            t = int(row['tick'])
            who = row['owner']
            check((t,who) not in result, 'duplicate observation')
            values = {}
            for key,x in row.items():
                if key in ('owner','climate','state_sha256') or not x:
                    values[key] = x
                else:
                    values[key] = float(x)
                    check(math.isfinite(values[key]),'nonfinite observation')
            if who != 'chamber':
                digest = row['state_sha256']
                check(len(digest)==64 and all(c in string.hexdigits for c in digest),'missing digest')
            result[t,who] = values
    check(list(result)==[(s,w) for s in range(start,1501,20) for w in OWNERS],'sample inventory')
    return result


def cross(normal,door,traces):
    loaded={'closed':normal,'opened':door}
    expected={(arm,t) for arm,records in loaded.items() for t,w in records if w=='main'}
    pairs=(('temperature_C','tin_C'),('stored_kg','mass_kg'),('stored_J','storage_J'),
           ('in_J','in_J'),('out_J','out_J'),('heat_J','heat_J'),('work_J','work_J'),
           ('broken','broken'),('detached','detached'),('shape_J','shape_J'),
           ('axis_m','axis_m'),('rim_m','rim_m'))
    # Different summation orders in independently accumulated geometry.
    limits={'depth_m':1e-15,'gas_m3':1e-18,'gap_m3':1e-18,'contact_m2':1e-15,
            'interface_J':1e-15,'max_move_m':1e-15}
    with traces.open(encoding='utf-8') as stream:
        for r in csv.DictReader(stream):
            arm=r['arm']
            t=int(r['s'])
            if arm not in loaded or (t,'main') not in loaded[arm]:
                continue
            point=loaded[arm][t,'main']
            check((arm,t) in expected,'duplicate direct sample')
            expected.remove((arm,t))
            for x,y in pairs:
                check(point[x]==float(r[y]),('standalone field',arm,t,y,point[x],r[y]))
            for field,bound in limits.items():
                check(abs(point[field]-float(r[field]))<bound,('standalone mismatch',arm,t,field))
    check(not expected,'incomplete direct comparison')


def audit(directory, traces=None):
    dest = directory/'audit.txt'
    if dest.exists():
        raise FileExistsError(dest)
    normal = read(directory/'direct.csv',0)
    later = read(directory/'replay.csv',480)
    door = read(directory/'opened.csv',480)
    check(later=={k:v for k,v in normal.items() if k[0]>=480},'interrupted continuation')
    for who in OWNERS:
        if who not in ('kitchen','chamber'):
            check(door[480,who]==normal[480,who],'change at branch')
    check(door[1500,'main']['state_sha256']!=normal[1500,'main']['state_sha256'],'no branch effect')
    for filename,t,records in [('mid',480,normal),('rest',700,normal),('end',1500,normal),
                               ('shut',500,door),('opened',1500,door)]:
        buf = (directory/(filename+'.gki')).read_bytes()
        check(buf[:4]==b'GKI2' and int.from_bytes(buf[-4:],'big')==zlib.crc32(buf[:-4]),'GKI2 CRC')
        check(hashlib.sha256(buf).hexdigest()==records[t,'kitchen']['state_sha256'],'checkpoint identity')
    # The third vessel uses the exact previous mechanical law and pressure model.
    with (BASEDIR/'iv/reference/summary.csv').open(encoding='utf-8') as stream:
        refs={r['arm']:r for r in csv.DictReader(stream)}
    for label,records in [('closed',normal),('opened',door)]:
        for t,k,x,y in [(600,'depth_m',1e3,'depth_600_mm'),(1200,'depth_m',1e3,'bake_mm'),
                        (1500,'depth_m',1e3,'rest_mm'),(1200,'stored_kg',1e3,'bake_g'),
                        (1500,'interface_J',1,'interface_J')]:
            check(format(records[t,'legacy'][k]*x,'.12g')==refs[label][y], 'Phase IV sample '+label+' '+y)

    maxima={}
    def close(metric,x,y,limit):
        e=abs(x-y)
        check(e<limit,(metric,e))
        maxima[metric]=max(e,maxima.get(metric,0))

    for records,first in ((normal,0),(door,480)):
        last={}
        for t in range(first,1501,20):
            world=records[t,'kitchen']
            check(records[t,'chamber']['climate']==('open' if records is door and t==480 else 'closed'),'door')
            check(records[t,'chamber']['seconds']==t+1810,'chamber clock')
            expected=4+sum(t>=time for time in [660,820,960,1200,1200])
            if records is door:
                expected+=1+(t>=500)
            check(world['seconds']==t and world['operations']==expected and
                  world['operations']+world['pending']==(11 if records is door else 9),'clock or event count')
            for who in OWNERS[2:]:
                a=records[t,who]
                check(a['seconds']==t,'body clock')
                rest=(660<=t<820 or t>=960) if who=='moved' else t>=1200
                check(a['climate']==('room' if rest else 'oven'),'placement')
                check(a['depth_m']>0 and a['gas_m3']>0,'geometry')
                close('work_J',a[WORK],101325*(a['gas_m3']-normal[0,who]['gas_m3']),1e-9)
                n=a['rings']
                check(n==(1 if who=='legacy' else 4),'ring count')
                check(0 <= a['gap_m3'] <= a['gas_m3']+1e-16,'aperture inventory')
                check(a['gap_m3']==0 or a['broken']>0,'gap without fracture')
                for k in ('broken','detached','interface_J'):
                    check(a[k]>=last.get((who,k),0),'reversed damage')
                    last[who,k]=a[k]
                check(0<=a['broken']<=4*n and 0<=a['detached']<=4*n,'damage count')
                check(0<=a['max_move_m']<.032 and 0<=a['contact_m2']<=2*math.pi*.032*.03+1e-15,
                      'radius or contact')
                check(a['axis_m']>0 and a['rim_m']>0 and a['shape_J']>=0,'shape')
                close('shape_storage_J',a['shape_J']+a['ring_storage_J'],a['stored_J'],1e-9)
            check((records[t,'main']['state_sha256']==records[t,'moved']['state_sha256'])==(t<=660),
                  'incorrect separation of two initially identical histories')
            def total(key):
                return math.fsum(records[t,who][key] for who in OWNERS[1:])
            def change(key):
                return total(key)-math.fsum(normal[0,who][key] for who in OWNERS[1:])
            for unit,limit in (('kg',1e-11),('J',1e-6)):
                stored = 'stored_'+unit
                close('stocks_'+unit,total(stored),world[stored],limit)
                incoming='in_'+unit
                close('admission_'+unit,normal[0,'kitchen'][stored]+change(incoming),world[incoming],limit)
            for key in FLOW[2:]:
                value=change(key)-(change(WORK) if key=='heat_J' else 0)
                close(key,value,world[key],1e-11 if key.endswith('kg') else 1e-6)
            close('mass_kg',world['in_kg']-world['out_kg'],world['stored_kg'],1e-9)
            close('energy_J',world['in_J']+world['electric_J']+world['heat_J']+world['conversion_J']-world['out_J'],
                  world['stored_J'],1e-4)
    lines=['PASS  Independent spatial kitchen accounting and continuation',
           'Two separate GKI2 restart points and a door branch. Five checkpoint CRCs and SHA-256 values.',
           'Main and moved owners share initial bytes and remain identical until exposure paths diverge.',
           'Three occupied vessels. 76 control and 52 intervention times. All 52 restart times matched.',
           'Ten Phase IV legacy endpoint and intermediate measurements matched at published precision.',
           'An imposed climate supplies external heat and gas. No two-way oven loading.',
           'These checks do not validate expansion, adhesion, fracture or collapse.',
           'Maximum absolute discrepancies']
    if traces is not None:
        cross(normal,door,traces)
        lines.insert(-1,'Standalone Phase V comparison passed at all 128 shared control and door observations.')
    lines.extend(f'{k} {v:.6e}' for k,v in sorted(maxima.items()))
    lines.append('Control restart observations from the numerical histories')
    for tick in (480,700):
        for owner in ('main','moved'):
            row=normal[tick,owner]
            lines.append(f"{tick} s {owner} {row['climate']}  "
                         f"max radial displacement {row['max_move_m']*1e3:.6g} mm  "
                         f"slits {row['gap_m3']*1e6:.6g} mL  "
                         f"damaged {int(row['broken'])}  detached {int(row['detached'])}  "
                         f"shape {row['shape_J']:.6g} J")
    dest.write_bytes(('\n'.join(lines)+'\n').encode('ascii'))
    print(lines[0])


if __name__=='__main__':
    if len(sys.argv) not in (2,3):
        raise SystemExit('restart_check.py STUDY [STANDALONE_TRACES.csv]')
    audit(*map(Path,sys.argv[1:]))
