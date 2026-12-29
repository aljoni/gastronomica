"""Reproduce the source study, including refused steps. No external data."""
import csv,io,sys,subprocess,json
def run(classes,n,rate,p=90,access=.22,h=120):
    args=[n,rate,p,access,h]
    job=subprocess.run(["java","-Xmx512m","-Djava.awt.headless=true","-cp",classes,
        "org.gastronomica.research.Press",*map(str,args)],capture_output=True,text=True)
    rows=list(csv.DictReader(io.StringIO(job.stdout)))
    if job.returncode:
        if 'capacity or backpressure' not in job.stderr:raise RuntimeError(job.stderr)
        return dict(inputs=args,refusal='pressure or capacity',last_s=int(rows[-1]['s']))
    if len(rows)!=33:raise ValueError("missing events")
    for j,r in enumerate(rows):
        if int(r['s'])!=j or any(float(r[k])<0 for k in ['solid_kg','retained_kg','delivered_kg','below_half_kg','dissipation_J']):
            raise ValueError(r)
        total=sum(float(r[k]) for k in ['solid_kg','retained_kg','delivered_kg'])
        if abs(total-.00026)>1e-14 or float(r['below_half_kg'])>float(r['delivered_kg']):raise ValueError(r)
        if (p==0 or access==0) and float(r['delivered_kg'])!=0:raise ValueError(r)
    return dict(inputs=args,terminal=rows[-1],max_abs={k:max(abs(float(r[k])) for r in rows) for k in ['residual_kg','residual_J']})
if __name__=='__main__':
    cases=[(n,32) for n in [8,16,24,32]]+[(16,r) for r in [1,2,4,8,16,64,128]]+[
        (16,32,0),(16,32,45),(16,32,90,0),(16,32,90,.22,0),(24,1,120,1),(24,32,120,1),(24,1,9,1),(24,32,9,1)]
    data=[run(sys.argv[1],*case) for case in cases]
    if any('refusal' in x for x in data[:4]) or 'refusal' not in data[-2] or 'terminal' not in data[-1]:
        raise ValueError(data)
    print(json.dumps(data,indent=2))
