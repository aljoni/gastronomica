"""Reproduce the post hoc pressure-filtration checks described in README.md."""

from fractions import Fraction
from itertools import product
from math import isclose, pi


def require(condition, label):
    if not condition:
        raise AssertionError(label)


def pilot_press():
    # Van den Akker et al. (2021), sections 8–11, Tables 2 and 3.
    # Count the cross section of each chamber once in the volume balance.
    chambers, faces = 4, 2
    area_m2 = chambers * Fraction("0.40") ** 2
    gap_mm = 30
    final_mm = Fraction("24.3")
    simulated_mm = faces * Fraction("11.4")
    duration_s = Fraction("15.2") * 60
    oil_kg_l = Fraction(910, 1000)
    # 1 mm of depth over 1 m² gives 1 L.
    capacity_l = area_m2 * gap_mm
    loss_mm = gap_mm - final_mm
    displacement_l = area_m2 * loss_mm
    per_face_um_s = loss_mm * 1000 / (faces * duration_s)
    delta_mm = simulated_mm - final_mm
    require(capacity_l == Fraction("19.2"), "nominal inventory")
    require(capacity_l * oil_kg_l < 20, "whole trial versus nominal inventory")
    require(displacement_l * oil_kg_l == Fraction("3.31968"), "conditional bound")
    require(per_face_um_s == Fraction("3.125"), "face average")
    require(delta_mm == Fraction("-1.5"), "reported endpoint difference")
    print("Delft pilot press")
    print(f"  nominal capacity {float(capacity_l):.1f} L, oil equivalent {float(capacity_l * oil_kg_l):.3f} kg")
    print(f"  test 2 model minus measured thickness {float(delta_mm):+.1f} mm ({float(100 * delta_mm / final_mm):+.2f}%)")
    print(f"  conditional upper bounds {float(displacement_l):.3f} L, {float(displacement_l * oil_kg_l):.5f} kg")
    print(f"  symmetric mean per face at most {float(per_face_um_s):.3f} um/s over {int(duration_s)} s")


def palm_press():
    # Cremer et al. (2023), press protocol and text discussing Figure 7a.
    # With dimensions in cm, the cylindrical volume is in mL.
    volume_ml = pi * (5.6 / 2) ** 2 * 2
    throughput = 200 / volume_ml
    difference = Fraction("76.1") - Fraction("64.2")
    span = Fraction("0.5") + Fraction("0.9")
    require(isclose(volume_ml, 49.260172808287956), "lab chamber geometry")
    require((difference - span, difference + span) == (Fraction("10.5"), Fraction("13.3")), "SD endpoints")
    print("Palm oil and stearin")
    print(f"  nominal chamber {volume_ml:.2f} mL, feed about {throughput:.2f} chamber volumes")
    print(f"  M1 minus M4 olein yield {float(difference):.1f} percentage points")
    print(f"  opposing one-SD endpoints [{float(difference - span):.1f}, {float(difference + span):.1f}] percentage points")


def rounding_endpoints(percent):
    digits = len(percent.partition(".")[2])
    half_step = Fraction(1, 2 * 10**digits)
    return tuple((Fraction(percent) + sign * half_step) / 100 for sign in (-1, 1))


def check_control(label, grams, percentages, expected):
    # Feed solids, cake solids and olein yield are percentages by mass.
    feed, cake, oil = (Fraction(x) / 100 for x in percentages)
    implied_yield = 1 - feed / cake
    nominal = grams * ((1 - oil) * cake - feed)
    corners = product(*(rounding_endpoints(x) for x in percentages))
    residuals = [grams * ((1 - y) * c - f) for f, c, y in corners]
    low, high = min(residuals), max(residuals)
    require((nominal, low, high) == tuple(map(Fraction, expected)), label)
    require(grams * cake * (implied_yield - oil) == nominal, "inverse yield check")
    result = "includes zero" if low <= 0 <= high else "excludes zero"
    print(f"  {label} implied olein yield {float(100 * implied_yield):.3f}%")
    print(f"    solids residual {float(nominal):+.3f} g, rounding [{float(low):+.3f}, {float(high):+.3f}] g, {result}")


if __name__ == "__main__":
    pilot_press()
    palm_press()
    print("Unmodified palm controls")
    check_control("US 5621125 I-B", 1000, ("13", "31", "58"), ("0.2", "-8.425", "8.875"))
    check_control("US 5872270 1-B", 1200, ("12", "34", "57"), ("31.44", "20.85", "42.09"))
    check_control("US 5872270 2-B", 1200, ("13.7", "53", "65"), ("58.2", "52.35", "64.11"))
