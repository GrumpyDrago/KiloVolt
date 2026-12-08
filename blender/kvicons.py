# Pixel-art item icons for the lamps and drill bits (16x16 PNGs, no dependencies).
# Run with plain Python: python blender/kvicons.py
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "kilovolt", "textures", "item")


def png(path, px):
    raw = b"".join(b"\x00" + bytes(c for p in row for c in p) for row in px)

    def chunk(t, d):
        c = struct.pack(">I", len(d)) + t + d
        return c + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)

    data = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    with open(path, "wb") as f:
        f.write(data)


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


class Icon:
    def __init__(self):
        self.px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]

    def set(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.px[y][x] = c

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, c)

    def ellipse(self, cx, cy, rx, ry, fill, edge=None):
        for y in range(16):
            for x in range(16):
                d = ((x + 0.5 - cx) / rx) ** 2 + ((y + 0.5 - cy) / ry) ** 2
                if d <= 1:
                    self.set(x, y, fill)
        if edge:
            for y in range(16):
                for x in range(16):
                    if self.px[y][x] == fill and any(
                            not (0 <= x + dx < 16 and 0 <= y + dy < 16) or self.px[y + dy][x + dx][3] == 0
                            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                        self.set(x, y, edge)

    def line(self, pts, c):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            n = max(abs(x1 - x0), abs(y1 - y0), 1)
            for i in range(n + 1):
                self.set(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), c)

    def save(self, name):
        png(os.path.join(OUT, name + ".png"), self.px)


GLASS = hexc("#dfe9ee", 170)
GLASS_EDGE = hexc("#9fb3bd", 230)
SHINE = hexc("#ffffff", 230)
BRASS = hexc("#c8a046")
BRASS_D = hexc("#8a6a24")
BLACK = hexc("#2a2a2a")


def screw_base(ic, x0=6, x1=9, y0=11, y1=14):
    for y in range(y0, y1 + 1):
        ic.rect(x0, y, x1, y, BRASS if (y - y0) % 2 == 0 else BRASS_D)
    ic.rect(x0 + 1, y1 + 1, x1 - 1, y1 + 1, BLACK)


def pear(ic, glass, edge, filament, loop=False):
    ic.ellipse(8, 6, 5, 5, glass, edge)
    ic.rect(6, 10, 9, 10, edge)
    ic.set(5, 4, SHINE)
    ic.set(5, 5, SHINE)
    ic.line([(7, 10), (7, 7)], hexc("#7a7a7a"))
    ic.line([(8, 10), (8, 7)], hexc("#7a7a7a"))
    if loop:
        ic.line([(7, 7), (6, 4), (8, 3), (10, 4), (8, 7)], filament)
    else:
        ic.line([(6, 6), (7, 5), (8, 6), (9, 5), (10, 6)], filament)


