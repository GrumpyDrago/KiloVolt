# Batch 1: generators. Sent after kvlib.py (same namespace).
import math

from mathutils import Vector


def blade_ring(m, pivot_ob, n, start_r, mesh_fn, material, name):
    """n blades around the pivot's Y axis, each blade mesh built along +Z from its root."""
    for i in range(n):
        a = 2 * math.pi * i / n
        ob = m.mesh_obj(f"{name}{i}", mesh_fn(), material,
                        Vector((start_r * math.sin(a), 0, start_r * math.cos(a))) * P, pivot_ob)
        ob.rotation_euler = (0, a, 0)
        _smooth(ob)


def fan(m, name, center, radius, n, material, axis_spin="Y", pitch=28, hub_mat=None, deg=30):
    """Axial fan around Y (or Z): hub + n pitched blades, spinning."""
    pv = pivot(m, name, center)
    m.cyl(name + "_hub", (0, 0, 0), radius * 0.18, 1.0, hub_mat or m.p["dark_steel"], axis=axis_spin, parent=pv)
    for i in range(n):
        a = 2 * math.pi * i / n
        w = radius * 0.32
        ob = m.mesh_obj(f"{name}_blade{i}", _box_mesh(-w / 2, -0.08, radius * 0.15, w / 2, 0.08, radius * 0.97),
                        material, Vector((0, 0, 0)), pv)
        pitch_m = Matrix.Rotation(math.radians(pitch), 3, "Z")
        if axis_spin == "Y":
            rm = Matrix.Rotation(a, 3, "Y") @ pitch_m
        else:  # Z axis: blades lie in the XY plane
            rm = Matrix.Rotation(a, 3, "Z") @ Matrix.Rotation(math.radians(90), 3, "X") @ pitch_m
        ob.rotation_euler = rm.to_euler()
    spin(pv, axis_spin, deg)
    return pv


# ------------------------------------------------------------------ 1 diesel generator (open genset)

def diesel_generator(m):
    p = m.p
    m.box("base_tank", (0.5, 0.5, 0), (15.5, 15.5, 2.5), p["black"], bevel=0.4)
    m.box("fuel_cap", (13, 2, 2.5), (14.2, 3.2, 2.9), p["yellow"], bevel=0.1)
    for i, (x, y) in enumerate(((4.5, 4.5), (11.5, 4.5), (4.5, 13), (11.5, 13))):
        m.cyl(f"mount{i}", (x, y, 2.9), 0.6, 0.8, p["rubber"], bevel=0.1)
    # engine
    m.box("sump", (5.5, 4.5, 2.6), (10.5, 10.2, 3.6), p["black"])
    m.box("block", (5, 4, 3.5), (11, 10.5, 9.5), p["yellow"], bevel=0.5)
    m.box("head", (5.3, 4.3, 9.5), (10.7, 10.2, 10.4), p["yellow"], bevel=0.3)
    m.box("valve_cover", (5.7, 4.7, 10.4), (10.3, 9.8, 11.4), p["black"], bevel=0.5)
    for i in range(4):
        m.cyl(f"injector{i}", (8, 5.6 + i * 1.3, 11.7), 0.3, 0.8, p["steel"], seg=12)
    m.box("intake_manifold", (4.1, 4.8, 7.2), (5.0, 10, 9.0), p["alu"])
    m.cyl("air_filter", (3.0, 7.2, 10.2), 1.5, 3.0, p["black"], axis="Z")
    m.pipe("air_duct", [(3.0, 7.2, 8.7), (3.0, 7.2, 8.0), (4.4, 7.2, 8.0)], 0.6, p["rubber"])
    m.box("exhaust_manifold", (11, 4.8, 7.0), (11.9, 10, 8.6), p["heat"])
    m.cyl("turbo", (12.8, 9.3, 8.0), 1.1, 1.6, p["heat"], axis="X")
    m.pipe("exhaust_up", [(12.8, 9.3, 9.0), (12.8, 9.3, 12.2)], 0.7, p["heat"])
    m.cyl("muffler", (12.8, 9.0, 13.4), 1.4, 6.0, p["heat"], axis="Y")
    m.box("muffler_strap", (11.8, 7.2, 9.4), (13.8, 7.8, 12.3), p["dark_steel"], bevel=0.1)
    m.pipe("stack", [(12.8, 11.4, 14.5), (12.8, 11.4, 16.3)], 0.6, p["heat"])
    m.cyl("rain_cap", (12.8, 11.4, 16.4), 0.9, 0.25, p["dark_steel"], rot=(12, 0, 0))
    m.pipe("fuel_line", [(4.2, 9.5, 2.5), (4.2, 9.5, 5.5), (5.0, 9.5, 6.0)], 0.22, p["rubber"])
    # alternator
    m.box("alt_feet", (5, 11, 2.5), (11, 15, 3.4), p["dark_steel"])
    m.cyl("alternator", (8, 13.1, 6.5), 3.3, 5.0, p["yellow"], axis="Y")
    m.cyl("alt_bell", (8, 15.7, 6.5), 2.8, 0.6, p["cast_iron"], axis="Y")
    for i in range(5):
        m.box(f"alt_vent{i}", (6.0 + i * 0.9, 15.95, 5.0), (6.4 + i * 0.9, 16.05, 8.0), p["black"], bevel=0)
    m.box("terminal_box", (10.8, 11.4, 7.2), (13.2, 14.2, 10.2), p["yellow"], bevel=0.3)
    m.cyl("cable_gland", (13.5, 12.8, 8.2), 0.5, 0.8, p["black"], axis="X")
    # radiator + fan
    m.box("rad_frame", (2, 1, 3), (14, 2.6, 14.6), p["dark_steel"], bevel=0.3)
    m.box("rad_core", (2.8, 0.8, 3.8), (13.2, 1.3, 13.8), p["cast_iron"], bevel=0)
    for i in range(26):
        m.box(f"rad_fin{i}", (2.95 + i * 0.4, 0.7, 3.9), (3.05 + i * 0.4, 0.8, 13.7), p["alu"], bevel=0)
    m.box("rad_top_tank", (3, 1.1, 14.6), (13, 2.4, 15.3), p["black"])
    m.cyl("rad_cap", (8, 1.75, 15.6), 0.5, 0.6, p["brass"], seg=16)
    m.pipe("top_hose", [(6, 2.6, 12.8), (6, 4.2, 10.6)], 0.55, p["rubber"], elbows=False)
    m.pipe("bottom_hose", [(10, 2.6, 4.6), (10, 4.2, 5.2)], 0.55, p["rubber"], elbows=False)
    m.ring("fan_shroud", (8, 3.1, 8.8), 5.9, 5.4, 1.3, p["dark_steel"], axis="Y")
    fan(m, "fan_spin", (8, 3.1, 8.8), 5.2, 6, p["black"], deg=35)
    # control panel on the left side
    m.box("panel_post", (1, 12, 2.5), (2, 13, 9.5), p["dark_steel"])
    m.box("panel", (0.6, 10.8, 9.2), (3.4, 14.8, 14.2), p["light_grey"], bevel=0.3)
    m.box("panel_screen", (0.45, 11.6, 11.6), (0.6, 14.0, 13.4), p["screen"], bevel=0)
    m.cyl("lamp_run", (0.5, 12.0, 10.5), 0.3, 0.3, p["lamp_green"], axis="X", seg=12, bevel=0)
    m.cyl("lamp_fault", (0.5, 13.0, 10.5), 0.3, 0.3, p["lamp_red"], axis="X", seg=12, bevel=0)
    m.cyl("estop", (0.45, 14.1, 10.1), 0.45, 0.5, p["red"], axis="X", seg=16)
    m.box("battery", (1.0, 3.5, 2.5), (3.8, 6.5, 5.0), p["black"])
    m.cyl("battery_pos", (1.7, 4.2, 5.2), 0.25, 0.4, p["red"], seg=8, bevel=0)


