# Batch 7: cables, conduit, routes (tray, catwalk, trench), pole, junction box, lamp, FE outlet and load bank.
# Cables and conduit are built from a core plus one arm per connected side (the blockstate multipart),
# shown here as junctions so every arm shape is visible. Sent after kvlib.py.
import math

from mathutils import Vector

DIRS = {  # arm direction -> (axis, sign)
    "n": ("Y", -1), "s": ("Y", 1), "w": ("X", -1), "e": ("X", 1), "d": ("Z", -1), "u": ("Z", 1)}


def _arm_center(d, length):
    axis, sgn = DIRS[d]
    c = [8.0, 8.0, 8.0]
    c["XYZ".index(axis)] = 8.0 + sgn * length / 2
    return tuple(c)


# Cables lie on the floor of the block and only rise where they connect upward. Each horizontal arm runs from
# the block centre to the face along a gentle, slightly different bulge (a laid cable, not a pipe); its two ends
# stay on the centre line so neighbouring blocks join without a step. Printed jacket marks follow the run.
LAY = {"n": 0.45, "s": -0.4, "e": 0.35, "w": -0.4}  # sideways lie per arm (px); sin^2 keeps both ends flat
HDIR = {"n": Vector((0, -1, 0)), "s": Vector((0, 1, 0)), "e": Vector((1, 0, 0)), "w": Vector((-1, 0, 0))}


def _arm_path(d, ry, steps=14):
    c = Vector((8.0, 8.0, ry + 0.02))
    if d == "u":
        return [c + Vector((0, 0, (16.0 - c.z) * i / steps)) for i in range(steps + 1)]
    if d == "d":
        return [c, Vector((8.0, 8.0, 0.0))]
    dv = HDIR[d]
    side = Vector((-dv.y, dv.x, 0))
    return [c + dv * (8.0 * i / steps) + side * (LAY[d] * math.sin(math.pi * i / steps) ** 2)
            for i in range(steps + 1)]


def _prints(m, d, ry, rx, mark_mat, flat=False):
    """Short printed marks on top of the jacket, aligned with the run."""
    if d not in HDIR:
        return
    pts = _arm_path(d, ry, steps=20)
    for k, i in enumerate((6, 13)):
        p0, p1 = pts[i], pts[i + 1]
        t = (p1 - p0).normalized()
        ob = m.mesh_obj(f"print_{d}{k}", _box_mesh(-1.1, -rx * (0.18 if flat else 0.1), -0.03,
                                                   1.1, rx * (0.18 if flat else 0.1), 0.03), mark_mat,
                        Vector((p0.x, p0.y, p0.z + ry - 0.005)) * P)
        ob.rotation_euler = (0, 0, math.atan2(t.y, t.x))


def round_cable(m, r, material, arms, mark=None):
    m.sphere("core", (8, 8, r + 0.02), r, material, seg=20)
    for d in arms:
        tube(m, f"arm_{d}", _arm_path(d, r), r, material, seg=18)  # caps hide inside the neighbour when joined
        if mark is not None:
            _prints(m, d, r, r, mark)


def flat_cable(m, w, h, material, arms, mark=None):
    """Flat twin-and-earth lying flat: rounded-rectangle section w wide, h thick."""
    m.box("core", (8 - w / 2, 8 - w / 2, 0.02), (8 + w / 2, 8 + w / 2, h + 0.02), material, bevel=h * 0.45)
    for d in arms:
        tube(m, f"arm_{d}", _arm_path(d, h / 2), w / 2, material, ry=h / 2, seg=24, squareness=5.0,
             up_hint=(0, 1, 0))
        if mark is not None:
            _prints(m, d, h / 2, w / 2, mark, flat=True)


CABLE_ARMS = ("n", "s", "e", "u")


def light_lv_cable(m):
    round_cable(m, 0.9, m.p["cable_grey"], CABLE_ARMS, mark=m.p["black"])


def standard_lv_cable(m):
    round_cable(m, 1.25, m.p["cable_black"], CABLE_ARMS, mark=m.p["cable_white"])


def heavy_lv_cable(m):
    round_cable(m, 1.7, m.p["cable_black"], CABLE_ARMS, mark=m.p["hazard"])


def light_lv_twin_cable(m):
    flat_cable(m, 2.2, 0.9, m.p["cable_grey"], CABLE_ARMS, mark=m.p["black"])


