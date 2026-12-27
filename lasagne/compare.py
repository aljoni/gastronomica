#!/usr/bin/env python3
"""Rebuild the paired study figures. Run compare.py RUN_ROOT NEW_DIRECTORY.

RUN_ROOT contains reference/ and variants/ as recorded by the CLI and matrix.py.
All computations, vector graphics and reports use the Python 3.9+ standard library.
"""
import argparse
import csv
import hashlib
import json
import math
from pathlib import Path
from xml.sax.saxutils import escape

import audit
from matrix import TRIALS

LABELS = {
    'immobile':'Liquid mobility off', 'slow':'Liquid mobility × 0.1', 'fast':'Liquid mobility × 10',
    'fixed':'Fixed layer volumes', 'contact':'Contact resistance 0.001 m² K/W',
    'wait':'Sauces held for 15 min', 'thin':'Sheet gap 0.9 mm', 'short':'Bake for 25 min',
    'hotter':'Oven at 190 °C', 'cooler':'Oven at 170 °C', 'shortRest':'Rest for 5 min',
    'slowSimmer':'Reduction at 230 W', 'milk':'Single milk addition', 'moreFlour':'White sauce flour 60 g',
    'prepHalf':'Preparation step 0.5 s', 'prepQuarter':'Preparation step 0.25 s',
    'half':'Oven step 0.25 s', 'quarter':'Oven step 0.125 s',
    'grid2':'124 cells, step 0.25 s', 'grid4':'248 cells, step 0.25 s'}
MATERIALS = {'ragu':'Ragù', 'white':'Béchamel', 'pasta':'Pasta', 'cheese':'Grated curd'}
SHEETS = [1, 5, 9, 13, 17]


def summarize(name, case, config, probes, balances, result):
    bake = int(config['bake'])
    stop = bake + int(config['rest'])
    summary = dict(trial=name, change=TRIALS.get(name, 'reference'), run=case,
                   settingC=config['oven'] if case == 'primary' else 160,
                   bakeS=bake, restS=stop-bake, cells=result['cells'], stepS=config['dt'])
    for stage, t in [('start', 0), ('exit', bake), ('end', stop)]:
        state = probes[t]
        b = balances[t]
        m = result['milestones'][t]
        for k in ('meanC', 'dishC', 'kg', 'waterKg', 'netEvapKg', 'storedJ', 'vaporJ'):
            summary[stage+'_'+k] = b[k]
        summary[stage+'_depthMm'] = m['thicknessMm']
        for j, sheet in enumerate(SHEETS, 1):
            for k, v in state[sheet].items():
                summary[f'{stage}_sheet{j}_{k}'] = v
        for kind in MATERIALS:
            summary[stage+'_'+kind+'WaterKg'] = math.fsum(layer['water']*layer['kg']
                    for layer, code in zip(state, audit.KINDS) if code == kind)
        summary[stage+'_upperC'] = state[-1]['tempC']
    peak, at = max((state[9]['tempC'], t) for t, state in probes.items())
    summary.update(peakSheet3C=peak, peakSheet3S=at,
                   peakOccupancy=max(result['maxCondensedVolumeRatio'].values()))
    summary.update({'maxResidual_'+key:x for key, x in result['maxAbsResidual'].items()})
    return summary


def read(root):
    trials, recorded, profiles, checks = {}, {}, {}, {}
    audit.require(set(LABELS) == set(TRIALS), 'Unexpected protocol inventory')
    for name in ['reference', *LABELS]:
        folder = root/'reference' if name == 'reference' else root/'variants'/name
        p = audit.config(folder)
        if name == 'reference':
            # Fixed chapter labels and the independent condensation control apply only here.
            audit.require((folder/'SHA256SUMS').read_bytes() == Path(__file__).with_name('reference.sha256').read_bytes(),
                          'Use the frozen baseline for fixed comparison captions. Use audit.py for other protocols.')
            base = p
        else:
            changes = dict(a.split('=') for a in TRIALS[name].split())
            audit.require(p == {**base, **{k:float(v) for k,v in changes.items()}}, f'Unexpected inputs for {name}')
        audit.require(audit.verify_manifest(folder) == 19, f'{name} needs all 19 recording files')
        plan, count = audit.assembly(folder, p)
        audit.require(count == 8, f'Incomplete transfers in {name}')
        trials[name] = {}
        checks[name] = dict(settings=p, manifestSha256=hashlib.sha256((folder/'SHA256SUMS').read_bytes()).hexdigest())
        for case, ledger in [('primary','balance.csv'), ('cool','cool-balance.csv')]:
            result, probes = audit.audit(folder, p, plan, case == 'cool')
            balances = {int(b['t']):b for b in audit.rows(folder/ledger)}
            trials[name][case] = summarize(name, case, p, probes, balances, result)
            if case == 'primary':
                initial = probes[0]
            else:
                audit.require(initial == probes[0], f'Trial mismatch in {name}')
            if name == 'reference':
                recorded[case] = [(t, balances[t], probes[t]) for t in balances]
                profiles[case] = probes
            else:
                result['minusBaseline'] = audit.compare(profiles[case], probes)
            checks[name][case] = result
    return trials, recorded, checks


