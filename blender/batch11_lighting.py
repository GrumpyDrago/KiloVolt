# Batch 11: lighting (light fitting, fluorescent batten, emergency light, floodlight, street light), the light
# switch and photocell switch, and the drilling rig. Sent after kvlib.py.
#
# Fittings that mount on any face (light fitting, batten, emergency light) are drawn on the floor shining up; the
# blockstate turns them onto walls and ceilings. The floodlight faces north with its head on a tilt pivot (TILT
# degrees down); the street light reaches north from a pole on its south face. The parts that glow are named
# "glow_*" so the export can make an off model and one lit model per glow colour.
import math

from mathutils import Vector

TILT = 22.5  # floodlight head tilt for review (the game has 0, 22.5 and 45)


def glows():
    return {
        "warm": mat("glow_warm", (0.9, 0.8, 0.6), 0.0, 0.3, emit=(1.0, 0.78, 0.45), emit_strength=6.0, noise=0.0),
        "cool": mat("glow_cool", (0.9, 0.92, 0.95), 0.0, 0.3, emit=(0.92, 0.96, 1.0), emit_strength=6.0,
                    noise=0.0),
        "sodium": mat("glow_sodium", (0.9, 0.5, 0.15), 0.0, 0.3, emit=(1.0, 0.52, 0.12), emit_strength=6.0,
                      noise=0.0),
        "exit": mat("exit_green", (0.0, 0.35, 0.12), 0.0, 0.3, emit=(0.05, 0.9, 0.3), emit_strength=2.5,
                    noise=0.0),
    }


# ------------------------------------------------------------------ light fitting (well-glass bulkhead, E27)

def light_fitting(m, glow="warm"):
    p, g = m.p, glows()
    m.cyl("base_plate", (8, 8, 0.6), 4.7, 1.2, p["light_grey"], seg=32, bevel=0.3)
    for i in range(4):
        a = math.radians(45 + 90 * i)
        m.cyl(f"fixing_screw{i}", (8 + 3.9 * math.cos(a), 8 + 3.9 * math.sin(a), 1.25), 0.35, 0.3, p["steel"],
              seg=10, bevel=0)
    m.cyl("body", (8, 8, 1.9), 4.0, 1.6, p["light_grey"], seg=32, bevel=0.3)
    m.ring("gasket", (8, 8, 2.75), 3.85, 3.4, 0.3, p["rubber"], seg=32, bevel=0)
    m.cyl("lampholder", (8, 8, 3.0), 1.3, 1.4, p["ceramic"], seg=20)
    m.cyl("lamp_cap", (8, 8, 3.85), 0.85, 0.9, p["brass"], seg=16, bevel=0.1)
    m.sphere("glow_bulb", (8, 8, 5.4), 1.55, g[glow], scale=(1, 1, 1.15), seg=20)
    m.sphere("lens_glass", (8, 8, 2.6), 3.55, p["glass"], scale=(1, 1, 1.25), seg=28, half=True)
    # wire guard over the glass: two crossing hoops and a foot ring
    m.ring("guard_ring", (8, 8, 2.75), 4.1, 3.75, 0.5, p["dark_steel"], seg=32, bevel=0)
    for k, (dx, dy) in enumerate(((1, 0), (0, 1))):
        pts = []
        for i in range(25):
            a = math.pi * i / 24
            r = 3.95
            pts.append((8 + dx * r * math.cos(a), 8 + dy * r * math.cos(a), 2.6 + 4.95 * math.sin(a)))
        tube(m, f"guard_hoop{k}", pts, 0.22, p["dark_steel"], seg=10)
    m.sphere("guard_cap", (8, 8, 7.55), 0.55, p["dark_steel"], seg=12)


# ------------------------------------------------------------------ fluorescent batten (T8, magnetic ballast)

