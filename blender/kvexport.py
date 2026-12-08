# Export the reviewed Blender models into the mod (run inside Blender after the batch scenes are built).
#
#  * static mesh of each model -> assets/kilovolt/models/obj/<name>.obj (one shared kv.mtl: Kd = colour,
#    Ka = 1 for glowing materials, which NeoForge's OBJ loader turns into fake emissive light)
#  * moving parts (objects under a pivot driven by `frame`) -> models/obj/anim/<name>__<i>.obj at rest pose,
#    plus their pivot/axis/motion in a generated Java table (client/KVAnimations.java)
#  * which generated block model uses which OBJ -> generated Java table (data/KVObjModels.java)
#
# Coordinates: Blender model px (x right, y back, z up, front -Y) -> Minecraft px (x = 16 - x, y = z, z = y).
# That is a proper rotation, so winding and rotation angles carry over unchanged.
import math
import os
import re
import struct
import zlib

import bmesh
import bpy
from mathutils import Euler, Matrix, Vector

ROOT = r"C:\Users\Grumpy\Documents\mc electrical mod"
RES = os.path.join(ROOT, "src", "main", "resources", "assets", "kilovolt")
OBJ_DIR = os.path.join(RES, "models", "obj")
ANIM_DIR = os.path.join(OBJ_DIR, "anim")
ANIM_JSON = os.path.join(RES, "models", "block", "anim")
JAVA = os.path.join(ROOT, "src", "main", "java", "io", "github", "grumpydrago", "kilovolt")
GENERATED = os.path.join(ROOT, "src", "generated", "resources", "assets", "kilovolt", "models", "block")
P = 1.0 / 16.0

# Formed stations: drawn whole from the controller (block/anim/<name>_body + moving parts) with the model shifted so
# the controller's cell (pattern x 1, layer 1, front row = Blender px 16..32, 0..16, 16..32) is the block itself.
# Keep in step with PlantControllerBlock.WHOLE_MACHINE_MODELS.
FORMED = {"gas_turbine": "gas_turbine_controller", "steam_plant": "steam_plant_controller",
          "hydro_plant": "hydro_plant_controller", "large_arc_furnace": "large_arc_furnace_controller",
          "pumped_storage": "pumped_storage_controller"}
FORMED_CENTER = Vector((-16.0, 16.0, 0.0))  # Minecraft px subtracted from the formed models
SKIP = {"light_lv_cable",  # cables: built in Java (client/CableModel) so they bend onto walls and ceilings
        "light_lv_cable", "standard_lv_cable", "heavy_lv_cable", "light_lv_twin_cable",
        "standard_lv_twin_cable", "mv_cable", "cable_tray", "catwalk",  # cable family: pass 2
        "stone_reference", "deepslate_reference",
        "street_light_sodium"}  # review copy: the game's sodium head is street_light_sodium from the glow variants
SUFFIXES = ("", "_active", "_on", "_off", "_formed", "_backup", "_powered")
BAKE_STATES = {  # models whose moving parts are state poses, not animations: variant -> frame
    "mv_disconnector": {"": 1, "_off": 61},
    "hv_disconnector": {"": 1, "_off": 61},
    "isolator_switch": {"": 1, "_off": 61},
    "automatic_transfer_switch": {"": 1, "_backup": 31},
    "light_switch": {"": 1, "_off": 61},
    "pole_recloser": {"": 1, "_off": 61},
    "dropout_fuse": {"": 1, "_off": 61},
}
# Light fittings: an off model plus one lit model per glow colour (glow_* parts take the glow; off they are plain).
GLOW_MODELS = {"light_fitting", "fluorescent_batten", "emergency_light", "street_light", "floodlight"}
GLOWS = ("warm", "cool", "sodium")
FLOOD_TILTS = (0.0, 22.5, 45.0)  # floodlight_<i>: head tilt in degrees
ALWAYS = {"ups", "creative_generator", "power_transformer", "fe_load_bank"}  # spin regardless of state
BATTERIES = {"lead_acid_battery", "lfp_battery", "nickel_iron_battery"}


