# Batch 7b: cable tray and catwalk as in-game pieces (sent after kvlib.py). The reviewed batch 7 tray and catwalk
# are straight runs; in game a route is a multipart (client blockstate) of pieces turned per side:
#   <route>_arm     on each side the route continues to (rungs across that half, so they always cross the cables)
#   <route>_edge    on each side it doesn't (a side rail / stringer), drawn for the north side
#   <route>_corner  between two sides it continues to (the post where two rails end)
#   catwalk         the deck, always drawn
#   <route>_<cable>_<slot>_<side>  a cable laid in lane <slot> on one arm, from that side to where the lanes meet
# Collections are prefixed rt_ (kvexport strips it) so they don't clash with batch 7's review models.
# Lane geometry mirrors CableRouteBlock.LANE: slot s runs at x = LANE[s] on the north/south arms and at
# z = LANE[s] on the east/west ones (Minecraft px), meeting at (LANE[s], LANE[s]).
import math

from mathutils import Vector

LANE = (3.5, 6.5, 9.5, 12.5)
# RouteCable -> (radius px, jacket, print); radii capped so neighbouring lanes (3 px apart) never overlap
ROUTE_CABLES = {"light": (0.9, "cable_grey", "black"), "standard": (1.2, "cable_black", "cable_white"),
                "heavy": (1.4, "cable_black", "hazard"), "mv": (1.45, "cable_red", "black")}
RUNG_Z = ((1.3, 2.7), (5.3, 6.7))  # Minecraft z of the two rungs on the north arm


def B(mx, my, mz):
    """Minecraft px -> Blender px (x mirrored, y/z swapped)."""
    return (16.0 - mx, mz, my)


def mbox(m, name, a, b, material, bevel=0.1):
    """Box given in Minecraft px."""
    pa, pb = B(*a), B(*b)
    m.box(name, tuple(min(pa[i], pb[i]) for i in range(3)), tuple(max(pa[i], pb[i]) for i in range(3)), material,
          bevel=bevel)


def rungs(m, y0, y1, sides=("north",)):
    for side in sides:
        for k, (z0, z1) in enumerate(RUNG_Z):
            if side == "north":
                mbox(m, f"rung_{side}{k}", (0.8, y0, z0), (15.2, y1, z1), m.p["galv"])
            else:  # south: turned half a turn
                mbox(m, f"rung_{side}{k}", (0.8, y0, 16 - z1), (15.2, y1, 16 - z0), m.p["galv"])


def tray_rail(m, side):
    """The north rail (turned for the inventory's east/west rails)."""
    p = m.p
    if side == "north":
        mbox(m, "rail", (0, 0, 0), (16, 4, 1), p["galv"], bevel=0.15)
        mbox(m, "rail_lip", (0, 3.6, -0.2), (16, 4, 1), p["galv"], bevel=0.05)
        for k in range(4):
            mbox(m, f"rail_slot{k}", (2.0 + k * 4, 1.5, -0.02), (3.4 + k * 4, 2.5, 1.02), p["black"], bevel=0)
    else:
        x0, x1, lip = (0, 1, -0.2) if side == "west" else (15, 16, 16.2)
        mbox(m, f"rail_{side}", (x0, 0, 0), (x1, 4, 16), p["galv"], bevel=0.15)
        mbox(m, f"rail_{side}_lip", (min(x0, lip), 3.6, 0), (max(x1, lip), 4, 16), p["galv"], bevel=0.05)
        for k in range(4):
            mbox(m, f"rail_{side}_slot{k}", (x0 - 0.02, 1.5, 2.0 + k * 4), (x1 + 0.02, 2.5, 3.4 + k * 4), p["black"],
                 bevel=0)


def stringer(m, side):
    p = m.p
    if side == "north":
        mbox(m, "stringer", (0, 9, 0), (16, 16, 1), p["galv"], bevel=0.15)
        mbox(m, "toe_board", (0, 15.8, 0), (16, 16.4, 1), p["hazard"], bevel=0.05)
    else:
        x0, x1 = (0, 1) if side == "west" else (15, 16)
        mbox(m, f"stringer_{side}", (x0, 9, 0), (x1, 16, 16), p["galv"], bevel=0.15)
        mbox(m, f"toe_board_{side}", (x0, 15.8, 0), (x1, 16.4, 16), p["hazard"], bevel=0.05)


