"""Reconstruct the moving record from restart bytes including both receiver temperatures."""
import math,sys,hashlib,json,struct
from pathlib import Path
def check(path):
    frames=json.loads((path/'Main/view.json').read_bytes())['cases'][0]['frames']
    dif={}
    def close(k,x,y,t):
        d=abs(x-y)
        if not d<t:raise ValueError((k,d,x,y))
        dif[k]=max(d,dif.get(k,0))
    for frame in frames:
        t=frame['s']
        root=path/'Parent'/str(t)
        raw=(root/'carrier.bin').read_bytes()
        header=(root/'affine.vi').read_bytes()
        for b in raw,header:
            if hashlib.sha256(b[:-32]).digest()!=b[-32:]:raise ValueError('corruption')
        if hashlib.sha256(raw).digest()!=header[-120:-88]:raise ValueError('cross-link')
        J,spring,work,diss,force,gap,start,pct=struct.unpack('>6dii',header[-88:-32])
        if start!=-1 or pct!=100:raise ValueError('expected base')
        data=memoryview(raw[:-32])
        for key in ('constrained-v/1',None,'fast'):
            length=int.from_bytes(data[:2],'big')
            if key and bytes(data[2:2+length]).decode()!=key:raise ValueError('identity')
            data=data[2+length:]
        r,dt,steps=struct.unpack('>idq',data[:20]);data=data[20:]
        if r!=1 or dt!=4 or steps*dt!=t:raise ValueError('clock')
        plate,ambient,sink,porework,loss,*tail=struct.unpack('>15d',data[:120]);data=data[120:]
        a,T,R,rw,rl,mw,ml,tw,tl,fw,fl=rows=[struct.unpack_from('>770d',data,j*6160) for j in range(11)]
        cw,cl,tgw,tgl=[struct.unpack_from('>dd',data,11*6160+j*16) for j in range(4)]
        if len(data)!=11*6160+64:raise ValueError('length')
        stored=[];initial=[];heat=[];ledger=[[],[],[],[]]
        for i in range(770):
            if i<768:
                rich=(i%12+3*((i//12)%8)+5*(i//96))%8==0
                w,l=(.199,.724) if rich else (.7023,.0784)
                w*=.0009;l*=.0009
                dry=.0009-w-l
                initial.append(55*(4180*w+2010*l+2030*dry))
                v0=w/1000+l/900
                close('relaxed_m3',R[i],v0*(1-.12*a[i])+(J-1)*1e-6,1e-18)
                if rw[i]+mw[i]+rl[i]+ml[i]+dry/1350>J*1e-6:raise ArithmeticError('packing')
                p=12000
            else:
                p=2000;v0=12e-6;w=l=dry=0;rich=False
            stored.append(.5*p/v0*max(0,rw[i]+mw[i]+rl[i]+ml[i]-R[i])**2)
            heat.append(T[i]*(4180e3*(rw[i]+mw[i])+2010*900*(rl[i]+ml[i])+2030*dry))
            for j,(q,h,b,tag,rho) in enumerate(((w,rw,mw,tw,1000),(l,rl,ml,tl,900))):
                ledger[j].append(q-rho*(h[i]+b[i]))
                ledger[j+2].append((q if rich else 0)-rho*(tag[i]+(h[i] if rich else 0)))
        for label,stock,out,rho in zip(('water','lipid','waterTag','lipidTag'),ledger,(cw,cl,tgw,tgl),(1000,900,1000,900)):
            close(label+'_kg',math.fsum(stock),sum(out)*rho,1e-11)
        close('thermal_J',math.fsum(heat)+1200*(plate-55)+sink,math.fsum(initial)+ambient,1e-6)
        close('mechanical_J',math.fsum(stored)+spring+loss,work,1e-9)
        close('ledger_J',porework+spring,work,1e-9)
        close('frame_J',frame['summary']['J'],J,1e-15)
    return dict(checkpoints=len(frames),maxima=dif)
if __name__=='__main__':
    root=Path(sys.argv[1]);report=check(root)
    print(report)
    with (root/'closure.json').open('x') as f:json.dump(report,f,sort_keys=True,indent=1)
