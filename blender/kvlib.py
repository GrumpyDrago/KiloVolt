# KiloVolt Blender modelling helpers. Runs inside Blender (sent over the MCP add-on socket).
#
# Conventions
#   1 Blender unit = 1 Minecraft block; all helper sizes are in pixels (1 px = 1/16 block).
#   A model's block space is x 0..16 (left->right), y 0..16 (front->back), z 0..16 (up).
#   The front of a model faces -Y, which maps to Minecraft north (the facing models are drawn in).
#   Moving parts are separate objects named "*_spin"; their spin is a frame driver (press Space to play).
import math

import bmesh
import bpy
from mathutils import Euler, Matrix, Vector

P = 1.0 / 16.0
_mats = {}

# Level of detail. Review scenes use 1.0 / 2 / 0; the game export rebuilds with lighter settings
# (fewer round segments, single bevels, no hairline bevels) so blocks stay cheap to render in bulk.
LOD_SEG = 1.0
LOD_BEVEL = 2
LOD_MIN_BEVEL = 0.0


def _seg(n):
    return max(6, int(round(n * LOD_SEG)))


def px(v):
    return Vector(v) * P


# ---------------------------------------------------------------- materials

def mat(name, color, metallic=0.0, rough=0.5, emit=None, emit_strength=0.0, noise=0.15, clearcoat=0.0,
        alpha=1.0):
    """Principled material with a little procedural roughness/colour variation so surfaces don't read as CG-flat."""
    key = "KV_" + name
    if key in _mats:
        return _mats[key]
    m = bpy.data.materials.get(key) or bpy.data.materials.new(key)
    m.use_nodes = True
    nt = m.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.location = (-300, 0)
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    col = (*color, 1.0)
    bsdf.inputs["Base Color"].default_value = col
    bsdf.inputs["Metallic"].default_value = metallic
    bsdf.inputs["Roughness"].default_value = rough
    if clearcoat:
        bsdf.inputs["Coat Weight"].default_value = clearcoat
    if alpha < 1.0:
        bsdf.inputs["Alpha"].default_value = alpha
        if hasattr(m, "surface_render_method"):
            m.surface_render_method = "BLENDED"
        m.use_backface_culling = False
    if emit is not None:
        bsdf.inputs["Emission Color"].default_value = (*emit, 1.0)
        bsdf.inputs["Emission Strength"].default_value = emit_strength
    if noise > 0:
        tc = nt.nodes.new("ShaderNodeTexCoord")
        tc.location = (-1200, 0)
        nz = nt.nodes.new("ShaderNodeTexNoise")
        nz.location = (-1000, 0)
        nz.inputs["Scale"].default_value = 18.0
        nz.inputs["Detail"].default_value = 6.0
        nt.links.new(tc.outputs["Object"], nz.inputs["Vector"])
        # roughness wobble
        rr = nt.nodes.new("ShaderNodeMapRange")
        rr.location = (-700, -200)
        rr.inputs["To Min"].default_value = max(0.0, rough - noise)
        rr.inputs["To Max"].default_value = min(1.0, rough + noise)
        nt.links.new(nz.outputs["Fac"], rr.inputs["Value"])
        nt.links.new(rr.outputs["Result"], bsdf.inputs["Roughness"])
        # colour wobble (grime)
        mix = nt.nodes.new("ShaderNodeMix")
        mix.data_type = "RGBA"
        mix.blend_type = "MULTIPLY"
        mix.location = (-600, 150)
        mix.inputs["Factor"].default_value = noise * 1.2
        mix.inputs["A"].default_value = col
        nt.links.new(nz.outputs["Fac"], mix.inputs["B"])  # greyscale grime; the colour output tinted metals brown
        nt.links.new(mix.outputs["Result"], bsdf.inputs["Base Color"])
    _mats[key] = m
    return m


