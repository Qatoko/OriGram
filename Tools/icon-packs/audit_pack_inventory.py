#!/usr/bin/env python3
"""Inventory file-backed drawable IDs, pack coverage and explicitly reviewed exceptions.

Raw drawable totals are not the denominator of ordinary interface icon coverage.
"""
import json
from collections import defaultdict
from xml.etree import ElementTree as ET

from audit_own_icons import MAIN, PACKS, all_drawable_ids, pack_map

# Deliberate exceptions verified by resource inspection, not a blanket prefix exclusion.
NATIVE_EXCEPTIONS = {
    "settings_premium": "Telegram Premium brand mark",
    "settings_stars": "Telegram Stars brand mark",
    "settings_wallet": "Multicolor Wallet brand mark",
    "settings_wallet_dark": "Multicolor Wallet brand mark, dark variant",
    "outline_gram_24": "Gram currency brand mark, outline",
    "settings_gram_24": "Gram currency brand mark, filled",
    "mini_gram_14": "Gram currency brand mark, monochrome 14dp",
    "mini_gram_16": "Gram currency brand mark, blue and white 16dp",
    "mini_gram_24": "Gram currency brand mark, monochrome 24dp",
    "mini_gram_72": "Gram currency brand mark, blue and white 72dp",
    "mini_gram_72_white": "Gram currency brand mark, translucent white gradient 72dp",
    "input_calendar2": "Independently tinted scheduled-message indicator",
    "photo_placeholder_in": "Translucent photo placeholder layer-list background",
    "photo_tooltip2": "Density-specific tooltip pointer background",
    "call_custom_notification_icon": "Composite notification brand artwork with blue circular background",
    "call_notification_bg": "Call notification rounded background",
    "call_notification_line": "Call notification divider with LTR inset",
    "call_notification_line_rtl": "Call notification divider with RTL inset",
    "ic_call_notification_answer": "System notification bitmap wrapper with green answer tint",
    "ic_call_notification_decline": "System notification bitmap wrapper with red decline tint",
    "ic_call": "Native system notification answer bitmap referenced by tinted layer-list",
    "ic_call_end_white_24dp": "Native system notification end-call bitmap used by Notification.Builder and tinted layer-list",
    "calls_pip_outershadow": "Stretchable nine-patch window shadow used by VoIPPiPView",
}


def drawable_aliases(res):
    """Include drawable references declared in every values configuration."""
    aliases = defaultdict(set)
    for folder in sorted(res.glob("values*")):
        if not folder.is_dir():
            continue
        for path in sorted(folder.glob("*.xml")):
            for node in ET.parse(path).getroot().findall("item"):
                value = (node.text or "").strip()
                name = node.get("name")
                if node.get("type") == "drawable" and name and value.startswith("@drawable/"):
                    aliases[name].add(value.split("/", 1)[1])
    return dict(aliases)


def inventory(main=MAIN):
    files = all_drawable_ids(main / "res")
    aliases = drawable_aliases(main / "res")
    # These are artwork implementation IDs, not independent UI controls.
    backing = {name for name in files
               if name.startswith(("origram_pack_native_", "origram_pack_tabler_"))}
    sources = (files | aliases.keys()) - backing
    maps = {pack: pack_map(main, pack) for pack in PACKS}
    base = all_drawable_ids(main / "origramIconPacks/res")
    exceptions = {name: reason for name, reason in NATIVE_EXCEPTIONS.items()
                  if name in sources}
    by_pack = {}
    for pack, mapped in maps.items():
        targets = base | all_drawable_ids(main / "origramIconPacksExtended" / pack / "res")
        # A map entry alone does not establish a valid replacement.
        valid_mapped = {name for name, target in mapped.items()
                        if name in sources and target in targets and name not in exceptions}
        native_only = exceptions.keys() - mapped.keys()
        unclassified = sources - mapped.keys() - exceptions.keys()
        classified = valid_mapped | native_only
        unresolved = sources - classified
        groups = defaultdict(list)
        for name in sorted(unclassified):
            groups[name.split("_", 1)[0]].append(name)
        by_pack[pack] = {
            "unique_mappings": len(mapped),
            "valid_mapped_source_ids": len(valid_mapped),
            "native_only_source_ids": len(native_only),
            "classified_source_ids": len(classified),
            "unresolved_source_ids": len(unresolved),
            "unclassified_source_ids": len(unclassified),
            "invalid_mapped_source_ids": sorted((sources & mapped.keys()) - valid_mapped),
            "mapped_file_backed_sources": len(files & mapped.keys()),
            "mapped_alias_sources": len(aliases.keys() & mapped.keys()),
            "mapped_source_ids": len(sources & mapped.keys()),
            "unique_replacement_drawables": len(set(mapped.values())),
            "non_file_backed_source_ids": sorted(mapped.keys() - files),
            "unknown_source_ids": sorted(mapped.keys() - sources),
            "missing_target_files": sorted(name for name, target in mapped.items()
                                           if target not in targets),
            "mapped_native_exceptions": sorted(mapped.keys() & exceptions.keys()),
            "unclassified_by_prefix_counts": {prefix: len(names) for prefix, names in
                                              sorted(groups.items(), key=lambda item: (-len(item[1]), item[0]))},
            "unclassified_by_prefix": dict(sorted(groups.items())),
        }
    return {
        "file_backed_drawables": len(files),
        "drawable_aliases": len(aliases),
        "pack_artwork_implementation_ids": len(backing),
        "source_inventory_ids": len(sources),
        "reviewed_native_exceptions": exceptions,
        "tabler_only": sorted(maps["tabler"].keys() - maps["solar"].keys()),
        "solar_only": sorted(maps["solar"].keys() - maps["tabler"].keys()),
        "packs": by_pack,
    }


if __name__ == "__main__":
    print(json.dumps(inventory(), indent=2, ensure_ascii=False))
