"""Independent reference uses a calorimetric root and a node stencil, no Java code."""
from pathlib import Path
import csv, json, math, struct, sys, hashlib

out=Path(sys.argv[1])
here=Path(__file__).resolve().parent
if not __debug__:
    raise RuntimeError("Assertions required")
def read(path):
    with path.open() as f:
        return list(csv.DictReader(f))

def coarse():
    # Specific energies per original kg, explicit scalar retained latent offset.
    # Invert from remaining H by bisection rather than crossing slope breaks.
    h=.004
    mass=917*h**3
    nn=[]
    for j in range(384):
        x,y,z=j%12,(j//12)%8,j//96
        ids=[j+d for d,v in zip([-1,1,-12,12,-96,96],[x,11-x,y,7-y,z,3-z]) if v]
        hc=140 if 1<=x<9 and 2<=y<7 else 140/12
        g=h*h/(1/hc+h/.35) if z==0 else 0.
        nn.append((ids,g))
    def eval_curve(t,y0,y1,y2,y3):
        if t<=20: return y0+(y1-y0)*((t-10)/10)
        if t<=30: return y1+(y2-y1)*((t-20)/10)
        return y2+(y3-y2)*((t-30)/5)
    def latent(t):
        return 61960*(.4907-eval_curve(t,.4907,.1487,.011,.0001))
    def liquid(t):
        return 1-eval_curve(t,.424,.1389,.0271,.0023)
    t=[10.]*384
    peak=t[:]
    H=[0.]*384
    loss=H[:]
    debit=H[:]
    worst=[0.]*5
    with (out/'coarse'/'field.f64').open('rb') as f:
        for step in range(1201):
            if step%20==0:
                for j in range(384):
                    want=[t[j],peak[j],mass*(1-liquid(peak[j])),mass*(liquid(peak[j])-loss[j]),mass*H[j]]
                    for i,(a,b) in enumerate(zip(want,struct.unpack('>5d',f.read(40)))):
                        worst[i]=max(worst[i],abs(a-b))
            if step==1200: break
            bath=34 if step<480 or step>=720 else 11
            new=[]
            for j,(adj,g) in enumerate(nn):
                delta=g*(bath-t[j])+.175*h*sum(t[k]-t[j] for k in adj)
                H[j]+=.5*delta/mass
                left,right=10.,35.
                for _ in range(49):
                    v=(left+right)*.5
                    if 2000*(1-loss[j])*(v-10)+latent(max(peak[j],v))-debit[j] < H[j]: left=v
                    else: right=v
                v=.5*(left+right)
                new.append(v)
                peak[j]=max(v,peak[j])
                if step==359:
                    debit[j]=.45*latent(peak[j])
                    loss[j]=.45*liquid(peak[j])
                    H[j]-=debit[j]+loss[j]*2000*(v-10)
            t=new
        assert not f.read(1)
    assert all(e<b for e,b in zip(worst,[1e-9,1e-9,1e-14,1e-14,1e-9])),worst
    return worst

def test():
    refs={}
    errors=[0.]*4
    for row in read(here/'trials.csv'):
        folder=out/row['id']
        assert (folder/'OK').is_file()
        n=int(row['n'])
        table=read(folder/'ledger.csv')
        assert [int(x['s']) for x in table]==sorted(set(range(0,601,10))|{int(row['drawAt'])})
        for q in table:
            for i,key in enumerate(['massError_kg','energyError_J','maxChannelError_kg','maxCFL']):
                e=abs(float(q[key]))
                assert e<=[1e-12,1e-7,1e-12,1][i]
                errors[i]=max(errors[i],e)
        for stamp in [120,300,600]:
            p=folder/f't{stamp}.bin'
            assert hashlib.sha256(p.read_bytes()).hexdigest()==Path(str(p)+'.sha256').read_text().strip()
        last=table[-1]
        refs[row['id']]=[float(last[k]) for k in ('cellMean_C','max_C','solid_kg','draw_kg','draw_J','bath_J')]
        prior=None
        blocks=[]
        with (folder/'field.f64').open('rb') as f:
            m=917*(.004/n)**3
            for s in range(0,601,10 if n<=2 else 120):
                data=f.read(384*n**3*40)
                assert len(data)==384*n**3*40
                peaks=[]
                block=[0.]*384
                for j,(c,peak,solid,liquid,H) in enumerate(struct.iter_unpack('>5d',data)):
                    assert 10<=c<=peak<=35 and solid>=0 and liquid>=0 and 0<=H<math.inf
                    assert solid+liquid<=m+1e-16 and (prior is None or prior[j]<=peak)
                    peaks.append(peak)
                    index=(j%(12*n))//n+12*((j//(12*n))%(8*n)//n)+96*(j//(96*n**3))
                    block[index]+=c/n**3
                blocks.append(block)
                prior=peaks
            assert not f.read(1)
        if row['id']=='grid6': fine=blocks[-1]
        if row['id'] in ['grid1','time4','grid4']: regions[row['id']]=blocks[-1]
    for branch,src,offset in [('draw-fork','draw',12),('gentle-fork','gentle',30),('restart','draw',30)]:
        assert (out/branch/'field.f64').read_bytes()==(out/src/'field.f64').read_bytes()[offset*3072*40:]
        assert read(out/branch/'ledger.csv')==read(out/src/'ledger.csv')[offset:]
    assert refs['sealed'][0]==20 and refs['sealed'][-1]==0
    assert math.isclose(refs['sealed'][3],.045*10*.8611*917*.048*.032*.016,rel_tol=1e-12)
    for ids in (['grid1','time4','grid4','grid6'],['time1','draw','time4','time8']):
        for i in [0,2,3,4,5]:
            seq=[abs(refs[k][i]-refs[ids[-1]][i]) for k in ids[:-1]]
            assert seq[0]>seq[1]>seq[2],(ids,i,seq)
    for k,vals in regions.items():
        regions[k]=max(abs(v-w) for v,w in zip(vals,fine))
    assert regions['grid1']>regions['time4']>regions['grid4']
    return dict(terminal=refs, maxima=errors, max_block_C=regions,
                terminal_keys='cellMean_C,max_C,solid_kg,draw_kg,draw_J,bath_J',
                maxima_keys='mass_kg,energy_J,channel_kg,CFL',bisection=coarse())
regions={}
print(json.dumps(test(),indent=2))
