"""Known charge with mobile and inaccessible fractions. SI. No tissue model."""
from math import fsum, isfinite, log
from stores import require

V = 12e-6
W, L = 6e-6, 2e-6
# f, compliance modulus (Pa), G_water, G_lipid (m³/Pa/s), share weighting
ARMS = {
    "V_unequal": (1, 2000, 5e-10, 1.25e-10, False),
    "share": (1, 2000, 5e-10, 1.25e-10, True),
    "half_access": (.5, 2000, 1e-9, 2.5e-10, True),
    "scaled": (1, 4000, 2.5e-10, 6.25e-11, True),
    "match_initial": (1, 2000, 3.75e-10, .3125e-10, False),
}
# Lipids V fixture.csv, unequal setting. Fixed Euler reference to test refinement.
V_WATER_M3 = (
    2.749032807132036e-7, 2.785470021662285e-7, 2.8036256063045586e-7,
    2.812688555834804e-7, 2.8172164271649504e-7, 2.8194794749787175e-7,
)


def trial(name, step):
    f, k, gw, gl, share = ARMS[name]
    fixed = (1-f)*(W+L)
    state = (f*W, f*L, 0., 0., 0.)
    start = k*(W+L)**2/(2*V)
    peaks = [0., 0., 0.]

    def rates(s):
        w, l = s[:2]
        require(w > 0 and l > 0 and w+l+fixed <= V, "mobile or volume domain")
        p = k*(w+l+fixed)/V
        fw, fl = gw*p*w/V, gl*p*l/V
        if share:
            fw *= w/(w+l)
            fl *= l/(w+l)
        return -fw, -fl, fw, fl, p*(fw+fl)

    def advance(t, rhs):
        return tuple(x+t*u for x, u in zip(state, rhs))

    for i in range(round(180/step) + 1):
        t = step*i
        w, l, cw, cl, heat = state
        one = rates(state)
        e = k*(w+l+fixed)**2/(2*V)
        if share:
            invariant = W*f*((1/w - 1/(f*W)) - gw/gl*(1/l - 1/(f*L)))
        else:
            invariant = log(w/(W*f)) - gw/gl*log(l/(L*f))
        checks = [max(abs(w+cw-W*f), abs(l+cl-L*f)), abs(e+heat-start), abs(invariant)]
        require(min(state) >= 0 and all(map(isfinite, state)), state)
        peaks = list(map(max, peaks, checks))
        if t in (0, 10, 60, 180):
            yield (name, step, t, w, l, W*(1-f), L*(1-f), cw, cl, k*(w+l+fixed)/V,
                   one[2], one[3], e, heat, *peaks)
        if t == 180:
            break
        two = rates(advance(step/2, one))
        three = rates(advance(step/2, two))
        four = rates(advance(step, three))
        state = advance(step/6, (fsum((a, 2*b, 2*c, d)) for a,b,c,d in zip(one,two,three,four)))


def verify():
    summary = {key: list(trial(key, 1/32)) for key in ARMS}
    ref = summary["share"]
    for name in ["half_access", "match_initial"]:
        for i in (9, 10, 11):
            require(abs(summary[name][0][i]/ref[0][i] - 1) < 1e-14, "initial flux")
        require(abs(summary[name][-1][7]-ref[-1][7]) > 1e-8, "lagged contrast")
    for a, b in zip(ref, summary["scaled"]):
        require(a[3:9] == b[3:9] and a[9]*2 == b[9], "two-liquid scaling")
    for rows in summary.values():
        z = rows[-1]
        require(z[-3] < 1e-16 and z[-2] < 1e-13 and z[-1] < 1e-8, z)
    # With no inaccessible stock, zero receiver backpressure and share
    # weighting, the total mobile volume cancels the pressure factor.
    for row in ref:
        for m, initial, conductance in zip(row[3:5], (W, L), ARMS["share"][2:4]):
            exact = initial/(1+row[2]*conductance*2000*initial/V**2)
            require(abs(m-exact) < 1e-16, "share factor cancellation")
    # Compare independently against published V Euler refinement at 180 s.
    ref_w = summary["V_unequal"][-1][3]
    errors = [abs(v-ref_w) for v in V_WATER_M3]
    for a, b in zip(errors, errors[1:]):
        require(1.95 < a/b < 2.05, "first-order V reference")
    require(abs(ref_w-list(trial("V_unequal", 1/64))[-1][3]) < 1e-16, "RK4 refinement")
    return [row for rows in summary.values() for row in rows], errors
