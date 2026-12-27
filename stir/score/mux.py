"""Conform existing packets to the EDL. No picture filtering in the master."""
import csv, json, subprocess as sp, sys
from pathlib import Path

cmd, name, src, studio, mix, dest, audit = sys.argv[1:]
src, studio, mix, dest, audit = map(Path,[src,studio,mix,dest,audit])
audit.mkdir(exist_ok=True, parents=True)
title,credit,frames = {
    'mince':('Breaking Apart','J. S. Bach, Goldberg Variations BWV 988, Variation 8. Kimiko Ishizaka / Open Goldberg Variations / CC0 1.0 Universal.',7200),
    'egg':('The Art of Scrambling','Frédéric Chopin, Waltz in D-flat major, Op. 64, No. 1. Olga Gurevich / Musopen, Set Chopin Free / public domain worldwide.',6720)
}[name]
base=title.replace(' ','-')
original=src/(base+'-4K60-Master.mov')
inserts=dest/'.picture/inserts.mov'
movie=dest/(base+'-Musical-4K60-Master.mov')
delivery=dest/(base+'-Musical-4K60.mp4')
wav=mix/(name+'.wav')
common=['ffmpeg','-nostdin','-n','-hide_banner','-xerror','-stats_period','25']
tags=['-map_metadata','-1','-map_chapters','-1','-metadata','title=Gastronomica — '+title+' | Musical Edition',
      '-metadata','artist=Alex Nicholson','-metadata','comment='+credit+' Experimental simulation, no food safety assessment. AI assistance from ChatGPT and OpenAI Codex.',
      '-color_range','tv','-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709','-video_track_timescale','60000']
edl=list(csv.DictReader((studio/f'edit-{name}.csv').open()))
originals=[int(r['original']) for r in edl]
assert len(edl)==frames and [x for x in originals if x>=0]==list(range(4680))
spans=[]
at=0
for i,x in enumerate(originals):
    which=int(x<0)
    if which:
        x=at
        at+=1
    if not spans or spans[-1][0]!=which or x!=spans[-1][2]:
        spans.append([which,x,x])
    spans[-1][2]+=1

def finish(args,target):
    assert not target.exists()
    tmp=target.with_name('writing-'+target.name)
    sp.run(common+args+tags+[tmp],check=True)
    v,a=json.loads(sp.check_output(['ffprobe','-v','error','-show_streams','-of','json',tmp]))['streams']
    assert int(v['nb_frames'])==frames and v['avg_frame_rate']=='60/1' and int(a['duration_ts'])==800*frames,(v,a)
    tmp.rename(target)

if cmd=='master':
    temp=dest/('.picture/conform-'+base+'.mov')
    assert not movie.exists() and not temp.exists()
    order=''.join(f"{j} {k}\n" for j,start,end in spans for k in range(start,end))
    sp.run([studio/'cache/weave',original,inserts,wav,temp,tags[5][6:],tags[9][8:],audit/'packet-sha256.csv',str(frames)],
           check=True,text=True,input=order)
    v,a=json.loads(sp.check_output(['ffprobe','-v','error','-show_streams','-of','json',temp]))['streams']
    assert int(v['nb_frames'])==frames and v['avg_frame_rate']=='60/1' and int(a['duration_ts'])==800*frames,(v,a)
    temp.rename(movie)
elif cmd=='delivery':
    finish(['-hwaccel','videotoolbox','-i',movie,'-map','0:v:0','-map','0:a:0','-fps_mode','passthrough',
            '-c:v','h264_videotoolbox','-profile:v','high','-level:v','5.2','-pix_fmt','nv12','-coder','cabac','-g','120',
            '-b:v','96M','-maxrate','135M','-bufsize','170M','-c:a','aac','-ar','48000','-ac','2','-b:a','320k',
            '-movflags','+faststart+write_colr'],delivery)
elif cmd=='verify':
    def packets(p):
        raw=sp.check_output(['ffmpeg','-nostdin','-xerror','-v','error','-i',p,'-map','0:v:0','-c:v','copy',
                             '-f','framehash','-hash','sha256','-'],text=True)
        return [s.split(',')[-1].strip() for s in raw.splitlines() if not s.startswith('#')]
    expected=list(csv.DictReader((audit/'packet-sha256.csv').open()))
    merged=packets(movie)
    assert len(merged)==len(expected)==frames
    index=0
    for j,start,end in spans:
        for k in range(start,end):
            row=expected[index]
            assert row==dict(frame=str(index),reel=['original','insert'][j],packet=str(k),matchingSHA256=merged[index]),index
            index+=1
    print(f'PASS. {index} packets compared. 4680 original, {at} new, 0 mismatches.')
else:
    raise ValueError(cmd)
