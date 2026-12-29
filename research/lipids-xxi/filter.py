import csv,math,sys
roots=[]
for j in range(32):
    a,b=j*math.pi,(j+.5)*math.pi
    for _ in range(60):
        x=(a+b)/2
        if x*math.tan(x)<1:a=x
        else:b=x
    roots.append(x)
u=1-sum((math.sin(x)/x)**2/(.5+math.sin(2*x)/(4*x))*math.exp(-x*x*.1) for x in roots)
print('series U',format(u,'.10g'))
errors=[]
for r in csv.DictReader(sys.stdin):
    d={k:float(v) for k,v in r.items()}
    errors.append(abs(u-d['U']))
    ratio=d['peak_m_s']/(4000/3e9)
    assert 0<ratio<1 and d['dp_Pa']<1e-7 and d['dm_kg']<1e-12
    assert d['base_Pa']<d['hold_base_Pa']<d['hold_top_Pa']<d['top_Pa'] and d['hold_dm_kg']==0
    print(r['n'],'error %.9g peak ratio %.9g'%(errors[-1],ratio))
assert len(errors)==4 and errors[-3]>errors[-2]>errors[-1] and errors[-1]<.001 and ratio>.99