def mc(v):
    return Vector((16.0 - v.x, v.z, v.y))


def mc_dir(v):
    return Vector((-v.x, v.z, v.y))


# ------------------------------------------------------------------ materials

MATS = {}


def _socket(nt, name):
    for n in nt.nodes:
        if n.type == "BSDF_PRINCIPLED":
            return n.inputs[name]
    return None


def mat_entry(m, variant=0):
    """MTL name + (Kd rgba, Ka rgb, texture ref) for a Blender material."""
    if m is None:
        key = "kv_default"
        MATS.setdefault(key, ((0.6, 0.6, 0.6, 1.0), (0, 0, 0), "#white"))
        return key
    name = re.sub(r"[^a-zA-Z0-9_]", "_", m.name)
    if name in ("KV_px_stone", "KV_px_deepslate"):
        key = "tex_stone"
        MATS.setdefault(key, ((1.0, 1.0, 1.0, 1.0), (0, 0, 0), "#stone"))
        return key
    if name.startswith("KV_px_"):
        ramp = next(n for n in m.node_tree.nodes if n.type == "VALTORGB")
        els = ramp.color_ramp.elements
        c = els[variant % len(els)].color
        key = f"{name}_{variant % len(els)}"
        bsdf = _socket(m.node_tree, "Metallic")
        MATS.setdefault(key, ((c[0], c[1], c[2], 1.0), (0, 0, 0), "#white"))
        return key
    nt = m.node_tree
    base = _socket(nt, "Base Color").default_value
    emit_s = _socket(nt, "Emission Strength").default_value
    emit_c = _socket(nt, "Emission Color").default_value
    alpha = _socket(nt, "Alpha").default_value
    if emit_s > 0.01:
        kd = (min(1, emit_c[0] * 0.9 + 0.1), min(1, emit_c[1] * 0.9 + 0.1), min(1, emit_c[2] * 0.9 + 0.1), 1.0)
        ka = (1.0, 1.0, 1.0)
    else:
        kd = (base[0], base[1], base[2], alpha)
        ka = (0, 0, 0)
    MATS.setdefault(name, (kd, ka, "#white"))
    return name


def write_mtl():
    lines = ["# KiloVolt shared materials (generated by blender/kvexport.py)"]
    for k in sorted(MATS):
        kd, ka, tex = MATS[k]
        # Kd is the vertex tint (sRGB-ish: Blender values are linear, so lift them a little)
        c = [max(0.0, min(1.0, x)) ** (1 / 2.2) for x in kd[:3]]
        lines += [f"newmtl {k}", f"Kd {c[0]:.4f} {c[1]:.4f} {c[2]:.4f} {kd[3]:.3f}",
                  f"Ka {ka[0]:.3f} {ka[1]:.3f} {ka[2]:.3f}", f"map_Kd {tex}", ""]
    with open(os.path.join(OBJ_DIR, "kv.mtl"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))


# ------------------------------------------------------------------ geometry gathering

def _driven(ob):
    out = {}
    ad = ob.animation_data
    if ad:
        for fc in ad.drivers:
            out[(fc.data_path, fc.array_index)] = fc.driver.expression
    return out


def parse_expr(expr):
    """frame*K  -> ('spin', K) ;  base+amp*sin(frame*w+phase) -> ('wobble', base, amp, w, phase)."""
    m = re.fullmatch(r"frame\*([-\d.e]+)", expr)
    if m:
        return ("spin", float(m.group(1)))
    m = re.fullmatch(r"([-\d.e]+)\+([-\d.e]+)\*sin\(frame\*([-\d.e]+)\+([-\d.e]+)\)", expr)
    if m:
        return ("wobble",) + tuple(float(g) for g in m.groups())
    raise ValueError("unknown driver " + expr)


