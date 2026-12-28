"""Audit a generated Studio macOS archive and a fresh native extraction."""
import os
import pathlib
import plistlib
import re
import stat
import subprocess
import sys
import zipfile

archive, root, compiled = [pathlib.Path(a).resolve() for a in sys.argv[1:]]
name = "Gastronomica Studio Incorporation Preview"
contents = root / (name + ".app") / "Contents"
home = contents / "runtime/Contents/Home"
documents = {"USING.txt", "RUNTIME.txt", "NOTICE", "LICENSE", "THIRD_PARTY.md"}

def check(valid, label):
    if not valid:
        raise ValueError(label)

def output(*args):
    return subprocess.check_output(args, text=True)

check({p.name for p in root.iterdir()} == documents | {"Examples", name + ".app"}, "distribution contents")
check({p.name for p in (root / "Examples").iterdir()} == {"Cream.tsv", "Control.tsv", "Fork.tsv"}, "examples")
for doc in documents:
    check((root / doc).read_bytes() == (contents / "Resources" / doc).read_bytes(), doc)

with zipfile.ZipFile(archive) as z:
    members = z.namelist()
    check(len(members) == len(set(members)) and z.testzip() is None, "ZIP member or CRC")
    paths = {p.relative_to(root.parent).as_posix() for p in root.rglob("*")}
    check({n.rstrip("/") for n in members} == paths | {root.name}, "extraction inventory")
    for item in z.infolist():
        p = root.parent / item.filename
        mode = item.external_attr >> 16
        if stat.S_ISLNK(mode):
            check(p.is_symlink() and p.resolve(strict=True).is_relative_to(root), p)
            check(not os.path.isabs(os.readlink(p)) and z.read(item) == os.fsencode(os.readlink(p)), p)
        elif item.is_dir():
            check(p.is_dir() and not p.is_symlink(), p)
        else:
            check(p.is_file() and not p.is_symlink() and z.read(item) == p.read_bytes(), p)
            check(bool(mode & 0o111) == os.access(p, os.X_OK), p)
    print("Archive and extracted paths match", len(members))

meta = plistlib.loads((contents / "Info.plist").read_bytes())
check(meta["CFBundleShortVersionString"] == "0.1.7" and meta["CFBundleVersion"] == "8", "versions")
check(meta["CFBundleIdentifier"] == "org.gastronomica.studio.incorporation", "app id")
check(meta["LSMinimumSystemVersion"] == "13.0" and "NSMicrophoneUsageDescription" not in meta, "platform")
check(os.access(contents / "MacOS" / name, os.X_OK), "launcher mode")
for jar in ("core.jar", "studio.jar"):
    p = contents / "app" / jar
    check(p.read_bytes() == (compiled / "input" / jar).read_bytes(), jar)
    with zipfile.ZipFile(p) as z:
        check(z.testzip() is None and len(z.namelist()) == len(set(z.namelist())), jar)
        print(jar, len(z.namelist()), "entries, exact archive bytes")

release = (home / "release").read_text()
modules = set(re.search(r'MODULES="([^"]+)"', release).group(1).split())
check('JAVA_VERSION="21.0.13.1"' in release, "runtime")
check(modules == set("java.base java.datatransfer java.desktop java.logging java.prefs java.xml jdk.crypto.ec jdk.unsupported".split()), modules)
for module in modules:
    for doc in ["LICENSE", "ASSEMBLY_EXCEPTION", "ADDITIONAL_LICENSE_INFO"]:
        check((home / "legal" / module / doc).is_file(), (module, doc))
for label in ["harfbuzz", "freetype", "giflib", "jpeg", "lcms", "libpng"]:
    check((home / "legal/java.desktop" / (label + ".md")).is_file(), label)
print("Runtime module notices", len(modules))

native = []
for p in contents.rglob("*"):
    if p.is_file() and not p.is_symlink():
        with p.open("rb") as stream:
            tag = stream.read(4)
        if tag in (bytes.fromhex("cffaedfe"), bytes.fromhex("cafebabe"), bytes.fromhex("cafebabf")):
            native.append(p)
check({name, "libjvm.dylib", "libGastronomicaMetal.dylib"}.issubset(p.name for p in native), "native inventory")
for p in sorted(native):
    check(output("lipo", "-archs", p).strip() == "arm64", p)
    for line in output("otool", "-L", p).splitlines()[1:]:
        ref = line.strip().split(" (compatibility version")[0]
        if ref.startswith(("/usr/lib/", "/System/Library/")):
            continue
        if ref.startswith("@rpath/"):
            check(any(q.name == ref[7:] for q in native), (p, ref))
        elif ref.startswith("@loader_path/"):
            check((p.parent / ref[13:]).resolve(strict=True).is_relative_to(contents), (p, ref))
        else:
            raise ValueError((p, ref))
    commands = output("otool", "-l", p)
    for runpath in re.findall(r"cmd LC_RPATH\s+cmdsize \d+\s+path (.*?) \(offset", commands):
        check(runpath.startswith(("@loader_path", "@executable_path")), (p, runpath))
    print("Apple Silicon", p.relative_to(contents))
print("Native dependencies checked", len(native))
