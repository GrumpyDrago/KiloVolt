# Batch 3: chemistry / materials machines, pump, heater, creative generator, large arc furnace (3x3x3).
# Sent after kvlib.py.
import math

import bmesh
from mathutils import Matrix, Vector


def rbox(m, name, a, b, material, parent, rot):
    ob = m.mesh_obj(name, _box_mesh(*a, *b), material, Vector((0, 0, 0)), parent)
    ob.rotation_euler = [math.radians(r) for r in rot]
    return ob


def helix(m, name, center, radius, pitch, length, wire_r, material, axis="X", seg=8):
    seg = max(5, int(seg * LOD_SEG))
    """Coiled wire (heater element) as one mesh, centred on `center`, running along `axis` (px)."""
    bm = bmesh.new()
    turns = length / pitch
    steps = max(8, int(turns * 16 * LOD_SEG))
    rings = []
    for i in range(steps + 1):
        t = i / steps
        a = 2 * math.pi * turns * t
        c = Vector((-length / 2 + length * t, radius * math.cos(a), radius * math.sin(a)))
        tang = Vector((length / steps, -radius * math.sin(a) * 2 * math.pi * turns / steps,
                       radius * math.cos(a) * 2 * math.pi * turns / steps)).normalized()
        n1 = tang.orthogonal().normalized()
        n2 = tang.cross(n1)
        rings.append([bm.verts.new((c + wire_r * (math.cos(2 * math.pi * k / seg) * n1 +
                                                  math.sin(2 * math.pi * k / seg) * n2)) * P) for k in range(seg)])
    for r0, r1 in zip(rings, rings[1:]):
        for k in range(seg):
            bm.faces.new((r0[k], r0[(k + 1) % seg], r1[(k + 1) % seg], r1[k]))
    if axis == "Y":
        bmesh.ops.rotate(bm, verts=bm.verts, cent=(0, 0, 0), matrix=Matrix.Rotation(math.radians(90), 3, "Z"))
    ob = m.mesh_obj(name, bm, material, Vector(center) * P)
    _smooth(ob)
    return ob


# ------------------------------------------------------------------ 1 crystal puller (Czochralski)

def crystal_puller(m):
    p = m.p
    m.box("cabinet", (1, 1, 0), (15, 15, 2.5), p["light_grey"], bevel=0.3)
    m.cyl("chamber_base", (8, 8, 3.25), 5.0, 1.5, p["steel"], seg=48)
    m.cyl("quartz_bell", (8, 8, 6.0), 4.8, 4.0, p["glass"], seg=48, bevel=0)
    m.ring("bell_flange", (8, 8, 8.05), 5.2, 4.5, 0.4, p["steel"], seg=48)
    m.sphere("dome", (8, 8, 8.2), 4.9, p["steel"], scale=(1, 1, 0.35), seg=40, half=True)
    m.ring("heater", (8, 8, 5.0), 3.3, 3.0, 1.8, p["fire"], seg=40, bevel=0)
    cp = pivot(m, "crucible_spin", (8, 8, 4.9))
    m.cyl("susceptor", (0, 0, 0), 2.7, 1.8, p["graphite"], seg=40, parent=cp)
    m.ring("crucible_rim", (0, 0, 0.95), 2.6, 2.3, 0.3, p["ceramic"], seg=40, bevel=0, parent=cp)
    m.cyl("melt", (0, 0, 0.85), 2.3, 0.2, p["molten"], seg=40, bevel=0, parent=cp)
    for i in range(4):
        rbox(m, f"crucible_mark{i}", (2.6, -0.1, -0.6), (2.75, 0.1, 0.6), p["steel"], cp, (0, 0, 90 * i))
    spin(cp, "Z", -3)
    xp = pivot(m, "crystal_spin", (8, 8, 5.9))
    m.cyl("ingot", (0, 0, 1.5), 1.2, 2.4, p["silicon"], seg=32, parent=xp)
    m.cyl("shoulder", (0, 0, 3.0), 1.2, 0.6, p["silicon"], r2=0.25, seg=32, parent=xp)
    m.cyl("seed_rod", (0, 0, 6.3), 0.12, 6.0, p["steel"], seg=8, bevel=0, parent=xp)
    for i in range(4):
        rbox(m, f"growth_ridge{i}", (1.15, -0.08, 0.3), (1.3, 0.08, 2.7), p["silicon"], xp, (0, 0, 90 * i))
    spin(xp, "Z", 6)
    m.box("isolation_valve", (6.2, 6.2, 9.0), (9.8, 9.8, 10.2), p["steel"], bevel=0.2)
    m.ring("valve_wheel", (10.4, 8, 9.6), 1.0, 0.8, 0.2, p["dark_steel"], axis="X")
    m.cyl("pull_chamber", (8, 8, 12.2), 1.6, 4.0, p["steel"], seg=32)
    m.box("lift_head", (6.0, 6.0, 14.2), (10.0, 10.0, 16.0), p["light_grey"], bevel=0.3)
    m.cyl("lift_motor", (10.9, 8, 15.1), 0.9, 1.8, p["blue"], axis="X")
    m.pipe("argon_line", [(4.0, 14.5, 2.5), (4.0, 14.5, 11.0), (7.0, 9.6, 11.0)], 0.28, p["steel"])
    m.pipe("vacuum_line", [(4.2, 13.0, 4.0), (4.2, 11.0, 4.0), (5.2, 10.0, 3.6)], 0.6, p["steel"])
    m.box("vacuum_pump", (1.6, 11.6, 2.5), (6.4, 15.0, 5.6), p["blue"], bevel=0.3)
    for i, z in enumerate((3.4, 3.9)):
        m.pipe(f"cooling_hose{i}", [(12.6, 9.0 + i, z), (14.2, 12.0 + i, 2.6)], 0.22, p["rubber"], elbows=False)
    m.box("panel", (12.6, 1.4, 2.5), (15.0, 4.6, 9.5), p["light_grey"], bevel=0.3)
    m.box("panel_screen", (12.9, 1.25, 6.0), (14.7, 1.4, 9.0), p["screen"], bevel=0)
    m.cyl("panel_estop", (13.8, 1.2, 4.2), 0.5, 0.5, p["red"], axis="Y", seg=16)