def rest_matrix(ob, root, cache):
    """Model-space matrix with every driven channel at its rest value (spin 0, wobble rot 0, wobble loc = base)."""
    if ob is root:
        return Matrix.Identity(4)
    if ob.name in cache:
        return cache[ob.name]
    drv = _driven(ob)
    loc = Vector(ob.location)
    eul = Euler(ob.rotation_euler, ob.rotation_mode if ob.rotation_mode in ("XYZ", "XZY", "YXZ", "YZX", "ZXY", "ZYX")
                else "XYZ")
    for (path, idx), expr in drv.items():
        kind = parse_expr(expr)
        if path == "rotation_euler":
            eul[idx] = 0.0
        elif path == "location":
            loc[idx] = kind[1] if kind[0] == "wobble" else 0.0
    mat = Matrix.Translation(loc) @ eul.to_matrix().to_4x4() @ Matrix.Diagonal((*ob.scale, 1.0))
    parent = rest_matrix(ob.parent, root, cache) if ob.parent else Matrix.Identity(4)
    cache[ob.name] = parent @ mat
    return cache[ob.name]


def anim_owner(ob, root):
    """Nearest ancestor-or-self that carries a frame driver (a moving pivot), else None."""
    o = ob
    while o is not None and o is not root:
        if _driven(o):
            return o
        o = o.parent
    return None


def mesh_faces(ob, matrix, dg, variant_seed=None):
    """[(mtl, [(pos_mc_px, normal_mc, uv)...])] for one object, triangulating n-gons for the OBJ loader."""
    ev = ob.evaluated_get(dg)
    me = ev.to_mesh()
    bm = bmesh.new()
    bm.from_mesh(me)
    big = [f for f in bm.faces if len(f.verts) > 4]
    if big:
        bmesh.ops.triangulate(bm, faces=big)
    bm.to_mesh(me)
    bm.free()
    me.calc_loop_triangles()
    n3 = matrix.to_3x3().inverted().transposed()
    out = []
    smooth_normals = [cn.vector.copy() for cn in me.corner_normals] if hasattr(me, "corner_normals") else None
    for poly in me.polygons:
        m = ob.material_slots[poly.material_index].material if ob.material_slots else None
        variant = 0
        if variant_seed is not None:  # ore grains: colour per voxel (8 verts per voxel)
            vi = poly.vertices[0] // 8
            variant = (vi * 2654435761 + variant_seed) % 7
        key = mat_entry(m, variant)
        verts = []
        for li in poly.loop_indices:
            v = me.vertices[me.loops[li].vertex_index].co
            nrm = smooth_normals[li] if smooth_normals else poly.normal
            pw = matrix @ (v * 16.0)  # mesh units are blocks; work in px
            pw = Vector((pw.x, pw.y, pw.z))
            nw = (n3 @ nrm).normalized()
            verts.append((mc(pw), mc_dir(nw)))
        out.append((key, verts))
    ev.to_mesh_clear()
    return out


def px_matrix(mat):
    """Model matrices are in Blender units (1 = block); convert translation to px for mesh_faces."""
    m = mat.copy()
    m.translation = mat.translation * 16.0
    return m


# ------------------------------------------------------------------ OBJ writing

