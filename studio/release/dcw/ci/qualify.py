"""Read back, install and test one DCW release on its native x86-64 OS."""
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import platform
import re
import shutil
import stat
import struct
import subprocess
import sys
import tarfile
import tempfile
import time
import zipfile

HERE = Path(__file__).resolve().parent
STUDIO = HERE.parents[2]
TESTS = STUDIO / "test"
SUMS = "SHA256SUMS"
PROJECT_ZIP = "Composing-a-Kitchen-Projects.zip"
PROJECTS = {
    "Cream-timing.dcw", "Dolly-zoom.dcw", "Egg-return.dcw", "Empty.dcw", "Layers.dcw",
    "Opening-plate.dcw", "Opening.dcw", "Pan-fields.dcw", "Ramp.dcw", "Tin-orbit.dcw",
    "Tin-section.dcw", "Worktop.dcw", "Kitchen.gstudio", "Kitchen.tsv", "README.md",
}
EXAMPLES = {"Control.tsv", "Cream.tsv", "Fork.tsv", "Cream-timing.dcw", "Tin-section.dcw"}
TEST_CLASSES = (
    "SessionCheck", "ScoreRunCheck", "DcwFileCheck", "ScoreTracksCheck", "SectionCheck",
    "SoftwareCameraCheck", "SciencePanelCheck", "ReplayCheck", "ReplayWindowCheck",
)
MAIN = "org.gastronomica.studio."
# Hash of sorted entry hashes excluding only the generated JAR manifest.
QUALIFIED = {
    "core.jar": "0c65f215ee0aed42f4cf6076c1d6d3d087e479a7adabaaf1be2490d02644a907",
    "studio.jar": "065e76ab0dfc0cb5f24235bf0f8c33cef8271c96b486a8e2a976eceff5c035b7",
}


def need(ok, message):
    if not ok:
        raise ValueError(message)


def sha(path):
    h = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def safe(name):
    path = PurePosixPath(name)
    need(name and name == path.as_posix() and not path.is_absolute() and path.parts and
         not any(x == ".." or x.endswith((" ", ".")) for x in path.parts) and
         not re.search(r"[\\:\x00-\x1f]", name), "Unsafe member path " + repr(name))
    return name


def verify(folder, required=None):
    manifest = folder / SUMS
    need(manifest.is_file() and not manifest.is_symlink(), f"Missing {SUMS}")
    hashes = {}
    for line in manifest.read_text(encoding="utf-8").splitlines():
        match = re.fullmatch(r"([a-fA-F0-9]{64}) [ *](.+)", line)
        need(match, "Malformed checksum line")
        name = safe(match[2])
        need(name not in hashes and name != SUMS, "Duplicate or invalid checksum " + name)
        hashes[name] = match[1].lower()
    actual = set()
    for item in folder.rglob("*"):
        need(not item.is_symlink(), "Symlink in package")
        if item.is_file() and item != manifest:
            actual.add(item.relative_to(folder).as_posix())
    need(actual == set(hashes), f"Manifest membership mismatch {sorted(actual ^ set(hashes))}")
    if required is not None:
        need(actual == required, f"Wrong package contents {sorted(actual ^ required)}")
    for key, digest in hashes.items():
        need(sha(folder / key) == digest, "Checksum mismatch " + key)
    return hashes


def unpack(archive, dest, prefix=""):
    """Only these release formats, into a fresh workspace. No links or overwrites."""
    dest.mkdir()
    folded = set()
    size = 0

    def put(name, length, stream, mode):
        nonlocal size
        name = safe(name)
        need(name.startswith(prefix) and name.casefold() not in folded, "Unexpected entry " + name)
        folded.add(name.casefold())
        size += length
        need(0 <= length <= 150 << 20 and size <= 300 << 20 and len(folded) <= 1000,
             "Unexpected archive size")
        file = dest / name
        file.parent.mkdir(exist_ok=True, parents=True)
        with file.open("xb") as out:
            shutil.copyfileobj(stream, out, length=1 << 20)
        need(file.stat().st_size == length, "Short archive member " + name)
        if os.name != "nt":
            file.chmod(mode & 0o777)

    if archive.suffix == ".zip":
        with zipfile.ZipFile(archive) as z:
            for member in z.infolist():
                mode = member.external_attr >> 16
                need(not member.is_dir() and stat.S_IFMT(mode) in (0, stat.S_IFREG), "Non-file ZIP entry")
                with z.open(member) as stream:
                    put(member.filename, member.file_size, stream, mode or 0o644)
    else:
        with tarfile.open(archive, "r:gz") as z:
            for member in z:
                need(member.isfile(), "Non-file tar entry")
                with z.extractfile(member) as stream:
                    put(member.name, member.size, stream, member.mode)


