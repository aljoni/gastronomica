"""Independent reconstruction of sampled VI mechanics and gas graph.
Invoke with a results directory containing inputs, traces and fields CSV.
No Java, renderer or post-processor required. Reuse the archived Phase V
thermodynamic and annular integrals without changing that protocol.
"""
import argparse
import csv
import importlib.util
from math import fsum, pi
from pathlib import Path

spec = importlib.util.spec_from_file_location('phase_five', Path(__file__).resolve().parents[1]/'v/audit.py')
v = importlib.util.module_from_spec(spec)
spec.loader.exec_module(v)
check, match, records = v.check, v.match, v.records
CUP, CP, AREA, RADIUS = v.CUP, v.CP, v.AREA, v.RADIUS
section, radial, damage, matrix = v.section, v.radial, v.damage, v.matrix

# Assigned by the published experimental protocol, never by expected results.
ARMS = set(('closed opened repeat inherited blocked internal legacy_ports legacy_vent '
            'no_weight no_links soft_face stiff_face narrow wide no_seal thick_seal fixed_area '
            'weaker_wall stronger_wall high_flow low_flow softer stiffer plain_150 plain_200 plain_240').split())
PAIRS = {'opened':'closed','repeat':'closed'}
COUNTERS = ('links_opened','links_closed','moved_air_kg','moved_vapor_kg','moved_J')


def history(u, r, initial, prev):
    v.history(u,r,initial,prev)
    check(0 <= r['coupling_J'] <= r['face_J'] and r['gravity_J']>=0,'stored work')
    for k in COUNTERS:
        check(r[k] >= prev[k] >= 0 and (r['s'] or r[k] == 0), 'event meter '+k)
    check(all(r[k].is_integer() and r[k]>=0 for k in ('components','edges','links_opened','links_closed')),
          'graph count')
    check(r['edges']==r['links_opened']-r['links_closed'], 'net edge count')
    check(r['history_peak_Pa']>=max(prev['history_peak_Pa'],r['peak_Pa']), 'pressure history')
    check(0<=r['max_jump_Pa']<r['peak_Pa'] and (r['edges'] or r['max_jump_Pa']==0), 'pressure jump')
    # Upstream dry gas and vapour carry enthalpy in the same direction.
    # Bound absolute internal traffic by the admissible temperature domain.
    da = r['moved_air_kg']-prev['moved_air_kg']
    dv = r['moved_vapor_kg']-prev['moved_vapor_kg']
    heat = r['moved_J']-prev['moved_J']
    cap = 1006*da+1735*dv
    check(.01*cap-1e-9 <= heat-2500900*dv <= 275*cap+1e-9, 'internal enthalpy traffic')
    if not u['throat_m']:
        check(all(r[k]==0 for k in COUNTERS), 'traffic with ports disabled')
    if not u['faces']:
        check(r['gravity_J']==r['face_J']==0, 'extra work on passive faces')


def network(u, r, rings, previous, last):
    """Find connected components from the recorded intervals by a flood
    fill. Ambient and porosity are not shortcuts between open gaps."""
    m = len(rings[0])
    cells = [a for col in rings for a in col]
    graph = {i:set() for i,a in enumerate(cells) if a['gap_high_m']>a['gap_low_m']}
    edges, jump = set(), 0.
    for i in graph:
        if not u['throat_m']:
            break
        a = cells[i]
        for j in graph:
            if j//m != i//m+1:
                continue
            b = cells[j]
            common = (min(a['gap_high_m'],b['gap_high_m']) - max(a['gap_low_m'],b['gap_low_m']))
            if common>u['seal_m']:
                edges.add((i,j))
                graph[i].add(j)
                graph[j].add(i)
                jump = max(jump,abs(a['pressure_Pa']-b['pressure_Pa']))
    groups, pending = {}, set(graph)
    components = 0
    while pending:
        smallest = min(pending)
        stack = [smallest]
        while stack:
            i = stack.pop()
            if i in pending:
                pending.remove(i)
                groups[i] = smallest
                stack.extend(graph[i])
        components += 1
    for i,a in enumerate(cells):
        check(a['group']==groups.get(i,-1), 'incorrect slit group')
    check(r['edges']==len(edges) and r['components']==components, 'sampled topology')
    match('max_jump_Pa',r['max_jump_Pa'],jump,1e-7)
    # Events can occur and reverse between snapshots. Changes of identity,
    # even at unchanged total edge count, bound the two cumulative counters.
    check(r['links_opened']-last['links_opened']>=len(edges-previous) and
          r['links_closed']-last['links_closed']>=len(previous-edges), 'missing link event')
    return edges


