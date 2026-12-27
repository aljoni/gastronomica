"""Compile and run Gastronomica Lab's layered-material workbench with JDK 21."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
DEFAULT = HERE.parents[1] / "engine" / "cli" / "build" / "install" / "gastronomica" / "bin"
DEFAULT /= "gastronomica.bat" if os.name == "nt" else "gastronomica"


def tool(name):
    home = os.getenv("JAVA_HOME")
    if not home:
        return name
    return str(Path(home) / "bin" / (name + (".exe" if os.name == "nt" else "")))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("recording", nargs="?", type=Path, help="complete recording directory")
    parser.add_argument("--cli", default=DEFAULT, type=Path, help="trusted installed CLI launcher path")
    group = parser.add_mutually_exclusive_group()
    group.add_argument("--test", action="store_true", help="exercise UI and data controls off screen")
    group.add_argument("--window-test", action="store_true", help="exercise a temporary live window")
    parser.add_argument("--capture", type=Path, help="create this new folder for test panels")
    parser.add_argument("--cli-test", action="store_true", help="also run and verify a short CLI study")
    args = parser.parse_args()
    testing = args.test or args.window_test
    if testing and not args.recording:
        parser.error("tests need a recording")
    if not testing and (args.capture or args.cli_test):
        parser.error("--capture and --cli-test require a test mode")
    files = sorted(HERE.glob("*.java"))
    entry = "org.gastronomica.lab.layers.LasagneLab"
    flags = ["-Xmx512m"]
    params = [args.cli.absolute()]
    if args.recording:
        params.append(args.recording.absolute())
    if testing:
        files += sorted((HERE / "tests").glob("*.java"))
        entry += "Test"
        params += ["window" if args.window_test else "headless", "cli" if args.cli_test else "viewer"]
        if args.capture:
            params.append(args.capture.absolute())
        if args.test:
            flags.append("-Djava.awt.headless=true")
    with tempfile.TemporaryDirectory(prefix="layers-lab-") as classes:
        if testing:
            params.append(classes)
        subprocess.run([tool("javac"), "--release", "21", "-encoding", "UTF-8",
                        "-Xlint:all", "-Werror", "-d", classes, *files], check=True)
        subprocess.run([tool("java"), *flags, "-cp", classes, entry, *params], check=True)


if __name__ == "__main__":
    main()
