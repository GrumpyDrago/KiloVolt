# Batch 5: switchgear and protection. Sent after kvlib.py.
# Inline devices: cable out on the north face (-Y), in on the south face (+Y); controls face up.
# Lockable devices reach 16 px at the top centre so the lockout padlock overlay (x 5.5..10.5, y 6.5..9.5,
# resting at 16) sits on a handle, hasp or seal post instead of floating.
# Minecraft x = 16 - Blender x (the front-view mirror), which matters for the distribution board's ways.
import math

from mathutils import Vector


def cables(m, xs, z, r=0.7, north=True, south=True, y_in=1.6, y_out=14.4):
    """Short cable tails from the terminals to the block faces, so they meet the neighbouring cable."""
    p = m.p
    for i, x in enumerate(xs):
        if north:
            m.pipe(f"cable_n{i}", [(x, -0.05, z), (x, y_in, z)], r, p["black"], elbows=False)
        if south:
            m.pipe(f"cable_s{i}", [(x, y_out, z), (x, 16.05, z)], r, p["black"], elbows=False)


def lugs(m, xs, z, y_n, y_s, w=1.0):
    p = m.p
    for i, x in enumerate(xs):
        m.box(f"lug_n{i}", (x - w / 2, y_n - 0.6, z - 0.5), (x + w / 2, y_n + 0.6, z + 0.5), p["copper"], bevel=0.05)
        m.box(f"lug_s{i}", (x - w / 2, y_s - 0.6, z - 0.5), (x + w / 2, y_s + 0.6, z + 0.5), p["copper"], bevel=0.05)


def toggle(m, name, center, angle, material, length=2.6):
    """Breaker toggle on a pivot; positive angle leans it toward north (ON)."""
    tp = pivot(m, name, center)
    tp.rotation_euler = (math.radians(angle), 0, 0)
    m.box(name + "_lever", (-1.3, -0.55, -0.4), (1.3, 0.55, length), material, bevel=0.2, parent=tp)
    return tp


# ------------------------------------------------------------------ 1 LV circuit breaker (moulded case)

def circuit_breaker(m):
    p = m.p
    m.box("plate", (0.6, 0.6, 0), (15.4, 15.4, 1.0), p["galv"], bevel=0.1)
    m.box("body", (2.0, 1.6, 0.8), (14.0, 14.4, 11.0), p["black"], bevel=0.6)
    m.box("escutcheon", (3.5, 4.0, 10.8), (12.5, 12.0, 13.4), p["black"], bevel=0.4)
    m.box("handle_recess", (5.0, 6.0, 13.2), (11.0, 10.0, 13.7), p["dark_steel"], bevel=0.2)
    toggle(m, "handle", (8, 8, 13.4), 18, p["dark_steel"], length=2.75)
    m.box("rating_label", (3.8, 2.2, 10.9), (8.0, 3.8, 11.05), p["white"], bevel=0)
    m.box("on_flag", (9.4, 4.4, 13.3), (11.6, 5.6, 13.5), p["lamp_red"], bevel=0)
    m.cyl("push_to_trip", (4.8, 11.0, 13.6), 0.45, 0.6, p["red"], seg=12)
    for nm, (y0, y1) in (("n", (0.6, 2.2)), ("s", (13.8, 15.4))):
        m.box(f"terminal_shield_{nm}", (3.0, y0, 1.0), (13.0, y1, 7.5), p["black"], bevel=0.3)
    lugs(m, (5.0, 8.0, 11.0), 4.2, 0.4, 15.6)
    cables(m, (5.0, 8.0, 11.0), 4.2, y_in=0.6, y_out=15.4)
    for x in (5.0, 8.0, 11.0):
        for y in (3.0, 13.0):
            m.cyl(f"screw_{x}_{y}", (x, y, 11.0), 0.45, 0.3, p["steel"], seg=12, bevel=0)


# ------------------------------------------------------------------ 2 fuse (switch-fuse with HRC links)

