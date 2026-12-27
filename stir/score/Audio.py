"""Offline stereo edit from the checked local recordings and recorded kitchen events."""
import argparse
import csv
import hashlib
import json
import pathlib
import re
import subprocess
import tempfile

import numpy as np

Path = pathlib.Path
RATE = 48000
BLOCK = 800
WORKS = {
    "mince": (120, 3, "1d671bda8bafc57a0c5944600e1fe1e87daab87bdb031708b0bf1e474ddcbdbf",
              "5abd2606486752246e3d6ca57f10cd52577b97cfa8f79b00a8542299691f9998"),
    "egg": (112, 4, "d46a8b8b983dd1d14bdee5750352c6a6ff110e4116f9ae5da137d1facf62105f",
            "6ae95a09e085a0d3237ebe2de03cae707baee0f1d78d961e8f4da1e07559505c"),
}


def require(ok, description):
    if not ok:
        raise ValueError(description)


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def decode(path, piano=False):
    filters = []
    if piano:
        filters = ["-af", "aresample=48000:resampler=swr:osf=dbl:tsf=dblp:filter_size=128:"
                   "phase_shift=12:exact_rational=1:cutoff=0.97:filter_type=kaiser:kaiser_beta=12"]
    else:
        track, = json.loads(subprocess.check_output([
            "ffprobe", "-v", "error", "-show_streams", "-of", "json", path]))["streams"]
        require(track["sample_rate"] == "48000" and track["channels"] == 2
                and track["codec_name"] == "pcm_s24le", "Expected original stereo PCM24")
    raw = subprocess.check_output(["ffmpeg", "-v", "error", "-nostdin", "-xerror", "-i", path,
                                   "-map", "0:a:0", *filters, "-f", "f64le", "-"])
    return np.frombuffer(raw, "<f8").reshape((-1, 2))


def levels(signal):
    result = subprocess.run(["ffmpeg", "-nostdin", "-hide_banner", "-nostats",
                             "-f", "f64le", "-ar", "48000", "-ac", "2", "-i", "pipe:0",
                             "-af", "ebur128=peak=true:framelog=verbose", "-f", "null", "-"],
                            input=signal.astype("<f8", copy=False).tobytes(), capture_output=True, check=True)
    tail = result.stderr.decode().split("Summary:")[-1]
    return {label: float(re.search(r"^\s*"+key+r":\s*([-\d.]+)", tail, re.M)[1])
            for label, key in (("LUFS","I"), ("rangeLU","LRA"), ("dBTP","Peak"))}


def db(x):
    return float(20*np.log10(max(1e-12,x)))


def rms(x):
    return db(np.sqrt(np.mean(x*x)))


def curve(length, points):
    gain = np.zeros(length)
    require(points[0][0]==0 and points[-1][0]*RATE==length, "Incomplete automation")
    for (t0,g0),(t1,g1) in zip(points, points[1:]):
        i,j = round(t0*RATE),round(t1*RATE)
        require(i<j, "Unordered automation")
        gain[i:j] = g0+(g1-g0)*0.5*(1-np.cos(np.arange(j-i)*np.pi/(j-i)))
    return (10**(gain/20))[:,None]


def rows(path):
    with path.open(encoding="utf-8") as fd:
        return list(csv.DictReader(fd))


