# Batch 2: processing machines (all single full blocks, facing north = -Y). Sent after kvlib.py.
import math

from mathutils import Vector


def rbox(m, name, a, b, material, parent, rot):
    """Box given in the parent's frame, rotated about the parent's origin (spokes, ribs, jaws)."""
    ob = m.mesh_obj(name, _box_mesh(*a, *b), material, Vector((0, 0, 0)), parent)
    ob.rotation_euler = [math.radians(r) for r in rot]
    return ob


# ------------------------------------------------------------------ 1 jaw crusher

def jaw_crusher(m):
    p = m.p
    m.box("base", (0.5, 0.5, 0), (15.5, 15.5, 1.5), p["dark_steel"], bevel=0.3)
    for i, x in enumerate((3.0, 11.8)):
        m.box(f"cheek{i}", (x, 1.8, 1.5), (x + 1.2, 13.2, 11.0), p["crusher"], bevel=0.4)
        m.box(f"bearing{i}", (x - 0.2, 7.2, 10.4), (x + 1.4, 9.8, 12.6), p["crusher"], bevel=0.3)
    m.box("front_frame", (4.2, 1.8, 1.5), (11.8, 2.4, 11.0), p["crusher"], bevel=0.2)
    m.box("fixed_jaw", (4.2, 2.4, 2.5), (11.8, 4.0, 11.0), p["cast_iron"], bevel=0.2)
    for i in range(6):
        m.box(f"fixed_tooth{i}", (4.4, 3.9, 3.0 + i * 1.3), (11.6, 4.4, 3.5 + i * 1.3), p["cast_iron"], bevel=0.1)
    jp = pivot(m, "swing_jaw_wobble", (8, 8.5, 11.4))
    m.box("pitman", (-3.6, -1.6, -9.0), (3.6, 1.0, 0.4), p["crusher"], bevel=0.3, parent=jp)
    m.box("swing_jaw", (-3.4, -2.6, -8.6), (3.4, -1.6, -0.6), p["cast_iron"], bevel=0.1, parent=jp)
    for i in range(6):
        m.box(f"swing_tooth{i}", (-3.4, -3.1, -8.0 + i * 1.3), (3.4, -2.6, -7.5 + i * 1.3), p["cast_iron"],
              bevel=0.1, parent=jp)
    wobble(jp, "X", 3.5, 12)
    m.cyl("ecc_shaft", (8, 8.5, 11.4), 0.7, 13.6, p["steel"], axis="X")
    flywheel(m, "flywheel_left_spin", (1.9, 8.5, 11.4), 4.2, 3.4, 1.0, "X", p["cast_iron"], spokes=6, deg=24)
    flywheel(m, "flywheel_right_spin", (14.1, 8.5, 11.4), 4.2, 3.4, 1.2, "X", p["cast_iron"], spokes=6, deg=24)
    m.box("toggle_seat", (5.0, 11.8, 2.5), (11.0, 13.2, 5.0), p["crusher"], bevel=0.2)
    m.cyl("tension_rod", (8, 14.0, 3.6), 0.35, 3.2, p["steel"], axis="Y", seg=10)
    for i in range(5):
        m.ring(f"spring{i}", (8, 13.6 + i * 0.45, 3.6), 0.9, 0.65, 0.25, p["red"], axis="Y", bevel=0)
    m.cyl("motor", (8, 14.4, 6.6), 1.6, 5.0, p["blue"], axis="X")
    m.box("motor_base", (5.5, 13.4, 1.5), (10.5, 15.4, 5.0), p["dark_steel"], bevel=0.2)
    m.cyl("motor_pulley", (11.0, 14.4, 6.6), 1.0, 0.8, p["cast_iron"], axis="X")
    for dz in (-0.9, 0.9):
        m.pipe(f"belt{dz}", [(11.0, 14.4, 6.6 + dz), (14.1, 8.5, 11.4 + dz * 3.6)], 0.3, p["rubber"],
               elbows=False)
    m.cyl("hopper", (8, 5.8, 13.6), 3.4, 4.2, p["dark_steel"], r2=5.6, seg=4, smooth=False, bevel=0.1,
          rot=(0, 0, 45))
    m.box("discharge_chute", (5.0, 0.4, 1.5), (11.0, 2.8, 2.4), p["dark_steel"], bevel=0.1, rot=(-8, 0, 0))


# ------------------------------------------------------------------ 2 rolling mill (2-high stand)

