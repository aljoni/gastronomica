"""Independent first acceleration of the released block with a dense face matrix.

Uses scaled pressure p/(rho*dx), a dense direct solution and no Java imports.
Run on LiquidCheck's first.bin from a different process. Python 3.9+, stdlib.
"""
from itertools import product
from math import floor, prod
from pathlib import Path
import hashlib
import struct
import sys


def solve(rows):
    """Dense elimination without pivoting for the small positive definite matrix."""
    for k, pivot in enumerate(rows):
        if pivot[k] <= 0:
            raise ArithmeticError('non-positive pivot')
        for row in rows[k+1:]:
            factor = row[k] / pivot[k]
            for j in range(k, len(row)):
                row[j] -= factor * pivot[j]
    p = [0.0] * len(rows)
    for i in reversed(range(len(p))):
        p[i] = (rows[i][-1] - sum(a*b for a, b in zip(rows[i], p))) / rows[i][i]
    return p


def oracle(filename):
    payload = Path(filename).read_bytes()
    if hashlib.sha256(payload[:-32]).digest() != payload[-32:]:
        raise ValueError("checksum")
    (version, n, column, nu, rate, scale, steps, _iterations, t) = struct.unpack_from('>ii?3d2qd', payload)
    if (version, n, column, nu, rate, scale, steps, t) != (0x464c3101, 4, True, .0001, .4, 1, 1, .001):
        raise ValueError("unexpected case")
    dx = .03/n
    shape = (4*n, 2*n, 3*n)
    cells = list(product(range(n), range(n//2, n//2+n), range(2*n)))
    index = {cell: k for k, cell in enumerate(cells)}
    faces = {}
    for c, entry in index.items():
        for axis, side in product(range(3), range(2)):
            loc = list(c)
            loc[axis] += side
            faces.setdefault((axis, tuple(loc)), []).append((entry, 2*side-1))

    # For each face with open area, build a rank-one update of the
    # constrained acceleration system. Closed normals stay identically zero.
    rows = [[0.0]*(len(cells)+1) for _ in cells]
    body = (0, 0, -9.81)
    for (axis, location), adj in faces.items():
        if location[axis] in (0, shape[axis]):
            continue
        for j, sign in adj:
            rows[j][-1] -= sign * body[axis]
            for k, opposite in adj:
                rows[j][k] += sign*opposite * 2/len(adj)
    scaled = solve(rows)
    accelerations = {}
    for (axis, location), adj in faces.items():
        accelerations[axis, location] = 0 if location[axis] in (0, shape[axis]) else (
            body[axis] + 2/len(adj)*sum(sign*scaled[k] for k, sign in adj))

    def interpolate(axis, centroid):
        # Same support convention. Any solid-wall normal within the support
        # participates with value zero even if neither adjacent cell is wet.
        x = [u/dx - (a != axis)*.5 for a, u in enumerate(centroid)]
        weightsum = result = 0.
        for coord in product(*(range(floor(u), floor(u)+2) for u in x)):
            if any(v < 0 or v >= length+(axis == a) for a, (v, length) in enumerate(zip(coord, shape))):
                continue
            if coord[axis] not in (0, shape[axis]) and (axis, coord) not in accelerations:
                continue
            w = prod(1-abs(u-v) for u, v in zip(x, coord))
            weightsum += w
            result += w*accelerations.get((axis, coord), 0.)
        return result/weightsum

    m = 8*len(cells)
    vector = struct.unpack_from(f'>{8*m}d', payload, 129)
    pos, vel, temp, pressure = [vector[a*m:b*m] for a,b in ((0,3), (3,6), (6,7), (7,8))]
    if len(payload) != 161+64*m or set(temp) != {20.}:
        raise ValueError('unexpected fields')
    ep = ev = ex = 0.
    for marker, (k,j,i) in enumerate(product(range(4*n), range(n,3*n), range(2*n))):
        center = [(u+.5)*dx/2 for u in (i,j,k)]
        expected = 1000*dx*scaled[index[i//2,j//2,k//2]]
        ep = max(ep,abs(expected-pressure[marker]))
        for a in range(3):
            speed = t*interpolate(a,center)
            ev = max(ev,abs(vel[3*marker+a]-speed))
            ex = max(ex,abs(pos[3*marker+a]-(center[a]+t*speed)))
    print(f'{len(cells)} pressure unknowns, {m} markers. Max discrepancies {ep:.8g} Pa, {ev:.8g} m/s, {ex:.8g} m')
    if not (ep < 1e-5 and ev < 1e-8 and ex < 1e-11):
        raise AssertionError("Projection did not match dense solution")


if __name__ == '__main__':
    oracle(sys.argv[1])