def fuse(m):
    p = m.p
    m.box("base", (1.5, 0.6, 0), (14.5, 15.4, 1.8), p["polymer"], bevel=0.3)
    for i, x in enumerate((4.0, 8.0, 12.0)):
        for nm, y in (("n", 3.0), ("s", 13.0)):
            m.box(f"clip_{nm}{i}", (x - 1.1, y - 1.0, 1.6), (x + 1.1, y + 1.0, 5.6), p["copper"], bevel=0.1)
        m.cyl(f"link{i}", (x, 8, 5.4), 1.45, 8.6, p["ceramic"], axis="Y", seg=24)
        for y in (3.9, 12.1):
            m.cyl(f"cap{i}_{y}", (x, y, 5.4), 1.55, 1.2, p["brass"], axis="Y", seg=24)
        for y0, y1 in ((2.2, 3.4), (12.6, 13.8)):
            m.box(f"blade{i}_{y0}", (x - 0.7, y0, 5.25), (x + 0.7, y1, 5.55), p["brass"], bevel=0)
        m.cyl(f"indicator{i}", (x, 8, 6.95), 0.35, 0.3, p["lamp_red"], seg=12, bevel=0)
        m.box(f"label{i}", (x - 0.9, 6.0, 6.75), (x + 0.9, 7.2, 6.86), p["white"], bevel=0)
    for i, x in enumerate((6.0, 10.0)):
        m.box(f"barrier{i}", (x - 0.15, 1.8, 1.6), (x + 0.15, 14.2, 8.0), p["polymer"], bevel=0.05)
    m.box("cover", (1.6, 1.6, 1.7), (14.4, 14.4, 14.6), p["glass"], bevel=0.3)
    for i, x in enumerate((4.6, 11.4)):
        m.box(f"handle_post{i}", (x - 0.4, 7.4, 14.4), (x + 0.4, 8.6, 15.4), p["black"], bevel=0.1)
    m.box("handle_grip", (4.2, 7.2, 15.2), (11.8, 8.8, 16.0), p["black"], bevel=0.3)
    lugs(m, (4.0, 8.0, 12.0), 3.2, 1.0, 15.0)
    cables(m, (4.0, 8.0, 12.0), 3.2, y_in=1.2, y_out=14.8)


# ------------------------------------------------------------------ 3 RCD

def rcd(m):
    p = m.p
    m.box("plate", (1.0, 1.6, 0), (15.0, 14.4, 1.0), p["galv"], bevel=0.1)
    m.box("din_rail", (2.0, 7.0, 0.8), (14.0, 9.0, 1.5), p["steel"], bevel=0.05)
    m.box("body", (3.0, 1.6, 1.3), (13.0, 14.4, 10.6), p["white"], bevel=0.6)
    m.box("front", (4.0, 4.6, 10.4), (12.0, 11.4, 13.6), p["white"], bevel=0.4)
    m.box("toggle_slot", (5.4, 6.6, 13.4), (10.6, 9.4, 13.8), p["dark_steel"], bevel=0.1)
    toggle(m, "toggle", (8, 8, 13.6), 15, p["o2blue"], length=2.5)
    m.cyl("test_button", (10.6, 5.6, 13.7), 0.7, 0.6, p["hazard"], seg=16)
    m.box("test_T", (10.2, 5.5, 14.0), (11.0, 5.7, 14.06), p["black"], bevel=0)
    m.box("trip_window", (4.8, 10.0, 13.55), (6.8, 11.0, 13.65), p["lamp_green"], bevel=0)
    m.box("rating", (6.0, 11.6, 10.55), (11.0, 13.6, 10.65), p["light_grey"], bevel=0)
    for x in (5.5, 10.5):
        for y in (2.8, 13.2):
            m.cyl(f"term_screw_{x}_{y}", (x, y, 10.6), 0.55, 0.4, p["steel"], seg=12, bevel=0)
    lugs(m, (5.5, 10.5), 4.0, 1.0, 15.0)
    cables(m, (5.5, 10.5), 4.0, y_in=1.2, y_out=14.8)


# ------------------------------------------------------------------ 4 contactor

