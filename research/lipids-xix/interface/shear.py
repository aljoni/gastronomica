"""Isolated surface shear controls. SI, angles in degrees. Standard library only."""
import csv
import math as m
import sys
from itertools import product

G = 9.80665
RHO, MU = 885.8, 0.0211
# Secant and full-interval slope magnitudes are deliberately kept separate.
# Unit for beta here is N/(m K), for gamma N/m.
CASES = (("K", 55e-6, .0300), ("R", 70e-6, .0295))
K = 2*m.pi/.04
DEPTH = .00025
TEMP = .1


def require(good, why):
    if not good:
        raise ValueError(why)


def tilted(height, beta, gradient, degrees, viscosity=MU):
    """Instantaneous parallel film at a point of uniform height and negligible curvature."""
    require(0 < height <= .001 and 0 < viscosity and beta >= 0 and abs(degrees) <= 5, "local inputs")
    body = RHO*G*m.sin(m.radians(degrees))
    stress = -beta * gradient
    mean = height * (body*height/3 + stress/2) / viscosity
    top = height * (body*height/2 + stress) / viscosity
    power = body*height*mean + stress*top
    # Simpson from directly integrated shear profile, endpoint and midpoint.
    def at(z):
        return z*(body*(height - z/2)+stress)/viscosity
    def phi(z):
        return (body*(height-z)+stress)**2/viscosity
    require(abs((4*at(.5*height)+at(height))/6 - mean) < 1e-16, "flow quadrature")
    require(abs(height*(phi(0)+4*phi(.5*height)+phi(height))/6 - power) < 1e-16, "work quadrature")
    require(power >= 0, "negative dissipation")
    return mean, top, power


def linear(beta,gamma,n,dt):
    """Periodic cosine, forward Euler on interfacial flux, 20 s forced then 20 s relaxed."""
    dx = .04/n
    a = RHO*G*DEPTH**3/(3*MU)
    b = gamma*DEPTH**3/(3*MU)
    c = beta*DEPTH**2/(2*MU)
    lam = a*K**2 + b*K**4
    forced = -c*K**2*TEMP*(-m.expm1(-20*lam))/lam
    decay = forced*m.exp(-20*lam)
    require((4*a/dx**2 + 16*b/dx**4)*dt <= 1, "resolve fastest discrete mode")
    require(abs(20/dt-round(20/dt)) < 1e-8, "split at command switch")
    eta = [0.0]*n
    mode = [m.cos(2*m.pi*i/n) for i in range(n)]
    flux, lap = [0.0]*n, [0.0]*n
    measured = []
    for dT in (TEMP,0):
        for _ in range(round(20/dt)):
            for i in range(n):
                lap[i] = (eta[i-1]-2*eta[i]+eta[(i+1)%n])/dx**2
            for i in range(n):
                flux[i] = (-a*(eta[i]-eta[i-1]) + b*(lap[i]-lap[i-1])
                           - c*dT*(mode[i]-mode[i-1]))/dx
            for i in range(n):
                eta[i] += dt/dx * (flux[i]-flux[(i+1)%n])
        require(abs(sum(eta)*dx)<1e-19,"area drift")
        require(max(map(abs,eta))<.05*DEPTH,"leaving small disturbance window")
        measured.append(2*sum(y*x for x,y in zip(eta,mode))/n)
    return forced, decay, *measured


def speed(h, degrees):
    """Independent arithmetic check of the published post-rupture estimate."""
    return m.sqrt(.0266 * (1-m.cos(m.radians(degrees))) / (857*h))


def main():
    table = csv.writer(sys.stdout,lineterminator="\n")

    def row(key,label,a,b,c,d):
        table.writerow([key,label]+[format(v,".10g") for v in (a,b,c,d)])

    table.writerow(["experiment","case","a","b","c","d"])
    for tag,beta,gamma in CASES:
        critical = 1.5*beta*150/(RHO*G*m.sin(m.radians(2.5)))
        row("balance",tag,critical,4*critical/3,beta,gamma)
        for h in (35e-6, 40e-6, .25e-3):
            for gradient in (0,150,-150):
                v,vs,loss=tilted(h,beta,gradient,2.5)
                row("tilt"+str(gradient),tag,h,v,vs,loss)
                require(v==-tilted(h,beta,-gradient,-2.5)[0],"reflection")
        require(abs(tilted(critical,beta,150,2.5)[0])<1e-19,"balance")
        for n in (8,16,32,64):
            values=linear(beta,gamma,n,.001)
            row("mesh"+str(n),tag,*values)
        require(max(abs(values[j]/values[j-2]-1) for j in (2,3)) < .002,"mesh error")
        for dt in (.1,.05,.025,.0125):
            row("step"+str(dt),tag,*linear(beta,gamma,16,dt))
        dx=.04/16
        kd=2*m.sin(K*dx/2)/dx
        lam=(RHO*G*kd*kd + gamma*kd**4)*DEPTH**3/(3*MU)
        at20=-beta*DEPTH**2/(2*MU)*kd**2*TEMP*(-m.expm1(-20*lam))/lam
        row("exactGrid16",tag,at20,at20*m.exp(-20*lam),kd,lam)
        # Input spread shown only for viscosity. No statistical meaning attached.
        lo,hi = sorted(tilted(35e-6,beta,150,2.5,v)[0] for v in (MU-.0009,MU+.0009))
        row("viscosity",tag,MU-.0009,MU+.0009,lo,hi)
    require(tilted(35e-6,55e-6,150,2.5)[0]>0>tilted(35e-6,70e-6,150,2.5)[0],"sign")
    require(linear(0,.030,16,.01)==(0,0,0,0),"unforced limit")
    try:
        linear(55e-6,.030,64,.1)
    except ValueError as error:
        require(str(error)=="resolve fastest discrete mode","wrong refusal")
    else:
        raise AssertionError("unstable step accepted")
    v=speed(.0015,30)
    require(round(v,3)==.053,"published estimate")
    row("rim","study",v,.055,(v/.055-1),(.053/.055-1))
    vals=[speed(h,a) for h,a in product((.0014,.0016),(28,32))]
    row("rim","sensitivity",min(vals),max(vals),.0014,.0016)
    print("PASS parallel stresses, work, linear mode, rejection, conservation and rim arithmetic",file=sys.stderr)


if __name__ == "__main__":
    main()