# ------------------------------------------------------------------ 2 electrolytic cell (aluminium reduction pot)

def electrolytic_cell(m):
    p = m.p
    m.box("potshell", (1.0, 2.0, 0), (15.0, 14.0, 6.0), p["dark_steel"], bevel=0.3)
    for i in range(7):
        x = 1.6 + i * 2.1
        m.box(f"cradle_f{i}", (x, 1.4, 0.4), (x + 0.6, 2.0, 6.2), p["dark_steel"], bevel=0.1)
        m.box(f"cradle_b{i}", (x, 14.0, 0.4), (x + 0.6, 14.6, 6.2), p["dark_steel"], bevel=0.1)
    m.box("crust", (1.6, 2.6, 5.7), (14.4, 13.4, 6.2), p["crust"], bevel=0.2)
    for i, x in enumerate((4.9, 8.1, 11.3)):
        m.box(f"bath_gap{i}", (x - 0.25, 3.0, 6.15), (x + 0.25, 13.0, 6.25), p["molten"], bevel=0)
    for row, y in enumerate((3.2, 8.8)):
        for col in range(4):
            x = 2.0 + col * 3.2
            m.box(f"anode{row}{col}", (x, y, 4.8), (x + 2.6, y + 4.0, 7.8), p["graphite"], bevel=0.3)
            m.cyl(f"stub{row}{col}", (x + 1.3, y + 2.0, 8.4), 0.4, 1.4, p["steel"], seg=10)
            m.cyl(f"rod{row}{col}", (x + 1.3, y + 2.0, 10.4), 0.3, 3.0, p["alu"], seg=10, bevel=0)
            m.box(f"clamp{row}{col}", (x + 0.8, y + 1.5, 11.6), (x + 1.8, y + 2.5, 12.4), p["dark_steel"],
                  bevel=0.1)
        m.box(f"anode_beam{row}", (0.6, y + 1.4, 11.8), (15.4, y + 2.6, 12.8), p["alu"], bevel=0.2)
    for i, x in enumerate((0.8, 14.4)):
        m.box(f"portal{i}", (x, 7.4, 6.0), (x + 0.8, 8.6, 14.6), p["dark_steel"], bevel=0.1)
    m.box("girder", (0.6, 7.2, 13.8), (15.4, 8.8, 14.8), p["dark_steel"], bevel=0.2)
    m.box("ore_hopper", (6.4, 6.8, 14.8), (9.6, 9.2, 16.0), p["light_grey"], bevel=0.2)
    for i, x in enumerate((5.0, 11.0)):
        m.cyl(f"breaker_cyl{i}", (x, 8, 15.4), 0.6, 1.4, p["light_grey"], seg=16)
        bp = pivot(m, f"crust_breaker{i}_wobble", (x, 8, 10.0))
        m.cyl(f"chisel{i}", (0, 0, 0), 0.22, 7.0, p["steel"], seg=8, parent=bp)
        m.box(f"chisel_tip{i}", (-0.4, -0.4, -3.9), (0.4, 0.4, -3.3), p["dark_steel"], bevel=0.05, parent=bp)
        wobble(bp, "Z", 0.9, 40, phase=i * 2.1, prop="location")
    for i in range(6):
        y = 2.8 + i * 2.0
        m.box(f"collector_l{i}", (0.1, y, 1.0), (1.0, y + 0.8, 1.8), p["copper"], bevel=0.05)
        m.box(f"collector_r{i}", (15.0, y, 1.0), (15.9, y + 0.8, 1.8), p["copper"], bevel=0.05)
    m.box("busbar_l", (0.1, 1.0, 0.2), (0.9, 15.0, 1.0), p["alu"], bevel=0.1)
    m.box("busbar_r", (15.1, 1.0, 0.2), (15.9, 15.0, 1.0), p["alu"], bevel=0.1)
    # risers carry current from the side busbars up to the anode beams
    m.box("riser0", (0.1, 4.6, 0.2), (0.9, 5.8, 12.8), p["alu"], bevel=0.1)
    m.box("riser1", (15.1, 10.2, 0.2), (15.9, 11.4, 12.8), p["alu"], bevel=0.1)
    flicker(p["molten"], 8, 6)


# ------------------------------------------------------------------ 3 chlor-alkali membrane cell (filter press)

