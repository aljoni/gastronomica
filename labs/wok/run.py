"""Start the live scientific window directly from the research sources with JDK 21."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
CORE = HERE.parents[1] / "engine/core/src/main"


def java(exe):
    home = os.environ.get("JAVA_HOME")
    if not home:
        return exe
    return str(Path(home) / "bin" / (exe + (".exe" if os.name == "nt" else "")))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--test", action="store_true", help="Run the controls without a display")
    args = parser.parse_args()
    files = sorted((CORE / "java/org/gastronomica").rglob("*.java")) + sorted(HERE.glob("*.java"))
    entry = "org.gastronomica.WokLab"
    opts = ["-Xmx256m"]
    if args.test:
        files.append(HERE / "tests/WokLabTest.java")
        entry += "Test"
        opts.append("-Djava.awt.headless=true")
    with tempfile.TemporaryDirectory(prefix="gastronomica-wok-") as classes:
        subprocess.run([java("javac"), "--release", "21", "-encoding", "UTF-8",
                        "-d", classes, *files], check=True)
        path = os.pathsep.join((classes, str(CORE / "resources")))
        subprocess.run([java("java"), *opts, "-cp", path, entry], check=True)


if __name__ == "__main__":
    main()
