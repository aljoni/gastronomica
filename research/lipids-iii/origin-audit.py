"""Independent SI audit of JointStudy/2. Gram, joule, degree C and second.
Run python3 -IB origin-audit.py OUT [--full] > origins.json
"""
import argparse
import csv
import json
from math import exp, fsum, isfinite
from pathlib import Path

CASES = 'marbled closed cap base seam delayed prescribed bleed warm-up early-end'.split()
PARAMS = 'id layout pitch_m plate_J_K access_per_s delay_s bleed_per_s initial_air_C end_C K_m2 mu_Pa_s base_W_m2K latent_J_kg cup_W_kgK k_scale'.split()
STATES = 'plate_C center_C mean_C solid_g trapped_g mobile_g water_g fixed_g oil_g drip_g cup_oil_J cup_water_J specimen_J external_J dissipated_J residual_J residual_oil_kg residual_water_kg residual_gravity_J'.split()
FIELDS = 'T_C solid_g trapped_g mobile_g oil_g water_g drip_g oil_J drip_J'.split()
# Per gram. The transition datum is the fully liquid state.
CF, CW, CD, L, G = 2.01, 4.18, 2.03, 58.79/.59, 9.80665
MEDIA = {'lean': (.0784,.7023,.45), 'deposit': (.724,.199,.23), 'seam': (.638,.29,.26)}
XYZ = [(x,y,z) for z in range(8) for y in range(8) for x in range(12)]
N = len(XYZ)
CENTRE = [i for i,(x,y,z) in enumerate(XYZ) if x in (5,6) and y in (3,4) and z in (3,4)]
HEAD = [.01*(z+1) for x,y,z in XYZ]
# A_equiv / (entire bottom area) per g of local mobile oil.
AREA = [.001 / (900*.25*h*.0096) for h in HEAD]
DT = 2
STOP = 10800


def require(condition, context):
    if not condition:
        raise ValueError(context)


def rows(path, header):
    with path.open(newline='', encoding='utf-8') as stream:
        reader = csv.reader(stream, strict=True)
        require(next(reader, None) == header, (path, 'header'))
        for row in reader:
            require(len(row) == len(header), (path, reader.line_num))
            yield row


def read(reader, key):
    r = next(reader, None)
    require(r and r[:len(key)] == key, ('missing/duplicated/reordered', key, r))
    values = tuple(map(float,r[len(key):]))
    require(all(map(isfinite, values)), ('nonfinite', key))
    return values


def plan(name):
    layout = name if name in ('base','cap','seam') else 'marbled'
    return [name, layout], (.01, 0 if name=='prescribed' else 1200,
        0 if name=='closed' else .0002, 5400 if name=='delayed' else 0,
        .00001 if name=='bleed' else 0, 60 if name=='warm-up' else 90,
        45 if name=='early-end' else 50, 1e-12, .02, 60, 58790, 8, 1)


def origin(layout, x,y,z):
    if layout=='seam':
        return 'seam' if y==3 else 'lean'
    # Invert 5z = -(x+3y) mod 8 independently by column.
    layer = {'cap':7, 'base':0}.get(layout, -5*(x+3*y)%8)
    return 'deposit' if z==layer else 'lean'


def knots(end):
    return list(zip([10,15,20,25,30,35,40,end,100], [.59,.55,.47,.35,.25,.18,.11,0,0]))


def fraction(t, end):
    curve = knots(end)
    for (x,s),(y,r) in zip(curve,curve[1:]):
        if t<=y:
            return (s*(y-t)+r*(t-x))/(y-x)
    raise ValueError('Outside heating curve')


def sensible(temp, fat, water, dry):
    return temp*(CF*fat + CW*water + CD*dry)


def peak(record, time, area):
    if not record or area>record['ratio']:
        record.update(t_s=time, ratio=area)


