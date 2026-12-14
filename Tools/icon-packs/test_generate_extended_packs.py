import json
import tempfile
import unittest
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

from generate_extended_packs import generate, seed_mappings
from generate_icon_pack import a


class ExtendedPacksTest(unittest.TestCase):
    def test_independent_expansion_keeps_baseline_and_skips_unsupported(self):
        for pack in ("tabler", "solar"):
            with self.subTest(pack=pack), tempfile.TemporaryDirectory() as temp:
                root = Path(temp)
                res = root / "source"
                draw = res / "drawable"
                draw.mkdir(parents=True)
                for name in ("old", "new", "wide", "same", "keep"):
                    width = "30dp" if name == "wide" else "24dp"
                    (draw / (name + ".xml")).write_text(
                        '<vector xmlns:android="http://schemas.android.com/apk/res/android" '
                        'android:width="' + width + '" android:height="24dp" android:autoMirrored="true">'
                        '<path android:fillColor="#FFFFFFFF" android:pathData="M0 0H24V24Z"/></vector>')
                baseline = root / "baseline.xml"
                baseline.write_text('<resources><array name="origram_icon_pack_builtin_' + pack +
                                    '_map"><item>old</item><item>@drawable/old</item></array></resources>')
                (root / "tabler-map.txt").write_text("test|old new wide absent\n")
                (root / "solar-map.json").write_text(json.dumps({"mappings": {
                    n: "Outline/Arrows/Test.svg" for n in ("old", "new", "wide", "absent")}}))
                extra = root / "extended-map.txt"
                extra.write_text("!no semantic equivalent | !no semantic equivalent | keep\n")
                archive = root / "source.zip"
                member = ("tabler/icons/outline/test.svg" if pack == "tabler" else
                          "solar/icons/SVG/Linear/Arrows/Test.svg")
                with zipfile.ZipFile(archive, "w") as z:
                    z.writestr(member, '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" '
                               'fill="none" stroke="currentColor"><path d="M4 4L20 20"/></svg>')
                out = root / "out"
                report = generate(pack, archive, res, baseline, out, directory=root)
                self.assertEqual(report["added"], 1)
                self.assertEqual(report["total"], 2)
                self.assertEqual(set(report["skipped"]), {"wide", "absent", "keep"})
                self.assertEqual(report["skipped"]["keep"], "no semantic equivalent")
                vector = ET.parse(out / "res/drawable" /
                                  ("origram_extended_" + pack + "_new.xml")).getroot()
                self.assertEqual(vector.get(a("autoMirrored")), "true")
                self.assertEqual(vector.get(a("width")), "24dp")
                with extra.open("a") as stream:
                    stream.write("test | Linear/Arrows/Test.svg | same\n")
                repeated = generate(pack, archive, res, baseline, root / "again",
                                    directory=root, seed=out / "res")
                self.assertEqual(repeated["seeded"], 1)
                self.assertEqual(repeated["added"], 1)
                self.assertEqual(repeated["total"], 3)
                seeded = seed_mappings(pack, root / "again" / "res")
                self.assertEqual(seeded["same"], seeded["new"])


if __name__ == "__main__":
    unittest.main()
