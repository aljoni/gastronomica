"""Build and automatically check Studio 0.1.7 on the target x64 host."""
import argparse
import gzip
import hashlib
import json
import os
import platform
import shutil
import subprocess
import tarfile
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STUDIO = ROOT / "studio"
MAIN = "org.gastronomica.studio."
JDK_URL = "https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/"
JDK = {
    "windows": ("OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.zip",
                "bbebea1469996b276683c9299c227b294f85c847039c82633218186a4ad4fbf2"),
    "linux": ("OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz",
              "bb8a93f9ae6e7a693b2b721e85dbeff26ae1a77447985a8d7afcdd9c7cf6222e"),
}
SOURCE = "OpenJDK21U-jdk-sources_21.0.13.1_2.tar.gz"
SOURCE_SHA = "427e3eaec042f61c93258b5a42c86f3ddbad45a2ba95132dd4a3e3c07414bc8c"
MODULES = "java.base,java.desktop,java.logging,jdk.crypto.ec,jdk.unsupported,jdk.charsets"
WINDOWS = platform.system() == "Windows"
EXE = ".exe" if WINDOWS else ""
LAUNCH = "Studio.cmd" if WINDOWS else "gastronomica-studio"
EPOCH = 1704067200  # Fixed timestamps for package entries and JARs.


def require(value, message):
    if not value:
        raise RuntimeError(message)


