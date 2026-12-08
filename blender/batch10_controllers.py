# Batch 10: power-station controllers (unformed) and the formed pumped-storage unit. Sent after kvlib.py.
# A controller is built into its station's wall, so its body matches that station's casing (batch 8) on the sides
# and top, with a control panel on the front (-Y, the side facing the player). While unformed an amber
# "not ready" lamp is lit; once formed the whole machine is drawn instead (batch 1 / 3 and pumped storage below).
import math

from mathutils import Vector

SIDES = ("n", "e", "s", "w")
BACK = ("e", "s", "w")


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


AMBER = mat("lamp_amber", (0.3, 0.15, 0.0), 0.0, 0.2, emit=(1.0, 0.55, 0.05), emit_strength=4.0, noise=0.0)


# ------------------------------------------------------------------ casing bodies (sides + top)

def compressor_body(m):
    p = m.p
    m.box("shell", (0, 0, 0), (16, 16, 16), p["light_grey"], bevel=0.3)
    for s in BACK:
        fbox(m, f"split_flange_{s}", s, 0.0, 16.0, 7.4, 8.6, -0.1, 0.5, p["light_grey"])
        for k in range(7):
            fcyl(m, f"bolt_{s}{k}", s, 1.4 + k * 2.2, 8.0, 0.15, 0.3, 0.45, p["dark_steel"], seg=6, bevel=0,
                 smooth=False)
    for s in SIDES:
        fbox(m, f"stripe_{s}", s, 0.0, 16.0, 1.0, 1.6, -0.05, 0.06, p["blue"], bevel=0)


def boiler_body(m):
    p = m.p
    m.box("shell", (0, 0, 0), (16, 16, 16), p["alu"], bevel=0.3)
    for s in BACK:
        for k in range(10):
            m.cyl(f"corrugation_{s}{k}", _fp(s, 0.8 + k * 1.6, 8.0, 0.0), 0.55, 15.9, p["alu"], axis="Z", seg=12,
                  bevel=0)
        fbox(m, f"seam_{s}", s, 0.0, 16.0, 7.8, 8.2, 0.3, 0.6, p["steel"], bevel=0.05)
    m.box("top_plate", (0.2, 0.2, 15.8), (15.8, 15.8, 16.2), p["alu"], bevel=0.1)


def concrete_body(m):
    p = m.p
    m.box("shell", (0, 0, 0), (16, 16, 16), p["concrete"], bevel=0.15)
    for s in BACK:
        for i in range(2):
            for j in range(2):
                fcyl(m, f"tie_hole_{s}{i}{j}", s, 4.0 + i * 8.0, 4.0 + j * 8.0, 0.0, 0.45, 0.2, p["dark_steel"],
                     seg=12, bevel=0)
        fbox(m, f"form_line_{s}", s, 0.0, 16.0, 7.95, 8.05, -0.03, 0.03, p["grey"], bevel=0)


def refractory_body(m):
    p = m.p
    mortar = mat("refractory_mortar", (0.48, 0.44, 0.40), 0.0, 0.95, noise=0.2)
    m.box("core", (0.15, 0.15, 0.15), (15.85, 15.85, 15.85), mortar, bevel=0)
    for s in SIDES:
        for row in range(8):
            off = 0 if row % 2 == 0 else 2.0
            u = -off
            k = 0
            while u < 16:
                u0, u1 = max(u, 0.0), min(u + 4.0, 16.0)
                if not (s == "n" and 1.0 < row < 7.5 and u1 > 2.0 and u0 < 14.0):  # front: room for the panel
                    fbox(m, f"brick_{s}{row}_{k}", s, u0 + 0.08, u1 - 0.08, row * 2.0 + 0.08, row * 2.0 + 1.92,
                         -0.15, 0.0, p["refractory"], bevel=0.12)
                u += 4.0
                k += 1
    for row in range(4):
        for col in range(2):
            m.box(f"top_brick{row}{col}", (col * 8.0 + 0.08, row * 4.0 + 0.08, 15.85),
                  (col * 8.0 + 7.92, row * 4.0 + 3.92, 16.0), p["refractory"], bevel=0.12)


# ------------------------------------------------------------------ shared panel parts (front = n)

