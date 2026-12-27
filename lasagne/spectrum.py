"""Small-strain constitutive comparison. Positive Maxwell spectra and one critical gel.
Table 1 and Figure 1b, © 2026 Berkay Berk, Şelale Öncü Glaue and Sevcan Ünlütürk.
https://doi.org/10.17113/ftb.64.02.26.9220 • CC BY 4.0 • https://creativecommons.org/licenses/by/4.0/
Table fits sampled, markers digitised, units converted and models compared.
See Frequency-data.md for the reconstruction and attribution to keep with derived data.
No change to the recipe, the rendering source, or the single-mode control.
"""
import csv, math, sys, json, itertools
from pathlib import Path
from math import log, cos, sin, pi, sqrt, exp, fsum
from rheology import ratio
OMEGA=tuple(10**(j/40) for j in range(-40,41))
# Dimensioned consistency factors use Pa and seconds. Frequency in rad/s.
FIT=(36000.,.277,17000.,.18)
def curve(w,p=FIT):
    if isinstance(p,dict):return p[w]
    return p[0]*w**p[1],p[2]*w**p[3]
def kernel(w,tau):
    if tau=="spring":return 1.,0.
    x=w*tau
    return x*x/(1+x*x),x/(1+x*x)
def model(w,m):
    if 'alpha' in m:
        a=m['alpha'];g=m['strength']*w**a
        return g*cos(pi*a/2),g*sin(pi*a/2)
    terms=[kernel(w,t) for t in m['tauS']]
    return tuple(fsum(g*f[i] for g,f in zip(m['moduliPa'],terms)) for i in range(2))
def solve(matrix,vector):
    """Pivoted elimination for tiny column-normalised systems."""
    n=len(vector)
    a=[list(row)+[v] for row,v in zip(matrix,vector)]
    for i in range(n):
        j=max(range(i,n),key=lambda k:abs(a[k][i]))
        a[i],a[j]=a[j],a[i]
        if abs(a[i][i])<1.e-12: raise ArithmeticError('singular active basis')
        a[i]=[x/a[i][i] for x in a[i]]
        for k in range(n):
            if k==i:continue
            c=a[k][i]
            a[k]=[x-c*y for x,y in zip(a[k],a[i])]
    return [row[-1] for row in a]
def dot(a,b):return fsum(x*y for x,y in zip(a,b))
def nnls(columns):
    """Enumerate faces of the positive cone, check optimality also for excluded modes."""
    n=len(columns)
    norm=[sqrt(dot(c,c)) for c in columns]
    if not (1<=n<=10 and min(norm)>0):raise ValueError('bad basis')
    z=[[v/b for v in c] for c,b in zip(columns,norm)]
    gram=[[dot(c,d) for d in z] for c in z]
    rhs=list(map(fsum,z))
    for size in range(n,0,-1):
        for active in itertools.combinations(range(n),size):
            x=solve([[gram[i][j] for j in active] for i in active],[rhs[i] for i in active])
            if min(x)<0:continue
            padded=[0.]*n
            for i,s in zip(active,x):padded[i]=s
            grad=[dot(g,padded)-r for g,r in zip(gram,rhs)]
            if min(grad)<-1e-9:continue
            if any(abs(grad[j])>1e-9 for j in active):raise ArithmeticError('stationarity')
            return [v/y for v,y in zip(padded,norm)]
    raise ArithmeticError('NNLS failed')
def spectrum(w,times,p=FIT):
    cols=[[f/y for x in w for f,y in zip(kernel(x,t),curve(x,p))] for t in times]
    return dict(tauS=list(times),moduliPa=nnls(cols))
def score(w,m,p=FIT):
    e=[(f/y-1) for x in w for f,y in zip(model(x,m),curve(x,p))]
    return sqrt(dot(e,e)/len(e))
def one_parameter(w,make,low,high,p):
    # Locate minimum by a global scan and refine within the two neighbouring intervals.
    h=(high-low)/100
    x=min(range(101),key=lambda j:score(w,make(low+h*j),p))
    a=max(low,low+h*(x-1));b=min(high,low+h*(x+1))
    for _ in range(55):
        l=(2*a+b)/3;r=(a+2*b)/3
        if score(w,make(l),p)<score(w,make(r),p):b=r
        else:a=l
    return make((a+b)/2)
def gel(w,a,p):
    col=[x**a*u/y for x in w for u,y in zip((cos(pi*a/2),sin(pi*a/2)),curve(x,p))]
    return dict(alpha=a,strength=fsum(col)/dot(col,col))