def standard_lv_twin_cable(m):
    flat_cable(m, 3.0, 1.2, m.p["cable_grey"], CABLE_ARMS, mark=m.p["black"])


def mv_cable(m):
    round_cable(m, 2.1, m.p["cable_red"], CABLE_ARMS, mark=m.p["black"])


def laid_run(m, name, x, floor, r, material, mark, lean=0.0, steps=16):
    """A cable laid along a route lane (north-south), resting on `floor`, with a slight sideways lie."""
    pts = [Vector((x + lean * math.sin(math.pi * i / steps) ** 2, 16.0 * i / steps, floor + r))
           for i in range(steps + 1)]
    tube(m, name, pts, r, material, seg=18)
    for k, i in enumerate((3, 11)):
        p0, p1 = pts[i], pts[i + 1]
        t = (p1 - p0).normalized()
        ob = m.mesh_obj(f"{name}_print{k}", _box_mesh(-1.1, -r * 0.1, -0.03, 1.1, r * 0.1, 0.03), mark,
                        Vector((p0.x, p0.y, p0.z + r - 0.005)) * P)
        ob.rotation_euler = (0, 0, math.atan2(t.y, t.x))


# ------------------------------------------------------------------ conduit (galvanised EMT + conduit body)

def conduit(m):
    p = m.p
    m.box("body", (5.0, 5.0, 5.0), (11.0, 11.0, 11.0), p["galv"], bevel=0.6)
    m.box("body_lid", (5.4, 5.4, 10.9), (10.6, 10.6, 11.3), p["galv"], bevel=0.2)
    for x in (5.9, 10.1):
        for y in (5.9, 10.1):
            m.cyl(f"lid_screw_{x}_{y}", (x, y, 11.35), 0.3, 0.2, p["steel"], seg=10, bevel=0)
    for d in ("n", "s", "e", "w"):
        axis = DIRS[d][0]
        m.cyl(f"tube_{d}", _arm_center(d, 8.0), 2.4, 8.0, p["galv"], axis=axis, seg=24, bevel=0)
        sgn = DIRS[d][1]
        c = [8.0, 8.0, 8.0]
        c["XYZ".index(axis)] = 8.0 + sgn * 7.4
        m.cyl(f"coupling_{d}", tuple(c), 2.75, 1.2, p["galv"], axis=axis, seg=24, bevel=0.1)
        c2 = [8.0, 8.0, 8.0]
        c2["XYZ".index(axis)] = 8.0 + sgn * 3.25  # locknut sitting on the body face (body face at 3.0)
        m.cyl(f"locknut_{d}", tuple(c2), 2.9, 0.6, p["galv"], axis=axis, seg=6, bevel=0.05, smooth=False)


# ------------------------------------------------------------------ utility pole (treated wood)

def utility_pole(m):
    p = m.p
    m.cyl("pole", (8, 8, 8), 3.0, 16.0, p["wood"], seg=20, bevel=0)
    for k in range(5):
        a = 2 * math.pi * k / 5 + 0.4
        # seasoning checks (cracks) in the wood surface
        ck = m.mesh_obj(f"check{k}", _box_mesh(-0.05, 2.75, 2.0 + k * 2.6, 0.05, 3.03, 4.5 + k * 2.6), p["black"],
                        Vector((8, 8, 0)) * P)
        ck.rotation_euler = (0, 0, a)
    for i, (z, a) in enumerate(((4.0, 0.0), (10.0, math.pi))):
        ob = m.mesh_obj(f"step{i}", _box_mesh(2.6, -0.25, -0.25, 5.2, 0.25, 0.25), p["galv"], Vector((8, 8, z)) * P)
        ob.rotation_euler = (0, 0, a)
        tip = m.mesh_obj(f"step{i}_tip", _box_mesh(4.9, -0.25, 0.0, 5.2, 0.25, 1.0), p["galv"],
                         Vector((8, 8, z)) * P)
        tip.rotation_euler = (0, 0, a)
    m.pipe("ground_wire", [(8.0, 10.9, 0.0), (8.0, 10.9, 16.0)], 0.18, p["copper"], elbows=False)
    for z in (2.0, 7.0, 12.0):
        m.box(f"staple{z}", (7.6, 10.7, z - 0.15), (8.4, 11.15, z + 0.15), p["galv"], bevel=0)
    m.box("pole_tag", (6.8, 4.85, 6.0), (9.2, 5.15, 7.6), p["alu"], bevel=0)
    m.cyl("tag_nail", (8.0, 4.8, 6.8), 0.15, 0.4, p["steel"], axis="Y", seg=8, bevel=0)


