# Batch 9: ores (kept blocky / Minecraft-style: 1 px pixel shading + raised voxel ore grains) and metal storage
# blocks (realistic strapped bundles). Sent after kvlib.py.
import math
import random

import bmesh
from mathutils import Vector


# ------------------------------------------------------------------ pixel materials

def pixel_mat(name, colors, metallic=0.0, rough=0.8, weights=None):
    """Each 1 px cell gets one of `colors` at random (white noise on snapped object coords), like a 16x16 texture."""
    key = "KV_px_" + name
    m = bpy.data.materials.get(key) or bpy.data.materials.new(key)
    m.use_nodes = True
    nt = m.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    bsdf.inputs["Metallic"].default_value = metallic
    bsdf.inputs["Roughness"].default_value = rough
    tc = nt.nodes.new("ShaderNodeTexCoord")
    sc = nt.nodes.new("ShaderNodeVectorMath")
    sc.operation = "SCALE"
    sc.inputs["Scale"].default_value = 15.99  # just under 16 so faces sitting on a px boundary snap consistently
    nt.links.new(tc.outputs["Object"], sc.inputs[0])
    fl = nt.nodes.new("ShaderNodeVectorMath")
    fl.operation = "FLOOR"
    nt.links.new(sc.outputs["Vector"], fl.inputs[0])
    wn = nt.nodes.new("ShaderNodeTexWhiteNoise")
    wn.noise_dimensions = "3D"
    nt.links.new(fl.outputs["Vector"], wn.inputs["Vector"])
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.interpolation = "CONSTANT"
    els = ramp.color_ramp.elements
    w = weights or [1.0] * len(colors)
    total = sum(w)
    pos = 0.0
    els[0].position = 0.0
    els[0].color = (*colors[0], 1)
    els[1].position = w[0] / total
    els[1].color = (*colors[1 % len(colors)], 1)
    pos = w[0] / total
    for i in range(2, len(colors)):
        pos += w[i - 1] / total
        e = els.new(pos)
        e.color = (*colors[i], 1)
    nt.links.new(wn.outputs["Value"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], bsdf.inputs["Base Color"])
    return m


STONE = pixel_mat("stone", [(0.34, 0.34, 0.34), (0.40, 0.40, 0.40), (0.28, 0.28, 0.28), (0.46, 0.46, 0.46)],
                  weights=[3, 3, 2, 1])
DEEPSLATE = pixel_mat("deepslate", [(0.14, 0.14, 0.16), (0.18, 0.18, 0.20), (0.11, 0.11, 0.13), (0.23, 0.23, 0.26)],
                      weights=[3, 3, 2, 1], rough=0.85)
MINERALS = {
    "bauxite": pixel_mat("bauxite", [(0.50, 0.25, 0.12), (0.75, 0.38, 0.25), (0.38, 0.20, 0.10), (0.62, 0.36, 0.24)],
                         rough=0.85),
    "galena": pixel_mat("galena", [(0.25, 0.25, 0.36), (0.72, 0.72, 0.84), (0.48, 0.48, 0.60)], metallic=0.9,
                        rough=0.3, weights=[3, 2, 2]),
    "nickel": pixel_mat("nickel_ore", [(0.45, 0.42, 0.12), (0.80, 0.74, 0.30), (0.62, 0.56, 0.20)], metallic=0.6,
                        rough=0.45),
    "spodumene": pixel_mat("spodumene", [(0.85, 0.55, 0.85), (0.55, 0.35, 0.75), (0.95, 0.75, 0.95)], rough=0.35),
    "rock_salt": pixel_mat("rock_salt", [(0.88, 0.88, 0.88), (0.76, 0.63, 0.63), (0.98, 0.98, 0.98)], rough=0.25),
}


# ------------------------------------------------------------------ voxel grains

FACES = ("n", "e", "s", "w", "u", "d")


