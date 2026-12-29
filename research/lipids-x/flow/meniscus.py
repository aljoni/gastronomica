"""Optional isothermal capillarity control. Requires NumPy and SciPy."""
import math, json
import numpy as np
from scipy.linalg import solve_banded
from scipy.sparse import diags, eye

if not __debug__: raise RuntimeError("assertions required")
L,W,H=.12,.03,.001
rho,mu,g,gamma=915.74,.0237,9.80665,.0337

def run(n,dt,angle,sigma,linear=False):
    dx=L/n
    si,co=math.sin(math.radians(angle)),math.cos(math.radians(angle))
    x=(np.arange(n)+.5)*dx-L/2
    h=np.full(n,H)
    # B h gives positive-right slopes. End fluxes vanish.
    B=diags([-1.,1.],[0,1],shape=(n-1,n),format='csr')/dx
    K=(co*eye(n)+sigma/(rho*g)*(B.T@B)).tocsr()
    def U(z):
        return rho*g*W*dx*(.5*z@(K@z)+si*(x@z))
    initial=U(h)
    work=loss=defect=0.
    report=[]
    for i in range(round(120/dt)):
        if i==round(45/dt):
            old=U(h)
            si=-si
            work+=U(h)-old
        mob=rho*g/(3*mu)*(np.full(n-1,H**3) if linear else
            (h[:-1]+h[1:])*(h[:-1]**2+h[1:]**2)/4)
        A=(B.T@diags(mob)@B).tocsr()
        M=eye(n)+dt*(A@K)
        rhs=-dt*(A@(K@h+si*x))
        bands=np.zeros((5,n))
        for j in range(-2,3):
            bands[2-j,max(j,0):n+min(j,0)]=M.diagonal(j)
        dz=solve_banded((2,2),bands,rhs)
        h+=dz
        assert np.all(h>0) and abs(h.mean()-H)<1e-13
        head=K@h+si*x
        loss+=rho*g*W*dx*dt*(mob@(B@head)**2)
        defect+=rho*g*W*dx*.5*(dz@(K@dz))
        if i+1 in [round(t/dt) for t in (1,45,46,120)]:
            residual=U(h)-initial-work+loss+defect
            assert abs(residual)<1e-14
            report.append(dict(t=(i+1)*dt,edge_um=h[0]*1e6,left_mg=sum(h[:n//2])*rho*W*dx*1e6,
                            loss_J=loss,euler_J=defect,work_J=work,residual_J=residual))
    return report

def exact(sigma):
    r=np.arange(1,8192,2)*np.pi/L
    k=math.cos(math.radians(.4))+sigma*r**2/(rho*g)
    q=4*math.sin(math.radians(.4))/(L*r*r*k)
    rate=rho*g*H**3/(3*mu)*k*r*r
    # Tilt is reversed at 45. Propagate the existing mode amplitudes.
    end=q*((2-np.exp(-rate*45))*np.exp(-rate*75)-1)
    return float(rho*W*(H*L/2+sum(end*np.sin(r*L/2)/r))*1e6)
def measurements():
    def inverse(a,b,t):
        f=(t-30)/20*323.15/(t+273.15)
        return a*math.exp(f*math.log(b/a))
    return dict(mu40_mPa_s=dict(endpointArrhenius=inverse(41.671,21.416,40),linear=(41.671+21.416)/2,
                          constant=41.671,observed=28.772),
                capillary_length_mm=math.sqrt(gamma/rho/g)*1000)
if __name__=='__main__':
    result=measurements()
    for sigma in (0.,gamma):
        ref=exact(sigma)
        err=[abs(run(n,dt,.4,sigma,True)[-1]['left_mg']-ref) for n,dt in [(48,.5),(96,.25),(192,.125),(384,.0625)]]
        assert all(x>y for x,y in zip(err,err[1:])) and err[-1]<.1
        runs=[run(n,dt,.4,sigma) for n,dt in [(96,.25),(192,.125),(384,.0625),(384,.03125)]]
        result[str(sigma)]={'linear_exact_left120_mg':ref,'linear_error_mg':err,'nonlinear':runs}
    print(json.dumps(result,indent=2))
