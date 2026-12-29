"""Test whether metered liquid alone can fill the apparent rectangular envelope."""
import argparse
from math import isfinite


def balance(width, gap, length, time, rate):
    """All lengths in m, time s, rate m^3/s. Returns volumes in m^3, ratio and width m."""
    if not all(isfinite(x) and x > 0 for x in (width, gap, length, time, rate)):
        raise ValueError("positive finite inputs required")
    feed = time*rate
    envelope = width*gap*length
    return feed, envelope, envelope/feed, feed/(gap*length)


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    for name in ("width_mm", "gap_um", "length_mm", "time_s", "rate_m3_s"):
        p.add_argument(name, type=float)
    a = p.parse_args()
    feed, envelope, ratio, equivalent = balance(a.width_mm*1.e-3,a.gap_um*1.e-6,
                                              a.length_mm*1.e-3,a.time_s,a.rate_m3_s)
    print("supply_uL,envelope_uL,required_over_delivered,difference_uL,equivalent_width_mm")
    print(",".join(format(x, ".8g") for x in (feed*1.e9,envelope*1.e9,ratio,
                                             (envelope-feed)*1.e9,equivalent*1.e3)))
