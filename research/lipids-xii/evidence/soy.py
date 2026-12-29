"""Oil loss of interesterified blends. See Soy-plan.md and Soy.md for assay and provenance."""
import csv
import hashlib
import io
import itertools
import json
from math import sqrt
from pathlib import Path
import re
import statistics as st
import sys
from xml.etree import ElementTree as ET
from zipfile import ZipFile


# Source DOI 10.15482/USDA.ADC/1526431 v1, CC BY 4.0, Marsh & Martini.
# Require the reviewed archive. Read only selected XML, no spreadsheet execution.
ARCHIVE = '69676971baf3492ff75a0d19eae3373e1b71651486b800c0bfb0afbab0ac9413'
BLENDS = (20,50,100)
SETTINGS = list(itertools.product(("FCR","SCR"),(0,1),(5,22)))
HEADER = ("eiesoy_pct,cooling,hiu,storage_C,sfc90_pct,sfc90_sd,sfc48_pct,sfc48_sd,"
          "loss_R1_pct,loss_R2_pct,loss_R3_pct,loss_mean_pct,loss_sd").split(",")


def check(condition, msg="inconsistent data"):
    if not condition:
        raise ValueError(msg)


def sheets(archive, path):
    with ZipFile(io.BytesIO(archive.read("Soy-Based Fat Data/"+path))) as workbook:
        def xml(name):
            return ET.fromstring(workbook.read("xl/"+name+".xml"))
        names = [s.get("name") for s in xml("workbook").iterfind(".//{*}sheet")]
        words = ["".join(x.text or "" for x in s.iterfind(".//{*}t"))
                 for s in xml("sharedStrings")]
        for i,name in enumerate(names,1):
            result = {}
            for c in xml(f"worksheets/sheet{i}").iterfind(".//{*}c"):
                value = c.findtext("{*}v")
                if value is not None:
                    result[c.get("r")] = words[int(value)] if c.get("t") == "s" else float(value)
            yield name,result


def extract(path):
    with open(path,"rb") as stream:
        digest = hashlib.sha256()
        for part in iter(lambda:stream.read(2**20),b""):
            digest.update(part)
        check(digest.hexdigest() == ARCHIVE, "Expected verified USDA v1 archive")
        with ZipFile(stream) as archive:
            yield HEADER
            sfc = dict(sheets(archive,"Figure 4/SFC.xlsx"))
            for c in BLENDS:
                loss = dict(sheets(archive,f"Figure 9/{c}_ EIESOY Oil Loss.xlsx"))
                table = sfc[f"{c}% EIESOY"]
                for rate,h,t in SETTINGS:
                    x = []
                    check(table["A"+str(1+8*h)] == ("w HIU" if h else "wo HIU"))
                    for row,title,cols in [(2,"90 min","BCDEFGHIJKLMNOPQRS"),
                                           (4 if t==22 else 6,f"{t}°C","BCDEFGHIJ")]:
                        r = str(row+8*h+(rate=="SCR"))
                        check(table["A"+r] == title+" "+rate)
                        points = [table[col+r] for col in cols]
                        check(all(0 <= v <= 100 for v in points))
                        x.extend((st.mean(points),st.stdev(points)))
                    w = loss[f"{rate} Oil Loss {t}C"]
                    cols = "HIJK" if h else "BCDE"
                    replicates = {}
                    for row in (1,8,15):
                        label = w[cols[0]+str(row)]
                        prefix = "w" if h else "wo"
                        match = re.fullmatch(prefix+r" HIU R([1-3])(-redo)? "+str(t)+"C",label)
                        check(match, label)
                        readings = []
                        for n in range(row+2,row+6):
                            empty,full,after,cached = [w[col+str(n)] for col in cols]
                            check(0 < empty <= after <= full and full > empty)
                            y = 100*(full-after)/(full-empty)
                            check(abs(y-cached) < 1e-9, f"{c} {rate} {label} {n}: {y} vs {cached}")
                            readings.append(y)
                        replicates[int(match.group(1))] = st.mean(readings)
                    y = [replicates[i] for i in (1,2,3)]
                    yield [c,rate,h,t]+[format(v,".12g") for v in x+y+[st.mean(y),st.stdev(y)]]


