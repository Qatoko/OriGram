import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from xml.etree import ElementTree as ET

from audit_pack_inventory import drawable_aliases, inventory


class PackInventoryTest(unittest.TestCase):
    def test_inventory_deduplicates_and_separates_unclassified(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            for qualifier in ("drawable", "drawable-hdpi"):
                directory = root / "res" / qualifier
                directory.mkdir(parents=True)
                for name in ("msg_demo", "settings_premium", "outline_gram_24", "settings_gram_24", "background_demo", "mini_gram_14", "mini_gram_16", "mini_gram_24", "mini_gram_72", "mini_gram_72_white", "photo_placeholder_in", "photo_tooltip2", "call_custom_notification_icon", "call_notification_bg", "call_notification_line", "call_notification_line_rtl", "ic_call_notification_answer", "ic_call_notification_decline", "ic_call", "ic_call_end_white_24dp", "calls_pip_outershadow"):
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
            values = root / "res/values"
            values.mkdir()
            (values / "aliases.xml").write_text(
                '<resources><item type="drawable" name="menu_demo">'
                '@drawable/origram_pack_native_menu_demo</item></resources>', encoding="utf-8")
            (root / "res/drawable/origram_pack_native_menu_demo.xml").touch()
            report = inventory(root)
            self.assertEqual(report["file_backed_drawables"], 22)
            self.assertEqual(report["drawable_aliases"], 1)
            self.assertEqual(report["source_inventory_ids"], 22)
            self.assertEqual(report["pack_artwork_implementation_ids"], 1)
            self.assertEqual(report["tabler_only"], ["msg_demo"])
            self.assertEqual(report["solar_only"], [])
            self.assertIn("settings_premium", report["reviewed_native_exceptions"])
            self.assertIn("outline_gram_24", report["reviewed_native_exceptions"])
            self.assertIn("settings_gram_24", report["reviewed_native_exceptions"])
            self.assertIn("mini_gram_14", report["reviewed_native_exceptions"])
            self.assertIn("mini_gram_16", report["reviewed_native_exceptions"])
            self.assertIn("mini_gram_24", report["reviewed_native_exceptions"])
            self.assertIn("mini_gram_72", report["reviewed_native_exceptions"])
            self.assertIn("mini_gram_72_white", report["reviewed_native_exceptions"])
            self.assertIn("photo_placeholder_in", report["reviewed_native_exceptions"])
            self.assertIn("photo_tooltip2", report["reviewed_native_exceptions"])
            self.assertIn("call_custom_notification_icon", report["reviewed_native_exceptions"])
            self.assertIn("call_notification_bg", report["reviewed_native_exceptions"])
            self.assertIn("call_notification_line", report["reviewed_native_exceptions"])
            self.assertIn("call_notification_line_rtl", report["reviewed_native_exceptions"])
            self.assertIn("ic_call_notification_answer", report["reviewed_native_exceptions"])
            self.assertIn("ic_call_notification_decline", report["reviewed_native_exceptions"])
            self.assertIn("ic_call", report["reviewed_native_exceptions"])
            self.assertIn("ic_call_end_white_24dp", report["reviewed_native_exceptions"])
            self.assertIn("calls_pip_outershadow", report["reviewed_native_exceptions"])
            self.assertEqual(report["packs"]["tabler"]["missing_target_files"], [])
            self.assertEqual(report["packs"]["solar"]["unclassified_by_prefix"],
                             {"background": ["background_demo"], "menu": ["menu_demo"], "msg": ["msg_demo"]})
            (base / "drawable/replacement.xml").unlink()
            self.assertEqual(inventory(root)["packs"]["tabler"]["missing_target_files"], ["msg_demo"])

    def test_drawable_alias_inventory(self):
        with TemporaryDirectory() as tmp:
            res = Path(tmp)
            for qualifier, target in (("values", "origram_pack_native_menu_demo"),
                                      ("values-night", "origram_pack_tabler_menu_demo")):
                folder = res / qualifier
                folder.mkdir()
                (folder / "aliases.xml").write_text(
                    '<resources><item type="drawable" name="menu_demo">'
                    '@drawable/' + target + '</item>'
                    '<item type="id" name="ignored"/></resources>', encoding="utf-8")
            self.assertEqual(drawable_aliases(res), {
                "menu_demo": {"origram_pack_native_menu_demo", "origram_pack_tabler_menu_demo"}
            })
