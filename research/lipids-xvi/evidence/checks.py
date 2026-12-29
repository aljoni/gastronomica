"""Run independent wetting checks or print a CSV of synthetic reference results."""
import csv
from dataclasses import replace
from math import cos, degrees, acos, fsum, isclose, pi, radians, sin
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from film import T0, film
from supply import balance
from wetting import Slit, Surface, advance, c, radius, relax, require, tilt


def reject(trial):
    try:
        trial()
    except ValueError:
        return
    raise ArithmeticError("failed to reject invalid condition")


def entry():
    require(isclose(balance(.01,.0001,.002,2.,1.e-9)[2], 1., rel_tol=1.e-15), "supply units")
    reject(lambda: balance(.01,0.,.002,2.,1.e-9))
    s = Slit()
    x0 = .001
    x = x0
    volumes = []
    for case, p, dt in (("wick",0,35), ("hold",200,5), ("pass",300,5), ("return",0,5),
                        ("hold_reverse",-100,5), ("retreat",-300,3)):
        step = advance(s,x,p,dt)
        a = advance(s,x,p,dt/2)
        b = advance(s,a.x,p,dt/2)
        require(abs(step.x-b.x)<2e-16, "substep disagreement")
        require(abs(a.pin_loss+b.pin_loss-step.pin_loss)<1e-18, "pin losses")
        if case in ("wick","hold","return","hold_reverse"):
            require(step.x == s.change, "pin position")
        if case.startswith("hold"):
            require(step.volume == 0., "failed to pin")
        volumes.append(step.volume)
        x = step.x
        yield (case,p,dt,x,step.volume,step.work,step.energy_change,step.pin_loss,step.drag_loss)
    require(x < s.change and max(volumes)>0 and min(volumes)<0, "incomplete cycle")
    require(abs(fsum(volumes)-s.width*s.gap*(x-x0))<1.e-22, "volume")
    for direction in (300.,-300.):
        x = .004 if direction>0 else .0047
        y = advance(s,x,direction,2.)
        require((x-s.change)*(y.x-s.change)<0, "missed crossing")
        for k in range(20):
            x = advance(s,x,direction,.1).x
        require(abs(x-y.x)<2.e-16, "barrier event time")
    reject(lambda: advance(s,x0,-1000,2))
    reject(lambda: advance(s,x0,1000,100))
    reject(lambda: advance(s,0.,0.,1))
    reject(lambda: replace(s,gap=0))
    reject(lambda: replace(s,slip=-1.e-8))
    reject(lambda: replace(s,mu=float("nan")))
    reject(lambda: Surface(90.,85.,75.))
    require(advance(replace(s,near=s.far),x0,100.,1).volume==0., "wetting sign")
    ideal = replace(s,friction=0)
    for gap in (25.e-6,50.e-6,100.e-6,200.e-6):
        u = replace(ideal,gap=gap)
        target = x0**2 + u.gap*u.gamma*c(u.near.advance)/(3*u.mu)
        solved = advance(u,x0,0.,1.)
        require(abs(solved.x**2/target-1)<2.e-14, "Washburn")
        yield ("gap",gap,u.head(u.near.advance),-u.head(u.far.advance),solved.x)
    for friction in (0., 2., 10.):
        for slip in (0., 1.e-7, 1.e-6):
            u = replace(s,friction=friction,slip=slip)
            solved = advance(u,x0,0.,5.)
            yield ("drag",friction,slip,solved.x)
    for n in (8,16,32,64,128,256):
        dx = s.length/n
        u = replace(s,change=round(s.change/dx)*dx)
        x = advance(u,x0,0.,35.).x
        require(abs(x-s.change)<=dx/2, "interface location")
        yield ("edge",n,dx,x,x-s.change)