def fluorescent_batten(m, glow="cool"):
    p, g = m.p, glows()
    m.box("channel", (0.3, 5.0, 0.0), (15.7, 11.0, 2.2), p["white"], bevel=0.4)
    m.box("ballast_cover_seam", (3.0, 4.9, 1.0), (13.0, 5.1, 1.3), p["light_grey"], bevel=0)
    for x0, x1, nm in ((0.0, 1.3, "w"), (14.7, 16.0, "e")):
        m.box(f"end_cap_{nm}", (x0, 4.8, 0.0), (x1, 11.2, 3.8), p["white"], bevel=0.35)
    for x0, x1, nm in ((1.1, 2.1, "w"), (13.9, 14.9, "e")):
        m.box(f"lampholder_{nm}", (x0, 6.6, 2.0), (x1, 9.4, 4.6), p["plastic"], bevel=0.2)
    m.cyl("glow_tube", (8, 8, 3.4), 1.25, 11.6, g[glow], axis="X", seg=20)
    for x, nm in ((2.3, "w"), (13.7, "e")):
        m.cyl(f"tube_cap_{nm}", (x, 8, 3.4), 1.32, 0.8, p["alu"], axis="X", seg=20, bevel=0.1)
    m.box("starter", (12.2, 9.3, 2.0), (13.0, 10.3, 3.0), p["light_grey"], bevel=0.15)


# ------------------------------------------------------------------ emergency light (non-maintained bulkhead)

def emergency_light(m, glow="cool"):
    p, g = m.p, glows()
    m.box("base", (3.0, 5.0, 0.0), (13.0, 11.0, 2.6), p["plastic"], bevel=0.8)
    m.box("lens_diffuser", (3.6, 5.6, 2.3), (12.4, 10.4, 3.6), p["frosted"], bevel=0.6)
    m.box("glow_leds", (4.6, 7.4, 2.4), (11.4, 8.6, 2.9), g[glow], bevel=0.1)
    m.box("exit_sign", (6.2, 6.6, 3.5), (9.8, 9.4, 3.7), g["exit"], bevel=0.05)
    m.box("exit_door", (8.6, 7.1, 3.65), (9.4, 8.9, 3.75), p["white"], bevel=0)
    m.cyl("charge_led", (11.6, 4.95, 1.4), 0.32, 0.3, p["lamp_green"], axis="Y", seg=12, bevel=0)
    m.box("test_button", (3.8, 4.8, 1.0), (4.8, 5.2, 1.8), p["red"], bevel=0.1)


# ------------------------------------------------------------------ floodlight (die-cast head on a yoke)

def floodlight(m, glow="warm", tilt=TILT):
    p, g = m.p, glows()
    m.box("base_plate", (4.0, 4.0, 0.0), (12.0, 12.0, 1.0), p["grey"], bevel=0.3)
    for x in (4.8, 11.2):
        for y in (4.8, 11.2):
            m.cyl(f"anchor_{x}_{y}", (x, y, 1.1), 0.45, 0.4, p["steel"], seg=6, bevel=0, smooth=False)
    m.box("yoke_foot", (2.6, 7.0, 0.8), (13.4, 9.0, 1.8), p["dark_steel"], bevel=0.2)
    m.box("yoke_arm_w", (2.6, 7.0, 0.8), (3.6, 9.0, 9.2), p["dark_steel"], bevel=0.2)
    m.box("yoke_arm_e", (12.4, 7.0, 0.8), (13.4, 9.0, 9.2), p["dark_steel"], bevel=0.2)
    hp = pivot(m, "head_tilt", (8, 8, 7.5))
    hp.rotation_euler = (math.radians(tilt), 0, 0)
    m.box("head", (-4.6, -4.0, -4.0), (4.6, 3.0, 4.0), p["grey"], bevel=0.6, parent=hp)
    for i in range(5):
        x = -3.6 + 1.8 * i
        m.box(f"fin{i}", (x - 0.25, 2.8, -3.6), (x + 0.25, 4.4, 3.6), p["grey"], bevel=0.1, parent=hp)
    m.box("bezel", (-4.4, -4.25, -3.8), (4.4, -3.8, 3.8), p["dark_steel"], bevel=0.2, parent=hp)
    m.box("lens_glass", (-3.9, -4.4, -3.3), (3.9, -4.05, 3.3), p["glass"], bevel=0.05, parent=hp)
    m.box("reflector", (-3.8, -4.0, -3.2), (3.8, -1.0, 3.2), p["steel"], bevel=0.3, parent=hp)
    m.cyl("glow_r7s", (0, -2.6, 0), 0.45, 6.2, g[glow], axis="X", seg=12, parent=hp)
    for x in (-3.3, 3.3):
        m.cyl(f"lamp_end{x}", (x, -2.6, 0), 0.65, 0.7, p["ceramic"], axis="X", seg=12, parent=hp)
    for x in (-5.3, 5.3):
        m.cyl(f"pivot_knob{x}", (x, 0, 0), 1.0, 1.6, p["black"], axis="X", seg=16, parent=hp)
    m.box("gland_box", (-1.4, 4.2, -3.0), (1.4, 5.4, -0.6), p["grey"], bevel=0.2, parent=hp)