# ------------------------------------------------------------------ 2 biomass generator (boiler + steam engine)

def biomass_generator(m):
    p = m.p
    m.box("plinth", (0.3, 0.3, 0), (15.7, 15.7, 1.2), p["concrete"], bevel=0.2)
    m.cyl("boiler", (5, 9, 7.2), 4.3, 12, p["green"], seg=40)
    for i, z in enumerate((2.5, 7, 11.5)):
        m.ring(f"boiler_band{i}", (5, 9, z), 4.45, 4.25, 0.45, p["dark_steel"])
    m.sphere("boiler_crown", (5, 9, 13.2), 4.3, p["green"], scale=(1, 1, 0.35), half=True)
    m.cyl("chimney", (5, 9.6, 15.2), 0.9, 5.0, p["black"])
    m.cyl("chimney_cap", (5, 9.6, 17.8), 1.25, 0.3, p["black"])
    m.box("fire_door_frame", (2.8, 4.45, 1.8), (7.2, 5.1, 5.6), p["cast_iron"], bevel=0.3)
    m.box("fire_glow", (3.6, 4.25, 2.5), (6.4, 4.5, 4.8), p["fire"], bevel=0)
    m.cyl("door_handle", (6.8, 4.35, 3.7), 0.2, 1.6, p["steel"], seg=8)
    m.cyl("gauge", (5, 4.7, 10.2), 0.9, 0.4, p["brass"], axis="Y", seg=24)
    m.cyl("gauge_face", (5, 4.48, 10.2), 0.72, 0.1, p["white"], axis="Y", seg=24, bevel=0)
    m.cyl("safety_valve", (7.0, 9.0, 14.6), 0.4, 1.6, p["brass"], seg=12)
    m.cyl("sight_glass", (1.0, 8.0, 7.5), 0.25, 3.5, p["glass"], seg=12, bevel=0)
    m.cyl("hopper", (2.4, 2.6, 11.4), 1.0, 3.6, p["rust"], r2=2.3, seg=4, bevel=0.1, smooth=False, rot=(0, 0, 45))
    m.pipe("chute", [(2.4, 2.6, 9.6), (2.4, 2.6, 7.2), (3.6, 4.2, 6.2)], 0.65, p["rust"])
    # steam engine (horizontal single cylinder)
    m.box("engine_bed", (10, 2.6, 1.2), (15.4, 14.2, 2.6), p["cast_iron"], bevel=0.3)
    m.cyl("cylinder", (12.6, 4.9, 4.6), 1.9, 4.0, p["green"], axis="Y")
    m.cyl("cyl_head", (12.6, 2.75, 4.6), 2.1, 0.4, p["cast_iron"], axis="Y")
    m.box("steam_chest", (11.7, 3.4, 6.3), (13.5, 6.5, 7.3), p["green"], bevel=0.2)
    m.box("guide_top", (11.8, 6.9, 5.1), (13.4, 10.6, 5.4), p["steel"], bevel=0.05)
    m.box("guide_bottom", (11.8, 6.9, 3.8), (13.4, 10.6, 4.1), p["steel"], bevel=0.05)
    m.box("crosshead", (12.0, 8.2, 4.1), (13.2, 9.2, 5.1), p["brass"], bevel=0.1)
    m.box("crank_pedestal", (11.6, 10.5, 2.6), (13.6, 12.5, 7.0), p["cast_iron"], bevel=0.3)
    m.box("dynamo_stand", (8.9, 10.2, 1.2), (10.9, 12.8, 5.8), p["cast_iron"], bevel=0.3)
    m.cyl("dynamo", (9.9, 11.5, 7.5), 1.9, 2.0, p["blue"], axis="X")
    fw = pivot(m, "flywheel_spin", (14.8, 11.5, 7.5))
    m.ring("rim", (0, 0, 0), 4.8, 4.0, 1.0, p["cast_iron"], axis="X", parent=fw)
    m.cyl("hub", (0, 0, 0), 0.8, 1.4, p["steel"], axis="X", parent=fw)
    m.cyl("shaft", (-2.6, 0, 0), 0.45, 5.6, p["steel"], axis="X", parent=fw)
    m.cyl("crank_disc", (-2.2, 0, 0), 1.5, 0.5, p["cast_iron"], axis="X", parent=fw)
    m.cyl("crank_pin", (-2.6, 0, 1.0), 0.3, 0.8, p["steel"], axis="X", parent=fw, seg=10)
    for i in range(6):
        ob = m.mesh_obj(f"spoke{i}", _box_mesh(-0.25, -0.35, 0.6, 0.25, 0.35, 4.1), p["cast_iron"],
                        Vector((0, 0, 0)), fw)
        ob.rotation_euler = (math.radians(i * 60), 0, 0)
    spin(fw, "X", 12)
    m.pipe("steam_main", [(6.8, 10.4, 12.6), (12.6, 10.4, 12.6), (12.6, 4.9, 12.6), (12.6, 4.9, 7.3)], 0.55,
           p["insul"])
    m.ring("stop_valve_wheel", (12.6, 7.6, 13.9), 0.95, 0.75, 0.25, p["red"])
    m.cyl("stop_valve_stem", (12.6, 7.6, 13.3), 0.12, 1.2, p["steel"], seg=8, bevel=0)
    m.box("stop_valve", (12.0, 7.0, 12.0), (13.2, 8.2, 13.2), p["cast_iron"], bevel=0.2)


