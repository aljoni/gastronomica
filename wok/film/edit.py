"""Cut list. Camera positions in mm relative to vessel at rest. No simulation callbacks."""
import csv,sys
from pathlib import Path
from math import pi,cos
out=Path(sys.argv[1])
out.mkdir(parents=True,exist_ok=True)
timeline=[]; cuts=[]
def ease(t):return .5-.5*cos(pi*min(1,max(0,t)))
def shot(name,sec,src,t0,t1,cam,end,a=0,b=None,send=.65,full=0,top=.29,shade=.73,ap=1.50):
    first=len(timeline);n=round(sec*60)
    cuts.append([name,first,first+n,src,t0,t1,sec])
    for i in range(n):
        u=i/(n-1);v=.34*u+.66*ease(u)
        tick=t0+(t1-t0)*u
        alpha=ease(i/29)*ease((n-i-1)/23)
        exposure=1
        if name=='open':
            exposure=ease(i/58);alpha=ease((i-16)/56)*ease((n-i-1)/48)
        if name=='credits':
            exposure=ease((n-1-i)/62);alpha=ease(i/42)*ease((n-i-1)/70)
        timeline.append([first+i,name,first,first+n,src,round(tick,8),send,
            *(round(x+(y-x)*v,6) for x,y in zip(cam,end)),0,ap,a,a if b is None else b,
            0 if b is None else ease((u-.29)/.25),name,alpha,shade,u,exposure,full,top])
shot('open',6,'toss',0,4,(-.84,.47,493,0,36,0),(-.57,.69,618,0,41,0),full=1,top=0,shade=.54,send=.24)
shot('steel',6,'toss',4,43,(-.34,.83,591,0,38,2),(-.16,1.46,736,0,58,2),0,1,send=.4)
shot('power',5,'centre|still',43,60,(-.05,1.49,738,0,45,2),(.05,1.54,708,0,48,3),1,top=.48,send=.45)
shot('oil',5,'toss',86,89.98,(.63,.6,289,0,6,24),(.37,1.25,461,0,4,2),0,5,send=.6)
shot('pieces',5,'toss',90,90.12,(.03,1.51,492,0,14,7),(.23,1.39,395,0,16,6),send=.8)
shot('slope',4,'toss',90.12,92.99,(-.21,.48,142,-12,16,8),(.11,.54,173,3,14,6),send=.82,ap=2)
shot('blade',5,'toss',93.02,94.23,(.08,1.31,463,-27,20,9),(.35,.70,252,48,19,8),send=.91)
shot('motion',5,'toss',95.97,97.12,(-.14,.58,524,0,26,1),(.04,.77,422,0,22,8),send=.92)
shot('flight',5,'toss',102.32,102.94,(.12,.84,385,0,22,1),(.24,1.02,407,0,18,2),0,3,send=.80)
shot('return',4,'toss',108.42,109.2,(-.11,.43,162,6,21,0),(.16,.52,191,0,18,10),send=.90,ap=1.1)
shot('thermal',5,'toss',110,148,(.06,1.38,488,0,21,4),(.28,1.47,544,0,24,4),0,2,send=.74)
shot('scrape',5,'toss',165.24,166.15,(-.07,.75,303,-5,20,14),(.22,.51,218,-18,30,8),send=.93)
shot('release',5,'toss',190.16,190.34,(-.16,.80,352,13,19,3),(.02,.96,334,13,20,3),3,send=.79)
shot('water',4,'toss',203,215,(-.15,1.29,444,0,22,4),(.16,1.4,420,0,18,6),0,4,send=.69)
shot('arc',5,'toss',222.29,222.97,(.16,.61,451,0,22,2),(-.13,.73,360,-8,18,3),send=.94,ap=1.3)
shot('compare',6,'still|toss',260,270,(-.19,1.34,540,0,11,6),(.01,1.39,505,0,12,7),2,top=.50,send=.72)
shot('time',6,'still|toss',270,270,(.01,1.39,505,0,12,7),(.13,1.16,475,0,14,8),0,top=.52,send=.69)
shot('trace',8,'toss',270,270,(-.24,.64,188,10,19,5),(.14,.61,157,17,13,2),full=1,top=0,shade=.87,send=.48)
shot('verdict',7,'toss',270,270,(-.49,.475,143,-9,20,14),(-.19,.60,164,6,14,8),full=1,top=0,shade=.72,ap=2,send=.48)
shot('credits',9,'toss',270,270,(.11,.73,471,0,19,9),(.43,.99,645,0,42,4),full=1,top=0,shade=.85,send=.2)
for name,data,keys in [('edit',timeline,'frame shot start end src tick send yaw pitch d x y z bias aperture a b mix card alpha shade drift expose full top'),('shots',cuts,'shot firstFrame endExclusive src t0 t1 seconds')]:
    with open(out/(name+'.csv'),'w',encoding='utf-8') as f:
        c=csv.writer(f,lineterminator='\n');c.writerow(keys.split());c.writerows(data)
assert len(timeline)==6600
print(len(timeline),'frames',len(cuts),'shots')
