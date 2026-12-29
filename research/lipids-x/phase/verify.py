"""Compare the bounded replay fixtures with an independent run."""
import json
from pathlib import Path
import math
import sys


def compare(a,b,err=3e-8):
    if isinstance(a,dict) and isinstance(b,dict) and a.keys()==b.keys():
        for k in a:compare(a[k],b[k],err)
    elif isinstance(a,list) and isinstance(b,list) and len(a)==len(b):
        for x,y in zip(a,b):compare(x,y,err)
    elif type(a) in (float,int) and type(b) in (float,int):
        if not math.isclose(a,b,abs_tol=err,rel_tol=1e-9):
            raise ValueError((a,b))
    elif a!=b:
        raise ValueError("type, structure or value differs")


if __name__=="__main__":
    p=Path(sys.argv[1])
    base=Path(__file__).resolve().parent
    read=lambda file:json.loads(file.read_text())
    observed=read(p/"summary.json")
    if observed["n"]==64 and observed["draw_g"]==3:
        compare(observed,read(base/"reference.json"))
    compare(read(p/"cold.json"),read(base/"cold.json"))
    if read(p/"cold.json")["maximum_mismatch_J"]>1e-7:
        raise ArithmeticError("slab energy")