def mechanics(u, r, rings, initial, first, sites):
    """Calculate face energy bounds and integrate dead loads. The
    reference for strain is condensed volume before phase projection."""
    n, m, bands = len(rings),len(rings[0]),int(u['bands'])
    span = m//bands
    ref = [fsum(a['gas_m3'] for a in col)*(1/u['gas_fraction']-1)/bands for col in first]
    strains = [[0.]*bands for _ in rings]
    weight = u['gravity_ms2']*initial['mass_kg']/AREA
    stored, gravity = [], []
    for i,col in enumerate(rings):
        for j,a in enumerate(col):
            band = j//span
            force, stress = a['reaction_Pa'],a['face_stress_Pa']
            work = a['face_J']
            volume = pi*(a['outer_m']**2-a['inner_m']**2)*(a['gap_high_m']-a['gap_low_m'])
            if not u['faces'] or sites.get((i,band*span))!=j:
                check(work==stress==force==a['gravity_J']==0, 'active face at passive site')
                continue
            check(force>=0 and (not volume or force==0), 'contact complementarity')
            modulus = u['normal_scale']*a['stiffness_Pa']
            check(work+1e-11 >= .5*stress**2*ref[i]/(span*modulus), 'face spring lower bound')
            stored.append(work)
            strains[i][band] = volume/ref[i]
            load = weight*(1-(j+.5)/m)
            gravity.append(volume*load)
            match('element_gravity_J',a['gravity_J'],volume*load,1e-13)
    lateral = fsum(u['lateral_Pa']*ref[i]*ref[i+1]/(ref[i]+ref[i+1])*(x-y)**2
                   for i in range(n-1) for x,y in zip(strains[i],strains[i+1]))
    match('coupling_J',r['coupling_J'],lateral,1e-12)
    match('face_J',r['face_J'],fsum(stored)+lateral,1e-12)
    match('gravity_J',r['gravity_J'],fsum(gravity),1e-12)
    return fsum(gravity)+fsum(stored)+lateral


