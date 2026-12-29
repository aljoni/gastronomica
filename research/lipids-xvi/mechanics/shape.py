"""Independent three-mode elastic control, SI. No clearance or release calculation."""

import csv
import math
import sys
from typing import NamedTuple

L = 0.02
RHO = 900.0
G = 9.81
V = L**3
G_LOAD = RHO * G * L / 2
ZERO = (0., 0., 0.)


class Case(NamedTuple):
    label: str
    x_pa: float = 0.
    y_pa: float = 0.
    top_pa: float = 150.
    top_bias: float = 0.
    shear_pa: float = 500.
    shear_bias: float = 0.


def check(ok):
    if not ok:
        raise ValueError('Mechanical control outside admissible regime')


def local(state, s):
    a, b, c = state
    return math.exp(a), math.exp(b + c*s), math.exp(-a-b-c*s)


def evaluate(state, case, load, n):
    """Composite midpoint along the first axis, exact transverse integration."""
    check(n > 0 and 0 <= load <= 1 and case.shear_pa > 0 and abs(case.shear_bias) < 1)
    check(min(case.x_pa, case.y_pa, case.top_pa) >= 0 and abs(case.top_bias) <= 1)
    c = state[2]
    energy = load_arm = area = det_error = 0.
    grad = [0.]*3
    hess = [[0.]*3 for _ in range(3)]
    for i in range(n):
        s = (2*i+1)/n - 1
        x, y, z = local(state, s)
        det_error = max(det_error, abs(x*y*z-1))
        area += x*y
        mu = case.shear_pa*(1+case.shear_bias*s)
        pressure = case.top_pa*(1+case.top_bias*s)
        energy += .5*mu*(x*x+(1+c*c/3)*y*y+(1+4*c*c/3)*z*z-3)+G_LOAD*z
        load_arm += case.x_pa*x + case.y_pa*y + pressure*z
        # Terms .5 mu (1 + k c²) exp(2 w.q) + p exp(w.q)
        for scale, w, k, p in (
            (x, (1.,0.,0.), 0., load*case.x_pa),
            (y, (0.,1.,s), 1/3, load*case.y_pa),
            (z, (-1.,-1.,-s), 4/3, G_LOAD+load*pressure),
        ):
            stiff = mu*scale*scale
            grad[2] += k*c*stiff
            hess[2][2] += k*stiff
            t = stiff*(1+k*c*c)
            for j in range(3):
                grad[j] += w[j]*(t+p*scale)
                hess[2][j] += 2*k*c*stiff*w[j]
                hess[j][2] += 2*k*c*stiff*w[j]
                for l in range(3):
                    hess[j][l] += (2*t+p*scale)*w[j]*w[l]
    check(det_error < 1e-12)
    return (energy*V/n, load_arm*V/n, area*L*L/n, det_error, grad, hess)


def direction(matrix, grad):
    """Cholesky factorisation also checks local positive definiteness."""
    t = [[0.]*3 for _ in range(3)]
    v = [0.]*3
    for i in range(3):
        for j in range(i+1):
            a = matrix[i][j] - sum(t[i][k]*t[j][k] for k in range(j))
            if j == i:
                check(a > 0)
                t[i][j] = math.sqrt(a)
            else:
                t[i][j] = a/t[j][j]
        v[i] = (-grad[i]-sum(t[i][k]*v[k] for k in range(i)))/t[i][i]
    for i in (2, 1, 0):
        v[i] = (v[i]-sum(t[k][i]*v[k] for k in range(i+1,3)))/t[i][i]
    return v


def solve(case, load, n, state=ZERO):
    for _ in range(20):
        energy, arm, area, err, grad, hess = evaluate(state, case, load, n)
        delta = direction(hess, grad)
        norm = max(map(abs,grad))/n
        if norm < 1e-9:
            return state, energy, arm, area, err, norm
        for k in range(12):
            trial = tuple(u+d*2**(-k) for u,d in zip(state,delta))
            if max(map(abs,evaluate(trial, case, load, n)[4]))/n < norm:
                state = trial
                break
        else:
            raise ValueError("No residual descent")
    raise ValueError("No equilibrium")


