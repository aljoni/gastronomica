"""Two-capacity reference for the no-flow thermal limit. All inputs in SI except °C."""
from dataclasses import dataclass
from math import exp, expm1, sqrt, isclose, log
import csv
import sys

AREA, CAP, START, BATH, DURATION = .020**2, 12., 20., 48., 12.
K, CV = .15, 900.*2000.
GAS_K, GAS_CV = .0264, 40.634*20.80


def check(test, field):
    if not test:
        raise AssertionError(field)


@dataclass(frozen=True)
class Path:
    label: str
    direct: float = 0.       # W/(m² K) on area without a layer
    cover: float = 1.        # fraction occupied by one layer
    gap_um: float = 80.
    k: float = K
    volumetric: float = CV
    extra: float = 0.        # total additional boundary resistance m² K/W

    def solve(self, t=DURATION):
        """Return steady conductance and exact continuous-time lumped response."""
        h = self.gap_um*1e-6
        if not (t >= 0 and 0 <= self.cover <= 1 and self.direct >= 0 and
                self.k > 0 and self.volumetric > 0 and h > 0 and self.extra >= 0):
            raise ValueError(self.label)
        delta = BATH-START
        gd = (1-self.cover)*AREA*self.direct
        if not self.cover:
            dt = delta*(-expm1(-gd*t/CAP))
            return gd, 0., START+dt, None, CAP*dt, 0., CAP*dt
        g = 2*self.cover*AREA/(h/self.k+self.extra)  # each symmetric half
        c = self.cover*AREA*h*self.volumetric
        # Departures from bath initially equal delta. Positive eigenvalues
        # of the decay matrix; determinant/fast avoids subtractive loss.
        trace = (g+gd)/CAP + 2*g/c
        det = g*(g+2*gd)/(c*CAP)
        fast = .5*(trace+sqrt(trace**2-4*det))
        slow = det/fast

        def response(rate):
            a = (rate-slow)/(fast-slow)
            x = -expm1(-fast*t)
            y = -expm1(-slow*t)
            return delta*(a*x+(1-a)*y), delta*(a*x/fast+(1-a)*y/slow)

        lid, lid_area = response(gd/CAP)
        layer, layer_area = response(g/c)
        supplied = gd*lid_area+g*layer_area
        check(abs(CAP*lid+c*layer-supplied)<1e-9, "bath input")
        check(0 <= lid <= delta+1e-12 and 0 <= layer <= delta+1e-12, "bounds")
        return gd+g/2, c, START+lid, START+layer, CAP*lid, c*layer, supplied


def cases():
    # Singular direct-contact Dirichlet limit immediately after the bath step.
    yield "A_ideal", ("infinite", 0., BATH, None, CAP*(BATH-START), 0., CAP*(BATH-START))
    for v in (500, 1200, 2500):
        yield f"B_direct_{v}", Path("", direct=v, cover=0).solve()
    for p in [Path("C_flooded"), Path("C_two_contacts",extra=.001),
              Path("D_gas",k=GAS_K,volumetric=GAS_CV),
              Path("E_half_500",direct=500,cover=.5),
              Path("E_half_2500",direct=2500,cover=.5),
              *(Path(f"F_gap_{h}",gap_um=h) for h in (125,200,300,400,500)),
              Path("G_immobile"), Path("G_half_k",k=K/2), Path("G_double_k",k=K*2)]:
        yield p.label, p.solve()


def be(parts):
    # Two simultaneous energy balances, solved directly, as an independent
    # time-discrete reference to the static all-liquid Clearance calculation.
    c=AREA*CV*80e-6
    g=2*AREA*K/80e-6
    dt=DURATION/parts
    r=dt*g
    det=(CAP+r)*(c+2*r)-r*r
    x=y=START
    for _ in range(parts):
        a=CAP*x
        b=c*y+r*BATH
        x,y=((c+2*r)*a+r*b)/det,(r*a+(CAP+r)*b)/det
    return x,y


def tests():
    data = dict(cases())
    check(data["C_flooded"]==data["G_immobile"], "motion null control")
    check(abs(data["C_flooded"][0]-.75)<1e-12, "gap conductance")
    check(abs(data["E_half_500"][0]-.475)<1e-12, "parallel conductance")
    check(abs(data["F_gap_125"][0]-data["B_direct_1200"][0])<1e-12, "equal steady")
    check(data["F_gap_125"][2]<data["B_direct_1200"][2], "storage delay")
    check(isclose(data["B_direct_500"][2],BATH-(BATH-START)*exp(-.2)), "direct")
    check(Path("").solve(0)[-1]==0, "zero time")
    for p in (Path("",cover=1.1), Path("",gap_um=0), Path("",k=0), Path("",extra=-1)):
        try:
            p.solve()
        except ValueError:
            continue
        raise AssertionError("invalid path")
    # Continuous wedge reference vs independent midpoint columns.
    exact=AREA*K*log(2)/80e-6
    prev=1.
    for n in (8,16,32,64,128):
        err=abs(sum(Path("",gap_um=80+80*(i+.5)/n).solve()[0]/n for i in range(n))-exact)
        check(err < .27*prev, "wedge")
        prev=err
    # Relative to an exact, continuous-time two-node solution.
    prev=1.
    for n in (600,1200,2400,4800):
        lid,layer=be(n)
        err=max(abs(lid-data["C_flooded"][2]),abs(layer-data["C_flooded"][3]))
        check(.48 < err/prev < .52 or n==600, "backward Euler")
        prev=err


if __name__ == "__main__":
    tests()
    writer=csv.writer(sys.stdout,lineterminator="\n")
    writer.writerow("path,G_W_K,C_layer_J_K,lid12_C,layer12_C,lid_gain_J,layer_gain_J,bath_in_J".split(","))
    for name,values in cases():
        writer.writerow([name]+[f"{x:.10g}" if isinstance(x,float) else x for x in values])
