"""Package the four local numerical studies without running the full solvers."""
import argparse
import ast
import csv
import gzip
import hashlib
import io
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
# The same documents that scientists generate from fresh experiments.
TEMPLATES = {"fire": (ROOT / "fire/graphs.py", "TEMPLATE"), "stir": (ROOT / "stir/view.py", "PAGE")}


def template(name):
    if name == "cooking":
        return (HERE / "cooking.html").read_text(encoding="utf-8")
    source, variable = TEMPLATES[name]
    tree = ast.parse(source.read_text(encoding="utf-8"))
    return next(ast.literal_eval(n.value) for n in tree.body if isinstance(n, ast.Assign)
                and getattr(n.targets[0], "id", "") == variable)


def extract(name, path):
    page = path.read_text(encoding="utf-8")
    head, tail = template(name).split("__DATA__")
    if not (page.startswith(head) and page.endswith(tail)):
        raise ValueError(f"{name} HTML does not match the research viewer")
    return json.loads(page[len(head):-len(tail)])


def cooking(path):
    """Keep every second and both observations at instantaneous interventions."""
    fields = "tick_s event exposure region cell_A_C mid_C cell_B_C food_g food_evaporated_g pan_or_oven_C".split()
    trials = {}
    with path.open(encoding="utf-8", newline="") as f:
        for r in csv.DictReader(f):
            row = [int(r["tick_s"]), r["event"], r["exposure"], r["region"]]
            row.extend(float(r[k]) if r[k] else None for k in fields[4:])
            trials.setdefault(r["trial"], []).append(row)
    counts = {"egg": 201, "bacon": 484, "steak": 985, "dry": 871, "bread": 2463}
    if counts != {k:len(v) for k,v in trials.items()}:
        raise ValueError("Expected the five complete Science of Cooking histories")
    return trials


def serialise(obj):
    return json.dumps(obj, ensure_ascii=True, separators=(",", ":"), allow_nan=False).encode()


def capture(args):
    records = {"cooking": cooking(args[0]), "fire": extract("fire", args[1]), "stir": extract("stir", args[2])}
    for name, obj in records.items():
        raw = serialise(obj)
        # Compare logical contents even when zlib versions differ.
        print(hashlib.sha256(raw).hexdigest(), name, len(raw))
        yield name, raw


def render(name, data, out):
    doc = template(name).replace("__DATA__", data.decode().replace("<", r"\u003c"))
    if name == "stir":
        start = ' load("mince");\n}\ninit();'
        if doc.count(start) != 1:
            raise ValueError("Check the default stirring view")
        doc = doc.replace(start, ''' function openStudy(){load(location.hash==="#egg"?"egg":"mince")}
 window.addEventListener("hashchange",openStudy);
 openStudy();
}
init();''')
    if name != "cooking":
        cmd = 'gastronomica --study fire new-folder' if name == "fire" else (
            'gastronomica --study mince new-folder · use egg for the second study')
        note = ('<p style="margin:1em auto;max-width:1200px;padding:0 4%">Lab · Recorded simulation'
                ' &nbsp; / &nbsp; Reproduce using CLI 0.10.0 &nbsp; <code>' + cmd + '</code></p>')
        doc = doc.replace("</footer>", note+"</footer>")
    (out / (name.title()+".html")).write_bytes(doc.encode("utf-8"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--capture", nargs=3, type=Path, metavar=("OBSERVATIONS", "FIRE_HTML", "STIR_HTML"))
    mode.add_argument("--verify", nargs=3, type=Path, metavar=("OBSERVATIONS", "FIRE_HTML", "STIR_HTML"))
    parser.add_argument("output", nargs="?", type=Path)
    args = parser.parse_args()
    if args.capture or args.verify:
        for name, raw in capture(args.capture or args.verify):
            p = HERE / (name+".json.gz")
            if args.capture:
                with p.open("wb") as dest, gzip.GzipFile(filename="", mode="wb", fileobj=dest, mtime=0) as stream:
                    stream.write(raw)
            elif gzip.decompress(p.read_bytes()) != raw:
                raise ValueError(name+" data differs from packaged study")
        return
    if not args.output:
        parser.error("Supply a destination for the HTML documents")
    out = args.output
    out.mkdir(exist_ok=True, parents=True)
    for name in ("cooking","fire","stir"):
        raw = gzip.decompress((HERE / (name+".json.gz")).read_bytes())
        if serialise(json.loads(raw)) != raw:
            raise ValueError("Invalid data in "+name)
        render(name, raw, out)
    for key, label in [("mince","Breaking Apart"), ("egg","The Art of Scrambling")]:
        dest = "Stir.html#"+key
        link = (f'<!doctype html><html lang="en"><meta charset="utf-8"><title>{label}</title>'
                f'<meta http-equiv="refresh" content="0;url={dest}"><a href="{dest}">{label}</a></html>\n')
        (out / (key.title()+".html")).write_text(link, encoding="utf-8")
    print("Built four offline film studies")


if __name__ == "__main__":
    main()