def contactor(m):
    p = m.p
    m.box("plate", (1.0, 1.6, 0), (15.0, 14.4, 1.0), p["galv"], bevel=0.1)
    m.box("coil_body", (3.0, 1.6, 0.8), (13.0, 14.4, 7.0), p["grey"], bevel=0.5)
    m.box("contact_body", (3.2, 2.0, 6.8), (12.8, 14.0, 10.2), p["grey"], bevel=0.4)
    for nm, y in (("n", 2.6), ("s", 13.4)):
        for k in range(5):
            m.box(f"arc_chute_{nm}{k}", (4.0 + k * 1.8, y - 0.5, 10.0), (4.8 + k * 1.8, y + 0.5, 10.4), p["black"],
                  bevel=0)
    m.box("aux_block", (4.6, 4.4, 10.0), (11.4, 11.6, 12.8), p["light_grey"], bevel=0.3)
    m.box("aux_label", (5.0, 4.3, 11.0), (8.0, 4.42, 12.2), p["white"], bevel=0)
    m.box("plunger_guide", (6.8, 6.8, 12.6), (9.2, 9.2, 13.4), p["dark_steel"], bevel=0.1)
    pp = pivot(m, "armature_wobble", (8, 8, 13.6))
    m.box("plunger", (-0.8, -0.8, -0.8), (0.8, 0.8, 0.6), p["hazard"], bevel=0.1, parent=pp)
    wobble(pp, "Z", 0.4, 48, prop="location")
    for x in (3.4, 12.6):
        m.cyl(f"coil_term_{x}", (x, 8.0, 6.0), 0.5, 0.5, p["steel"], axis="X", seg=12, bevel=0)
    m.box("coil_tag_a1", (2.85, 6.8, 4.8), (3.1, 7.8, 5.6), p["white"], bevel=0)
    m.box("coil_tag_a2", (12.9, 8.2, 4.8), (13.15, 9.2, 5.6), p["white"], bevel=0)
    m.cyl("status_led", (11.0, 11.0, 12.85), 0.3, 0.2, p["lamp_green"], seg=10, bevel=0)
    lugs(m, (5.0, 8.0, 11.0), 4.0, 1.0, 15.0)
    cables(m, (5.0, 8.0, 11.0), 4.0, r=0.6, y_in=1.2, y_out=14.8)


# ------------------------------------------------------------------ 5 isolator switch (rotary, in enclosure)

def isolator_switch(m):
    p = m.p
    m.box("enclosure", (1.5, 1.5, 0), (14.5, 14.5, 12.2), p["light_grey"], bevel=0.6)
    m.box("lid", (1.3, 1.3, 12.0), (14.7, 14.7, 13.4), p["light_grey"], bevel=0.4)
    for x in (2.4, 13.6):
        for y in (2.4, 13.6):
            m.cyl(f"lid_screw_{x}_{y}", (x, y, 13.45), 0.4, 0.3, p["steel"], seg=12, bevel=0)
    m.box("yellow_plate", (4.0, 4.0, 13.3), (12.0, 12.0, 13.75), p["hazard"], bevel=0.1)
    m.box("mark_on", (7.7, 4.4, 13.7), (8.3, 5.6, 13.8), p["black"], bevel=0)
    m.ring("mark_off", (11.0, 8.0, 13.75), 0.6, 0.4, 0.1, p["black"], seg=16, bevel=0)
    hp = pivot(m, "handle_wobble", (8, 8, 13.7))
    m.cyl("handle_hub", (0, 0, 0.6), 1.6, 1.4, p["red"], seg=24, parent=hp)
    m.box("handle_bar", (-0.75, -3.6, 1.0), (0.75, 3.6, 2.3), p["red"], bevel=0.4, parent=hp)
    wobble(hp, "Z", 45, 120, offset=math.radians(45), phase=-math.pi / 2)
    for nm, y in (("n", 0.9), ("s", 15.1)):
        m.cyl(f"gland_{nm}", (8, y, 5.0), 1.3, 1.4, p["black"], axis="Y", seg=6, bevel=0.05, smooth=False)
    cables(m, (8.0,), 5.0, r=0.9, y_in=1.0, y_out=15.0)


# ------------------------------------------------------------------ 6 frequency relay (DIN relay in a lidded box)

