# Batch 6: storage and solar. Sent after kvlib.py.
# Batteries face no direction and show their charge level (states 0..4) on every side: a 4-segment LED bar,
# shown here at charge 3. Inverters, UPS and charge controller are inline: AC/out on north (-Y), in on south.
import math

from mathutils import Vector

CHARGE = 3


def charge_bars(m, z0, lit=CHARGE, inset=0.6):
    """A 4-segment charge gauge on each of the four sides."""
    p = m.p
    for side, (axis, pos, sgn) in {"n": ("y", inset, -1), "s": ("y", 16 - inset, 1), "w": ("x", inset, -1),
                                  "e": ("x", 16 - inset, 1)}.items():
        for k in range(4):
            u0, u1 = 5.2 + k * 1.5, 6.4 + k * 1.5
            mtl = p["lamp_green"] if k < lit else p["led_off"]
            t0, t1 = (pos - 0.3, pos + 0.05) if sgn < 0 else (pos - 0.05, pos + 0.3)
            if axis == "y":
                m.box(f"gauge_{side}{k}", (u0, t0, z0), (u1, t1, z0 + 0.9), mtl, bevel=0)
            else:
                m.box(f"gauge_{side}{k}", (t0, u0, z0), (t1, u1, z0 + 0.9), mtl, bevel=0)


def gland_cable(m, name, x, z, north=True, r=0.7):
    p = m.p
    y_face, y_body = (-0.05, 1.6) if north else (16.05, 14.4)
    m.pipe(name, [(x, y_face, z), (x, y_body, z)], r, p["black"], elbows=False)


# ------------------------------------------------------------------ 1 lead-acid battery (clear-jar stationary cells)

def lead_acid_battery(m):
    p = m.p
    m.box("rack_base", (0.4, 0.4, 0), (15.6, 15.6, 0.8), p["dark_steel"], bevel=0.1)
    for x in (0.4, 14.8):
        for y in (0.4, 14.8):
            m.box(f"post_{x}_{y}", (x, y, 0), (x + 0.8, y + 0.8, 15.6), p["dark_steel"], bevel=0.05)
    m.box("shelf", (0.4, 0.4, 7.6), (15.6, 15.6, 8.2), p["dark_steel"], bevel=0.1)
    m.box("top_rail_n", (0.4, 0.4, 15.0), (15.6, 1.2, 15.6), p["dark_steel"], bevel=0.05)
    m.box("top_rail_s", (0.4, 14.8, 15.0), (15.6, 15.6, 15.6), p["dark_steel"], bevel=0.05)
    m.box("top_rail_w", (0.4, 0.4, 15.0), (1.2, 15.6, 15.6), p["dark_steel"], bevel=0.05)
    m.box("top_rail_e", (14.8, 0.4, 15.0), (15.6, 15.6, 15.6), p["dark_steel"], bevel=0.05)
    for tier, z0 in enumerate((0.8, 8.2)):
        for i, x in enumerate((3.0, 8.0, 13.0)):
            m.box(f"jar{tier}{i}", (x - 2.2, 2.0, z0), (x + 2.2, 14.0, z0 + 5.6), p["glass"], bevel=0.3)
            m.box(f"electrolyte{tier}{i}", (x - 2.0, 2.2, z0 + 0.2), (x + 2.0, 13.8, z0 + 4.6), p["water"], bevel=0)
            for k in range(7):
                y = 3.0 + k * 1.6
                m.box(f"plate{tier}{i}{k}", (x - 1.8, y, z0 + 0.6), (x + 1.8, y + 0.35, z0 + 4.4), p["lead"], bevel=0)
            m.box(f"lid{tier}{i}", (x - 2.25, 1.95, z0 + 5.5), (x + 2.25, 14.05, z0 + 6.1), p["black"], bevel=0.15)
            m.cyl(f"vent{tier}{i}", (x, 8.0, z0 + 6.35), 0.6, 0.6, p["light_grey"], seg=12)
            m.cyl(f"post_pos{tier}{i}", (x, 4.0, z0 + 6.4), 0.45, 0.8, p["red"], seg=12, bevel=0.05)
            m.cyl(f"post_neg{tier}{i}", (x, 12.0, z0 + 6.4), 0.45, 0.8, p["black"], seg=12, bevel=0.05)
        for i in range(2):
            x0, x1 = 3.0 + i * 5.0, 8.0 + i * 5.0
            y = 4.0 if i % 2 == 0 else 12.0
            m.box(f"link{tier}{i}", (x0 - 0.4, y - 0.35, z0 + 6.6), (x1 + 0.4, y + 0.35 + 8.0 * 0, z0 + 6.9),
                  p["lead"], bevel=0.05)
    m.pipe("tier_link", [(13.0, 12.0, 7.1), (14.2, 12.0, 7.1), (14.2, 4.0, 8.6), (13.0, 4.0, 8.6)], 0.3,
           p["red"])
    charge_bars(m, 15.9 - 1.2, inset=0.4)


