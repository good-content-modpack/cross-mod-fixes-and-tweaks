#!/usr/bin/env python3
"""Successor contract: retain historical v2 verbatim; requalify the renamed provider and plugin."""
import argparse
import copy
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import build_upstream_runtime_overrides_v2 as m

ORIGINALS = None
COMPAT = None
OUTPUT_ROOT = None


class SuccessorControls(unittest.TestCase):
    def test_frozen_parent_and_only_provider_identity_migrated(self):
        self.assertEqual(m.FROZEN_V2_SHA256, m.sha(m.SPEC.read_bytes()))
        delta = json.loads(m.SUCCESSOR_SPEC.read_text())
        self.assertEqual(m.FROZEN_V2_SHA256, delta['parent_sha256'])
        original, successor = m.load_spec(), m.load_spec(m.SUCCESSOR_SPEC)
        expected = copy.deepcopy(original)
        expected['schema'], expected['revision'] = delta['schema'], delta['revision']
        self.assertEqual(original['required_compat']['classes'].keys(), delta['renamed_classes'].keys())
        expected['required_compat'].update(config='cross_mod_fixes.mixins.json',
            plugin='com.goodcontent.crossmodfixes.compat.plugin.BetterContentMixinPlugin',
            plugin_sha256=delta['plugin_sha256'], classes=delta['renamed_classes'])
        self.assertEqual(expected, successor)
        self.assertNotEqual(original['required_compat']['plugin_sha256'], delta['plugin_sha256'])

    def test_tampered_parent_or_successor_rejected(self):
        delta = json.loads(m.SUCCESSOR_SPEC.read_text())
        with tempfile.TemporaryDirectory(dir=OUTPUT_ROOT) as temp:
            for field, value in [('parent_sha256', '0' * 64), ('plugin_sha256', 'not-a-digest'),
                                 ('renamed_classes', {}), ('extra', 'unreviewed')]:
                changed = dict(delta, **{field: value})
                path = Path(temp) / 'bad.json'
                path.write_text(json.dumps(changed))
                with patch.object(m, 'SUCCESSOR_SPEC', path), self.assertRaises(m.Rejected):
                    m.load_spec(path)
                self.assertEqual(delta, json.loads(m.SUCCESSOR_SPEC.read_text()))
            parent = Path(temp) / 'parent.json'
            parent.write_bytes(m.SPEC.read_bytes() + b' ')
            with patch.object(m, 'SPEC', parent), self.assertRaises(m.Rejected):
                m.load_spec(m.SUCCESSOR_SPEC)

    def test_current_provider_requalified_and_old_plugin_rejected(self):
        if ORIGINALS is None:
            self.skipTest('requires pinned originals and current staged provider')
        current = m.load_spec(m.SUCCESSOR_SPEC)
        plugin = current['required_compat']['plugin'].replace('.', '/') + '.class'
        with zipfile.ZipFile(COMPAT) as staged:
            self.assertEqual(current['required_compat']['plugin_sha256'], m.sha(staged.read(plugin)))
            # Only the two constant-pool UTF8 self references may differ from frozen V2.
            def utf8(text):
                raw = text.encode('ascii')
                return b'\x01' + len(raw).to_bytes(2, 'big') + raw
            for name, digest in m.load_spec()['required_compat']['classes'].items():
                owner = 'com/goodcontent/crossmodfixes/mixin/' + name.replace('.', '/')
                data = staged.read(owner + '.class')
                for token in (owner, 'L' + owner + ';'):
                    self.assertEqual(1, data.count(utf8(token)))
                    old = token.replace('goodcontent/crossmodfixes', 'bettercontent/bettercompatfixes')
                    data = data.replace(utf8(token), utf8(old))
                self.assertEqual(digest, m.sha(data), name)
        with self.assertRaises(m.Rejected):
            m.check_compat(m.read_file(COMPAT), m.load_spec()['required_compat'])
        # Reject prior guards, including the intermediate build before the In Control guard.
        for digest in ('819aca05ae2b40242b8008b13915e24e55fbffc143ce1c7f7cc8e9cd79260e6a',
                       'e36e832578cbe5821bd2d43d158521245074224a8d60743735b24212b35d447c',
                       '7b25f66fa09619afbda8b7d1ed400e986bc632e210362bb7ada2a16bdbf060a7'):
            prior = dict(current['required_compat'], plugin_sha256=digest)
            with self.subTest(plugin=digest), self.assertRaises(m.Rejected):
                m.check_compat(m.read_file(COMPAT), prior)
        wrong_plugin = dict(current['required_compat'], plugin_sha256=m.load_spec()['required_compat']['plugin_sha256'])
        with self.assertRaises(m.Rejected):
            m.check_compat(m.read_file(COMPAT), wrong_plugin)
        with tempfile.TemporaryDirectory(dir=OUTPUT_ROOT) as temp:
            output = Path(temp) / 'qualified'
            receipt = m.build(ORIGINALS, output, COMPAT, m.SUCCESSOR_SPEC)
            self.assertEqual('bc-runtime.3', receipt['revision'])
            self.assertEqual(m.sha(m.SUCCESSOR_SPEC.read_bytes()), receipt['spec_sha256'])
            self.assertEqual(current['required_compat']['plugin_sha256'], receipt['compat']['plugin_sha256'])
            self.assertEqual(5, len(receipt['artifacts']))
            self.assertTrue(all(a['class_bytes_invariant'] for a in receipt['artifacts']))


def main():
    global ORIGINALS, COMPAT, OUTPUT_ROOT
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--originals', type=Path)
    parser.add_argument('--compat-jar', type=Path)
    parser.add_argument('--output-root', type=Path, required=True)
    args = parser.parse_args()
    if bool(args.originals) != bool(args.compat_jar):
        parser.error('originals and compat jar must be supplied together')
    ORIGINALS, COMPAT, OUTPUT_ROOT = args.originals, args.compat_jar, args.output_root
    result = unittest.TextTestRunner(verbosity=2).run(unittest.defaultTestLoader.loadTestsFromTestCase(SuccessorControls))
    raise SystemExit(0 if result.wasSuccessful() else 1)


if __name__ == '__main__':
    main()
