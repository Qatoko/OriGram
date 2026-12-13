#!/usr/bin/env python3
"""Generate separate Android icon-pack resources from a pinned Tabler SVG ZIP.
Requires Pillow and CairoSVG for bitmap output. Never modifies source resources.
"""
import argparse
import json
import re
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

ANDROID = 'http://schemas.android.com/apk/res/android'
ET.register_namespace('android', ANDROID)

def a(name):
    return '{' + ANDROID + '}' + name

def mapping(path):
    result = {}
    for number, line in enumerate(path.read_text(encoding='utf-8').splitlines(), 1):
        line = line.strip()
        if not line or line.startswith('#'):
            continue
        source, names = line.split('|', 1)
        source = source.strip()
        if not re.fullmatch(r'(?:(?:outline|filled):)?[a-z0-9-]+', source):
            raise ValueError(f'Bad source on line {number}: {source}')
        for name in names.split():
            if not re.fullmatch(r'[a-z][a-z0-9_]*', name) or name in result:
                raise ValueError(f'Invalid or duplicate resource {name} on line {number}')
            result[name] = source
    return result

def color(value):
    if value == 'none': return '#00000000'
    if value in ('currentColor', 'white', '#fff', '#ffffff'): return '#FFFFFFFF'
    if re.fullmatch(r'#[0-9a-fA-F]{6}', value): return '#FF' + value[1:]
    raise ValueError(f'Unsupported paint {value}')

def vector(svg, width, height):
    root = ET.fromstring(svg)
    x, y, w, h = root.attrib['viewBox'].split()
    if (x, y) != ('0', '0'): raise ValueError('Nonzero viewBox origin')
    dest = ET.Element('vector', {a('width'): width, a('height'): height,
                                a('viewportWidth'): w, a('viewportHeight'): h})
    for child in root:
        if child.tag.rsplit('}', 1)[-1] != 'path': raise ValueError('Unsupported SVG element')
        style = dict(root.attrib); style.update(child.attrib)
        if set(child.attrib) - {'d','fill','stroke','stroke-width','stroke-linecap','stroke-linejoin','opacity'}:
            raise ValueError('Unsupported path attribute')
        attrs = {a('pathData'): child.attrib['d'], a('fillColor'): color(style.get('fill','none'))}
        stroke = style.get('stroke', 'none')
        if stroke != 'none':
            attrs.update({a('strokeColor'): color(stroke), a('strokeWidth'): style.get('stroke-width','1'),
                          a('strokeLineCap'): style.get('stroke-linecap','butt'),
                          a('strokeLineJoin'): style.get('stroke-linejoin','miter')})
        if 'opacity' in style:
            attrs[a('fillAlpha')] = style['opacity']; attrs[a('strokeAlpha')] = style['opacity']
        ET.SubElement(dest, 'path', attrs)
    ET.indent(dest, space='    ')
    return ET.tostring(dest, encoding='utf-8', xml_declaration=True)

def existing(res):
    files = {}
    aliases = {}
    for folder in sorted(res.glob('drawable*')):
        if not folder.is_dir(): continue
        for p in sorted(folder.iterdir()):
            if p.is_file(): files.setdefault(p.stem, []).append(p)
    for p in sorted((res/'values').glob('*.xml')):
        for item in ET.parse(p).getroot().findall('item'):
            if item.get('type') == 'drawable' and (item.text or '').strip().startswith('@drawable/'):
                aliases[item.get('name')] = item.text.strip().split('/')[1]
    return files, aliases