def palette():
    """The shared KiloVolt material set."""
    return {
        "steel": mat("steel", (0.55, 0.56, 0.58), 1.0, 0.38),
        "galv": mat("galvanised", (0.66, 0.68, 0.70), 0.55, 0.55, noise=0.15),
        "dark_steel": mat("dark_steel", (0.10, 0.10, 0.11), 0.8, 0.5),
        "cast_iron": mat("cast_iron", (0.08, 0.08, 0.085), 0.6, 0.7, noise=0.2),
        "black": mat("black_paint", (0.02, 0.02, 0.022), 0.0, 0.45),
        "rubber": mat("rubber", (0.015, 0.015, 0.015), 0.0, 0.85, noise=0.05),
        "yellow": mat("genset_yellow", (0.85, 0.55, 0.03), 0.0, 0.35, clearcoat=0.3),
        "green": mat("machine_green", (0.08, 0.22, 0.13), 0.0, 0.4, clearcoat=0.2),
        "grey": mat("machine_grey", (0.32, 0.34, 0.36), 0.0, 0.45),
        "light_grey": mat("light_grey", (0.62, 0.64, 0.65), 0.0, 0.45),
        "white": mat("turbine_white", (0.86, 0.87, 0.86), 0.0, 0.3, noise=0.06, clearcoat=0.4),
        "blue": mat("motor_blue", (0.05, 0.16, 0.38), 0.0, 0.35, clearcoat=0.3),
        "red": mat("valve_red", (0.55, 0.04, 0.03), 0.0, 0.35, clearcoat=0.2),
        "orange": mat("safety_orange", (0.9, 0.25, 0.02), 0.0, 0.4),
        "copper": mat("copper", (0.80, 0.42, 0.25), 1.0, 0.3),
        "brass": mat("brass", (0.78, 0.60, 0.25), 1.0, 0.3),
        "alu": mat("aluminium_cladding", (0.75, 0.77, 0.78), 0.8, 0.35, noise=0.1),
        "concrete": mat("concrete", (0.45, 0.44, 0.41), 0.0, 0.9, noise=0.3),
        "rust": mat("rusted_steel", (0.22, 0.12, 0.07), 0.3, 0.8, noise=0.2),
        "heat": mat("heat_tinted_steel", (0.20, 0.17, 0.19), 1.0, 0.38, noise=0.08),
        "porcelain": mat("porcelain_brown", (0.30, 0.12, 0.06), 0.0, 0.15, noise=0.03, clearcoat=0.8),
        "glass": mat("glass", (0.6, 0.75, 0.8), 0.0, 0.05, noise=0.0, alpha=0.3),
        "fire": mat("firebox_glow", (0.1, 0.03, 0.0), 0.0, 0.6, emit=(1.0, 0.35, 0.05), emit_strength=8.0),
        "screen": mat("screen_green", (0.0, 0.05, 0.0), 0.0, 0.2, emit=(0.2, 1.0, 0.3), emit_strength=3.0,
                      noise=0.0),
        "lamp_red": mat("lamp_red", (0.3, 0.0, 0.0), 0.0, 0.2, emit=(1.0, 0.05, 0.02), emit_strength=4.0,
                        noise=0.0),
        "lamp_green": mat("lamp_green", (0.0, 0.3, 0.0), 0.0, 0.2, emit=(0.1, 1.0, 0.1), emit_strength=4.0,
                          noise=0.0),
        "insul": mat("insulation_jacket", (0.80, 0.80, 0.76), 0.0, 0.8, noise=0.2),
        "hazard": mat("hazard_yellow", (0.95, 0.75, 0.02), 0.0, 0.4),
        "crusher": mat("crusher_orange", (0.72, 0.30, 0.05), 0.0, 0.4, clearcoat=0.2),
        "refractory": mat("refractory_brick", (0.60, 0.42, 0.27), 0.0, 0.9, noise=0.25),
        "graphite": mat("graphite", (0.06, 0.06, 0.065), 0.3, 0.55, noise=0.1),
        "molten": mat("molten_metal", (0.2, 0.05, 0.0), 0.0, 0.4, emit=(1.0, 0.55, 0.12), emit_strength=10.0,
                      noise=0.0),
        "arc": mat("arc_glow", (0.1, 0.1, 0.2), 0.0, 0.4, emit=(0.75, 0.8, 1.0), emit_strength=12.0, noise=0.0),
        "froth": mat("mineral_froth", (0.55, 0.52, 0.45), 0.2, 0.35, noise=0.4),
        "plastic": mat("pp_plastic", (0.86, 0.86, 0.83), 0.0, 0.45, noise=0.05),
        "silicon": mat("silicon_ingot", (0.20, 0.22, 0.27), 1.0, 0.25, noise=0.05),
        "pcb": mat("fr4_board", (0.08, 0.32, 0.12), 0.0, 0.35, noise=0.1),
        "water": mat("water", (0.10, 0.25, 0.30), 0.0, 0.05, noise=0.0, alpha=0.6),
        "laminate": mat("laminated_core", (0.12, 0.12, 0.13), 0.7, 0.45, noise=0.25),
        "pressboard": mat("pressboard", (0.55, 0.40, 0.22), 0.0, 0.7, noise=0.2),
        "crust": mat("alumina_crust", (0.70, 0.68, 0.62), 0.0, 0.95, noise=0.35),
        "chlorine": mat("chlorine_line", (0.62, 0.70, 0.18), 0.0, 0.4),
        "o2blue": mat("oxygen_blue", (0.35, 0.55, 0.80), 0.0, 0.35, clearcoat=0.3),
        "ceramic": mat("ceramic_white", (0.90, 0.89, 0.85), 0.0, 0.2, noise=0.03, clearcoat=0.6),
        "coil_glow": mat("heater_coil_glow", (0.3, 0.05, 0.0), 0.6, 0.4, emit=(1.0, 0.32, 0.05),
                         emit_strength=6.0, noise=0.0),
        "tx_grey": mat("transformer_grey", (0.46, 0.48, 0.49), 0.1, 0.45, noise=0.12),
        "pad_green": mat("padmount_green", (0.17, 0.28, 0.19), 0.0, 0.45, noise=0.12, clearcoat=0.2),
        "polymer": mat("silicone_polymer", (0.42, 0.43, 0.45), 0.0, 0.6, noise=0.08),
        "wood": mat("treated_wood", (0.16, 0.11, 0.07), 0.0, 0.85, noise=0.3),
        "pv_cell": mat("pv_cell", (0.015, 0.03, 0.10), 0.15, 0.22, noise=0.04, clearcoat=0.6),
        "backsheet": mat("pv_backsheet", (0.85, 0.86, 0.86), 0.0, 0.5, noise=0.02),
        "lead": mat("lead_plate", (0.22, 0.22, 0.24), 0.6, 0.6, noise=0.2),
        "nickel": mat("nickel_plated", (0.72, 0.70, 0.64), 1.0, 0.22, noise=0.06),
        "led_off": mat("led_off", (0.03, 0.05, 0.03), 0.0, 0.3, noise=0.0),
        "cable_grey": mat("cable_grey_pvc", (0.52, 0.53, 0.54), 0.0, 0.45, noise=0.05),
        "cable_black": mat("cable_black_pvc", (0.035, 0.035, 0.04), 0.0, 0.42, noise=0.05),
        "cable_red": mat("cable_red_xlpe", (0.50, 0.05, 0.04), 0.0, 0.40, noise=0.05),
        "cable_white": mat("cable_white_pvc", (0.80, 0.80, 0.78), 0.0, 0.45, noise=0.04),
        "lamp_glow": mat("lamp_glow", (0.9, 0.85, 0.7), 0.0, 0.3, emit=(1.0, 0.86, 0.6), emit_strength=6.0, noise=0.0),
        "frosted": mat("frosted_glass", (0.85, 0.87, 0.88), 0.0, 0.6, noise=0.0, alpha=0.55),
        "creative": mat("creative_purple", (0.18, 0.04, 0.28), 0.7, 0.3, noise=0.08, clearcoat=0.5),
        "creative_glow": mat("creative_glow", (0.3, 0.0, 0.4), 0.0, 0.3, emit=(0.85, 0.25, 1.0),
                             emit_strength=8.0, noise=0.0),
    }


