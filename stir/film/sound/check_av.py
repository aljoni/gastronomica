"""Audit a final UHD movie against its exact sound reference. See Sound.md."""
import argparse
import csv
from fractions import Fraction
import json
from pathlib import Path
import subprocess as sp
import time

import numpy as np

from finish import measure, sha


def require(ok, message):
    if not ok:
        raise ValueError(message)


def decode_pcm(path):
    raw = sp.check_output(["ffmpeg", "-nostdin", "-v", "error", "-xerror",
                           "-i", path, "-map", "0:a:0", "-f", "f32le", "-"])
    x = np.frombuffer(raw, dtype="<f4").reshape((-1, 2))
    require(np.isfinite(x).all() and np.max(np.abs(x)) < 1, "Invalid or clipped PCM")
    return x


def streams(path):
    info = sp.check_output(["ffprobe", "-v", "error", "-show_streams", "-of", "json", path])
    return json.loads(info)["streams"]


def stereo(a, codec):
    require(a["codec_name"] == codec and a["channels"] == 2 and a["sample_rate"] == "48000",
            f"Expected {codec} 48 kHz stereo")
    require(Fraction(a.get("start_time", "0")) == 0, "Unexpected track offset")
    frames = a["duration_ts"] * Fraction(a["time_base"]) * 48000
    require(frames.denominator == 1, "Audio duration is fractional in samples")
    return int(frames)


def video(movie, mov, v, count):
    item = ("prores", "HQ", "yuv422p10le") if mov else ("h264", "High", "yuv420p")
    require(tuple(v[k] for k in ("codec_name","profile","pix_fmt")) == item,
            "Video profile or format mismatch")
    require((v["width"], v["height"]) == (3840,2160), "Expected UHD picture")
    require(all(v.get(k) == "bt709" for k in ("color_space","color_transfer","color_primaries")),
            "Expected BT.709")
    require(v.get("field_order") == "progressive" and v.get("color_range") == "tv",
            "Check field order and levels")
    require(v["r_frame_rate"] == v["avg_frame_rate"] == "60/1", "Expected exact 60 fps")
    tb = Fraction(v["time_base"])
    require(int(v["nb_frames"]) == count and v["duration_ts"]*tb == Fraction(count,60),
            "Picture duration disagrees with WAV")
    pts = sp.check_output(["ffprobe","-v","error","-select_streams","v","-show_entries",
                           "packet=pts,duration","-of","csv=p=0",movie])
    entries = sorted(tuple(map(int, l.split(b",")[:2])) for l in pts.splitlines() if l)
    require(len(entries) == count, "Video packet count")
    for i,(ts,length) in enumerate(entries):
        require(ts*tb == Fraction(i,60) and length*tb == Fraction(1,60), f"PTS at {i}")
    return {k: v[k] for k in ("codec_name","profile","pix_fmt","width","height","avg_frame_rate",
                               "color_space","color_transfer","color_primaries","field_order",
                               "color_range","nb_frames","duration","bit_rate")}


def alignment(reference, actual):
    # One-second windows in each channel, with the alignment test gated above
    # quiet room tone to avoid noise-dominated peaks in near-silent AAC frames.
    records = []
    for start in range(0, len(reference), 48000):
        for channel in range(2):
            x = reference[start:start+48000, channel].astype("float64")
            y = actual[start:start+48000, channel].astype("float64")
            level = 10*np.log10(max(np.mean(x*x),1e-16))
            rms = 10*np.log10(max(np.mean(y*y),1e-16))
            row = dict(startSecond=start//48000, channel=channel,
                       sourceRMSdBFS=round(level,3), decodedRMSdBFS=round(rms,3))
            if level >= -55 and len(x) >= 12000:
                cross = np.fft.irfft(np.fft.rfft(x)*np.conj(np.fft.rfft(y)), n=len(x))
                lag = int(np.argmax(cross))
                if lag > len(x)//2:
                    lag -= len(x)
                coef = float(cross[0]/max(1e-9, np.sqrt((x*x).sum()*(y*y).sum())))
                require(abs(lag)<=1 and coef>0.96, f"Audio shift at {start}, ch {channel}: {lag}, {coef}")
                row.update(lagSamples=lag, correlation=round(coef,7))
            records.append(row)
    active = [r for r in records if "lagSamples" in r]
    require(active, "No active audio to correlate")
    return dict(windows=records, activeWindows=len(active),
                minCorrelation=min(r["correlation"] for r in active),
                maxLagSamples=max(abs(r["lagSamples"]) for r in active))


