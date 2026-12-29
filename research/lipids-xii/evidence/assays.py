"""Optional local reanalyses of the cited butter and network assays. See README.md."""
import csv
import itertools
import json
from math import exp,log,log10,sqrt
from pathlib import Path
from statistics import mean
import sys


def check(ok):
    if not ok:
        raise ValueError("check assay schema, numbers, units and coverage")


def table(file,header):
    reader = csv.reader(file)
    check(next(reader)==header.split(","))
    return list(reader)


def scores(errors):
    return dict(errors=errors,rmse=sqrt(mean(v*v for v in errors)),bias=mean(errors),
                worst=max(map(abs,errors)))


def plug(file):
    series = {}
    ratios = []
    changed = []
    constant,reciprocal = [],[]
    for group,a,h,y in table(file,"series,area_cm2,h_cm,pct"):
        a,h,y = map(float,(a,h,y))
        check(group in ("1","2","3") and 0<a<1e4 and 0<h<1e4 and 0<y<=100)
        if group not in series:
            series[group] = h,y
        else:
            H,Y = series[group]
            constant.append(Y-y)
            reciprocal.append(Y*H/h-y)
            ratios.append(h*y/(H*Y))
            if h!=H:
                changed.append(len(ratios)-1)
    check(set(series)==set("123") and len(ratios)==5 and len(changed)==2)
    return dict(thickness_ratio=ratios,constant=scores(constant),reciprocal=scores(reciprocal),
                changed_constant=scores([constant[i] for i in changed]),
                changed_reciprocal=scores([reciprocal[i] for i in changed]))


def paper(file):
    grade,series = {},{}
    for group,g,d,c,s in table(file,"group,grade,diameter_cm,conventional_pct,continuous_pct"):
        d,c,s = map(float,(d,c,s))
        check(0<c<=100 and 0<s<=100)
        if group=="grade":
            check(d==12.5 and g not in grade)
            grade[g] = c,s
        else:
            check(group=="size" and g=="medium" and d not in series)
            series[d] = c,s
    check(set(series)=={9,11,12.5,15} and set(grade)=={"fine","medium","coarse"})
    def test(exponent):
        return scores([series[9][i]*(d/9)**exponent-series[d][i]
                       for i in (0,1) for d in (11,12.5,15)])
    return dict(constant=test(0),area=test(2),
                grade_span=[max(a)-min(a) for a in zip(*grade.values())])


def texture():
    # Ziarno et al. Table 4, CC BY 4.0, transcribed and credited in Lipids XI.
    path = Path(__file__).resolve().parents[2]/"lipids-xi/contact/texture.csv"
    with path.open(encoding="utf-8") as stream:
        data = list(csv.DictReader(stream))
    check(len(data)==8)
    comparisons = {}
    for q,unit in [("H","N"),("S","Ns")]:
        for when in ("30m","20"):
            values = [(float(r[q+"4_"+unit]),float(r[q+when+"_"+unit])) for r in data]
            check(all(min(v)>0 for v in values))
            tests = {}
            for method in ("mean","add","ratio"):
                errors = []
                for i,(x,y) in enumerate(values):
                    fit = values[:i]+values[i+1:]
                    if method=="mean":
                        pred = mean(b for a,b in fit)
                    elif method=="add":
                        pred = x+mean(b-a for a,b in fit)
                    else:
                        pred = x*exp(mean(log(b/a) for a,b in fit))
                    errors.append(pred-y)
                tests[method] = dict(**scores(errors),negative=sum(
                    v+y<0 for v,(_,y) in zip(errors,values)))
            comparisons[q+when] = tests
    return comparisons


def permeability(file):
    marks = {g:[] for g in "MAB"}
    for g,x,y in table(file,"material,x,y"):
        x,y = float(x),float(y)
        check(g in marks and 211 <= x <= 1189 and 72 <= y <= 946)
        marks[g].append((x,y))
    def assess(rows):
        # Independent local re-read using the XI crop and logarithmic ticks.
        points = [(.1*4**((x-205)/908),5-3*(y-66)/886) for x,y in rows]
        def logit(s):
            return log10(s/(1-s))
        def evaluate(f):
            (s0,y0),(s1,y1) = points[:2]
            slope = (y1-y0)/(f(s1)-f(s0))
            return [y0+slope*(f(s)-f(s0))-y for s,y in points[2:]]
        return dict(power=evaluate(log10),exponential=evaluate(float),odds=evaluate(logit))
    errors, ranges, difference = {},{},[]
    for material,rows in marks.items():
        rows.sort()
        check(len(rows)==(4 if material=="M" else 3))
        check(all(a[0]+12<b[0] for a,b in zip(rows,rows[1:])))
        current = assess(rows)
        windows = {k:[] for k in current}
        for signs in itertools.product([-6,6],repeat=2*len(rows)):
            moved = [(x+signs[2*i],y+signs[2*i+1]) for i,(x,y) in enumerate(rows)]
            for key,values in assess(moved).items():
                windows[key].append(sum(e*e for e in values))
        paired = [x-y for x,y in zip(windows["exponential"],windows["power"])]
        difference.append((min(paired),max(paired)))
        for key,values in current.items():
            errors.setdefault(key,[]).extend(values)
            ranges.setdefault(key,[]).append((min(windows[key]),max(windows[key])))
    return dict(models={k:dict(**scores(v),corner_range=[sqrt(sum(a)/len(v)) for a in zip(*ranges[k])])
                        for k,v in errors.items()},
                delta_mse_exp_minus_power=[sum(a)/4 for a in zip(*difference)])


def network(file):
    data = []
    for group,s,network,bulk in table(file,"material,s,network,bulk_Pa"):
        value = float(s)
        check(group in ("M","A","B") and network in ("0","1") and 0<value<1)
        check(bulk==">642" or 0 <= float(bulk) < 642)
        data.append((group,value,int(network),bulk==">642"))
    check(len(data)==12 and all(sum(g==key for g,*_ in data)==4 for key in "MAB"))
    return dict(min_fraction_errors=min(sum((s>=t)!=p for _,s,p,_ in data)
                                        for t in [1.]+[s for _,s,_,_ in data]),
                censored_as_yes_errors=sum(big!=p for _,_,p,big in data),
                gap=max(s for _,s,p,_ in data if not p)-min(s for _,s,p,_ in data if p))


if __name__=="__main__":
    commands = {"plug":plug,"paper":paper,"permeability":permeability,"network":network}
    if len(sys.argv)!=2 or sys.argv[1] not in [*commands,"texture"]:
        sys.exit("Use texture, or supply plug, paper, permeability or network with CSV on stdin.")
    print(json.dumps(texture() if sys.argv[1]=="texture" else commands[sys.argv[1]](sys.stdin),
                     indent=2,allow_nan=False))