def deck(m):
    """Grating: bearing bars one way, cross bars the other, over the whole block so runs join in any direction."""
    p = m.p
    for k in range(15):
        x = 0.45 + k * 1.05
        mbox(m, f"bearing_bar{k}", (x, 13.0, 0), (x + 0.22, 16.0, 16), p["galv"], bevel=0.02)
    for j in range(5):
        z = 0.5 + j * 3.75
        mbox(m, f"cross_bar{j}", (0, 15.4, z), (16, 15.9, z + 0.3), p["galv"], bevel=0.02)
    for k, z in enumerate((3.0, 12.2)):
        mbox(m, f"deck_beam{k}", (0.2, 12.4, z), (15.8, 13.2, z + 0.8), p["galv"], bevel=0.05)


def lane(m, floor, slot, side, r, jacket, mark):
    """One lane's cable on one arm (Minecraft px), a sphere where the lanes meet so turns stay round."""
    c = LANE[slot]
    y = floor + r + (0.05 if side in ("east", "west") else 0.0)
    a, b = {"north": ((c, 0), (c, c)), "south": ((c, c), (c, 16)),
            "west": ((0, c), (c, c)), "east": ((c, c), (16, c))}[side]
    steps = 8
    pts = [Vector(B(a[0] + (b[0] - a[0]) * i / steps, y, a[1] + (b[1] - a[1]) * i / steps)) for i in range(steps + 1)]
    tube(m, "cable", pts, r, m.p[jacket], seg=16)
    m.sphere("bend", B(c, y, c), r, m.p[jacket], seg=16)
    if (pts[-1] - pts[0]).length > 5.0:
        p0, p1 = pts[steps // 2], pts[steps // 2 + 1]
        t = (p1 - p0).normalized()
        ob = m.mesh_obj("print", _box_mesh(-1.1, -r * 0.1, -0.03, 1.1, r * 0.1, 0.03), m.p[mark],
                        Vector((p0.x, p0.y, p0.z + r - 0.005)) * P)
        ob.rotation_euler = (0, 0, math.atan2(t.y, t.x))


sc, root, ground = fresh_scene("KiloVolt batch 7b - routes")
pieces = []


def piece(name, origin):
    m = Model("rt_" + name, origin, root)
    pieces.append(name)
    return m


# tray
m = piece("cable_tray_arm", (0, 0, 0)); rungs(m, 0.0, 1.0)
m = piece("cable_tray_edge", (1.5, 0, 0)); tray_rail(m, "north")
m = piece("cable_tray_corner", (3, 0, 0))
mbox(m, "post", (15, 0, 0), (16, 4.4, 1), m.p["galv"], bevel=0.1)
mbox(m, "post_cap", (14.8, 4.2, -0.2), (16.2, 4.6, 1.2), m.p["galv"], bevel=0.05)
m = piece("cable_tray_inventory", (4.5, 0, 0)); rungs(m, 0.0, 1.0, ("north", "south"))
tray_rail(m, "west"); tray_rail(m, "east")
# catwalk
m = piece("catwalk", (0, 2, 0)); deck(m)
m = piece("catwalk_arm", (1.5, 2, 0)); rungs(m, 9.0, 10.0)
m = piece("catwalk_edge", (3, 2, 0)); stringer(m, "north")
m = piece("catwalk_corner", (4.5, 2, 0))
mbox(m, "post", (15, 9, 0), (16, 16.4, 1), m.p["galv"], bevel=0.1)
m = piece("catwalk_inventory", (6, 2, 0)); deck(m); rungs(m, 9.0, 10.0, ("north", "south"))
stringer(m, "west"); stringer(m, "east")
# lane cables
i = 0
for route, floor in (("cable_tray", 1.0), ("catwalk", 10.0)):
    for cable, (r, jacket, mark) in ROUTE_CABLES.items():
        for slot in range(4):
            for side in ("north", "east", "south", "west"):
                m = piece(f"{route}_{cable}_{slot}_{side}", (i % 16 * 1.2, 5 + i // 16 * 1.2, 0))
                lane(m, floor, slot, side, r, jacket, mark)
                i += 1
show(sc, ground, (19, 16))
print(len(pieces), "pieces")
