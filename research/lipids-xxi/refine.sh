#!/bin/sh
set -eu
o=$(cd "$1" && pwd)
cd "$(dirname "$0")"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -cp "$o/classes" -d "$o/classes" BedStudy.java Refine.java
java -Xmx384m -cp "$o/classes" org.gastronomica.Refine "$o/fine"