# ------------------------------------------------------------------ junction box (cast aluminium, glands all round)

def junction_box(m):
    p = m.p
    m.box("box", (1.5, 1.5, 0.6), (14.5, 14.5, 13.0), p["alu"], bevel=0.8)
    m.box("lid", (1.2, 1.2, 12.8), (14.8, 14.8, 14.6), p["alu"], bevel=0.6)
    for x in (2.3, 13.7):
        for y in (2.3, 13.7):
            m.cyl(f"lid_bolt_{x}_{y}", (x, y, 14.65), 0.45, 0.3, p["steel"], seg=6, bevel=0, smooth=False)
    for i, x in enumerate((1.5, 14.5)):
        for y in (3.0, 13.0):
            m.box(f"foot_{i}_{y}", (x - 1.0, y - 1.0, 0), (x + 1.0, y + 1.0, 1.0), p["alu"], bevel=0.2)
    for d in ("n", "s", "e", "w"):
        axis, sgn = DIRS[d]
        c = [8.0, 8.0, 7.0]
        c["XYZ".index(axis)] = 8.0 + sgn * 7.2
        m.cyl(f"gland_{d}", tuple(c), 1.5, 1.6, p["black"], axis=axis, seg=6, bevel=0.1, smooth=False)
        c2 = list(c)
        c2["XYZ".index(axis)] = 8.0 + sgn * 7.9
        m.cyl(f"gland_seal_{d}", tuple(c2), 1.1, 0.4, p["rubber"], axis=axis, seg=16, bevel=0)
    m.cyl("selector_base", (8, 8, 14.8), 2.2, 0.6, p["dark_steel"], seg=24)
    sp = pivot(m, "tap_selector", (8, 8, 15.1))
    m.cyl("knob", (0, 0, 0.4), 1.4, 0.8, p["black"], seg=24, parent=sp)
    m.box("pointer", (-0.2, 0.0, 0.7), (0.2, 1.9, 0.95), p["white"], bevel=0, parent=sp)
    for k, a in enumerate((-40, 0, 40)):
        ob = m.mesh_obj(f"tap_mark{k}", _box_mesh(-0.15, 2.0, 0.0, 0.15, 2.9, 0.1), p["white"],
                        Vector((8, 8, 14.55)) * P)  # painted on the lid, starting under the selector base
        ob.rotation_euler = (0, 0, math.radians(a))
    m.box("earth_label", (3.0, 1.35, 9.0), (6.0, 1.5, 11.0), p["lamp_green"], bevel=0)


# ------------------------------------------------------------------ cable tray (ladder tray, straight N-S, 3 cables)

LANES = {0: 3.5, 1: 6.5, 2: 9.5, 3: 12.5}


def cable_tray(m):
    p = m.p
    for i in range(4):
        y = 1.0 + i * 4.0
        m.box(f"rung{i}", (0.8, y, 0.0), (15.2, y + 1.4, 1.0), p["galv"], bevel=0.1)
    for x0, x1, nm in ((0.0, 1.0, "w"), (15.0, 16.0, "e")):
        m.box(f"rail_{nm}", (x0, 0.0, 0.0), (x1, 16.0, 4.0), p["galv"], bevel=0.15)
        m.box(f"rail_{nm}_lip", (x0 - 0.2 if nm == "w" else x0, 0.0, 3.6), (x1 if nm == "w" else x1 + 0.2, 16.0, 4.0),
              p["galv"], bevel=0.05)
        for k in range(4):
            m.box(f"rail_{nm}_slot{k}", (x0 - 0.02, 2.0 + k * 4.0, 1.5), (x1 + 0.02, 3.4 + k * 4.0, 2.5), p["black"],
                  bevel=0)
    lanes = {0: (1.7, "cable_black", "hazard", 0.3), 1: (0.9, "cable_grey", "black", -0.25),
             3: (2.1, "cable_red", "black", 0.2)}  # heavy LV, light LV, MV
    for slot, (r, mtl, mk, lean) in lanes.items():
        x = LANES[slot]
        laid_run(m, f"cable_lane{slot}", x, 1.0, r, p[mtl], p[mk], lean=lean)
        for y in (5.0, 13.0):  # ties sit on rungs (y 5..6.4, 13..14.4)
            m.ring(f"tie_lane{slot}_{y}", (x, y + 0.7, 1.0 + r), r + 0.18, r - 0.05, 0.35, p["black"], axis="Y",
                   seg=20, bevel=0)


