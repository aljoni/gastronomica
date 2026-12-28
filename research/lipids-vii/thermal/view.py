"""Embed audited thermal histories into a single offline viewer. No source writes."""
import csv
import hashlib
import io
import json
import math
from pathlib import Path
import re
import sys

HERE = Path(__file__).resolve().parent
EXPECTED = dict(line.split()[::-1] for line in (HERE / "reference.sha256").read_text().splitlines())


def embed(folder, group):
    report = json.loads((folder / "audit.json").read_text(encoding="utf-8"))
    count = 30 if group == "main" else 4
    if report["cases"] != count or report["states"] != count*182:
        raise ValueError(f"unexpected {group} report")
    raw = (folder / "history.csv").read_bytes()
    digest = hashlib.sha256(raw).hexdigest()
    if digest != EXPECTED[group+"/history.csv"]:
        raise ValueError(f"{group} differs from verified history, inspect before embedding: {digest}")
    text = raw.decode("ascii")
    reader = csv.reader(io.StringIO(text))
    labels = next(reader)
    ids = set()
    for row in reader:
        if (len(row) != len(labels) or not re.fullmatch(r"[a-zA-Z0-9._]+", row[0])
                or not all(math.isfinite(float(x)) for x in row[1:])):
            raise ValueError("invalid numeric row")
        ids.add(row[0])
    if len(ids) != count:
        raise ValueError("unexpected experiment count")
    return text, group + "  " + digest


if len(sys.argv) not in (3, 4):
    raise SystemExit("Usage: python3 -IB view.py MAIN_DIR NEW_HTML [FINE_DIR]")
history, signature = embed(Path(sys.argv[1]), "main")
if len(sys.argv) == 4:
    extra, extra_signature = embed(Path(sys.argv[3]), "fine")
    history += extra.split("\n", 1)[1]
    signature += "\n" + extra_signature
html = (HERE / "viewer.html.in").read_text(encoding="utf-8")
html = html.replace("%%CSV%%", history).replace("%%SIGNATURE%%", signature)
with Path(sys.argv[2]).open("x", encoding="utf-8", newline="\n") as output:
    output.write(html)
print(signature)
