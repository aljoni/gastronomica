#!/bin/sh
# Build two isolated desktop viewers with JDK 21. No network or installed application.
set -eu
umask 077
if [ "$#" != 1 ]; then echo 'Supply a new build directory.' >&2; exit 2; fi
case $1 in /*) out=$1 ;; *) out=$PWD/$1 ;; esac
mkdir "$out"
cd "$(dirname "$0")/../.."
base=research/desktop
src=engine/core/src/main
mkdir "$out/iii" "$out/iv"
export TMPDIR="$out"
find "$src/java" -type f -name '*.java' | LC_ALL=C sort > "$out/core.sources"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/iii" \
  @"$out/core.sources" research/lipids-iii/Joint.java "$base/Theme.java" "$base"/iii/*.java
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/iv" \
  "$base/Theme.java" "$base"/iv/*.java
main=org.gastronomica.research.desktop
jar --create --date=2026-01-01T00:00:00Z --file "$out/Lipids-III.jar" \
  --main-class "$main.LipidDesk" -C "$out/iii" . -C "$src/resources" .
jar --create --date=2026-01-01T00:00:00Z --file "$out/Lipids-IV.jar" \
  --main-class "$main.NetworkDesk" -C "$out/iv" .
cp LICENSE NOTICE THIRD_PARTY.md "$out/"
printf 'Built Lipids III and IV in %s\n' "$out"