# ------------------------------------------------------------------ street light (cobra head on a bracket arm)

def street_light(m, glow="cool"):
    p, g = m.p, glows()
    m.box("pole_clamp", (5.5, 14.4, 8.6), (10.5, 16.0, 13.4), p["galv"], bevel=0.3)
    for z in (9.4, 12.6):
        m.box(f"clamp_band{z}", (5.2, 15.2, z - 0.4), (10.8, 16.0, z + 0.4), p["galv"], bevel=0.1)
    m.cyl("arm", (8, 12.2, 11.0), 0.9, 6.0, p["galv"], axis="Y", seg=16)
    m.cyl("arm_spigot", (8, 10.2, 11.0), 1.15, 1.6, p["galv"], axis="Y", seg=16)
    m.sphere("head_shell", (8, 5.4, 10.8), 4.0, p["alu"], scale=(0.95, 1.3, 0.7), seg=28, half=True)
    m.box("head_rim", (4.4, 0.6, 10.2), (11.6, 10.2, 11.0), p["alu"], bevel=0.5)
    m.box("lens_bowl", (5.0, 1.4, 9.6), (11.0, 9.4, 10.4), p["frosted"], bevel=0.5)
    m.box("glow_module", (5.6, 2.2, 9.9), (10.4, 8.6, 10.3), g[glow], bevel=0.1)
    m.cyl("photocell_base", (8, 8.0, 13.5), 1.2, 1.0, p["grey"], seg=16)
    m.sphere("photocell_dome", (8, 8.0, 13.95), 1.0, p["frosted"], scale=(1, 1, 0.8), seg=16, half=True)
    m.box("hinge_latch", (7.2, 0.4, 10.4), (8.8, 0.9, 11.0), p["dark_steel"], bevel=0.1)


# ------------------------------------------------------------------ light switch (surface box, rocker on top)

def light_switch(m):
    p = m.p
    m.box("back_box", (3.0, 3.0, 0.0), (13.0, 13.0, 9.0), p["plastic"], bevel=0.8)
    m.box("face_plate", (2.6, 2.6, 8.8), (13.4, 13.4, 9.8), p["plastic"], bevel=0.5)
    for y in (3.6, 12.4):
        m.cyl(f"cover_screw{y}", (8, y, 9.85), 0.4, 0.2, p["steel"], seg=10, bevel=0)
    m.box("rocker_frame", (5.4, 4.6, 9.6), (10.6, 11.4, 10.3), p["light_grey"], bevel=0.2)
    hp = pivot(m, "rocker_wobble", (8, 8, 10.0))
    m.box("rocker", (-2.0, -3.0, 0.0), (2.0, 3.0, 1.0), p["white"], bevel=0.35, parent=hp)
    m.box("rocker_on_mark", (-0.8, -2.6, 0.9), (0.8, -1.8, 1.05), p["red"], bevel=0, parent=hp)
    # frame 1 = on (front end pressed down), frame 61 = off
    wobble(hp, "X", 9, 120, offset=0.0, phase=-math.pi / 2)
    for nm, y in (("n", 2.6), ("s", 13.4)):
        m.cyl(f"gland_{nm}", (8, y, 4.0), 1.2, 1.2, p["black"], axis="Y", seg=6, bevel=0.05, smooth=False)


# ------------------------------------------------------------------ photocell switch

