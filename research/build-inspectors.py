"""Build standalone public HTML copies from verified Lipids I–VI replay outputs."""
import argparse
import hashlib
from pathlib import Path
import subprocess
import sys


RESEARCH = Path(__file__).resolve().parent
STAGES = {"I": 11, "II": 20, "III": 20, "IV": 20, "V": 74, "VI": 135}
COPIES = {
    "I": [("Butter-in-section.html", "I-Butter.html")],
    "II": [("Inspector.html", "II-Inspector.html"), ("Film.html", "II-Film.html")],
    "V": [("Inspector.html", "V-Inspector.html")],
}
BUILDERS = {
    "III": [("inspect3.py", ".", "III-Inspector.html"), ("filter-view.py", ".", "III-Outlet.html")],
    "IV": [("inspect-iv.py", ".", "IV-Inspector.html"), ("pan-view.py", ".", "IV-Receiver.html")],
    "VI": [("desk/build.py", "Main/view.json", "VI-Inspector.html")],
}


def digest(path):
    value = hashlib.sha256()
    with path.open("rb") as source:
        for chunk in iter(lambda: source.read(1024**2), b""):
            value.update(chunk)
    return value.hexdigest()


def verify(stage, study):
    folder = RESEARCH / ("lipids" if stage == "I" else "lipids-" + stage.lower())
    records = (folder / "reference.sha256").read_text(encoding="ascii").splitlines()
    seen = set()
    for row in records:
        expected, name = row.split("  ", 1)
        path = (study / name).resolve(strict=True)
        if not path.is_relative_to(study) or path in seen or digest(path) != expected:
            raise ValueError(f"{stage} reference mismatch at {name}")
        seen.add(path)
    if len(seen) != STAGES[stage]:
        raise ValueError(f"Unexpected {stage} manifest length")
    return folder


def build(stage, folder, study, destination):
    for filename, target in COPIES.get(stage, []):
        data = (study / filename).read_bytes()
        if stage == "V":
            # Preserve the reference HTML, including its embedded history, in Study.
            label = b'<div class="kicker">Private numerical study</div>'
            if data.count(label) != 1:
                raise ValueError("Unexpected V viewer label")
            data = data.replace(label, b'<div class="kicker">Computational research</div>')
        with (destination / target).open("xb") as out:
            out.write(data)
        yield target
    for script, source, target in BUILDERS.get(stage, []):
        subprocess.run([sys.executable, "-IB", str(folder / script), str(study / source),
                        str(destination / target)], check=True)
        yield target


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("destination", type=Path, help="New directory for pages and SHA256SUMS")
    parser.add_argument("studies", nargs="+", metavar="PHASE=STUDY", help="e.g. IV=/path/to/run/Study")
    args = parser.parse_args()
    studies = {}
    for pair in args.studies:
        key, _, name = pair.partition("=")
        if key not in STAGES or key in studies or not name:
            parser.error("Use each of I, II, III, IV, V, VI at most once with its own Study directory")
        studies[key] = Path(name).resolve(strict=True)

    destination = args.destination.absolute()
    if destination.exists() or destination.is_symlink():
        parser.error("The destination must be new")
    if any(destination.resolve().is_relative_to(study) for study in studies.values()):
        parser.error("Keep the destination outside all Study directories")
    sources = {key: verify(key, studies[key]) for key in STAGES if key in studies}
    destination.mkdir()
    lines = []
    for stage, folder in sources.items():
        for target in build(stage, folder, studies[stage], destination):
            lines.append(f"{digest(destination / target)}  {target}\n")
    with (destination / "SHA256SUMS").open("x", encoding="ascii", newline="\n") as output:
        output.writelines(lines)
    print(f"Built {len(lines)} standalone inspectors in {destination}")


if __name__ == "__main__":
    main()
