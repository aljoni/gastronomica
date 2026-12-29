#!/bin/sh
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
export TMPDIR="$out"
if [ "$#" -eq 2 ];then custom=$(cd "$(dirname "$2")" && pwd)/$(basename "$2");fi
cd "$(dirname "$0")"
javac --release 21 -encoding UTF-8 -sourcepath ../../../engine/core/src/main/java -d "$out" Strip.java Study.java Verify.java
java -Xmx192m -cp "$out" Verify
java -Xmx256m -cp "$out" Study "${custom:-design.csv}" "$out"
if [ "$#" -eq 2 ];then
    python3 -IB check.py "$out" "$custom"
else
    python3 -IB check.py "$out"
    python3 -IB view.py "$out"
fi