def photocell_switch(m, night=False):
    p = m.p
    m.box("enclosure", (3.0, 3.0, 0.0), (13.0, 13.0, 8.0), p["light_grey"], bevel=0.6)
    m.box("lid", (2.8, 2.8, 7.8), (13.2, 13.2, 8.8), p["light_grey"], bevel=0.4)
    m.cyl("cell_socket", (8, 8, 9.4), 2.7, 1.4, p["grey"], seg=24)
    m.cyl("cell_body", (8, 8, 10.5), 2.4, 1.2, p["black"], seg=24)
    m.sphere("cell_window", (8, 8, 11.0), 2.1, p["frosted"], scale=(1, 1, 0.7), seg=20, half=True)
    m.box("cell_sensor", (7.2, 7.2, 11.0), (8.8, 8.8, 11.6), p["pcb"], bevel=0.1)
    m.cyl("status_led", (10.6, 2.75, 6.0), 0.38, 0.4, p["lamp_green"] if night else p["led_off"], axis="Y",
          seg=12, bevel=0)
    for nm, y in (("n", 2.6), ("s", 13.4)):
        m.cyl(f"gland_{nm}", (8, y, 4.0), 1.2, 1.2, p["black"], axis="Y", seg=6, bevel=0.05, smooth=False)


# ------------------------------------------------------------------ drilling rig

