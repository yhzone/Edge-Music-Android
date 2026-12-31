"""Offline host checks: python3 -B tests/test_widget.py -v"""

import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
import xml.etree.ElementTree as ET


TESTS = Path(__file__).resolve().parent
MAIN = TESTS.parent / 'app/src/main'
RES = MAIN / 'res'
CORE = Path(os.environ.get('EDGE_MUSIC_CORE_ROOT', TESTS.parents[1] / 'EdgeMusic-Core'))
ORIGINAL = CORE / 'entry/src/main/resources/base'
ANDROID = '{http://schemas.android.com/apk/res/android}'


class WidgetTests(unittest.TestCase):
    @unittest.skipUnless(ORIGINAL.is_dir(), 'Core checkout not present')
    def test_card_source_palette_and_glyphs(self):
        colors = json.loads((ORIGINAL / 'element/color.json').read_text(encoding='utf-8'))['color']
        palette = {item['name']: item['value'] for item in colors}
        expected = {'base', 'shade', 'text', 'sub', 'active', 'pill', 'dark'}
        android = {color.get('name'): color.text for color in
                   ET.parse(RES / 'values/widget_styles.xml').findall('color')}
        for key in expected:
            self.assertEqual(android['widget_' + key], palette['card_' + key])
        for key in ('previous', 'next', 'pause', 'play', 'like', 'liked'):
            svg = ET.parse(ORIGINAL / f'media/card_{key}.svg')
            vector = ET.parse(RES / f'drawable/widget_{key}.xml')
            paths = [p.get(ANDROID + 'pathData') for p in vector.iter('path')]
            self.assertIn(svg.find('{http://www.w3.org/2000/svg}path').get('d'), paths, key)

    def test_event_and_layout_rules(self):
        with tempfile.TemporaryDirectory(prefix='edgemusic-widget-') as out:
            subprocess.run(['javac', '--release', '8', '-encoding', 'UTF-8', '-Xlint:all,-options',
                            '-Werror', '-d', out,
                            MAIN / 'java/zone/yby/edgemusic/NowPlayingWidgetState.java',
                            TESTS / 'widget/NowPlayingWidgetStateTest.java'], check=True)
            subprocess.run(['java', '-cp', out, 'zone.yby.edgemusic.NowPlayingWidgetStateTest'], check=True)

    def test_private_event_driven_providers(self):
        receivers = {r.get(ANDROID + 'name'): r for r in
                     ET.parse(MAIN / 'AndroidManifest.xml').findall('application/receiver')}
        for name, layout in [('.NowPlayingWidget', 'wide'), ('.NowPlayingWidget$Lyrics', 'lyrics')]:
            receiver = receivers[name]
            self.assertEqual(receiver.get(ANDROID + 'exported'), 'false')
            self.assertEqual([a.get(ANDROID + 'name') for a in receiver.findall('intent-filter/action')],
                             ['android.appwidget.action.APPWIDGET_UPDATE'])
            meta = receiver.find('meta-data')
            self.assertEqual(meta.get(ANDROID + 'name'), 'android.appwidget.provider')
            info = ET.parse(RES / (meta.get(ANDROID + 'resource')[1:] + '.xml')).getroot()
            self.assertEqual(info.get(ANDROID + 'updatePeriodMillis'), '0')
            self.assertEqual(info.get(ANDROID + 'resizeMode'), 'horizontal|vertical')
            self.assertEqual(info.get(ANDROID + 'initialLayout'), '@layout/widget_' + layout)

    def test_android_12_attributes_have_backwards_compatible_defaults(self):
        base = ET.parse(RES / 'values/widget_styles.xml')
        self.assertFalse(base.findall(".//item[@name='android:clipToOutline']"))
        modern = ET.parse(RES / 'values-v31/widget_styles.xml')
        for style in modern.findall('style'):
            key = style.get('name')
            self.assertEqual(style.get('parent'), base.find(f"style[@name='{key}']").get('parent'))
            self.assertIsNotNone(base.find(f"style[@name='{style.get('parent')}']"))
        for filename in ('widget_lyrics.xml', 'widget_now_playing.xml'):
            fallback = ET.parse(RES / 'xml' / filename).getroot().attrib
            attrs = ET.parse(RES / 'xml-v31' / filename).getroot().attrib
            self.assertEqual(attrs.pop(ANDROID+'previewLayout'), fallback[ANDROID+'initialLayout'])
            self.assertEqual(attrs.pop(ANDROID+'targetCellHeight'), '2')
            self.assertEqual(attrs.pop(ANDROID+'targetCellWidth'), '4')
            self.assertEqual(attrs, fallback)

    def test_remote_views_bindings(self):
        for layout in ['compact', 'square', 'wide', 'lyrics']:
            tree = ET.parse(RES / f'layout/widget_{layout}.xml')
            self.assertEqual(tree.find('.//include').get('layout'), '@layout/widget_controls')
            ids = {v.get(ANDROID + 'id') for v in tree.iter()}
            required = ['root', 'line', 'backdrop']
            if layout != 'compact':
                required += ['cover', 'title', 'content']
            if layout in ('wide', 'square'):
                required.append('subtitle')
            for key in required:
                self.assertIn('@+id/widget_' + key, ids, layout)
        buttons = ET.parse(RES / 'layout/widget_controls.xml').findall('ImageView')
        self.assertEqual([v.get(ANDROID + 'id') for v in buttons],
                         ['@+id/widget_' + key for key in ('previous', 'toggle', 'next', 'like')])
        self.assertTrue(all(v.get(ANDROID + 'contentDescription') for v in buttons))


if __name__ == '__main__':
    unittest.main()