# ------------------------------------------------------------------ 3 geothermal generator

def geothermal_generator(m):
    p = m.p
    m.box("pad", (0.2, 0.2, 0), (15.8, 15.8, 1), p["concrete"], bevel=0.2)
    m.cyl("casing_head", (4, 4, 1.5), 2.0, 1.0, p["dark_steel"])
    for z0, z1, nm in ((2.0, 4.5, "master_lower"), (5.0, 7.3, "master_upper")):
        m.box(nm, (2.9, 2.9, z0), (5.1, 5.1, z1), p["red"], bevel=0.4)
        m.flange(nm + "_flange", (4, 4, z0 + 0.1), 1.8, "Z", p["red"])
        m.cyl(nm + "_stem", (4, 2.3, (z0 + z1) / 2), 0.15, 1.4, p["steel"], axis="Y", seg=8, bevel=0)
        m.ring(nm + "_wheel", (4, 1.55, (z0 + z1) / 2), 1.3, 1.08, 0.25, p["dark_steel"], axis="Y")
    m.box("tee", (3.0, 3.0, 7.8), (5.0, 5.0, 9.8), p["red"], bevel=0.3)
    m.box("wing_valve", (0.9, 3.2, 8.1), (3.0, 4.8, 9.5), p["red"], bevel=0.3)
    m.ring("wing_wheel", (0.55, 4.0, 8.8), 1.15, 0.95, 0.25, p["dark_steel"], axis="X")
    m.cyl("wing_stem", (0.7, 4.0, 8.8), 0.15, 0.6, p["steel"], axis="X", seg=8, bevel=0)
    for k in range(2):
        m.box(f"wing_spoke{k}", (0.45, 3.0 if k == 0 else 3.9, 7.8 if k else 8.7),
              (0.65, 5.0 if k == 0 else 4.1, 9.8 if k else 8.9), p["dark_steel"], bevel=0)
    m.cyl("tree_cap", (4, 4, 10.5), 1.0, 1.4, p["red"])
    m.cyl("whp_gauge", (4, 3.6, 11.9), 0.7, 0.35, p["brass"], axis="Y", seg=20)
    m.cyl("whp_face", (4, 3.4, 11.9), 0.55, 0.1, p["white"], axis="Y", seg=20, bevel=0)
    m.pipe("flowline", [(4, 5, 8.8), (4, 9.2, 8.8)], 0.6, p["insul"])
    # separator
    m.cyl("sep_skirt", (4, 11.8, 1.6), 2.2, 1.2, p["dark_steel"])
    m.cyl("separator", (4, 11.8, 6.6), 2.6, 9.0, p["alu"], seg=40)
    m.sphere("sep_head", (4, 11.8, 11.1), 2.6, p["alu"], scale=(1, 1, 0.5), half=True)
    for i, z in enumerate((4, 7, 10)):
        m.ring(f"sep_band{i}", (4, 11.8, z), 2.68, 2.5, 0.3, p["steel"])
    m.pipe("vent", [(2.6, 11.8, 12.0), (2.6, 11.8, 16.0)], 0.35, p["steel"])
    # turbine + generator along Y, right side
    m.box("turb_pedestal", (9.2, 2.4, 1), (13.8, 7.6, 2.8), p["cast_iron"], bevel=0.3)
    m.cyl("turbine", (11.5, 5, 5.6), 2.9, 6.0, p["grey"], r2=2.4, axis="Y")
    m.box("turb_joint", (8.4, 2.1, 5.4), (14.6, 7.9, 5.8), p["grey"], bevel=0.1)
    m.pipe("steam_line",
           [(4, 11.8, 12.2), (4, 11.8, 13.6), (11.5, 11.8, 13.6), (11.5, 5, 13.6), (11.5, 5, 8.3)], 0.55, p["alu"])
    m.box("control_valve", (10.8, 4.3, 10.3), (12.2, 5.7, 11.7), p["red"], bevel=0.2)
    m.cyl("valve_actuator", (11.5, 3.65, 11.0), 0.9, 1.4, p["light_grey"], axis="Y", seg=20)
    cp = pivot(m, "coupling_spin", (11.5, 9.0, 5.6))
    m.cyl("coupling", (0, 0, 0), 1.6, 1.0, p["steel"], axis="Y", parent=cp)
    m.cyl("shaft", (0, 0, 0), 0.5, 3.0, p["steel"], axis="Y", parent=cp)
    for i in range(6):
        a = 2 * math.pi * i / 6
        m.cyl(f"cbolt{i}", (1.15 * math.cos(a), 0, 1.15 * math.sin(a)), 0.16, 1.4, p["dark_steel"], axis="Y",
              seg=6, bevel=0, smooth=False, parent=cp)
    spin(cp, "Y", 30)
    m.box("gen_feet", (9, 10, 1), (14, 15.2, 2.6), p["cast_iron"], bevel=0.3)
    m.cyl("generator", (11.5, 12.6, 5.6), 3.2, 5.6, p["blue"], axis="Y")
    for i in range(6):
        m.ring(f"gen_rib{i}", (11.5, 10.4 + i * 0.9, 5.6), 3.38, 3.1, 0.22, p["blue"], axis="Y", bevel=0)
    m.box("gen_terminal", (10.2, 11.4, 8.5), (12.8, 14.0, 10.0), p["blue"], bevel=0.3)


# ------------------------------------------------------------------ 4 micro-hydro turbine (Pelton)

