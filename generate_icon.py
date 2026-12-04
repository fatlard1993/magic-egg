#!/usr/bin/env python3
"""Generate Magic Egg's mod menu icon: the trick, left to right. A pig stands
on the grass, face on; a magic egg comes flying in over it trailing sparkles,
bursts in a poof beside it, and the pig's spawn egg pops out of the poof.

The pig is vanilla's pig model cut from its own skin by box UV, four pixels
to a model unit: the head's front face, the snout, the body's end and the
front legs, laid down far to near. The magic egg is the mod's own item
texture, the spawn egg vanilla's pig spawn egg, the poof and the trail
vanilla's generic particle frames (the poof particle a vanished mob leaves),
the ground vanilla's grass block, all at whole-number scale. Pig, eggs and
ground are rimmed dark so they hold their edge on the sky at 32px; the poof
only lightly, so it stays a soft white cloud.

Pure stdlib PNG reader and writer (zlib + struct) so it runs without Pillow,
the same script generated art approach as the rest of the suite. Deterministic:
re-running produces identical bytes. Source pixels are read straight out of the
vanilla Minecraft jar (and the mod's own textures) and scaled nearest
neighbour, never smoothed.

Usage: python3 generate_icon.py [path/to/minecraft.jar]
"""

import glob
import os
import struct
import sys
import zipfile
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "src/main/resources/assets/magic-egg-justfatlard/icon.png")

CLEAR = (0, 0, 0, 0)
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


def scale(pixels, n):
    """Nearest neighbour only: these are pixel textures, never smooth them."""
    return [[px for px in row for _ in range(n)] for row in pixels for _ in range(n)]

def mod_texture(name):
    """Read one of the mod's own textures, under its assets/<id>/textures/."""
    with open(os.path.join(HERE, "src/main/resources/assets/magic-egg-justfatlard/textures/" + name), "rb") as f:
        return decode_png(f.read())


def paste(canvas, sprite, left, top):
    """Lay a sprite on the canvas, its transparent pixels left out."""
    for y, row in enumerate(sprite):
        for x, px in enumerate(row):
            if px[3] > 0 and 0 <= top + y < len(canvas) and 0 <= left + x < len(canvas[0]):
                canvas[top + y][left + x] = px


def crop(pixels, left, top, width, height):
    return [row[left:left + width] for row in pixels[top:top + height]]


def solid(width, height, colour):
    return [[colour] * width for _ in range(height)]


def outline(canvas, colour):
    """A one pixel rim round everything opaque, so a shape holds its edge when
    the mod menu draws the icon at 32px."""
    h, w = len(canvas), len(canvas[0])
    out = [row[:] for row in canvas]
    for y in range(h):
        for x in range(w):
            if canvas[y][x][3]:
                continue
            if any(0 <= y + dy < h and 0 <= x + dx < w and canvas[y + dy][x + dx][3]
                   for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1))):
                out[y][x] = colour
    return out


SKY = (0x78, 0xA7, 0xFF, 0xFF)
RIM = (0x14, 0x0E, 0x06, 0xFF)
HAZE = (0x9A, 0xB4, 0xD8, 0xFF)
TRAIL = (0xB8, 0xE8, 0xFF)


def blank():
    return [[CLEAR] * 128 for _ in range(128)]


def pad(sprite, k):
    w = len(sprite[0]) + 2 * k
    return ([[CLEAR] * w for _ in range(k)]
            + [[CLEAR] * k + row + [CLEAR] * k for row in sprite]
            + [[CLEAR] * w for _ in range(k)])


def rimmed(sprite, n):
    """Scaled by n and rimmed one pixel dark all round."""
    return outline(pad(scale(sprite, n), 1), RIM)


def tint(sprite, colour):
    return [[(px[0] * colour[0] // 255, px[1] * colour[1] // 255,
              px[2] * colour[2] // 255, px[3]) if px[3] else px for px in row]
            for row in sprite]


def put(canvas, sprite, cx, cy):
    """Paste a sprite centred on (cx, cy)."""
    paste(canvas, sprite, cx - len(sprite[0]) // 2, cy - len(sprite) // 2)


def particle(frame, colour, n):
    return scale(tint(vanilla("particle/generic_%d.png" % frame), colour), n)


def pig_front(skin):
    """Vanilla's pig face on, one pixel to a model unit, 10 by 16. Box UV puts
    each cube's front face at (u + depth, v + depth): the head (0, 0, 8 cube)
    at (8, 8), the snout (16, 16, 4x3x1) at (17, 17), the front legs (0, 16,
    4x6x4) at (4, 20). The body lies along the pig, turned a quarter about x,
    so what faces forward is its top face, at (36, 8), 10 by 8. Model y runs
    from the crown (8) to the hooves (24): the body spans 10 to 18, the legs
    18 to 24, the head 8 to 16 with the snout at 12 to 15."""
    sprite = [[CLEAR] * 10 for _ in range(16)]
    paste(sprite, crop(skin, 36, 8, 10, 8), 0, 2)
    legs = crop(skin, 4, 20, 4, 6)
    paste(sprite, legs, 0, 10)
    paste(sprite, legs, 6, 10)
    paste(sprite, crop(skin, 8, 8, 8, 8), 1, 0)
    paste(sprite, crop(skin, 17, 17, 4, 3), 3, 4)
    return sprite


def build_icon():
    canvas = solid(128, 128, SKY)

    # The grass, a row of grass blocks along the bottom.
    ground = blank()
    for x in range(0, 128, 32):
        paste(ground, scale(vanilla("block/grass_block_side.png"), 2), x, 112)
    paste(canvas, outline(ground, RIM), 0, 0)

    # Before: the pig, four to a unit, hooves on the grass.
    paste(canvas, rimmed(pig_front(vanilla("entity/pig/pig_temperate.png")), 4), 2, 47)

    # The poof it goes up in, just right of it, white to light grey puffs.
    poof = blank()
    for frame, shade, x, y in ((7, 255, 64, 72), (7, 240, 78, 62), (6, 250, 60, 56),
                               (7, 232, 72, 86), (5, 255, 86, 78), (6, 245, 54, 80),
                               (7, 250, 84, 92), (7, 255, 70, 76), (6, 238, 56, 68)):
        put(poof, particle(frame, (shade, shade, shade), 4), x, y)
    paste(canvas, outline(poof, HAZE), 0, 0)

    # The magic egg flying in from the top left, its trail behind it.
    trail = blank()
    for frame, x, y in ((2, 8, 6), (3, 16, 10), (4, 25, 15), (5, 34, 21)):
        put(trail, particle(frame, TRAIL, 3), x, y)
    paste(canvas, outline(trail, RIM), 0, 0)
    put(canvas, rimmed(mod_texture("item/magic_egg.png"), 2), 48, 34)

    # After: the pig's spawn egg popping up out of the poof, a few glints over it.
    put(canvas, rimmed(vanilla("item/pig_spawn_egg.png"), 3), 104, 66)
    for frame, x, y in ((1, 90, 40), (2, 118, 38), (1, 124, 58), (2, 104, 36)):
        put(canvas, particle(frame, (255, 255, 255), 3), x, y)
    return canvas


if __name__ == "__main__":
    icon = build_icon()
    assert len(icon) == 128 and len(icon[0]) == 128, "mod menu icons are 128x128"
    write_png(OUT, icon)