def chlor_alkali_cell(m):
    p = m.p
    m.box("skid", (0.5, 2.6, 0), (15.5, 13.4, 1.0), p["dark_steel"], bevel=0.2)
    for i, x in enumerate((1.0, 13.4)):
        m.box(f"end_plate{i}", (x, 2.8, 1.0), (x + 1.6, 13.2, 11.6), p["grey"], bevel=0.3)
        for k in range(3):
            m.box(f"end_rib{i}{k}", (x + (1.6 if i else -0.4), 3.4 + k * 4.0, 1.6), (x + (2.0 if i else 0.0),
                                                                                  4.0 + k * 4.0, 11.0),
                  p["grey"], bevel=0.1)
        m.box(f"dc_bus{i}", (x - 0.8 if i == 0 else x + 1.6, 6.0, 3.0), (x if i == 0 else x + 2.4, 10.0, 4.2),
              p["copper"], bevel=0.1)
    for i in range(14):
        x = 2.8 + i * 0.75
        m.box(f"frame{i}", (x, 3.4, 1.6), (x + 0.62, 12.6, 10.8), p["steel" if i % 2 else "alu"], bevel=0.1)
        m.pipe(f"cl_hose{i}", [(x + 0.31, 6.0, 10.8), (x + 0.31, 6.0, 12.6)], 0.13, p["plastic"], elbows=False)
        m.pipe(f"h2_hose{i}", [(x + 0.31, 10.0, 10.8), (x + 0.31, 10.0, 12.6)], 0.13, p["plastic"],
               elbows=False)
    for y in (3.0, 13.0):
        for z in (2.0, 10.6):
            m.cyl(f"tie_rod{y}{z}", (8, y, z), 0.25, 14.4, p["steel"], axis="X", seg=8, bevel=0)
            for x in (0.6, 15.4):
                m.cyl(f"tie_nut{y}{z}{x}", (x, y, z), 0.5, 0.5, p["dark_steel"], axis="X", seg=6, bevel=0,
                      smooth=False)
    m.pipe("chlorine_header", [(2.0, 6.0, 12.8), (14.6, 6.0, 12.8), (14.6, 6.0, 16.2)], 0.55, p["chlorine"])
    m.pipe("hydrogen_header", [(2.0, 10.0, 12.8), (14.6, 10.0, 12.8), (14.6, 10.0, 16.2)], 0.55, p["white"])
    m.pipe("brine_header", [(0.0, 4.2, 1.4), (13.4, 4.2, 1.4)], 0.45, p["blue"], elbows=False)
    m.pipe("caustic_header", [(2.0, 11.8, 1.4), (16.0, 11.8, 1.4)], 0.45, p["light_grey"], elbows=False)
    m.box("pump_base", (6.0, 0.2, 0), (14.0, 2.6, 0.8), p["dark_steel"], bevel=0.1)
    m.cyl("pump_volute", (7.6, 1.4, 2.0), 1.2, 1.2, p["light_grey"], axis="X")
    m.cyl("pump_motor", (11.8, 1.4, 2.0), 1.1, 3.0, p["blue"], axis="X")
    cp = pivot(m, "pump_coupling_spin", (9.4, 1.4, 2.0))
    m.cyl("coupling", (0, 0, 0), 0.7, 0.8, p["orange"], axis="X", parent=cp)
    m.cyl("shaft", (0, 0, 0), 0.25, 2.2, p["steel"], axis="X", seg=10, parent=cp)
    spin(cp, "X", 30)
    m.pipe("pump_out", [(7.6, 1.4, 3.2), (7.6, 1.4, 4.0), (7.6, 4.2, 4.0), (7.6, 4.2, 1.8)], 0.3, p["blue"])


# ------------------------------------------------------------------ 4 polymer reactor (jacketed stirred tank)

def polymer_reactor(m):
    p = m.p
    for i in range(4):
        a = math.radians(45 + 90 * i)
        x, y = 8 + 4.2 * math.cos(a), 8 + 4.2 * math.sin(a)
        m.cyl(f"leg{i}", (x, y, 2.6), 0.45, 5.2, p["steel"], seg=12)
        m.cyl(f"foot{i}", (x, y, 0.2), 0.9, 0.4, p["steel"], seg=12, bevel=0.1)
    m.sphere("bottom_head", (8, 8, 4.6), 4.5, p["steel"], scale=(1, 1, 0.42), seg=40)
    m.cyl("shell", (8, 8, 8.0), 4.5, 7.0, p["steel"], seg=48, bevel=0)
    m.cyl("jacket", (8, 8, 7.6), 4.8, 5.4, p["steel"], seg=48, bevel=0.2)
    for k in range(3):
        m.ring(f"jacket_weld{k}", (8, 8, 5.4 + k * 2.2), 4.88, 4.7, 0.18, p["alu"], seg=48, bevel=0)
    m.sphere("top_head", (8, 8, 11.5), 4.5, p["steel"], scale=(1, 1, 0.42), seg=40, half=True)
    m.cyl("drain_valve", (8, 8, 2.0), 0.5, 1.6, p["steel"], seg=12)
    m.box("drain_valve_body", (7.3, 7.3, 0.8), (8.7, 8.7, 1.6), p["red"], bevel=0.1)
    m.cyl("manway", (5.3, 9.2, 13.0), 1.3, 1.4, p["steel"], seg=24)
    m.cyl("manway_cover", (5.3, 9.2, 13.8), 1.5, 0.3, p["steel"], seg=24)
    for i in range(8):
        a = 2 * math.pi * i / 8
        m.cyl(f"manway_bolt{i}", (5.3 + 1.3 * math.cos(a), 9.2 + 1.3 * math.sin(a), 14.0), 0.15, 0.4,
              p["dark_steel"], seg=6, bevel=0)
    m.cyl("sight_glass", (10.6, 5.8, 12.9), 0.7, 0.9, p["glass"], seg=16, bevel=0)
    m.cyl("sight_lamp", (10.6, 5.8, 13.7), 0.45, 0.8, p["lamp_green"], seg=12, bevel=0)  # sits on the sight glass
    m.cyl("relief_valve", (10.8, 10.4, 13.4), 0.5, 1.8, p["red"], seg=12)
    m.cyl("relief_cap", (10.8, 10.4, 14.5), 0.7, 0.5, p["red"], seg=12)
    for i in range(4):
        a = math.radians(45 + 90 * i)
        m.cyl(f"lantern_post{i}", (8 + 1.1 * math.cos(a), 8 + 1.1 * math.sin(a), 13.7), 0.22, 1.8, p["blue"],
              seg=8, bevel=0)
    cp = pivot(m, "agitator_coupling_spin", (8, 8, 13.6))
    m.cyl("coupling", (0, 0, 0), 0.7, 0.6, p["orange"], seg=16, parent=cp)
    m.cyl("shaft", (0, 0, 0.1), 0.25, 1.8, p["steel"], seg=10, parent=cp)
    rbox(m, "coupling_key", (0.55, -0.15, -0.3), (0.85, 0.15, 0.3), p["dark_steel"], cp, (0, 0, 0))
    spin(cp, "Z", 10)
    m.box("gearbox", (6.4, 6.4, 14.4), (9.6, 9.6, 16.0), p["blue"], bevel=0.3)
    m.cyl("motor", (11.6, 8, 15.2), 1.2, 3.6, p["blue"], axis="X")
    m.cyl("motor_cowl", (13.6, 8, 15.2), 1.25, 0.6, p["dark_steel"], axis="X")
    m.pipe("monomer_feed", [(1.0, 6.0, 16.0), (4.0, 6.0, 16.0), (6.2, 6.0, 12.8)], 0.4, p["steel"])
    m.pipe("jacket_in", [(16.0, 9.5, 5.0), (12.6, 9.5, 5.0)], 0.38, p["red"], elbows=False)
    m.pipe("jacket_out", [(16.0, 6.5, 10.0), (12.6, 6.5, 10.0)], 0.38, p["blue"], elbows=False)
    m.cyl("temp_probe", (3.1, 6.0, 9.0), 0.3, 1.2, p["steel"], axis="X", seg=10)
    m.box("temp_head", (1.8, 5.4, 8.4), (2.6, 6.6, 9.6), p["light_grey"], bevel=0.1)


