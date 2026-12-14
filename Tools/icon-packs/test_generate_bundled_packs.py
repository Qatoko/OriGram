import tempfile
import unittest
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

from PIL import Image

from generate_bundled_packs import PACKS, generate, render, svg_tree
from generate_icon_pack import a


class BundledPacksTest(unittest.TestCase):
    def test_rotated_and_reflected_solar_circles_stay_vector_drawables(self):
        svg = svg_tree(b'<svg viewBox="0 0 24 24" fill="none" stroke="black">'
                       b'<circle r="1" transform="matrix(1 0 0 -1 12 8)"/>'
                       b'<circle cx="8" cy="10" r="2" transform="rotate(-45 8 10)"/></svg>')
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary) / "drawable"
            folder.mkdir()
            source = folder / "info.xml"
            source.write_text('<vector xmlns:android="http://schemas.android.com/apk/res/android" '
                              'android:width="18dp" android:height="18dp" android:tint="#123456"/>')
            (qualifier, extension, data), = render(svg, source)
            self.assertEqual((qualifier, extension), ("drawable", ".xml"))
            vector = ET.fromstring(data)
            self.assertEqual(vector.get(a("tint")), "#123456")
            self.assertEqual(vector[0].get(a("pathData")).split("a")[0], "M11 8")
            self.assertEqual(vector[1].get(a("pathData")).split("a")[0], "M6 10")

    def test_packs_share_coverage_and_keep_geometry_and_mirroring(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            source = root / "source"
            for folder in ("drawable", "drawable-hdpi", "values"):
                (source / folder).mkdir(parents=True)
            (source / "drawable/origram_pack_native_back.xml").write_text(
                '<vector xmlns:android="http://schemas.android.com/apk/res/android" '
                'android:width="18dp" android:height="18dp" android:autoMirrored="true"/>')
            (source / "values/aliases.xml").write_text(
                '<resources><item name="back" type="drawable">'
                '@drawable/origram_pack_native_back</item></resources>')
            Image.new("RGBA", (30, 30)).save(source / "drawable-hdpi/find.png")
            Image.new("RGBA", (30, 20)).save(source / "drawable-hdpi/wide.png")
            members = {
                "tabler": "tabler/icons/outline/test.svg",
                "solar": "solar/icons/SVG/Linear/Arrows/Test.svg",
            }
            archives = {}
            for pack, member in members.items():
                archives[pack] = root / f"{pack}.zip"
                with zipfile.ZipFile(archives[pack], "w") as archive:
                    shape = '<path d="M4 4L20 20"/>'
                    archive.writestr(member,
                                     '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" '
                                     'fill="none" stroke="currentColor">' + shape + '</svg>')
            manifest = root / "map.txt"
            manifest.write_text("test|Test|back find wide\n")
            out = root / "out"
            count, skipped = generate(archives, manifest, source, out, license_out=None)
            self.assertEqual(count, 2)
            self.assertIn("wide", skipped)
            arrays = ET.parse(out / "values/origram_builtin_icon_packs.xml").getroot()
            for pack, array in zip(PACKS, arrays):
                self.assertEqual([item.text for item in array][::2], ["back", "find"])
                vector = ET.parse(out / f"drawable/origram_builtin_{pack}_back.xml").getroot()
                self.assertEqual(vector.get(a("width")), "18dp")
                self.assertEqual(vector.get(a("autoMirrored")), "true")
                with Image.open(out / f"drawable-hdpi/origram_builtin_{pack}_find.png") as bitmap:
                    self.assertEqual(bitmap.size, (30, 30))
                    self.assertIsNotNone(bitmap.getbbox())


if __name__ == "__main__":
    unittest.main()
