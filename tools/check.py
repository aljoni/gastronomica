#!/usr/bin/env python3
"""Offline checks for the source tree, its frozen inputs and Markdown links."""
import hashlib
import os
from pathlib import Path
import posixpath
import re
import subprocess
from urllib.parse import unquote, urlsplit

ROOT = Path(__file__).resolve().parents[1]
PINS = {
    "engine/gradle/wrapper/gradle-wrapper.jar": "497c8c2a7e5031f6aa847f88104aa80a93532ec32ee17bdb8d1d2f67a194a9c7",
    "labs/macos/lib/gastronomica-0.4.0.jar": "df70ba8a2abf13590841d8281173346803809830680fc452f46e95715c3bc4f8",
    "labs/macos/lib/gastronomica-0.5.0.jar": "7e7471e3328cd03c52691efdfb7c2b1943b71d8056966da2e71b9abfd2d057e9",
    "labs/macos/lib/gastronomica-0.7.0.jar": "4aed4e64b98e75308f3e0813160a1e5c6d4549baddb354865b1209e579954b38",
    "labs/macos/lib/gastronomica-0.6.0.jar": "50535c6572c10a7fadb3f7785d99c9c1715a1efd201361719e6f54d066e65c61",
}
# Reviewed, immutable offline research kits. Other archives remain forbidden.
KITS = {
    "research/lipids-xviii/downloads/r2/Breaking-Contact-r2.zip": "92ace3530409b87c6d9e94276e755db3885161ca8cc6faa2ad134788c8692015",
    "research/lipids-xviii/downloads/Breaking-Contact.zip": "7778befadc379ef94fe64b698e5869d2572098e42424170bb9c237988ed00dc1",
    "research/lipids-xvii/downloads/The-Nature-of-Fat.zip": "bdd257d0918b5b36f7fe4b6784dd43ae364f87f81df07f514d94b5b27396a1a9",
    "research/lipids-xvi/downloads/Beneath-the-Surface.zip": "e568df6e2312b4223e1877d49968e6b7382f2f5f243aeea472a23276044328d5",
    "research/lipids-xv/downloads/Breaking-Free.zip": "535f73f6be87c3a6296b47e5621a950ad6cc4800a3c988f150b7a7d509dcc7df",
    "research/lipids-ix/downloads/Lipids-IX.zip": "2f8cb300d295b8505bb8217efd1a8e41aba15c5f57911152fd8afe9fa5ad8bd5",
    "research/lipids-vii/downloads/Column-Lab-Source.zip": "d1012f5e05379de968b6c5cf18589e8ce12be9c0eb274ceef679a0cc6abc6641",
    "research/lipids-vii/downloads/Lipids-VII.zip": "b7242a3f79926a4962611826a1f3a9327846b692263c422212bac44f627df7b4",
    "research/lipids-viii/downloads/Lipids-VIII.zip": "1433f3d006151c86bd263aeafa099d3455c423df3a0d478807f232dc33b04d3e",
    "research/lipids-x/downloads/Lipids-X.zip": "4222beaba19bc2345a0c0d34acec2f7d1c1d6cba2756f7d40b145fef478d1bdc",
    "research/lipids-xi/downloads/Lipids-XI.zip": "f93c89314c56937e59ebac93bf267a67d5fc709f488298476482a44c83f4ffa9",
    "research/lipids-xii/downloads/Material-Lab.zip": "d7d67266dace001203ac918abda3a81ea9160a707ebd12ed3184605fedb07ee5",
    "research/lipids-xiii/downloads/Matter-Remembers.zip": "6b99bf72ab53c21becb45bbf645d279f532cdf1bd827f35e0a2942ed2856d6a6",
    "research/lipids-xiv/downloads/Into-the-Pan.zip": "83c8f51c9445954e3e8e90e4f6c8b68d08d91eb9306b836c6a6318b54dc74fc2",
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
    for name, digest in KITS.items():
        verify(files, name, digest)
        manifest = Path(name).with_name("SHA256SUMS")
        check(str(manifest) in files and f"{digest}  {Path(name).name}" in manifest.read_text().splitlines(),
              f"Review kit manifest for {name}")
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
    print(f"Verified {len(PINS)} JARs, {len(KITS)} kits, wrapper distribution pin and {count} research entries")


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
            line = re.fullmatch(r"L([1-9][0-9]*)", url.fragment)
            if line and dest in texts:
                check(int(line[1]) <= len(Path(dest).read_text(encoding="utf8").splitlines()),
                      f"{name} missing source line {raw}")
            elif url.fragment and dest in texts:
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


def main():
    os.chdir(ROOT)
    files = inventory()
    check(len(files) == len({n.casefold() for n in files}), "Case-colliding filenames")
    for name in sorted(files):
        p = Path(name)
        check(p.is_file() and not p.is_symlink(), f"Expected regular file {name}")
        check(p.suffix != ".jar" or name in PINS, f"Unreviewed JAR {name}")
        check(p.suffix != ".zip" or name in KITS, f"Review unexpected archive {name}")
        check(p.suffix not in {".class", ".pkg", ".dmg", ".pem", ".key", ".p12", ".log", ".mp4"}
              and not p.name.startswith(".env") and "build" not in p.parts, f"Review unexpected file {name}")
        if p.suffix not in MAGIC and name not in PINS:
            check(not re.search(rb"/(?:Users|home)/[^/\s]+/|[A-Z]:\\Users\\", p.read_bytes()),
                  f"Review user path in {name}")
    verify_pins(files)
    markdown(files)


if __name__ == "__main__":
    main()