def replay(name, regions, maxima):
    """Advance absolute voxel enthalpies and invert affine segments globally.
    Both sides evaluate their own heat stencil. Cups use direct stream sums.
    This reconstruction never consumes Java-calculated temperatures or fluxes.
    """
    _, (_,pc,a,delay,b,early,end,*_) = plan(name)
    fat, water0, k = zip(*(MEDIA[r] for r in regions))
    dry = [1-f-w for f,w in zip(fat,water0)]
    solid = [.59*f for f in fat]
    u = [sensible(10,f,w,d)-L*s for f,w,d,s in zip(fat,water0,dry,solid)]
    temp, future = [10.]*N, [0.]*N
    water = list(water0)
    trapped = [.41*f for f in fat]
    mobile, oil, oil_j, drip_j = ([0.]*N for _ in range(4))
    pan, eo, ew, supply = 90., 0., 0., 0.
    # Resistance of the two half cells in series. Store J/K per step.
    pos = dict(zip(XYZ,range(N)))
    stencil, air, plate, slope = [], [], [], {}
    for i,(x,y,z) in enumerate(XYZ):
        near = [(x-1,y,z),(x+1,y,z),(x,y-1,z),(x,y+1,z),(x,y,z-1),(x,y,z+1)]
        nbr = [pos[p] for p in near if p in pos]
        stencil.append([(j, DT*1e-4/(.005/k[i]+.005/k[j])) for j in nbr])
        air.append(DT*1e-4*(6-len(nbr)-(z==0))/(1/14+.005/k[i]))
        plate.append(DT*1e-4*(z==0)/(1/60+.005/k[i]))
    curve = knots(end)
    for f in set(fat):
        # S_g = intercept + derivative*T, H = (C-L*derivative)*T-L*intercept
        slope[f] = []
        for (x,s),(y,r) in zip(curve,curve[1:]):
            m = f*(r-s)/(y-x)
            slope[f].append((y, f*r, m, f*s-m*x))
    survival = [exp(-DT*1e-12*900*G/(.25*.02*h)) for h in HEAD]
    stay = exp(-a*DT)
    index = [0]*N
    origin_rows = [(i,stencil[i],air[i],plate[i],CD*dry[i],slope[fat[i]],survival[i],AREA[i])
                   for i in range(N)]
    old_oil = old_water = 0.
    peak(maxima,0,0.)
    for t in range(0, STOP+1, DT):
        if t%60==0:
            drip = [w0-w for w0,w in zip(water0,water)]
            state = [pan, eo, ew, supply]
            yield (t, state, (temp,solid,trapped,mobile,oil,water,drip,oil_j,drip_j))
        if t==STOP:
            break
        env = early if t<3600 else 90
        active = 1 if t<delay else stay
        lost = exp(-b*(t+DT))
        air_q = oil_in = drip_in = active_area = 0.
        plate_q = 0.
        for i,adj,ga,gp,cd,segments,remain,ratio in origin_rows:
            prev = temp[i]
            qa = ga*(env-prev)
            qp = gp*(pan-prev)
            air_q += qa
            plate_q += qp
            h = u[i]+qa+qp
            for j,g in adj:
                h += g*(temp[j]-prev)
            cap = cd+CF*(fat[i]-oil[i])+CW*water[i]
            n = index[i]
            upper, top, deriv, intercept = segments[n]
            while h>cap*upper-L*top:
                n += 1
                upper, top, deriv, intercept = segments[n]
            index[i] = n
            v = (h+L*intercept)/(cap-L*deriv)
            future[i] = v
            s = intercept+deriv*v
            # A survival formulation. New melt participates during this step.
            retained = (fat[i]-oil[i]-mobile[i]-s)*active
            ready = fat[i]-oil[i]-s-retained
            delivered = ready*(1-remain)
            w = water0[i]*lost
            qo = CF*v*delivered
            qw = CW*v*(water[i]-w)
            oil_in += qo
            drip_in += qw
            u[i] = h-qo-qw
            solid[i], trapped[i], mobile[i], water[i] = s, retained, ready*remain, w
            oil[i] += delivered
            oil_j[i] += qo
            drip_j[i] += qw
            active_area += mobile[i]*ratio
        peak(maxima,t+DT,active_area)
        temp, future = future, temp
        # Cups exchange heat on their old inventory prior to joining the streams.
        oil_mass = sum(oil)
        water_mass = sum(water0)*(1-lost)
        qc = DT*.008*(old_oil*pan-eo/CF)
        qd = DT*.008*(old_water*pan-ew/CW)
        eo += qc+oil_in
        ew += qd+drip_in
        old_oil, old_water = oil_mass, water_mass
        draw = plate_q+qc+qd
        heater = DT*3*(env-pan) if pc else draw
        if pc:
            pan += (heater-draw)/pc
        supply += heater+air_q


