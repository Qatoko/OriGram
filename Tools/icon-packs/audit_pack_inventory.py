#!/usr/bin/env python3
"""Inventory file-backed drawable IDs, pack coverage and explicitly reviewed exceptions.

Raw drawable totals are not the denominator of ordinary interface icon coverage.
"""
import json
from collections import defaultdict

from audit_own_icons import MAIN, PACKS, all_drawable_ids, pack_map

# Deliberate exceptions verified by resource inspection, not a blanket prefix exclusion.
NATIVE_EXCEPTIONS = {
    "settings_premium": "Telegram Premium brand mark",
    "settings_stars": "Telegram Stars brand mark",
    "settings_wallet": "Multicolor Wallet brand mark",
    "settings_wallet_dark": "Multicolor Wallet brand mark, dark variant",
    "input_calendar2": "Independently tinted scheduled-message indicator",
}


def inventory(main=MAIN):
    sources = all_drawable_ids(main / "res")
    maps = {pack: pack_map(main, pack) for pack in PACKS}
    base = all_drawable_ids(main / "origramIconPacks/res")
    exceptions = {name: reason for name, reason in NATIVE_EXCEPTIONS.items()
                  if name in sources}
    by_pack = {}
    for pack, mapped in maps.items():
        targets = base | all_drawable_ids(main / "origramIconPacksExtended" / pack / "res")
        unresolved = sources - mapped.keys() - exceptions.keys()
        groups = defaultdict(list)
        for name in sorted(unresolved):
            groups[name.split("_", 1)[0]].append(name)
        by_pack[pack] = {
            "unique_mappings": len(mapped),
            "mapped_file_backed_sources": len(sources & mapped.keys()),
            "unique_replacement_drawables": len(set(mapped.values())),
            "non_file_backed_source_ids": sorted(mapped.keys() - sources),
            "missing_target_files": sorted(name for name, target in mapped.items()
                                           if target not in targets),
            "mapped_native_exceptions": sorted(mapped.keys() & exceptions.keys()),
            "unclassified_by_prefix": dict(sorted(groups.items())),
        }
    return {
        "file_backed_drawables": len(sources),
        "reviewed_native_exceptions": exceptions,
        "tabler_only": sorted(maps["tabler"].keys() - maps["solar"].keys()),
        "solar_only": sorted(maps["solar"].keys() - maps["tabler"].keys()),
        "packs": by_pack,
    }


if __name__ == "__main__":
    print(json.dumps(inventory(), indent=2, ensure_ascii=False))
