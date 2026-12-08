# Batch 12: fuel cell, pole-mounted recloser, drop-out fuse and fault passage indicator. Sent after kvlib.py.
#
# The recloser and drop-out fuse are in-line devices (power flows along -Y -> +Y, cables enter the front and back);
# their open pose is frame 61 (the recloser's handle and flag, the fuse carrier swung down), closed is frame 1. The
# fault indicator is drawn standing on what it clips to (shining up); its LED is a "glow_" part.
import math


def fuel_cell(m):
    p = m.p
    m.box("plinth", (1.0, 1.0, 0.0), (15.0, 15.0, 1.2), p["dark_steel"], bevel=0.2)
    m.box("cabinet", (1.5, 2.0, 1.0), (14.5, 15.0, 13.0), p["white"], bevel=0.5)
    m.box("roof", (1.2, 1.7, 12.8), (14.8, 15.3, 13.8), p["light_grey"], bevel=0.3)
    m.box("door_seam", (2.2, 1.85, 1.6), (13.8, 2.05, 12.4), p["light_grey"], bevel=0.05)
    for i in range(5):
        z = 2.6 + i * 0.9
        m.box(f"louvre{i}", (3.0, 1.55, z), (13.0, 2.0, z + 0.45), p["grey"], bevel=0.05)
    m.box("screen", (3.6, 1.75, 8.2), (8.8, 2.0, 11.0), p["screen"], bevel=0.05)
    m.cyl("status_lamp", (11.0, 1.8, 10.4), 0.45, 0.5, p["lamp_green"], axis="Y", seg=12, bevel=0)
    m.cyl("door_handle", (12.6, 1.7, 7.0), 0.3, 1.6, p["steel"], seg=8, bevel=0)
    m.box("h2_label", (9.6, 1.6, 7.6), (12.0, 1.9, 8.8), p["red"], bevel=0)
    # the stack, seen through a side window: blue end plates, cells between, tie rods
    m.box("side_window", (14.35, 5.0, 3.8), (14.75, 12.5, 10.6), p["glass"], bevel=0.05)
    m.box("stack_cells", (10.2, 6.6, 4.6), (14.3, 10.8, 9.6), p["graphite"], bevel=0.1)
    for y, nm in ((5.8, "front"), (10.8, "back")):
        m.box(f"stack_plate_{nm}", (10.0, y, 4.2), (14.35, y + 0.8, 10.0), p["blue"], bevel=0.15)
    for x in (10.6, 13.8):
        for z in (4.6, 9.6):
            m.cyl(f"tie_rod_{x}_{z}", (x, 8.7, z), 0.22, 6.0, p["steel"], axis="Y", seg=8, bevel=0)
    # hydrogen in on the west side (red: flammable gas), water out at the back
    m.pipe("h2_pipe", [(1.8, 9.0, 4.0), (0.7, 9.0, 4.0), (0.7, 9.0, 1.6)], 0.45, p["red"])
    m.cyl("h2_valve_body", (0.7, 9.0, 2.9), 0.65, 0.9, p["brass"], seg=12)
    m.cyl("h2_valve_wheel", (0.3, 9.0, 2.9), 0.9, 0.25, p["red"], axis="X", seg=16)
    m.pipe("water_pipe", [(8.0, 14.8, 2.4), (8.0, 15.7, 2.4), (8.0, 15.7, 1.1)], 0.4, p["light_grey"])
    # roof: exhaust vent and a cooling fan that turns while it runs
    m.cyl("vent", (11.5, 11.5, 14.5), 1.0, 1.6, p["galv"], seg=16)
    m.cyl("vent_cap", (11.5, 11.5, 15.45), 1.5, 0.35, p["galv"], seg=16)
    m.ring("fan_ring", (5.5, 8.5, 14.15), 3.0, 2.6, 0.9, p["dark_steel"], seg=32)
    axial_fan(m, "fan_spin", (5.5, 8.5, 14.1), 2.5, 5, p["grey"], axis="Z", deg=26)
    m.box("fan_guard_x", (2.6, 8.4, 14.55), (8.4, 8.6, 14.7), p["dark_steel"], bevel=0)
    m.box("fan_guard_y", (5.4, 5.6, 14.55), (5.6, 11.4, 14.7), p["dark_steel"], bevel=0)