def cabinet_door(m, u0, u1, v0, v1, colour):
    """Hinged steel door on the front, with a gasket line, hinges, handle and nameplate."""
    p = m.p
    fbox(m, "door_gasket", "n", u0 - 0.3, u1 + 0.3, v0 - 0.3, v1 + 0.3, -0.05, 0.25, p["rubber"], bevel=0.05)
    fbox(m, "door", "n", u0, u1, v0, v1, 0.2, 0.7, colour, bevel=0.2)
    for v in (v0 + 1.5, v1 - 1.5):
        fbox(m, f"hinge_{v}", "n", u0 - 0.5, u0 + 0.3, v - 0.8, v + 0.8, 0.2, 0.9, p["dark_steel"], bevel=0.05)
    fbox(m, "handle_base", "n", u1 - 1.4, u1 - 0.6, 6.0, 8.6, 0.65, 0.9, p["dark_steel"], bevel=0.05)
    fbox(m, "handle", "n", u1 - 1.25, u1 - 0.75, 6.3, 8.3, 0.85, 1.6, p["black"], bevel=0.1)


def lamp(m, name, u, v, material, d=0.65):
    fcyl(m, name + "_bezel", "n", u, v, d, 0.65, 0.3, m.p["dark_steel"], seg=16, bevel=0)
    fcyl(m, name, "n", u, v, d + 0.25, 0.45, 0.3, material, seg=16, bevel=0.05)


def button(m, name, u, v, material, d=0.65):
    fcyl(m, name + "_collar", "n", u, v, d, 0.6, 0.3, m.p["dark_steel"], seg=16, bevel=0)
    fcyl(m, name, "n", u, v, d + 0.3, 0.42, 0.5, material, seg=16, bevel=0.1)


def estop(m, u, v, d=0.65):
    p = m.p
    fbox(m, "estop_plate", "n", u - 1.3, u + 1.3, v - 1.3, v + 1.3, d - 0.05, d + 0.1, p["hazard"], bevel=0.05)
    fcyl(m, "estop_collar", "n", u, v, d + 0.2, 0.55, 0.5, p["dark_steel"], seg=16, bevel=0)
    fcyl(m, "estop", "n", u, v, d + 0.65, 1.0, 0.5, p["red"], seg=24, bevel=0.2)


def dial(m, name, u, v, r, needle_deg, d=0.65, face=None):
    """Round gauge: bezel, white face, tick marks and a needle."""
    p = m.p
    fcyl(m, name + "_bezel", "n", u, v, d, r + 0.3, 0.5, p["steel"], seg=24, bevel=0.1)
    fcyl(m, name + "_face", "n", u, v, d + 0.2, r, 0.2, face or p["white"], seg=24, bevel=0)
    for k in range(7):
        a = math.radians(-135 + k * 45)
        tu, tv = u + (r - 0.35) * math.sin(a), v + (r - 0.35) * math.cos(a)
        fbox(m, f"{name}_tick{k}", "n", tu - 0.06, tu + 0.06, tv - 0.06, tv + 0.06, d + 0.3, d + 0.36, p["black"],
             bevel=0)
    nd = m.mesh_obj(name + "_needle", _box_mesh(-0.07, -0.02, 0.0, 0.07, 0.02, r * 0.85), p["red"],
                    _fp("n", u, v, d + 0.36) * P)
    nd.rotation_euler = (0, math.radians(-needle_deg), 0)
    fcyl(m, name + "_hub", "n", u, v, d + 0.35, 0.18, 0.15, p["black"], seg=10, bevel=0)


def screen(m, u0, u1, v0, v1, d=0.65):
    p = m.p
    fbox(m, "hmi_bezel", "n", u0 - 0.4, u1 + 0.4, v0 - 0.4, v1 + 0.4, d - 0.05, d + 0.25, p["black"], bevel=0.1)
    fbox(m, "hmi", "n", u0, u1, v0, v1, d + 0.2, d + 0.3, p["screen"], bevel=0)


def nameplate(m, u0, u1, v0, v1, d=0.65):
    fbox(m, "nameplate", "n", u0, u1, v0, v1, d - 0.05, d + 0.08, m.p["white"], bevel=0)
    for k in range(3):
        v = v0 + (v1 - v0) * (k + 1) / 4
        fbox(m, f"nameplate_text{k}", "n", u0 + 0.4, u1 - 0.4 - k * 0.8, v - 0.06, v + 0.06, d + 0.07, d + 0.1,
             m.p["black"], bevel=0)


