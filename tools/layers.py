#!/usr/bin/env python3
"""Exercise the installed CLI and verify the paired recordings against the film."""
import argparse
import hashlib
from pathlib import Path
import subprocess
import sys

REPO = Path(__file__).resolve().parents[1]
STUDY = REPO / "lasagne"
CLI = REPO / "engine/cli/build/install/gastronomica"


def check(path):
    expected = (STUDY / "reference.sha256").read_bytes()
    if (path / "SHA256SUMS").read_bytes() != expected:
        raise ValueError(f"{path} manifest differs from the reference")
    files = {"SHA256SUMS"}
    for line in expected.decode("ascii").splitlines():
        digest, name = line.split("  ")
        if name in files or Path(name).name != name:
            raise ValueError(f"unexpected entry {name}")
        files.add(name)
        if hashlib.sha256((path / name).read_bytes()).hexdigest() != digest:
            raise ValueError(f"{path / name} digest mismatch")
    if len(files) != 20 or {p.name for p in path.iterdir()} != files:
        raise ValueError(f"{path} payload set changed")
    if (path / "config.txt").read_bytes() != (STUDY / "parameters.txt").read_bytes():
        raise ValueError(f"{path} parameter defaults changed")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("out", type=Path, help="fresh output directory")
    parser.add_argument("--cli", type=Path, default=CLI, help="extracted CLI folder containing lib")
    args = parser.parse_args()
    out = args.out.resolve()
    out.mkdir(parents=True)
    java = ["java", "-Xmx512m", "-cp", str(args.cli.resolve() / "lib" / "*"),
            "org.gastronomica.cli.Main", "--layers"]
    ref, second, prep, split, wait = (out / n for n in ("reference", "replay", "prepared", "split", "wait"))
    for command in (["run", ref], ["replay", ref, second], ["prepare", prep],
                    ["bake", prep, split], ["run", wait, "wait=900"]):
        subprocess.run(java + command, check=True)
    for recording in ref, second, split:
        check(recording)
    for script in "inventory.py", "test_inventory.py":
        subprocess.run([sys.executable, "-B", "-X", "utf8", STUDY / script, ref, wait], check=True)
    print("Verified 19 film payloads on each of three paths and audited a preassembly delay.")


if __name__ == "__main__":
    main()
