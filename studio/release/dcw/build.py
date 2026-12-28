"""Native x64 distribution, built with the 0.1.7 toolchain, packer and runtime recipe."""
import argparse
import hashlib
import importlib.util
import os
from pathlib import Path
import platform
import shutil
import stat
import tempfile
import zipfile

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("studio_base", HERE.parent / "build.py")
base = importlib.util.module_from_spec(spec)
spec.loader.exec_module(base)
STUDIO = base.STUDIO
NAME = "Gastronomica-Studio-0.2.0-alpha-"
PAYLOAD = dict(base.PAYLOAD)
PAYLOAD["studio.jar"] = "065e76ab0dfc0cb5f24235bf0f8c33cef8271c96b486a8e2a976eceff5c035b7"


def verify(lib):
    for name, expected in PAYLOAD.items():
        with zipfile.ZipFile(lib / name) as z:
            names = sorted(z.namelist())
            base.require(len(names) == len(set(names)) and z.testzip() is None, "Bad JAR")
            lines = "".join(hashlib.sha256(z.read(n)).hexdigest() + "  " + n + "\n"
                            for n in names if not n.endswith("/") and n != "META-INF/MANIFEST.MF")
            digest = hashlib.sha256(lines.encode()).hexdigest()
            print("JAR content", name, digest, flush=True)
            base.require(digest == expected, name + " differs from qualified payload")


def projects(output):
    packages = HERE / "Projects"
    files = {p.name: p.read_bytes() for p in base.ROOT.iterdir() if p.name in ("LICENSE", "NOTICE")}
    for path in sorted(packages.iterdir()):
        if path.suffix in {".dcw", ".tsv", ".gstudio", ".md"}:
            files["Projects/" + path.name] = path.read_bytes()
    base.require(len(files) == 17, "Check public project inventory")
    files["SHA256SUMS"] = "".join(hashlib.sha256(data).hexdigest() + "  " + name + "\n"
                                  for name, data in sorted(files.items())).encode()
    # STORE keeps the small demonstration set byte-identical across zlib implementations.
    target = output / "Composing-a-Kitchen-Projects.zip"
    with zipfile.ZipFile(target, "x") as archive:
        for key, data in sorted(files.items()):
            info = zipfile.ZipInfo(key, (2024, 1, 1, 0, 0, 0))
            info.create_system = 3
            info.external_attr = (stat.S_IFREG | 0o644) << 16
            archive.writestr(info, data)
    with zipfile.ZipFile(target) as z:
        base.require({k: z.read(k) for k in z.namelist()} == files, "Project readback failed")
    print("Projects", base.sha(target), flush=True)


def desktop(dest, supplied):
    system = platform.system().lower()
    base.require(system in base.JDK and platform.machine().lower() in ("amd64", "x86_64"),
                 "Build on native x86-64 Windows or Linux")
    with tempfile.TemporaryDirectory(prefix="dcw-") as temp:
        work = Path(temp)
        image = work / (NAME + system + "-x86_64")
        jdk = base.toolchain(work, system, supplied)
        base.compile_app(work, jdk, image)
        examples = STUDIO / "examples"
        embedded = sorted(examples.glob("*.dcw"))
        base.require(len(embedded) == 2, "Unexpected built-in demo set")
        base.execute([jdk / ("jar" + base.EXE), "--update", "--date=2024-01-01T00:00:00Z",
                      "--file", image / "lib/studio.jar", *[p.name for p in embedded]], examples)
        verify(image / "lib")
        (image / "Examples").mkdir()
        for name in ["Fork.tsv", "Cream.tsv", "Control.tsv", *[p.name for p in embedded]]:
            shutil.copyfile(examples / name, image / "Examples" / name)
        for name in ("LICENSE", "NOTICE", "THIRD_PARTY.md"):
            shutil.copyfile(base.ROOT / name, image / name)
        for title in "DCW Replay ScoreRun ScoreTracks Camera-and-render Incorporation Extended Protocol Lipids Workstation-architecture".split():
            shutil.copyfile(STUDIO / (title + ".md"), image / (title + ".md"))
        shutil.copyfile(HERE / "INSTALL.md", image / "INSTALL.md")
        base.text(image / "TEMURIN-SOURCE.sha256", f"{base.SOURCE_SHA}  {base.SOURCE}\n")
        base.text(image / "PROVENANCE.txt",
                  f"Studio 0.2.0-alpha, {system} x86-64\nhttps://github.com/aljoni/gastronomica/tree/studio-v0.2.0-alpha\n"
                  f"Temurin JDK {base.JDK[system][0]}\nSHA-256 {base.JDK[system][1]}\n"
                  f"Jlink modules {base.MODULES}\nKeep runtime/legal, LICENSE, NOTICE and THIRD_PARTY.md.\n"
                  f"Corresponding source in this release: {base.SOURCE} (see TEMURIN-SOURCE.sha256).\n")
        if base.WINDOWS:
            (image / base.LAUNCH).write_bytes((HERE / base.LAUNCH).read_text(encoding="ascii").replace("\n", "\r\n").encode("ascii"))
        else:
            base.text(image / base.LAUNCH, '''#!/bin/sh
set -eu
home=$(CDPATH= cd -P "$(dirname "$0")" && pwd)
exec "$home/runtime/bin/java" -Xmx1024m -cp "$home/lib/studio.jar:$home/lib/core.jar" org.gastronomica.studio.Studio "$@"
''')
            (image / base.LAUNCH).chmod(0o755)
        base.manifest(image)
        packed = base.package(image, dest)
        print("Native archive", packed.name, base.sha(packed), flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("dest", type=Path)
    parser.add_argument("--jdk-archive", type=Path)
    parser.add_argument("--projects-only", action="store_true")
    parser.add_argument("--verify-lib", type=Path)
    args = parser.parse_args()
    if args.verify_lib:
        verify(args.verify_lib)
    else:
        args.dest.mkdir()
        projects(args.dest)
        if not args.projects_only:
            desktop(args.dest, args.jdk_archive)
        base.manifest(args.dest)
