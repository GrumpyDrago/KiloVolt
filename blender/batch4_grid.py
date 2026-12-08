# Batch 4: grid equipment. Sent after kvlib.py.
# Shapes follow the blocks' collision boxes (KVBlockStates elements): Minecraft (x, y, z) -> Blender (x, z, y).
# Inline devices (breakers, disconnectors): power leaves north (front, -Y) and arrives south (+Y).
import math

from mathutils import Vector


# ------------------------------------------------------------------ 1 power transformer

def power_transformer(m):
    p = m.p
    m.box("skid", (2, 2, 0), (14, 14, 1.2), p["dark_steel"], bevel=0.2)
    m.box("tank", (2, 2, 1.0), (14, 14, 12.2), p["tx_grey"], bevel=0.4)
    for k in range(3):
        m.box(f"tank_stiffener_f{k}", (3.5 + k * 4.0, 1.7, 1.2), (4.3 + k * 4.0, 2.2, 12.0), p["tx_grey"], bevel=0.1)
    m.box("cover", (1.7, 1.7, 12.0), (14.3, 14.3, 13.0), p["tx_grey"], bevel=0.2)
    for i in range(12):
        t = 2.3 + i * 1.04
        for (x, y) in ((t, 1.85), (t, 14.15), (1.85, t), (14.15, t)):
            m.cyl(f"cover_bolt{i}_{x:.1f}_{y:.1f}", (x, y, 12.2), 0.16, 0.5, p["dark_steel"], seg=6, bevel=0)
    # radiator banks (panels run out from the tank wall), headers and fans
    for side, (x0, x1, xh, xf) in (("w", (0.2, 2.3, 1.2, -0.25)), ("e", (13.7, 15.8, 14.8, 16.25))):
        for i in range(8):
            y = 4.3 + i * 1.0
            m.box(f"rad_{side}{i}", (x0, y, 2.4), (x1, y + 0.3, 11.6), p["tx_grey"], bevel=0.05)
        for z in (2.6, 11.4):
            m.cyl(f"rad_header_{side}{z}", (xh, 8, z), 0.45, 8.6, p["tx_grey"], axis="Y", seg=12)
        m.ring(f"fan_guard_{side}", (xf, 8, 7.0), 2.2, 1.95, 0.5, p["dark_steel"], axis="X", seg=32)
        for k in range(2):
            m.box(f"fan_bracket_{side}{k}", (min(xf, x0 if side == "w" else x1) - 0.1, 5.6 + k * 4.2, 6.7),
                  (max(xf, x0 if side == "w" else x1) + 0.1, 6.2 + k * 4.2, 7.3), p["dark_steel"], bevel=0)
        axial_fan(m, f"cooling_fan_{side}_spin", (xf, 8, 7.0), 1.9, 5, p["dark_steel"], axis="X", deg=24)
    # HV bushings (back) and LV bushings (front) on the cover
    for i, x in enumerate((4.5, 8.0, 11.5)):
        m.cyl(f"hv_turret{i}", (x, 11.0, 13.4), 1.1, 1.2, p["tx_grey"], seg=20)
        bushing(m, f"hv_bushing{i}", (x, 11.0, 13.9), 4.2, 0.5, 1.0, 6, p["porcelain"])
        bushing(m, f"lv_bushing{i}", (x, 4.0, 12.9), 1.8, 0.45, 0.75, 2, p["porcelain"])
    # conservator on brackets + Buchholz pipe
    for i, x in enumerate((3.5, 12.5)):
        m.box(f"cons_bracket{i}", (x - 0.4, 7.1, 12.8), (x + 0.4, 7.9, 14.6), p["tx_grey"], bevel=0.1)
    m.cyl("conservator", (8, 7.5, 15.3), 1.3, 10.0, p["tx_grey"], axis="X", seg=24)
    m.cyl("oil_gauge", (13.05, 7.5, 15.3), 0.7, 0.3, p["white"], axis="X", seg=16, bevel=0)
    m.pipe("buchholz_pipe", [(6.0, 7.5, 14.2), (6.0, 7.5, 12.8)], 0.3, p["tx_grey"], elbows=False)
    m.box("buchholz_relay", (5.4, 6.9, 13.1), (6.6, 8.1, 13.8), p["tx_grey"], bevel=0.1)
    m.cyl("breather", (3.0, 7.5, 13.6), 0.4, 1.4, p["o2blue"], seg=12)
    # control cabinet, gauges, earthing
    m.box("control_cabinet", (5.0, 1.0, 3.0), (11.0, 2.2, 9.0), p["tx_grey"], bevel=0.2)
    for i, x in enumerate((6.4, 9.6)):
        m.cyl(f"temp_gauge{i}", (x, 0.95, 10.2), 0.8, 0.3, p["brass"], axis="Y", seg=20)
        m.cyl(f"temp_face{i}", (x, 0.78, 10.2), 0.65, 0.1, p["white"], axis="Y", seg=20, bevel=0)
        m.box(f"gauge_mount{i}", (x - 0.25, 0.9, 9.0), (x + 0.25, 1.3, 9.6), p["tx_grey"], bevel=0)
    m.box("nameplate", (6.0, 0.95, 6.4), (10.0, 1.05, 8.4), p["alu"], bevel=0)
    m.box("earth_pad", (2.4, 1.7, 1.4), (3.6, 2.1, 2.4), p["copper"], bevel=0.05)


