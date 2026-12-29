"""Offline inspector for the audited reference histories. No remote resources."""
import base64
import csv
import json
from pathlib import Path
import sys


def build(root):
    if not (root/"audit.json").is_file():
        raise ValueError("Audit the run first")
    text = (Path(__file__).with_name("inspector.html.in")).read_text(encoding="utf-8")
    raw = (root/"plug.csv").read_bytes()
    with (root/"drift.csv").open(encoding="utf-8") as stream:
        drift = list(csv.DictReader(stream))
    if [a["channel"] for a in drift] != ["firstTap","secondTap","valve2x","valve10x"]:
        raise ValueError("missing challenge")
    text = text.replace("@DRIFT@", json.dumps(drift).replace("<", r"\u003c"))
    text = text.replace("@PLUG@", base64.b64encode(raw).decode("ascii"))
    with (root/"Receiver.html").open("x", encoding="utf-8", newline="\n") as f:
        f.write(text)


if __name__ == "__main__":
    build(Path(sys.argv[1]))
