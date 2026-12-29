"""Independent intact-charge thermodynamic anchors using Decimal arithmetic.
Data adapted from Gerlei et al. 2024, CC BY 4.0. See Evidence.md.
"""
import argparse
import csv
from decimal import Decimal as D
from itertools import product
import json
from pathlib import Path
import re
from xml.etree import ElementTree as ET

NAMES = ("AMF","AMF41")
T = (10,20,30,35)


def source(xml):
    """Optional independent verification of all 36 unique input values."""
    root=ET.parse(xml).getroot()
    if "10.3390/foods13203305" not in [e.text for e in root.iter("article-id")]:
        raise ValueError("article")
    def table(j):
        record = root.find(".//table-wrap[@id='foods-13-03305-t00%d']"%j)
        for row in record.iter("tr"):
            cells=[''.join(e.itertext()) for e in row]
            if cells[0] in NAMES:
                yield cells
    def pair(text):
        match=re.match(r'([0-9.]+)\s*±\s*([0-9.]+)',text)
        return tuple(map(D,match.groups()))
    melting={name:pair(fields[-1]) for name,*fields in table(3)}
    records=list(table(4))
    return {key:tuple(pair(c) for row in records if row[0]==key for c in row[1:])+(melting[key],)
            for key in NAMES}


def load(path):
    with path.open(encoding="utf-8") as f:
        data=list(csv.DictReader(f))
    out={}
    for key in NAMES:
        selected=[r for r in data if r["sample"]==key]
        if tuple(int(r["C"]) for r in selected)!=T:
            raise ValueError("anchor temperatures")
        scale={(D(r["H_J_g"]),D(r["H_spread_J_g"])) for r in selected}
        if len(scale)!=1:
            raise ValueError("heat scale")
        out[key]=tuple((D(r[method+"_pct"]),D(r[method+"_spread_pp"]))
                       for method in ("pNMR","DSC") for r in selected)+(scale.pop(),)
    return out


def heating(inputs,grams):
    """Per-intact-charge energy, relative to intact heating proxy at 10 C."""
    s,d,heat=inputs[:4],inputs[4:8],inputs[8]
    for a in (s,d):
        if not D(100)>=a[0]>a[1]>a[2]>a[3]>=0:
            raise ValueError("non-monotone fraction")
    if heat<=0 or not grams.is_finite() or grams<=0:
        raise ValueError("scale")
    results={}
    for law in ("split","flat"):
        for i,t in enumerate(T):
            area=d[0]-d[i] if law=="split" else (d[0]-d[3])*(s[0]-s[i])/(s[0]-s[3])
            results[f"{law}_{t}_stored_J"]=grams*(2*(t-10)+heat*area/100)
        for i,j in [(10,20),(20,30),(20,35),(10,35)]:
            results[f"{law}_{i}_to_{j}_J"]=results[f"{law}_{j}_stored_J"]-results[f"{law}_{i}_stored_J"]
    for i,t in enumerate(T):
        results[f"solid_{t}_g"]=grams*s[i]/100
    return results


def analyse(data,grams):
    output={"mass_g":float(grams)}
    # At most 2^9 corners, sweeping all reported +/- entries jointly.
    for name,pairs in data.items():
        centre=heating([x for x,_ in pairs],grams)
        cases=[heating(v,grams) for v in product(*[(x-u,x+u) for x,u in pairs])]
        output[name]={k:[float(round(value,8)) for value in [centre[k],min(a[k] for a in cases),
                                                            max(a[k] for a in cases)]]
                      for k in sorted(centre)}
    return output


if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--input",type=Path,default=Path(__file__).resolve().parents[2]/"lipids-viii/phase/material.csv")
    p.add_argument("--article",type=Path,help="optional public article XML")
    p.add_argument("--mass-g",type=D,default=D(20))
    args=p.parse_args()
    data=load(args.input)
    if args.article and source(args.article)!=data:
        raise ValueError("tables disagree with historic file")
    print(json.dumps(analyse(data,args.mass_g),indent=2,sort_keys=True,allow_nan=False))