def rolling_mill(m):
    p = m.p
    m.box("bed", (0.5, 0.5, 0), (15.5, 15.5, 1.5), p["cast_iron"], bevel=0.3)
    for i, x in enumerate((2.0, 11.0)):
        m.box(f"post_front{i}", (x, 4.0, 1.5), (x + 2.5, 6.0, 14.0), p["green"], bevel=0.3)
        m.box(f"post_back{i}", (x, 10.0, 1.5), (x + 2.5, 12.0, 14.0), p["green"], bevel=0.3)
        m.box(f"cap{i}", (x, 4.0, 13.0), (x + 2.5, 12.0, 15.0), p["green"], bevel=0.4)
        m.box(f"chock_low{i}", (x + 0.2, 6.0, 4.2), (x + 2.3, 10.0, 7.6), p["cast_iron"], bevel=0.2)
        m.box(f"chock_up{i}", (x + 0.2, 6.0, 8.0), (x + 2.3, 10.0, 11.4), p["cast_iron"], bevel=0.2)
        m.cyl(f"screwdown{i}", (x + 1.25, 8, 15.6), 0.7, 1.4, p["brass"], seg=16)
        m.cyl(f"screw_motor{i}", (x + 1.25, 8, 16.8), 1.0, 1.2, p["blue"], seg=20)
    for nm, z, sgn in (("roll_low_spin", 5.9, 1), ("roll_up_spin", 9.7, -1)):
        rp = pivot(m, nm, (8, 8, z))
        m.cyl(nm + "_body", (0, 0, 0), 1.75, 8.0, p["steel"], axis="X", seg=40, parent=rp)
        m.cyl(nm + "_neck", (0, 0, 0), 0.9, 12.6, p["steel"], axis="X", parent=rp)
        m.cyl(nm + "_wobbler", (7.0, 0, 0), 0.7, 1.6, p["steel"], axis="X", seg=6, smooth=False, parent=rp)
        spin(rp, "X", 9 * sgn)
    m.box("gearbox", (14.4, 5.0, 1.5), (15.8, 11.0, 12.0), p["green"], bevel=0.3)
    m.box("strip_in", (5.2, 0.3, 7.7), (10.8, 8.0, 7.9), p["copper"], bevel=0)
    m.box("strip_out", (5.2, 8.0, 7.75), (10.8, 15.7, 7.85), p["copper"], bevel=0)
    for side, ys in (("entry", (1.0, 2.2, 3.4)), ("exit", (12.6, 13.8, 15.0))):
        m.box(f"{side}_table", (4.2, ys[0] - 0.8, 1.5), (11.8, ys[-1] + 0.6, 6.4), p["dark_steel"], bevel=0.2)
        for k, y in enumerate(ys):
            rp = pivot(m, f"{side}_roller{k}_spin", (8, y, 7.1))
            m.cyl(f"{side}_roller{k}", (0, 0, 0), 0.55, 7.0, p["steel"], axis="X", parent=rp)
            spin(rp, "X", 20)


# ------------------------------------------------------------------ 3 wire drawing machine (bull block)

def wire_drawing_machine(m):
    p = m.p
    m.box("cabinet", (1, 1, 0), (15, 15, 6), p["light_grey"], bevel=0.4)
    m.box("deck", (0.8, 0.8, 6), (15.2, 15.2, 6.5), p["dark_steel"], bevel=0.2)
    for i in range(5):
        m.box(f"vent{i}", (15.0, 4 + i * 1.5, 2.0), (15.1, 4.8 + i * 1.5, 4.5), p["black"], bevel=0)
    m.box("die_holder", (2.0, 2.8, 6.5), (4.4, 5.2, 9.4), p["dark_steel"], bevel=0.3)
    m.cyl("die", (4.5, 4.0, 8.0), 0.7, 0.4, p["brass"], axis="X", seg=16)
    m.box("soap_box", (4.8, 2.8, 6.5), (7.2, 5.2, 8.6), p["hazard"], bevel=0.2)
    m.box("soap_lid", (4.7, 2.7, 8.6), (7.3, 5.3, 8.9), p["dark_steel"], bevel=0.1)
    m.pipe("wire_in", [(-0.3, 4.0, 8.0), (2.0, 4.0, 8.0)], 0.22, p["copper"], elbows=False)
    m.pipe("wire_drawn", [(4.4, 4.0, 8.0), (10.5, 4.0, 8.0)], 0.13, p["copper"], elbows=False)
    bp = pivot(m, "capstan_spin", (10.5, 8.0, 9.2))
    m.cyl("drum", (0, 0, 0), 4.0, 5.0, p["steel"], seg=48, parent=bp)
    m.ring("drum_flange_low", (0, 0, -2.6), 4.7, 3.5, 0.5, p["steel"], seg=48, parent=bp)
    m.ring("drum_flange_top", (0, 0, 2.6), 4.4, 1.0, 0.4, p["steel"], seg=48, parent=bp)
    for i in range(9):
        m.ring(f"turn{i}", (0, 0, -1.4 + i * 0.32), 4.15, 3.95, 0.24, p["copper"], seg=48, bevel=0, parent=bp)
    for i in range(4):
        a = math.pi / 2 * i
        rbox(m, f"drum_rib{i}", (-0.3, -0.3, 2.7), (0.3, 3.6, 3.0), p["steel"], bp, (0, 0, math.degrees(a)))
    spin(bp, "Z", 10)
    m.box("pendant", (12.6, 1.2, 6.5), (15.0, 3.2, 10.8), p["grey"], bevel=0.3)
    m.cyl("btn_start", (13.3, 1.1, 9.6), 0.35, 0.3, p["lamp_green"], axis="Y", seg=12, bevel=0)
    m.cyl("btn_stop", (14.3, 1.1, 9.6), 0.35, 0.3, p["lamp_red"], axis="Y", seg=12, bevel=0)
    m.cyl("btn_estop", (13.8, 1.0, 7.8), 0.6, 0.5, p["red"], axis="Y", seg=16)
    m.box("coil_carrier", (1.5, 10.0, 6.5), (6.5, 14.5, 7.2), p["dark_steel"], bevel=0.1)
    m.ring("coil_out", (4.0, 12.2, 8.0), 2.1, 1.1, 1.6, p["copper"], bevel=0.1)


