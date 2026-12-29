"""Rigid guided slider. Exact event-aware piecewise-constant forcing, SI."""

import csv
import math
import sys
from typing import NamedTuple

M = 900*.02**3
G = 9.81
MU_S, MU_K = .30, .20
PAD_AREA = .02**2
PAD_GAP = .0001


class State(NamedTuple):
    x: float = 0.
    v: float = 0.
    distance: float = 0.
    work: float = 0.
    dry: float = 0.
    viscous: float = 0.
    stops: int = 0


def check(ok):
    if not ok:
        raise ValueError("Outside slider assumptions")


def step(initial, dt, force, normal, drag):
    """One-direction drift, exact stop and re-test of the static inequality."""
    check(dt > 0 and normal >= 0 and drag >= 0 and
          all(map(math.isfinite, (*initial,dt,force,normal,drag))))
    v0 = initial.v
    if v0 == 0 and abs(force) <= MU_S*normal:
        return initial
    direction = math.copysign(1., v0 if v0 else force)
    active = force - direction*MU_K*normal
    stop = math.inf
    if active*v0 < 0:
        stop = (-M*v0/active if drag == 0 else
                M/drag*math.log1p(-drag*v0/active))
    t = min(dt, stop)
    if drag:
        rate = drag/M
        terminal = active/drag
        change = v0-terminal
        decay = -math.expm1(-rate*t)
        v = v0-change*decay
        dx = terminal*t+change*decay/rate
        integral = terminal**2*t + (2*terminal*change*decay
                   + .5*change**2*(-math.expm1(-2*rate*t)))/rate
        viscous = drag*integral
    else:
        v = v0+active*t/M
        dx = .5*(v0+v)*t
        viscous = 0.
    check(t > 0 and direction*dx >= 0 and viscous >= 0)
    event = stop <= dt
    if event:
        check(abs(v) < 1e-12)
        v = 0.
    check(direction*v >= 0)
    dry = MU_K*normal*abs(dx)
    check(abs(force*dx-dry-viscous-.5*M*(v*v-v0*v0)) < 1e-12)
    result = State(initial.x+dx,v,initial.distance+abs(dx),initial.work+force*dx,
                   initial.dry+dry,initial.viscous+viscous,initial.stops+int(event))
    return result if not event or stop == dt else step(result,dt-stop,force,normal,drag)


def run(writer, mode, share, eta, added, angles, seconds, emit_all=True):
    check(0 <= share <= 1 and eta >= 0 and added >= 0)
    drag = eta*PAD_AREA/PAD_GAP
    state = State()
    onset = None
    for i, angle in enumerate(angles):
        check(-90 < angle < 90)
        force = M*G*math.sin(math.radians(angle))
        normal = M*G*math.cos(math.radians(angle))+added
        load = normal*(1-share)
        split = state
        state = step(state,seconds,force,load,drag)
        for _ in range(8):
            split = step(split,seconds/8,force,load,drag)
        check(all(abs(x-y) < 1e-11 for x,y in zip(state,split)))
        if state.distance > 0 and onset is None:
            onset = angle
        kinetic = .5*M*state.v**2
        residual = state.work-state.dry-state.viscous-kinetic
        check(abs(residual) < 1e-10)
        if emit_all or i == len(angles)-1:
            data = ((i+1)*seconds,angle,force,load,normal*share,drag,MU_S*load,*state,kinetic,residual)
            writer.writerow([mode, i+1, 'none' if onset is None else format(onset,'.10g'),
                             *(format(v,'.10g') for v in data)])
    return state


def exact_ramp():
    start = math.atan(MU_S)
    end = math.radians(25)
    omega = end/.1
    c = math.cos(start)+MU_K*math.sin(start)
    x = G/omega**2*(c*(end-start) - math.sin(end)+math.sin(start)
                      + MU_K*(math.cos(end)-math.cos(start)))
    v = G/omega*(c - math.cos(end) - MU_K*math.sin(end))
    return x, v


def main():
    check(step(State(),.1,.03,.1,0) == State())
    dry = step(State(),.1,.04,.1,0)
    check(abs(dry.x - .5*(.04-MU_K*.1)/M*.1**2) < 1e-14)
    stopping = step(dry,.2,0,.1,0)
    check(stopping.v == 0 and abs(stopping.x-2*dry.x)<1e-13)
    terminal = .04
    check(abs(step(State(v=terminal),.1,.04,0,1).x-.1*terminal)<1e-14)
    visc = step(State(v=.02),M,0,0,1)
    check(abs(visc.v-.02/math.e)<1e-14)
    writer = csv.writer(sys.stdout,lineterminator='\n')
    writer.writerow(('case intervals onset_deg time_s angle_deg drive_N dryLoad_N supported_N '
                     'drag_Ns_m staticLimit_N position_m speedSigned_m_s distance_m input_J '
                     'friction_J viscous_J stops kinetic_J residual_J').split())
    for mode, share, eta in (('dry',0,0),('partial',.5,.25),('supported',1,.25)):
        run(writer,mode+'10',share,eta,0,[10],.1)
        run(writer,mode+'20',share,eta,0,[20],.1)
        run(writer,mode+'reverse',share,eta,0,[20,15,-20,-20,0,0],.04)
    run(writer,'dryLoad',0,0,.03,[20],.1)
    run(writer,'dry15',0,0,0,[15],.04)
    for eta in (.125,.5):
        run(writer,'viscosity',1,eta,0,[10],.1)
    run(writer,'step',0,0,0,[25],.1)
    for n in (8,16,32,64,128,256,512):
        last = run(writer,'ramp',0,0,0,[25*(i+.5)/n for i in range(n)],.1/n,False)
    x, v = exact_ramp()
    check(abs(last.x-x) < 1e-5 and abs(last.v-v) < 1e-3)
    print(f'Continuous ramp x={x:.10g} m, v={v:.10g} m/s',file=sys.stderr)


if __name__ == '__main__':
    main()
