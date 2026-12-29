#!/bin/sh
set -eu
umask 077
test "$#" = 1
case "$1" in /*) dest=$1 ;; *) dest=$PWD/$1 ;; esac
cd "$(dirname "$0")"
mkdir "$dest" "$dest/classes"
javac -Xlint:all -Werror -encoding UTF-8 --release 21 -d "$dest/classes" -sourcepath ../../../engine/core/src/main/java ArrayTrial.java Difference.java DrawStudy.java
java -XX:-UsePerfData -Xmx128m -cp "$dest/classes" Difference
java -XX:-UsePerfData -Xmx128m -cp "$dest/classes" DrawStudy >"$dest/draws.csv"
run() {
    name=$1
    shift
    java -XX:-UsePerfData -Xmx224m -cp "$dest/classes" ArrayTrial material.csv "$dest/$name" "$@"
}
while IFS=, read -r id sample closure n rate start base h second draw end; do
    if test "$id" = id; then continue; fi
    echo "$id"
    run "$id" "$sample" "$closure" "$n" "$rate" "$start" "$base" "$h" "$second" "$draw" "$end"
done <trials.csv
for id in draw gentle; do
    if test "$id" = draw; then file=parent/t120.bin; end=34; else file=draw/t300.bin; end=22; fi
    run "$id-fork" AMF split 2 2 10 34 140 180 .45 "$end" "$dest/$file"
    cmp "$dest/$id/t600.bin" "$dest/$id-fork/t600.bin"
done
run restart AMF split 2 2 10 34 140 180 .45 34 "$dest/draw/t300.bin"
cmp "$dest/draw/t600.bin" "$dest/restart/t600.bin"
expect() {
    reason=$1
    shift
    if run refused "$@" 2>"$dest/error"; then exit 1; fi
    grep -F "$reason" "$dest/error"
}
expect "Incompatible prefix" AMF split 2 2 10 34 140 180 .44 34 "$dest/draw/t300.bin"
expect "Outside fixture limits" AMF split 2 2 4 90 140 180 .45 34
expect "Reduce timestep" AMF split 6 1 10 34 140 180 .45 34
cp "$dest/draw/t300.bin.sha256" "$dest/bad.sha256"
printf 'broken' >"$dest/bad"
expect "Checkpoint checksum mismatch" AMF split 2 2 10 34 140 180 .45 34 "$dest/bad"
python3 -IB challenge.py >"$dest/challenge.json"
python3 -IB check.py "$dest" >"$dest/check.json"
python3 -IB inspect.py "$dest" "$dest/Phase.html"
python3 -IB reference.py "$dest"
