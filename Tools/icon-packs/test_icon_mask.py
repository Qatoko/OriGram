import tempfile
import unittest
from io import BytesIO
from pathlib import Path
from xml.etree import ElementTree as ET
from PIL import Image
from icon_mask import a, original_mask, recolor_variant, render_preserving_mask


class IconMaskTest(unittest.TestCase):
    def test_dark_vector_color(self):
        with tempfile.TemporaryDirectory() as temp:
            source = Path(temp) / "wallet.xml"
            source.write_text('<vector xmlns:android="http://schemas.android.com/apk/res/android">'
                              '<path android:fillColor="#1A1D21"/><path android:fillColor="#00000000"/></vector>')
            self.assertEqual(original_mask(source), (26, 29, 33, 255))
            white = b'<vector xmlns:android="http://schemas.android.com/apk/res/android"><path android:fillColor="#FFFFFFFF"/></vector>'
            root = ET.fromstring(recolor_variant(".xml", white, original_mask(source)))
            self.assertEqual(root[0].get(a("fillColor")), "#FF1A1D21")
            source.write_text(source.read_text().replace("#00000000", "#FF0000"))
            with self.assertRaises(ValueError):
                original_mask(source)

    def test_rectangular_bitmap_fits_native_ink_without_stretching(self):
        svg = ET.fromstring('<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" '
                            'viewBox="0 0 24 24"><path fill="white" d="M2 4H22V14H2Z"/></svg>')
        with tempfile.TemporaryDirectory() as temp:
            for density, factor in (("mdpi", 1), ("xhdpi", 2)):
                with self.subTest(density=density):
                    folder = Path(temp) / ("drawable-" + density)
                    folder.mkdir()
                    source = folder / "test.png"
                    bitmap = Image.new("RGBA", (30 * factor, 20 * factor))
                    bitmap.paste((12, 34, 56, 128),
                                 (4 * factor, 6 * factor, 24 * factor, 18 * factor))
                    bitmap.save(source)

                    def vector_renderer(*args):
                        self.fail("A fitted bitmap should bypass the vector renderer")

                    (qualifier, extension, data), = render_preserving_mask(
                        svg, source, vector_renderer, fit=True)
                    self.assertEqual((qualifier, extension), (folder.name, ".png"))
                    with Image.open(BytesIO(data)) as output:
                        self.assertEqual(output.size, bitmap.size)
                        self.assertEqual(output.getpixel((14 * factor, 12 * factor)), (12, 34, 56, 128))
                        self.assertEqual(output.getchannel("A").getbbox(),
                                         (4 * factor, 7 * factor, 24 * factor, 17 * factor))

    def test_raster_alpha_and_color(self):
        with tempfile.TemporaryDirectory() as temp:
            source = Path(temp) / "test.png"
            im = Image.new("RGBA", (3, 3), (10, 20, 30, 128))
            im.putpixel((0, 0), (255, 0, 0, 0))
            im.save(source)
            self.assertEqual(original_mask(source), (10, 20, 30, 128))
            buf = BytesIO()
            Image.new("RGBA", (3, 3), (255, 255, 255, 200)).save(buf, format="PNG")
            out = Image.open(BytesIO(recolor_variant(".png", buf.getvalue(), original_mask(source))))
            self.assertEqual(out.getpixel((1, 1)), (10, 20, 30, 100))
            im.putpixel((0, 0), (255, 0, 0, 128))
            im.save(source)
            with self.assertRaises(ValueError):
                original_mask(source)


if __name__ == "__main__":
    unittest.main()
