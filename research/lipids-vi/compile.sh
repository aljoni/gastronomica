#!/bin/sh
set -eu
umask 077
case "$1" in /*) classes=$1 ;; *) classes=$PWD/$1 ;; esac
mkdir "$classes"
cd "$(dirname "$0")"
find ../../engine/core/src/main/java -name '*.java' | LC_ALL=C sort > "$classes/sources"
javac -encoding UTF-8 -Xlint:all -Werror --release 21 -d "$classes" @"$classes/sources" ../lipids-v/Coupled.java ../lipids-v/RunV.java ./*.java