# ---------------------------------------------------------------- object plumbing

class Model:
    """One model: an Empty at the model's block-space origin, a collection, and helpers that add parts to it."""

    def __init__(self, name, origin, parent_coll, size=(1, 1, 1)):
        self.name = name
        self.coll = bpy.data.collections.new(name)
        parent_coll.children.link(self.coll)
        self.root = bpy.data.objects.new(name, None)
        self.root.empty_display_type = "PLAIN_AXES"
        self.root.empty_display_size = 0.2
        self.root.location = origin
        self.coll.objects.link(self.root)
        self.size = size
        self.p = palette()
        self._bounds()

    def _bounds(self):
        # wire box showing the block footprint (not rendered, not exported)
        sx, sy, sz = self.size
        ob = self.mesh_obj(self.name + "_bounds", _box_mesh(0, 0, 0, sx * 16, sy * 16, sz * 16), None,
                           Vector((0, 0, 0)))
        ob.display_type = "WIRE"
        ob.hide_render = True
        ob["kv_helper"] = True

    def mesh_obj(self, name, bm, material, loc, parent=None):
        me = bpy.data.meshes.new(name)
        bm.to_mesh(me)
        bm.free()
        if material is not None:
            me.materials.append(material)
        ob = bpy.data.objects.new(name, me)
        self.coll.objects.link(ob)
        ob.parent = parent or self.root
        ob.location = loc
        return ob

    # --- primitives (all px)

    def box(self, name, a, b, material, bevel=0.35, parent=None, rot=None):
        """Axis-aligned box from corner a to corner b (px). Object origin is the box centre."""
        a, b = Vector(a), Vector(b)
        c = (a + b) / 2
        d = b - a
        ob = self.mesh_obj(name, _box_mesh(-d.x / 2, -d.y / 2, -d.z / 2, d.x / 2, d.y / 2, d.z / 2), material,
                           c * P if parent is None else c * P, parent)
        if rot:
            ob.rotation_euler = Euler([math.radians(r) for r in rot])
        if bevel:
            _bevel(ob, bevel * P)
        return ob

    def cyl(self, name, center, radius, depth, material, axis="Z", r2=None, seg=32, bevel=0.25, parent=None,
            smooth=True, rot=None):
        """Cylinder (or cone frustum if r2 given) centred at center (px), along axis."""
        bm = bmesh.new()
        bmesh.ops.create_cone(bm, cap_ends=True, cap_tris=False, segments=_seg(seg), radius1=radius * P,
                              radius2=(r2 if r2 is not None else radius) * P, depth=depth * P)
        _orient(bm, axis)
        ob = self.mesh_obj(name, bm, material, Vector(center) * P, parent)
        if rot:
            ob.rotation_euler = Euler([math.radians(r) for r in rot])
        if smooth:
            _smooth(ob)
        if bevel:
            _bevel(ob, bevel * P, segments=2)
        return ob

    def ring(self, name, center, r_out, r_in, depth, material, axis="Z", seg=40, parent=None, bevel=0.2):
        bm = _ring_mesh(r_out * P, r_in * P, depth * P, _seg(seg))
        _orient(bm, axis)
        ob = self.mesh_obj(name, bm, material, Vector(center) * P, parent)
        _smooth(ob)
        if bevel:
            _bevel(ob, bevel * P, segments=2)
        return ob

    def sphere(self, name, center, radius, material, scale=(1, 1, 1), seg=24, parent=None, half=False):
        bm = bmesh.new()
        bmesh.ops.create_uvsphere(bm, u_segments=_seg(seg), v_segments=max(4, _seg(seg) // 2), radius=radius * P)
        if half:
            bmesh.ops.delete(bm, geom=[v for v in bm.verts if v.co.z < -1e-6], context="VERTS")
        bmesh.ops.scale(bm, vec=Vector(scale), verts=bm.verts)
        ob = self.mesh_obj(name, bm, material, Vector(center) * P, parent)
        _smooth(ob)
        return ob

    def pipe(self, name, points, radius, material, seg=16, elbows=True, parent=None):
        """Pipe through a list of px points, with ball elbows. Returns the parts."""
        parts = []
        pts = [Vector(p) for p in points]
        for i in range(len(pts) - 1):
            a, b = pts[i], pts[i + 1]
            d = b - a
            bm = bmesh.new()
            bmesh.ops.create_cone(bm, cap_ends=True, segments=_seg(seg), radius1=radius * P, radius2=radius * P,
                                  depth=d.length * P)
            q = Vector((0, 0, 1)).rotation_difference(d.normalized())
            bmesh.ops.rotate(bm, verts=bm.verts, cent=(0, 0, 0), matrix=q.to_matrix())
            ob = self.mesh_obj(f"{name}_{i}", bm, material, (a + b) / 2 * P, parent)
            _smooth(ob)
            parts.append(ob)
        if elbows:
            for i in range(1, len(pts) - 1):
                parts.append(self.sphere(f"{name}_elbow{i}", pts[i], radius * 1.02, material, seg=16,
                                         parent=parent))
        return parts

    def flange(self, name, center, r, axis, material, bolts=8, thick=0.6, parent=None):
        """Pipe flange disc with a bolt circle."""
        f = self.cyl(name, center, r, thick, material, axis=axis, seg=32, bevel=0.1, parent=parent)
        c = Vector(center)
        for i in range(bolts):
            a = 2 * math.pi * i / bolts
            off = _axis_offset(axis, (r * 0.78) * math.cos(a), (r * 0.78) * math.sin(a))
            self.cyl(f"{name}_bolt{i}", c + off, r * 0.09, thick + 0.5, self.p["dark_steel"], axis=axis, seg=6,
                     bevel=0, smooth=False, parent=parent)
        return f

    def label(self, text, height_px):
        cu = bpy.data.curves.new(self.name + "_label", "FONT")
        cu.body = text
        cu.size = 0.22
        cu.align_x = "CENTER"
        ob = bpy.data.objects.new(self.name + "_label", cu)
        self.coll.objects.link(ob)
        ob.parent = self.root
        ob.location = (self.size[0] / 2, -0.15, height_px * P + 0.25)
        ob.rotation_euler = (math.radians(90), 0, 0)
        ob.hide_render = True
        ob["kv_helper"] = True
        return ob


def spin(ob, axis, deg_per_frame):
    """Drive a rotation channel from the frame number (endless, no keyframes needed)."""
    idx = "XYZ".index(axis)
    fc = ob.driver_add("rotation_euler", idx)
    fc.driver.type = "SCRIPTED"
    fc.driver.expression = f"frame*{math.radians(deg_per_frame):.6f}"
    ob["kv_spin_axis"] = axis
    ob["kv_spin_deg_per_frame"] = deg_per_frame


def wobble(ob, axis, amp_deg, period_frames, phase=0.0, prop="rotation_euler", offset=0.0):
    """Oscillate a channel: rotation (degrees) by default, or location (px) with prop='location'."""
    idx = "XYZ".index(axis)
    fc = ob.driver_add(prop, idx)
    amp = math.radians(amp_deg) if prop == "rotation_euler" else amp_deg * P
    base = offset if prop == "rotation_euler" else ob.location[idx]
    fc.driver.type = "SCRIPTED"
    fc.driver.expression = f"{base:.6f}+{amp:.6f}*sin(frame*{2 * math.pi / period_frames:.6f}+{phase:.4f})"


def flicker(material, base, amp):
    """Make a material's emission strength flicker (arcs, molten metal, fire)."""
    sock = material.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"]
    fc = sock.driver_add("default_value")
    fc.driver.type = "SCRIPTED"
    fc.driver.expression = f"{base}+{amp}*abs(sin(frame*1.73)*sin(frame*0.61+1.3))"


def flywheel(m, name, center, r_out, r_in, width, axis, material, spokes=6, deg=12, hub_r=None):
    """Spoked wheel spinning about axis ('X' or 'Y' or 'Z'). Returns the pivot."""
    pv = pivot(m, name, center)
    m.ring(name + "_rim", (0, 0, 0), r_out, r_in, width, material, axis=axis, parent=pv)
    m.cyl(name + "_hub", (0, 0, 0), hub_r or r_out * 0.18, width * 1.4, m.p["steel"], axis=axis, parent=pv)
    rot_idx = "XYZ".index(axis)
    for i in range(spokes):
        # spoke built along the axis that is radial once rotated about `axis`
        if axis == "X":
            bm = _box_mesh(-width * 0.25, -0.35, r_out * 0.15, width * 0.25, 0.35, r_in + 0.1)
        elif axis == "Y":
            bm = _box_mesh(-0.35, -width * 0.25, r_out * 0.15, 0.35, width * 0.25, r_in + 0.1)
        else:
            bm = _box_mesh(-0.35, r_out * 0.15, -width * 0.25, 0.35, r_in + 0.1, width * 0.25)
        ob = m.mesh_obj(f"{name}_spoke{i}", bm, material, Vector((0, 0, 0)), pv)
        e = [0.0, 0.0, 0.0]
        e[rot_idx] = 2 * math.pi * i / spokes
        ob.rotation_euler = e
    spin(pv, axis, deg)
    return pv


def bushing(m, name, base, length, r_core, r_shed, sheds, material, tilt=(0, 0, 0), cap_mat=None, stud=True,
            parent=None):
    """Bushing / post insulator: core + alternating cone sheds + metal cap and line stud, standing on `base` (px)
    and tilted by `tilt` (degrees). The core starts 0.3 px inside whatever it stands on, so it reads as attached."""
    pv = pivot(m, name, base, parent=parent)
    pv.rotation_euler = [math.radians(t) for t in tilt]
    m.cyl(name + "_core", (0, 0, length / 2 - 0.3), r_core, length + 0.6, material, seg=20, parent=pv)
    for k in range(sheds):
        z = length * (k + 0.75) / (sheds + 0.5)
        r = r_shed if k % 2 == 0 else r_shed * 0.78
        m.cyl(f"{name}_shed{k}", (0, 0, z), r_core * 1.05, 0.55, material, r2=r, seg=24, bevel=0.08, parent=pv)
    m.cyl(name + "_cap", (0, 0, length + 0.2), r_core * 1.35, 0.9, cap_mat or m.p["galv"], seg=20, parent=pv)
    if stud:
        m.cyl(name + "_stud", (0, 0, length + 1.0), r_core * 0.5, 1.2, m.p["copper"], seg=10, bevel=0, parent=pv)
    return pv


def bar(m, name, a, b, w, t, material, overlap=0.25, parent=None):
    """Square bar from point a to b (px), extended `overlap` px past both ends so it sinks into what it joins."""
    a, b = Vector(a), Vector(b)
    d = b - a
    L = d.length
    bm = _box_mesh(-w / 2, -t / 2, -overlap, w / 2, t / 2, L + overlap)
    q = Vector((0, 0, 1)).rotation_difference(d.normalized())
    bmesh.ops.rotate(bm, verts=bm.verts, cent=(0, 0, 0), matrix=q.to_matrix())
    return m.mesh_obj(name, bm, material, a * P, parent)


def axial_fan(m, name, center, radius, blades, material, axis="Y", pitch=28, deg=30):
    """Axial fan spinning about X, Y or Z (blades built for Y; the pivot is turned for the other axes)."""
    pv = pivot(m, name, center)
    if axis == "X":
        pv.rotation_euler = (0, 0, math.radians(90))
    elif axis == "Z":
        pv.rotation_mode = "YXZ"  # spin (Y) applied first, then X 90 tips the spin axis up to Z
        pv.rotation_euler = (math.radians(90), 0, 0)
    m.cyl(name + "_hub", (0, 0, 0), radius * 0.2, 0.9, m.p["dark_steel"], axis="Y", parent=pv)
    for i in range(blades):
        a = 2 * math.pi * i / blades
        w = radius * 0.35
        ob = m.mesh_obj(f"{name}_blade{i}", _box_mesh(-w / 2, -0.07, radius * 0.12, w / 2, 0.07, radius * 0.97),
                        material, Vector((0, 0, 0)), pv)
        ob.rotation_euler = (Matrix.Rotation(a, 3, "Y") @ Matrix.Rotation(math.radians(pitch), 3, "Z")).to_euler()
    spin(pv, "Y", deg)
    return pv


def tube(m, name, points, rx, material, ry=None, seg=18, squareness=2.0, up_hint=(0, 1, 0), caps=True,
         parent=None):
    """Sweep a section along a px polyline as ONE smooth mesh (cables, hoses).
    rx = half-width across the run, ry = half-height (defaults to rx: round). squareness > 2 gives a rounded
    rectangle (flat twin cable). Horizontal runs keep their height axis up; vertical runs use up_hint."""
    ry = rx if ry is None else ry
    seg = _seg(seg)
    pts = [Vector(p) for p in points]
    bm = bmesh.new()
    rings = []
    for i, pnt in enumerate(pts):
        t = (pts[min(i + 1, len(pts) - 1)] - pts[max(i - 1, 0)]).normalized()
        up = Vector((0, 0, 1)) if abs(t.z) < 0.9 else Vector(up_hint)
        n = (up - t * t.dot(up)).normalized()
        b = t.cross(n)
        ring = []
        for k in range(seg):
            a = 2 * math.pi * k / seg
            c, s = math.cos(a), math.sin(a)
            u = rx * math.copysign(abs(c) ** (2 / squareness), c)
            v = ry * math.copysign(abs(s) ** (2 / squareness), s)
            ring.append(bm.verts.new((pnt + b * u + n * v) * P))
        rings.append(ring)
    for r0, r1 in zip(rings, rings[1:]):
        for k in range(seg):
            bm.faces.new((r0[k], r0[(k + 1) % seg], r1[(k + 1) % seg], r1[k]))
    if caps:
        bm.faces.new(list(reversed(rings[0])))
        bm.faces.new(rings[-1])
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    ob = m.mesh_obj(name, bm, material, Vector((0, 0, 0)), parent)
    _smooth(ob)
    return ob


def pivot(model, name, center, parent=None):
    """Empty used as a rotation pivot for an assembly of parts (children placed relative to it, px)."""
    e = bpy.data.objects.new(name, None)
    e.empty_display_type = "PLAIN_AXES"
    e.empty_display_size = 0.03
    model.coll.objects.link(e)
    e.parent = parent or model.root
    e.location = Vector(center) * P
    return e


def blade_mesh(length, root_chord, tip_chord, twist_root, twist_tip, root_len=0.12, seg=14, sections=12,
               thick=0.18):
    """Wind-turbine blade along +Z (px), chord along X, thickness along Y, rotor axis = Y.
    A round root fairs into an airfoil; chord peaks at ~20% span then tapers; twist washes out to the tip."""
    bm = bmesh.new()
    rings = []
    for si in range(sections + 1):
        t = si / sections
        z = t * length
        if t < root_len:
            k = t / root_len
            chord = root_chord * (0.45 + 0.55 * k)
            th = chord * (0.9 - 0.6 * k)
        else:
            k = (t - root_len) / (1 - root_len)
            peak = 0.12
            chord = (root_chord * (1 + 0.15 * (k / peak)) if k < peak else
                     root_chord * 1.15 + (tip_chord - root_chord * 1.15) * ((k - peak) / (1 - peak)) ** 0.8)
            th = chord * (thick * (1 - 0.5 * k))
        tw = math.radians(twist_root + (twist_tip - twist_root) * t)
        ring = []
        for j in range(seg):
            a = 2 * math.pi * j / seg
            # cambered teardrop: thicker towards the leading edge (+x)
            x = 0.5 * chord * math.cos(a)
            lead = 0.5 + 0.5 * math.cos(a)
            y = 0.5 * th * math.sin(a) * (0.4 + 0.6 * lead) + 0.08 * th * (1 - math.cos(a) ** 2)
            x -= 0.15 * chord  # pitch axis at ~35% chord
            v = Vector((x * math.cos(tw) - y * math.sin(tw), x * math.sin(tw) + y * math.cos(tw), z))
            ring.append(bm.verts.new(v * P))
        rings.append(ring)
    for r0, r1 in zip(rings, rings[1:]):
        for j in range(seg):
            bm.faces.new((r0[j], r0[(j + 1) % seg], r1[(j + 1) % seg], r1[j]))
    bm.faces.new(list(reversed(rings[0])))
    tipc = bm.verts.new(sum((v.co for v in rings[-1]), Vector()) / seg + Vector((0, 0, 0.4 * P)))
    for j in range(seg):
        bm.faces.new((rings[-1][j], rings[-1][(j + 1) % seg], tipc))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    return bm


# ---------------------------------------------------------------- mesh internals

def _box_mesh(x0, y0, z0, x1, y1, z1):
    bm = bmesh.new()
    bmesh.ops.create_cube(bm, size=1.0)
    for v in bm.verts:
        v.co = Vector((x0 if v.co.x < 0 else x1, y0 if v.co.y < 0 else y1, z0 if v.co.z < 0 else z1)) * P
    return bm


def _ring_mesh(ro, ri, h, seg):
    bm = bmesh.new()
    loops = []
    for (r, z) in ((ro, -h / 2), (ro, h / 2), (ri, h / 2), (ri, -h / 2)):
        loops.append([bm.verts.new((r * math.cos(2 * math.pi * i / seg), r * math.sin(2 * math.pi * i / seg), z))
                      for i in range(seg)])
    for k in range(4):
        a, b = loops[k], loops[(k + 1) % 4]
        for i in range(seg):
            bm.faces.new((a[i], a[(i + 1) % seg], b[(i + 1) % seg], b[i]))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    return bm


def _orient(bm, axis):
    if axis == "X":
        bmesh.ops.rotate(bm, verts=bm.verts, cent=(0, 0, 0), matrix=Matrix.Rotation(math.radians(90), 3, "Y"))
    elif axis == "Y":
        bmesh.ops.rotate(bm, verts=bm.verts, cent=(0, 0, 0), matrix=Matrix.Rotation(math.radians(90), 3, "X"))


def _axis_offset(axis, u, v):
    return {"X": Vector((0, u, v)), "Y": Vector((u, 0, v)), "Z": Vector((u, v, 0))}[axis]


def _smooth(ob):
    me = ob.data
    me.shade_smooth()
    if hasattr(me, "set_sharp_from_angle"):
        me.set_sharp_from_angle(angle=math.radians(35))


def _bevel(ob, width, segments=2):
    if width < LOD_MIN_BEVEL * P:
        return None
    m = ob.modifiers.new("Bevel", "BEVEL")
    m.width = width
    m.segments = max(1, min(segments, LOD_BEVEL))
    m.limit_method = "ANGLE"
    m.angle_limit = math.radians(40)
    m.harden_normals = False
    return m


# ---------------------------------------------------------------- scene

def fresh_scene(name):
    """A new scene for a review batch, shown in the active window. The user's own scenes are left alone."""
    old = bpy.data.scenes.get(name)
    if old:
        for coll in list(old.collection.children_recursive):
            for ob in list(coll.objects):
                bpy.data.objects.remove(ob, do_unlink=True)
            bpy.data.collections.remove(coll)
        bpy.data.scenes.remove(old)
    sc = bpy.data.scenes.new(name)
    sc.render.fps = 24
    sc.frame_start, sc.frame_end = 1, 240
    sc.unit_settings.system = "METRIC"
    root = bpy.data.collections.new(name + " models")
    sc.collection.children.link(root)
    # ground with a one-block grid so sizes read in Minecraft terms
    gm = mat("ground_grid", (0.25, 0.27, 0.25), 0.0, 0.9, noise=0.0)
    nt = gm.node_tree
    if not any(n.type == "TEX_CHECKER" for n in nt.nodes):
        ck = nt.nodes.new("ShaderNodeTexChecker")
        ck.inputs["Scale"].default_value = 1.0
        ck.inputs["Color1"].default_value = (0.20, 0.22, 0.20, 1)
        ck.inputs["Color2"].default_value = (0.26, 0.28, 0.26, 1)
        tc = nt.nodes.new("ShaderNodeTexCoord")
        nt.links.new(tc.outputs["Object"], ck.inputs["Vector"])
        nt.links.new(ck.outputs["Color"], nt.nodes["Principled BSDF"].inputs["Base Color"])
    me = bpy.data.meshes.new("ground")
    bm = bmesh.new()
    bmesh.ops.create_grid(bm, x_segments=1, y_segments=1, size=0.5)
    bm.to_mesh(me)
    bm.free()
    me.materials.append(gm)
    g = bpy.data.objects.new("KV_ground", me)
    g["kv_helper"] = True
    sc.collection.objects.link(g)
    sun_d = bpy.data.lights.new("KV_sun", "SUN")
    sun_d.energy = 3.5
    sun_d.angle = math.radians(3)
    sun = bpy.data.objects.new("KV_sun", sun_d)
    sun.rotation_euler = (math.radians(50), math.radians(10), math.radians(35))
    sc.collection.objects.link(sun)
    if sc.world is None:
        sc.world = bpy.data.worlds.new(name + " world")
    return sc, root, g


def show(sc, ground, extent):
    """Put the scene in the active window, size the ground, and frame everything in Material Preview."""
    ground.scale = (extent[0] + 4, extent[1] + 4, 1)
    ground.location = (extent[0] / 2 - 1, extent[1] / 2, 0)
    win = bpy.context.window_manager.windows[0]
    win.scene = sc
    for area in win.screen.areas:
        if area.type == "VIEW_3D":
            space = area.spaces.active
            space.shading.type = "MATERIAL"
            space.overlay.show_relationship_lines = False
            r3 = space.region_3d
            r3.view_perspective = "PERSP"
            r3.view_location = Vector((extent[0] / 2, extent[1] / 2, 1.2))
            r3.view_rotation = Euler((math.radians(62), 0, math.radians(-28))).to_quaternion()
            r3.view_distance = max(extent) * 0.95 + 4
    sc.frame_set(1)