# ------------------------------------------------------------------ 2 pole-mounted transformer

def pole_transformer(m):
    p = m.p
    m.cyl("tank", (8, 8, 6.4), 4.9, 11.0, p["tx_grey"], seg=40)
    m.ring("bottom_rim", (8, 8, 1.1), 5.05, 4.6, 0.5, p["tx_grey"], seg=40)
    m.cyl("base_plate", (8, 8, 0.7), 4.4, 0.6, p["tx_grey"], seg=40)
    m.ring("cover_band", (8, 8, 11.9), 5.15, 4.7, 0.7, p["dark_steel"], seg=40)
    m.sphere("cover", (8, 8, 12.0), 4.9, p["tx_grey"], scale=(1, 1, 0.22), seg=40, half=True)
    for k in range(10):
        a = 2 * math.pi * k / 10 + 0.3
        if math.sin(a) > 0.55:
            continue  # leave the back free for the hanger brackets
        rib = m.mesh_obj(f"rib{k}", _box_mesh(-0.25, 4.6, 2.2, 0.25, 5.3, 10.8), p["tx_grey"], Vector((8, 8, 0)) * P)
        rib.rotation_euler = (0, 0, a - math.pi / 2)
    # hanger brackets on the back face (to the pole)
    for z in (3.0, 9.5):
        m.box(f"hanger{z}", (5.5, 12.4, z), (10.5, 14.6, z + 1.0), p["galv"], bevel=0.1)
        m.box(f"hanger_lip{z}", (5.5, 14.2, z - 0.6), (10.5, 14.6, z + 1.6), p["galv"], bevel=0.05)
    # primary bushings (top, back, per the block shape) and secondaries (front)
    for i, x in enumerate((5.75, 10.25)):
        bushing(m, f"hv_bushing{i}", (x, 11.0, 12.6), 2.6, 0.45, 0.85, 3, p["porcelain"])
    for i, x in enumerate((5.4, 8.0, 10.6)):
        m.cyl(f"lv_bushing{i}", (x, 3.0, 9.6), 0.5, 1.6, p["black"], axis="Y", seg=14)
        m.cyl(f"lv_stud{i}", (x, 2.0, 9.6), 0.25, 1.0, p["copper"], axis="Y", seg=10, bevel=0)
    m.box("nameplate", (6.6, 2.95, 5.0), (9.4, 3.35, 6.8), p["alu"], bevel=0)
    m.pipe("ground_strap", [(10.5, 13.0, 0.8), (10.5, 13.0, 3.0)], 0.22, p["copper"], elbows=False)


# ------------------------------------------------------------------ 3 pad-mounted transformer