# ------------------------------------------------------------------ 4 coil winder

def coil_winder(m):
    p = m.p
    m.box("bed", (0.5, 3.0, 0), (15.5, 13.0, 4.0), p["light_grey"], bevel=0.4)
    m.box("bed_way", (5.0, 6.5, 4.0), (15.0, 9.5, 4.5), p["steel"], bevel=0.1)
    m.box("headstock", (0.8, 3.5, 4.0), (4.6, 12.5, 11.5), p["blue"], bevel=0.5)
    m.box("counter", (1.2, 3.35, 9.0), (4.2, 3.5, 10.8), p["screen"], bevel=0)
    m.cyl("hs_estop", (3.6, 3.3, 7.0), 0.55, 0.5, p["red"], axis="Y", seg=16)
    rp = pivot(m, "mandrel_spin", (4.6, 8, 8.5))
    m.cyl("chuck", (0.5, 0, 0), 2.4, 1.0, p["steel"], axis="X", parent=rp)
    for i in range(3):
        a = 2 * math.pi * i / 3
        rbox(m, f"jaw{i}", (0.9, -0.35, 0.6), (1.6, 0.35, 1.9), p["dark_steel"], rp, (math.degrees(a), 0, 0))
    m.cyl("mandrel", (5.0, 0, 0), 0.55, 9.0, p["steel"], axis="X", parent=rp)
    m.cyl("bobbin_flange_a", (1.7, 0, 0), 2.9, 0.3, p["pressboard"], axis="X", bevel=0.05, parent=rp)
    m.cyl("bobbin_flange_b", (7.8, 0, 0), 2.9, 0.3, p["pressboard"], axis="X", bevel=0.05, parent=rp)
    m.cyl("winding", (4.75, 0, 0), 2.3, 5.8, p["copper"], axis="X", seg=40, parent=rp)
    for i in range(14):
        m.ring(f"layer{i}", (2.1 + i * 0.41, 0, 0), 2.38, 2.2, 0.2, p["copper"], axis="X", bevel=0, parent=rp)
    spin(rp, "X", 15)
    m.box("tailstock", (13.4, 5.2, 4.5), (15.3, 10.8, 10.4), p["blue"], bevel=0.4)
    m.cyl("quill", (13.0, 8, 8.5), 0.7, 1.4, p["steel"], axis="X")
    m.ring("ts_wheel", (15.6, 8, 8.5), 1.4, 1.15, 0.25, p["dark_steel"], axis="X")
    m.cyl("ts_wheel_stem", (15.45, 8, 8.5), 0.18, 0.6, p["steel"], axis="X", seg=8, bevel=0)
    m.box("ts_wheel_spoke", (15.5, 6.7, 8.4), (15.7, 9.3, 8.6), p["dark_steel"], bevel=0)
    for i, x in enumerate((6.8, 11.2)):
        m.box(f"spool_post{i}", (x - 0.3, 13.6, 4.0), (x + 0.3, 14.4, 12.4), p["dark_steel"], bevel=0.05)
    m.box("spool_base", (6.0, 13.0, 0), (12.0, 15.0, 4.0), p["light_grey"], bevel=0.3)
    sp = pivot(m, "supply_spool_spin", (9.0, 14.0, 12.0))
    m.cyl("spool_core", (0, 0, 0), 1.3, 3.4, p["copper"], axis="X", parent=sp)
    m.cyl("spool_flange_a", (-1.8, 0, 0), 2.0, 0.25, p["black"], axis="X", bevel=0.05, parent=sp)
    m.cyl("spool_flange_b", (1.8, 0, 0), 2.0, 0.25, p["black"], axis="X", bevel=0.05, parent=sp)
    m.cyl("spool_axle", (0, 0, 0), 0.25, 4.6, p["steel"], axis="X", seg=10, parent=sp)
    spin(sp, "X", -4)
    m.pipe("guide_arm", [(9.0, 12.6, 4.5), (9.0, 12.6, 11.2), (9.0, 11.0, 11.2)], 0.25, p["steel"])
    m.cyl("guide_pulley", (9.0, 10.8, 11.2), 0.6, 0.4, p["brass"], axis="X", seg=16)
    m.pipe("wire", [(9.0, 13.9, 10.7), (9.0, 10.8, 11.8), (9.0, 8.0, 10.8)], 0.08, p["copper"], elbows=False)
    m.box("foot_pedal", (6.0, 0.4, 0), (9.0, 2.6, 0.8), p["dark_steel"], bevel=0.1, rot=(-6, 0, 0))
    m.pipe("pedal_cable", [(7.5, 2.6, 0.4), (7.5, 3.0, 1.0)], 0.15, p["black"], elbows=False)


