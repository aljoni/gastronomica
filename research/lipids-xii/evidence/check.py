"""Run all included assays and numerical interface checks without internet access."""
import io
from math import isclose
from pathlib import Path
import runpy


def source(name):
    return runpy.run_path(str(Path(__file__).with_name(name+".py")))


def require(ok):
    if not ok:
        raise ValueError("evidence regression")


def compare(actual,expected):
    require(isclose(actual,expected,rel_tol=1e-7,abs_tol=1e-10))


def main():
    tests = source("assays")
    # Synthetic parsing and balance fixtures. Published rows stay with their sources.
    a = tests["plug"](io.StringIO("series,area_cm2,h_cm,pct\n"
              "1,1,1,10\n1,1,2,5\n1,2,1,10\n2,1,1,30\n2,2,1,30\n"
              "3,1,1,60\n3,1,2,30\n3,2,1,60\n"))
    compare(a["reciprocal"]["rmse"],0)
    b = tests["paper"](io.StringIO("group,grade,diameter_cm,conventional_pct,continuous_pct\n"
             +"".join(f"grade,{g},12.5,2,3\n" for g in ("medium","coarse","fine"))
             +"".join(f"size,medium,{d},2,3\n" for d in (9,11,12.5,15))))
    compare(b["constant"]["rmse"],0)
    series = "".join(f"{g},{300+90*i},{160+50*i}\n"
                     for g,n in zip("MAB",(4,3,3)) for i in range(n))
    c = tests["permeability"](io.StringIO("material,x,y\n"+series))
    compare(c["models"]["power"]["rmse"],0)
    network = "".join(f"{g},{v},{flag},{load}\n" for g in "MAB"
                      for v,flag,load in ((.1,0,7),(.2,0,8),(.3,1,">642"),(.4,1,">642")))
    d = tests["network"](io.StringIO("material,s,network,bulk_Pa\n"+network))
    require(d["censored_as_yes_errors"]==d["min_fraction_errors"]==0)
    texture = tests["texture"]()
    require(texture["H20"]["add"]["negative"]==texture["S20"]["add"]["negative"]==2)
    print("Assay fixtures and XI texture repeat OK")
    soy = source("soy")["verify"]()["by_withheld_blend"]
    compare(soy[50]["SFC48"]["rmse"],11.7875265047)
    require(len(soy[100]["SFC48_by_storage"]["outside"])==8)
    print("Group correlations, held blend predictions and response masking OK")
    d = source("sessile")["verify"]()
    compare(d["equilibrium"][60]["apex_Pa"],19.04283327)
    print("Laplace pressure, sphere, published numerical examples, refinement and refusal OK")
    c = source("spurious")["verify"]()
    compare(c[-1]["offset"]["peak_component"],.208425844)
    print("Projection, pressure balance and offset curvature failure repeated")


if __name__=="__main__":
    main()