def sum_panel(panel, regions):
    tmp,s,f,m,o,w,d,_,_ = panel
    dry = [1-MEDIA[r][0]-MEDIA[r][1] for r in regions]
    food = [1-a-b for a,b in zip(o,d)]
    return dict(center_C=fsum(tmp[i] for i in CENTRE)/8,
                mean_C=fsum(a*b for a,b in zip(tmp,food))/fsum(food),
                solid_g=fsum(s), trapped_g=fsum(f), mobile_g=fsum(m),
                fixed_g=fsum(dry), water_g=fsum(w), oil_g=fsum(o), drip_g=fsum(d),
                specimen_J=fsum(sensible(t,h+b+c,p,q)-L*h
                                 for t,h,b,c,p,q in zip(tmp,s,f,m,w,dry)),
                dissipated_J=fsum(.001*G*h*(a+b) for h,a,b in zip(HEAD,o,d)))


def regional(panel, regions, account):
    result = {}
    for label in sorted(set(regions)):
        ids = [i for i,key in enumerate(regions) if key==label]
        f,w,_ = MEDIA[label]
        row = {name:fsum(column[i] for i in ids) for name,column in zip(FIELDS[1:],panel[1:])}
        row.update(source_count=len(ids), initial_lipid_g=f*len(ids), initial_water_g=w*len(ids),
                   share_of_oil_out=row['oil_g']/account['oil_g'] if account['oil_g'] else None,
                   mobile_area_over_base=fsum(AREA[i]*panel[3][i] for i in ids))
        result[label] = row
    return result


