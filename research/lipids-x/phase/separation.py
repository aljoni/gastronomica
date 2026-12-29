"""Optional. Read a user-supplied public dissertation, emit aggregate diagnostics only.

Usage from this directory: python3 -IB separation.py study.pdf study.txt
Supply text with line order and decimal points as printed (e.g. PDFKit).
"""
import hashlib
import json
import math
from pathlib import Path
import re
import sys


def envelope(feed, lo, hi, pad=0.0):
    """Minimum distance from feed to the two-product hull, all in percentage points."""
    if not (0 <= feed <= 100 and 0 <= lo <= 100 and 0 <= hi <= 100 and 0 <= pad <= 100):
        raise ValueError("percentage or pad")
    return max(0., min(lo, hi) - feed - pad, feed - max(lo, hi) - pad)


def infer(feed, olein, stearin):
    if envelope(feed, olein, stearin) or olein == stearin:
        raise ValueError("impossible or unidentifiable split")
    return (stearin - feed) / (stearin - olein)


def read(pdf, text):
    sha = "7f960f5f88808aa068f0c82c1cf12d74ec2e07bf4abb5e9c9d2040550669bb88"
    if hashlib.sha256(pdf.read_bytes()).hexdigest() != sha:
        raise ValueError("re-audit edition")
    s = ' '.join(text.read_text(encoding="utf-8").split())
    c, dc, h, dh, f, df = map(float, re.search(
        r"SAFACO\s*=\s*([\d.]+)\s*±\s*([\d.]+)\s*%,\s*SAFAFHRO\s*=\s*"
        r"([\d.]+)\s*±\s*([\d.]+)\s*%, and SAFAFEED\s*=\s*([\d.]+)\s*±\s*([\d.]+)", s).groups())
    if not re.search(r"13\s*% w/w FHRO in CO", s):
        raise ValueError("check concentration")
    static = []
    for g in (200, 800, 1500, 2500, 3500):
        row = re.search(r'0\.012 8\.8 20 ' + str(g) + r' NO' + r' (\d+\.\d{2})'*8, s)
        static.extend([(float(row[i]), float(row[i+1])) for i in (1, 5)])
    live = re.findall(r'rpm \d+ rpm (?:2500 20|2500 40|1000 200|1500 150) '
                      r'(\d+\.\d{2}) (\d+\.\d{2})\*? (?:0|\d+\.\d{2}) 0\.\d{2} ', s)
    if len(live) != 5:
        raise ValueError("Table 7 needs manual review")
    live = [(float(a), float(b)) for a, b in live]
    return c, dc, h, dh, f, df, static, live


def audit(c, dc, h, dh, feed, spread, static, live):
    blend = .87*c + .13*h
    ratios = [infer(feed, *pair) for pair in static]
    # +0.01 pp = two independent half steps of 0.005 pp.
    per_row = [envelope(feed, *pair) for pair in live]
    gaps = [envelope(feed, *pair, spread+.01) for pair in live]
    # Exact check against a brute-force grid, without assuming the product order.
    for pair in static + live:
        estimate = min(abs(feed - (j*pair[0]+(10000-j)*pair[1])/10000) for j in range(10001))
        if abs(estimate - envelope(feed, *pair)) > abs(pair[0]-pair[1])/20000 + 1e-12:
            raise ArithmeticError("hull")
    # Jointly move each feed reference within its quoted width. Illustrative
    # design-matrix condition = magnification of a 1 pp feed error in inferred yield pp.
    return dict(
        basis="GC saturated fraction, conditional common mass basis and no losses",
        nominal_blend_minus_GC_pp=blend-feed,
        nominal_blend_box_halfwidth_pp=.87*dc+.13*dh,
        inferred_hardstock_percent=100*(feed-c)/(h-c),
        static_rows=len(static),
        static_nominal_feasible=sum(envelope(feed,*p)==0 for p in static),
        static_conditional_olein_percent_range=[100*min(ratios),100*max(ratios)],
        static_minimum_contrast_pp=min(abs(a-b) for a,b in static),
        static_max_abs_yield_pp_per_feed_pp=max(100/abs(a-b) for a,b in static),
        coupled_rows=len(live),
        coupled_nominal_min_gap_pp=min(per_row),coupled_nominal_max_gap_pp=max(per_row),
        coupled_infeasible_one_feed_spread_with_rounding=sum(x>0 for x in gaps),
        coupled_infeasible_excluding_interrupted=sum(x>0 for x in gaps[2:]),
        coupled_max_residual_gap_after_one_feed_spread_and_rounding_pp=max(gaps),
        coupled_infeasible_two_feed_spreads_with_rounding=sum(
            envelope(feed,*p,2*spread+.01)>0 for p in live),
        coupled_min_abs_yield_pp_per_feed_pp=min(100/abs(a-b) for a,b in live if a!=b),
        coupled_composition_reversals=sum(a>b for a,b in live),
        coupled_physical_yield_identified=False)


if __name__ == "__main__":
    print(json.dumps(audit(*read(*map(Path,sys.argv[1:]))),sort_keys=True,indent=2,allow_nan=False))
