"""Reconstruct terminal state from three ODEs without the Java withdrawal implementation."""
import csv,sys
assert __debug__
def rate(y,load,change):
    c,x,z=y
    mass=.0072-x-z
    area=.08*(mass/.36 if change else .02)
    crystal=.0072*(1-.025*(c-10) if c<30 else .5-.02*(c-30))
    slope=.0072*50000*(.025 if c<30 else .02)
    supply=(mass-crystal)*3e-5*max(0,load-3e8*x/900)
    exchange=.06*(x-z)
    return 280*area*(48-c)/(2000*mass+slope),supply-exchange,exchange
def offset(y,d,h):
    return [a+b*h for a,b in zip(y,d)]
def replay(case,n):
    y=[10.,0.,0.]
    dt=1/n
    for i in range(n*120):
        load=0 if (case=='closed' or case=='unload' and i>=60*n) else 1200
        def f(state):
            return rate(state,load,case!='fixed-area')
        u=f(y)
        v=f(offset(y,u,dt/2))
        w=f(offset(y,v,dt/2))
        z=f(offset(y,w,dt))
        y=offset(y,[(a+2*b+2*c+d)/6 for a,b,c,d in zip(u,v,w,z)],dt)
    return y
with open(sys.argv[1]) as stream:
    rows=list(csv.DictReader(stream))
assert len(rows)==4*6*121
for case in ('closed','changing','fixed-area','unload'):
    a=replay(case,256)
    b=replay(case,512)
    errors=[]
    for r in rows:
        if r['protocol']==case and r['t_s']=='120':
            errors.append([abs(float(r[k])-v) for k,v in zip(('temperature_C','cup1_kg','cup2_kg'),b)])
    print(case,'RK4',b,'last refinement', [abs(i-j) for i,j in zip(a,b)], 'split errors',errors[-1])
    assert len(errors)==6 and errors[-1][0]<.004 and max(errors[-1][1:])<4e-7
    assert errors[-1][0]<errors[0][0]/20
print('Largest absolute total energy imbalance (J)',max(abs(float(r['balance_J'])) for r in rows))
