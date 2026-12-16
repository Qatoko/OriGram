#!/usr/bin/env python3
"""Audit checked-in pack coverage for OriGram interface drawable resources."""
import argparse
import json
from pathlib import Path
from xml.etree import ElementTree as ET

HERE = Path(__file__).resolve().parent
MAIN = HERE.parent.parent / "TMessagesProj/src/main"
PACKS = ("tabler", "solar")
PREFIXES = ("ori_native_", "ori_trial_", "origram_control_", "origram_menu_", "news_")
PENDING = HERE / "own-icon-pending.json"


def drawable_ids(res):
    return {path.name.split(".")[0] for folder in res.glob("drawable*")
            if folder.is_dir() for path in folder.iterdir()
            if path.is_file() and path.name.startswith(PREFIXES)}


def all_drawable_ids(res):
    return {path.name.split(".")[0] for folder in res.glob("drawable*")
            if folder.is_dir() for path in folder.iterdir() if path.is_file()}


def missing_targets(main, pack, own, mapped):
    available = all_drawable_ids(main / "origramIconPacks/res")
    available |= all_drawable_ids(main / "origramIconPacksExtended" / pack / "res")
    return sorted(name for name in own & mapped.keys()
                  if mapped[name] not in available)


def read_map(path, name):
    array = ET.parse(path).getroot().find("./array[@name='" + name + "']")
    if array is None or len(array) % 2:
        raise ValueError("Missing or malformed map: " + str(path))
    items = list(array)
    result = {}
    for source, target in zip(items[::2], items[1::2]):
        key, value = source.text, target.text
        if not key or not value or not value.startswith("@drawable/") or key in result:
            raise ValueError("Invalid or duplicate mapping: " + str(key))
        result[key] = value.split("/", 1)[1]
    return result


def pack_map(main, pack):
    base = main / "origramIconPacks/res"
    ext = main / "origramIconPacksExtended" / pack / "res"
    builtin = read_map(base / "values/origram_builtin_icon_packs.xml",
                       "origram_icon_pack_builtin_" + pack + "_map")
    extension = read_map(ext / "values" / ("origram_extended_" + pack + "_map.xml"),
                         "origram_icon_pack_extended_" + pack + "_map")
    if builtin.keys() & extension.keys():
        raise ValueError("Duplicate builtin and extension source: " + pack)
    return {**builtin, **extension}


def audit(main=MAIN, pending_path=PENDING):
    own = drawable_ids(main / "res")
    if not own:
        raise ValueError("No OriGram interface drawable resources found")
    known = json.loads(pending_path.read_text(encoding="utf-8"))
    report = {}
    for pack in PACKS:
        mapped = pack_map(main, pack)
        missing = own - mapped.keys()
        pending = set(known[pack])
        report[pack] = {
            "all_mapped_ids": len(mapped),
            "own_total": len(own),
            "own_mapped": len(own & mapped.keys()),
            "missing": sorted(missing),
            "missing_targets": missing_targets(main, pack, own, mapped),
            "unexpected": sorted(missing - pending),
            "stale_pending": sorted(pending - missing),
        }
    return report


def clean(report):
    return all(not r["unexpected"] and not r["stale_pending"]
               and not r["missing_targets"]
               for r in report.values())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--strict", action="store_true",
                        help="Fail on new omissions or obsolete pending entries")
    args = parser.parse_args()
    report = audit()
    print(json.dumps(report, indent=2, ensure_ascii=False))
    if args.strict and not clean(report):
        raise SystemExit(1)


if __name__ == "__main__":
    main()