def write_obj(path, faces, mtllib="kilovolt:models/obj/kv.mtl", stone_uv=False, center=None):
    """faces: [(mtl, [(pos_px_mc, normal_mc)...])]. Positions written in blocks (px / 16), relative to `center`."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    off = center if center is not None else Vector((0, 0, 0))
    vs, vns, vts, out = {}, {}, {}, []
    by_mat = {}
    for key, verts in faces:
        by_mat.setdefault(key, []).append(verts)
    lines = [f"# generated by blender/kvexport.py", f"mtllib {mtllib}"]
    vlines, nlines, tlines, flines = [], [], [], []

    def idx(d, lst, val, fmt):
        k = tuple(round(x, 5) for x in val)
        if k not in d:
            d[k] = len(d) + 1
            lst.append(fmt.format(*k))
        return d[k]

    for key, polys in sorted(by_mat.items()):
        flines.append(f"usemtl {key}")
        for verts in polys:
            ids = []
            for pos, nrm in verts:
                p = (pos - off) * P
                vi = idx(vs, vlines, (p.x, p.y, p.z), "v {:.5f} {:.5f} {:.5f}")
                ni = idx(vns, nlines, (nrm.x, nrm.y, nrm.z), "vn {:.4f} {:.4f} {:.4f}")
                if key == "tex_stone":
                    a = max(range(3), key=lambda i: abs(nrm[i]))
                    q = pos * P
                    uv = (q.x, q.z) if a == 1 else ((q.z, q.y) if a == 0 else (q.x, q.y))
                    uv = (uv[0] % 1.0000001, uv[1] % 1.0000001)
                else:
                    uv = (0.5, 0.5)
                ti = idx(vts, tlines, uv, "vt {:.5f} {:.5f}")
                ids.append(f"{vi}/{ti}/{ni}")
            flines.append("f " + " ".join(ids))
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines + vlines + tlines + nlines + flines) + "\n")


# ------------------------------------------------------------------ per model

def model_objects(coll):
    root = next(o for o in coll.objects if o.type == "EMPTY" and o.parent is None)
    parts = [o for o in coll.objects if o.type == "MESH" and not o.get("kv_helper")
             and not o.name.endswith("_bounds")]
    return root, parts


def gauge_recolor(faces_by_obj, level):
    out = []
    for ob, faces in faces_by_obj:
        m = re.search(r"gauge_[nsew](\d)", ob.name)
        if m:
            lit = int(m.group(1)) < level
            key = mat_entry(bpy.data.materials["KV_lamp_green" if lit else "KV_led_off"])
            faces = [(key, v) for _, v in faces]
        out.append((ob, faces))
    return out


def glow_remap(glow):
    """Recolours a fitting's glowing parts: lit in `glow`, or (None) unlit plastic / a plain printed sign."""
    def remap(ob, faces):
        if ob.name.startswith("glow_"):
            m = bpy.data.materials["KV_glow_" + glow] if glow else bpy.data.materials["KV_pp_plastic"]
        elif ob.name.startswith("exit_sign") and glow is None:
            m = bpy.data.materials["KV_machine_green"]
        else:
            return faces
        key = mat_entry(m)
        return [(key, v) for _, v in faces]
    return remap


def export_glows(name, coll, sc, index, anims, out):
    for g in (None,) + GLOWS:
        dg = bpy.context.evaluated_depsgraph_get()
        export_model(name, coll, sc, dg, index, anims, out_name=out + ("" if g is None else "_" + g),
                     remap=glow_remap(g))


