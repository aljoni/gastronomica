"""Recalculate the three post hoc comparisons in Networks.md. Python 3.9+."""
from itertools import product


def require(condition, message):
    if not condition:
        raise ValueError(message)


def envelope(function, inputs, width):
    """Each input is (reported mean, reported SD). Vary them independently."""
    values = []
    for signs in product((-1, 1), repeat=len(inputs)):
        point = [x + width * sign * sd for (x, sd), sign in zip(inputs, signs)]
        values.append(function(*point))
    return min(values), max(values)


def residual(sa, sb, sc, ya, yb, yc):
    require(sa > sb > sc, "SFC ordering lost")
    return ya + (yc - ya) * (sa - sb) / (sa - sc) - yb


def shortening():
    # Kanagaratnam et al., 10.1016/j.jfoodeng.2013.03.021, sets A, B, C.
    solids = [(19, .24), (14, .13), (12, .07)]  # Table 5, 25 °C only
    clear = [(1.1, .34), (5.7, .41), (10.6, .59)]  # Table 3, length %
    force = [(90, 1.3), (82, 1.2), (25, 1.1)]  # Table 4, reported g
    print("Palm shortening | final temperature 25 C")
    for name, high, low in (("clear layer (B-A), pp", clear[1], clear[0]),
                            ("SFC (A-B), pp", solids[0], solids[1])):
        lo, hi = envelope(lambda x, y: x - y, [high, low], 1)
        print(f"  {name} = {high[0] - low[0]:.3f}, 1 SD range [{lo:.3f}, {hi:.3f}]")
        require(lo > 0, "History contrast lost at one SD")

    for name, outcome in (("clear layer (%)", clear), ("hardness (g)", force)):
        data = solids + outcome
        error = residual(*(x for x, sd in data))
        observed = outcome[1][0]
        print(f"  {name} at B | interpolated {observed+error:.6f}, "
              f"observed {observed:.6f}, difference {error:+.6f}")
        for width in (1, 2):
            lo, hi = envelope(residual, data, width)
            print(f"    difference at {width} SD [{lo:+.6f}, {hi:+.6f}]")
            if outcome == clear:
                require(lo > 0 if width == 1 else lo <= 0 <= hi, "Clear-layer check failed")
            else:
                require(hi < 0, "Hardness check failed")

    # The body text in §3.3 gives a larger SD for the C endpoint.
    alternate = solids + force[:2] + [(25, 1.78)]
    lo, hi = envelope(residual, alternate, 2)
    print(f"  Alternate C hardness SD | difference at 2 SD [{lo:+.6f}, {hi:+.6f}] g")
    require(hi < 0, "Hardness result depends on the C discrepancy")


def organogel():
    # Jiang et al., 10.5650/jos.ess18210, Table 2 (16%, 8:2) then Table 3 (12%, 6:4).
    force = [(616.19, 11.42), (422.45, 10.53)]
    retention = [(82.32, .35), (85.63, .22)]
    solids = [(4.25, .05), (4.31, .04)]
    losses = [(100 - obc, sd) for obc, sd in retention]
    print("Organogel | 16% (8:2) minus 12% (6:4)")
    print(f"  Mass losses (%) = {losses[0][0]:.2f}, {losses[1][0]:.2f}")
    for name, pair in (("hardness (g)", force), ("loss (pp)", losses), ("SFC (pp)", solids)):
        lo, hi = envelope(lambda x, y: x - y, pair, 1)
        print(f"  {name} = {pair[0][0] - pair[1][0]:+.3f}, 1 SD range [{lo:+.3f}, {hi:+.3f}]")
        require(lo <= 0 <= hi if pair == solids else lo > 0, "Organogel check failed")


def collection():
    # Marsh et al., 10.1002/aocs.12911, text accompanying Figs. 5 and 6.
    # Limits cover all conditions at 5 °C. They bound the selected condition.
    centrifuge_min, centrifuge_max = 99.13, 99.94
    paper = 94.82  # 20% fully hydrogenated palm kernel oil, fast cooling with ultrasound
    minimum_gap = centrifuge_min - paper
    print("Palm kernel blend | reported means at 5 C")
    print(f"  Centrifuge loss range [{100-centrifuge_max:.2f}, {100-centrifuge_min:.2f}] %")
    print(f"  Paper loss {100-paper:.2f} %, minimum gap {minimum_gap:.2f} pp")
    require(0 <= paper < centrifuge_min <= centrifuge_max <= 100, "Collection check failed")


if __name__ == "__main__":
    shortening()
    organogel()
    collection()
