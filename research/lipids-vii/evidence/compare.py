"""Cross-method audit. Run with Python 3.9+ using only the standard library.

Inputs are literature summaries from register.json. All computed results are
derived or hypothetical. The analysis never consumes raw specimen histories.
"""
import json
import math
from fractions import Fraction
from pathlib import Path

MM2_MIN_PER_M2_S = 60e6


def require(test, reason):
    if not test:
        raise ValueError(reason)


def stress(J, fit):
    """Compressive effective stress in Pa for confined axial stretch J."""
    a, b = fit['alpha_Pa'], fit['beta']
    require(1 - fit['initial_water_volume_fraction'] < J <= 1, 'inadmissible volume')
    return a / b * (J ** (-b - 1) - 1 / J)


def modulus(J, fit):
    """Derivative with respect to engineering compression 1-J, in Pa."""
    a, b = fit['alpha_Pa'], fit['beta']
    return a / b * ((b + 1) * J ** (-b - 2) - J ** -2)


def mobility(J, fit):
    """Darcy mobility includes fluid viscosity. No extra factor of viscosity."""
    phi = fit['initial_water_volume_fraction']
    ratio = (J - (1 - phi)) / phi
    require(0 < ratio <= 1, 'water volume outside domain')
    return fit['unloaded_mobility_m4_Ns'] * ratio ** fit['mobility_exponent']


def stretch(p, fit):
    """Invert the strictly monotone compressive law on a positive liquid domain."""
    require(math.isfinite(p) and p >= 0, 'unsupported load')
    if p == 0:
        return 1.0
    lo = math.nextafter(1 - fit['initial_water_volume_fraction'], 1.0)
    hi = 1.0
    require(p < stress(lo, fit), 'inaccessible load')
    for _ in range(55):
        mid = 0.5 * (lo + hi)
        if stress(mid, fit) > p:
            lo = mid
        else:
            hi = mid
    require(abs(stress(hi, fit) - p) < 1e-7, 'inverse stress error')
    return hi


def primary_time_factor(target):
    """Solve U(T)=target for T=cv*t/H², H the maximum drainage distance."""
    require(0.5 <= target <= 0.9, 'series evaluated only for U in [0.5,0.9]')

    def degree(T):
        series = math.fsum(math.exp(-m*m*math.pi**2*T/4) / (m*m)
                           for m in range(1, 25, 2))
        return 1 - 8 / math.pi**2 * series

    # The first omitted exponential is below 2e-67 throughout this bracket.
    lo, hi = 0.1, 1.0
    require(degree(lo) < target < degree(hi), 'time outside bracket')
    for _ in range(52):
        mid = (lo + hi) / 2
        if degree(mid) < target:
            lo = mid
        else:
            hi = mid
    return hi


def steps(silk):
    creep, fit = silk['creep'], silk['equilibrium_fit']
    area = math.pi * (creep['bore_mm'] * 1e-3 / 2)**2
    bands = creep['effective_stress_kPa']
    require(len(bands) == len(creep['loads_N']) == 4, 'three sequential steps required')
    # Compare the independently given rounded stress bands against the dead loads.
    discrepancies = [load / area - p*1000 for load, p in zip(creep['loads_N'], bands)]
    require(max(map(abs, discrepancies)) < 100, 'check load and bore units')
    time90 = primary_time_factor(0.90)
    results = []
    for i, (start, end) in enumerate(zip(bands, bands[1:])):
        E = creep['E_fit_kPa'][i] * 1000
        D = creep['cv_fit_mm2_min'][i]
        sd = creep['cv_sd_mm2_min'][i]
        k = D / MM2_MIN_PER_M2_S / E
        k_table = creep['mobility_reported_m4_Ns'][i]
        require(0 < start < end and min(E, D, sd, k_table) > 0, 'invalid creep row')
        D_head = silk['head']['mobility_m4_Ns'] * E * MM2_MIN_PER_M2_S
        # Independent reconstruction with rounded band midpoints and printed fits.
        J = stretch((start + end) * 500, fit)
        E_mid = modulus(J, fit)
        k_mid = mobility(J, fit)
        dJ = 1e-6
        derivative = (stress(J - dJ, fit) - stress(J + dJ, fit)) / (2*dJ)
        require(abs(derivative/E_mid - 1) < 1e-8, 'tangent error')
        results.append({
            'step': i + 1,
            'published_cv_mm2_min': D,
            'published_sd_mm2_min': sd,
            'derived_k_m4_Ns': k,
            'derived_k_relative_to_table_fraction_error': k / k_table - 1,
            'constant_head_k_cv_mm2_min': D_head,
            'constant_head_k_to_fitted_cv_ratio': D_head / D,
            'constant_head_k_cv_within_one_descriptive_sd': abs(D_head - D) <= sd,
            'midstress_J': J,
            'midstress_E_Pa': E_mid,
            'midstress_E_relative_to_table_fraction_error': E_mid / E - 1,
            'midstress_k_m4_Ns': k_mid,
            'midstress_cv_mm2_min': E_mid * k_mid * MM2_MIN_PER_M2_S,
            'midstress_log_k_slope_per_unit_J': fit['mobility_exponent'] /
                (J - 1 + fit['initial_water_volume_fraction']),
            'fitted_t90_over_H2_s_per_mm2': 60 * time90 / D,
            'constant_head_k_t90_over_H2_s_per_mm2': 60 * time90 / D_head,
        })
    return {'dead_load_minus_table_Pa': discrepancies,
            'T50': primary_time_factor(0.5), 'T90': time90, 'steps': results}


