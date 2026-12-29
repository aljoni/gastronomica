"""Run only reviewed Studio 0.3.0-alpha archives on their own target OS.
From the source root: python3 -IB studio/release/pan/ci/test.py packages SYSTEM
Requires Python 3.12+, JAVA_HOME (JDK 21) and a graphical session on portable targets.
"""
import csv
import os
from pathlib import Path
import platform
import re
import runpy
import shutil
import subprocess
import sys
import tarfile
import tempfile

STUDIO = Path("studio").resolve()
CROSS = STUDIO / "release/alpha/cross"
DCW = STUDIO / "release/dcw"
legacy = runpy.run_path(str(DCW / "ci/qualify.py"))
need, sha = legacy["need"], legacy["sha"]
TARGETS = {
    "macos": ("Darwin", "arm64", "macos-arm64.zip"),
    "windows": ("Windows", "amd64", "windows-x86_64.zip"),
    "linux": ("Linux", "x86_64", "linux-x86_64.tar.gz"),
    "arm64": ("Linux", "aarch64", "linux-arm64.tar.gz"),
}
# Full journal bytes. Continue starts at the stored Direct state at second 180.
JOURNALS = {
    "Direct": "207223b936e7eee38b278c537b83bb7e0aa15103363cdf9a103da0e80288d642",
    "Reverse": "3161a6ead63b76a05cf02b46efb2249808e248f71183d3c671fe9fb45de4dfac",
    "Column": "a08745365d462c59f6a862ffee995df7ffac40770f0698ade4f00023205a032b",
    "Closed": "0e3e54448ead7f7bbdffbb8d6f59dabb4ed3741a5aa49f2ea47555917b9411ad",
    "Continue": "166c74e92592dc78f0b897ae5079526aef082bb63b9fbe4128a7a335c82cecd2",
}
MATH = ["-XX:+UnlockDiagnosticVMOptions", "-XX:DisableIntrinsic=_dexp,_dlog,_dpow"]
RESEARCH = "org.gastronomica.research."


def package(folder, system):
    os_name, arch, suffix = TARGETS[system]
    need((platform.system(), platform.machine().lower()) == (os_name, arch), "Wrong runner for " + system)
    name = "Gastronomica-Studio-0.3.0-alpha-" + suffix
    entries = (folder / "SHA256SUMS").read_text(encoding="utf-8").splitlines()
    hashes = {}
    for line in entries:
        match = re.fullmatch(r"([a-f0-9]{64}) [ *]([A-Za-z0-9_.+-]+)", line)
        need(match and match[2] not in hashes, "Malformed or duplicate archive hash")
        hashes[match[2]] = match[1]
    path = folder / name
    need(name in hashes and not path.is_symlink() and sha(path) == hashes[name], "Archive mismatch " + name)
    print("Verified", hashes[name], name, flush=True)
    return path


def inventory(root):
    files = {}
    for p in root.rglob("*"):
        if p.is_symlink():
            link = os.readlink(p)
            need(not os.path.isabs(link) and p.resolve(strict=True).is_relative_to(root), "External or broken link")
            files[p.relative_to(root)] = link
        elif p.is_file():
            files[p.relative_to(root)] = sha(p)
        else:
            need(p.is_dir(), "Unexpected installed member")
    return files


def schedule(text):
    rows = list(csv.DictReader(text.splitlines()))
    need(len(rows) == 420, "Expected 420 presentation frames")
    for i, row in enumerate(rows):
        need(int(row["frame"]) == i and float(row["presentation_s"]) == i / 60
             and int(row["record_s"]) == min(i, 360) and float(row["requested_s"]) == min(i, 360)
             and int(row["shot"]) == (1 if i < 180 else 2)
             and int(row["local_frame"]) == (i if i < 180 else i - 180)
             and row["source"] == "Direct" and row["environment"] == "Detail"
             and row["field"] == ("Culinary" if i < 180 else "Depth")
             and row["geometry"] == "Native" and float(row["cutoff_um"]) == 10
             and row["camera_warning"] == "0", f"Frame {i} differs")
    print("PASS 420 frames, switch at 180, hold after 360")