# ------------------------------------------------------------------ 2 LFP battery (rack-mount modules)

def lfp_battery(m):
    p = m.p
    m.box("cabinet", (0.8, 0.8, 0), (15.2, 15.2, 16.0), p["white"], bevel=0.4)
    for k in range(4):
        z = 0.8 + k * 3.6
        for side, y0, y1 in (("n", 0.55, 0.85), ("s", 15.15, 15.45)):
            m.box(f"module{k}_{side}", (2.0, y0, z), (14.0, y1, z + 3.2), p["dark_steel"], bevel=0.1)
            m.box(f"module{k}_{side}_led", (3.0, y0 - 0.05, z + 2.3), (4.0, y1 + 0.05, z + 2.7), p["lamp_green"],
                  bevel=0)
            for hx in (2.4, 13.2):
                m.box(f"module{k}_{side}_handle{hx}", (hx, y0 - 0.5 if side == "n" else y1 - 0.1, z + 1.0),
                      (hx + 0.4, y0 + 0.1 if side == "n" else y1 + 0.5, z + 2.2), p["steel"], bevel=0.05)
            for cx, cm in ((10.6, "orange"), (12.0, "black")):
                m.cyl(f"module{k}_{side}_conn{cx}", (cx, y0 - 0.2 if side == "n" else y1 + 0.2, z + 1.6), 0.45,
                      0.6, p[cm], axis="Y", seg=12, bevel=0)
    m.box("top_vent", (3.0, 3.0, 15.95), (13.0, 13.0, 16.1), p["dark_steel"], bevel=0)
    charge_bars(m, 0.0 + 14.9, inset=0.8)


# ------------------------------------------------------------------ 3 nickel-iron battery (Edison cells in a crate)