# ------------------------------------------------------------------ 5 cable extruder

def cable_extruder(m):
    p = m.p
    m.box("frame", (0.5, 0.5, 0), (15.5, 15.5, 1.5), p["dark_steel"], bevel=0.3)
    m.box("pedestal", (2.0, 6.5, 1.5), (11.5, 11.5, 5.0), p["blue"], bevel=0.3)
    m.box("gearbox", (0.6, 5.8, 1.5), (2.6, 12.2, 10.0), p["blue"], bevel=0.4)
    m.cyl("motor", (5.0, 13.6, 3.6), 1.9, 6.0, p["blue"], axis="X")
    m.box("motor_fan_cowl", (1.6, 11.8, 1.6), (2.0, 15.4, 5.6), p["blue"], bevel=0.2)
    m.cyl("barrel", (7.0, 9.0, 7.0), 1.5, 9.4, p["steel"], axis="X")
    for i in range(5):
        m.ring(f"heater_band{i}", (4.2 + i * 1.7, 9.0, 7.0), 1.95, 1.45, 1.0, p["alu"], axis="X", bevel=0.1)
        m.box(f"heater_box{i}", (3.9 + i * 1.7, 8.6, 8.8), (4.5 + i * 1.7, 9.4, 9.4), p["black"], bevel=0.05)
    m.cyl("hopper", (3.4, 9.0, 11.0), 1.0, 3.2, p["light_grey"], r2=2.6, seg=4, smooth=False, bevel=0.1,
          rot=(0, 0, 45))
    m.cyl("hopper_throat", (3.4, 9.0, 9.0), 0.8, 1.2, p["light_grey"], seg=16)
    m.box("crosshead", (11.8, 7.2, 5.4), (15.0, 10.8, 8.8), p["dark_steel"], bevel=0.3)
    m.ring("crosshead_heater", (13.4, 9.0, 7.1), 2.0, 1.6, 2.2, p["alu"], axis="Y", bevel=0.1)
    m.pipe("conductor_in", [(13.4, 16.2, 7.1), (13.4, 10.8, 7.1)], 0.22, p["copper"], elbows=False)
    m.pipe("cable_out", [(13.4, 7.2, 7.1), (13.4, 6.6, 6.0), (13.4, 1.0, 6.0), (13.4, -0.4, 6.6)], 0.42,
           p["black"])
    m.box("trough", (11.9, 0.3, 3.4), (14.9, 6.9, 6.4), p["light_grey"], bevel=0.2)
    m.box("trough_water", (12.2, 0.6, 5.0), (14.6, 6.6, 5.9), p["water"], bevel=0)
    rp = pivot(m, "payoff_reel_spin", (13.4, 14.2, 9.2))
    m.cyl("reel_core", (0, 0, 0), 1.2, 1.8, p["copper"], axis="X", parent=rp)
    m.cyl("reel_flange_a", (-1.0, 0, 0), 2.1, 0.25, p["pressboard"], axis="X", bevel=0.05, parent=rp)
    m.cyl("reel_flange_b", (1.0, 0, 0), 2.1, 0.25, p["pressboard"], axis="X", bevel=0.05, parent=rp)
    spin(rp, "X", -6)
    m.box("reel_stand", (12.0, 13.6, 1.5), (14.8, 14.8, 8.6), p["dark_steel"], bevel=0.1)
    m.box("panel", (1.0, 0.8, 1.5), (7.5, 3.8, 9.5), p["light_grey"], bevel=0.3)
    m.box("panel_screen", (1.8, 0.65, 6.0), (6.6, 0.8, 8.8), p["screen"], bevel=0)
    for i, x in enumerate((2.4, 3.6, 4.8)):
        m.cyl(f"temp_dial{i}", (x, 0.7, 4.6), 0.45, 0.2, p["black"], axis="Y", seg=16, bevel=0)


# ------------------------------------------------------------------ 6 arc furnace

