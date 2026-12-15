"""Offline review plates rasterized from the installed model geometry and vanilla pixel art."""
import math
from functools import lru_cache
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageDraw, ImageEnhance, ImageFont

JAR = Path.home() / ".gradle/caches/fabric-loom/1.21.10/minecraft-client.jar"
PAPER = "#ece5d2"
INK = "#352d26"


@lru_cache(maxsize=None)
def tile(name):
    with ZipFile(JAR) as jar:
        data = jar.read("assets/minecraft/textures/block/" + name + ".png")
    tile = Image.open(BytesIO(data)).convert("RGBA").crop((0, 0, 16, 16))
    if name.endswith("_stained_glass"):
        # Approximate an unlit interior behind the glass, rather than discarding its alpha.
        return Image.alpha_composite(Image.new("RGBA", tile.size, "#493932"), tile).convert("RGB")
    return tile.convert("RGB")


def face(image, corners, material, intensity):
    ox, oy = corners[0]
    xx, xy = corners[1][0] - ox, corners[1][1] - oy
    yx, yy = corners[3][0] - ox, corners[3][1] - oy
    det = xx * yy - xy * yx
    if abs(det) < .01:
        return
    left = math.floor(min(p[0] for p in corners))
    top = math.floor(min(p[1] for p in corners))
    width = math.ceil(max(p[0] for p in corners)) - left + 1
    height = math.ceil(max(p[1] for p in corners)) - top + 1
    a, b, d, e = 16 * yy / det, -16 * yx / det, -16 * xy / det, 16 * xx / det
    uv = (a, b, a * (left - ox) + b * (top - oy), d, e, d * (left - ox) + e * (top - oy))
    sprite = ImageEnhance.Brightness(tile(material)).enhance(intensity)
    patch = sprite.transform((width, height), Image.Transform.AFFINE, uv, fillcolor=sprite.getpixel((8, 8)))
    mask = Image.new("L", (width, height))
    ImageDraw.Draw(mask).polygon([(x - left, y - top) for x, y in corners], fill=255)
    image.paste(patch, (left, top), mask)


def draw(boxes, size, turn, unit, origin):
    image = Image.new("RGB", size, PAPER)
    rotated = []
    for (x, y, z), (X, Y, Z), material in boxes:
        if turn:
            x, X, z, Z = -Z, -z, x, X
        rotated.append(((x, y, z), (X, Y, Z), material))
    rotated.sort(key=lambda b: sum(b[0]) + sum(b[1]))
    ox, oy = origin

    def project(p):
        x, y, z = p
        return ox + (x-z) * unit, oy + ((x+z)*.5-y) * unit

    for (x, y, z), (X, Y, Z), mat in rotated:
        faces = [([(x,Y,Z),(X,Y,Z),(X,y,Z),(x,y,Z)], mat, .9),
                 ([(X,Y,Z),(X,Y,z),(X,y,z),(X,y,Z)], mat, .74),
                 ([(x,Y,z),(X,Y,z),(X,Y,Z),(x,Y,Z)], mat, 1.06)]
        for points, name, light in faces:
            face(image, list(map(project, points)), name, light)
    return image


def scale_boxes(model, pos=(0, 0, 0)):
    for el in model["elements"]:
        mat = model["textures"][el["faces"]["up"]["texture"][1:]].split("/")[-1]
        yield (tuple(pos[i] + el["from"][i]/16 for i in range(3)),
               tuple(pos[i] + el["to"][i]/16 for i in range(3)), mat)


def blocks(layout, model, cut):
    for (x, y, z), state in layout.items():
        if cut and (y >= 5 or (x == 11 or z == 11) and y > 2):
            continue
        if "counting_scale" in state:
            yield from scale_boxes(model, (x, y, z))
            continue
        mat = state.split(":")[1].split("[")[0]
        if mat == "cauldron":
            for X, Z, w, d in [(0,0,1,.14),(0,.86,1,.14),(0,.14,.14,.72),(.86,.14,.14,.72)]:
                yield (x+X,y,z+Z), (x+X+w,y+.82,z+Z+d), "cauldron_side"
        elif mat == "lantern":
            offset = .35 if "hanging=true" in state else 0
            yield (x+.28,y+offset,z+.28), (x+.72,y+.65+offset,z+.72), "lantern"
        elif mat == "potted_lily_of_the_valley":
            yield (x+.32,y,z+.32), (x+.68,y+.35,z+.68), "terracotta"
            yield (x+.44,y+.35,z+.44), (x+.56,y+.7,z+.56), "moss_block"
            yield (x+.47,y+.6,z+.47), (x+.64,y+.8,z+.64), "calcite"
        elif mat == "spruce_trapdoor":
            yield (x,y,z+.83), (x+1,y+1,z+1), mat
        else:
            texture = {"deepslate_tile_slab":"deepslate_tiles", "dark_oak_slab":"dark_oak_planks",
                       "barrel":"barrel_side"}.get(mat, mat.removeprefix("waxed_").removesuffix("_slab"))
            yield (x,y,z), (x+1,y+(.5 if mat.endswith("_slab") else 1),z+1), texture


def label(image, at, text, size):
    try:
        font = ImageFont.truetype("consola.ttf", size)
    except OSError:
        font = ImageFont.load_default()
    ImageDraw.Draw(image).text(at, text, font=font, fill=INK)


def render(layout, scale, dest):
    dest.mkdir(parents=True, exist_ok=True)
    for whole, name in ((False, "ruined"), (True, "restored")):
        boxes = list(blocks(layout(whole), scale(4 if whole else 0), False))
        sheet = Image.new("RGB", (1170, 820), PAPER)
        sheet.paste(draw(boxes, (585, 390), False, 17, (306, 130)), (0, 48))
        sheet.paste(draw(boxes, (585, 390), True, 17, (544, 235)), (585, 48))
        interior = list(blocks(layout(whole), scale(4 if whole else 0), True))
        sheet.paste(draw(interior, (585, 369), False, 18, (315, 95)), (0, 451))
        sheet.paste(draw(list(scale_boxes(scale(4 if whole else 0))), (585, 369), False, 195, (285, 150)), (585, 451))
        label(sheet, (22, 12), "Counting house / " + name, 24)
        label(sheet, (22, 431), "Counting room / roof lifted", 17)
        label(sheet, (615, 431), "Counter scale", 17)
        sheet.save(dest / (name + ".png"))
    pans = Image.new("RGB", (1200, 250), PAPER)
    for n in range(5):
        pans.paste(draw(list(scale_boxes(scale(n))), (240, 198), False, 110, (123, 85)), (240*n, 5))
        label(pans, (240*n+65, 211), f"{n} / 4 shards", 17)
    pans.save(dest / "scale.png")