# ------------------------------------------------------------------ 5 battery assembler (cell pick-and-place + welder)

def battery_assembler(m):
    p = m.p
    m.box("cabinet", (0.5, 1.0, 0), (15.5, 15.0, 6.0), p["light_grey"], bevel=0.4)
    m.box("tabletop", (0.4, 0.9, 6.0), (15.6, 15.1, 6.5), p["dark_steel"], bevel=0.1)
    for i, (x, y) in enumerate(((0.5, 1.0), (14.7, 1.0), (0.5, 14.2), (14.7, 14.2))):
        m.box(f"post{i}", (x, y, 6.5), (x + 0.8, y + 0.8, 15.4), p["alu"], bevel=0.1)
    m.box("top_rail_l", (0.5, 1.0, 15.0), (1.3, 15.0, 15.8), p["alu"], bevel=0.1)
    m.box("top_rail_r", (14.7, 1.0, 15.0), (15.5, 15.0, 15.8), p["alu"], bevel=0.1)
    m.box("top_rail_b", (0.5, 14.2, 15.0), (15.5, 15.0, 15.8), p["alu"], bevel=0.1)
    m.box("guard_back", (1.3, 14.5, 6.5), (14.7, 14.7, 15.0), p["glass"], bevel=0)
    m.box("guard_left", (0.7, 1.8, 6.5), (0.9, 14.2, 15.0), p["glass"], bevel=0)
    m.box("guard_right", (15.1, 1.8, 6.5), (15.3, 14.2, 15.0), p["glass"], bevel=0)
    m.box("conveyor", (0.6, 2.4, 6.5), (15.4, 5.2, 7.3), p["rubber"], bevel=0.2)
    for i in range(12):
        x = 1.6 + i * 1.15
        m.cyl(f"cell{i}", (x, 3.8, 8.0), 0.45, 1.4, p["blue"], seg=16, bevel=0.05)
        m.cyl(f"cell{i}_cap", (x, 3.8, 8.75), 0.3, 0.12, p["steel"], seg=12, bevel=0)
    m.box("pack_fixture", (4.0, 8.6, 6.5), (12.0, 13.4, 7.6), p["black"], bevel=0.2)
    for r in range(3):
        for c in range(5):
            x, y = 5.0 + c * 1.5, 9.6 + r * 1.4
            m.cyl(f"pack_cell{r}{c}", (x, y, 8.3), 0.6, 1.4, p["green"], seg=16, bevel=0.05)
        m.box(f"nickel_strip{r}", (4.6, 9.4 + r * 1.4, 9.0), (11.6, 9.8 + r * 1.4, 9.06), p["alu"], bevel=0)
    m.box("gantry_beam", (1.3, 6.4, 13.2), (14.7, 7.6, 14.2), p["alu"], bevel=0.1)
    cp = pivot(m, "carriage_wobble", (8, 7.0, 13.7))
    m.box("carriage", (-1.1, -1.0, -0.9), (1.1, 1.0, 0.9), p["blue"], bevel=0.2, parent=cp)
    zp = pivot(m, "gripper_wobble", (0, -1.6, -1.6), parent=cp)
    m.cyl("z_rod", (0, 0, 0.4), 0.22, 3.0, p["steel"], seg=10, parent=zp)
    m.box("gripper", (-0.7, -0.5, -1.6), (0.7, 0.5, -1.0), p["dark_steel"], bevel=0.1, parent=zp)
    m.box("finger_a", (-0.6, -0.12, -2.4), (-0.35, 0.12, -1.6), p["steel"], bevel=0, parent=zp)
    m.box("finger_b", (0.35, -0.12, -2.4), (0.6, 0.12, -1.6), p["steel"], bevel=0, parent=zp)
    wobble(cp, "X", 4.5, 72, prop="location")
    wobble(zp, "Z", 1.0, 36, prop="location")
    m.box("welder_head", (7.0, 10.2, 11.4), (9.4, 12.4, 13.4), p["hazard"], bevel=0.2)
    m.box("welder_mount", (7.6, 12.4, 12.0), (8.8, 14.4, 13.0), p["alu"], bevel=0.1)
    wp = pivot(m, "weld_tips_wobble", (8.2, 11.3, 10.6))
    m.cyl("tip_a", (-0.4, 0, 0), 0.15, 1.4, p["copper"], seg=8, bevel=0, parent=wp)
    m.cyl("tip_b", (0.4, 0, 0), 0.15, 1.4, p["copper"], seg=8, bevel=0, parent=wp)
    wobble(wp, "Z", 0.5, 10, prop="location")
    m.box("hmi", (13.0, 0.3, 9.0), (15.4, 1.0, 12.4), p["light_grey"], bevel=0.2)
    m.box("hmi_screen", (13.3, 0.2, 9.6), (15.1, 0.3, 12.0), p["screen"], bevel=0)
    m.cyl("tower_g", (1.0, 1.4, 16.4), 0.35, 0.9, p["lamp_green"], seg=12, bevel=0)
    m.cyl("tower_y", (1.0, 1.4, 17.3), 0.35, 0.9, p["hazard"], seg=12, bevel=0)


