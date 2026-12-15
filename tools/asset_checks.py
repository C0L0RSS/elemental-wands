"""Compare actual exports without depending on Pillow's PNG compressor."""
from io import BytesIO
from pathlib import Path

from PIL import Image


def _rgba_png(data: bytes):
    # Pillow decodes 16-bit RGBA down to 8 bits and stops verifying at IEND.
    # These exports are always 8 bits per channel with a complete end chunk.
    if data[24:25] != b"\x08" or not data.endswith(b"\x00\x00\x00\x00IEND\xaeB\x60\x82"):
        raise ValueError("Expected a complete 8-bit PNG")
    # verify() checks the chunk CRCs and consumes the stream. Reopen to decode
    # all channels, including RGB in transparent pixels and the alpha mask.
    with Image.open(BytesIO(data), formats=["PNG"]) as image:
        image.verify()
    with Image.open(BytesIO(data), formats=["PNG"]) as image:
        if image.mode != "RGBA" or image.n_frames != 1:
            raise ValueError("Expected a single RGBA texture")
        pixels = image.tobytes()
        return image.size, image.info, pixels


def matches_export(path: Path, expected: bytes) -> bool:
    """Require exact bytes except for equivalent lossless RGBA PNG encodings."""
    if not path.is_file():
        return False
    actual = path.read_bytes()
    if actual == expected:
        return True
    if path.suffix != ".png":
        return False
    try:
        return _rgba_png(actual) == _rgba_png(expected)
    except (OSError, SyntaxError, ValueError, Image.DecompressionBombError):
        return False