def status_lamps(m, u, v):
    """Ready (off), running (off), not-ready (amber, lit while unformed)."""
    lamp(m, "lamp_ready", u, v, m.p["led_off"])
    lamp(m, "lamp_run", u + 1.6, v, m.p["led_off"])
    lamp(m, "lamp_not_ready", u + 3.2, v, AMBER)


# ------------------------------------------------------------------ 1 gas turbine controller

def gas_turbine_controller(m):
    p = m.p
    compressor_body(m)
    cabinet_door(m, 1.5, 14.5, 2.5, 15.0, p["light_grey"])
    screen(m, 3.0, 10.0, 9.5, 13.5)
    dial(m, "synchroscope", 12.2, 11.5, 1.5, 30, face=p["black"])
    status_lamps(m, 3.0, 7.6)
    button(m, "start", 3.0, 5.4, p["lamp_green"])
    button(m, "stop", 4.8, 5.4, p["red"])
    estop(m, 12.0, 5.2)
    nameplate(m, 3.0, 9.5, 3.3, 4.5)
    for k in range(4):  # cabinet ventilation louvres below the door
        fbox(m, f"louvre{k}", "n", 3.0, 13.0, 0.8 + k * 0.4, 1.0 + k * 0.4, -0.05, 0.2, p["dark_steel"], bevel=0)


# ------------------------------------------------------------------ 2 steam plant controller (boiler desk)

def steam_plant_controller(m):
    p = m.p
    boiler_body(m)
    cabinet_door(m, 1.5, 14.5, 1.5, 15.0, p["grey"])
    dial(m, "pressure_gauge", 4.5, 11.8, 2.0, 70)
    dial(m, "temp_gauge", 9.6, 11.8, 1.5, -20)
    # water-level sight glass with gauge cocks
    fbox(m, "gauge_glass_frame", "n", 12.4, 13.8, 5.0, 13.6, 0.65, 1.0, p["brass"], bevel=0.05)
    fbox(m, "gauge_glass", "n", 12.7, 13.5, 5.4, 13.2, 0.95, 1.25, p["glass"], bevel=0)
    fbox(m, "gauge_water", "n", 12.8, 13.4, 5.5, 9.6, 0.97, 1.2, p["water"], bevel=0)
    for v in (5.0, 13.6):
        fcyl(m, f"gauge_cock_{v}", "n", 13.1, v, 0.9, 0.45, 0.8, p["brass"], seg=12, bevel=0.05)
    screen(m, 3.0, 9.0, 6.0, 8.8)
    status_lamps(m, 3.0, 4.4)
    button(m, "burner_on", 8.5, 4.4, p["lamp_green"])
    button(m, "burner_off", 10.1, 4.4, p["red"])
    nameplate(m, 3.0, 9.5, 2.2, 3.3)
    estop(m, 12.6, 3.0)


# ------------------------------------------------------------------ 3 hydro plant controller (governor panel)

def gate_bar(m, name, u, v0, v1, fill, colour):
    """Vertical bar indicator (gate opening / reservoir level)."""
    p = m.p
    fbox(m, name + "_frame", "n", u - 0.6, u + 0.6, v0 - 0.3, v1 + 0.3, 0.6, 0.85, p["black"], bevel=0.05)
    fbox(m, name + "_fill", "n", u - 0.4, u + 0.4, v0, v0 + (v1 - v0) * fill, 0.8, 0.95, colour, bevel=0)
    for k in range(5):
        v = v0 + (v1 - v0) * k / 4
        fbox(m, f"{name}_mark{k}", "n", u + 0.7, u + 1.1, v - 0.05, v + 0.05, 0.6, 0.75, p["white"], bevel=0)


def hydro_plant_controller(m):
    p = m.p
    concrete_body(m)
    fbox(m, "panel_frame", "n", 1.0, 15.0, 1.0, 15.0, -0.1, 0.25, p["galv"], bevel=0.1)
    cabinet_door(m, 1.6, 14.4, 1.6, 14.4, p["light_grey"])
    screen(m, 3.0, 9.5, 9.5, 13.0)
    dial(m, "speed_gauge", 12.0, 11.2, 1.7, 0)
    gate_bar(m, "gate_opening", 4.0, 3.5, 7.8, 0.0, p["lamp_green"])
    status_lamps(m, 6.4, 7.4)
    button(m, "start", 6.4, 5.2, p["lamp_green"])
    button(m, "stop", 8.0, 5.2, p["red"])
    nameplate(m, 6.0, 10.5, 2.6, 3.8)
    estop(m, 12.2, 4.6)


