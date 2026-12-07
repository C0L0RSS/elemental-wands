"""White alpha masks for the ink printed over the hub parchment. PaperInk supplies the pigments."""
import random

from PIL import Image, ImageChops, ImageDraw


def paper_grain(paper):
    # The blue channel separates the cream fibres from the ochre flecks in the actual sheet.
    grain = paper.crop((0, 0, 360, 266)).getchannel('B').point(
        [max(190, min(252, 221 + (208 - blue) * 3)) for blue in range(256)])
    draw = ImageDraw.Draw(grain)
    rng = random.Random(7231)
    for _ in range(600):
        x, y = rng.randrange(grain.width), rng.randrange(grain.height)
        draw.line((x, y, x + rng.choice((1, 1, 2, 3)), y), fill=rng.choice((134, 161, 180)))
    return grain


def pen_line(length, seed):
    """Two texels across: the nib pools on contact and occasionally leaves a dry gap."""
    image = Image.new('L', (length, 2))
    draw = ImageDraw.Draw(image)
    rng = random.Random(seed)
    x = 0
    while x < length:
        end = x + rng.randrange(4, 16)
        draw.line((x, 0, end - 1, 0), fill=rng.choice((170, 195, 220, 247)))
        if rng.randrange(3) == 0:
            draw.line((x, 1, x + rng.randrange(1, 4), 1), fill=82)
        x = end + rng.randrange(1, 4)
        draw.line((end, 0, x - 1, 0), fill=rng.choice((38, 89, 132)))
    return image


def corners(mask, x, rows):
    nib = Image.new('L', (5, 5))
    nib.putdata([{' ': 0, '.': 84, '+': 164, '#': 255}[c] for row in rows for c in row])
    for i in range(2):
        corner = nib.transpose(Image.Transpose.FLIP_LEFT_RIGHT) if i else nib
        mask.paste(corner, (x + 5 * i, 328))
        mask.paste(corner.transpose(Image.Transpose.FLIP_TOP_BOTTOM), (x + 5 * i, 333))


def seal(size, hollow, grain):
    """Cut an octagonal stamp with an uneven rim and a hairline of bare paper inside it."""
    mask = Image.new('L', (size, size))
    draw = ImageDraw.Draw(mask)
    cut = max(3, size // 4)

    def octagon(inset, value):
        far = size - 1 - inset
        shoulder = cut + inset // 2
        other = size - 1 - shoulder
        draw.polygon([(shoulder, inset), (other, inset), (far, shoulder), (far, other),
                      (other, far), (shoulder, far), (inset, other), (inset, shoulder)], fill=value)

    octagon(0, 242)
    octagon(1, 65 if hollow else 116)
    octagon(2, 24 if hollow else 255)
    draw.line((cut + 1, 0, cut + 2, 0), fill=105)
    draw.point((size - 2, cut - 1), fill=75)
    if hollow:
        # Two short hatch marks on the lower facet of the empty impression.
        for x in (cut + 1, cut + 4):
            draw.line((x, size - 4, x + 1, size - 5), fill=125)
    return ImageChops.multiply(mask, grain.crop((86, 69, 86 + size, 69 + size)))


def brush(grain):
    # A broad pen stroke for spell categories. A handful of bristles trail off at the right.
    width = 138
    stroke = Image.new('L', (width, 13))
    draw = ImageDraw.Draw(stroke)
    ends = [(8, 78), (4, 110), (2, 126), (1, 121), (2, 134), (0, 138), (1, 127),
            (0, 135), (2, 120), (1, 129), (3, 113), (5, 97), (12, 62)]
    for y, (start, end) in enumerate(ends):
        draw.line((start, y, end - 1, y), fill=222)
        draw.line((end - 9, y, end - 1, y), fill=117)
    return ImageChops.multiply(stroke, grain.crop((45, 80, 45 + width, 93)))


def build_ink(paper):
    mask = Image.new('L', (512, 512))
    grain = paper_grain(paper)
    mask.paste(grain, (0, 0))
    mask.paste(pen_line(512, 71), (0, 320))
    mask.paste(pen_line(512, 33).transpose(Image.Transpose.FLIP_TOP_BOTTOM), (0, 322))
    mask.paste(pen_line(320, 53).transpose(Image.Transpose.TRANSPOSE), (368, 0))
    mask.paste(pen_line(320, 91).transpose(Image.Transpose.ROTATE_270), (370, 0))
    corners(mask, 0, ('   +#', '  ##.', ' #+  ', '+# . ', '#.   '))
    corners(mask, 12, ('  ###', ' ###+', '###  ', '##   ', '#+   '))
    # Each stamp is cut at its final size. The rim stays one texel wide on both a badge and a slot.
    for size in range(13, 29):
        x = (size - 13) * 32
        mask.paste(seal(size, False, grain), (x, 352))
        mask.paste(seal(size, True, grain), (x, 384))
    mask.paste(brush(grain), (0, 424))
    gauge = ImageDraw.Draw(mask)
    gauge.rectangle((1, 448, 149, 453), fill=175)
    gauge.rectangle((0, 450, 150, 451), fill=175)
    gauge.rectangle((1, 449, 149, 452), fill=45)
    for x in (38, 75, 112):
        gauge.point((x, 452), fill=158)
    image = Image.new('RGBA', mask.size, 'white')
    image.putalpha(mask)
    return image
