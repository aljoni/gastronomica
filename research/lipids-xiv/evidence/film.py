"""One reported dewetting comparison and sensitivity checks. No pan simulation."""
import json
import math


def rim_speed(surface_N_m, density_kg_m3, depth_m, angle_degrees):
    """Fedorchenko and Hrubý (2021), Eq. 1. SI in, m/s out."""
    if not (0 <= angle_degrees <= 180 and all(
            0 < x < math.inf for x in (surface_N_m, density_kg_m3, depth_m))):
        raise ValueError('Check positive finite film inputs and angle domain')
    # Form using the half angle retains precision near zero.
    return math.sin(math.radians(angle_degrees)/2)*math.sqrt(
        2*surface_N_m/(density_kg_m3*depth_m))


def case():
    # Single conditions in Table I. No fit. Do not transfer to another oil/coating.
    sigma, rho, depth, angle, observed = .0266, 857, .0015, 30., .055
    estimate = rim_speed(sigma, rho, depth, angle)
    return dict(model_mm_s=1000*estimate, observed_mm_s=1000*observed,
                percent_error=100*(estimate/observed-1),
                inferred_angle_if_exact_deg=math.degrees(2*math.asin(
                    observed/math.sqrt(2*sigma/(rho*depth)))),
                hypothetical_angle_25_35_mm_s=[1000*rim_speed(sigma,rho,depth,a)
                                               for a in (25, 35)],
                hypothetical_depth_10pct_mm_s=[1000*rim_speed(sigma,rho,f*depth,angle)
                                                for f in (.9, 1.1)],
                capillary_length_mm=1000*math.sqrt(sigma/(rho*9.80665)))


if __name__ == '__main__':
    print(json.dumps(case(), indent=2, allow_nan=False))
