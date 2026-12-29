"""Through-depth continuum check for static, perfectly joined, uniform layers."""
from math import exp, pi, sin, cos
import csv
import sys

from pathlib import Path as File

sys.path.insert(0, str(File(__file__).resolve().parent))
from paths import AREA, BATH, CAP, CV, K, START, Path, check


def slab(gap_um, t, terms):
    h=gap_um*1e-6
    delta=AREA*h*CV/CAP
    u=t*K/(CV*h*h)
    top=bulk=0.
    for n in range(terms):
        lo=n*pi
        hi=lo+.5*pi
        for _ in range(60):
            z=(lo+hi)/2
            if (-1)**n*(z*sin(z)-delta*cos(z))>0:
                hi=z
            else:
                lo=z
        mode=4*exp(-u*z*z)/(2*z+sin(2*z))
        top+=sin(z)*mode
        bulk+=2*sin(z/2)**2/z*mode
    return BATH-(BATH-START)*top,BATH-(BATH-START)*bulk


if __name__=="__main__":
    writer=csv.writer(sys.stdout,lineterminator="\n")
    writer.writerow("gap_um,time_s,slab_lid_C,slab_mean_C,lumped_lid_C,lumped_mean_C,lid_bias_K,layer_bias_K".split(","))
    for gap in (80,125,200,300,400,500):
        for t in (.06,1.,12.):
            x,y=slab(gap,t,32)
            p,q=slab(gap,t,64)
            check(max(abs(p-x),abs(q-y))<1e-10,"spectral truncation")
            check(START<=x<=y<=BATH,"passive bounds")
            a,b=Path("",gap_um=gap).solve(t)[2:4]
            writer.writerow([gap,t]+[f"{v:.10g}" for v in (x,y,a,b,a-x,b-y)])