def export_model(name, coll, sc, dg, index, anims, frame_override=None, out_name=None, filt=None, center=None,
                 body_key=None, remap=None):
    root, parts = model_objects(coll)
    if filt:
        parts = [o for o in parts if filt(o)]
    cache = {}
    root_inv = root.matrix_world.inverted()
    static, moving = [], {}
    seed = (sum(map(ord, name)) * 31) if "ore" in name else None
    for ob in parts:
        if frame_override is not None:
            mat = root_inv @ ob.matrix_world
            owner = None
        else:
            owner = anim_owner(ob, root)
            mat = rest_matrix(ob, root, cache)
        faces = mesh_faces(ob, px_matrix(mat), dg, seed if ob.name.startswith("grains") else None)
        if remap is not None:
            faces = remap(ob, faces)
        if owner is None:
            static.append((ob, faces))
        else:
            moving.setdefault(owner.name, (owner, []))[1].append((ob, faces))
    out = out_name or name
    if name in BATTERIES:
        for level in range(5):
            f = gauge_recolor(static, level)
            write_obj(os.path.join(OBJ_DIR, f"{out}_{level}.obj"), [x for _, fs in f for x in fs])
            index[f"{out}_{level}"] = (f"{out}_{level}", False)
        return
    off = center if center is not None else Vector((0, 0, 0))
    translucent = any(MATS[k][0][3] < 0.99 for _, fs in static for k, _ in fs)
    if body_key is None:
        write_obj(os.path.join(OBJ_DIR, f"{out}.obj"), [x for _, fs in static for x in fs])
        index[out] = (out, translucent)
        if not moving or frame_override is not None:
            return
    else:
        write_obj(os.path.join(ANIM_DIR, f"{out}_body.obj"), [x for _, fs in static for x in fs], center=off)
    # moving parts: one OBJ per pivot, positions relative to nothing (model space); pivots listed in order
    order = []

    def add(owner):
        if owner.name in [o.name for o in order]:
            return
        par = anim_owner(owner.parent, root) if owner.parent else None
        if par is not None and par.name in moving:
            add(par)
        elif par is not None:
            moving.setdefault(par.name, (par, []))
            add(par)
        order.append(owner)

    for owner, _ in list(moving.values()):
        add(owner)
    plist = []
    full = [x for _, fs in static for x in fs]
    for i, owner in enumerate(order):
        faces = [x for _, fs in moving[owner.name][1] for x in fs]
        full += faces
        part_name = f"{out}__{i}"
        write_obj(os.path.join(ANIM_DIR, f"{part_name}.obj"), faces, center=off)
        par = anim_owner(owner.parent, root) if owner.parent else None
        parent_idx = [o.name for o in order].index(par.name) if par is not None else -1
        rest = rest_matrix(owner, root, cache)
        pivot_mc = mc(rest.translation * 16.0) - off
        parent_rest = rest_matrix(owner.parent, root, cache) if owner.parent else Matrix.Identity(4)
        for (path, ci), expr in _driven(owner).items():
            kind = parse_expr(expr)
            if path == "rotation_euler":
                e0 = Euler(owner.rotation_euler, owner.rotation_mode)
                e0[ci] = 0.0
                e1 = e0.copy()
                e1[ci] = 0.5
                d = (e1.to_matrix() @ e0.to_matrix().inverted()).to_quaternion()
                axis = mc_dir((parent_rest.to_3x3() @ d.axis).normalized())
                if kind[0] == "spin":
                    plist.append((part_name, parent_idx, 0, pivot_mc, axis, (kind[1], 0, 0, 0)))
                else:
                    plist.append((part_name, parent_idx, 1, pivot_mc, axis, kind[1:]))
            else:
                axis = mc_dir((parent_rest.to_3x3() @ Vector([1.0 if k == ci else 0.0 for k in range(3)])))
                plist.append((part_name, parent_idx, 2, pivot_mc, axis, kind[1:]))
    reach = max(((v[0] - off - Vector((8, 8, 8))).length for _, vs in full for v in vs), default=8.0) / 16.0
    if body_key is not None:
        anims[body_key] = (plist, False, reach, f"{out}_body")
        return
    write_obj(os.path.join(OBJ_DIR, f"{out}_full.obj"), full)
    index[f"{out}_full"] = (f"{out}_full", translucent)
    anims[out] = (plist, name in ALWAYS, reach, None)


# ------------------------------------------------------------------ special pieces

def box_faces(a, b, key):
    """Axis-aligned box in Minecraft px."""
    x0, y0, z0 = a
    x1, y1, z1 = b
    c = [Vector((x, y, z)) for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)]
    quads = [((0, 1, 3, 2), (-1, 0, 0)), ((4, 6, 7, 5), (1, 0, 0)), ((0, 4, 5, 1), (0, -1, 0)),
             ((2, 3, 7, 6), (0, 1, 0)), ((0, 2, 6, 4), (0, 0, -1)), ((1, 5, 7, 3), (0, 0, 1))]
    return [(key, [(c[i], Vector(n)) for i in q]) for q, n in quads]


