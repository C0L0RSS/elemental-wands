"""Draw spell landing cues on the same sliding strips as Nature's flight_leaves."""
from argparse import ArgumentParser
from pathlib import Path

from PIL import Image, ImageDraw

GUI = Path(__file__).resolve().parents[1] / "src/main/resources/assets/elementalwands/textures/gui"


def gusts(side, top, bottom, offset):
    # Cloud banks have a blue-grey underside, a pearl body and a sunlit rim.
    def cloud(draw, x, y, r):
        for dx, dy, scale, color in ((0, 0, 1, "#7996b36a"), (-1, -.2, .91, "#c3dbed77"),
                                    (-1, -.34, .71, "#f4fbff86")):
            left, mid, size = x + dx, y + round(r * dy), round(r * scale)
            draw.ellipse((left - size, mid - size, left + size, mid + size), color)

    def curl(draw, x, y, flip=False):
        # One continuous tapered ribbon. The cutout between the hook and the tail stays clear.
        def ribbon(color, points):
            draw.polygon([(x + u, y - v if flip else y + v) for u, v in points], color)
        ribbon("#7896b077", [(-22, 1), (-11, 11), (-4, 14), (3, 14), (20, 9), (25, 5), (26, -3), (21, -9),
                             (13, -9), (8, -5), (8, 1), (12, 4), (17, 2), (12, 1),
                             (12, -3), (17, -5), (20, -2), (19, 2), (14, 5), (4, 6), (-9, 5)])
        ribbon("#d7ebf780", [(-22, 1), (-9, 10), (4, 10), (19, 7), (24, 3), (25, -3), (20, -9),
                             (13, -9), (8, -5), (8, 0), (12, 3), (16, 2), (11, 0),
                             (11, -4), (17, -6), (21, -3), (21, 2), (15, 5), (-9, 5)])
        ribbon("#ffffffb2", [(-23, 0), (-8, 7), (9, 7), (19, 5), (23, 1), (24, -4), (20, -9),
                             (13, -9), (9, -6), (16, -7), (21, -5), (22, 0), (18, 3),
                             (11, 4), (-9, 3)])
        ribbon("#bbd9f168", [(-19, 19), (-8, 21), (7, 17), (19, 12), (8, 20), (-6, 24)])
        ribbon("#f1faff9a", [(7, 17), (19, 12), (12, 17), (3, 19)])

    for x, y, r in [(62 + offset, -3, 10), (43, -1, 15), (25, 0, 20), (2, 7, 22)]:
        cloud(top, x, y, r)
    curl(top, 38 + offset, 10)
    top.polygon([(66, 11), (85 + offset, 5), (95 + offset, 0), (85 + offset, 9)], "#effbff78")
    for x, y, r in [(33 + offset, 55, 14), (19, 48, 15), (3, 46, 23)]:
        cloud(bottom, x, y, r)
    curl(bottom, 13 + offset, 36, True)
    for y, r in [(27, 16), (44, 9), (189, 14), (171, 9)]:
        cloud(side, -4, y - offset, r)
    curl(side, 1, 32 + offset)
    curl(side, -6, 99 - offset, True)
    curl(side, 2, 164 - offset)
    for y in (61 + offset, 122 - offset, 199 - offset):
        side.polygon([(-4, y + 10), (10, y + 4), (19, y - 4), (11, y + 7), (-4, y + 14)], "#b5d5f16f")
        side.line([(11, y + 3), (18, y - 3)], "#ffffff96", 2)


