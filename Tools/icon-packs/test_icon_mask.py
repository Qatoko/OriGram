import tempfile
import unittest
from io import BytesIO
from pathlib import Path
from xml.etree import ElementTree as ET
from PIL import Image
from icon_mask import a, original_mask, recolor_variant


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