def splice(study, studio, film, generated, audio):
    old = rows(film/f"edit-{study}.csv")
    timeline = rows(studio/f"edit-{study}.csv")
    mapping = [int(x["original"]) for x in timeline]
    require(len(audio)==len(old)*BLOCK and len(generated)==len(timeline)*BLOCK, "Duration mismatch")
    require([i for i in mapping if i>=0]==list(range(78*60)), "Expected complete original pre-credit sequence")
    chunks = []
    for i, (a,index) in enumerate(zip(timeline,mapping)):
        require(int(a["frame"])==i and -1<=index<len(old), "Invalid frame number")
        if index>=0:
            b=old[index]
            require(a["src"]==b["src"] and all(abs(float(a[k])-float(b[k]))<1e-6 for k in
                                                 ("tick","yaw","x","z","send")), f"Edited cue at {i}")
        if not i or (index<0)!=(mapping[i-1]<0) or index>=0 and mapping[i-1]+1!=index:
            chunks.append([i,i,index])
        chunks[-1][1]=i+1
    # New procedural synthesis covers the whole timeline. It provides the
    # insert plus handles at neighbouring cut points without borrowing time.
    kitchen = generated.copy()
    handle = 4800
    for first,end,source in chunks:
        if source < 0:
            continue
        a,b = first*BLOCK,end*BLOCK
        require(b-a >= 2*handle, "Clip shorter than transition")
        kitchen[a:b] = audio[source*BLOCK:source*BLOCK+b-a]
        for cut,lo,hi,reverse in ((a,a,a+handle,False),(b,b-handle,b,True)):
            if cut==0 or cut==len(kitchen):
                continue
            x,y = kitchen[lo:hi],generated[lo:hi]
            # Equal-power overlap, with correction for correlated signals
            # (particularly the first, exactly shared room tones).
            corr = np.sum(x*y)/max(1e-16,np.sqrt(np.sum(x*x)*np.sum(y*y)))
            phase = np.linspace(0, np.pi/2,handle)[:,None]
            if reverse:
                phase = phase[::-1]
            s,c = np.sin(phase),np.cos(phase)
            kitchen[lo:hi] = (s*x+c*y)/np.sqrt(1+2*s*c*np.clip(corr,0,1))
    return kitchen,chunks


def cook(study, studio, film, original, destination):
    with tempfile.TemporaryDirectory(prefix="kitchen-",dir=destination) as temp:
        scratch=Path(temp)
        timeline=f"edit-{study}.csv"
        (scratch/timeline).symlink_to((studio/timeline).resolve())
        (scratch/"states").symlink_to((film/"states").resolve())
        subprocess.run(["bash",film/"sound/render.sh",study,scratch],check=True)
        base=film/f"sound/{study}-qa.txt"
        fresh=scratch/f"sound/{study}-qa.txt"
        report=fresh.read_text()
        def trim(p):
            return float(re.search(r"Static gain ([+-]\d+\.\d+) dB",p.read_text())[1])
        require(sha(original) in base.read_text(),"Stale dry report")
        gain=round(trim(base)-trim(fresh),1)
        synth=scratch/f"sound/{study}.wav"
        require(sha(synth) in report,"Stale insert report")
        generated=decode(synth)*10**(gain/20)
        kitchen,chunks=splice(study,studio,film,generated,decode(original))
        return kitchen,chunks,gain,report


def mix(study, studio, film, flac, destination):
    seconds,offset,hash_flac,hash_dry=WORKS[study]
    n=seconds*RATE
    offset*=RATE
    original=film/f"sound/{study}.wav"
    require(sha(flac)==hash_flac and sha(original)==hash_dry,"Unexpected source hash")
    destination.mkdir(parents=True,exist_ok=True)
    output=destination/f"{study}.wav"
    require(not output.exists(),"Choose a fresh output directory")
    piano_src=decode(flac,True)
    require(abs(2*len(piano_src)-(11184640 if study=="mince" else 10314767))<=1,"Resampling length")
    music=np.zeros((n,2))
    end=offset+len(piano_src)
    require(end<=n,"Music overrun")
    music[offset:end]=piano_src
    length=int(.065*RATE)
    fade=(.5-.5*np.cos(np.linspace(0,np.pi,length)))[:,None]
    music[offset:offset+length]*=fade
    music[end-length:end]*=fade[::-1]
    kitchen,chunks,gain,report=cook(study,studio,film,original,destination)
    print("Source chunks",chunks)
    require(len(kitchen)==n,"Picture duration")
    p,k=automation(study)
    music*=curve(n,p)
    kitchen*=curve(n,k)
    raw=music+kitchen
    m=levels(raw)
    trim=round(min(-18.5-m["LUFS"],-2.2-m["dBTP"]),2)
    factor=10**(trim/20)
    raw*=factor
    require(np.max(np.abs(raw))<1,"Peak overrun")
    subprocess.run(["ffmpeg","-nostdin","-v","error","-n","-f","f64le","-ar","48000","-ac","2",
                    "-i","pipe:0","-af","aresample=osf=s32:output_sample_bits=24:dither_method=triangular",
                    "-c:a","pcm_s24le","-map_metadata","-1","-bitexact",output],
                   input=raw.astype("<f8",copy=False).tobytes(),check=True)
    actual=decode(output)
    require(len(actual)==n and np.max(np.abs(actual-raw))<3e-7,"Quantization check failed")
    music*=factor
    kitchen*=factor
    measurements={tag:levels(x) for tag,x in (("piano",music),("kitchen",kitchen),("mix",actual))}
    for key,m in measurements.items():
        print(study,key,m)
    require(measurements["mix"]["dBTP"] <= -2.0,"Master headroom")
    with (destination/f"{study}-cues.csv").open("w") as fd:
        out=csv.writer(fd,lineterminator="\n")
        out.writerow(["second","pianoRMSdBFS","kitchenRMSdBFS","mixRMSdBFS","mixPeakdBFS"])
        for s in range(seconds):
            t=slice(s*RATE,(s+1)*RATE)
            out.writerow([s,*[round(v,2) for v in (rms(music[t]),rms(kitchen[t]),rms(actual[t]),
                                                      db(np.abs(actual[t]).max()))]])
    info=dict(study=study,frameRate=60,rate=RATE,samples=n,offset=offset,pianoLength=end-offset,
              sourceSHA256=hash_flac,originalKitchenSHA256=hash_dry,
              resampledPerformanceFirst=offset,resampledPerformanceEndExclusive=end,
              chunksFirstEndExclusiveSource=chunks,insertTrimDB=gain,masterTrimDB=trim,
              pianoDB=p,kitchenDB=k,measurements=measurements,mixSHA256=sha(output))
    (destination/f"{study}-audio.json").write_text(json.dumps(info,indent=2)+"\n")
    (destination/f"{study}-insert-qa.txt").write_text(report)


