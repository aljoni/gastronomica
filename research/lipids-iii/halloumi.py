"""Laboratory reductions only. No kitchen lookup table or new physical measurements."""
from decimal import Decimal
import json
import math

# Zhao et al. Table 4, rows in publication order. pH, fitted storage and
# loss exponents with reported standard deviations, all dimensionless.
SLOPES = (
    (6.53, .1701, .0165, .1255, .0005),
    (6.41, .1692, .0156, .1327, .0028),
    (5.97, .1902, .0093, .1285, .0014),
    (5.82, .1730, .0035, .1281, .0048),
    (5.48, .1765, .0112, .1366, .0019),
    (5.33, .1722, .0128, .1433, .0102),
    (4.69, .2139, .0079, .2108, .0008),
    (4.40, .2147, .0133, .1955, .0055),
)
# Zhao et al. text accompanying Fig. 4B. Initial height 10 mm.
HEIGHT_MM = ((6.53, 8.7), (5.33, 5.5), (4.69, 8.8), (4.40, 8.9))
# Erim Köse, Fig. 3A accompanying text. Instrument readings in printed g
# units after cooling to 25 C. Bath setpoint C, hardness after 8 min.
FRIED = ((140, 4799.280), (150, 5026.650), (160, 5256.719))
UNFRIED = 2597.471


def require(ok, context):
    if not ok:
        raise ArithmeticError(context)


def loss_ratio(n_storage, n_loss, lo=.1, hi=100.):
    """tan(delta_hi)/tan(delta_lo) for pairs of positive power-law fits."""
    if not (.1 <= lo <= hi <= 100 and 0 < n_storage < 1 and 0 < n_loss < 1):
        raise ValueError('outside frequency band or slope study')
    return (hi/lo)**(n_loss-n_storage)


def inspect_slopes(ph, p, sp, q, sq):
    r = loss_ratio(p, q)
    # One-SD sensitivity box enlarged by half a printed digit on each
    # of two slopes and two SDs. No covariance or sampling model assumed.
    radius_p, radius_q = sp+.0001, sq+.0001
    low = loss_ratio(p+radius_p, q-radius_q)
    high = loss_ratio(p-radius_p, q+radius_q)
    # Against all constants c, the smallest worst-case multiplicative
    # discrepancy for a positive ratio range [r,1] is 1/sqrt(r) if r<1.
    c = math.sqrt(r)
    worst = max(c, 1/c)
    require(math.isclose(max(r/c, c/r), worst, rel_tol=1e-13), 'endpoint symmetry')
    require(low < r < high, 'slope enclosure')
    for i in range(25):
        f = .1 * 10**(i/8)
        z = (f**q / f**p) / (.1**q / .1**p)
        require(math.isclose(z, loss_ratio(p,q,hi=f), rel_tol=1e-13), 'normalisation')
        require(max(z/c, c/z) <= worst*(1+1e-13), 'envelope')
    return dict(pH=ph, n_storage=p, sd_storage=sp, n_loss=q, sd_loss=sq,
                high_over_low_tan_delta=r, sensitivity=[low, high],
                equal_slope_in_box=low <= 1 <= high,
                least_worst_factor_for_constant_tan_delta=worst)


def height_witness(ph, height):
    # Two incompatible circular-cylinder geometries with equal final height.
    h = height/10
    d = 12/math.sqrt(h)
    require(math.isclose(d*d*h, 12**2, rel_tol=1e-14), 'constant volume')
    return dict(pH=ph, cooled_height_mm=height, fractional_height_loss=1-h,
                fixed_footprint_volume_ratio=h, fixed_volume_diameter_mm=d)


def held_out_check():
    """Leave the middle bath out when fitting two *endpoint* interpolants."""
    (a,x), (b,y), (c,z) = FRIED
    def rate(value):
        return (value-UNFRIED)/8  # average g/min, not a fit to intermediate times
    def inv(t):
        return 1/(273.15+t)
    w = (inv(b)-inv(a))/(inv(c)-inv(a))
    geom = UNFRIED+8*math.exp((1-w)*math.log(rate(x))+w*math.log(rate(z)))
    linear = x+(z-x)*(b-a)/(c-a)
    require(x < geom < z and x < linear < z and 0 < w < 1, 'interpolation')
    return dict(bath_C=b, observed_g=y, linear_g=linear, log_rate_inverse_K_g=geom,
                errors_g=[linear-y,geom-y], printed_units='instrument g',
                heated_min=8, measured_C=25, unfried_g=UNFRIED,
                calibration_endpoints_C_g=[FRIED[0], FRIED[-1]],
                interpretation='Internal interpolation only. No hot constitutive law.')


def checks():
    # Negative tests are explicit even under Python optimisation flags.
    require(loss_ratio(.73,.73)==1, 'single spring-pot control')
    require(loss_ratio(.1,.2,1,1)==1, 'zero interval')
    for bad in [(0,.2),(.2,math.nan),(.2,.1,1,101),(.2,.1,10,5)]:
        try:
            loss_ratio(*bad)
        except ValueError:
            continue
        raise ArithmeticError('unsupported request accepted')
    fits = [inspect_slopes(*row) for row in SLOPES]
    require([r['pH'] for r in fits if r['equal_slope_in_box']]==[4.69], 'slope overlap')
    # Table 2 row 7. Exclude calcium from the sum to avoid double counting.
    total = sum(map(Decimal, ('21.66','26.20','53.24')))
    floor = total - Decimal('.005')*3
    require(floor>100, 'recheck printed composition')
    require(95.3>90, 'recheck assay dimensions')
    return dict(schema='lipids-III/halloumi-contrast/1', role='DERIVED',
                references=['https://doi.org/10.1016/j.fochx.2025.103341',
                            'https://doi.org/10.3390/pr14010039'],
                frequency_Hz=[.1,100], sweep_C=25, strain_amplitude=.001, fits=fits,
                geometry_witnesses=[height_witness(*row) for row in HEIGHT_MM],
                composition_pH_4_69_sum_pct=float(total),
                composition_rounding_floor_pct=float(floor),
                nominal_paper_mm=90, reported_largest_stain_mm=95.3,
                free_oil_kg=None, immersion=held_out_check(),
                exclusions=['raw data unavailable', 'no oil mass from stain',
                            'no slump rate from cooled height', 'no hot yield law from cooled compression'])


if __name__ == '__main__':
    print(json.dumps(checks(), indent=2, sort_keys=True, allow_nan=False))
