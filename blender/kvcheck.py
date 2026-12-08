# Floating-part check: lists mesh parts whose world bounding box doesn't touch any other part of the same model
# (or the ground). Run in Blender after building a batch. Parts meant to stop at the block edge (pipes that
# connect to neighbours) still touch their own model, so they don't show up here.
from mathutils import Vector

TOL = 0.05 / 16  # 0.05 px


def _bbox(ob):
    pts = [ob.matrix_world @ Vector(c) for c in ob.bound_box]
    return Vector([min(p[i] for p in pts) for i in range(3)]), Vector([max(p[i] for p in pts) for i in range(3)])


def _touch(a, b):
    return all(a[0][i] <= b[1][i] + TOL and b[0][i] <= a[1][i] + TOL for i in range(3))


def floating_parts(scene):
    out = {}
    for coll in scene.collection.children_recursive:
        if coll.children:
            continue
        parts = [o for o in coll.objects if o.type == "MESH" and not o.get("kv_helper")]
        boxes = {o.name: _bbox(o) for o in parts}
        bad = []
        for o in parts:
            bb = boxes[o.name]
            if bb[0].z <= TOL:
                continue  # on the ground
            if not any(_touch(bb, boxes[q.name]) for q in parts if q is not o):
                bad.append(o.name)
        if bad:
            out[coll.name] = bad
    return out


for sc in bpy.data.scenes:
    if sc.name.startswith("KiloVolt batch"):
        sc.frame_set(1)
        res = floating_parts(sc)
        print(sc.name, "->", res if res else "no floating parts")