# A common physical scale within each panel. Straight segments connect samples.
INK, PAPER, MUTED, LINE = '#16191a', '#fff1d8', '#c0c2bb', '#464949'
GOLD, MINT, MAUVE, REST = '#ffbc5c', '#72d4bb', '#d9a5c9', '#22302e'
W = 1600


def signed(x, places=2):
    if abs(x) < 0.5*10**-places:
        return f'{0:.{places}f}'
    return f'{x:+.{places}f}'.replace('-', '−')


class Plate:
    def __init__(self, number, title, subtitle, height=960):
        self.height = height
        self.buf = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{height}" '
                    f'viewBox="0 0 {W} {height}" role="img" aria-labelledby="label description">',
                    f'<title id="label">{escape(title)}</title><desc id="description">{escape(subtitle)}</desc>']
        self.rect(0,0,W,height,INK)
        self.text(76,65,'G A S T R O N O M I C A     /     THE  ART  OF  LASAGNE',18,GOLD,bold=True)
        self.text(1524,65,'RESEARCH   /   '+number,18,MUTED,'end')
        self.line(76,89,1524,89,LINE)
        self.text(76,164,title,58,PAPER,serif=True)
        self.text(76,212,subtitle,25,MUTED)

    def text(self,x,y,s,size=21,colour=PAPER,anchor='start',serif=False,bold=False):
        font = 'Georgia, Times New Roman, serif' if serif else 'Helvetica Neue, Arial, sans-serif'
        weight = 600 if bold else 400
        self.buf.append(f'<text x="{x:.2f}" y="{y:.2f}" fill="{colour}" text-anchor="{anchor}" '
                        f'font-family="{font}" font-size="{size}" font-weight="{weight}" '
                        f'style="font-variant-numeric:tabular-nums">{escape(str(s))}</text>')

    def line(self,x0,y0,x1,y1,colour=LINE,width=1,dash='none'):
        self.buf.append(f'<line x1="{x0:.2f}" x2="{x1:.2f}" y1="{y0:.2f}" y2="{y1:.2f}" '
                        f'stroke="{colour}" stroke-width="{width}" stroke-dasharray="{dash}"/>')

    def rect(self,x,y,w,h,colour):
        self.buf.append(f'<rect x="{x:.2f}" y="{y:.2f}" width="{w:.2f}" height="{h:.2f}" fill="{colour}"/>')

    def dot(self,x,y,colour,r=6):
        self.buf.append(f'<circle cx="{x:.2f}" cy="{y:.2f}" r="{r}" fill="{colour}"/>')

    def draw(self, points, colour, dash='none', thick=4):
        xy = ' '.join(f'{x:.2f},{y:.2f}' for x,y in points)
        self.buf.append(f'<polyline points="{xy}" fill="none" stroke="{colour}" '
                        f'stroke-width="{thick}" stroke-linejoin="round" stroke-dasharray="{dash}"/>')

    def legend(self,x,y,label,colour,dashed=False):
        self.line(x,y-7,x+43,y-7,colour,4,'9 5' if dashed else 'none')
        self.text(x+54,y,label,21,colour,bold=True)

    def save(self,path,note):
        h = self.height
        self.line(76,h-90,1524,h-90)
        self.text(76,h-49,note,19,MUTED)
        self.text(1524,h-49,'SIMULATION   /   NO FOOD SAFETY ASSESSMENT',16,GOLD,'end',bold=True)
        self.buf.append('</svg>')
        path.write_text('\n'.join(self.buf)+'\n', encoding='utf-8')