def nickel_iron_battery(m):
    p = m.p
    m.box("crate_floor", (0.4, 0.4, 0), (15.6, 15.6, 1.0), p["wood"], bevel=0.1)
    for i in range(3):
        z = 1.0 + i * 2.4
        m.box(f"crate_n{i}", (0.4, 0.4, z), (15.6, 1.2, z + 1.8), p["wood"], bevel=0.1)
        m.box(f"crate_s{i}", (0.4, 14.8, z), (15.6, 15.6, z + 1.8), p["wood"], bevel=0.1)
        m.box(f"crate_w{i}", (0.4, 1.2, z), (1.2, 14.8, z + 1.8), p["wood"], bevel=0.1)
        m.box(f"crate_e{i}", (14.8, 1.2, z), (15.6, 14.8, z + 1.8), p["wood"], bevel=0.1)
    for x in (0.4, 14.8):
        for y in (0.4, 14.8):
            m.box(f"crate_post_{x}_{y}", (x, y, 0.8), (x + 0.8, y + 0.8, 8.4), p["wood"], bevel=0.05)
    for r in range(2):
        for c in range(3):
            x, y = 3.4 + c * 4.6, 4.6 + r * 6.8
            m.box(f"cell{r}{c}", (x - 2.0, y - 3.0, 1.0), (x + 2.0, y + 3.0, 13.0), p["nickel"], bevel=0.3)
            for k in range(4):
                m.box(f"cell{r}{c}_rib{k}", (x - 2.1, y - 3.1 + k * 0.05, 3.0 + k * 2.4),
                      (x + 2.1, y + 3.1, 3.4 + k * 2.4), p["nickel"], bevel=0.05)
            m.box(f"cell{r}{c}_lid", (x - 2.0, y - 3.0, 12.9), (x + 2.0, y + 3.0, 13.4), p["nickel"], bevel=0.2)
            m.cyl(f"cell{r}{c}_filler", (x, y, 13.7), 0.6, 0.8, p["dark_steel"], seg=12)
            m.cyl(f"cell{r}{c}_pos", (x, y - 1.9, 13.8), 0.45, 1.0, p["red"], seg=12, bevel=0.05)
            m.cyl(f"cell{r}{c}_neg", (x, y + 1.9, 13.8), 0.45, 1.0, p["dark_steel"], seg=12, bevel=0.05)
        for c in range(2):
            x0, x1 = 3.4 + c * 4.6, 8.0 + c * 4.6
            y = 4.6 + r * 6.8 + (1.9 if c % 2 == 0 else -1.9)
            m.box(f"link{r}{c}", (x0 - 0.3, y - 0.3, 14.1), (x1 + 0.3, y + 0.3, 14.4), p["copper"], bevel=0.05)
    m.box("row_link", (12.4, 2.4, 14.1), (13.0, 9.6, 14.4), p["copper"], bevel=0.05)
    charge_bars(m, 6.3, inset=0.4)  # on the top crate board


# ------------------------------------------------------------------ 4 BESS rack (tiling battery rack)

def bess_rack(m):
    p = m.p
    for x in (0.2, 15.0):
        for y in (0.2, 15.0):
            m.box(f"upright_{x}_{y}", (x, y, 0), (x + 0.8, y + 0.8, 16.0), p["white"], bevel=0.1)
    m.box("floor", (0.2, 0.2, 0), (15.8, 15.8, 0.6), p["dark_steel"], bevel=0.1)
    m.box("roof", (0.2, 0.2, 15.4), (15.8, 15.8, 16.0), p["white"], bevel=0.1)
    m.box("side_w", (0.4, 1.0, 0.6), (0.7, 15.0, 15.4), p["white"], bevel=0)
    m.box("side_e", (15.3, 1.0, 0.6), (15.6, 15.0, 15.4), p["white"], bevel=0)
    m.box("spine", (7.6, 1.0, 0.6), (8.4, 15.0, 15.4), p["white"], bevel=0)
    for col, (x0, x1) in enumerate(((1.0, 7.4), (8.6, 15.0))):
        for k in range(4):
            z = 0.8 + k * 3.5
            m.box(f"mod{col}{k}", (x0, 1.4, z), (x1, 14.6, z + 3.2), p["dark_steel"], bevel=0.15)
            for side, y in (("n", 1.3), ("s", 14.7)):
                m.box(f"mod{col}{k}_{side}_led", (x0 + 0.6, y - 0.1, z + 2.3), (x0 + 1.4, y + 0.1, z + 2.7),
                      p["lamp_green"], bevel=0)
                m.cyl(f"mod{col}{k}_{side}_conn", (x1 - 1.0, y, z + 1.4), 0.45, 0.5, p["orange"], axis="Y", seg=12,
                      bevel=0)
    m.box("bms", (1.0, 1.4, 14.8), (15.0, 14.6, 15.4), p["light_grey"], bevel=0.05)
    for side, y in (("n", 1.0), ("s", 15.0)):
        m.box(f"cable_tray_{side}", (1.0, y - 0.4, 15.0), (15.0, y + 0.4, 15.4), p["galv"], bevel=0)


