"""Create the two musical conform maps. Times are experiment seconds within each treatment."""
import csv,sys,math
from pathlib import Path
film=Path(__file__).resolve().parent.parent/'film'
studio=Path(sys.argv[1]);studio.mkdir(exist_ok=True,parents=True)
def smooth(u):return .5-.5*math.cos(math.pi*min(1,max(0,u)))
for name in ['mince','egg']:
    egg=name=='egg'
    last=240 if egg else 318
    with (film/('edit-'+name+'.csv')).open() as f:
        src=csv.reader(f);head=next(src)+['original'];rows=list(src)
    result=[];cuts=[]
    def copy(start,end):
        for i in range(start*60,end*60):
            r=rows[i].copy()
            assert int(r[0])==i
            off=len(result)-i
            for j in [0,2,3]:r[j]=int(r[j])+off
            result.append(r+[i])
    def insert(tag,duration,source,lo,hi,lens,exitLens,mode=0,shade=.62,full=0,gain=.72):
        a=len(result);n=round(duration*60)
        for j in range(n):
            f=j/(n-1); q=smooth(f)*.56+f*.44
            pose=[v+(w-v)*q for v,w in zip(lens,exitLens)]
            tick=round(lo+(hi-lo)*f,7)
            alpha=smooth(j/26)*smooth((n-1-j)/24)
            exposure=1.
            if tag=='music':
                exposure=smooth((n-1-j)/68)
                alpha=smooth(j/43)*smooth((n-1-j)/57)
            result.append([a+j,tag,a,a+n,source,tick,gain,*pose,0,1.65,0,mode,
                smooth((f-.2)/.28) if mode else 0,tag,alpha,shade,f,exposure,full,0,-1])
    copy(0,37)
    if egg:
        insert('fold',6,'often',87.65,90.65,(-1.1,.36,132,2,5,8),(-.89,.55,163,0,5,8))
    else:
        insert('thread',6,'pulse',86.2,91.2,(1.7,.46,131,8,4,0),(1.45,.36,117,4,4,0))
        insert('trail',7,'often',91.35,95.4,(-.5,1.42,319,0,5,12),(.04,1.49,343,0,6,5),4)
    copy(37,43)
    if egg:
        insert('firstgel',4,'still',105.2,116,(.35,.4,151,0,4,10),(.52,.53,185,2,4,11))
    else:
        insert('lift',3.75,'often',103.95,106.5,(.2,.66,235,3,5,20),(.04,.5,213,-5,4,22))
    copy(43,53)
    if egg:
        insert('late',7,'pulse',170.9,175.6,(1.28,.58,164,-5,5,4),(1.52,.52,178,12,6,1))
    copy(53,58)
    if not egg:
        insert('wide',7.25,'often',291.65,294.6,(-.65,.87,268,0,5,8),(-.35,1.09,331,0,6,12))
    copy(58,72)
    insert('table',6 if egg else 7,'pulse',last,last,(.24,.5,186,0,5,7),(.04,.68,235,0,4,10),shade=.82,full=1,gain=.35)
    copy(72,78)
    insert('music',11,'often',last,last,(-.51,.49,225,5,6,8),(-.26,.75,296,2,6,12),shade=.82,full=1,gain=.19)
    assert len(result)==(6720 if egg else 7200) and [r[-1] for r in result if r[-1]!=-1]==list(range(4680))
    for i,row in enumerate(result):
        if i:assert float(row[5])>=float(result[i-1][5])
        assert row[0]==i
        if i==row[2]:cuts.append([row[1],i,row[3],row[4],row[5],result[row[3]-1][5],row[-1]])
    with (studio/('edit-'+name+'.csv')).open('w') as f:
        w=csv.writer(f,lineterminator='\n');w.writerow(head);w.writerows(result)
    with (studio/('shots-'+name+'.csv')).open('w') as f:
        w=csv.writer(f,lineterminator='\n');w.writerow(['shot','firstFrame','endExclusive','src','t0','t1','original']);w.writerows(cuts)