def pad_transformer(m):
    p = m.p
    m.box("pad", (0, 0, 0), (16, 16, 1.0), p["concrete"], bevel=0.3)
    m.box("cabinet", (0.6, 0.6, 0.8), (15.4, 9.2, 13.2), p["pad_green"], bevel=0.4)
    m.box("roof", (0.4, 0.4, 13.0), (15.6, 9.4, 13.7), p["pad_green"], bevel=0.3, rot=(-3, 0, 0))
    m.box("tank", (1.5, 9.0, 0.8), (14.5, 14.8, 12.8), p["pad_green"], bevel=0.4)
    for i in range(10):
        x = 2.2 + i * 1.3
        m.box(f"fin{i}", (x, 14.6, 1.6), (x + 0.3, 16.0, 11.8), p["pad_green"], bevel=0.05)
    m.box("door_seam", (7.9, 0.5, 1.4), (8.1, 0.65, 12.6), p["black"], bevel=0)
    for i, x in enumerate((6.6, 9.4)):
        m.box(f"handle{i}", (x - 0.25, 0.25, 6.0), (x + 0.25, 0.6, 8.0), p["dark_steel"], bevel=0.05)
    m.box("hasp", (7.4, 0.2, 9.0), (8.6, 0.6, 9.8), p["galv"], bevel=0.05)
    m.box("danger_sign", (2.0, 0.5, 9.0), (6.0, 0.62, 11.4), p["hazard"], bevel=0)
    m.box("id_plate", (10.4, 0.5, 9.4), (13.4, 0.62, 10.8), p["white"], bevel=0)
    for i, (x, y) in enumerate(((2.0, 9.6), (14.0, 9.6), (2.0, 14.2), (14.0, 14.2))):
        m.ring(f"lift_lug{i}", (x, y, 13.1), 0.5, 0.25, 0.25, p["pad_green"], axis="Y", seg=12)
    for i, x in enumerate((3.75, 7.75, 11.75)):
        m.cyl(f"top_bushing{i}", (x, 11.75, 13.6), 0.6, 2.0, p["black"], seg=14)
        m.cyl(f"top_stud{i}", (x, 11.75, 14.9), 0.28, 0.9, p["copper"], seg=10, bevel=0)
    m.box("vent_louver", (11.0, 0.5, 2.0), (14.0, 0.65, 4.0), p["black"], bevel=0)


# ------------------------------------------------------------------ 4 MV circuit breaker (outdoor vacuum)

def mv_circuit_breaker(m):
    p = m.p
    for i, (x, y) in enumerate(((3.0, 4.0), (12.2, 4.0), (3.0, 11.2), (12.2, 11.2))):
        m.box(f"leg{i}", (x, y, 0), (x + 0.8, y + 0.8, 5.2), p["galv"], bevel=0.1)
    m.box("cabinet", (3.4, 4.4, 1.6), (12.6, 11.6, 5.4), p["tx_grey"], bevel=0.3)
    m.box("tank", (2.8, 3.8, 5.2), (13.2, 12.2, 10.6), p["tx_grey"], bevel=0.6)
    m.box("tank_lid", (2.6, 3.6, 10.4), (13.4, 12.4, 11.0), p["tx_grey"], bevel=0.2)
    for i, x in enumerate((4.6, 8.0, 11.4)):
        bushing(m, f"line_bushing_n{i}", (x, 5.0, 10.7), 5.2, 0.55, 1.0, 4, p["polymer"], tilt=(35, 0, 0))
        bushing(m, f"load_bushing_s{i}", (x, 11.0, 10.7), 5.2, 0.55, 1.0, 4, p["polymer"], tilt=(-35, 0, 0))
    m.box("indicator_window", (13.1, 6.8, 7.0), (13.4, 9.2, 8.6), p["black"], bevel=0)
    m.box("indicator_on", (13.35, 7.2, 7.3), (13.5, 8.8, 8.3), p["lamp_red"], bevel=0)
    m.box("op_counter", (13.1, 9.8, 6.2), (13.4, 11.2, 7.0), p["white"], bevel=0)
    m.box("trip_handle_hub", (2.2, 7.4, 7.2), (2.9, 8.6, 8.4), p["dark_steel"], bevel=0.1)
    m.box("trip_handle", (1.6, 7.7, 5.0), (2.3, 8.3, 8.2), p["hazard"], bevel=0.1)
    m.box("cabinet_door_seam", (5.0, 4.3, 2.0), (11.0, 4.45, 5.0), p["black"], bevel=0)
    m.box("cabinet_handle", (10.0, 4.0, 3.0), (10.4, 4.45, 4.2), p["dark_steel"], bevel=0.05)
    m.pipe("earth_lead", [(3.4, 4.4, 0.4), (3.4, 4.4, 2.0)], 0.2, p["copper"], elbows=False)