def drilling_rig(m):
    p = m.p
    # skids and a deck plate round the rotary table opening
    for x0, x1, nm in ((1.5, 3.5, "w"), (12.5, 14.5, "e")):
        m.box(f"skid_{nm}", (x0, 0.0, 0.0), (x1, 16.0, 2.2), p["dark_steel"], bevel=0.2)
    for nm, a, b in (("deck_n", (0.5, 0.5, 2.0), (15.5, 5.6, 3.0)), ("deck_s", (0.5, 10.4, 2.0), (15.5, 15.5, 3.0)),
                     ("deck_w", (0.5, 5.4, 2.0), (5.6, 10.6, 3.0)), ("deck_e", (10.4, 5.4, 2.0), (15.5, 10.6, 3.0))):
        m.box(nm, a, b, p["yellow"], bevel=0.25)
    for i in range(8):
        x = 1.0 + i * 1.9
        m.box(f"edge_stripe{i}", (x, 0.35, 2.3), (x + 0.9, 0.55, 2.8), p["black"], bevel=0)
    m.ring("rotary_table", (8, 8, 3.3), 2.6, 1.15, 0.8, p["dark_steel"], seg=32)
    # kelly bushing and the drill pipe: they turn while drilling
    kp = pivot(m, "kelly_spin", (8, 8, 3.0))
    m.box("kelly_bushing", (-1.7, -1.7, 0.6), (1.7, 1.7, 1.8), p["steel"], bevel=0.25, parent=kp)
    m.cyl("drill_pipe", (0, 0, 4.5), 0.75, 9.0, p["steel"], seg=12, parent=kp)
    m.cyl("pipe_below", (0, 0, -1.5), 0.75, 3.0, p["steel"], seg=12, parent=kp)
    spin(kp, "Z", 14)
    # A-frame mast at the back, crown block cantilevered over the hole, top drive on the pipe
    legs = (((2.4, 12.8, 2.8), (6.9, 12.0, 15.4)), ((13.6, 12.8, 2.8), (9.1, 12.0, 15.4)))
    for i, (a, b) in enumerate(legs):
        bar(m, f"mast_leg{i}", a, b, 1.2, 1.2, p["hazard"])
    for k, z in enumerate((6.5, 10.5)):
        t = (z - 2.8) / (15.4 - 2.8)
        xa = 2.4 + (6.9 - 2.4) * t
        xb = 13.6 + (9.1 - 13.6) * t
        bar(m, f"mast_brace{k}", (xa, 12.5, z), (xb, 12.5, z), 0.7, 0.7, p["hazard"])
        bar(m, f"mast_diag{k}", (xa, 12.5, z), (xb, 12.5, z + 3.5 if k == 0 else z - 3.5), 0.5, 0.5, p["hazard"])
    m.box("crown_block", (6.0, 7.0, 14.8), (10.0, 13.2, 16.0), p["yellow"], bevel=0.3)
    m.cyl("crown_sheave", (8, 8.4, 14.6), 1.3, 0.8, p["dark_steel"], axis="X", seg=20)
    m.box("top_drive", (6.5, 6.5, 11.4), (9.5, 9.5, 13.8), p["red"], bevel=0.35)
    m.cyl("swivel_link", (8, 8, 14.2), 0.35, 1.4, p["steel"], seg=8)
    # drawworks motor and gearbox behind the hole
    m.cyl("motor", (8, 14.0, 5.0), 1.8, 6.2, p["blue"], axis="X", seg=24)
    for i in range(6):
        x = 5.5 + i * 1.0
        m.ring(f"motor_fin{i}", (x, 14.0, 5.0), 2.0, 1.7, 0.3, p["blue"], axis="X", seg=24, bevel=0)
    m.box("motor_terminal_box", (7.0, 13.2, 6.6), (9.0, 14.8, 7.6), p["blue"], bevel=0.2)
    m.box("gearbox", (11.0, 12.4, 3.0), (13.8, 15.6, 6.8), p["grey"], bevel=0.3)
    for x, nm in ((4.6, "w"), (11.4, "e")):
        m.box(f"motor_foot_{nm}", (x - 0.8, 12.6, 3.0), (x + 0.8, 15.4, 3.6), p["dark_steel"], bevel=0.1)
    # control cabinet at the front, power terminal box on the right
    m.box("cabinet", (1.2, 0.8, 3.0), (6.0, 3.6, 10.2), p["grey"], bevel=0.3)
    m.box("cabinet_screen", (1.9, 0.62, 7.2), (5.3, 0.85, 9.2), p["screen"], bevel=0.05)
    m.cyl("estop", (4.6, 0.55, 5.0), 0.7, 0.6, p["red"], axis="Y", seg=16)
    m.cyl("estop_collar", (4.6, 0.75, 5.0), 0.95, 0.3, p["hazard"], axis="Y", seg=16, bevel=0)
    for i, c in enumerate((p["lamp_green"], p["lamp_red"])):
        m.cyl(f"pilot_lamp{i}", (2.2 + i * 1.0, 0.7, 5.0), 0.3, 0.3, c, axis="Y", seg=10, bevel=0)
    m.box("terminal_box", (12.2, 1.0, 3.0), (15.0, 4.0, 6.6), p["grey"], bevel=0.3)
    # handrail on the open side
    for y in (1.0, 8.0):
        bar(m, f"rail_post{y}", (15.0, y, 3.0), (15.0, y, 9.0), 0.45, 0.45, p["hazard"])
    bar(m, "rail_top", (15.0, 1.0, 9.0), (15.0, 8.0, 9.0), 0.45, 0.45, p["hazard"])
    bar(m, "rail_mid", (15.0, 1.0, 6.0), (15.0, 8.0, 6.0), 0.35, 0.35, p["hazard"])


# ------------------------------------------------------------------ build + show

ITEMS = [
    ("light_fitting", light_fitting, (0, 0, 0), "Light fitting"),
    ("fluorescent_batten", fluorescent_batten, (2, 0, 0), "Batten"),
    ("emergency_light", emergency_light, (4, 0, 0), "Emergency light"),
    ("floodlight", floodlight, (6, 0, 0), "Floodlight"),
    ("street_light", street_light, (8, 0, 0), "Street light (LED)"),
    ("street_light_sodium", lambda m: street_light(m, "sodium"), (10, 0, 0), "Street light (sodium)"),
    ("light_switch", light_switch, (0, 2.5, 0), "Light switch"),
    ("photocell_switch", lambda m: photocell_switch(m, True), (2, 2.5, 0), "Photocell (night)"),
    ("drilling_rig", drilling_rig, (5, 2.5, 0), "Drilling rig"),
]

sc, root, ground = fresh_scene("KiloVolt batch 11 - lighting")
built = []
for name, fn, origin, text in ITEMS:
    m = Model(name, origin, root)
    fn(m)
    m.label(text, 16)
    built.append((name, len(m.coll.objects)))
show(sc, ground, (12, 4))
print(built)
