#!/usr/bin/env python3
"""Read-only publication checks, offline unless --releases is explicitly set."""
import argparse
from hashlib import sha256
import json
from pathlib import Path
import re
import subprocess
from urllib.parse import unquote
from urllib.request import urlopen
import zipfile

ROOT = Path(__file__).resolve().parents[1]
REPO = "https://github.com/aljoni/gastronomica"
STUDIO = "0.3.0-alpha"
TAG = "studio-v" + STUDIO
NUMERALS = "I II III IV V VI VII VIII IX X XI XII XIII XIV XV XVI XVII XVIII XIX XX XXI".split()


def require(ok, reason):
    if not ok:
        raise SystemExit(reason)


def text(name):
    return (ROOT / name).read_text(encoding="utf-8")


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT).decode().strip()


def links(source):
    return set(re.findall(r"\]\((https://[^)\s]+)", source))


def check_local():
    home = text("README.md")
    idx = text("docs/RESEARCH.md")
    citation = text("CITATION.cff")
    require("](docs/RESEARCH.md)" in home and "](docs/REPRODUCE.md)" in home, "Homepage navigation")
    version = re.search(r"version = '([^']+)'", text("engine/build.gradle")).group(1)
    for line in ['version: "' + version + '"', "repository-code: " + REPO, "license: Apache-2.0"]:
        require(line in citation.splitlines(), "Citation mismatch " + line)
    require(REPO + "/releases/tag/" + TAG in home.split("## What happens")[0], "Primary Studio release")
    for platform in ["macos-arm64.zip", "windows-x86_64.zip", "linux-x86_64.tar.gz", "linux-arm64.tar.gz"]:
        require(f"/releases/download/{TAG}/Gastronomica-Studio-{STUDIO}-{platform}" in home, platform)
    for group, series in [("Lipids", NUMERALS), ("British Kitchen", NUMERALS[:12])]:
        found = re.findall(r"^### " + group + r" ([IVXL]+) ·", idx, re.M)
        require(list(dict.fromkeys(found)) == series, "Missing or out-of-order " + group)
    sections = re.split(r"^### ", idx, flags=re.M)[1:]
    require(len(sections) >= 55, "Review missing research entries")
    for item in sections:
        title = item.splitlines()[0]
        require(re.search(r"/(blob|tree)/[0-9a-f]{40}/", item), "Unpinned " + title)
    manifest = json.loads(text("docs/studies.json"))
    for suffix in ("", "-r2"):
        check_kit(manifest, suffix, idx)
    errata = text("docs/ERRATA.md")
    ids = re.findall(r"^## (GS-[0-9]{4}-[0-9]{3})$", errata, re.M)
    require(ids and len(ids) == len(set(ids)), "Missing or duplicate correction identifier")
    require("](docs/ERRATA.md)" in home and "](ERRATA.md)" in idx, "Missing correction register")
    for code in ids:
        require(f"ERRATA.md#{code.lower()}" in idx, "Unindexed correction " + code)
    for md in (idx, home, text("docs/REPRODUCE.md")):
        require("/docs/Gastronomica-inspectors-r2.zip" in md, "Check default reader edition")
    compare_observations()
    print(f"Verified {len(sections)} research entries, release links, citation and offline kit")
    return home + idx + text("docs/REPRODUCE.md") + text("docs/PUBLICATION.md") + errata + text("docs/EDITORIAL.md")


def check_kit(manifest, suffix, idx):
    name = f"docs/Gastronomica-inspectors{suffix}.zip"
    digest = sha256((ROOT / name).read_bytes()).hexdigest()
    require(text(f"docs/inspectors{suffix}.sha256").strip() == digest + "  " + name, "Offline kit checksum")
    with zipfile.ZipFile(ROOT / name) as archive:
        require(all(m.file_size <= 16 * 1024 * 1024 for m in archive.infolist()), "Review oversized member")
        expected = {"START.txt", "LICENSE", "NOTICE"}
        for key, spec in manifest.items():
            edition = spec["r2"] if suffix else spec
            sha = edition["commit"]
            require(re.fullmatch("[0-9a-f]{40}", sha), "Study identity")
            base = f"{sha}/research/lipids-{key}/"
            require(f'### Lipids {key.upper()} · {spec["title"]}' in idx, key)
            for path in ["README.md", "Guide.md", "Model.md", "Evidence.md", "Verification.md",
                         "Reproduce.md", spec["protocol"], "Cases.csv", "figures/" + spec["diagram"]]:
                require(base + path + ")" in idx, "Missing link " + key + "/" + path)
            require(sha in text("docs/REPRODUCE.md"), "Missing reproduction revision")
            member = "Lipids-" + key.upper() + ".html"
            expected.add(member)
            require(sha.encode() in archive.read("START.txt"), "Missing study origin")
            data = archive.read(member)
            require(sha256(data).hexdigest() == edition["sha256"], "Offline inspector " + key)
            require(b"<script" in data and b"viewport" in data, "Incomplete inspector " + key)
        require(len(expected) == len(archive.namelist()) and expected == set(archive.namelist()), "Kit inventory")
        for member in archive.infolist():
            require(not re.search(rb"/(?:Users|home|Volumes)/[^/\s]+/|[A-Z]:\\Users\\", archive.read(member)),
                    "Review private path in offline archive")
        for filename in ["LICENSE", "NOTICE"]:
            require(archive.read(filename) == (ROOT / filename).read_bytes(), filename)