# ------------------------------------------------------------------ 5 HV circuit breaker (live-tank SF6)

def hv_circuit_breaker(m):
    p = m.p
    m.box("mechanism", (2.0, 4.0, 0), (14.0, 12.0, 4.0), p["tx_grey"], bevel=0.4)
    m.box("mech_window", (5.0, 3.85, 1.6), (7.0, 4.05, 3.0), p["black"], bevel=0)
    m.box("mech_on_flag", (5.3, 3.75, 1.9), (6.7, 3.9, 2.7), p["lamp_red"], bevel=0)
    m.box("spring_flag", (8.0, 3.85, 1.9), (9.6, 4.05, 2.7), p["hazard"], bevel=0)
    m.box("mech_handle", (11.0, 3.6, 1.6), (11.5, 4.1, 3.0), p["dark_steel"], bevel=0.05)
    m.box("frame", (1.0, 3.0, 3.8), (15.0, 13.0, 4.6), p["galv"], bevel=0.1)
    for i, x in enumerate((3.0, 8.0, 13.0)):
        bushing(m, f"support{i}", (x, 8.0, 4.5), 5.6, 0.7, 1.25, 5, p["porcelain"], stud=False)
        m.box(f"pole_head{i}", (x - 0.9, 7.2, 10.4), (x + 0.9, 8.8, 11.6), p["alu"], bevel=0.2)
        m.cyl(f"interrupter{i}", (x, 8.0, 11.4), 0.85, 8.4, p["porcelain"], axis="Y", seg=20)
        for k in range(6):
            yk = 4.6 + k * (6.8 / 5)
            if abs(yk - 8.0) < 1.2:
                continue
            m.cyl(f"int_shed{i}{k}", (x, yk, 11.4), 1.15 if k % 2 == 0 else 1.0, 0.35, p["porcelain"], axis="Y",
                  seg=20, bevel=0.05)
        for nm, y in (("n", 3.6), ("s", 12.4)):
            m.cyl(f"end_cap_{nm}{i}", (x, y + (0.2 if nm == "n" else -0.2), 11.4), 1.0, 0.9, p["alu"], axis="Y",
                  seg=20)
            m.box(f"terminal_{nm}{i}", (x - 0.5, 2.6 if nm == "n" else 12.3, 11.0),
                  (x + 0.5, 3.7 if nm == "n" else 13.4, 11.8), p["alu"], bevel=0.05)
        m.cyl(f"gas_monitor{i}", (x + 1.0, 8.0, 5.4), 0.45, 0.3, p["white"], axis="X", seg=16, bevel=0)
        m.box(f"gas_monitor_mount{i}", (x + 0.6, 7.7, 4.5), (x + 0.95, 8.3, 5.5), p["galv"], bevel=0)


# ------------------------------------------------------------------ 6 MV disconnector (vertical break)