def axes(plot,x0,x1,y0,y1,label,values):
    def x(t):
        return x0 + (x1-x0)*t/2700

    def y(v):
        audit.require(values[0] <= v <= values[-1], f'Out of scale {v} in {label}')
        return y1 - (y1-y0)*(v-values[0])/(values[-1]-values[0])

    plot.text(x0,y0-54,label,24,bold=True)
    plot.rect(x(1800),y0,x1-x(1800),y1-y0,REST)
    for minutes in (0,10,20,30,40,45):
        u = x(60*minutes)
        plot.line(u,y0,u,y1,MINT if minutes==30 else LINE,1,'5 6' if minutes==30 else 'none')
        plot.text(u,y1+33,minutes,19,MUTED,'middle')
    for v in values:
        plot.line(x0,y(v),x1,y(v))
        plot.text(x0-17,y(v)+6,v,19,MUTED,'end')
    plot.text(x0,y0-16,'IN OVEN',16,MUTED,bold=True)
    plot.text(x(1800)+14,y0-16,'REST',16,MINT,bold=True)
    plot.text((x0+x1)/2,y1+72,'Simulated minutes',21,MUTED,'middle')
    return x,y


def thermal(out, trials, recorded):
    p = Plate('01','Two oven settings, two different water losses',
              'Both stacks start from the same prepared loads. Heat enters through the dish and the exposed face.')
    p.legend(76,276,'180 °C oven',GOLD)
    p.legend(340,276,'160 °C oven',MINT,True)
    for x0,key,label,ticks in [(139,'meanC','Mean temperature  ·  °C',range(70,106,5)),
                               (895,'netEvapKg','Net water loss  ·  g',range(0,201,40))]:
        x,y = axes(p,x0,x0+620,375,692,label,ticks)
        for case,colour,dash in [('primary',GOLD,'none'),('cool',MINT,'12 7')]:
            points = [(x(t),y(b[key]*(1000 if key=='netEvapKg' else 1))) for t,b,_ in recorded[case]]
            p.draw(points,colour,dash)
            p.dot(*points[-1],colour)
    a,b = trials['reference'].values()
    gap = a['exit_meanC']-b['exit_meanC']
    loss = 1000*(a['exit_netEvapKg']-b['exit_netEvapKg'])
    p.text(76,830,f'At removal, the hotter run averaged {gap:.2f} °C warmer and had lost {loss:.1f} g more water.',
           34,PAPER,serif=True)
    p.save(out/'heat.svg','Means weighted by local heat capacity. Samples every 10 s. At 30 min the dish moves to 22 °C.')


def water(out, trials, recorded):
    p = Plate('02','The lowest sheet starts to dry',
              'Two sheets from the same dough follow different paths. Sheet 1 lies just above the base sauce.')
    p.legend(76,276,'Sheet 1',GOLD)
    p.legend(250,276,'Sheet 3',MINT)
    p.legend(438,276,'180 °C',PAPER)
    p.legend(603,276,'160 °C',PAPER,True)
    x,y = axes(p,136,800,375,692,'Water as a share of sheet mass  ·  %',range(20,56,5))
    for case,dash in [('primary','none'),('cool','9 6')]:
        for j,colour in [(1,GOLD),(9,MINT)]:
            points = [(x(t),y(s[j]['water']*100)) for t,b,s in recorded[case]]
            p.draw(points,colour,dash,4 if case=='primary' else 3)
            p.dot(*points[-1],colour,5)
    a = trials['reference']['primary']
    p.text(885,321,'Change in water inventory  ·  g',24,bold=True)
    p.text(885,359,'180 °C run',18,MUTED)
    for x0,s in [(1335,'At removal'),(1515,'After rest')]:
        p.text(x0,359,s,18,MUTED,'end')
    for j,(k,label) in enumerate([*MATERIALS.items(),('','Whole stack')]):
        row = 410+j*55
        p.line(885,row-31,1515,row-31)
        p.text(885,row,label,23,PAPER,bold=not k)
        for x0,stage in [(1335,'exit'),(1515,'end')]:
            key = k+'WaterKg' if k else 'waterKg'
            v = 1000*(a[stage+'_'+key]-a['start_'+key])
            p.text(x0,row,signed(v,1),23,MINT if v>0 else GOLD,'end',bold=True)
    p.text(885,691,'Each column starts at assembly.',20,MUTED)
    p.text(885,724,'Pasta includes all five sheets.',20,MUTED)
    d = 100*(a['exit_sheet3_water']-a['exit_sheet1_water'])
    p.text(76,830,f'At 180 °C, the lowest sheet finished baking {d:.1f} percentage points drier than the middle sheet.',
           31,PAPER,serif=True)
    p.save(out/'water.svg','Water fractions use wet mass. The two middle-sheet traces nearly coincide. Rest begins at 30 min.')