def frequency_relay(m):
    p = m.p
    # open-topped box (floor + four walls) so the relay shows through the glass lid
    m.box("box_floor", (1.5, 1.5, 0), (14.5, 14.5, 9.2), p["light_grey"], bevel=0.5)
    m.box("wall_w", (1.5, 1.5, 8.8), (2.3, 14.5, 11.7), p["light_grey"], bevel=0.1)
    m.box("wall_e", (13.7, 1.5, 8.8), (14.5, 14.5, 11.7), p["light_grey"], bevel=0.1)
    m.box("wall_n", (1.5, 1.5, 8.8), (14.5, 2.3, 11.7), p["light_grey"], bevel=0.1)
    m.box("wall_s", (1.5, 13.7, 8.8), (14.5, 14.5, 11.7), p["light_grey"], bevel=0.1)
    m.box("din_rail", (2.3, 7.2, 9.1), (13.7, 8.8, 9.4), p["steel"], bevel=0)
    m.box("relay", (4.0, 3.0, 9.0), (12.0, 13.0, 11.3), p["plastic"], bevel=0.3)
    m.box("screen", (5.0, 3.8, 11.25), (10.0, 6.6, 11.4), p["screen"], bevel=0)
    for i, mt in enumerate(("lamp_green", "lamp_red", "hazard")):
        m.cyl(f"led{i}", (5.4 + i * 1.3, 8.0, 11.35), 0.3, 0.2, p[mt], seg=10, bevel=0)
    for i in range(2):
        m.cyl(f"dial{i}", (6.0 + i * 3.0, 10.6, 11.4), 0.7, 0.4, p["blue"], seg=16)
        m.box(f"dial_mark{i}", (5.9 + i * 3.0, 10.0, 11.6), (6.1 + i * 3.0, 10.7, 11.65), p["white"], bevel=0)
    for k in range(4):
        m.cyl(f"term_n{k}", (5.0 + k * 2.0, 2.2, 11.0), 0.4, 0.6, p["steel"], seg=10, bevel=0)
        m.cyl(f"term_s{k}", (5.0 + k * 2.0, 13.8, 11.0), 0.4, 0.6, p["steel"], seg=10, bevel=0)
    m.box("lid_glass", (2.0, 2.0, 11.5), (14.0, 14.0, 11.9), p["glass"], bevel=0.1)
    m.box("lid_frame_n", (1.5, 1.5, 11.5), (14.5, 2.2, 12.2), p["light_grey"], bevel=0.1)
    m.box("lid_frame_s", (1.5, 13.8, 11.5), (14.5, 14.5, 12.2), p["light_grey"], bevel=0.1)
    m.box("hasp", (7.4, 7.4, 11.8), (8.6, 8.6, 16.0), p["galv"], bevel=0.1)
    m.ring("hasp_eye", (8.0, 8.0, 15.0), 0.55, 0.3, 1.3, p["galv"], axis="X", seg=12, bevel=0)
    for nm, y in (("n", 0.9), ("s", 15.1)):
        m.cyl(f"gland_{nm}", (8, y, 4.0), 1.1, 1.4, p["black"], axis="Y", seg=6, bevel=0.05, smooth=False)
    cables(m, (8.0,), 4.0, r=0.75, y_in=1.0, y_out=15.0)


# ------------------------------------------------------------------ 7 MV frequency relay (numerical relay cubicle)

def mv_frequency_relay(m):
    p = m.p
    m.box("plinth", (1.0, 1.4, 0), (15.0, 14.6, 1.0), p["black"], bevel=0.1)
    m.box("cubicle", (1.2, 1.6, 0.8), (14.8, 14.4, 15.8), p["tx_grey"], bevel=0.5)
    m.box("relay_face", (2.4, 3.0, 15.6), (13.6, 13.0, 16.0), p["dark_steel"], bevel=0.2)
    m.box("lcd", (3.2, 3.8, 15.95), (9.4, 7.6, 16.05), p["screen"], bevel=0)
    for k in range(6):
        m.cyl(f"led{k}", (10.4, 4.0 + k * 0.8, 16.0), 0.25, 0.15, p["lamp_red" if k == 0 else "lamp_green"],
              seg=10, bevel=0)
    for r in range(3):
        for c in range(4):
            m.box(f"key{r}{c}", (3.4 + c * 1.5, 8.6 + r * 1.3, 15.95), (4.4 + c * 1.5, 9.4 + r * 1.3, 16.1),
                  p["light_grey"], bevel=0.05)
    m.cyl("reset_button", (11.6, 11.4, 16.0), 0.6, 0.3, p["o2blue"], seg=14, bevel=0)
    m.box("door_seam", (14.75, 2.4, 1.4), (14.85, 13.6, 15.0), p["black"], bevel=0)
    m.box("door_handle", (14.8, 11.0, 6.0), (15.3, 11.6, 9.0), p["dark_steel"], bevel=0.1)
    for side, x0, x1 in (("e", 14.7, 14.9), ("w", 1.1, 1.3)):
        for k in range(6):
            m.box(f"louvre_{side}{k}", (x0, 4.0, 10.0 + k * 0.8), (x1, 9.0, 10.4 + k * 0.8), p["black"], bevel=0)
    m.box("rating_plate", (5.0, 1.45, 11.0), (11.0, 1.65, 13.0), p["alu"], bevel=0)
    m.box("danger_label", (6.0, 1.45, 8.4), (10.0, 1.65, 10.2), p["hazard"], bevel=0)
    for nm, y, sgn in (("n", 1.6, -1), ("s", 14.4, 1)):
        for i, x in enumerate((4.5, 8.0, 11.5)):
            m.cyl(f"bushing_{nm}{i}", (x, y + sgn * 0.6, 4.0), 0.9, 1.6, p["black"], axis="Y", seg=16)
            m.cyl(f"elbow_{nm}{i}", (x, y + sgn * 1.4, 4.0), 0.75, 0.9, p["black"], axis="Y", seg=16)
    cables(m, (4.5, 8.0, 11.5), 4.0, r=0.6, y_in=0.4, y_out=15.6)


