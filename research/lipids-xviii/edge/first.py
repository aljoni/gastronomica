"""Aperture topology, primed conductance and first-entry limits. SI, angles in degrees."""
from dataclasses import dataclass
from math import sin, radians, isfinite, fsum
from capillary import positive


@dataclass(frozen=True)
class Reach:
    volume: float
    accessible: float
    outlet: bool


def reach(gaps, dx, port=None):
    """Maximal geometric reach from left edge or from one (row, column) opening."""
    positive(dx)
    ny = len(gaps)
    nx = len(gaps[0]) if ny else 0
    if not nx or any(len(row) != nx for row in gaps):
        raise ValueError("rectangular map required")
    if not all(isfinite(g) and g >= 0 for row in gaps for g in row):
        raise ValueError("invalid aperture")
    if port is None:
        todo = [(i, 0) for i in range(ny)]
    elif 0 <= port[0] < ny and 0 <= port[1] < nx:
        todo = [port]
    else:
        raise ValueError("port outside map")
    seen = set()
    while todo:
        i, j = todo.pop()
        if (i, j) in seen or i < 0 or i >= ny or j < 0 or j >= nx or gaps[i][j] == 0:
            continue
        seen.add((i, j))
        todo.extend(((i+1, j), (i-1, j), (i, j+1), (i, j-1)))
    return Reach(fsum(g for row in gaps for g in row)*dx**2,
                 fsum(gaps[i][j] for i, j in seen)*dx**2,
                 any(j == nx-1 for i, j in seen))


def ridge(gate=0., refinement=1):
    """An exact 100 µm transverse ridge at x=400…500 µm, 1 µm elsewhere."""
    if type(refinement) is not int or refinement < 1:
        raise ValueError("integer refinement required")
    return [[gate if j//refinement == 4 else 1e-6 for j in range(10*refinement)]
            for _ in range(10*refinement)]


def coarsen(gaps):
    """Intentionally bad model. Conserves capacity but can remove a seal."""
    if len(gaps) % 2 or len(gaps[0]) % 2:
        raise ValueError("odd map")
    return [[sum(gaps[y][x] for y in (i,i+1) for x in (j,j+1))/4
             for j in range(0, len(gaps[0]), 2)] for i in range(0, len(gaps), 2)]


def primed(gap, width, length, mu, slip=0.):
    """Fully filled uniform slit, no capillary interface. Conductance m³/(Pa s)."""
    positive(width, length, mu)
    if not (isfinite(gap) and isfinite(slip) and gap >= 0 and slip >= 0):
        raise ValueError("negative or nonfinite gap or slip")
    return width * (gap**3 + 6 * slip * gap**2) / (12 * mu * length)


@dataclass(frozen=True)
class Limit:
    threshold: float
    drive: float
    travel: float
    gas_pressure: float
    admitted: float
    stop: str


def front(h, width, length, volume, pressure, theta, gamma, sealed,
          seed=0., dead=0., ambient=101325.):
    """Monotone advance from an established inlet meniscus. Limit, no rate law.

    Accessible *additional* liquid volume is pressure-fed to exhaustion. At a
    sealed equilibrium travel is an asymptote. Admitted volume excludes the seed.
    """
    positive(h, width, length, gamma, ambient, pressure + ambient)
    if not (0 <= seed < length and 0 < theta < 180 and type(sealed) is bool
            and isfinite(volume) and volume >= 0 and isfinite(dead) and dead >= 0):
        raise ValueError("invalid chamber or liquid")
    threshold = -2*gamma*sin(radians(90-theta))/h
    drive = pressure - threshold
    section = width*h
    dry = length - seed
    gas_length = dry + dead/section
    if drive <= 0 or volume == 0:
        return Limit(threshold, drive, 0., 0., 0., "no-dose" if volume == 0 else "no-advance")
    possible, mode = dry, "outlet"
    if sealed:
        equilibrium = gas_length * drive/(drive + ambient)
        if equilibrium <= possible:
            possible, mode = equilibrium, "gas"
    if volume < possible * section:
        possible, mode = volume/section, "dose"
    trapped = ambient * possible/(gas_length - possible) if sealed else 0.
    return Limit(threshold, drive, possible, trapped, possible * section, mode)