def _face_box(face, u, v, w, h, raise_px):
    """Box for a grain of w x h px at face cell (u, v), from 0.5 px inside the face to raise_px outside (px)."""
    d0, d1 = -0.5, raise_px
    if face == "n":
        return (u, -d1, v), (u + w, -d0, v + h)
    if face == "s":
        return (16 - u - w, 16 + d0, v), (16 - u, 16 + d1, v + h)
    if face == "w":
        return (-d1, 16 - u - w, v), (-d0, 16 - u, v + h)
    if face == "e":
        return (16 + d0, u, v), (16 + d1, u + w, v + h)
    if face == "u":
        return (u, v, 16 + d0), (u + w, v + h, 16 + d1)
    return (u, v, -d1), (u + w, v + h, -d0)


def voxel_obj(m, name, boxes, material):
    """Many axis-aligned px boxes merged into one mesh (keeps the object count sane)."""
    bm = bmesh.new()
    for a, b in boxes:
        vs = [bm.verts.new(Vector((x, y, z)) * P) for x in (a[0], b[0]) for y in (a[1], b[1]) for z in (a[2], b[2])]
        # vs order: index = 4*ix + 2*iy + iz
        for f in ((0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)):
            bm.faces.new([vs[i] for i in f])
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    return m.mesh_obj(name, bm, material, Vector((0, 0, 0)))


def ore_grains(seed, clusters=4, size=(3, 6), elongated=False, chunky=1):
    """Deterministic clusters of 1 px (or chunky 2 px) grains on every face, raised 0.2..0.6 px."""
    rnd = random.Random(seed)
    boxes = []
    for face in FACES:
        for _ in range(clusters):
            cu, cv = rnd.randint(1, 13), rnd.randint(1, 13)
            n = rnd.randint(*size)
            du, dv = (1, 0) if rnd.random() < 0.5 else (0, 1)
            cells = set()
            u, v = cu, cv
            for _ in range(n):
                cells.add((u, v))
                if elongated:
                    u, v = u + du, v + dv
                    if rnd.random() < 0.2:
                        u, v = u + dv, v + du
                else:
                    step = rnd.choice(((1, 0), (-1, 0), (0, 1), (0, -1)))
                    u, v = u + step[0], v + step[1]
            for (u, v) in cells:
                if 0 <= u <= 16 - chunky and 0 <= v <= 16 - chunky:
                    boxes.append(_face_box(face, u, v, chunky, chunky, rnd.uniform(0.2, 0.6)))
    return boxes


def ore(m, base, mineral, seed, **kw):
    m.box("stone", (0, 0, 0), (16, 16, 16), base, bevel=0)
    voxel_obj(m, "grains", ore_grains(seed, **kw), MINERALS[mineral])


# ------------------------------------------------------------------ metal storage blocks (realistic)

def ingot_mesh(length, w_bottom, w_top, h, axis="Y"):
    """Trapezoid-section cast ingot, wide face down (as stacked)."""
    bm = bmesh.new()
    pts = []
    for y in (-length / 2, length / 2):
        for (x, z) in ((-w_bottom / 2, 0), (w_bottom / 2, 0), (w_top / 2, h), (-w_top / 2, h)):
            pts.append(bm.verts.new(Vector((x, y, z)) * P if axis == "Y" else Vector((y, x, z)) * P))
    a, b = pts[:4], pts[4:]
    for i in range(4):
        bm.faces.new((a[i], a[(i + 1) % 4], b[(i + 1) % 4], b[i]))
    bm.faces.new(list(reversed(a)))
    bm.faces.new(b)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    return bm


