"""Independent arithmetic on Chiu et al. Tables I, II, V. No source tables bundled."""
import re,sys,math,json,hashlib
from pathlib import Path

def read(pdf,txt):
    if hashlib.sha256(pdf.read_bytes()).hexdigest()!='ee0a6a7cacb147a58d9ed74b18aaa3a9d959d2456c11aa6489819158aaa1785b':
        raise ValueError("Different paper revision. Inspect before using.")
    lines=txt.read_text().splitlines()
    def numbers(label,count):
        rows=[]
        for line in lines:
            s=line.strip()
            if s.startswith(label+' '):
                v=re.findall(r'(?<!\d)-?\d+,\d+',s)
                if len(v)==count: rows.append([float(x.replace(',','.')) for x in v])
        if len(rows)!=1: raise ValueError((label,count,len(rows)))
        return rows[0]
    y=numbers('Oleína',1)[0]/100
    assert abs(y+numbers('Estearina',1)[0]/100-1)<1e-13
    tab=[numbers(k,3) for k in ['C14:0','C16:0','C16:1','C18:0','C18:1','C18:2','C18:3']]
    for col in zip(*tab):assert abs(sum(col)-100)<1e-10
    return y,tab,[numbers(k,z)[-1] for k,z in [('Gordura de frango',5),('Estearina',5),('Oleína',4)]]

def solve(y,tab,h):
    def calc(rows,q):
        return [s-a+q*(l-s) for a,s,l in rows]
    def rms(v):return math.sqrt(sum(z*z for z in v)/len(v))
    def bound(q):return max(map(abs,calc(tab,q)))
    # Minimax of a piecewise linear convex envelope on [0,1].
    lines=[(sign*(s-a),sign*(l-s)) for a,s,l in tab for sign in [-1,1]]
    crossings=[(b-a)/(m-n) for a,m in lines for b,n in lines if m!=n]
    q=min([0.,1.]+[x for x in crossings if 0<x<1],key=bound)
    err=calc(tab,y)
    o=sum((a-s)*(l-s) for a,s,l in tab)/sum((l-s)**2 for a,s,l in tab)
    def enthalpy(q):return calc([h],q)[0]
    return dict(sign= 'residuals = reconstructed feed minus reported feed',
            FA_residual_pp=err,FA_rms_pp=rms(err),best_L2_olein=o,best_L2_rms_pp=rms(calc(tab,o)),
            best_max_olein=q,best_max_error_pp=bound(q),
            extra_box_radius_pp_each=(bound(q)-.10)/2,
            inconsistent_even_rounding=sum(abs(v)>.1+.0005*abs(l-s) for v,(_,s,l) in zip(err,tab)),
            DSC_gap_J_g=enthalpy(y),DSC_best_abs_gap_J_g=min(map(abs,[enthalpy(0),enthalpy(1)])))
if __name__=='__main__':
    if not __debug__:raise RuntimeError("Checks required")
    print(json.dumps(solve(*read(*map(Path,sys.argv[1:]))),sort_keys=True,indent=2))