def steady_test(p_start, dp, fit, n, variable):
    """Hypothetical confined through-flow. Independent Simpson rules in stress and J."""
    require(p_start >= 0 and dp > 0 and n >= 2 and n % 2 == 0, 'bad test setup')
    if variable == 'stress':
        lower, upper = p_start, p_start + dp
    elif variable == 'stretch':
        lower, upper = stretch(p_start + dp, fit), stretch(p_start, fit)
    else:
        raise ValueError('unrecognised coordinate')
    h = (upper - lower) / n
    current, reference = [], []
    for i in range(n + 1):
        x = lower + h*i
        weight = 1 if i in (0, n) else (4 if i % 2 else 2)
        if variable == 'stress':
            J = stretch(x, fit)
        else:
            J = x
            weight *= modulus(J, fit)
        value = weight * mobility(J, fit)
        current.append(value)
        reference.append(value / J)
    return tuple(math.fsum(items) * h / (3 * dp) for items in (current, reference))


def apparatus(silk):
    fit, head = silk['equilibrium_fit'], silk['head']
    dp = head['head_m'] * head['specific_weight_N_m3']
    observed = head['mobility_m4_Ns']
    bands = silk['creep']['effective_stress_kPa']
    # These bounds demonstrate the influence of unknown support. No fitting to head data.
    cases = []
    for preload in (0, bands[0]*1000, bands[-1]*1000 - dp):
        p64 = steady_test(preload, dp, fit, 64, 'stress')
        p128 = steady_test(preload, dp, fit, 128, 'stress')
        p256 = steady_test(preload, dp, fit, 256, 'stress')
        j256 = steady_test(preload, dp, fit, 256, 'stretch')
        mismatch = max(abs(a/b - 1) for a, b in zip(p256, j256))
        require(mismatch < 1e-6, 'quadrature disagreement')
        current, reference = p256
        require(0 < current <= reference, 'pressure-weighted stretches are invalid')
        cases.append({
            'assumed_inlet_effective_stress_Pa': preload,
            'assumed_outlet_effective_stress_Pa': preload + dp,
            'includes_below_tare_region': preload < bands[0]*1000,
            'k_using_operating_height_m4_Ns': current,
            'k_using_relaxed_height_m4_Ns': reference,
            'operating_to_relaxed_height_ratio': current / reference,
            'relaxed_height_k_over_measured': reference / observed,
            'max_fraction_difference_stress_vs_J_256': mismatch,
            'relative_relaxed_height_k_change_64_to_128': p128[1] / p64[1] - 1,
            'relative_relaxed_height_k_change_128_to_256': p256[1] / p128[1] - 1,
        })
    return {'head_drop_Pa': dp, 'hypothetical_steady_cases': cases}


def PAAm(gel):
    K, kappa = gel['bulk_modulus_Pa'], gel['intrinsic_permeability_m2']
    nu = float(Fraction(gel['assumed_Poisson']))
    D = gel['reported_derived_diffusivity_m2_s']
    # Isotropic, linear, drained solid. Changing constraints changes modulus.
    E = 3 * K * (1 - 2*nu)
    M = E * (1 - nu) / ((1 + nu) * (1 - 2*nu))
    return {
        'inverted_central_value_viscosity_Pa_s': kappa * K / D,
        'conditional_uncorrelated_first_order_D_spread_m2_s': D * math.hypot(
            gel['bulk_plus_minus_Pa'] / K, gel['intrinsic_plus_minus_m2'] / kappa),
        'hypothetical_confined_to_bulk_modulus_ratio': M / K,
        'hypothetical_confined_diffusivity_m2_s': D * M / K,
    }


def audit(data):
    return {
        'version': data['version'],
        'classification': 'Derived literature comparisons and conditional model tests only',
        'silk_creep': steps(data['silk']),
        'silk_apparatus_sensitivity': apparatus(data['silk']),
        'PAAm_unit_and_constraint_checks': PAAm(data['polyacrylamide']),
    }


def rounded(x):
    if isinstance(x, float):
        return float(format(x, '.9g'))
    if isinstance(x, dict):
        return {k: rounded(v) for k, v in x.items()}
    if isinstance(x, list):
        return [rounded(v) for v in x]
    return x


if __name__ == '__main__':
    source = Path(__file__).with_name('register.json')
    print(json.dumps(rounded(audit(json.loads(source.read_text(encoding='utf8')))),
                     indent=2, sort_keys=True, allow_nan=False))
