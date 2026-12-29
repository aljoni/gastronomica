"""Falsification checks on Gerlei et al. 2024 (CC BY 4.0), Tables 3,4,6 and Methods.
Reported +/- are used as scales, never as independent confidence limits.
"""
import csv, json, itertools, math
from pathlib import Path

rows = list(csv.reader(Path(__file__).with_name("material.csv").open()))[1:]
a,b,y = [[list(map(float,r[1:6])) for r in rows if r[0]==name] for name in ("AMF","AMF41","Blend")]
result = dict(blend=[], kinetics={}, conversion_J_g={})
for A,B,Y in zip(a,b,y):
    assert A[0]==B[0]==Y[0]
    bound = .2768*A[1]+.1208*B[1]
    conservative = min((wa-rad)*(A[1]-A[2]) + (wb-rad)*(B[1]-B[2])
                       for wa,wb,rad in [(.2768,.1208,.00005),(.28,.12,.005)])
    result["blend"].append(dict(C=A[0],dairy_floor_pct=bound,observed_pct=Y[1],
                                gap_pp=bound-Y[1],box_gap_pp=conservative-Y[1]-Y[2]))
for name,n,k,dk,printed in [('AMF',2.30,1.99e-3,5e-6,22.58),('AMF41',2.38,8.53e-4,5e-7,8.00),
                            ('DMG',4.,1.07e-7,5e-10,37.58),('Blend',2.22,7.99e-3,5e-6,10.63)]:
    def half(n,k):
        return (math.log(2)/k)**(1/n)
    result['kinetics'][name]=dict(n=n,k=k,t50_min=half(n,k),reported_min=printed,
        rounded_box=[half(n+.005,k+dk),half(n-.005,k-dk)],X_at_reported=-math.expm1(-k*printed**n))
for name,points in [('AMF',a),('AMF41',b)]:
    H,dH=map(float,next(row[6:] for row in rows if row[0]==name))
    def scale(p,q,h,u,v,x,z):
        return (H+h*dH)*(p[3]+u*p[4]-q[3]-v*q[4])/(p[1]+x*p[2]-q[1]-z*q[2])
    result["conversion_J_g"][name]=[]
    for p,q in zip(points,points[1:]):
        corners=[scale(p,q,*s) for s in itertools.product((-1,1),repeat=5)]
        result["conversion_J_g"][name].append([scale(p,q,0,0,0,0,0),min(corners),max(corners)])
print(json.dumps(result, indent=2, sort_keys=True))
