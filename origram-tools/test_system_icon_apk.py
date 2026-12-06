#!/usr/bin/env python3
"""Synthetic binary-manifest tests; no Android SDK or signing key needed."""
import struct
import unittest

from system_icon_apk import ALIASES, ANDROID_NS, manifest_icons, patch_manifest

NONE = 0xffffffff


def fixture(utf8=True):
    strings = ["manifest", "application", "activity-alias", ANDROID_NS,
               "name", "icon", "roundIcon"] + ["org.telegram.messenger." + a for a in ALIASES.values()]
    positions, payload = [], b""
    for s in strings:
        positions.append(len(payload))
        if utf8:
            encoded = s.encode()
            payload += bytes([len(s), len(encoded)]) + encoded + b"\0"
        else:
            encoded = s.encode("utf-16le")
            payload += struct.pack("<H", len(encoded) // 2) + encoded + b"\0\0"
    start = 28 + 4 * len(strings)
    pool = (struct.pack("<HHIIIIII", 1, 28, start + len(payload), len(strings), 0,
                        0x100 if utf8 else 0, start, 0)
            + struct.pack("<" + "I" * len(positions), *positions) + payload)

    def attr(name, typ, value):
        return struct.pack("<IIIHBBI", 3, strings.index(name), NONE, 8, 0, typ, value)

    def element(name, attrs=()):
        body = struct.pack("<IIHHHHHH", NONE, strings.index(name), 20, 20, len(attrs), 0, 0, 0)
        body += b"".join(attrs)
        return struct.pack("<HHIII", 0x102, 16, 16 + len(body), 1, NONE) + body

    def end(name):
        return struct.pack("<HHIIIII", 0x103, 16, 24, 1, NONE, NONE, strings.index(name))

    body = pool + element("manifest") + element("application", [
        attr("icon", 1, 0x7f010100), attr("roundIcon", 1, 0x7f010101)])
    for i, a in enumerate(ALIASES.values()):
        body += element("activity-alias", [attr("name", 3, strings.index("org.telegram.messenger." + a)),
            attr("icon", 1, 0x7f020000 + 2*i), attr("roundIcon", 1, 0x7f020001 + 2*i)]) + end("activity-alias")
    body += end("application") + end("manifest")
    return struct.pack("<HHI", 3, 8, 8 + len(body)) + body


class IconManifestTest(unittest.TestCase):
    def test_all_palettes_utf8_and_utf16(self):
        for utf8 in (True, False):
            base = fixture(utf8)
            app, aliases = manifest_icons(base)
            for key, alias in ALIASES.items():
                with self.subTest(key=key, utf8=utf8):
                    patched = patch_manifest(base, key)
                    expected = bytearray(base)
                    for name in ("icon", "roundIcon"):
                        off = app[name]
                        src = aliases["org.telegram.messenger." + alias][name]
                        expected[off+8:off+20] = base[src+8:src+20]
                    self.assertEqual(patched, bytes(expected))
                    self.assertEqual(len(patched), len(base))

    def test_bad_manifest(self):
        with self.assertRaises(ValueError):
            patch_manifest(b"not an APK", "sky")

    def test_non_resource_attribute_rejected(self):
        base = bytearray(fixture())
        app, _ = manifest_icons(base)
        base[app["icon"] + 15] = 3
        with self.assertRaises(ValueError):
            patch_manifest(base, "sky")


if __name__ == "__main__":
    unittest.main()
