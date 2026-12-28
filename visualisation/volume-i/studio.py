"""Headless Cycles. All measurements come from solver files. No GUI state read."""
import sys
import os
import math
import json
import argparse
import hashlib
from pathlib import Path
from math import pi
import bpy
import bmesh
import numpy as np
from mathutils import Vector

ap = argparse.ArgumentParser()
ap.add_argument('subject')
ap.add_argument('directory', type=Path)
ap.add_argument('output', type=Path)
ap.add_argument('--width', type=int, default=3840)
ap.add_argument('--spp', type=int, default=48)
ap.add_argument('--device', default='CPU')
opts = ap.parse_args(sys.argv[sys.argv.index('--')+1:])
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
sc.render.engine = 'CYCLES'
if opts.device != 'CPU':
    prefs = bpy.context.preferences.addons['cycles'].preferences
    prefs.compute_device_type = opts.device
    prefs.refresh_devices()
    for d in prefs.devices:
        d.use = d.type == opts.device
    assert any(d.use for d in prefs.devices)
    sc.cycles.device = 'GPU'
sc.cycles.samples = opts.spp
sc.cycles.use_adaptive_sampling = True
sc.cycles.adaptive_threshold = .008
sc.cycles.seed = 27
sc.cycles.max_bounces = 6
sc.cycles.diffuse_bounces = 2
sc.cycles.glossy_bounces = 4
sc.cycles.use_denoising = True
sc.render.resolution_x = opts.width
sc.render.resolution_y = opts.width*9//16
sc.render.resolution_percentage = 100
sc.render.image_settings.file_format = 'PNG'
sc.render.image_settings.color_mode = 'RGB'
sc.render.image_settings.color_depth = '16'
sc.render.image_settings.compression = 30
sc.render.use_stamp = False
sc.render.dither_intensity = 0
sc.view_settings.view_transform = 'AgX'
sc.view_settings.look = 'AgX - Medium High Contrast'
sc.world = bpy.data.worlds.new("Ambient")
sc.world.color = (.09, .115, .17)
def rgb(s):
    if type(s) != str:
        return tuple(s)
    return tuple(((v/255+.055)/1.055)**2.4 if v>10 else v/3294.6 for v in bytes.fromhex(s))

def metal(name, c, m=.58, r=.27, emit=0, foil=.16):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    b = mat.node_tree.nodes.get('Principled BSDF').inputs
    b['Base Color'].default_value = (*rgb(c), 1)
    b['Metallic'].default_value = m
    b['Roughness'].default_value = r
    b['Coat Weight'].default_value = foil
    b['Coat Roughness'].default_value = .15
    b['Emission Color'].default_value = (*rgb(c), 1)
    b['Emission Strength'].default_value = emit
    return mat

def add(name, data, loc=(0,0,0), mat=None):
    o = bpy.data.objects.new(name, data)
    sc.collection.objects.link(o)
    o.location = loc
    if mat:
        data.materials.append(mat)
    return o

def aim(o, at):
    o.rotation_euler = (Vector(at)-o.location).to_track_quat('-Z','Y').to_euler()
    return o

def camera(pos, target, focal, bg=(.055,.105,.155), edge=(.002,.004,.009), centre=(.47,.62)):
    cam = bpy.data.cameras.new('Frame')
    sc.camera = aim(add('View', cam, pos), target)
    cam.lens = focal
    # A radial studio cyclorama, visible exclusively to camera rays
    direction = (Vector(target)-Vector(pos)).normalized()
    bpy.ops.mesh.primitive_plane_add(size=150, location=Vector(target)+direction*32)
    o = bpy.context.object
    o.rotation_euler = sc.camera.rotation_euler
    for ray in ('shadow','diffuse','glossy','transmission','volume_scatter'):
        setattr(o,'visible_'+ray,False)
    mat = metal('Cyclorama', 'ffffff')
    n = mat.node_tree.nodes
    link = mat.node_tree.links.new
    coord = n.new('ShaderNodeTexCoord')
    dist = n.new('ShaderNodeVectorMath')
    dist.operation = 'DISTANCE'
    link(coord.outputs['Window'],dist.inputs[0])
    dist.inputs[1].default_value = (*centre,0)
    ramp = n.new('ShaderNodeValToRGB')
    ramp.color_ramp.interpolation = 'EASE'
    for i,(c,v) in enumerate([(bg,0),(edge,.68)]):
        ramp.color_ramp.elements[i].color = (*c,1)
        ramp.color_ramp.elements[i].position = v
    link(dist.outputs[1],ramp.inputs[0])
    emit = n.new('ShaderNodeEmission')
    link(ramp.outputs[0],emit.inputs[0])
    link(emit.outputs[0],n.get('Material Output').inputs['Surface'])
    o.data.materials.append(mat)

def light(loc, power, width, height, color='ffffff', at=(0,0,0)):
    l = bpy.data.lights.new('Strip', 'AREA')
    l.energy = power
    l.shape = 'RECTANGLE'
    l.size = width
    l.size_y = height
    l.color = rgb(color)
    return aim(add('Strip', l, loc), at)

def mesh(name, vertices, faces, mat=None):
    data = bpy.data.meshes.new(name)
    data.from_pydata(vertices, [], faces)
    data.update()
    return add(name,data,mat=mat)

def field(name):
    p = opts.directory/'fields'/name
    d = json.loads(p.with_suffix('.json').read_text())
    buf = p.with_suffix('.bin').read_bytes()
    assert hashlib.sha256(buf).hexdigest() == d['sha256']
    return np.frombuffer(buf, '<f8').reshape(d['shape']), d

def bevel(o, width, seg=3):
    b = o.modifiers.new('Presentation edge', 'BEVEL')
    b.width = width
    b.segments = seg
    b.harden_normals = True