# ------------------------------------------------------------------ 8 automatic transfer switch

def automatic_transfer_switch(m):
    p = m.p
    m.box("cabinet", (1.0, 1.4, 0), (15.0, 14.6, 13.2), p["light_grey"], bevel=0.5)
    for i, (x0, x1, nm) in enumerate(((2.0, 7.4, "normal"), (8.6, 14.0, "backup"))):
        m.box(f"{nm}_switch", (x0, 3.0, 13.0), (x1, 13.0, 15.0), p["grey"], bevel=0.3)
        m.box(f"{nm}_window", (x0 + 1.0, 4.0, 14.95), (x1 - 1.0, 6.0, 15.05), p["black"], bevel=0)
        m.box(f"{nm}_flag", (x0 + 1.4, 4.3, 15.0), (x1 - 1.4, 5.7, 15.08), p["lamp_red" if i == 0 else "lamp_green"],
              bevel=0)
    m.cyl("interlock_hub", (8.0, 9.0, 15.0), 1.0, 1.0, p["dark_steel"], seg=16)
    ip = pivot(m, "interlock_wobble", (8.0, 9.0, 15.3))
    m.box("interlock_bar", (-4.6, -0.4, 0), (4.6, 0.4, 0.7), p["hazard"], bevel=0.1, parent=ip)
    wobble(ip, "Z", 20, 120)
    m.box("controller", (3.0, 1.1, 8.0), (13.0, 1.6, 12.4), p["dark_steel"], bevel=0.2)
    m.box("controller_screen", (4.0, 0.95, 9.6), (9.0, 1.15, 11.8), p["screen"], bevel=0)
    m.cyl("lamp_normal", (10.4, 1.0, 11.0), 0.45, 0.3, p["lamp_green"], axis="Y", seg=12, bevel=0)
    m.cyl("lamp_backup", (12.0, 1.0, 11.0), 0.45, 0.3, p["hazard"], axis="Y", seg=12, bevel=0)
    for x in (10.4, 12.0):
        m.box(f"lamp_mount_{x}", (x - 0.6, 1.3, 10.4), (x + 0.6, 1.6, 11.6), p["dark_steel"], bevel=0)
    m.box("plinth", (0.8, 1.2, 0), (15.2, 14.8, 0.8), p["black"], bevel=0.1)
    for nm, y in (("n", 0.9), ("s", 15.1)):
        m.cyl(f"gland_{nm}a", (5.0, y, 3.0), 1.1, 1.4, p["black"], axis="Y", seg=6, bevel=0.05, smooth=False)
    m.cyl("gland_sb", (11.0, 15.1, 3.0), 1.1, 1.4, p["black"], axis="Y", seg=6, bevel=0.05, smooth=False)
    cables(m, (5.0,), 3.0, r=0.75, y_in=1.0, y_out=15.0)
    m.pipe("cable_backup", [(11.0, 15.0, 3.0), (11.0, 16.05, 3.0)], 0.75, p["black"], elbows=False)


# ------------------------------------------------------------------ 9 energy meter (induction disc meter)

