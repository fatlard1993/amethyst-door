#!/usr/bin/env python3
"""Generate Amethyst Door's mod menu icon: the door standing open in a calcite
frame on dark ground, seen three-quarter from above the way a Minecraft
inventory block is drawn, and through the doorway the inside of a geode rather
than whatever is behind the frame: amethyst walls speckled with budding
amethyst, buds on the wall, a cluster on the floor just inside, and the
geode's purple light falling out of the doorway onto the ground.

The scene is a handful of boxes rendered isometrically with a depth buffer.
The geode is a second scene in the same space, laid into the doorway, so it
lines up with the frame as a room would. Every face is a real texture (the
vanilla blocks, the mod's own door) at two screen pixels to the texel, sheared
to the view, never resampled or smoothed; buds and clusters are drawn flat,
as the game draws cross-model blocks in an inventory.

Pure stdlib PNG reader and writer (zlib + struct) so it runs without Pillow,
the same script generated art approach as the rest of the suite.
Deterministic: re-running produces identical bytes. Source pixels are read
straight out of the vanilla Minecraft jar.

Usage: python3 generate_icon.py [path/to/minecraft.jar]
"""


import glob
import os
import struct
import sys
import zipfile
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "src/main/resources/assets/amethyst-door-justfatlard/icon.png")

_JAR = None


def minecraft_version():
    """The version this mod targets, so the icon is cut from the same jar the
    mod is built against rather than whatever happens to be cached."""
    path = os.path.join(HERE, "gradle.properties")
    if not os.path.exists(path):
        return None
    for line in open(path):
        key, sep, value = line.partition("=")
        if sep and key.strip() == "minecraft_version":
            return value.strip()
    return None


def find_jar():
    """Loom caches the remapped Minecraft jars after a build; that is where the
    vanilla art comes from. Override with an argument or $MINECRAFT_JAR."""
    global _JAR
    if _JAR:
        return _JAR
    if len(sys.argv) > 1:
        _JAR = sys.argv[1]
        return _JAR
    if os.environ.get("MINECRAFT_JAR"):
        _JAR = os.environ["MINECRAFT_JAR"]
        return _JAR
    cache = os.path.expanduser("~/.gradle/caches/fabric-loom")
    names = ("minecraft-merged.jar", "minecraft-client.jar")
    found = []
    version = minecraft_version()
    if version:
        for name in names:
            found += glob.glob(os.path.join(cache, version, name))
    if not found:
        for name in names:
            found += glob.glob(os.path.join(cache, "*", name))
    if not found:
        sys.exit("no cached Minecraft jar found: build the mod once, "
                 "or pass a jar path as the first argument")
    _JAR = max(found, key=os.path.getmtime)
    return _JAR


def vanilla(name):
    """Read assets/minecraft/textures/<name> out of the vanilla jar."""
    with zipfile.ZipFile(find_jar()) as jar:
        return decode_png(jar.read("assets/minecraft/textures/" + name))