# ------------------------------------------------------------------ 5 BESS controller (power conversion system)

def bess_controller(m):
    p = m.p
    m.box("plinth", (0.5, 0.5, 0), (15.5, 15.5, 0.8), p["dark_steel"], bevel=0.1)
    m.box("cabinet", (0.8, 0.8, 0.6), (15.2, 15.2, 14.4), p["white"], bevel=0.4)
    m.box("door_seam", (7.9, 0.65, 1.2), (8.1, 0.8, 13.8), p["light_grey"], bevel=0)
    for x in (6.8, 9.2):
        m.box(f"door_handle{x}", (x - 0.25, 0.3, 6.0), (x + 0.25, 0.85, 8.4), p["dark_steel"], bevel=0.05)
    m.box("hmi", (1.8, 0.45, 9.0), (6.6, 0.85, 12.6), p["dark_steel"], bevel=0.1)
    m.box("hmi_screen", (2.2, 0.35, 9.4), (6.2, 0.5, 12.2), p["screen"], bevel=0)
    m.cyl("estop", (12.4, 0.5, 11.0), 0.9, 0.8, p["red"], axis="Y", seg=20)
    m.box("estop_plate", (11.2, 0.6, 9.8), (13.6, 0.85, 12.2), p["hazard"], bevel=0)
    for i, mt in enumerate(("lamp_green", "hazard", "lamp_red")):
        m.cyl(f"status{i}", (10.0 + i * 1.6, 0.55, 13.2), 0.4, 0.6, p[mt], axis="Y", seg=12, bevel=0)
    for side, x0, x1 in (("w", 0.65, 0.85), ("e", 15.15, 15.35)):
        for k in range(8):
            m.box(f"grille_{side}{k}", (x0, 3.0, 2.0 + k * 1.1), (x1, 13.0, 2.5 + k * 1.1), p["dark_steel"], bevel=0)
    m.box("fan_deck", (1.0, 1.0, 14.2), (15.0, 15.0, 14.8), p["light_grey"], bevel=0.1)
    for i, x in enumerate((4.5, 11.5)):
        m.ring(f"fan_ring{i}", (x, 8.0, 15.2), 3.2, 2.8, 0.9, p["dark_steel"], seg=32)
        axial_fan(m, f"exhaust_fan{i}_spin", (x, 8.0, 15.2), 2.7, 5, p["dark_steel"], axis="Z", deg=22)
        for k in range(3):
            m.ring(f"fan_guard{i}{k}", (x, 8.0, 15.6), 2.9 - k * 0.9, 2.75 - k * 0.9, 0.12, p["dark_steel"], seg=32,
                   bevel=0)
        m.box(f"fan_guard_bar{i}", (x - 2.9, 7.9, 15.55), (x + 2.9, 8.1, 15.67), p["dark_steel"], bevel=0)
    m.box("rating_plate", (9.6, 0.7, 2.0), (13.4, 0.85, 3.6), p["alu"], bevel=0)


# ------------------------------------------------------------------ 6 UPS (tower)