def mv_disconnector(m):
    p = m.p
    m.box("beam_n", (1.0, 2.4, 2.0), (15.0, 3.6, 3.2), p["galv"], bevel=0.1)
    m.box("beam_s", (1.0, 12.4, 2.0), (15.0, 13.6, 3.2), p["galv"], bevel=0.1)
    m.box("side_w", (1.0, 2.4, 2.0), (2.0, 13.6, 3.2), p["galv"], bevel=0.1)
    m.box("side_e", (14.0, 2.4, 2.0), (15.0, 13.6, 3.2), p["galv"], bevel=0.1)
    for i, (x, y) in enumerate(((1.2, 2.6), (14.0, 2.6), (1.2, 12.6), (14.0, 12.6))):
        m.box(f"foot{i}", (x, y, 0), (x + 0.8, y + 0.8, 2.2), p["galv"], bevel=0.1)
    m.pipe("linkage", [(1.5, 14.2, 8.7), (14.5, 14.2, 8.7)], 0.18, p["galv"], elbows=False)
    for i, x in enumerate((4.0, 8.0, 12.0)):
        bushing(m, f"post_n{i}", (x, 3.0, 3.1), 5.0, 0.55, 1.0, 4, p["polymer"], stud=False)
        bushing(m, f"post_s{i}", (x, 13.0, 3.1), 5.0, 0.55, 1.0, 4, p["polymer"], stud=False)
        m.box(f"jaw{i}", (x - 0.6, 2.4, 8.2), (x + 0.6, 3.6, 9.6), p["copper"], bevel=0.1)
        m.box(f"jaw_finger_a{i}", (x - 0.6, 2.6, 9.5), (x - 0.35, 3.4, 10.3), p["copper"], bevel=0)
        m.box(f"jaw_finger_b{i}", (x + 0.35, 2.6, 9.5), (x + 0.6, 3.4, 10.3), p["copper"], bevel=0)
        m.box(f"hinge{i}", (x - 0.6, 12.4, 8.2), (x + 0.6, 13.6, 9.6), p["copper"], bevel=0.1)
        m.box(f"crank{i}", (x - 0.15, 13.4, 8.5), (x + 0.15, 14.4, 9.0), p["galv"], bevel=0)
        m.box(f"terminal_n{i}", (x - 0.5, 0.6, 8.4), (x + 0.5, 2.6, 9.2), p["copper"], bevel=0.05)
        m.box(f"terminal_s{i}", (x - 0.5, 13.4, 8.0), (x + 0.5, 15.4, 8.4), p["copper"], bevel=0.05)
        bp = pivot(m, f"blade{i}_wobble", (x, 13.0, 9.9))
        m.box(f"blade{i}", (-0.12, -10.3, -0.35), (0.12, 0.3, 0.35), p["copper"], bevel=0.05, parent=bp)
        m.cyl(f"hinge_pin{i}", (0, 0, 0), 0.3, 1.0, p["steel"], axis="X", seg=10, bevel=0, parent=bp)
        wobble(bp, "X", 35, 120, offset=math.radians(-35), phase=math.pi / 2)  # starts closed, opens to 70 deg
    m.box("op_shaft_box", (6.6, 13.4, 2.0), (9.4, 15.0, 3.4), p["galv"], bevel=0.1)
    m.box("op_handle_box", (6.8, 0.4, 0.6), (9.2, 2.7, 2.4), p["galv"], bevel=0.1)
    m.box("op_lever", (7.8, -0.4, 1.3), (8.2, 0.6, 1.7), p["hazard"], bevel=0.05)


# ------------------------------------------------------------------ 7 HV disconnector (centre break)

