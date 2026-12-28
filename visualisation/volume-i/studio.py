# SPDX-License-Identifier: GPL-3.0-or-later
# This standalone Blender driver is distributed without warranty. See COPYING-Blender.txt.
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
    camera((0,-56,20), (0,0,-.10), 60,(.047,.059,.072),(.003,.004,.008),(.5,.78))
    light((0,0,15),2100,22,5)
    light((-14,4,6),2400,2,14,'80d9ff')
    light((14,4,6),2200,2,12,'ffb16d')
    light((0,6,-2),1300,22,.64,'ffc987')
    light((-9,-10,0),970,.68,15,'bee6fa')
    light((6,-10,5),780,1,10,'ffe1af')
    r = math.sqrt(100/pi)
    steel = metal("Piston", '717c87', .95,.24)
    line = metal("Ferrule",'e4bc77',.88,.26)
    for name, x in zip(('base','restricted'),(-7.5,7.5)):
        file = opts.directory/'columns'/name/'frames.jsonl'
        d = json.loads(file.read_text().splitlines()[32])
        assert d['t']==160 and d['load']==7500
        z = -3.64
        disk(x,z-.83,.48,r+.06,steel,.055)
        disk(x,z-.54,.035,r+.01,line,.012)
        for i, (e, p) in enumerate(zip(d['e'], d['p'], strict=True)):
            h = .125*(1-e)
            c = palette(p/3600, '021235 073376 1d99b4 9d733a f25a13'.split())
            m = metal('%.6f Pa'%p,c,.65,.26,.35)
            disk(x,z+h/2,h,r,m,.021)
            z += h+.095
        z -= .095
        assert abs(z+3.64-31*.095-(4-d['u']*1000)) < 1e-10
        disk(x,z+.69,.34,r,steel,.04)
        disk(x,z+.93,.040,r,line)
        disk(x,z+1.16,.31,r-.08,steel,.06)
        disk(x,z+1.48,.32,r*.49,steel,.055)
        disk(x,z+1.65,.03,r*.44,line,.009)
        disk(x,z+1.68,.05,r*.436,steel,.017)
        # Concentric machined witness rings on the illustrative hardware
        for j in range(6):
            bpy.ops.mesh.primitive_torus_add(major_segments=384,minor_segments=10,
                major_radius=r*(.61+j*.052),minor_radius=.014,
                location=(x,0,z+1.31))
            bpy.context.object.data.materials.append(line if j in (0,5) else steel)

def top(case):
    f,d = field(case+'_9000')
    a = f[-1,:,:,10]
    assert abs(a.sum()/1000-d['vapour_g'])<1e-9
    camera((6,-19,16), (0,0,.83), 41, (.059,.024,.039),(.004,.001,.009),(.6,.66))
    light((-7,5,10), 620, 7,.5,'ffeccd')
    light((8,1,3),960,.6,6,'ffae49')
    light((-8,-3,1),1050,1,9,'9fc8ff')
    light((1,-7,7),500,6,.55,'ffdccd')
    dx,dy,_ = np.array(d['pitch_mm'])/10
    m = metal('Cumulative loss', 'ffffff', .57,.28,.29)
    nodes = m.node_tree.nodes
    tex = nodes.new('ShaderNodeObjectInfo')
    for socket in ('Base Color','Emission Color'):
        m.node_tree.links.new(tex.outputs['Color'],nodes.get('Principled BSDF').inputs[socket])
    cube = bpy.data.meshes.new('Cell')
    bm = bmesh.new()
    bmesh.ops.create_cube(bm,size=1.)
    bm.to_mesh(cube)
    bm.free()
    for (j,i),v in np.ndenumerate(a):
        x,y = (i-17.5)*dx,(j-11.5)*dy
        h = .58*v
        c = palette(v/6.5,'071026 11285f 145671 256573 663144 b84631 ffd07b'.split())
        # original footprint with a small gutter for legibility
        o = add('%.7f mg'%v,cube.copy(),(x,y,h/2))
        o.color = (*c,1)
        o.data.transform(__import__('mathutils').Matrix.Diagonal((dx*.88,dy*.88,h,1)))
        o.data.materials.append(m)
        bevel(o,.015,3)