def ups(m):
    p = m.p
    m.box("body", (3.0, 1.6, 0.6), (13.0, 14.4, 14.6), p["black"], bevel=0.6)
    for x in (3.2, 12.0):
        m.box(f"foot{x}", (x, 2.0, 0), (x + 0.8, 14.0, 0.8), p["dark_steel"], bevel=0.1)
    m.box("top_panel", (4.0, 2.6, 14.4), (12.0, 13.4, 15.4), p["dark_steel"], bevel=0.3)
    m.box("lcd", (5.0, 3.4, 15.35), (11.0, 7.4, 15.5), p["screen"], bevel=0)
    for i in range(4):
        m.cyl(f"button{i}", (5.4 + i * 1.75, 9.0, 15.45), 0.45, 0.3, p["grey"], seg=12, bevel=0)
    m.box("backup_lamp", (5.0, 10.6, 15.35), (6.6, 11.4, 15.55), p["hazard"], bevel=0)
    m.box("online_lamp", (7.2, 10.6, 15.35), (8.8, 11.4, 15.55), p["lamp_green"], bevel=0)
    m.box("power_button_ring", (9.4, 10.2, 15.35), (11.0, 11.8, 15.5), p["dark_steel"], bevel=0)
    m.cyl("power_button", (10.2, 11.0, 15.5), 0.6, 0.3, p["o2blue"], seg=16, bevel=0)
    m.cyl("lock_post", (8.0, 8.0, 15.7), 0.6, 0.8, p["galv"], seg=12)
    for side, x0, x1 in (("w", 2.85, 3.05), ("e", 12.95, 13.15)):
        for k in range(10):
            m.box(f"vent_{side}{k}", (x0, 3.0, 2.0 + k * 1.1), (x1, 13.0, 2.5 + k * 1.1), p["dark_steel"], bevel=0)
    m.ring("rear_fan_shroud", (8.0, 14.6, 9.3), 3.3, 3.0, 0.8, p["dark_steel"], axis="Y", seg=32)
    axial_fan(m, "rear_fan_spin", (8.0, 14.6, 9.3), 2.9, 7, p["grey"], axis="Y", deg=25)
    for k in range(3):
        m.ring(f"rear_guard{k}", (8.0, 15.0, 9.3), 3.1 - k * 1.0, 2.95 - k * 1.0, 0.12, p["dark_steel"], axis="Y",
               seg=32, bevel=0)
    m.box("rear_guard_bar", (4.9, 14.95, 9.2), (11.1, 15.07, 9.4), p["dark_steel"], bevel=0)
    gland_cable(m, "cable_out", 8.0, 3.0, north=True)
    gland_cable(m, "cable_in", 6.0, 3.0, north=False)
    m.box("outlet_panel", (9.0, 14.35, 1.6), (12.0, 14.6, 4.6), p["dark_steel"], bevel=0.05)


# ------------------------------------------------------------------ 7 solar panel (slab, slight tilt)

def solar_panel(m):
    p = m.p
    tilt = 8.0
    for i, y in enumerate((2.0, 14.0)):
        h = 0.9 + (y - 0.5) * math.tan(math.radians(tilt))
        m.box(f"rail{i}", (0.2, y - 0.5, 0), (15.8, y + 0.5, h), p["alu"], bevel=0.1)
    pp = pivot(m, "panel", (8.0, 0.5, 1.0))
    pp.rotation_euler = (math.radians(tilt), 0, 0)  # back edge higher
    m.box("frame", (-8.0, 0.0, 0.0), (8.0, 15.6, 0.9), p["alu"], bevel=0.15, parent=pp)
    m.box("backsheet", (-7.5, 0.5, 0.7), (7.5, 15.1, 0.95), p["backsheet"], bevel=0, parent=pp)
    for r in range(6):
        for c in range(6):
            x0 = -7.3 + c * 2.45
            y0 = 0.7 + r * 2.4
            m.box(f"cell{r}{c}", (x0, y0, 0.9), (x0 + 2.3, y0 + 2.25, 0.99), p["pv_cell"], bevel=0, parent=pp)
    for c in range(6):
        for k in (0.75, 1.55):
            x = -7.3 + c * 2.45 + k
            m.box(f"busbar{c}_{k}", (x - 0.04, 0.7, 0.985), (x + 0.04, 15.0, 1.0), p["steel"], bevel=0, parent=pp)
    m.box("junction_box", (-2.0, 12.0, -0.6), (2.0, 14.4, 0.05), p["black"], bevel=0.1, parent=pp)
    m.pipe("mc4_pos", [(7.0, 13.4, 2.4), (7.0, 15.4, 2.2), (4.0, 16.05, 2.2)], 0.25, p["black"])
    m.pipe("mc4_neg", [(9.0, 13.4, 2.4), (9.0, 15.4, 2.2), (12.0, 16.05, 2.2)], 0.25, p["black"])


