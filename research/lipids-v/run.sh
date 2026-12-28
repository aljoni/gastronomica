#!/bin/sh
# Reconstruct a new isolated study. Never merge with a previous result.
set -eu
umask 077
export LC_ALL=C
test "$#" = 1 || { echo "Use sh run.sh NEW-DIRECTORY" >&2; exit 2; }
case $1 in /*) root=$1 ;; *) root=$PWD/$1 ;; esac
mkdir "$root"
mkdir "$root/tmp"
export TMPDIR="$root/tmp"
cd "$(dirname "$0")"
classes=$root/Classes
sh compile.sh "$classes"
java -Xmx256m -XX:-UsePerfData -Djava.awt.headless=true -cp "$classes" RunV view "$root/Six"
java -Xmx128m -cp "$classes" Fixture >"$root/fixture.csv"
python3 -IB dairy.py "$root"
python3 -IB receiving.py "$root/Six/history.csv" "$root/Receiver"
python3 -IB inspector.py "$root/Six" "$root/Inspector.html"
python3 -IB sweep.py "$classes" "$root/Qualified"
python3 -IB matched.py "$classes" "$root/matched.csv"
python3 -IB continuation.py "$classes" "$root" "$root/Cold"
python3 -IB audit.py "$root"
if test -e reference.sha256; then
  list=$PWD/reference.sha256
  (cd "$root" && shasum -a 256 -c "$list")
fi
