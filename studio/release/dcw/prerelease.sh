#!/bin/bash
# Only a maintainer's annotated tag may select a successful branch run.
set -euo pipefail
tag=studio-v0.2.0-alpha
repo=aljoni/gastronomica
branch=release/studio-dcw-0.2.0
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
  .head_repository.full_name==$repo and .path==".github/workflows/studio-dcw.yml" and
  .status=="completed" and .conclusion=="success"' qualification.json
gh api "$api/actions/runs/$run/jobs?filter=latest" > jobs.json
mkdir delivery
for system in macos windows linux; do
  jq -e --arg name "Native $system" 'any(.jobs[]; .name==$name and .conclusion=="success")' jobs.json
  gh run download "$run" -n "dcw-pack-$system" -D "inputs/$system"
  (cd "inputs/$system" && sha256sum --strict --check SHA256SUMS)
done
cmp inputs/{linux,windows}/Composing-a-Kitchen-Projects.zip
cp inputs/macos/Gastronomica-Studio-0.2.0-alpha-macos-arm64.zip delivery/
cp inputs/windows/Gastronomica-Studio-0.2.0-alpha-windows-x86_64.zip delivery/
cp inputs/linux/Gastronomica-Studio-0.2.0-alpha-linux-x86_64.tar.gz delivery/
cp inputs/linux/Composing-a-Kitchen-Projects.zip delivery/
src=OpenJDK21U-jdk-sources_21.0.13.1_2.tar.gz
gh release download studio-v0.1.7 -p "$src" -D delivery
echo "427e3eaec042f61c93258b5a42c86f3ddbad45a2ba95132dd4a3e3c07414bc8c  delivery/$src" | sha256sum --check
(cd delivery && export LC_ALL=C && sha256sum *.zip *.tar.gz | sort -k2 > SHA256SUMS && sha256sum -c SHA256SUMS)
echo "$pin  delivery/SHA256SUMS" | sha256sum --check
cp studio/release/dcw/RELEASE.md notes.md
printf '\n[Native qualification run](https://github.com/%s/actions/runs/%s) · [Source commit](https://github.com/%s/commit/%s)\n' "$repo" "$run" "$repo" "$GITHUB_SHA" >> notes.md
# Create only. Never edit, delete or overwrite another release or asset.
gh release create "$tag" --verify-tag --prerelease --latest=false \
  --title 'Gastronomica Studio 0.2.0-alpha — The Digital Culinary Workstation' \
  --notes-file notes.md delivery/*