# ------------------------------------------------------------------ upright inverters (face east, heatsink west)

def _inverter_body(m, body_mat, y0=2.2, y1=13.8, z1=14.6, x0=5.0, x1=11.0):
    p = m.p
    m.box("mount_plate", (x0 - 1.4, y0 + 1.0, 0), (x0 + 0.2, y1 - 1.0, z1 - 1.0), p["galv"], bevel=0.1)
    m.box("stand_foot", (x0 - 2.6, y0 + 0.4, 0), (x1 + 1.0, y1 - 0.4, 0.6), p["galv"], bevel=0.1)
    m.box("body", (x0, y0, 0.6), (x1, y1, z1), body_mat, bevel=0.5)
    for k in range(9):
        y = y0 + 0.8 + k * ((y1 - y0 - 1.6) / 8)
        m.box(f"fin{k}", (x0 - 1.2, y - 0.15, 1.4), (x0 + 0.1, y + 0.15, z1 - 1.4), p["alu"], bevel=0)
    return x1


def solar_inverter(m):
    p = m.p
    xf = _inverter_body(m, p["white"])
    m.box("display", (xf - 0.1, 5.0, 10.0), (xf + 0.15, 11.0, 12.6), p["dark_steel"], bevel=0.05)
    m.box("display_screen", (xf + 0.1, 5.4, 10.4), (xf + 0.25, 8.6, 12.2), p["screen"], bevel=0)
    for i, mt in enumerate(("lamp_green", "hazard", "lamp_red")):
        m.cyl(f"led{i}", (xf + 0.15, 9.4 + i * 0.6, 11.3), 0.2, 0.3, p[mt], axis="X", seg=10, bevel=0)
    m.box("dc_switch_plate", (xf - 0.1, 9.0, 3.0), (xf + 0.25, 12.0, 6.0), p["dark_steel"], bevel=0.05)
    m.cyl("dc_switch_hub", (xf + 0.5, 10.5, 4.5), 0.8, 0.8, p["red"], axis="X", seg=16)
    m.box("dc_switch_bar", (xf + 0.6, 9.1, 4.1), (xf + 1.2, 11.9, 4.9), p["red"], bevel=0.2)
    m.box("brand_strip", (xf - 0.05, 3.0, 13.0), (xf + 0.1, 13.0, 13.4), p["hazard"], bevel=0)
    m.box("ac_gland_box", (6.4, 1.6, 1.0), (9.6, 2.4, 3.6), p["white"], bevel=0.1)
    gland_cable(m, "ac_out", 8.0, 2.2, north=True)
    m.box("dc_gland_box", (6.4, 13.6, 1.0), (9.6, 14.4, 3.6), p["white"], bevel=0.1)
    gland_cable(m, "dc_in", 8.0, 2.2, north=False, r=0.5)
    m.box("fan_grille", (4.9, 6.0, 0.4), (11.1, 10.0, 0.7), p["dark_steel"], bevel=0)


