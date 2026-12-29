"""Static axisymmetric drops. Run with Python 3.9+ and the standard library."""
import json
from math import asin, cos, isfinite, pi, radians, sin, sqrt


def check(ok, reason="check failed"):
    if not ok:
        raise ValueError(reason)


def integrate(curvature, bond, theta, n, path=None):
    """Length unit is equal-volume sphere radius. z increases downwards."""
    def rhs(phi, r, z):
        # At the apex the azimuthal and meridional curvatures are equal.
        meridian = curvature/2 if phi == 0 else curvature + bond*z - sin(phi)/r
        check(meridian > 0 and isfinite(meridian), "convex branch required")
        dz = sin(phi)/meridian
        return cos(phi)/meridian, dz, pi*r*r*dz

    h = theta/n
    r = z = v = 0.0
    if path is not None:
        path.append((r, z))
    for i in range(n):
        f = i*h
        a = rhs(f, r, z)
        b = rhs(f+h/2, r+h*a[0]/2, z+h*a[1]/2)
        c = rhs(f+h/2, r+h*b[0]/2, z+h*b[1]/2)
        d = rhs(f+h, r+h*c[0], z+h*c[1])
        r += h/6*(a[0]+2*(b[0]+c[0])+d[0])
        z += h/6*(a[1]+2*(b[1]+c[1])+d[1])
        v += h/6*(a[2]+2*(b[2]+c[2])+d[2])
        check(r > 0 and z > 0 and v > 0 and isfinite(v), "invalid drop")
        if path is not None:
            path.append((r, z))
    return r, z, v


def _trial(volume_ul, angle_deg, n, density, gamma, gravity, profile):
    """Fixed volume and angle through liquid. All derived values in SI."""
    check(all(isfinite(v) for v in [volume_ul, angle_deg, density, gamma, gravity])
          and 0 < angle_deg < 180 and volume_ul > 0 and density > 0 and gamma > 0
          and gravity >= 0 and isinstance(n, int) and n >= 8, "invalid conditions")
    theta, volume = radians(angle_deg), volume_ul*1e-9
    R = (3*volume/(4*pi))**(1/3)
    bond = density*gravity*R**2/gamma
    target = 4*pi/3
    # Solve on the first bracket from K=4, no continuation beyond a turning point.
    hi = 4.
    check(integrate(hi,bond,theta,n)[2] < target, "unbracketed upper end")
    lo = hi/2
    for _ in range(30):
        if integrate(lo,bond,theta,n)[2] >= target:
            break
        hi, lo = lo, lo/2
    else:
        raise ValueError("could not bracket convex shape")
    for _ in range(50):
        k = (lo+hi)/2
        if integrate(k,bond,theta,n)[2] > target:
            lo = k
        else:
            hi = k
    k = (lo+hi)/2
    nodes = [] if profile is not None else None
    a, h, v = integrate(k,bond,theta,n,nodes)
    if profile is not None:
        profile.extend((R*r, R*(h-z)) for r,z in nodes)
    # Vertical balance normalized by gamma R. This checks the axisymmetric
    # curvature and pressure signs independently of volume root accuracy.
    residual = pi*a*a*(k+bond*h)-2*pi*a*sin(theta)-bond*target
    return dict(R_m=R, Bo=bond, radius_m=R*a, height_m=R*h, apex_Pa=gamma*k/R,
                base_Pa=gamma*(k+bond*h)/R, normalized_force=residual,
                volume_error=v/target-1)


def drop(volume_ul, angle_deg, n=256, density=900., gamma=.030, gravity=9.81, profile=None):
    """Only return states passing force and volume criteria."""
    nodes = [] if profile is not None else None
    result = _trial(volume_ul,angle_deg,n,density,gamma,gravity,nodes)
    check(abs(result["volume_error"]) < 1e-10 and abs(result["normalized_force"]) < 1e-7,
          "unresolved volume or force, refine the angular grid")
    if profile is not None:
        profile.extend(nodes)
    return result


def fixed_circle_bound(a, angle_receding, angle_advancing, volume_ul, gamma=.030, density=900., g=9.81):
    """Necessary condition only. The circular footprint stays fixed."""
    check(all(isfinite(v) for v in [a, angle_receding, angle_advancing, volume_ul, gamma, density, g])
          and min(a, volume_ul, gamma, density, g)>0 and 0<=angle_receding<=angle_advancing<=180)
    cap = 2*a*gamma*(cos(radians(angle_receding))-cos(radians(angle_advancing)))
    ratio = cap/(volume_ul*1e-9*density*g)
    return dict(bound_N=cap, ratio=ratio, inclination_bound_deg=180/pi*asin(ratio) if ratio < 1 else None)


def regimes():
    # Selected canola oil means. See Wetting.md for methods, conditions, licence and context.
    for temp,rho,gamma,mu in [(40,901.7,.0305,.0349), (100,867.2,.0277,.0082)]:
        for mm in (1,10):
            length, u = mm*.001,.01
            yield dict(temperature_C=temp, length_mm=mm, lc_m=sqrt(gamma/(rho*9.81)),
                       Bo=rho*9.81*length**2/gamma, Ca=mu*u/gamma, We=rho*length*u**2/gamma,
                       Re=rho*u*length/mu, Oh=mu/sqrt(rho*gamma*length))


def verify():
    worst_cap = 0.
    angles = (30,60,90,120)
    fields = ("radius_m","height_m","apex_Pa","base_Pa")
    for degrees in angles:
        d = drop(10,degrees, gravity=0)
        theta = radians(degrees)
        radius = (3e-8/(pi*(1-cos(theta))**2*(2+cos(theta))))**(1/3)
        exact = [radius*sin(theta), radius*(1-cos(theta)), .060/radius, .060/radius]
        worst_cap = max(worst_cap, max(abs(d[k]/v-1) for k,v in zip(fields,exact)))
    check(worst_cap<1e-7)
    levels = [[_trial(10,t,n,900.,.030,9.81,None) for t in angles] for n in (32,64,128)]
    levels.append([drop(10,t) for t in angles])
    errors = [max(abs(a[k]/b[k]-1) for a,b in zip(coarse,fine) for k in fields)
              for coarse,fine in zip(levels,levels[1:])]
    check(all(b < a for a,b in zip(errors,errors[1:])))
    for args in [(10,0),(10,180),(-10,45),(10,90,3),(10,120,32),(10,90,32,0),(10,90,32,900,float("nan"))]:
        try:
            drop(*args)
        except ValueError:
            continue
        raise ValueError("invalid case accepted")
    # Independent numerical comparison. Table 1, DOI 10.1007/s10483-015-1916-6.
    # Compare radii and heights in cm, and apex mean curvature in cm^-1.
    checks = []
    for angle,a,h,k in [(45,.564,.175,.729), (135,.295,.375,2.332)]:
        d = drop(100,angle,512,1000.,.070,9.8)
        errors_ref = [d["radius_m"]*100-a,d["height_m"]*100-h,d["apex_Pa"]/14-k]
        check(max(map(abs,errors_ref)) < .0005)
        checks.append(dict(angle=angle,errors_cm_cm_percm=errors_ref))
    return dict(max_spherical_relative_error=worst_cap, refinement_max_changes=errors,
                published_reference=checks,
                max_force_by_grid=[max(abs(t["normalized_force"]) for t in grid) for grid in levels],
                equilibrium=dict(zip(angles,levels[-1])),
                hysteresis=fixed_circle_bound(levels[-1][1]["radius_m"],50,70,10),
                regimes=list(regimes()))


if __name__ == "__main__":
    print(json.dumps(verify(), indent=2, allow_nan=False))