def arc_furnace(m):
    p = m.p
    m.box("cradle", (1.0, 1.0, 0), (15.0, 15.0, 1.2), p["dark_steel"], bevel=0.3)
    for i, x in enumerate((3.0, 12.0)):
        m.box(f"rocker{i}", (x, 2.5, 1.2), (x + 1.0, 13.5, 2.0), p["dark_steel"], bevel=0.3)
    m.cyl("hearth", (8, 8, 2.6), 6.0, 2.8, p["refractory"], r2=6.5, seg=48)
    m.cyl("shell", (8, 8, 6.4), 6.6, 5.2, p["grey"], seg=48)
    for i in range(16):
        a = 2 * math.pi * i / 16
        m.cyl(f"cooling_pipe{i}", (8 + 6.75 * math.cos(a), 8 + 6.75 * math.sin(a), 6.4), 0.22, 5.0, p["steel"],
              seg=8, bevel=0)
    m.ring("shell_lip", (8, 8, 9.0), 6.9, 6.0, 0.4, p["dark_steel"], seg=48)
    m.ring("arc_gap", (8, 8, 9.25), 6.7, 6.3, 0.12, p["arc"], seg=48, bevel=0)
    m.cyl("roof", (8, 8, 10.3), 6.7, 2.0, p["refractory"], r2=4.6, seg=48)
    m.ring("roof_ring", (8, 8, 9.4), 6.9, 6.4, 0.5, p["steel"], seg=48)
    m.cyl("delta", (8, 8, 11.5), 3.0, 0.6, p["refractory"], seg=32)
    for i in range(3):
        a = math.radians(90 + 120 * i)
        c = (8 + 1.9 * math.cos(a), 8 + 1.9 * math.sin(a))
        m.cyl(f"electrode{i}", (c[0], c[1], 13.4), 0.75, 7.0, p["graphite"], seg=20)
        for k in range(3):
            m.ring(f"electrode{i}_joint{k}", (c[0], c[1], 11.6 + k * 2.4), 0.8, 0.7, 0.12, p["black"], seg=20,
                   bevel=0)
        m.cyl(f"clamp{i}", (c[0], c[1], 15.0), 1.15, 1.0, p["copper"], seg=20)
        m.pipe(f"arm{i}", [(c[0], c[1], 15.0), (13.6, 13.6, 15.0 - i * 0.0)], 0.45, p["copper"], elbows=False)
    m.box("mast", (12.6, 12.6, 1.2), (14.6, 14.6, 15.8), p["dark_steel"], bevel=0.2)
    for i in range(3):
        m.pipe(f"flex_cable{i}", [(14.6, 13.0 + i * 0.6, 14.4), (15.6, 13.0 + i * 0.6, 12.0),
                                  (15.6, 13.0 + i * 0.6, 7.0), (15.4, 15.6, 3.0)], 0.3, p["black"])
    m.box("spout", (7.0, 0.3, 4.8), (9.0, 2.6, 5.8), p["refractory"], bevel=0.2, rot=(-10, 0, 0))
    m.box("slag_door", (0.9, 6.0, 4.0), (1.5, 10.0, 7.6), p["cast_iron"], bevel=0.2)
    m.box("slag_door_glow", (0.8, 6.8, 4.6), (0.9, 9.2, 6.8), p["molten"], bevel=0)
    flicker(p["arc"], 10, 30)


# ------------------------------------------------------------------ 7 induction furnace (tilting crucible)

def induction_furnace(m):
    p = m.p
    for i, x in enumerate((0.8, 13.2)):
        m.box(f"pedestal{i}", (x, 4.5, 0), (x + 2.0, 11.5, 8.6), p["blue"], bevel=0.3)
        m.cyl(f"trunnion{i}", (x + 1.0, 8, 8.4), 1.0, 2.4, p["steel"], axis="X")
    m.box("platform", (3.0, 1.0, 0), (13.0, 15.0, 1.0), p["dark_steel"], bevel=0.2)
    m.cyl("body", (8, 8, 7.0), 4.7, 9.4, p["grey"], seg=48)
    for i in range(6):
        a = 2 * math.pi * i / 6 + math.pi / 6
        m.box(f"yoke{i}", (-0.7, -0.6, 2.6), (0.7, 0.6, 11.4), p["laminate"], bevel=0.1,
              rot=(0, 0, math.degrees(a))).location = Vector((8 + 4.9 * math.cos(a), 8 + 4.9 * math.sin(a),
                                                               7.0)) * P
    for k in range(3):
        m.ring(f"band{k}", (8, 8, 3.8 + k * 3.2), 5.15, 4.6, 0.4, p["dark_steel"], seg=48, bevel=0)
    m.ring("rim", (8, 8, 12.0), 4.9, 2.9, 1.0, p["refractory"], seg=48)
    m.cyl("melt", (8, 8, 11.7), 3.0, 0.4, p["molten"], seg=40, bevel=0)
    m.box("spout", (7.0, 2.2, 11.4), (9.0, 4.0, 12.4), p["refractory"], bevel=0.2, rot=(8, 0, 0))
    for i, x in enumerate((6.2, 9.8)):
        m.pipe(f"bus_tube{i}", [(x, 12.6, 5.0), (x, 15.2, 5.0), (x, 15.2, 1.2)], 0.4, p["copper"])
        m.pipe(f"water_hose{i}", [(x + 0.8, 12.6, 3.2), (x + 0.8, 15.4, 2.2)], 0.25, p["rubber"], elbows=False)
    m.cyl("tilt_ram", (3.2, 2.6, 4.6), 0.55, 6.5, p["hazard"], seg=12, rot=(20, 0, 0))
    m.cyl("tilt_rod", (3.2, 3.6, 7.4), 0.25, 3.0, p["steel"], seg=10, rot=(20, 0, 0))
    m.box("lid_hinge", (11.6, 6.5, 11.8), (13.0, 9.5, 13.0), p["dark_steel"], bevel=0.1)
    flicker(p["molten"], 8, 6)


