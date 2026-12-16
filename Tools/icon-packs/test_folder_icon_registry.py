import re
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

from audit_own_icons import MAIN, pack_map


class FolderIconRegistryTest(unittest.TestCase):
    def test_folder_grid_and_synchronized_icon_resources(self):
        java = (MAIN / "java/org/telegram/ui/Components/FilterTabsView.java").read_text(encoding="utf-8")
        arrays = {}
        for name in ("FOLDER_ICON_KEYS", "FOLDER_EMOTICONS", "FOLDER_ICON_RES",
                     "FOLDER_ICON_NAMES_RU", "FOLDER_ICON_NAMES_EN"):
            match = re.search(r"\b" + name + r" = \{([^\n]+)\};", java)
            self.assertIsNotNone(match, name)
            arrays[name] = match.group(1).split(", ")
            self.assertEqual(len(arrays[name]), 35, name)
            self.assertEqual(len(set(arrays[name])), 35, name)
        self.assertEqual(arrays["FOLDER_ICON_KEYS"][-5:],
                         ['"cinema"', '"code"', '"camera"', '"food"', '"shopping"'])
        self.assertEqual(arrays["FOLDER_EMOTICONS"][-5:],
                         ['"🎬"', '"💻"', '"📷"', '"🍴"', '"🛍"'])
        # 35 manual icons + the automatic option = six complete rows.
        self.assertEqual((len(arrays["FOLDER_ICON_KEYS"]) + 1) % 6, 0)
        for pack in ("tabler", "solar"):
            mapping = pack_map(MAIN, pack)
            for value in arrays["FOLDER_ICON_RES"][-5:]:
                name = value.split(".")[-1]
                native = MAIN / "res/drawable" / (name + ".xml")
                target = MAIN / "origramIconPacksExtended" / pack / "res/drawable" / (mapping[name] + ".xml")
                self.assertEqual(ET.parse(native).getroot().tag, "vector")
                self.assertEqual(ET.parse(target).getroot().tag, "vector")