# ------------------------------------------------------------------ 6 hydrogen electrolyser (alkaline stack skid)

def hydrogen_electrolyser(m):
    p = m.p
    m.box("skid", (0.5, 0.5, 0), (15.5, 15.5, 1.0), p["dark_steel"], bevel=0.2)
    for i, x in enumerate((2.6, 9.4)):
        m.box(f"saddle{i}", (x - 0.6, 2.4, 1.0), (x + 0.6, 6.6, 2.4), p["dark_steel"], bevel=0.1)
    cx, cy, cz = 6.0, 4.5, 5.2
    for i, x in enumerate((1.6, 10.4)):
        m.cyl(f"end_plate{i}", (x, cy, cz), 3.6, 0.9, p["grey"], axis="X", seg=40)
    for i in range(21):
        x = 2.3 + i * 0.38
        m.cyl(f"cell{i}", (x, cy, cz), 3.25, 0.3, p["alu" if i % 2 else "white"], axis="X", seg=40, bevel=0)
    for i in range(8):
        a = 2 * math.pi * i / 8
        m.cyl(f"tie_rod{i}", (cx, cy + 3.75 * math.cos(a), cz + 3.75 * math.sin(a)), 0.2, 10.0, p["steel"],
              axis="X", seg=8, bevel=0)
    m.box("dc_bus_a", (0.6, 3.6, 8.6), (1.6, 5.4, 9.6), p["copper"], bevel=0.1)
    m.box("dc_bus_b", (10.4, 3.6, 8.6), (11.4, 5.4, 9.6), p["copper"], bevel=0.1)
    for nm, x, mt in (("h2_separator", 4.0, "white"), ("o2_separator", 9.0, "o2blue")):
        m.cyl(nm, (x, 12.0, 6.8), 1.9, 9.6, p[mt], seg=32)
        m.sphere(nm + "_head", (x, 12.0, 11.6), 1.9, p[mt], scale=(1, 1, 0.5), seg=24, half=True)
        m.cyl(nm + "_skirt", (x, 12.0, 1.5), 1.6, 1.0, p["dark_steel"], seg=24)
        m.cyl(nm + "_level", (x - 2.25, 12.0, 6.5), 0.22, 5.0, p["glass"], seg=10, bevel=0)
        for z in (4.0, 9.0):
            m.cyl(nm + f"_level_cock{z}", (x - 2.0, 12.0, z), 0.3, 0.8, p["brass"], axis="X", seg=10, bevel=0)
        m.pipe(nm + "_inlet", [(x, cy, 8.6), (x, cy, 13.4), (x, 12.0, 13.4), (x, 12.0, 12.4)], 0.32,
               p["steel"])
    m.pipe("h2_vent", [(4.0, 12.0, 12.4), (4.0, 13.6, 12.6), (4.0, 13.6, 16.4)], 0.3, p["steel"])
    m.cyl("flame_arrestor", (4.0, 13.6, 16.4), 0.55, 0.8, p["dark_steel"], seg=12)
    m.pipe("o2_vent", [(9.0, 12.0, 12.4), (9.0, 13.6, 12.6), (9.0, 13.6, 14.6)], 0.3, p["steel"])
    m.pipe("lye_return", [(4.0, 10.1, 2.4), (6.0, 7.6, 2.4), (6.0, 7.6, 1.6)], 0.3, p["steel"])
    m.cyl("pump_volute", (12.4, cy, 2.6), 1.1, 1.1, p["blue"], axis="X")
    m.cyl("pump_motor", (14.4, cy, 2.6), 1.1, 2.2, p["blue"], axis="X")
    cp = pivot(m, "lye_pump_spin", (13.3, cy, 2.6))
    m.cyl("coupling", (0, 0, 0), 0.6, 0.6, p["orange"], axis="X", parent=cp)
    spin(cp, "X", 30)
    m.pipe("pump_to_stack", [(12.4, cy, 3.7), (12.4, cy, 4.6), (10.9, cy, 4.6)], 0.3, p["steel"])
    m.box("panel", (11.8, 9.2, 1.0), (15.2, 15.0, 9.0), p["light_grey"], bevel=0.3)
    m.box("panel_screen", (15.2, 10.0, 5.6), (15.3, 14.2, 8.2), p["screen"], bevel=0)
    m.box("h2_sign", (15.2, 10.4, 3.2), (15.3, 13.8, 4.6), p["hazard"], bevel=0)