# ------------------------------------------------------------------ 8 flotation cell

def flotation_cell(m):
    p = m.p
    m.box("tank_floor", (1.5, 1.8, 0), (14.5, 14.5, 1.0), p["grey"], bevel=0.2)
    m.box("wall_back", (1.5, 13.7, 1.0), (14.5, 14.5, 10.4), p["grey"], bevel=0.2)
    m.box("wall_left", (1.5, 1.8, 1.0), (2.3, 13.7, 10.4), p["grey"], bevel=0.2)
    m.box("wall_right", (13.7, 1.8, 1.0), (14.5, 13.7, 10.4), p["grey"], bevel=0.2)
    m.box("wall_front", (2.3, 1.8, 1.0), (13.7, 2.6, 9.2), p["grey"], bevel=0.2)
    m.box("pulp", (2.3, 2.6, 1.0), (13.7, 13.7, 8.6), p["water"], bevel=0)
    fp = pivot(m, "froth_spin", (8, 8, 9.0))
    m.box("froth", (-5.7, -5.4, -0.4), (5.7, 5.7, 0.2), p["froth"], bevel=0.3, parent=fp)
    import random
    rnd = random.Random(7)
    for i in range(26):
        x, y = rnd.uniform(-5.0, 5.0), rnd.uniform(-5.0, 5.0)
        if x * x + y * y < 2.2:
            continue
        m.sphere(f"bubble{i}", (x, y, 0.15), rnd.uniform(0.35, 0.8), p["froth"], seg=12, half=True, parent=fp)
    spin(fp, "Z", 0.6)
    m.box("launder", (1.2, 0.2, 7.4), (14.8, 1.8, 8.0), p["grey"], bevel=0.1)
    m.box("launder_lip", (1.2, 0.2, 8.0), (14.8, 0.6, 9.4), p["grey"], bevel=0.1)
    m.box("froth_spill", (2.4, 0.6, 8.0), (13.6, 2.6, 9.25), p["froth"], bevel=0.2, rot=(-14, 0, 0))
    m.box("bridge", (1.5, 7.0, 10.4), (14.5, 9.0, 11.4), p["dark_steel"], bevel=0.2)
    m.box("motor_mount", (10.2, 6.6, 11.4), (13.8, 9.4, 12.0), p["dark_steel"], bevel=0.1)
    m.cyl("motor", (12.0, 8, 13.8), 1.7, 3.6, p["blue"], seg=28)
    m.cyl("motor_pulley", (12.0, 8, 11.0), 0.7, 0.7, p["cast_iron"])
    sp = pivot(m, "impeller_shaft_spin", (8, 8, 11.0))
    m.cyl("shaft", (0, 0, -1.6), 0.4, 3.4, p["steel"], seg=12, parent=sp)
    m.cyl("sheave", (0, 0, 1.4), 1.4, 0.7, p["cast_iron"], parent=sp)
    for i in range(4):
        rbox(m, f"sheave_spoke{i}", (-0.15, 0.4, 1.2), (0.15, 1.2, 1.6), p["cast_iron"], sp, (0, 0, 90 * i))
    spin(sp, "Z", 18)
    for dy in (-0.75, 0.75):
        m.pipe(f"belt{dy}", [(8.2, 8 + dy * 1.7, 12.4), (12.0, 8 + dy * 0.9, 12.4)], 0.22, p["rubber"],
               elbows=False)
    m.cyl("bearing_housing", (8, 8, 12.0), 0.9, 0.8, p["dark_steel"])
    m.pipe("air_pipe", [(1.0, 11.5, 12.8), (8, 11.5, 12.8), (8, 8.9, 12.8)], 0.5, p["alu"])
    m.pipe("feed_pipe", [(16.0, 11.5, 6.0), (14.5, 11.5, 6.0)], 0.9, p["rubber"], elbows=False)
    m.flange("feed_flange", (14.8, 11.5, 6.0), 1.3, "X", p["grey"])