def straps(m, material, positions=(4.0, 12.0), axis="X"):
    """Steel strapping bands wrapped round the bundle (top, bottom and both sides)."""
    for i, c in enumerate(positions):
        if axis == "X":  # bands run round the X axis -> they lie in planes y = c
            m.box(f"strap_top{i}", (-0.1, c - 0.5, 15.95), (16.1, c + 0.5, 16.2), material, bevel=0.03)
            m.box(f"strap_bot{i}", (-0.1, c - 0.5, -0.2), (16.1, c + 0.5, 0.05), material, bevel=0.03)
            m.box(f"strap_w{i}", (-0.2, c - 0.5, -0.2), (0.05, c + 0.5, 16.2), material, bevel=0.03)
            m.box(f"strap_e{i}", (15.95, c - 0.5, -0.2), (16.2, c + 0.5, 16.2), material, bevel=0.03)
            m.box(f"strap_seal{i}", (6.8, c - 0.7, 16.1), (9.2, c + 0.7, 16.5), material, bevel=0.05)
        else:
            m.box(f"strapy_top{i}", (c - 0.5, -0.1, 15.95), (c + 0.5, 16.1, 16.2), material, bevel=0.03)
            m.box(f"strapy_bot{i}", (c - 0.5, -0.1, -0.2), (c + 0.5, 16.1, 0.05), material, bevel=0.03)
            m.box(f"strapy_n{i}", (c - 0.5, -0.2, -0.2), (c + 0.5, 0.05, 16.2), material, bevel=0.03)
            m.box(f"strapy_s{i}", (c - 0.5, 15.95, -0.2), (c + 0.5, 16.2, 16.2), material, bevel=0.03)


def ingot_stack(m, material, mark_mat, layers=4, per_layer=4):
    h = 16.0 / layers
    for L in range(layers):
        along_y = L % 2 == 0
        for i in range(per_layer):
            c = 2.0 + i * 4.0
            loc = Vector((c, 8.0, L * h)) if along_y else Vector((8.0, c, L * h))
            ob = m.mesh_obj(f"ingot{L}_{i}", ingot_mesh(16.0, 3.96, 3.1, h, "Y" if along_y else "X"), material,
                            loc * P)
            b = ob.modifiers.new("Bevel", "BEVEL")
            b.width = 0.25 * P
            b.segments = 2
            _smooth(ob)
            if L == layers - 1:
                for k, off in enumerate((-4.0, 4.0)):
                    p0 = loc + (Vector((0, off, h - 0.02)) if along_y else Vector((off, 0, h - 0.02)))
                    m.box(f"stamp{L}{i}{k}", p0 - Vector((0.9, 0.9, 0.03)), p0 + Vector((0.9, 0.9, 0.03)), mark_mat,
                          bevel=0)


def aluminium_block(m):
    p = m.p
    al = mat("ingot_aluminium", (0.80, 0.82, 0.84), 0.9, 0.35, noise=0.12)
    ingot_stack(m, al, p["dark_steel"])
    straps(m, p["galv"], axis="X")


def lead_block(m):
    p = m.p
    pb = mat("ingot_lead", (0.30, 0.31, 0.36), 0.7, 0.55, noise=0.2)
    ingot_stack(m, pb, p["white"], layers=4)
    straps(m, p["galv"], axis="X")


def nickel_block(m):
    p = m.p
    ni = mat("cathode_nickel", (0.70, 0.69, 0.60), 0.85, 0.5, noise=0.25)
    rnd = random.Random(11)
    for k in range(10):
        z = k * 1.6
        dx, dy = rnd.uniform(-0.25, 0.25), rnd.uniform(-0.25, 0.25)
        m.box(f"cathode{k}", (0.1 + dx, 0.1 + dy, z), (15.9 + dx, 15.9 + dy, z + 1.55), ni, bevel=0.35)
    for k in range(14):  # nodular growth on the top sheet
        x, y = rnd.uniform(2, 14), rnd.uniform(2, 14)
        m.sphere(f"nodule{k}", (x, y, 15.75), rnd.uniform(0.3, 0.6), ni, scale=(1, 1, 0.5), seg=10, half=True)
    straps(m, p["galv"], axis="X")
    straps(m, p["galv"], axis="Y")


