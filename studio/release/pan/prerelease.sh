#!/bin/bash
# Only a maintainer's annotated tag may select a successful branch run.
set -euo pipefail
tag=studio-v0.3.0-alpha
repo=aljoni/gastronomica
branch=release/studio-0.3.0-qualification
[[ "$GITHUB_REPOSITORY" = "$repo" && "$GITHUB_REF" = "refs/tags/$tag" ]]
[[ "$(git rev-parse HEAD)" = "$GITHUB_SHA" ]]
export GH_REPO="$repo"
api="repos/$repo"
obj=$(gh api "$api/git/ref/tags/$tag" --jq 'select(.object.type=="tag")|.object.sha')
[[ "$obj" =~ ^[0-9a-f]{40}$ ]]
gh api "$api/git/tags/$obj" > annotated.json
[[ "$(jq -r .object.sha annotated.json)" = "$GITHUB_SHA" ]]
run=$(jq -r .message annotated.json | sed -nE 's/^Qualification: ([0-9]+)$/\1/p')
pin=$(jq -r .message annotated.json | sed -nE 's/^Manifest: ([0-9a-f]{64})$/\1/p')
[[ "$run" =~ ^[0-9]+$ && "$pin" =~ ^[0-9a-f]{64}$ ]]
gh api "$api/actions/runs/$run" > qualification.json
jq -e --arg sha "$GITHUB_SHA" --arg ref "$branch" --arg repo "$repo" '
  .head_sha==$sha and .head_branch==$ref and .event=="push" and
  .head_repository.full_name==$repo and .path==".github/workflows/studio-pan.yml" and
  .status=="completed" and .conclusion=="success"' qualification.json
gh api "$api/actions/runs/$run/jobs?filter=latest" > jobs.json
mkdir delivery

for name in 'Assemble pinned packages' 'Native macos' 'Native linux' 'Native arm64' 'Native windows'; do
  jq -e --arg name "$name" 'any(.jobs[]; .name==$name and .conclusion=="success")' jobs.json
done
gh run download "$run" -n pan-verified-inputs -D delivery
cmp studio/release/pan/SHA256SUMS delivery/SHA256SUMS
echo "$pin  delivery/SHA256SUMS" | sha256sum --check
src=OpenJDK21U-jdk-sources_21.0.13.1_2.tar.gz
gh release download studio-v0.1.7 -p "$src" -D delivery
(cd delivery && sha256sum --strict --check SHA256SUMS)
mapfile -t assets < <(awk '{print "delivery/" $2}' studio/release/pan/SHA256SUMS)
[[ "${#assets[@]}" == 5 ]]
cp studio/release/pan/RELEASE.md notes.md
printf '\n[Native qualification run](https://github.com/%s/actions/runs/%s) · [Source commit](https://github.com/%s/commit/%s)\n' "$repo" "$run" "$repo" "$GITHUB_SHA" >> notes.md
# Create only. Never edit, delete or overwrite another release or asset.
gh release create "$tag" --verify-tag --prerelease --latest=false \
  --title 'Gastronomica Studio 0.3.0-alpha — Into the Frying Pan' \
  --notes-file notes.md delivery/SHA256SUMS "${assets[@]}"