def sensitivity(out, trials):
    p = Plate('03','How much do the assumptions matter?',
              'Differences from the reference at oven removal. Each row changes the stated input or numerical resolution.',1420)
    ref = trials['reference']['primary']
    plots = [('exit_netEvapKg',1000,'Net water loss  ·  g',482,890,60,GOLD),
             ('exit_sheet3_water',100,'Sheet 3 water  ·  percentage points',1050,1410,18,MINT)]
    p.text(76,297,'Change from reference',24,bold=True)
    for key,scale,title,a,b,span,colour in plots:
        p.text(a,276,title,22,colour,bold=True)
        for u,n in [(a,-span),((a+b)/2,0),(b,span)]:
            p.text(u,317,signed(n,0),18,MUTED,'middle')
            p.line(u,330,u,1264,MUTED if n==0 else LINE)
    row = 359
    for i,(name,label) in enumerate(LABELS.items()):
        if i in (5,11,14):
            p.line(76,row-18,1524,row-18)
            row += 16
        p.text(76,row,label,21)
        for key,scale,_,a,b,span,colour in plots:
            v = (trials[name]['primary'][key]-ref[key])*scale
            audit.require(abs(v) <= span, f'Out of sensitivity range in {name}')
            origin = (a+b)/2
            end = origin+(b-a)*v/(2*span)
            p.line(origin,row-7,end,row-7,colour,5)
            p.dot(end,row-7,colour,5)
            p.text(b+105,row,signed(v),20,colour,'end')
        row += 45
    p.text(76,1302,'Liquid mobility controls water uptake in this model. The physical value in each sauce remains uncertain.',
           27,PAPER,serif=True)
    p.save(out/'sensitivity.svg','Dots show calculated shifts. Numbers round to two decimal places. The input ranges have no probability weights.')


def colour(value, stops):
    audit.require(0 <= value <= 1, f'Field exceeded legend {value}')
    x = value*(len(stops)-1)
    i = min(int(x),len(stops)-2)
    a,b = (bytes.fromhex(rgb) for rgb in stops[i:i+2])
    return '#' + bytes(round(lo+(x-i)*(hi-lo)) for lo,hi in zip(a,b)).hex()


def section(src, out):
    p = Plate('04','A cross-section through the stack',
              'The same 62 material cells at three instants in the 180 °C run. White outlines mark each of the five sheets.')
    slices = {0:[], 1800:[], 2700:[]}
    for cell in audit.rows(src/'reference'/'cells.csv'):
        if cell['t'] in slices:
            slices[cell['t']].append(cell)
    y = lambda d: 757 - d*13
    for origin,key,title,stops,lo,hi,unit in [
        (138,'tempC','Temperature',['353e70','536c99','ce936b','ffca6b','d45933'],0,110,'°C'),
        (896,'water','Water fraction',['3b284b','464574','327587','40a48e','abedc3'],0,.8,'%')]:
        p.text(origin,289,title,24,bold=True)
        for j in range(200):
            p.rect(origin+239+1.86*j,268,2.4,20,colour(j/199,stops))
        for j in (0,.5,1):
            value = (lo+(hi-lo)*j)*(100 if key=='water' else 1)
            p.text(origin+239+372*j,316,f'{value:.0f} {unit}',18,MUTED,'middle')
        p.text(origin-16,344,'mm',17,MUTED,'end')
        for d in range(0,31,5):
            p.line(origin,y(d),origin+612,y(d))
            p.text(origin-16,y(d)+6,d,19,MUTED,'end')
        for j,(t,block) in enumerate(slices.items()):
            x = origin + 17 + 205*j
            for cell in block:
                p.rect(x,y(cell['hiMm']),166,y(cell['loMm'])-y(cell['hiMm'])+.18,
                       colour((cell[key]-lo)/(hi-lo),stops))
            for k in SHEETS:
                sheet = [c for c in block if c['layer']==k]
                a,b = y(sheet[-1]['hiMm']),y(sheet[0]['loMm'])
                p.buf.append(f'<rect x="{x}" y="{a:.2f}" width="166" height="{b-a:.2f}" '
                             f'stroke="{PAPER}" stroke-width="1.7" fill="none"/>')
            p.text(x+83,796,['Assembly','Oven exit','After rest'][j],21,PAPER,'middle',bold=True)
            p.text(x+83,830,f'{t//60} min   ·   {block[-1]["hiMm"]:.1f} mm',19,MUTED,'middle')
    p.save(out/'section.svg','Height above the dish follows water displacement. Width is illustrative. No lateral gradients or cut mechanics.')


