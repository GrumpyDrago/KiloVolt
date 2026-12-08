# Batch 8: multiblock casings and ports (unformed building blocks). All are full, non-directional cubes that get
# built into walls, so each side carries the same detail and edges tile cleanly against copies of themselves.
# Sent after kvlib.py.
import math

from mathutils import Vector

SIDES = ("n", "e", "s", "w")


def _fp(side, u, v, d):
    """Face-local (u across, v up, d outward from the face) -> model px."""
    if side == "n":
        return Vector((u, -d, v))
    if side == "s":
        return Vector((16 - u, 16 + d, v))
    if side == "w":
        return Vector((-d, 16 - u, v))
    return Vector((16 + d, u, v))


def fbox(m, name, side, u0, u1, v0, v1, d0, d1, material, bevel=0.1):
    a, b = _fp(side, u0, v0, d0), _fp(side, u1, v1, d1)
    lo = Vector([min(a[i], b[i]) for i in range(3)])
    hi = Vector([max(a[i], b[i]) for i in range(3)])
    return m.box(name, lo, hi, material, bevel=bevel)


def fcyl(m, name, side, u, v, d, r, depth, material, seg=20, bevel=0.1, r2=None, smooth=True):
    return m.cyl(name, _fp(side, u, v, d), r, depth, material, axis="Y" if side in ("n", "s") else "X", seg=seg,
                 bevel=bevel, r2=r2, smooth=smooth)


def fring(m, name, side, u, v, d, ro, ri, depth, material, seg=24):
    return m.ring(name, _fp(side, u, v, d), ro, ri, depth, material, axis="Y" if side in ("n", "s") else "X",
                  seg=seg, bevel=0.05)


def shell(m, material, bevel=0.3):
    return m.box("shell", (0, 0, 0), (16, 16, 16), material, bevel=bevel)


def bolt_rows(m, side, v, material, n=7):
    for k in range(n):
        u = 1.4 + k * (13.2 / (n - 1))
        fcyl(m, f"bolt_{side}_{v}_{k}", side, u, v, 0.15, 0.3, 0.45, material, seg=6, bevel=0, smooth=False)


# ------------------------------------------------------------------ 1 compressor casing

def compressor_casing(m):
    p = m.p
    shell(m, p["light_grey"])
    for s in SIDES:
        fbox(m, f"split_flange_{s}", s, 0.0, 16.0, 7.4, 8.6, -0.1, 0.5, p["light_grey"], bevel=0.1)
        bolt_rows(m, s, 8.0, p["dark_steel"])
        fbox(m, f"panel_seam_{s}", s, 7.9, 8.1, 1.0, 7.2, -0.05, 0.05, p["grey"], bevel=0)
        fcyl(m, f"borescope_{s}", s, 11.5, 12.0, 0.3, 1.2, 0.8, p["light_grey"], seg=20)
        fcyl(m, f"borescope_plug_{s}", s, 11.5, 12.0, 0.75, 0.7, 0.4, p["brass"], seg=6, bevel=0, smooth=False)
        fbox(m, f"stripe_{s}", s, 0.0, 16.0, 1.0, 1.6, -0.05, 0.06, p["blue"], bevel=0)
    m.ring("lift_lug", (8, 8, 16.6), 0.9, 0.5, 0.5, p["dark_steel"], axis="Y", seg=16)
    m.box("lug_base", (7.0, 7.6, 15.9), (9.0, 8.4, 16.4), p["dark_steel"], bevel=0.05)


# ------------------------------------------------------------------ 2 turbine casing (insulated, quilted blankets)

def turbine_casing(m):
    p = m.p
    shell(m, p["heat"])
    for s in SIDES:
        for i in range(2):
            for j in range(2):
                fbox(m, f"blanket_{s}{i}{j}", s, 0.4 + i * 7.7, 7.9 + i * 7.7, 0.4 + j * 7.7, 7.9 + j * 7.7, -0.1,
                     0.6, p["insul"], bevel=0.45)
        for v in (4.15, 11.85):
            fbox(m, f"strap_{s}_{v}", s, 0.0, 16.0, v - 0.3, v + 0.3, 0.5, 0.75, p["steel"], bevel=0.05)
        fcyl(m, f"thermocouple_{s}", s, 12.0, 14.2, 0.6, 0.35, 1.4, p["steel"], seg=10, bevel=0)
    for i in range(2):
        for j in range(2):
            m.box(f"top_blanket{i}{j}", (0.4 + i * 7.7, 0.4 + j * 7.7, 15.9), (7.9 + i * 7.7, 7.9 + j * 7.7, 16.5),
                  p["insul"], bevel=0.45)