GRID=(.01,.1,1.,10.,100.)
def candidates(w,p=FIT):
    return {'original':spectrum(w,[1.5/log(2)],p),
            'freeSingle':one_parameter(w,lambda t:spectrum(w,[exp(t)],p),log(.001),log(1000),p),
            'criticalGel':one_parameter(w,lambda a:gel(w,a,p),.001,.999,p),
            'solid':one_parameter(w,lambda t:spectrum(w,[exp(t),'spring'],p),log(.001),log(1000),p),
            'plateau':spectrum(w,[.01,.1,1.,10.,'spring'],p),
            'three':spectrum(w,GRID[1:-1],p),
            'five':spectrum(w,GRID,p),
            'nine':spectrum(w,[10**(i/2) for i in range(-4,5)],p)}
def metrics(w,m,p=FIT):
    pairs=[model(x,m) for x in w]
    est=[(a/c-1,b/d-1,(a/b)/(c/d)-1) for (a,b),(c,d) in zip(pairs,map(lambda x:curve(x,p),w))]
    return [100*score(w,m,p),*[100*sqrt(dot(g,g)/len(w)) for g in zip(*est)],
            100*max(abs(v) for row in est for v in row[:2]),sum(a>b for a,b in pairs)]
def table(path,fields,data):
    with path.open('x',newline='') as f:
        w=csv.writer(f,lineterminator='\n')
        w.writerow(fields.split());w.writerows(data)
def run(out):
    out.mkdir()
    allmodels=candidates(OMEGA)
    stats='bothRMSpercent storageRMSpercent lossRMSpercent ratioRMSpercent worstModulusPercent storageDominantCount'
    table(out/'metrics.csv','model '+stats,([name]+metrics(OMEGA,m) for name,m in allmodels.items()))
    (out/'coefficients.json').write_text(json.dumps(allmodels,indent=2)+'\n')
    table(out/'frequencies.csv','omegaRadS fitStoragePa fitLossPa fitRatio model storagePa lossPa ratio',
          ([x,*curve(x),ratio(x),name,*model(x,m),model(x,m)[0]/model(x,m)[1]]
           for x in OMEGA for name,m in allmodels.items()))
    checks=[]
    for band in range(5):
        # Five non-overlapping consecutive logarithmic blocks. Refit without each block.
        test=OMEGA[16*band:(16*(band+1) if band<4 else 81)]
        train=tuple(x for x in OMEGA if x not in test)
        for name,m in candidates(train).items():
            checks.append([band,name,test[0],test[-1],len(train),len(test),*metrics(test,m)])
    table(out/'withheld.csv','block model low high ntrain ntest '+stats,checks)
    # Vary one summary coefficient by its printed uncertainty, no covariance assumed.
    stress=[]
    for k,err in enumerate((6000,.001,3000,.02)):
        for sign in (-1,1):
            p=list(FIT);p[k]+=sign*err
            m=spectrum(OMEGA,GRID,p)
            stress.append([k,sign,p[k],score(OMEGA,allmodels['five'],p)*100,score(OMEGA,m,p)*100,*m['moduliPa']])
    table(out/'sensitivity.csv','parameter offset newValue frozenRMSpercent refitRMSpercent G1Pa G2Pa G3Pa G4Pa G5Pa',stress)
    # Compare indistinguishability of long and short modes outside the measured band.
    data=[]
    for grid in (GRID, (.001,.1,1.,10.,1000.), (.03,.1,1.,10.,30.),tuple(10**(i/2) for i in range(-4,5))):
        m=spectrum(OMEGA,grid)
        data.append([len(grid),grid[0],grid[-1],score(OMEGA,m)*100,sum(m['moduliPa']),
                     *[sum(g*exp(-t/u) for g,u in zip(m['moduliPa'],grid)) for t in (1,30,300)]])
    table(out/'tails.csv','modes minTau maxTau RMSpercent G0Pa G1sPa G30sPa G300sPa',data)
    table(out/'spectrum.csv','tauS modulusPa',zip(GRID,allmodels['five']['moduliPa']))

    table(out/'single.csv','tauS modulusPa',zip(allmodels['original']['tauS'],allmodels['original']['moduliPa']))
    table(out/'spectrum9.csv','tauS modulusPa',zip(allmodels['nine']['tauS'],allmodels['nine']['moduliPa']))
    density=[]
    for n in (20,40,80):
        fit=tuple(10**(i/n) for i in range(-n,n+1))
        for name,m in candidates(fit).items():
            density.append([name,len(fit),*metrics(OMEGA,m)])
    table(out/'density.csv','model nfit '+stats,density)
    marker_study(out,allmodels,stats)
    # Deliberate transfer challenge. Table 3, C-27. No calibration or new scale.
    w=2*pi*1.08
    table(out/'transfer.csv','model omegaRadS predictedStoragePa predictedLossPa storageBiasPercent lossBiasPercent ratioBiasPercent',
          ([name,w,a,b,100*(a/188000-1),100*(b/72000-1),100*(a/b*72/188-1)] for name,m in allmodels.items()
           for a,b in [model(w,m)]))
    # The fits may make tails look determinate. Vary their locations on the denser grid too.
    tail9=[]
    for lo,hi in ((.01,100.),(.001,100.),(.03,100.),(.01,45.),(.01,1000.),(.01,'spring')):
        grid=[lo]+[10**(i/2) for i in range(-3,4)]+[hi]
        m=spectrum(OMEGA,grid)
        tail9.append([lo,hi,score(OMEGA,m)*100,sum(m['moduliPa']),
                 *[fsum(g*(1 if u=='spring' else exp(-t/u)) for g,u in zip(m['moduliPa'],grid)) for t in (.01,1,30,300)]])
    table(out/'tails9.csv','minTau maxTau RMSpercent G0Pa G10msPa G1sPa G30sPa G300sPa',tail9)

