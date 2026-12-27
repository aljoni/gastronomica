from math import isclose,pi,sqrt,cos,radians
import csv,re,statistics,pathlib
import sys
p=pathlib.Path
root=p(sys.argv[1])
observations={(r['fryC'],r['coolingS']):r for r in csv.DictReader(open('kitchen/observations.csv'))}
rows=list(csv.DictReader(open(root/'traces.csv')))
summary=list(csv.DictReader(open(root/'summary.csv')))
cases={}
for name,params in re.findall('new Case\\("([^"]+)",([^)]*)',p('kitchen/Crust.java').read_text()):
    cases[name]=[{'tube':3.75e-12,'high':12e-15,'low':2e-15}[w] if w in ('tube','high','low') else float(w) for w in map(str.strip,params.split(','))]
assert len(cases)==18 and len(summary)==54 and len(rows)==324
for row in rows:
    k,phi,cover,d,r,theta,supply,visc,gamma=cases[row['case']]
    t=float(row['coolingS'])
    obs=observations[row['fryC'],row['coolingS']]
    pcap=2*gamma*0.001*max(cos(radians(theta)),0)/(r*1e-6)
    depth=min(d,supply*1e-3/phi,sqrt(2*k*pcap*t/(phi*visc*.001))*1e3)
    oilVol=depth*phi*cover*pi*(5.5-d)
    frac=100*oilVol/(pi*2.75**2)
    assert abs(frac-float(row['predictedPct']))<1e-9
    assert abs(float(row['remainingDonorMg'])+float(row['absorbedMg'])-.854*cover*pi*(5.5-d)*supply*1e-3)<2e-9
    assert abs(float(row['absorbedMg'])-oilVol*.854)<1e-9
    assert abs(float(obs['oilPct'])-frac+float(row['errorPp']))<1e-9
for row in summary:
    sub=[r for r in rows if r['case']==row['case'] and r['fryC']==row['fryC']]
    assert len(sub)==6 and len(set(r['coolingS'] for r in sub))==6
    assert abs(statistics.mean(float(x['errorPp']) for x in sub)-float(row['biasPp']))<1e-9
    assert abs(sqrt(statistics.mean(float(x['errorPp'])**2 for x in sub))-float(row['rmsePp']))<1e-9
print('Independent check of 324 points and 54 paired scores passed.')
