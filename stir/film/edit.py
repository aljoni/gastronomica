"""Locked camera and evidence timelines. Tick is physical time in seconds."""
from pathlib import Path
from math import cos,pi
import csv,os
os.chdir(Path(__file__).resolve().parent)
def ease(t):return .5-.5*cos(pi*min(1,max(0,t)))
def edit(name):
    egg=name=='egg'
    table=[];shots=[]
    def shot(label,secs,src,t0,t1,cam,final,a=0,b=None,shade=.68,top=.21,snd=.68,full=0,ap=1.65):
        start=len(table);n=round(secs*60)
        shots.append([label,start,start+n,src,t0,t1,secs])
        for j in range(n):
            r=j/(n-1); q=.42*r+.58*ease(r)
            yaw,pitch,d,x,y,z=[lo+(hi-lo)*q for lo,hi in zip(cam,final)]
            tick=t0+(t1-t0)*r
            blend=0 if b is None else ease((r-.24)/.25)
            alpha=ease(j/27)*ease((n-1-j)/23)
            expose=1
            if label=='open':
                expose=ease(j/58); alpha=ease((j-25)/53)*ease((n-1-j)/46)
            if label=='credits':
                expose=ease((n-1-j)/65);alpha=ease(j/44)*ease((n-1-j)/51)
            table.append([start+j,label,start,start+n,src,round(tick,7),snd,yaw,pitch,d,x,y,z,0,ap,a,a if b is None else b,blend,label,alpha,shade,r,expose,full,top])
    end=240 if egg else 318
    shot('open',6,'still',0,0,(-.63,.35,151,0,5,16),(-.36,.53,188,0,4,12),shade=.65,top=0,snd=.25,full=1,ap=2.2)
    shot('raw',5,'still',0,3.4,(.05,1.52,348,0,5,5),(.21,1.39,309,0,5,7),snd=.48)
    shot('edge',5,'pulse',3.55,6.45,(-.19,.56,222,-34,4,9),(.11,.47,188,27,4,10),snd=.77)
    shot('foot',5,'often',7.86,10.28,(-.38,1.47,305,0,5,5),(-.12,1.54,314,0,5,6),0,8,snd=.8)
    shot('early',5,'often',19.5,26.6,(.2,.40,154,8,5,14),(.41,.57,174,-2,5,8),0,4 if egg else 5)
    shot('pulse',5,'pulse',50.6,55.5,(-.22,.83,252,0,5,6),(.01,.74,225,0,5,9),snd=.8)
    shot('heat',6,'pair',74,86,(-.14,1.5,392,0,4,9),(.07,1.51,371,0,4,9),1,top=.49,snd=.72)
    if egg:
        shot('bonds',6,'pulse',98,105,(.02,.56,192,-14,5,12),(.23,.49,161,4,4,14),0,6,snd=.88)
        shot('primary',5,'pair',120,120,(.15,1.31,372,0,5,6),(.25,1.46,362,0,5,7),0,top=.53,snd=.49)
        shot('clump',5,'often',155.6,158.6,(.22,.74,226,4,5,3),(-.01,.84,241,0,5,7),0,7,snd=.85)
        shot('macro',5,'often',200.1,202.85,(.2,.27,108,-1,5,30),(.42,.31,119,3,5,26),ap=2.3,snd=.91)
    else:
        shot('bonds',6,'pulse',99.4,103.6,(-.24,.87,261,0,4,10),(.05,1.14,288,0,4,8),0,7,snd=.85)
        shot('primary',5,'often',148,154,(.45,.62,189,8,5,20),(.25,.85,228,0,5,8),0,3,snd=.88)
        shot('clump',5,'pulse',218,224,(-.15,1.52,337,0,5,2),(.1,1.51,359,0,5,6),0,2,snd=.82)
        shot('macro',5,'often',284.15,286.9,(-1.25,.33,96,3,4,12),(-1.5,.41,102,5,4,5),ap=2.3,snd=.94)
    shot('compare',6,'pair',end,end,(-.2,1.35,391,0,4,6),(-.01,1.47,378,0,4,7),top=.52,snd=.59)
    shot('trace',8,'often',end,end,(.12,.45,149,0,5,10),(.33,.56,166,0,6,14),shade=.81,full=1,top=0,snd=.29)
    shot('verdict',6,'pulse',end,end,(-.4,.47,225,0,6,16),(-.14,.58,270,0,4,12),shade=.82,top=.07,snd=.48)
    shot('credits',8,'still',end,end,(.51,.54,294,0,6,8),(.61,.65,320,0,6,9),full=1,shade=.81,top=0,snd=.16)
    for data,stem,header in [(table,'edit','frame,shot,start,end,src,tick,send,yaw,pitch,d,x,y,z,bias,aperture,a,b,mix,card,alpha,shade,drift,expose,full,top'),(shots,'shots','shot,firstFrame,endExclusive,src,t0,t1,seconds')]:
        with open(stem+'-'+name+'.csv','w') as f:
            f.write(header+'\n'); csv.writer(f,lineterminator='\n').writerows(data)
    print(name,len(table),len(table)/60)
for name in ('mince','egg'):edit(name)