def package(root, windows):
    hashes = verify(root)
    java = root / "runtime"
    release = (java / "release").read_text(encoding="utf-8")
    need('JAVA_VERSION="21.0.13.1"' in release and "java.desktop" in release, "Wrong runtime")
    for item in ("LICENSE", "NOTICE", "INSTALL.md", "runtime/legal/java.base/LICENSE",
                 "runtime/legal/java.desktop/LICENSE", "runtime/conf/security/java.security",
                 "runtime/lib/modules", "TEMURIN-SOURCE.sha256"):
        need(item in hashes, "Missing " + item)
    if windows:
        raw = (root / "Studio.cmd").read_bytes()
        need(raw.count(b"\r\n") == raw.count(b"\n") and raw.count(b"-Xmx1024m") == 6
             and b"--arrange" in raw and b"--demo" in raw, "Windows launcher")
        for item in ("bin/java.exe", "bin/javaw.exe", "bin/server/jvm.dll", "bin/awt.dll"):
            with (java / item).open("rb") as f:
                header = f.read(64)
                f.seek(struct.unpack_from("<I", header, 60)[0])
                need(header[:2] == b"MZ" and f.read(6) == b"PE\0\0\x64\x86", "Not x64 PE " + item)
    else:
        launcher = root / "gastronomica-studio"
        need(os.access(launcher, os.X_OK) and os.access(java / "bin/java", os.X_OK), "Lost execute bit")
        raw = launcher.read_text(encoding="utf-8")
        need(' -Xmx1024m ' in raw and '"$@"' in raw, "Linux launcher")
        for item in ("bin/java", "lib/server/libjvm.so", "lib/libawt_xawt.so"):
            with (java / item).open("rb") as f:
                header = f.read(20)
                need(header[:6] == b"\x7fELF\x02\x01" and header[18:] == b"\x3e\0", "Not x64 ELF " + item)
    for name in ("core.jar", "studio.jar"):
        with zipfile.ZipFile(root / "lib" / name) as jar:
            need(jar.testzip() is None, "Corrupt " + name)
            entries = sorted(jar.namelist())
            need(len(entries) == len(set(entries)), "Duplicate JAR member")
            payload = hashlib.sha256()
            for key in entries:
                if not key.endswith("/") and key != "META-INF/MANIFEST.MF":
                    digest = hashlib.sha256(jar.read(key)).hexdigest()
                    payload.update(f"{digest}  {key}\n".encode("utf-8"))
            need(payload.hexdigest() == QUALIFIED[name], "Unqualified payload " + name)
            if name == "studio.jar":
                need("org/gastronomica/studio/Studio.class" in jar.namelist(), "Missing main class")
                for sample in EXAMPLES:
                    data = (root / "Examples" / sample).read_bytes()
                    need(data == (STUDIO / "examples" / sample).read_bytes(), "Wrong example " + sample)
                    if sample.endswith(".dcw"):
                        need(jar.read(sample) == data, "Mismatched embedded project " + sample)
    return hashes


def project_bundle(folder):
    hashes = verify(folder, {"LICENSE", "NOTICE"} | {"Projects/" + k for k in PROJECTS})
    for key in PROJECTS:
        need(hashes["Projects/" + key] == sha(HERE.parent / "Projects" / key),
             "Changed project payload " + key)
    return hashes


