"""Preserve the original monochrome paint and reject resource-specific artwork."""
from collections import Counter
from io import BytesIO
from xml.etree import ElementTree as ET

from PIL import Image

from generate_solar_pack import raster

ANDROID = "http://schemas.android.com/apk/res/android"
ET.register_namespace("android", ANDROID)


def a(name):
    return "{" + ANDROID + "}" + name


def parse_color(value):
    value = {"@android:color/white": "#ffffff", "@android:color/black": "#000000",
             "@android:color/transparent": "#00000000", "white": "#ffffff",
             "black": "#000000", "transparent": "#00000000"}.get(value, value)
    if not value.startswith("#"):
        raise ValueError("dynamic vector paint needs review")
    hex_value = value[1:]
    if len(hex_value) in (3, 4):
        hex_value = "".join(c * 2 for c in hex_value)
    if len(hex_value) == 6:
        hex_value = "ff" + hex_value
    if len(hex_value) != 8:
        raise ValueError("unsupported vector paint")
    alpha, red, green, blue = bytes.fromhex(hex_value)
    return red, green, blue, alpha


def original_mask(source):
    if source.suffix.lower() == ".xml":
        root = ET.parse(source).getroot()
        if root.tag != "vector":
            raise ValueError("not a vector")
        colors = set()
        for node in root.iter():
            if node is not root and (a("name") in node.attrib or node.tag not in ("path", "group")):
                raise ValueError("named or complex vector requires review")
            for key, alpha_key in (("fillColor", "fillAlpha"), ("strokeColor", "strokeAlpha")):
                value = node.get(a(key))
                if value is None:
                    continue
                color = parse_color(value)
                if color[3]:
                    if node.get(a(alpha_key), "1") not in ("1", "1.0"):
                        raise ValueError("layered vector opacity requires review")
                    colors.add(color)
        if len(colors) != 1:
            raise ValueError("non-monochrome vector requires review")
        return next(iter(colors))
    if source.name.endswith(".9.png"):
        raise ValueError("nine-patch needs review")
    with Image.open(source) as image:
        rgba = image.convert("RGBA")
        pixels = list(rgba.getdata())
    max_alpha = max((p[3] for p in pixels), default=0)
    if not max_alpha:
        raise ValueError("empty bitmap")
    # Ignore nearly transparent antialiasing fringes, not visible secondary colors.
    visible = Counter(p[:3] for p in pixels if p[3] >= min(64, max_alpha))
    red, green, blue = visible.most_common(1)[0][0]
    if any(max(abs(c[0] - red), abs(c[1] - green), abs(c[2] - blue)) > 12 for c in visible):
        raise ValueError("non-monochrome bitmap requires review")
    return red, green, blue, max_alpha


def recolor_variant(extension, data, color):
    if color == (255, 255, 255, 255):
        return data
    red, green, blue, alpha = color
    if extension == ".xml":
        root = ET.fromstring(data)
        paint = f"#{alpha:02X}{red:02X}{green:02X}{blue:02X}"
        for node in root.iter():
            for key in ("fillColor", "strokeColor"):
                value = node.get(a(key))
                if value and parse_color(value) == (255, 255, 255, 255):
                    node.set(a(key), paint)
        ET.indent(root, space="    ")
        return ET.tostring(root, encoding="utf-8", xml_declaration=True)
    if extension != ".png":
        raise ValueError("unexpected generated format")
    with Image.open(BytesIO(data)) as image:
        mask = image.convert("RGBA").getchannel("A")
    if alpha != 255:
        mask = mask.point(lambda v: (v * alpha + 127) // 255)
    output = Image.new("RGBA", mask.size, (red, green, blue, 255))
    output.putalpha(mask)
    buffer = BytesIO()
    output.save(buffer, format="PNG", optimize=True)
    return buffer.getvalue()


def fit_bitmap(art, source):
    # Match the native ink bounds and alignment without stretching the SVG or
    # changing the bitmap's intrinsic size at this density.
    with Image.open(source) as image:
        size = image.size
        left, top, right, bottom = image.convert("RGBA").getchannel("A").getbbox()
    with Image.open(BytesIO(raster(art, 96, 96))) as image:
        mask = image.convert("RGBA").getchannel("A")
    bounds = mask.getbbox()
    if bounds is None:
        raise ValueError("empty replacement SVG")
    ink = mask.crop(bounds)
    scale = min((right - left) / ink.width, (bottom - top) / ink.height)
    width, height = max(1, round(ink.width * scale)), max(1, round(ink.height * scale))
    mask = Image.new("L", size)
    mask.paste(ink.resize((width, height), Image.Resampling.LANCZOS),
               ((left + right - width) // 2, (top + bottom - height) // 2))
    image = Image.new("RGBA", size, (255, 255, 255, 255))
    image.putalpha(mask)
    output = BytesIO()
    image.save(output, format="PNG", optimize=True)
    return [(source.parent.name, ".png", output.getvalue())]


def render_preserving_mask(art, original, renderer, *, fit=False):
    color = original_mask(original)
    variants = fit_bitmap(art, original) if fit and original.suffix != ".xml" else renderer(art, original)
    return [(folder, extension, recolor_variant(extension, data, color))
            for folder, extension, data in variants]
