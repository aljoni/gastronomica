"""Stage corrected Studio documentation in a NEW directory. No executable content, signing or packaging."""
import argparse
import posixpath
import re
import subprocess
from pathlib import Path, PurePosixPath

ROOT = Path(__file__).resolve().parents[2]
PAN = Path("studio/release/pan/resources")
REPO = "https://github.com/aljoni/gastronomica"
LINK = re.compile(r"\]\(([^)]+)\)")
TAGS = {
    "studio-v0.1.7": "5c9a1d7ee1fb9179037d54280f69c122bb11e108",
    "studio-v0.2.0-alpha": "ec0b7f3e5cd21e1d8cf892547ebad82f621f2bb4",
    "studio-v0.3.0-alpha": "93327834545b3414ca2295affe250a326321effb",
}


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT)


def stage(out, tag, sources):
    """Map known source paths to a flat guide folder. Pin source-only links to the release."""
    sha = TAGS[tag]
    if git("rev-parse", tag + "^{}").decode().strip() != sha:
        raise ValueError("Unexpected tag revision " + tag)
    items = git("ls-tree", "-rt", "--name-only", sha).decode().splitlines()
    tree = set(items)
    paths = {src: PurePosixPath(src).name for src in sources}
    if len(set(paths.values())) != len(paths):
        raise ValueError("Duplicate guide name")
    out.mkdir(parents=True)
    redirects = 0
    for src, live in sources.items():
        def convert(match):
            nonlocal redirects
            link = match[1]
            if link.startswith(("https://", "http://", "#")):
                return match[0]
            name, sep, fragment = link.partition("#")
            target = posixpath.normpath(posixpath.join(posixpath.dirname(src), name))
            if target in paths:
                return "](" + paths[target] + sep + fragment + ")"
            if target not in tree:
                raise ValueError(f"{src} cannot resolve {link} at {sha}")
            kind = "tree" if any(p.startswith(target + "/") for p in items) else "blob"
            redirects += 1
            return f"]({REPO}/{kind}/{sha}/{target}{sep}{fragment})"

        raw = (ROOT / src).read_bytes() if live else git("show", sha + ":" + src)
        if src.endswith(".md"):
            raw = LINK.sub(convert, raw.decode()).encode()
        (out / paths[src]).write_bytes(raw)
    for page in out.glob("*.md"):
        for link in LINK.findall(page.read_text(encoding="utf-8")):
            if not link.startswith(("https://", "http://", "#")) and not (out / link.split("#")[0]).is_file():
                raise ValueError(f"Unresolved package link {page.name} → {link}")
    print(tag, out.name, len(sources), "files,", redirects, "source references pinned")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("out", type=Path)
    dest = parser.parse_args().out.resolve()
    dest.mkdir()
    old, dcw, pan = TAGS
    notices = dict.fromkeys(["LICENSE", "NOTICE", "THIRD_PARTY.md"], False)
    legacy = "Extended Ingredients Materials Numerics Spatial SpatialCooking SpatialRecord".split()
    stage(dest / old / "windows-linux", old, {
        **notices, **{"studio/" + name + ".md": False for name in legacy}, "studio/INSTALL.md": True})
    stage(dest / old / "macos", old, notices)
    stage(dest / dcw, dcw, {
        **notices, "studio/Extended.md": False, "studio/DCW.md": True,
        "studio/Camera-and-render.md": True, "studio/ScoreTracks.md": True})
    for target in ("linux-arm64", "linux-x86_64", "windows-x86_64", "macos-arm64"):
        files = notices.copy()
        for guide in ("Start.md", "INSTALL.md", "QA.md", "SCOPE.md", "RUNTIME.txt", "USING.txt"):
            if target == "windows-x86_64" and guide == "USING.txt":
                continue
            source = PAN / target / guide
            if not (ROOT / source).is_file() and guide in ("Start.md", "SCOPE.md", "QA.md"):
                source = PAN / "linux-arm64" / guide
            files[source.as_posix()] = True
        folder = dest / pan / target
        stage(folder, pan, files)
        if target == "macos-arm64":
            # A future signing step must take the reviewed outer notices, never the archived signed-* inputs.
            bundle = folder / "Contents/Resources"
            bundle.mkdir(parents=True)
            for name in (*notices, "RUNTIME.txt", "USING.txt"):
                data = (folder / name).read_bytes()
                if b"local candidate" in data.lower():
                    raise ValueError("Build-stage wording in " + name)
                (bundle / name).write_bytes(data)


if __name__ == "__main__":
    main()
