#!/usr/bin/env python3
"""Build the two bundled alternatives from reviewed, shared drawable mappings."""

import argparse
import math
import re
import zipfile
from contextlib import ExitStack
from pathlib import Path
from xml.etree import ElementTree as ET

from PIL import Image

from generate_icon_pack import a, existing
from generate_solar_pack import DENSITIES, raster, vector


PACKS = ("tabler", "solar")
BITMAPS = {".png", ".webp", ".jpeg", ".jpg"}


def catalog(archive, pack):
    icons = {}
    for member in archive.namelist():
        parts = member.split("/")
        if not member.endswith(".svg"):
            continue
        if pack == "tabler" and len(parts) == 4 and parts[1:3] in (
                ["icons", "outline"], ["icons", "filled"]):
            key = parts[2] + "/" + Path(parts[-1]).stem
        elif pack == "solar" and len(parts) == 6 and parts[1:3] == ["icons", "SVG"]:
            key = "/".join(parts[3:])[:-4]
        else:
            continue
        if key in icons:
            raise ValueError(f"{pack}: duplicate archive entry {key}")
        icons[key] = member
    if pack == "solar":
        short_names = {}
        for key, member in icons.items():
            style, _, name = key.split("/")
            short = style + "/" + name
            short_names.setdefault(short, []).append(member)
        icons.update({key: members[0] for key, members in short_names.items() if len(members) == 1})
    return icons