def fades(movie, path, count):
    # Seek explicitly to the first and last 90-frame spans and reduce the
    # luminance plane to grayscale. Level means here are screen-space checks.
    n = min(90, count//2)
    readings = []
    for first in [0, count-n]:
        raw = sp.check_output(["ffmpeg","-v","error","-nostdin","-xerror","-ss",f"{first/60:.9f}",
                               "-i",movie,"-map","0:v:0","-frames:v",str(n),"-vf",
                               "scale=64:36:flags=area,format=gray","-f","rawvideo","-"])
        luma = np.frombuffer(raw, np.uint8).reshape(n,-1).mean(axis=1)/255
        readings.extend((first+i,float(x)) for i,x in enumerate(luma))
    with path.open("w", newline="") as f:
        writer = csv.writer(f)
        writer.writerow(["frame","relativeGrayMean"])
        writer.writerows(readings)
    start, end = readings[0][1], readings[-1][1]
    a, b = max(x for i,x in readings[:n]), max(x for i,x in readings[n:])
    require(start < .02 and end < .02 and a > start+.01 and b > end+.01, "Inspect video fades")
    return dict(first=start, last=end, introMax=a, outroMax=b, framesPerEnd=n)


def pictures(movie, path, count):
    sp.run(["ffmpeg","-loglevel","error","-nostdin","-xerror","-y","-hwaccel","videotoolbox",
            "-i",movie,"-map","0:v:0","-fps_mode","passthrough","-f","framehash",
            "-hash","murmur3",path], check=True)
    decoded = [line.split(",") for line in path.read_text().splitlines() if not line.startswith("#")]
    require(len(decoded)==count and all(int(row[2])==i for i,row in enumerate(decoded)),
            "Decoded frame count or sequence mismatch")
    hashes = [row[-1].strip() for row in decoded]
    repeats = [i for i in range(1,count) if hashes[i]==hashes[i-1]]
    return dict(decoded=count, distinct=len(set(hashes)), adjacentRepeats=repeats)


def audit(wav, movie, folder):
    started = time.monotonic()
    folder.mkdir(exist_ok=True, parents=True)
    mov = movie.suffix.lower() == ".mov"
    require(mov or movie.suffix.lower()==".mp4", "Expected .mov or .mp4")
    wav_track, = streams(wav)
    n = stereo(wav_track,"pcm_s24le")
    require(n % 800 == 0 and n >= 144000, "Expected whole picture frames, at least three seconds")
    count = n//800
    v,a = streams(movie)
    require(stereo(a,"pcm_s24le" if mov else "aac")==n, "Audio metadata duration")
    report = {"movie":movie.name,"bytes":movie.stat().st_size,
              "ffmpeg":sp.check_output(["ffmpeg","-version"],text=True).splitlines()[0],
              "picture":video(movie,mov,v,count), "wavSHA256":sha(wav)}
    print(movie.name, count, "video packet durations and timestamps passed.", flush=True)
    ref, b = decode_pcm(wav), decode_pcm(movie)
    require(len(ref)==len(b)==n, f"Expected {n} decoded stereo frames. Got {len(b)}")
    equal = bool(np.array_equal(ref,b))
    require(not mov or equal, "ProRes PCM differs from WAV")
    levels = measure(["-i",movie,"-map","0:a:0"])
    require(levels[2] <= -1, "True peak exceeded -1 dBTP")
    audit = alignment(ref,b)
    for name, buf in (("start",b[:2400]),("end",b[-2400:])):
        rms = float(10*np.log10(max(1e-15, np.mean(buf**2))))
        require(rms < -40, f"Inspect {name} audio fade")
        audit[name+"50msRMSdBFS"]=round(rms,3)
    report["sound"]=dict(codec=a["codec_name"], rate=48000, channels=2, samplesPerChannel=n,
                         equalToWav=equal, samplePeak=float(np.max(np.abs(b))),
                         LUFS=levels[0], rangeLU=levels[1], dBTP=levels[2], **audit)
    print(n, "stereo frames. Integrated LUFS, LRA, dBTP", levels,
          "Max abs delay in samples",audit["maxLagSamples"],"Min correlation",audit["minCorrelation"],
          flush=True)
    report["fades"]=fades(movie,folder/(movie.name+".fades.csv"),count)
    imgs = pictures(movie,folder/(movie.name+".framehash"),count)
    report["frames"]=imgs
    report["elapsedSeconds"]=round(time.monotonic()-started,3)
    (folder/(movie.name+".json")).write_text(json.dumps(report,indent=2)+"\n")
    print("PASS",movie.name, count, "pictures decoded. First adjacent repeat indices",
          imgs["adjacentRepeats"][:16],"Elapsed s",report["elapsedSeconds"],flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("reference",type=Path)
    parser.add_argument("movie",type=Path)
    parser.add_argument("evidence",type=Path)
    args = parser.parse_args()
    audit(args.reference,args.movie,args.evidence)
