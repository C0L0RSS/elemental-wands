"""Pixel-art page bookmarks for the wand hub.

Six dyed ribbons, one row per bookmark in WandHubScreen.Page.ribbonRow order, and one column for each
state: at rest, under the pointer, and open. Each is finely speckled cloth with stitched gold edges,
a forked cut and the ribbon's shadow. The art is drawn on a coarse grid, PIXEL GUI texels
to an art pixel, so its pixels are near the size of the parchment's, and scaled up without
smoothing. A strip's tip is at its left edge; the hub draws the first (width + 10) texels
of a strip at x = -width, so the end lies under the parchment. The cut must match
PaperButton.notch, which decides where the pointer is over a ribbon.
"""
import colorsys

from PIL import Image

PIXEL = 2
ROWS = 10  # art rows in a ribbon; the bookmark is ROWS * PIXEL texels high
LENGTH = 33  # art pixels in a strip, longer than the longest ribbon plus the part under the paper
STATES = ('rest', 'hover', 'open')
SHEET = (256, 256)
# Sheet order stays fixed when the bookmarks move on screen.
RIBBONS = (('Loadout', 0x8A3449), ('Store', 0x8C5524), ('Map', 0x356855),
           ('Controls', 0x375A82), ('Guide', 0x5F3F77), ('Party', 0x216874))
# How far a speckled pixel strays from its neighbours: enough to read as woven cloth, little
# enough that no pixel jumps out, like the grain of the parchment.
SPECK = .1
GOLD = {'rest': ((0xE4, 0xBE, 0x68), (0xB0, 0x86, 0x3C)),
        'hover': ((0xEE, 0xCB, 0x75), (0xBC, 0x92, 0x44)),
        'open': ((0xFF, 0xE2, 0x8E), (0xD2, 0xA8, 0x55))}


def notch(row):
    """Art pixels of cloth missing from the start of an art row: the forked cut. PaperButton.notch is this in texels."""
    return (min(row, ROWS - 1 - row) + 1) // 2


def lattice(x, y, salt):
    """A fixed value in [0, 1) for each lattice point, the same on every machine."""
    n = (x * 374761393 + y * 668265263 + salt * 2147483647) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65536


def mottle(u, row, salt, size=4):
    """Soft value noise in [-1, 1]: broad, gentle patches like the parchment's, not single-pixel speckle."""
    gx, gy = u / size, row / size * 1.6
    x0, y0 = int(gx), int(gy)
    fx, fy = gx - x0, gy - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    top = lattice(x0, y0, salt) * (1 - fx) + lattice(x0 + 1, y0, salt) * fx
    low = lattice(x0, y0 + 1, salt) * (1 - fx) + lattice(x0 + 1, y0 + 1, salt) * fx
    return (top * (1 - fy) + low * fy) * 2 - 1


def toward(hue, target, amount):
    gap = (target - hue + .5) % 1 - .5
    return (hue + max(-amount, min(amount, gap))) % 1


def tone(color, light, lift):
    """The cloth lit by `light` (about -.5 to .25). Shade leans blue-violet and light leans warm,
    as pixel artists shade, so the cloth reads as dyed rather than greyed."""
    h, s, v = colorsys.rgb_to_hsv(*((color >> k & 255) / 255 for k in (16, 8, 0)))
    v += (1 - v) * lift
    if light >= 0:
        h, s, v = toward(h, .14, .09 * light), s * (1 - .55 * light), v + (1 - v) * 1.1 * light
    else:
        h, s, v = toward(h, .7, -.07 * light), min(1, s * (1 - .45 * light)), v * (1 + light)
    return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(h, s, v))


def strip(color, state):
    lift = {'rest': 0, 'hover': .09, 'open': .14}[state]
    stitch_light, stitch_dark = GOLD[state]
    art = Image.new('RGBA', (LENGTH, ROWS + 1))
    put = lambda u, row, rgb, alpha=255: art.putpixel((u, row), (*rgb, alpha))
    # A gentle fall of light from the top edge to the bottom one.
    fall = [.2, .15, .1, .06, .03, 0, -.03, -.08, -.14, 0]
    for row in range(ROWS):
        edge = notch(row)
        for u in range(edge, LENGTH):
            if row in (0, ROWS - 1):
                put(u, row, tone(color, -.5 if row == 0 else -.56, lift))
                continue
            if u == edge:
                put(u, row, tone(color, -.5, lift))
                continue
            if row in (1, ROWS - 2) and u >= edge + 1 and (u - edge - 1) % 3 < 2:
                put(u, row, stitch_light if row == 1 else stitch_dark)
                continue
            # Woven speckle, faint per-pixel grain and broad patches, all low in contrast.
            light = fall[row] + .025 * mottle(u, row, 1)
            grain = lattice(u, row, 2)
            if grain < .13:
                light -= SPECK
            elif grain < .24:
                light += SPECK * .8
            else:
                light += (grain - .62) * .05
            # The cut end is worn: darker, and more so in specks.
            light -= .05 * max(0, 1 - (u - edge - 1) / 3)
            if lattice(u, row, 3) < .3 - .1 * (u - edge - 1):
                light -= SPECK
            put(u, row, tone(color, light, lift))
    # The ribbon's shadow, one art pixel lower; darker when the ribbon is lifted.
    alpha = 84 if state == 'rest' else 112
    for row in range(ROWS):
        for u in range(notch(row), LENGTH):
            if art.getpixel((u, row + 1))[3] == 0:
                put(u, row + 1, (0, 0, 0), alpha)
    return art.resize((LENGTH * PIXEL, (ROWS + 1) * PIXEL), Image.Resampling.NEAREST)


def build_bookmarks():
    """The sheet: one row of strips per ribbon, one column per state."""
    sheet = Image.new('RGBA', SHEET)
    width, height = LENGTH * PIXEL, (ROWS + 1) * PIXEL
    assert len(STATES) * width <= SHEET[0] and len(RIBBONS) * height <= SHEET[1]
    for index, (_, color) in enumerate(RIBBONS):
        for column, state in enumerate(STATES):
            sheet.paste(strip(color, state), (column * width, index * height))
    return sheet