def micro_hydro_turbine(m):
    p = m.p
    m.box("frame", (0.5, 0.5, 0), (15.5, 15.5, 1.2), p["dark_steel"], bevel=0.2)
    m.box("casing", (1.5, 3.0, 1.2), (10.4, 13.0, 7.4), p["blue"], bevel=0.6)
    m.box("casing_lip", (1.3, 2.8, 7.2), (10.6, 13.2, 7.6), p["dark_steel"], bevel=0.1)
    rp = pivot(m, "runner_spin", (6, 8, 8.4))
    m.cyl("disc", (0, 0, 0), 3.1, 0.8, p["steel"], axis="X", parent=rp)
    m.cyl("hub", (0, 0, 0), 0.9, 2.2, p["steel"], axis="X", parent=rp)
    m.cyl("shaft", (2.4, 0, 0), 0.5, 4.8, p["steel"], axis="X", parent=rp)
    for i in range(18):
        a = 2 * math.pi * i / 18
        ob = m.sphere(f"bucket{i}", (0, -3.7 * math.sin(a), 3.7 * math.cos(a)), 1.0, p["brass"],
                      scale=(1.0, 0.5, 0.85), seg=12, parent=rp)
        ob.rotation_euler = (a + math.radians(18), 0, 0)
    spin(rp, "X", 25)
    m.pipe("penstock", [(6, 16.2, 4.8), (6, 10.6, 4.8)], 1.2, p["blue"], elbows=False)
    m.flange("penstock_flange", (6, 15.4, 4.8), 1.9, "Y", p["blue"])
    m.cyl("nozzle", (6, 10.0, 4.8), 1.2, 1.2, p["steel"], r2=0.5, axis="Y")
    m.box("inlet_valve", (4.7, 13.4, 3.5), (7.3, 14.6, 6.2), p["red"], bevel=0.3)
    m.cyl("spear_stem", (6, 14.0, 7.0), 0.15, 1.8, p["steel"], seg=8, bevel=0)
    m.ring("spear_wheel", (6, 14.0, 7.9), 1.2, 1.0, 0.25, p["dark_steel"])
    m.box("bearing", (9.6, 7.1, 7.4), (10.6, 8.9, 8.9), p["cast_iron"], bevel=0.2)
    m.box("gen_feet", (10.8, 5.5, 1.2), (15.3, 10.5, 5.9), p["cast_iron"], bevel=0.3)
    m.cyl("generator", (13.1, 8, 8.4), 2.6, 4.8, p["blue"], axis="X")
    for i in range(5):
        m.ring(f"gen_rib{i}", (11.3 + i * 0.9, 8, 8.4), 2.75, 2.5, 0.2, p["blue"], axis="X", bevel=0)
    m.box("gen_terminal", (12.0, 6.8, 10.8), (14.2, 9.2, 12.0), p["blue"], bevel=0.2)
    m.box("tailrace", (2.5, 0.0, 0.2), (9.4, 3.0, 1.2), p["cast_iron"], bevel=0.1)


# ------------------------------------------------------------------ 5 small wind turbine

def wind_turbine(m):
    p = m.p
    m.cyl("base_plate", (8, 9.5, 0.3), 2.2, 0.6, p["galv"], seg=24)
    for i in range(4):
        a = math.radians(45 + 90 * i)
        m.cyl(f"anchor{i}", (8 + 1.6 * math.cos(a), 9.5 + 1.6 * math.sin(a), 0.75), 0.2, 0.5, p["dark_steel"],
              seg=6, bevel=0)
    m.cyl("pole", (8, 9.5, 3.8), 1.0, 7.0, p["galv"], r2=0.8, seg=24)
    m.cyl("yaw_head", (8, 9.5, 7.3), 1.3, 0.9, p["galv"], seg=24)
    m.cyl("nacelle", (8, 7.2, 8.3), 2.1, 7.0, p["white"], r2=1.9, axis="Y", seg=32)
    m.sphere("nacelle_tail", (8, 10.6, 8.3), 1.95, p["white"], scale=(1, 1.4, 1), seg=24)
    m.box("vent_slot", (6.0, 6.0, 9.9), (10.0, 8.0, 10.5), p["dark_steel"], bevel=0.2)
    m.cyl("tail_boom", (8, 13.6, 8.8), 0.42, 5.0, p["galv"], axis="Y", seg=12)
    fin = m.mesh_obj("tail_fin", _box_mesh(-0.08, -1.6, -2.0, 0.08, 1.6, 4.5), p["white"],
                     Vector((8, 15.6, 9.2)) * P)
    fin.rotation_euler = (math.radians(-12), 0, 0)
    rp = pivot(m, "rotor_spin", (8, 0.9, 8.3))
    m.sphere("spinner", (0, -0.6, 0), 1.6, p["white"], scale=(1, 1.35, 1), parent=rp)
    blade_ring(m, rp, 3, 0.9, lambda: blade_mesh(9.5, 1.9, 0.55, 18, 3, thick=0.16), p["white"], "blade")
    spin(rp, "Y", 12)


# ------------------------------------------------------------------ 6 wind tower section

def wind_tower(m):
    p = m.p
    m.cyl("shell", (8, 8, 8), 4.5, 16, p["white"], seg=48, bevel=0)
    m.ring("seam", (8, 8, 8), 4.56, 4.4, 0.15, p["light_grey"], seg=48, bevel=0)
    m.ring("flange", (8, 8, 0.4), 5.1, 4.4, 0.8, p["white"], seg=48, bevel=0.1)
    for i in range(20):
        a = 2 * math.pi * i / 20
        m.cyl(f"bolt{i}", (8 + 4.85 * math.cos(a), 8 + 4.85 * math.sin(a), 0.95), 0.14, 0.4, p["galv"], seg=6,
              bevel=0, smooth=False)


# ------------------------------------------------------------------ 7 large wind nacelle (utility scale)