def decode_png(data):
    """Minimal PNG reader: no interlacing, every colour type and bit depth
    vanilla actually ships. Returns rows of RGBA tuples."""
    pos = 8
    idat = b""
    width = height = depth = ctype = None
    palette = trns = None
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        tag = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if tag == b"IHDR":
            width, height, depth, ctype, _, _, interlace = struct.unpack(">IIBBBBB", body)
            assert interlace == 0, "interlaced PNG not supported"
        elif tag == b"PLTE":
            palette = body
        elif tag == b"tRNS":
            trns = body
        elif tag == b"IDAT":
            idat += body
        elif tag == b"IEND":
            break

    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    stride = (width * channels * depth + 7) // 8
    step = max(1, (channels * depth) // 8)
    raw = zlib.decompress(idat)
    out = bytearray(stride * height)
    prev = bytearray(stride)
    p = 0
    for y in range(height):
        filt = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if filt == 1:
            for i in range(step, stride):
                line[i] = (line[i] + line[i - step]) & 0xFF
        elif filt == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filt == 3:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 0xFF
        elif filt == 4:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                b = prev[i]
                c = prev[i - step] if i >= step else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        out[y * stride:(y + 1) * stride] = line
        prev = line

    pixels = []
    if depth < 8:
        per = 8 // depth
        mask = (1 << depth) - 1
        for y in range(height):
            base = y * stride
            row = []
            for x in range(width):
                i = x * channels
                value = (out[base + i // per] >> (8 - depth * (i % per + 1))) & mask
                if ctype == 3:
                    r, g, b = palette[value * 3:value * 3 + 3]
                    a = trns[value] if trns and value < len(trns) else 255
                    row.append((r, g, b, a))
                else:
                    v = value * 255 // mask
                    row.append((v, v, v, 255))
            pixels.append(row)
        return pixels

    for y in range(height):
        base = y * stride
        row = []
        for x in range(width):
            i = base + x * channels
            if ctype == 6:
                row.append(tuple(out[i:i + 4]))
            elif ctype == 2:
                row.append((out[i], out[i + 1], out[i + 2], 255))
            elif ctype == 4:
                row.append((out[i], out[i], out[i], out[i + 1]))
            elif ctype == 0:
                row.append((out[i], out[i], out[i], 255))
            else:
                r, g, b = palette[out[i] * 3:out[i] * 3 + 3]
                a = trns[out[i]] if trns and out[i] < len(trns) else 255
                row.append((r, g, b, a))
        pixels.append(row)
    return pixels


def write_png(path, pixels):
    """pixels: rows of RGBA tuples."""
    height = len(pixels)
    width = len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(bytes(px) for px in row) for row in pixels)

    def chunk(tag, body):
        c = tag + body
        return struct.pack(">I", len(body)) + c + struct.pack(">I", zlib.crc32(c))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)
    print("wrote %s (%dx%d)" % (path, width, height))


def shade(px, factor):
    return (min(255, int(px[0] * factor)), min(255, int(px[1] * factor)),
            min(255, int(px[2] * factor)), px[3])



SIZE = 128
S = 2                      # screen pixels per texture pixel, everywhere
BLOCK = 16 * S
TOP, LEFT, RIGHT = 1.0, 0.82, 0.6
BG = (0x15, 0x12, 0x1C, 0xFF)
RIM = (0x0B, 0x09, 0x10, 0xFF)
PORTAL = (1, 2, 3, 255)    # marks the doorway; the geode is laid in there


def mix(px, colour, t):
    return tuple(int(px[i] + (colour[i] - px[i]) * t) for i in range(3)) + (px[3],)


class Canvas:
    """A 128px square in the isometric view of a Minecraft inventory block: x
    runs down to the right, z down to the left, y up, one unit to a screen
    pixel. Faces are textures at S screen pixels to the texel, sheared to the
    view, never smoothed; a depth buffer sorts what hides what."""

    def __init__(self, ox, oy, bg):
        self.ox, self.oy = ox, oy
        self.px = [[bg] * SIZE for _ in range(SIZE)]
        self.depth = [[None] * SIZE for _ in range(SIZE)]

    def screen(self, x, y, z):
        return x - z + self.ox, (x + z) / 2 - y + self.oy

    def put(self, sx, sy, d, colour):
        if 0 <= sx < SIZE and 0 <= sy < SIZE and colour[3]:
            if self.depth[sy][sx] is None or d >= self.depth[sy][sx]:
                self.depth[sy][sx] = d
                self.px[sy][sx] = colour

    def box(self, x0, y0, z0, w, h, d, left, right=None, top=None, paint=None, light=1.0):
        """A solid box from (x0, y0, z0), w along x, h up, d along z. left is
        the texture of the face toward +z, right toward +x. paint(face, u, v,
        colour) may change a face pixel; u, v are in units from the face's
        top left as seen."""
        right = right or left
        top = top or left
        x1, y1, z1 = x0 + w, y0 + h, z0 + d
        xs = [x - z for x in (x0, x1) for z in (z0, z1)]
        ys = [(x + z) / 2 - y for x in (x0, x1) for z in (z0, z1) for y in (y0, y1)]
        for sy in range(int(min(ys)) + self.oy - 1, int(max(ys)) + self.oy + 2):
            for sx in range(min(xs) + self.ox - 1, max(xs) + self.ox + 1):
                X = sx - self.ox + 0.5
                Y = sy - self.oy + 0.5
                s = 2 * (Y + y1)
                x, z = (s + X) / 2, (s - X) / 2
                if x0 <= x < x1 and z0 <= z < z1:
                    self.face(sx, sy, x + y1 + z, top, x - x0, z - z0, TOP * light, paint, "top")
                    continue
                z = x1 - X
                y = (x1 + z) / 2 - Y
                if z0 <= z < z1 and y0 <= y < y1:
                    self.face(sx, sy, x1 + y + z, right, z1 - z, y1 - y, RIGHT * light, paint, "right")
                    continue
                x = X + z1
                y = (x + z1) / 2 - Y
                if x0 <= x < x1 and y0 <= y < y1:
                    self.face(sx, sy, x + y + z1, left, x - x0, y1 - y, LEFT * light, paint, "left")

    def face(self, sx, sy, d, tex, u, v, light, paint, name):
        u, v = int(u), int(v)
        c = shade(tex[(v // S) % len(tex)][(u // S) % len(tex[0])], light)
        if paint:
            c = paint(name, u, v, c)
        self.put(sx, sy, d, c)

    def sprite(self, x, y, z, tex, light=1.0, outline=None):
        """A cross-model block (a bud, a cluster) drawn the way the game draws
        it in an inventory: flat, face on, standing on (x, y, z)."""
        bx, by = self.screen(x, y, z)
        w = len(tex[0]) * S
        h = len(tex) * S
        d = x + y + z
        if outline:
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                for v in range(h):
                    for u in range(w):
                        if tex[v // S][u // S][3] > 128:
                            self.put(int(bx - w // 2 + u) + dx, int(by - h + v) + dy, d - 0.5, outline)
        for v in range(h):
            for u in range(w):
                px = tex[v // S][u // S]
                if px[3] > 128:
                    self.put(int(bx - w // 2 + u), int(by - h + v), d, shade(px, light))

    def rimmed(self):
        out = [row[:] for row in self.px]
        for y in range(SIZE):
            for x in range(SIZE):
                if self.depth[y][x] is not None:
                    continue
                if any(0 <= y + dy < SIZE and 0 <= x + dx < SIZE
                       and self.depth[y + dy][x + dx] is not None
                       for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1))):
                    out[y][x] = RIM
        return out


def mod_texture(name):
    path = os.path.join(HERE, "src/main/resources/assets/amethyst-door-justfatlard/textures", name)
    with open(path, "rb") as f:
        return decode_png(f.read())


def textures():
    t = {n: vanilla("block/%s.png" % n)[:16] for n in (
        "amethyst_block", "budding_amethyst", "amethyst_cluster", "large_amethyst_bud",
        "medium_amethyst_bud", "small_amethyst_bud", "calcite", "smooth_basalt", "tuff")}
    t["door"] = mod_texture("block/amethyst_door_top.png") + mod_texture("block/amethyst_door_bottom.png")
    return t


GLOW = (0xD6, 0x9C, 0xFF, 0xFF)
FRAME = 6                  # the frame's depth, front to back
BACK, SIDE = 20, -8        # how far behind the doorway the geode's walls stand
WALL_LIGHT, CRYSTAL_LIGHT = 0.7, 1.3
GROUND_LIGHT = 0.45


def budding(t, blocks, light):
    """A face paint that lays budding amethyst over the wall's blocks listed
    by (column, row), the way a real geode wall is speckled with them."""
    bud = t["budding_amethyst"]

    def paint(face, u, v, c):
        if face != "top" and (u // BLOCK, v // BLOCK) in blocks:
            return shade(bud[(v // S) % 16][(u // S) % 16],
                         (RIGHT if face == "right" else LEFT) * light)
        return c
    return paint


def geode(t, ox, oy):
    """The inside of a geode, in the same space as the doorway: its floor, the
    wall behind and the wall to one side, all amethyst, buds on the wall and a
    cluster standing on the floor just inside, lit brighter than the walls."""
    g = Canvas(ox, oy, (0x3A, 0x22, 0x5C, 0xFF))
    am = t["amethyst_block"]
    g.box(-80, -BLOCK, -40, 80, BLOCK, 100, am, light=WALL_LIGHT)
    g.box(-BACK - BLOCK, 0, -60, BLOCK, 128, 120, am, light=WALL_LIGHT,
          paint=budding(t, {(1, 2), (3, 1), (2, 3)}, WALL_LIGHT))
    g.box(-80, 0, SIDE - BLOCK, 80, 128, BLOCK, am, light=WALL_LIGHT,
          paint=budding(t, {(1, 2), (2, 3)}, WALL_LIGHT))
    for x, y, z, name in ((-BACK + 1, 34, 20, "medium_amethyst_bud"),
                          (-BACK + 1, 20, 4, "small_amethyst_bud"),
                          (-BACK + 4, 0, 34, "large_amethyst_bud"),
                          (-6, 0, 14, "amethyst_cluster")):
        g.sprite(x, y, z, t[name], CRYSTAL_LIGHT, outline=RIM)
    return g


def build_icon():
    t = textures()
    ox, oy = 70, 86
    c = Canvas(ox, oy, BG)
    cal = t["calcite"]

    def spill(face, u, v, colour):
        """The geode's light falling out of the doorway onto the ground."""
        x, z = u - 30, v - 40
        if face == "top" and 8 <= z < 40 and FRAME <= x < FRAME + 40:
            return mix(colour, GLOW, 0.5)
        return colour
    c.box(-30, -10, -40, 130, 10, 130, t["smooth_basalt"], paint=spill, light=GROUND_LIGHT)
    # the frame: two posts and a lintel of calcite, a geode's white rind
    c.box(0, 0, 0, FRAME, 64, 8, cal)
    c.box(0, 0, 40, FRAME, 64, 8, cal)
    c.box(0, 64, 0, FRAME, 8, 48, cal)
    # the doorway: whatever shows through it is the geode
    c.box(0, 0, 8, 1, 64, 32, cal, paint=lambda face, u, v, colour: PORTAL)
    # the mod's own door, swung wide open on its far hinge
    c.box(FRAME, 0, 5, BLOCK, 2 * BLOCK, 3, t["door"])

    inside = geode(t, ox, oy)
    out = c.rimmed()
    for y in range(SIZE):
        for x in range(SIZE):
            if out[y][x] == PORTAL:
                out[y][x] = inside.px[y][x]
    return out


if __name__ == "__main__":
    icon = build_icon()
    assert len(icon) == 128 and len(icon[0]) == 128, "mod menu icons are 128x128"
    write_png(OUT, icon)
