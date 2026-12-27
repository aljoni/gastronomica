#!/bin/bash
set -euo pipefail
name=$1
src=$2
workspace=$3
dest=$4
op=$5
qa="$workspace/qa-$name"
mkdir -p "$qa"
cd "$(dirname "$0")"
python3 -B mux.py "$op" "$name" "$src" "$workspace/studio" "$workspace/mix" "$dest" "$qa" >"$qa/$op.log" 2>&1 || { tail -c 1200 "$qa/$op.log"; exit 1; }
echo "$name $op OK"
