"""Stdlib-only fidelity checks. Run: python3 -m unittest discover -s tests -p 'test_core_strings.py' -v

The original checkout is required for full-catalog comparisons. Set
EDGE_MUSIC_CORE_ROOT to test a Core checkout outside the established path.
"""

from collections import Counter
import importlib.util
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET


PROJECT = Path(__file__).resolve().parents[1]
SCRIPT = PROJECT / 'tools/import-core-strings.py'
CORE = Path(os.environ.get('EDGE_MUSIC_CORE_ROOT', '/root/workspace/EdgeMusic-Core'))
LOCALES = (('base', 'values'), ('en_US', 'values-en'))
SPEC = importlib.util.spec_from_file_location('import_core_strings', SCRIPT)
IMPORTER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(IMPORTER)


def decode_android(text):
    """Independent decoder for the Android quoted-string syntax we generate."""
    if not (text.startswith('"') and text.endswith('"')):
        raise AssertionError('expected enclosing Android quotes to preserve whitespace')
    text = text[1:-1]
    result = []
    cursor = 0
    escapes = {'n': '\n', 't': '\t', '\\': '\\', '"': '"', "'": "'", '@': '@', '?': '?'}
    while cursor < len(text):
        char = text[cursor]
        if char != '\\':
            if char in "\"'":
                raise AssertionError('unescaped Android quote')
            result.append(char)
            cursor += 1
            continue
        cursor += 1
        if cursor >= len(text):
            raise AssertionError('dangling Android escape')
        char = text[cursor]
        if char == 'u':
            digits = text[cursor + 1:cursor + 5]
            if not re.fullmatch('[0-9a-fA-F]{4}', digits):
                raise AssertionError('invalid Android Unicode escape')
            result.append(chr(int(digits, 16)))
            cursor += 5
        else:
            if char not in escapes:
                raise AssertionError(f'unexpected Android escape: {char}')
            result.append(escapes[char])
            cursor += 1
    return ''.join(result)


def expected_value(value):
    """Independent expectation: the reviewed ordinary %d/%s gain positions."""
    ordinary = 0

    def number(match):
        nonlocal ordinary
        token = match.group()
        if '$' in token or token == '%%':
            return token
        ordinary += 1
        return f'%{ordinary}${token[-1]}'

    return re.sub(r'%[1-9][0-9]*\$[ds]|%[ds]|%%', number, value)


def read_source(locale, root=CORE):
    path = root / 'entry/src/main/resources' / locale / 'element/string.json'
    rows = json.loads(path.read_text(encoding='utf-8'))['string']
    names = [row['name'] for row in rows]
    if len(set(names)) != len(names):
        raise AssertionError('duplicate original names')
    return {row['name']: row['value'] for row in rows}


def read_android(path):
    root = ET.parse(path).getroot()
    if root.tag != 'resources':
        raise AssertionError('expected resources root')
    result = {}
    for child in root:
        if child.tag != 'string' or list(child):
            raise AssertionError('expected plain UI strings, not nested markup')
        name = child.attrib['name']
        if name in result:
            raise AssertionError(f'duplicate generated name: {name}')
        result[name] = decode_android(child.text or '')
    return result