def graph():
    """Three basal layers. Spheres encode mobile lipid mass, never drop geometry."""
    f,d = field('step_hit')
    links = (opts.directory/'fields/step_hit.flux').read_bytes()
    assert hashlib.sha256(links).hexdigest() == d['flux_sha256']
    camera((7,-16,9), (0,0,-.47), 40, (.015,.045,.063),(.002,.003,.009),(.26,.73))
    light((-7,3,4),800,10,.8,'b6eeff')
    light((-4,-3,8),850,7,2,'fff0ca')
    light((8,5,5),1000,1.1,9,'ffb256')
    light((3,-8,2),940,.5,6,'c5dfff')
    n = 3*24*36
    mass = f[...,7].ravel()[:n]
    xyz = (np.stack(np.unravel_index(np.arange(n),f.shape[:3]),axis=1)[:,::-1] -
           [17.5,11.5,1])*np.array(d['pitch_mm'])/10
    top = []
    for rich, c in enumerate(('0b6174','f18b25')):
        ball = bpy.data.meshes.new('Mass marker')
        bm = bmesh.new()
        bmesh.ops.create_icosphere(bm,subdivisions=3,radius=1)
        for face in bm.faces:
            face.smooth = True
        bm.to_mesh(ball)
        bm.free()
        ball.materials.append(metal('Initially enriched' if rich else 'Background', c,.77,.205,.15))
        top.append(ball)
    for k, v in enumerate(mass):
        o = add('Node %d'%k,top[int(f[...,9].flat[k])],xyz[k])
        o.scale = (.066*v**(1/3),)*3
    e = np.frombuffer(links, '<f8').reshape(-1,4)
    e = e[(e[:,0]<n)&(e[:,1]<n)&(e[:,1]>=0)&(abs(e[:,3])>=.0001)]
    print('Drawn links',len(e),'mobile mg in crop',sum(mass))
    beam = bpy.data.curves.new('Unsigned flux', 'CURVE')
    beam.dimensions = '3D'
    beam.bevel_depth = 1
    beam.bevel_resolution = 2
    add('Transport',beam,mat=metal('Absolute flux','ffcf72',.37,.28,2.4))
    for u,v,_,j in e:
        s = beam.splines.new('POLY')
        s.points.add(1)
        for a,k in zip(s.points,[int(u),int(v)]):
            a.co = (*xyz[k],1)
            a.radius = .32*math.sqrt(abs(j))
    # The ground is a neutral photographic backdrop outside the network.
    bpy.ops.mesh.primitive_plane_add(size=65,location=(0,0,-.87))
    bpy.context.object.data.materials.append(metal('Ground','081825',.89,.48,0,.005))


def butter():
    import csv
    with (opts.directory/'butter/profiles.csv').open() as fp:
        sfc = {(int(v['step'])//500,int(v['i'])):float(v['sfc'])
               for v in csv.DictReader(fp) if v['id']=='reference'}
    assert len(sfc)==61*32 and sfc[0,0]==.424
    camera((0,-26,15), (0,0,.56), 49, (1.4,1.3,1.1),(.7,.6,.48))
    light((-6,-3,9),1300,9,5,'ffe3c4')
    light((-6,8,6),850,9,2,'ffedc8')
    light((11,1,3),710,1,9,'dcf6ff')
    bpy.ops.mesh.primitive_plane_add(size=180,location=(0,0,-.03))
    bpy.context.object.data.materials.append(metal('Paper','faf1e3',0,.92,.52,0))
    m = metal('SFC','ffffff',.34,.295,.04,.19)
    nodes = m.node_tree.nodes
    tex = nodes.new('ShaderNodeObjectInfo')
    for socket in ('Base Color','Emission Color'):
        m.node_tree.links.new(tex.outputs['Color'],nodes.get('Principled BSDF').inputs[socket])
    def sector(name,start,end,r,w,h,ink,material=m,n=6):
        a = np.linspace(np.radians(start),np.radians(end),n)
        verts = [(rad*math.sin(t),rad*math.cos(t),z) for t in a
                 for rad,z in [(r,0),(r,h),(r+w,h),(r+w,0)]]
        faces = [[k*4+i,k*4+(i+1)%4,k*4+4+(i+1)%4,k*4+4+i]
                 for i in range(4) for k in range(n-1)]
        faces += [[3,2,1,0],[len(verts)-4+i for i in range(4)]]
        obj = mesh(name,verts,[face[::-1] for face in faces],material)
        obj.color = (*rgb(ink),1)
        bevel(obj,.008 if material==m else .004,2)
    gold = metal('Scale','af7730',.79,.3)
    for j in range(61):
        a = -150+5*j
        for k in range(32):
            p = sfc[j,k]
            c = palette(p/.424,'5c112c 9d3019 d87319 e9a032 f0c666 ffe9b4'.split())
            sector('t=%ds layer %d'%(j*5,k), a-2.42,a+2.42,2.05+.14*k,.13,.09+4.5*p,c)
        sector('Time mark',a-.11,a+.11,6.68,.42 if j%6==0 else .12,.05,'ffffff',gold,2)
    sector('Outer rim',-153,153,6.59,.033,.08,'ffffff',gold,420)
    sector('Inner rim',-153,153,1.89,.045,.10,'ffffff',gold,420)


if __name__ == '__main__':
    {'butter':butter, 'graph':graph, 'heat':heat, 'column':columns, 'surface':lambda:top('step'), 'half':lambda:top('half')}[opts.subject]()
    sc.render.filepath = str(opts.output.resolve())
    bpy.ops.render.render(write_still=True)