def hv_disconnector(m):
    p = m.p
    for i, x in enumerate((3.0, 8.0, 13.0)):
        m.box(f"base{i}", (x - 0.9, 2.0, 2.0), (x + 0.9, 14.0, 3.2), p["galv"], bevel=0.1)
        for y in (2.4, 12.8):
            m.box(f"leg{i}_{y}", (x - 0.4, y, 0), (x + 0.4, y + 0.8, 2.2), p["galv"], bevel=0.1)
        for nm, y, sgn in (("n", 4.0, 1), ("s", 12.0, -1)):
            m.cyl(f"bearing_{nm}{i}", (x, y, 3.6), 0.9, 1.0, p["dark_steel"], seg=16)
            bushing(m, f"post_{nm}{i}", (x, y, 3.9), 6.2, 0.6, 1.1, 5, p["porcelain"], stud=False)
            rp = pivot(m, f"arm_{nm}{i}_wobble", (x, y, 10.9))
            m.cyl(f"rot_head_{nm}{i}", (0, 0, 0.3), 0.8, 0.8, p["alu"], seg=16, parent=rp)
            m.box(f"arm_{nm}{i}", (-0.3, 0.0 if sgn > 0 else -4.25, 0.4), (0.3, 4.25 if sgn > 0 else 0.0, 0.9),
                  p["alu"], bevel=0.1, parent=rp)
            m.box(f"contact_{nm}{i}", (-0.45, 3.6 if sgn > 0 else -4.3, 0.3), (0.45, 4.3 if sgn > 0 else -3.6, 1.0),
                  p["copper"], bevel=0.05, parent=rp)
            wobble(rp, "Z", 40, 120, offset=math.radians(40 * sgn), phase=-math.pi / 2 * sgn)  # starts closed
            m.box(f"terminal_{nm}{i}", (x - 0.5, y - 2.6 if sgn > 0 else y + 0.6, 11.0),
                  (x + 0.5, y - 0.6 if sgn > 0 else y + 2.6, 11.6), p["alu"], bevel=0.05)
    m.pipe("interphase_rod", [(2.0, 5.6, 2.6), (14.0, 5.6, 2.6)], 0.2, p["galv"], elbows=False)
    m.box("motor_drive", (6.0, 0.2, 0.2), (10.0, 2.6, 4.6), p["tx_grey"], bevel=0.3)
    m.box("motor_drive_window", (7.0, 0.05, 3.0), (9.0, 0.25, 4.0), p["black"], bevel=0)
    m.box("drive_link", (7.8, 2.4, 2.3), (8.2, 5.8, 2.7), p["galv"], bevel=0)


# ------------------------------------------------------------------ 8 line insulators (LV, MV, HV), drawn facing up

def lv_wire_connector(m):
    p = m.p
    m.box("bracket", (5.0, 5.0, 0), (11.0, 11.0, 0.6), p["galv"], bevel=0.1)
    m.cyl("bolt", (8, 8, 2.0), 0.4, 3.2, p["galv"], seg=10)
    m.cyl("spool", (8, 8, 4.4), 2.0, 4.6, p["ceramic"], seg=32)
    m.ring("spool_groove", (8, 8, 4.4), 2.05, 1.4, 1.0, p["ceramic"], seg=32)
    m.cyl("spool_lip", (8, 8, 5.75), 3.0, 0.75, p["ceramic"], seg=32)
    m.cyl("spool_top", (8, 8, 6.9), 1.6, 1.6, p["ceramic"], seg=32)
    m.cyl("nut", (8, 8, 7.85), 0.6, 0.5, p["galv"], seg=6, bevel=0, smooth=False)


def mv_insulator(m):
    p = m.p
    m.cyl("pin_base", (8, 8, 0.4), 1.4, 0.8, p["galv"], seg=16)
    m.cyl("pin", (8, 8, 2.0), 0.5, 3.0, p["galv"], seg=12)
    m.cyl("body", (8, 8, 7.4), 1.5, 8.6, p["porcelain"], seg=28)
    for k, z in enumerate((4.75, 7.75, 10.75)):
        m.cyl(f"skirt{k}", (8, 8, z), 1.55, 1.5, p["porcelain"], r2=3.0 if k < 2 else 2.6, seg=32, bevel=0.1)
    m.cyl("head", (8, 8, 12.0), 1.3, 0.6, p["porcelain"], seg=28)
    m.ring("tie_groove", (8, 8, 11.6), 1.55, 1.2, 0.4, p["porcelain"], seg=28, bevel=0)
    m.box("tie_wire", (6.0, 7.7, 11.9), (10.0, 8.3, 12.4), p["alu"], bevel=0.05)


