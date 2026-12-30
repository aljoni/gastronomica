"""Source checks for editorial maintenance, separate from tagged package qualification."""
from pathlib import Path
import argparse
import os
import platform
import shutil
import subprocess

ROOT = Path(__file__).resolve().parents[2]
STUDIO = ROOT / "studio"
CROSS = STUDIO / "release/alpha/cross"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scratch", type=Path, help="Fresh directory for classes and evidence")
    out = parser.parse_args().scratch.resolve()
    out.mkdir()
    javac = ["javac", "--release", "21", "-proc:none", "-encoding", "UTF-8"]
    java = ["java", "-Djava.awt.headless=true", "-Xmx1g"]
    if platform.machine().lower() in ("x86_64", "amd64"):
        java.extend(["-XX:+UnlockDiagnosticVMOptions", "-XX:DisableIntrinsic=_dexp,_dlog,_dpow"])
    source = ROOT / "engine/core/src/main"
    core = out / "core"
    core.mkdir()
    subprocess.run([*javac, "-d", core, *sorted((source / "java").rglob("*.java"))], check=True)
    table = "org/gastronomica/ingredients.tsv"
    shutil.copyfile(source / "resources" / table, core / table)
    common = STUDIO / "src/org/gastronomica/studio"
    alt = STUDIO / "portable/src/org/gastronomica/studio"
    expected = (CROSS / "HOB1-reference.txt").read_text().splitlines()
    tests = [STUDIO / "test" / f"{name}.java" for name in ("HobDeskTest", "DirectorCheck", "ScoreRunCheck")]
    for kind in ("macos", "portable"):
        classes = out / kind
        classes.mkdir()
        src = [alt / p.name if kind == "portable" and (alt / p.name).is_file() else p
               for p in sorted(common.glob("*.java"))]
        subprocess.run([*javac, "-cp", core, "-d", classes, *src, *tests, CROSS / "LinuxHistories.java"], check=True)
        for rel in ("metal/Finish.metal", "metal/Scene.metal", "examples/Cream-timing.dcw", "examples/Tin-section.dcw"):
            shutil.copyfile(STUDIO / rel, classes / Path(rel).name)
        run = [*java, "-cp", os.pathsep.join(map(str, (core, classes)))]
        histories = subprocess.check_output([*run, "org.gastronomica.research.LinuxHistories"], text=True)
        if [" ".join(row.split()[:3]) for row in histories.splitlines()] != expected:
            raise ValueError(f"{kind} preset digest or count mismatch")
        print(f"{kind} matched {len(expected)} preset journals", flush=True)
        for test in ("HobDeskTest", "DirectorCheck"):
            subprocess.run([*run, "org.gastronomica.research." + test, out / f"{kind}-{test}"], check=True)
        subprocess.run([*run, "org.gastronomica.studio.ScoreRunCheck"], cwd=ROOT, check=True)


if __name__ == "__main__":
    main()
