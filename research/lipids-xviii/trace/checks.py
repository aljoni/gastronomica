"""Reproduce the XVIII tracer table and challenge the bounds separately."""
import argparse
from collections import Counter
from itertools import combinations, product
from math import fsum, isclose
from pathlib import Path
from random import Random
import sys
from time import perf_counter

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from bounds import bounds
from channels import (M, A_WIDTH, ORIGINS, GATE, HALF, move, run, require)


def rejected(fn, *args):
    try:
        fn(*args)
    except ValueError:
        return
    raise RuntimeError("invalid input accepted")


def xvii():
    # Independent integer reconstruction of XVII's two velocities.
    n = 256
    initial = [1, 1] + [0] * (n-2)
    a = b = initial
    collapsed = [k for k in initial for _ in range(4)]

    def shift(seq, amount):
        return seq[-amount:] + seq[:-amount]

    for ua, ub in ((1, 1), (1, 0), (-1, -1), (-1, -1)):
        for _ in range(64):
            a = shift(a, ua)
            b = shift(b, ub)
            collapsed = shift(collapsed, 3*ua+ub)
    exact = [3*x+y for x, y in zip(a, b)]
    guessed = [sum(collapsed[i:i+4]) for i in range(0, 4*n, 4)]
    require(exact[:2] == [3, 3] and exact[192:194] == [1, 1] and
            guessed[240:242] == [4, 4] and sum(exact) == sum(guessed) == 8
            and sum(abs(x-y) for x, y in zip(exact, guessed)) == 16,
            "XVII two-layer failure not reproduced")


def exhaustive():
    # Enumerate every possible reassignment of one label to outgoing unit
    # ticks at each node. Other ticks can carry either of the other labels.
    rng = Random(104)
    queries = 0
    for _ in range(60):
        n = 3
        start = [2] * n
        labels = [[1, 1, 0], [0, 1, 1], [1, 0, 1]]
        stock = start
        history = []
        omega = {(1, 1, 0)}
        for _ in range(4):
            sent = [[rng.randrange(n) for _ in range(m)] for m in stock]
            history.append([dict(Counter(s)) for s in sent])
            stock = [sum(row.count(j) for row in sent) for j in range(n)]
            feasible = set()
            for a in omega:
                choices = [combinations(row, q) for row, q in zip(sent, a)]
                for alloc in product(*choices):
                    feasible.add(tuple(sum(row.count(j) for row in alloc)
                                       for j in range(n)))
            omega = feasible
            for target in ({0}, {1}, {2}, {1, 2}):
                obs = [sum(a[j] for j in target) for a in omega]
                require((min(obs), max(obs)) ==
                        bounds(start, labels, history, 0, target),
                        "unattainable or missed bound")
                queries += 1
    return queries


def scores(exact, est, capacity):
    n = sum(exact)
    error = [abs(a-b) for a, b in zip(exact, est)]
    l1 = fsum(error)
    peak = max(dx/m for dx, m in zip(error, capacity))
    mixing = fsum((b*(1-b/m)-a*(1-a/m)) for a, b, m in
                  zip(exact, est, capacity))/n
    return l1/(2*M), l1/n, peak, mixing


def generate():
    table = ["cells_per_lane,substeps,aperture,stage,step,origin,"
             "true_target_ticks,min_target_ticks,max_target_ticks,"
             "proportional_target_ticks,absolute_l1,relative_l1,"
             "peak_fraction_error,excess_mixing,runs_peak,ordered_relative_l1"]
    peak = 0
    for n in (16, 32, 64, 128):
        start = [M//n] * (2*n)
        targets = [j for j in range(2*n) if GATE <= j % n*(M//n) < GATE+2*HALF]
        for f in (1, 2, 4):
            for side in (0, 1):
                initial, history, snap, runs, drift = run(n, f, side, f == 2)
                peak = max(peak, drift)
                truth = snap["turn"][2][0]
                if side == 0:
                    left = initial, history, truth
                    if n == 32:
                        shifted, ledger, moved, _, _ = run(n, f, side, offset=HALF)
                        require(initial == shifted and history == ledger and
                                sum(abs(x-y) for x, y in
                                    zip(truth, moved["turn"][2][0])) == 2*A_WIDTH,
                                "subcell ambiguity lost")
                if side == 1 and n <= 32:
                    require(initial == left[0] and history == left[1] and
                            sum(abs(x-y) for x, y in zip(truth, left[2])) ==
                            2*A_WIDTH, "gate ambiguity lost")
                intervals = [bounds(start, initial, history, idx, targets)
                             for idx in range(len(ORIGINS))]
                expected = A_WIDTH if side == 0 else 0
                require(sum(truth[j] for j in targets) == expected, "placement")
                if f == 1 and n >= 64:
                    require(intervals[0] == (expected, expected), "alignment")
                elif not side or n <= 32:
                    require(intervals[0] == (0, A_WIDTH), "uncertainty missed")
                for phase, (step, m, exact, control, ordered) in snap.items():
                    for i, k in enumerate(ORIGINS):
                        obs = sum(exact[i][j] for j in targets)
                        est = fsum(control[i][j] for j in targets)
                        lo = hi = ""
                        if phase == "turn":
                            lo, hi = intervals[i]
                            require(lo <= obs <= hi and lo-1e-8 <= est <= hi+1e-8,
                                    "outside feasible interval")
                        result = scores(exact[i], control[i], m)
                        row = [n, f, ("left", "right")[side], phase, step,
                               k.decode(), obs, lo, hi, est, *result, runs,
                               scores(exact[i], ordered[i], m)[1]]
                        table.append(",".join(format(v, ".12g")
                                             if isinstance(v, float) else str(v)
                                             for v in row))
    return table, peak


def verify(expected, got):
    require(len(expected) == len(got) and got[0] == expected[0], "table size")
    for line, (row, ref) in enumerate(zip(got[1:], expected[1:]), 2):
        xs = row.split(",")
        ys = ref.split(",")
        require(len(xs) == len(ys) == 16, "missing columns")
        for j, (x, y) in enumerate(zip(xs, ys)):
            if 9 <= j <= 13:
                valid = isclose(float(x), float(y), rel_tol=1e-10, abs_tol=1e-12)
            else:
                valid = x == y
            require(valid, "reference disagreement line %d column %d" % (line, j+1))


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--table", action="store_true", help="emit generated values")
    args = p.parse_args()
    start = perf_counter()
    xvii()
    rejected(move, [[(b'A', 1)]]*3, [1]*3, [1]*3, 2)
    rejected(move, [[(b'A', 1)]]*3, [1]*3, [0, 2, 1], 0)
    rejected(bounds, [2], [[-1], [3]], [], 0, {0})
    rejected(bounds, [2], [[2]], [[{0: 1}]], 0, {0})
    rejected(bounds, [2], [[2]], [[{0: -1, 1: 3}]], 0, {0})
    rejected(bounds, [2], [[2]], [[{1: 2}]], 0, {0})
    rejected(run, 64, 3, 0)
    queries = exhaustive()
    rows, peak = generate()
    if args.table:
        print("\n".join(rows))
    else:
        verify((HERE / "Reference.csv").read_text().splitlines(), rows)
        print("PASS XVIII trace | %d exhaustive checks | %d rows | "
              "peak relative drift %.4g | %.3f s" %
              (queries, len(rows)-1, peak, perf_counter()-start))


if __name__ == "__main__":
    main()