def hv_insulator(m):
    p = m.p
    m.cyl("base_fitting", (8, 8, 0.8), 1.4, 1.6, p["galv"], seg=20)
    m.cyl("core", (8, 8, 8.2), 0.9, 14.4, p["polymer"], seg=20)
    for k in range(9):
        z = 2.4 + k * 1.5
        big = k % 2 == 0
        m.cyl(f"shed{k}", (8, 8, z), 0.95, 0.5, p["polymer"], r2=3.0 if big else 2.2, seg=28, bevel=0.08)
    m.cyl("top_fitting", (8, 8, 15.6), 1.3, 1.6, p["galv"], seg=20)
    m.box("clevis", (7.2, 7.6, 16.2), (8.8, 8.4, 17.0), p["galv"], bevel=0.1)
    m.ring("corona_ring", (8, 8, 14.6), 2.4, 2.1, 0.3, p["alu"], seg=32)
    for k in range(3):
        a = 2 * math.pi * k / 3
        st = m.mesh_obj(f"ring_strut{k}", _box_mesh(-0.12, 0.6, -0.12, 0.12, 2.25, 0.12), p["alu"],
                        Vector((8, 8, 14.6)) * P)
        st.rotation_euler = (0, 0, a)


# ------------------------------------------------------------------ 9 surge arrester

def surge_arrester(m):
    p = m.p
    m.box("base", (5.0, 5.0, 0), (11.0, 11.0, 1.0), p["galv"], bevel=0.2)
    m.cyl("insulating_base", (8, 8, 1.4), 1.8, 1.2, p["black"], seg=24)
    m.cyl("disconnector", (8, 8, 2.2), 1.2, 0.8, p["dark_steel"], seg=20)
    m.cyl("housing", (8, 8, 7.0), 1.9, 9.4, p["polymer"], seg=28)
    for k in range(6):
        z = 3.2 + k * 1.6
        m.cyl(f"shed{k}", (8, 8, z), 1.95, 0.5, p["polymer"], r2=3.4 if k % 2 == 0 else 2.7, seg=28, bevel=0.08)
    m.cyl("top_cap", (8, 8, 12.4), 2.2, 1.2, p["galv"], seg=24)
    m.cyl("line_stud", (8, 8, 13.4), 0.4, 1.4, p["copper"], seg=10, bevel=0)
    m.box("line_clamp", (7.0, 7.4, 13.6), (9.0, 8.6, 14.2), p["alu"], bevel=0.05)
    m.pipe("ground_lead", [(9.0, 8.0, 2.2), (10.4, 8.0, 2.2), (10.4, 8.0, 0.8)], 0.22, p["hazard"])


# ------------------------------------------------------------------ 10 lattice tower: mast section + crossarm

def lattice_mast(m):
    p = m.p
    c0, c1 = 1.2, 14.8
    corners = [(c0, c0), (c1, c0), (c0, c1), (c1, c1)]
    for i, (x, y) in enumerate(corners):
        sx = 1 if x < 8 else -1
        sy = 1 if y < 8 else -1
        m.box(f"leg{i}_a", (x - 0.2, y - 0.2, 0), (x + sx * 1.6, y + 0.2, 16), p["galv"], bevel=0.03)
        m.box(f"leg{i}_b", (x - 0.2, y - 0.2, 0), (x + 0.2, y + sy * 1.6, 16), p["galv"], bevel=0.03)
    faces = [((c0, c0), (c1, c0)), ((c0, c1), (c1, c1)), ((c0, c0), (c0, c1)), ((c1, c0), (c1, c1))]
    for f, (a, b) in enumerate(faces):
        for z0 in (0.0, 8.0):
            bar(m, f"diag{f}_{z0}_a", (a[0], a[1], z0 + 0.4), (b[0], b[1], z0 + 7.6), 0.5, 0.2, p["galv"])
            bar(m, f"diag{f}_{z0}_b", (b[0], b[1], z0 + 0.4), (a[0], a[1], z0 + 7.6), 0.5, 0.2, p["galv"])
        bar(m, f"girt{f}", (a[0], a[1], 8.0), (b[0], b[1], 8.0), 0.6, 0.25, p["galv"])
        bar(m, f"girt_low{f}", (a[0], a[1], 0.3), (b[0], b[1], 0.3), 0.6, 0.25, p["galv"])
    for z in (4.0, 12.0):
        m.cyl(f"step_bolt{z}", (c0 - 0.6, c0 + 0.8, z), 0.18, 1.4, p["galv"], axis="X", seg=8, bevel=0)
    m.box("number_plate", (6.0, 0.85, 8.1), (10.0, 1.3, 9.7), p["white"], bevel=0)  # bolted to the mid girt


