#!/bin/sh
# Use a fresh directory and JDK 21. For 'extended' also use Python 3 with NumPy.
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
here=$(cd "$(dirname "$0")" && pwd)
cd "$out"
javac -Xlint:all -Werror --release 21 -encoding UTF-8 -d . \
    "$here"/../../../engine/core/src/main/java/org/gastronomica/SoftBody.java "$here"/BodyCheck.java
body() { java -Xmx256m -cp . BodyCheck "$@"; }
body check
body record .
body resume .
body negative
body snapshot > snapshot.txt
body run 4 9.81 1 1 true 0 > space4.csv
cat space4.csv
if test "${2:-small}" = extended; then
    body cooling > cooling.csv
    body robin > robin.txt
    "${PYTHON:-python3}" -IB "$here"/oracle.py snapshot.txt robin.txt
    body run 4 9.81 1 1 false 0 > variantfixed.csv
    body run 4 0 1 1 true 0 > variantgravity0.csv
    body run 4 4.905 1 1 true 0 > variantgravity49.csv
    body run 4 9.81 1 .5 true 0 > variantfast.csv
    body run 4 9.81 1 2 true 0 > variantslow.csv
    body run 4 9.81 .5 1 true 0 > timehalf.csv
    body run 4 9.81 .25 1 true 0 > timequarter.csv
    body run 4 9.81 .125 1 true 0 > timeeighth.csv
    body run 4 9.81 0.1111111111111111 1 true 0 > matched4.csv
    body run 6 9.81 .25 1 true 0 > matched6.csv
    body run 8 9.81 0.4444444444444444 1 true 0 > matched8.csv
    for n in 6 8 10 12; do
        body run "$n" 9.81 1 1 true 0 > "space$n.csv"
    done
    python3 -IB "$here"/compare.py "$here"/reference .
fi