def write_csv(path, records):
    with path.open('x',newline='',encoding='utf-8') as f:
        table = csv.DictWriter(f,fieldnames=list(records[0]),lineterminator='\n')
        table.writeheader()
        table.writerows(records)


def write_history(out, recorded):
    records = []
    for case, groups in recorded.items():
        for t,b,layers in groups:
            for i,layer in enumerate(layers):
                records.append(dict(run=case, t=t, meanC=b['meanC'], netEvapKg=b['netEvapKg'],
                                    layer=i, kind=audit.KINDS[i], **layer))
    write_csv(out/'layer-history.csv',records)


def findings(out,trials,recorded,checks):
    a,b = trials['reference'].values()
    selected = {k:v['primary'] for k,v in trials.items()}
    diff = [(v['primary']['exit_netEvapKg']-v['cool']['exit_netEvapKg'])*1000 for v in trials.values()]
    low_peak,tm = max((100*s[1]['water'],t) for t,_,s in recorded['primary'])
    n = sum(c[run]['samples']*c[run]['cells'] for c in checks.values() for run in ('primary','cool'))
    material_gain = 1000*(a['end_pastaWaterKg']-a['exit_pastaWaterKg'])
    net_loss = 1000*(a['end_netEvapKg']-a['exit_netEvapKg'])
    def residual(k):
        return max(v['maxResidual_'+k] for test in trials.values() for v in test.values())
    def change(k):
        return 100*selected[k]['exit_sheet3_water']
    def shifts(k):
        return checks[k]['primary']['minusBaseline']['layerDifferences']
    outer = shifts('grid4')
    highest = outer['tempC']
    wet = outer['water']
    same = sum(d>0 for d in diff)
    flagged = sum(c[run]['netVaporIntervalsOutsideSingleDirectionBounds']
                  for c in checks.values() for run in ('primary','cool'))
    # Recheck the premises used in the prose. A changed protocol needs fresh interpretation.
    audit.require(same == len(diff) and a['settingC']==180 and b['settingC']==160
            and a['bakeS']==1800 and a['restS']==900 and a['cells']==62 and a['stepS']==.5
            and a['exit_sheet1_water'] < a['start_sheet1_water'] < b['exit_sheet1_water']
            and a['exit_sheet1_water'] < a['end_sheet1_water'] and material_gain>0 and net_loss>0
            and highest['layer']==wet['layer']==20 and highest['largestSignedDifference']<0
            and wet['largestSignedDifference']>0 and flagged==2
            and all(checks['immobile'][r]['netVaporIntervalsOutsideSingleDirectionBounds']==1
                    for r in ('primary','cool')),
            'Results differ from the reviewed protocol. Reassess the interpretation before regenerating.')
    lines = [
        '# The Art of Lasagne',
        '## A hotter oven removes more water, but the sheets respond differently',
        f'The hotter setting removed more water by oven exit in **{same} of {len(diff)} model comparisons**. '
        f'The difference ranged from {min(diff):.1f} to {max(diff):.1f} g. '
        f'The most uncertain part is where that water came from. '
        'The model permits steam to escape from any depth and has no measured transfer rate for a sauce against a fresh egg sheet.',
        'These are deterministic comparisons of simulated materials. Several cases share the same control or differ only in numerical settings. '
        'The count measures consistency across the selected changes. It supplies no probability or confidence interval. '
        '**No food safety, flavour or suitability for consumption can be inferred.**',
        '![Mean temperature and net water loss in the paired study](heat.svg)',
        '## Read the experiment',
        f'The reference begins with {1000*a["start_kg"]:.1f} g in 21 layers. Five unboiled sheets separate portions of prepared ragù, béchamel and grated curd. '
        'A 300 × 200 mm stainless base begins at 22 °C. Each run has 30 simulated minutes in the oven and 15 minutes in the room, with the base attached. '
        'The heat capacity of each cell weights its contribution to the temperature mean. Sheet water is the water mass divided by current sheet mass.',
        '| Oven | Stage | Mean °C | Water lost, g | First sheet water | Third sheet water | Depth, mm |\n'
        '|---|---|---:|---:|---:|---:|---:|\n' +
        '\n'.join(f'| {v["settingC"]:.0f} °C | {label} | {v[s+"_meanC"]:.2f} | {1000*v[s+"_netEvapKg"]:.1f} | '
                    f'{v[s+"_sheet1_water"]:.1%} | {v[s+"_sheet3_water"]:.1%} | {v[s+"_depthMm"]:.2f} |'
                    for v in (a,b) for s,label in (('start','Assembly'),('exit','Oven exit'),('end','After rest'))),
        f'At 180 °C, sheet 1 reached a sampled maximum of {low_peak:.2f}% water at {tm//60} min {tm%60} s, '
        f'then fell below its starting fraction by removal. At 160 °C it finished baking above its starting fraction. '
        'This local reversal is more sensitive to exchange and movement assumptions than the sign of the overall loss difference.',
        '![Water histories and inventories by material](water.svg)',
        f'During the hotter run’s rest, all five sheets together gained **{material_gain:.1f} g of water** while the entire stack lost another **{net_loss:.1f} g**. '
        'Individual water inventories are net changes. They do not determine which water molecules crossed each boundary. '
        f'The third sheet reached its highest sampled temperature {a["peakSheet3S"]-a["bakeS"]:.0f} s after removal. '
        f'The increase from removal was only {a["peakSheet3C"]-a["exit_sheet3_tempC"]:.2f} °C. Treat its timing as approximate.',
        '![Recorded 1D sections for temperature and water at assembly, oven exit and after rest](section.svg)',
        'Each band is a finite volume in a one-dimensional interior column. Width is illustrative. '
        'There are no lateral gradients, edge heat fluxes, knife mechanics, simulated collapse under a cut or predictions of how the filling would flow.',
        '## Which conclusions depend on the model?',
        f'**Sheet uptake depends on the liquid pathway.** With liquid mobility set to zero, sheet 3 left the oven at {change("immobile"):.2f}% water. '
        f'At one tenth, nominal and ten times the assumed mobility it reached {change("slow"):.2f}%, {change("reference"):.2f}% and {change("fast"):.2f}%. '
        'The published diffusivity of a cooked noodle does not fix the mobility of a layered mixture. Gas transport and venting remain active wherever the model permits them.',
        f'**Fixed geometry can hide a volume inconsistency.** Its peak estimated condensed occupancy was {selected["fixed"]["peakOccupancy"]:.3f}, '
        f'against {a["peakOccupancy"]:.3f} in the moving reference. A ratio above one means the volume inferred from constituent reference densities '
        'exceeds the prescribed local volume. The solver assigns zero gas porosity there. Even the moving stack has a mismatch between the bulk density convention and the porous transport calculation. '
        'Treat layer thickness and transport across these interfaces as provisional.',
        '![Change at oven exit under twenty input and numerical perturbations](sensitivity.svg)',
        'All shifts in this figure compare the primary runs with the 180 °C reference. The alternative 160 °C run accompanies each trial. '
        'The 25-minute bake compares two different exit times. Shortening the later rest should have no effect on an earlier oven-exit observation. '
        'Holding the sauces changes their temperatures and chemical histories. Changing roller gap changes sheet mass at a fixed footprint. '
        'The two mesh variants also use a 0.25 s step. Compare against the 0.25 s trial to isolate resolution.',
        '## Numerical checks and limits',
        f'Refining from 62 cells at 0.5 s to 248 cells at 0.25 s shifted the hotter exit mean by '
        f'{signed(selected["grid4"]["exit_meanC"]-a["exit_meanC"],3)} °C. '
        f'The largest layer-mean temperature difference was {signed(highest["largestSignedDifference"])} °C in the top layer at {highest["second"]} s. '
        f'That layer’s largest water difference was {signed(100*wet["largestSignedDifference"])} percentage points at {wet["second"]} s. '
        f'Reducing only the time step to 0.125 s shifted the exit mean by {signed(selected["quarter"]["exit_meanC"]-a["exit_meanC"],5)} °C. '
        '**Local surface histories remain sensitive to spatial resolution.** Agreement of averages cannot establish local convergence.',
        f'The independent CSV audit checked {n:,} cell observations across {2*len(trials)} trajectories. '
        f'Maximum absolute residuals were {residual("massKg"):.3g} kg in total mass, {residual("waterKg"):.3g} kg in water '
        f'and {residual("combinedJ"):.3g} J in food plus base energy. '
        'The checks include the 21 layers, local dry inventories, external vapour transfers, occupancy, thermal history bounds and every input digest in each recording manifest. '
        'They verify arithmetic with the recorded quantities. They cannot establish physical accuracy.',
        f'**Two apparent vapour anomalies.** In the zero-liquid-mobility pair, {flagged} ten-second intervals had a ratio of net energy to net vapour mass outside the one-way range. '
        'A separate run of LayeredDiagnostic with the --vapour option resolved opposing gross transfers. '
        'At 1830–1840 s in the 180 °C protocol the model vented 2.984 mg of steam while 2.978 mg condensed. '
        'At 1820–1830 s in the 160 °C protocol 4.562 mg escaped and 3.518 mg condensed. Gross outgoing enthalpy stayed inside its allowed envelope. '
        'Net mass close to zero is a poor denominator for a specific enthalpy.',
        'The first measurements to seek are dish heat flux, top and interior temperature histories, pasta and filling moisture by depth and total water loss. '
        'Test the same initial loads, geometry, heating and rest schedules before fitting interfacial transfer or drawing conclusions about a physical dish.',
        '## Evidence and reproduction',
        '* [Comparison table](comparison.csv) contains both settings for every trial. Prefixes start, exit and end denote assembly, removal and end of rest. '
        'Mass is in kilograms, temperature in °C, time in seconds and depth in millimetres. Water and starch transformation values are fractions.\n'
        '* [Layer histories](layer-history.csv) give reference layer averages at 10 s intervals. Repeated meanC and netEvapKg are whole-stack values. '
        'The column tempC is the corresponding layer mean. Gelatinisation is weighted by starch mass and set to zero for layers with no starch.\n'
        '* [Audit and settings](checks.json) identifies each source manifest by SHA-256. Comparisons use matched times and layer positions, with equal weight per layer and time in RMS. '
        'See lasagne/Layers.md in the research checkout for equations, source references and the additional per-step diagnostic.',
        'With the reference recording in RUN_ROOT/reference and the matrix in RUN_ROOT/variants, use fresh output directories from the project root.',
        '```sh\npython3 -B lasagne/compare.py RUN_ROOT RESULTS\n```',
        'Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.']
    (out/'Findings.md').write_text('\n\n'.join(lines)+'\n',encoding='utf-8')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('root',type=Path)
    parser.add_argument('out',type=Path)
    args = parser.parse_args()
    if args.out.exists():
        parser.error('Choose a new output directory')
    trials, recorded, checks = read(args.root)
    out = args.out
    out.mkdir()
    thermal(out,trials,recorded)
    water(out,trials,recorded)
    sensitivity(out,trials)
    section(args.root,out)
    findings(out,trials,recorded,checks)
    write_history(out,recorded)
    write_csv(out/'comparison.csv',[run for pair in trials.values() for run in pair.values()])
    (out/'checks.json').write_text(json.dumps(checks,allow_nan=False,sort_keys=True,indent=2)+'\n',encoding='utf-8')
    manifest = ''.join(f'{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.name}\n' for p in sorted(out.iterdir()))
    (out/'SHA256SUMS').write_bytes(manifest.encode('ascii'))
    print(f'Checked {2*len(trials)} trajectories and recorded {len(manifest.splitlines())} products.')


if __name__ == '__main__':
    main()