def main():
    os.makedirs(OUT, exist_ok=True)

    ic = Icon()  # incandescent: clear pear, coiled tungsten
    pear(ic, GLASS, GLASS_EDGE, hexc("#ffb43a"))
    screw_base(ic)
    ic.save("incandescent_bulb")

    ic = Icon()  # carbon filament: amber-tinted glass, hairpin loop
    pear(ic, hexc("#e8c98a", 170), hexc("#a8843e", 230), hexc("#ff7a1a"), loop=True)
    screw_base(ic)
    ic.save("carbon_filament_bulb")

    ic = Icon()  # halogen: small quartz capsule inside a clear envelope
    ic.ellipse(8, 6, 4, 5, GLASS, GLASS_EDGE)
    ic.rect(7, 4, 8, 8, hexc("#f4f4f4", 230))
    ic.line([(7, 5), (8, 6), (7, 7)], hexc("#ffd060"))
    ic.set(5, 3, SHINE)
    ic.rect(6, 10, 9, 10, GLASS_EDGE)
    screw_base(ic)
    ic.save("halogen_bulb")

    ic = Icon()  # LED: frosted dome on a white heat-sink body
    ic.ellipse(8, 5, 5, 4, hexc("#f7f7f2"), hexc("#c9c9c0"))
    ic.rect(5, 8, 10, 9, hexc("#e4e4e4"))
    ic.rect(6, 10, 9, 10, hexc("#cfcfcf"))
    ic.set(5, 3, SHINE)
    screw_base(ic)
    ic.save("led_bulb")

    def tube(ic, body, edge, cap, extra=None):
        for i in range(12):
            x, y = 2 + i, 13 - i
            ic.set(x, y, body)
            ic.set(x + 1, y, body)
            ic.set(x, y - 1, edge)
            ic.set(x + 1, y + 1, edge)
            if extra:
                extra(ic, x, y)
        ic.rect(1, 13, 2, 14, cap)
        ic.rect(13, 1, 14, 2, cap)
        ic.set(0, 15, hexc("#d8d8d8"))
        ic.set(15, 0, hexc("#d8d8d8"))

    ic = Icon()  # fluorescent T8: white phosphor tube with pin caps
    tube(ic, hexc("#f4f6f8"), hexc("#b8c2c8"), hexc("#a0a0a0"))
    ic.save("fluorescent_tube")

    ic = Icon()  # LED T8: frosted half on an aluminium back
    tube(ic, hexc("#fbfbf6"), hexc("#9aa0a4"), hexc("#7d8286"),
         lambda ic, x, y: ic.set(x + 1, y + 1, hexc("#c0c6ca")))
    ic.save("led_tube")

    ic = Icon()  # halogen floodlight lamp (R7s): quartz tube, ceramic ends
    for i in range(8):
        x, y = 4 + i, 11 - i
        ic.set(x, y, hexc("#eef3f5", 200))
        ic.set(x + 1, y, hexc("#eef3f5", 200))
        ic.set(x, y - 1, GLASS_EDGE)
        ic.set(x + 1, y + 1, GLASS_EDGE)
    ic.line([(5, 10), (11, 4)], hexc("#ffb43a"))
    ic.rect(2, 11, 4, 13, hexc("#e9e1cf"))
    ic.rect(11, 2, 13, 4, hexc("#e9e1cf"))
    ic.set(1, 14, hexc("#bdbdbd"))
    ic.set(14, 1, hexc("#bdbdbd"))
    ic.save("halogen_flood_lamp")

    ic = Icon()  # high-pressure sodium: clear ovoid, orange ceramic arc tube, big E40 base
    ic.ellipse(8, 6, 4, 6, GLASS, GLASS_EDGE)
    ic.rect(7, 2, 8, 9, hexc("#f2a03a"))
    ic.rect(7, 2, 8, 2, hexc("#c06a10"))
    ic.rect(7, 9, 8, 9, hexc("#c06a10"))
    ic.set(5, 4, SHINE)
    for y in range(12, 15):
        ic.rect(5, y, 10, y, BRASS if y % 2 == 0 else BRASS_D)
    ic.rect(6, 15, 9, 15, BLACK)
    ic.save("sodium_lamp")

    ic = Icon()  # LED module: finned aluminium heat sink with a 3x3 LED array
    ic.rect(2, 2, 13, 13, hexc("#9aa3a8"))
    ic.rect(2, 2, 13, 2, hexc("#c4cbcf"))
    ic.rect(2, 13, 13, 13, hexc("#6e767b"))
    ic.rect(3, 3, 12, 12, hexc("#3b4a55"))
    for gy in range(3):
        for gx in range(3):
            x, y = 4 + gx * 3, 4 + gy * 3
            ic.rect(x, y, x + 1, y + 1, hexc("#fff2b0"))
            ic.set(x, y, hexc("#ffffff"))
    ic.save("led_module")

    def bit(name, body, body_d, cutter, cutter_d):
        ic = Icon()
        ic.rect(6, 0, 9, 4, hexc("#8d8d8d"))  # threaded pin
        for y in range(0, 5, 2):
            ic.rect(6, y, 9, y, hexc("#6a6a6a"))
        ic.rect(4, 5, 11, 8, body)
        ic.rect(4, 8, 11, 8, body_d)
        ic.ellipse(8, 11, 5, 4, body, body_d)
        for x, y in ((4, 10), (6, 13), (9, 13), (11, 10), (7, 10), (8, 12)):
            ic.set(x, y, cutter)
            ic.set(x + 1, y, cutter_d)
        ic.save(name)

    bit("steel_drill_bit", hexc("#8a8f94"), hexc("#5a5f64"), hexc("#d0d4d8"), hexc("#aeb2b6"))
    bit("diamond_drill_bit", hexc("#7a7f84"), hexc("#4c5054"), hexc("#7af0e4"), hexc("#3fbfb4"))


if __name__ == "__main__":
    main()