def snapshot(u, r, rings, initial, first, old, last, sites, onsets):
    n, m = len(rings), len(rings[0])
    span = m//int(u['bands'])
    height = [x[-1]['high_m'] for x in rings]
    radius = [0.] + [x[0]['outer_m'] for x in rings]
    old_radius = [0.] + [x[0]['outer_m'] for x in old]
    match('bore_m', radius[-1], RADIUS, 1e-15)
    check(all(aa<bb for aa,bb in zip(radius,radius[1:])), 'crossed annuli')
    shape = radial(u,r,rings,radius,height,initial,last,old_radius)
    water = initial['liquid_kg']+initial['vapor_kg']
    dry = u['flour_kg']+u['egg_kg']+u['fluid_kg']-water
    ref = initial['gas_m3']*(1/u['gas_fraction']-1)
    base = first[0][0]
    cp = (base['enthalpy_J']/base['temp_C']-CP*base['liquid_kg'])/base['dry_kg']
    check(0<cp<CP, 'inferred dry heat capacity')
    energy = [CUP*r['tin_C'],shape]
    gap = volume = broken = detached = 0
    for i, column in enumerate(rings):
        f = (2*i+1)/(n*n*m)
        for j,a in enumerate(column):
            prior = old[i][j]
            check((a['arm'],a['s'],a['ring'],a['cell'])==(r['arm'],r['s'],i,j), 'field index')
            check(a['inner_m']==radius[i] and a['outer_m']==radius[i+1] and
                  a['low_m']==(column[j-1]['high_m'] if j else 0.), 'mesh continuity')
            if j%span==0:
                site = damage(u,column[j:j+span],prior,(i,j),sites,i+1==n)
                broken += a['broken']
                detached += a['detached']
            for k in ('gelatinized','coagulated','support'):
                check(0 <= prior[k] <= a[k] <= 1, 'setting '+k)
            check(a['protein_kg']==prior['protein_kg'], 'protein identity')
            if not r['s']:
                match('admission_C', a['temp_C'], u['initial_C'], 1e-10)
                match('admission_gas_m3', a['gas_m3'], f*initial['gas_m3'], 1e-17)
                match('admission_water_kg', a['vapor_kg']+a['liquid_kg'], f*water, 1e-15)
                check(a['broken']==a['detached']==a['fracture_J']==0, 'initial damage')
            area, gapvol = section(a,i,j,rings,height,radius)
            v = area*(a['high_m']-a['low_m'])
            g = a['gas_m3']
            match('cell_m3', v, f*ref+(a['liquid_kg']-f*water)/997+g, 1e-17)
            check(gapvol < g < v, 'gas outside material')
            match('dispersed', a['dispersed'], (g-gapvol)/(v-gapvol), 1e-12)
            if gapvol > 0:
                check(j==site, 'gap without damage')
                if not u['faces']:
                    onsets.setdefault((i,j),g-gapvol)
            if (i,j) in onsets:
                match('opening_m3',gapvol,max(0.,g-onsets[i,j]),1e-16)
            energy.append(matrix(a,f*ref,f*water,f*dry,cp,u['set_Pa']/(span if j==site else 1)))
            gap += gapvol
            volume += v
    cells = [a for col in rings for a in col]
    check((broken,detached)==(r['broken'],r['detached']), 'zone tally')
    for k in ('liquid_kg','air_kg','vapor_kg','gas_m3','free_m2','contact_m2'):
        match('sum_'+k, r[k], fsum(a[k] for a in cells), 1e-15)
    match('interface_J', r['interface_J'], fsum(a['fracture_J'] for a in cells), 1e-12)
    energy.append(mechanics(u,r,rings,initial,first,sites))
    match('storage_J', r['storage_J'], fsum(energy), 1e-8)
    match('depth_m', r['depth_m'], volume/AREA, 1e-14)
    match('axis_m', r['axis_m'], height[0], 1e-15)
    match('rim_m', r['rim_m'], height[-1], 1e-15)
    match('gap_m3', r['gap_m3'], gap, 1e-16)
    match('peak_Pa', r['peak_Pa'], max(a['pressure_Pa'] for a in cells), 1e-7)
    match('peak_dispersed', r['peak_dispersed'], max(a['dispersed'] for a in cells), 1e-12)
    match('largest_gap_m', r['largest_gap_m'], max(a['gap_high_m']-a['gap_low_m'] for a in cells), 1e-15)
    match('support', r['support'], fsum(a['dry_kg']*a['support'] for a in cells)/dry, 1e-13)
    temp = fsum(a['temp_C']*(a['dry_kg']+a['liquid_kg']) for a in cells)/(r['liquid_kg']+dry)
    match('mean_C', r['mean_C'], temp, 1e-10)
    return .5*(min(height)+max(height))


def event_times(root):
    # The recorder performs an independent replay at the union of these
    # times. Verify that the reported events agree with all available data.
    labels = {'closed':{},'opened':{}}
    with (root/'events.csv').open(encoding='utf-8',newline='') as f:
        rr = csv.DictReader(f, strict=True)
        check(rr.fieldnames==['arm','event','s'],'event header')
        for row in rr:
            a,k,t = row['arm'],row['event'],float(row['s'])
            check(None not in row and a in labels and k not in labels[a] and
                  0<=t<=1500 and (4*t).is_integer(),'event identity')
            labels[a][k] = t
    for d in labels.values():
        check(set(d)=={'peak','first_break','first_gap','first_link'} and
              d['first_break']<=d['first_gap']<=d['first_link'],'events missing or disordered')
    return labels, {s for d in labels.values() for s in d.values()}


def check_events(labels, observed):
    indicators = {'first_break':'broken','first_gap':'components','first_link':'edges'}
    for k,attr in indicators.items():
        first = min((s for s,r in observed.items() if r[attr]>0),default=None)
        check(labels[k]==first,'inconsistent '+k)
    peak = max(observed, key=lambda s: observed[s]['depth_m'])
    check(labels['peak']==peak,'inconsistent peak')


def read_grid(stream,n,m):
    rings = [[next(stream,None) for j in range(m)] for i in range(n)]
    check(rings[-1][-1], 'missing field')
    return rings