def energy_meter(m):
    p = m.p
    m.box("base", (2.0, 1.6, 0), (14.0, 14.4, 9.2), p["black"], bevel=0.6)
    for nm, (y0, y1) in (("n", (1.4, 3.6)), ("s", (12.4, 14.6))):
        m.box(f"terminal_cover_{nm}", (3.0, y0, 0.4), (13.0, y1, 6.0), p["black"], bevel=0.3)
    m.box("nameplate", (3.4, 3.4, 9.0), (12.6, 8.4, 9.5), p["white"], bevel=0)
    m.box("register", (5.0, 4.0, 9.4), (11.0, 6.2, 10.4), p["black"], bevel=0.1)
    for k in range(5):
        m.box(f"digit{k}", (5.4 + k * 1.1, 3.9, 9.6), (6.2 + k * 1.1, 4.05, 10.2), p["white"], bevel=0)
    m.box("disc_window_frame", (3.4, 8.6, 9.0), (12.6, 13.2, 9.4), p["dark_steel"], bevel=0.05)
    dp = pivot(m, "disc_spin", (8.0, 10.9, 10.0))
    m.cyl("disc", (0, 0, 0), 3.2, 0.22, p["alu"], seg=48, bevel=0, parent=dp)
    m.box("disc_mark", (2.4, -0.2, 0.1), (3.2, 0.2, 0.16), p["black"], bevel=0, parent=dp)
    m.cyl("disc_spindle", (0, 0, -0.3), 0.2, 1.0, p["steel"], seg=8, bevel=0, parent=dp)
    spin(dp, "Z", 6)
    m.box("brake_magnet", (10.6, 10.0, 9.3), (12.2, 11.8, 10.6), p["dark_steel"], bevel=0.1)
    m.box("glass_cover", (2.5, 2.5, 9.1), (13.5, 13.5, 14.6), p["glass"], bevel=0.6)
    m.box("cover_rim", (2.3, 2.3, 9.0), (13.7, 13.7, 9.6), p["black"], bevel=0.1)
    m.cyl("seal_post", (8.0, 8.0, 15.2), 0.7, 1.6, p["alu"], seg=12)
    m.cyl("seal_post_base", (8.0, 8.0, 14.5), 1.1, 0.4, p["black"], seg=16)
    pulse = mat("meter_pulse_led", (0.3, 0.0, 0.0), 0.0, 0.2, emit=(1.0, 0.05, 0.02), emit_strength=4.0, noise=0.0)
    m.cyl("pulse_led", (12.0, 4.0, 9.65), 0.3, 0.3, pulse, seg=10, bevel=0)
    lugs(m, (5.0, 8.0, 11.0), 2.5, 1.0, 15.0)
    cables(m, (5.0, 8.0, 11.0), 2.5, r=0.6, y_in=1.2, y_out=14.8)
    flicker(pulse, 1, 8)


# ------------------------------------------------------------------ 10 grid monitor (SCADA console)

def grid_monitor(m):
    p = m.p
    m.box("pedestal", (2.0, 4.0, 0), (14.0, 14.0, 8.0), p["tx_grey"], bevel=0.4)
    m.box("pedestal_door", (3.0, 3.9, 1.0), (13.0, 4.05, 7.0), p["grey"], bevel=0)
    m.box("desk", (1.0, 1.8, 7.8), (15.0, 14.4, 8.8), p["dark_steel"], bevel=0.3)
    m.box("keyboard", (4.0, 2.6, 8.7), (12.0, 6.0, 9.2), p["black"], bevel=0.1)
    for r in range(3):
        for c in range(8):
            m.box(f"key{r}{c}", (4.3 + c * 0.95, 2.9 + r * 1.0, 9.1), (5.0 + c * 0.95, 3.6 + r * 1.0, 9.35),
                  p["grey"], bevel=0.02)
    m.box("mouse", (12.6, 3.2, 8.7), (13.6, 4.6, 9.2), p["black"], bevel=0.2)
    m.box("stand_post", (7.4, 10.6, 8.7), (8.6, 11.6, 10.6), p["dark_steel"], bevel=0.1)
    m.box("stand_foot", (6.0, 9.8, 8.7), (10.0, 12.4, 9.1), p["dark_steel"], bevel=0.1)
    m.box("monitor", (2.0, 9.6, 10.0), (14.0, 10.8, 15.8), p["black"], bevel=0.2)
    m.box("screen", (2.5, 9.48, 10.5), (13.5, 9.62, 15.3), p["water"], bevel=0)
    pts = [(2.9 + k * 0.25, 9.42, 12.9 + 1.6 * math.sin(k * 0.55)) for k in range(41)]
    for k in range(len(pts) - 1):
        bar(m, f"wave{k}", pts[k], pts[k + 1], 0.12, 0.06, p["screen"], overlap=0.02)
    for k in range(3):
        m.box(f"bar{k}", (3.0 + k * 1.0, 9.42, 10.8), (3.6 + k * 1.0, 9.5, 11.4 + k * 0.4), p["hazard"], bevel=0)
    sp = pivot(m, "scan_wobble", (8.0, 9.4, 12.9))
    m.box("scanline", (-0.06, -0.03, -2.3), (0.06, 0.03, 2.3), p["lamp_green"], bevel=0, parent=sp)
    wobble(sp, "X", 5.0, 60, prop="location")
    m.cyl("tower_post", (14.0, 13.6, 10.0), 0.2, 2.6, p["galv"], seg=8, bevel=0)
    m.cyl("tower_g", (14.0, 13.6, 11.7), 0.4, 0.9, p["lamp_green"], seg=12, bevel=0)
    m.cyl("tower_r", (14.0, 13.6, 12.6), 0.4, 0.9, p["lamp_red"], seg=12, bevel=0)


