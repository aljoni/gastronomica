"""Prepare the public prints without changing even one compressed scanline."""
from pathlib import Path
import binascii
import hashlib
import struct
import sys
import io
from PIL import Image
from edition import records

sig = b'\x89PNG\r\n\x1a\n'
keep = {b'IHDR',b'sRGB',b'gAMA',b'cHRM',b'IDAT',b'IEND'}

def read(path):
    blob = path.read_bytes()
    assert blob.startswith(sig)
    p=8
    parts=[]
    while p<len(blob):
        n,k = struct.unpack_from('>I4s',blob,p)
        end = p+n+12
        assert end<=len(blob)
        assert binascii.crc32(blob[p+4:end-4]) == int.from_bytes(blob[end-4:end],'big')
        parts.append((k,blob[p:end]))
        p=end
    assert parts[0][0]==b'IHDR' and parts[-1][0]==b'IEND'
    assert b'sRGB' in dict(parts) and b'IDAT' in dict(parts)
    return parts

def main(src, dest, previews):
    if not __debug__:
        raise RuntimeError('Run with assertions enabled')
    dest.mkdir(exist_ok=True)
    previews.mkdir(exist_ok=True)
    for name in records:
        for suffix in ('','-plate'):
            png = name+suffix+'.png'
            p = src/png
            q = dest/png
            assert p.resolve()!=q.resolve()
            orig = read(p)
            data = sig+b''.join(b for k,b in orig if k in keep)
            if q.exists():
                assert q.read_bytes()==data, 'use a fresh export folder'
            else:
                q.write_bytes(data)
            new=read(q)
            assert all(k in keep for k,b in new)
            assert [b for k,b in new if k==b'IDAT']==[b for k,b in orig if k==b'IDAT']
            w,h,depth,color = struct.unpack_from('>IIBB',data,16)
            assert (w,h) == ((6144,3456) if not suffix and name in ('heat','contact') else (3840,2160))
            assert color==2 and depth in (8,16)
            with Image.open(q) as im:
                im.load()
                if not suffix:
                    small = im.resize((1536,864),Image.Resampling.LANCZOS)
                    small.info.clear()
                    small.save(previews/(name+'.jpg'),quality=93,subsampling=0,optimize=True)
            print(png,w,h,depth,hashlib.sha256(data).hexdigest(),flush=True)
if __name__ == '__main__':
    main(*(Path(s) for s in sys.argv[1:]))