def prepare_tests(scratch):
    # The sole difference from the Metal test asserts the expected renderer.
    source = (TESTS / "ArrangementCheck.java").read_text(encoding="utf-8")
    metal = 'check(NativeView.READY,"Metal required for this desktop check");'
    software = 'check(!NativeView.READY,"Packaged software renderer required");'
    need(source.count(metal) == 1, "Review the ArrangementCheck renderer assertion")
    desk = scratch / "ArrangementCheck.java"
    desk.write_text(source.replace(metal, software), encoding="utf-8")
    return [TESTS / (c + ".java") for c in TEST_CLASSES] + [desk, HERE / "NativeCheck.java"]


class Run:
    def __init__(self, out, scratch, target):
        self.out = out
        self.scratch = scratch
        self.windows = target == "windows"
        self.report = dict(status="incomplete", os=platform.system(), release=platform.release(),
                           machine=platform.machine(), python=platform.python_version(), checks=[])
        self.env = dict(os.environ)
        for key in ("CLASSPATH", "_JAVA_OPTIONS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS"):
            self.env.pop(key, None)

    def log(self, data):
        for directory, label in ((self.scratch, "<scratch>"), (STUDIO.parent, "<source>"),
                                 (Path(os.environ["JAVA_HOME"]), "<jdk>"), (Path.home(), "<home>")):
            for prefix in (str(directory), directory.as_posix()):
                data = data.replace(prefix, label)
        with (self.out / "verification.log").open("a", encoding="utf-8") as f:
            print(data.rstrip(), file=f)
        print(data.rstrip(), flush=True)

    def run(self, label, args, cwd=None):
        self.log("\n--- " + label)
        check = {"name": label, "passed": False}
        self.report["checks"].append(check)
        started = time.monotonic()
        proc = subprocess.run(args, cwd=cwd or self.scratch, env=self.env, stdin=subprocess.DEVNULL,
                              stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=300)
        check.update(seconds=round(time.monotonic()-started, 3), exit=proc.returncode)
        text = proc.stdout.decode("utf-8", errors="replace")
        self.log(text)
        need(proc.returncode == 0, f"{label} returned {proc.returncode}")
        check["passed"] = True
        return text

    def test(self, suite, *args, gui=False):
        name = " ".join([suite, *args])
        self.run(name, [self.java, "-Xmx1024m", "-Dsun.java2d.uiScale=1", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
                        "-Dstderr.encoding=UTF-8", *([] if gui else ["-Djava.awt.headless=true"]),
                        "-cp", self.classpath, MAIN + suite, *args])

    def launch(self, root, group, files):
        # Only constant, allow-listed relative names ever reach cmd.exe.
        launcher = ([os.environ["COMSPEC"], "/d", "/c", "Studio.cmd"]
                    if self.windows else ["./gastronomica-studio"])
        for name in sorted(files):
            if name == "README.md":
                continue
            dcw = name.endswith(".dcw")
            flag = "--verify-dcw" if dcw else "--verify"
            path = os.path.relpath(group / name, root)
            text = self.run(f"launcher {flag} {group.name}/{name}", [*launcher, flag, path], root)
            marker = r"^Verified A .*?[a-f0-9]{64}\s*$" if dcw else r"^Verified [0-9.]+ s "
            need(re.search(marker, text, re.M), "Missing launcher verification " + name)
            if name == "Cream-timing.dcw":
                need(re.search(r"^Verified B .*?[a-f0-9]{64}\s*$", text, re.M), "No B result")

    def check(self, inputs, target):
        windows = self.windows
        stem = f"Gastronomica-Studio-0.2.0-alpha-{target}-x86_64"
        name = stem + (".zip" if windows else ".tar.gz")
        self.report["inputs"] = verify(inputs, {name, PROJECT_ZIP})
        self.log("Verified inputs " + json.dumps(self.report["inputs"]))
        tmp = self.scratch
        root = tmp / "Install" / stem
        projects = tmp / "Bundle"
        unpack(inputs / name, root.parent, stem + "/")
        unpack(inputs / PROJECT_ZIP, projects)
        before = package(root, windows)
        source = project_bundle(projects)
        self.report["jar_payloads"] = QUALIFIED
        self.report["package_files"] = len(before)
        self.report["bundle_files"] = len(source)
        self.report["jars"] = {k: v for k, v in before.items() if k.startswith("lib/")}
        for folder, kind in ((root, "package"), (projects, "projects")):
            shutil.copyfile(folder / SUMS, self.out / (kind + ".sha256"))
        self.log(f"Verified {len(before)} packaged members and {len(source)} project bundle members")
        self.java = root / "runtime/bin" / ("java.exe" if windows else "java")
        javac = Path(self.env["JAVA_HOME"]) / "bin" / ("javac.exe" if windows else "javac")
        version = self.run("external test compiler", [javac, "-version"])
        need(re.search(r"javac 21[.\s]", version), "Need JDK 21")
        need("21.0.13.1" in self.run("bundled JVM", [self.java, "-version"]), "Wrong JVM")
        self.launch(root, root / "Examples", EXAMPLES)
        self.launch(root, projects / "Projects", PROJECTS)
        shutil.copytree(root / "Examples", tmp / "studio/examples")
        jars = os.pathsep.join(str(root / "lib" / name) for name in ("studio.jar", "core.jar"))
        classes = tmp / "tests"
        classes.mkdir()
        self.classpath = jars + os.pathsep + str(classes)
        self.run("compile tests only", [javac, "--release", "21", "-encoding", "UTF-8",
                                       "-cp", jars, "-d", classes, *prepare_tests(tmp)])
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
        need(verify(root) == before and verify(projects) == source, "Changed installed files")
        need(verify(inputs) == self.report["inputs"], "Changed source archives")
        self.log("PASS native packaged runtime, launcher, integration and unchanged input files")

    def finish(self):
        files = []
        for group in ("Tracks", "Section", "Panels", "Camera", "Desk", "Replay"):
            for png in sorted((self.scratch / group).rglob("*.png")):
                rel = png.relative_to(self.scratch)
                dest = self.out / "images" / rel
                dest.parent.mkdir(exist_ok=True, parents=True)
                shutil.copyfile(png, dest)
                files.append(rel.as_posix())
        self.report["screens"] = files
        if self.report["status"] == "passed":
            expected = {"Desk/" + k + ".png" for k in ("Camera", "Conflict", "Comparison", "Tin")}
            expected.update({"Replay/Verified.png", "Replay/Blade.png", "Camera/Probe.png",
                             "Panels/Atlas.png", "Section/Chord-0.png",
                             "Camera/Samples/frame-00000000.png", "Camera/Samples/frame-00000001.png"})
            if expected - set(files):
                self.report["status"] = "missing captures"
                self.log("Missing captures " + str(sorted(expected - set(files))))
        (self.out / "results.json").write_text(json.dumps(self.report, indent=2) + "\n", encoding="utf-8")
        with (self.out / SUMS).open("xb") as f:
            for path in sorted(self.out.rglob("*")):
                if path.is_file() and path != self.out / SUMS:
                    f.write(f"{sha(path)}  {path.relative_to(self.out).as_posix()}\n".encode("utf-8"))
        if self.report["status"] == "missing captures":
            raise ValueError("See dcw-ci-evidence/verification.log")


def main():
    need(len(sys.argv) == 2, "Usage: qualify.py INPUT_DIR")
    inputs = Path(sys.argv[1]).resolve(strict=True)
    target = platform.system().lower()
    need(target in ("linux", "windows") and platform.machine().lower() in ("amd64", "x86_64"),
         "Use an x86-64 Linux or Windows CI runner")
    need("JAVA_HOME" in os.environ, "Set JAVA_HOME to the test JDK 21")
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    output = Path.cwd() / "dcw-ci-evidence"
    output.mkdir()
    with tempfile.TemporaryDirectory(prefix="DCW test ", dir=os.environ.get("RUNNER_TEMP")) as name:
        run = Run(output, Path(name).resolve(), target)
        try:
            run.check(inputs, target)
            run.report["status"] = "passed"
        except Exception as error:
            run.report["status"] = "failed"
            run.log(f"FAILED {type(error).__name__}: {error}")
            raise
        finally:
            run.finish()


if __name__ == "__main__":
    main()
