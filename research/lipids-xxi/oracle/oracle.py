"""Standalone reference for the specified six-layer, 720 s calculation.

Run with python3 -B oracle.py. Checkpoints go to stdout, audits to stderr.
All quantities are SI except temperatures in degrees Celsius.
"""
import csv
from math import expm1, fsum, isfinite
import sys
from typing import NamedTuple


N = 6
A = 0.0004
D0 = 0.006 / N
V0 = A * D0
VS = 0.35 * V0
SUPPORT = 1000.0 * VS
RHO = 900.0
CP = 2000.0
LATENT = 75000.0
E = 50000.0
RATE = 8
DT = 1.0 / RATE
RELAX = -expm1(-E * DT / 1e7)
CHECKPOINTS = {s * RATE for s in (30, 180, 360, 540, 720)}


class Layer(NamedTuple):
    oil: float
    a: float
    b: float
    z: float
    H: float

    def volume(self):
        return VS + fsum(self[:3]) / RHO

    def strain(self):
        return 1.0 - self.volume() / V0

    def elastic(self):
        return 0.5 * E * V0 * (self.strain() - self.z) ** 2

    def phases(self):
        # Consume enthalpy successively on the two sensible segments and plateaus.
        capacity = CP * (SUPPORT + fsum(self[:3]))
        remaining = self.H
        t = 15.0
        melted = [0.0, 0.0]
        for j, (transition, mass) in enumerate(((22.0, self.a), (30.0, self.b))):
            to_onset = (transition - t) * capacity
            if remaining <= to_onset:
                t += remaining / capacity
                break
            t = transition
            remaining -= to_onset
            if remaining < LATENT * mass:
                melted[j] = remaining / LATENT
                break
            remaining -= LATENT * mass
            melted[j] = mass
        else:
            t += remaining / capacity
        reconstructed = capacity * (t - 15) + LATENT * fsum(melted)
        assert abs(reconstructed - self.H) < 1e-12
        return t, melted[0], melted[1]


def conduction(layers, bath):
    # Signed energies crossing each boundary, positive from bottom to top.
    temps = [u.phases()[0] for u in layers]
    half_r = [u.volume() / (2 * A * A * 0.4) for u in layers]
    heat = [DT * (bath - temps[0]) / (1 / (120 * A) + half_r[0])]
    for i in range(1, N):
        heat.append(DT * (temps[i - 1] - temps[i]) / (half_r[i - 1] + half_r[i]))
    heat.append(0.0)
    return [u._replace(H=u.H + (heat[i] - heat[i + 1]))
            for i, u in enumerate(layers)], heat[0]


def transport(layers, load):
    pressures = [load - E * (u.strain() - u.z) for u in layers]
    liquids, conductances, sensible_enthalpies = [], [], []
    for u in layers:
        t, la, lb = u.phases()
        mobile = (u.oil, la, lb)
        liquids.append(mobile)
        fraction = fsum(mobile) / (RHO * 0.65 * V0)
        conductances.append(A * 2e-12 * fraction ** 2 / D0)
        sensible_enthalpies.append(CP * (t - 15.0))

    # At face i the positive direction is from i into i-1 or the outlet.
    # All face values use the same state. The last face is sealed.
    packets = []
    heat = [0.0] * N
    sent = [0.0] * N
    for i in range(N):
        if i == 0:
            dp = max(0.0, pressures[0])
            g = 2 * conductances[0]
        else:
            dp = pressures[i] - pressures[i - 1]
            g = 2 / (1 / conductances[i] + 1 / conductances[i - 1])
        volume = DT * g * dp
        donor = i if volume >= 0 else i - 1
        ratio = RHO * volume / fsum(liquids[donor])
        sent[donor] += abs(ratio)
        moved = [ratio * m for m in liquids[donor]]
        enthalpy = sensible_enthalpies[donor] * fsum(moved) + LATENT * fsum(moved[1:])
        packets.append((*moved, enthalpy))
        dissipated = volume * dp
        if i == 0:
            heat[0] += dissipated
        else:
            heat[i] += dissipated / 2
            heat[i - 1] += dissipated / 2
    packets.append((0.0,) * 4)
    assert max(sent) <= 1.0

    result = []
    for i, u in enumerate(layers):
        increments = [arrive - leave for arrive, leave in zip(packets[i + 1], packets[i])]
        masses = [m + change for m, change in zip(u[:3], increments[:3])]
        assert min(masses) >= 0
        new = Layer(*masses, u.z, u.H + increments[3])
        de = new.strain() - u.strain()
        hydraulic = heat[i] - 0.5 * E * V0 * de ** 2
        assert hydraulic >= -1e-20
        result.append(new._replace(H=new.H + hydraulic))
    return result, packets[0]