# ------------------------------------------------------------------ 3 combustion chamber

def combustion_chamber(m):
    p = m.p
    shell(m, p["heat"])
    for s in SIDES:
        fring(m, f"can_flange_{s}", s, 8.0, 8.0, 0.25, 5.2, 3.6, 0.6, p["dark_steel"], seg=32)
        for k in range(8):
            a = 2 * math.pi * k / 8
            fcyl(m, f"can_bolt_{s}{k}", s, 8 + 4.4 * math.cos(a), 8 + 4.4 * math.sin(a), 0.55, 0.3, 0.5,
                 p["steel"], seg=6, bevel=0, smooth=False)
        fcyl(m, f"liner_{s}", s, 8.0, 8.0, 0.1, 3.6, 0.4, p["heat"], seg=32)
        fcyl(m, f"sight_port_{s}", s, 8.0, 8.0, 0.45, 1.3, 0.4, p["fire"], seg=20, bevel=0)
        fcyl(m, f"igniter_{s}", s, 13.2, 13.2, 0.7, 0.45, 1.4, p["steel"], seg=10)
        fbox(m, f"fuel_stub_{s}", s, 1.6, 3.2, 12.6, 14.2, 0.0, 1.0, p["hazard"], bevel=0.1)
    flicker(p["fire"], 6, 4)


# ------------------------------------------------------------------ 4 fuel intake (gas port)

def fuel_intake(m):
    p = m.p
    shell(m, p["grey"])
    for s in SIDES:
        fcyl(m, f"nozzle_{s}", s, 8.0, 8.0, 0.5, 2.0, 1.2, p["hazard"], seg=24)
        fcyl(m, f"flange_{s}", s, 8.0, 8.0, 1.05, 3.0, 0.5, p["hazard"], seg=28)
        for k in range(6):
            a = 2 * math.pi * k / 6
            fcyl(m, f"flange_bolt_{s}{k}", s, 8 + 2.45 * math.cos(a), 8 + 2.45 * math.sin(a), 1.35, 0.25, 0.4,
                 p["steel"], seg=6, bevel=0, smooth=False)
        fbox(m, f"hazard_band_{s}", s, 0.0, 16.0, 13.4, 14.4, -0.05, 0.06, p["hazard"], bevel=0)
        for k in range(6):
            fbox(m, f"hazard_stripe_{s}{k}", s, 0.6 + k * 2.6, 1.6 + k * 2.6, 13.4, 14.4, 0.05, 0.08, p["black"],
                 bevel=0)
    m.cyl("gauge_stem", (8, 8, 16.6), 0.25, 1.4, p["steel"], seg=8, bevel=0)
    m.cyl("gauge", (8, 8, 17.6), 1.0, 0.4, p["brass"], axis="Y", seg=20)
    m.cyl("gauge_face", (8, 7.75, 17.6), 0.82, 0.1, p["white"], axis="Y", seg=20, bevel=0)
    m.box("valve_body", (6.6, 10.6, 15.9), (9.4, 13.4, 17.4), p["red"], bevel=0.2)
    m.ring("valve_wheel", (8.0, 12.0, 18.2), 1.3, 1.05, 0.25, p["red"], seg=24)
    m.cyl("valve_stem", (8.0, 12.0, 17.7), 0.15, 0.9, p["steel"], seg=8, bevel=0)


# ------------------------------------------------------------------ 5 boiler casing (corrugated cladding)

def boiler_casing(m):
    p = m.p
    shell(m, p["alu"])
    for s in SIDES:
        for k in range(10):
            u = 0.8 + k * 1.6
            m.cyl(f"corrugation_{s}{k}", _fp(s, u, 8.0, 0.0), 0.55, 15.9, p["alu"], axis="Z", seg=12, bevel=0)
        fbox(m, f"seam_{s}", s, 0.0, 16.0, 7.8, 8.2, 0.3, 0.6, p["steel"], bevel=0.05)
        for k in range(5):
            fcyl(m, f"rivet_{s}{k}", s, 1.6 + k * 3.2, 8.0, 0.65, 0.2, 0.2, p["steel"], seg=8, bevel=0)
    m.box("top_plate", (0.2, 0.2, 15.8), (15.8, 15.8, 16.2), p["alu"], bevel=0.1)


# ------------------------------------------------------------------ 6 firebox hatch