def automation(study):
    # Faders are in dB, on the presentation clock. Preserve the recording’s
    # rubato and decays. Give the first strokes space before broad frying.
    if study=="mince":
        piano=[(0,0),(10,0),(13,-1.5),(20,-1.5),(25,0),(31,0),(36,1.25),
               (48,1.25),(53,0),(59,0),(64,-.65),(77,-.65),(84,0),(89,.6),
               (98,.6),(103,0),(108,-.8),(113,-.8),(116,0),(120,0)]
        kitchen=[(0,7),(3,7),(5,1),(10,1),(12,8),(16,8),(20,7),(23,3),
                 (25,1),(26,-5),(28,-6.5),(31,-7),(36,-6.5),(39,-9),(49,-9),
                 (51,-10),(55,-9),(58,-8),(62,-8),(66,-9),(69,-9),(71,-10.5),
                 (75,-9),(81,-9),(83,-6),(87,-6),(89,-3),(95,-3),(98,-5),
                 (102,-5),(104,-7.5),(108,-7.5),(110,-8),(115,-10),(118,-21),(120,-28)]
    else:
        piano=[(0,1.5),(6,1.5),(10,0),(12,-1),(20,-1),(24,0),(30,0),(36,.6),
               (39,1.5),(43,1.5),(48,0),(50,-1.2),(53,-.4),(60,.4),(64,.4),
               (67,0),(71,-1.5),(75,-1.5),(78,0),(91,0),(95,1),(101,1),(105,0),(112,0)]
        kitchen=[(0,5),(4,5),(6,0),(10,0),(12,6),(17,6),(21,4),(25,2),
                 (26,-4),(29,-6),(32,-6),(36,-8),(38,-13),(41,-14),(43,-12),
                 (47,-10),(50,-9),(53,-11),(56,-8),(57,-8),(59,-12),(62,-12),
                 (64,-11),(68,-10),(71,-9),(74,-10),(76,-8),(81,-9),(83,-6),
                 (88,-6),(91,-9),(95,-10),(98,-13),(101,-16),(104,-13),
                 (106.5,-11),(109,-23),(112,-32)]
    return piano,kitchen


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("study",choices=list(WORKS))
    parser.add_argument("flac",type=Path)
    parser.add_argument("studio",type=Path)
    parser.add_argument("destination",type=Path)
    args=parser.parse_args()
    mix(args.study,args.studio,Path(__file__).resolve().parents[1]/"film",args.flac,args.destination)
