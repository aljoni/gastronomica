#!/usr/bin/env python3
"""Generate Lab's GLSL programs from the shipping Metal material library.

This is a small adapter for Kitchen.metal, not an MSL compiler. The entry
points and resource binding code live here. Keep the modelling of the optical
response, steam, lighting and surface deformation in the reference source.
"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parent
SOURCE = ROOT.parent / "macos/Shaders/Kitchen.metal"
OUTPUT = ROOT / "build/shaders"

HEADER = """#version 330 core
#ifdef GL_ES
precision highp float;
precision highp int;
precision highp sampler2D;
precision highp sampler2DShadow;
#endif
// Generated from Kitchen.metal by shaders.py. Edit the source, not the output.
"""

MATH = """
const float M_PI_F = 3.14159265359;
float saturate(float n) { return clamp(n, 0., 1.); }
vec3 saturate(vec3 n) { return clamp(n, 0., 1.); }
"""

# A row holds exactly one record in material order. No neighbourhood filtering
# is appropriate: fieldAt() does the physical depth search in the shader.
SWEEP = """
uniform sampler2D sweepMap;
SweepRow sweepAt(int i) {
    return SweepRow(texelFetch(sweepMap, ivec2(0,i), 0), texelFetch(sweepMap, ivec2(1,i), 0));
}
"""
FIELDS = """
uniform sampler2D layerMap;
Layer layerAt(int i) {
    return Layer(texelFetch(layerMap, ivec2(0,i), 0), texelFetch(layerMap, ivec2(1,i), 0),
                 texelFetch(layerMap, ivec2(2,i), 0), texelFetch(layerMap, ivec2(3,i), 0));
}
"""

# Both matrices are the original Metal projections. Convert [0,w] to [-w,w]
# only when emitting a GL position. Shadow sampling still compares [0,1].
POSITION = """
vec4 clipGL(vec4 p) { return vec4(p.xy, 2.*p.z-p.w, p.w); }
"""
ATTRIBUTES = """
layout(location=0) in vec4 position;
layout(location=1) in vec4 normal;
layout(location=2) in vec4 coords;
"""

# Blend in linear light, including the translucent albumen and steam. Convert
# once, after resolving the multisample target, rather than before blending.
RESOLVE_VERT = """
out vec2 st;
void main() {
    st = vec2((gl_VertexID<<1)&2, gl_VertexID&2);
    gl_Position = vec4(st*2.-1., 0., 1.);
}
"""
RESOLVE_FRAG = """
uniform sampler2D sceneImage;
in vec2 st;
out vec4 outColor;
void main() {
    vec3 c = texture(sceneImage, st).rgb;
    vec3 high = 1.055*pow(c, vec3(1./2.4))-.055;
    outColor = vec4(mix(high, 12.92*c, lessThanEqual(c,vec3(.0031308))), 1.);
}
"""


def between(text, start, end):
    """Fail loudly when the source has moved or an anchor is ambiguous."""
    if text.count(start) != 1 or text.count(end) != 1:
        raise ValueError(f"Update the Metal adapter for {start!r} to {end!r}")
    return text[text.index(start):text.index(end)]


def float_literals(line):
    # ES GLSL has no automatic promotion from integer to float. Preserve
    # integer index arithmetic, loop controls and discrete material selectors.
    code, sep, comment = line.partition("//")
    if not re.search(r"^\s*(int |for\s*\(int |while\s*\(|region\s*=)", code):
        def literal(m):
            prefix = code[:m.start()]
            if re.search(r"\b(mat|view|region|mode|pass|layer|food|lanes|k|i|i%2)\s*[!=<>]+\s*$"
                         r"|\b(count|k|i|lanes|stations)\s*[+-]\s*$|\bfieldAt\(count,|\bi%$|\[$", prefix):
                return m.group()
            return m.group()+"."
        code = re.sub(r"(?<![.\w])\d+(?![.\w])", literal, code)
    return code + sep + comment


def translate(s):
    names = {
        "float4x4": "mat4", "float2": "vec2", "float3": "vec3", "float4": "vec4",
        "powr": "pow", "atan2": "atan", "Noise": "sampler2D",
        "active": "isActive", "patch": "patchNoise", "noise": "noiseSample",
    }
    s = re.sub(r"\b\w+\b", lambda m: names.get(m.group(), m.group()), s)
    # Metal references and device pointers become uniforms or texture reads.
    s = re.sub(r",\s*constant Uniforms &u|,device const SweepRow \*rows|device const Layer \*layers,", "", s)
    s = s.replace("fieldAt(layers,", "fieldAt(")
    s = s.replace("depth2d<float>", "sampler2DShadow")
    s = s.replace("warp(a,u)", "warp(a)").replace("world(a,u)", "world(a)")
    s = s.replace("visibility(sm,u,", "visibility(sm,")
    s = re.sub(r"\brows\[(.*?)\]", r"sweepAt(\1)", s)
    s = re.sub(r"\blayers\[(.*?)\]", r"layerAt(\1)", s)
    s = s.replace("discard_fragment()", "discard").replace("vec3 emission=0;", "vec3 emission=vec3(0.);")
    s = s.replace("t.sample(repeatS,", "texture(t,")
    # OpenGL's shadow texture origin is bottom left. Mirror both projected
    # coordinates and PCF offsets to preserve the asymmetric eight-tap pattern.
    s = s.replace("pos.xy*vec2(.5,-.5)+.5", "pos.xy*.5+.5")
    s = s.replace("any(abs(pos.xy)>.99)", "any(greaterThan(abs(pos.xy),vec2(.99)))")
    s = s.replace("sm.sample_compare(cmpS,uv+offsets[i]*.00172,pos.z-.0006)",
                  "texture(sm,vec3(uv+offsets[i]*vec2(.00172,-.00172),pos.z-.0006))")
    s = s.replace("x-i)", "x-float(i))").replace("at-left)", "at-float(left))")
    s = s.replace(")*stations;", ")*float(stations);").replace("seed=i+", "seed=float(i)+")
    s = s.replace("154*side", "154.*float(side)")
    s = re.sub(r"\bin\.", "v_", s)
    s = s.replace("k==0?0:", "k==0?0.:")
    s = s.replace("return {p,normalize(n)};", "return SurfacePoint(p,normalize(n));")
    s = s.replace("return {world(a),n};", "return SurfacePoint(world(a),n);")
    s = re.sub(r"return \{(mix\(.+?)\};", r"return Layer(\1);", s)
    s = "\n".join(map(float_literals, s.splitlines()))
    s = re.sub(r"(vec2 \w+\[(\d+)\])=\{([^}]+)\};", r"\1=vec2[\2](\3);", s)
    if any(token in s for token in ("[[", "device const", "constant Uniforms", "return {", ".sample")):
        raise ValueError("Untranslated Metal binding in " + s[:70])
    return s+"\n"


def programs(metal):
    struct = translate(between(metal, "struct Uniforms", "struct Varying"))
    common = HEADER + MATH + struct + "uniform Uniforms u;\n" + SWEEP
    shape = common + POSITION + ATTRIBUTES + translate(between(metal, "float rimMask", "vertex Varying"))
    fields = translate(between(metal, "struct Layer", "float rimMask")) + FIELDS
    shading = translate(between(metal, "float rimMask", "float3 warp"))
    shading += translate(between(metal, "float4 rnd", "fragment float4 cook"))
    noise = translate(between(metal, "float4 rnd", "float sq("))
    cook = between(metal, "    float3 p=in.w", "struct CloudPt")
    mist = metal[metal.index("    float2 st=in.st"):]
    cloud = between(metal, "    float2 corners", "    return {u.vp*float4(p,1)")
    cloud = translate(between(metal, "float hash(", "vertex CloudPt")) + """