# ------------------------------------------------------------------ catwalk (grating deck over a cable shelf)

def catwalk(m):
    p = m.p
    for x0, x1, nm in ((0.0, 1.0, "w"), (15.0, 16.0, "e")):
        m.box(f"stringer_{nm}", (x0, 0.0, 9.0), (x1, 16.0, 16.0), p["galv"], bevel=0.15)
        m.box(f"toe_board_{nm}", (x0, 0.0, 15.8), (x1, 16.0, 16.4), p["hazard"], bevel=0.05)
    for i in range(4):
        y = 1.0 + i * 4.0
        m.box(f"shelf_rung{i}", (0.8, y, 9.0), (15.2, y + 1.4, 10.0), p["galv"], bevel=0.1)
    for k in range(13):
        x = 1.6 + k * 1.05
        m.box(f"bearing_bar{k}", (x, 0.0, 13.0), (x + 0.22, 16.0, 16.0), p["galv"], bevel=0.02)
    for j in range(5):
        y = 0.5 + j * 3.75
        m.box(f"cross_bar{j}", (1.0, y, 15.4), (15.0, y + 0.3, 15.9), p["galv"], bevel=0.02)
    for i in range(2):
        y = 3.0 + i * 10.0
        m.box(f"deck_beam{i}", (1.0, y, 12.4), (15.0, y + 0.8, 13.2), p["galv"], bevel=0.05)
    for slot, (r, mtl) in {0: (1.25, "cable_black"), 2: (0.9, "cable_grey")}.items():
        x = LANES[slot]
        laid_run(m, f"cable_lane{slot}", x, 10.0, r, p[mtl], p["cable_white" if mtl == "cable_black" else "black"],
                 lean=0.3 if slot == 0 else -0.3)


# ------------------------------------------------------------------ cable trench (concrete trough, chequer lid)

def cable_trench(m):
    p = m.p
    m.box("floor", (0.0, 0.0, 0.0), (16.0, 16.0, 2.0), p["concrete"], bevel=0.1)
    m.box("wall_w", (0.0, 0.0, 1.8), (2.4, 16.0, 14.2), p["concrete"], bevel=0.2)
    m.box("wall_e", (13.6, 0.0, 1.8), (16.0, 16.0, 14.2), p["concrete"], bevel=0.2)
    m.box("ledge_w", (2.2, 0.0, 13.0), (3.2, 16.0, 14.0), p["galv"], bevel=0.05)
    m.box("ledge_e", (12.8, 0.0, 13.0), (13.8, 16.0, 14.0), p["galv"], bevel=0.05)
    for k in range(2):
        y0 = k * 8.0
        m.box(f"cover{k}", (2.6, y0 + 0.05, 13.9), (13.4, y0 + 7.95, 15.0), p["steel"], bevel=0.1)
        for r in range(6):
            for c in range(9):
                x = 3.4 + c * 1.15
                y = y0 + 0.9 + r * 1.2 + (0.4 if c % 2 else 0)
                ob = m.mesh_obj(f"chequer{k}_{r}_{c}", _box_mesh(-0.35, -0.08, 0, 0.35, 0.08, 0.12), p["steel"],
                                Vector((x, y, 15.0)) * P)
                ob.rotation_euler = (0, 0, math.radians(45 if (r + c) % 2 else -45))
        m.box(f"lift_slot{k}", (7.2, y0 + 3.6, 14.96), (8.8, y0 + 4.4, 15.02), p["black"], bevel=0)
    for slot, (x, r, mtl, lean) in enumerate(((4.8, 1.7, "cable_black", 0.4), (8.0, 2.1, "cable_red", -0.3),
                                               (11.2, 1.7, "cable_black", 0.35))):
        laid_run(m, f"trench_cable{slot}", x, 2.2, r, p[mtl], p["hazard" if mtl == "cable_black" else "black"],
                 lean=lean)
    m.box("cable_bed", (2.4, 0.0, 1.9), (13.6, 16.0, 2.2), p["concrete"], bevel=0)


