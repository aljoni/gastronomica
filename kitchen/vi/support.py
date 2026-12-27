"""Pressure traction audit. Positive direction up. Does not alter the solver."""
from pathlib import Path
import csv, math, sys
from itertools import groupby
G=9.80665
ATM=101325
def require(x):
    if not x:
        raise ValueError('Load check failed')

def area(c):
    return math.pi*(c['outer_m']**2-c['inner_m']**2)
def weight(c):
    return G*(c['dry_kg']+c['liquid_kg'])
def open_gap(c):
    return c['gap_high_m']>c['gap_low_m']
def slabs(ring):
    """Axial material runs with gas tractions on their end faces."""
    start=w=lower=0.
    for c in ring:
        if open_gap(c):
            thrust=(c['pressure_Pa']-ATM)*area(c)
            yield (start,c['gap_low_m'],w+weight(c)/2,lower,thrust)
            w=-weight(c)/2
            lower=thrust
            start=c['gap_high_m']
        w+=weight(c)
    yield (start,c['high_m'],w,lower,0.)

def analyse(rings):
    # Limiting geometry hypothesis. Weld every positive-length material overlap.
    nodes=[list(slabs(r)) for r in rings]
    parts={(i,j):{(i,j)} for i,row in enumerate(nodes) for j in range(len(row))}
    cuts=[0.]*len(rings)
    for i in range(len(rings)-1):
        for j,(a,b,*_) in enumerate(nodes[i]):
            for k,(c,d,*_) in enumerate(nodes[i+1]):
                if min(b,d)<=max(a,c): continue
                both=parts[i,j]|parts[i+1,k]
                for p in both: parts[p]=both
                if (j==0)!=(k==0):
                    cuts[i]+=2*math.pi*rings[i][0]['outer_m']*(min(b,d)-max(a,c))
    groups=sorted(set(tuple(sorted(a)) for a in parts.values()))
    pieces=[]
    for ids in groups:
        w,up,down=(sum(nodes[i][j][c] for i,j in ids) for c in (2,3,4))
        pieces.append((ids,any(j==0 for i,j in ids),w,up,down,up-down-w))
    require(abs(sum(x[-1] for x in pieces)+sum(weight(c) for r in rings for c in r))<1e-10)
    return pieces,cuts

def records(path):
    with path.open(encoding='utf8',newline='') as f:
        for row in csv.DictReader(f):
            yield {k:float(v) if k!='arm' else v for k,v in row.items()}
def write(root,name,header,rows):
    with (root/(name+'.csv')).open('x',encoding='utf8',newline='') as f:
        w=csv.writer(f,lineterminator='\n')
        w.writerow(header.split())
        for row in rows:
            w.writerow([format(v,'.12g') if isinstance(v,float) else v for v in row])

def main(root):
    loads={(r['arm'],r['ring'],r['cell']):r for r in records(root/'face-loads.csv')}
    free=[]; faces=[]; cuts=[]; terms=[]; results=[]
    for (arm,t),rows in groupby(records(root/'fields.csv'),lambda r:(r['arm'],r['s'])):
        section=list(rows)
        if t!=1200: continue
        rings=[list(g) for _,g in groupby(section,lambda r:r['ring'])]
        require(len(rings)==4 and all(len(r)==16 for r in rings))
        parts,paths=analyse(rings)
        for ids,base,w,u,d,extra in parts:
            free.append([arm,'+'.join('%d.%d'%p for p in ids),int(base),w,u,d,extra])
        bottom=[r[0] for r in rings]
        for i,r in enumerate(rings):
            for j,c in enumerate(r):
                pg=c['pressure_Pa']-ATM
                if (arm,i,j) in loads:
                    z=loads.pop((arm,i,j))
                    a=z['pre_area_m2']
                    require(abs(area(c)-z['post_area_m2'])<1e-15 and abs(pg-z['final_gauge_Pa'])<1e-8)
                    forces=[a*z[k+'_Pa'] for k in ('mechanical_gauge','spring','viscous','lateral','dead','reaction')]
                    require(abs(forces[0]-sum(forces[1:-1])+forces[-1])<1e-10)
                    terms.append([arm,i,j,*forces,area(c)*pg])
                if not open_gap(c): continue
                w=sum(weight(q) for q in r[j+1:])
                load=w+weight(c)/2
                faces.append([arm,i,j,c['gap_low_m'],c['gap_high_m'],area(c),pg,area(c)*pg,
                              w,load,w+weight(c),load/area(c),c['stress_Pa']*area(c)])
        if not all(map(open_gap,bottom)): continue
        w=sum(weight(c) for c in section)
        lower=max(c['gap_low_m'] for c in bottom)
        upper=min(c['gap_high_m'] for c in bottom)
        weight0=sum(map(weight,bottom))
        roof=w-weight0/2
        gas=sum((c['pressure_Pa']-ATM)*area(c) for c in bottom)
        excess=gas-roof
        path=sum(paths)
        cuts.append([arm,lower,upper,max(0,upper-lower),sum(c['contact_m2'] for c in section),
                     gas,w-weight0,roof,w,excess,path,abs(excess)/path if path else '',
                     roof/gas if gas>0 else '',len(parts),sum(not g[1] for g in parts)])
        if arm in ('closed','inherited'):
            require(all(c['contact_m2']==0 for c in section))
            require((upper>lower)==(arm=='inherited'))
            results.append(f'{arm}: thrust {gas:.6f} N, weight {roof:.6f} N, missing downward {excess:.6f} N, possible crossing area {path:.10f} m2')
    require(len(results)==2 and not loads)
    write(root,'open-faces','arm ring cell low_m high_m area_m2 gauge_Pa thrust_N weight_low_N roof_N weight_high_N required_Pa matrix_stress_times_area_N',faces)
    write(root,'caps','arm max_floor_m min_ceiling_m clear_cut_m side_m2 thrust_N roof_low_N roof_N roof_high_N excess_N crossing_m2 min_mean_shear_Pa weight_over_thrust groups ungrounded',cuts)
    write(root,'fragments','arm ring_part base weight_N below_N above_N upwards_N',free)
    write(root,'forces','arm ring cell solved_N spring_N viscous_N lateral_N dead_N reaction_N final_thrust_N',terms)
    print(*results,sep='\n')
if __name__=='__main__': main(Path(sys.argv[1]))