void main() {
    int v=gl_VertexID, i=gl_InstanceID;
""" + translate(cloud) + """
    gl_Position=clipGL(u.vp*vec4(p,1.));
    v_st=st; v_seed=seed; v_alpha=alpha;
}
"""
    vary = "out vec3 v_w, v_n, v_uv; out float v_piece; flat out float v_mat;\n"
    plume = "out vec2 v_st; out float v_alpha, v_seed;\n"
    return {
        "shadow.vert": shape + """
void main() {
    gl_Position = position.w>=42. ? vec4(2.,2.,2.,1.) :
        clipGL(u.sun*vec4(surfacePoint(Vertex(position,normal,coords)).p,1.));
}
""",
        "shadow.frag": HEADER + "void main() {}\n",
        "surface.vert": shape + vary + """
void main() {
    SurfacePoint q=surfacePoint(Vertex(position,normal,coords));
    gl_Position=clipGL(u.vp*vec4(q.p,1.));
    v_w=q.p; v_n=q.n; v_uv=coords.xyz; v_piece=coords.w; v_mat=position.w;
}
""",
        "surface.frag": common + vary.replace("out ", "in ") + fields + shading + """
uniform sampler2D tex;
uniform sampler2DShadow sm;
out vec4 outColor;
vec4 shade() {
""" + translate(cook) + "void main() { outColor=shade(); }\n",
        "cloud.vert": common + POSITION + plume + cloud,
        "cloud.frag": common + plume.replace("out ", "in ") + noise + """
uniform sampler2D tex;
out vec4 outColor;
vec4 mist() {
""" + translate(mist) + "void main() { outColor=mist(); }\n",
        "resolve.vert": HEADER + RESOLVE_VERT,
        "resolve.frag": HEADER + RESOLVE_FRAG,
    }


if __name__ == "__main__":
    dest = Path(sys.argv[1]) if len(sys.argv)>1 else OUTPUT
    dest.mkdir(parents=True, exist_ok=True)
    for name, source in programs(SOURCE.read_text(encoding="utf-8")).items():
        (dest/name).write_bytes(source.encode("utf-8"))