def export_distribution_ways(index):
    """The four breaker ways as separate multipart models (on/off/tripped), in Minecraft px like the old ones."""
    white = mat_entry(bpy.data.materials["KV_turbine_white"])
    black = mat_entry(bpy.data.materials["KV_black_paint"])
    slot = mat_entry(bpy.data.materials["KV_dark_steel"])
    red = mat_entry(bpy.data.materials["KV_lamp_red"])
    green = mat_entry(bpy.data.materials["KV_lamp_green"])
    toggle_y = {"on": (8.5, 11.0), "off": (5.5, 8.0), "tripped": (7.0, 9.5)}
    for w, x0 in enumerate((11.25, 8.25, 5.25, 2.25)):  # Minecraft x of way 0..3
        x1 = x0 + 2.5
        for st, (t0, t1) in toggle_y.items():
            f = box_faces((x0, 3.0, -1.0), (x1, 13.0, 0.0), white)
            f += box_faces((x0 + 0.4, 5.2, -1.1), (x1 - 0.4, 11.3, -0.9), slot)
            f += box_faces((x0 + 0.5, t0, -2.5), (x1 - 0.5, t1, -0.9), black)
            f += box_faces((x0 + 0.6, 3.6, -1.05), (x1 - 0.6, 4.6, -0.95), green if st == "off" else red)
            nm = f"distribution_board_way{w}_{st}"
            write_obj(os.path.join(OBJ_DIR, f"{nm}.obj"), f)
            index[nm] = (nm, False)


# ------------------------------------------------------------------ Java tables

