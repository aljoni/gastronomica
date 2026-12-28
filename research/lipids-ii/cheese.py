"""Lipids II. Reconstruct an isothermal shear fit, then audit two separate assays.
See Cheese.md for conditions, provenance and transfer failures. Python 3.9+, stdlib.
"""
import json
import math

# Wang et al., Applied Rheology 11 (2001), Table 2. Fitted (Pa, s).
MODES = {
    40: ((6.12e5, 5.37e-4), (1.72e4, 6.94e-2), (8.54e3, .44),
         (6.96e3, 2.30), (5.90e3, 27.3)),
    60: ((4.93e5, 4.83e-4), (1.40e4, 6.06e-2), (3.96e3, 4.11),
         (6.24e3, .304), (5.32e3, 1.09), (351., 120.)),
}
AMPLITUDE = .01
FREQUENCY_HZ = .4


def check(condition, message):
    if not condition:
        raise ArithmeticError(message)


def spectrum(temp):
    if temp not in MODES:
        raise ValueError("Only isothermal 40 or 60 C spectra supplied")
    return MODES[temp]


def harmonic(modes, omega):
    # Independent analytical sinusoidal response. SI angular frequency.
    if not (math.isfinite(omega) and omega >= 0):
        raise ValueError("Invalid angular frequency")
    return sum(g * (1j * omega * lam) / (1 + 1j * omega * lam)
               for g, lam in modes)


def a(x):
    # Integral of 1-exp(-u) over [0,x]. Taylor remainder < x^11/11! here.
    if x < .05:
        return math.fsum((-x)**i / math.factorial(i) for i in range(2, 11))
    return x + math.expm1(-x)


def step(g, lam, stress, rate, dt):
    """One linear Maxwell arm, prescribed constant shear rate, stress in Pa.

    Return end stress, input work density and viscous dissipation density.
    All integrals are analytical for this segment. No balance correction.
    """
    if not (all(map(math.isfinite, (g, lam, stress, rate, dt)))
            and g > 0 and lam > 0 and dt >= 0):
        raise ValueError("Invalid arm or step")
    x = dt / lam
    delta = g * lam * rate - stress
    end = stress - delta * math.expm1(-x)
    m1 = a(x)
    m2 = 2 * m1 - .5 * a(2 * x)
    work = rate * lam * (stress * x + delta * m1)
    loss = math.fsum((stress**2 * x, 2 * stress * delta * m1, delta**2 * m2)) / g
    check(loss >= 0 and all(map(math.isfinite, (end, work, loss))), "passivity or domain")
    return end, work, loss


def cycle(modes, count, amp=AMPLITUDE):
    """One periodic cycle under a polygonal approximation to sine strain."""
    if count < 4 or count % 4:
        raise ValueError("Need complete quarter periods")
    period = 1 / FREQUENCY_HZ
    dt = period / count
    strain = [amp * math.sin(math.tau * j / count) for j in range(count)] + [0.]
    rates = [(v-u)/dt for u, v in zip(strain, strain[1:])]
    energies = []
    work = []
    dissipated = []
    stresses = [0.] * count
    largest_drift = 0.
    largest_step_residual = 0.
    for g, lam in modes:
        # Affine cycle map s_end = s_init exp(-P/lam) + offset.
        # Solve for periodic initial stress without seeding the exact sine answer.
        offset = 0.
        for rate in rates:
            offset = step(g, lam, offset, rate, dt)[0]
        start = stress = offset / -math.expm1(-period / lam)
        for j, rate in enumerate(rates):
            stresses[j] += stress
            end, w, d = step(g, lam, stress, rate, dt)
            stored = (end-stress)*(end+stress)/(2*g)
            largest_step_residual = max(largest_step_residual, abs(w - stored - d))
            stress = end
            work.append(w)
            dissipated.append(d)
        energies.append((stress-start)*(stress+start)/(2*g))
        largest_drift = max(largest_drift, abs(stress-start))
    check(largest_drift < 1e-9, "periodic stress drift")
    w, d, de = map(math.fsum, (work, dissipated, energies))
    check(abs(w - d - de) < 1e-11 and largest_step_residual < 1e-11,
          "mechanical energy budget")
    return stresses, w, d, de, largest_drift, largest_step_residual


