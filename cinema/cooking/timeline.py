#!/usr/bin/env python3
"""The edit decision list. Angles in radians. All times are integer video frames or Lab ticks.
No frame interpolation. The experimental clock and the physical lens are separate tracks."""
import csv,math
N=12288
shots=[]
def shot(first,name,src,a,b,send,cam,cam2,*,via=None,clock=(),modes=(),cards=(),lens=4.0,curve=.52):
    shots.append((first,name,src,a,b,send,cam,cam2,via,clock,modes,cards,lens,curve))
# camera orbit yaw, pitch, radius, aim x,y,z (mm), focus bias (mm).
# Mode 0 is natural, 1/2/3 are temperature/water/material, 4 is support.
# Add 10 for a section. Match the two renders at the same camera and instant.
shot(0,'Embers','steak',0,159,0,[-.87,.45,342,-34,3,53,-14],[-.20,1.25,286,0,0,0,-3],
     cards=[(85,554,'open')],lens=6)
shot(612,'The white','egg',0,67,.78,[-.33,1.5,229,0,6,7,-5],[.13,1.05,152,-7,5,9,-9],
     cards=[(650,1055,'egg')],clock=[(837,17)],lens=2.7)
shot(1104,'Gel','egg',68,136,.86,[-.57,.43,101,-20,6,10,-3],[.12,.28,91,3,5,14,0],
     cards=[(1130,1535,'gel')],lens=5)
shot(1550,'Through the yolk','egg',137,200,.36,[-.09,.32,141,0,1,1,-4],[.15,.22,128,0,3,0,0],
     modes=[(1583,51,10),(1701,48,11),(1920,44,10)],cards=[(1715,1942,'eggHeat')],lens=3)
shot(2040,'Streaks','bacon',0,95,.9,[-.08,1.54,213,-13,2,4,0],[.32,.79,138,9,1,12,-6],
     cards=[(2060,2438,'bacon')],lens=3)
shot(2470,'Left tip','bacon',96,136,.96,[-.08,.16,85,-43,3,22,-4],[.17,.144,71,-39,4,22,0],
     clock=[(2697,119),(2698,120),(2942,126)],cards=[(2542,3038,'lift')],lens=4.5)
shot(3040,'Support','bacon',137,239,.52,[.20,.59,203,0,0,7,0],[-.12,1.34,204,0,0,10,0],
     modes=[(3106,51,4),(3432,45,0)],cards=[(3127,3455,'contact')],lens=2)
shot(3490,'Rendered lipid','bacon',240,359,.86,[-.46,.92,109,-15,2,17,1],[.19,.87,120,15,1,24,-1],
     cards=[(3506,3864,'lipid')],lens=4)
shot(3888,'Two faces','bacon',360,480,.62,[.38,.54,171,0,1,4,0],[.22,.76,192,0,2,7,-5],lens=3.5)
shot(4029,'Butter','steak',160,177,.91,[-.33,.68,93,-47,6,66,-4],[.11,1.07,205,-23,5,41,-4],
     cards=[(4048,4366,'butter')],lens=4)
shot(4381,'Loading','steak',178,437,.93,[.01,1.11,237,-12,8,13,-12],[-.39,.67,185,-4,11,15,-9],
     cards=[(4395,4757,'medium')],lens=3.5)
shot(4777,'Dry comparison','dry',99,259,.65,[.44,1.33,193,0,18,3,-10],[.09,.8,160,0,10,14,-12],
     cards=[(4780,5088,'dry')],lens=3.8)
shot(5106,'Sear','dry',260,345,1,[.28,.65,123,15,22,5,-5],[-.34,.49,106,-7,24,6,-4],lens=4)
shot(5390,'Gradient','dry',346,399,.52,[-.19,.36,161,0,12,2,0],[.18,.19,144,0,12,-3,1],
     modes=[(5410,40,10),(5609,50,11)],cards=[(5629,5887,'steakHeat')],lens=3)
shot(5904,'Rest','dry',400,700,.06,[.12,.28,167,0,13,1,0],[-.12,.48,204,0,10,4,-8],
     modes=[(5904,0,10)],cards=[(5904,6114,'rest')],lens=4)
shot(6118,'An empty hearth','bread',0,59,0,[.026,.24,496,0,33,-22,9],[-.055,.26,316,0,27,1,0],
     cards=[(6151,6555,'oven')],lens=4)