def write_java(index, anims, gen_names):
    mapping = {}
    for g in gen_names:
        if g in index:
            mapping[g] = index[g]
            continue
        for s in SUFFIXES[1:]:
            if g.endswith(s) and g[: -len(s)] in index and g[: -len(s)] + "_full" != g:
                mapping[g] = index[g[: -len(s)]]
                break
    # conduit core/arm/inventory, wind turbine item
    for g, src in (("conduit_inventory", "conduit_full_item"), ("wind_turbine_item", "wind_turbine_full")):
        if src in index:
            mapping[g] = index[src]
    ore_tex = {}
    for g in mapping:
        if g.endswith("_ore"):
            ore_tex[g] = "minecraft:block/deepslate" if g.startswith("deepslate_") else "minecraft:block/stone"
    items = {b: f"{b}_full" for b in anims if f"{b}_full" in index}
    lines = ["// GENERATED by blender/kvexport.py - do not edit by hand.",
             "package io.github.grumpydrago.kilovolt.data;", "", "import java.util.Map;", "",
             "/** Which generated block models are replaced by an exported OBJ (blender/), and how. */",
             "final class KVObjModels {",
             "    record Obj(String file, boolean translucent, String stoneTexture) {}", "",
             "    /** Generated block model name -> OBJ (models/obj/<file>.obj). */",
             "    static final Map<String, Obj> MODELS = Map.ofEntries("]
    ents = []
    for g in sorted(mapping):
        f, tr = mapping[g]
        st = ore_tex.get(g)
        ents.append(f'            Map.entry("{g}", new Obj("{f}", {str(tr).lower()}, '
                    f'{("\"" + st + "\"") if st else "null"}))')
    extra = [f'            Map.entry("{k}", new Obj("{k}", {str(v[1]).lower()}, null))' for k, v in sorted(index.items())
             if k.endswith("_full") and k not in mapping]
    lines.append(",\n".join(ents + extra) + ");")
    lines += ["", "    /** Block item -> full model (static + moving parts at rest), so icons show the whole thing. */",
              "    static final Map<String, String> ITEMS = Map.ofEntries("]
    lines.append(",\n".join(f'            Map.entry("{b}", "{m}")' for b, m in sorted(items.items())) + ");")
    lines += ["", "    private KVObjModels() {}", "}", ""]
    with open(os.path.join(JAVA, "data", "KVObjModels.java"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))

    a = ["// GENERATED by blender/kvexport.py - do not edit by hand.",
         "package io.github.grumpydrago.kilovolt.client;", "", "import java.util.List;", "import java.util.Map;", "",
         "/**", " * Moving parts of the exported models, at rest pose in Minecraft px. kind 0 = spin (a = rad per",
         " * Blender frame), 1 = rocking rotation, 2 = sliding (a = base, b = amplitude in rad or px, c = rad per",
         " * frame, d = phase). Blender ran at 24 frames per second; the renderer converts to ticks.", " */",
         "public final class KVAnimations {",
         "    public record Part(String model, int parent, int kind, float px, float py, float pz, float ax, float ay,",
         "                       float az, float a, float b, float c, float d) {}", "",
         "    /** body: a whole formed station's static model (block/anim/<body>), drawn only while formed. */",
         "    public record Block(boolean always, float reach, List<Part> parts, String body) {}", "",
         "    public static final Map<String, Block> BLOCKS = Map.ofEntries("]
    bl = []
    for b, (plist, always, reach, body) in sorted(anims.items()):
        ps = []
        for (pn, par, kind, pv, ax, k) in plist:
            ps.append(f'                    new Part("{pn}", {par}, {kind}, {pv.x:.4f}f, {pv.y:.4f}f, {pv.z:.4f}f, '
                      f'{ax.x:.5f}f, {ax.y:.5f}f, {ax.z:.5f}f, {k[0]:.6f}f, {k[1]:.6f}f, {k[2]:.6f}f, {k[3]:.6f}f)')
        body_s = f'"{body}"' if body else "null"
        bl.append(f'            Map.entry("{b}", new Block({str(always).lower()}, {reach:.3f}f, List.of(\n'
                  + ",\n".join(ps) + f"), {body_s}))")
    a.append(",\n".join(bl) + ");")
    a += ["", "    private KVAnimations() {}", "}", ""]
    with open(os.path.join(JAVA, "client", "KVAnimations.java"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(a))
    # standalone model JSONs for the moving parts
    os.makedirs(ANIM_JSON, exist_ok=True)
    for b, (plist, _, _, body) in anims.items():
        for pn in [p[0] for p in plist] + ([body] if body else []):
            with open(os.path.join(ANIM_JSON, pn + ".json"), "w", encoding="utf-8", newline="\n") as f:
                f.write('{\n  "loader": "neoforge:obj",\n  "model": "kilovolt:models/obj/anim/' + pn + '.obj",\n'
                        '  "flip_v": true,\n  "render_type": "minecraft:cutout",\n'
                        '  "textures": {\n    "white": "kilovolt:block/kv_white",\n'
                        '    "particle": "kilovolt:block/kv_white"\n  }\n}\n')
    return mapping


def write_white_png():
    """16x16 white texture that the OBJ materials tint."""
    path = os.path.join(RES, "textures", "block", "kv_white.png")
    raw = b"".join(b"\x00" + b"\xff\xff\xff\xff" * 16 for _ in range(16))

    def chunk(t, d):
        c = struct.pack(">I", len(d)) + t + d
        return c + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)) + \
        chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


# ------------------------------------------------------------------ run

