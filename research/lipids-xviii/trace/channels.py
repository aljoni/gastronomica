"""Two-lane kinematic test. Mass coordinates, no diffusion or phase law."""
from math import fsum
from bounds import check_row

M = 65536  # carrier ticks per lane
ORIGINS = (b'A', b'B', b'C')
GATE = M * 5 // 16
HALF = M // 64
START = M * 3 // 16 + 257
A_WIDTH = 197
B_WIDTH = 7000


def require(ok, msg):
    if not ok:
        raise ValueError(msg)


def cut(runs, count):
    """Split a sequence of (label, mass) without dropping subcell information."""
    require(type(count) is int and count >= 0, "bad split length")
    left = []
    for i, (tag, m) in enumerate(runs):
        if count < m:
            if count:
                left.append((tag, count))
            return left, [(tag, m - count)] + runs[i+1:]
        count -= m
        left.append((tag, m))
    require(count == 0, "overdraw")
    return left, []


def combine(parts):
    runs = []
    for part in parts:
        for tag, m in part:
            if runs and tag == runs[-1][0]:
                runs[-1] = (tag, runs[-1][1] + m)
            else:
                runs.append((tag, m))
    return runs


def project(cells):
    """Return origin-by-cell integer mass."""
    return [[sum(m for tag, m in runs if k == tag) for runs in cells]
            for k in ORIGINS]


def move(cells, widths, new_widths, circulation):
    """Advance one lane. Construct directed transfers and transport runs."""
    n = len(cells)
    require(n >= 3 and len(widths) == len(new_widths) == n and
            all(type(m) is int and m > 0 for m in widths + new_widths) and
            type(circulation) is int, "invalid geometry")
    q = []
    face = circulation
    for before, after in zip(widths, new_widths):
        face += before - after
        q.append(face)
    require(face == circulation, "lane inventory changed")
    incoming = [[None, None, None] for _ in cells]
    rows = []
    for i, runs in enumerate(cells):
        left, right = (i - 1) % n, (i + 1) % n
        a, b = max(-q[left], 0), max(q[i], 0)
        stay = widths[i] - a - b
        require(stay >= 0, "carrier overdraft")
        toward_left, rest = cut(runs, a)
        kept, toward_right = cut(rest, stay)
        incoming[left][2] = toward_left
        incoming[i][1] = kept
        incoming[right][0] = toward_right
        rows.append({j: v for j, v in ((left, a), (i, stay), (right, b)) if v})
    return [combine(x) for x in incoming], rows


def exchange(cells, widths, lo, hi):
    """Swap a known aperture across the two lanes once."""
    new = []
    rows = []
    n = len(widths)
    require(0 <= lo < hi <= sum(widths) and len(cells) == 2*n,
            "invalid aperture")
    for layer in range(2):
        start = 0
        for i, w in enumerate(widths):
            a = min(w, max(0, lo - start))
            b = min(w, max(0, hi - start))
            j, k = layer*n + i, (1-layer)*n + i
            left, tail = cut(cells[j], a)
            _, right = cut(tail, b-a)
            _, other = cut(cells[k], a)
            middle, _ = cut(other, b-a)
            new.append(combine([left, middle, right]))
            rows.append({d: v for d, v in ((j, w-b+a), (k, b-a)) if v})
            start += w
    return new, rows


def average(labels, rows, stock):
    """Control with no subcell shape. Each exit receives donor proportions."""
    new = [[0.0] * len(stock) for _ in labels]
    for i, (row, m) in enumerate(zip(rows, stock)):
        check_row(row, len(stock), m)
        for j, v in row.items():
            f = v / m
            for before, after in zip(labels, new):
                after[j] += f * before[i]
    return new


def schedule(n, factor, long):
    # (observation, repetitions, lane 0 step, lane 1 step, clearance change)
    t = n * factor
    require(n >= 16 and n % 16 == 0 and M % t == 0, "nonintegral steps")
    delta = M // t
    yield "approach", t//8, delta, delta, 0
    yield "gate", 1, 0, 0, 0
    yield "turn", t//4, delta, 0, 0
    if long:
        require(3*M % (4*n*n) == 0, "nonintegral clearance")
        dz = 3*M // (4*n*n)
        yield "squeeze", n, 0, 0, dz
        yield "hold", 3, 0, 0, 0
        yield "open", n, 0, 0, -dz
        yield "lap", t, delta, -delta, 0
        yield "unlap", t, -delta, delta, 0
        yield "retrace", t//4, -delta, 0, 0
        yield "ungate", 1, 0, 0, 0
        yield "return", t//8, -delta, -delta, 0