def firebox_hatch(m):
    p = m.p
    shell(m, p["cast_iron"])
    for s in SIDES:
        fbox(m, f"door_frame_{s}", s, 3.0, 13.0, 3.0, 12.0, -0.1, 0.7, p["cast_iron"], bevel=0.25)
        fbox(m, f"door_{s}", s, 4.0, 12.0, 4.0, 11.0, 0.5, 1.1, p["dark_steel"], bevel=0.2)
        fbox(m, f"glow_window_{s}", s, 5.6, 10.4, 7.6, 9.6, 1.05, 1.15, p["fire"], bevel=0)
        for k in range(3):
            fbox(m, f"window_bar_{s}{k}", s, 6.8 + k * 1.2, 7.2 + k * 1.2, 7.6, 9.6, 1.1, 1.25, p["dark_steel"],
                 bevel=0)
        fcyl(m, f"hinge_top_{s}", s, 3.4, 9.6, 0.9, 0.45, 1.0, p["steel"], seg=10)
        fcyl(m, f"hinge_bot_{s}", s, 3.4, 5.4, 0.9, 0.45, 1.0, p["steel"], seg=10)
        fbox(m, f"latch_{s}", s, 10.6, 12.6, 6.0, 6.6, 1.0, 1.7, p["steel"], bevel=0.1)
        fbox(m, f"draft_slot_{s}", s, 5.0, 11.0, 4.6, 5.2, 1.05, 1.15, p["black"], bevel=0)
    flicker(p["fire"], 6, 4)


# ------------------------------------------------------------------ 7 water intake (feedwater port)

def water_intake(m):
    p = m.p
    shell(m, p["blue"])
    for s in SIDES:
        fcyl(m, f"nozzle_{s}", s, 8.0, 7.0, 0.5, 2.2, 1.2, p["blue"], seg=24)
        fcyl(m, f"flange_{s}", s, 8.0, 7.0, 1.05, 3.2, 0.5, p["blue"], seg=28)
        for k in range(8):
            a = 2 * math.pi * k / 8
            fcyl(m, f"flange_bolt_{s}{k}", s, 8 + 2.65 * math.cos(a), 7 + 2.65 * math.sin(a), 1.35, 0.25, 0.4,
                 p["steel"], seg=6, bevel=0, smooth=False)
        fcyl(m, f"sight_glass_{s}", s, 13.0, 12.5, 0.3, 0.9, 0.6, p["water"], seg=16, bevel=0)
        fring(m, f"sight_rim_{s}", s, 13.0, 12.5, 0.3, 1.2, 0.85, 0.7, p["steel"], seg=16)
        fbox(m, f"flow_arrow_{s}", s, 2.0, 5.0, 12.2, 12.8, -0.05, 0.06, p["white"], bevel=0)
    m.box("flow_meter", (5.0, 5.0, 15.9), (11.0, 11.0, 17.0), p["light_grey"], bevel=0.3)
    m.box("flow_meter_screen", (6.0, 6.0, 16.95), (10.0, 8.6, 17.1), p["screen"], bevel=0)


# ------------------------------------------------------------------ 8 hydro casing (powerhouse concrete)

def hydro_casing(m):
    p = m.p
    shell(m, p["concrete"], bevel=0.15)
    for s in SIDES:
        for i in range(2):
            for j in range(2):
                fcyl(m, f"tie_hole_{s}{i}{j}", s, 4.0 + i * 8.0, 4.0 + j * 8.0, 0.0, 0.45, 0.2, p["dark_steel"],
                     seg=12, bevel=0)
        fbox(m, f"form_line_{s}", s, 0.0, 16.0, 7.95, 8.05, -0.03, 0.03, p["grey"], bevel=0)
        fbox(m, f"embed_plate_{s}", s, 6.0, 10.0, 13.0, 15.0, -0.05, 0.15, p["galv"], bevel=0.05)
        for u in (6.6, 9.4):
            fcyl(m, f"anchor_{s}_{u}", s, u, 14.0, 0.25, 0.25, 0.3, p["steel"], seg=6, bevel=0, smooth=False)


# ------------------------------------------------------------------ 9 penstock intake (trash rack + gate)