def relaxation(u):
    _, la, lb = u.phases()
    threshold = 1000 + 10000 * ((u.a - la) + (u.b - lb)) / (RHO * V0)
    stress = E * (u.strain() - u.z)
    updated = u._replace(z=u.z + RELAX * max(0.0, stress - threshold) / E)
    heat = u.elastic() - updated.elastic()
    assert heat >= 0
    return updated._replace(H=u.H + heat)


def write_rows(writer, seconds, layers):
    for i, u in enumerate(layers):
        t, la, lb = u.phases()
        writer.writerow((seconds, i, t, *u[:3], la, lb, u.z, u.H))


def inventory(layers):
    masses = tuple(fsum(u[j] for u in layers) for j in range(3))
    return (*masses, fsum(u.H + u.elastic() for u in layers))


def main():
    writer = csv.writer(sys.stdout, lineterminator="\n")
    writer.writerow("s,i,T_C,oil_kg,a_kg,b_kg,la_kg,lb_kg,z,H_J".split(","))
    layers = [Layer(0.20 * V0 * RHO, 0.20 * V0 * RHO, 0.25 * V0 * RHO, 0.0, 0.0)
              for _ in range(N)]
    start = inventory(layers)
    write_rows(writer, 0, layers)
    out = [0.0] * 4
    max_error = [0.0] * 4
    max_volume_error = 0.0
    bath_total = work_total = 0.0
    for step in range(720 * RATE):
        cold = 180 * RATE <= step < 540 * RATE
        bath, load = (12.0, 1000.0) if cold else (46.0, 4000.0)
        warmed, bath_in = conduction(layers, bath)
        compressed, exit_packet = transport(warmed, load)
        layers = [relaxation(u) for u in compressed]
        out = [old + new for old, new in zip(out, exit_packet)]
        bath_total += bath_in
        work_total += load * fsum(exit_packet[:3]) / RHO
        # Internal pressure work cancels by pairs. The only external work
        # is the applied load times the total intrinsic volume expelled.
        current = inventory(layers)
        errors = [current[j] + out[j] - start[j] for j in range(4)]
        errors[3] -= bath_total + work_total
        assert all(isfinite(value) for value in errors)
        max_error = [max(high, abs(e)) for high, e in zip(max_error, errors)]
        volume_error = fsum(u.volume() for u in layers) + fsum(out[:3]) / RHO - N * V0
        max_volume_error = max(max_volume_error, abs(volume_error))
        assert max_volume_error < 1e-17
        assert max(max_error[:3]) < 1e-14 and max_error[3] < 1e-9
        if step + 1 in CHECKPOINTS:
            write_rows(writer, (step + 1) // RATE, layers)
    print("Max absolute balance residuals (oil, A, B [kg], H+elastic [J])", *max_error,
          file=sys.stderr)
    print("Max absolute volume residual [m³]", max_volume_error, file=sys.stderr)
    print("Exported oil, A, B [kg], enthalpy [J]", *out, file=sys.stderr)
    print("Bath energy and load work [J]", bath_total, work_total, file=sys.stderr)


if __name__ == "__main__":
    main()
