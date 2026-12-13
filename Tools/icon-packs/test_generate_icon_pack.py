import tempfile
import unittest
import zipfile
from pathlib import Path
from PIL import Image
from generate_icon_pack import generate

class GeneratorTest(unittest.TestCase):
    def test_vector_bitmap_and_alias(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            res = root / 'source'
            (res / 'drawable').mkdir(parents=True)
            (res / 'drawable-hdpi').mkdir()
            (res / 'values').mkdir()
            (res / 'drawable' / 'phone.xml').write_text('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp"/>')
            Image.new('RGBA',(36,36)).save(res/'drawable-hdpi'/'delete.png')
            (res/'values'/'aliases.xml').write_text('<resources><item type="drawable" name="call">@drawable/phone</item></resources>')
            archive = root/'icons.zip'
            with zipfile.ZipFile(archive,'w') as z:
                z.writestr('tabler/LICENSE','test license')
                z.writestr('tabler/icons/outline/test.svg','<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4L20 20"/></svg>')
            manifest = root/'map.txt'
            manifest.write_text('test|phone delete call missing\n')
            out = root/'out'
            result = generate(archive,manifest,res,out)
            self.assertEqual(result['mapped'],3)
            self.assertEqual(result['skipped'],{'missing':'resource absent'})
            self.assertTrue((out/'res'/'drawable'/'origram_generated_tabler_call.xml').exists())
            from xml.etree import ElementTree as ET
            array = ET.parse(out/'res'/'values'/'origram_generated_tabler_map.xml').getroot().find('array')
            self.assertEqual(len(array), 6)
            self.assertEqual(array.get('name'), 'origram_icon_pack_tabler_map')
            self.assertEqual(array[0].text, 'call')
            self.assertEqual(array[1].text, '@drawable/origram_generated_tabler_call')
            with Image.open(out/'res'/'drawable-hdpi'/'origram_generated_tabler_delete.png') as im:
                self.assertEqual(im.size,(36,36))
                self.assertEqual(im.mode,'RGBA')
                self.assertIsNotNone(im.getbbox())

if __name__ == '__main__':
    unittest.main()
