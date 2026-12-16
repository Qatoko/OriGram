import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from xml.etree import ElementTree as ET

from audit_pack_inventory import inventory


class PackInventoryTest(unittest.TestCase):
    def test_inventory_deduplicates_and_separates_unclassified(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            for qualifier in ("drawable", "drawable-hdpi"):
                directory = root / "res" / qualifier
                directory.mkdir(parents=True)
                for name in ("msg_demo", "settings_premium", "background_demo"):
                    (directory / (name + ".xml")).touch()
            base = root / "origramIconPacks/res"
            (base / "values").mkdir(parents=True)
            (base / "drawable").mkdir()
            (base / "drawable/replacement.xml").touch()
            doc = ET.Element("resources")
            for pack in ("tabler", "solar"):
                array = ET.SubElement(doc, "array", name="origram_icon_pack_builtin_" + pack + "_map")
                if pack == "tabler":
                    ET.SubElement(array, "item").text = "msg_demo"
                    ET.SubElement(array, "item").text = "@drawable/replacement"
                ext = root / "origramIconPacksExtended" / pack / "res/values"
                ext.mkdir(parents=True)
                node = ET.Element("resources")
                ET.SubElement(node, "array", name="origram_icon_pack_extended_" + pack + "_map")
                ET.ElementTree(node).write(ext / ("origram_extended_" + pack + "_map.xml"))
            ET.ElementTree(doc).write(base / "values/origram_builtin_icon_packs.xml")
            report = inventory(root)
            self.assertEqual(report["file_backed_drawables"], 3)
            self.assertEqual(report["tabler_only"], ["msg_demo"])
            self.assertEqual(report["solar_only"], [])
            self.assertIn("settings_premium", report["reviewed_native_exceptions"])
            self.assertEqual(report["packs"]["tabler"]["missing_target_files"], [])
            self.assertEqual(report["packs"]["solar"]["unclassified_by_prefix"],
                             {"background": ["background_demo"], "msg": ["msg_demo"]})
            (base / "drawable/replacement.xml").unlink()
            self.assertEqual(inventory(root)["packs"]["tabler"]["missing_target_files"], ["msg_demo"])