# Adapted by graph reading from Berk et al., Fig. 1b, doi:10.17113/ftb.64.02.26.9220
# https://creativecommons.org/licenses/by/4.0/ . See Frequency-data.md for exact raster and scale.
STORAGE=(1725,1695.5,1675,1657,1640.5,1626,1613.5,1601,1589.5,1579,1568.5,
         1559,1548.5,1539,1529.5,1520,1511,1501,1491,1482,1472.5)
LOSS=(1782,1773,1764.5,1758.5,1753,1749,1742.5,1738,1731.5,1725,1719,1712,
      1703.5,1695.5,1686.5,1678,1668.5,1659,1648.5,1638,1627.5)
def marker_pa(y):return 1.e5*10**((1390.5-y)/419.5)
def marker_study(out,models,stats):
    w=OMEGA[::4]
    if len(w)!=len(STORAGE) or len(w)!=len(LOSS):raise ValueError("Incomplete marker set")
    points={x:(marker_pa(a),marker_pa(b)) for x,a,b in zip(w,STORAGE,LOSS)}
    table(out/'markers.csv','omegaRadS storagePa lossPa storageY lossY',
          ([x,*points[x],a,b] for x,a,b in zip(w,STORAGE,LOSS)))
    fixed=[];bands=[];predictions=[];summary=[];residuals=[]
    for name,m in models.items():
        y=metrics(w,m,points)
        # Bounds over independent vertical offsets within ±3 pixels, with fixed model.
        low=[];high=[]
        for x,a,b in zip(w,STORAGE,LOSS):
            pred=model(x,m)
            for channel,(f,centre) in enumerate(zip(pred,(a,b))):
                lo,hi=marker_pa(centre+3),marker_pa(centre-3)
                diffs=(abs(f/lo-1),abs(f/hi-1))
                low.append(min(diffs) if f<lo or f>hi else 0.)
                high.append(max(diffs))
                residuals.append([name,x,channel,f,marker_pa(centre),lo,hi,100*(f/marker_pa(centre)-1)])
        fixed.append([name,*y,*[100*sqrt(dot(g,g)/len(g)) for g in (low,high)]])
    table(out/'figure.csv','model '+stats+' bestReadingRMSpercent worstReadingRMSpercent',fixed)
    table(out/'deviations.csv','model omega channel predictionPa markerPa lowPa highPa errorPercent',residuals)
    # Stress-test the candidate families using plotted markers alone. No Table 1 fits in any fold.
    for band in range(5):
        test=w[4*band:4*(band+1) if band<4 else 21]
        train={x:points[x] for x in w if x not in test}
        for name,m in candidates(tuple(train),train).items():
            bands.append([band,name,test[0],test[-1],len(train),len(test),*metrics(test,m,points)])
            for x in test: predictions.append([band,name,x,*points[x],*model(x,m)])
    for name in models:
        rows=[r for r in predictions if r[1]==name]
        if [row[2] for row in rows]!=list(w):raise ValueError('Incomplete holdout')
        e=[(a/c-1,b/d-1,(a/b)/(c/d)-1) for _,_,_,c,d,a,b in rows]
        summary.append([name,100*sqrt(fsum(a*a+b*b for a,b,_ in e)/(2*len(e))),
                        *[100*sqrt(dot(g,g)/len(e)) for g in zip(*e)],
                        100*max(abs(v) for row in e for v in row[:2]),sum(a>b for *_,a,b in rows)])
    table(out/'markerBlocks.csv','block model low high ntrain ntest '+stats,bands)
    table(out/'predictions.csv','block model omega actualStoragePa actualLossPa predictedStoragePa predictedLossPa',predictions)
    table(out/'markerPooled.csv','model '+stats,summary)
if __name__=='__main__':run(Path(sys.argv[1]))
