#!/usr/bin/env python3
"""Stage Solar's six styles using the original Android resource geometry."""
import argparse
import json
import re
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET
from PIL import Image
import cairosvg
from generate_icon_pack import a, existing

STYLES = {'linear': 'Linear', 'outline': 'Outline', 'broken': 'Broken',
          'bold': 'Bold', 'line_duotone': 'Line Duotone', 'bold_duotone': 'Bold Duotone'}
DENSITIES = {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}

def recolor(data):
    root = ET.fromstring(data)
    for node in root.iter():
        for name in ('fill', 'stroke'):
            if node.get(name) in ('black', '#000', '#000000', 'currentColor'):
                node.set(name, '#ffffff')
    return root

def vector(root, width, height):
    if root.get('viewBox') != '0 0 24 24':
        raise ValueError('unsupported viewport')
    out = ET.Element('vector', {a('width'): width, a('height'): height,
                                a('viewportWidth'): '24', a('viewportHeight'): '24'})
    allowed = {'d', 'fill', 'stroke', 'stroke-width', 'stroke-linecap', 'stroke-linejoin',
               'opacity', 'fill-rule', 'clip-rule'}
    for path in root:
        if path.tag.rsplit('}', 1)[-1] != 'path' or set(path.attrib) - allowed:
            raise ValueError('complex SVG')
        style = dict(root.attrib); style.update(path.attrib)
        def paint(name, default):
            value = style.get(name, default)
            if value == 'none': return '#00000000'
            if value == '#ffffff': return '#FFFFFFFF'
            raise ValueError('unsupported paint')
        attrs = {a('pathData'): path.attrib['d'], a('fillColor'): paint('fill', '#ffffff'),
                 a('fillType'): 'evenOdd' if style.get('fill-rule') == 'evenodd' else 'nonZero'}
        if style.get('stroke', 'none') != 'none':
            attrs.update({a('strokeColor'): paint('stroke', 'none'),
                          a('strokeWidth'): style.get('stroke-width', '1'),
                          a('strokeLineCap'): style.get('stroke-linecap', 'butt'),
                          a('strokeLineJoin'): style.get('stroke-linejoin', 'miter')})
        if 'opacity' in style:
            attrs[a('fillAlpha')] = attrs[a('strokeAlpha')] = style['opacity']
        ET.SubElement(out, 'path', attrs)
    if not len(out): raise ValueError('empty SVG')
    ET.indent(out, space='    ')
    return ET.tostring(out, encoding='utf-8', xml_declaration=True)

def raster(root, w, h):
    return cairosvg.svg2png(bytestring=ET.tostring(root), output_width=w, output_height=h)

def render(root, source, target):
    folder = source.parent.name
    if source.suffix.lower() in ('.png', '.webp', '.jpg', '.jpeg') and not source.name.endswith('.9.png'):
        with Image.open(source) as im: w, h = im.size
        return [(folder+'/'+target+'.png', raster(root, w, h))]
    if source.suffix != '.xml': raise ValueError('unsupported source resource')
    original = ET.parse(source).getroot()
    w, h = original.get(a('width')), original.get(a('height'))
    if original.tag != 'vector' or not w or not h: raise ValueError('not a vector')
    if w == h:
        try: return [(folder+'/'+target+'.xml', vector(root, w, h))]
        except ValueError: pass
    if folder != 'drawable' or not re.fullmatch(r'\d+(?:\.\d+)?dp', w) or not re.fullmatch(r'\d+(?:\.\d+)?dp', h):
        raise ValueError('complex qualified vector needs review')
    return [('drawable-'+density+'/'+target+'.png', raster(root, max(1, round(float(w[:-2])*scale)),
             max(1, round(float(h[:-2])*scale)))) for density, scale in DENSITIES.items()]

def generate(archive, manifest, res, out, styles):
    if out.exists() and any(out.iterdir()): raise ValueError('output directory must be empty')
    if out.resolve().is_relative_to(res.resolve()) or res.resolve().is_relative_to(out.resolve()):
        raise ValueError('source and output overlap')
    files, aliases = existing(res)
    entries = json.loads(manifest.read_text(encoding='utf-8'))['mappings']
    def lookup(name):
        if 'origram_pack_native_'+name in files: return files['origram_pack_native_'+name]
        seen = set()
        while name not in files and name in aliases and name not in seen:
            seen.add(name); name = aliases[name]
        return files.get(name, [])
    report = {}
    with zipfile.ZipFile(archive) as z:
        catalog = {}
        for name in z.namelist():
            parts = name.split('/')
            if len(parts) == 6 and parts[1:3] == ['icons', 'SVG'] and name.endswith('.svg'):
                key = '/'.join(parts[3:])
                if key in catalog: raise ValueError('duplicate SVG: '+key)
                catalog[key] = name
        if not catalog: raise ValueError('Solar SVG archive not recognized')
        for style in styles:
            replacements, skipped = {}, {}
            for name, reference in sorted(entries.items()):
                original_style, path = reference.split('/', 1)
                selected = STYLES[style]
                if original_style == 'Bold':
                    selected = 'Bold Duotone' if style in ('line_duotone','bold_duotone') else 'Bold'
                key = selected+'/'+path
                if key not in catalog:
                    skipped[name] = 'SVG absent: '+key; continue
                sources = lookup(name)
                if not sources: skipped[name] = 'resource absent'; continue
                target = 'origram_solar_'+style+'_'+name
                try:
                    root = recolor(z.read(catalog[key]))
                    outputs = [item for p in sources for item in render(root, p, target)]
                    if len({p for p, _ in outputs}) != len(outputs): raise ValueError('duplicate output')
                except (ValueError, KeyError, ET.ParseError) as e:
                    skipped[name] = str(e); continue
                for relative, content in outputs:
                    dest = out/'res'/relative; dest.parent.mkdir(parents=True, exist_ok=True); dest.write_bytes(content)
                replacements[name] = target
            values = out/'res'/'values'; values.mkdir(parents=True, exist_ok=True)
            xml = ET.Element('resources')
            array = ET.SubElement(xml, 'array', {'name': 'origram_icon_pack_solar_'+style+'_map'})
            for name,target in sorted(replacements.items()):
                ET.SubElement(array, 'item').text = name
                ET.SubElement(array, 'item').text = '@drawable/'+target
            ET.indent(xml, space='    ')
            (values/('origram_solar_'+style+'_map.xml')).write_bytes(ET.tostring(xml, encoding='utf-8', xml_declaration=True))
            report[style] = {'mapped': len(replacements), 'skipped': skipped}
    (out/'report.json').write_text(json.dumps(report, indent=2, ensure_ascii=False)+'\n')
    return report

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--archive', type=Path, required=True)
    p.add_argument('--manifest', type=Path, default=Path(__file__).with_name('solar-map.json'))
    p.add_argument('--res', type=Path, required=True)
    p.add_argument('--out', type=Path, required=True)
    p.add_argument('--styles', nargs='+', choices=STYLES, default=list(STYLES))
    args = p.parse_args()
    print(json.dumps(generate(args.archive, args.manifest, args.res, args.out, list(dict.fromkeys(args.styles))), indent=2))

if __name__ == '__main__': main()