def steel_block(m):
    p = m.p
    scale = mat("billet_mill_scale", (0.20, 0.21, 0.24), 0.8, 0.6, noise=0.3)
    paints = [p["red"], p["hazard"], p["white"], p["o2blue"]]
    for i in range(4):
        for j in range(4):
            x0, z0 = i * 4.0, j * 4.0
            m.box(f"billet{i}{j}", (x0 + 0.08, 0.0, z0 + 0.08), (x0 + 3.92, 16.0, z0 + 3.92), scale, bevel=0.45)
            paint = paints[(i + 2 * j) % len(paints)]
            for y0, y1, nm in ((-0.05, 0.05, "n"), (15.95, 16.05, "s")):
                m.box(f"end_paint{i}{j}{nm}", (x0 + 0.8, y0, z0 + 0.8), (x0 + 3.2, y1, z0 + 3.2), paint, bevel=0)
    straps(m, p["galv"], positions=(3.0, 13.0), axis="X")


# ------------------------------------------------------------------ build + show

ITEMS = [
    ("bauxite_ore", lambda m: ore(m, STONE, "bauxite", 1, clusters=4, size=(3, 6)), (0, 0, 0), "Bauxite ore"),
    ("galena_ore", lambda m: ore(m, STONE, "galena", 2, clusters=3, size=(3, 5), chunky=2), (2, 0, 0),
     "Galena ore"),
    ("nickel_ore", lambda m: ore(m, STONE, "nickel", 3, clusters=5, size=(3, 6)), (4, 0, 0), "Nickel ore"),
    ("spodumene_ore", lambda m: ore(m, STONE, "spodumene", 4, clusters=3, size=(3, 6), elongated=True), (6, 0, 0),
     "Spodumene ore"),
    ("rock_salt_ore", lambda m: ore(m, STONE, "rock_salt", 5, clusters=5, size=(3, 7), chunky=2), (8, 0, 0),
     "Rock salt ore"),
    ("stone_reference", lambda m: m.box("stone", (0, 0, 0), (16, 16, 16), STONE, bevel=0), (10, 0, 0),
     "(plain stone)"),
    ("deepslate_bauxite_ore", lambda m: ore(m, DEEPSLATE, "bauxite", 11, clusters=4, size=(3, 6)), (0, 2.5, 0),
     "Deepslate bauxite"),
    ("deepslate_galena_ore", lambda m: ore(m, DEEPSLATE, "galena", 12, clusters=3, size=(3, 5), chunky=2),
     (2, 2.5, 0), "Deepslate galena"),
    ("deepslate_nickel_ore", lambda m: ore(m, DEEPSLATE, "nickel", 13, clusters=5, size=(3, 6)), (4, 2.5, 0),
     "Deepslate nickel"),
    ("deepslate_spodumene_ore", lambda m: ore(m, DEEPSLATE, "spodumene", 14, clusters=3, size=(3, 6),
                                             elongated=True), (6, 2.5, 0), "Deepslate spodumene"),
    ("deepslate_reference", lambda m: m.box("stone", (0, 0, 0), (16, 16, 16), DEEPSLATE, bevel=0), (10, 2.5, 0),
     "(plain deepslate)"),
    ("aluminium_block", aluminium_block, (0, 5, 0), "Aluminium block"),
    ("lead_block", lead_block, (2.5, 5, 0), "Lead block"),
    ("nickel_block", nickel_block, (5, 5, 0), "Nickel block"),
    ("steel_block", steel_block, (7.5, 5, 0), "Steel block"),
]

sc, root, ground = fresh_scene("KiloVolt batch 9 - ores and metals")
built = []
for name, fn, origin, text in ITEMS:
    m = Model(name, origin, root)
    fn(m)
    m.label(text, 17)
    built.append((name, len(m.coll.objects)))
show(sc, ground, (11, 7))
print(built)
