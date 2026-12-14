#!/usr/bin/env python3
"""Extend the shipped icon packs independently, preserving the reviewed baseline."""
import argparse
import json
import re
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

from generate_icon_pack import existing, mapping
from generate_bundled_packs import catalog, geometry, render, svg_tree

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
PACKS = ("tabler", "solar")


def tabler_key(name):
    return name.replace(":", "/") if ":" in name else "outline/" + name


def candidate_map(pack, directory=HERE):
    if pack == "tabler":
        candidates = {name: tabler_key(icon) for name, icon in
                      mapping(directory / "tabler-map.txt").items()}
    else:
        entries = json.loads((directory / "solar-map.json").read_text(encoding="utf-8"))
        candidates = dict(entries["mappings"])
    for line in (directory / "extended-map.txt").read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        tabler, solar, names = (part.strip() for part in line.split("|"))
        for name in names.split():
            if not re.fullmatch(r"[a-z][a-z0-9_]*", name):
                raise ValueError("Invalid resource: " + name)
            candidates[name] = tabler_key(tabler) if pack == "tabler" else solar
    return candidates


def baseline_ids(pack, baseline):
    array = ET.parse(baseline).getroot().find(
        "./array[@name='origram_icon_pack_builtin_" + pack + "_map']")
    if array is None or len(array) % 2:
        raise ValueError("Missing or malformed bundled map for " + pack)
    return {item.text for item in list(array)[::2]}


def source_key(pack, key, icons):
    if pack == "solar":
        key = key.removesuffix(".svg")
        # Keep filled variants filled; for outline variants prefer the shipped Linear style.
        if key.startswith("Outline/"):
            linear = "Linear/" + key.split("/", 1)[1]
            if linear in icons:
                return linear
    return key


def generate(pack, archive, res, baseline, out, directory=HERE):
    out, res = out.resolve(), res.resolve()
    if out.is_relative_to(res) or res.is_relative_to(out):
        raise ValueError("Source and output overlap")
    if out.exists() and any(out.iterdir()):
        raise ValueError("Output directory must be empty")
    files, aliases = existing(res)
    base = baseline_ids(pack, baseline)
    candidates = candidate_map(pack, directory)
    skipped, mapped, targets = {}, {}, {}
    with zipfile.ZipFile(archive) as source:
        icons = catalog(source, pack)
        if not icons:
            raise ValueError("Unrecognized " + pack + " archive")
        for name, key in sorted(candidates.items()):
            if name in base:
                continue
            sources = geometry(name, files, aliases)
            if not sources:
                skipped[name] = "resource absent"
                continue
            key = source_key(pack, key, icons)
            if key not in icons:
                skipped[name] = "SVG absent: " + key
                continue
            try:
                art = svg_tree(source.read(icons[key]))
                variants = tuple(item for original in sources for item in render(art, original))
                if not variants or len({folder for folder, _, _ in variants}) != len(variants):
                    raise ValueError("repeated or missing resource configuration")
            except (ValueError, KeyError, ET.ParseError) as error:
                skipped[name] = str(error)
                continue
            # Reuse byte-identical art only when density, format and geometry also match.
            target = targets.get(variants)
            if target is None:
                target = targets[variants] = "origram_extended_" + pack + "_" + name
                for folder, extension, data in variants:
                    dest = out / "res" / folder / (target + extension)
                    dest.parent.mkdir(parents=True, exist_ok=True)
                    dest.write_bytes(data)
            mapped[name] = target
    root = ET.Element("resources")
    array = ET.SubElement(root, "array", {"name": "origram_icon_pack_extended_" + pack + "_map"})
    for name, target in mapped.items():
        ET.SubElement(array, "item").text = name
        ET.SubElement(array, "item").text = "@drawable/" + target
    values = out / "res" / "values"
    values.mkdir(parents=True, exist_ok=True)
    ET.indent(root, space="    ")
    (values / ("origram_extended_" + pack + "_map.xml")).write_bytes(
        ET.tostring(root, encoding="utf-8", xml_declaration=True) + b"\n")
    # The array is looked up by name; keep it in shrinkResources release builds.
    raw = out / "res" / "raw"
    raw.mkdir(parents=True, exist_ok=True)
    (raw / ("origram_extended_" + pack + "_keep.xml")).write_text(
        '<resources xmlns:tools="http://schemas.android.com/tools" '
        'tools:keep="@array/origram_icon_pack_extended_' + pack + '_map"/>\n',
        encoding="utf-8")
    report = {"pack": pack, "baseline": len(base), "candidate_ids": len(candidates),
              "added": len(mapped), "total": len(base) + len(mapped), "skipped": skipped}
    (out / "report.json").write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n",
                                    encoding="utf-8")
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pack", choices=PACKS, required=True)
    parser.add_argument("--archive", type=Path, required=True)
    parser.add_argument("--res", type=Path, default=REPO / "TMessagesProj/src/main/res")
    parser.add_argument("--baseline", type=Path, default=REPO /
                        "TMessagesProj/src/main/origramIconPacks/res/values/origram_builtin_icon_packs.xml")
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    print(json.dumps(generate(args.pack, args.archive, args.res, args.baseline, args.out),
                     indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
