"""One-sided enthalpy verification control. See README.md for evidence and limits."""
import argparse
import csv
import json
import math
import sys
from pathlib import Path


def check(ok, msg):
    if not ok:
        raise ValueError(msg)


def load(config):
    def unique(pairs):
        out = dict(pairs)
        check(len(out) == len(pairs), "duplicate key")
        return out
    return json.loads(Path(config).read_text(encoding="utf8"), object_pairs_hook=unique)


def finite(data):
    check(all(type(x) in (float, int) and math.isfinite(x) for x in data),
          "finite numerical quantities required")


class Curve:
    """Integrated sensible baseline plus a single latent budget, SI units."""

    def __init__(self, solid_cp_J_kgK, liquid_cp_J_kgK, solid_k_W_mK, liquid_k_W_mK,
                 latent_J_kg, lower_C, upper_C, curvature):
        self.s, self.l = solid_cp_J_kgK, liquid_cp_J_kgK
        self.ks, self.kl = solid_k_W_mK, liquid_k_W_mK
        self.latent, self.a, self.end, self.b = latent_J_kg, lower_C, upper_C, curvature
        finite(vars(self).values())
        check(min(self.s, self.l, self.ks, self.kl) > 0 and self.latent >= 0,
              "capacities and conductivities must be positive, latent heat nonnegative")
        check(0 <= self.a < self.end <= 45 and -1 <= self.b <= 1, "invalid transition")
        self.w = self.end - self.a
        self.j = self.middle(1.)
        self.c1 = self.s * self.w + self.latent
        self.c2 = (self.l - self.s) * self.w * .5

    def middle(self, x):
        return self.w * (self.s*x + (self.l-self.s)*x*x*((1-self.b)/2+self.b*x/3)) + \
            self.latent*x*(1+self.b*(x-1))

    def h(self, temp):
        if temp <= self.a:
            return self.s*(temp-self.a)
        if temp >= self.end:
            return self.j+self.l*(temp-self.end)
        return self.middle((temp-self.a)/self.w)

    def state(self, h):
        if h <= 0:
            return self.a+h/self.s, 0., self.ks
        if h >= self.j:
            return self.end+(h-self.j)/self.l, 1., self.kl
        if self.b == 0:
            x = 2*h/(self.c1+math.sqrt(self.c1*self.c1+4*self.c2*h))
        else:
            lo, hi = 0., 1.
            for _ in range(55):
                x = (lo+hi)/2
                if self.middle(x) < h:
                    lo = x
                else:
                    hi = x
            x = (lo+hi)/2
        f = x*(1+self.b*(x-1))
        return self.a+x*self.w, f, self.ks+(self.kl-self.ks)*f


def solve(model, identity, plate_C, initial_C, contact_W_m2K, mass_kg_m2, depth_m,
          thermal, layers, step_s, duration_s, stride=1):
    check(model == "fixed-slab-19.1" and type(identity) is str, "unrecognised inputs")
    finite([plate_C, initial_C, contact_W_m2K, mass_kg_m2, depth_m, step_s, duration_s])
    check(0 <= initial_C <= plate_C <= 45, "heating only in 0–45 °C")
    check(type(layers) is int and layers >= 1 and type(stride) is int and stride >= 1
          and min(step_s, duration_s, depth_m, mass_kg_m2) > 0 and contact_W_m2K >= 0,
          "check geometry, contact and timing")
    nstep = round(duration_s/step_s)
    check(nstep and abs(duration_s/step_s-nstep) < 1e-8, "require whole steps")
    law = Curve(**thermal)
    dz = depth_m/layers
    dm = mass_kg_m2/layers
    maxg = max(law.ks, law.kl)/dz
    gb = contact_W_m2K/(1+contact_W_m2K/(2*maxg))
    check(step_s*max(2*maxg, gb+maxg) <= dm*min(law.s, law.l), "reduce explicit step")
    h0 = law.h(initial_C)
    h = [h0]*layers
    energy = 0.
    initial = initial_C
    for step in range(nstep+1):
        state = [law.state(e) for e in h]
        check(initial-1e-11 <= state[-1][0] <= state[0][0]+1e-11
              and state[0][0] <= plate_C+1e-11, "temperature bounds")
        initial = state[-1][0]
        half = [.5*dz/s[2] for s in state]
        incoming = contact_W_m2K*(plate_C-state[0][0])/(1+contact_W_m2K*half[0])
        if step % stride == 0 or step == nstep:
            total = dm*math.fsum(e-h0 for e in h)
            yield dict(time_s=step*step_s, bottom_C=state[0][0], top_C=state[-1][0],
                       mean_C=math.fsum(s[0] for s in state)/layers,
                       mean_progress=math.fsum(s[1] for s in state)/layers,
                       absorbed_J_m2=total, budget_error_J_m2=total-energy,
                       input_W_m2=incoming, enthalpies=h[:])
        if step == nstep:
            return
        energy += step_s*incoming
        for j in range(layers):
            outgoing = 0. if j == layers-1 else (state[j][0]-state[j+1][0])/(half[j]+half[j+1])
            check(outgoing >= -1e-10 and incoming-outgoing >= -1e-9, "non-monotone history")
            h[j] += step_s/dm*(incoming-outgoing)
            incoming = outgoing


def history(config, interval):
    model = load(config)
    for row in solve(**model, stride=interval):
        h = row.pop('enthalpies')
        row.update(("h%d_J_kg"%i, val) for i, val in enumerate(h))
        yield row


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("config", nargs="?", default="slab.json")
    parser.add_argument("--stride", type=int, default=20)
    args = parser.parse_args()
    for idx, row in enumerate(history(args.config, args.stride)):
        if idx == 0:
            writer = csv.DictWriter(sys.stdout, list(row), lineterminator="\n")
            writer.writeheader()
        writer.writerow(row)