def tower_crossarm(m):
    p = m.p
    tops = [(0.0, 4.6, 15.4), (16.0, 4.6, 15.4)]
    tops_b = [(0.0, 11.4, 15.4), (16.0, 11.4, 15.4)]
    bottom = [(0.0, 8.0, 10.6), (16.0, 8.0, 10.6)]
    bar(m, "chord_top_n", *tops, 0.7, 0.7, p["galv"], overlap=0)
    bar(m, "chord_top_s", *tops_b, 0.7, 0.7, p["galv"], overlap=0)
    bar(m, "chord_bottom", *bottom, 0.7, 0.7, p["galv"], overlap=0)
    for k in range(5):
        x = 0.4 + k * 3.8
        bar(m, f"tie{k}", (x, 4.6, 15.4), (x, 11.4, 15.4), 0.45, 0.2, p["galv"])
        bar(m, f"web_n{k}", (x, 4.6, 15.4), (x + 1.9, 8.0, 10.6), 0.45, 0.2, p["galv"])
        bar(m, f"web_s{k}", (x, 11.4, 15.4), (x + 1.9, 8.0, 10.6), 0.45, 0.2, p["galv"])
        if k < 4:
            bar(m, f"web_n2{k}", (x + 1.9, 8.0, 10.6), (x + 3.8, 4.6, 15.4), 0.45, 0.2, p["galv"])
            bar(m, f"web_s2{k}", (x + 1.9, 8.0, 10.6), (x + 3.8, 11.4, 15.4), 0.45, 0.2, p["galv"])
    m.box("hanger_plate", (7.4, 7.4, 9.6), (8.6, 8.6, 10.6), p["galv"], bevel=0.1)
    m.ring("hanger_shackle", (8.0, 8.0, 9.2), 0.6, 0.35, 0.3, p["galv"], axis="Y", seg=16)


# ------------------------------------------------------------------ build + show

ITEMS = [
    ("power_transformer", power_transformer, (0, 0, 0), "Power transformer"),
    ("pole_transformer", pole_transformer, (2.5, 0, 0), "Pole transformer"),
    ("pad_transformer", pad_transformer, (5, 0, 0), "Pad transformer"),
    ("mv_circuit_breaker", mv_circuit_breaker, (7.5, 0, 0), "MV circuit breaker"),
    ("hv_circuit_breaker", hv_circuit_breaker, (10, 0, 0), "HV circuit breaker"),
    ("mv_disconnector", mv_disconnector, (0, 3, 0), "MV disconnector"),
    ("hv_disconnector", hv_disconnector, (2.5, 3, 0), "HV disconnector"),
    ("lv_wire_connector", lv_wire_connector, (5, 3, 0), "LV"),
    ("mv_insulator", mv_insulator, (6.2, 3, 0), "MV"),
    ("hv_insulator", hv_insulator, (7.4, 3, 0), "HV insulator"),
    ("surge_arrester", surge_arrester, (8.8, 3, 0), "Surge arrester"),
    ("lattice_mast", lattice_mast, (10.4, 3, 0), "Lattice mast"),
    ("tower_crossarm", tower_crossarm, (11.8, 3, 0), "Crossarm"),
]

sc, root, ground = fresh_scene("KiloVolt batch 4 - grid")
built = []
for name, fn, origin, text in ITEMS:
    m = Model(name, origin, root)
    fn(m)
    m.label(text, 16)
    built.append((name, len(m.coll.objects)))
show(sc, ground, (13, 4))
print(built)
