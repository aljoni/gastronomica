#!/bin/sh
# Reconstruct one published phase without changing branches or overwriting data.
set -eu
umask 077
if [ "$#" != 2 ]; then
    echo 'Use sh research/replay.sh I|II|III|IV|V|VI /absolute/new-directory' >&2
    exit 2
fi
case "$2" in /*) work=$2 ;; *) echo 'Supply a new absolute directory.' >&2; exit 2 ;; esac
case "$1" in
    I)   name=lipids     rev=dcc2f8374feeb0a532ebb26884365859025362ba ;;
    II)  name=lipids-ii  rev=5979d68617aa011f1726a8fe84afc14782ff8542 ;;
    III) name=lipids-iii rev=dcdc9ae58a677aa9c6a736e69813aec9e16126dd ;;
    IV)  name=lipids-iv  rev=e94e92f1d73370b04de34fc3551c08d59bdaff17 ;;
    V)   name=lipids-v   rev=b2282f933896975987f53e74c7cdead4eae182cf ;;
    VI)  name=lipids-vi  rev=70c1f2e390da152d2d14dd34f3f5e3223f0ade37 ;;
    *) echo 'Unknown phase. Use I, II, III, IV, V or VI.' >&2; exit 2 ;;
esac
cd "$(dirname "$0")/.."
git cat-file -e "$rev^{commit}" || { echo 'Use a complete Git clone of research/lipids-vi.' >&2; exit 1; }
mkdir "$work"
mkdir "$work/Source" "$work/tmp"
export TMPDIR="$work/tmp" LC_ALL=C
printf '%s\n' "$rev" > "$work/snapshot"
git archive --format=tar --output="$work/tmp/source.tar" "$rev" engine/core/src research LICENSE NOTICE THIRD_PARTY.md
tar -xf "$work/tmp/source.tar" -C "$work/Source"
cd "$work/Source"
study="$work/Study"
case "$1" in
    III) sh "research/$name/run.sh" "$study" --full ;;
    VI)  sh "research/$name/reproduce.sh" "$study" ;;
    *)   sh "research/$name/run.sh" "$study" ;;
esac
(cd "$study" && shasum -a 256 -c "$work/Source/research/$name/reference.sha256") > "$work/comparisons.txt" || {
    cat "$work/comparisons.txt" >&2
    exit 1
}
printf '%s verified at %s\n' "$name" "$rev"