def hybrid_inverter(m):
    p = m.p
    xf = _inverter_body(m, p["grey"], y0=1.8, y1=14.2, z1=15.2, x0=4.6, x1=11.6)
    m.box("glass_front", (xf - 0.1, 2.6, 6.0), (xf + 0.2, 13.4, 14.2), p["dark_steel"], bevel=0.1)
    m.box("screen", (xf + 0.15, 5.0, 10.0), (xf + 0.3, 11.0, 13.4), p["screen"], bevel=0)
    for i, (y, z, mt) in enumerate(((5.8, 8.4, "hazard"), (8.0, 8.4, "lamp_green"), (10.2, 8.4, "o2blue"))):
        m.box(f"flow_icon{i}", (xf + 0.15, y - 0.5, z - 0.5), (xf + 0.3, y + 0.5, z + 0.5), p[mt], bevel=0)
    m.box("flow_line", (xf + 0.15, 5.8, 8.35), (xf + 0.28, 10.2, 8.45), p["white"], bevel=0)
    m.box("port_panel", (xf - 0.1, 2.6, 1.0), (xf + 0.3, 13.4, 5.4), p["dark_steel"], bevel=0.1)
    for i, (y, mt) in enumerate(((4.0, "orange"), (5.6, "black"), (8.0, "red"), (9.6, "black"), (12.0, "grey"))):
        m.cyl(f"port{i}", (xf + 0.6, y, 3.2), 0.55, 0.8, p[mt], axis="X", seg=12, bevel=0.05)
    m.box("ac_gland_box", (6.2, 1.2, 1.0), (10.0, 2.2, 3.6), p["grey"], bevel=0.1)
    gland_cable(m, "ac_out", 8.0, 2.2, north=True)
    m.box("dc_gland_box", (6.2, 13.8, 1.0), (10.0, 14.8, 3.6), p["grey"], bevel=0.1)
    gland_cable(m, "dc_in", 7.0, 2.2, north=False, r=0.55)
    m.pipe("battery_in", [(9.0, 16.05, 2.2), (9.0, 14.6, 2.2)], 0.55, p["orange"], elbows=False)


def grid_tie_inverter(m):
    p = m.p
    m.box("plinth", (0.8, 1.0, 0), (15.2, 15.0, 0.8), p["dark_steel"], bevel=0.1)
    m.box("cabinet", (1.0, 1.2, 0.6), (15.0, 14.8, 15.4), p["tx_grey"], bevel=0.5)
    m.box("door_seam", (14.95, 7.9, 1.2), (15.05, 8.1, 14.8), p["dark_steel"], bevel=0)
    for side, x0, x1 in (("w", 0.85, 1.05), ("e", 14.95, 15.15)):
        for k in range(6):
            m.box(f"louvre_{side}{k}", (x0, 2.4, 2.0 + k * 0.9), (x1, 7.4, 2.4 + k * 0.9), p["black"], bevel=0)
    m.box("meter", (15.0, 9.0, 10.0), (15.3, 13.4, 13.2), p["dark_steel"], bevel=0.05)
    m.box("meter_screen", (15.25, 9.4, 10.4), (15.4, 13.0, 12.8), p["screen"], bevel=0)
    m.box("breaker_handle_plate", (15.0, 9.6, 5.0), (15.3, 12.8, 8.4), p["black"], bevel=0.05)
    m.box("breaker_handle", (15.2, 10.8, 6.0), (16.0, 11.6, 7.8), p["dark_steel"], bevel=0.1)
    for i, mt in enumerate(("lamp_green", "lamp_red")):
        m.cyl(f"lamp{i}", (15.2, 3.0 + i * 1.6, 13.0), 0.45, 0.5, p[mt], axis="X", seg=12, bevel=0)
    m.box("roof_hood", (0.6, 0.8, 15.2), (15.4, 15.2, 15.8), p["tx_grey"], bevel=0.2)
    m.box("roof_vent", (4.0, 4.0, 15.7), (12.0, 12.0, 16.0), p["dark_steel"], bevel=0.1)
    for i, x in enumerate((5.0, 8.0, 11.0)):
        m.cyl(f"ac_gland{i}", (x, 0.9, 3.0), 0.9, 0.8, p["black"], axis="Y", seg=6, bevel=0.05, smooth=False)
        m.pipe(f"ac_out{i}", [(x, -0.05, 3.0), (x, 1.4, 3.0)], 0.6, p["black"], elbows=False)
    for i, x in enumerate((6.0, 10.0)):
        m.cyl(f"dc_gland{i}", (x, 15.1, 3.0), 0.9, 0.8, p["black"], axis="Y", seg=6, bevel=0.05, smooth=False)
        m.pipe(f"dc_in{i}", [(x, 14.6, 3.0), (x, 16.05, 3.0)], 0.6, p["red" if i == 0 else "black"], elbows=False)
    m.box("danger_sign", (5.0, 1.05, 8.0), (11.0, 1.25, 11.0), p["hazard"], bevel=0)


