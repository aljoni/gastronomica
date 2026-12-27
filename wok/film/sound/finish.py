"""Build Lab's offline wok audio and verify it before installing the mix."""

import hashlib
import json
import math
import os
from pathlib import Path
import re
import subprocess as sp
import sys
import tempfile


def measure(input_args):
    r = sp.run(["ffmpeg", "-nostdin", "-hide_banner", "-nostats", *input_args,
                "-af", "ebur128=peak=true:framelog=verbose", "-f", "null", "-"],
               capture_output=True, text=True, check=True)
    summary = r.stderr.split("Summary:")[-1]
    def db(label):
        m = re.search(r"^\s*" + label + r":\s*(-?[\d.]+)", summary, re.M)
        if not m or not math.isfinite(float(m.group(1))):
            raise ValueError("No measurable " + label + " in EBU meter\n" + summary)
        return float(m.group(1))
    return db("I"), db("LRA"), db("Peak")


def sha(p):
    h = hashlib.sha256()
    with p.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def compile_synth(synth):
    here = Path(__file__).resolve().parent
    lab = Path(os.getenv("LAB", here.parents[2] / "labs/macos"))
    dsp = lab / "Sources/FryingAudio.swift"
    sp.run(["xcrun", "swiftc", "-swift-version", "5", "-target", "arm64-apple-macos14.0",
            "-O", "-module-cache-path", synth.parent / "modules", dsp, here / "FilmSound.swift",
            "-o", synth], check=True)
    return dsp


def main():
    if len(sys.argv)!=2:
        raise SystemExit("Usage: STATES=states EDIT=edit.csv bash sound/render.sh /absolute/path/sound.wav")
    here=Path(__file__).resolve().parent
    timeline=Path(os.getenv("EDIT","edit.csv")).resolve()
    states=Path(os.getenv("STATES","states")).resolve()
    n=len(timeline.read_bytes().splitlines())-1
    mixpath=Path(sys.argv[1]).resolve()
    if mixpath.suffix.lower()!=".wav": raise ValueError("Specify a WAV output")
    reportpath=mixpath.with_name(mixpath.stem+"-qa.txt")
    if mixpath.exists() or reportpath.exists(): raise ValueError("Provide a fresh output path")
    out=mixpath.parent
    out.mkdir(exist_ok=True,parents=True)
    with tempfile.TemporaryDirectory(prefix=".render-", dir=out) as d:
        scratch = Path(d)
        synth, raw, mix = (scratch / part for part in ("synth", "dry.f32", mixpath.name))
        dsp = compile_synth(synth)
        cues = sp.check_output([synth, timeline, states, raw], text=True)
        if raw.stat().st_size != n*800*8:
            raise ValueError("PCM sample count differs from picture duration")
        inp = ["-f", "f32le", "-ar", "48000", "-ac", "2", "-i", raw]
        i, _, peak = measure(inp)
        gain = min(-18.5-i, -2.2-peak)
        if not -30 < gain < 30:
            raise ValueError("Unexpected gain. Check active pan and send controls.")
        sp.run(["ffmpeg", "-hide_banner", "-v", "error", "-nostdin", "-n", *inp,
                "-af", f"volume={gain:.4f}dB:precision=double,"
                       "aresample=osf=s32:output_sample_bits=24:dither_method=triangular",
                "-map_metadata", "-1",
                "-bitexact", "-c:a", "pcm_s24le", "-ar", "48000", "-ac", "2", mix], check=True)
        streams = json.loads(sp.check_output([
            "ffprobe", "-v", "error", "-show_streams", "-of", "json", mix]))["streams"]
        expected = dict(codec_name="pcm_s24le", time_base="1/48000", duration_ts=n*800,
                        sample_rate="48000", channels=2, bits_per_sample=24)
        if len(streams) != 1 or any(streams[0].get(k) != v for k,v in expected.items()):
            raise ValueError("Format check failed")
        integrated, spread, true_peak = measure(["-i", mix])
        if abs(integrated-(i+gain)) > 0.6 or true_peak > -2.0 or integrated < -35:
            raise ValueError("Unexpected measured mix levels. Check audio inputs.")
        lines = [
            "Breath of the Wok  /  Stereo sound verification", "",
            "Offline Lab FryingDSP and procedural handling effects, no music.",
            f"Input frames {n} at 60 fps. Verified {n*800} stereo samples at 48000 Hz, signed 24-bit PCM.",
            cues.rstrip(),
            f"Before trim {i:.1f} LUFS integrated, {peak:.1f} dBTP. Static gain {gain:+.1f} dB.",
            f"Master {integrated:.1f} LUFS integrated, {spread:.1f} LU range, {true_peak:.1f} dBTP.",
            sp.check_output(["ffmpeg", "-version"],text=True).splitlines()[0],
            sp.check_output(["xcrun","swiftc","--version"],text=True,stderr=sp.DEVNULL).splitlines()[0],
            "", "SHA-256"]
        sources = [states / (line.split()[0]+".csv") for line in cues.splitlines() if "moving blade frames" in line]
        for p in (timeline,*sources,dsp,here/"FilmSound.swift",
                  here/"finish.py",mix):
            lines.append(f"{sha(p)}  {p.name}")
        report = "\n".join(lines) + "\n"
        (scratch/"qa.txt").write_text(report)
        mix.rename(mixpath)
        (scratch/"qa.txt").rename(reportpath)
        print(report)


if __name__ == "__main__":
    main()