def embers(side, top, bottom, offset):
    # Forks of flame frame the sides, leaving a gap across the hotbar.
    def flame(draw, x, y, direction):
        def layer(color, points):
            draw.polygon([(x + u, y - v * direction) for u, v in points], color)
        layer("#ab30245e", [(-8, -14), (12, 0), (20, 8), (20, 16), (15, 13), (15, 25),
                            (23, 34), (23, 42), (12, 33), (7, 23), (7, 34), (-5, 46)])
        layer("#e24b2079", [(-6, -10), (11, 1), (17, 7), (12, 14), (12, 25), (21, 36),
                            (12, 30), (5, 17), (3, 29), (-6, 37)])
        layer("#fa80238e", [(-5, -6), (9, 1), (13, 6), (9, 10), (9, 18), (4, 11), (-4, 28)])
        layer("#ffb836a1", [(-6, -4), (5, 1), (8, 6), (4, 4), (2, 12), (-5, 18)])
        layer("#ffe67cae", [(-5, 0), (1, 0), (3, 4), (0, 3), (-5, 10)])
        layer("#ff772e86", [(28, 41), (28, 46), (33, 51), (33, 45)])
        layer("#ffcf5aaf", [(28, 41), (28, 45), (31, 48), (31, 44)])
        draw.rectangle((x + 22, y - direction * 25, x + 24, y - direction * 25 + 2), "#ffde7cb2")

    for x, y in ((-6, 61 - offset), (-2, 128 + offset), (-5, 213 - offset)):
        flame(side, x, y, 1)
    for draw, y, d in ((top, -3, -1), (bottom, 55, 1)):
        draw.polygon([(0, y), (85 + offset, y), (64, y - d * 10), (51, y - d * 10),
                      (56, y - d * 15), (19, y - d * 12), (0, y - d * 24)], "#cf3a2267")
        draw.polygon([(0, y), (74, y), (48, y - d * 7), (28, y - d * 6),
                      (29, y - d * 10), (0, y - d * 17)], "#ff632978")
        draw.polygon([(0, y), (44, y), (18, y - d * 6), (0, y - d * 11)], "#ffcc569f")
        flame(draw, 5 + offset, y, d)
        draw.rectangle((60 + offset, 14, 63 + offset, 17) if d < 0 else (44, 33, 47, 36), "#ff944595")


def stars(side, top, bottom, offset):
    # Faceted void glass with bright slivers and cold four-point stars.
    def star(draw, x, y, r):
        for size, color in ((r, "#a589ff99"), (r * 2 // 3, "#89e0ffb1")):
            w = size * 3 // 4
            draw.polygon([(x, y - size), (x + 2, y - 2), (x + w, y), (x + 2, y + 2),
                          (x, y + size), (x - 2, y + 2), (x - w, y), (x - 2, y - 2)], color)
        draw.rectangle((x - 1, y - 1, x + 1, y + 1), "#fffaffdf")

    for y in (23 + offset, 103 - offset, 188 - offset):
        side.polygon([(0, y - 35), (18, y - 16), (8, y + 5), (11, y + 22), (0, y + 39)], "#21133389")
        side.polygon([(0, y - 35), (18, y - 16), (0, y - 6)], "#6434a085")
        side.polygon([(0, y + 2), (17, y - 15), (4, y + 16)], "#4623709c")
        side.line([(0, y - 35), (18, y - 16), (9, y + 2)], "#bd82ffac", 2)
        side.line([(0, y + 30), (24, y - 1), (29, y - 23)], "#ae5df679", 2)
        star(side, 22, y, 10)
        star(side, 6, y - 17, 6)
        side.rectangle((12, y + 26, 14, y + 28), "#ea87ffbb")
    for draw, y, d, end in ((top, 0, 1, 93), (bottom, 51, -1, 57)):
        draw.polygon([(0, y), (end, y), (end // 2, y + d * 13), (17, y + d * 12), (0, y + d * 25)], "#24123d83")
        draw.polygon([(15, y), (end, y), (end // 2, y + d * 12)], "#5e348f86")
        draw.line([(end, y), (end // 2, y + d * 13), (17, y + d * 12)], "#975af49a", 2)
        draw.line([(12, y + d * 23), (end // 2, y + d * 19), (end, y + d * 4)], "#c779f771")
        star(draw, end // 2 + offset, y + d * 18, 10)
        star(draw, end - 5, y + d * 6, 5)


def atlas(paint):
    result = Image.new("RGBA", (256, 320))
    for right in (False, True):
        strips = [Image.new("RGBA", (128, h)) for h in (216, 52, 52)]
        paint(*(ImageDraw.Draw(strip) for strip in strips), 6 if right else 0)
        for strip, y in zip(strips, (0, 216, 268)):
            if right:
                strip = strip.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
            result.paste(strip, (128 if right else 0, y))
    return result


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    for design in (gusts, embers, stars):
        image = atlas(design)
        path = GUI / f"flight_{design.__name__}.png"
        if args.check:
            with Image.open(path) as actual:
                if actual.size != image.size or actual.mode != image.mode or actual.tobytes() != image.tobytes():
                    raise SystemExit(f"Out of date: {path}")
        else:
            image.save(path)
