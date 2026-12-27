"""Derive the insert-only renderer from the approved, immutable native studio."""
from pathlib import Path
import shutil,sys
score=Path(__file__).resolve().parent
base=score.parent/'film'
work=Path(sys.argv[1]);work.mkdir(parents=True,exist_ok=True)
for f in ('Camera.swift','Cue.swift','Reading.swift','Pieces.swift','Coating.metal','Parcels.metal','adapt.py','build.sh','Finish.metal'):
    shutil.copyfile(base/f,work/f)
if not (work/'states').exists():(work/'states').symlink_to((base/'states').resolve())
s=(base/'Titles.swift').read_text()
where='        if c.card=="credits"'
assert s.count(where)==1
s=s.replace(where,(score/'newcards.swift').read_text()+'\n'+where)
fields="""        case "fold":
            large="A warmer face comes into view"
            aside="Lift and turnover are modelled"
        case "thread":
            large="Many clumps, different histories"
            aside="Surface strands are illustrative"
        case "trail":
            large="Distance travelled"
        case "lift":
            large="Contact lost, then regained"
            aside="Support   "+f(o["contactMm2"]!/100,0)+" cm²"
        case "wide":
            large="The blade makes another pass"
            aside="Single-layer model"
        case "firstgel":
            large="The still egg sets from below"
            aside="Aggregated protein   "+f(o["coagulated"]!*100)+"%"
        case "late":
            large="The blade interrupts the network"
            aside="Connected groups   "+v("groups",0)
"""
s=s.replace('        case "raw":',fields+'        case "raw":')
(work/'Titles.swift').write_text(s)