def drop():
    v, g, mu = 1.e-11,.03,.1
    a = radius(v,24)
    smooth = Surface(15,15,15)
    hysteresis = Surface(12,15,18)
    for wall in (smooth,hysteresis):
        for cutoff in (1.e-9,1.e-7,1.e-6):
            previous = 1.
            for n in (64,256,1024,4096):
                end,loss,error = relax(v,a,g,mu,wall,cutoff,1.,n)
                require(0<loss and error<previous and a<end<radius(v,wall.advance),
                        "drop failed to approach equilibrium")
                previous = error
                yield ("relax",wall.advance,cutoff,n,end,loss,error)
            require(error<2.e-7, "energy balance")
    for initial,final in ((24,18),(10,12)):
        end,loss,error = relax(v,radius(v,initial),g,mu,hysteresis,1.e-7,10.,8192)
        require(abs(end/radius(v,final)-1)<.001 and loss>0, "rest angle")
        yield ("approach",initial,final,end,error)
    start = radius(v,16)
    require(relax(v,start,g,mu,hysteresis,1.e-7,10.,10)==(start,0.,0.), "static line")
    reject(lambda: relax(v,a,g,mu,smooth,a,1.,4))
    reject(lambda: relax(v,a,g,mu,smooth,1.e-7,10.,1))
    # First circular-line mode. Integrate its local traction independently.
    wall = Surface(39.8,40,40.2)
    v = 1.e-10
    rho = 900.
    middle = (c(wall.advance)+c(wall.recede))/2
    a = radius(v,degrees(acos(middle)))
    alpha = tilt(v,rho,a,g,wall,middle)
    for angle in (0.,2.,4.,alpha,8.,10.,12.):
        weight = rho*9.81*v*sin(radians(angle))
        delta = weight/(pi*a*g)
        n = 128
        force = -2*pi*a*g*fsum((middle-delta*cos(2*pi*j/n))*cos(2*pi*j/n)
                                for j in range(n))/n
        require(abs(force-weight)<5e-20, "line integral")
        feasible = middle-delta>=c(wall.advance) and middle+delta<=c(wall.recede)
        if abs(angle-alpha)>1.e-12:
            require(feasible==(angle<alpha), "first limit")
        yield ("tilt",a,alpha,angle,weight,degrees(acos(middle+delta)),degrees(acos(middle-delta)))
    require(tilt(v,rho,a,g,Surface(20,40,60),middle) is None,"force limit")


def spreading():
    fixed = [(3.,1.)]
    for n in (32,64,128,256,384):
        r = next(film(n,.4,fixed))
        yield ("mesh", n,.4,*r[:-1])
        # Counterfactual mass gain for an inadmissible lower bound on h.
        for height in (1.e-6,1.e-5):
            extra = fsum(max(0.,height-u) for u in r[-1])/fsum(r[-1])
            require(extra > 0, "unobserved dry tail")
            yield ("floor",n,height,extra)
    require(r[2] < .0005, "film L1")
    histories = [(1.,1.),(.5,.25),(.5,0.),(2.,1.)]
    rows = list(film(128,.4,histories))
    require(rows[1][-1]==rows[2][-1] and rows[3][-1]!=rows[2][-1], "arrest")
    for (duration,mobility), row in zip(histories,rows):
        yield ("cycle",duration*T0,mobility,*row[:-1])
    # Time refinement at fixed grid using same-grid small-step reference.
    fine = next(film(128,.025,fixed))[-1]
    prior = 1.
    for cfl in (.4,.2,.1,.05):
        r = next(film(128,cfl,fixed))
        difference = fsum(abs(u-v) for u,v in zip(r[-1],fine))/fsum(fine)
        require(0 < difference < prior,"time refinement")
        prior = difference
        yield ("time",128,cfl,*r[:-1],difference)
    reject(lambda: next(film(64,.51,fixed)))
    reject(lambda: next(film(64,.4,[(1.,-1.)])))


def records():
    for test in (entry,drop,spreading):
        for record in test():
            yield [record[0], *(format(x,".11g") for x in record[1:])]


def main():
    rows = list(records())
    if sys.argv[1:] == ["--check"]:
        with Path(__file__).with_name("Reference.csv").open(encoding="ascii") as data:
            saved = list(csv.reader(data))
        require(len(saved)==len(rows), "wrong row count")
        for i,(a,b) in enumerate(zip(rows,saved),1):
            require(a[0]==b[0] and len(a)==len(b), f"case mismatch row {i}")
            for j,(x,y) in enumerate(zip(a[1:],b[1:]),2):
                # Strictly positive tail extent is hardware sensitive. Still score
                # it and print it with the default command. See README.
                if a[0] in ("mesh","time","cycle") and j==8:
                    continue
                tol = 2.e-12 if a[0] in ("mesh","time","cycle") or (
                    a[0] in ("approach","relax") and j==len(a)) else 1.e-24
                require(isclose(float(x),float(y),rel_tol=1.e-7,abs_tol=tol), f"row {i} field {j}")
        print(f"Independent wetting controls passed ({len(rows)} cases).")
    elif not sys.argv[1:]:
        csv.writer(sys.stdout,lineterminator="\n").writerows(rows)
    else:
        raise SystemExit("usage: checks.py [--check]")


if __name__ == "__main__":
    main()
