"""Typeset the study folios. Inputs are the clean RGB prints in the same folder."""
import sys
from pathlib import Path
from functools import lru_cache
from PIL import Image, ImageFont, ImageDraw, PngImagePlugin
from fontTools.ttLib import TTFont

records = {
'heat': ('01', 'The hidden', 'heat', 'LIPIDS VII    /    STEP · 1,800 s',
'Eleven isotherms surround the coolest part of the specimen.',
'The 58 °C shell is intact. Each warmer shell is cut open and pulled back to expose the next. The gaps serve only to separate the layers visually.',
[('Air step','55 to 90 °C'), ('Volume grid','36 × 24 × 24'), ('Solver step','0.5 s'), ('Centre mean','58.03 °C')],
'Temperature   /   1 °C intervals', '8aeaf9 0ea6ca 135984 233c70 5d3070 91244a b92e20 e95519 f79430 feb456 d59b56', '58 °C     near', 'far     68 °C',
'Trilinear reconstruction between cell centres. The printed key shows the pigments before lighting.'),
'graph': ('02','Where fat','moves','LIPIDS VII    /    STEP · 4,399.5 s',
'The lowest three layers hold 4.373 g of mobile lipid. The cups have collected 0.359 g from the specimen.',
'Sphere volume encodes mobile lipid mass per cell. Amber marks cells initially rich in fat. Links show exchange in the last half second.',
[('Layers shown','3 of 24'), ('Cells shown','2,592'), ('Links drawn','1,398'), ('Cutoff','0.1 µg/s')],
'Starting composition','0b6174 f18b25','Background','Enriched',
'Link area encodes absolute lipid flux. Only internal links in this slice above the cutoff appear. No direction or particle tracks.'),
'histories': ('03','Two','histories','LIPIDS VII    /    FIRST CROSSING',
'At a central mean of 70 °C, the ramp has taken 39 min 42 s longer and delivered less water to the cups.',
'The left specimen sees an immediate air step to 90 °C. The right sees a 75 min ramp. Both start at 55 °C. Values below follow that order.',
[('Step','4,399.5 s'), ('Ramp','6,781.5 s'), ('Cup water','3.778 / 3.606 g'), ('Cup lipid','0.359 / 0.328 g')],
'Temperature   /   x–z section','0e243e 0a4763 087185 3e9b9b b6c590 f6c573 e38741 b1472a 81242b','69 °C','86 °C',
'Reference y = 41.67 mm. Cooler regions rise in 0.5 °C steps. Gold edges mark 2 °C intervals. Relief is a plotting device.'),
'column': ('04','Under','pressure','LIPIDS VII    /    COLUMN · 160 s',
'Reducing outlet conductance tenfold raises pore pressure and leaves less liquid in the bath.',
'At 60 s the right collector becomes more restrictive. Both columns carry 7.5 kPa at 160 s. Each disc shows one axial layer. Read left / right.',
[('Shortening','363 / 278 µm'), ('Chamber','0.86 / 3.31 kPa'), ('Net to bath','34.61 / 21.21 µL'), ('Layers','32 per column')],
'Gauge pore pressure','021235 073376 1d99b4 9d733a f25a13','0 kPa','3.6 kPa',
'Calculated thicknesses with 0.095 mm display gaps. Piston above, seal below. Circular hardware illustrates a 1D calculation.'),
'tracer': ('05','The invisible','error','LIPIDS VII    /    TRACER · 80–160 s',
'Ordered flow gives zero tagged crossing. Even at 20,480 layers, numerical mixing still sends a trace across the piston.',
'Each wire shows tagged liquid fraction along the last 0.44 mm of reference length. Height spans 0 to 1. Profiles are 2 s apart. Finer grids recede.',
[('640 layers','1.148550 µL'), ('2,560','0.352723 µL'), ('10,240','0.046125 µL'), ('20,480','0.005451 µL')],
'Fractional mixing   /   accents','df995d 6ac6d6','Mixed','Tag-rich',
'Rows give cumulative tag across the piston at 160 s. Dots indicate the tagged fraction in the last cell. Copper peaks at 50%.'),
'surface': ('06','The vanishing','surface','LIPIDS VII    /    STEP · 9,000 s',
'Each column records water lost by one top face over 2½ hours.',
'At lift, the warm porous block has lost 3.354 g to the air. Deep valleys mark faces with lower cumulative evaporation. No vapour motion is modelled.',
[('Top faces','36 × 24'), ('Minimum','0.756 mg'), ('Maximum','6.447 mg'), ('Half-rate run','1.975 g total')],
'Loss per face   /   height and hue','071026 11285f 145671 256573 663144 b84631 ffd07b','0 mg','6.5 mg',
'The vertical axis records water loss. The exposed surface remains flat. Local source attribution depends on grid resolution.'),
'half': ('06b','Half the','transfer','LIPIDS VII    /    CONTRAST · 9,000 s',
'Halving the vapour transfer coefficient reduces predicted loss by 41.1% under the same air programme.',
'This is a new solver run at half the reference transfer coefficient. The camera, lights, height and colour scales match plate 06.',
[('Top faces','36 × 24'), ('Minimum','0.512 mg'), ('Maximum','3.648 mg'), ('Vapour total','1.975 g')],
'Loss per face   /   height and hue','071026 11285f 145671 256573 663144 b84631 ffd07b','0 mg','6.5 mg',
'The model responds to the product of exposure and transfer coefficient. Water loss alone cannot separate them.'),
'contact': ('07','The last two','micrometres','CONTACT    /    THIN WHITE · 3 h',
'Flat contact falls by 50 percentage points. Even at the stiffest setting, the largest gap stays under 2 µm.',
'Each curve follows the final 21 mm of one strip to its edge. The receding axis varies assumed stiffness at the same instant. The plate is held at 53 °C.',
[('Vertical scale','9,000×'), ('Peak lift','1.925 µm'), ('Flat fraction','44.1 to 94.4%'), ('Profiles','166')],
'Reference stiffness   /   linear','a2b6bb','200 kPa    near','far    2 kPa',
'Reflections and line lighting are illustrative. A gap can transmit heat through air. Geometry alone does not determine resistance.'),
'control': ('07b','At actual','scale','CONTACT    /    TRUE SCALE · 3 h',
'At the same scale as the 21 mm horizontal span, even the largest calculated opening is barely visible.',
'The specimen, camera and stiffness sweep match plate 07. This view removes the 9,000-fold magnification of vertical clearance.',
[('Vertical scale','1×'), ('Peak lift','1.925 µm'), ('Flat fraction','44.1 to 94.4%'), ('Profiles','166')],
'Reference stiffness   /   linear','a2b6bb','200 kPa    near','far    2 kPa',
'Line width and the mirror image are illustrative. The receding axis indexes alternative stiffness assumptions at one instant.'),
'butter': ('08','The butter','clock','LIPIDS I    /    REFERENCE · 300 s',
'After five minutes, 2.62% of the fat beside the plate remains solid, compared with 32.69% in the top layer.',
'Read clockwise from the left lip. Each ring represents one layer, from the plate inside to the insulated top outside. Height above the plinth tracks solid fat.',
[('Mass / depth','20 g / 10 mm'), ('Start / plate','10 / 34 °C'), ('Layers','32'), ('Sample interval','5 s')],
'Solid fraction of fat','5c112c 9d3019 d87319 e9a032 f0c666 ffe9b4','0%','42.4%',
'Milk-fat NMR proxy. All fat stays in place. A separate 90 °C challenge leaves the evidence range after about 83 ms.')
}

