#!/bin/bash
# Apple Silicon. Run with JAVA_HOME pointing at JDK 21.
# Optional PARENT_ZIP selects an offline copy with the same SHA-256 pin.
set -euo pipefail
umask 022
fail() { echo "$*" >&2; exit 1; }
[[ $# -eq 1 && -n "$1" ]] || fail 'Usage: bash studio/release/dcw/mac.sh NEW_OR_EMPTY_DIRECTORY'
[[ "$(uname -sm)" == 'Darwin arm64' ]] || fail 'Requires a native Apple Silicon Mac.'
[[ -n "${JAVA_HOME:-}" && "$("$JAVA_HOME/bin/javac" -version)" == 'javac 21.'* ]] || fail 'Set JAVA_HOME to JDK 21.'
here=$(cd "$(dirname "$0")" && pwd -P)
studio=$(cd "$here/../.." && pwd -P)
[[ -s "$here/INSTALL.md" ]] || fail 'Missing DCW installation guide.'
[[ ! -L "$1" ]] || fail 'Output may not be a symbolic link.'
if [[ ! -e "$1" ]]; then mkdir -p "$1"; fi
dest=$(cd "$1" && pwd -P)
[[ -z "$(ls -A "$dest")" ]] || fail 'Output directory must be empty.'

# Nothing is built inside the checkout, the installed app or the parent distribution.
work=$(mktemp -d /private/tmp/dcw-mac.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
url=https://github.com/aljoni/gastronomica/releases/download/studio-v0.1.7/Gastronomica-Studio-0.1.7-macos-arm64.zip
digest=b3e31aa2ef10d513c94c342a6a3357110af8e000e7c0d1ad341ad99ddf52082c
if [[ -n "${PARENT_ZIP:-}" ]]; then
  cp "$PARENT_ZIP" "$work/parent.zip"
else
  curl --fail --silent --show-error --location --proto '=https' --proto-redir '=https' \
       --retry 3 --max-time 480 --output "$work/parent.zip" "$url"
fi
(cd "$work" && printf '%s  parent.zip\n' "$digest" | shasum -a 256 -c -)
ditto -x -k "$work/parent.zip" "$work/parent"
bash "$studio/release/mac/dcw-local.sh" "$work/parent/Gastronomica Studio 0.1.7" "$work/build"

# Stage only distributable files. Leave compiler outputs and test fixtures behind.
name='Gastronomica Studio DCW Alpha'
stage="$work/Application"
mkdir "$stage"
mv "$work/build/$name.app" "$stage/"
cp "$work/build"/{LICENSE,NOTICE,THIRD_PARTY.md,RUNTIME.txt,USING.txt,DCW.md,Replay.md,ScoreTracks.md,ScoreRun.md,Camera-and-render.md} "$stage/"
cp "$studio"/{Incorporation,Extended,Protocol,Lipids,Workstation-architecture}.md "$here/INSTALL.md" "$stage/"
mkdir "$stage/Examples"
cp "$work/build/Examples"/{Fork.tsv,Cream.tsv,Control.tsv,Cream-timing.dcw,Tin-section.dcw} "$stage/Examples/"
cat > "$stage/PROVENANCE.txt" <<GUIDE
Studio 0.2.0-alpha, macOS arm64
https://github.com/aljoni/gastronomica/tree/studio-v0.2.0-alpha
Parent launcher, runtime, Core and Metal library
$url
SHA-256 $digest
See RUNTIME.txt for corresponding OpenJDK source. Keep the application bundle intact.
GUIDE
# Files copied from a private checkout can have owner-only permissions.
chmod 644 "$stage"/*.{md,txt} "$stage"/{LICENSE,NOTICE} "$stage/Examples/"*
chmod 644 "$stage/$name.app/Contents/Resources/"*.md

# Omit host UID/GID records. Preserve relative licence symlinks.
archive=Gastronomica-Studio-0.2.0-alpha-macos-arm64.zip
(cd "$work" && /usr/bin/zip -q -X -y -r "$archive" Application)
ditto -x -k "$work/$archive" "$work/extracted"
restored="$work/extracted/Application"
bundle="$restored/$name.app"
exe="$bundle/Contents/MacOS/$name"
lib="$bundle/Contents/app"
diff -qr "$stage" "$restored"
codesign --verify --deep --strict --verbose=2 "$bundle"
[[ "$(lipo -archs "$exe")" == arm64 ]] || fail 'Incorrect launcher architecture.'
python3 -IB "$here/build.py" "$work" --verify-lib "$lib"
python3 -IB - "$work/$archive" "$restored" <<'PY'
from pathlib import Path
from zipfile import ZipFile
import os, stat, sys

root = Path(sys.argv[2]).resolve()
paths = {p.relative_to(root.parent).as_posix() for p in root.rglob("*")} | {root.name}
with ZipFile(sys.argv[1]) as z:
    if z.testzip() is not None or len(paths) != len(z.namelist()):
        raise ValueError("Corrupt ZIP or incorrect member count")
    for item in z.infolist():
        path = item.filename.rstrip("/")
        paths.remove(path)
        p = root.parent / path
        if not p.resolve(strict=True).is_relative_to(root):
            raise ValueError("Unexpected external link " + path)
        if stat.S_ISLNK(item.external_attr >> 16):
            if not p.is_symlink() or os.path.isabs(os.readlink(p)) or os.fsencode(os.readlink(p)) != z.read(item):
                raise ValueError("Incorrect link " + path)
        elif p.is_symlink() or item.is_dir() != p.is_dir() or (p.is_file() and z.read(item) != p.read_bytes()):
            raise ValueError("Incorrect extraction " + path)
    print("Verified ZIP content, links and extraction", len(z.namelist()), "entries")
PY

# Exercise the extracted native launcher with the embedded JVM, without a display.
projects="$here/Projects"
count=0
for f in "$projects/"*.dcw; do
  echo "Checking ${f##*/}"
  env -u JAVA_HOME "$exe" --verify-dcw "$f"
  count=$((count+1))
done
[[ "$count" -eq 12 ]] || fail 'Expected twelve public DCW projects.'
for f in "$restored/Examples/"*.tsv "$projects"/Kitchen.{tsv,gstudio}; do
  env -u JAVA_HOME "$exe" --verify "$f"
done

# Independent fresh JVMs, using the extracted JARs with the build JDK.
mkdir -p "$work/tests/studio" "$work/tests/classes"
cp -R "$restored/Examples" "$work/tests/studio/examples"
cpj="$lib/core.jar:$lib/studio.jar"
"$JAVA_HOME/bin/javac" --release 21 -proc:none -encoding UTF-8 -cp "$cpj" \
  -d "$work/tests/classes" "$studio/test"/{ScoreRunCheck,DcwFileCheck}.java
(
  cd "$work/tests"
  check() { "$JAVA_HOME/bin/java" -Djava.awt.headless=true -Xmx1024m -cp "$cpj:classes" "org.gastronomica.studio.$1" "${@:2}"; }
  check ScoreRunCheck
  check DcwFileCheck create fixtures
  check DcwFileCheck resume fixtures
)

# Publish only a verified archive and its checksum, without overwriting any files.
(cd "$work" && shasum -a 256 "$archive" > SHA256SUMS)
(
  set -C
  cat "$work/$archive" > "$dest/$archive"
  cat "$work/SHA256SUMS" > "$dest/SHA256SUMS"
  cd "$dest"
  cat SHA256SUMS
  shasum -a 256 -c SHA256SUMS
)
