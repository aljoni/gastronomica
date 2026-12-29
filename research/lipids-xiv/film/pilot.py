"""Recreate the rejected inclined-film pilot in a fresh verification directory only."""
from hashlib import sha256
from pathlib import Path
import sys

src, target = map(Path, sys.argv[1:])
java = src.read_text(encoding="utf-8")
start = java.index("        // Only the downhill")
end = java.index("        if(!(f>=0", start)
java = java[:start] + "        double f=factor*drop*(u+v)*(u*u+v*v)/u;\n" + java[end:]
java = java.replace("pan-film/2","pan-film/1").replace("0x50463102","0x50463101")
java = java.replace("drop=-drop;tangent=-tangent;", "drop=-drop;")
java = java.replace("az*max+3*dx*", "az*max+dx*")
if sha256(java.encode("utf-8")).hexdigest() != "f9e2eb56c5aea01308c0fdefa5aaa8b136ed15d10d0487c33998bcd26739a000":
    raise SystemExit("Pilot source differs from the original experiment")
with target.open("xb") as out:
    out.write(java.encode("utf-8"))