def sha(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def text(path, content):
    path.write_bytes(content.encode("utf-8"))


def listing(root):
    return {p.relative_to(root).as_posix(): sha(p)
            for p in sorted(root.rglob("*")) if p.is_file()}


def manifest(root):
    text(root / "SHA256SUMS", "".join(f"{v}  {k}\n" for k, v in listing(root).items()))


def execute(command, cwd, timeout=300):
    result = subprocess.run(command, cwd=cwd, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, timeout=timeout)
    output = result.stdout.decode("utf-8", errors="replace")
    if result.returncode:
        print(output[-5000:], flush=True)
        raise RuntimeError(f"{Path(command[0]).name} exited with {result.returncode}")
    return output


def extract(archive, folder):
    folder.mkdir()
    if archive.suffix == ".zip":
        with zipfile.ZipFile(archive) as z:
            z.extractall(folder)
    else:
        with tarfile.open(archive, "r:gz") as t:
            t.extractall(folder, filter="data")


def toolchain(work, system, supplied):
    name, digest = JDK[system]
    archive = supplied or work / name
    if not supplied:
        subprocess.run(["curl" + EXE, "--fail", "--silent", "--show-error", "--location",
                        "--proto", "=https", "--proto-redir", "=https", "--retry", "4",
                        "--output", archive, JDK_URL + name], check=True, timeout=480)
    require(sha(archive) == digest, "JDK SHA-256 mismatch")
    extract(archive, work / "jdk")
    compiler, = (work / "jdk").glob("*/bin/javac" + EXE)
    return compiler.parent


# SHA-256 of sorted payload checksum lines, excluding JDK-specific manifest metadata.
PAYLOAD = {
    "core.jar": "0c65f215ee0aed42f4cf6076c1d6d3d087e479a7adabaaf1be2490d02644a907",
    "studio.jar": "57933965b6784c0b2f1cf8c259d80f575976cd591802da2de9750a262e5c64a0",
}


def verify_jars(image):
    for name, expected in PAYLOAD.items():
        with zipfile.ZipFile(image / "lib" / name) as jar:
            names = sorted(jar.namelist())
            require(len(names) == len(set(names)), "Duplicate JAR entries")
            lines = "".join(hashlib.sha256(jar.read(n)).hexdigest() + "  " + n + "\n"
                            for n in names if not n.endswith("/") and n != "META-INF/MANIFEST.MF")
            require(hashlib.sha256(lines.encode()).hexdigest() == expected, name + " payload differs")


def compile_app(work, jdk, image):
    core = ROOT / "engine/core/src/main"
    lib = image / "lib"
    lib.mkdir(parents=True)
    args = ["--release", "21", "-encoding", "UTF-8", "-proc:none"]
    jar = [jdk / ("jar" + EXE), "--create", "--date=2024-01-01T00:00:00Z"]
    javac = [jdk / ("javac" + EXE), *args]
    execute([*javac, "-d", "core", *sorted((core / "java").rglob("*.java"))], work)
    execute([*jar, "--file", lib / "core.jar", "-C", "core", ".",
             "-C", core / "resources", "."], work)
    execute([*javac, "-cp", lib / "core.jar", "-d", "client",
             *sorted((STUDIO / "src").rglob("*.java"))], work)
    for shader in (STUDIO / "metal").glob("*.metal"):
        shutil.copyfile(shader, work / "client" / shader.name)
    execute([*jar, "--file", lib / "studio.jar", "--main-class", MAIN + "Studio",
             "-C", "client", "."], work)
    execute([*javac, "-cp", lib / "*", "-d", "test",
             *sorted((STUDIO / "test").glob("*.java"))], work)
    execute([jdk / ("jlink" + EXE), "--output", image / "runtime",
             "--add-modules", MODULES, "--no-man-pages", "--no-header-files",
             "--strip-debug", "--compress=zip-6"], work)
    require((image / "runtime/legal/java.base/LICENSE").is_file(), "Missing runtime licence")
    require((image / "runtime/legal/java.base/ASSEMBLY_EXCEPTION").is_file(),
            "Missing runtime exception")


def launchers(image):
    if WINDOWS:
        script = r'''@echo off
setlocal DisableDelayedExpansion
set "CP=%~dp0lib\studio.jar;%~dp0lib\core.jar"
if /i "%~1"=="--verify" goto verify
if not exist "%~dp0runtime\bin\javaw.exe" goto console
start "" "%~dp0runtime\bin\javaw.exe" -Xmx512m -cp "%CP%" org.gastronomica.studio.Studio
exit /b %ERRORLEVEL%
:console
"%~dp0runtime\bin\java.exe" -Xmx512m -cp "%CP%" org.gastronomica.studio.Studio
exit /b %ERRORLEVEL%
:verify
if "%~2"=="" exit /b 2
"%~dp0runtime\bin\java.exe" -Xmx512m -Djava.awt.headless=true -cp "%CP%" org.gastronomica.studio.Studio --verify "%~f2"
exit /b %ERRORLEVEL%
'''
        text(image / LAUNCH, script.replace("\n", "\r\n"))
    else:
        text(image / LAUNCH, '''#!/bin/sh
set -eu
home=$(CDPATH= cd -P "$(dirname "$0")" && pwd)
exec "$home/runtime/bin/java" -Xmx512m -cp "$home/lib/studio.jar:$home/lib/core.jar" org.gastronomica.studio.Studio "$@"
''')
        (image / LAUNCH).chmod(0o755)
    for name in ["LICENSE", "NOTICE", "THIRD_PARTY.md"]:
        shutil.copyfile(ROOT / name, image / name)
    for title in ("Bed Direct Extended Finish FlowSurface INSTALL Incorporation Ingredients Lipids "
                  "Materials Numerics Protocol README Room Spatial SpatialCooking SpatialRecord "
                  "Viewport natural").split():
        shutil.copyfile(STUDIO / (title + ".md"), image / (title + ".md"))
    guide = Path(__file__).with_name("README.md").read_text(encoding="utf-8")
    text(image / "BUILD.md", guide.replace("](../", "]("))
    shutil.copyfile(Path(__file__), image / "build.py")
    text(image / "TEMURIN-SOURCE.sha256", f"{SOURCE_SHA}  {SOURCE}\n")


def package(image, output):
    # Dereference the trusted runtime's internal legal-file links for portability.
    files = sorted(p for p in image.rglob("*") if p.is_file())
    for f in files:
        require(f.resolve().is_relative_to(image.resolve()), "External runtime reference")
    if WINDOWS:
        archive = output / (image.name + ".zip")
        with zipfile.ZipFile(archive, "x", compression=zipfile.ZIP_DEFLATED) as z:
            for f in files:
                item = zipfile.ZipInfo(f.relative_to(image.parent).as_posix(), (2024, 1, 1, 0, 0, 0))
                item.create_system = 3
                item.external_attr = 0o100644 << 16
                z.writestr(item, f.read_bytes(), compress_type=zipfile.ZIP_DEFLATED)
    else:
        archive = output / (image.name + ".tar.gz")
        with archive.open("xb") as raw, gzip.GzipFile(filename="", mode="wb", fileobj=raw,
                                                       mtime=EPOCH, compresslevel=6) as gz:
            with tarfile.open(fileobj=gz, mode="w") as t:
                for f in files:
                    item = tarfile.TarInfo(f.relative_to(image.parent).as_posix())
                    item.size = f.stat().st_size
                    item.mtime = EPOCH
                    item.mode = 0o755 if f.stat().st_mode & 0o111 else 0o644
                    with f.open("rb") as content:
                        t.addfile(item, content)
    return archive


def test(work, image, evidence, name, *args, graphical=False):
    print("Checking", name, *args, flush=True)
    java = image / "runtime/bin" / ("java" + EXE)
    cp = os.pathsep.join(str(p) for p in [image / "lib/*", work / "test"])
    mode = "false" if graphical else "true"
    output = execute([java, "-Xmx512m", "-Dsun.java2d.uiScale=1",
                      "-Djava.awt.headless=" + mode, "-cp", cp, MAIN + name, *args], work)
    if name in {"SessionCheck", "SpatialCheck", "WindowCheck", "ViewCheck"}:
        require("PASS" in output, name + " did not report success")
    if name == "FlowStudy":
        require(len(output.splitlines()) == 232, "Unexpected flow table")
    evidence.append({"test": name, "args": list(args), "headless": not graphical, "exit": 0,
                     "stdout_sha256": hashlib.sha256(output.encode()).hexdigest(),
                     "preview": output[:410].replace(str(work), "<work>")})


def qualify(work, image, output, checks, system):
    manifest(image)
    original = listing(image)
    archive = package(image, output)
    unpacked = work / "extracted with spaces"
    extract(archive, unpacked)
    restored = unpacked / image.name
    require(original == listing(restored), "Archive round trip differs")
    tests = []
    verify_jars(restored)
    clocks = {"parallel.gstudio": 67, "parallel.tsv": 67, "Fork.tsv": 51,
              "Cream.tsv": 100, "Control.tsv": 100}
    for filename, seconds in clocks.items():
        rel = "examples/" + filename
        cmd = ["cmd.exe", "/d", "/c", LAUNCH, "--verify", rel] if WINDOWS else [
            "./" + LAUNCH, "--verify", rel]
        out = execute(cmd, restored)
        require(f"Verified {seconds}.0 s" in out, "Launcher did not verify " + rel)
        tests.append({"launcher": LAUNCH, "file": rel, "exit": 0, "output": out.strip()})
    test(work, restored, tests, "SessionCheck", "unpacked-samples")
    test(work, restored, tests, "SpatialCheck", "unpacked-samples")
    test(work, restored, tests, "LipidCheck", "lipids")
    test(work, restored, tests, "RoomTest")
    test(work, restored, tests, "FlowSurfaceCheck")
    test(work, restored, tests, "FlowStudy")
    for cls, folder in [("WindowCheck", "window"), ("ViewCheck", "view")]:
        for mode in ["create", "resume"]:
            test(work, restored, tests, cls, mode, folder, graphical=True)
    for name in ["window/Active.png", "window/Resumed.png", "view/Section.png"]:
        src = work / name
        require(src.stat().st_size > 1024, "Missing automated window capture")
        shutil.copyfile(src, checks / src.name)
    require(original == listing(restored), "Tests changed the extracted package")
    manifest(output)
    shutil.copyfile(output / "SHA256SUMS", checks / "PACKAGE.sha256")
    shutil.copyfile(restored / "TEMURIN-SOURCE.sha256", checks / "TEMURIN-SOURCE.sha256")
    report = {"automated": True, "target": image.name, "commit": os.getenv("GITHUB_SHA"),
              "runner": os.getenv("ImageOS"), "runnerVersion": os.getenv("ImageVersion"),
              "package": archive.name, "bytes": archive.stat().st_size, "sha256": sha(archive),
              "jdk": JDK[system][0], "jdk_sha256": JDK[system][1], "modules": MODULES,
              "extracted_files_compared": len(original), "input_jars": listing(restored / "lib"),
              "jar_payloads": PAYLOAD, "examples": listing(restored / "examples"),
              "tests": tests, "desktop_tests": "Automated Swing create and resume on runner",
              "human_review": False, "hardware_graphics_tested": False}
    text(checks / "TESTS.json", json.dumps(report, indent=2) + "\n")
    manifest(checks)
    print("PASS", archive.name, sha(archive))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="new output directory")
    parser.add_argument("--jdk-archive", type=Path, help="use a predownloaded pinned JDK")
    args = parser.parse_args()
    system = platform.system().lower()
    require(system in JDK and platform.machine().lower() in ("amd64", "x86_64"),
            "Run natively on x86-64 Linux or Windows")
    base = args.output.resolve()
    base.mkdir()
    output, checks = base / "package", base / "checks"
    output.mkdir()
    checks.mkdir()
    with tempfile.TemporaryDirectory(prefix="studio-") as tmp:
        work = Path(tmp)
        image = work / f"Gastronomica-Studio-0.1.7-{system}-x86_64"
        jdk = toolchain(work, system, args.jdk_archive)
        compile_app(work, jdk, image)
        launchers(image)
        test(work, image, [], "SessionCheck", "generated")
        (image / "examples").mkdir()
        for name in ["Fork.tsv", "Cream.tsv", "Control.tsv"]:
            shutil.copyfile(STUDIO / "examples" / name, image / "examples" / name)
        for name in ["parallel.gstudio", "parallel.tsv"]:
            shutil.copyfile(work / "generated" / name, image / "examples" / name)
        qualify(work, image, output, checks, system)


if __name__ == "__main__":
    main()