# ------------------------------------------------------------------ 4 pumped storage controller (mode selector)

def pumped_storage_controller(m):
    p = m.p
    concrete_body(m)
    fbox(m, "panel_frame", "n", 1.0, 15.0, 1.0, 15.0, -0.1, 0.25, p["galv"], bevel=0.1)
    cabinet_door(m, 1.6, 14.4, 1.6, 14.4, p["blue"])
    screen(m, 3.0, 9.5, 9.5, 13.0)
    gate_bar(m, "reservoir_level", 11.6, 8.8, 13.2, 0.0, p["water"])
    # GEN / OFF / PUMP rotary selector
    fcyl(m, "selector_plate", "n", 4.6, 6.0, 0.65, 1.8, 0.15, p["white"], seg=24, bevel=0)
    for k, a in enumerate((-45, 0, 45)):
        tu, tv = 4.6 + 1.45 * math.sin(math.radians(a)), 6.0 + 1.45 * math.cos(math.radians(a))
        fbox(m, f"selector_mark{k}", "n", tu - 0.12, tu + 0.12, tv - 0.12, tv + 0.12, 0.75, 0.82,
             (p["lamp_green"], p["black"], p["blue"])[k], bevel=0)
    fcyl(m, "selector_knob", "n", 4.6, 6.0, 0.85, 0.9, 0.6, p["black"], seg=20, bevel=0.1)
    fbox(m, "selector_pointer", "n", 4.45, 4.75, 6.0, 7.0, 1.1, 1.3, p["white"], bevel=0)
    status_lamps(m, 7.6, 7.2)
    lamp(m, "lamp_pumping", 7.6, 5.4, p["led_off"])
    lamp(m, "lamp_generating", 9.2, 5.4, p["led_off"])
    nameplate(m, 3.0, 8.5, 2.6, 3.8)
    estop(m, 12.2, 4.6)


# ------------------------------------------------------------------ 5 large arc furnace controller

def large_arc_furnace_controller(m):
    p = m.p
    refractory_body(m)
    fbox(m, "heat_shield", "n", 1.6, 14.4, 2.0, 15.0, -0.15, 0.3, p["steel"], bevel=0.2)
    cabinet_door(m, 2.2, 13.8, 2.6, 14.4, p["dark_steel"])
    screen(m, 3.4, 9.0, 10.0, 13.4)
    for k, fill in enumerate((0.7, 0.55, 0.65)):  # three electrode position bars
        gate_bar(m, f"electrode{k}", 10.0 + k * 1.3, 9.6, 13.4, fill, p["arc"])
    status_lamps(m, 3.6, 8.2)
    button(m, "power_on", 3.6, 6.2, p["lamp_green"])
    button(m, "tap", 5.4, 6.2, p["orange"])
    # electrode raise/lower joystick
    fcyl(m, "joystick_base", "n", 9.0, 5.6, 0.65, 1.1, 0.5, p["black"], seg=20, bevel=0.1)
    fcyl(m, "joystick_boot", "n", 9.0, 5.6, 1.1, 0.7, 0.6, p["rubber"], r2=0.35, seg=16, bevel=0)
    m.cyl("joystick", _fp("n", 9.0, 5.6, 2.1), 0.15, 1.8, p["steel"], axis="Y", seg=8, bevel=0)
    m.sphere("joystick_knob", _fp("n", 9.0, 5.6, 3.0), 0.45, p["red"], seg=12)
    nameplate(m, 3.4, 7.6, 3.4, 4.6)
    estop(m, 12.0, 5.0)


# ------------------------------------------------------------------ 6 pumped storage (formed, 3 x 3 x 3)

