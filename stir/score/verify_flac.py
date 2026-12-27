"""Identify supplied local files against the supplied Commons pages and verify PCM."""
import hashlib,subprocess as sp,sys,json
from pathlib import Path
for key,name,sha1,url in [
("mince","Goldberg_Variations_BWV_988_09_Variatio_8_a_2_Clav.flac","029b30ce77ea0a885a0cd2fd7667f4fd2c6dec2d","https://commons.wikimedia.org/wiki/File:Goldberg_Variations_BWV_988_09_Variatio_8_a_2_Clav.flac"),
("egg","Chopin_-_Waltz_No._6_in_D-flat_major,_Op._64,_No._1_'Minute'_(Olga_Gurevich).flac","bdbc14b4d076645348851980856d37bcce7e2923","https://commons.wikimedia.org/wiki/File:Chopin_-_Waltz_No._6_in_D-flat_major,_Op._64,_No._1_%27Minute%27_%28Olga_Gurevich%29.flac")]:
    p=Path(sys.argv[1])/name
    b=p.read_bytes()
    assert hashlib.sha1(b).hexdigest()==sha1 and b[:4]==b'fLaC' and b[4]&127==0 and b[5:8]==bytes([0,0,34])
    st=int.from_bytes(b[18:26],'big')
    hz,ch,bits,samples=st>>44,1+((st>>41)&7),1+((st>>36)&31),st&((1<<36)-1)
    assert hz==96000 and ch==2 and bits in [16,24]
    pcm=sp.check_output(['ffmpeg','-v','error','-nostdin','-xerror','-i',p,'-map','0:a:0','-f',f's{bits}le','-'])
    assert len(pcm)*8==samples*ch*bits and hashlib.md5(pcm).digest()==b[26:42]
    tags=json.loads(sp.check_output(['ffprobe','-loglevel','error','-show_entries','format_tags=TITLE,COMPOSER,ARTIST,ALBUM,DATE,track','-of','json',p]))['format']['tags']
    result=dict(file=name,bytes=len(b),source=url,commonsSHA1=sha1,sha256=hashlib.sha256(b).hexdigest(),
        sampleRate=hz,channels=ch,bits=bits,frames=samples,seconds=samples/hz,decodedMd5Verified=b[26:42].hex(),tags=tags)
    Path(sys.argv[2],key+'-source.json').write_text(json.dumps(result,indent=2,ensure_ascii=False)+'\n')
    print(key,sha1, result['sha256'],hz,ch,bits,samples,samples/hz,b[26:42].hex())
