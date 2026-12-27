"""Frames refer only to integer second recordings. A=down until t=240. B=down until 480."""
import csv,math,pathlib
timeline=[]
def add(shot,duration,src,lo,hi,cam,to,mode=0,transition=None,lens=3,send=.85,shade=.85,top=.18,full=0):
    start=len(timeline)
    n=round(60*duration)
    for j in range(n):
        u=j/(n-1)
        sat=lambda x:max(0,min(x,1))
        smooth=lambda x:sat(x)**2*(3-2*sat(x))
        ease=.55*u+.45*smooth(u)
        settings=[round(x+(y-x)*ease,6) for x,y in zip(cam,to)]
        f=start+j
        tick=round(lo+(hi-lo)*u)
        a=b=mode;mix=0
        if transition:
            m,begin,width=transition
            mix=smooth((j/60-begin)/width)
            b=m
            if mix==1:a=m;mix=0
        alpha=smooth((j-4)/27)*smooth((n-j-1)/25)
        if shot=='open': alpha=smooth((j-44)/60)*smooth((n-1-j)/47)
        exposure=smooth(f/63)
        if shot=='credits':exposure*=smooth((n-j-1)/69)
        if src=='pair':assert a==b
        timeline.append([f,shot,start,start+n,src,tick,send,*settings,lens,a,b,round(mix,6),shot,
            round(alpha,6),round(exposure,6),shade,round(u,6),full,top])
# aim x y z and focus offset are laboratory millimetres
add('open',6.5,'split',0,0,[-.55,.34,90,-9,27,13,-3],[.13,.62,132,0,24,6,-6],lens=5,send=.05,shade=.47,top=.15,full=1)
add('twins',6,'pair',0,0,[0,1.55,296,0,12,3,0],[0,1.55,263,0,12,3,0],send=.08,top=.61)
add('line',5.5,'split',0,0,[.08,.46,96,-20,25,0,-6],[-.11,.63,85,17,27,0,-3],lens=4.5,send=.15)
add('initial',5.5,'split',0,0,[-.11,.43,177,0,12,0,-4],[.05,.30,165,0,12,0,-4],10,(13,1.1,.85),lens=2,send=.63)
add('pan',6,'pair',1,71,[.065,.36,276,0,11,0,0],[-.08,.30,265,0,9,0,0],send=.96,top=.55)
add('seam',6.5,'split',72,156,[.11,.19,116,1,13,0,-3],[-.095,.13,108,1,14,0,-2],11,lens=1,send=.64)
add('front',6,'split',157,225,[-.10,.19,110,12,13,0,-3],[.02,.13,104,19,14,0,-2],13,lens=1,send=.56)
add('before',4,'split',226,239,[.06,1.22,212,0,13,3,-8],[0,1.52,189,0,16,2,-9],lens=3,send=.94)
add('after',4,'split',240,240,[0,1.52,189,0,16,2,-9],[-.135,1.14,167,0,15,4,-8],lens=3,send=.98)
add('colour',7,'split',240,292,[.11,.54,103,-24,25,12,-4],[-.14,.49,94,25,26,12,-1],lens=4.1,send=1)
add('matched',7,'pair',293,372,[.09,.39,272,0,12,0,0],[-.025,.32,256,0,12,0,0],11,send=.57,top=.58)
add('heat',7,'split',373,446,[-.17,.16,111,2,12,1,-4],[.06,.125,102,10,14,0,-1],10,(11,2.25,.94),send=.65)
add('last',4.5,'split',447,479,[.52,.37,103,26,18,29,-3],[.18,.70,142,18,15,11,-6],send=.91,lens=4)
add('board',6,'pair',480,534,[.11,.76,284,0,15,3,0],[-.09,.54,256,0,14,2,0],send=.55,top=.65)
add('rest',9,'split',535,780,[.08,.19,145,2,10,0,-2],[-.065,.18,158,0,8,0,-3],11,send=.39,top=.2)
add('trace',8,'split',780,780,[-.12,.3,193,0,14,2,0],[.18,.49,181,5,13,2,-9],10,lens=6,send=.32,shade=.84,full=1)
add('pocket',7,'split',780,780,[.02,.18,130,16,12,0,-3],[-.08,.12,95,26,14,0,-3],13,lens=1,send=.3,top=.4)
add('end',6.5,'pair',780,780,[-.07,.25,256,0,12,0,0],[.10,.32,275,0,13,2,0],10,send=.26,top=.62)
add('credits',8,'split',780,780,[.10,.32,183,0,13,2,-3],[.21,.54,232,0,12,2,-6],10,lens=5,send=.26,shade=.82,full=1)
with open('edit.csv','w') as f, open('shotlist.csv','w') as g:
    w=csv.writer(f,lineterminator='\n')
    w.writerow('frame,shot,start,end,src,tick,send,yaw,pitch,d,x,y,z,bias,aperture,a,b,mix,card,alpha,expose,shade,drift,full,top'.split(','))
    w.writerows(timeline)
    r=csv.writer(g,lineterminator='\n')
    r.writerow(['shot','firstFrame','endExclusive','source','firstTick','lastTick','seconds'])
    for i,s,lo,hi,src,t,*_ in timeline:
        if i==lo:r.writerow([s,lo,hi,src,t,timeline[hi-1][5],(hi-lo)/60])
ticks=[r[5] for r in timeline]
assert sorted(set(ticks))==list(range(781)) and ticks==sorted(ticks)
print(len(timeline),'frames',len(timeline)/60,'seconds')