def compare_observations():
    """The 2026 reader revision must retain the original data byte for byte."""
    with zipfile.ZipFile(ROOT / "docs/Gastronomica-inspectors.zip") as first, \
            zipfile.ZipFile(ROOT / "docs/Gastronomica-inspectors-r2.zip") as second:
        for key, prefix in [("XX", "const [plans,data]="), ("XXI", 'id="records">')]:
            name = f"Lipids-{key}.html"
            def payload(kit):
                encoded = kit.read(name).decode("utf-8").split(prefix, 1)[1]
                _, end = json.JSONDecoder().raw_decode(encoded)
                return encoded[:end]
            require(payload(first) == payload(second), "Changed recorded data in " + name)


def history(source):
    # Resolve every repository path locally. Network access is unnecessary in a full clone.
    paths = set()
    for url in links(source):
        if url.startswith(REPO + "/commit/"):
            commit = url.rsplit("/", 1)[-1]
            require(re.fullmatch("[a-f0-9]{40}", commit), "Unpinned commit " + url)
            git("cat-file", "-e", commit + "^{commit}")
            continue
        if url.startswith(REPO + "/blob/") or url.startswith(REPO + "/tree/"):
            ref, path = url[len(REPO):].split("/", 3)[2:]
        elif url.startswith("https://raw.githubusercontent.com/aljoni/gastronomica/"):
            ref, path = url.split("/gastronomica/", 1)[1].split("/", 1)
            if ref == "main":
                require((ROOT / path).is_file(), path)
                continue
        else:
            continue
        require(re.fullmatch(r"[0-9a-f]{40}|studio-v[0-9.]+(?:-alpha)?", ref), "Review reference " + ref)
        paths.add((ref, unquote(path)))
    for ref, path in sorted(paths):
        name, _, fragment = path.partition("#")
        git("cat-file", "-e", ref + ":" + name)
        if re.fullmatch(r"L[0-9]+(?:-L[0-9]+)?", fragment):
            count = len(subprocess.check_output(["git", "show", ref + ":" + name], cwd=ROOT).splitlines())
            bounds = [int(n) for n in re.findall(r"[0-9]+", fragment)]
            require(1 <= bounds[0] <= bounds[-1] <= count, "Bad line range " + path)
        elif fragment:
            titles = re.findall(r"^#+ (.+)$", git("show", ref + ":" + name), re.M)
            require(fragment in [re.sub(r"[^\w -]", "", t.lower()).replace(" ", "-") for t in titles], path)
    refs = git("for-each-ref", "--format=%(refname:short)", "refs/remotes/origin").splitlines()
    for ref in refs:
        m = re.fullmatch("origin/research/(lipids|british-kitchen-phase)-([ivxl]+)", ref)
        if m:
            prefix = "Lipids" if m[1] == "lipids" else "British Kitchen"
            require(f"### {prefix} {m[2].upper()} · " in source, "Unindexed " + ref)
    subprocess.run(["python3", "-IB", "tools/offline.py"], check=True, cwd=ROOT)
    subprocess.run(["python3", "-IB", "tools/offline.py", "--original"], check=True, cwd=ROOT)
    print(f"Verified {len(paths)} distinct Git destinations in the publication guides")


def releases(source):
    urls = set()
    latest = None
    for page in range(1, 101):
        with urlopen("https://api.github.com/repos/aljoni/gastronomica/releases?per_page=100&page=" + str(page),
                     timeout=25) as response:
            batch = json.load(response)
        for rel in batch:
            if rel["draft"]:
                continue
            urls.add(rel["html_url"])
            urls.update(asset["browser_download_url"] for asset in rel["assets"])
            if rel["tag_name"].startswith("studio-v"):
                latest = max(latest or ("", ""), (rel["published_at"], rel["tag_name"]))
        if len(batch) < 100:
            break
    require(latest and latest[1] == TAG, "Review most recent published Studio release")
    declared = {url for url in links(source) if url.startswith(REPO + "/releases/")}
    require(not declared - urls, "Missing release targets " + str(declared - urls))
    print(f"Verified {len(declared)} published release and asset references")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--history", action="store_true", help="require a full clone including research branches")
    parser.add_argument("--releases", action="store_true", help="read the public GitHub release catalogue")
    opts = parser.parse_args()
    docs = check_local()
    if opts.history:
        history(docs)
    if opts.releases:
        releases(docs)
