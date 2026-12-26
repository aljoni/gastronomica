#!/usr/bin/env python3
"""Compare matching screen-space renders from RenderTests.swift and Lab --gallery.

Requires Pillow 10.1+. Input images must be the original 1050 x 787 PNG files.
--check enables coarse visual regression alarms. These are engineering guardrails,
not evidence of scientific accuracy. No registration, exposure or gamma correction.
"""
import argparse
import csv
import hashlib
import math
import statistics
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont, ImageStat

MATCHED = (
    "raw", "station", "egg", "fried", "strips", "bacon", "beef",
    "sear", "section", "heat", "rest", "strip-tip-before", "strip-tip-after",
    "strip-sweep", "strip-contact", "strip-section", "strip-moisture",
    "strip-material", "strip-steak-film", "baked", "crumb",
)
SIZE = (1050, 787)
# Limits deliberately tolerate different raster, PCF, steam hash and sample patterns.
# Do not tune these to a particular driver. Inspect the plates even on success.
MAX_MAE = 0.08
MAX_CENTRE_MAE = 0.12
MIN_CORRELATION = 0.80


def load(path):
    with Image.open(path) as image:
        if image.format != "PNG" or image.size != SIZE or image.mode not in {"RGB", "RGBA"}:
            raise ValueError(f"Expected a native RGB(A) PNG of dimensions {SIZE} in {path}")
        return image.convert("RGB")


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def coarse(image):
    return list(image.convert("L").resize((80, 60), Image.Resampling.BOX).getdata())


def correlation(a, b):
    ma, mb = statistics.fmean(a), statistics.fmean(b)
    x, y = [p-ma for p in a], [p-mb for p in b]
    den = math.sqrt(sum(p*p for p in x) * sum(p*p for p in y))
    return sum(p*q for p, q in zip(x, y)) / den if den else 0.


def metrics(reference, candidate, diff):
    # RGB differences in displayed 8-bit code values, normalised to [0,1].
    full = ImageStat.Stat(diff)
    mae = statistics.fmean(full.mean)/255
    rms = math.sqrt(statistics.fmean(x*x for x in full.rms))/255
    w, h = SIZE
    centre = diff.crop((w//4, h//4, w-w//4, h-h//4))
    centre_mae = statistics.fmean(ImageStat.Stat(centre).mean)/255
    corr = correlation(coarse(reference), coarse(candidate))
    ok = mae <= MAX_MAE and centre_mae <= MAX_CENTRE_MAE and corr >= MIN_CORRELATION
    return mae, rms, centre_mae, corr, ok


def label(draw, x, y, text, size, fill="#f3eedf"):
    draw.text((x, y), text, font=ImageFont.load_default(size=size), fill=fill)


def plate_header(width, height, columns):
    gutter = 12
    sheet = Image.new("RGB", (len(columns)*width+(len(columns)+1)*gutter, height), "#161617")
    draw = ImageDraw.Draw(sheet)
    for i, heading in enumerate(columns):
        label(draw, gutter+i*(width+gutter), 12, heading, 20, "#f4c487")
    return sheet


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("reference", type=Path)
    parser.add_argument("candidate", type=Path)
    parser.add_argument("destination", type=Path)
    parser.add_argument("--check", action="store_true", help="Exit nonzero if any coarse alarm fires")
    parser.add_argument("--label", default="OpenGL", help="Name for second column of the plates")
    parser.add_argument("--skip-pairs", action="store_true", help="Generate just summaries and CSV")
    args = parser.parse_args()
    out = args.destination
    if out.resolve() in (args.reference.resolve(), args.candidate.resolve()):
        raise ValueError("Use a separate output folder")
    out.mkdir(parents=True, exist_ok=True)
    bad = []
    with (out/"comparison.csv").open("w", newline="") as f:
        rows = csv.writer(f, lineterminator="\n")
        rows.writerow(("scene", "rgb_mae", "rgb_rmse", "centre_mae", "coarse_luma_r",
                       "coarse_check", "metal_sha256", "portable_sha256"))
        for i, name in enumerate(MATCHED):
            a = args.reference/(name+".png")
            b = args.candidate/(name+".png")
            ref, test = load(a), load(b)
            diff = ImageChops.difference(ref, test)
            mae, rms, mid, corr, ok = metrics(ref, test, diff)
            if not ok:
                bad.append(name)
            rows.writerow([name, *(f"{n:.8f}" for n in (mae, rms, mid, corr)),
                           "pass" if ok else "review", sha(a), sha(b)])
            print(f"{name:<19} RGB MAE {mae:.4f}   centre {mid:.4f}   r {corr:.4f}")
            columns = ("Metal", args.label)
            if not args.skip_pairs:
                pair = plate_header(SIZE[0], SIZE[1]+56, columns)
                pair.paste(ref, (12, 44))
                pair.paste(test, (SIZE[0]+24, 44))
                pair.save(out/("pair-"+name+".png"), compress_level=2)
            r = i % 7
            if not r:
                summary = plate_header(416, 7*354+62, (*columns, "Absolute RGB difference  × 4"))
            y = 44+r*354
            caption = f"{name}     |     MAE {mae:.4f}     |     Centre MAE {mid:.4f}     |     Luma r {corr:.4f}"
            label(ImageDraw.Draw(summary), 12, y, caption, 16)
            amplified = diff.point([min(255, n*4) for n in range(256)]*3)
            for col, image in enumerate((ref, test, amplified)):
                thumbnail = image.resize((416, 312), Image.Resampling.LANCZOS)
                summary.paste(thumbnail, (12+col*428, y+26))
            if r == 6 or i+1 == len(MATCHED):
                summary.save(out/f"overview-{i//7+1}.jpg", quality=94, subsampling=0)
    print(f"{len(MATCHED)} pairs, {len(bad)} coarse alarms.")
    if bad:
        print("Review "+", ".join(bad))
        if args.check:
            raise SystemExit(1)


if __name__ == "__main__":
    main()