# ------------------------------------------------------------------ 9 PCB etcher (spray conveyor)

def pcb_etcher(m):
    p = m.p
    m.box("lower_cabinet", (1, 1.6, 0), (15, 15, 5.0), p["plastic"], bevel=0.4)
    for i, x in enumerate((4.5, 11.5)):
        m.box(f"door_seam{i}", (x - 3.2, 1.5, 0.6), (x + 3.2, 1.6, 4.4), p["light_grey"], bevel=0)
        m.box(f"door_handle{i}", (x + 2.0, 1.25, 2.0), (x + 2.4, 1.5, 3.6), p["dark_steel"], bevel=0.05)
    m.box("back_wall", (1, 13.4, 5.0), (15, 15, 10.0), p["plastic"], bevel=0.2)
    m.box("side_left", (1, 1.6, 5.0), (2.2, 13.4, 10.0), p["plastic"], bevel=0.2)
    m.box("side_right", (13.8, 1.6, 5.0), (15, 13.4, 10.0), p["plastic"], bevel=0.2)
    m.box("roof", (1, 1.6, 10.0), (15, 15, 11.0), p["plastic"], bevel=0.3)
    m.box("window", (2.2, 1.7, 5.0), (13.8, 1.9, 10.0), p["glass"], bevel=0)
    m.box("sump", (2.2, 1.9, 5.0), (13.8, 13.4, 5.3), p["copper"], bevel=0)
    for side, x in (("in", 1.0), ("out", 14.5)):
        m.box(f"slot_{side}", (x - 0.1, 3.5, 5.8), (x + 0.6, 12.0, 6.6), p["black"], bevel=0)
    for i in range(10):
        x = 3.0 + i * 1.1
        rp = pivot(m, f"roller{i}_spin", (x, 7.7, 5.9))
        m.cyl(f"roller{i}", (0, 0, 0), 0.32, 9.6, p["light_grey"], axis="Y", seg=12, parent=rp)
        for k in range(4):
            m.cyl(f"roller{i}_wheel{k}", (0, -3.6 + k * 2.4, 0), 0.45, 0.25, p["dark_steel"], axis="Y", seg=12,
                  bevel=0, parent=rp)
        spin(rp, "Y", -12)
    for i, x in enumerate((3.4, 7.6, 11.8)):
        m.box(f"board{i}", (x - 1.6, 4.0, 6.25), (x + 1.6, 11.4, 6.35), p["pcb"], bevel=0)
        m.box(f"board{i}_cu", (x - 1.5, 4.1, 6.35), (x + 1.5, 11.3, 6.38), p["copper"], bevel=0)
    for i in range(5):
        x = 3.5 + i * 2.2
        m.pipe(f"spray_bar{i}", [(x, 3.0, 8.6), (x, 12.6, 8.6)], 0.28, p["light_grey"], elbows=False)
        for k in range(5):
            m.cyl(f"nozzle{i}_{k}", (x, 4.0 + k * 2.0, 8.2), 0.18, 0.5, p["dark_steel"], seg=8, bevel=0)
    m.box("hmi", (9.0, 1.2, 11.0), (14.6, 3.6, 13.4), p["light_grey"], bevel=0.3, rot=(-20, 0, 0))
    m.box("hmi_screen", (9.5, 1.05, 11.5), (14.1, 1.3, 13.0), p["screen"], bevel=0, rot=(-20, 0, 0))
    m.cyl("exhaust_duct", (4.0, 11.6, 13.4), 1.5, 4.8, p["plastic"], seg=28)
    m.ring("exhaust_damper", (4.0, 11.6, 12.0), 1.7, 1.4, 0.5, p["light_grey"], seg=28)
    m.cyl("stack_light_g", (13.8, 13.6, 11.6), 0.4, 1.0, p["lamp_green"], seg=16, bevel=0)
    m.cyl("stack_light_r", (13.8, 13.6, 12.6), 0.4, 1.0, p["lamp_red"], seg=16, bevel=0)


# ------------------------------------------------------------------ 10 wafer saw (multi-wire saw)