def study(name, params, fields, histories, full, errors):
    key, config = plan(name)
    require(read(params,key)==config, (name,'parameter change'))
    regions = [origin(key[1],*p) for p in XYZ]
    require(regions.count('lean')==672, (name, 'mask'))
    fat = fsum(MEDIA[r][0] for r in regions)
    water = fsum(MEDIA[r][1] for r in regions)
    dry = N-fat-water
    u0 = sensible(10,fat,water,dry)-58.79*fat
    _,pc,a,delay,b,_,end,*_ = config
    sampled, per_step, prior, outgoing = {}, {}, {}, {}
    rebuilt = replay(name,regions,per_step) if full else None
    for t in range(0,STOP+1,60):
        def match(label, actual, expected, tol):
            diff = abs(actual-expected)
            require(diff<=tol, (name,t,label,actual,expected,tol))
            if label not in errors or errors[label]<diff:
                errors[label] = diff
        r = dict(zip(STATES,read(histories,[name,str(float(t))])))
        require(all(10-1e-10<=r[f]<=90+1e-10 for f in STATES[:3]),(name,t,'temperature'))
        require(min(r[f] for f in STATES[3:12])>=0,(name,t,'negative inventory'))
        for label in ('oil_g','drip_g','dissipated_J'):
            require(r[label]>=outgoing.get(label,0),(name,t,label,'receiver decrease'))
            outgoing[label] = r[label]
        for mass,energy,cp in [('oil_g','cup_oil_J',CF),('drip_g','cup_water_J',CW)]:
            require(cp*10*r[mass]-1e-9<=r[energy]<=cp*90*r[mass]+1e-9,(name,t,energy))
        if not pc or not t:
            match('fixed_plate_C',r['plate_C'],90,0)
        if not a or t<=delay:
            match('closed_g',r['oil_g']+r['mobile_g'],0,0)
        match('analytical_water_g',r['water_g'], water*exp(-b*t),1e-8)
        match('fixed_g',r['fixed_g'],dry,1e-8)
        match('water_balance_g',r['water_g']+r['drip_g'],water,1e-8)
        match('fat_balance_g',r['oil_g']+r['solid_g']+r['trapped_g']+r['mobile_g'],fat,1e-8)
        match('thermal_balance_J',fsum([r['specimen_J'],-u0,r['cup_oil_J'],r['cup_water_J'],
              pc*(r['plate_C']-90),-r['external_J']]),0,1e-5)
        for label,tol in zip(STATES[-4:],(1e-5,1e-11,1e-11,1e-10)):
            match('reported_'+label,r[label],0,tol)
        if full:
            step, state, sim = next(rebuilt)
            require(step==t,(name,t,'clock'))
            history = sum_panel(sim,regions)
            history.update(zip(('plate_C','cup_oil_J','cup_water_J','external_J'),state))
            for label,value in history.items():
                tol = 1e-10 if label=='dissipated_J' else 1e-5 if label.endswith('_J') else 1e-8
                match('replayed_'+label,r[label],value,tol)
        if t%600:
            continue
        samples = []
        for i,(coord,reg) in enumerate(zip(XYZ,regions)):
            k = [name,str(t),*map(str,coord),reg]
            row = read(fields,k)
            samples.append(row)
            temp,s,tr,mob,o,w,d,eo,ed = row
            require(10<=temp<=90 and min(row[1:])>=0, (k,'bounds'))
            f,w0,_ = MEDIA[reg]
            match('source_lipid_g',s+tr+mob+o,f,1e-11)
            match('source_water_g',w+d,w0,1e-11)
            match('source_analytical_water_g',w,w0*exp(-b*t),1e-11)
            match('source_solid_g',s,f*fraction(temp,end),1e-11)
            if not t:
                match('start_C',temp,10,0)
            if i in prior:
                require(prior[i][1]>=s,(k,'crystallisation'))
            for mass,energy,cp in [(4,7,CF),(6,8,CW)]:
                dm = row[mass]-prior[i][mass] if i in prior else row[mass]
                de = row[energy]-prior[i][energy] if i in prior else row[energy]
                require(dm>=0 and de>=0 and cp*10*dm-1e-11<=de<=cp*90*dm+1e-11,
                        (k,'invalid delivered increment',mass,dm,de))
            prior[i] = row
            if full:
                for label,value,column in zip(FIELDS,row,sim):
                    tol = 1e-8 if label.endswith(('_C','_J')) else 1e-11
                    match('voxel_'+label,value,column[i],tol)
        panel = tuple(zip(*samples))
        for label,value in sum_panel(panel,regions).items():
            tol = 1e-10 if label=='dissipated_J' else 1e-5 if label.endswith('_J') else 1e-8
            match('sampled_'+label,r[label],value,tol)
        peak(sampled,t,fsum(a*m for a,m in zip(AREA,panel[3])))
    result = dict(peak_sampled_area_over_base=sampled, final_sources=regional(panel,regions,r),
                  cup_heat_oil_J=r['cup_oil_J']-fsum(panel[7]),
                  cup_heat_water_J=r['cup_water_J']-fsum(panel[8]))
    if full:
        result['peak_replayed_area_over_base'] = per_step
    return result


def audit(folder, full):
    params = rows(folder/'cases.csv',PARAMS)
    histories = rows(folder/'histories.csv',['id','t_s']+STATES)
    fields = rows(folder/'fields.csv','id t_s x y z region'.split()+FIELDS)
    errors = {}
    results = {name:study(name,params,fields,histories,full,errors) for name in CASES}
    for reader in (params,histories,fields):
        require(next(reader,None) is None, 'extra records')
    return dict(schema='origin-audit/1', model='supported-joint/2', role='DERIVED',
                cases=results, histories=len(CASES)*(STOP//60+1),
                source_rows=len(CASES)*N*(STOP//600+1),
                independent_cell_steps=len(CASES)*N*(STOP//DT) if full else 0,
                max_abs_errors=errors)


if __name__=='__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('folder',type=Path)
    parser.add_argument('--full',action='store_true',help='Also replay all 2 s steps in Python')
    args = parser.parse_args()
    print(json.dumps(audit(args.folder,args.full),sort_keys=True,indent=2,allow_nan=False))