# ------------------------------------------------------------------ lamp (caged bulkhead, lit)

def lamp(m):
    p = m.p
    m.box("base", (1.0, 1.0, 0.0), (15.0, 15.0, 2.4), p["dark_steel"], bevel=0.4)
    m.box("top", (1.0, 1.0, 13.6), (15.0, 15.0, 16.0), p["dark_steel"], bevel=0.4)
    for x in (1.0, 13.6):
        for y in (1.0, 13.6):
            m.box(f"corner_{x}_{y}", (x, y, 2.2), (x + 1.4, y + 1.4, 13.8), p["dark_steel"], bevel=0.2)
    m.box("diffuser", (2.4, 2.4, 2.4), (13.6, 13.6, 13.6), p["frosted"], bevel=0.3)
    m.cyl("tube", (8, 8, 8.0), 1.6, 9.6, p["lamp_glow"], seg=20)
    for z in (3.0, 13.0):
        m.cyl(f"tube_socket{z}", (8, 8, z), 1.9, 0.8, p["white"], seg=20)
    for side in ("n", "s", "e", "w"):
        for k in range(3):
            z = 4.8 + k * 3.2
            if side in ("n", "s"):
                y = 1.6 if side == "n" else 14.4
                m.box(f"cage_{side}{k}", (2.2, y - 0.25, z - 0.25), (13.8, y + 0.25, z + 0.25), p["dark_steel"],
                      bevel=0.05)
            else:
                x = 1.6 if side == "w" else 14.4
                m.box(f"cage_{side}{k}", (x - 0.25, 2.2, z - 0.25), (x + 0.25, 13.8, z + 0.25), p["dark_steel"],
                      bevel=0.05)
    m.cyl("gland_top", (8, 8, 16.2), 1.0, 0.8, p["black"], seg=6, bevel=0.05, smooth=False)
    flicker(p["lamp_glow"], 6, 0.6)


# ------------------------------------------------------------------ FE outlet (power interface to other mods)

def fe_outlet(m):
    p = m.p
    m.box("box", (1.5, 1.5, 0.0), (14.5, 14.5, 14.0), p["light_grey"], bevel=0.6)
    m.box("lid", (1.3, 1.3, 13.8), (14.7, 14.7, 15.2), p["light_grey"], bevel=0.4)
    for d in ("n", "s", "e", "w"):
        axis, sgn = DIRS[d]
        c = [8.0, 8.0, 7.0]
        c["XYZ".index(axis)] = 8.0 + sgn * 6.9
        m.cyl(f"socket_{d}", tuple(c), 2.8, 1.2, p["red"], axis=axis, seg=24)
        c2 = list(c)
        c2["XYZ".index(axis)] = 8.0 + sgn * 7.55
        m.cyl(f"socket_face_{d}", tuple(c2), 2.2, 0.3, p["black"], axis=axis, seg=24, bevel=0)
        for k in range(5):
            a = 2 * math.pi * k / 5
            cc = list(c2)
            u, v = 1.2 * math.cos(a), 1.2 * math.sin(a)
            if axis == "Y":
                cc[0] += u
                cc[2] += v
            else:
                cc[1] += u
                cc[2] += v
            cc["XYZ".index(axis)] += sgn * 0.1
            m.cyl(f"pin_{d}{k}", tuple(cc), 0.25, 0.3, p["brass"], axis=axis, seg=8, bevel=0)
        cl = list(c)
        cl["XYZ".index(axis)] = 8.0 + sgn * 7.0  # straddles the box face and the socket rim
        cl[2] += 2.9
        m.box(f"socket_lid_hinge_{d}", Vector(cl) - Vector((0.8 if axis == "Y" else 0.4, 0.4 if axis == "Y" else 0.8,
                                                              0.3)),
              Vector(cl) + Vector((0.8 if axis == "Y" else 0.4, 0.4 if axis == "Y" else 0.8, 0.3)), p["red"], bevel=0.05)
    m.box("fe_label", (5.0, 5.0, 15.15), (11.0, 11.0, 15.3), p["hazard"], bevel=0)
    m.cyl("ready_lamp", (8.0, 8.0, 15.45), 0.6, 0.4, p["lamp_green"], seg=16, bevel=0)


# ------------------------------------------------------------------ FE load bank (resistor bank with fans)