# ------------------------------------------------------------------ 7 electric pump (vertical inline, any side)

def electric_pump(m):
    p = m.p
    m.box("base", (2.0, 2.0, 0), (14.0, 14.0, 1.0), p["dark_steel"], bevel=0.2)
    m.cyl("casing", (8, 8, 3.2), 3.2, 4.4, p["blue"], seg=40)  # sits on the base plate (z 1.0)
    for i, x in enumerate((2.6, 13.4)):
        # runs from the flange face into the casing so the joint is buried in the volute
        m.cyl(f"nozzle{i}", (3.15 if i == 0 else 12.85, 8, 3.0), 1.3, 4.7, p["blue"], axis="X", seg=28)
        m.flange(f"flange{i}", (0.8 if i == 0 else 15.2, 8, 3.0), 2.0, "X", p["blue"])
        m.box(f"nozzle_support{i}", (x - 0.7, 7.0, 1.0), (x + 0.7, 9.0, 2.0), p["dark_steel"], bevel=0.1)
    m.cyl("gauge_stem", (13.4, 8, 4.9), 0.18, 1.2, p["steel"], seg=8, bevel=0)
    m.cyl("gauge", (13.4, 8, 6.0), 0.8, 0.4, p["brass"], axis="Y", seg=20)
    m.cyl("gauge_face", (13.4, 7.75, 6.0), 0.65, 0.1, p["white"], axis="Y", seg=20, bevel=0)
    m.cyl("seal_housing", (8, 8, 5.6), 1.6, 0.8, p["blue"], seg=24)
    for i in range(4):
        a = math.radians(45 + 90 * i)
        m.cyl(f"lantern{i}", (8 + 2.0 * math.cos(a), 8 + 2.0 * math.sin(a), 6.65), 0.35, 2.9, p["blue"], seg=8)
    cp = pivot(m, "coupling_spin", (8, 8, 6.9))
    m.cyl("coupling", (0, 0, 0), 1.0, 1.0, p["orange"], seg=20, parent=cp)
    m.cyl("shaft", (0, 0, -0.05), 0.35, 2.7, p["steel"], seg=10, parent=cp)
    rbox(m, "coupling_jaw", (0.8, -0.2, -0.5), (1.15, 0.2, 0.5), p["black"], cp, (0, 0, 0))
    spin(cp, "Z", 30)
    m.cyl("motor_flange", (8, 8, 8.3), 3.0, 0.8, p["blue"], seg=40)
    m.cyl("motor", (8, 8, 11.4), 2.7, 5.4, p["blue"], seg=40)
    for i in range(16):
        a = 2 * math.pi * i / 16
        fin = rbox(m, f"fin{i}", (2.6, -0.12, -2.4), (3.05, 0.12, 2.4), p["blue"], m.root, (0, 0, math.degrees(a)))
        fin.location = Vector((8, 8, 11.4)) * P
    m.cyl("fan_cowl", (8, 8, 14.9), 3.0, 1.6, p["blue"], seg=40)
    for k in range(3):
        m.ring(f"cowl_grille{k}", (8, 8, 15.72), 2.6 - k * 0.8, 2.3 - k * 0.8, 0.12, p["dark_steel"], seg=32,
               bevel=0)
    m.box("terminal_box", (10.5, 6.8, 10.4), (12.0, 9.2, 12.8), p["blue"], bevel=0.2)
    m.cyl("cable_gland", (12.3, 8, 11.0), 0.4, 0.8, p["black"], axis="X", seg=12)
    m.ring("eyebolt", (8, 8, 16.2), 0.7, 0.45, 0.2, p["steel"], axis="X", seg=16)


# ------------------------------------------------------------------ 8 resistive heater (open-coil element bank)

def resistive_heater(m):
    p = m.p
    for i, (x, y) in enumerate(((0.3, 0.3), (14.5, 0.3), (0.3, 14.5), (14.5, 14.5))):
        m.box(f"post{i}", (x, y, 0), (x + 1.2, y + 1.2, 16), p["dark_steel"], bevel=0.2)
    for z in (0.0, 14.8):
        m.box(f"frame_f{z}", (1.5, 0.3, z), (14.5, 1.5, z + 1.2), p["dark_steel"], bevel=0.2)
        m.box(f"frame_b{z}", (1.5, 14.5, z), (14.5, 15.7, z + 1.2), p["dark_steel"], bevel=0.2)
        m.box(f"frame_l{z}", (0.3, 1.5, z), (1.5, 14.5, z + 1.2), p["dark_steel"], bevel=0.2)
        m.box(f"frame_r{z}", (14.5, 1.5, z), (15.7, 14.5, z + 1.2), p["dark_steel"], bevel=0.2)
    m.box("floor", (1.5, 1.5, 0.4), (14.5, 14.5, 1.0), p["dark_steel"], bevel=0)
    m.box("roof", (1.5, 1.5, 15.0), (14.5, 14.5, 15.6), p["dark_steel"], bevel=0)
    for i in range(11):
        t = 2.3 + i * 1.15
        m.box(f"grille_f{i}", (t, 0.6, 1.2), (t + 0.35, 1.0, 14.8), p["grey"], bevel=0.05)
        m.box(f"grille_b{i}", (t, 15.0, 1.2), (t + 0.35, 15.4, 14.8), p["grey"], bevel=0.05)
        m.box(f"grille_l{i}", (0.6, t, 1.2), (1.0, t + 0.35, 14.8), p["grey"], bevel=0.05)
        m.box(f"grille_r{i}", (15.0, t, 1.2), (15.4, t + 0.35, 14.8), p["grey"], bevel=0.05)
    for row, z in enumerate((3.6, 7.2, 10.8)):
        for col, y in enumerate((5.0, 11.0)):
            helix(m, f"element{row}{col}", (8, y, z), 0.85, 0.55, 10.6, 0.16, p["coil_glow"])
            for x in (2.2, 13.8):
                m.cyl(f"insulator{row}{col}{x}", (x, y, z), 0.8, 1.2, p["ceramic"], axis="X", seg=16)
        m.box(f"rail{row}l", (1.5, 2.6, z - 0.3), (2.0, 13.4, z + 0.3), p["steel"], bevel=0)
        m.box(f"rail{row}r", (14.0, 2.6, z - 0.3), (14.5, 13.4, z + 0.3), p["steel"], bevel=0)
    m.box("terminal_box", (5.0, 5.0, 15.6), (11.0, 11.0, 16.0), p["grey"], bevel=0.1)
    m.box("warning", (5.4, 0.3, 12.4), (10.6, 0.62, 14.2), p["hazard"], bevel=0)
    flicker(p["coil_glow"], 5, 3)