def bench(temp):
    modes = spectrum(temp)
    omega = math.tau * FREQUENCY_HZ
    modulus = harmonic(modes, omega)
    exact = math.pi * AMPLITUDE**2 * modulus.imag
    check(modulus.real > 0 and modulus.imag > 0, "positive moduli")
    check(harmonic(modes, 0) == 0, "long-time fluid limit")
    rows = []
    for count in (32, 64, 128, 256, 512, 1024, 2048, 4096):
        history, work, loss, de, drift, budget = cycle(modes, count)
        err = max(abs(v - AMPLITUDE * (modulus.real * math.sin(math.tau*j/count)
                                      + modulus.imag * math.cos(math.tau*j/count)))
                  for j, v in enumerate(history))
        rel = abs(work / exact - 1)
        if rows:
            check(3.85 < rows[-1]['relative_work_error'] / rel < 4.15, "order of work")
        rows.append(dict(steps=count, max_stress_error_Pa=round(err, 8),
                         relative_work_error=round(rel, 11), work_J_m3=round(work, 10),
                         dissipated_J_m3=round(loss, 10), stored_change_J_m3=de,
                         step_residual_J_m3_abs=budget,
                         max_stress_return_error_Pa=drift))
    check(err < .01 and rel < 1e-5, "harmonic limit")
    check(cycle(modes, 32, 0.)[1:]==(0.,0.,0.,0.,0.), "zero amplitude")
    check(math.isclose(cycle(modes, 32, .005)[1]*4, rows[0]['work_J_m3'],
                       abs_tol=1e-9), "quadratic amplitude scaling")
    return dict(temperature_C=temp, storage_Pa=round(modulus.real, 5),
                loss_Pa=round(modulus.imag, 5), stress_amplitude_Pa=round(AMPLITUDE*abs(modulus), 6),
                cycle_work_J_m3=round(exact, 9), refinement=rows)


def audit():
    # Rowney et al., Table 1. Fat percent of cheese, free oil on fat and
    # cheese bases. Independent rounded-means check, NOT paired raw samples.
    oils = {}
    for kind, fat, released_pct, oil in (('AMF',24.3,6.9,1.6), ('olein',23.7,7.9,1.9),
                                  ('stearin',24.0,5.2,1.2)):
        # All three values reported to one decimal place.
        lo, hi = (fat-.05)*(released_pct-.05)/100, (fat+.05)*(released_pct+.05)/100
        oils[kind] = dict(product_of_means_pct_cheese=round(fat*released_pct/100, 6),
                          reported_pct_cheese=oil,
                          rounding_intervals_overlap=lo <= oil+.05 and hi >= oil-.05)
    check(not oils['AMF']['rounding_intervals_overlap'], "lost AMF discrepancy")
    # Andrigo et al., Table 2. 8 g mozzarella, test speed 17 mm/s.
    ratios = dict(peak_N_ratio=round(4.81/3.78, 5), force_40mm_N_ratio=round(.389/1.083, 5))
    return dict(oil_basis_check=oils, fork_ratio_70C_over_60C=ratios)


def main():
    for call in (lambda: spectrum(50), lambda: step(0,1,1,1,1),
                 lambda: step(1,-1,1,1,1), lambda: step(1,1,0,1,-1),
                 lambda: step(1,1,math.nan,0,0), lambda: harmonic(spectrum(40),-1)):
        try:
            call()
        except ValueError:
            continue
        raise ArithmeticError("invalid input accepted")
    check(step(12,2,3,1,0)==(3,0,0), "identity")
    end, w, d = step(12,2,3,0,2)
    check(math.isclose(end,3/math.e) and w==0 and math.isclose(d,(9-end**2)/24),
          "stress relaxation")
    result = dict(model="Lipids-II/cheese-shear/1", category="DERIVED",
                  substrate="Wang et al. (2001) reduced-fat mozzarella, 6 weeks",
                  frequency_Hz=FREQUENCY_HZ, strain_amplitude=AMPLITUDE,
                  shear=[bench(t) for t in sorted(MODES)], separate_assays=audit(),
                  numerical_checks="PASS", transfer_to_physical_loops="UNQUALIFIED",
                  scope="Isothermal linear shear fit only. No flow, pooling or strand prediction.")
    print(json.dumps(result, sort_keys=True, indent=2,allow_nan=False))


if __name__ == "__main__":
    main()
