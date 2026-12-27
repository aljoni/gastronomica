#!/usr/bin/env python3
"""Compare the desktop worker with a freshly run CLI.

Run :cli:installDist in engine and build.py in labs/desktop first. Optionally
pass an extracted portable application directory to test its libraries and JRE.
"""
import argparse
import os
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parent
ENGINE = ROOT.parents[1] / "engine"
TESTS = ROOT.parent / "macos/Tests"


def tool(name):
    if os.environ.get("JAVA_HOME"):
        return Path(os.environ["JAVA_HOME"]) / "bin" / (name + (".exe" if os.name == "nt" else ""))
    return name


def compare(package, scratch):
    # Keep the CLI on the freshly built Core and the worker on the shipped Core.
    cli = ENGINE / "cli/build/install/gastronomica/lib"
    if not cli.is_dir():
        raise SystemExit("Run the Gradle :cli:installDist task in engine first.")
    if package:
        lib = package / "lib"
        java = package / "runtime/bin" / ("java.exe" if os.name == "nt" else "java")
        worker = lib / "lab.jar"
    else:
        lib = ENGINE / "core/build/libs"
        java = tool("java")
        worker = ROOT / "build/lab.jar"
    if not worker.is_file():
        raise SystemExit(f"Missing desktop worker {worker}. Build or extract Lab first.")
    cp = os.pathsep.join(map(str, (worker, lib / "gastronomica-0.10.0.jar")))

    def observe(option, scenario):
        path = scratch / (scenario.stem + ".jsonl")
        with path.open("wb") as stream:
            subprocess.run([tool("java"), "-cp", cli / "*", "org.gastronomica.cli.Main",
                            option, scenario], cwd=ENGINE, stdout=stream, check=True, timeout=120)
        return path

    sear = observe("--json", Path("examples/moisture/sear-turn-rest.gastro"))
    loaf = observe("--oven", Path("examples/loaf.oven"))
    subprocess.run([tool("javac"), "--release", "21", "-encoding", "UTF-8", "-cp", cp,
                    "-d", scratch, TESTS / "LabEngineTest.java"], check=True, timeout=120)
    subprocess.run([java, "-Xmx128m", "-cp", str(scratch) + os.pathsep + cp, "LabEngineTest", sear],
                   check=True, timeout=180)
    subprocess.run([sys.executable, "-B", TESTS / "oven_parity.py", loaf, java, cp],
                   check=True, timeout=150)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("package", nargs="?", type=Path, help="Extracted portable Lab directory")
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        compare(args.package.resolve() if args.package else None, Path(tmp))