# ------------------------------------------------------------------ 11 MPPT charge controller

def charge_controller(m):
    p = m.p
    m.box("standoff_plate", (2.0, 2.0, 0), (14.0, 14.0, 0.8), p["galv"], bevel=0.1)
    m.box("heatsink_base", (2.6, 2.0, 0.6), (13.4, 14.0, 2.4), p["alu"], bevel=0.2)
    for k in range(11):
        x = 2.8 + k * 1.0
        m.box(f"fin{k}", (x, 2.0, 2.2), (x + 0.35, 14.0, 4.6), p["alu"], bevel=0.02)
    m.box("body", (3.6, 3.0, 2.2), (12.4, 13.0, 6.6), p["blue"], bevel=0.5)
    m.box("face", (4.2, 3.6, 6.5), (11.8, 12.4, 7.0), p["dark_steel"], bevel=0.2)
    m.box("lcd", (5.0, 4.2, 6.95), (11.0, 7.8, 7.1), p["screen"], bevel=0)
    for i in range(4):
        m.cyl(f"button{i}", (5.4 + i * 1.75, 9.2, 7.05), 0.45, 0.3, p["grey"], seg=12, bevel=0)
    for i, mt in enumerate(("lamp_green", "hazard", "lamp_red")):
        m.cyl(f"led{i}", (6.0 + i * 2.0, 11.2, 7.05), 0.3, 0.25, p[mt], seg=10, bevel=0)
    for nm, y, sgn in (("n", 3.0, -1), ("s", 13.0, 1)):
        m.box(f"terminal_block_{nm}", (4.6, y - 0.9 if sgn < 0 else y - 0.1, 2.4),
              (11.4, y + 0.1 if sgn < 0 else y + 0.9, 4.2), p["black"], bevel=0.1)
        for i, x in enumerate((5.8, 8.0, 10.2)):
            m.cyl(f"term_{nm}{i}", (x, y + sgn * 0.4, 4.4), 0.35, 0.5, p["steel"], seg=10, bevel=0)
    for i, (x, mt) in enumerate(((6.4, "red"), (9.6, "black"))):
        m.pipe(f"pv_in{i}", [(x, 13.8, 3.2), (x, 16.05, 3.2)], 0.45, p[mt], elbows=False)
        m.pipe(f"batt_out{i}", [(x, -0.05, 3.2), (x, 2.2, 3.2)], 0.5, p[mt], elbows=False)


# ------------------------------------------------------------------ build + show

ITEMS = [
    ("lead_acid_battery", lead_acid_battery, (0, 0, 0), "Lead-acid battery"),
    ("lfp_battery", lfp_battery, (2.5, 0, 0), "LFP battery"),
    ("nickel_iron_battery", nickel_iron_battery, (5, 0, 0), "Nickel-iron battery"),
    ("bess_rack", bess_rack, (7.5, 0, 0), "BESS rack"),
    ("bess_controller", bess_controller, (10, 0, 0), "BESS controller"),
    ("ups", ups, (12.5, 0, 0), "UPS"),
    ("solar_panel", solar_panel, (0, 3, 0), "Solar panel"),
    ("solar_inverter", solar_inverter, (2.5, 3, 0), "Solar inverter"),
    ("hybrid_inverter", hybrid_inverter, (5, 3, 0), "Hybrid inverter"),
    ("grid_tie_inverter", grid_tie_inverter, (7.5, 3, 0), "Grid-tie inverter"),
    ("charge_controller", charge_controller, (10, 3, 0), "Charge controller"),
]

sc, root, ground = fresh_scene("KiloVolt batch 6 - storage")
built = []
for name, fn, origin, text in ITEMS:
    m = Model(name, origin, root)
    fn(m)
    m.label(text, 16)
    built.append((name, len(m.coll.objects)))
show(sc, ground, (13, 4))
print(built)