def pumped_storage(m):
    """Vertical-shaft reversible pump-turbine under a motor-generator. Pattern (bottom first, front row first):
    HHH/HHH/HHH, HCH/HHH/HGH, HHH/HIH/HHH: controller front middle, terminal back middle, intake top centre."""
    p = m.p
    cx, cy = 24.0, 24.0
    m.box("floor", (0, 0, 0), (48, 48, 4), p["concrete"], bevel=0.3)
    m.box("pit_rim", (10, 10, 3.9), (38, 38, 4.4), p["galv"], bevel=0.1)
    # spiral casing (horizontal, around the vertical runner), inlet from +x
    zc = 11.0
    steps = 22
    prev = None
    for k in range(steps + 1):
        f = k / steps
        th = math.radians(330 * f)
        R = 14 - 4 * f
        r = 5.5 * (1 - f) + 1.6
        pt = Vector((cx + R * math.cos(th), cy - R * math.sin(th), zc))
        if prev is not None:
            m.pipe(f"spiral{k}", [prev[0], pt], (prev[1] + r) / 2, p["blue"], seg=24, elbows=False)
            m.sphere(f"spiral_j{k}", pt, r, p["blue"], seg=20)
        prev = (pt, r)
    m.cyl("stay_ring", (cx, cy, zc), 8.5, 5.0, p["blue"], seg=48)
    m.cyl("spiral_plinth", (cx, cy, 6.0), 9.0, 4.2, p["concrete"], seg=48)  # stands the casing on the floor
    m.ring("gate_ring", (cx, cy, zc + 3.0), 8.0, 4.2, 1.0, p["dark_steel"], seg=48)
    for i in range(16):
        a = 2 * math.pi * i / 16
        m.cyl(f"gate_pin{i}", (cx + 6.6 * math.cos(a), cy + 6.6 * math.sin(a), zc + 3.8), 0.35, 0.8, p["steel"],
              seg=8, bevel=0)
    m.cyl("servo_a", (cx - 9, cy + 9, zc + 3.4), 1.2, 7, p["yellow"], axis="Y", seg=16)
    m.cyl("servo_b", (cx + 9, cy - 9, zc + 3.4), 1.2, 7, p["yellow"], axis="Y", seg=16)
    m.cyl("head_cover", (cx, cy, zc + 4.5), 6.0, 1.6, p["dark_steel"], seg=40)
    # penstock: from the top intake, out past the generator, down the right side to the spiral inlet via the
    # spherical main inlet valve
    m.pipe("penstock", [(cx, cy, 48), (cx, cy, 45), (43, cy, 45), (43, cy, 22), (43, 10, 22), (43, 10, zc),
                        (38, 10, zc)], 3.6, p["blue"], seg=28)
    m.flange("penstock_flange", (cx, cy, 46.5), 4.6, "Z", p["blue"], bolts=12, thick=0.8)
    m.sphere("inlet_valve", (43, 10, 16.5), 5.0, p["red"], seg=32)
    m.cyl("valve_trunnion", (43, 10, 16.5), 1.6, 12.0, p["red"], axis="Y", seg=16)
    m.cyl("valve_actuator", (43, 17.2, 16.5), 2.0, 3.0, p["yellow"], axis="Y", seg=20)
    m.box("valve_support", (39, 6, 4), (47, 14, 11.5), p["concrete"], bevel=0.3)
    # shaft between turbine and motor-generator (spins), guide bearing housing
    sp = pivot(m, "shaft_spin", (cx, cy, 22.0))
    m.cyl("shaft", (0, 0, 0), 1.8, 10.5, p["steel"], parent=sp)
    m.cyl("coupling", (0, 0, 2.5), 3.6, 1.6, p["steel"], parent=sp)
    for i in range(10):
        a = 2 * math.pi * i / 10
        m.cyl(f"cbolt{i}", (2.8 * math.cos(a), 2.8 * math.sin(a), 2.5), 0.3, 2.0, p["dark_steel"], seg=6, bevel=0,
              smooth=False, parent=sp)
    spin(sp, "Z", 8)
    m.cyl("guide_bearing", (cx, cy, 17.2), 4.2, 2.0, p["cast_iron"], seg=32)
    # motor-generator: stator frame on a concrete barrel, umbrella top bracket, exciter
    m.cyl("barrel", (cx, cy, 25.0), 15.0, 4.0, p["concrete"], seg=64)
    m.cyl("generator", (cx, cy, 33.5), 13.0, 13.0, p["green"], seg=64)
    for i in range(5):
        m.ring(f"gen_rib{i}", (cx, cy, 28.0 + i * 2.75), 13.4, 12.8, 0.6, p["green"], seg=64, bevel=0)
    for i in range(6):
        a = 2 * math.pi * i / 6 + 0.3
        ob = m.mesh_obj(f"bracket_arm{i}", _box_mesh(-0.8, 4.0, 0.0, 0.8, 12.6, 1.4), p["green"],
                        Vector((cx, cy, 40.0)) * P)  # from the top bracket out onto the stator rim
        ob.rotation_euler = (0, 0, a)
    m.cyl("top_bracket", (cx, cy, 41.0), 5.0, 2.4, p["green"], seg=40)
    m.cyl("exciter", (cx, cy, 43.0), 3.2, 2.4, p["dark_steel"], seg=32)
    for i in range(4):
        a = 2 * math.pi * i / 4 + math.pi / 4
        ob = m.mesh_obj(f"air_cooler{i}", _box_mesh(12.6, -2.5, 29.0, 15.2, 2.5, 38.0), p["grey"],
                        Vector((cx, cy, 0.0)) * P)
        ob.rotation_euler = (0, 0, a)
    # static frequency converter cabinets (start the machine as a pump), left side
    for i in range(3):
        y0 = 4.0 + i * 6.0
        m.box(f"sfc{i}", (1.0, y0, 4.0), (6.0, y0 + 5.6, 15.5), p["light_grey"], bevel=0.3)
        m.box(f"sfc_vent{i}", (5.95, y0 + 1.0, 12.5), (6.15, y0 + 4.6, 14.5), p["dark_steel"], bevel=0)
        m.cyl(f"sfc_lamp{i}", (6.1, y0 + 2.8, 11.0), 0.4, 0.3, p["lamp_green"], axis="X", seg=12, bevel=0)
    m.pipe("sfc_cable_tray", [(3.5, 21, 15.5), (3.5, 21, 18.0), (11.0, 21, 18.0), (11.0, 24.0, 25.0)], 0.9,
           p["galv"], seg=10)
    # control cabinet in front (the controller's place), isolated-phase busbars to the terminal at the back
    m.box("control_cabinet", (17, 0.6, 4), (31, 6.0, 31), p["blue"], bevel=0.4)
    m.box("cc_screen", (19, 0.4, 24), (29, 0.65, 29), p["screen"], bevel=0)
    m.cyl("cc_lamp_pump", (20, 0.45, 21.5), 0.5, 0.4, p["led_off"], axis="Y", seg=12, bevel=0)
    m.cyl("cc_lamp_gen", (22, 0.45, 21.5), 0.5, 0.4, p["lamp_green"], axis="Y", seg=12, bevel=0)
    m.cyl("cc_estop", (28, 0.35, 20.5), 0.9, 0.8, p["red"], axis="Y", seg=20)
    m.box("cc_link", (22.5, 5.9, 14), (25.5, 10.5, 17), p["galv"], bevel=0.1)  # cable duct to the barrel
    for i, x in enumerate((20.0, 24.0, 28.0)):
        m.pipe(f"ipb{i}", [(x, 36.5, 31.0), (x, 46.0, 31.0), (x, 46.0, 24.0)], 1.1, p["light_grey"], seg=16)
    m.box("gen_terminal", (17, 45.5, 17), (31, 48.0, 25), p["red"], bevel=0.3)
    for i, x in enumerate((20.0, 24.0, 28.0)):
        m.cyl(f"bushing{i}", (x, 48.5, 20.0), 0.9, 1.8, p["porcelain"], axis="Y", seg=16)
    m.box("terminal_stand", (19, 45, 4), (29, 48, 17.2), p["concrete"], bevel=0.3)


# ------------------------------------------------------------------ build + show

ITEMS = [
    ("gas_turbine_controller", gas_turbine_controller, (0, 0, 0), (1, 1, 1), "Gas turbine controller"),
    ("steam_plant_controller", steam_plant_controller, (2, 0, 0), (1, 1, 1), "Steam plant controller"),
    ("hydro_plant_controller", hydro_plant_controller, (4, 0, 0), (1, 1, 1), "Hydro plant controller"),
    ("pumped_storage_controller", pumped_storage_controller, (6, 0, 0), (1, 1, 1), "Pumped storage controller"),
    ("large_arc_furnace_controller", large_arc_furnace_controller, (8, 0, 0), (1, 1, 1), "Arc furnace controller"),
    ("pumped_storage", pumped_storage, (11, 0, 0), (3, 3, 3), "Pumped storage (formed)"),
]

sc, root, ground = fresh_scene("KiloVolt batch 10 - controllers")
built = []
for name, fn, origin, size, text in ITEMS:
    m = Model(name, origin, root, size)
    fn(m)
    m.label(text, size[2] * 16 + 2)
    built.append((name, len(m.coll.objects)))
show(sc, ground, (14, 4))
print(built)