def wind_nacelle(m):
    p = m.p
    for k in range(3):  # tower sections underneath, for context only
        t = m.cyl(f"context_tower{k}", (8, 8, -8 - 16 * k), 4.5, 16, p["white"], seg=48, bevel=0)
        t.hide_render = True
        t["kv_helper"] = True
    m.cyl("yaw_bearing", (8, 8, 0.6), 4.8, 1.2, p["dark_steel"], seg=48)
    m.box("bedplate", (3.2, 3.6, 1.2), (12.8, 15.4, 3.2), p["grey"], bevel=0.4)
    shell = m.box("nacelle_shell", (2.6, 3.2, 2.8), (13.4, 16.4, 12.4), p["white"], bevel=2.2)
    shell.modifiers["Bevel"].segments = max(2, LOD_BEVEL + 2)
    m.box("roof_hatch", (6.2, 9.0, 12.3), (9.8, 11.6, 12.6), p["light_grey"], bevel=0.2)
    m.box("cooler", (4.4, 12.6, 12.4), (11.6, 16.0, 14.0), p["light_grey"], bevel=0.3)
    for i in range(10):
        m.box(f"cooler_fin{i}", (4.6 + i * 0.7, 12.4, 12.6), (4.8 + i * 0.7, 12.6, 13.8), p["dark_steel"],
              bevel=0)
    m.cyl("met_mast", (9.8, 14.3, 15.0), 0.15, 2.4, p["galv"], seg=8, bevel=0)
    m.box("met_bar", (6.6, 14.15, 16.1), (12.4, 14.45, 16.35), p["galv"], bevel=0)
    m.cyl("vane_post", (7.0, 14.3, 16.8), 0.1, 1.0, p["galv"], seg=8, bevel=0)
    m.box("vane_fin", (6.95, 14.3, 16.9), (7.05, 16.0, 17.8), p["white"], bevel=0)
    an = pivot(m, "anemometer_spin", (12.0, 14.3, 16.9))
    m.cyl("cup_hub", (0, 0, 0), 0.25, 0.4, p["galv"], seg=12, bevel=0, parent=an)
    for i in range(3):
        a = 2 * math.pi * i / 3
        arm = m.mesh_obj(f"cup_arm{i}", _box_mesh(0, -0.05, -0.05, 1.2, 0.05, 0.05), p["galv"],
                         Vector((0, 0, 0)), an)
        arm.rotation_euler = (0, 0, a)
        cup = m.sphere(f"cup{i}", (1.3 * math.cos(a), 1.3 * math.sin(a), 0), 0.35, p["white"], seg=12,
                       half=True, parent=an)
        cup.rotation_euler = (math.radians(90), 0, a)
    spin(an, "Z", 20)
    m.lamp = m.cyl("aviation_light", (6.0, 15.0, 14.3), 0.3, 0.5, p["lamp_red"], seg=12, bevel=0)
    rp = pivot(m, "rotor_spin", (8, 1.8, 7.6))
    m.sphere("spinner", (0, -1.2, 0), 3.3, p["white"], scale=(1, 1.3, 1), seg=32, parent=rp)
    m.cyl("hub_ring", (0, 0.6, 0), 3.2, 1.4, p["light_grey"], axis="Y", parent=rp)
    blade_ring(m, rp, 3, 2.4, lambda: blade_mesh(46, 3.4, 0.7, 14, 0, thick=0.2, sections=20), p["white"],
               "blade")
    spin(rp, "Y", 3)


# ------------------------------------------------------------------ 8 gas turbine package (3 x 4 x 3)

