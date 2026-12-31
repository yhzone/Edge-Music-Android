#!/usr/bin/env python3
"""Package the already verified developer build, refusing to overwrite any deliverable."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output-directory', type=Path, default=Path('/sdcard/Download/DSH-Go'))
    parser.add_argument('--round', type=int, required=True, help='Explicit verification log round')
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    gradle = (root / 'app/build.gradle').read_text(encoding='utf-8')
    version = re.search(r"versionName\s+'([0-9A-Za-z.-]+)'", gradle).group(1)
    code = int(re.search(r'versionCode\s+(\d+)', gradle).group(1))
    prefix = 'EdgeMusic-' + version
    destination = args.output_directory.resolve()
    destination.mkdir(parents=True, exist_ok=True)
    targets = [destination / (prefix + suffix) for suffix in ('-debug.apk', '-source.zip', '-checksums.json')]
    for path in targets:
        if path.exists():
            raise FileExistsError('Refusing existing deliverable: ' + str(path))
    build_log_path = root / f'build-round{args.round}-checked.log'
    build_log = build_log_path.read_text(encoding='utf-8')
    if 'BUILD SUCCESSFUL' not in build_log or 'BUILD FAILED' in build_log or '> Task :app:lintDebug' not in build_log:
        raise ValueError('Final verified build log is absent or failed')
    test_log_path = root / f'test-round{args.round}-final.log'
    test_log = test_log_path.read_text(encoding='utf-8')
    if 'FAIL' in test_log or 'ERROR' in test_log or '\nOK\n' not in test_log:
        raise ValueError('Offline regression log is absent or failed')
    counts = re.findall(r'\b(\d+) (?:assertions|checks)(?: passed|,)', test_log)
    java_checks = sum(map(int, counts))
    python_tests = int(re.search(r'^Ran (\d+) tests', test_log, re.MULTILINE).group(1))
    lint_xml = root / 'app/build/reports/lint-results-debug.xml'
    issues = ET.parse(lint_xml).getroot().findall('issue')
    lint = {'errors': sum(i.get('severity') in ('Error', 'Fatal') for i in issues),
            'warnings': sum(i.get('severity') == 'Warning' for i in issues)}
    if lint['errors']:
        raise ValueError('Final lint report still contains errors')
    apk_path = root / 'app/build/outputs/apk/debug/app-debug.apk'
    build_inputs = [p for p in (root / 'app/src').rglob('*') if p.is_file()]
    build_inputs.extend(p for p in (root / 'app/libs').rglob('*') if p.is_file())
    build_inputs.extend(root / p for p in ('build.gradle', 'settings.gradle', 'gradle.properties', 'app/build.gradle', 'app/proguard-rules.pro'))
    latest_input = max(p.stat().st_mtime_ns for p in build_inputs)
    # Lint can reuse a byte-identical report after a fresh successful analysis. Its XML
    # mtime is not a freshness proof; require the successful lint build log to be newer.
    if apk_path.stat().st_mtime_ns < latest_input or build_log_path.stat().st_mtime_ns < latest_input:
        raise ValueError('APK or verified lint build predates an input; rebuild before packaging')
    regression_inputs = [p for directory in ('app/src/main/java', 'tests')
                         for p in (root / directory).rglob('*')
                         if p.is_file() and '__pycache__' not in p.parts and p.suffix != '.pyc']
    if test_log_path.stat().st_mtime_ns < max(p.stat().st_mtime_ns for p in regression_inputs):
        raise ValueError('Regression log predates source or tests; rerun before packaging')
    files = {}
    for directory in ('app/src', 'app/libs', 'tests', 'tools'):
        for path in sorted((root / directory).rglob('*')):
            if path.is_file() and '__pycache__' not in path.parts and path.suffix != '.pyc':
                files[path.relative_to(root).as_posix()] = path.read_bytes()
    top_level = ['settings.gradle', 'build.gradle', 'gradle.properties', 'app/build.gradle',
                 'app/proguard-rules.pro']
    top_level.extend(path.name for path in sorted(root.glob('*.md')))
    # Keep prior verification logs referenced by the retained historical reports as well.
    top_level.extend(path.name for path in sorted(root.glob('*round*.log')))
    top_level = sorted(set(top_level))
    for name in top_level:
        files[name] = (root / name).read_bytes()
    for extension in ('xml', 'html'):
        files['verification/lint-results-debug.' + extension] = (
            root / ('app/build/reports/lint-results-debug.' + extension)).read_bytes()
    manifest = {
        'version': version, 'versionCode': code,
        'coreCommit': '60afdcfd587676d466b41a48debf280cf13637b9',
        'note': 'Offline development evidence only; no device or whole-page acceptance.',
        'files': {name: {'bytes': len(data), 'sha256': sha256(data)} for name, data in sorted(files.items())},
    }
    files['SOURCE-MANIFEST.json'] = (json.dumps(manifest, ensure_ascii=False, indent=2) + '\n').encode('utf-8')
    apk = apk_path.read_bytes()
    with targets[0].open('xb') as stream:
        stream.write(apk)
    with targets[1].open('xb') as stream:
        with ZipFile(stream, 'w', compression=ZIP_DEFLATED, compresslevel=9) as archive:
            for name, data in sorted(files.items()):
                info = ZipInfo('EdgeMusic-Android/' + name, date_time=(1980, 1, 1, 0, 0, 0))
                executable = name.startswith(('tools/', 'tests/run-')) and name.endswith(('.py', '.sh'))
                info.external_attr = (0o100755 if executable else 0o100644) << 16
                info.compress_type = ZIP_DEFLATED
                archive.writestr(info, data, compress_type=ZIP_DEFLATED, compresslevel=9)
    with ZipFile(targets[1]) as archive:
        if archive.testzip() is not None or len(archive.namelist()) != len(files):
            raise ValueError('Source archive CRC/count verification failed')
        for name, data in files.items():
            if archive.read('EdgeMusic-Android/' + name) != data:
                raise ValueError('Archive input mismatch: ' + name)
    checksums = {
        'version': version, 'versionCode': code, 'sourceFiles': len(files),
        'javaAssertionsAndChecks': java_checks, 'pythonTests': python_tests,
        'lint': lint, 'deviceAcceptance': 'not performed',
        'files': {path.name: {'bytes': path.stat().st_size, 'sha256': sha256(path.read_bytes())} for path in targets[:2]},
    }
    with targets[2].open('x', encoding='utf-8') as stream:
        stream.write(json.dumps(checksums, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps(checksums, ensure_ascii=False, indent=2))
    print('Source archive: all inputs byte-matched; ZIP CRC verified; no prior files overwritten.')


if __name__ == '__main__':
    main()
