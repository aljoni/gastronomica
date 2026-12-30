"""Build the downloadable, offline study readers from pinned public files."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]
STUDIES = json.loads((ROOT / "docs/studies.json").read_text(encoding="utf-8"))
REPO = "https://github.com/aljoni/gastronomica"
ARCHIVE = ROOT / "docs/Gastronomica-inspectors-r2.zip"
ORIGINAL = ROOT / "docs/Gastronomica-inspectors.zip"


def package(original=False):
    files = {}
    intro = ["Gastronomica | Recorded experiments", "",
             "Extract this ZIP and open either HTML file in a modern browser with JavaScript.",
             "Both work offline. Controls select recorded observations in synthetic experiments.",
             "To run new calculations follow Reproduce.md in the corresponding source tree.",
             "Neither study predicts real butter behaviour or assesses food safety.", ""]
    if not original:
        intro.extend(["Revision 2 | 30 December 2026 | Observations unchanged",
                      "XX distinguishes exported enthalpy from bath heat.",
                      "XXI separates liquid inventory from hydraulic mobility.",
                      REPO + "/blob/main/docs/ERRATA.md", ""])
    for key, spec in STUDIES.items():
        entry = spec if original else spec["r2"]
        sha = entry["commit"]
        folder = "research/lipids-" + key
        data = subprocess.check_output(["git", "show", f"{sha}:{folder}/Inspect.html"], cwd=ROOT)
        if hashlib.sha256(data).hexdigest() != entry["sha256"]:
            raise ValueError("Inspector differs from manifest")
        name = f'Lipids-{key.upper()}.html'
        files[name] = data
        intro.extend([name + " | " + spec["title"], f"{REPO}/tree/{sha}/{folder}",
                      "SHA-256 " + entry["sha256"], ""])
    files["START.txt"] = ("\n".join(intro) + "AI assistance and attribution\n" +
                          REPO + "/blob/main/docs/AI-DEVELOPMENT.md\n").encode()
    for name in ("LICENSE", "NOTICE"):
        files[name] = (ROOT / name).read_bytes()
    return files


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write", type=Path, help="write a new archive instead of comparing")
    parser.add_argument("--original", action="store_true", help="reproduce the first edition")
    args = parser.parse_args()
    files = package(args.original)
    if args.write:
        with zipfile.ZipFile(args.write, "x") as archive:
            for name, payload in files.items():
                entry = zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0))
                entry.create_system = 3
                entry.external_attr = 0o100644 << 16
                archive.writestr(entry, payload, zipfile.ZIP_DEFLATED, compresslevel=9)
    with zipfile.ZipFile(args.write or (ORIGINAL if args.original else ARCHIVE)) as archive:
        if archive.namelist() != list(files) or any(archive.read(k) != v for k, v in files.items()):
            raise ValueError("Archive contents differ from source")
    print("Verified offline package against pinned studies")


if __name__ == "__main__":
    main()
