#!/usr/bin/env python3
"""Stage both complete icon-pack candidates and optionally install the checked-in resources."""
import argparse
import json
import os
import shutil
import sys
import tempfile
from pathlib import Path
from xml.etree import ElementTree as ET

from PIL import Image
from generate_extended_packs import PACKS, REPO, baseline_ids, generate, seed_mappings
from generate_icon_pack import existing

ROOT = REPO / "TMessagesProj/src/main"
BASELINE = ROOT / "origramIconPacks/res/values/origram_builtin_icon_packs.xml"
DESTINATION = ROOT / "origramIconPacksExtended"


def validate(pack, root, baseline, res, report):
    mapped = seed_mappings(pack, root)
    base = baseline_ids(pack, baseline)
    if set(mapped) & base or report["total"] != len(base) + len(mapped):
        raise ValueError("Inconsistent generated map: " + pack)
    files, aliases = existing(res)
    if any(name not in files and name not in aliases for name in mapped):
        raise ValueError("Generated source is not an Android resource")
    for path in root.rglob("*"):
        if not path.is_file():
            continue
        if path.suffix == ".xml":
            ET.parse(path)
        elif path.suffix == ".png":
            with Image.open(path) as image:
                image.verify()
        else:
            raise ValueError("Unexpected generated resource: " + str(path))


def install_both(staging, destination):
    # Both packs are generated and validated before replacing either checked-in tree.
    installed = []
    try:
        for pack in PACKS:
            target = destination / pack / "res"
            target.parent.mkdir(parents=True, exist_ok=True)
            backup = staging / pack / "previous"
            had_previous = target.exists()
            if had_previous:
                os.replace(target, backup)
            try:
                os.replace(staging / pack / "res", target)
            except Exception:
                if had_previous:
                    os.replace(backup, target)
                raise
            installed.append((target, backup, had_previous))
    except Exception:
        for target, backup, had_previous in reversed(installed):
            shutil.rmtree(target)
            if had_previous:
                os.replace(backup, target)
        raise


def sync(archives, res=ROOT / "res", baseline=BASELINE, destination=DESTINATION, apply=False):
    for archive in archives.values():
        if not archive.is_file():
            raise FileNotFoundError(archive)
    if apply:
        destination.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="origram-icons-",
                                     dir=destination.parent if apply else None) as temporary:
        stage = Path(temporary)
        reports = {}
        for pack in PACKS:
            out = stage / pack
            seed = destination / pack / "res"
            reports[pack] = generate(pack, archives[pack], res, baseline, out,
                                     seed=seed if seed.is_dir() else None)
            validate(pack, out / "res", baseline, res, reports[pack])
        if apply:
            install_both(stage, destination)
        return reports


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tabler", type=Path, required=True)
    parser.add_argument("--solar", type=Path, required=True)
    parser.add_argument("--apply", action="store_true", help="Install validated trees; otherwise audit only")
    args = parser.parse_args()
    reports = sync({pack: getattr(args, pack) for pack in PACKS}, apply=args.apply)
    print(json.dumps({"installed": args.apply, "packs": reports}, indent=2, ensure_ascii=False))
    if not args.apply:
        print("Audit only: use --apply to install both validated extensions.", file=sys.stderr)


if __name__ == "__main__":
    main()
