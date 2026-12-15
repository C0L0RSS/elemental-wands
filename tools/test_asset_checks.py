"""Regression tests for comparing generated textures and binary resources."""
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from PIL import Image, PngImagePlugin

if __package__:
    from .asset_checks import matches_export
else:
    from asset_checks import matches_export


def encode(image, level=6, **options):
    stream = BytesIO()
    image.save(stream, format="PNG", compress_level=level, **options)
    return stream.getvalue()


class ExportCheckTests(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.path = Path(temp.name) / "texture.png"
        self.image = Image.new("RGBA", (16, 16), (24, 50, 80, 255))
        self.image.putpixel((0, 0), (4, 9, 7, 0))
        self.expected = encode(self.image)

    def test_same_pixels_different_compression(self):
        other = encode(self.image, level=0)
        self.assertNotEqual(other, self.expected)
        self.path.write_bytes(other)
        self.assertTrue(matches_export(self.path, self.expected))
        self.assertEqual(self.path.read_bytes(), other)

    def test_pixel_changes_including_hidden_rgb_and_alpha(self):
        for xy, color in [((1, 1), (23, 50, 80, 255)), ((0, 0), (5, 9, 7, 0)),
                          ((0, 0), (4, 9, 7, 1))]:
            with self.subTest(xy=xy, color=color):
                changed = self.image.copy()
                changed.putpixel(xy, color)
                self.path.write_bytes(encode(changed))
                self.assertFalse(matches_export(self.path, self.expected))

    def test_metadata_size_and_mode(self):
        metadata = PngImagePlugin.PngInfo()
        metadata.add_text("source", "different")
        for changed in [encode(self.image, pnginfo=metadata), encode(self.image.convert("RGB")),
                        encode(Image.frombytes("RGBA", (32, 8), self.image.tobytes()))]:
            self.path.write_bytes(changed)
            self.assertFalse(matches_export(self.path, self.expected))

    def test_missing_truncated_or_bad_checksum(self):
        self.assertFalse(matches_export(self.path, self.expected))
        corrupt = bytearray(self.expected)
        corrupt[corrupt.index(b"IDAT") + 4] ^= 1
        for changed in [b"invalid", self.expected[:30], self.expected[:-1],
                        self.expected + b"trailer", corrupt]:
            self.path.write_bytes(changed)
            self.assertFalse(matches_export(self.path, self.expected))

    def test_non_png_stays_byte_exact(self):
        path = self.path.with_suffix(".json")
        path.write_bytes(b"{}\n")
        self.assertTrue(matches_export(path, b"{}\n"))
        self.assertFalse(matches_export(path, b"{}\r\n"))


if __name__ == "__main__":
    unittest.main()