def wafer_saw(m):
    p = m.p
    m.box("base", (1, 1, 0), (15, 15, 6.0), p["light_grey"], bevel=0.4)
    m.box("accent", (1, 0.9, 5.0), (15, 1.0, 5.6), p["blue"], bevel=0)
    for i, (x, y) in enumerate(((1, 1), (14, 1), (1, 14), (14, 14))):
        m.box(f"post{i}", (x, y, 6.0), (x + 1, y + 1, 15.0), p["light_grey"], bevel=0.2)
    m.box("roof", (1, 1, 15.0), (15, 15, 16.0), p["light_grey"], bevel=0.3)
    m.box("window_front", (2, 1.3, 6.0), (14, 1.5, 15.0), p["glass"], bevel=0)
    m.box("window_left", (1.3, 2, 6.0), (1.5, 14, 15.0), p["glass"], bevel=0)
    m.box("back_panel", (2, 14.2, 6.0), (14, 15.0, 15.0), p["light_grey"], bevel=0.1)
    m.box("right_panel", (14.2, 2, 6.0), (15.0, 14, 15.0), p["light_grey"], bevel=0.1)
    m.box("table", (2, 2, 6.0), (14, 14, 6.6), p["dark_steel"], bevel=0.1)
    for i, y in enumerate((4.6, 11.4)):
        rp = pivot(m, f"wire_guide{i}_spin", (8, y, 8.6))
        m.cyl(f"guide{i}", (0, 0, 0), 1.6, 9.6, p["plastic"], axis="X", seg=32, parent=rp)
        for k in range(12):
            m.ring(f"guide{i}_groove{k}", (-4.4 + k * 0.8, 0, 0), 1.64, 1.5, 0.12, p["steel"], axis="X", seg=32,
                   bevel=0, parent=rp)
        m.cyl(f"guide{i}_axle", (0, 0, 0), 0.4, 11.4, p["steel"], axis="X", seg=12, parent=rp)
        spin(rp, "X", 28)
        for x in (2.4, 13.6):
            m.box(f"guide{i}_bearing{x}", (x - 0.4, y - 1.0, 6.6), (x + 0.4, y + 1.0, 9.6), p["dark_steel"],
                  bevel=0.1)
    for k in range(23):
        x = 3.6 + k * 0.4
        m.box(f"wire{k}", (x - 0.03, 4.6, 10.17), (x + 0.03, 11.4, 10.23), p["steel"], bevel=0)
    m.box("ingot", (4.0, 6.0, 10.25), (12.0, 10.0, 12.8), p["silicon"], bevel=0.4)
    for k in range(10):
        m.box(f"kerf{k}", (4.4 + k * 0.75, 5.95, 10.25), (4.45 + k * 0.75, 10.05, 11.0), p["black"], bevel=0)
    m.box("ingot_holder", (3.6, 5.6, 12.8), (12.4, 10.4, 13.6), p["dark_steel"], bevel=0.1)
    hp = pivot(m, "feed_head_wobble", (8, 8, 14.3))
    m.box("feed_head", (-4.6, -2.6, -0.7), (4.6, 2.6, 0.7), p["blue"], bevel=0.2, parent=hp)
    wobble(hp, "Z", 0.25, 96, prop="location")
    for x in (3.0, 13.0):
        m.cyl(f"feed_screw{x}", (x, 8, 10.8), 0.3, 8.4, p["steel"], seg=10, bevel=0)
    m.pipe("slurry_bar", [(3.2, 7.6, 11.4), (12.8, 7.6, 11.4)], 0.25, p["light_grey"], elbows=False)
    m.box("hmi", (14.9, 2.6, 9.0), (15.6, 6.6, 12.8), p["light_grey"], bevel=0.2)
    m.box("hmi_screen", (15.6, 3.0, 9.4), (15.7, 6.2, 12.4), p["screen"], bevel=0)
    m.cyl("tower_g", (14.4, 14.4, 16.6), 0.4, 1.0, p["lamp_green"], seg=16, bevel=0)
    m.cyl("tower_y", (14.4, 14.4, 17.6), 0.4, 1.0, p["hazard"], seg=16, bevel=0)


# ------------------------------------------------------------------ build + show

ITEMS = [
    ("jaw_crusher", jaw_crusher, (0, 0, 0), "Jaw crusher"),
    ("rolling_mill", rolling_mill, (2.5, 0, 0), "Rolling mill"),
    ("wire_drawing_machine", wire_drawing_machine, (5, 0, 0), "Wire drawing machine"),
    ("coil_winder", coil_winder, (7.5, 0, 0), "Coil winder"),
    ("cable_extruder", cable_extruder, (10, 0, 0), "Cable extruder"),
    ("arc_furnace", arc_furnace, (0, 3, 0), "Arc furnace"),
    ("induction_furnace", induction_furnace, (2.5, 3, 0), "Induction furnace"),
    ("flotation_cell", flotation_cell, (5, 3, 0), "Flotation cell"),
    ("pcb_etcher", pcb_etcher, (7.5, 3, 0), "PCB etcher"),
    ("wafer_saw", wafer_saw, (10, 3, 0), "Wafer saw"),
]

sc, root, ground = fresh_scene("KiloVolt batch 2 - processing")
built = []
for name, fn, origin, text in ITEMS:
    m = Model(name, origin, root)
    fn(m)
    m.label(text, 16)
    built.append((name, len(m.coll.objects)))
show(sc, ground, (11, 4))
print(built)