def penstock_intake(m):
    p = m.p
    shell(m, p["concrete"], bevel=0.15)
    for s in SIDES:
        fbox(m, f"opening_{s}", s, 2.0, 14.0, 2.0, 12.0, -0.05, 0.05, p["black"], bevel=0)
        fbox(m, f"gate_frame_top_{s}", s, 1.4, 14.6, 12.0, 13.0, -0.1, 0.6, p["galv"], bevel=0.05)
        fbox(m, f"gate_frame_bot_{s}", s, 1.4, 14.6, 1.0, 2.0, -0.1, 0.6, p["galv"], bevel=0.05)
        for u0 in (1.4, 14.0):
            fbox(m, f"gate_frame_side_{s}_{u0}", s, u0, u0 + 0.6, 1.0, 13.0, -0.1, 0.6, p["galv"], bevel=0.05)
        for k in range(11):
            u = 2.6 + k * 1.1
            fbox(m, f"rack_bar_{s}{k}", s, u, u + 0.25, 2.0, 12.0, 0.1, 0.55, p["dark_steel"], bevel=0)
        fbox(m, f"rack_tie_{s}", s, 2.0, 14.0, 6.8, 7.2, 0.1, 0.6, p["dark_steel"], bevel=0)
    m.box("hoist_base", (4.0, 4.0, 15.9), (12.0, 12.0, 16.5), p["galv"], bevel=0.1)
    m.box("hoist", (5.5, 5.5, 16.4), (10.5, 10.5, 18.0), p["hazard"], bevel=0.3)
    m.cyl("hoist_drum", (8.0, 8.0, 18.6), 0.9, 4.2, p["dark_steel"], axis="X", seg=16)


# ------------------------------------------------------------------ 10 generator terminal (bushing box)

def generator_terminal(m):
    p = m.p
    shell(m, p["red"])
    for s in SIDES:
        fbox(m, f"cover_{s}", s, 1.5, 14.5, 1.5, 12.5, -0.1, 0.5, p["red"], bevel=0.3)
        for k in range(5):
            for v in (2.1, 11.9):
                fcyl(m, f"cover_bolt_{s}{v}{k}", s, 2.4 + k * 2.8, v, 0.55, 0.22, 0.3, p["steel"], seg=6, bevel=0,
                     smooth=False)
        fbox(m, f"danger_{s}", s, 5.0, 11.0, 5.6, 9.4, 0.45, 0.55, p["hazard"], bevel=0)
        fbox(m, f"bolt_symbol_{s}", s, 7.6, 8.4, 6.2, 8.8, 0.5, 0.58, p["black"], bevel=0)
    for i, x in enumerate((4.0, 8.0, 12.0)):
        m.cyl(f"turret{i}", (x, 8.0, 16.4), 1.3, 1.0, p["red"], seg=20)
        bushing(m, f"bushing{i}", (x, 8.0, 16.8), 3.0, 0.5, 1.0, 4, p["porcelain"])


# ------------------------------------------------------------------ 11 refractory casing (firebrick)

def refractory_casing(m):
    p = m.p
    mortar = mat("refractory_mortar", (0.48, 0.44, 0.40), 0.0, 0.95, noise=0.2)
    m.box("core", (0.15, 0.15, 0.15), (15.85, 15.85, 15.85), mortar, bevel=0)
    for s in SIDES:
        for row in range(8):
            off = 0 if row % 2 == 0 else 2.0
            v0 = row * 2.0
            u = -off
            k = 0
            while u < 16:
                u0, u1 = max(u, 0.0), min(u + 4.0, 16.0)
                fbox(m, f"brick_{s}{row}_{k}", s, u0 + 0.08, u1 - 0.08, v0 + 0.08, v0 + 1.92, -0.15, 0.0,
                     p["refractory"], bevel=0.12)
                u += 4.0
                k += 1
    for row in range(4):
        for col in range(2):
            x0 = col * 8.0
            y0 = row * 4.0
            m.box(f"top_brick{row}{col}", (x0 + 0.08, y0 + 0.08, 15.85), (x0 + 7.92, y0 + 3.92, 16.0),
                  p["refractory"], bevel=0.12)


# ------------------------------------------------------------------ 12 graphite electrode (column segment)

def graphite_electrode(m):
    p = m.p
    m.cyl("electrode", (8, 8, 8), 6.5, 16.0, p["graphite"], seg=40, bevel=0)
    m.ring("joint", (8, 8, 0.2), 6.55, 6.3, 0.4, p["black"], seg=40, bevel=0)
    m.ring("joint_top", (8, 8, 15.8), 6.55, 6.3, 0.4, p["black"], seg=40, bevel=0)
    m.cyl("socket", (8, 8, 15.95), 2.6, 0.2, p["black"], seg=24, bevel=0)
    for k in range(4):
        m.ring(f"thread{k}", (8, 8, 15.7 - k * 0.0), 2.6 - k * 0.5, 2.4 - k * 0.5, 0.15, p["dark_steel"], seg=24,
               bevel=0)
    for k in range(6):
        a = 2 * math.pi * k / 6
        ob = m.mesh_obj(f"machining{k}", _box_mesh(-0.04, 6.45, 1.0, 0.04, 6.55, 15.0), p["dark_steel"],
                        Vector((8, 8, 0)) * P)
        ob.rotation_euler = (0, 0, a)


