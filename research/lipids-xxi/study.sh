#!/bin/sh
set -eu
mkdir "$1"
o=$(cd "$1" && pwd)
cd "$(dirname "$0")"
src=../../engine/core/src/main/java/org/gastronomica
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$o/classes" "$src/ConfinedBed.java" BedStudy.java
run(){
 java -Xmx384m -cp "$o/classes" org.gastronomica.BedStudy "$o" "$@"
}
run
for action in parent resume directFork resumeFork;do run "$action";done
cmp "$o/parent.state" "$o/resume.state"
cmp "$o/Reference.state" "$o/resume.state"
cmp "$o/directFork.state" "$o/resumeFork.state"
if cmp -s "$o/resume.state" "$o/resumeFork.state";then exit 1;fi