# ------------------------------------------------------------------ 11 LV capacitor bank (can rack)

def lv_capacitor_bank(m):
    p = m.p
    for x in (0.6, 14.4):
        for y in (0.6, 14.4):
            m.box(f"post_{x}_{y}", (x, y, 0), (x + 1.0, y + 1.0, 16.0), p["galv"], bevel=0.1)
    for z in (0.6, 7.6, 15.0):
        m.box(f"shelf_{z}", (0.8, 0.8, z), (15.2, 15.2, z + 0.6), p["galv"], bevel=0.1)
    for tier, z0 in enumerate((1.2, 8.2)):
        for i, (x, y) in enumerate(((4.6, 4.6), (11.4, 4.6), (4.6, 11.4), (11.4, 11.4))):
            m.cyl(f"can{tier}{i}", (x, y, z0 + 2.6), 2.5, 5.2, p["alu"], seg=32)
            m.cyl(f"can_lid{tier}{i}", (x, y, z0 + 5.3), 2.3, 0.4, p["black"], seg=32)
            for k in range(3):
                a = 2 * math.pi * k / 3
                m.cyl(f"can_term{tier}{i}{k}", (x + 1.1 * math.cos(a), y + 1.1 * math.sin(a), z0 + 5.8), 0.3, 0.8,
                      p["ceramic"], seg=10, bevel=0)
        for k in range(3):
            a = 2 * math.pi * k / 3
            for y in (4.6, 11.4):
                m.box(f"bus{tier}{k}_{y}", (4.6 + 1.1 * math.cos(a) - 0.25, y + 1.1 * math.sin(a) - 0.25, z0 + 6.1),
                      (11.4 + 1.1 * math.cos(a) + 0.25, y + 1.1 * math.sin(a) + 0.25, z0 + 6.3), p["copper"],
                      bevel=0)
    m.box("status_box", (6.0, 0.6, 15.5), (10.0, 2.6, 16.0), p["light_grey"], bevel=0.1)
    m.cyl("powered_lamp", (8.0, 0.55, 15.75), 0.3, 0.2, p["lamp_green"], axis="Y", seg=10, bevel=0)


# ------------------------------------------------------------------ 12 MV capacitor bank (unit rack)

def mv_capacitor_bank(m):
    p = m.p
    for x in (0.6, 14.4):
        for y in (2.0, 13.0):
            m.box(f"post_{x}_{y}", (x, y, 0), (x + 1.0, y + 1.0, 16.0), p["galv"], bevel=0.1)
    for z in (0.6, 8.0):
        m.box(f"shelf_{z}", (0.8, 2.2, z), (15.2, 13.8, z + 0.6), p["galv"], bevel=0.1)
    for tier, z0 in enumerate((1.2, 8.6)):
        for i, x in enumerate((3.4, 8.0, 12.6)):
            m.box(f"unit{tier}{i}", (x - 1.9, 3.4, z0), (x + 1.9, 12.6, z0 + 4.4), p["tx_grey"], bevel=0.3)
            for y in (5.4, 10.6):
                bushing(m, f"bush{tier}{i}_{y}", (x, y, z0 + 4.3), 1.0, 0.35, 0.6, 1, p["porcelain"], stud=False)
                m.cyl(f"fuse{tier}{i}_{y}", (x, y, z0 + 6.1), 0.38, 1.3, p["black"], seg=12)
            m.box(f"lift_lug{tier}{i}", (x - 0.3, 3.0, z0 + 3.0), (x + 0.3, 3.5, z0 + 4.0), p["tx_grey"], bevel=0)
        for y in (5.4, 10.6):
            m.box(f"bus{tier}_{y}", (1.4, y - 0.3, z0 + 6.7), (14.6, y + 0.3, z0 + 7.1), p["copper"], bevel=0.05)
    m.box("top_frame", (0.6, 2.0, 15.6), (15.4, 14.0, 16.0), p["galv"], bevel=0.1)
    m.cyl("powered_lamp", (8.0, 1.95, 15.4), 0.35, 0.3, p["lamp_green"], axis="Y", seg=10, bevel=0)
    m.box("lamp_bracket", (7.4, 1.9, 15.0), (8.6, 2.3, 15.7), p["galv"], bevel=0)