def pole_recloser(m):
    p = m.p
    m.box("bracket", (3.0, 3.0, 0.0), (13.0, 13.0, 1.6), p["galv"], bevel=0.2)
    for x in (4.0, 12.0):
        m.box(f"bracket_leg{x}", (x - 0.6, 4.5, 1.4), (x + 0.6, 11.5, 3.0), p["galv"], bevel=0.1)
    m.box("tank", (3.4, 4.0, 2.8), (12.6, 12.0, 10.4), p["tx_grey"], bevel=1.0)
    m.box("tank_lid", (3.2, 3.8, 10.2), (12.8, 12.2, 11.0), p["tx_grey"], bevel=0.3)
    for i, y in enumerate((6.0, 10.0)):
        bushing(m, f"bushing{i}", (8.0, y, 10.8), 3.6, 0.55, 1.1, 4, p["polymer"])
    m.box("nameplate", (6.0, 3.85, 6.0), (10.0, 4.0, 8.0), p["steel"], bevel=0)
    # open / closed flag: red face shows when closed, green when open (it turns half a turn)
    fp = pivot(m, "flag_wobble", (5.0, 3.6, 8.8))
    m.box("flag_red", (-0.9, -0.15, -0.6), (0.9, 0.0, 0.6), p["lamp_red"], bevel=0, parent=fp)
    m.box("flag_green", (-0.9, 0.0, -0.6), (0.9, 0.15, 0.6), p["lamp_green"], bevel=0, parent=fp)
    m.cyl("flag_window", (5.0, 3.9, 8.8), 1.15, 0.3, p["dark_steel"], axis="Y", seg=16, bevel=0)
    wobble(fp, "Z", 90, 120, offset=math.radians(90), phase=-math.pi / 2)
    # yellow manual trip handle under the tank: up when closed, pulled down when open
    hp = pivot(m, "handle_wobble", (11.0, 3.6, 4.2))
    m.box("handle_arm", (-0.35, -0.6, -0.35), (0.35, 0.0, 2.6), p["hazard"], bevel=0.1, parent=hp)
    m.ring("handle_ring", (0, -0.3, 3.2), 0.9, 0.55, 0.35, p["hazard"], axis="Y", seg=16, parent=hp)
    wobble(hp, "Y", 45, 120, offset=math.radians(45), phase=-math.pi / 2)
    m.cyl("handle_boss", (11.0, 3.9, 4.2), 0.6, 0.5, p["dark_steel"], axis="Y", seg=12, bevel=0)


def dropout_fuse(m):
    p = m.p
    fiber = mat("fuse_tube_fibre", (0.36, 0.20, 0.08), 0.0, 0.45, clearcoat=0.4)
    m.box("crossarm_bracket", (6.0, 12.0, 0.0), (10.0, 16.0, 1.4), p["galv"], bevel=0.2)
    m.box("mount_plate", (6.6, 12.6, 1.2), (9.4, 13.6, 8.6), p["galv"], bevel=0.15)
    bushing(m, "insulator", (8.0, 10.6, 1.0), 12.4, 0.8, 1.6, 6, p["porcelain"], stud=False)
    m.box("insulator_clamp", (7.0, 10.0, 6.4), (9.0, 12.9, 7.4), p["galv"], bevel=0.1)
    # top and bottom contacts reaching forward from the insulator
    m.box("top_contact", (6.8, 4.2, 12.4), (9.2, 10.8, 13.4), p["copper"], bevel=0.2)
    m.box("top_hood", (6.6, 4.0, 13.2), (9.4, 6.2, 14.2), p["galv"], bevel=0.2)
    m.box("bottom_hinge", (6.8, 4.2, 2.4), (9.2, 10.8, 3.4), p["copper"], bevel=0.2)
    for nm, z in (("top", 12.9), ("bottom", 2.9)):
        m.cyl(f"{nm}_terminal", (8.0, 11.2, z), 0.6, 1.2, p["brass"], axis="Y", seg=12, bevel=0)
    # the fuse carrier: a fibre tube on the bottom hinge; when the link blows it swings down and forward
    cp = pivot(m, "carrier_wobble", (8.0, 5.2, 3.2))
    m.cyl("carrier_tube", (0, 0, 4.7), 0.9, 8.6, fiber, seg=16, parent=cp)
    m.cyl("carrier_ferrule_bottom", (0, 0, 0.6), 1.05, 1.2, p["brass"], seg=16, parent=cp)
    m.cyl("carrier_ferrule_top", (0, 0, 8.8), 1.05, 1.0, p["brass"], seg=16, parent=cp)
    m.ring("pull_ring", (0, -1.4, 9.0), 0.8, 0.5, 0.35, p["brass"], axis="Y", seg=16, parent=cp)
    m.box("pull_ring_arm", (-0.2, -1.2, 8.6), (0.2, -0.6, 9.2), p["brass"], bevel=0, parent=cp)
    wobble(cp, "X", 30, 120, offset=math.radians(30), phase=-math.pi / 2)


def fault_indicator(m):
    p = m.p
    m.box("clamp_jaw_a", (5.0, 6.0, 0.0), (11.0, 7.2, 2.4), p["galv"], bevel=0.2)
    m.box("clamp_jaw_b", (5.0, 8.8, 0.0), (11.0, 10.0, 2.4), p["galv"], bevel=0.2)
    m.box("clamp_spring", (7.4, 6.8, 1.6), (8.6, 9.2, 2.8), p["steel"], bevel=0.1)
    m.cyl("body", (8, 8, 4.4), 2.6, 3.6, p["black"], seg=24)
    m.cyl("body_band", (8, 8, 3.2), 2.7, 0.5, p["hazard"], seg=24, bevel=0)
    m.sphere("glow_led", (8, 8, 6.1), 1.8, p["lamp_red"], scale=(1, 1, 0.8), seg=20, half=True)
    m.ring("led_bezel", (8, 8, 6.2), 2.2, 1.75, 0.4, p["black"], seg=24, bevel=0)


ITEMS = [
    ("fuel_cell", fuel_cell, (0, 0, 0), "Fuel cell"),
    ("pole_recloser", pole_recloser, (2, 0, 0), "Recloser"),
    ("dropout_fuse", dropout_fuse, (4, 0, 0), "Drop-out fuse"),
    ("fault_indicator", fault_indicator, (6, 0, 0), "Fault indicator"),
]

sc, root, ground = fresh_scene("KiloVolt batch 12 - pole gear")
built = []
for name, fn, origin, text in ITEMS:
    m = Model(name, origin, root)
    fn(m)
    m.label(text, 16)
    built.append((name, len(m.coll.objects)))
show(sc, ground, (8, 2))
print(built)