# ------------------------------------------------------------------ 13 furnace transformer

def furnace_transformer(m):
    p = m.p
    m.box("tank", (1.6, 1.6, 0.0), (14.4, 14.4, 13.0), p["tx_grey"], bevel=0.4)
    m.box("cover", (1.3, 1.3, 12.8), (14.7, 14.7, 13.8), p["tx_grey"], bevel=0.2)
    for s in SIDES:
        for k in range(6):
            u = 3.0 + k * 2.0
            # fins run from the tank wall (1.6 px in) out to the block face
            fbox(m, f"fin_{s}{k}", s, u, u + 0.4, 1.5, 11.5, -1.8, -0.05, p["tx_grey"], bevel=0.05)
        for v in (1.4, 11.6):
            fbox(m, f"header_{s}_{v}", s, 2.6, 13.8, v - 0.4, v + 0.4, -1.8, -0.3, p["tx_grey"], bevel=0.1)
    for i, x in enumerate((4.0, 8.0, 12.0)):
        m.box(f"lv_bus{i}", (x - 1.2, 5.5, 13.6), (x + 1.2, 10.5, 16.0), p["copper"], bevel=0.1)
        for k in range(3):
            m.box(f"lv_bus{i}_lam{k}", (x - 1.25, 5.5 + k * 1.8, 15.0), (x + 1.25, 6.1 + k * 1.8, 16.05),
                  p["copper"], bevel=0.03)
        for y in (6.5, 9.5):
            m.cyl(f"bus_bolt{i}_{y}", (x + 1.25, y, 15.4), 0.3, 0.4, p["steel"], axis="X", seg=6, bevel=0,
                  smooth=False)
    m.box("tap_changer", (1.8, 11.4, 13.6), (5.0, 14.2, 15.4), p["tx_grey"], bevel=0.2)  # on the cover, clear of the fins
    m.box("tap_window", (2.2, 11.3, 14.2), (4.6, 11.45, 15.0), p["screen"], bevel=0)
    m.box("rating_plate", (10.4, 11.8, 13.75), (14.0, 14.0, 13.9), p["alu"], bevel=0)


# ------------------------------------------------------------------ build + show

ITEMS = [
    ("compressor_casing", compressor_casing, (0, 0, 0), "Compressor casing"),
    ("turbine_casing", turbine_casing, (2.5, 0, 0), "Turbine casing"),
    ("combustion_chamber", combustion_chamber, (5, 0, 0), "Combustion chamber"),
    ("fuel_intake", fuel_intake, (7.5, 0, 0), "Fuel intake"),
    ("boiler_casing", boiler_casing, (10, 0, 0), "Boiler casing"),
    ("firebox_hatch", firebox_hatch, (12.5, 0, 0), "Firebox hatch"),
    ("water_intake", water_intake, (15, 0, 0), "Water intake"),
    ("hydro_casing", hydro_casing, (0, 3, 0), "Hydro casing"),
    ("penstock_intake", penstock_intake, (2.5, 3, 0), "Penstock intake"),
    ("generator_terminal", generator_terminal, (5, 3, 0), "Generator terminal"),
    ("refractory_casing", refractory_casing, (7.5, 3, 0), "Refractory casing"),
    ("graphite_electrode", graphite_electrode, (10, 3, 0), "Graphite electrode"),
    ("furnace_transformer", furnace_transformer, (12.5, 3, 0), "Furnace transformer"),
]

sc, root, ground = fresh_scene("KiloVolt batch 8 - casings")
built = []
for name, fn, origin, text in ITEMS:
    m = Model(name, origin, root)
    fn(m)
    m.label(text, 18)
    built.append((name, len(m.coll.objects)))
# tiling demo: 2 x 2 walls so the seams between copies can be judged
for i, (fn, x0) in enumerate(((compressor_casing, 0.0), (boiler_casing, 3.0), (refractory_casing, 6.0),
                             (turbine_casing, 9.0), (hydro_casing, 12.0))):
    for dx in (0, 1):
        for dz in (0, 1):
            wm = Model(f"wall_{fn.__name__}_{dx}{dz}", (x0 + dx, 6.0, dz), root)
            fn(wm)
            for ob in wm.coll.objects:
                if ob.name.endswith("_bounds"):
                    ob.hide_viewport = True

show(sc, ground, (16, 7))
print(built)