def fe_load_bank(m):
    p = m.p
    m.box("frame", (0.6, 0.6, 0.0), (15.4, 15.4, 1.0), p["dark_steel"], bevel=0.1)
    m.box("cabinet", (0.8, 0.8, 0.8), (15.2, 15.2, 13.6), p["hazard"], bevel=0.5)
    for side in ("n", "s", "e", "w"):
        for k in range(5 if side == "n" else 7):  # front louvres stop under the control plate
            z = 2.0 + k * 1.4
            if side in ("n", "s"):
                y = 0.7 if side == "n" else 15.3
                m.box(f"louvre_{side}{k}", (2.5, y - 0.12, z), (13.5, y + 0.12, z + 0.6), p["black"], bevel=0)
            else:
                x = 0.7 if side == "w" else 15.3
                m.box(f"louvre_{side}{k}", (x - 0.12, 2.5, z), (x + 0.12, 13.5, z + 0.6), p["black"], bevel=0)
    m.box("top_deck", (1.0, 1.0, 13.4), (15.0, 15.0, 14.0), p["dark_steel"], bevel=0.1)
    for i, (x, y) in enumerate(((4.5, 4.5), (11.5, 4.5), (4.5, 11.5), (11.5, 11.5))):
        m.ring(f"fan_ring{i}", (x, y, 14.4), 3.2, 2.85, 0.9, p["dark_steel"], seg=32)
        axial_fan(m, f"fan{i}_spin", (x, y, 14.4), 2.75, 5, p["grey"], axis="Z", deg=28 + i * 3)
        m.box(f"fan_guard{i}", (x - 3.0, y - 0.1, 14.75), (x + 3.0, y + 0.1, 14.9), p["dark_steel"], bevel=0)
        m.box(f"fan_guard_b{i}", (x - 0.1, y - 3.0, 14.75), (x + 0.1, y + 3.0, 14.9), p["dark_steel"], bevel=0)
    m.box("control_plate", (4.0, 0.55, 9.6), (12.0, 0.85, 12.8), p["dark_steel"], bevel=0.1)
    for i in range(3):
        m.cyl(f"step_dial{i}", (5.6 + i * 2.4, 0.4, 11.2), 0.8, 0.5, p["black"], axis="Y", seg=16)
        m.box(f"dial_mark{i}", (5.5 + i * 2.4, 0.1, 11.3), (5.7 + i * 2.4, 0.2, 11.9), p["white"], bevel=0)
    m.box("kw_display", (4.6, 0.45, 12.0), (8.6, 0.6, 12.6), p["screen"], bevel=0)


# ------------------------------------------------------------------ build + show

ITEMS = [
    ("light_lv_cable", light_lv_cable, (0, 0, 0), "Light LV"),
    ("standard_lv_cable", standard_lv_cable, (1.5, 0, 0), "Standard LV"),
    ("heavy_lv_cable", heavy_lv_cable, (3, 0, 0), "Heavy LV"),
    ("light_lv_twin_cable", light_lv_twin_cable, (4.5, 0, 0), "Light twin"),
    ("standard_lv_twin_cable", standard_lv_twin_cable, (6, 0, 0), "Standard twin"),
    ("mv_cable", mv_cable, (7.5, 0, 0), "MV cable"),
    ("conduit", conduit, (9.5, 0, 0), "Conduit"),
    ("utility_pole", utility_pole, (11.5, 0, 0), "Utility pole"),
    ("junction_box", junction_box, (13.5, 0, 0), "Junction box"),
    ("cable_tray", cable_tray, (0, 3, 0), "Cable tray"),
    ("catwalk", catwalk, (2.5, 3, 0), "Catwalk"),
    ("cable_trench", cable_trench, (5, 3, 0), "Cable trench"),
    ("lamp", lamp, (7.5, 3, 0), "Lamp"),
    ("fe_outlet", fe_outlet, (10, 3, 0), "FE outlet"),
    ("fe_load_bank", fe_load_bank, (12.5, 3, 0), "FE load bank"),
]

sc, root, ground = fresh_scene("KiloVolt batch 7 - cables")
built = []
for name, fn, origin, text in ITEMS:
    m = Model(name, origin, root)
    fn(m)
    m.label(text, 16)
    built.append((name, len(m.coll.objects)))
show(sc, ground, (15, 4))
print(built)
