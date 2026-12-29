"""Optional raw-data challenge. CC BY 4.0, De Witte et al., DOI 10.5281/zenodo.10370349.
Only derivatives distributed. Pass a directory containing the two original CSVs.
"""
import csv
from pathlib import Path
import json
import sys
import hashlib

PINS={
    "TAG_PO_extraction.csv":"0a93b880a6eb413e30a8369c2c4ab3e1e09d58c0ca41625e720d5f48ee7b9615",
    "DSC_PO_crystallization.csv":"1f305d59796e3987d77976915ef39e9648dfb32cc5e2690c156756c623a79c6f"
}


def read(path):
    if hashlib.sha256(path.read_bytes()).hexdigest() != PINS[path.name]:
        raise ValueError("source changed")
    with path.open(encoding="utf-8-sig") as f:
        return list(csv.reader(f,delimiter=";"))


def parse(x):
    return float(x.replace(",","."))


def composition(rows):
    keys=rows[2][3:7]
    # Equivalent-carbon-number bands, no imputation for AOS/SSS and no renormalisation.
    tags={r[1]:dict(zip(["feed"]+keys,map(parse,r[2:7]))) for r in rows[3:] if all(r[2:7])}
    if len(tags)!=17 or sorted(keys)!=["FC20","FC25","SC20","SC25"]:
        raise ValueError("table")
    out={}
    for k in keys:
        lim,tag=min((v["feed"]/v[k],a) for a,v in tags.items() if v[k]>0)
        out[k]=dict(maximum_extract_percent=round(100*lim,6),limiting_TAG=tag)
    for t in ["20","25"]:
        fast,slow="FC"+t,"SC"+t
        p=tags["PPP"]
        out[t]=dict(equal_recovery_mass_ratio=round(p[slow]/p[fast],6))
        for k,fast_y in (("equal_mass",.06),("smaller_fast",.04)):
            slow_y=.06
            if not all(y*v[q]<=v["feed"] for v in tags.values()
                       for q,y in [(fast,fast_y),(slow,slow_y)]):
                raise ArithmeticError("negative remainder")
            out[t][k+"_PPP_recovery_percent_fast_slow"]=[
                round(100*y*p[q]/p["feed"],6) for q,y in [(fast,fast_y),(slow,slow_y)]]
    out["reported_panel_sums_pct"]={k:round(sum(w[k] for w in tags.values()),3)
                                    for k in ["feed"]+keys}
    return out


def contrast(q,t,w):
    return q(t)-(q(t-w)+q(t+w))/2


def shape(rows,shift):
    tests={}
    for col in (0,5,10,15):
        key=rows[0][col+1]
        target=int(key[-2:])
        ramp=(70-target)/(20 if key.startswith("FC") else 1)
        series=[]
        for rep in (1,2,3):
            # Convert W/g to mW/g and use a fixed 0.05 min sampling grid.
            data={round(parse(r[col])*20):1000*parse(r[col+rep]) for r in rows[3:] if r[col+rep]}
            def q(t):
                j=round((ramp+t+shift)*20)
                return sum(data[i] for i in range(j-5,j+6))/11
            result={}
            for w in (5,10):
                sample=[(contrast(q,t,w),t) for t in range(5+w,59-w)]
                low,high=min(sample),max(sample)
                # Constrain only the sign of curvature, allowing arbitrary affine drift
                # and either common sign of the release. One sample error e contributes
                # at most 2e to this contrast.
                result[str(w)]=dict(min_max_mW_g=[round(low[0],6),round(high[0],6)],
                                    times_min=[low[1],high[1]],
                                    lower_bound_sup_error_mW_g=round(max(0,min(-low[0],high[0])/2),6))
            series.append(result)
        tests[key]=series
    return tests


def audit(path):
    raw=read(path/"DSC_PO_crystallization.csv")
    centered=shape(raw,0)
    sensitivity={}
    for offset in (-.25,0,.25):
        allrows=shape(raw,offset)
        sensitivity[str(offset)]={}
        for w in ("5","10"):
            lbs=[run[w]["lower_bound_sup_error_mW_g"] for group in allrows.values() for run in group]
            sensitivity[str(offset)][w]=dict(reversals=sum(e>0 for e in lbs),min_bound_mW_g=min(lbs))
    return dict(temperature_clock_shift_min=sensitivity,trace_checks=centered,
                composition=composition(read(path/"TAG_PO_extraction.csv")))


if __name__=="__main__":
    print(json.dumps(audit(Path(sys.argv[1])),indent=2,sort_keys=True,allow_nan=False))
