#!/usr/bin/env python3
"""Offline checks for the source tree, its frozen inputs and Markdown links."""
import hashlib
import os
from pathlib import Path
import posixpath
import re
import subprocess
import sys
from urllib.parse import unquote, urlsplit

ROOT = Path(__file__).resolve().parents[1]
PINS = {
    "engine/gradle/wrapper/gradle-wrapper.jar": "497c8c2a7e5031f6aa847f88104aa80a93532ec32ee17bdb8d1d2f67a194a9c7",
    "labs/macos/lib/gastronomica-0.4.0.jar": "df70ba8a2abf13590841d8281173346803809830680fc452f46e95715c3bc4f8",
    "labs/macos/lib/gastronomica-0.5.0.jar": "7e7471e3328cd03c52691efdfb7c2b1943b71d8056966da2e71b9abfd2d057e9",
    "labs/macos/lib/gastronomica-0.7.0.jar": "4aed4e64b98e75308f3e0813160a1e5c6d4549baddb354865b1209e579954b38",
    "labs/macos/lib/gastronomica-0.6.0.jar": "50535c6572c10a7fadb3f7785d99c9c1715a1efd201361719e6f54d066e65c61",
}
DISTRIBUTION = "553c78f50dafcd54d65b9a444649057857469edf836431389695608536d6b746"
# Only manifests whose inputs are present in this public source tree.
MANIFESTS = {
    "engine/tools/beam": ["freeze.sha256"],
    "engine": ["tools/pooling/freeze.sha256"],
    "labs/macos": ["research/mechanics/" + name + ".sha256"
                   for name in ("baseline", "comparison", "forecast", "performance/inputs")],
}
MAGIC = {".jpg": b"\xff\xd8\xff", ".png": b"\x89PNG\r\n\x1a\n", ".gif": b"GIF8"}


def inventory():
    if Path(".git").exists():
        return set(subprocess.check_output(["git", "ls-files", "-z"]).decode().split("\0")) - {""}
    skipped = {"build", ".gradle", "__pycache__", ".git"}
    return {p.as_posix() for p in Path(".").rglob("*")
            if p.is_file() and not skipped.intersection(p.parts) and p.name != ".DS_Store"}


def check(condition, message):
    if not condition:
        raise SystemExit(message)


def verify(files, name, digest):
    check(name in files, f"Missing pinned input {name}")
    actual = hashlib.sha256(Path(name).read_bytes()).hexdigest()
    check(actual == digest, f"Digest mismatch {name} ({actual})")


def verify_pins(files):
    for name, digest in PINS.items():
        verify(files, name, digest)
    props = Path("engine/gradle/wrapper/gradle-wrapper.properties").read_text().splitlines()
    check("distributionSha256Sum=" + DISTRIBUTION in props, "Unexpected Gradle distribution")
    count = 0
    for base, manifests in MANIFESTS.items():
        for manifest in manifests:
            path = Path(base, manifest)
            check(path.as_posix() in files, f"Missing manifest {path}")
            for line in path.read_text().splitlines():
                digest, name = line.split(maxsplit=1)
                verify(files, posixpath.normpath(f"{base}/{name}"), digest)
                count += 1
    print(f"Verified {len(PINS)} JARs, wrapper distribution pin and {count} research entries")


def markdown(files):
    # This project uses inline Markdown links and ATX headings.
    texts = {name: re.sub(r"^```.*?^```[ \t]*$", "", Path(name).read_text(encoding="utf8"),
                          flags=re.M | re.S) for name in sorted(files) if name.endswith(".md")}
    directories = {p.as_posix() for name in files for p in Path(name).parents}
    media = {name for name in files if name.startswith("docs/media/")}
    referenced = set()
    count = 0
    for name, md in texts.items():
        for raw in re.findall(r"\]\(([^)\s]+)", md):
            url = urlsplit(raw)
            if url.scheme in ("http", "https", "mailto"):
                continue
            check(not url.scheme and not url.netloc, f"{name} unexpected URL {raw}")
            dest = posixpath.normpath(posixpath.join(posixpath.dirname(name), unquote(url.path))) if url.path else name
            check(dest in files or dest in directories, f"{name} broken target {raw}")
            if url.fragment and dest in texts:
                titles = re.findall(r"^#{1,6}\s+(.+)$", texts[dest], re.M)
                slugs = {re.sub(r"[^\w -]", "", h.lower()).replace(" ", "-") for h in titles}
                check(unquote(url.fragment) in slugs, f"{name} missing section {raw}")
            if dest in media:
                referenced.add(dest)
            count += 1
    check(media == referenced, f"Unused gallery files {media - referenced}")
    for name in media:
        data = Path(name).read_bytes()
        check(data.startswith(MAGIC[Path(name).suffix]), f"Invalid image {name}")
        check(len(data) < 2_000_000, f"Review large asset {name}")
    java = Path("engine/examples/FirstSlab.java").read_text(encoding="utf8").strip()
    check(f"```java\n{java}\n```" in Path("README.md").read_text(encoding="utf8"), "README example differs")
    print(f"Checked {len(texts)} documents, {count} local references, {len(media)} gallery assets and Java example")


KITS = {"docs/Gastronomica-inspectors.zip", "docs/Gastronomica-inspectors-r2.zip"}


def main():
    os.chdir(ROOT)
    files = inventory()
    check(len(files) == len({n.casefold() for n in files}), "Case-colliding filenames")
    for name in sorted(files):
        p = Path(name)
        check(p.is_file() and not p.is_symlink(), f"Expected regular file {name}")
        check(p.suffix != ".jar" or name in PINS, f"Unreviewed JAR {name}")
        check((name in KITS or p.suffix != ".zip")
              and p.suffix not in {".class", ".pkg", ".dmg", ".pem", ".key", ".p12", ".log", ".mp4"}
              and not p.name.startswith(".env") and "build" not in p.parts, f"Review unexpected file {name}")
        if p.suffix not in MAGIC and name not in PINS and name not in KITS:
            check(not re.search(rb"/(?:Users|home|Volumes)/[^/\s]+/|[A-Z]:\\Users\\", p.read_bytes()),
                  f"Review user path in {name}")
    verify_pins(files)
    markdown(files)
    subprocess.run([sys.executable, "-IB", "tools/publication.py"], check=True)


if __name__ == "__main__":
    main()
