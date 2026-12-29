"""Reduced isothermal contact-line test. SI units, angles labelled in degrees.
Run with Python 3.9+. No external packages, data files or image-based motion.
"""
from math import pi, cos, tan, radians, degrees, acos, sinh, asinh, isfinite
from itertools import product

# Water on a specific smooth liquid-like surface. Source and caveats in README.
GAMMA = .072
V0 = 8e-9
Q = 10e-9 / 60
THETA_A, THETA_R = 104.4, 102.2
A, R = cos(radians(THETA_A)), cos(radians(THETA_R))
C = (A + R) / 2
M = 9e-6 / (A - cos(radians(106)))  # only advancing input for speed scale


def check(condition, label):
    if not condition:
        raise ArithmeticError(label)


def radius(v, angle):
    p = tan(radians(angle) / 2)
    return (6*v / (pi*p*(3+p*p))) ** (1/3)


def shape(v, a):
    if not (v > 0 and a > 0 and isfinite(v+a)):
        raise ValueError("invalid cap")
    h = 2*a*sinh(asinh(3*v/(pi*a**3))/3)
    theta_cos = (a*a-h*h)/(a*a+h*h)
    pressure = 4*GAMMA*h/(a*a+h*h)
    energy = pi*GAMMA*((1-C)*a*a+h*h)
    return theta_cos, pressure, energy


def speed(c, pin):
    if c < C-pin:
        return M*(C-pin-c)
    if c > C+pin:
        return M*(C+pin-c)
    return 0.0


def rates(a, v, q, pin):
    c, p, _ = shape(v, a)
    u = speed(c, pin)
    friction = 2*pi*a*GAMMA
    return u, p*q, friction*pin*abs(u), friction*u*u/M


def segment(a, v, q, duration, steps, pin):
    """Integrated radius, supply work, pinning loss and rate loss by RK4."""
    dt = duration/steps
    work, loss_p, loss_f = 0., 0., 0.
    for i in range(steps):
        x = v+q*(i*dt)
        b = rates(a, x, q, pin)
        d = rates(a+.5*dt*b[0], x+q*.5*dt, q, pin)
        e = rates(a+.5*dt*d[0], x+q*.5*dt, q, pin)
        f = rates(a+dt*e[0], x+q*dt, q, pin)
        da, dw, dp, df = (dt*(l+2*m+2*n+o)/6 for l,m,n,o in zip(b,d,e,f))
        a += da
        work += dw
        loss_p += dp
        loss_f += df
    return a, work, loss_p, loss_f


def cycle(first, rate, pinned=True):
    pin = (R-A)/2 if pinned else 0
    v, a = V0, radius(V0, 103)
    work = lp = lf = 0
    e0 = shape(v, a)[2]
    angles, velocities = [], []
    for sense, seconds in [(first,24),(0,120),(-first,24),(0,120)]:
        q = sense*Q
        a, w, p, f = segment(a, v, q, seconds, seconds*rate, pin)
        v += seconds*q
        work += w
        lp += p
        lf += f
        c, _, e = shape(v,a)
        angles.append(degrees(acos(c)))
        velocities.append(1e6*speed(c,pin))
    residual = e-e0+lp+lf-work
    check(abs(v-V0)<1e-22 and lp>=0 and lf>=0 and isfinite(residual),"cycle")
    return a, work, lp, lf, residual, angles, velocities


def checks():
    # Fixed-volume contact force and pressure independently by centred differences.
    for theta in (35,90,103,155):
        a = radius(V0, theta)
        c,p,_ = shape(V0,a)
        da = a*1e-5
        dv = V0*1e-5
        dv_energy = (shape(V0+dv,a)[2]-shape(V0-dv,a)[2])/(2*dv)
        da_energy = (shape(V0,a+da)[2]-shape(V0,a-da)[2])/(2*da)
        check(abs(degrees(acos(c))-theta)<1e-11,"cap geometry")
        check(abs(dv_energy/p-1)<1e-8,"pressure work")
        check(abs(da_energy/(2*pi*a*GAMMA)-(c-C))<1e-8,"contact force")
    a = radius(V0,103)
    check(segment(a,V0,0,1,64,(R-A)/2)==(a,0.,0.,0.),"pinned rest")
    for c, v, sign in ((A, 12e-9, -1), (R, 8e-9, 1)):
        a = radius(v,degrees(acos(c)))
        tau = a/(M*(2+c)*(1-c*c))
        eps = sign*a*1e-6
        end = segment(a+eps,v,0,tau,128,(R-A)/2)[0]
        check(abs((end-a)/eps-0.36787944117144233)<1e-6,"linear relaxation")
        print("relaxation_s",v,tau)
    try:
        shape(-1,1)
        raise ArithmeticError("accepted nonpositive volume")
    except ValueError:
        pass
    print("PASS cap geometry, energy derivatives, pinning, one-sided linear relaxation, rejection")


def main():
    checks()
    observed = 12
    model = 1e6*M*(cos(radians(99))-R)
    print("mobility_m/s,friction_Pa_s,receding_um/s,reported_um/s",M,GAMMA/M,model,observed)
    paired = 9*(cos(radians(99))-cos(radians(101.6)))/(cos(radians(103.8))-cos(radians(106)))
    print("single_trace_thresholds_receding_um/s",paired)
    sens = [u*(cos(radians(recede))-cos(radians(r)))/(cos(radians(a))-cos(radians(advance)))
            for a,r,u,advance,recede in product((104.,104.8),(101.8,102.6),(8,10),
                                                (105.5,106.5),(98.5,99.5))]
    print("corner_sensitivity_um/s",min(sens),max(sens))
    print("first,steps/s,pinned,r_mm,W_J,Dpin_J,Dfriction_J,balance_J,angles_deg(4),ramp_end_rates_um/s(2)")
    for first in [1,-1]:
        for rate,pin in [(2,True),(8,True),(32,True),(128,True),(32,False)]:
            a,w,p,f,r,angles,velocities = cycle(first,rate,pin)
            print(first,rate,int(pin),*(f'{x:.10g}' for x in (1e3*a,w,p,f,r,*angles,velocities[0],velocities[2])),sep=',')
            if rate>=32:
                check(abs(r)<1e-6*(p+f),"work balance")
                expected = (THETA_R if first>0 else THETA_A) if pin else degrees(acos(C))
                check(abs(angles[-1]-expected)<1e-6,"static limit")
    # Axisymmetric gravity comparison. Time expressed in s in the published fits.
    xi = (1024/(81*pi**3))**.125
    for t in [100,400,1000]:
        print("Huppert_s,fit/theory_radius,fit/theory_centre",t,.887/xi*t**(-.003),.94*t**.03)


if __name__=="__main__":
    main()