# ------------------------------------------------------------------ 13 distribution board (4 ways)

WAY_X = [(2.25, 4.75), (5.25, 7.75), (8.25, 10.75), (11.25, 13.75)]  # Minecraft x 11.25.. mirrored
WAY_STATE = ["on", "on", "off", "tripped"]  # shows all three states
TOGGLE_Z = {"on": (8.5, 11.0), "off": (5.5, 8.0), "tripped": (7.0, 9.5)}


def distribution_board(m):
    p = m.p
    m.box("cabinet", (0.5, 0.0, 0), (15.5, 15.5, 16.0), p["light_grey"], bevel=0.5)
    m.box("chassis_cover", (1.6, -0.25, 2.4), (14.4, 0.2, 13.6), p["black"], bevel=0.1)
    m.box("label_strip", (1.8, -0.35, 13.8), (14.2, 0.1, 14.8), p["white"], bevel=0)
    for w, (x0, x1) in enumerate(WAY_X):
        st = WAY_STATE[w]
        m.box(f"way{w}_body", (x0, -1.0, 3.0), (x1, 0.0, 13.0), p["white"], bevel=0.2)
        m.box(f"way{w}_slot", (x0 + 0.4, -1.1, 5.2), (x1 - 0.4, -0.9, 11.3), p["dark_steel"], bevel=0)
        z0, z1 = TOGGLE_Z[st]
        m.box(f"way{w}_toggle", (x0 + 0.5, -2.5, z0), (x1 - 0.5, -0.9, z1), p["black"], bevel=0.15)
        if st == "tripped":
            m.box(f"way{w}_trip_flag", (x0 + 0.6, -1.05, 3.6), (x1 - 0.6, -0.95, 4.6), p["lamp_red"], bevel=0)
        else:
            m.box(f"way{w}_flag", (x0 + 0.6, -1.05, 3.6), (x1 - 0.6, -0.95, 4.6),
                  p["lamp_red" if st == "on" else "lamp_green"], bevel=0)
        m.box(f"way{w}_label", (x0 + 0.2, -0.4, 14.0), (x1 - 0.2, -0.3, 14.6), p["light_grey"], bevel=0)
    for z in (2.0, 14.0):
        m.box(f"hinge_{z}", (15.3, 0.6, z - 0.8), (15.8, 1.6, z + 0.8), p["steel"], bevel=0.1)
    for i, x in enumerate((4.0, 8.0, 12.0)):
        m.cyl(f"gland_top{i}", (x, 9.0, 16.2), 0.9, 0.8, p["black"], seg=6, bevel=0.05, smooth=False)
    m.box("danger_sign", (5.6, -0.1, 0.8), (10.4, 0.05, 2.2), p["hazard"], bevel=0)


# ------------------------------------------------------------------ build + show

ITEMS = [
    ("circuit_breaker", circuit_breaker, (0, 0, 0), "Circuit breaker"),
    ("fuse", fuse, (2.5, 0, 0), "Fuse"),
    ("rcd", rcd, (5, 0, 0), "RCD"),
    ("contactor", contactor, (7.5, 0, 0), "Contactor"),
    ("isolator_switch", isolator_switch, (10, 0, 0), "Isolator switch"),
    ("frequency_relay", frequency_relay, (12.5, 0, 0), "Frequency relay"),
    ("distribution_board", distribution_board, (15, 0, 0), "Distribution board"),
    ("mv_frequency_relay", mv_frequency_relay, (0, 3, 0), "MV frequency relay"),
    ("automatic_transfer_switch", automatic_transfer_switch, (2.5, 3, 0), "Transfer switch"),
    ("energy_meter", energy_meter, (5, 3, 0), "Energy meter"),
    ("grid_monitor", grid_monitor, (7.5, 3, 0), "Grid monitor"),
    ("lv_capacitor_bank", lv_capacitor_bank, (10, 3, 0), "LV capacitor bank"),
    ("mv_capacitor_bank", mv_capacitor_bank, (12.5, 3, 0), "MV capacitor bank"),
]

sc, root, ground = fresh_scene("KiloVolt batch 5 - switchgear")
built = []
for name, fn, origin, text in ITEMS:
    m = Model(name, origin, root)
    fn(m)
    m.label(text, 16)
    built.append((name, len(m.coll.objects)))
show(sc, ground, (16, 4))
print(built)
