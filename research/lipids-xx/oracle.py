"""Independent synthetic, moving-thickness stack check. Python 3.9+ stdlib.

Run python3 -IB oracle.py > oracle.csv. Ledger diagnostics go to stderr.
The phase-free continuum reference is independently callable as mean(seconds).
"""
import csv
from math import exp, expm1, fsum, isfinite, pi, sqrt
import sys

M, AREA, N, CP, K = .0072, .0004, 8, 1000., 2.
RHO, RHO_L, A, L = 900., 810., .2, 75000.
T0, CONTACT, DT = 15., 100., 1./16
MASS = M/N
TIMES = (0, 30, 180, 360, 540, 720)


def mean(seconds):
    """Absolute mean °C of a phase-free slab with a perfect bottom thermostat.

    Dirichlet at z=0 and homogeneous Neumann at z=D. The mean normalised
    deficit is sum_j 2 exp(-b_j^2 Fo)/b_j^2, b_j=(j+1/2)pi, Fo=alpha t/D^2.
    For Fo<0.01 the first reflected correction to 2 sqrt(Fo/pi) is bounded
    by 4 sqrt(Fo/pi) exp(-1/Fo), below 3e-43 in absolute temperature.
    """
    if not (isfinite(seconds) and seconds >= 0):
        raise ValueError("nonnegative finite time required")
    thickness = M/(AREA*RHO)
    fo = seconds*(K/(RHO*CP))/thickness**2
    if fo < .01:
        return T0 + (49.-T0)*2*sqrt(fo/pi)
    # For Fo >= .01, omitted terms starting at j = 32 are below 1e-44.
    b = (pi*(j+.5) for j in range(32))
    deficit = fsum(2*exp(-x*x*fo)/(x*x) for x in b)
    return 49.-(49.-T0)*deficit


def check(ok, message):
    if not ok:
        raise ArithmeticError(message)


def phase(t, w):
    return max(w, min(1., max(0., (t-20.)/10.)))


def energy(t, w):
    return MASS*((1-A*w)*CP*(t-T0)+A*L*(phase(t, w)-w))


def recover(h, w):
    """Bracket the monotonic constitutive curve. No piecewise inversion."""
    lo, hi = 0., 64.
    check(energy(lo, w) <= h <= energy(hi, w), "enthalpy outside bracket")
    for _ in range(60):
        t = (lo+hi)/2
        if t == hi or t == lo:
            break
        if energy(t, w) < h:
            lo = t
        else:
            hi = t
    return min((lo, hi), key=lambda t: abs(energy(t, w)-h))


def width(t, w):
    f = phase(t, w)
    return MASS/AREA*((1-A)/RHO+A*(1-f)/RHO+A*(f-w)/RHO_L)


def run():
    t = [T0]*N
    w = [0.]*N
    h = [0.]*N
    bath, exported, removed = [], [], []
    max_local = max_total = max_m = max_v = 0.
    out = csv.writer(sys.stdout, lineterminator="\n")
    out.writerow("s,i,T_C,w,f,H_J,dx_m,Qbath_J,Qout_J".split(","))
    # Keep cumulative histories as per-layer incremental transfers. Use
    # an accurate resummation only at checkpoints, regular updates otherwise.
    qb = qo = dm = 0.
    taps = -expm1(-.004*DT)
    for step in range(720*16+1):
        now = step*DT
        dx = [width(x, r) for x, r in zip(t, w)]
        if now in TIMES:
            qb, qo, dm = fsum(bath), fsum(exported), fsum(removed)
            for i in range(N):
                row = (t[i], w[i], phase(t[i], w[i]), h[i], dx[i], qb, qo)
                out.writerow([int(now), i] + [format(x, ".17g") for x in row])
        thermal = [energy(x, r) for x, r in zip(t, w)]
        max_total = max(max_total, abs(fsum(thermal)+qo-qb), abs(fsum(h)+qo-qb))
        liquid = MASS*A*fsum(phase(x, r)-r for x, r in zip(t, w))
        solid = MASS*((1-A)*N + A*fsum(1-phase(x, r) for x, r in zip(t, w)))
        max_m = max(max_m, abs(solid+liquid+dm-M))
        max_v = max(max_v, abs(fsum(dx)*AREA-solid/RHO-liquid/RHO_L))
        if now == 720:
            break
        reservoir = 12. if 180 <= now < 540 else 49.
        # Positive fluxes point upwards. Transmit one signed energy per face.
        faces = [AREA*DT*(reservoir-t[0])/(1/CONTACT+dx[0]/(2*K))]
        faces.extend(AREA*DT*2*K*(t[i-1]-t[i])/(dx[i-1]+dx[i]) for i in range(1, N))
        faces.append(0.)
        bath.append(faces[0])
        qb += faces[0]
        for i in range(N):
            h_hot = h[i]+(faces[i]-faces[i+1])
            t[i] = recover(h_hot, w[i])
            f = phase(t[i], w[i])
            dw = (f-w[i])*taps
            parcel = MASS*A*dw
            heat = parcel*(L+CP*(t[i]-T0))
            max_local = max(max_local, abs(energy(t[i], w[i])-h_hot))
            w[i] += dw
            h[i] = h_hot-heat
            removed.append(parcel)
            exported.append(heat)
            dm += parcel
            qo += heat
            check(0. <= w[i] <= f <= 1. and 12.-1e-12 <= t[i] <= 49.+1e-12,
                  "phase or temperature bound")
            check(phase(t[i], w[i]) == f, "withdrawal changed phase coordinate")
            post = energy(t[i], w[i])
            max_local = max(max_local, abs(post-h[i]),
                            abs(post+heat-thermal[i]-(faces[i]-faces[i+1])))
    print("max errors local_J %.9g total_J %.9g mass_kg %.9g volume_m3 %.9g" %
          (max_local, max_total, max_m, max_v), file=sys.stderr)
    check(max_local < 1e-11 and max_total < 1e-9 and max_m < 1e-14 and max_v < 1e-18,
          "ledger mismatch")
    for sec in TIMES:
        print("Dirichlet slab mean %d s %.17g deg C" % (sec, mean(sec)), file=sys.stderr)


if __name__ == "__main__":
    run()
