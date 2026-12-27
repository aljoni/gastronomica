#!/usr/bin/env python3
"""Build the Java client and portable images. Does not install on the host."""
import argparse
import gzip
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tarfile
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parent
os.chdir(ROOT)
B = ROOT / "build"
MAC = ROOT.parent / "macos"
REPO = ROOT.parents[1]
ENGINE = REPO / "engine"
CORE = ENGINE / "core/build/libs/gastronomica-0.10.0.jar"
CLI = ENGINE / "cli/build/libs/cli-0.10.0.jar"
TEMURIN = "https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/"
MAVEN = "https://repo.maven.apache.org/maven2/"
TARGETS = {
    "windows-x86_64": ("windows-amd64", "x64_windows"),
    "linux-x86_64": ("linux-amd64", "x64_linux"),
    "linux-arm64": ("linux-aarch64", "aarch64_linux")
}
JVM = ["-Xmx512m", "--enable-native-access=ALL-UNNAMED",
       "--add-exports", "java.desktop/sun.awt=ALL-UNNAMED",
       "--add-exports", "java.desktop/sun.java2d=ALL-UNNAMED"]
JAVA = Path(os.environ["JAVA_HOME"]) / "bin" if os.environ.get("JAVA_HOME") else None


def tool(exe):
    return str(JAVA / (exe + (".exe" if os.name == "nt" else ""))) if JAVA else exe