home = Path(__file__).resolve().parent
ff = [next((home/'fonts'/folder).glob(glob)) for folder,glob in
      [('manrope','Man*.ttf'),('librebaskerville','LibreBaskerville[[]*.ttf'),('librebaskerville','*-Italic*.ttf')]]
@lru_cache(None)
def font(face, size, weight):
    f = ImageFont.truetype(str(ff[face]),size)
    f.set_variation_by_axes([weight])
    return f
@lru_cache(None)
def cmap(face):
    return TTFont(ff[face]).getBestCmap()

def plate(which, src, dest):
    no,a,b,series,reading,desc,stats,key,ramp,left,right,limit = records[which]
    white = which in ('butter','histories')
    bg,ink,body,accent,rule = (('f6f1e8','162531','334452','904321','b69e82') if white else
                               ('0c151c','fff5e5','d2dfe1','efb274','48606b'))
    bg,ink,body,accent,rule = ['#'+s for s in (bg,ink,body,accent,rule)]
    canvas = Image.new('RGB',(3840,2160),bg)
    draw = ImageDraw.Draw(canvas)
    def line(x,y,t,sz,face=0,c=ink,w=480,track=0,align='l',maxlen=840):
        assert all(ord(ch) in cmap(face) for ch in t), t
        f = font(face,sz,w)
        advance = [f.getlength(ch)+track for ch in t]
        length = sum(advance)-track if track else f.getlength(t)
        assert length<=maxlen,(which,t,length,maxlen)
        if align=='r':
            x -= length
        if track:
            for ch,dx in zip(t,advance):
                draw.text((x,y),ch,font=f,fill=c,anchor='ls')
                x+=dx
        else:
            draw.text((x,y),t,font=f,fill=c,anchor='ls')
    def flow(x,y,t,size,lead,width,face=0,color=body):
        f = font(face,size,450)
        row = ''
        for word in t.split():
            if f.getlength(row+' '+word)>width:
                line(x,y,row,size,face,color,450,maxlen=width)
                y += lead
                row = ''
            row = (row+' '+word).strip()
        line(x,y,row,size,face,color,450,maxlen=width)
        return y
    def bar(x,y,w,color=rule):
        draw.line((x,y,x+w,y),color,width=2)
    with Image.open(src) as raw:
        assert raw.width>=3840 and raw.height*16==raw.width*9
        canvas.paste(raw.convert('RGB').resize((2656,1494),Image.Resampling.LANCZOS), (120,288))
    bar(120,211,3600)
    line(120,148,'GASTRONOMICA',48,1,ink,500,8)
    line(1010,146,'BENEATH THE SURFACE     /     SIMULATION WITHOUT PHYSICAL VALIDATION',34,0,body,570,3,maxlen=1980)
    line(3720,146,'VOLUME   I      /      PLATE   '+no,35,0,accent,660,4,'r')
    x = 2880
    W = 840
    line(x,343,series,32,0,accent,680,3)
    for y,t,face in [(513,a,1),(654,b,2)]:
        size = 127
        while font(face,size,430).getlength(t)>W:
            size -= 1
        line(x,y,t,size,face,ink,430,maxlen=W)
    assert flow(x,775,desc,46,64,W)<=1120, which
    bar(x,1160,W)
    for j,(label,value) in enumerate(stats):
        y = 1236+j*93
        line(x,y,label,42,0,body,450)
        line(3720,y,value,47,0,ink,620,align='r')
        assert font(0,42,450).getlength(label)+font(0,47,620).getlength(value)<W-12,which
    line(x,1636,key,39,0,accent,600)
    colors = ramp.split()
    for k,col in enumerate(colors):
        draw.rectangle((x+k*W//len(colors),1678,x+(k+1)*W//len(colors)-4,1710),'#'+col)
    line(x,1774,left,38)
    line(3720,1774,right,38,align='r')
    bar(120,1855,3600)
    assert flow(120,1964,reading,58,79,2610,1,ink)<=2050,which
    assert flow(x,1941,limit,35,49,W)<=2100,which
    meta = PngImagePlugin.PngInfo()
    meta.add(b'sRGB',b'\x00')
    canvas.save(dest,pnginfo=meta)

if __name__=='__main__':
    p = Path(sys.argv[1])
    for item in sys.argv[2:] or records:
        print(item,flush=True)
        plate(item,p/(item+'.png'),p/(item+'-plate.png'))