# ------------------------------------------------------------------ 9 creative generator

def creative_generator(m):
    p = m.p
    m.box("plinth", (0.5, 0.5, 0), (15.5, 15.5, 3.0), p["creative"], bevel=0.6)
    m.box("plinth_glow", (0.4, 0.4, 2.0), (15.6, 15.6, 2.3), p["creative_glow"], bevel=0)
    m.box("cap", (0.5, 0.5, 14.0), (15.5, 15.5, 16.0), p["creative"], bevel=0.6)
    for i, (x, y) in enumerate(((0.8, 0.8), (13.2, 0.8), (0.8, 13.2), (13.2, 13.2))):
        m.box(f"pillar{i}", (x, y, 3.0), (x + 2.0, y + 2.0, 14.0), p["creative"], bevel=0.4)
        m.box(f"pillar_strip{i}", (x + 0.7, y - 0.05 if y < 8 else y + 2.0, 4.0),
              (x + 1.3, y + 0.05 if y < 8 else y + 2.1, 13.0), p["creative_glow"], bevel=0)
    m.cyl("containment", (8, 8, 8.5), 5.2, 11.0, p["glass"], seg=48, bevel=0)
    core = m.sphere("core", (8, 8, 8.5), 1.8, p["creative_glow"], seg=32)
    ap = pivot(m, "gyro_outer_spin", (8, 8, 8.5))
    m.ring("ring_outer", (0, 0, 0), 4.4, 4.0, 0.5, p["steel"], seg=64, parent=ap)
    spin(ap, "Z", 4)
    bp = pivot(m, "gyro_mid_spin", (0, 0, 0), parent=ap)
    m.ring("ring_mid", (0, 0, 0), 3.6, 3.2, 0.5, p["brass"], axis="X", seg=64, parent=bp)
    spin(bp, "X", 7)
    cp = pivot(m, "gyro_inner_spin", (0, 0, 0), parent=bp)
    m.ring("ring_inner", (0, 0, 0), 2.8, 2.45, 0.45, p["steel"], axis="Y", seg=64, parent=cp)
    spin(cp, "Y", 11)
    for i, x in enumerate((5.0, 8.0, 11.0)):
        m.cyl(f"terminal{i}", (x, 3.0, 16.6), 0.6, 1.2, p["copper"], seg=16)
    m.box("nameplate", (5.0, 0.4, 0.8), (11.0, 0.5, 2.0), p["brass"], bevel=0)
    flicker(p["creative_glow"], 6, 6)


# ------------------------------------------------------------------ 10 large arc furnace (3 x 3 x 3)

