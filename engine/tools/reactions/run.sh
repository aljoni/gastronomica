#!/bin/sh
# Run from Core root after ./gradlew :core:classes with JDK 21.
set -eu
cp=core/build/classes/java/main:core/build/resources/main
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" --release 21 -cp "$cp" -d "$tmp" tools/reactions/ReactionAudit.java
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp "$tmp:$cp" org.gastronomica.ReactionAudit "${1:-build/reactions}"