def main(root):
    v.WORST.clear()
    v.location = 'phase VI'
    report = root/'audit.txt'
    report.write_text('INCOMPLETE\n',encoding='utf-8')
    inputs = list(records(root,'inputs'))
    arms = [u['arm'] for u in inputs]
    check(len(set(arms))==len(arms) and ARMS<=set(arms), 'protocol arms')
    settings = {u['arm']:{k:x for k,x in u.items() if k!='arm'} for u in inputs}
    for child,parent in PAIRS.items():
        check(settings[child]==settings[parent], 'paired initial inputs differ')
    labels, times = event_times(root)
    event_traces = records(root,'events-traces')
    event_fields = records(root,'events-fields')
    samples = 0
    traces = records(root,'traces')
    fields = records(root,'fields')
    common, analogue = {}, []
    rows = snapshots = count = 0
    for u in inputs:
        arm = u['arm']
        v.location = arm
        n,m = int(u['rings']),int(u['cells'])
        check(abs(u['area_m2']-AREA)<1e-16 and 0<u['gas_fraction']<1 and u['rings']==4 and
              u['cells']==16 and u['bands']==4 and u['hz']==4, 'inputs')
        check(u['faces'] in (0,1) and u['vent'] in (0,1) and
              (u['faces'] or u['gravity_ms2']==u['lateral_Pa']==0) and
              (not u['vent'] or u['throat_m']>0) and .01<=u['normal_scale']<=100 and
              0<=u['seal_m']<=.01 and 0<=u['throat_m']<=.001 and
              0<=u['gravity_ms2']<=100 and 0<=u['lateral_Pa']<=1e6, 'cavity settings')
        sites, onsets, edges = {}, {}, set()
        door = arm=='opened' or arm.endswith('_door')
        observed = {}
        selected = times if arm in labels else set()
        for s in sorted(set(range(0,1501,5)) | selected):
            v.location = f'{arm} {s:g}s'
            r = next(traces,None) if s%5==0 else None
            rings = read_grid(fields,n,m) if s%20==0 else None
            if s in selected:
                event = next(event_traces,None)
                grid = read_grid(event_fields,n,m)
                check((s%5 or event==r) and (s%20 or grid==rings),'event replay')
                r,rings = event,grid
                samples += 1
            check(r and r['arm']==arm and r['s']==s,'trace index')
            check(r['door']==int(door and 480<=s<500), 'door timing')
            if not s:
                initial = last = prev = r
                match('initial_tin_C',r['tin_C'],u['tin_C'],1e-10)
            history(u,r,initial,prev)
            prev = r
            rows += int(s%5==0)
            if arm in labels:
                observed[s] = r
            if rings:
                if not s:
                    old = first = rings
                middle = snapshot(u,r,rings,initial,first,old,last,sites,onsets)
                edges = network(u,r,rings,edges,last)
                if not s:
                    baseline = middle
                if s==600 and arm.startswith('plain_'):
                    gain = 1000*(r['depth_m']-initial['depth_m'])
                    midpoint = 1000*(middle-baseline)
                    analogue.append(f'{arm} area {gain:.9f} midrange {midpoint:.9f}')
                snapshots += int(s%20==0)
                count += n*m*int(s%20==0)
                old = rings
                last = r
            if arm in PAIRS.values() or arm in PAIRS and (arm=='repeat' or s<=480):
                state = [x for k,x in r.items() if k not in ('arm','door')]
                if rings and s%20==0:
                    state.extend(x for col in rings for a in col for k,x in a.items() if k!='arm')
                if arm in PAIRS:
                    check(state==common[PAIRS[arm],s], 'unmatched controls')
                else:
                    common[arm,s] = state
        if arm in labels:
            check_events(labels[arm],observed)
    check(all(next(stream,None) is None for stream in (traces,fields,event_traces,event_fields)),
          'trailing records')
    lines = [f'PASS {len(inputs)} arms, {rows} traces, {snapshots} sections, {count} cells',
             f'Also checked {samples} event replay sections at {len(times)} distinct times.',
             'Event labels consistent with available samples. Unrecorded steps cannot be checked here.',
             'Exact repeat and paired agreement through intervention onset.',
             'Maximum absolute differences at recorded times']
    lines.extend(f'{k} {x:.6e}' for k,x in sorted(v.WORST.items()))
    if analogue:
        lines.extend(['600 s gains in mm. Area mean primary, extrema midrange descriptive.',*analogue])
    lines.extend(['Dry heat capacity inferred from initial matrix enthalpy.',
                  'The checks reconstruct sampled states, not trajectories between samples.',
                  'They provide no independent physical validation.'])
    report.write_text('\n'.join(lines)+'\n',encoding='utf-8')
    print(lines[0])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('root',type=Path)
    main(parser.parse_args().root)
