#!/bin/sh
# From the checkout root, after building the Core jar with JDK 21.
set -eu
core=$1
test -f "$core"
classes=$(mktemp -d)
# No CLI, Swing, process server or experiment files are on this class path.
test "$(jdeps --print-module-deps "$core")" = java.base
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -cp "$core" -d "$classes" lasagne/CoreOnly.java
java --limit-modules java.base -cp "$core:$classes" CoreOnly
