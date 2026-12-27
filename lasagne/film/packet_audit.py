"""Check publication candidates against their original 4K60 MP4s, compressed stream by stream."""
import argparse, hashlib, json, subprocess
from pathlib import Path

def digest(lines):
    h=hashlib.sha256()
    for line in lines:
        h.update(line)
    return h.hexdigest()

def audit(path):
    # Stream sequentially through the demuxer. Requires a fast-start MP4.
    streams=[[],[]]
    filehash=hashlib.sha256()
    import threading
    with subprocess.Popen(['ffprobe','-v','error','-show_packets','-show_data_hash','sha256',
                 '-show_entries','packet=stream_index,pts,dts,duration,size,data_hash',
                 '-of','compact=p=0','pipe:0'],stdin=subprocess.PIPE,stdout=subprocess.PIPE) as p:
        def source():
            with path.open('rb') as movie,p.stdin as dst:
                for data in iter(lambda:movie.read(1<<20), b''):
                    filehash.update(data)
                    dst.write(data)
        feed=threading.Thread(target=source)
        feed.start()
        for line in p.stdout:
            if not line.startswith(b'stream_index=') or b'data_hash=SHA256:' not in line:
                raise RuntimeError('Unknown packet format')
            stream=int(line.split(b'|')[0].split(b'=')[1])
            streams[stream].append(line)
        feed.join()
        if p.wait():raise RuntimeError('ffprobe failed')
    video,audio=streams
    if len(video)!=54000 or len(audio)!=42189:raise ValueError('Wrong packet count')
    for i,line in enumerate(video):
        if not line.startswith(f'stream_index=0|pts={1000*i}|dts={1000*i}|duration=1000|'.encode()):
            raise ValueError(f'Picture at frame {i}')
    return dict(name=path.name,sha256=filehash.hexdigest(),bytes=path.stat().st_size,
                videoPackets=len(video),audioPackets=len(audio),audio=digest(audio),
                before=digest(video[:31200]),patched=digest(video[31200:33600]),
                after=digest(video[33600:52800]),credits=digest(video[52800:]))

def require(b,reason):
    if not b:raise ValueError(reason)
def main(first,revision,out,original_only=False):
    if original_only and any((folder/'musical'/'Scored.wav').exists() or
                             any((folder/'musical').glob('*.mp4'))
                             for folder in (first,revision)):
        raise ValueError('A scored edition is present. Run the paired audit.')
    out.mkdir()
    data={}
    for kind in (('original',) if original_only else ('musical','original')):
        for name,root in [('provisional',first),('revised',revision)]:
            path,=(root/kind).glob('The-Art-of-Lasagne*-4K60.mp4')
            report=audit(path)
            key=kind+'-'+name
            data[key]=report
            (out/(key+'.json')).write_text(json.dumps(report,indent=2)+'\n')
            print(key,report['sha256'],flush=True)
        old,new=[data[kind+'-'+name] for name in ('provisional','revised')]
        for k in ['audio','before','after','credits']:
            require(old[k]==new[k],kind+' changed '+k)
        require(old['patched']!=new['patched'],'Missing graph change')
        print('PASS',kind,'unchanged audio, credits and picture outside segment 13',flush=True)
    if original_only:
        print('Cooking audio only. No musical edition or cross-edition comparison.')
        return
    a,b=data['musical-revised'],data['original-revised']
    for k in ['before','patched','after']:
        require(a[k]==b[k],k+' mismatch between editions')
    require(a['credits']!=b['credits'] and a['audio']!=b['audio'],'Missing alternative score or credits')
    print('PASS same first 52,800 picture packets across revised editions, separate music and credit sections')
if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('first','revision','out'):
        parser.add_argument(name,type=Path)
    parser.add_argument('--original-only',action='store_true',
                        help='Check the music-free film when no recordings were used')
    main(**vars(parser.parse_args()))
