#!/bin/sh
set -eu
umask 077
test "$#" = 1
case "$1" in /*) d=$1 ;; *) d=$PWD/$1 ;; esac
mkdir "$d"
export TMPDIR="$d"
cd "$(dirname "$0")"
"${CXX:-c++}" -std=c++17 -O3 -ffp-contract=off -Wall -Wextra -Werror Conveyor.cpp -o "$d/Conveyor"
python3 -IB audit.py "$d"
python3 -IB viewer.py "$d"