def outline(state, angle, count):
    """Signed area of a piecewise-linear sampling of the exact basal perimeter."""
    cs, sn = math.cos(angle), math.sin(angle)
    points = []
    for side in (-1,1):
        for j in range(count+1):
            s = side*(1-2*j/count)
            a, b, _ = local(state,s)
            x, y = L*a*s/2, L*b*side/2
            points.append((cs*x-sn*y, sn*x+cs*y))
    return .5*sum(x*v-y*u for (x,y),(u,v) in zip(points,points[1:]+points[:1]))


def path(case, n, steps, writer):
    state, energy0, arm, _, det, residual = solve(case,0,n)
    initial = state
    work = 0.
    for k in range(1,2*steps+1):
        load = min(k,2*steps-k)/steps
        state, energy, current_arm, area, err, norm = solve(case,load,n,state)
        previous = min(k-1,2*steps-k+1)/steps
        work -= .5*(previous+load)*(current_arm-arm)
        arm = current_arm
        det, residual = max(det,err), max(residual,norm)
        if k == steps:
            x, left, z0 = local(state,-1)
            _, right, z1 = local(state,1)
            c = state[2]
            exact_area = L*L*math.exp(state[0]+state[1])*(math.sinh(c)/c if c else 1)
            check(abs(outline(state,.71,n)-outline(state,0,n)) < 1e-12*exact_area)
            row = (case.label,n,steps,*state,L*x,L*left,L*right,L*z0,L*z1,
                   area, exact_area, outline(state,.71,n),energy-energy0,work,energy-energy0-work)
    back = max(abs(a-b) for a,b in zip(initial,state))
    check(back < 1e-10 and residual < 1e-7 and abs(work) < 1e-12)
    writer.writerow([*row[:3], *(format(x,'.10g') for x in (*row[3:],det,residual,back,work))])
    return abs(row[-1])


def checks():
    iso = Case('uniform')
    state = solve(iso,1,16)[0]
    lo, hi = 1., 2.
    for _ in range(60):
        u = (lo+hi)/2
        if iso.shear_pa*(u**6-1)-(iso.top_pa+G_LOAD)*u**2 < 0:
            lo = u
        else:
            hi = u
    check(abs(math.exp(state[0])-lo) < 1e-11 and abs(state[0]-state[1])+abs(state[2]) < 1e-11)
    for case in (Case('press',x_pa=100.),Case('gradient',top_bias=.8,shear_bias=-.3)):
        state, energy, arm, area, _, _ = solve(case,1,32)
        other = case._replace(x_pa=case.y_pa, y_pa=case.x_pa) if case.x_pa else (
            case._replace(top_bias=-case.top_bias,shear_bias=-case.shear_bias))
        s, e, w, a, _, _ = solve(other,1,32)
        mirror = (s[1],s[0],s[2]) if case.x_pa else (s[0],s[1],-s[2])
        check(max(abs(u-v) for u,v in zip(state,mirror)) < 1e-11)
        check(abs(e-energy)+abs(w-arm)+abs(a-area) < 1e-13)
        # Differentiate the independently accumulated potential at a nonequilibrium state.
        probe = (.03,-.05,.07)
        grad = evaluate(probe,case,.4,32)[4]
        for k in range(3):
            def potential(dx):
                q = list(probe)
                q[k] += dx
                elastic, lever = evaluate(q,case,.4,32)[:2]
                return elastic+.4*lever
            d = (potential(1e-5)-potential(-1e-5))/(2e-5*V)
            check(abs(d-grad[k]/32) < 1e-6)


def main():
    checks()
    writer = csv.writer(sys.stdout,lineterminator='\n')
    writer.writerow('case strips intervals a b c length_m widthLeft_m widthRight_m heightLeft_m heightRight_m '
                    'areaMid_m2 area_m2 areaPolygon_m2 deltaEnergy_J work_J workResidual_J maxDetResidual '
                    'maxProjectedResidual_Pa returnResidual cycleWork_J'.split())
    for case in (Case('uniform'),Case('side',x_pa=100.),Case('biased',top_bias=.8),
                 Case('graded',top_bias=.8,shear_bias=-.3)):
        path(case,32,16,writer)
    probe = Case('graded',top_bias=.8,shear_bias=-.3)
    for n in (4,8,16,64,128):
        path(probe,n,16,writer)
    errors = [path(probe,32,k,writer) for k in (4,8,32,64)]
    check(all(a > b for a,b in zip(errors,errors[1:])))


if __name__ == '__main__':
    main()