def large_arc_furnace(m):
    p = m.p
    cx, cy = 24, 21
    for i, x in enumerate((7.0, 37.0)):
        m.box(f"rocker{i}", (x, 3.0, 0), (x + 4.0, 40.0, 3.0), p["dark_steel"], bevel=0.5)
    m.box("platform", (4.0, 2.0, 3.0), (44.0, 40.0, 4.0), p["dark_steel"], bevel=0.3)
    m.cyl("hearth", (cx, cy, 6.5), 17.0, 5.0, p["refractory"], r2=18.5, seg=64)
    m.cyl("shell", (cx, cy, 13.5), 19.0, 10.0, p["grey"], seg=64)
    for i in range(40):
        a = 2 * math.pi * i / 40
        m.cyl(f"panel_pipe{i}", (cx + 19.3 * math.cos(a), cy + 19.3 * math.sin(a), 13.5), 0.5, 9.2, p["steel"],
              seg=8, bevel=0)
    m.ring("shell_flange", (cx, cy, 18.8), 20.2, 18.4, 0.9, p["dark_steel"], seg=64)
    m.ring("arc_gap", (cx, cy, 19.4), 19.6, 18.8, 0.3, p["arc"], seg=64, bevel=0)
    m.cyl("roof", (cx, cy, 22.5), 19.6, 5.0, p["refractory"], r2=12.0, seg=64)
    m.ring("roof_ring", (cx, cy, 20.4), 20.0, 18.8, 1.2, p["steel"], seg=64)
    for i in range(8):
        a = 2 * math.pi * i / 8
        m.pipe(f"roof_pipe{i}", [(cx + 18.5 * math.cos(a), cy + 18.5 * math.sin(a), 21.2),
                                 (cx + 12.5 * math.cos(a), cy + 12.5 * math.sin(a), 25.0)], 0.5, p["steel"],
               elbows=False)
    m.cyl("delta", (cx, cy, 26.2), 6.5, 2.4, p["refractory"], seg=40)
    for i in range(3):
        a = math.radians(90 + 120 * i)
        ex, ey = cx + 4.2 * math.cos(a), cy + 4.2 * math.sin(a)
        m.cyl(f"electrode{i}", (ex, ey, 37.0), 2.2, 22.0, p["graphite"], seg=24)
        for k in range(3):
            m.ring(f"electrode{i}_joint{k}", (ex, ey, 29.0 + k * 7.0), 2.3, 2.1, 0.3, p["black"], seg=24, bevel=0)
        m.cyl(f"holder{i}", (ex, ey, 41.0), 3.0, 2.4, p["copper"], seg=24)
        m.pipe(f"arm{i}", [(ex, ey, 41.0), (40.0, 41.0, 41.0 + i * 1.6)], 1.2, p["copper"], elbows=False)
        m.pipe(f"flex{i}", [(40.0, 41.0, 41.0 + i * 1.6), (44.5, 44.0, 38.0 + i), (44.5, 44.0, 22.0),
                            (31.5, 44.5 + i * 0.8, 15.0)], 0.9, p["black"])
    m.box("mast", (37.0, 38.0, 4.0), (43.0, 44.0, 47.0), p["dark_steel"], bevel=0.4)
    m.box("mast_head", (36.0, 37.0, 39.0), (44.0, 45.0, 46.0), p["dark_steel"], bevel=0.4)
    # furnace transformer (bottom back middle)
    m.box("transformer", (17.0, 41.0, 0), (31.0, 48.0, 14.0), p["grey"], bevel=0.4)
    for i in range(7):
        m.box(f"tx_fin{i}", (17.5 + i * 2.0, 47.8, 1.5), (18.1 + i * 2.0, 49.2, 12.5), p["grey"], bevel=0.05)
    for i, x in enumerate((20.0, 24.0, 28.0)):
        m.cyl(f"lv_bushing{i}", (x, 44.5, 15.2), 1.0, 2.4, p["porcelain"], seg=16)
    m.cyl("conservator", (24.0, 46.0, 17.6), 1.5, 10.0, p["grey"], axis="X", seg=24)
    # front: slag door, spout and control pulpit
    m.box("slag_door", (19.0, 2.0, 9.0), (29.0, 3.0, 16.0), p["cast_iron"], bevel=0.3)
    m.box("slag_glow", (20.5, 1.8, 10.0), (27.5, 2.1, 14.0), p["molten"], bevel=0)
    m.box("spout", (21.0, -3.0, 7.0), (27.0, 3.0, 9.0), p["refractory"], bevel=0.4, rot=(-8, 0, 0))
    m.box("spout_glow", (22.5, -2.6, 8.8), (25.5, 2.0, 9.15), p["molten"], bevel=0, rot=(-8, 0, 0))
    m.pipe("fume_duct", [(14.0, 30.0, 25.0), (14.0, 30.0, 34.0), (3.0, 30.0, 34.0), (3.0, 30.0, 48.0)], 3.0,
           p["dark_steel"], seg=24)
    m.box("pulpit", (1.0, 0.5, 4.0), (12.0, 7.0, 22.0), p["light_grey"], bevel=0.5)
    m.box("pulpit_window", (1.6, 0.35, 14.0), (11.4, 0.55, 20.0), p["glass"], bevel=0)
    m.box("pulpit_screen", (2.5, 0.3, 9.0), (10.5, 0.5, 12.5), p["screen"], bevel=0)
    m.cyl("pulpit_estop", (6.5, 0.3, 6.5), 1.0, 0.8, p["red"], axis="Y", seg=20)
    flicker(p["arc"], 10, 30)


# ------------------------------------------------------------------ build + show

ITEMS = [
    ("crystal_puller", crystal_puller, (0, 0, 0), (1, 1, 1), "Crystal puller"),
    ("electrolytic_cell", electrolytic_cell, (2.5, 0, 0), (1, 1, 1), "Electrolytic cell"),
    ("chlor_alkali_cell", chlor_alkali_cell, (5, 0, 0), (1, 1, 1), "Chlor-alkali cell"),
    ("polymer_reactor", polymer_reactor, (7.5, 0, 0), (1, 1, 1), "Polymer reactor"),
    ("battery_assembler", battery_assembler, (10, 0, 0), (1, 1, 1), "Battery assembler"),
    ("hydrogen_electrolyser", hydrogen_electrolyser, (0, 3, 0), (1, 1, 1), "Hydrogen electrolyser"),
    ("electric_pump", electric_pump, (2.5, 3, 0), (1, 1, 1), "Electric pump"),
    ("resistive_heater", resistive_heater, (5, 3, 0), (1, 1, 1), "Resistive heater"),
    ("creative_generator", creative_generator, (7.5, 3, 0), (1, 1, 1), "Creative generator"),
    ("large_arc_furnace", large_arc_furnace, (10.5, 3, 0), (3, 3, 3), "Large arc furnace (formed)"),
]

sc, root, ground = fresh_scene("KiloVolt batch 3 - chemistry")
built = []
for name, fn, origin, size, text in ITEMS:
    m = Model(name, origin, root, size)
    fn(m)
    m.label(text, size[2] * 16)
    built.append((name, len(m.coll.objects)))
show(sc, ground, (14, 6))
print(built)