class CoreStringsTest(unittest.TestCase):
    def test_every_original_name_and_decoded_value_is_preserved(self):
        for locale, directory in LOCALES:
            with self.subTest(locale=locale):
                original = read_source(locale)
                generated = read_android(PROJECT / 'app/src/main/res' / directory / 'core_strings.xml')
                self.assertEqual(len(original), 495)
                self.assertEqual(len(generated), 495)
                self.assertEqual(set(generated), {'core_' + name for name in original})
                for name, value in original.items():
                    with self.subTest(locale=locale, name=name):
                        self.assertEqual(generated['core_' + name], expected_value(value))

    def test_locale_keys_and_argument_types_are_compatible(self):
        catalogs = [read_android(PROJECT / 'app/src/main/res' / directory / 'core_strings.xml')
                    for _, directory in LOCALES]
        self.assertEqual(set(catalogs[0]), set(catalogs[1]))
        formatted_strings = 0
        for name, base in catalogs[0].items():
            signatures = []
            for catalog in catalogs:
                value = catalog[name]
                tokens = re.findall(r'%([1-9][0-9]*)\$([ds])', value)
                self.assertNotIn('%', re.sub(r'%[1-9][0-9]*\$[ds]|%%', '', value))
                signatures.append(Counter((int(pos), kind) for pos, kind in tokens))
            self.assertEqual(signatures[0], signatures[1], name)
            formatted_strings += bool(signatures[0])
        self.assertEqual(formatted_strings, 25)
        self.assertEqual(catalogs[0]['core_old_added'], '已复制 %1$d 首，跳过 %2$d 条')
        self.assertEqual(catalogs[0]['core_art_repaired'], '已补齐 %1$d 张封面，仍缺 %2$d 张')
        self.assertIn('%3$d', catalogs[0]['core_backup_preview'])

    def test_escaping_round_trips_without_xml_or_android_interpretation(self):
        samples = ["don't", 'say "hello"', r'C:\music\new\track', '@string/app_name',
                   '?attr/colorAccent', 'line 1\nline 2\r\n\tindented',
                   '  preserve   spaces  ', 'A & B < C > D', '\\n is not a newline',
                   '中文与 emoji 🎧', '', '\n@not_a_reference', '\t?not_a_reference']
        for sample in samples:
            with self.subTest(sample=sample):
                element = ET.fromstring('<string>' + IMPORTER.android_text(sample) + '</string>')
                self.assertEqual(decode_android(element.text), sample)
        self.assertIn('\\@', IMPORTER.android_text('@string/name'))
        self.assertIn('\\?', IMPORTER.android_text('?attr/name'))
        self.assertIn('&amp;', IMPORTER.android_text('A & B'))
        self.assertIn('\\u000d', IMPORTER.android_text('\r'))

    def test_format_conversion_preserves_types_positions_and_percent_literals(self):
        for original, expected in [('%d %s %d', '%1$d %2$s %3$d'),
                                   ('%2$s %1$d', '%2$s %1$d'),
                                   ('%1$d/%1$d', '%1$d/%1$d'),
                                   ('%2$s %d %s', '%2$s %1$d %2$s'),
                                   ('%s: 100%%', '%1$s: 100%%'),
                                   ('no format', 'no format')]:
            with self.subTest(original=original):
                self.assertEqual(IMPORTER.android_format(original)[0], expected)
        for value in ['%f', '%q', '100%', '%0$d', '%1$z', '%02d']:
            with self.subTest(unreviewed=value), self.assertRaises(ValueError):
                IMPORTER.android_format(value)

    def test_checked_in_output_and_cli_are_reproducible(self):
        with tempfile.TemporaryDirectory() as temporary:
            output = Path(temporary) / 'res'
            sentinel = output / 'values/strings.xml'
            sentinel.parent.mkdir(parents=True)
            sentinel.write_text('<resources><string name="app_name">sentinel</string></resources>\n',
                                encoding='utf-8')
            untouched = sentinel.read_bytes()
            command = [sys.executable, str(SCRIPT), '--core-root', str(CORE), '--res-root', str(output)]
            subprocess.run(command, check=True, capture_output=True, text=True)
            first = {directory: (output / directory / 'core_strings.xml').read_bytes()
                     for _, directory in LOCALES}
            subprocess.run(command, check=True, capture_output=True, text=True)
            subprocess.run(command + ['--check'], check=True, capture_output=True, text=True)
            for _, directory in LOCALES:
                generated = output / directory / 'core_strings.xml'
                self.assertEqual(generated.read_bytes(), first[directory])
                self.assertEqual(generated.read_bytes(),
                                 (PROJECT / 'app/src/main/res' / directory / 'core_strings.xml').read_bytes())
                self.assertNotIn('app_name', read_android(generated))
            self.assertEqual(sentinel.read_bytes(), untouched)
            self.assertEqual({p.relative_to(output).as_posix() for p in output.rglob('*') if p.is_file()},
                             {'values/strings.xml', 'values/core_strings.xml', 'values-en/core_strings.xml'})
            broken = output / 'values/core_strings.xml'
            broken.write_bytes(first['values'] + b'\n')
            stale_bytes = broken.read_bytes()
            checked = subprocess.run(command + ['--check'], capture_output=True, text=True)
            self.assertEqual(checked.returncode, 1)
            self.assertIn('out of date', checked.stderr)
            self.assertEqual(broken.read_bytes(), stale_bytes)

    def test_custom_source_root_and_reordered_json_are_supported(self):
        with tempfile.TemporaryDirectory() as temporary:
            core = Path(temporary) / 'custom-core'
            originals = {}
            for locale, _ in LOCALES:
                originals[locale] = read_source(locale)
                path = core / 'entry/src/main/resources' / locale / 'element/string.json'
                path.parent.mkdir(parents=True)
                rows = [{'name': name, 'value': value} for name, value in originals[locale].items()]
                path.write_text(json.dumps({'string': list(reversed(rows))}, ensure_ascii=False), encoding='utf-8')
            outputs = IMPORTER.generate(core)
            for _, directory in LOCALES:
                self.assertEqual(outputs[directory],
                                 (PROJECT / 'app/src/main/res' / directory / 'core_strings.xml').read_bytes())
            en_path = core / 'entry/src/main/resources/en_US/element/string.json'
            rows = [{'name': name, 'value': value} for name, value in originals['en_US'].items()]
            en_path.write_text(json.dumps({'string': rows[:-1]}), encoding='utf-8')
            with self.assertRaisesRegex(ValueError, 'locale keys differ'):
                IMPORTER.generate(core)
            rows[0]['value'] = '%s'
            en_path.write_text(json.dumps({'string': rows}), encoding='utf-8')
            with self.assertRaisesRegex(ValueError, 'incompatible placeholder'):
                IMPORTER.generate(core)
            rows[0]['value'] = originals['en_US'][rows[0]['name']]
            en_path.write_text(json.dumps({'string': rows + [rows[0]]}), encoding='utf-8')
            with self.assertRaisesRegex(ValueError, 'duplicate string'):
                IMPORTER.generate(core)


if __name__ == '__main__':
    unittest.main()