class Runner(legacy["Run"]):
    def run(self, label, args, cwd=None):
        # Apply the production profile to the direct packaged-JVM tests too.
        # The launchers carry their own flags, including both calculation paths.
        if args[0] == getattr(self, "java", None):
            args = [args[0], *self.math, *args[1:]]
        self.log("\n--- " + label)
        # Film loading progress is on stderr. Keep it out of CSV and digest comparisons.
        result = subprocess.run(args, cwd=cwd or self.scratch, env=self.env, stdin=subprocess.DEVNULL,
                                stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=300)
        text = result.stdout.decode("utf-8", errors="replace")
        diagnostics = result.stderr.decode("utf-8", errors="replace")
        self.log(text)
        self.log(diagnostics)
        need(result.returncode == 0, f"{label} returned {result.returncode}")
        self.report["checks"].append(label)
        return text + diagnostics if args[-1] == "-version" else text

    def log(self, data):
        # Leave only the check names in successful CI logs. Keep the private
        # temporary log available during the run for diagnostics on failure.
        with (self.scratch / "checks.log").open("a", encoding="utf-8") as f:
            print(data, file=f)
        if data.startswith("\n--- "):
            print(data.strip(), flush=True)

    def prepare(self, archive, system):
        self.mac = system == "macos"
        self.math = MATH if system in ("windows", "linux") else []
        tmp = self.scratch
        ext = ".exe" if self.windows else ""
        jdk = Path(self.env["JAVA_HOME"]) / "bin"
        dest = tmp / "Install"
        if self.mac:
            self.run("extract Mac bundle", ["ditto", "-x", "-k", archive, dest])
            self.root = dest / "Application"
            app = self.root / "Gastronomica Studio 0.3.0 Alpha.app"
            self.run("Mac bundle integrity", ["codesign", "--verify", "--strict", "--deep", app])
            lib = app / "Contents/app"
            self.launcher = [app / "Contents/MacOS/Gastronomica Studio 0.3.0 Alpha"]
            # The linked Mac runtime has no java CLI. Only helper classes
            # use the build JDK. Application commands use the bundled launcher.
            self.java = jdk / "java"
        else:
            if self.windows:
                self.root = dest / archive.stem
                legacy["unpack"](archive, dest, archive.stem + "/")
                legacy["verify"](self.root)
                self.launcher = [self.env["COMSPEC"], "/d", "/c", "Studio.cmd"]
            else:
                self.root = dest / archive.name.removesuffix(".tar.gz")
                with tarfile.open(archive) as z:
                    z.extractall(dest, filter="data")
                self.run("installed hashes", ["sha256sum", "-c", "CONTENTS.sha256"], self.root)
                self.launcher = ["./bin/Gastronomica-Studio"]
            lib = self.root / "lib"
            self.java = self.root / "runtime/bin" / ("java" + ext)
            version = self.run("bundled runtime", [self.java, "-version"])
            need("21.0.13.1" in version, "Unexpected runtime")
        self.before = inventory(self.root)
        self.examples = self.root / "Examples"
        self.projects = tmp / "Bundle/Projects"
        shutil.copytree(DCW / "Projects", self.projects)
        shutil.copytree(self.examples, tmp / "studio/examples")
        for entry in legacy["EXAMPLES"]:
            need(sha(self.examples / entry) == sha(STUDIO / "examples" / entry), "Changed " + entry)
        for entry in [*(k + ".hob" for k in JOURNALS), "First-light.film"]:
            need(sha(self.examples / entry) == sha(STUDIO / "release/alpha/Examples" / entry), "Changed " + entry)
        jars = os.pathsep.join(str(lib / k) for k in ("studio.jar", "core.jar"))
        classes = tmp / "tests"
        classes.mkdir()
        self.classpath = jars + os.pathsep + str(classes)
        javac = jdk / ("javac" + ext)
        need(re.search(r"javac 21[.\s]", self.run("test compiler", [javac, "-version"])), "Use JDK 21")
        tests = [CROSS / "LinuxHistories.java", STUDIO / "test/HobDeskTest.java", STUDIO / "test/DirectorCheck.java"]
        if not self.mac:
            tests.extend([*legacy["prepare_tests"](tmp), CROSS / "CrossPanCheck.java"])
        self.run("compile test classes only", [javac, "--release", "21", "-proc:none", "-encoding", "UTF-8",
                                               "-cp", jars, "-d", classes, *tests])

    def launch_app(self, label, *tokens):
        # All command arguments are fixed names. Use relative Windows paths so
        # no arbitrary checkout or temporary path is passed through cmd.exe.
        parts = [os.path.relpath(t, self.root) if self.windows and isinstance(t, Path) else str(t)
                 for t in tokens]
        if self.windows:
            need(all(re.fullmatch(r"[A-Za-z0-9._\\-]+", t) for t in parts), "Unexpected command token")
        return self.run(label, [*self.launcher, *parts], self.root)

    def compatibility(self):
        for folder, files in ((self.examples, legacy["EXAMPLES"]), (self.projects, legacy["PROJECTS"])):
            for name in sorted(files - {"README.md"}):
                doc = name.endswith(".dcw")
                result = self.launch_app("verify " + name, "--verify-dcw" if doc else "--verify", folder / name)
                marker = r"^Verified A .*?[a-f0-9]{64}\s*$" if doc else r"^Verified [0-9.]+ s "
                need(re.search(marker, result, re.M), "Missing verification " + name)
                if name == "Cream-timing.dcw":
                    need(re.search(r"^Verified B .*?[a-f0-9]{64}\s*$", result, re.M), "Missing comparison")
        if self.mac:
            print("PASS Mac launcher compatibility. No Metal or desktop requirement on hosted Mac.")
            return
        self.test("NativeCheck", "fixtures", "Bundle/Projects")
        self.test("ReplayCheck", "Full", "Capture")
        self.test("SessionCheck", "Session")
        self.test("ScoreRunCheck")
        self.test("DcwFileCheck", "create", "Handoff")
        self.test("DcwFileCheck", "resume", "Handoff")
        self.test("ScoreTracksCheck", "Tracks")
        self.test("SectionCheck", "Section", "Bundle/Projects/Tin-section.dcw")
        self.test("SciencePanelCheck", "Panels")
        self.test("SoftwareCameraCheck", "Camera", "studio/examples/Cream.tsv")
        self.test("NativeCheck", "--demo", gui=True)
        self.test("NativeCheck", "--arrange", "Bundle/Projects/Cream-timing.dcw", gui=True)
        self.test("ArrangementCheck", "Desk", gui=True)
        self.test("ReplayWindowCheck", "Replay", "Capture", gui=True)
        captures = ["Desk/" + k for k in ("Camera", "Conflict", "Comparison", "Tin")]
        captures += ["Replay/Verified", "Replay/Blade", "Camera/Probe", "Panels/Atlas", "Section/Chord-0",
                     "Camera/Samples/frame-00000000", "Camera/Samples/frame-00000001"]
        need(all((self.scratch / (k + ".png")).stat().st_size > 0 for k in captures), "Missing captures")
        print("PASS legacy desktop, capture and reconstruction checks")

    def pan(self):
        tmp = self.scratch
        stored = self.examples / "Direct.pan"
        expected = (CROSS / "HOB1-reference.txt").read_text().splitlines()
        need(len(expected) == 15 and sum(int(t.split()[2]) for t in expected) == 2775, "Reference set")
        direct = next(t.split()[1] for t in expected if t.startswith("Direct "))
        result = self.launch_app("replay Direct", "--verify-pan", stored)
        need(direct in result and "361 verified observations" in result, "Direct checkpoint")
        for name, expected_sha in JOURNALS.items():
            extra = [tmp / "Direct/history.pan", "180"] if name == "Continue" else []
            self.launch_app("calculate " + name, "--calculate-pan", self.examples / (name + ".hob"), tmp / name, *extra)
            digest = sha(tmp / name / "history.pan")
            need(digest == expected_sha, f"{name} journal differs {digest}")
            print(name, digest)
        need(sha(stored) == JOURNALS["Direct"], "Wrong packaged journal")
        schedule(self.launch_app("presentation schedule", "--film", self.examples / "First-light.film", "--map"))
        java = [self.java, "-Xmx1024m", "-cp", self.classpath]
        headless = [*java, "-Djava.awt.headless=true"]
        rows = self.run("15 presets", [*headless, RESEARCH+"LinuxHistories"]).splitlines()
        need([" ".join(r.split()[:3]) for r in rows] == expected, "Preset digest or count differs")
        print("PASS all 15 HOB1 digests and 2,775 observations")
        self.run("pan controls", [*headless, RESEARCH+"HobDeskTest", "Hob"])
        self.run("Director", [*headless, RESEARCH+"DirectorCheck", "Director"])
        if not self.mac:
            self.run("visible pan", [*java, RESEARCH+"CrossPanCheck"])