def sha(path):
    digest = hashlib.sha256()
    with open(path, "rb") as src:
        for chunk in iter(lambda: src.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def pinned(manifest):
    for line in Path(manifest).read_text().splitlines():
        digest, name = line.split()
        yield name, digest


def fetch(folder, name, digest, prefix):
    target = B / folder / name
    target.parent.mkdir(exist_ok=True, parents=True)
    if not target.exists():
        temp = target.with_suffix(target.suffix + ".part")
        subprocess.run(["curl", "-fLsS", "--retry", "3", "-o", temp, prefix + name], check=True)
        if sha(temp) != digest:
            raise ValueError("Unexpected download digest for " + name)
        os.replace(temp, target)
    if sha(target) != digest:
        raise ValueError("Cached digest mismatch for " + name)
    return target


def dependencies(platform):
    jars = []
    for name, digest in pinned("dependencies.sha256"):
        if "-natives-" in name and not name.endswith("-natives-" + platform + ".jar"):
            continue
        group = ("org/jogamp/jogl/jogl-all/2.6.0/" if name.startswith("jogl") else
                 "org/jogamp/gluegen/gluegen-rt/2.6.0/" if name.startswith("gluegen") else
                 "com/google/code/gson/gson/2.13.2/")
        jars.append(fetch("lib", name, digest, MAVEN + group))
    return jars


def compile_lab():
    wrapper = ENGINE / ("gradlew.bat" if os.name == "nt" else "gradlew")
    subprocess.run([str(wrapper), "-q", ":core:jar", ":cli:jar"], cwd=ENGINE, check=True)
    print("Core SHA-256", sha(CORE))
    print("CLI SHA-256", sha(CLI))
    subprocess.run([sys.executable, "-B", ROOT.parent / "studies/build.py", B / "studies"], check=True)
    deps = dependencies("none")
    subprocess.run([sys.executable, "-B", "shaders.py"], check=True)
    with tempfile.TemporaryDirectory(dir=B) as tmp:
        classes = Path(tmp)
        cp = os.pathsep.join(str(j) for j in deps + [CORE, CLI])
        subprocess.run([tool("javac"), "--release", "21", "-encoding", "UTF-8", "-d", classes,
                        "-cp", cp, *sorted((MAC / "Engine").glob("*.java")),
                        *sorted((ROOT.parent / "wok").glob("*.java")), "../wok/tests/WokLabTest.java",
                        *sorted((ROOT.parent / "lasagne").glob("*.java")), "../lasagne/tests/LasagneLabTest.java",
                        *sorted(Path("src").glob("*.java"))], check=True)
        shutil.copy("icon.png", classes)
        for shader in ("surface", "shadow", "cloud", "resolve"):
            (classes / "shaders").mkdir(exist_ok=True)
            for kind in ("vert", "frag"):
                shutil.copy(B / "shaders" / (shader + "." + kind), classes / "shaders")
        jar = B / "lab.jar"
        subprocess.run([tool("jar"), "--create", "--date=2026-12-26T00:00:00Z",
                        "--file", jar, "--main-class", "Lab", "-C", classes, "."], check=True)
        return jar


def install_runtime(flavour, dest, output):
    for name, digest in pinned("runtimes.sha256"):
        if "jdk-sources" in name:
            source = fetch("runtime", name, digest, TEMURIN)
            shutil.copyfile(source, output / name)
        if flavour in name:
            runtime = fetch("runtime", name, digest, TEMURIN)
    # Only extract pinned, digest-checked upstream distributions in a new staging folder.
    if runtime.suffix == ".zip":
        with zipfile.ZipFile(runtime) as z:
            z.extractall(dest)
    else:
        with tarfile.open(runtime) as tar:
            tar.extractall(dest, filter="data")
    unpacked, = dest.glob("jdk-*-jre")
    unpacked.rename(dest / "runtime")
    (dest / "RUNTIME.txt").write_text(
        "Unmodified Eclipse Temurin 21.0.13.1+2 runtime. Retain all files under runtime/legal.\n"
        "The matching source archive accompanies this package in the same release folder.\n"
        + "\n".join(TEMURIN + item.name + "\nSHA-256 " + sha(item) for item in (runtime, source))
        + "\nBuild infrastructure: https://github.com/adoptium/temurin-build\n", encoding="utf8")


def distribute(target, output, jar):
    platform, flavour = TARGETS[target]
    top = "Gastronomica-Lab-0.8.0-" + target
    windows = target.startswith("windows")
    with tempfile.TemporaryDirectory(dir=B) as tmp:
        dest = Path(tmp) / top
        (dest / "lib").mkdir(parents=True)
        (dest / "studies").mkdir()
        for name in ("Cooking", "Fire", "Stir", "Mince", "Egg"):
            page = name + ".html"
            shutil.copyfile(B / "studies" / page, dest / "studies" / page)
        install_runtime(flavour, dest, output)
        for f in [jar, CORE, CLI, *dependencies(platform)]:
            shutil.copyfile(f, dest / "lib" / f.name)
        for f in ["LICENSE", "NOTICE", "THIRD_PARTY.md"]:
            shutil.copyfile(REPO / f, dest / f)
        for f in ["INSTALL.txt", "icon.png", "dependencies.sha256", "runtimes.sha256"]:
            shutil.copyfile(f, dest / f)
        for sub, parent in [("licenses", ROOT), ("examples", MAC)]:
            (dest / sub).mkdir()
            for p in sorted((parent / sub).iterdir()):
                if not p.name.startswith(".") and p.is_file():
                    shutil.copyfile(p, dest / sub / p.name)
        if windows:
            for name in ("Lab.cmd", "Verify.cmd"):
                (dest / name).write_bytes((Path("launcher") / name).read_text().replace("\n", "\r\n").encode())
            package = output / (top + ".zip")
            with zipfile.ZipFile(package, "w", compression=zipfile.ZIP_DEFLATED) as z:
                for p in sorted(dest.rglob("*")):
                    if p.is_file():
                        z.write(p, p.relative_to(tmp))
        else:
            for f in ("gastronomica-lab", "desktop-entry"):
                shutil.copyfile(Path("launcher") / f, dest / f)
                (dest / f).chmod(0o755)
            def public(info):
                info.uid = info.gid = 0
                info.uname = info.gname = ""
                info.pax_headers = {}
                return info
            package = output / (top + ".tar.gz")
            with gzip.GzipFile(filename=package, mode="wb", compresslevel=5, mtime=0) as stream:
                with tarfile.open(fileobj=stream, mode="w") as t:
                    t.add(dest, top, filter=public)
        print(sha(package), package.name, flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--target", choices=[*TARGETS, "candidates", "all"],
                        help="candidates builds x86-64 Windows and Linux. all adds unqualified Linux ARM64.")
    parser.add_argument("--out", type=Path, default=B / "dist")
    parser.add_argument("--test", action="store_true")
    parser.add_argument("--run", nargs=argparse.REMAINDER)
    args = parser.parse_args()
    jar = compile_lab()
    if args.target:
        if "windows" not in args.target and not hasattr(tarfile,"data_filter"):
            parser.error("Use Python 3.12+ for filtered Linux runtime extraction.")
        args.out.mkdir(exist_ok=True, parents=True)
        names = TARGETS if args.target == "all" else [args.target]
        if args.target == "candidates":
            names = [key for key in TARGETS if key.endswith("-x86_64")]
        for name in names:
            if name == "linux-arm64":
                print("WARNING: Linux ARM64 is an unqualified engineering build. See INSTALL.txt.", flush=True)
            distribute(name, args.out, jar)
    if args.test or args.run is not None:
        platform = ("macosx-universal" if sys.platform == "darwin" else
                    "windows-amd64" if os.name == "nt" else
                    "linux-aarch64" if os.uname().machine == "aarch64" else "linux-amd64")
        cp = os.pathsep.join(str(j) for j in [jar, CORE, CLI, *dependencies(platform)])
        cmd = [tool("java"), *JVM, "-Dlab.home=" + str(MAC), "-Dlab.studies=" + str(B / "studies"), "-cp", cp, "Lab"]
        if args.test:
            subprocess.run(cmd + ["--test"], check=True)
            with tempfile.TemporaryDirectory(dir=B) as tmp:
                subprocess.run([tool("javac"), "--release", "21", "-encoding", "UTF-8", "-cp", cp,
                                "-d", tmp, "tests/StudioTest.java"], check=True)
                subprocess.run([tool("java"), "-Djava.awt.headless=true", "-cp",
                                cp + os.pathsep + tmp, "StudioTest"], check=True)
        if args.run is not None:
            subprocess.run(cmd + args.run, check=True)


if __name__ == "__main__":
    main()