def source_csv(path):
    output = io.StringIO()
    csv.writer(output,lineterminator="\n").writerows(extract(path))
    return output.getvalue()


def read(path):
    data = {}
    with open(path,encoding="utf-8",newline="") as stream:
        reader = csv.reader(stream)
        check(next(reader)==HEADER)
        for c,r,h,t,*values in reader:
            key = int(c),r,int(h),int(t)
            x,sx,z,sz,a,b,d,y,sy = map(float,values)
            check(key not in data and all(0 <= v <= 100 for v in [x,sx,z,sz,a,b,d,y,sy]))
            check(abs(y-st.mean([a,b,d])) < 1e-8 and abs(sy-st.stdev([a,b,d])) < 1e-8)
            data[key] = x,z,y,(a,b,d)
    check(set(data)=={(c,*u) for c in BLENDS for u in SETTINGS})
    return data


def scores(errors):
    return dict(signed=errors, rmse=sqrt(st.mean(x*x for x in errors)),
                bias=st.mean(errors), worst=max(map(abs,errors)))


def fit(data,hold):
    train = [k for k in data if k[0] != hold]
    test = [(hold,*setting) for setting in SETTINGS]
    def observed(k):
        return data[k][2]
    def line(rows,column,k):
        x = st.mean(data[i][column] for i in rows)
        y = st.mean(observed(i) for i in rows)
        slope = (sum((data[i][column]-x)*(observed(i)-y) for i in rows)/
                 sum((data[i][column]-x)**2 for i in rows))
        return y+slope*(data[k][column]-x)
    def matched(k):
        low,high = [b for b in BLENDS if b != hold]
        a,b = [observed((i,*k[1:])) for i in (low,high)]
        return a+(b-a)*(hold-low)/(high-low)
    q = sum((100-data[k][1])*observed(k) for k in train)/sum((100-data[k][1])**2 for k in train)
    models = dict(mean=lambda k:st.mean(observed(i) for i in train), blend=matched,
                  SFC48=lambda k:line(train,1,k), SFC90=lambda k:line(train,0,k),
                  available=lambda k:q*(100-data[k][1]),
                  SFC48_by_storage=lambda k:line([i for i in train if i[3]==k[3]],1,k))
    result = {}
    for name,model in models.items():
        predictions = [model(k) for k in test]
        result[name] = dict(**scores([p-observed(k) for k,p in zip(test,predictions)]),
                            outside=[p for p in predictions if not 0<=p<=100])
    return result


def correlations(data):
    def centered(i):
        v = [item[i] for item in data.values()]
        return [x-st.mean(v) for x in v]
    def dot(x,y):
        return sum(a*b for a,b in zip(x,y))
    def r(x,y):
        return dot(x,y)/sqrt(dot(x,x)*dot(y,y))
    return [r(centered(i), centered(2)) for i in (0,1)]


def verify():
    data = read(Path(__file__).with_name("soy.csv"))
    out = {c:fit(data,c) for c in (50,20,100)}
    # A target-blindness test. Changing withheld responses leaves all estimates unchanged.
    for hold in BLENDS:
        alternate = {k:(a,b,0.,u) if k[0]==hold else (a,b,y,u) for k,(a,b,y,u) in data.items()}
        for name,trial in fit(alternate,hold).items():
            for k,e,z in zip(SETTINGS,out[hold][name]["signed"],trial["signed"]):
                check(abs(e+data[(hold,*k)][2]-z)<1e-10)
    # The article reports the corresponding group correlations rounded to three places.
    check([round(r,3) for r in correlations(data)] == [-.722,-.788])
    return dict(correlations=correlations(data), by_withheld_blend=out)


if __name__ == "__main__":
    if len(sys.argv)==2:
        sys.stdout.write(source_csv(sys.argv[1]))
    elif len(sys.argv)==1:
        print(json.dumps(verify(),indent=2,allow_nan=False))
    else:
        sys.exit("Use no arguments for the assessment or supply the v1 archive to regenerate CSV.")