def generate(archive, manifest, res, out, validate_only=False):
    from PIL import Image
    import cairosvg
    entries = mapping(manifest)
    files, aliases = existing(res)
    def lookup(name):
        # Prefer preserved stock geometry over previously replaced artwork.
        native = files.get('origram_pack_native_' + name)
        if native:
            return native
        seen = set()
        while name not in files and name in aliases and name not in seen:
            seen.add(name); name = aliases[name]
        return files.get(name, [])
    plan, skipped, made = {}, {}, 0
    with zipfile.ZipFile(archive) as z:
        catalog = {('/'.join(n.split('/')[-2:]))[:-4]: n for n in z.namelist()
                   if re.search(r'/icons/(outline|filled)/[^/]+\.svg$', n)}
        for name, source in entries.items():
            style, icon = source.split(':', 1) if ':' in source else ('outline', source)
            svg = z.read(catalog[f'{style}/{icon}'])
            # Fail even for unmatched Android IDs if the source cannot be converted.
            vector(svg, '24dp', '24dp')
            old = lookup(name)
            if not old:
                skipped[name] = 'resource absent'; continue
            target = 'origram_generated_tabler_' + name
            output = []
            for p in old:
                folder = p.parent.name
                if p.suffix.lower() in ('.png','.webp','.jpg','.jpeg') and not p.name.endswith('.9.png'):
                    with Image.open(p) as image: width,height = image.size
                    if width != height:
                        skipped[name] = f'non-square bitmap requires review: {p.name}'; output=[]; break
                    png = cairosvg.svg2png(bytestring=svg.replace(b'currentColor',b'#ffffff'),output_width=width,output_height=height)
                    output.append((folder+'/'+target+'.png', png))
                elif p.suffix == '.xml':
                    node = ET.parse(p).getroot()
                    if node.tag != 'vector' or not node.get(a('width')) or not node.get(a('height')):
                        skipped[name] = f'non-vector XML requires review: {p.name}'; output=[]; break
                    width,height=node.get(a('width')),node.get(a('height'))
                    if width != height:
                        skipped[name] = f'non-square vector requires review: {p.name}'; output=[]; break
                    output.append((folder+'/'+target+'.xml',vector(svg,width,height)))
                else:
                    skipped[name] = f'unsupported resource: {p.name}'; output=[]; break
            if not output: continue
            if len({p for p,_ in output}) != len(output): raise ValueError(f'Duplicate output for {name}')
            plan[name] = target
            for relative, content in output:
                made += 1
                if not validate_only:
                    dest = out/'res'/relative; dest.parent.mkdir(parents=True,exist_ok=True); dest.write_bytes(content)
        if not validate_only:
            license_names=[n for n in z.namelist() if re.fullmatch(r'[^/]+/LICENSE',n)]
            if len(license_names)!=1: raise ValueError('Cannot identify archive license')
            out.mkdir(parents=True,exist_ok=True)
            (out/'LICENSE-Tabler.txt').write_bytes(z.read(license_names[0]))
            (out/'icon-map.json').write_text(json.dumps(plan,indent=2,sort_keys=True)+'\n')
            values = out/'res'/'values'
            values.mkdir(parents=True, exist_ok=True)
            xml = ET.Element('resources')
            array = ET.SubElement(xml, 'array', {'name': 'origram_icon_pack_tabler_map'})
            for source, target in sorted(plan.items()):
                ET.SubElement(array, 'item').text = '@drawable/' + source
                ET.SubElement(array, 'item').text = '@drawable/' + target
            ET.indent(xml, space='    ')
            (values/'origram_generated_tabler_map.xml').write_bytes(ET.tostring(xml, encoding='utf-8', xml_declaration=True))
            (out/'skipped.json').write_text(json.dumps(skipped,indent=2,sort_keys=True)+'\n')
    return {'mapped':len(plan),'files':made,'skipped':skipped,'manifest':len(entries)}

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--archive',type=Path,required=True)
    p.add_argument('--manifest',type=Path,default=Path(__file__).with_name('tabler-map.txt'))
    p.add_argument('--res',type=Path,required=True,help='Existing Android res directory (read-only)')
    p.add_argument('--out',type=Path,required=True,help='Separate staging directory, not the live res directory')
    p.add_argument('--validate-only',action='store_true')
    args=p.parse_args()
    if not (args.res/'drawable').is_dir(): p.error('Invalid Android res directory')
    if args.out.resolve().is_relative_to(args.res.resolve()) or args.res.resolve().is_relative_to(args.out.resolve()): p.error('Output and source must not overlap')
    print(json.dumps(generate(args.archive,args.manifest,args.res,args.out,args.validate_only),indent=2))

if __name__=='__main__': main()