def gas_turbine(m):
    p = m.p
    m.box("skid", (0.5, 0.5, 0), (47.5, 63.5, 3.5), p["dark_steel"], bevel=0.4)
    # fuel gas skid (fuel intake, bottom front middle)
    m.box("fuel_skid", (15, 0.8, 3.5), (33, 9, 6), p["grey"], bevel=0.3)
    m.pipe("fuel_header", [(17, 5, 7), (31, 5, 7)], 0.8, p["hazard"])
    for i, x in enumerate((19, 24, 29)):
        m.box(f"fuel_valve{i}", (x - 1.1, 3.9, 6.0), (x + 1.1, 6.1, 9.0), p["red"], bevel=0.2)
        m.cyl(f"fuel_actuator{i}", (x, 5, 9.7), 0.9, 1.6, p["light_grey"], seg=16)
    m.pipe("fuel_riser", [(31, 5, 7), (40, 5, 7), (40, 30, 7), (40, 30, 24)], 0.8, p["hazard"])
    # control cabinet (controller, front middle)
    m.box("cabinet", (17, 0.8, 16), (31, 6.0, 32), p["light_grey"], bevel=0.4)
    m.box("cab_screen", (19, 0.6, 24), (29, 0.85, 30), p["screen"], bevel=0)
    for i, mt in enumerate(("lamp_green", "lamp_green", "lamp_red")):
        m.cyl(f"cab_lamp{i}", (20 + i * 2, 0.6, 21.5), 0.5, 0.4, p[mt], axis="Y", seg=12, bevel=0)
    m.cyl("cab_estop", (28, 0.5, 21.0), 0.9, 0.8, p["red"], axis="Y", seg=20)
    # inlet plenum + filter house on top front
    m.box("plenum", (11, 6, 9), (37, 15, 39), p["light_grey"], bevel=0.5)
    m.box("inlet_duct", (15, 6, 39), (33, 14, 41), p["light_grey"], bevel=0.3)
    m.box("filter_house", (4, 1, 41), (44, 30, 48), p["light_grey"], bevel=0.5)
    for i in range(3):
        h = m.box(f"weather_hood{i}", (5, -0.6, 41.6 + i * 2.1), (43, 1.4, 42.3 + i * 2.1), p["grey"], bevel=0.1)
        h.rotation_euler = (math.radians(-25), 0, 0)
    for i in range(6):
        m.box(f"filter_rib{i}", (4.2 + i * 7.9, 0.8, 41), (4.8 + i * 7.9, 1.2, 48), p["grey"], bevel=0)
    # gas generator: compressor -> combustors -> turbine -> exhaust
    m.cyl("compressor", (24, 22.5, 24), 9.0, 15, p["grey"], r2=7.2, axis="Y", seg=48)
    m.box("compressor_joint", (14.6, 15, 23.6), (33.4, 30, 24.4), p["grey"], bevel=0.1)
    for i in range(5):
        m.ring(f"comp_flange{i}", (24, 16 + i * 3.4, 24), 9.4 - i * 0.4, 8.4 - i * 0.4, 0.6, p["dark_steel"],
               axis="Y", seg=48, bevel=0.1)
    m.cyl("combustor_casing", (24, 33, 24), 8.6, 6, p["heat"], axis="Y", seg=48)
    m.ring("fuel_manifold", (24, 30.6, 24), 12.2, 11.4, 0.9, p["hazard"], axis="Y", seg=48)
    for i in range(10):
        a = 2 * math.pi * i / 10
        c = Vector((24 + 10.2 * math.cos(a), 32.6, 24 + 10.2 * math.sin(a)))
        if c.z < 6:
            continue
        m.cyl(f"can{i}", c, 1.5, 6.4, p["heat"], axis="Y", seg=20)
        m.pipe(f"can_feed{i}", [c + Vector((0, -2.5, 0)), (24 + 11.8 * math.cos(a), 30.6, 24 + 11.8 * math.sin(a))],
               0.25, p["hazard"], elbows=False)
    m.cyl("turbine", (24, 42, 24), 8.0, 12, p["heat"], r2=9.6, axis="Y", seg=48)
    m.ring("turbine_flange", (24, 48, 24), 10.2, 9.4, 0.8, p["dark_steel"], axis="Y", seg=48)
    m.cyl("diffuser", (24, 51.5, 24), 9.6, 7, p["heat"], r2=11.5, axis="Y", seg=48)
    for i, y in enumerate((19, 28, 37, 44)):
        m.box(f"support{i}", (21, y - 1, 3.5), (27, y + 1, 15.5), p["dark_steel"], bevel=0.3)
    # exhaust collector + stack (back)
    m.box("exhaust_collector", (13, 54.5, 10), (35, 63, 38), p["heat"], bevel=0.8)
    m.cyl("exhaust_stack", (24, 58.5, 44), 5.0, 12, p["dark_steel"], seg=40)
    m.ring("stack_lip", (24, 58.5, 50.2), 5.5, 4.6, 0.6, p["dark_steel"], seg=40)
    # generator terminal (back middle): bushings out of a terminal box
    m.box("terminal_box", (17, 62.5, 17), (31, 64.6, 31), p["red"], bevel=0.3)
    for i, x in enumerate((20, 24, 28)):
        m.cyl(f"bushing{i}_core", (x, 66.0, 27), 0.55, 3.4, p["porcelain"], axis="Y", seg=16, bevel=0.1)
        for k in range(4):
            m.cyl(f"bushing{i}_{k}", (x, 65.0 + k * 0.7, 27), 0.9 - 0.08 * k, 0.4, p["porcelain"], axis="Y",
                  seg=16, bevel=0.1)
        m.cyl(f"bush_stud{i}", (x, 67.9, 27), 0.3, 0.8, p["copper"], axis="Y", seg=10, bevel=0)
    # lube oil fin-fan cooler on the turbine section roof
    m.box("cooler_frame", (6, 32, 40), (42, 52, 43), p["galv"], bevel=0.3)
    for i in range(4):
        m.box(f"cooler_leg{i}", (6 + (i % 2) * 34, 32 + (i // 2) * 18, 30), (8 + (i % 2) * 34, 34 + (i // 2) * 18,
                                                                              40), p["galv"], bevel=0.2)
    for i, x in enumerate((15, 33)):
        m.ring(f"fan_ring{i}", (x, 42, 43.6), 8.0, 7.4, 1.4, p["galv"])
        fan(m, f"cooler_fan{i}_spin", (x, 42, 43.8), 7.2, 5, p["dark_steel"], axis_spin="Z", pitch=25, deg=20)
    # handrail along the left walkway
    for i in range(5):
        m.cyl(f"rail_post{i}", (2, 6 + i * 13, 8.5), 0.25, 10, p["hazard"], seg=8, bevel=0)
    m.pipe("rail_top", [(2, 6, 13.5), (2, 58, 13.5)], 0.25, p["hazard"], elbows=False)
    m.pipe("rail_mid", [(2, 6, 9.0), (2, 58, 9.0)], 0.2, p["hazard"], elbows=False)


# ------------------------------------------------------------------ 9 steam plant (3 x 5 x 3)

def steam_plant(m):
    p = m.p
    m.box("deck", (0.5, 48.5, 0), (47.5, 79.5, 2.2), p["concrete"], bevel=0.3)
    # Scotch fire-tube boiler
    for i, y in enumerate((8, 38)):
        m.box(f"saddle{i}", (8, y - 2, 0), (40, y + 2, 9), p["dark_steel"], bevel=0.3)
    m.cyl("boiler_shell", (24, 23, 25), 21, 44, p["insul"], axis="Y", seg=64, bevel=0.3)
    for i in range(6):
        m.ring(f"shell_band{i}", (24, 4 + i * 7.6, 25), 21.3, 20.8, 0.6, p["alu"], axis="Y", seg=64, bevel=0)
    m.cyl("front_plate", (24, 0.9, 25), 21.2, 0.8, p["cast_iron"], axis="Y", seg=64)
    m.cyl("rear_plate", (24, 45.1, 25), 21.2, 0.8, p["cast_iron"], axis="Y", seg=64)
    m.box("firebox_door", (16, 0.0, 6), (32, 0.6, 16), p["cast_iron"], bevel=0.3)
    m.box("firebox_glow", (18.5, -0.15, 8), (29.5, 0.1, 13.5), p["fire"], bevel=0)
    m.cyl("burner", (24, -1.2, 11), 2.6, 2.4, p["red"], axis="Y")
    m.box("burner_fan", (20, -5, 4), (28, -1.5, 10), p["red"], bevel=0.4)
    # front instruments (controller face)
    m.cyl("pressure_gauge", (17, 0.2, 30), 2.4, 0.8, p["brass"], axis="Y")
    m.cyl("pressure_face", (17, -0.25, 30), 2.0, 0.2, p["white"], axis="Y", bevel=0)
    for i, x in enumerate((29, 33)):
        m.cyl(f"gauge_glass{i}", (x, 0.0, 28), 0.6, 9, p["glass"], seg=16, bevel=0)
        m.box(f"gauge_cock_top{i}", (x - 0.9, -0.6, 32.3), (x + 0.9, 0.9, 33.6), p["brass"], bevel=0.2)
        m.box(f"gauge_cock_bot{i}", (x - 0.9, -0.6, 22.4), (x + 0.9, 0.9, 23.7), p["brass"], bevel=0.2)
    m.box("control_panel", (5, -0.4, 18), (13, 1.0, 34), p["light_grey"], bevel=0.3)
    m.box("control_screen", (6, -0.6, 27), (12, -0.35, 32), p["screen"], bevel=0)
    # top fittings
    m.cyl("steam_dome", (24, 30, 46.5), 3.2, 4.0, p["insul"], seg=32)
    for i, x in enumerate((19, 29)):
        m.cyl(f"safety_valve{i}", (x, 18, 47.5), 0.9, 3.0, p["brass"], seg=16)
        m.cyl(f"safety_vent{i}", (x, 18, 51.0), 0.5, 4.0, p["steel"], seg=12, bevel=0)
    m.cyl("chimney", (36, 40, 50), 3.0, 14, p["black"], seg=32)
    m.cyl("chimney_cap", (36, 40, 57.2), 3.6, 0.5, p["black"], seg=32)
    # feed water pump (water intake, bottom left of row 3)
    m.box("pump_skid", (1, 32, 0), (14, 47, 1.5), p["dark_steel"], bevel=0.2)
    m.cyl("pump_motor", (7.5, 43.2, 6.0), 3.0, 6.0, p["blue"], axis="Y")
    m.box("motor_feet", (5, 41, 1.5), (10, 45.5, 3.4), p["dark_steel"], bevel=0.2)
    cp = pivot(m, "pump_coupling_spin", (7.5, 39.0, 6.0))
    m.cyl("pump_coupling", (0, 0, 0), 1.5, 1.4, p["orange"], axis="Y", parent=cp)
    m.cyl("pump_shaft", (0, 0, 0), 0.45, 3.0, p["steel"], axis="Y", parent=cp)
    spin(cp, "Y", 30)
    m.cyl("pump_volute", (7.5, 35.5, 6.0), 3.0, 2.6, p["blue"], axis="Y")
    m.pipe("pump_suction", [(7.5, 33.5, 6.0), (7.5, 32.0, 6.0), (1.0, 32.0, 6.0)], 1.0, p["blue"])
    m.pipe("feed_line", [(7.5, 35.5, 9.0), (7.5, 35.5, 14.0), (7.5, 30, 14.0), (9.0, 30, 14.0)], 0.8,
           p["blue"])
    # steam turbine + generator along X on the deck
    m.box("turb_pedestal", (4, 58, 2.2), (25, 70, 9), p["cast_iron"], bevel=0.4)
    m.cyl("turbine", (14, 64, 18), 9.0, 22, p["grey"], r2=11.0, axis="X", seg=48)
    m.box("turb_joint", (3, 52.6, 17.6), (25, 75.4, 18.4), p["grey"], bevel=0.1)
    for i in range(4):
        m.cyl(f"turb_bolt_row{i}", (5 + i * 6, 53.4, 18.8), 0.5, 0.8, p["dark_steel"], seg=8, bevel=0)
    m.box("condenser", (5, 52, 2.2), (24, 76, 7.5), p["grey"], bevel=0.4)
    m.pipe("main_steam", [(24, 30, 48.5), (24, 30, 51), (24, 56, 51), (10, 56, 51), (10, 56, 30), (10, 62, 27)],
           2.0, p["insul"])
    m.box("stop_valve", (7.6, 53.6, 38), (12.4, 58.4, 43), p["red"], bevel=0.4)
    m.cyl("stop_valve_stem", (10, 56, 45.0), 0.3, 4, p["steel"], seg=8, bevel=0)
    m.ring("stop_valve_wheel", (10, 56, 47.0), 2.4, 2.0, 0.5, p["dark_steel"])
    m.box("bearing_a", (24.5, 60, 2.2), (27.5, 68, 14), p["cast_iron"], bevel=0.3)
    cp = pivot(m, "coupling_spin", (27.0, 64, 18))
    m.cyl("coupling", (0, 0, 0), 3.0, 1.6, p["steel"], axis="X", parent=cp)
    m.cyl("shaft", (0, 0, 0), 1.0, 5.0, p["steel"], axis="X", parent=cp)
    for i in range(8):
        a = 2 * math.pi * i / 8
        m.cyl(f"cbolt{i}", (0, 2.2 * math.cos(a), 2.2 * math.sin(a)), 0.3, 2.0, p["dark_steel"], axis="X", seg=6,
              bevel=0, smooth=False, parent=cp)
    spin(cp, "X", 30)
    m.box("gen_pedestal", (29, 56, 2.2), (46, 72, 8), p["cast_iron"], bevel=0.4)
    m.cyl("generator", (37.5, 64, 18), 10.0, 17, p["green"], axis="X", seg=48)
    for i in range(7):
        m.ring(f"gen_rib{i}", (30 + i * 2.5, 64, 18), 10.3, 9.8, 0.5, p["green"], axis="X", seg=48, bevel=0)
    m.cyl("exciter", (47.0, 64, 18), 4.0, 2.0, p["green"], axis="X")
    m.box("gen_terminal", (31, 72, 20), (44, 79.6, 30), p["red"], bevel=0.3)
    for i, x in enumerate((34, 37.5, 41)):
        m.cyl(f"bushing{i}", (x, 81.0, 26), 0.9, 2.8, p["porcelain"], axis="Y", seg=16)
        m.cyl(f"bush_stud{i}", (x, 82.8, 26), 0.3, 1.0, p["copper"], axis="Y", seg=10, bevel=0)


# ------------------------------------------------------------------ 10 hydro plant (3 x 3 x 3, horizontal Francis)

def hydro_plant(m):
    p = m.p
    m.box("floor", (0, 0, 0), (48, 48, 4), p["concrete"], bevel=0.3)
    m.box("tailrace_pit", (17, 4, 3.9), (31, 17, 4.1), p["black"], bevel=0)
    # spiral casing in the XZ plane at y = 20, inlet at the right going down (clockwise)
    cx, cy, cz = 24, 20, 24
    steps = 22
    prev = None
    for k in range(steps + 1):
        f = k / steps
        th = -math.radians(330 * f)
        R = 14 - 4 * f
        r = 6 * (1 - f) + 1.6
        pt = Vector((cx + R * math.cos(th), cy, cz + R * math.sin(th)))
        if prev is not None:
            m.pipe(f"spiral{k}", [prev[0], pt], (prev[1] + r) / 2, p["blue"], seg=24, elbows=False)
            m.sphere(f"spiral_j{k}", pt, r, p["blue"], seg=20)
        prev = (pt, r)
    m.cyl("stay_ring", (cx, cy, cz), 8.5, 3.2, p["blue"], axis="Y", seg=48)
    m.ring("gate_ring", (cx, cy - 2.2, cz), 8.0, 4.2, 1.0, p["dark_steel"], axis="Y", seg=48)
    for i in range(16):
        a = 2 * math.pi * i / 16
        m.cyl(f"gate_pin{i}", (cx + 6.6 * math.cos(a), cy - 2.9, cz + 6.6 * math.sin(a)), 0.35, 0.8,
              p["steel"], axis="Y", seg=8, bevel=0)
    m.cyl("servomotor_a", (cx - 9, cy - 4, cz + 9), 1.2, 7, p["yellow"], axis="X", seg=16)
    m.cyl("servomotor_b", (cx + 9, cy - 4, cz - 9), 1.2, 7, p["yellow"], axis="X", seg=16)
    # penstock from the top intake, down the right side into the casing
    m.pipe("penstock", [(24, 20, 50), (24, 20, 45), (38, 20, 45), (38, 20, 25)], 5.0, p["blue"], seg=32)
    m.flange("penstock_flange", (24, 20, 47.5), 6.2, "Z", p["blue"], bolts=12, thick=0.8)
    m.flange("inlet_flange", (38, 20, 33), 6.2, "Z", p["blue"], bolts=12, thick=0.8)
    m.box("inlet_valve", (33, 15, 36.5), (43, 25, 40.5), p["red"], bevel=0.5)
    m.cyl("valve_actuator", (44.5, 20, 38.5), 1.8, 4, p["yellow"], axis="X", seg=20)
    # draft tube: out the front of the runner, elbow down into the floor
    m.cyl("draft_cone", (cx, 12.5, cz), 4.6, 3.0, p["dark_steel"], r2=5.2, axis="Y", seg=32)
    m.pipe("draft_tube", [(cx, 11, cz), (cx, 11, 4.2)], 5.2, p["dark_steel"], seg=32)
    m.sphere("draft_elbow", (cx, 11, cz), 5.2, p["dark_steel"], seg=32)
    # governor cabinet (controller, front middle)
    m.box("governor", (17, 0.6, 17), (31, 5.4, 33), p["light_grey"], bevel=0.4)
    m.box("gov_screen", (19, 0.4, 25), (29, 0.65, 31), p["screen"], bevel=0)
    m.cyl("gov_lamp_run", (20, 0.45, 22), 0.5, 0.4, p["lamp_green"], axis="Y", seg=12, bevel=0)
    m.cyl("gov_lamp_trip", (22, 0.45, 22), 0.5, 0.4, p["lamp_red"], axis="Y", seg=12, bevel=0)
    m.cyl("gov_estop", (28, 0.35, 21), 0.9, 0.8, p["red"], axis="Y", seg=20)
    # shaft, coupling and generator
    m.box("bearing", (19, 26, 4), (29, 30, 19.5), p["cast_iron"], bevel=0.4)
    sp = pivot(m, "shaft_spin", (cx, 28.5, cz))
    m.cyl("shaft", (0, 0, 0), 1.6, 7, p["steel"], axis="Y", parent=sp)
    m.cyl("coupling", (0, 1.8, 0), 3.4, 1.6, p["steel"], axis="Y", parent=sp)
    for i in range(10):
        a = 2 * math.pi * i / 10
        m.cyl(f"cbolt{i}", (2.6 * math.cos(a), 1.8, 2.6 * math.sin(a)), 0.3, 2.0, p["dark_steel"], axis="Y",
              seg=6, bevel=0, smooth=False, parent=sp)
    spin(sp, "Y", 8)
    m.box("gen_pedestal", (12, 31, 4), (36, 46, 12), p["concrete"], bevel=0.3)
    m.cyl("generator", (cx, 38.5, cz), 12.5, 15, p["green"], axis="Y", seg=64)
    for i in range(6):
        m.ring(f"gen_rib{i}", (cx, 32.5 + i * 2.4, cz), 12.9, 12.3, 0.6, p["green"], axis="Y", seg=64, bevel=0)
    m.cyl("gen_endcap", (cx, 46.2, cz), 9.0, 1.4, p["green"], axis="Y", seg=48)
    m.box("gen_terminal", (17, 46.6, 15), (31, 48.6, 21), p["red"], bevel=0.3)
    for i, x in enumerate((20, 24, 28)):
        m.cyl(f"bushing{i}", (x, 49.6, 18), 0.9, 2.2, p["porcelain"], axis="Y", seg=16)
    m.box("cooler_a", (9, 33, 30), (13, 44, 36), p["grey"], bevel=0.3)
    m.box("cooler_b", (35, 33, 30), (39, 44, 36), p["grey"], bevel=0.3)


# ------------------------------------------------------------------ build + show

ITEMS = [
    # (name, builder, origin (blocks), size (blocks), label)
    ("diesel_generator", diesel_generator, (0, 0, 0), (1, 1, 1), "Diesel generator"),
    ("biomass_generator", biomass_generator, (2.5, 0, 0), (1, 1, 1), "Biomass generator"),
    ("geothermal_generator", geothermal_generator, (5, 0, 0), (1, 1, 1), "Geothermal generator"),
    ("micro_hydro_turbine", micro_hydro_turbine, (7.5, 0, 0), (1, 1, 1), "Micro-hydro turbine"),
    ("wind_turbine", wind_turbine, (10, 0, 0), (1, 1, 1), "Wind turbine (small)"),
    ("wind_tower", wind_tower, (12.5, 0, 0), (1, 1, 1), "Wind tower"),
    ("wind_nacelle", wind_nacelle, (17.5, 0.5, 3), (1, 1, 1), "Wind nacelle (large)"),
    ("gas_turbine", gas_turbine, (0, 4, 0), (3, 4, 3), "Gas turbine (formed)"),
    ("steam_plant", steam_plant, (5, 4, 0), (3, 5, 3), "Steam plant (formed)"),
    ("hydro_plant", hydro_plant, (10.5, 4, 0), (3, 3, 3), "Hydro plant (formed)"),
]

sc, root, ground = fresh_scene("KiloVolt batch 1 - generators")
built = []
for name, fn, origin, size, text in ITEMS:
    m = Model(name, origin, root, size)
    fn(m)
    m.label(text, size[2] * 16 + (56 if name == "wind_nacelle" else 0))
    built.append((name, len(m.coll.objects)))
show(sc, ground, (21, 10))
print(built)
