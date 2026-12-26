#!/bin/bash
# Run from the repository root after labs/macos/tools/graphics.sh.
# A second gallery can supply the additional raw-steak view for a 0.3.0 installation.
set -euo pipefail
gallery="${1:-labs/macos/build/gallery}"
extra="${2:-$gallery}"
out=docs/media
mkdir -p "$out" build
capture() {
    local src="$gallery/$1.png"
    if [[ "$1" == '06-raw-steak' ]]; then src="$extra/$1.png"; fi
    sips -s format jpeg -s formatOptions 90 "$src" --out "$out/$2.jpg" >/dev/null
}
capture 03-raw egg-raw
capture 04-egg egg-set
capture 06-raw-steak steak-raw
capture 06-sear steak-seared
capture 07-inspect steak-temperature
capture 08-moisture steak-moisture
capture 09-section steak-section
capture 19-foam steak-butter
capture 22-strip-initial bacon-start
capture 24-strip-before before-turn
capture 25-strip-after after-turn
capture 26-strip-turn bacon-lift
capture 27-strip-support support
capture 29-strip-heat bacon-temperature
capture 31-strip-material bacon-material
capture 35-steak-curved steak-pool
python3 labs/macos/research/mechanics/report.py "$gallery" build/Findings.html
xcrun swiftc tools/CaptureReport.swift -o build/capture-report
build/capture-report strip build/Findings.html "$out/contact-report.png"
build/capture-report history labs/macos/research/results/index.html "$out/profile-report.png"
if [[ -n "${3:-}" ]]; then
    ffmpeg -v error -y -ss 10.5 -t 4 -i "$3" -an \
        -filter_complex 'fps=6,scale=544:-2:flags=lanczos,split[s][p];[p]palettegen=max_colors=128[pal];[s][pal]paletteuse=dither=none' \
        -loop 0 "$out/first-turn.gif"
fi