def main():
    need(sys.version_info >= (3, 12), "Requires Python 3.12+")
    need(len(sys.argv) == 3 and sys.argv[2] in TARGETS, "Expected PACKAGE_DIR macos|windows|linux|arm64")
    system = sys.argv[2]
    folder = Path(sys.argv[1]).resolve(strict=True)
    archive = package(folder, system)
    before = sha(archive)
    with tempfile.TemporaryDirectory(prefix="Studio test ", dir=os.getenv("RUNNER_TEMP")) as scratch:
        r = Runner(Path(scratch), Path(scratch).resolve(), system)
        try:
            r.prepare(archive, system)
            r.pan()
            r.compatibility()
            need(inventory(r.root) == r.before and sha(archive) == before, "Installation or input changed")
            print(f"PASS {system}, {len(r.report['checks'])} successful subprocess checks, source unchanged")
        except Exception:
            # The temporary log never leaves the runner. Show only the end,
            # replacing common absolute paths before reporting a failure.
            log = r.scratch / "checks.log"
            if log.exists():
                tail = log.read_text(encoding="utf-8")[-2200:]
                for p in [r.scratch, STUDIO.parent, Path.home(), Path(os.environ["JAVA_HOME"])]:
                    tail = tail.replace(str(p), "<path>")
                print(tail, flush=True)
            raise


if __name__ == "__main__":
    main()