# One unbroken take, through the complete bake. Smooth keyframe tangents.
shot(6813,'Oven spring','bread',60,2159,.1,[-.055,.26,316,0,27,1,0],[.12,.64,212,0,25,4,-12],
     via=[(7340,[-.38,.234,240,2,21,5,-15]),(8047,[-.67,.186,218,0,23,8,-21]),
          (8737,[-.23,.31,217,-2,24,6,-22]),(9365,[.22,.51,223,0,25,5,-13])],
     clock=[(7340,257),(8047,687),(8587,1120),(9365,1725)],
     cards=[(6823,7283,'dough'),(7358,8370,'rise'),(8576,9374,'drying')],lens=3.8)
shot(9590,'Scoring','bread',2159,2159,.08,[.14,.87,146,-17,45,6,-2],[-.29,.58,132,9,44,7,-4],
     cards=[(9600,9905,'loaf')],lens=4.6)
shot(9940,'Crumb','bread',2159,2159,.06,[-.17,.24,222,0,23,-2,-5],[.12,.155,186,0,25,-2,2],
     modes=[(9940,0,10),(10096,42,11),(10340,41,12),(10572,41,13),(10750,43,10)],
     cards=[(10110,10355,'breadHeat'),(10355,10584,'water'),(10584,10792,'set')],lens=2)
shot(10965,'Cooling','bread',2160,2460,0,[.40,.48,213,0,22,4,-12],[-.11,.31,266,0,22,8,-8],
     cards=[(10978,11307,'cool')],lens=4)
shot(11326,'Coda','bread',2460,2460,0,[-.11,.31,266,0,22,8,-8],[-.29,.27,310,0,25,3,-9],
     cards=[(11337,12288,'credits')],lens=6)

def sat(t):return max(0.,min(1.,t))
def smooth(t):t=sat(t);return t*t*(3-2*t)
def fit(keys,t,curve=1):
    # Shape-preserving cubic, harmonic tangent. Ease camera velocity but never reverse local extrema.
    def d(i):return (keys[i+1][1]-keys[i][1])/(keys[i+1][0]-keys[i][0])
    def m(i):
        if i==0 or i==len(keys)-1:return d(0 if i==0 else i-1)*(1-curve)
        x,y=d(i-1),d(i)
        return 0. if x*y<=0 else 2*x*y/(x+y)
    i=next(i for i in range(len(keys)-1) if keys[i+1][0]>=t)
    n,x=keys[i];k,y=keys[i+1];u=(t-n)/(k-n)
    return x+(y-x)*smooth(u)+(k-n)*u*(1-u)*((1-u)*m(i)-u*m(i+1))

with open('edit.csv','w') as f:
    out=csv.writer(f,lineterminator='\n')
    out.writerow('frame,source,index,mix,name,yaw,pitch,distance,x,y,z,focus,lens,modeA,modeB,blend,card,alpha,light,shade,drift,observation'.split(','))
    for j,(first,name,src,a,b,send,c1,c2,via,clock,modes,cards,lens,curve) in enumerate(shots):
        last=(shots[j+1][0] if j+1<len(shots) else N)-1
        cams=[(first,c1)]+(via or [])+[(last,c2)]
        times=[(first,a)]+list(clock)+[(last,b)]
        for frame in range(first,last+1):
            idx=round(fit(times,frame,0))
            cam=[fit([(n,row[i]) for n,row in cams],frame,curve) for i in range(len(c1))]
            ma=mb=0;blend=0.
            for k,w,v in modes:
                if frame<k:break
                if frame>=k+w:ma=mb=v;blend=0.
                else:mb=v;blend=smooth((frame-k)/w)
            card='none'; alpha=drift=0.
            for l,h,key in cards:
                if l<=frame<h:
                    card=key; drift=(frame-l)/(h-l)
                    width=59 if key in ('open','credits') else 28
                    alpha=smooth((frame-l)/width)*smooth((h-frame)/(90 if key=='credits' else width))
            light=(.012+.988*smooth(frame/119))*(1-.87*smooth((frame-11284)/115))*(1-.992*smooth((frame-12158)/129))
            shade=(.46 if card=='open' else .76 if card!='credits' else 0.)*alpha
            line=[frame,src,idx,send,name,*cam,lens,ma,mb,blend,card,alpha,light,shade,drift,"bread-before-2160" if 9589<=frame<10965 else "row"]
            out.writerow([round(x,7) if isinstance(x,float) else x for x in line])