def rotate(ticks, step):
    return ticks[-step:] + ticks[:-step]


def run(n, factor, side, long=False, offset=0):
    require(type(n) is int and type(factor) is int and factor > 0 and n > 0
            and side in (0, 1), "bad protocol")
    w = M // n
    # Tick oracle and independent interval initialisation.
    reference = []
    cells = []
    for k, size in zip(ORIGINS[:2], (A_WIDTH, B_WIDTH)):
        pos = START + (offset if k == b'A' else 0)
        require(0 < pos and pos + size < M, "invalid input position")
        reference.append(b'C'*pos + k*size + b'C'*(M-pos-size))
        stream = [(b'C', pos), (k, size), (b'C', M-pos-size)]
        for _ in range(n):
            cell, stream = cut(stream, w)
            cells.append(cell)
        require(not stream, "bad input")
    initial = project(cells)
    stock = [w]*n
    control = initial
    totals = [A_WIDTH, B_WIDTH, 2*M-A_WIDTH-B_WIDTH]
    snapshots = {}
    history = []
    archive = True
    peak_runs = 0
    peak_drift = 0
    depth = 0
    elapsed = 0
    lo = GATE + side*HALF
    hi = lo + HALF
    for name, reps, q0, q1, dz in schedule(n, factor, long):
        for _ in range(reps):
            elapsed += 1
            depth += dz
            new_stock = [w-depth if n//4 <= j < 3*n//4 else w+depth
                         for j in range(n)]
            if name in ("gate", "ungate"):
                cells, rows = exchange(cells, stock, lo, hi)
                a, b = reference
                reference = [a[:lo]+b[lo:hi]+a[hi:], b[:lo]+a[lo:hi]+b[hi:]]
            else:
                x, r = move(cells[:n], stock, new_stock, q0)
                y, s = move(cells[n:], stock, new_stock, q1)
                cells = x + y
                rows = r + [{j+n: v for j, v in row.items()} for row in s]
                reference = [rotate(reference[0], q0), rotate(reference[1], q1)]

            if archive:
                history.append(rows)
            old_control = control
            control = average(control, rows, stock*2)
            if name == "hold":
                require(old_control == control, "non-static hold")
            stock = new_stock
            capacities = stock*2
            cols = [0]*(2*n)
            for row in rows:
                for j, m in row.items():
                    cols[j] += m
            require(cols == capacities, "carrier column mismatch")
            for i, stream in enumerate(cells):
                require(sum(m for _, m in stream) == capacities[i] and
                        all(m > 0 and k in ORIGINS for k, m in stream),
                        "subcell inventory failure")
            # Independent full byte strings check every tick at every step.
            for j, ticks in enumerate(reference):
                word = b''.join(k*m for runs in cells[n*j:n*(j+1)]
                                for k, m in runs)
                require(word == ticks and len(word) == M, "tick oracle mismatch")
            peak_runs = max(peak_runs, sum(map(len, cells)))
            for label, amount in zip(control, totals):
                require(all(x >= 0 for x in label), "negative label")
                drift = abs(fsum(label)-amount)/amount
                require(drift <= 1e-10, "lost label")
                peak_drift = max(peak_drift, drift)
            local = max(abs(fsum(v)-m)/m for v, m in zip(zip(*control), capacities))
            require(local <= 1e-10, "carrier mismatch")
            peak_drift = max(peak_drift, local)
        ordered = project(cells)
        truth = [[] for _ in ORIGINS]
        for lane in reference:
            cursor = 0
            for width in stock:
                for values, tag in zip(truth, ORIGINS):
                    values.append(lane.count(tag, cursor, cursor+width))
                cursor += width
        require([sum(a) for a in truth] == totals and truth == ordered, "label mismatch")
        snapshots[name] = (elapsed, capacities, truth, control, ordered)
        if name == "turn":
            archive = False
    if long:
        require(truth == initial and not depth, "incomplete cycle")
    return initial, history, snapshots, peak_runs, peak_drift
