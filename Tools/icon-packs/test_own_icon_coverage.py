import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from audit_own_icons import audit, clean, drawable_ids, read_map


class OwnIconCoverageTest(unittest.TestCase):
    def test_no_new_unmapped_own_icons(self):
        report = audit()
        self.assertTrue(clean(report), str(report))

    def test_new_and_stale_pending_are_rejected(self):
        self.assertFalse(clean({"tabler": {"unexpected": ["new"], "stale_pending": []}}))
        self.assertFalse(clean({"solar": {"unexpected": [], "stale_pending": ["old"]}}))
        self.assertTrue(clean({"solar": {"unexpected": [], "stale_pending": []}}))

    def test_scope_and_density_deduplication(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name in ("drawable", "drawable-hdpi"):
                (root / name).mkdir()
                (root / name / "ori_native_test.xml").touch()
            (root / "drawable" / "origram_menu_test.xml").touch()
            (root / "drawable" / "origram_icon_dark_background.xml").touch()
            self.assertEqual(drawable_ids(root), {"ori_native_test", "origram_menu_test"})

    def test_duplicate_mapping_rejected(self):
        with TemporaryDirectory() as tmp:
            path = Path(tmp) / "map.xml"
            path.write_text('<resources><array name="test"><item>same</item>'
                            '<item>@drawable/a</item><item>same</item>'
                            '<item>@drawable/b</item></array></resources>', encoding="utf-8")
            with self.assertRaises(ValueError):
                read_map(path, "test")
