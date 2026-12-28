"""Finish a silent camera study with an explicit, permanent scale key."""
import argparse
from pathlib import Path
import subprocess
import tempfile
import sys
from PIL import Image, ImageDraw
sys.path.insert(0, str(Path(__file__).resolve().parent))
from edition import font

titles = [(0, 4.35, 'Beneath the Surface', 'THE LAST TWO MICROMETRES'),
          (4.35, 9.20, 'Three hours on a 53 °C plate', 'ONE DRYING STATE    /    THIN EGG WHITE'),
          (9.20,14.15,'166 estimates of the same gap','ASSUMED STIFFNESS    /    2 TO 200 kPa'),
          (14.15,19,'The largest gap is 1.925 µm','FLAT CONTACT    /    94.4% TO 44.1%')]

def label(block, pos, text, size, face, colour, anchor='ls', weight=470):
    draw = ImageDraw.Draw(block)
    f = font(face,size,weight)
    bounds = draw.textbbox(pos,text,font=f,anchor=anchor)
    assert 0<=bounds[0]<bounds[2]<=block.width and 0<=bounds[1]<bounds[3]<=block.height
    draw.text(pos,text,font=f,anchor=anchor,fill=colour)

def main(shot,output):
    with tempfile.TemporaryDirectory(dir=output.parent) as tmp:
        p = Path(tmp)
        header = Image.new('RGBA',(3840,228))
        label(header,(152,161),'G A S T R O N O M I C A     /     0 7',50,0,'#f0d8af',weight=630)
        label(header,(3688,161),'Simulated profiles     ·     Vertical scale  9,000×',56,0,'#f5ebdd','rs',550)
        header.save(p/'key.png')
        ins = ['-i',str(shot),'-i',str(p/'key.png')]
        filters = ['[1]format=yuva422p10le[h]',
                   '[0][h]overlay=format=yuv422p10[v0]']
        for i,(s,e,t,tag) in enumerate(titles):
            chunk = Image.new('RGBA',(2700,322))
            label(chunk,(154,64),tag,44,0,'#efb776',weight=660)
            label(chunk,(150,209),t,111,2 if i==0 else 1,'#fff7eb')
            png = p/(str(i)+'.png')
            chunk.save(png)
            ins += ['-loop','1','-framerate','24','-i',str(png)]
            filters += [f'[{i+2}]format=yuva422p10le,fade=in:st={s}:d=.50:alpha=1,fade=out:st={e-.50}:d=.50:alpha=1[cap{i}]',
                        f'[v{i}][cap{i}]overlay=y=1818:format=yuv422p10:shortest=1[v{i+1}]']
        filters += ['[v4]fade=in:s=0:n=17,fade=out:s=435:n=20,setparams=range=limited:color_primaries=bt709:color_trc=bt709:colorspace=bt709[out]']
        subprocess.run(['ffmpeg','-hide_banner','-nostdin','-n','-v','error','-threads','4',*ins,
            '-filter_complex_threads','3','-filter_complex',';'.join(filters).replace('d=.50','d=0.50'),
            '-map','[out]','-map_metadata','-1','-frames:v','456','-an','-c:v','prores_ks','-profile:v','hq',
            '-threads','4','-movflags','+write_colr',str(output)],check=True)

def delivery(src,dest):
    subprocess.run(['ffmpeg','-v','error','-n','-nostdin','-threads','4','-i',str(src),'-an','-map_metadata','-1',
        '-vf','format=yuv420p10le','-c:v','libx265','-preset','fast','-crf','15','-tag:v','hvc1',
        '-x265-params','pools=6:frame-threads=3:log-level=error:info=0','-color_primaries','bt709',
        '-color_trc','bt709','-colorspace','bt709','-color_range','tv','-movflags','+faststart',str(dest)],check=True)

if __name__=='__main__':
    arg = argparse.ArgumentParser()
    arg.add_argument('input',type=Path)
    arg.add_argument('output',type=Path)
    arg.add_argument('--encode',action='store_true')
    args = arg.parse_args()
    (delivery if args.encode else main)(args.input,args.output)
