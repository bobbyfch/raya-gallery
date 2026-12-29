"""Check fixture pixels against the original formula without creating device media."""
from pathlib import Path
import random
import runpy
import unittest
import zlib

generate = runpy.run_path(str(Path(__file__).with_name("generate-gallery-corpus.py")))["image"]


class GalleryCorpusTest(unittest.TestCase):
    def test_scanlines_preserve_pixels_at_tile_and_album_boundaries(self):
        for size in (64, 96, 128):
            for index in (0, 1, 999, 1000, 49999, 99999):
                with self.subTest(size=size, index=index):
                    png = generate(index, size)
                    marker = png.index(b"IDAT")
                    length = int.from_bytes(png[marker-4:marker], "big")
                    raw = zlib.decompress(png[marker+4:marker+4+length])
                    rng = random.Random(index)
                    colors = [rng.randrange(256) for _ in range(6)]
                    expected = bytearray()
                    for y in range(size):
                        expected.append(0)
                        for x in range(size):
                            p = 3 * ((x // 16 + y // 16 + index) % 2)
                            expected.extend((colors[p], (colors[p+1]+y) % 256, (colors[p+2]+x) % 256))
                    self.assertEqual(raw, expected)


if __name__ == "__main__":
    unittest.main()