def mappings(manifest):
    result = {}
    for number, line in enumerate(manifest.read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        tabler, solar, names = (part.strip() for part in line.split("|"))
        if "/" not in solar:
            solar = "Linear/" + solar
        for name in names.split():
            if name in result or not re.fullmatch(r"[a-z][a-z0-9_]*", name):
                raise ValueError(f"{manifest}:{number}: invalid or repeated drawable {name}")
            result[name] = (tabler if "/" in tabler else "outline/" + tabler, solar)
    return result


def svg_tree(data):
    root = ET.fromstring(data)
    if root.get("viewBox") != "0 0 24 24":
        raise ValueError("unexpected icon viewport")
    for node in root.iter():
        for key in ("fill", "stroke"):
            color = node.get(key)
            if color and color != "none":
                if not re.fullmatch(r"(?:currentColor|black|white|#[0-9a-fA-F]{3,8})", color):
                    raise ValueError(f"unsupported SVG paint {color}")
                node.set(key, "#ffffff")
    if "fill" not in root.attrib:
        root.set("fill", "#ffffff")
    return root


def transform_circle_center(x, y, transform):
    # A circle and its stroke are unchanged by rotation or reflection.
    rotation = re.fullmatch(r"rotate\(([^()]+)\)", transform)
    if rotation:
        angle, *pivot = map(float, re.split(r"[ ,]+", rotation[1].strip()))
        cx, cy = pivot or (0, 0)
        cos = math.cos(math.radians(angle))
        sin = math.sin(math.radians(angle))
        return cx + cos * (x - cx) - sin * (y - cy), cy + sin * (x - cx) + cos * (y - cy)
    matrix = re.fullmatch(r"matrix\(([^()]+)\)", transform)
    if matrix:
        xx, yx, xy, yy, dx, dy = map(float, re.split(r"[ ,]+", matrix[1].strip()))
        if (math.isclose(math.hypot(xx, yx), 1) and math.isclose(math.hypot(xy, yy), 1)
                and math.isclose(xx * xy + yx * yy, 0, abs_tol=1e-9)):
            return xx * x + xy * y + dx, yx * x + yy * y + dy
    raise ValueError("unsupported SVG circle transform")


def shape_path(node):
    tag = node.tag.rsplit("}", 1)[-1]
    if tag == "path":
        return
    shape_attributes = {
        "line": {"x1", "y1", "x2", "y2"},
        "circle": {"cx", "cy", "r"},
        "ellipse": {"cx", "cy", "rx", "ry"},
        "polyline": {"points"},
        "polygon": {"points"},
        "rect": {"x", "y", "width", "height", "rx", "ry"},
    }
    if tag not in shape_attributes:
        raise ValueError(f"unsupported SVG shape {tag}")
    geometry = {key: node.attrib.pop(key) for key in shape_attributes[tag] & node.attrib.keys()}
    if tag == "line":
        path = "M{x1} {y1}L{x2} {y2}".format(**geometry)
    elif tag in ("circle", "ellipse"):
        x, y = float(geometry.get("cx", 0)), float(geometry.get("cy", 0))
        rx = float(geometry.get("r") or geometry["rx"])
        ry = float(geometry.get("r") or geometry["ry"])
        if tag == "circle" and "transform" in node.attrib:
            x, y = transform_circle_center(x, y, node.attrib.pop("transform"))
        path = f"M{x-rx:g} {y:g}a{rx:g} {ry:g} 0 1 0 {2*rx:g} 0a{rx:g} {ry:g} 0 1 0 {-2*rx:g} 0z"
    elif tag in ("polyline", "polygon"):
        path = "M" + geometry["points"] + ("z" if tag == "polygon" else "")
    else:
        x, y = float(geometry.get("x", 0)), float(geometry.get("y", 0))
        width, height = float(geometry["width"]), float(geometry["height"])
        rx = min(float(geometry.get("rx", geometry.get("ry", 0))), width / 2)
        ry = min(float(geometry.get("ry", geometry.get("rx", 0))), height / 2)
        right, bottom = x + width, y + height
        if rx and ry:
            arc = f"a{rx:g} {ry:g} 0 0 1 "
            path = (f"M{x+rx:g} {y:g}H{right-rx:g}{arc}{rx:g} {ry:g}V{bottom-ry:g}"
                    f"{arc}{-rx:g} {ry:g}H{x+rx:g}{arc}{-rx:g} {-ry:g}V{y+ry:g}{arc}{rx:g} {-ry:g}z")
        else:
            path = f"M{x:g} {y:g}H{right:g}V{bottom:g}H{x:g}z"
    node.tag = "path"
    node.set("d", path)


def render(drawable, source):
    folder = source.parent.name
    if source.suffix.lower() in BITMAPS and not source.name.endswith(".9.png"):
        with Image.open(source) as image:
            width, height = image.size
        if width != height:
            raise ValueError("non-square bitmap")
        return [(folder, ".png", raster(drawable, width, height))]

    if source.suffix != ".xml":
        raise ValueError("unsupported resource type")
    original = ET.parse(source).getroot()
    width, height = original.get(a("width")), original.get(a("height"))
    if original.tag != "vector" or not width or width != height:
        raise ValueError("resource is not a square vector")
    behavior = {a(key): original.get(a(key)) for key in
                ("autoMirrored", "tint", "tintMode", "alpha") if a(key) in original.attrib}
    try:
        paths = ET.fromstring(ET.tostring(drawable))
        for shape in paths:
            shape_path(shape)
        node = ET.fromstring(vector(paths, width, height))
        node.attrib.update(behavior)
        ET.indent(node, space="    ")
        return [(folder, ".xml", ET.tostring(node, encoding="utf-8", xml_declaration=True))]
    except ValueError:
        # A bitmap would lose vector-level tinting, alpha or layout mirroring.
        if folder != "drawable" or behavior or not re.fullmatch(r"\d+(?:\.\d+)?dp", width):
            raise ValueError("complex SVG for a qualified, mirrored or tinted vector") from None
        return [(f"drawable-{density}", ".png", raster(drawable, pixels, pixels))
                for density, scale in DENSITIES.items()
                for pixels in [max(1, round(float(width[:-2]) * scale))]]


def geometry(name, files, aliases):
    if name not in files and name not in aliases:
        return None
    seen = set()
    while name and name not in seen:
        seen.add(name)
        candidates = files.get("origram_pack_native_" + name) or files.get(name)
        if candidates:
            return candidates
        name = aliases.get(name)
    return None


def generate(archives, manifest, res, out, license_out):
    files, aliases = existing(res)
    if out.resolve().is_relative_to(res.resolve()) or res.resolve().is_relative_to(out.resolve()):
        raise ValueError("source and output overlap")
    if out.exists() and any(out.iterdir()):
        raise ValueError("output directory must be empty")
    arrays = {}
    resources = ET.Element("resources")
    for pack in PACKS:
        arrays[pack] = ET.SubElement(resources, "array", {"name": f"origram_icon_pack_builtin_{pack}_map"})
    skipped = {}
    targets = {pack: {} for pack in PACKS}
    count = 0
    with ExitStack() as stack:
        opened = {pack: stack.enter_context(zipfile.ZipFile(archives[pack])) for pack in PACKS}
        catalogs = {pack: catalog(opened[pack], pack) for pack in PACKS}
        for name, icons in sorted(mappings(manifest).items()):
            art = dict(zip(PACKS, icons))
            for pack, icon in art.items():
                if icon not in catalogs[pack]:
                    raise ValueError(f"{name}: {pack} SVG not found: {icon}")
            sources = geometry(name, files, aliases)
            if not sources:
                skipped[name] = "resource absent"
                continue
            proposed = {}
            try:
                for pack, icon in art.items():
                    drawing = svg_tree(opened[pack].read(catalogs[pack][icon]))
                    variants = tuple(item for source in sources for item in render(drawing, source))
                    if len({folder for folder, _, _ in variants}) != len(variants):
                        raise ValueError("repeated density or configuration")
                    proposed[pack] = variants
            except ValueError as error:
                skipped[name] = f"{pack}: {error}"
                continue

            for pack, variants in proposed.items():
                target = targets[pack].get(variants)
                if target is None:
                    target = targets[pack][variants] = f"origram_builtin_{pack}_{name}"
                    for folder, extension, data in variants:
                        path = out / folder / (target + extension)
                        path.parent.mkdir(parents=True, exist_ok=True)
                        path.write_bytes(data)
                ET.SubElement(arrays[pack], "item").text = name
                ET.SubElement(arrays[pack], "item").text = "@drawable/" + target
            count += 1

        if license_out:
            license_out.mkdir(parents=True, exist_ok=True)
            for pack in ("tabler",):
                name, = (n for n in opened[pack].namelist() if re.fullmatch(r"[^/]+/LICENSE", n))
                (license_out / f"{pack}.txt").write_bytes(opened[pack].read(name))

    values = out / "values"
    values.mkdir(parents=True, exist_ok=True)
    ET.indent(resources, space="    ")
    (values / "origram_builtin_icon_packs.xml").write_bytes(
        ET.tostring(resources, encoding="utf-8", xml_declaration=True) + b"\n")
    return count, skipped


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for pack in PACKS:
        parser.add_argument("--" + pack, type=Path, required=True)
    parser.add_argument("--manifest", type=Path, default=Path(__file__).with_name("bundled-map.txt"))
    parser.add_argument("--res", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--license-out", type=Path)
    args = parser.parse_args()
    count, skipped = generate({pack: getattr(args, pack) for pack in PACKS},
                              args.manifest, args.res, args.out, args.license_out)
    print(f"{count} drawable IDs in both bundles")
    for name, reason in skipped.items():
        print(f"{name}: {reason}")


if __name__ == "__main__":
    main()