def heat():
    camera((19,-24,8), (1.2,-.6,.88), 51, (.012,.029,.047))
    sc.camera.rotation_euler.rotate_axis('Z', -.106)
    light((-7,-5,9), 1750, 14, .55, 'dbf1ff')
    light((5,5,8), 3200, 12, 1.5, 'ffdc98')
    light((-9,6,-2), 2500, 1, 8, '96dfff')
    light((9,-6,-5), 1200, 3, 9, 'ff7441')
    light((2,-9,0), 380, .16, 9)
    geo = np.load(opts.directory/'fields'/'thermal.npz')
    colors = '8aeaf9 0ea6ca 135984 233c70 5d3070 91244a b92e20 e95519 f79430 feb456 d59b56'.split()
    for i,c in enumerate(colors):
        mat = metal('%d C'%(i+58), c,.68,.30,[.52,.26,.2,.22,.21,.18,.12,.1,.08,.08,.07][i])
        o = mesh(mat.name,geo['v%d'%i].tolist(),geo['f%d'%i].tolist(),mat)
        o.location.y = (i-6)*1.05
        bm = bmesh.new()
        bm.from_mesh(o.data)
        if i:
            bmesh.ops.bisect_plane(bm, geom=bm.verts[:]+bm.edges[:]+bm.faces[:],
                plane_co=(0, -.6+i*.14, 0),plane_no=(.14,1,-.15),clear_inner=True,dist=1e-6)
        for f in bm.faces:
            f.smooth = True
        bm.to_mesh(o.data)
        bm.free()
        if i:
            rim = metal('Cut edge', c,.38,.22,1.32)
            o.data.materials.append(rim)
            wall = o.modifiers.new('Graphic thickness', 'SOLIDIFY')
            wall.thickness = .044
            wall.material_offset_rim = 1
            bevel(o,.008,2)

def palette(p, scale):
    assert 0 <= p <= 1
    t = p*(len(scale)-1)
    j = min(int(t), len(scale)-2)
    return (1-t+j)*np.array(rgb(scale[j]))+(t-j)*np.array(rgb(scale[j+1]))

def disk(x, z, h, r, mat, edge=.015):
    bpy.ops.mesh.primitive_cylinder_add(vertices=384, radius=r, depth=h, location=(x,0,z))
    o = bpy.context.object
    for p in o.data.polygons:
        p.use_smooth = len(p.vertices)==4
    o.data.materials.append(mat)
    bevel(o,edge,3)
    return o

def columns():
    camera((0,-56,12), (0,0,.6), 66,(.047,.059,.072),(.003,.004,.008),(.5,.78))
    light((0,0,15),2100,22,5)
    light((-14,4,6),2400,2,14,'80d9ff')
    light((14,4,6),2200,2,12,'ffb16d')
    light((0,6,-2),1300,22,.64,'ffc987')
    light((-9,-10,0),970,.68,15,'bee6fa')
    light((6,-10,5),780,1,10,'ffe1af')
    r = math.sqrt(100/pi)
    steel = metal("Piston", '717c87', .95,.24)
    line = metal("Ferrule",'e4bc77',.88,.26)
    for name, x in zip(('base','restricted'),(-7,7)):
        file = opts.directory/'columns'/name/'frames.jsonl'
        d = json.loads(file.read_text().splitlines()[32])
        assert d['t']==160 and d['load']==7500
        z = -4.9
        disk(x,z-.83,.48,r+.06,steel,.055)
        disk(x,z-.54,.035,r+.01,line,.012)
        for i, (e, p) in enumerate(zip(d['e'], d['p'], strict=True)):
            h = .125*(1-e)
            c = palette(p/3600, '03284d 035792 25ced9 cda76b f8882e'.split())
            m = metal('%.6f Pa'%p,c,.47,.27,.42)
            disk(x,z+h/2,h,r,m,.021)
            z += h+.17
        z -= .17
        assert abs(z+4.9-31*.17-(4-d['u']*1000)) < 1e-10
        disk(x,z+.69,.34,r,steel,.04)
        disk(x,z+.93,.040,r,line)
        disk(x,z+1.16,.31,r-.08,steel,.06)
        disk(x,z+1.48,.32,r*.49,steel,.055)

def top(case):
    f,d = field(case+'_9000')
    a = f[-1,:,:,10]
    assert abs(a.sum()/1000-d['vapour_g'])<1e-9
    camera((8,-17,10), (0,0,1.15), 51, (.059,.024,.039),(.004,.001,.009),(.6,.66))
    light((-5,5,6), 1300, 10,.9,'ffeccd')
    light((8,1,3),1100,1,6,'ffae49')
    light((-8,-3,1),1050,1,9,'9fc8ff')
    light((1,-7,7),850,6,.8,'ffdccd')
    dx,dy,_ = np.array(d['pitch_mm'])/10
    for (j,i),v in np.ndenumerate(a):
        x,y = (i-17.5)*dx,(j-11.5)*dy
        h = .65*v
        c = palette(v/6.5,'100f2c 38216a 92285c e54822 ff9c32 ffe595'.split())
        m = metal('%.7f mg'%v,c,.58,.235,.22)
        # original footprint with a small gutter for legibility
        bpy.ops.mesh.primitive_cube_add(size=1,location=(x,y,h/2))
        o = bpy.context.object
        o.data.transform(__import__('mathutils').Matrix.Diagonal((dx*.96,dy*.96,h,1)))
        o.data.materials.append(m)
        bevel(o,.019,3)

if __name__ == '__main__':
    {'heat':heat, 'column':columns, 'surface':lambda:top('step'), 'half':lambda:top('half')}[opts.subject]()
    sc.render.filepath = str(opts.output.resolve())
    bpy.ops.render.render(write_still=True)