def run():
    for d in (OBJ_DIR, ANIM_DIR, ANIM_JSON):
        os.makedirs(d, exist_ok=True)
        for f in os.listdir(d):
            if f.endswith((".obj", ".mtl")) or (d == ANIM_JSON and f.endswith(".json")):
                os.remove(os.path.join(d, f))
    win = bpy.context.window_manager.windows[0]
    keep = win.scene
    index, anims = {}, {}
    gen_names = [f[:-5] for f in os.listdir(GENERATED) if f.endswith(".json")]
    done = []
    for sc in bpy.data.scenes:
        if not sc.name.startswith("KiloVolt batch"):
            continue
        win.scene = sc
        top = [c for c in sc.collection.children if c.name.startswith("KiloVolt batch")][0]
        for coll in top.children:
            name = re.sub(r"\.\d+$", "", coll.name)
            routed = name.startswith("rt_")
            name = name[3:] if routed else name
            if not routed and name in SKIP or name.startswith(("run_", "wall_")):
                continue
            if name in BAKE_STATES:
                for var, fr in BAKE_STATES[name].items():
                    sc.frame_set(fr)
                    dg = bpy.context.evaluated_depsgraph_get()
                    export_model(name, coll, sc, dg, index, anims, frame_override=fr, out_name=name + var)
                sc.frame_set(1)
                done.append(name)
                continue
            sc.frame_set(0)
            dg = bpy.context.evaluated_depsgraph_get()
            if name == "floodlight":
                head = next(o for o in coll.objects if re.sub(r"\.\d+$", "", o.name) == "head_tilt")
                keep_tilt = tuple(head.rotation_euler)
                for i, deg in enumerate(FLOOD_TILTS):
                    head.rotation_euler = (math.radians(deg), 0, 0)
                    export_glows(name, coll, sc, index, anims, f"floodlight_{i}")
                head.rotation_euler = keep_tilt
            elif name in GLOW_MODELS:
                export_glows(name, coll, sc, index, anims, name)
            elif name == "photocell_switch":  # built at night (LED on): the day model has it off
                led_off = mat_entry(bpy.data.materials["KV_led_off"])
                day = lambda ob, faces: [(led_off, v) for _, v in faces] if ob.name.startswith("status_led") else faces
                export_model(name, coll, sc, dg, index, anims, remap=day)
                export_model(name, coll, sc, dg, index, anims, out_name="photocell_switch_on")
            elif name == "fault_indicator":  # built showing a fault: the normal model has the LED dark
                led_off = mat_entry(bpy.data.materials["KV_led_off"])
                dark = lambda ob, faces: [(led_off, v) for _, v in faces] if ob.name.startswith("glow_") else faces
                export_model(name, coll, sc, dg, index, anims, remap=dark)
                export_model(name, coll, sc, dg, index, anims, out_name="fault_indicator_fault")
            elif name in FORMED:
                export_model(name, coll, sc, dg, index, anims, center=FORMED_CENTER, body_key=FORMED[name])
            elif name == "conduit":
                core = lambda o: not re.match(r"(tube|coupling|locknut)_", o.name)
                arm = lambda o: re.match(r"(tube|coupling|locknut)_n\b", o.name) is not None
                export_model(name, coll, sc, dg, index, anims, out_name="conduit", filt=core)
                export_model(name, coll, sc, dg, index, anims, out_name="conduit_arm", filt=arm)
                items = lambda o: not re.match(r"(tube|coupling|locknut)_[ew]\b", o.name)
                export_model(name, coll, sc, dg, index, anims, out_name="conduit_full_item", filt=items)
            elif name == "distribution_board":
                export_model(name, coll, sc, dg, index, anims, filt=lambda o: not o.name.startswith("way"))
            else:
                export_model(name, coll, sc, dg, index, anims)
            done.append(name)
            sc.frame_set(1)
    export_distribution_ways(index)
    write_mtl()
    write_white_png()
    mapping = write_java(index, anims, gen_names)
    win.scene = keep
    unmapped = sorted(set(done) - {re.sub(r"_\d$|_full$", "", k) for k in mapping.values() for k in [k[0]]})
    print(f"exported {len(index)} OBJ, {sum(len(a[0]) for a in anims.values())} moving parts on {len(anims)} blocks,"
          f" {len(mapping)} generated models remapped")
    print("exported but not referenced by any generated model:", unmapped)


run()
