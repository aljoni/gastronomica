"""Check every PTS and decode every luma frame in a bounded-memory stream."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys

import numpy as np


def check(movie):
    command = ["ffprobe", "-v", "error", "-show_entries",
               "stream=codec_name,width,height,r_frame_rate,avg_frame_rate,pix_fmt,profile,"
               "color_primaries,color_transfer,color_space,duration,nb_frames:packet=pts_time,"
               "duration_time", "-of", "json", str(movie)]
    metadata = json.loads(subprocess.check_output(command))
    if len(metadata["streams"]) != 1:
        raise ValueError("Expected only one video track")
    source = metadata["streams"][0]
    attrs = dict(codec_name="prores", width=3840, height=2160, pix_fmt="yuv422p10le",
                 profile="HQ", r_frame_rate="24/1", avg_frame_rate="24/1",
                 color_primaries="bt709", color_space="bt709", color_transfer="bt709",
                 nb_frames="456")
    if movie.suffix.lower()=='.mp4':
        attrs.update(codec_name="hevc", pix_fmt="yuv420p10le",profile="Main 10")
    for key, value in attrs.items():
        if source[key] != value:
            raise ValueError((key, source[key], value))
    if float(source["duration"]) != 19 or len(metadata["packets"]) != 456:
        raise ValueError("Duration or packet count")
    for index, packet in enumerate(sorted(metadata["packets"],key=lambda p:float(p["pts_time"]))):
        if (abs(float(packet["pts_time"]) - index/24) > 1e-6 or
                abs(float(packet["duration_time"]) - 1/24) > 1e-6):
            raise ValueError(("Frame timing", index))

    # Average changes diagnose cuts or unintended flashes, without treating
    # similar adjacent frames as samples of an evolving experiment.
    command = ["ffmpeg", "-v", "error", "-xerror", "-threads", "2", "-i", str(movie),
               "-filter_threads", "1", "-vf", "extractplanes=y,scale=960:540:flags=area",
               "-pix_fmt", "gray16le", "-f", "rawvideo", "pipe:1"]
    previous = None
    means, changes = [], []
    with subprocess.Popen(command, stdout=subprocess.PIPE) as proc:
        for frame in range(456):
            raw = proc.stdout.read(960 * 540 * 2)
            data = np.frombuffer(raw, dtype="<u2").reshape(540, 960).astype(np.float32)
            means.append(float(data.mean()) / 257)
            if previous is not None:
                changes.append(float(np.abs(previous - data).mean()) / 257)
            previous = data
        if proc.stdout.read(1) or proc.wait() != 0:
            raise ValueError("Unexpected count or decode error")
    if min(changes) <= 0:
        raise ValueError("Duplicated adjacent luma frame")
    with movie.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    print(json.dumps({"sha256": digest, "bytes": movie.stat().st_size, "stream": source,
                      "unique_adjacent_transitions": len(changes),
                      "mean_luma_code_min_max": [min(means), max(means)],
                      "adjacent_mean_abs_change_min_max": [min(changes), max(changes)],
                      "maximum_abs_change_of_mean": float(np.max(np.abs(np.diff(means))))},
                     indent=2))


if __name__ == "__main__":
    check(Path(sys.argv[1]))
