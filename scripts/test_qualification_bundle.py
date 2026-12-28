from pathlib import Path
import hashlib
import json
import tempfile
import unittest
from unittest.mock import patch

from qualification_bundle import ensure_originals, publish_bundle
from runtime_provider_registration import require_forge_registration


def sha(data, algorithm='sha256'):
    return hashlib.new(algorithm, data).hexdigest()


def digest_matches(body, expected, algorithm='sha256'):
    if sha(body, algorithm) != expected:
        raise ValueError('digest mismatch')


class QualificationBundleTest(unittest.TestCase):
    def test_frozen_legacy_builder_gets_exact_private_snapshot_paths(self):
        import run_legacy_runtime_qualification as runner
        spec = runner.checked_spec()
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            provider = root / 'provider.jar'
            provider.write_bytes(b'pinned provider bytes')
            def frozen_reader(inputs, output, provider_snapshot, spec_snapshot):
                self.assertNotEqual(provider, provider_snapshot)
                self.assertEqual(spec, spec_snapshot.read_bytes())
                provider.write_bytes(b'unrelated replacement')
                self.assertEqual(b'pinned provider bytes', provider_snapshot.read_bytes())
                self.assertEqual(spec, spec_snapshot.read_bytes())
                return {'spec_sha256': sha(spec_snapshot.read_bytes())}
            with patch.object(runner.legacy, 'archive', return_value=(None, {})), \
                 patch.object(runner, 'require_forge_registration', return_value=None), \
                 patch.object(runner.legacy, 'build', side_effect=frozen_reader):
                receipt = runner.build(root / 'inputs', root / 'qualified', provider)
            self.assertEqual(runner.SPEC_SHA256, receipt['spec_sha256'])
            self.assertFalse((root / 'qualified').exists(), 'unit uses a reader double, not the packaging builder')

    def test_failure_second_download_does_not_poison_cache_or_touch_previous_inputs(self):
        with tempfile.TemporaryDirectory() as directory:
            target = Path(directory) / 'verified-originals'
            items = [{'input': name, 'sha256': sha(body), 'sha1': sha(body, 'sha1')}
                     for name, body in [('a', b'a'), ('b', b'b')]]
            with self.assertRaisesRegex(ValueError, 'digest mismatch'):
                ensure_originals(target, items, lambda item: b'a', Path.read_bytes, digest_matches)
            self.assertFalse(target.exists())
            self.assertEqual(b'a', next(target.parent.glob('.verified-originals-fetch-*/a')).read_bytes())
            fetch = lambda item: item['input'].encode()
            ensure_originals(target, items, fetch, Path.read_bytes, digest_matches)
            def no_fetch(item):
                self.fail('verified cache should never download')
            ensure_originals(target, items, no_fetch, Path.read_bytes, digest_matches)
            (target / 'b').write_bytes(b'old bad data')
            with self.assertRaisesRegex(ValueError, 'digest mismatch'):
                ensure_originals(target, items, no_fetch, Path.read_bytes, digest_matches)
            self.assertEqual(b'old bad data', (target / 'b').read_bytes())

    def test_known_complete_old_cache_can_seed_new_cache_offline(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            originals = root / 'originals-key'
            originals.mkdir()
            (originals / 'a').write_bytes(b'pinned')
            target = root / 'verified-originals-key'
            items = [dict(input='a', sha256=sha(b'pinned'), sha1=sha(b'pinned', 'sha1'))]
            def no_fetch(item):
                self.fail('an intact old cache should seed the new format without network')
            ensure_originals(target, items, no_fetch, Path.read_bytes, digest_matches)
            self.assertEqual(b'pinned', (target / 'a').read_bytes())
            self.assertEqual(b'pinned', (originals / 'a').read_bytes())

    def test_bundle_publication_never_exposes_subset_stale_file_or_failed_switch(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            live = root / 'support'
            def fixture(name, count):
                captured = root / name
                captured.mkdir()
                artifacts = []
                for i in range(count):
                    archive = f'a{i}.jar'
                    body = name.encode()
                    (captured / archive).write_bytes(body)
                    artifacts.append(dict(output=archive, output_sha256=sha(body)))
                (captured / 'receipt.json').write_text(json.dumps(dict(spec_sha256='reviewed', artifacts=artifacts,
                    runtime_acceptance='NOT_EVALUATED', publication='NOT_AUTHORIZED_BY_THIS_RECEIPT')))
                return captured
            original = fixture('original', 5)
            pointer = publish_bundle(original, live, 'reviewed', 5)
            first_snapshot = pointer.resolve(strict=True)
            self.assertEqual(original, first_snapshot)
            with self.assertRaisesRegex(ValueError, 'population'):
                publish_bundle(fixture('partial', 4), live, 'reviewed', 5)
            second = fixture('second', 5)
            with patch('qualification_bundle.os.replace', side_effect=OSError('interrupt before pointer switch')):
                with self.assertRaisesRegex(OSError, 'interrupt'):
                    publish_bundle(second, live, 'reviewed', 5)
            self.assertEqual(original, pointer.resolve(strict=True))
            extra = second / 'stale.jar'
            extra.write_bytes(b'old')
            with self.assertRaisesRegex(ValueError, 'undeclared'):
                publish_bundle(second, live, 'reviewed', 5)
            extra.unlink()
            publish_bundle(second, live, 'reviewed', 5)
            self.assertEqual(second, pointer.resolve(strict=True))
            self.assertEqual(6, len(list(second.iterdir())))
            self.assertEqual(b'original', (first_snapshot / 'a3.jar').read_bytes())

    def test_discovery_and_main_registration_are_independent_from_matching_classes(self):
        config = 'cross_mod_fixes.mixins.json'
        manifest = 'META-INF/MANIFEST.MF'
        mods = 'META-INF/mods.toml'
        entries = {manifest: f'Manifest-Version: 1.0\r\nMixinConfigs: {config}\r\n\r\n'.encode(),
                   mods: b'modLoader="javafml"\nloaderVersion="[47,)"\n[[mods]]\nmodId="cross_mod_fixes"\n',
                   config: b'config', 'TheVerifiedClass.class': b'bytes'}
        require_forge_registration(entries, config)
        for name in (manifest, mods):
            with self.assertRaises(ValueError):
                require_forge_registration({k: v for k, v in entries.items() if k != name}, config)
        with self.assertRaisesRegex(ValueError, 'manifest registration'):
            require_forge_registration(dict(entries, **{manifest: b'Manifest-Version: 1.0\n\n\nMixinConfigs: ' + config.encode()}), config)
        with self.assertRaisesRegex(ValueError, 'identity'):
            require_forge_registration(dict(entries, **{mods: entries[mods].replace(b'cross_mod_fixes', b'wrong_mod')}), config)
